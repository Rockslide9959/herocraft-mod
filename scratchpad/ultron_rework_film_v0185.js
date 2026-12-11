// v0.18.5 Ultron rework: UltronReworkFilmHarness output -> docs/screenshots/v0.18.5/ultron_rework: the stills, the whole film
// as an MP4 (lineup pan, drone bolts, sniper paint + bolt, drone chase) and a 20-frame sheet (5 per scene).
//   node scratchpad/ultron_rework_film_v0185.js <harness out dir>   (from the checkout root)
const fs = require('fs');
const path = require('path');
const { execFileSync } = require('child_process');
const FF = 'C:/Users/ethan/AppData/Local/CapCut/Apps/9.5.0.4050/ffmpeg.exe';
const root = process.cwd();
const src = process.argv[2];
const out = path.join(root, 'docs', 'screenshots', 'v0.18.5', 'ultron_rework');
fs.mkdirSync(out, { recursive: true });
for (const f of fs.readdirSync(path.join(src,'screenshots')).filter(f => f.endsWith('.png'))) fs.copyFileSync(path.join(src,'screenshots', f), path.join(out, f));
const film = path.join(src, 'film', 'screenshots');
const frames = fs.readdirSync(film).filter(f => /^f\d{3}\.png$/.test(f)).sort();
// scenes by frame number: pan 0-89, drones 90-229, sniper 230-329, chase 330-439
const scenes = [[0, 89], [90, 229], [230, 329], [330, Math.min(439, frames.length - 1)]];
const pick = [];
for (const [a, b] of scenes) for (let i = 0; i < 5; i++) {
	const n = Math.round(a + i * (b - a) / 4);
	if (n < frames.length) pick.push(path.join(film, frames[n]));
}
execFileSync('node', [path.join(root, 'scratchpad', 'contact_sheet.js'), path.join(out, 'ultron_rework_sheet.png'), '5', '0.5', ...pick]);
execFileSync(FF, ['-y', '-loglevel', 'error', '-framerate', '20', '-i', path.join(film, 'f%03d.png'), '-vf', 'scale=854:-2', '-c:v', 'h264_mf',
	'-b:v', '4M', '-pix_fmt', 'yuv420p', path.join(out, 'ultron_rework.mp4')]);
console.log(fs.readdirSync(out).length, 'files in', out, frames.length, 'frames');
