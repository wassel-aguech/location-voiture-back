$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$logDir = Join-Path $root "logs"

if (-not (Test-Path $logDir)) {
    Write-Host "Aucun processus à arrêter."
    exit 0
}

Get-ChildItem -Path $logDir -Filter "*.pid" | ForEach-Object {
    $name = $_.BaseName
    $processId = Get-Content $_.FullName
    try {
        taskkill /PID $processId /T /F 2>$null | Out-Null
        Write-Host "$name arrêté (PID $processId)." -ForegroundColor Yellow
    } catch {
        Write-Host "$name déjà arrêté." -ForegroundColor DarkGray
    }
    Remove-Item $_.FullName -Force
}
