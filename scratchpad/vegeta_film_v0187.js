// v0.18.7: VegetaFilmHarness output -> docs/screenshots/v0.18.7/vegeta_trial (MP4s + frame sheets + stills + a hair sheet)
//   node scratchpad/vegeta_film_v0187.js <harness out dir>   (from the checkout root)
const fs = require('fs'), path = require('path'), os = require('os'), { execFileSync } = require('child_process');
const FF = 'C:/Users/ethan/AppData/Local/CapCut/Apps/9.5.0.4050/ffmpeg.exe';
const root = process.cwd(), src = process.argv[2];
const outDir = path.join(root, 'docs', 'screenshots', 'v0.18.7', 'vegeta_trial');
fs.mkdirSync(outDir, { recursive: true });
const sheet = (out, cols, sc, files) => execFileSync('node', [path.join(root, 'scratchpad', 'contact_sheet.js'), out, String(cols), String(sc), ...files]);
function film(dirs, name) {
	const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'vfilm'));
	let n = 0;
	for (const d of dirs) {
		const dir = path.join(src, d, 'screenshots');
		if (!fs.existsSync(dir)) { console.log('missing', dir); continue; }
		for (const f of fs.readdirSync(dir).filter(f => /^f\d{4}\.png$/.test(f)).sort()) fs.copyFileSync(path.join(dir, f), path.join(tmp, `g${String(n++).padStart(4, '0')}.png`));
	}
	const frames = fs.readdirSync(tmp).sort();
	if (!frames.length) { console.log(name, 'no frames'); return; }
	const pick = [];
	for (let i = 0; i < 16; i++) pick.push(path.join(tmp, frames[Math.round(i * (frames.length - 1) / 15)]));
	sheet(path.join(outDir, name + '_sheet.png'), 4, 0.5, pick);
	execFileSync(FF, ['-y', '-loglevel', 'error', '-framerate', '10', '-i', path.join(tmp, 'g%04d.png'), '-vf', 'scale=854:-2', '-c:v', 'h264_mf',
		'-b:v', '4M', '-pix_fmt', 'yuv420p', path.join(outDir, name + '.mp4')]);
	fs.rmSync(tmp, { recursive: true, force: true });
	console.log(name, frames.length, 'frames');
}
film(['intro'], 'intro_cutscene');
film(['fight_win', 'win'], 'trial_won');
film(['fight_fail', 'fail'], 'trial_failed');
film(['transform'], 'vegeta_transform');
const shots = path.join(src, 'screenshots');
for (const f of fs.readdirSync(shots).filter(f => f.endsWith('.png'))) fs.copyFileSync(path.join(shots, f), path.join(outDir, f));
const hair = [];
for (const form of ['base', 'ssj', 'ssj3', 'ssj4', 'ssb']) for (const v of ['front', 'side', 'back', 'three_quarter']) {
	const f = path.join(shots, `hair_${form}_${v}.png`);
	if (fs.existsSync(f)) hair.push(f);
}
if (hair.length) sheet(path.join(outDir, 'hair_views_sheet.png'), 4, 0.5, hair);
const veg = ['vegeta_front', 'vegeta_three_quarter', 'vegeta_back', 'vegeta_face'].map(n => path.join(shots, n + '.png')).filter(fs.existsSync);
if (veg.length) sheet(path.join(outDir, 'vegeta_sheet.png'), 4, 0.5, veg);
console.log('done');
