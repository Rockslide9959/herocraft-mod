# powershell -File sheet.ps1 -Dir <png dir> -Out <file.png> -Title "..." -Cols 4 -Items "file|label;file|label"
param([string]$Dir, [string]$Out, [string]$Title, [int]$Cols, [string]$Items)
Add-Type -AssemblyName System.Drawing
$list = $Items.Split(';'); $w = 300; $h = 400; $lab = 30; $top = 56
$rows = [math]::Ceiling($list.Count / $Cols)
$bmp = New-Object System.Drawing.Bitmap ($w * $Cols), ($top + ($h + $lab) * $rows)
$g = [System.Drawing.Graphics]::FromImage($bmp); $g.Clear([System.Drawing.Color]::FromArgb(24, 28, 33)); $g.TextRenderingHint = 'AntiAlias'
$g.DrawString($Title, ([System.Drawing.Font]::new('Segoe UI', [single]19, [System.Drawing.FontStyle]::Bold)), [System.Drawing.Brushes]::White, 12, 9)
$f = New-Object System.Drawing.Font 'Segoe UI', 12
for ($i = 0; $i -lt $list.Count; $i++) {
	$p = $list[$i].Split('|'); $x = ($i % $Cols) * $w; $y = $top + [math]::Floor($i / $Cols) * ($h + $lab)
	$im = [System.Drawing.Image]::FromFile((Join-Path $Dir ($p[0] + '.png'))); $g.DrawImage($im, $x, $y, $w, $h); $im.Dispose()
	$g.DrawString($p[1], $f, [System.Drawing.Brushes]::LightGray, $x + 8, $y + $h + 3)
}
$g.Dispose(); $bmp.Save($Out, [System.Drawing.Imaging.ImageFormat]::Png); $bmp.Dispose()
