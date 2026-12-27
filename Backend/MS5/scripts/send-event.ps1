# Envoie un faux evenement A1, A3, A4 ou RAPPORT dans Kafka, pour les tests manuels.
param(
    [Parameter(Mandatory = $true)][ValidateSet("A1", "A3", "A4", "RAPPORT")][string]$Type,
    [string]$EventId = [guid]::NewGuid().ToString(),
    [int]$DaysAgo = 0,
    [string]$SeniorId = "6f1c2a3e-0001-4a1b-9c1d-000000000001"
)

$infra = if ($env:WELLNEST_INFRA) { $env:WELLNEST_INFRA } else { "$env:USERPROFILE\wellnest-infra" }
$java = if ($env:JAVA_HOME) { "$env:JAVA_HOME\bin\java.exe" } else { "java" }
$base = [ordered]@{ eventId = $EventId; userId = $SeniorId }

switch ($Type) {
    "A1" {
        $topic = "wellnest.health.measurement-to-watch"
        $base.name = "Tension arterielle"; $base.value = 16.0; $base.unit = "mmHg"
    }
    "A3" {
        $topic = "wellnest.sleep.poor-night-detected"
        $base.sleepRecordId = Get-Random -Minimum 1000 -Maximum 1000000000
        $base.sleepDate = (Get-Date).AddDays(-$DaysAgo).ToString("yyyy-MM-dd")
    }
    "A4" {
        $topic = "wellnest.store.order-placed"
        $base.orderId = 33
        $base.items = @(@{ name = "Barre d'appui salle de bain"; installationRequired = $true })
    }
    "RAPPORT" {
        $topic = "wellnest.ai.daily-report-ready"
        $base.pointsToWatch = 1
    }
}

$json = $base | ConvertTo-Json -Compress -Depth 5
$json | & $java -cp "$infra\kafka\libs\*" org.apache.kafka.tools.ConsoleProducer --bootstrap-server localhost:9092 --topic $topic
if ($LASTEXITCODE -eq 0) { Write-Host "Envoye : $Type $EventId" } else { Write-Host "ECHEC de l'envoi" }
