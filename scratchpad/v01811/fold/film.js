// v0.18.11 folding helmet films: node scratchpad/v01811/fold/film.js <harness out> <suit> <name> <clip,clip,...>
// Clips are 120 real frames a game second (first 6 dropped). <name>.mp4: every angle at real speed, then every angle 4x slower; <name>_sheet.png.
const fs = require('fs'), path = require('path'), { execFileSync } = require('child_process');
const FF = 'C:/Users/ethan/AppData/Local/CapCut/Apps/9.5.0.4050/ffmpeg.exe', root = process.cwd();
const [, , src, suit, name, clips] = process.argv, out = path.join(root, 'docs/screenshots/v0.18.11/iron_man_folding_helmet');
fs.mkdirSync(out, { recursive: true });
const C = clips.split(',').map(c => { const d = path.join(src, suit + '_' + c, 'screenshots'); return fs.readdirSync(d).filter(x => /^f\d{4}/.test(x)).sort().slice(4).map(x => path.join(d, x)); });
const sheet = [];
for (const f of C) for (let i = 0; i < 8; i++) sheet.push(f[Math.min(f.length - 1, 4 + Math.round(i * 114 / 7))]);
execFileSync('node', [path.join(root, 'scratchpad/contact_sheet.js'), path.join(out, name + '_sheet.png'), '8', '0.3', ...sheet]);
const seq = [];
for (const f of C) seq.push(...f.filter((x, i) => i % 2 === 0));
for (const f of C) for (const x of f) seq.push(x, x);
const tmp = path.join(src, '_seq'); fs.rmSync(tmp, { recursive: true, force: true }); fs.mkdirSync(tmp);
seq.forEach((f, i) => fs.linkSync(f, path.join(tmp, String(i).padStart(5, '0') + '.png')));
execFileSync(FF, ['-y', '-loglevel', 'error', '-framerate', '60', '-i', path.join(tmp, '%05d.png'), '-c:v', 'h264_mf', '-b:v', '5M', '-pix_fmt', 'yuv420p', path.join(out, name + '.mp4')]);
fs.rmSync(tmp, { recursive: true, force: true });
console.log(name, C.map(f => f.length).join(' '), (seq.length / 60).toFixed(1) + ' s');
