// v0.18.5 Saiyan round: SaiyanV0185RoundFilmHarness output -> docs/screenshots/v0.18.5/{power_ball,kaioken,ui_entry,ssj4_toggles,saiyan_idle_poses}
//   node scratchpad/saiyan_round_film_v0185.js <harness out dir>   (from the checkout root)
const fs = require('fs'), path = require('path'), { execFileSync } = require('child_process');
const FF = 'C:/Users/ethan/AppData/Local/CapCut/Apps/9.5.0.4050/ffmpeg.exe';
const root = process.cwd(), src = process.argv[2], shots = path.join(src, 'screenshots');
const docs = path.join(root, 'docs', 'screenshots', 'v0.18.5');
const node = (...a) => execFileSync('node', a);
const groups = { power_ball: /^ball_/, kaioken: /^kaioken_/, ui_entry: /^ui_/, ssj4_toggles: /^ssj4_/, saiyan_idle_poses: /^(pose_|idle_blend)/ };
for (const [g, re] of Object.entries(groups)) {
	const d = path.join(docs, g);
	fs.mkdirSync(d, { recursive: true });
	for (const f of fs.readdirSync(shots).filter(f => re.test(f))) fs.copyFileSync(path.join(shots, f), path.join(d, f));
}
function film(clip, group, name) {
	const dir = path.join(src, clip, 'screenshots');
	const frames = fs.readdirSync(dir).filter(f => /^f\d{4}\.png$/.test(f)).sort();
	const d = path.join(docs, group);
	const pick = [];
	for (let i = 0; i < 16; i++) pick.push(path.join(dir, frames[Math.round(i * (frames.length - 1) / 15)]));
	node(path.join(root, 'scratchpad', 'contact_sheet.js'), path.join(d, name + '_sheet.png'), '4', '0.5', ...pick);
	execFileSync(FF, ['-y', '-loglevel', 'error', '-framerate', '10', '-i', path.join(dir, 'f%04d.png'), '-vf', 'scale=854:-2', '-c:v', 'h264_mf',
		'-b:v', '4M', '-pix_fmt', 'yuv420p', path.join(d, name + '.mp4')]);
	console.log(name, frames.length, 'frames');
}
film('ball', 'power_ball', 'power_ball_shot_down');
film('kaioken', 'kaioken', 'kaioken_x2_to_x20');
film('idle_blend', 'saiyan_idle_poses', 'idle_pose_blend_and_switch_off');
// the pose comparison: a close crop of each form, front-on, in form order
const poses = ['base', 'ssj', 'ssj2', 'ssj3', 'ssj4', 'ssg', 'ssb', 'ssb_kaioken', 'ui_sign', 'mastered_ui'];
const tmp = fs.mkdtempSync(path.join(require('os').tmpdir(), 'poses'));
const crops = poses.map(p => { const o = path.join(tmp, p + '.png'); node(path.join(root, 'scratchpad', 'crop_png_v0185.js'), path.join(shots, 'pose_' + p + '.png'), o, '362', '200', '130', '190'); return o; });
node(path.join(root, 'scratchpad', 'contact_sheet.js'), path.join(docs, 'saiyan_idle_poses', 'idle_poses_comparison.png'), '5', '2', ...crops);
const ssj4 = ['ssj4_all_on', 'ssj4_fur_off', 'ssj4_all_off'].map(p => { const o = path.join(tmp, p + '.png'); node(path.join(root, 'scratchpad', 'crop_png_v0185.js'), path.join(shots, p + '.png'), o, '352', '190', '150', '210'); return o; });
node(path.join(root, 'scratchpad', 'contact_sheet.js'), path.join(docs, 'ssj4_toggles', 'ssj4_toggles_sheet.png'), '3', '2', ...ssj4);
console.log('done');
