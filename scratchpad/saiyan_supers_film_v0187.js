// v0.18.7: SaiyanSupersFilmHarness output -> docs/screenshots/v0.18.7/saiyan_supers
//   node scratchpad/saiyan_supers_film_v0187.js <harness out dir>   (from the checkout root)
// One MP4 of all 11 forms (each take labelled with the form and the key), a 9-frame sheet per form (3 per move), the Forms-tab stills.
const fs = require('fs'), path = require('path'), os = require('os'), { execFileSync } = require('child_process');
const FF = 'C:/Users/ethan/AppData/Local/CapCut/Apps/9.5.0.4050/ffmpeg.exe';
const root = process.cwd(), src = process.argv[2], shots = path.join(src, 'screenshots');
const dst = path.join(root, 'docs', 'screenshots', 'v0.18.7', 'saiyan_supers');
fs.mkdirSync(dst, { recursive: true });
const sheet = (o, cols, sc, files) => execFileSync('node', [path.join(root, 'scratchpad', 'contact_sheet.js'), o, String(cols), String(sc), ...files]);
const FORMS = ['base', 'kaioken_2', 'ssj', 'ssj2', 'ssj3', 'ssj4', 'ssg', 'ssb', 'ssb_kaioken', 'ui_sign', 'mastered_ui'];
for (const f of fs.readdirSync(shots).filter(f => f.startsWith('forms_tab_'))) fs.copyFileSync(path.join(shots, f), path.join(dst, f));
const MOVE = 46;
const all = [];
for (const form of FORMS) {
	const dir = path.join(src, form, 'screenshots');
	if (!fs.existsSync(dir)) { console.log('missing', form); continue; }
	const frames = fs.readdirSync(dir).filter(f => /^f\d{4}\.png$/.test(f)).sort().map(f => path.join(dir, f));
	all.push(...frames);
	// frame k = tick 2k from the take start; move i presses at tick 6 + i*MOVE. Show 3, 9 and 18 ticks after each press.
	const pick = [];
	for (let i = 0; i < 3; i++) for (const dt of [3, 9, 18]) pick.push(frames[Math.min(frames.length - 1, Math.round((6 + i * MOVE + dt) / 2))]);
	sheet(path.join(dst, `${form}_supers_sheet.png`), 3, 0.45, pick);
}
const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'supers'));
let n = 0;
for (const f of all) fs.copyFileSync(f, path.join(tmp, `g${String(n++).padStart(5, '0')}.png`));
execFileSync(FF, ['-y', '-loglevel', 'error', '-framerate', '10', '-i', path.join(tmp, 'g%05d.png'), '-vf', 'scale=854:-2', '-c:v', 'h264_mf', '-b:v', '5M',
	'-pix_fmt', 'yuv420p', path.join(dst, 'saiyan_supers_all_forms.mp4')]);
fs.rmSync(tmp, { recursive: true, force: true });
console.log('done', all.length, 'frames');
