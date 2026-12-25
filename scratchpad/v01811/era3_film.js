// v0.18.11 Era III: EraThreeFilmHarness output -> docs/screenshots/v0.18.7/asta: stills, and each clip as an MP4 + 16-frame sheet (never a GIF).
// node scratchpad/v01811/era3_film.js <harness out dir>   (from the checkout root)
const fs = require('fs'), path = require('path'), { execFileSync } = require('child_process');
const FF = 'C:/Users/ethan/AppData/Local/CapCut/Apps/9.5.0.4050/ffmpeg.exe';
const src = process.argv[2], root = process.cwd();
const out = path.join(root, 'docs', 'screenshots', 'v0.18.11', 'iron_man_sentry_age', process.argv[3] || '');
const FPS = process.argv[4] || '20', WIDTH = process.argv[5] || '960'; // slow motion: 60 1280
const BOTH = +process.argv[6] || 0; // frames filmed N times too fast for FPS: <clip>.mp4 at normal speed (every Nth) and <clip>_slow.mp4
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
	for (const [name, step] of BOTH ? [['', BOTH], ['_slow', 1]] : [['', 1]]) {
		const tmp = path.join(film, '_seq');
		fs.rmSync(tmp, { recursive: true, force: true }); fs.mkdirSync(tmp);
		frames.filter((f, i) => i % step === 0).forEach((f, i) => fs.linkSync(path.join(film, f), path.join(tmp, String(i).padStart(4, '0') + '.png')));
		execFileSync(FF, ['-y', '-loglevel', 'error', '-framerate', FPS, '-i', path.join(tmp, '%04d.png'), '-vf', 'scale=' + WIDTH + ':-2', '-c:v', 'h264_mf', '-b:v', FPS === '20' ? '4M' : '10M',
			'-pix_fmt', 'yuv420p', path.join(out, dir + name + '.mp4')]);
		fs.rmSync(tmp, { recursive: true, force: true });
	}
	console.log(dir, frames.length);
}
console.log('done', out);
