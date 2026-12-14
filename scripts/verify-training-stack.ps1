[CmdletBinding()]
param(
    [string]$ComposeFile = "docker-compose.yml",
    [string]$TrainingFile = "docker-compose.training.yml",
    [string]$BaseUrl = "http://localhost:18081",
    [string]$Token = "",
    [switch]$SkipDockerStart
)

$ErrorActionPreference = "Stop"
$compose = @("compose", "-f", $ComposeFile, "-f", $TrainingFile, "--profile", "training")

function Invoke-Docker([string[]]$Arguments) {
    & docker @Arguments
    if ($LASTEXITCODE -ne 0) { throw "Docker command failed: docker $($Arguments -join ' ')" }
}

try {
    docker version *> $null
    if ($LASTEXITCODE -ne 0) { throw "Docker Desktop is unavailable; container verification is NOT_EXECUTED." }

    if (-not $SkipDockerStart) {
        $upArgs = $compose + @("up", "-d")
        Invoke-Docker $upArgs
    }

    $psArgs = $compose + @("ps", "--services")
    $services = (& docker @psArgs)
    if ($LASTEXITCODE -ne 0) { throw "Unable to read training service list." }
    $required = @("mysql", "mysql-replica", "rabbitmq", "redis", "memcached", "minio", "backend-a", "backend-b", "backend-c", "reporting-service", "web")
    foreach ($name in $required) {
        if ($services -notcontains $name) { throw "Training topology is missing service: $name" }
    }

    $health = Invoke-RestMethod -Uri "$BaseUrl/admin/health" -Method Get -Headers $(if ($Token) { @{token=$Token} } else { @{} })
    if (-not $health) { throw "Health endpoint returned no content." }
    Write-Host "PASS health endpoint reachable"

    foreach ($algo in @("round-robin", "least-connections", "ip-hash")) {
        Write-Host "INFO $algo requires selecting the matching Nginx config and recreating web."
    }

    $rmiArgs = $compose + @("exec", "-T", "backend-a", "java", "-Dloader.main=com.bikeassembly.rmi.WorkOrderRmiClient", "-cp", "/app/app.jar", "org.springframework.boot.loader.launch.PropertiesLauncher", "backend-a", "1199", "1")
    Invoke-Docker $rmiArgs
    Write-Host "PASS RMI client invocation"
    Write-Host "PASS training topology is running"
}
catch {
    Write-Error "NOT_EXECUTED or FAILED: $($_.Exception.Message)"
    exit 2
}
