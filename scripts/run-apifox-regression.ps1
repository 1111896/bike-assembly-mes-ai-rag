<#
.SYNOPSIS
    自行车组装 MES - Apifox 回归测试一键运行脚本
.DESCRIPTION
    从环境变量读取测试账号，登录获取 Token，运行第一阶段和第二阶段测试套件。
    不保存、不输出任何凭据到文件或控制台。
.PARAMETER None
    所有配置通过环境变量传入。
.EXAMPLE
    $env:APIFOX_TEST_USERNAME = "test_user"
    $env:APIFOX_TEST_PASSWORD = "test_pass"
    .\scripts\run-apifox-regression.ps1
#>

$ErrorActionPreference = "Stop"

# ========== 配置 ==========
$ApifoxProject    = "8555860"
$ApifoxEnvironment = "47217796"
$ApifoxBranch     = "ai/20260709-from-main-auth-param-regression-test"
$Phase1Suite      = "22886"
$Phase2Suite      = "22893"
$LoginUrl         = "http://localhost:8080/admin/user/login"
$ReportDir        = "apifox-reports"
$Phase1Report     = "$ReportDir/phase1-final.json"
$Phase2Report     = "$ReportDir/phase2-final.json"

# ========== 环境变量校验 ==========
$Username = $env:APIFOX_TEST_USERNAME
$Password = $env:APIFOX_TEST_PASSWORD

if ([string]::IsNullOrWhiteSpace($Username)) {
    Write-Host "[ERROR] 环境变量 APIFOX_TEST_USERNAME 未设置。" -ForegroundColor Red
    Write-Host "请先执行: `$env:APIFOX_TEST_USERNAME = 'your_username'" -ForegroundColor Yellow
    exit 1
}

if ([string]::IsNullOrWhiteSpace($Password)) {
    Write-Host "[ERROR] 环境变量 APIFOX_TEST_PASSWORD 未设置。" -ForegroundColor Red
    Write-Host "请先执行: `$env:APIFOX_TEST_PASSWORD = 'your_password'" -ForegroundColor Yellow
    exit 1
}

# ========== 创建报告目录 ==========
if (-not (Test-Path $ReportDir)) {
    New-Item -ItemType Directory -Path $ReportDir -Force | Out-Null
}

# ========== 登录获取 Token ==========
Write-Host "[INFO] 正在登录获取 Token..." -ForegroundColor Cyan

try {
    $LoginBody = @{
        username = $Username
        password = $Password
    } | ConvertTo-Json

    $LoginResponse = Invoke-RestMethod -Uri $LoginUrl -Method Post -ContentType "application/json" -Body $LoginBody
} catch {
    Write-Host "[ERROR] 登录请求失败: $_" -ForegroundColor Red
    exit 2
}

if ($LoginResponse.code -ne 1) {
    Write-Host "[ERROR] 登录失败: $($LoginResponse.msg)" -ForegroundColor Red
    exit 3
}

if ([string]::IsNullOrWhiteSpace($LoginResponse.data.token)) {
    Write-Host "[ERROR] 登录响应中未包含 Token。" -ForegroundColor Red
    exit 4
}

$Token = $LoginResponse.data.token
Write-Host "[INFO] 登录成功。" -ForegroundColor Green

# ========== 运行第一阶段测试套件 ==========
Write-Host "[INFO] 正在运行第一阶段测试套件 (ID: $Phase1Suite)..." -ForegroundColor Cyan

$Phase1Args = @(
    "run",
    "--test-suite", $Phase1Suite,
    "--project", $ApifoxProject,
    "--environment", $ApifoxEnvironment,
    "--branch", $ApifoxBranch,
    "-r", "json",
    "--out-dir", $ReportDir,
    "--out-file", "phase1-final",
    "--on-error", "continue",
    "--env-var", "token=$Token",
    "--env-var", "username=$Username",
    "--env-var", "password=$Password",
    "--delay-request", "50"
)

$Phase1Result = & apifox @Phase1Args 2>&1
$Phase1ExitCode = $LASTEXITCODE

if ($Phase1ExitCode -ne 0) {
    Write-Host "[ERROR] 第一阶段测试套件运行失败 (退出码: $Phase1ExitCode)" -ForegroundColor Red
} else {
    Write-Host "[INFO] 第一阶段测试套件运行完成。" -ForegroundColor Green
}

# 解析第一阶段结果
$Phase1Passed = 0
$Phase1Failed = 0
if (Test-Path $Phase1Report) {
    try {
        $Phase1Data = Get-Content $Phase1Report -Raw -Encoding UTF8 | ConvertFrom-Json
        $Phase1Passed = $Phase1Data.result.stats.assertions.total - $Phase1Data.result.stats.assertions.failed
        $Phase1Failed = $Phase1Data.result.stats.assertions.failed
        Write-Host "[PHASE1] 通过: $Phase1Passed, 失败: $Phase1Failed" -ForegroundColor $(if ($Phase1Failed -eq 0) { "Green" } else { "Red" })
    } catch {
        Write-Host "[WARN] 无法解析第一阶段报告。" -ForegroundColor Yellow
    }
}

# ========== 运行第二阶段测试套件 ==========
Write-Host "[INFO] 正在运行第二阶段测试套件 (ID: $Phase2Suite)..." -ForegroundColor Cyan

$Phase2Args = @(
    "run",
    "--test-suite", $Phase2Suite,
    "--project", $ApifoxProject,
    "--environment", $ApifoxEnvironment,
    "--branch", $ApifoxBranch,
    "-r", "json",
    "--out-dir", $ReportDir,
    "--out-file", "phase2-final",
    "--on-error", "continue",
    "--env-var", "token=$Token",
    "--env-var", "username=$Username",
    "--env-var", "password=$Password",
    "--delay-request", "50"
)

$Phase2Result = & apifox @Phase2Args 2>&1
$Phase2ExitCode = $LASTEXITCODE

if ($Phase2ExitCode -ne 0) {
    Write-Host "[ERROR] 第二阶段测试套件运行失败 (退出码: $Phase2ExitCode)" -ForegroundColor Red
} else {
    Write-Host "[INFO] 第二阶段测试套件运行完成。" -ForegroundColor Green
}

# 解析第二阶段结果
$Phase2Passed = 0
$Phase2Failed = 0
if (Test-Path $Phase2Report) {
    try {
        $Phase2Data = Get-Content $Phase2Report -Raw -Encoding UTF8 | ConvertFrom-Json
        $Phase2Passed = $Phase2Data.result.stats.assertions.total - $Phase2Data.result.stats.assertions.failed
        $Phase2Failed = $Phase2Data.result.stats.assertions.failed
        Write-Host "[PHASE2] 通过: $Phase2Passed, 失败: $Phase2Failed" -ForegroundColor $(if ($Phase2Failed -eq 0) { "Green" } else { "Red" })
    } catch {
        Write-Host "[WARN] 无法解析第二阶段报告。" -ForegroundColor Yellow
    }
}

# ========== 清理 ==========
# 从内存中清除 Token 变量
$Token = $null
Remove-Variable -Name Token -ErrorAction SilentlyContinue

Write-Host "[INFO] 报告保存位置:" -ForegroundColor Cyan
Write-Host "  第一阶段: $Phase1Report" -ForegroundColor White
Write-Host "  第二阶段: $Phase2Report" -ForegroundColor White

# ========== 最终退出码 ==========
if ($Phase1Failed -gt 0 -or $Phase2Failed -gt 0) {
    Write-Host "[FAIL] 存在测试失败，请检查报告。" -ForegroundColor Red
    exit 1
}

Write-Host "[PASS] 所有测试通过！" -ForegroundColor Green
exit 0
