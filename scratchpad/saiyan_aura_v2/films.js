// v0.18.2: run/saiyanlooks_out film_* -> docs/screenshots/v0.18.2/saiyan_looks: an MP4 at game speed (20 fps) and a 16-frame sheet each. Never a GIF.
const fs = require('fs'), path = require('path'), { execFileSync } = require('child_process');
const FF = 'C:/Users/ethan/AppData/Local/CapCut/Apps/9.5.0.4050/ffmpeg.exe';
const base = 'run/saiyanlooks_out/screenshots', out = 'docs/screenshots/v0.18.2/saiyan_looks';
fs.mkdirSync(out, { recursive: true });
for (const dir of fs.readdirSync(base).filter(d => d.startsWith('film_'))) {
	const d = path.join(base, dir), name = dir.slice(5);
	const frames = fs.readdirSync(d).filter(f => /^f\d+\.png$/.test(f) && fs.readFileSync(path.join(d, f)).subarray(-8, -4).toString() === 'IEND').sort();
	if (frames.length < 16) { console.log('short', name); continue; }
	const pick = Array.from({ length: 16 }, (_, i) => path.join(d, frames[Math.round(i * (frames.length - 1) / 15)]));
	execFileSync('node', ['scratchpad/contact_sheet.js', path.join(out, name + '_sheet.png'), '4', '0.5', ...pick]);
	frames.forEach((f, i) => fs.copyFileSync(path.join(d, f), path.join(d, 's' + String(i).padStart(4, '0') + '.png')));
	execFileSync(FF, ['-y', '-loglevel', 'error', '-framerate', '20', '-i', path.join(d, 's%04d.png'), '-vf', 'scale=960:-2', '-c:v', 'h264_mf', '-b:v', '6M', '-pix_fmt', 'yuv420p', path.join(out, name + '.mp4')]);
	console.log(name, frames.length);
}
