[CmdletBinding()]
param([string]$IdeaConfigDirectory = (Join-Path $env:APPDATA 'JetBrains\IntelliJIdea2025.3'))

$ErrorActionPreference = 'Stop'
if (-not (Test-Path -LiteralPath $IdeaConfigDirectory)) { throw 'Set -IdeaConfigDirectory to your existing IntelliJ configuration directory.' }
$toolsDirectory = Join-Path $IdeaConfigDirectory 'tools'
New-Item -ItemType Directory -Path $toolsDirectory -Force | Out-Null
$target = Join-Path $toolsDirectory 'MES Quality Exercises.xml'
$xml = @'
<toolSet name="MES Quality Exercises">
  <tool name="Alibaba P3C and SpotBugs" description="Scan production Java code with official Alibaba P3C and SpotBugs engines" showInMainMenu="true" showInEditor="true" showInProject="true" showInSearchPopup="true" disabled="false" useConsole="true" showConsoleOnStdOut="true" showConsoleOnStdErr="true" synchronizeAfterRun="true">
    <exec>
      <option name="COMMAND" value="powershell.exe" />
      <option name="PARAMETERS" value="-NoProfile -ExecutionPolicy Bypass -File &quot;$ProjectFileDir$\scripts\quality\Invoke-StaticChecks.ps1&quot;" />
      <option name="WORKING_DIRECTORY" value="$ProjectFileDir$" />
    </exec>
  </tool>
</toolSet>
'@
if (Test-Path -LiteralPath $target) {
    Copy-Item -LiteralPath $target -Destination ($target + '.' + (Get-Date -Format 'yyyyMMddHHmmss') + '.bak')
}
[System.IO.File]::WriteAllText($target, $xml, [System.Text.UTF8Encoding]::new($false))
Write-Output "Configured IDEA Tools > External Tools > MES Quality Exercises: $target"
Write-Output 'If IDEA is open, restart it when convenient to load the new tool set.'
