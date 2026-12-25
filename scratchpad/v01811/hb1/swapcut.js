// node swapcut.js <film dir> out.mp4 <from tick> <to tick> view,view,...   (each view at normal speed, then the first one again at half speed; frames of Hb1FilmHarness "swap:" jobs)
'use strict';
const fs = require('fs'), path = require('path'), cp = require('child_process');
const FF = process.env.HB2_FF || 'C:/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe';
const [dir, out, a, b, views] = process.argv.slice(2), list = [];
const add = (v, slow) => {
	const d = path.join(dir, v), t = fs.readFileSync(path.join(d, 'times.txt'), 'utf8').trim().split(/\r?\n/).map(l => l.split(' ').map(Number)).filter(x => x[1] >= +a && x[1] <= +b);
	t.forEach((x, i) => list.push(`file '${path.resolve(d, 'screenshots', `f${String(x[0]).padStart(4, '0')}.png`).replace(/\\/g, '/')}'\nduration ${((i + 1 < t.length ? t[i + 1][1] - x[1] : 0.333) / 20 * slow).toFixed(5)}`));
};
const vs = views.split(',');
vs.forEach(v => add(v, 1)); vs.forEach(v => add(v, 2));
const f = path.join(dir, 'cut_' + path.basename(out) + '.txt');
fs.writeFileSync(f, list.join('\n') + '\n');
const r = cp.spawnSync(FF, ['-y', '-loglevel', 'error', '-f', 'concat', '-safe', '0', '-i', f, '-vf', 'fps=60,scale=trunc(iw/2)*2:trunc(ih/2)*2', '-c:v', 'libx264', '-pix_fmt', 'yuv420p', '-crf', '21', '-movflags', '+faststart', out], { stdio: 'inherit' });
process.exit(r.status);
