// v0.18.8 Dino Charge: MegazordCamHarness output -> docs/screenshots/v0.18.8/megazord_camera: stills, and each clip as an MP4 + 16-frame sheet (never a GIF).
// node scratchpad/megazord_cam_film_v0188.js <harness out dir> [out dir]   (from the checkout root)
const fs = require('fs'), path = require('path'), { execFileSync } = require('child_process');
const FF = 'C:/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe';
const src = process.argv[2], root = process.cwd();
const out = process.argv[3] ? path.resolve(process.argv[3]) : path.join(root, 'docs', 'screenshots', 'v0.18.8', 'megazord_camera'); // v0.18.8: optional 2nd arg = out dir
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
	execFileSync(FF, ['-y', '-loglevel', 'error', '-framerate', '10', '-i', path.join(tmp, '%04d.png'), '-vf', 'scale=960:-2', '-c:v', 'libx264', '-crf', '20',
		'-pix_fmt', 'yuv420p', path.join(out, dir + '.mp4')]);
	fs.rmSync(tmp, { recursive: true, force: true });
	console.log(dir, frames.length);
}
console.log('done', out);
