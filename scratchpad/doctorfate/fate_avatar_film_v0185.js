// v0.18.5 Avatar of Order: FateAvatarFilmHarness output -> docs/screenshots/v0.18.5/fate_avatar: the stills, an MP4 and a 16-frame sheet.
//   node scratchpad/doctorfate/fate_avatar_film_v0185.js <harness out dir>      (from the checkout root)
const fs = require('fs');
const path = require('path');
const { execFileSync } = require('child_process');
const FF = 'C:/Users/ethan/AppData/Local/CapCut/Apps/9.5.0.4050/ffmpeg.exe';
const root = process.cwd();
const src = process.argv[2];
const out = path.join(root, 'docs', 'screenshots', 'v0.18.5', 'fate_avatar');
fs.mkdirSync(out, { recursive: true });
for (const f of fs.readdirSync(path.join(src, 'screenshots')).filter(f => f.endsWith('.png'))) fs.copyFileSync(path.join(src, 'screenshots', f), path.join(out, f));
const film = path.join(src, 'film', 'screenshots');
const frames = fs.readdirSync(film).filter(f => /^f\d{3}\.png$/.test(f)).sort();
const pick = [];
for (let i = 0; i < 16; i++) pick.push(path.join(film, frames[Math.round(i * (frames.length - 1) / 15)]));
execFileSync('node', [path.join(root, 'scratchpad', 'contact_sheet.js'), path.join(out, 'avatar_sheet.png'), '4', '0.5', ...pick]);
execFileSync(FF, ['-y', '-loglevel', 'error', '-framerate', '10', '-i', path.join(film, 'f%03d.png'), '-vf', 'scale=960:-2', '-c:v', 'h264_mf',
	'-b:v', '4M', '-pix_fmt', 'yuv420p', path.join(out, 'avatar.mp4')]);
console.log(fs.readdirSync(out).length, 'files in', out, frames.length, 'frames');
