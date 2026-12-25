// node scratchpad/v01811/dogclimb/film.js install|remove  |  cut <out base> <crop w:h:x:y or -> <title=dir[@slow]>...   (sheet: 12 stills a row of the unslowed ones)
const fs = require('fs'), path = require('path'), cp = require('child_process'), H = 'src/client/java/com/projecthero/mod/client/DogClimbFilm.java', FM = 'src/main/resources/fabric.mod.json';
const [mode, out, crop, ...segs] = process.argv.slice(2);
if (mode !== 'cut') {
	let t = fs.readFileSync(FM, 'utf8').replace(/,\r?\n\t\t\t"com\.projecthero\.mod\.client\.DogClimbFilm"/, '');
	if (mode === 'install') {
		const s = fs.readFileSync('scratchpad/DogClimbFilm.v01811.java.txt', 'utf8'); fs.writeFileSync(H, s.slice(s.indexOf('package ')));
		t = t.replace('"com.projecthero.mod.client.ProjectHeroModClient"', '"com.projecthero.mod.client.ProjectHeroModClient",\n\t\t\t"com.projecthero.mod.client.DogClimbFilm"');
	} else fs.rmSync(H, { force: true });
	fs.writeFileSync(FM, t); return;
}
const FF = 'C:/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe', T = out + '_tmp'; fs.mkdirSync(T, { recursive: true }); fs.copyFileSync('C:/Windows/Fonts/segoeuib.ttf', T + '/f.ttf');
const run = a => new Promise((r, j) => cp.execFile(FF, ['-nostdin', '-y', '-v', 'error', ...a], { cwd: T, maxBuffer: 1e8 }, (e, o, s) => e ? j(new Error(s || e)) : r()));
const txt = (f, s) => `drawtext=fontfile=f.ttf:textfile=${f}:fontsize=${s}:fontcolor=white:box=1:boxcolor=black@0.6:boxborderw=7:x=12:y=12`, cr = crop === '-' ? '' : `crop=${crop},`;
(async () => {
	const rows = [];
	await Promise.all(segs.map(async (g, i) => {
		const [title, rest] = g.split('='), [dir, slow = '1'] = rest.split('@'), p = path.resolve(dir, 'screenshots').replace(/\\/g, '/'), n = fs.readdirSync(p).length;
		fs.writeFileSync(`${T}/l${i}.txt`, title + (slow === '1' ? '' : ` (${slow}x slower)`));
		await run(['-framerate', String(60 / slow), '-i', p + '/f%04d.png', '-vf', `${cr}scale=854:480:force_original_aspect_ratio=decrease:flags=lanczos,pad=854:480:-1:-1,${txt(`l${i}.txt`, 20)},fps=60,setsar=1`, '-c:v', 'libx264', '-crf', '20', '-pix_fmt', 'yuv420p', '-threads', '3', `s${i}.mp4`]);
		if (slow === '1') { rows.push(i); const k = Math.max(1, Math.floor((n - 20) / 12)); await run(['-start_number', '10', '-i', p + '/f%04d.png', '-vf', `select='not(mod(n,${k}))',${cr}scale=400:-2,tile=6x2:padding=3,${txt(`l${i}.txt`, 18)}`, '-frames:v', '1', `r${i}.png`]); }
	}));
	fs.writeFileSync(T + '/list.txt', segs.map((_, i) => `file s${i}.mp4`).join('\n')); rows.sort((a, b) => a - b);
	await run(['-f', 'concat', '-i', 'list.txt', '-c', 'copy', '-movflags', '+faststart', path.resolve(out + '.mp4')]);
	await run([...rows.flatMap(i => ['-i', `r${i}.png`]), ...(rows.length > 1 ? ['-filter_complex', `${rows.map((_, k) => `[${k}]`).join('')}vstack=inputs=${rows.length}`] : []), '-q:v', '3', '-frames:v', '1', path.resolve(out + '_sheet.jpg')]);
	fs.rmSync(T, { recursive: true, force: true }); console.log(out, 'ok');
})().catch(e => { console.error(e.message); process.exit(1); });
