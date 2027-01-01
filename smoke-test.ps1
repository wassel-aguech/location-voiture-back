$ErrorActionPreference = "Stop"
$base = "http://localhost:8090/api"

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
    return Invoke-RestMethod @params
}

function Login {
    param([string]$Email, [string]$Password)
    return Invoke-Api -Method Post -Path "/auth/login" -Body @{ email = $Email; password = $Password }
}

Write-Host "1. Connexion agence" -ForegroundColor Cyan
$agency = Login "agence@driveo.tn" "Agence@2026"
Write-Host "   userId=$($agency.userId) role=$($agency.role)"

Write-Host "2. Fiche agence" -ForegroundColor Cyan
$existing = $null
try {
    $existing = Invoke-Api -Method Get -Path "/agencies/me" -Token $agency.token
} catch {
    Write-Host "   Aucune fiche, création..."
}
if (-not $existing) {
    $existing = Invoke-Api -Method Post -Path "/agencies" -Token $agency.token -Body @{
        name        = "Horizon Cars Demo"
        description = "Agence de démonstration créée par le smoke test."
        address     = "12 avenue Habib Bourguiba"
        city        = "Tunis"
        phone       = "+216 71 000 000"
        email       = "demo@horizoncars.tn"
    }
}
Write-Host "   agencyId=$($existing.id) name=$($existing.name)"

Write-Host "3. Création d'un véhicule" -ForegroundColor Cyan
$vehicle = Invoke-Api -Method Post -Path "/vehicles" -Token $agency.token -Body @{
    brand          = "Renault"
    model          = "Captur"
    productionYear = 2024
    category       = "SUV"
    transmission   = "AUTOMATIQUE"
    fuel           = "ESSENCE"
    seats          = 5
    doors          = 5
    dailyPrice     = 95.00
    city           = "Tunis"
    description    = "SUV compact automatique, idéal pour la ville et les week-ends."
    imageUrl       = "https://images.unsplash.com/photo-1549317661-bd32c8ce0db2?auto=format&fit=crop&w=1200&q=80"
}
Write-Host "   vehicleId=$($vehicle.id) label=$($vehicle.label)"

Write-Host "4. Connexion client" -ForegroundColor Cyan
$client = Login "client@driveo.tn" "Client@2026"
Write-Host "   userId=$($client.userId) role=$($client.role)"

Write-Host "5. Réservation" -ForegroundColor Cyan
$start = (Get-Date).AddDays(20).ToString("yyyy-MM-dd")
$end = (Get-Date).AddDays(23).ToString("yyyy-MM-dd")
$reservation = Invoke-Api -Method Post -Path "/reservations" -Token $client.token -Body @{
    vehicleId  = $vehicle.id
    firstName  = "Sami"
    lastName   = "Ben Ali"
    age        = 34
    cin        = "12345678"
    phone      = "+216 22 145 780"
    driverEmail = "client@driveo.tn"
    startDate  = $start
    endDate    = $end
    pickupCity = "Tunis"
    notes      = "Test automatisé de bout en bout."
}
Write-Host "   reference=$($reservation.reference) total=$($reservation.totalPrice) status=$($reservation.status)"

Write-Host "6. Notifications agence" -ForegroundColor Cyan
$agencyNotifications = Invoke-Api -Method Get -Path "/notifications/me" -Token $agency.token
$agencyNotifications | Select-Object -First 3 type, title, read | Format-Table -AutoSize

Write-Host "7. Confirmation par l'agence" -ForegroundColor Cyan
$confirmed = Invoke-Api -Method Patch -Path "/reservations/$($reservation.id)/status?status=CONFIRMED" -Token $agency.token
Write-Host "   status=$($confirmed.status)"

Write-Host "8. Notifications client" -ForegroundColor Cyan
$clientNotifications = Invoke-Api -Method Get -Path "/notifications/me" -Token $client.token
$clientNotifications | Select-Object -First 3 type, title, read | Format-Table -AutoSize

Write-Host "9. Vérifications admin" -ForegroundColor Cyan
$admin = Login "admin@driveo.tn" "Admin@2026"
$allAgencies = Invoke-Api -Method Get -Path "/agencies/admin/all" -Token $admin.token
$allVehicles = Invoke-Api -Method Get -Path "/vehicles/admin/all" -Token $admin.token
$allReservations = Invoke-Api -Method Get -Path "/reservations/admin/all" -Token $admin.token
Write-Host "   agences=$($allAgencies.Count) véhicules=$($allVehicles.Count) réservations=$($allReservations.Count)"

Write-Host ""
Write-Host "SMOKE TEST OK" -ForegroundColor Green
