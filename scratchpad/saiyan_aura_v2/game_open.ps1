# exit 9 when the user's own Minecraft is open (other sessions' dev test clients don't count)
$g = Get-CimInstance Win32_Process -Filter "name='javaw.exe' or name='java.exe'" | Where-Object {
	$_.CommandLine -match 'KnotClient|net\.minecraft\.client\.main|curseforge' -and $_.CommandLine -notmatch 'fabric\.dli|devlaunchinjector'
}
if ($g) { exit 9 }
exit 0
