// node ingame.js sheet <frame dir> out.png "t,t,..." [cols] [width]   |   node ingame.js mp4 <frame dir> out.mp4 [fps=40]      (frames of Hb1FilmHarness, times.txt beside them)
'use strict';
const fs = require('fs'), path = require('path'), cp = require('child_process');
const FF = process.env.HB2_FF || 'C:/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe';
const [mode, dir, out, a, b, c] = process.argv.slice(2);
const run = args => { const r = cp.spawnSync(FF, ['-y', '-loglevel', 'error', ...args], { stdio: 'inherit' }); if (r.status) process.exit(1); };
if (mode === 'mp4') run(['-framerate', a || '40', '-i', path.join(dir, 'screenshots/f%04d.png'), '-c:v', 'libx264', '-pix_fmt', 'yuv420p', '-crf', '20', '-vf', 'scale=trunc(iw/2)*2:trunc(ih/2)*2', '-movflags', '+faststart', out]);
else {
	const times = fs.readFileSync(path.join(dir, 'times.txt'), 'utf8').trim().split(/\r?\n/).map(l => l.split(' ').map(Number)).filter(x => x[1] >= 0), want = a.split(',').map(Number), cols = +(b || 5), w = +(c || 384);
	const pick = want.map(t => times.reduce((m, x) => Math.abs(x[1] - t) < Math.abs(m[1] - t) ? x : m)), list = path.join(dir, 'sheet.txt');
	fs.writeFileSync(list, pick.map(p => `file 'screenshots/f${String(p[0]).padStart(4, '0')}.png'\nduration 1`).join('\n') + '\n');
	run(['-f', 'concat', '-safe', '0', '-i', list, '-vf', `scale=${w}:-2,tile=${cols}x${Math.ceil(want.length / cols)}:padding=3`, '-frames:v', '1', '-update', '1', out]); console.log(pick.map(p => p[1]).join(' '));
}
