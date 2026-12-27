# Envoie un faux evenement A2 (meme format que MS2) dans Kafka, pour les tests manuels.
param(
    [string]$EventId = [guid]::NewGuid().ToString(),
    [ValidateSet("STEP_DROP", "SEDENTARY_INCREASE", "ACTIVITY_DROP")]
    [string]$AlertType = "STEP_DROP",
    [string]$SeniorId = "6f1c2a3e-0001-4a1b-9c1d-000000000001"
)

$infra = if ($env:WELLNEST_INFRA) { $env:WELLNEST_INFRA } else { "$env:USERPROFILE\wellnest-infra" }
$java = if ($env:JAVA_HOME) { "$env:JAVA_HOME\bin\java.exe" } else { "java" }
$deviation = if ($AlertType -eq "SEDENTARY_INCREASE") { 40.0 } else { -50.0 }

$json = [ordered]@{
    eventId = $EventId; occurredAt = (Get-Date).ToUniversalTime().ToString("yyyy-MM-ddTHH:mm:ssZ")
    userId = $SeniorId; alertId = 3; alertType = $AlertType
    detectedOn = (Get-Date).ToString("yyyy-MM-dd")
    baselineValue = 4000; observedValue = 2000; deviationPercent = $deviation
} | ConvertTo-Json -Compress

$json | & $java -cp "$infra\kafka\libs\*" org.apache.kafka.tools.ConsoleProducer --bootstrap-server localhost:9092 --topic wellnest.activity.mobility-alert-raised
Write-Host "Envoye : $EventId ($AlertType)"
