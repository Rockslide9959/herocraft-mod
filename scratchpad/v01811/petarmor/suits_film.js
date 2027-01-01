// The "suits" plan of PetArmourFilm (60 frames a second of game time) -> <out>_on.mp4 / <out>_off.mp4 + a sheet each. node suits_film.js <out base> <on|off> <harness dir>...
const fs = require('fs'), path = require('path'), cp = require('child_process'), os = require('os');
const FF = 'C:/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe', [out, half, ...dirs] = process.argv.slice(2), T = out + '_' + half + '_tmp';
fs.mkdirSync(T, { recursive: true }); fs.copyFileSync('C:/Windows/Fonts/segoeuib.ttf', T + '/f.ttf');
const MARK = { mark_2: "Mark VI", mark_6: "Mark VII", mark_vii: "Mark VIII", mark_9: "Mark IX", mark_11: "Mark XI", mark_12: "Mark XII", mark_14: "Mark XIII", mark_15: "Mark XIV", mark_16: "Mark XVI" };
const run = a => new Promise((r, j) => cp.execFile(FF, ['-nostdin', '-y', '-v', 'error', ...a], { cwd: T, maxBuffer: 1e8 }, (e, o, s) => e ? j(new Error(s || e)) : r()));
const jobs = dirs.flatMap(d => fs.readdirSync(d).filter(n => /_1$/.test(n)).map(n => [path.resolve(d), n.slice(0, -2)]));
const n = p => fs.existsSync(p) ? fs.readdirSync(p).length : 0;
// real time: every other frame at 30; slow: every frame at 20, so three times slower
const parts = half === 'on' ? [[1, 0, 1, 0], [2, 0, 1, 0], [3, 0, 0.6, 0], [2, 0.55, 1, 1]] : [[3, 0.75, 1, 0], [4, 0, 1, 0], [5, 0, 1, 0], [4, 0.2, 0.75, 1]];
(async () => {
	const list = [], rows = [], work = [];
	jobs.forEach(([d, j], i) => {
		const [, kind, mark] = j.match(/^\d+_(.+)_(mark_.+)$/), name = kind.replace('wolf', 'dog').replace(/_/g, ' ').replace(/^./, c => c.toUpperCase());
		const mr = fs.existsSync(path.join(d, 'parts.txt')) && fs.readFileSync(path.join(d, 'parts.txt'), 'utf8').includes(kind);
		parts.forEach(([st, a, z, slow], q) => {
			const p = path.join(d, j + '_' + st, 'screenshots').replace(/\\/g, '/'), all = n(p), from = Math.floor(all * a), count = Math.max(2, Math.floor(all * z) - from), f = `s${i}_${q}`;
			if (!all) { console.log('no frames', j, st); return; }
			fs.writeFileSync(`${T}/${f}.txt`, `${name}, ${MARK[mark] || mark}${mr && half === 'on' ? ', Micro-Repeaters' : ''}${slow ? ' (3x slower)' : ''}`);
			const txt = `drawtext=fontfile=f.ttf:textfile=${f}.txt:fontsize=22:fontcolor=white:box=1:boxcolor=black@0.6:boxborderw=7:x=12:y=12`;
			list.push(`file ${f}.mp4`);
			work.push(['-framerate', slow ? '20' : '60', '-start_number', String(from), '-i', p + '/f%04d.png', '-frames:v', String(slow ? Math.floor(count * 1.5) : Math.floor(count / 2)), '-vf', `scale=960:540:force_original_aspect_ratio=increase:flags=lanczos,crop=960:540,${txt},fps=30,setsar=1`, '-c:v', 'libx264', '-crf', '21', '-pix_fmt', 'yuv420p', '-threads', '3', f + '.mp4']);
		});
		const seen = parts.filter(q => !q[3]).flatMap(([st, a, z]) => { const p = path.join(d, j + '_' + st, 'screenshots'), all = n(p); return Array.from({ length: Math.max(0, Math.floor(all * z) - Math.floor(all * a)) }, (_, k) => path.join(p, `f${String(Math.floor(all * a) + k).padStart(4, '0')}.png`)); });
		if (!seen.length) return;
		const inputs = []; for (let k = 0; k < 8; k++) inputs.push('-i', seen[Math.round(k * (seen.length - 1) / 7)]);
		work.push([...inputs, '-filter_complex', [...Array(8)].map((_, k) => `[${k}]scale=480:270:force_original_aspect_ratio=increase,crop=480:270[a${k}]`).join(';') + ';' + [...Array(8)].map((_, k) => `[a${k}]`).join('') + `hstack=inputs=8,drawtext=fontfile=f.ttf:textfile=s${i}_1.txt:fontsize=26:fontcolor=white:box=1:boxcolor=black@0.6:boxborderw=7:x=8:y=8`, '-frames:v', '1', `r${i}.png`]); rows.push(i);
	});
	while (work.length) await Promise.all(work.splice(0, 4).map(run));
	fs.writeFileSync(T + '/list.txt', list.join('\n'));
	await run(['-f', 'concat', '-i', 'list.txt', '-c', 'copy', '-movflags', '+faststart', path.resolve(`${out}_${half}.mp4`)]);
	await run([...rows.flatMap(i => ['-i', `r${i}.png`]), ...(rows.length > 1 ? ['-filter_complex', rows.map((_, k) => `[${k}]`).join('') + `vstack=inputs=${rows.length}`] : []), '-frames:v', '1', '-q:v', '3', path.resolve(`${out}_${half}_sheet.jpg`)]);
	fs.rmSync(T, { recursive: true, force: true }); console.log(half, jobs.length, 'animals');
})().catch(e => { console.error(e.message); process.exit(1); });
