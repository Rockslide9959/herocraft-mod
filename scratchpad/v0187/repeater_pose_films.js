// v0.18.7 Micro-Repeaters body animations: MicroRepeaterPoseHarness frames (run/screenshots/screenshots/mr_<mode>_<group>_<sub>_NNN.png)
// -> one MP4 + frame sheet per <mode>_<group> (its subs back to back) in docs/screenshots/v0.18.7/repeater_suitup/.
// node scratchpad/v0187/repeater_pose_films.js   (from the checkout root)
const fs = require('fs');
const path = require('path');
const { execFileSync } = require('child_process');
const FF = 'C:/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe';
const root = process.cwd();
const shots = path.join(root, 'run', 'screenshots', 'screenshots');
const out = path.join(root, 'docs', 'screenshots', 'v0.18.7', process.argv[2] || 'repeater_suitup');
fs.mkdirSync(out, { recursive: true });
const sheet = path.join(root, 'scratchpad', 'contact_sheet.js');
const films = {};
for (const f of fs.readdirSync(shots)) {
	const m = /^mr_([a-z]+_[a-z]+)_([a-z0-9]+(?:_[a-z]+)?)_(\d{3})\.png$/.exec(f);
	if (m) (films[m[1]] = films[m[1]] || []).push(m[2] + '/' + m[3] + '/' + f);
}
for (const [name, raw] of Object.entries(films).sort()) {
	const list = raw.sort().map(s => s.split('/')[2]);
	const tmp = path.join(shots, '_seq');
	fs.rmSync(tmp, { recursive: true, force: true });
	fs.mkdirSync(tmp);
	list.forEach((f, i) => fs.copyFileSync(path.join(shots, f), path.join(tmp, String(i).padStart(4, '0') + '.png')));
	execFileSync(FF, ['-y', '-loglevel', 'error', '-framerate', '20', '-i', path.join(tmp, '%04d.png'), '-vf', 'scale=854:-2', '-c:v', 'libx264',
		'-crf', '21', '-pix_fmt', 'yuv420p', path.join(out, name + '.mp4')]);
	fs.rmSync(tmp, { recursive: true, force: true });
	const n = list.length > 60 ? 16 : 12;
	const step = Math.max(1, Math.floor(list.length / n));
	const pick = [];
	for (let i = 0; i < list.length && pick.length < n; i += step) pick.push(path.join(shots, list[i]));
	execFileSync('node', [sheet, path.join(out, name + '_sheet.png'), '4', '0.5', ...pick]);
	console.log(name, list.length);
}
console.log('done ->', out);
