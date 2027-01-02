// node scratchpad/v01812/iron_hud_film.js <harness out dir>...  (from the checkout root): clips to MP4 + frame sheet, one after the other, and the stills
const fs = require('fs'), path = require('path'), run = require('child_process').execFileSync;
const FF = process.env.FFMPEG || 'ffmpeg', out = 'docs/screenshots/v0.18.12/iron_hud_in_game';
fs.mkdirSync(out, { recursive: true });
for (const src of process.argv.slice(2)) {
	for (const d of ['hud_damage', 'flaps']) {
		const dir = path.join(src, d, 'screenshots');
		if (!fs.existsSync(dir)) continue;
		const seq = path.join(dir, 'f%04d.png'), n = fs.readdirSync(dir).length, pick = Array.from({ length: 12 }, (_, i) => 'eq(n\\,' + Math.round(i * (n - 1) / 11) + ')').join('+');
		run(FF, ['-y', '-nostdin', '-v', 'error', '-threads', '2', '-framerate', '20', '-i', seq, '-c:v', 'h264_mf', '-b:v', '3500k', '-pix_fmt', 'yuv420p', path.join(out, d + '.mp4')]);
		run(FF, ['-y', '-nostdin', '-v', 'error', '-threads', '2', '-i', seq, '-vf', "select='" + pick + "'," + (d === 'flaps' ? 'crop=640:600:320:60,' : 'crop=720:405:0:0,') + 'scale=480:-2,tile=3x4:padding=4', '-frames:v', '1', '-fps_mode', 'vfr', path.join(out, d + '_sheet.png')]);
		console.log(d, n);
	}
	const shots = path.join(src, 'screenshots');
	for (const f of fs.existsSync(shots) ? fs.readdirSync(shots) : []) fs.copyFileSync(path.join(shots, f), path.join(out, f));
}
