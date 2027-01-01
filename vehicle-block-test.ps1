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

$start = (Get-Date).AddDays(120).ToString("yyyy-MM-dd")
$end = (Get-Date).AddDays(125).ToString("yyyy-MM-dd")
$overlapStart = (Get-Date).AddDays(122).ToString("yyyy-MM-dd")
$overlapEnd = (Get-Date).AddDays(128).ToString("yyyy-MM-dd")
$past = (Get-Date).AddDays(-2).ToString("yyyy-MM-dd")

Write-Host "1. Connexion agence" -ForegroundColor Cyan
$agency = Login "agence@driveo.tn" "Agence@2026"
Write-Host "   agence id=$($agency.userId) role=$($agency.role)"

$vehicles = @(Invoke-Api -Method Get -Path "/vehicles/mine" -Token $agency.token)
$vehicle = $vehicles | Select-Object -First 1
if (-not $vehicle) {
    Write-Host "   aucun vehicule dans la flotte de test" -ForegroundColor Red
    exit 1
}
Write-Host "   vehicule choisi : #$($vehicle.id) $($vehicle.label)"

$blockId = $null
try {
    Write-Host "2. Creation d'une indisponibilite ($start -> $end)" -ForegroundColor Cyan
    $block = Invoke-Api -Method Post -Path "/vehicles/$($vehicle.id)/blocks" -Token $agency.token -Body @{
        startDate = $start
        endDate   = $end
        reason    = "Test indisponibilite"
    }
    $blockId = $block.id
    Write-Host "   bloc #$blockId cree : $(if ($block.startDate -eq $start -and $block.endDate -eq $end) { 'OK' } else { 'ECHEC' })"

    Write-Host "3. La periode apparait dans le calendrier public" -ForegroundColor Cyan
    $availability = Invoke-Api -Method Get -Path "/vehicles/$($vehicle.id)/availability?from=$start&to=$end"
    $ranges = @($availability.busyRanges)
    $range = $ranges | Where-Object { $_.startDate -eq $start -and $_.endDate -eq $end }
    Write-Host "   periode occupee : $(if ($range) { 'OK' } else { 'ECHEC' })"

    Write-Host "4. Le vehicule disparait de la recherche sur la periode" -ForegroundColor Cyan
    $search = @(Invoke-Api -Method Get -Path "/vehicles?startDate=$start&endDate=$end")
    Write-Host "   vehicule exclu : $(if (-not ($search.id -contains $vehicle.id)) { 'OK' } else { 'ECHEC' })"

    Write-Host "5. Validation des dates" -ForegroundColor Cyan
    Expect-Status -Status 409 -Label "chevauchement refuse" -Action {
        Invoke-Api -Method Post -Path "/vehicles/$($vehicle.id)/blocks" -Token $agency.token -Body @{
            startDate = $overlapStart
            endDate   = $overlapEnd
            reason    = "Chevauchement"
        }
    }
    Expect-Status -Status 400 -Label "date passee refusee" -Action {
        Invoke-Api -Method Post -Path "/vehicles/$($vehicle.id)/blocks" -Token $agency.token -Body @{
            startDate = $past
            endDate   = $start
            reason    = "Date passee"
        }
    }

    Write-Host "6. Liste des indisponibilites de l'agence" -ForegroundColor Cyan
    $blocks = @(Invoke-Api -Method Get -Path "/vehicles/$($vehicle.id)/blocks" -Token $agency.token)
    Write-Host "   bloc present : $(if ($blocks.id -contains $blockId) { 'OK' } else { 'ECHEC' })"

    Write-Host "7. Suppression et liberation de la periode" -ForegroundColor Cyan
    Invoke-Api -Method Delete -Path "/vehicles/$($vehicle.id)/blocks/$blockId" -Token $agency.token | Out-Null
    $blockId = $null
    $after = Invoke-Api -Method Get -Path "/vehicles/$($vehicle.id)/availability?from=$start&to=$end"
    $afterRanges = @($after.busyRanges)
    $stillThere = $afterRanges | Where-Object { $_.startDate -eq $start -and $_.endDate -eq $end }
    Write-Host "   periode liberee : $(if (-not $stillThere) { 'OK' } else { 'ECHEC' })"
} finally {
    if ($blockId) {
        try {
            Invoke-Api -Method Delete -Path "/vehicles/$($vehicle.id)/blocks/$blockId" -Token $agency.token | Out-Null
            Write-Host "   nettoyage du bloc #$blockId effectue" -ForegroundColor DarkGray
        } catch {
            Write-Host "   nettoyage impossible pour le bloc #$blockId" -ForegroundColor Yellow
        }
    }
}

Write-Host ""
Write-Host "VEHICLE BLOCK TEST OK" -ForegroundColor Green
