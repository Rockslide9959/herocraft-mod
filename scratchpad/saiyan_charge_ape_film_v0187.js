// v0.18.7: SaiyanChargeApeFilmHarness output -> docs/screenshots/v0.18.7/saiyan_{charge_pose,ape_control}
//   node scratchpad/saiyan_charge_ape_film_v0187.js <before dir> <after dir>   (from the checkout root; either may be "-")
const fs = require('fs'), path = require('path'), os = require('os'), { execFileSync } = require('child_process');
const FF = 'C:/Users/ethan/AppData/Local/CapCut/Apps/9.5.0.4050/ffmpeg.exe';
const root = process.cwd(), [before, after] = process.argv.slice(2);
const docs = path.join(root, 'docs', 'screenshots', 'v0.18.7');
const node = (...a) => execFileSync('node', a);
const sheet = (out, cols, sc, files) => node(path.join(root, 'scratchpad', 'contact_sheet.js'), out, String(cols), String(sc), ...files);
const crop = (i, o) => node(path.join(root, 'scratchpad', 'crop_png_v0185.js'), i, o, '317', '110', '220', '250');
function film(dirs, outDir, name, cropIt) {
	fs.mkdirSync(outDir, { recursive: true });
	const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'film'));
	let n = 0;
	for (const dir of dirs) for (const f of fs.readdirSync(dir).filter(f => /^f\d{4}\.png$/.test(f)).sort()) fs.copyFileSync(path.join(dir, f), path.join(tmp, `g${String(n++).padStart(4, '0')}.png`));
	const frames = fs.readdirSync(tmp).sort();
	const pick = [];
	for (let i = 0; i < 16; i++) pick.push(path.join(tmp, frames[Math.round(i * (frames.length - 1) / 15)]));
	sheet(path.join(outDir, name + '_sheet.png'), 4, 0.5, pick);
	execFileSync(FF, ['-y', '-loglevel', 'error', '-framerate', '10', '-i', path.join(tmp, 'g%04d.png'), '-vf', 'scale=854:-2', '-c:v', 'h264_mf',
		'-b:v', '4M', '-pix_fmt', 'yuv420p', path.join(outDir, name + '.mp4')]);
	fs.rmSync(tmp, { recursive: true, force: true });
	console.log(name, frames.length, 'frames');
}
const pose = path.join(docs, 'saiyan_charge_pose'), ape = path.join(docs, 'saiyan_ape_control');
if (before && before !== '-') {
	fs.mkdirSync(ape, { recursive: true });
	fs.copyFileSync(path.join(before, 'screenshots', 'ape_surge_hud.png'), path.join(ape, 'ape_surge_hud.png'));
	film([path.join(before, 'ape_surge', 'screenshots')], ape, 'ape_surge_held', false);
}
const forms = ['base', 'ssj', 'mastered_ui'], views = ['stand_side', 'stand_front', 'stand_back', 'stand_high', 'walk_side', 'hover_side'];
for (const [tag, dir] of [['before', before], ['after', after]]) {
	if (!dir || dir === '-') continue;
	fs.mkdirSync(pose, { recursive: true });
	const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'crop'));
	const crops = [];
	for (const f of forms) for (const v of views) { const o = path.join(tmp, `${f}_${v}.png`); crop(path.join(dir, 'screenshots', `${f}_${v}.png`), o); crops.push(o); }
	sheet(path.join(pose, `charge_pose_${tag}.png`), views.length, 1, crops);
	for (const v of ['stand_side', 'stand_front', 'stand_back']) fs.copyFileSync(path.join(dir, 'screenshots', `mastered_ui_${v}.png`), path.join(pose, `mastered_ui_${v}_${tag}.png`));
	if (tag === 'after') film(forms.map(f => path.join(dir, 'charge_' + f, 'screenshots')), pose, 'charge_loop_after', false);
	fs.rmSync(tmp, { recursive: true, force: true });
}
console.log('done');
