# v0.18.7 skin hunt: one review sheet per role folder of downloaded Skindex candidates (<id>.png raw skin + <id>_pv.png
# site preview). Each tile: the preview, the id, and WIDE/SLIM (slim = arm columns 54-55 transparent).
#   powershell -File scratchpad/v0187/skin_candidates_sheet.ps1 <download dir>
param([string]$root)
Add-Type -AssemblyName System.Drawing
foreach ($dir in Get-ChildItem $root -Directory) {
	$skins = Get-ChildItem $dir.FullName -Filter '*.png' | Where-Object { $_.BaseName -match '^\d+$' }
	$tiles = @()
	foreach ($s in $skins) {
		try { $raw = New-Object System.Drawing.Bitmap $s.FullName } catch { continue }
		if ($raw.Width -ne 64 -or $raw.Height -ne 64) { $raw.Dispose(); continue }
		$slim = ($raw.GetPixel(54, 25).A -eq 0 -and $raw.GetPixel(55, 25).A -eq 0)
		$raw.Dispose()
		$pv = Join-Path $dir.FullName ($s.BaseName + '_pv.png')
		if (Test-Path $pv) { $tiles += [pscustomobject]@{ id = $s.BaseName; pv = $pv; slim = $slim } }
	}
	if (-not $tiles) { continue }
	$cw = 180; $ch = 300; $cols = [Math]::Min(6, $tiles.Count)
	$rows = [Math]::Ceiling($tiles.Count / $cols)
	$bmp = New-Object System.Drawing.Bitmap ($cols * $cw), ($rows * ($ch + 22))
	$g = [System.Drawing.Graphics]::FromImage($bmp)
	$g.Clear([System.Drawing.Color]::FromArgb(60, 60, 64)); $g.InterpolationMode = 'NearestNeighbor'
	$f = New-Object System.Drawing.Font 'Segoe UI', 10, ([System.Drawing.FontStyle]::Bold)
	for ($i = 0; $i -lt $tiles.Count; $i++) {
		$t = $tiles[$i]; $x = ($i % $cols) * $cw; $y = [Math]::Floor($i / $cols) * ($ch + 22)
		try {
			$im = [System.Drawing.Image]::FromFile($t.pv)
			$sc = [Math]::Min($cw / $im.Width, $ch / $im.Height)
			$g.DrawImage($im, [float]($x + ($cw - $im.Width * $sc) / 2), [float]$y, [float]($im.Width * $sc), [float]($im.Height * $sc))
			$im.Dispose()
		} catch {}
		$brush = if ($t.slim) { [System.Drawing.Brushes]::Orange } else { [System.Drawing.Brushes]::White }
		$g.DrawString(($t.id + $(if ($t.slim) { ' SLIM' } else { ' wide' })), $f, $brush, $x + 4, $y + $ch + 2)
	}
	$bmp.Save((Join-Path $root ('_sheet_' + $dir.Name + '.png')), [System.Drawing.Imaging.ImageFormat]::Png)
	$g.Dispose(); $bmp.Dispose()
	Write-Output ("{0}: {1}" -f $dir.Name, $tiles.Count)
}
