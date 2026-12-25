// v0.18.11 Micro-Repeaters call legs: frames mr_<before|after>_<group>_<sub>_NNN.png (run/screenshots/screenshots) -> one before | after
// MP4 + frame sheet (each cell: before left, after right) per clip in docs/screenshots/v0.18.11/call_legs/.
// node scratchpad/v01811/call_legs_films.js   (from the checkout root)
const fs = require('fs');
const path = require('path');
const { execFile } = require('child_process');
const FF = 'C:/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe';
const root = process.cwd();
const shots = path.join(root, 'run', 'screenshots', 'screenshots');
const out = path.join(root, 'docs', 'screenshots', 'v0.18.11', 'call_legs');
fs.mkdirSync(out, { recursive: true });
const run = (cmd, args) => new Promise((ok, bad) => execFile(cmd, args, e => e ? bad(e) : ok()));
const clips = {};
for (const f of fs.readdirSync(shots)) {
	const m = /^mr_(before|after)_(.+)_(\d{3})\.png$/.exec(f);
	if (m) ((clips[m[2]] = clips[m[2]] || {})[m[1]] = clips[m[2]][m[1]] || []).push(path.join(shots, f));
}
const seq = (when, name) => path.join(shots, 'mr_' + when + '_' + name + '_%03d.png').replace(/\\/g, '/');
Promise.all(Object.entries(clips).filter(([, c]) => c.before && c.after).map(async ([name, c]) => {
	await run(FF, ['-y', '-loglevel', 'error', '-framerate', '20', '-i', seq('before', name), '-framerate', '20', '-i', seq('after', name),
		'-filter_complex', '[0]crop=300:300:277:60,scale=480:480[a];[1]crop=300:300:277:60,scale=480:480[b];[a][b]hstack', '-c:v', 'libx264', '-threads', '2',
		'-crf', '21', '-pix_fmt', 'yuv420p', path.join(out, name + '.mp4')]);
	await run(FF, ['-y', '-loglevel', 'error', '-i', path.join(out, name + '.mp4'), '-vf', "select='not(mod(n-6,12))*gte(n,6)',scale=560:280,tile=3x4:padding=4", '-frames:v', '1',
		'-fps_mode', 'passthrough', path.join(out, name + '_sheet.png')]);
	console.log(name, c.before.length, c.after.length);
})).then(() => console.log('done ->', out), e => { console.error(e); process.exit(1); });
