// v0.18.3 Tusk Infinite Rotation: TuskFinaleFilmHarness output (run/tuskfin_out) -> docs/screenshots/v0.18.3/tusk_infinite_rotation:
// the stills, and per film (side, victim, caster, curse) an MP4 at 20 fps + a 16-frame sheet.   node scratchpad/tusk_finale_film_v0183.js
const fs = require('fs');
const path = require('path');
const { execFileSync } = require('child_process');
const FF = 'C:/Users/ethan/AppData/Local/CapCut/Apps/9.5.0.4050/ffmpeg.exe';
const root = process.cwd();
const src = path.join(root, 'run', 'tuskfin_out');
const out = path.join(root, 'docs', 'screenshots', 'v0.18.3', 'tusk_infinite_rotation');
fs.mkdirSync(out, { recursive: true });
for (const f of fs.readdirSync(path.join(src, 'screenshots')).filter(f => f.endsWith('.png'))) fs.copyFileSync(path.join(src, 'screenshots', f), path.join(out, f));
for (const name of ['side', 'victim', 'caster', 'curse']) {
	const film = path.join(src, name, 'screenshots', 'screenshots');
	if (!fs.existsSync(film)) { console.log('no', name); continue; }
	const frames = fs.readdirSync(film).filter(f => /^f\d{3,}\.png$/.test(f)).sort();
	if (frames.length < 16) { console.log('short', name, frames.length); continue; }
	const pick = [];
	for (let i = 0; i < 16; i++) pick.push(path.join(film, frames[Math.round(i * (frames.length - 1) / 15)]));
	execFileSync('node', [path.join(root, 'scratchpad', 'contact_sheet.js'), path.join(out, name + '_sheet.png'), '4', '0.5', ...pick]);
	execFileSync(FF, ['-y', '-loglevel', 'error', '-framerate', '20', '-i', path.join(film, 'f%03d.png'), '-vf', 'scale=960:-2', '-c:v', 'h264_mf',
		'-b:v', '5M', '-pix_fmt', 'yuv420p', path.join(out, name + '.mp4')]);
	console.log(name, frames.length, 'frames');
}
