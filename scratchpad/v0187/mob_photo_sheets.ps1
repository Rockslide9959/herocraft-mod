# v0.18.7 dungeon mob photos: sorts MobPhotoHarness stills into <docs>/<dungeon>/, labels each dungeon's lineup
# (lineup_<dungeon>.txt = label|screen-x fraction) and builds a labelled contact sheet per dungeon
# (one row per mob: front / side / back).
#   powershell -File scratchpad/v0187/mob_photo_sheets.ps1 <shots dir> <docs out dir>
param([string]$shots, [string]$outRoot)
Add-Type -AssemblyName System.Drawing
$ErrorActionPreference = 'Stop'
New-Item -ItemType Directory -Force $outRoot | Out-Null

function Get-Title([string]$s) { ($s -split '_' | ForEach-Object { if ($_.Length) { $_.Substring(0,1).ToUpper() + $_.Substring(1) } }) -join ' ' }

$stills = Get-ChildItem $shots -Filter '*__*.png' | Sort-Object Name
$dungeons = $stills | ForEach-Object { ($_.Name -split '__')[0] } | Select-Object -Unique
foreach ($d in $dungeons) {
	$dir = Join-Path $outRoot $d
	New-Item -ItemType Directory -Force $dir | Out-Null
	$mine = $stills | Where-Object { $_.Name.StartsWith($d + '__') }
	foreach ($f in $mine) { Copy-Item $f.FullName (Join-Path $dir (($f.Name -split '__')[1])) -Force }

	# ---- lineup with labels under each mob
	$lp = Join-Path $shots ('lineup_' + $d + '.png')
	$lt = Join-Path $shots ('lineup_' + $d + '.txt')
	if (Test-Path $lp) {
		$img = [System.Drawing.Image]::FromFile($lp)
		$labels = @(Get-Content $lt | Where-Object { $_ -match '\|' })
		$strip = 70
		$bmp = New-Object System.Drawing.Bitmap $img.Width, ($img.Height + $strip + 44)
		$g = [System.Drawing.Graphics]::FromImage($bmp)
		$g.SmoothingMode = 'AntiAlias'; $g.TextRenderingHint = 'AntiAliasGridFit'
		$g.Clear([System.Drawing.Color]::FromArgb(34, 34, 38))
		$g.DrawImage($img, 0, 44, $img.Width, $img.Height)
		$tf = New-Object System.Drawing.Font 'Segoe UI', 18, ([System.Drawing.FontStyle]::Bold)
		$g.DrawString((Get-Title $d) + ' - lineup (front)', $tf, [System.Drawing.Brushes]::White, 10, 8)
		$n = [Math]::Max(1, $labels.Count)
		$cell = [Math]::Min(200, $img.Width / $n)
		$size = if ($cell -lt 120) { 9 } else { 11 }
		$f2 = New-Object System.Drawing.Font 'Segoe UI', $size
		$sf = New-Object System.Drawing.StringFormat; $sf.Alignment = 'Center'
		foreach ($l in $labels) {
			$p = $l.Split('|'); $x = [double]::Parse($p[1], [Globalization.CultureInfo]::InvariantCulture) * $img.Width
			$rect = New-Object System.Drawing.RectangleF ([float]($x - $cell / 2)), ([float]($img.Height + 48)), ([float]$cell), ([float]($strip - 4))
			$g.DrawString($p[0], $f2, [System.Drawing.Brushes]::White, $rect, $sf)
			$g.DrawLine([System.Drawing.Pens]::Gray, [float]$x, [float]($img.Height + 44), [float]$x, [float]($img.Height + 50))
		}
		$bmp.Save((Join-Path $dir '00_lineup.png'), [System.Drawing.Imaging.ImageFormat]::Png)
		$g.Dispose(); $bmp.Dispose(); $img.Dispose()
	}

	# ---- contact sheet: one row per mob (front / side / back), label above the row
	$groups = $mine | Group-Object { ($_.BaseName -split '__')[1] -replace '_(front|side|back)$', '' } | Sort-Object Name
	$cw = 360; $ch = 270; $lab = 30; $pad = 6; $head = 48
	$W = 3 * $cw + 4 * $pad
	$H = $head + $groups.Count * ($ch + $lab + $pad) + $pad
	$sheet = New-Object System.Drawing.Bitmap $W, $H
	$g = [System.Drawing.Graphics]::FromImage($sheet)
	$g.SmoothingMode = 'AntiAlias'; $g.TextRenderingHint = 'AntiAliasGridFit'; $g.InterpolationMode = 'HighQualityBicubic'
	$g.Clear([System.Drawing.Color]::FromArgb(34, 34, 38))
	$tf = New-Object System.Drawing.Font 'Segoe UI', 18, ([System.Drawing.FontStyle]::Bold)
	$lf = New-Object System.Drawing.Font 'Segoe UI', 12, ([System.Drawing.FontStyle]::Bold)
	$vf = New-Object System.Drawing.Font 'Segoe UI', 9
	$g.DrawString((Get-Title $d) + ' - every mob, front / side / back', $tf, [System.Drawing.Brushes]::White, 10, 8)
	$y = $head
	foreach ($grp in $groups) {
		$name = ($grp.Name -replace '^\d+_', '')
		$g.DrawString((Get-Title $name), $lf, [System.Drawing.Brushes]::White, $pad, $y + 4)
		$i = 0
		foreach ($v in 'front', 'side', 'back') {
			$file = $grp.Group | Where-Object { $_.BaseName.EndsWith('_' + $v) } | Select-Object -First 1
			$x = $pad + $i * ($cw + $pad)
			if ($file) {
				$im = [System.Drawing.Image]::FromFile($file.FullName)
				$g.DrawImage($im, $x, $y + $lab, $cw, $ch)
				$im.Dispose()
				$g.DrawString($v, $vf, [System.Drawing.Brushes]::Black, $x + 4, $y + $lab + 3)
			}
			$i++
		}
		$y += $ch + $lab + $pad
	}
	$sheet.Save((Join-Path $dir '00_contact_sheet.png'), [System.Drawing.Imaging.ImageFormat]::Png)
	$g.Dispose(); $sheet.Dispose()
	Write-Output ("{0}: {1} stills, {2} mobs" -f $d, $mine.Count, $groups.Count)
}
