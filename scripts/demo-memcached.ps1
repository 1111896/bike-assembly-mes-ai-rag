[CmdletBinding()]
param([string]$Service = 'backend-a')
$ErrorActionPreference = 'Stop'
$compose = @('compose','-f','docker-compose.yml','-f','docker-compose.training.yml','--profile','training')
& docker @compose exec -T $Service java '-Dloader.main=com.bikeassembly.training.MemcachedCommandDemo' -cp /app/app.jar org.springframework.boot.loader.launch.PropertiesLauncher memcached 11211
if ($LASTEXITCODE -ne 0) { throw 'Memcached command demo failed. Confirm the selected MES node and Memcached are healthy.' }
