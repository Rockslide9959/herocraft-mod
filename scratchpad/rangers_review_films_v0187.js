// v0.18.7 Power Rangers release review: RangersReviewHarness output -> docs/screenshots/v0.18.7/rangers_review/<sub>:
// stills copied, each clip as an MP4 + frame sheet (never a GIF), and one contact sheet per Ranger (or one for the Zords).
// node scratchpad/rangers_review_films_v0187.js <harness out dir> <rangers|zords>   (from the checkout root)
const fs = require('fs'), path = require('path'), { execFileSync } = require('child_process');
const FF = 'C:/Users/ethan/AppData/Local/CapCut/Apps/9.5.0.4050/ffmpeg.exe';
const [src, mode] = process.argv.slice(2), root = process.cwd();
const out = path.join(root, 'docs', 'screenshots', 'v0.18.7', 'rangers_review', mode);
const CS = path.join(root, 'scratchpad', 'contact_sheet.js');
fs.mkdirSync(out, { recursive: true });
const stills = fs.existsSync(path.join(src, 'screenshots')) ? fs.readdirSync(path.join(src, 'screenshots')).filter(f => f.endsWith('.png')) : [];
for (const f of stills) fs.copyFileSync(path.join(src, 'screenshots', f), path.join(out, f));
const ok = f => { const b = fs.readFileSync(f); return b.subarray(-8, -4).toString() === 'IEND'; };
for (const dir of fs.readdirSync(src).filter(d => d !== 'screenshots')) {
	const film = path.join(src, dir, 'screenshots');
	if (!fs.existsSync(film)) continue;
	const frames = fs.readdirSync(film).filter(f => /^f\d{4}\.png$/.test(f) && ok(path.join(film, f))).sort();
	if (frames.length < 4) continue;
	const n = frames.length > 150 ? 24 : 16, cols = n === 24 ? 6 : 4;
	const pick = [];
	for (let i = 0; i < n; i++) pick.push(path.join(film, frames[Math.round(i * (frames.length - 1) / (n - 1))]));
	execFileSync('node', [CS, path.join(out, dir + '_sheet.png'), String(cols), '0.4', ...pick]);
	const tmp = path.join(film, '_seq');
	fs.rmSync(tmp, { recursive: true, force: true }); fs.mkdirSync(tmp);
	frames.forEach((f, i) => fs.copyFileSync(path.join(film, f), path.join(tmp, String(i).padStart(4, '0') + '.png')));
	execFileSync(FF, ['-y', '-loglevel', 'error', '-framerate', '10', '-i', path.join(tmp, '%04d.png'), '-vf', 'scale=960:-2', '-c:v', 'h264_mf', '-b:v', '2M',
		'-pix_fmt', 'yuv420p', path.join(out, dir + '.mp4')]);
	fs.rmSync(tmp, { recursive: true, force: true });
	console.log(dir, frames.length);
}
// contact sheets: one per Ranger (suit views, Super Charge suit, HUD), or one for every Zord / Megazord still
const groups = {};
for (const f of stills) {
	const g = mode === 'rangers' ? f.split('_')[0] : 'zords_megazord';
	(groups[g] = groups[g] || []).push(f);
}
const order = ['suit_front', 'suit_side', 'suit_back', 'suit_three_quarter', 'suit_super_charge', 'hud'];
for (const [g, fs_] of Object.entries(groups)) {
	fs_.sort((a, b) => (order.findIndex(o => a.includes(o)) - order.findIndex(o => b.includes(o))) || a.localeCompare(b));
	const cols = fs_.length > 12 ? 5 : 3;
	execFileSync('node', [CS, path.join(out, g + '_contact_sheet.png'), String(cols), fs_.length > 12 ? '0.3' : '0.45', ...fs_.map(f => path.join(out, f))]);
	console.log('sheet', g, fs_.length);
}
console.log('done', out);
