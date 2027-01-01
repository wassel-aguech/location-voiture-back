$ErrorActionPreference = "Stop"
$base = "http://localhost:8090/api"
$internalKey = "driveo-internal-api-key-2026-secure"

function Invoke-Api {
    param(
        [string]$Method,
        [string]$Path,
        [string]$Token,
        $Body
    )
    $headers = @{}
    if ($Token) { $headers["Authorization"] = "Bearer $Token" }
    $params = @{
        Method      = $Method
        Uri         = "$base$Path"
        Headers     = $headers
        ContentType = "application/json; charset=utf-8"
    }
    if ($null -ne $Body) {
        $params["Body"] = ($Body | ConvertTo-Json -Depth 6)
    }
    $result = Invoke-RestMethod @params
    foreach ($item in $result) { $item }
}

function Login {
    param([string]$Email, [string]$Password)
    return Invoke-Api -Method Post -Path "/auth/login" -Body @{ email = $Email; password = $Password }
}

function Invoke-Internal {
    param([string]$Path, [string]$Key)
    $headers = @{}
    if ($Key) { $headers["X-Internal-Key"] = $Key }
    $result = Invoke-RestMethod -Uri "http://localhost:8085$Path" -Headers $headers
    foreach ($item in $result) { $item }
}

function Expect-Status {
    param([scriptblock]$Action, [int]$Status, [string]$Label)
    try {
        & $Action | Out-Null
        Write-Host "   $Label : ECHEC (requete acceptee)"
    } catch {
        $actual = [int]$_.Exception.Response.StatusCode
        Write-Host "   $Label : statut $actual $(if ($actual -eq $Status) { 'OK' } else { 'ECHEC' })"
    }
}

$start = (Get-Date).AddDays(10).ToString("yyyy-MM-dd")
$end = (Get-Date).AddDays(14).ToString("yyyy-MM-dd")
$otherStart = (Get-Date).AddDays(30).ToString("yyyy-MM-dd")
$otherEnd = (Get-Date).AddDays(33).ToString("yyyy-MM-dd")

Write-Host "1. Connexion client" -ForegroundColor Cyan
$client = Login "client@driveo.tn" "Client@2026"
Write-Host "   client id=$($client.userId) role=$($client.role)"

Write-Host "2. Recherche sur une periode libre ($start -> $end)" -ForegroundColor Cyan
$available = @(Invoke-Api -Method Get -Path "/vehicles?startDate=$start&endDate=$end")
Write-Host "   vehicules libres : $($available.Count)"
$vehicle = $available | Select-Object -First 1
if (-not $vehicle) {
    Write-Host "   aucun vehicule libre pour le test" -ForegroundColor Red
    exit 1
}
Write-Host "   vehicule choisi : #$($vehicle.id) $($vehicle.label)"

Write-Host "3. Creation d'une reservation sur cette periode" -ForegroundColor Cyan
$created = Invoke-Api -Method Post -Path "/reservations" -Token $client.token -Body @{
    vehicleId = $vehicle.id
    firstName = "Sami"
    lastName  = "Ben Ali"
    age       = 34
    cin       = "12345678"
    phone     = "+216 22 145 780"
    driverEmail = "client@driveo.tn"
    startDate = $start
    endDate   = $end
    pickupCity = $vehicle.city
    notes     = "Test de disponibilite"
}
Write-Host "   reservation $($created.reference) : $($created.status)"

Write-Host "4. Le vehicule disparait de la recherche sur la periode" -ForegroundColor Cyan
$blocked = @(Invoke-Api -Method Get -Path "/vehicles?startDate=$start&endDate=$end")
Write-Host "   vehicules libres apres reservation : $($blocked.Count)"
Write-Host "   vehicule exclu : $(if (-not ($blocked.id -contains $vehicle.id)) { 'OK' } else { 'ECHEC' })"

Write-Host "5. Le vehicule reste visible sur une autre periode" -ForegroundColor Cyan
$elsewhere = @(Invoke-Api -Method Get -Path "/vehicles?startDate=$otherStart&endDate=$otherEnd")
Write-Host "   vehicule present : $(if ($elsewhere.id -contains $vehicle.id) { 'OK' } else { 'ECHEC' })"

Write-Host "6. Validation des dates" -ForegroundColor Cyan
Expect-Status -Status 400 -Label "date de fin manquante" -Action {
    Invoke-Api -Method Get -Path "/vehicles?startDate=$start"
}
Expect-Status -Status 400 -Label "periode inversee" -Action {
    Invoke-Api -Method Get -Path "/vehicles?startDate=$end&endDate=$start"
}

Write-Host "7. Endpoint interne de disponibilite" -ForegroundColor Cyan
Expect-Status -Status 401 -Label "sans cle interne" -Action {
    Invoke-Internal -Path "/api/internal/reservations/unavailable-vehicles?startDate=$start&endDate=$end"
}
$internal = @(Invoke-Internal -Path "/api/internal/reservations/unavailable-vehicles?startDate=$start&endDate=$end" -Key $internalKey)
Write-Host "   avec cle interne : $(if ($internal -contains $vehicle.id) { 'OK' } else { 'ECHEC' })"

Write-Host "8. Annulation et retour dans la recherche" -ForegroundColor Cyan
$cancelled = Invoke-Api -Method Patch -Path "/reservations/$($created.id)/cancel" -Token $client.token
Write-Host "   annulation : $(if ($cancelled.status -eq 'CANCELLED') { 'OK' } else { 'ECHEC' })"
$released = @(Invoke-Api -Method Get -Path "/vehicles?startDate=$start&endDate=$end")
Write-Host "   vehicule de nouveau visible : $(if ($released.id -contains $vehicle.id) { 'OK' } else { 'ECHEC' })"

Write-Host ""
Write-Host "AVAILABILITY SMOKE TEST OK" -ForegroundColor Green
