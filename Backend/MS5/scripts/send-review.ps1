# Envoie deux faux avis A6 (format MS2) : les deux proches de demonstration aiment l'Aquagym.
$infra = if ($env:WELLNEST_INFRA) { $env:WELLNEST_INFRA } else { "$env:USERPROFILE\wellnest-infra" }
$java = if ($env:JAVA_HOME) { "$env:JAVA_HOME\bin\java.exe" } else { "java" }

$relatives = @{ 9001 = "6f1c2a3e-0002-4a1b-9c1d-000000000002"; 9002 = "6f1c2a3e-0004-4a1b-9c1d-000000000004" }
$lines = foreach ($session in $relatives.Keys) {
    [ordered]@{
        eventId = [guid]::NewGuid().ToString()
        occurredAt = (Get-Date).ToUniversalTime().ToString("yyyy-MM-ddTHH:mm:ssZ")
        userId = $relatives[$session]; sessionId = $session; activityTypeId = 11
        activityType = "Aquagym"; category = "Activites aquatiques"; intensity = "MODERATE"
        rating = 5; comment = "Tres agreable, pas fatigant"; recommended = $true
    } | ConvertTo-Json -Compress
}
$lines | & $java -cp "$infra\kafka\libs\*" org.apache.kafka.tools.ConsoleProducer --bootstrap-server localhost:9092 --topic wellnest.activity.session-reviewed
if ($LASTEXITCODE -eq 0) { Write-Host "Envoye : 2 avis Aquagym" } else { Write-Host "ECHEC de l'envoi" }
