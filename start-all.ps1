param(
    [switch]$SkipBuild
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$logDir = Join-Path $root "logs"
New-Item -ItemType Directory -Force -Path $logDir | Out-Null

$services = @(
    @{ Name = "discovery-server";     Port = 8761; Dir = "discovery-server" },
    @{ Name = "api-gateway";          Port = 8090; Dir = "api-gateway" },
    @{ Name = "auth-service";         Port = 8082; Dir = "auth-service" },
    @{ Name = "user-service";         Port = 8086; Dir = "user-service" },
    @{ Name = "agency-service";       Port = 8083; Dir = "agency-service" },
    @{ Name = "vehicle-service";      Port = 8084; Dir = "vehicle-service" },
    @{ Name = "notification-service"; Port = 8087; Dir = "notification-service" },
    @{ Name = "reservation-service";  Port = 8085; Dir = "reservation-service" }
)

if (-not $SkipBuild) {
    Write-Host "Build des modules..." -ForegroundColor Cyan
    Push-Location $root
    & .\mvnw.cmd -B -DskipTests package
    if ($LASTEXITCODE -ne 0) {
        Pop-Location
        throw "Le build Maven a échoué."
    }
    Pop-Location
}

function Wait-ForHealth {
    param([string]$Name, [int]$Port, [int]$TimeoutSeconds = 90)
    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    while ((Get-Date) -lt $deadline) {
        try {
            $response = Invoke-RestMethod -Uri "http://localhost:$Port/actuator/health" -TimeoutSec 3
            if ($response.status -eq "UP") { return $true }
        } catch { }
        Start-Sleep -Seconds 2
    }
    Write-Warning "$Name n'a pas répondu sur le port $Port."
    return $false
}

foreach ($service in $services) {
    $jar = Join-Path $root "$($service.Dir)\target\$($service.Name)-0.0.1-SNAPSHOT.jar"
    if (-not (Test-Path $jar)) {
        throw "Jar introuvable : $jar. Lancez le script sans -SkipBuild."
    }

    $stdout = Join-Path $logDir "$($service.Name).log"
    $stderr = Join-Path $logDir "$($service.Name).err.log"

    Write-Host "Démarrage de $($service.Name) (port $($service.Port))..." -ForegroundColor Cyan
    $process = Start-Process -FilePath "java" `
        -ArgumentList "-jar", "`"$jar`"" `
        -WorkingDirectory $root `
        -RedirectStandardOutput $stdout `
        -RedirectStandardError $stderr `
        -WindowStyle Hidden `
        -PassThru

    Set-Content -Path (Join-Path $logDir "$($service.Name).pid") -Value $process.Id

    if (-not (Wait-ForHealth -Name $service.Name -Port $service.Port)) {
        Write-Warning "Consultez $stdout pour plus de détails."
    } else {
        Write-Host "$($service.Name) est UP." -ForegroundColor Green
    }
}

Write-Host ""
Write-Host "Plateforme démarrée." -ForegroundColor Green
Write-Host "  Eureka   : http://localhost:8761"
Write-Host "  Gateway  : http://localhost:8090"
Write-Host "  Frontend : cd `"locationVoiture front`" ; npm start"
Write-Host "  Logs     : $logDir"
Write-Host ""
Write-Host "Comptes de démonstration :"
Write-Host "  admin@driveo.tn / Admin@2026"
Write-Host "  client@driveo.tn / Client@2026"
Write-Host "  agence@driveo.tn / Agence@2026"
