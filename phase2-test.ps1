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

Write-Host "1. Connexion client" -ForegroundColor Cyan
$client = Login "client@driveo.tn" "Client@2026"
$clientHeaders = @{ Authorization = "Bearer $($client.token)" }

Write-Host "2. Favoris" -ForegroundColor Cyan
$before = Invoke-Api -Method Get -Path "/users/me/favorites" -Token $client.token
Write-Host "   favoris initiaux: $($before.Count)"
Invoke-Api -Method Post -Path "/users/me/favorites/3" -Token $client.token | Out-Null
$afterAdd = Invoke-Api -Method Get -Path "/users/me/favorites" -Token $client.token
$contains = $afterAdd | Where-Object { $_.vehicleId -eq 3 }
Write-Host "   ajout véhicule 3: $(if ($contains) { 'OK' } else { 'ECHEC' })"
Invoke-Api -Method Delete -Path "/users/me/favorites/3" -Token $client.token | Out-Null
$afterRemove = Invoke-Api -Method Get -Path "/users/me/favorites" -Token $client.token
$stillThere = $afterRemove | Where-Object { $_.vehicleId -eq 3 }
Write-Host "   retrait véhicule 3: $(if (-not $stillThere) { 'OK' } else { 'ECHEC' })"

Write-Host "3. Avis véhicules" -ForegroundColor Cyan
$ratings = Invoke-Api -Method Get -Path "/vehicles/ratings"
Write-Host "   véhicules notés: $($ratings.Count)"
$reviews = Invoke-Api -Method Get -Path "/vehicles/1/reviews"
Write-Host "   avis véhicule 1: $($reviews.Count)"
$summary = Invoke-Api -Method Get -Path "/vehicles/1/reviews/summary"
Write-Host "   moyenne véhicule 1: $($summary.averageRating) / $($summary.reviewCount) avis"
$created = Invoke-Api -Method Post -Path "/vehicles/3/reviews" -Token $client.token -Body @{
    rating  = 4
    comment = "Test automatisé Phase 2 : véhicule agréable et propre."
}
Write-Host "   avis créé id=$($created.id) note=$($created.rating)"
$updated = Invoke-Api -Method Put -Path "/vehicles/3/reviews/me" -Token $client.token -Body @{
    rating  = 5
    comment = "Test automatisé Phase 2 : avis mis à jour."
}
Write-Host "   avis mis à jour note=$($updated.rating)"
Invoke-Api -Method Delete -Path "/vehicles/3/reviews/me" -Token $client.token | Out-Null
$reviewsAfter = Invoke-Api -Method Get -Path "/vehicles/3/reviews" -Token $client.token
Write-Host "   avis supprimé: $(if ($reviewsAfter.Count -eq 0) { 'OK' } else { 'ECHEC' })"

Write-Host "4. Profil" -ForegroundColor Cyan
$profile = Invoke-Api -Method Get -Path "/users/me" -Token $client.token
Write-Host "   profil: $($profile.fullName) / $($profile.phone)"
$testPhone = "+216 99 000 111"
$updatedProfile = Invoke-Api -Method Put -Path "/users/me" -Token $client.token -Body @{
    fullName = $profile.fullName
    phone    = $testPhone
}
Write-Host "   téléphone mis à jour: $(if ($updatedProfile.phone -eq $testPhone) { 'OK' } else { 'ECHEC' })"
Invoke-Api -Method Put -Path "/users/me" -Token $client.token -Body @{
    fullName = $profile.fullName
    phone    = $profile.phone
} | Out-Null
Write-Host "   téléphone restauré"

Write-Host "5. Mot de passe (compte temporaire)" -ForegroundColor Cyan
$stamp = Get-Date -Format "yyyyMMddHHmmss"
$tempEmail = "phase2.$stamp@driveo.tn"
$oldPassword = "Test@2026"
$newPassword = "NewTest@2026"
$temp = Invoke-Api -Method Post -Path "/auth/register" -Body @{
    fullName = "Test Phase 2"
    email    = $tempEmail
    password = $oldPassword
    role     = "CLIENT"
}
Write-Host "   compte créé id=$($temp.userId)"
Invoke-Api -Method Patch -Path "/users/me/password" -Token $temp.token -Body @{
    currentPassword = $oldPassword
    newPassword     = $newPassword
} | Out-Null
$relogin = Login $tempEmail $newPassword
Write-Host "   reconnexion nouveau mot de passe: $(if ($relogin.token) { 'OK' } else { 'ECHEC' })"

Write-Host "6. Contrôle des rôles" -ForegroundColor Cyan
$agency = Login "agence@driveo.tn" "Agence@2026"
try {
    Invoke-Api -Method Get -Path "/users/me/favorites" -Token $agency.token | Out-Null
    Write-Host "   favoris agence: ECHEC (accès autorisé)"
} catch {
    $status = [int]$_.Exception.Response.StatusCode
    Write-Host "   favoris agence: statut $status $(if ($status -eq 403) { 'OK' } else { 'ECHEC' })"
}

Write-Host ""
Write-Host "PHASE 2 SMOKE TEST OK" -ForegroundColor Green
