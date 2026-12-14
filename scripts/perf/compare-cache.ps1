[CmdletBinding()]
param([string]$BaseUrl='http://localhost:18082',[Parameter(Mandatory=$true)][string]$Token,[Parameter(Mandatory=$true)][long]$ItemId,[string]$Service='backend-a',[int]$Requests=500,[string]$OutputDirectory='docs/evidence/cache')
$ErrorActionPreference='Stop'
if($Requests -lt 20){throw 'Requests must be at least 20'}
New-Item -ItemType Directory -Force -Path $OutputDirectory | Out-Null
$compose=@('compose','-f','docker-compose.yml','-f','docker-compose.training.yml','--profile','training')
$oldCacheSetting=[Environment]::GetEnvironmentVariable('TRAINING_MEMCACHED_ENABLED','Process')
function Set-Cache([bool]$Enabled){
  $env:TRAINING_MEMCACHED_ENABLED=if($Enabled){'true'}else{'false'}
  $dockerArgs=$compose+@('up','-d','--no-deps','--force-recreate',$Service); & docker @dockerArgs
  if($LASTEXITCODE -ne 0){throw 'Docker could not recreate the selected MES node'}
  $ready=$false; for($i=0;$i -lt 30;$i++){try{Invoke-RestMethod ($BaseUrl+'/admin/health') -TimeoutSec 3|Out-Null;$ready=$true;break}catch{Start-Sleep -Seconds 2}}
  if(-not $ready){throw 'MES health check timed out'}
}
function Clear-ItemCache {
  $dockerArgs=$compose+@('exec','-T',$Service,'java','-Dloader.main=com.bikeassembly.training.MemcachedCommandDemo','-cp','/app/app.jar','org.springframework.boot.loader.launch.PropertiesLauncher','delete-key','memcached','11211',('mes:item:'+ $ItemId))
  & docker @dockerArgs
  if($LASTEXITCODE -ne 0){throw 'Could not clear the selected item cache key'}
}
function Metric([string]$Name){
  $dockerArgs=$compose+@('exec','-T',$Service,'curl','-fsS','http://127.0.0.1:8091/actuator/prometheus');$metrics=& docker @dockerArgs
  if($LASTEXITCODE -ne 0){throw 'Metrics endpoint unavailable'}
  foreach($line in $metrics){if($line -match ('^'+[regex]::Escape($Name)+'(?:\{.*\})?\s+([0-9.eE+-]+)$')){return [double]$Matches[1]}};return 0.0
}
function Measure([string]$Phase){
  $q0=Metric 'training_sql_queries_total';$h0=Metric 'training_cache_hits_total';$m0=Metric 'training_cache_misses_total';$rows=[System.Collections.Generic.List[object]]::new()
  for($i=1;$i -le $Requests;$i++){$watch=[Diagnostics.Stopwatch]::StartNew();try{$r=Invoke-WebRequest ($BaseUrl+'/admin/base-item/'+$ItemId) -Headers @{token=$Token;'X-Request-Id'=($Phase+'-'+$i)} -TimeoutSec 30;$status=[int]$r.StatusCode}catch{$status=0};$watch.Stop();$rows.Add([pscustomobject]@{phase=$Phase;sequence=$i;status=$status;elapsed_ms=[math]::Round($watch.Elapsed.TotalMilliseconds,3)})}
  $q1=Metric 'training_sql_queries_total';$h1=Metric 'training_cache_hits_total';$m1=Metric 'training_cache_misses_total';$rows|Export-Csv -NoTypeInformation -Encoding utf8 (Join-Path $OutputDirectory ($Phase+'.csv'));$sorted=@($rows|ForEach-Object elapsed_ms|Sort-Object);$hit=$h1-$h0;$miss=$m1-$m0
  [pscustomobject]@{phase=$Phase;requests=$Requests;success=@($rows|Where-Object status -eq 200).Count;average_ms=[math]::Round(($sorted|Measure-Object -Average).Average,3);p95_ms=$sorted[[math]::Min($sorted.Count-1,[math]::Ceiling($sorted.Count*.95)-1)];sql_queries=$q1-$q0;cache_hits=$hit;cache_misses=$miss;hit_rate_pct=if($hit+$miss){[math]::Round(100*$hit/($hit+$miss),2)}else{0}}
}
try{Set-Cache $false;$off=Measure 'uncached';Set-Cache $true;Clear-ItemCache;$on=Measure 'cached';$result=[pscustomobject]@{captured_at=(Get-Date).ToString('o');item_id=$ItemId;service=$Service;uncached=$off;cached=$on};$result|ConvertTo-Json -Depth 4|Set-Content -Encoding utf8 (Join-Path $OutputDirectory 'comparison.json');$result|Format-List}finally{try{Set-Cache $true}catch{Write-Warning 'Could not restore the selected MES node to cached mode.'};if($null -eq $oldCacheSetting){Remove-Item Env:TRAINING_MEMCACHED_ENABLED -ErrorAction SilentlyContinue}else{$env:TRAINING_MEMCACHED_ENABLED=$oldCacheSetting};Write-Host 'Compose cache environment setting restored.'}
