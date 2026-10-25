[CmdletBinding()]
param([switch]$SkipTests)

$ErrorActionPreference = 'Stop'
$projectRoot = [System.IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..\..'))
$outputRoot = Join-Path $projectRoot 'target\quality'
$cacheRoot = Join-Path $projectRoot 'target\quality-tools'
New-Item -ItemType Directory -Path $outputRoot, $cacheRoot -Force | Out-Null
$maven = if (Get-Command mvn.cmd -ErrorAction SilentlyContinue) {
    (Get-Command mvn.cmd).Source
} else {
    Join-Path $projectRoot 'mvnw.cmd'
}
$java = if ($env:JAVA_HOME -and (Test-Path (Join-Path $env:JAVA_HOME 'bin\java.exe'))) {
    Join-Path $env:JAVA_HOME 'bin\java.exe'
} else {
    (Get-Command java.exe).Source
}
function Invoke-Maven([string[]]$Arguments) {
    & $script:maven @Arguments
    if ($LASTEXITCODE -ne 0) { throw "Maven failed with exit code $LASTEXITCODE" }
}

Push-Location $projectRoot
try {
    if (-not $SkipTests) {
        Invoke-Maven -Arguments @('-B', '-Pquality-unit', 'test')
    }
    $suitePath = Join-Path $projectRoot 'bike-assembly-server\target\surefire-reports\TEST-com.bikeassembly.ai.AiAnalysisServiceTest.xml'
    if (-not (Test-Path -LiteralPath $suitePath)) {
        throw 'Run mvn -Pquality-unit verify before using -SkipTests.'
    }
    [xml]$suite = [System.IO.File]::ReadAllText($suitePath)
    $classpath = @($suite.testsuite.properties.property | Where-Object name -eq 'java.class.path')[0].value
    if (-not $classpath) { throw 'The compiled dependency classpath was not found in the Surefire report.' }
    $auxPath = Join-Path $outputRoot 'auxclasspath.txt'
    [System.IO.File]::WriteAllLines($auxPath, [string[]]($classpath -split ';'), [System.Text.UTF8Encoding]::new($false))

    $pmdLibs = Join-Path $cacheRoot 'pmd'
    Invoke-Maven -Arguments @('-B', '-f', (Join-Path $PSScriptRoot 'pmd-tools-pom.xml'),
        'org.apache.maven.plugins:maven-dependency-plugin:3.6.1:copy-dependencies', "-DoutputDirectory=$pmdLibs")
    $modules = @('bike-assembly-common', 'bike-assembly-pojo', 'bike-assembly-server')
    $sourceFolders = @($modules | ForEach-Object { Join-Path $projectRoot "$_\src\main\java" })
    $classes = @($modules | ForEach-Object { Join-Path $projectRoot "$_\target\classes" })
    $rules = @('comment','concurrent','constant','exception','flowcontrol','naming','oop','orm','other','set') |
        ForEach-Object { "rulesets/java/ali-$_.xml" }
    try {
        $ErrorActionPreference = 'Continue'
        & $java -cp "$pmdLibs\*" net.sourceforge.pmd.PMD -d ($sourceFolders -join ',') `
            -R ($rules -join ',') -language java -version 17 -no-cache -f xml `
            -r (Join-Path $outputRoot 'p3c.xml') 2> (Join-Path $outputRoot 'p3c.log')
        $engineExit = $LASTEXITCODE
    } finally { $ErrorActionPreference = 'Stop' }
    if ($engineExit -notin @(0,4)) { throw "P3C failed with exit code $engineExit" }

    $spotbugsVersion = '4.9.8'
    $archive = Join-Path $cacheRoot "spotbugs-$spotbugsVersion.zip"
    $spotbugsHome = Join-Path $cacheRoot "spotbugs-$spotbugsVersion"
    $expectedSha1 = '09aa030096e3a69795538ab0adde81b9fc1bfd5c'
    if (-not (Test-Path -LiteralPath $archive)) {
        $url = "https://repo.maven.apache.org/maven2/com/github/spotbugs/spotbugs/$spotbugsVersion/spotbugs-$spotbugsVersion.zip"
        & curl.exe --fail --location --retry 3 --retry-all-errors $url --output $archive
        if ($LASTEXITCODE -ne 0) { throw 'SpotBugs download failed.' }
    }
    if ((Get-FileHash -LiteralPath $archive -Algorithm SHA1).Hash.ToLowerInvariant() -ne $expectedSha1) {
        throw 'SpotBugs archive does not match the pinned official Maven Central checksum.'
    }
    if (-not (Test-Path -LiteralPath (Join-Path $spotbugsHome 'lib\spotbugs.jar'))) {
        Expand-Archive -LiteralPath $archive -DestinationPath $cacheRoot -Force
    }
    try {
        $ErrorActionPreference = 'Continue'
        & $java -jar (Join-Path $spotbugsHome 'lib\spotbugs.jar') -textui -effort:max -low `
            -auxclasspathFromFile $auxPath -xml:withMessages `
            -output (Join-Path $outputRoot 'spotbugs.xml') @classes 2> (Join-Path $outputRoot 'spotbugs.log')
        $engineExit = $LASTEXITCODE
    } finally { $ErrorActionPreference = 'Stop' }
    if ($engineExit -ne 0) { throw "SpotBugs failed with exit code $engineExit" }

    [xml]$pmdResult = [System.IO.File]::ReadAllText((Join-Path $outputRoot 'p3c.xml'))
    [xml]$spotResult = [System.IO.File]::ReadAllText((Join-Path $outputRoot 'spotbugs.xml'))
    $summary = [ordered]@{
        generatedAt = (Get-Date -Format o)
        sourceFiles = @($sourceFolders | ForEach-Object { Get-ChildItem -LiteralPath $_ -Filter '*.java' -Recurse }).Count
        p3cViolations = @($pmdResult.SelectNodes("//*[local-name()='violation']")).Count
        p3cErrors = @($pmdResult.SelectNodes("//*[local-name()='error']")).Count
        spotbugsViolations = @($spotResult.BugCollection.BugInstance).Count
        spotbugsErrors = [int]$spotResult.BugCollection.Errors.errors
        spotbugsMissingClasses = [int]$spotResult.BugCollection.Errors.missingClasses
    }
    $summary | ConvertTo-Json | Set-Content -LiteralPath (Join-Path $outputRoot 'summary.json') -Encoding UTF8
    if ($summary.p3cErrors -or $summary.spotbugsErrors -or $summary.spotbugsMissingClasses) {
        throw 'The scan is incomplete. Inspect target/quality logs and summary.json.'
    }
    $summary | Format-List
} finally {
    Pop-Location
}
