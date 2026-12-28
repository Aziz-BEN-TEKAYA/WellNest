<#
  Deploie WellNest sur le k3s de WSL (Ubuntu-24.04).

    .\k8s\deploy.ps1               # importe les images Docker locales dans k3s puis applique les manifestes
    .\k8s\deploy.ps1 -SkipImages   # seulement les manifestes (images deja importees)

  Prerequis : k3s installe dans Ubuntu-24.04, kubectl configure (contexte k3s),
  et les images construites une fois par Docker :  docker compose build
  Ensuite :  .\k8s\port-forward.ps1  puis  http://localhost:4200
#>
param(
    [switch]$SkipImages,
    [string]$Distro = "Ubuntu-24.04"
)
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$images = "eureka-server", "api-gateway", "ms1-nutrition", "ms2-activity", "ms3-health", "ms4-sleep",
          "ms5-caregiver", "ms6-store", "ms7-ai-engine", "frontend" | ForEach-Object { "azizbentekaya/wellnest-${_}:1.0" }

function Invoke-Kubectl { kubectl @args; if ($LASTEXITCODE) { throw "kubectl $args a echoue" } }

if (-not $SkipImages) {
    # k3s a son propre containerd : on lui donne les images construites par Docker (une seule archive, couches partagees)
    $tar = Join-Path $env:TEMP "wellnest-images.tar"
    Write-Host "Export des images Docker ($($images.Count)) ..."
    docker save -o $tar @images
    if ($LASTEXITCODE) { throw "docker save a echoue : construire d'abord les images (docker compose build)" }
    $wslTar = (wsl -d $Distro -- wslpath -a ($tar -replace '\\', '/')).Trim()
    Write-Host "Import dans k3s ..."
    wsl -d $Distro -u root -- k3s ctr images import $wslTar
    if ($LASTEXITCODE) { throw "import des images dans k3s impossible" }
    Remove-Item $tar
}

Write-Host "Manifestes ..."
Invoke-Kubectl apply -f (Join-Path $PSScriptRoot "00-namespace.yaml")

# ConfigMaps tirees du depot : le realm et le theme Keycloak restent definis a un seul endroit (infra/keycloak)
$kc = Join-Path $root "infra\keycloak"
$theme = Join-Path $kc "themes\wellnest\login"
$realm = Join-Path $kc "realm-wellnest.json"
# (pas de "| kubectl apply -f -" : PowerShell 5 reencoderait le texte et abimerait les accents du realm)
kubectl -n wellnest delete configmap keycloak-realm keycloak-theme --ignore-not-found | Out-Null
Invoke-Kubectl -n wellnest create configmap keycloak-realm "--from-file=$realm"
$themeFiles = "theme.properties", "messages\messages_fr.properties", "messages\messages_en.properties", "resources\css\wellnest.css" |
    ForEach-Object { "--from-file=$(Join-Path $theme $_)" }
Invoke-Kubectl -n wellnest create configmap keycloak-theme @themeFiles

Invoke-Kubectl apply -f $PSScriptRoot
Write-Host ""
Write-Host "Deploiement lance. Suivre le demarrage :  kubectl -n wellnest get pods -w"
Write-Host "Puis ouvrir les adresses :               .\k8s\port-forward.ps1"
