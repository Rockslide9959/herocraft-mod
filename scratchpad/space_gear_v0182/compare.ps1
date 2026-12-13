# v0.18.7: before | after side by side, labelled. powershell -File compare.ps1 <before.png> <after.png> <out.png>
param($b, $a, $o)
Add-Type -AssemblyName System.Drawing
$ib = [System.Drawing.Image]::FromFile($b); $ia = [System.Drawing.Image]::FromFile($a)
$bmp = New-Object System.Drawing.Bitmap ($ib.Width + $ia.Width + 6), ([Math]::Max($ib.Height, $ia.Height))
$g = [System.Drawing.Graphics]::FromImage($bmp); $g.Clear([System.Drawing.Color]::White)
$g.DrawImage($ib, 0, 0, $ib.Width, $ib.Height); $g.DrawImage($ia, $ib.Width + 6, 0, $ia.Width, $ia.Height)
$f = New-Object System.Drawing.Font 'Arial', 26, ([System.Drawing.FontStyle]::Bold)
$bg = New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(150, 0, 0, 0))
foreach ($p in @(@('BEFORE', 0), @('AFTER', ($ib.Width + 6)))) {
	$s = $g.MeasureString($p[0], $f); $g.FillRectangle($bg, $p[1] + 14, 12, $s.Width + 12, $s.Height + 4)
	$g.DrawString($p[0], $f, [System.Drawing.Brushes]::White, $p[1] + 20, 14)
}
$bmp.Save($o, [System.Drawing.Imaging.ImageFormat]::Png); $g.Dispose(); $bmp.Dispose(); $ib.Dispose(); $ia.Dispose()
