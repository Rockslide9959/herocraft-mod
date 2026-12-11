// v0.18.4 Nexus Tracker: NexusTrackerFilmHarness output (run/nexustracker_out) -> docs/screenshots/v0.18.4/nexus_tracker:
// the stills, the target switch as an MP4 + a 16-frame sheet.   node scratchpad/nexus_tracker_film_v0184.js   (from the checkout root)
const fs = require('fs');
const path = require('path');
const { execFileSync } = require('child_process');
const FF = 'C:/Users/ethan/AppData/Local/CapCut/Apps/9.5.0.4050/ffmpeg.exe';
const root = process.cwd();
const src = path.join(root, 'run', 'nexustracker_out');
const out = path.join(root, 'docs', 'screenshots', 'v0.18.4', 'nexus_tracker');
fs.mkdirSync(out, { recursive: true });
for (const f of fs.readdirSync(path.join(src, 'screenshots')).filter(f => f.endsWith('.png'))) fs.copyFileSync(path.join(src, 'screenshots', f), path.join(out, f));
const film = path.join(src, 'film', 'screenshots');
const frames = fs.readdirSync(film).filter(f => /^f\d{3}\.png$/.test(f)).sort();
const pick = [];
for (let i = 0; i < 16; i++) pick.push(path.join(film, frames[Math.round(i * (frames.length - 1) / 15)]));
execFileSync('node', [path.join(root, 'scratchpad', 'contact_sheet.js'), path.join(out, 'target_switch_sheet.png'), '4', '0.5', ...pick]);
execFileSync(FF, ['-y', '-loglevel', 'error', '-framerate', '20', '-i', path.join(film, 'f%03d.png'), '-vf', 'scale=854:-2', '-c:v', 'h264_mf',
	'-b:v', '4M', '-pix_fmt', 'yuv420p', path.join(out, 'target_switch.mp4')]);
console.log(fs.readdirSync(out).length, 'files in', out, frames.length, 'frames');
