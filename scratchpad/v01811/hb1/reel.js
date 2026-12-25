// node reel.js <film dir> out.mp4 sheet.png <from> <to> "swap_x_frontR=CHEST" ...   (one labelled reel of the "R" jobs, and a sheet: one row a clip)
'use strict';
const fs = require('fs'), path = require('path'), cp = require('child_process');
const FF = process.env.HB2_FF || 'C:/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe';
const [dir, out, sheet, a, b, ...clips] = process.argv.slice(2), FONT = "fontfile='C\\:/Windows/Fonts/arialbd.ttf'";
const run = args => { const r = cp.spawnSync(FF, ['-y', '-loglevel', 'error', ...args], { stdio: 'inherit' }); if (r.status) process.exit(1); };
const parts = [], rows = [];
clips.forEach((c, n) => {
	const [v, label] = c.split('='), d = path.join(dir, v), pic = i => path.resolve(d, 'screenshots', `f${String(i).padStart(4, '0')}.png`).replace(/\\/g, '/');
	const all = fs.readFileSync(path.join(d, 'times.txt'), 'utf8').trim().split(/\r?\n/).map(l => l.split(' ').map(Number)), t = all.filter(x => x[1] >= +a && x[1] <= +b);
	const l = path.join(dir, `reel${n}.txt`), m = path.join(dir, `reel${n}.mp4`), s = path.join(dir, `reel${n}.png`);
	fs.writeFileSync(l, t.map((x, i) => `file '${pic(x[0])}'\nduration ${((i + 1 < t.length ? t[i + 1][1] - x[1] : 0.333) / 20).toFixed(5)}`).join('\n') + '\n');
	const box = (size, y) => `drawtext=${FONT}:text='${label}':fontsize=${size}:fontcolor=white:box=1:boxcolor=black@0.6:boxborderw=8:x=(w-tw)/2:y=${y}`;
	run(['-f', 'concat', '-safe', '0', '-i', l, '-vf', `fps=60,scale=trunc(iw/2)*2:trunc(ih/2)*2,${box(24, 'h-th-' + (/_fp/.test(v) ? 130 : 20))}`, '-c:v', 'libx264', '-pix_fmt', 'yuv420p', '-crf', '21', m]);
	// hit, hit, broken, called, pod, open / off, middle, new one on, done
	fs.writeFileSync(l, [30, 62, 80, 100, 128, 180, 196, 214, 232, 246, 262, 285].map(w => `file '${pic(all.reduce((p, x) => Math.abs(x[1] - w) < Math.abs(p[1] - w) ? x : p)[0])}'\nduration 1`).join('\n') + '\n');
	run(['-f', 'concat', '-safe', '0', '-i', l, '-vf', `scale=300:-2,tile=12x1:padding=2,${box(18, 'h-th-6').replace('(w-tw)/2', '8')}`, '-frames:v', '1', '-update', '1', s]);
	parts.push(m); rows.push(s);
});
const j = path.join(dir, 'reel.txt');
fs.writeFileSync(j, parts.map(p => `file '${path.resolve(p).replace(/\\/g, '/')}'`).join('\n') + '\n');
run(['-f', 'concat', '-safe', '0', '-i', j, '-c', 'copy', '-movflags', '+faststart', out]);
run([...rows.flatMap(r => ['-i', r]), '-filter_complex', `vstack=${rows.length}`, '-frames:v', '1', '-update', '1', sheet]);
