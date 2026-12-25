// v0.18.11 Sneak+C: SneakCFilmHarness output -> each clip as an MP4 + 16-frame sheet (never a GIF), four clips at a time.
// node scratchpad/sneakc_clips_v01811.js <harness out dir> [dest dir]   (from the checkout root)
const fs = require('fs'), path = require('path'), { promisify } = require('util');
const run = promisify(require('child_process').execFile);
const FF = 'C:/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe';
const src = process.argv[2], out = process.argv[3] || path.join('docs', 'screenshots', 'v0.18.11', 'iron_man_sneak_c');
fs.mkdirSync(out, { recursive: true });
const clips = fs.readdirSync(src).filter(d => fs.existsSync(path.join(src, d, 'screenshots', 'f0003.png')));
async function one(d) {
	const seq = path.join(src, d, 'screenshots', 'f%04d.png'), n = fs.readdirSync(path.join(src, d, 'screenshots')).filter(f => /^f\d{4}\.png$/.test(f)).length;
	const step = Math.max(1, (n - 1) / 15);
	const pick = [...new Set(Array.from({ length: 16 }, (_, i) => Math.min(n - 1, Math.round(i * step))))].map(i => 'eq(n\\,' + i + ')').join('+');
	await run(FF, ['-y', '-v', 'error', '-framerate', '40', '-i', seq, '-c:v', 'h264_mf', '-b:v', '4M', '-pix_fmt', 'yuv420p', path.join(out, d + '.mp4')]);
	await run(FF, ['-y', '-v', 'error', '-i', seq, '-vf', "select='" + pick + "',scale=480:-2,tile=4x4:padding=4", '-frames:v', '1', '-fps_mode', 'vfr', path.join(out, d + '_sheet.jpg')]);
	console.log(d, n);
}
(async () => { await Promise.all([0, 1, 2, 3].map(async () => { while (clips.length) await one(clips.shift()); })); })();
