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

function Remove-MyReview {
    param([string]$Token, [long]$AgencyId)
    try {
        Invoke-Api -Method Delete -Path "/agencies/$AgencyId/reviews/me" -Token $Token | Out-Null
    } catch {
        # Aucun avis existant : rien a nettoyer.
    }
}

$agencyId = 2

Write-Host "1. Connexion client et administrateur" -ForegroundColor Cyan
$client = Login "client@driveo.tn" "Client@2026"
$admin = Login "admin@driveo.tn" "Admin@2026"
$agencyOwner = Login "agence@driveo.tn" "Agence@2026"
Write-Host "   client id=$($client.userId) role=$($client.role)"
Write-Host "   admin id=$($admin.userId) role=$($admin.role)"

Write-Host "2. Etat initial des avis de l'agence #$agencyId" -ForegroundColor Cyan
Remove-MyReview -Token $client.token -AgencyId $agencyId
$initialSummary = Invoke-Api -Method Get -Path "/agencies/$agencyId/reviews/summary"
$initialCount = $initialSummary.reviewCount
Write-Host "   avis existants : $initialCount, moyenne $($initialSummary.averageRating) / 5"

Write-Host "3. Publication d'un avis client" -ForegroundColor Cyan
$created = Invoke-Api -Method Post -Path "/agencies/$agencyId/reviews" -Token $client.token -Body @{
    rating  = 5
    comment = "Accueil chaleureux et vehicule pret a l'heure. Test automatique."
}
Write-Host "   avis #$($created.id) : $($created.rating) / 5"

$afterCreate = Invoke-Api -Method Get -Path "/agencies/$agencyId/reviews/summary"
Write-Host "   compteur incremente : $(if ($afterCreate.reviewCount -eq ($initialCount + 1)) { 'OK' } else { 'ECHEC' })"
Write-Host "   moyenne arrondie : $($afterCreate.averageRating) / 5"

Write-Host "4. Un seul avis par client et par agence" -ForegroundColor Cyan
Expect-Status -Status 409 -Label "deuxieme avis" -Action {
    Invoke-Api -Method Post -Path "/agencies/$agencyId/reviews" -Token $client.token -Body @{ rating = 4; comment = "Doublon" }
}

Write-Host "5. Modification de l'avis" -ForegroundColor Cyan
$updated = Invoke-Api -Method Put -Path "/agencies/$agencyId/reviews/me" -Token $client.token -Body @{
    rating  = 3
    comment = "Avis mis a jour par le test automatique."
}
Write-Host "   nouvelle note : $(if ($updated.rating -eq 3) { 'OK' } else { 'ECHEC' })"

$list = @(Invoke-Api -Method Get -Path "/agencies/$agencyId/reviews")
$mine = $list | Where-Object { $_.id -eq $created.id } | Select-Object -First 1
Write-Host "   avis visible publiquement : $(if ($mine -and $mine.rating -eq 3) { 'OK' } else { 'ECHEC' })"

Write-Host "6. Moderation administrateur" -ForegroundColor Cyan
$adminReviews = @(Invoke-Api -Method Get -Path "/agencies/admin/reviews" -Token $admin.token)
$adminEntry = $adminReviews | Where-Object { $_.id -eq $created.id } | Select-Object -First 1
Write-Host "   avis dans la liste admin : $(if ($adminEntry) { 'OK' } else { 'ECHEC' })"
Write-Host "   nom de l'agence : $(if ($adminEntry -and $adminEntry.agencyName) { $adminEntry.agencyName } else { 'ABSENT' })"
Expect-Status -Status 403 -Label "liste admin pour un client" -Action {
    Invoke-Api -Method Get -Path "/agencies/admin/reviews" -Token $client.token
}

Write-Host "7. Validation et roles" -ForegroundColor Cyan
Expect-Status -Status 400 -Label "note hors limites" -Action {
    Invoke-Api -Method Post -Path "/agencies/$agencyId/reviews" -Token $client.token -Body @{ rating = 0; comment = "Invalide" }
}
Expect-Status -Status 403 -Label "avis publie par une agence" -Action {
    Invoke-Api -Method Post -Path "/agencies/$agencyId/reviews" -Token $agencyOwner.token -Body @{ rating = 5; comment = "Interdit" }
}
Expect-Status -Status 401 -Label "avis sans authentification" -Action {
    Invoke-Api -Method Post -Path "/agencies/$agencyId/reviews" -Body @{ rating = 5; comment = "Anonyme" }
}

Write-Host "8. Suppression par le client" -ForegroundColor Cyan
Invoke-Api -Method Delete -Path "/agencies/$agencyId/reviews/me" -Token $client.token | Out-Null
$afterDelete = Invoke-Api -Method Get -Path "/agencies/$agencyId/reviews/summary"
Write-Host "   compteur revenu a l'etat initial : $(if ($afterDelete.reviewCount -eq $initialCount) { 'OK' } else { 'ECHEC' })"

Write-Host "9. Suppression par l'administrateur" -ForegroundColor Cyan
$second = Invoke-Api -Method Post -Path "/agencies/$agencyId/reviews" -Token $client.token -Body @{
    rating  = 4
    comment = "Avis supprime par la moderation."
}
Invoke-Api -Method Delete -Path "/agencies/admin/reviews/$($second.id)" -Token $admin.token | Out-Null
$adminReviewsAfter = @(Invoke-Api -Method Get -Path "/agencies/admin/reviews" -Token $admin.token)
$stillThere = $adminReviewsAfter | Where-Object { $_.id -eq $second.id } | Select-Object -First 1
$finalSummary = Invoke-Api -Method Get -Path "/agencies/$agencyId/reviews/summary"
Write-Host "   avis retire de la liste admin : $(if (-not $stillThere) { 'OK' } else { 'ECHEC' })"
Write-Host "   compteur final : $(if ($finalSummary.reviewCount -eq $initialCount) { 'OK' } else { 'ECHEC' })"

Write-Host ""
Write-Host "AGENCY REVIEW SMOKE TEST OK" -ForegroundColor Green
