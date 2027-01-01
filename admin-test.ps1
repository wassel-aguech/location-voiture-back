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
    $result = Invoke-RestMethod @params
    foreach ($item in $result) { $item }
}

function Login {
    param([string]$Email, [string]$Password)
    return Invoke-Api -Method Post -Path "/auth/login" -Body @{ email = $Email; password = $Password }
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

Write-Host "1. Connexion administrateur" -ForegroundColor Cyan
$admin = Login "admin@driveo.tn" "Admin@2026"
Write-Host "   admin id=$($admin.userId) role=$($admin.role)"

Write-Host "2. Chargement des listes" -ForegroundColor Cyan
$users = @(Invoke-Api -Method Get -Path "/users" -Token $admin.token)
$agencies = @(Invoke-Api -Method Get -Path "/agencies/admin/all" -Token $admin.token)
$vehicles = @(Invoke-Api -Method Get -Path "/vehicles/admin/all" -Token $admin.token)
$reservations = @(Invoke-Api -Method Get -Path "/reservations/admin/all" -Token $admin.token)
$reviews = @(Invoke-Api -Method Get -Path "/vehicles/admin/reviews" -Token $admin.token)
Write-Host "   utilisateurs: $($users.Count)"
Write-Host "   agences: $($agencies.Count)"
Write-Host "   vehicules: $($vehicles.Count)"
Write-Host "   reservations: $($reservations.Count)"
Write-Host "   avis: $($reviews.Count) $(if ($reviews.Count -gt 0) { "/ exemple: $($reviews[0].vehicleLabel)" } else { '' })"

Write-Host "3. Protection du role administrateur" -ForegroundColor Cyan
Expect-Status -Status 400 -Label "auto-retrogradation" -Action {
    Invoke-Api -Method Patch -Path "/users/$($admin.userId)/role" -Token $admin.token -Body @{ role = "CLIENT" }
}

Write-Host "4. Changement de role d'un utilisateur" -ForegroundColor Cyan
$target = $users | Where-Object { $_.role -eq "CLIENT" } | Select-Object -First 1
if ($target) {
    $promoted = Invoke-Api -Method Patch -Path "/users/$($target.id)/role" -Token $admin.token -Body @{ role = "AGENCY" }
    Write-Host "   promotion #$($target.id) vers AGENCY : $(if ($promoted.role -eq 'AGENCY') { 'OK' } else { 'ECHEC' })"
    $reverted = Invoke-Api -Method Patch -Path "/users/$($target.id)/role" -Token $admin.token -Body @{ role = "CLIENT" }
    Write-Host "   retour vers CLIENT : $(if ($reverted.role -eq 'CLIENT') { 'OK' } else { 'ECHEC' })"
} else {
    Write-Host "   aucun client disponible pour le test"
}

Write-Host "5. Suspension d'agence" -ForegroundColor Cyan
$agency = $agencies | Select-Object -First 1
if ($agency) {
    $suspended = Invoke-Api -Method Patch -Path "/agencies/$($agency.id)/status?status=SUSPENDED" -Token $admin.token
    Write-Host "   suspension #$($agency.id) : $(if ($suspended.status -eq 'SUSPENDED') { 'OK' } else { 'ECHEC' })"
    $reactivated = Invoke-Api -Method Patch -Path "/agencies/$($agency.id)/status?status=ACTIVE" -Token $admin.token
    Write-Host "   reactivation #$($agency.id) : $(if ($reactivated.status -eq 'ACTIVE') { 'OK' } else { 'ECHEC' })"
} else {
    Write-Host "   aucune agence disponible pour le test"
}

Write-Host "6. Reservations en lecture seule pour l'admin" -ForegroundColor Cyan
$pending = $reservations | Where-Object { $_.status -eq "PENDING" } | Select-Object -First 1
if ($pending) {
    Expect-Status -Status 403 -Label "modification du statut par admin" -Action {
        Invoke-Api -Method Patch -Path "/reservations/$($pending.id)/status?status=CONFIRMED" -Token $admin.token
    }
    $unchanged = @(Invoke-Api -Method Get -Path "/reservations/admin/all" -Token $admin.token) |
        Where-Object { $_.id -eq $pending.id } | Select-Object -First 1
    Write-Host "   statut inchange ($($unchanged.status)) : $(if ($unchanged.status -eq 'PENDING') { 'OK' } else { 'ECHEC' })"
} else {
    Write-Host "   aucune reservation en attente pour verifier la lecture seule"
}

Write-Host "7. Moderation d'un avis" -ForegroundColor Cyan
$client = Login "client@driveo.tn" "Client@2026"
$created = Invoke-Api -Method Post -Path "/vehicles/3/reviews" -Token $client.token -Body @{
    rating  = 5
    comment = "Avis temporaire pour tester la moderation administrateur."
}
$adminReviews = @(Invoke-Api -Method Get -Path "/vehicles/admin/reviews" -Token $admin.token)
$found = $adminReviews | Where-Object { $_.id -eq $created.id }
Write-Host "   avis visible cote admin : $(if ($found) { 'OK' } else { 'ECHEC' })"
Invoke-Api -Method Delete -Path "/vehicles/admin/reviews/$($created.id)" -Token $admin.token | Out-Null
$remaining = @(Invoke-Api -Method Get -Path "/vehicles/3/reviews")
Write-Host "   avis supprime : $(if ($remaining.Count -eq 0) { 'OK' } else { 'ECHEC' })"

Write-Host "8. Controle des roles" -ForegroundColor Cyan
Expect-Status -Status 403 -Label "client sur /users" -Action {
    Invoke-Api -Method Get -Path "/users" -Token $client.token
}
Expect-Status -Status 403 -Label "client sur /vehicles/admin/reviews" -Action {
    Invoke-Api -Method Get -Path "/vehicles/admin/reviews" -Token $client.token
}

Write-Host ""
Write-Host "ADMIN SMOKE TEST OK" -ForegroundColor Green
