// v0.18.7 Tusk finale -> squad knockdown: TuskKnockFilmHarness output (run/tuskknock_out) -> docs/screenshots/v0.18.7/tusk_finale_knockdown:
// stills, finale.mp4 (20 fps) and a 16-frame sheet.   node scratchpad/tusk_knock_film_v0187.js
const fs = require('fs'), path = require('path'), { execFileSync } = require('child_process');
const FF = 'C:/Users/ethan/AppData/Local/CapCut/Apps/9.5.0.4050/ffmpeg.exe';
const root = process.cwd(), src = path.join(root, 'run', 'tuskknock_out');
const out = path.join(root, 'docs', 'screenshots', 'v0.18.7', 'tusk_finale_knockdown');
fs.mkdirSync(out, { recursive: true });
for (const f of fs.readdirSync(path.join(src, 'screenshots')).filter(f => f.endsWith('.png'))) fs.copyFileSync(path.join(src, 'screenshots', f), path.join(out, f));
const film = path.join(src, 'finale', 'screenshots', 'screenshots');
const frames = fs.readdirSync(film).filter(f => /^f\d{3,}\.png$/.test(f)).sort();
const pick = [];
for (let i = 0; i < 16; i++) pick.push(path.join(film, frames[Math.round(i * (frames.length - 1) / 15)]));
execFileSync('node', [path.join(root, 'scratchpad', 'contact_sheet.js'), path.join(out, 'finale_sheet.png'), '4', '0.5', ...pick]);
execFileSync(FF, ['-y', '-loglevel', 'error', '-framerate', '20', '-i', path.join(film, 'f%03d.png'), '-vf', 'scale=960:-2', '-c:v', 'h264_mf',
	'-b:v', '5M', '-pix_fmt', 'yuv420p', path.join(out, 'finale.mp4')]);
console.log(frames.length, 'frames');
