// v0.18.11 Asta: AstaFilmHarness output -> docs/screenshots/v0.18.7/asta: stills, and each clip as an MP4 + 16-frame sheet (never a GIF).
// node scratchpad/antman_film_v01811.js <harness out dir>   (from the checkout root)
const fs = require('fs'), path = require('path'), { execFileSync } = require('child_process');
const FF = 'C:/Users/ethan/AppData/Local/CapCut/Apps/9.5.0.4050/ffmpeg.exe';
const src = process.argv[2], root = process.cwd();
const out = path.join(root, 'docs', 'screenshots', 'v0.18.11', 'ant_man');
const CS = path.join(root, 'scratchpad', 'contact_sheet.js');
fs.mkdirSync(out, { recursive: true });
for (const f of fs.readdirSync(path.join(src, 'screenshots')).filter(f => f.endsWith('.png'))) fs.copyFileSync(path.join(src, 'screenshots', f), path.join(out, f));
for (const dir of fs.readdirSync(src).filter(d => d !== 'screenshots')) {
	const film = path.join(src, dir, 'screenshots');
	if (!fs.existsSync(film)) continue;
	const frames = fs.readdirSync(film).filter(f => /^f\d{4}\.png$/.test(f) && fs.readFileSync(path.join(film, f)).subarray(-8, -4).toString() === 'IEND').sort();
	if (frames.length < 4) continue;
	const pick = [];
	for (let i = 0; i < 16; i++) pick.push(path.join(film, frames[Math.round(i * (frames.length - 1) / 15)]));
	execFileSync('node', [CS, path.join(out, dir + '_sheet.png'), '4', '0.5', ...pick]);
	const tmp = path.join(film, '_seq');
	fs.rmSync(tmp, { recursive: true, force: true }); fs.mkdirSync(tmp);
	frames.forEach((f, i) => fs.copyFileSync(path.join(film, f), path.join(tmp, String(i).padStart(4, '0') + '.png')));
	execFileSync(FF, ['-y', '-loglevel', 'error', '-framerate', '30', '-i', path.join(tmp, '%04d.png'), '-vf', 'scale=960:-2', '-c:v', 'h264_mf', '-b:v', '4M',
		'-pix_fmt', 'yuv420p', path.join(out, dir + '.mp4')]);
	fs.rmSync(tmp, { recursive: true, force: true });
	console.log(dir, frames.length);
}
// the shrink next to the films: three movie frames over three of ours, same size
const refs = ['lab_afterimage_a', 'lab_afterimage_b', 'bath_shrink_38s'].map(n => {
	const o = path.join(src, n + '.png');
	execFileSync(FF, ['-y', '-loglevel', 'error', '-i', path.join(root, 'scratchpad', 'antman_refs', n + '.jpg'), '-vf', 'scale=854:480', '-pix_fmt', 'rgba', o]);
	return o;
});
const ours = ['shrink_mid', 'leap_trail', 'regrow_mid'].map(n => path.join(out, n + '.png')).filter(f => fs.existsSync(f));
if (ours.length === 3) execFileSync('node', [CS, path.join(out, 'shrink_vs_movie.png'), '3', '0.6', ...refs, ...ours]);
console.log('done', out);
