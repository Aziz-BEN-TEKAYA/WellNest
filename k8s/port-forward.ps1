<#
  Ouvre les adresses de WellNest sur le PC (k3s dans WSL) :
    http://localhost:4200   front
    http://localhost:8180   Keycloak (le navigateur s'y connecte : les jetons sont emis pour cette adresse)
    http://localhost:8888   API Gateway (Swagger : /swagger-ui.html)
    http://localhost:8761   Eureka

  Laisser cette fenetre ouverte ; Ctrl+C ferme tout. Si un pod redemarre, le relais se reconnecte tout seul.
#>
$forwards = @(
    @{ Service = "frontend";      Ports = "4200:80" },
    @{ Service = "keycloak";      Ports = "8180:8180" },
    @{ Service = "gateway";       Ports = "8888:8888" },
    @{ Service = "eureka-server"; Ports = "8761:8761" }
)
$jobs = foreach ($f in $forwards) {
    Start-Job -Name $f.Service -ArgumentList $f.Service, $f.Ports -ScriptBlock {
        param($service, $ports)
        while ($true) {
            kubectl -n wellnest port-forward "svc/$service" $ports --address 127.0.0.1 2>&1 | Out-Null
            Start-Sleep -Seconds 2
        }
    }
}
Write-Host "Relais ouverts : front http://localhost:4200 | Keycloak :8180 | Gateway :8888 | Eureka :8761"
Write-Host "Ctrl+C pour tout fermer."
try {
    while ($true) { Start-Sleep -Seconds 5 }
} finally {
    $jobs | Stop-Job -PassThru | Remove-Job
    Write-Host "Relais fermes."
}
