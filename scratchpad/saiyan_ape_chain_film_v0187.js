// v0.18.7: SaiyanApeChainFilmHarness output -> docs/screenshots/v0.18.7/saiyan_ape_chain (MP4 + frame sheet per take, stills)
//   node scratchpad/saiyan_ape_chain_film_v0187.js <out dir>   (from the checkout root)
const fs = require('fs'), path = require('path'), os = require('os'), { execFileSync } = require('child_process');
const FF = 'C:/Users/ethan/AppData/Local/CapCut/Apps/9.5.0.4050/ffmpeg.exe';
const root = process.cwd(), src = process.argv[2];
const dest = path.join(root, 'docs', 'screenshots', 'v0.18.7', 'saiyan_ape_chain');
fs.mkdirSync(dest, { recursive: true });
const sheet = (out, cols, sc, files) => execFileSync('node', [path.join(root, 'scratchpad', 'contact_sheet.js'), out, String(cols), String(sc), ...files]);
const framesOf = d => { const s = path.join(d, 'screenshots'); const dir = fs.existsSync(s) ? s : d; return fs.readdirSync(dir).filter(f => /^f\d{4}\.png$/.test(f)).sort().map(f => path.join(dir, f)); };
for (const take of ['chain_won', 'chain_lost']) {
	const frames = framesOf(path.join(src, take));
	const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'film'));
	frames.forEach((f, i) => fs.copyFileSync(f, path.join(tmp, `g${String(i).padStart(4, '0')}.png`)));
	const pick = [];
	for (let i = 0; i < 16; i++) pick.push(frames[Math.round(i * (frames.length - 1) / 15)]);
	sheet(path.join(dest, take + '_sheet.png'), 4, 0.5, pick);
	execFileSync(FF, ['-y', '-loglevel', 'error', '-framerate', '10', '-i', path.join(tmp, 'g%04d.png'), '-vf', 'scale=854:-2', '-c:v', 'h264_mf',
		'-b:v', '4M', '-pix_fmt', 'yuv420p', path.join(dest, take + '.mp4')]);
	fs.rmSync(tmp, { recursive: true, force: true });
	console.log(take, frames.length, 'frames');
}
const shots = fs.existsSync(path.join(src, 'screenshots')) ? path.join(src, 'screenshots') : src;
for (const f of fs.readdirSync(shots).filter(f => /^(won|lost)_|^control_lost/.test(f))) fs.copyFileSync(path.join(shots, f), path.join(dest, f));
console.log('done');
