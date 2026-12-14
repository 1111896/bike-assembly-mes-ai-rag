param(
    [Parameter(Mandatory = $true)]
    [string]$Before,
    [Parameter(Mandatory = $true)]
    [string]$After
)

$ErrorActionPreference = 'Stop'

function Get-MetricValue {
    param(
        [Parameter(Mandatory = $true)]
        [object]$Summary,
        [Parameter(Mandatory = $true)]
        [string]$Metric,
        [Parameter(Mandatory = $true)]
        [string]$Value
    )

    $metricData = $Summary.metrics.$Metric
    if ($null -eq $metricData -or $null -eq $metricData.values.$Value) {
        throw "Summary is missing metrics.$Metric.values.$Value"
    }
    return [double]$metricData.values.$Value
}

$beforeSummary = Get-Content -Raw -LiteralPath $Before | ConvertFrom-Json
$afterSummary = Get-Content -Raw -LiteralPath $After | ConvertFrom-Json
$beforeP95 = Get-MetricValue -Summary $beforeSummary -Metric 'http_req_duration' -Value 'p(95)'
$afterP95 = Get-MetricValue -Summary $afterSummary -Metric 'http_req_duration' -Value 'p(95)'
$beforeSuccess = Get-MetricValue -Summary $beforeSummary -Metric 'dashboard_success' -Value 'rate'
$afterSuccess = Get-MetricValue -Summary $afterSummary -Metric 'dashboard_success' -Value 'rate'
$afterThroughput = Get-MetricValue -Summary $afterSummary -Metric 'http_reqs' -Value 'rate'
$p95Improvement = if ($beforeP95 -gt 0) { 1 - ($afterP95 / $beforeP95) } else { 0 }
$afterErrorRate = 1 - $afterSuccess

[pscustomobject]@{
    BeforeP95Ms       = [math]::Round($beforeP95, 2)
    AfterP95Ms        = [math]::Round($afterP95, 2)
    P95ImprovementPct = [math]::Round($p95Improvement * 100, 2)
    AfterErrorRatePct = [math]::Round($afterErrorRate * 100, 3)
    AfterRequestsPerSecond = [math]::Round($afterThroughput, 2)
    P95GatePassed     = $p95Improvement -ge 0.15
    ErrorGatePassed   = $afterErrorRate -le 0.01
} | Format-List

if ($p95Improvement -lt 0.15 -or $afterErrorRate -gt 0.01) {
    exit 1
}
