// v0.18.11 Era IV: EraFourFilmHarness output -> MP4 + frame sheet per clip (never a GIF).
// node scratchpad/v01811/nanotech_era/film.js <out dir>/<suit> <game log> <target dir>   (from the checkout root)
const fs = require('fs'), path = require('path'), { execFileSync } = require('child_process');
const FF = process.env.FFMPEG || 'ffmpeg';
const [src, log, out] = process.argv.slice(2), suit = path.basename(src);
const CS = path.join(process.cwd(), 'scratchpad', 'contact_sheet.js');
fs.mkdirSync(out, { recursive: true });
const all = [...fs.readFileSync(log, 'utf8').matchAll(/\[HARNESS\] mark (\d+) (.*)/g)].map(m => +m[1]), end = all.findIndex((m, i) => i > 0 && m < all[i - 1]);
const marks = end < 0 ? all : all.slice(0, end); // the first film's; the later ones count from 0 again
const films = all.reduce((a, m) => { if (!a.length || m < a[a.length - 1][a[a.length - 1].length - 1]) a.push([]); a[a.length - 1].push(m); return a; }, []), NEW = ['newside', 'newfront', 'neweyes', 'newboss'];
for (const d of fs.readdirSync(src, { withFileTypes: true }).filter(d => d.isDirectory())) {
	const dir = path.join(src, d.name, 'screenshots');
	if (!fs.existsSync(dir)) continue;
	const f = fs.readdirSync(dir).filter(n => /^f\d{4}\.png$/.test(n)).sort();
	if (f.length < 8) continue;
	let pick;
	if (d.name === 'moves') pick = marks.flatMap(m => [3, 8, 14, 24].map(k => Math.min(f.length - 1, m + k)));
	else if (NEW.includes(d.name) && films[NEW.indexOf(d.name)]) pick = films[NEW.indexOf(d.name)].flatMap(m => [6, 12, 18, 26, 36].map(k => Math.min(f.length - 1, m + k)));
	else pick = Array.from({ length: 16 }, (_, i) => Math.round(i * (f.length - 1) / 15));
	execFileSync('node', [CS, path.join(out, suit + '_' + d.name + '_sheet.png'), NEW.includes(d.name) ? '5' : '4', d.name === 'moves' || NEW.includes(d.name) ? '0.35' : '0.5', ...pick.map(i => path.join(dir, f[i]))]);
	execFileSync(FF, ['-y', '-loglevel', 'error', '-framerate', /fight/.test(d.name) ? '10' : '20', '-i', path.join(dir, 'f%04d.png'), '-vf', 'scale=854:-2', '-c:v', 'h264_mf', '-b:v', /fight/.test(d.name) ? '900k' : f.length > 900 ? '1M' : '2M', '-pix_fmt', 'yuv420p',
		path.join(out, suit + '_' + d.name + '.mp4')]);
	console.log(d.name, f.length);
}
