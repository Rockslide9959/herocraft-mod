// node scratchpad/v01811/hb2/reel.js <frames dir> <out name without extension> [title] [fps=20] [cols=4] [shots=12]   -> .mp4 + _sheet.jpg
const cp = require('child_process'), fs = require('fs'); const FF = process.env.HB2_FF || 'C:/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe';
const [dir0, out, title = '', fps = '20', cols = '4', shots = '12'] = process.argv.slice(2), dir = fs.existsSync(dir0 + '/screenshots') ? dir0 + '/screenshots' : dir0, n = fs.readdirSync(dir).filter(f => /^f\d+\.png$/.test(f)).length;
const run = a => cp.execFileSync(FF, ['-y', '-loglevel', 'error', ...a], { stdio: 'inherit' }), src = ['-framerate', fps, '-i', dir + '/f%04d.png'];
run([...src, '-vf', 'scale=trunc(iw/2)*2:trunc(ih/2)*2', '-c:v', 'libx264', '-pix_fmt', 'yuv420p', '-crf', '21', '-movflags', '+faststart', out + '.mp4']);
const step = Math.max(1, Math.floor(n / +shots)), font = "fontfile='C\\:/Windows/Fonts/segoeui.ttf'";
run([...src, '-vf', `select=not(mod(n\\,${step})),drawtext=${font}:text='${title} %{pts\\:hms}':x=12:y=h-44:fontsize=30:fontcolor=white:box=1:boxcolor=black@0.5,scale=640:-2,tile=${cols}x${Math.ceil(+shots / +cols)}`, '-frames:v', '1', '-q:v', '3', out + '_sheet.jpg']);
console.log(out, n, 'frames');
