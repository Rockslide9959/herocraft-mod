// v0.18.7 Titan body hit-boxes: TitanHitboxFilmHarness output (run/screenshots) -> docs/screenshots/v0.18.7/titan_hitboxes:
// the stills, a before/after sheet, and every film_* as an MP4 + a 16-frame sheet (never a GIF).
//   node scratchpad/titan_hitbox_film_v0187.js   (from the checkout root)
const fs = require('fs');
const path = require('path');
const { execFileSync } = require('child_process');
const FF = 'C:/Users/ethan/AppData/Local/CapCut/Apps/9.5.0.4050/ffmpeg.exe';
const root = process.cwd();
const shots = path.join(root, 'run', 'screenshots');
const out = path.join(root, 'docs', 'screenshots', 'v0.18.7', 'titan_hitboxes');
const CS = path.join(root, 'scratchpad', 'contact_sheet.js');
const complete = f => { const b = fs.readFileSync(f); return b.length > 12 && b.subarray(-8, -4).toString() === 'IEND'; };
fs.mkdirSync(out, { recursive: true });
const stills = fs.readdirSync(shots).filter(f => f.startsWith('thb_') && f.endsWith('.png') && complete(path.join(shots, f)));
for (const f of stills) fs.copyFileSync(path.join(shots, f), path.join(out, f.replace(/^thb_/, '')));
// before (top row) / after (bottom row): front, side, back, three-quarter
const ba = [];
for (const tag of ['before_idle', 'after_idle']) for (const v of ['1front', '2side', '3back', '4three_quarter']) ba.push(path.join(out, `${tag}_${v}.png`));
if (ba.every(f => fs.existsSync(f))) execFileSync('node', [CS, path.join(out, 'before_after_sheet.png'), '4', '0.5', ...ba]);
const moves = [];
for (const m of ['punch', 'slam', 'grab']) for (const v of ['1windup', '2strike_3q', '3held_side']) moves.push(path.join(out, `${m}_${v}.png`));
if (moves.every(f => fs.existsSync(f))) execFileSync('node', [CS, path.join(out, 'moves_sheet.png'), '3', '0.5', ...moves]);
for (const dir of fs.readdirSync(shots).filter(d => d.startsWith('film_'))) {
	const film = path.join(shots, dir);
	const frames = fs.readdirSync(film).filter(f => /^f\d{3}\.png$/.test(f) && complete(path.join(film, f))).sort();
	if (frames.length < 4) continue;
	const name = dir.replace(/^film_/, '');
	const pick = [];
	for (let i = 0; i < 16; i++) pick.push(path.join(film, frames[Math.round(i * (frames.length - 1) / 15)]));
	execFileSync('node', [CS, path.join(out, name + '_frames_sheet.png'), '4', '0.5', ...pick]);
	const tmp = path.join(film, '_seq');
	fs.rmSync(tmp, { recursive: true, force: true });
	fs.mkdirSync(tmp);
	frames.forEach((f, i) => fs.copyFileSync(path.join(film, f), path.join(tmp, String(i).padStart(4, '0') + '.png')));
	// one frame every 2 ticks = 10 fps of game time
	execFileSync(FF, ['-y', '-loglevel', 'error', '-framerate', '10', '-i', path.join(tmp, '%04d.png'), '-vf', 'scale=960:-2', '-c:v', 'h264_mf', '-b:v', '4M',
		'-pix_fmt', 'yuv420p', path.join(out, name + '.mp4')]);
	fs.rmSync(tmp, { recursive: true, force: true });
}
console.log('done', out);
