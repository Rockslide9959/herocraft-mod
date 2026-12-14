// v0.18.7 Luffy rework: LuffyFilmHarness output -> docs/screenshots/v0.18.7/luffy: each clip as an MP4 + 16-frame sheet (never a GIF),
// one impact sheet per Gear (every move at the moment it lands, third person) and one solid-look sheet per Gear (front/side/back/3-4).
// node scratchpad/luffy_film_v0187.js <harness out dir>   (from the checkout root)
const fs = require('fs'), path = require('path'), { execFileSync } = require('child_process');
const FF = 'C:/Users/ethan/AppData/Local/CapCut/Apps/9.5.0.4050/ffmpeg.exe';
const src = process.argv[2], root = process.cwd();
const out = path.join(root, 'docs', 'screenshots', 'v0.18.7', 'luffy');
const CS = path.join(root, 'scratchpad', 'contact_sheet.js');
fs.mkdirSync(out, { recursive: true });
const ok = f => fs.existsSync(f) && fs.readFileSync(f).subarray(-8, -4).toString() === 'IEND';
const shots = path.join(src, 'screenshots');
const stills = fs.existsSync(shots) ? fs.readdirSync(shots).filter(f => f.endsWith('.png') && ok(path.join(shots, f))) : [];
const GEARS = ['base', 'gear2', 'gear3', 'boundman', 'snakeman', 'tankman', 'gear5'];
const SLOTS = ['r', 'sr', 'g', 'hg', 'sg', 'sc', 'z', 'hz', 'sz', 'x', 'sx', 'c'];
for (const g of GEARS) {
	const look = ['front', 'side', 'back', 'three_quarter'].map(v => 'gear_' + g + '_' + v + '.png').filter(f => stills.includes(f));
	if (look.length) execFileSync('node', [CS, path.join(out, 'look_' + g + '.png'), '4', '0.6', ...look.map(f => path.join(shots, f))]);
	const hits = SLOTS.map(s => 'hit_' + g + '_' + s + '.png').filter(f => stills.includes(f));
	if (hits.length) execFileSync('node', [CS, path.join(out, 'impact_' + g + '.png'), '4', '0.5', ...hits.map(f => path.join(shots, f))]);
	const fph = SLOTS.map(s => 'fphit_' + g + '_' + s + '.png').filter(f => stills.includes(f));
	if (fph.length) execFileSync('node', [CS, path.join(out, 'impact_fp_' + g + '.png'), '3', '0.5', ...fph.map(f => path.join(shots, f))]);
}
for (const dir of fs.readdirSync(src).filter(d => d !== 'screenshots')) {
	const film = path.join(src, dir, 'screenshots');
	if (!fs.existsSync(film)) continue;
	const frames = fs.readdirSync(film).filter(f => /^f\d{4}\.png$/.test(f) && ok(path.join(film, f))).sort();
	if (frames.length < 4) continue;
	const pick = [];
	for (let i = 0; i < 16; i++) pick.push(path.join(film, frames[Math.round(i * (frames.length - 1) / 15)]));
	execFileSync('node', [CS, path.join(out, dir + '_sheet.png'), '4', '0.5', ...pick]);
	const tmp = path.join(film, '_seq');
	fs.rmSync(tmp, { recursive: true, force: true }); fs.mkdirSync(tmp);
	frames.forEach((f, i) => fs.copyFileSync(path.join(film, f), path.join(tmp, String(i).padStart(4, '0') + '.png')));
	execFileSync(FF, ['-y', '-loglevel', 'error', '-framerate', '10', '-i', path.join(tmp, '%04d.png'), '-vf', 'scale=854:-2', '-c:v', 'h264_mf', '-b:v', '3M',
		'-pix_fmt', 'yuv420p', path.join(out, dir + '.mp4')]);
	fs.rmSync(tmp, { recursive: true, force: true });
	console.log(dir, frames.length);
}
console.log('done', out);
