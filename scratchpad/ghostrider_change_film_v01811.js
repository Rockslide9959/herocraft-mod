// v0.18.11 the change: harness part 5 output (3 frames a tick) -> an MP4 at real speed (60 fps), one at a third of the speed, and a 16-frame sheet.
// node scratchpad/ghostrider_change_film_v01811.js <harness out dir> [x,y,w,h crop for the sheet]
const fs = require('fs'), path = require('path'), { execFileSync, spawn } = require('child_process');
const FF = 'C:/Users/ethan/AppData/Local/CapCut/Apps/9.5.0.4050/ffmpeg.exe';
const src = process.argv[2], out = 'docs/screenshots/v0.18.11/ghost_rider';
fs.mkdirSync(out, { recursive: true });
const jobs = [];
for (const dir of fs.readdirSync(src)) {
	const film = path.join(src, dir, 'screenshots');
	if (!fs.existsSync(film)) continue;
	const n = fs.readdirSync(film).filter(f => /^f\d{4}\.png$/.test(f)).length, name = 'change_' + dir;
	const pick = [];
	for (let i = 0; i < 16; i++) pick.push(path.join(film, 'f' + String(Math.round(12 + i * (n - 16) / 15)).padStart(4, '0') + '.png'));
	const fp = dir.endsWith('_fp');
	jobs.push(spawn('node', ['scratchpad/crop_sheet.js', path.join(out, name + '_sheet.png'), '4', fp ? '0,0,854,480' : process.argv[3] || '197,0,460,480', fp ? '0.5' : '0.85', ...pick], { stdio: 'inherit' }));
	for (const [tag, fps] of [['', 60], ['_slow', 20]]) jobs.push(spawn(FF, ['-y', '-loglevel', 'error', '-framerate', String(fps), '-i', path.join(film, 'f%04d.png'), '-vf', 'scale=960:540',
		'-c:v', 'h264_mf', '-b:v', '6M', '-pix_fmt', 'yuv420p', path.join(out, name + tag + '.mp4')], { stdio: 'inherit' }));
	console.log(name, n);
}
Promise.all(jobs.map(j => new Promise(r => j.on('exit', r)))).then(c => console.log('done', c.filter(x => x).length, 'failed'));
