// The "above" plan of petarmor/PetArmourFilm (60 frames a second of game time) -> <out>.mp4 + <out>_sheet.jpg. node film.js <out base> <slow,slow,..|-> <harness dir>...
const fs = require('fs'), path = require('path'), cp = require('child_process');
const FF = 'C:/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe', [out, slowly, ...dirs] = process.argv.slice(2), T = path.resolve(out) + '_tmp', COLS = 9;
fs.mkdirSync(T, { recursive: true }); fs.copyFileSync('C:/Windows/Fonts/segoeuib.ttf', T + '/f.ttf');
const MARK = { mark_2: 'Mark VI', mark_6: 'Mark VII', mark_vii: 'Mark VIII', mark_9: 'Mark IX', mark_11: 'Mark XI', mark_12: 'Mark XII', mark_14: 'Mark XIII', mark_15: 'Mark XIV' };
const NOTE = { ride: 'with a rider', sit: 'sitting', low: 'under a low roof', back: 'called back half way', gone: 'gone half way', ai: 'free to walk', bumpy: 'on uneven ground' };
const run = a => new Promise((r, j) => cp.execFile(FF, ['-nostdin', '-y', '-v', 'error', ...a], { cwd: T, maxBuffer: 1e8 }, (e, o, s) => e ? j(new Error(s || e)) : r()));
(async () => {
	const list = [], work = [], jobs = dirs.flatMap(d => fs.readdirSync(d).filter(n => /_1$/.test(n)).map(n => [path.resolve(d, n, 'screenshots').replace(/\\/g, '/'), n]));
	jobs.forEach(([p, n], i) => {
		const [, kind, note, mark] = n.match(/^\d+_([a-z_]+?)(?:-(\w+?))?_(mark_.+)_1$/), all = fs.readdirSync(p).length, slow = slowly.split(',').includes(kind + (note ? '-' + note : ''));
		const name = kind.replace('wolf', 'dog').replace('_', ' ').replace(/^./, c => c.toUpperCase()) + (note ? ' ' + NOTE[note] : '') + ', ' + (MARK[mark] || mark);
		for (const s of slow ? [0, 1] : [0]) {
			fs.writeFileSync(`${T}/${i}_${s}.txt`, name + (s ? ' (3x slower)' : '')); list.push(`file ${i}_${s}.mp4`);
			const from = s ? Math.floor(all * 0.25) : 0;
			work.push(['-framerate', s ? '20' : '60', '-start_number', String(from), '-i', p + '/f%04d.png', '-vf', `scale=960:540:force_original_aspect_ratio=increase:flags=lanczos,crop=960:540,drawtext=fontfile=f.ttf:textfile=${i}_${s}.txt:fontsize=22:fontcolor=white:box=1:boxcolor=black@0.6:boxborderw=7:x=12:y=12,fps=30,setsar=1`, '-c:v', 'libx264', '-crf', '21', '-pix_fmt', 'yuv420p', '-threads', '3', `${i}_${s}.mp4`]);
		}
		const inputs = [], a0 = Math.floor(all * 0.22); for (let k = 0; k < COLS; k++) inputs.push('-i', `${p}/f${String(a0 + Math.round(k * (all - 1 - a0) / (COLS - 1))).padStart(4, '0')}.png`);
		work.push([...inputs, '-filter_complex', [...Array(COLS)].map((_, k) => `[${k}]scale=400:300:force_original_aspect_ratio=increase,crop=400:300[a${k}]`).join(';') + ';' + [...Array(COLS)].map((_, k) => `[a${k}]`).join('') + `hstack=inputs=${COLS},drawtext=fontfile=f.ttf:textfile=${i}_0.txt:fontsize=24:fontcolor=white:box=1:boxcolor=black@0.6:boxborderw=6:x=8:y=8`, '-frames:v', '1', `r${i}.png`]);
	});
	while (work.length) await Promise.all(work.splice(0, 4).map(run));
	fs.writeFileSync(T + '/list.txt', list.join('\n'));
	await run(['-f', 'concat', '-i', 'list.txt', '-c', 'copy', '-movflags', '+faststart', path.resolve(out + '.mp4')]);
	await run([...jobs.flatMap((_, i) => ['-i', `r${i}.png`]), ...(jobs.length > 1 ? ['-filter_complex', jobs.map((_, k) => `[${k}]`).join('') + `vstack=inputs=${jobs.length}`] : []), '-frames:v', '1', '-q:v', '3', path.resolve(out + '_sheet.jpg')]);
	fs.rmSync(T, { recursive: true, force: true }); console.log(jobs.length, 'films');
})().catch(e => { console.error(e.message); process.exit(1); });
