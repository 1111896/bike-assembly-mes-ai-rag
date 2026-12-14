[CmdletBinding()]
param(
    [string]$BaseUrl = "http://localhost:18081",
    [string]$Token,
    [int]$Days = 7
)

$ErrorActionPreference = "Stop"
if ([string]::IsNullOrWhiteSpace($Token)) {
    throw "A core MES JWT is required: -Token <jwt>."
}

$requestId = [guid]::NewGuid().ToString()
$headers = @{ token = $Token; "X-Request-Id" = $requestId }
$uri = "$BaseUrl/admin/dashboard/screen?days=$Days"
$response = Invoke-WebRequest -Uri $uri -Method Get -Headers $headers -UseBasicParsing
if ($response.StatusCode -ne 200) { throw "REST Web Service returned HTTP $($response.StatusCode)" }

$body = $response.Content | ConvertFrom-Json
if ($null -eq $body) { throw "REST Web Service returned empty JSON." }
Write-Host "PASS HTTP $($response.StatusCode)"
Write-Host "PASS request id $requestId"
Write-Host "PASS Spring Boot REST Web Service via embedded Tomcat"
