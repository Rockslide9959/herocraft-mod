// node scratchpad/v01811/suitup_film.js <frames dir> <out dir> [every] [only] [sub]  -- sub = in-between frames a tick: <name>.mp4 at full speed (20 x sub fps) and <name>_slow.mp4 (every frame, 20 fps); each sub-folder of frames -> <name>.mp4 + <name>_sheet.jpg
const { execFileSync } = require('child_process'), fs = require('fs'), path = require('path');
const ff = 'C:/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe';
const [, , src, out, every = '4', only = '', sub = '1'] = process.argv;
fs.mkdirSync(out, { recursive: true });
for (const d of fs.readdirSync(src).filter(d => fs.statSync(path.join(src, d)).isDirectory() && d.includes(only) && d !== 'oggs')) {
  const fr = fs.existsSync(path.join(src, d, 'screenshots')) ? path.join(src, d, 'screenshots') : path.join(src, d); const n = fs.readdirSync(fr).length; if (n < 5) continue;
  const inp = path.join(fr, 'f%04d.png');
  try {
    execFileSync(ff, ['-y', '-v', 'error', '-framerate', String(20 * sub), '-i', inp, '-vf', 'pad=ceil(iw/2)*2:ceil(ih/2)*2', '-c:v', 'libx264', '-pix_fmt', 'yuv420p', '-crf', '20', path.join(out, d + '.mp4')]);
    if (+sub > 1) execFileSync(ff, ['-y', '-v', 'error', '-framerate', '20', '-i', inp, '-vf', 'pad=ceil(iw/2)*2:ceil(ih/2)*2', '-c:v', 'libx264', '-pix_fmt', 'yuv420p', '-crf', '20', path.join(out, d + '_slow.mp4')]);
  } catch (e) { execFileSync(ff, ['-y', '-v', 'error', '-framerate', '20', '-i', inp, '-c:v', 'mpeg4', '-q:v', '3', path.join(out, d + '.mp4')]); }
  const k = Math.ceil(n / +every), cols = 6;
  execFileSync(ff, ['-y', '-v', 'error', '-i', inp, '-vf', `select=not(mod(n\\,${every})),${d.includes("_fp") ? "" : "crop=ih*0.95:ih,"}scale=300:-1,tile=${cols}x${Math.ceil(k / cols)}`, '-frames:v', '1', '-q:v', '3', path.join(out, d + '_sheet.jpg')]);
  console.log(d, n, 'frames');
}
