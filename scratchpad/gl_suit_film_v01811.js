// v0.18.11 Green Lantern suit-up film: installs / removes the (never shipped) harness and turns its frames into MP4s + sheets.
// node scratchpad/gl_suit_film_v01811.js install | remove | encode <harness out dir> <dest dir>     (from the checkout root)
const fs = require('fs'), path = require('path'), run = require('util').promisify(require('child_process').execFile);
const C = 'src/client/java/com/projecthero/mod/client/', MODJ = 'src/main/resources/fabric.mod.json';
const FF = 'C:/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe';
const mixj = fs.readdirSync('src/client/resources').filter(f => f.endsWith('mixins.json')).map(f => 'src/client/resources/' + f)[0];
const cmd = process.argv[2], EP = 'com.projecthero.mod.client.GlSuitFilmHarness';
if (cmd === 'install') {
	fs.copyFileSync('scratchpad/GlSuitFilmHarness.v01811.java.txt', C + 'GlSuitFilmHarness.java');
	for (const m of ['Cam', 'Frame']) {
		fs.writeFileSync(C + 'mixin/GlSuitFilm' + m + 'Mixin.java', fs.readFileSync('scratchpad/SuitUpFilm' + m + 'Mixin.v01811.java.txt', 'utf8')
			.replace(/SuitUpFilm/g, 'GlSuitFilm').replace(/suitUpFilm/g, 'glSuitFilm').replace(/\t\tvar fol = [\s\S]*?\n\t\t\}\r?\n(?=\t\tif \(pos)/, ''));
	}
	let j = fs.readFileSync(MODJ, 'utf8');
	fs.writeFileSync(MODJ, j.replace(/("client"\s*:\s*\[)/, '$1\n\t\t\t"' + EP + '",'));
	j = fs.readFileSync(mixj, 'utf8');
	fs.writeFileSync(mixj, j.replace(/("client"\s*:\s*\[)/, '$1\n\t\t"GlSuitFilmCamMixin",\n\t\t"GlSuitFilmFrameMixin",'));
} else if (cmd === 'remove') {
	for (const f of [C + 'GlSuitFilmHarness.java', C + 'mixin/GlSuitFilmCamMixin.java', C + 'mixin/GlSuitFilmFrameMixin.java']) fs.rmSync(f, { force: true });
	fs.writeFileSync(MODJ, fs.readFileSync(MODJ, 'utf8').replace('\n\t\t\t"' + EP + '",', ''));
	fs.writeFileSync(mixj, fs.readFileSync(mixj, 'utf8').replace('\n\t\t"GlSuitFilmCamMixin",\n\t\t"GlSuitFilmFrameMixin",', ''));
} else {
	const src = process.argv[3], out = process.argv[4];
	fs.mkdirSync(out, { recursive: true });
	Promise.all(fs.readdirSync(src).map(async d => {
		const dir = path.join(src, d, 'screenshots');
		if (!fs.existsSync(dir)) return;
		const n = fs.readdirSync(dir).length, seq = path.join(dir, 'f%04d.png'), v = ['-c:v', 'libx264', '-crf', '20', '-pix_fmt', 'yuv420p'];
		await run(FF, ['-y', '-v', 'error', '-threads', '2', '-framerate', '60', '-i', seq, ...v, path.join(out, d + '.mp4')]);
		await run(FF, ['-y', '-v', 'error', '-threads', '2', '-framerate', '30', '-i', seq, ...v, path.join(out, d + '_half.mp4')]);
		const pick = Array.from({ length: 20 }, (_, i) => 'eq(n\\,' + Math.round(8 + i * (n - 20) / 19) + ')').join('+');
		await run(FF, ['-y', '-v', 'error', '-i', seq, '-vf', "select='" + pick + "'" + (/_fp|tab_film|crowd/.test(d) ? '' : ',crop=ih*0.8:ih') + ",scale=300:-2,tile=5x4:padding=3", '-frames:v', '1', '-fps_mode', 'vfr', path.join(out, d + '_sheet.jpg')]);
		console.log(d, n);
	})).catch(e => { console.error(e.stderr || e); process.exit(1); });
}
