// v0.18.2: FlightSpeedsHarness frames (run/film/<name>/screenshots, one every 2 ticks) -> MP4 + frame sheet in docs/screenshots/v0.18.2/flight.
const fs = require('fs'), path = require('path'), { execFileSync } = require('child_process');
const FF = 'C:/Users/ethan/AppData/Local/CapCut/Apps/9.5.0.4050/ffmpeg.exe', base = 'run/film', out = 'docs/screenshots/v0.18.2/flight';
fs.mkdirSync(out, { recursive: true });
for (const name of fs.readdirSync(base)) {
	const dir = path.join(base, name, 'screenshots'), fr = fs.readdirSync(dir).filter(f => /^f\d+\.png$/.test(f)).sort();
	execFileSync('node', [path.join(__dirname, 'contact_sheet.js'), path.join(out, name + '_sheet.png'), '4', '0.5', ...Array.from({ length: 16 }, (_, i) => path.join(dir, fr[Math.round(i * (fr.length - 1) / 15)]))]);
	execFileSync(FF, ['-y', '-loglevel', 'error', '-framerate', '10', '-i', path.join(dir, 'f%04d.png'), '-vf', 'scale=960:-2', '-c:v', 'h264_mf', '-b:v', '4M', '-pix_fmt', 'yuv420p', path.join(out, name + '.mp4')]);
	console.log(name, fr.length);
}
