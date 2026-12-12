// v0.18.5 Hellflame heat-bar film: node scratchpad/hellflame/hellflame_heat_film_v0185.js on|off|post (run from the checkout root).
const fs = require('fs'), path = require('path'), { execFileSync } = require('child_process');
const mode = process.argv[2] || 'on';
const H = 'src/client/java/com/projecthero/mod/client/HellflameHeatFilmHarness.java';
const f = 'src/main/resources/fabric.mod.json';
const c = '"com.projecthero.mod.client.ProjectHeroModClient"', d = c + ', "com.projecthero.mod.client.HellflameHeatFilmHarness"';
if (mode === 'on' || mode === 'off') {
	let t = fs.readFileSync(f, 'utf8');
	if (mode === 'on' && !t.includes('HellflameHeatFilmHarness')) t = t.replace(c, d);
	if (mode === 'off') t = t.replace(d, c);
	JSON.parse(t); fs.writeFileSync(f, t);
	if (mode === 'on') fs.copyFileSync('scratchpad/hellflame/HellflameHeatFilmHarness.v0185.java.txt', H);
	else if (fs.existsSync(H)) fs.unlinkSync(H);
	console.log(mode === 'on' ? 'hooked' : 'unhooked');
} else {
	const FF = 'C:/Users/ethan/AppData/Local/CapCut/Apps/9.5.0.4050/ffmpeg.exe';
	const src = path.join('run', 'hellheat_out'), out = path.join('docs', 'screenshots', 'v0.18.5', 'hellflame_heat');
	fs.mkdirSync(out, { recursive: true });
	const shots = path.join(src, 'screenshots');
	if (fs.existsSync(shots)) for (const g of fs.readdirSync(shots).filter(g => g.endsWith('.png'))) fs.copyFileSync(path.join(shots, g), path.join(out, g));
	const film = path.join(src, 'heat', 'screenshots', 'screenshots');
	const frames = fs.readdirSync(film).filter(g => /^f\d{3,}\.png$/.test(g)).sort();
	const pick = [];
	for (let i = 0; i < 16; i++) pick.push(path.join(film, frames[Math.round(i * (frames.length - 1) / 15)]));
	execFileSync('node', [path.join('scratchpad', 'contact_sheet.js'), path.join(out, 'hellflame_heat_sheet.png'), '4', '0.5', ...pick]);
	execFileSync(FF, ['-y', '-loglevel', 'error', '-framerate', '20', '-i', path.join(film, 'f%03d.png'), '-vf', 'scale=854:-2', '-c:v', 'h264_mf',
		'-b:v', '4M', '-pix_fmt', 'yuv420p', path.join(out, 'hellflame_heat.mp4')]);
	console.log('frames', frames.length);
}
