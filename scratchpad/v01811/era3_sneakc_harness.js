// v0.18.11 Sentry Age Sneak + C films: node scratchpad/v01811/era3_sneakc_harness.js install | remove | film <harness out dir>   (from the checkout root)
const fs = require('fs'), path = require('path'), { execFileSync } = require('child_process');
const root = process.cwd(), mode = process.argv[2], N = 'EraThreeSneakCHarness', C = 'EraThreeSneakCCamMixin';
const H = path.join(root, `src/client/java/com/projecthero/mod/client/${N}.java`), M = path.join(root, `src/client/java/com/projecthero/mod/client/mixin/${C}.java`);
const MJ = path.join(root, 'src/client/resources/projecthero.client.mixins.json'), FM = path.join(root, 'src/main/resources/fabric.mod.json');
const read = f => fs.readFileSync(path.join(root, 'scratchpad', f), 'utf8').replace(/\r\n/g, '\n');
function edit(f, fn) { let t = fs.readFileSync(f, 'utf8'); const crlf = t.includes('\r\n'); t = fn(t.replace(/\r\n/g, '\n')); fs.writeFileSync(f, crlf ? t.replace(/\n/g, '\r\n') : t); }
if (mode === 'install') {
	const h = read(N + '.v01811.java.txt');
	fs.writeFileSync(H, h.slice(h.indexOf('package ')));
	fs.writeFileSync(M, read('EraThreeFilmCamMixin.v01811.java.txt').replace(/EraThreeFilmCamMixin/g, C).replace(/EraThreeFilmHarness/g, N).replace('eraThreeFilmCam', 'eraThreeSneakCCam')
		.replace(/\t\tvar fol =[\s\S]*?\n\t\t}\n(?=\t\tif \(pos == null)/, ''));
	edit(MJ, t => t.includes(C) ? t : t.replace('"mixins": [\n', '"mixins": [\n\t\t"' + C + '",\n'));
	edit(FM, t => t.includes(N) ? t : t.replace('"com.projecthero.mod.client.ProjectHeroModClient"', '"com.projecthero.mod.client.ProjectHeroModClient",\n\t\t\t"com.projecthero.mod.client.' + N + '"'));
} else if (mode === 'remove') {
	fs.rmSync(H, { force: true }); fs.rmSync(M, { force: true });
	edit(MJ, t => t.replace('\t\t"' + C + '",\n', ''));
	edit(FM, t => t.replace(',\n\t\t\t"com.projecthero.mod.client.' + N + '"', ''));
} else {
	const FF = 'C:/Users/ethan/AppData/Local/CapCut/Apps/9.5.0.4050/ffmpeg.exe', src = process.argv[3], out = path.join(root, 'docs/screenshots/v0.18.11/iron_man_sneak_c');
	fs.mkdirSync(out, { recursive: true });
	for (const dir of fs.readdirSync(src)) {
		const film = path.join(src, dir, 'screenshots');
		if (!fs.existsSync(film)) continue;
		const frames = fs.readdirSync(film).filter(f => /^f\d{4}\.png$/.test(f)).sort(), pick = [];
		for (let i = 0; i < 16; i++) pick.push(path.join(film, frames[Math.round(i * (frames.length - 1) / 15)]));
		execFileSync('node', [path.join(root, 'scratchpad/contact_sheet.js'), path.join(out, dir + '_sheet.png'), '4', '0.5', ...pick]);
		execFileSync(FF, ['-y', '-loglevel', 'error', '-framerate', '20', '-i', path.join(film, 'f%04d.png'), '-vf', 'scale=960:-2', '-c:v', 'h264_mf', '-b:v', '4M', '-pix_fmt', 'yuv420p', path.join(out, dir + '.mp4')]);
		console.log(dir, frames.length);
	}
}
console.log(mode, 'done');
