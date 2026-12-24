// node scratchpad/capes/films.js <harness out dir> <dest dir> [regex] : each clip -> real speed MP4, 4x slow MP4 and a frame sheet, 4 at a time
const fs = require('fs'), path = require('path'), { promisify } = require('util');
const run = promisify(require('child_process').execFile);
const FF = 'C:/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe';
const [src, out, re = '.*'] = process.argv.slice(2);
fs.mkdirSync(out, { recursive: true });
const clips = fs.readdirSync(src).filter(d => new RegExp('^(' + re + ')$').test(d) && fs.existsSync(path.join(src, d, 'times.txt')));
async function one(d) {
	const dir = path.join(src, d), t = fs.readFileSync(path.join(dir, 'times.txt'), 'utf8').trim().split(/\s+/).map(Number);
	const f = i => path.resolve(dir, 'screenshots', 'f' + String(i).padStart(5, '0') + '.png').replace(/\\/g, '/');
	const list = t.map((x, i) => fs.existsSync(f(i)) ? `file '${f(i)}'\nduration ${Math.max(0.001, ((t[i + 1] ?? x + 0.3) - x) / 20).toFixed(5)}` : '').filter(Boolean).join('\n');
	fs.writeFileSync(path.join(dir, 'list.txt'), list);
	const enc = ['-c:v', 'h264_mf', '-b:v', '1500k', '-pix_fmt', 'yuv420p', '-movflags', '+faststart'], input = ['-y', '-v', 'error', '-f', 'concat', '-safe', '0', '-i', path.join(dir, 'list.txt')];
	const n = 40, dur = (t[t.length - 1] - t[0]) / 20;
	await Promise.all([run(FF, [...input, '-r', '60', ...enc, path.join(out, d + '.mp4')]),
		run(FF, [...input, '-vf', 'setpts=3*PTS', '-r', '60', ...enc, path.join(out, d + '_slow.mp4')]),
		run(FF, [...input, '-vf', `fps=${(n / dur).toFixed(4)},scale=360:-2,tile=8x5:padding=3`, '-frames:v', '1', path.join(out, d + '_sheet.jpg')])]);
	console.log(d, t.length, 'frames', dur.toFixed(1) + 's', (t.length / dur).toFixed(0) + ' fps');
}
(async () => { await Promise.all([0, 1, 2, 3].map(async () => { while (clips.length) { const c = clips.shift(); try { await one(c); } catch (e) { console.log(c, e.message.slice(0, 400)); } } })); })();
