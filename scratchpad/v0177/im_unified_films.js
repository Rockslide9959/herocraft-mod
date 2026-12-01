// v0.17.7 unified Iron Man kit: UnifiedKitFilmHarness output (run/imunified_out) -> docs/screenshots/v0177/im_unified: the stills, and
// every film_* as an MP4 (10 fps of game time, one frame every 2 ticks) + a 16-frame sheet. Never a GIF.
//   node scratchpad/v0177/im_unified_films.js      (from the checkout root)
const fs = require('fs');
const path = require('path');
const { execFileSync } = require('child_process');
const FF = 'C:/Users/ethan/AppData/Local/CapCut/Apps/9.5.0.4050/ffmpeg.exe';
const root = process.cwd();
const base = path.join(root, 'run', 'imunified_out');
const shots = path.join(base, 'screenshots');
const out = path.join(root, 'docs', 'screenshots', 'v0177', 'im_unified');
const CS = path.join(root, 'scratchpad', 'contact_sheet.js');
fs.mkdirSync(out, { recursive: true });
if (fs.existsSync(shots)) for (const f of fs.readdirSync(shots).filter(f => f.endsWith('.png'))) fs.copyFileSync(path.join(shots, f), path.join(out, f));
for (const dir of fs.readdirSync(base).filter(d => d.startsWith('film_'))) {
	const film = path.join(base, dir, 'screenshots');
	if (!fs.existsSync(film)) continue;
	const frames = fs.readdirSync(film).filter(f => /^f\d{3}\.png$/.test(f)
		&& fs.readFileSync(path.join(film, f)).subarray(-8, -4).toString() === 'IEND').sort();
	if (frames.length < 4) continue;
	const name = dir.replace(/^film_/, '');
	const pick = [];
	for (let i = 0; i < 16; i++) pick.push(path.join(film, frames[Math.round(i * (frames.length - 1) / 15)]));
	execFileSync('node', [CS, path.join(out, name + '_sheet.png'), '4', '0.5', ...pick]);
	const tmp = path.join(film, '_seq');
	fs.rmSync(tmp, { recursive: true, force: true });
	fs.mkdirSync(tmp);
	frames.forEach((f, i) => fs.copyFileSync(path.join(film, f), path.join(tmp, String(i).padStart(4, '0') + '.png')));
	execFileSync(FF, ['-y', '-loglevel', 'error', '-framerate', '10', '-i', path.join(tmp, '%04d.png'), '-vf', 'scale=960:-2', '-c:v', 'h264_mf', '-b:v', '4M',
		'-pix_fmt', 'yuv420p', path.join(out, name + '.mp4')]);
	fs.rmSync(tmp, { recursive: true, force: true });
}
console.log('done', out);
