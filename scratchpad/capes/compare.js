// node scratchpad/capes/compare.js <harness out dir> <dest dir> <clip> [from tick] [to tick] : <clip>_old | <clip> side by side, matched on game time -> MP4, slowed MP4, sheet
const fs = require('fs'), path = require('path'), run = require('util').promisify(require('child_process').execFile);
const FF = 'C:/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe';
const [src, out, clip, from = 0, to = 1e9] = process.argv.slice(2);
function list(d) {
	const dir = path.resolve(src, d), t = fs.readFileSync(path.join(dir, 'times.txt'), 'utf8').trim().split(/\s+/).map(Number), base = Math.floor(t[0]);
	const f = i => path.join(dir, 'screenshots', `f${String(i).padStart(5, '0')}.png`).replace(/\\/g, '/');
	const s = t.map((x, i) => ({ x: i ? x - base : 0, i })).filter(o => fs.existsSync(f(o.i)));
	const a = +from, b = Math.min(+to, s[s.length - 1].x), keep = s.filter((o, j) => (s[j + 1]?.x ?? 1e9) > a && o.x < b);
	const p = path.join(dir, 'cmp.txt');
	fs.writeFileSync(p, keep.map((o, j) => `file '${f(o.i)}'\nduration ${(Math.max(0.001, Math.min(b, keep[j + 1]?.x ?? b) - Math.max(a, o.x)) / 20).toFixed(5)}`).join('\n') + `\nfile '${f(keep[keep.length - 1].i)}'\n`);
	return { p, dur: (b - a) / 20 };
}
(async () => {
	const o = list(clip + '_old'), n = list(clip), dur = Math.min(o.dur, n.dur), dest = path.join(out, `compare_${clip}`);
	const label = (t, c) => `fps=60,crop=560:470:40:5,drawbox=x=0:y=0:w=iw:h=34:color=black@0.65:t=fill,drawtext=fontfile='C\\:/Windows/Fonts/arialbd.ttf':text='${t}':x=(w-tw)/2:y=7:fontsize=22:fontcolor=${c}`;
	const inp = ['-y', '-v', 'error', '-f', 'concat', '-safe', '0', '-i', o.p, '-f', 'concat', '-safe', '0', '-i', n.p];
	const both = `[0:v]${label('OLD', 'white')}[a];[1:v]${label('NEW', 'yellow')},drawbox=x=0:y=0:w=2:h=ih:color=black:t=fill[b];[a][b]hstack=2`;
	const enc = r => ['-r', '60', '-c:v', 'h264_mf', '-b:v', r, '-pix_fmt', 'yuv420p', '-movflags', '+faststart'];
	await run(FF, [...inp, '-filter_complex', both, '-t', String(dur), ...enc('7M'), dest + '.mp4']);
	await Promise.all([run(FF, ['-y', '-v', 'error', '-i', dest + '.mp4', '-vf', 'setpts=3*PTS', ...enc('3M'), dest + '_slow.mp4']),
		run(FF, ['-y', '-v', 'error', '-i', dest + '.mp4', '-vf', `fps=${(28 / dur).toFixed(4)},scale=600:-2,tile=4x7:padding=5:color=white`, '-frames:v', '1', dest + '_sheet.jpg'])]);
	console.log(clip, dur.toFixed(1) + 's');
})().catch(e => { console.log(clip, e.message.slice(0, 600)); process.exit(1); });
