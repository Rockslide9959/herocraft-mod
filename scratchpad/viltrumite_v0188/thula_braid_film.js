// v0.18.8: ThulaBraidHarness output -> docs/screenshots/v0.18.8/viltrumite_invasion/thula_braid: stills, and every film_* as an MP4 (10 fps, a frame every 2 ticks) + a sheet.
//   node scratchpad/viltrumite_v0188/thula_braid_film.js <out dir> [frames on the sheet]
const fs = require('fs'), path = require('path'), { execFileSync } = require('child_process');
const FF = 'C:/Users/ethan/AppData/Local/CapCut/Apps/9.5.0.4050/ffmpeg.exe', base = process.argv[2], N = +(process.argv[3] || 24), out = path.join(__dirname, '../../docs/screenshots/v0.18.8/viltrumite_invasion/thula_braid');
fs.mkdirSync(out, { recursive: true });
const shots = path.join(base, 'screenshots'); if (fs.existsSync(shots)) for (const f of fs.readdirSync(shots)) fs.copyFileSync(path.join(shots, f), path.join(out, f));
for (const dir of fs.readdirSync(base).filter(d => d.startsWith('film_'))) {
	const film = path.join(base, dir, 'screenshots'), name = dir.slice(5), fr = fs.readdirSync(film).filter(f => /^f\d+\.png$/.test(f) && fs.readFileSync(path.join(film, f)).subarray(-8, -4).toString() === 'IEND').sort();
	if (fr.length < 4) continue;
	const n = Math.min(N, fr.length); execFileSync('node', [path.join(__dirname, "../contact_sheet.js"), path.join(out, name + '_sheet.png'), '4', '0.5', ...Array.from({ length: n }, (_, i) => path.join(film, fr[Math.round(i * (fr.length - 1) / (n - 1))]))]);
	const tmp = path.join(film, '_seq'); fs.rmSync(tmp, { recursive: true, force: true }); fs.mkdirSync(tmp); fr.forEach((f, i) => fs.copyFileSync(path.join(film, f), path.join(tmp, String(i).padStart(4, '0') + '.png')));
	execFileSync(FF, ['-y', '-loglevel', 'error', '-framerate', '10', '-i', path.join(tmp, '%04d.png'), '-vf', 'scale=960:-2', '-c:v', 'h264_mf', '-b:v', '4M', '-pix_fmt', 'yuv420p', path.join(out, name + '.mp4')]);
	fs.rmSync(tmp, { recursive: true, force: true }); console.log(name, fr.length, 'frames');
}
