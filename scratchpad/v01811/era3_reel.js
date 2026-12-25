// v0.18.11: one reel per suit out of the arsenal clips (the harness draws the label on each): <out>/<suit>_<name>.mp4 + a 24-frame sheet.
// node scratchpad/v01811/era3_reel.js <harness out dir> <reel name> <subfolder> <clip dir>...   (from the checkout root; 20 frames a second)
const fs = require('fs'), path = require('path'), { execFileSync } = require('child_process');
const FF = 'C:/Users/ethan/AppData/Local/CapCut/Apps/9.5.0.4050/ffmpeg.exe';
const [src, name, sub, ...clips] = process.argv.slice(2), root = process.cwd();
const out = path.join(root, 'docs', 'screenshots', 'v0.18.11', 'iron_man_sentry_age', sub), seq = path.join(src, '_reel_' + name);
fs.mkdirSync(out, { recursive: true });
fs.rmSync(seq, { recursive: true, force: true }); fs.mkdirSync(seq);
let n = 0; const sheet = [], per = Math.max(3, Math.ceil(24 / clips.length));
for (const c of clips) {
	const film = path.join(src, c, 'screenshots');
	const frames = fs.readdirSync(film).filter(f => /^f\d{4}\.png$/.test(f) && fs.readFileSync(path.join(film, f)).subarray(-8, -4).toString() === 'IEND').sort();
	for (let i = 0; i < per; i++) sheet.push(path.join(film, frames[Math.round((i + 0.9) * (frames.length - 1) / (per + 0.6))]));
	for (const f of frames) fs.linkSync(path.join(film, f), path.join(seq, String(n++).padStart(5, '0') + '.png'));
	console.log(c, frames.length);
}
execFileSync('node', [path.join(root, 'scratchpad', 'contact_sheet.js'), path.join(out, name + '_sheet.png'), String(per > 4 ? 4 : per), '0.6', ...sheet]);
execFileSync(FF, ['-y', '-loglevel', 'error', '-framerate', '20', '-i', path.join(seq, '%05d.png'), '-vf', 'scale=960:-2', '-c:v', 'h264_mf', '-b:v', process.env.RATE || '5M', '-pix_fmt', 'yuv420p', path.join(out, name + '.mp4')]);
fs.rmSync(seq, { recursive: true, force: true });
console.log(name, n, 'frames');
