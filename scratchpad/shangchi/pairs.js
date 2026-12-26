// Third and first person of each move side by side, one film + a sheet a move.   node scratchpad/shangchi/pairs.js <dest.mp4> <sheet dir> <frames dir> [<frames dir>...] -- clip:Name ...
// A clip is looked for in the last frames dir first.
const fs = require('fs'), path = require('path'), { promisify } = require('util'), run = promisify(require('child_process').execFile);
const FF = 'C:/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe', cut = process.argv.indexOf('--'), [out, sheets, ...dirs] = process.argv.slice(2, cut), list = process.argv.slice(cut + 1);
const find = c => dirs.slice().reverse().map(d => path.join(d, c, 'screenshots')).find(d => fs.existsSync(path.join(d, 'f0003.png')));
const FONT = 'C\\:/Windows/Fonts/arialbd.ttf', tmp = out + '.parts';
fs.mkdirSync(tmp, { recursive: true }); fs.mkdirSync(sheets, { recursive: true });
async function one(e, i) {
	const [clip, name] = e.split(':'), a = find(clip), b = find(clip + '_fp') || a, solo = !find(clip + '_fp') || !a, src = [a || b, b || a].filter((v, k, s) => !solo || s.indexOf(v) === k);
	const n = Math.max(...src.map(d => fs.readdirSync(d).length)), inp = src.flatMap(d => ['-framerate', '60', '-i', path.join(d, 'f%04d.png')]), text = ",drawtext=fontfile='" + FONT + "':text='" + name + "':x=14:y=12:fontsize=24:fontcolor=white:borderw=2:bordercolor=black";
	const join = src.length === 2 ? '[0:v]scale=854:480,setsar=1[a];[1:v]scale=854:480,setsar=1[b];[a][b]hstack=inputs=2:shortest=0' : '[0:v]scale=854:480,setsar=1,pad=1708:480:427:0';
	await run(FF, ['-y', '-v', 'error', ...inp, '-filter_complex', join + text + ',format=yuv420p', '-r', '60', '-c:v', 'h264_mf', '-b:v', '7M', path.join(tmp, i + '.mp4')]);
	const st = Math.max(1, Math.floor((n - 12) / 6));
	await run(FF, ['-y', '-v', 'error', '-i', path.join(tmp, i + '.mp4'), '-vf', "select='gte(n\\,8)*not(mod(n-8\\," + st + "))',scale=760:-2,tile=2x3:padding=4", '-frames:v', '1', '-fps_mode', 'vfr', '-q:v', '4', path.join(sheets, clip + '.jpg')]);
	console.log(clip, n);
}
(async () => {
	const q = list.map((e, i) => [e, i]); await Promise.all([0, 1, 2].map(async () => { while (q.length) await one(...q.shift()); }));
	fs.writeFileSync(path.join(tmp, 'l.txt'), list.map((_, i) => "file '" + i + ".mp4'").join('\n'));
	await run(FF, ['-y', '-v', 'error', '-f', 'concat', '-safe', '0', '-i', path.join(tmp, 'l.txt'), '-c', 'copy', out]);
	fs.rmSync(tmp, { recursive: true });
})();
