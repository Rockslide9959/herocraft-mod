// v0.18.7 Sorting Station search + fetch: SorterFilmHarness output (run/sorterfilm_out) -> docs/screenshots/v0.18.7/sorter_search_fetch:
// the stills, each film as an MP4 (20 fps) + a 16-frame sheet.   node scratchpad/sorter_film_v0187.js   (from the checkout root)
const fs = require('fs');
const path = require('path');
const { execFileSync } = require('child_process');
const FF = 'C:/Users/ethan/AppData/Local/CapCut/Apps/9.5.0.4050/ffmpeg.exe';
const root = process.cwd();
const src = path.join(root, 'run', 'sorterfilm_out');
const out = path.join(root, 'docs', 'screenshots', 'v0.18.7', 'sorter_search_fetch');
fs.mkdirSync(out, { recursive: true });
for (const f of fs.readdirSync(path.join(src, 'screenshots')).filter(f => f.endsWith('.png'))) fs.copyFileSync(path.join(src, 'screenshots', f), path.join(out, f));
for (const [dir, name] of [['film_a', 'film_a_bot_fetches_16_iron'], ['film_b', 'film_b_bot_fetches_all_iron_two_chests']]) {
	const film = path.join(src, dir, 'screenshots');
	if (!fs.existsSync(film)) { console.log('no', dir); continue; }
	const frames = fs.readdirSync(film).filter(f => /^f\d{4}\.png$/.test(f)).sort();
	const pick = [];
	for (let i = 0; i < 16; i++) pick.push(path.join(film, frames[Math.round(i * (frames.length - 1) / 15)]));
	execFileSync('node', [path.join(root, 'scratchpad', 'contact_sheet.js'), path.join(out, name + '_sheet.png'), '4', '0.5', ...pick]);
	execFileSync(FF, ['-y', '-loglevel', 'error', '-framerate', '20', '-i', path.join(film, 'f%04d.png'), '-vf', 'scale=854:-2', '-c:v', 'h264_mf',
		'-b:v', '4M', '-pix_fmt', 'yuv420p', path.join(out, name + '.mp4')]);
	console.log(name, frames.length, 'frames');
}
console.log(fs.readdirSync(out));
