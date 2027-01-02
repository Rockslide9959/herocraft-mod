// node scratchpad/v01812/squad_suits_film.js <harness out dir>  (from the checkout root): clips to MP4 + sheet, both at once, and the stills
const fs = require('fs'), path = require('path'), run = require('util').promisify(require('child_process').execFile);
const FF = 'C:/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe', src = process.argv[2], out = 'docs/screenshots/v0.18.12/squad_suits';
fs.mkdirSync(out, { recursive: true });
const dir = d => path.join(src, d, 'screenshots');
Promise.all(['get_in', 'send_from_menu', 'home_off_mate', 'endo_to_mate'].filter(d => fs.existsSync(dir(d))).map(async d => {
	const seq = path.join(dir(d), 'f%04d.png'), n = fs.readdirSync(dir(d)).length, pick = Array.from({ length: 20 }, (_, i) => 'eq(n\\,' + Math.round(i * (n - 1) / 19) + ')').join('+');
	await run(FF, ['-y', '-v', 'error', '-framerate', '20', '-i', seq, '-vf', 'crop=trunc(iw/2)*2:trunc(ih/2)*2', '-c:v', 'h264_mf', '-b:v', '4M', '-pix_fmt', 'yuv420p', path.join(out, d + '.mp4')]);
	await run(FF, ['-y', '-v', 'error', '-i', seq, '-vf', "select='" + pick + "',scale=480:-2,tile=4x5:padding=4", '-frames:v', '1', '-fps_mode', 'vfr', path.join(out, d + '_sheet.png')]);
	console.log(d, n);
})).then(() => { for (const f of fs.existsSync(path.join(src, 'screenshots')) ? fs.readdirSync(path.join(src, 'screenshots')) : []) { fs.copyFileSync(path.join(src, 'screenshots', f), path.join(out, f)); console.log(f); } });
