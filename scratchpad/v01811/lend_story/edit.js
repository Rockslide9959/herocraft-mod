// node scratchpad/v01811/lend_story/edit.js <harness out dir> <final dir> <story> [bitrate M]
// <story>.mp4 (raw) + <story>.txt (frame, note) -> <final>/<story>.mp4 with captions, and a frame sheet of the captioned film.
// env CUT='from-to' takes raw frames out, ZOOM='from-to:w:h:x:y' goes closer for those.
// node .../edit.js <out> <final> slow <raw slow clip> <caption> <from> <to> [name]   -> a slow clip with one caption
const fs = require('fs'), path = require('path'), { execFileSync } = require('child_process');
const FF = 'C:/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe';
const [, , src, fin, story, a4, a5] = process.argv;
fs.mkdirSync(fin, { recursive: true });
const T = fs.mkdtempSync(path.join(path.resolve(src), 'cut_'));
fs.copyFileSync('C:/Windows/Fonts/segoeuib.ttf', T + '/f.ttf');
const run = a => execFileSync(FF, ['-nostdin', '-y', '-v', 'error', ...a], { cwd: T, stdio: ['ignore', 'pipe', 'inherit'] });
const Y = 170; // middle, under the heading strip and the squad bar
const text = (f, on, size = 44) => `drawtext=fontfile=f.ttf:textfile=${f}:expansion=none:fontsize=${size}:fontcolor=white:box=1:boxcolor=black@0.62:boxborderw=16:x=(w-tw)/2:y=${Y}${on ? `:enable='between(n,${on[0]},${on[1]})'` : ''}`;
const sheet = (film, out, n, count) => run(['-i', film, '-vf', `select='${Array.from({ length: count }, (_, i) => `eq(n,${Math.round((i + 0.5) * n / count)})`).join('+')}',scale=480:-2,tile=4x${Math.ceil(count / 4)}:padding=4`, '-fps_mode', 'passthrough', '-frames:v', '1', '-q:v', '3', out]);
const enc = r => ['-c:v', 'libx264', '-preset', 'medium', '-threads', '6', '-crf', '21', '-maxrate', (r || 9) + 'M', '-bufsize', '18M', '-pix_fmt', 'yuv420p', '-movflags', '+faststart'];
if (story === 'slow') {
	const inp = path.resolve(src, a4 + '.mp4'), [a, b, as] = process.argv.slice(7), name = as || a4, out = path.resolve(fin, name + '.mp4');
	fs.writeFileSync(T + '/c.txt', a5);
	run(['-i', inp, '-vf', `trim=start_frame=${a}:end_frame=${b},setpts=PTS-STARTPTS,` + text('c.txt'), ...enc(), out]);
	sheet(out, path.resolve(fin, name + '_sheet.jpg'), b - a, 16);
} else {
	const num = v => v && v.split(/[-:]/).map(Number), cut = num(process.env.CUT), zoom = num(process.env.ZOOM);
	const lines = fs.readFileSync(path.join(src, story + '.txt'), 'utf8').trim().split(/\r?\n/).map(l => l.split('\t'));
	const caps = lines.filter(l => l[1] === 'CAP').map(l => [+l[0], l[2]]), end = +lines[lines.length - 1][0] + 200;
	const f = caps.map(([at, c], i) => { fs.writeFileSync(`${T}/c${i}.txt`, c); return text(`c${i}.txt`, [at, (caps[i + 1] ? caps[i + 1][0] : end) - 1]); });
	const out = path.resolve(fin, story + '.mp4');
	run(['-i', path.resolve(src, story + '.mp4'), '-filter_complex', (zoom ? `[0]split[a][b];[b]crop=${zoom[2]}:${zoom[3]}:${zoom[4]}:${zoom[5]},scale=1920:1080:flags=neighbor[z];[a][z]overlay=enable='between(n,${zoom[0]},${zoom[1]})',` : '') + f.join(',')
		+ (cut ? `,select='not(between(n,${cut[0]},${cut[1]}))',setpts=N/60/TB` : ''), ...enc(a4), out]);
	const n = caps[caps.length - 1][0] + 160 - (cut ? cut[1] - cut[0] + 1 : 0);
	sheet(out, path.resolve(fin, story + '_sheet.jpg'), n, 32);
	console.log(story, (n / 60).toFixed(1) + 's', (fs.statSync(out).size / 1e6).toFixed(1) + 'MB');
}
fs.rmSync(T, { recursive: true, force: true });
