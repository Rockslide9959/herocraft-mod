// v0.18.7: SaiyanDodgeAuraFilmHarness output -> docs/screenshots/v0.18.7/{ui_dodges,saiyan_aura_toggle}
//   node scratchpad/saiyan_dodge_aura_film_v0187.js <harness out dir>   (from the checkout root)
const fs = require('fs'), path = require('path'), os = require('os'), { execFileSync } = require('child_process');
const FF = 'C:/Users/ethan/AppData/Local/CapCut/Apps/9.5.0.4050/ffmpeg.exe';
const root = process.cwd(), src = process.argv[2], shots = path.join(src, 'screenshots');
const docs = path.join(root, 'docs', 'screenshots', 'v0.18.7'), dodges = path.join(docs, 'ui_dodges'), aura = path.join(docs, 'saiyan_aura_toggle');
for (const d of [dodges, aura]) fs.mkdirSync(d, { recursive: true });
const node = (...a) => execFileSync('node', a);
const sheet = (o, cols, sc, files) => node(path.join(root, 'scratchpad', 'contact_sheet.js'), o, String(cols), String(sc), ...files);
// the aura stills, and one on/off sheet (a row per form)
const forms = ['base', 'ssj', 'mastered_ui'];
for (const f of fs.readdirSync(shots).filter(f => f.startsWith('aura_'))) fs.copyFileSync(path.join(shots, f), path.join(aura, f));
sheet(path.join(aura, 'aura_on_off_sheet.png'), 2, 0.6, forms.flatMap(f => [path.join(shots, `aura_${f}_on.png`), path.join(shots, `aura_${f}_off.png`)]));
// the dodges: peak stills, one sheet per dodge (side row, 3/4 row; 6 frames each), one combined peak sheet, and one MP4 of all (half speed: each tick is a frame at 10 fps)
const clips = fs.readdirSync(src).filter(d => /^dodge_\d\d_/.test(d)).sort();
const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'dodge'));
let n = 0;
const names = [...new Set(clips.map(c => c.replace(/_(side|quarter)$/, '')))];
for (const name of names) {
	const rows = [];
	for (const v of ['side', 'quarter']) {
		const dir = path.join(src, `${name}_${v}`, 'screenshots');
		const frames = fs.readdirSync(dir).filter(f => /^f\d{4}\.png$/.test(f)).sort();
		for (const f of frames) fs.copyFileSync(path.join(dir, f), path.join(tmp, `g${String(n++).padStart(5, '0')}.png`));
		// from the dodge's start (frame 4) to its end (frame 4 + 16): 6 evenly
		for (let i = 0; i < 6; i++) rows.push(path.join(dir, frames[Math.min(frames.length - 1, 4 + Math.round(i * 16 / 5))]));
	}
	sheet(path.join(dodges, name + '_sheet.png'), 6, 0.4, rows);
}
for (const f of fs.readdirSync(shots).filter(f => f.startsWith('peak_'))) fs.copyFileSync(path.join(shots, f), path.join(dodges, f));
const peaks = fs.readdirSync(shots).filter(f => f.startsWith('peak_')).sort().map(f => path.join(shots, f));
sheet(path.join(dodges, 'all_dodges_peaks_sheet.png'), 4, 0.4, peaks);
execFileSync(FF, ['-y', '-loglevel', 'error', '-framerate', '10', '-i', path.join(tmp, 'g%05d.png'), '-vf', 'scale=854:-2', '-c:v', 'h264_mf', '-b:v', '5M',
	'-pix_fmt', 'yuv420p', path.join(dodges, 'all_ui_dodges.mp4')]);
fs.rmSync(tmp, { recursive: true, force: true });
console.log('done', names.length, 'dodges', n, 'frames');
