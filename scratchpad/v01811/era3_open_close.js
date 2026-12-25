// v0.18.11 Sentry open and close: every camera of one animation joined -> <out>/<suit>_<anim>.mp4 (real speed) + _slow.mp4 (3x slow, all real frames) + a sheet.
// node scratchpad/v01811/era3_open_close.js <harness out dir> <suit> <anim>   (frames filmed at 180 a game second)
const fs = require('fs'), path = require('path'), { execFileSync } = require('child_process');
const FF = 'C:/Users/ethan/AppData/Local/CapCut/Apps/9.5.0.4050/ffmpeg.exe', root = process.cwd();
const [, , src, suit, anim] = process.argv, out = path.join(root, 'docs/screenshots/v0.18.11/iron_man_sentry_age/back_entry');
const cams = ['from_front', 'from_behind', 'three_quarter', 'close_up', 'first_person'].filter(c => fs.existsSync(path.join(src, anim + '_' + c)));
fs.mkdirSync(out, { recursive: true });
const sheet = [], all = [];
for (const c of cams) {
	const d = path.join(src, anim + '_' + c, 'screenshots'), f = fs.readdirSync(d).filter(x => /^f\d{4}\.png$/.test(x)).sort().slice(0, -2).map(x => path.join(d, x));
	const last = anim === 'front_out' ? 560 : f.length - 1;
	for (let i = 0; i < 6; i++) sheet.push(f[Math.round(20 + i * (Math.min(last, f.length - 1) - 20) / 5)]);
	all.push(...f);
}
const name = path.join(out, suit + '_' + anim);
execFileSync('node', [path.join(root, 'scratchpad/contact_sheet.js'), name + '_sheet.png', '6', '0.3', ...sheet]);
for (const [suffix, step] of [['', 3], ['_slow', 1]]) {
	const tmp = path.join(src, '_seq_' + anim + suffix);
	fs.rmSync(tmp, { recursive: true, force: true }); fs.mkdirSync(tmp);
	all.filter((f, i) => i % step === 0).forEach((f, i) => fs.linkSync(f, path.join(tmp, String(i).padStart(5, '0') + '.png')));
	execFileSync(FF, ['-y', '-loglevel', 'error', '-framerate', '60', '-i', path.join(tmp, '%05d.png'), '-c:v', 'h264_mf', '-b:v', '4M', '-pix_fmt', 'yuv420p', name + suffix + '.mp4']);
	fs.rmSync(tmp, { recursive: true, force: true });
}
console.log(suit, anim, cams.join(' '), all.length);
