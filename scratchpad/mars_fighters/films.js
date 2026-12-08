// run/mf_out/film_* -> docs/screenshots/v0.18.2/mars/<name>.mp4 + <name>_sheet.png, then the frames go.   node scratchpad/mars_fighters/films.js [name...]
const fs = require('fs'), path = require('path'), { execFileSync } = require('child_process');
const FF = 'C:/Users/ethan/AppData/Local/CapCut/Apps/9.5.0.4050/ffmpeg.exe', base = path.resolve('run/mf_out'), out = path.resolve('docs/screenshots/v0.18.2/mars/fighters');
fs.mkdirSync(out, { recursive: true });
for (const dir of fs.readdirSync(base).filter(d => d.startsWith('film_') && (process.argv.length < 3 || process.argv.includes(d.slice(5))))) {
	const film = path.join(base, dir, 'screenshots'), name = dir.slice(5);
	const frames = fs.readdirSync(film).filter(f => fs.readFileSync(path.join(film, f)).subarray(-8, -4).toString() === 'IEND').sort();
	if (frames.length < 16) { console.log('too short', name, frames.length); continue; }
	const pick = Array.from({ length: 16 }, (_, i) => path.join(film, frames[Math.round((i + 0.5) * (frames.length - 1) / 16)]));
	execFileSync('node', ['scratchpad/contact_sheet.js', path.join(out, name + '_sheet.png'), '4', '0.45', ...pick]);
	const list = path.join(film, 'list.txt');
	fs.writeFileSync(list, frames.map(f => `file '${f}'\nduration 0.1`).join('\n'));
	execFileSync(FF, ['-y', '-loglevel', 'error', '-f', 'concat', '-safe', '0', '-i', list, '-vf', 'fps=10,scale=720:-2', '-c:v', 'h264_mf', '-b:v', '800k', '-pix_fmt', 'yuv420p', path.join(out, name + '.mp4')]);
	fs.rmSync(path.join(base, dir), { recursive: true, force: true });
	console.log(name, frames.length / 10 + ' s', (fs.statSync(path.join(out, name + '.mp4')).size / 1e6).toFixed(1) + ' MB');
}
