// node film.js <work dir> <suit texture dir> <skin.png> <sounds dir> <out base>     (compile first: javac -d <work>/out NanoRig.java NanoFilm.java)
// Renders every shot, lays the sounds to the same timeline, writes <out base>.mp4 and <out base>_sheet.jpg.
const fs = require('fs'), path = require('path'), { spawn, execFileSync, execFile } = require('child_process'), S = require('../suitup_sounds.js');
const [, , W, TEX, SKIN, SND, OUT, only] = process.argv, FF = S.FF, SR = S.SR, LIB = S.OUT;
const SHOTS = [
	['Mark 12 nanotech suit-up', 'up', 'front', 0, 5.75, 1], ['From behind', 'up', 'back', 0, 5.6, 1], ['Close up', 'up', 'close', 0, 5.6, 1], ['3x slower', 'up', 'front', .25, 5.5, 3],
	['Suit-down', 'down', 'front', -.4, 3.1, 1], ['Suit-down from behind', 'down', 'back', -.4, 3.1, 1], ['Suit-down, 3x slower', 'down', 'front', -.05, 2.95, 3] ];
const plates = execFileSync('java', ['-cp', W + '/out', 'NanoRig', 'plates']).toString().trim().split(/\r?\n/).map(l => l.split(' ').map(Number)).sort((a, b) => a[0] - b[0]);
// [time, sound, loudness, rate, backwards]; names without nano_ are the suit-up sounds already in the mod (same reel)
const UP = [[.355, 'nano_tap', 1], [.39, 'nano_wake', .5], [.42, 'reactor_on_1', .28], [.56, 'nano_spread_1', .8], [1.50, 'nano_crawl_1', .75], [1.72, 'nano_crawl_3', .55, .92], [2.12, 'nano_crawl_2', .5],
	[2.40, 'nano_form', .55], [2.46, 'nano_spread_2', .55], [2.86, 'nano_crawl_1', .45, 1.08], [3.30, 'nano_crawl_3', .45, 1.1], [3.60, 'lock_2', .30], [3.80, 'lock_heavy_1', .34], [3.86, 'nano_off_1', .4, 1.15],
	[4.02, 'nano_helmet', 1], [4.19, 'faceplate_shut_1', .5], [4.42, 'reactor_on_2', .5], [4.72, 'nano_form', .32, .6], [4.76, 'nano_off_2', .3, .8]];
{ let last = -1, n = 0; for (const [t] of plates) if (t - last > .055) { UP.push([t, 'nano_plate_' + (n++ % 3 + 1), .30 + .12 * (n % 4 === 0), [1, 1.12, .9, 1.05][n % 4]]); last = t; } }
const DOWN = [[.06, 'reactor_on_2', .22, 1, 1], [.16, 'nano_off_1', .95], [.42, 'nano_crawl_1', .75], [.70, 'nano_crawl_3', .7, .95], [.95, 'nano_spread_2', .7], [1.28, 'nano_crawl_2', .6], [1.44, 'nano_spread_1', .7, 1, 1], [2.40, 'nano_wake', .4, 1, 1], [2.47, 'nano_tap', .95], [2.50, 'lock_1', .35], [2.56, 'reactor_on_2', .2, .8, 1]];
const cache = {}; function snd(n) { if (cache[n]) return cache[n]; let f = path.join(SND, n + '.wav'); if (!n.startsWith('nano_')) { f = path.join(W, n + '.wav'); execFileSync(FF, ['-nostdin', '-y', '-v', 'error', '-i', path.join(LIB, n + '.ogg'), '-ac', '1', '-ar', String(SR), f]); } return cache[n] = S.readWav(f); }
function track([, dir, , t0, t1, slow]) {
	const n = Math.round((t1 - t0) * slow * SR), y = new Float32Array(n);
	for (const [t, name, g, rate = 1, rev] of dir === 'up' ? UP : DOWN) { const x = snd(name), r = rate * (slow > 1 ? .55 : 1), at = Math.round((t - t0) * slow * SR), len = Math.floor(x.length / r) - 2; for (let i = 0; i < len; i++) { const j = at + i; if (j < 0 || j >= n) continue; let p = i * r; if (rev) p = x.length - 2 - p; const k = Math.floor(p); y[j] += (x[k] + (x[k + 1] - x[k]) * (p - k)) * g * .8 * (slow > 1 ? .85 : 1); } }
	const f = Math.min(n >> 1, SR * .12 | 0); for (let i = 0; i < f; i++) { y[i] *= i / f; y[n - 1 - i] *= i / f; } for (let i = 0; i < n; i++) y[i] = Math.tanh(y[i] * 1.1) / 1.1; return y;
}
fs.mkdirSync(W, { recursive: true }); fs.copyFileSync('C:/Windows/Fonts/segoeuib.ttf', W + '/f.ttf');
const run = (a) => new Promise((ok, no) => execFile(FF, ['-nostdin', '-y', '-v', 'error', ...a], { cwd: W }, (e, o, s) => e ? no(Error(s)) : ok()));
async function shot(s, i) {
	S.writeWav(`${W}/a${i}.wav`, track(s)); fs.writeFileSync(`${W}/l${i}.txt`, s[0]);
	const j = spawn('java', ['-Dthreads=' + (process.env.THREADS || 6), '-cp', W + '/out', 'NanoFilm', 'clip', TEX, SKIN, '-', s[1], s[2], ...s.slice(3).map(String)], { stdio: ['ignore', 'pipe', 'inherit'] });
	const f = spawn(FF, ['-y', '-v', 'error', '-f', 'rawvideo', '-pix_fmt', 'rgb24', '-s', '1280x720', '-r', '60', '-i', '-', '-i', `a${i}.wav`, '-vf', `drawtext=fontfile=f.ttf:textfile=l${i}.txt:fontsize=26:fontcolor=white:box=1:boxcolor=black@0.45:boxborderw=9:x=24:y=24`, '-c:v', 'libx264', '-preset', 'medium', '-crf', '19', '-pix_fmt', 'yuv420p', '-c:a', 'aac', '-b:a', '192k', '-shortest', `s${i}.mp4`], { cwd: W, stdio: ['pipe', 'inherit', 'inherit'] });
	j.stdout.pipe(f.stdin); await new Promise((ok, no) => f.on('close', c => c ? no(Error('ffmpeg ' + c)) : ok())); console.log(s[0], 'done');
}
(async () => {
	const ids = SHOTS.map((_, i) => i).filter(i => !only || only.split(',').includes(String(i))); const q = [...ids]; await Promise.all([0, 1].map(async () => { while (q.length) { const i = q.shift(); await shot(SHOTS[i], i); } }));
	fs.writeFileSync(W + '/list.txt', SHOTS.map((_, i) => `file s${i}.mp4`).join('\n')); await run(['-f', 'concat', '-i', 'list.txt', '-c', 'copy', '-movflags', '+faststart', path.resolve(OUT + '.mp4')]);
	// the sheet: suit-up from the front, from behind and close, then the suit-down, twelve stills each
	const rows = [[0, .05, 5.35], [1, .4, 5.0], [2, .3, 4.9], [4, .25, 3.0]]; await Promise.all(rows.map(([i, a, b], r) => run(['-ss', String(a), '-i', `s${i}.mp4`, '-vf', `fps=${11.5 / (b - a)},crop=560:720:360:0,scale=230:-2,tile=12x1:padding=3`, '-frames:v', '1', `r${r}.png`])));
	await run([...rows.flatMap((_, r) => ['-i', `r${r}.png`]), '-filter_complex', '[0][1][2][3]vstack=4', '-q:v', '2', '-frames:v', '1', path.resolve(OUT + '_sheet.jpg')]); console.log('film', (fs.statSync(OUT + '.mp4').size / 1e6).toFixed(1), 'MB');
})().catch(e => { console.error(e); process.exit(1); });
