// v0.18.11: MP4 (never GIF) + frame sheet from the frames of galactus_v01811_run.sh.
// node scratchpad/galactus_v01811_films.js <out dir> <name> <fps> <first> <count> <frames folder> [more folders...]   (count 0 = all)
'use strict';
const fs = require('fs'), path = require('path'), { execFileSync } = require('child_process');
const FF = 'C:/Users/ethan/AppData/Local/CapCut/Apps/9.5.0.4050/ffmpeg.exe';
const [out, name, fps, first, count, ...dirs] = process.argv.slice(2);
let list = [];
for (const d of dirs) list.push(...fs.readdirSync(d).filter(f => f.endsWith('.png') && fs.statSync(path.join(d, f)).size > 0).sort().map(f => path.join(d, f).replace(/\\/g, '/')));
list = list.slice(+first, +count ? +first + +count : undefined);
fs.mkdirSync(out, { recursive: true });
const txt = path.join(out, `_${name}.txt`);
fs.writeFileSync(txt, list.map(f => `file '${path.resolve(f).replace(/\\/g, '/')}'\nduration ${1 / fps}`).join('\n') + '\n');
execFileSync(FF, ['-y', '-loglevel', 'error', '-f', 'concat', '-safe', '0', '-i', txt, '-vf', 'scale=854:480,format=yuv420p', '-r', String(fps), '-c:v', 'h264_mf', '-b:v', '5M', path.join(out, `${name}.mp4`)]);
fs.unlinkSync(txt);
const pick = Array.from({ length: Math.min(12, list.length) }, (_, i) => list[Math.floor((i + 0.5) * list.length / Math.min(12, list.length))]);
execFileSync(FF, ['-y', '-loglevel', 'error', ...pick.flatMap(f => ['-i', f]), '-filter_complex', pick.map((_, i) => `[${i}]scale=480:270[a${i}]`).join(';') + ';' + pick.map((_, i) => `[a${i}]`).join('') + `xstack=inputs=${pick.length}:layout=${pick.map((_, i) => `${i % 4 * 480}_${Math.floor(i / 4) * 270}`).join('|')}`, '-frames:v', '1', '-q:v', '3', path.join(out, `${name}_sheet.jpg`)]);
console.log(name, list.length, 'frames', (fs.statSync(path.join(out, `${name}.mp4`)).size / 1e6).toFixed(1) + ' MB');
