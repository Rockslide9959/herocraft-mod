# v0.18.7 retexture: before/after per dungeon from two mob_photo_sheets.ps1 outputs.
#   powershell -File scratchpad/v0187/skin_before_after.ps1 <before dir> <after dir>
# Writes into each <after>/<dungeon>/: 00_before_after_lineup.png (before above after) and 00_before_after.png
# (one row per re-skinned mob: before front | after front | after side | after back). Unchanged bodies are skipped.
param([string]$before, [string]$after)
Add-Type -AssemblyName System.Drawing
$skip = 'sentry_eye|charybdis|bone_leviathan|doctor_benthos|coral_guardian|\\\d+_mephisto|kal_vorr|ghost_galleon_wreck\\\d+_drowned_sailor'
function Get-Title([string]$s) { ($s -split '_' | ForEach-Object { if ($_.Length) { $_.Substring(0,1).ToUpper() + $_.Substring(1) } }) -join ' ' }
$white = [System.Drawing.Brushes]::White
foreach ($d in Get-ChildItem $after -Directory) {
	$bd = Join-Path $before $d.Name
	if (-not (Test-Path $bd)) { continue }
	# lineups stacked
	$a = [System.Drawing.Image]::FromFile((Join-Path $d.FullName '00_lineup.png'))
	$b = [System.Drawing.Image]::FromFile((Join-Path $bd '00_lineup.png'))
	$bmp = New-Object System.Drawing.Bitmap ([Math]::Max($a.Width, $b.Width)), ($a.Height + $b.Height + 8)
	$g = [System.Drawing.Graphics]::FromImage($bmp); $g.Clear([System.Drawing.Color]::FromArgb(34, 34, 38))
	$g.DrawImage($b, 0, 0, $b.Width, $b.Height); $g.DrawImage($a, 0, $b.Height + 8, $a.Width, $a.Height)
	$f = New-Object System.Drawing.Font 'Segoe UI', 18, ([System.Drawing.FontStyle]::Bold)
	$g.FillRectangle([System.Drawing.Brushes]::DarkRed, 1300, 6, 290, 32); $g.DrawString('BEFORE', $f, $white, 1310, 6)
	$g.FillRectangle([System.Drawing.Brushes]::DarkGreen, 1300, $b.Height + 14, 290, 32); $g.DrawString('AFTER (new skins)', $f, $white, 1310, $b.Height + 14)
	$bmp.Save((Join-Path $d.FullName '00_before_after_lineup.png'), [System.Drawing.Imaging.ImageFormat]::Png)
	$g.Dispose(); $bmp.Dispose(); $a.Dispose(); $b.Dispose()
	# per-mob rows
	$fronts = Get-ChildItem $d.FullName -Filter '*_front.png' | Where-Object { -not (($d.Name + '\' + $_.Name) -match $skip) } | Sort-Object Name
	if (-not $fronts) { continue }
	$cw = 300; $ch = 225; $lab = 28; $pad = 6; $head = 70
	$W = 4 * $cw + 5 * $pad; $H = $head + $fronts.Count * ($ch + $lab + $pad)
	$sheet = New-Object System.Drawing.Bitmap $W, $H
	$g = [System.Drawing.Graphics]::FromImage($sheet); $g.Clear([System.Drawing.Color]::FromArgb(34, 34, 38)); $g.InterpolationMode = 'HighQualityBicubic'
	$tf = New-Object System.Drawing.Font 'Segoe UI', 17, ([System.Drawing.FontStyle]::Bold)
	$lf = New-Object System.Drawing.Font 'Segoe UI', 11, ([System.Drawing.FontStyle]::Bold)
	$g.DrawString((Get-Title $d.Name) + ' - before / after', $tf, $white, 10, 6)
	$hdr = 'BEFORE front', 'AFTER front', 'AFTER side', 'AFTER back'
	for ($i = 0; $i -lt 4; $i++) { $g.DrawString($hdr[$i], $lf, $(if ($i -eq 0) { [System.Drawing.Brushes]::Salmon } else { [System.Drawing.Brushes]::LightGreen }), $pad + $i * ($cw + $pad), 42) }
	$y = $head
	foreach ($fr in $fronts) {
		$base = $fr.Name -replace '_front\.png$', ''
		$g.DrawString((Get-Title ($base -replace '^\d+_', '')), $lf, $white, $pad, $y + 4)
		$cells = (Join-Path $bd ($base + '_front.png')), $fr.FullName, (Join-Path $d.FullName ($base + '_side.png')), (Join-Path $d.FullName ($base + '_back.png'))
		for ($i = 0; $i -lt 4; $i++) {
			if (Test-Path $cells[$i]) { $im = [System.Drawing.Image]::FromFile($cells[$i]); $g.DrawImage($im, $pad + $i * ($cw + $pad), $y + $lab, $cw, $ch); $im.Dispose() }
		}
		$y += $ch + $lab + $pad
	}
	$sheet.Save((Join-Path $d.FullName '00_before_after.png'), [System.Drawing.Imaging.ImageFormat]::Png)
	$g.Dispose(); $sheet.Dispose()
	Write-Output ("{0}: {1} re-skinned" -f $d.Name, $fronts.Count)
}
