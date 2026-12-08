# v0.18.2 Gambit: waits (up to 60 min) until no other test client and no Minecraft of the user's is open, then runs the film client once.
param([string]$Segments = "")
Set-Location (Join-Path $PSScriptRoot "..\..")
function Busy {
	@(Get-CimInstance Win32_Process -Filter "Name='java.exe' or Name='javaw.exe'" | Where-Object { $_.Name -eq 'javaw.exe' -or $_.CommandLine -match 'KnotClient|dev\.launch' -and $_.CommandLine -notmatch 'gametest' }).Count -gt 0
}
$until = (Get-Date).AddMinutes(60)
$quiet = 0
while ($quiet -lt 3) {
	if ((Get-Date) -gt $until) { "GAVE UP: a client is still open"; exit 2 }
	if (Busy) { $quiet = 0 } else { $quiet++ }
	Start-Sleep -Seconds 7
}
Set-Content -Path run\gambit.flag -Value "gambit_out`n$Segments" -Encoding ascii
node scratchpad\low_graphics_options.js run\options.txt
& (Join-Path (Get-Location) "gradlew.bat") runClient --console=plain *> run/gambit_client.log
Select-String -Path run\gambit_client.log -Pattern "HARNESS|Mixin apply|InvalidInjection|Exception|error:|BUILD" | Select-Object -First 60 | ForEach-Object { $_.Line.Substring(0, [Math]::Min(260, $_.Line.Length)) }
