// Clips of play.sh -> MP4 (three frames a tick: 60 fps at game speed, *_slow slower) + 16-frame sheet.   node scratchpad/shangchi/film.js <frames dir> <dest dir> [first last crop]
const fs = require('fs'), path = require('path'), { promisify } = require('util'), run = promisify(require('child_process').execFile);
const FF = 'C:/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe', [src, out, a, b, crop] = process.argv.slice(2);
fs.mkdirSync(out, { recursive: true });
const clips = fs.readdirSync(src).filter(d => fs.existsSync(path.join(src, d, 'screenshots', 'f0003.png')));
async function one(d) {
	const seq = path.join(src, d, 'screenshots', 'f%04d.png'), n = fs.readdirSync(path.join(src, d, 'screenshots')).length, lo = +(a || 0), hi = Math.min(n - 1, +(b || n - 1));
	const step = Math.max(1, (hi - lo) / 15), pick = [...new Set(Array.from({ length: 16 }, (_, i) => Math.min(hi, Math.round(lo + i * step))))].map(i => 'eq(n\\,' + i + ')').join('+');
	await run(FF, ['-y', '-v', 'error', '-framerate', /_slow/.test(d) ? '24' : '60', '-i', seq, '-c:v', 'h264_mf', '-b:v', '5M', '-pix_fmt', 'yuv420p', path.join(out, d + '.mp4')]);
	await run(FF, ['-y', '-v', 'error', '-i', seq, '-vf', "select='" + pick + "'" + (crop ? ',crop=' + crop : '') + ',scale=480:-2,tile=4x4:padding=4', '-frames:v', '1', '-fps_mode', 'vfr', path.join(out, d + '_sheet.png')]);
	console.log(d, n);
}
(async () => { await Promise.all([0, 1].map(async () => { while (clips.length) await one(clips.shift()); })); })();
