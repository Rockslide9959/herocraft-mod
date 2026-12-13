// v0.18.7: SaiyanTailFilmHarness before/after output -> docs/screenshots/v0.18.7/saiyan_tail
//   node scratchpad/saiyan_tail_film_v0187.js <before dir> <after dir>   (from the checkout root)
const fs = require('fs'), path = require('path'), os = require('os'), { execFileSync } = require('child_process');
const FF = 'C:/Users/ethan/AppData/Local/CapCut/Apps/9.5.0.4050/ffmpeg.exe';
const root = process.cwd(), [before, after] = process.argv.slice(2);
const out = path.join(root, 'docs', 'screenshots', 'v0.18.7', 'saiyan_tail');
fs.mkdirSync(out, { recursive: true });
const node = (...a) => execFileSync('node', a);
const sheet = (o, cols, sc, files) => node(path.join(root, 'scratchpad', 'contact_sheet.js'), o, String(cols), String(sc), ...files);
const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'tail'));
// the waist, close: top-down is centred higher on screen (the camera looks down at the waist)
const box = v => v === 'top' ? ['357', '160', '140', '140'] : ['362', '200', '130', '110'];
const crop = (dir, name, v, tag) => { const o = path.join(tmp, `${tag}_${name}.png`); node(path.join(root, 'scratchpad', 'crop_png_v0185.js'), path.join(dir, 'screenshots', name + '.png'), o, ...box(v)); return o; };
const views = ['top', 'side', 'back', 'quarter', 'front'];
const sets = ['base', 'ssj', 'mastered_ui', 'ssj4', 'armour', 'charge', 'crouch', 'fly'];
for (const set of sets) {
	const files = [];
	for (const [tag, dir] of [['before', before], ['after', after]]) for (const v of views) files.push(crop(dir, `${set}_${v}`, v, tag));
	sheet(path.join(out, `tail_${set}_before_top_row_after_bottom_row.png`), views.length, 2, files);
}
for (const [tag, dir] of [['before', before], ['after', after]]) {
	for (const v of ['top', 'quarter']) fs.copyFileSync(path.join(dir, 'screenshots', `base_${v}.png`), path.join(out, `base_${v}_${tag}.png`));
}
const clip = path.join(after, 'walk_crouch', 'screenshots');
const frames = fs.readdirSync(clip).filter(f => /^f\d{4}\.png$/.test(f)).sort();
const pick = [];
for (let i = 0; i < 16; i++) pick.push(path.join(clip, frames[Math.round(i * (frames.length - 1) / 15)]));
sheet(path.join(out, 'tail_walk_crouch_after_sheet.png'), 4, 0.5, pick);
execFileSync(FF, ['-y', '-loglevel', 'error', '-framerate', '10', '-i', path.join(clip, 'f%04d.png'), '-vf', 'scale=854:-2', '-c:v', 'h264_mf', '-b:v', '4M',
	'-pix_fmt', 'yuv420p', path.join(out, 'tail_walk_crouch_after.mp4')]);
fs.rmSync(tmp, { recursive: true, force: true });
console.log('done', frames.length, 'frames');
