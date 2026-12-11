// v0.18.5 Saiyan cutscenes: SaiyanCutsceneFilmHarness output -> docs/screenshots/v0.18.5/saiyan_cutscenes:
// an MP4 per cutscene (one frame a tick, 20 fps = real time) and a frame sheet with one frame per storyboard shot, in shot order.
//   node scratchpad/saiyan_cutscene_film_v0185.js <harness out dir>    (from the checkout root)
const fs = require('fs');
const path = require('path');
const { execFileSync } = require('child_process');
const FF = 'C:/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe';
const root = process.cwd();
const src = process.argv[2];
const out = path.join(root, 'docs', 'screenshots', 'v0.18.5', 'saiyan_cutscenes');
fs.mkdirSync(out, { recursive: true });
for (const f of fs.readdirSync(path.join(src, 'screenshots')).filter(f => f.endsWith('.png'))) fs.copyFileSync(path.join(src, 'screenshots', f), path.join(out, f));
// storyboard shot starts (SaiyanScenes) -> a frame a little into each shot
const SHOTS = {
	god: [[0, 50], [80, 60], [180, 50], [260, 90], [380, 40], [440, 90], [560, 40], [620, 60], [720, 50], [800, 70]],
	blue: [[0, 50], [80, 50], [160, 70], [260, 80], [380, 90], [500, 60], [580, 30], [640, 60], [720, 90], [840, 100]],
};
for (const name of ['god', 'blue']) {
	const dir = path.join(src, name, 'screenshots');
	const frames = fs.readdirSync(dir).filter(f => /^f\d{4}\.png$/.test(f)).sort();
	const pick = SHOTS[name].map(([s, d]) => path.join(dir, frames[Math.min(frames.length - 1, s + d)]));
	execFileSync('node', [path.join(root, 'scratchpad', 'contact_sheet.js'), path.join(out, name + '_shots_sheet.png'), '5', '0.5', ...pick]);
	execFileSync(FF, ['-y', '-loglevel', 'error', '-framerate', '20', '-i', path.join(dir, 'f%04d.png'), '-vf', 'scale=854:-2', '-c:v', 'libx264',
		'-crf', '23', '-preset', 'medium', '-pix_fmt', 'yuv420p', path.join(out, name + '_cutscene.mp4')]);
	console.log(name, frames.length, 'frames');
}
console.log(fs.readdirSync(out).join(', '));
