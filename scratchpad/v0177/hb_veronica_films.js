// v0.17.7 Veronica plate build: HulkbusterVeronicaHarness frames (run/screenshots/screenshots/vb_*) -> <take>.mp4 + frame sheets in
// docs/screenshots/v0177/hulkbuster_veronica/.   node scratchpad/v0177/hb_veronica_films.js   (from the checkout root)
const fs = require('fs');
const path = require('path');
const { execFileSync } = require('child_process');
const FF = 'C:/Users/ethan/AppData/Local/CapCut/Apps/9.5.0.4050/ffmpeg.exe';
const root = process.cwd();
const shots = path.join(root, 'run', 'screenshots', 'screenshots');
const out = path.join(root, 'docs', 'screenshots', 'v0177', 'hulkbuster_veronica');
fs.mkdirSync(out, { recursive: true });
const sheet = path.join(root, 'scratchpad', 'contact_sheet.js');

const films = {};
for (const f of fs.readdirSync(shots)) {
	const m = /^vb_(.+)_(\d{3})\.png$/.exec(f);
	if (m) {
		(films[m[1]] = films[m[1]] || []).push(f);
	}
}
function encode(list, mp4) {
	const tmp = path.join(shots, '_seq');
	fs.rmSync(tmp, { recursive: true, force: true });
	fs.mkdirSync(tmp);
	list.forEach((f, i) => fs.copyFileSync(path.join(shots, f), path.join(tmp, String(i).padStart(4, '0') + '.png')));
	execFileSync(FF, ['-y', '-loglevel', 'error', '-framerate', '20', '-i', path.join(tmp, '%04d.png'), '-vf', 'scale=854:-2', '-c:v', 'h264_mf', '-b:v', '5M',
		'-pix_fmt', 'yuv420p', mp4]);
	fs.rmSync(tmp, { recursive: true, force: true });
}
// frames by build tick: the shot index n is pod age ~ n + 1 (the take calls the pod one tick before filming)
const SHEET_TICKS = [6, 24, 36, 44, 50, 56, 62, 68, 74, 80, 86, 92, 98, 104, 110, 120];
for (const [name, list] of Object.entries(films).sort()) {
	list.sort();
	encode(list, path.join(out, name + '.mp4'));
	const picks = SHEET_TICKS.filter(t => t < list.length).map(t => path.join(shots, list[t]));
	execFileSync('node', [sheet, path.join(out, name + '_sheet.png'), '4', '0.5', ...picks]);
	console.log(name, list.length);
}
console.log('done ->', out);
