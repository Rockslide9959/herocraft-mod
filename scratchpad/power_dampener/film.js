// Clips of play.sh -> MP4 (30 fps) + 16-frame sheet.   node scratchpad/power_dampener/film.js <frames dir> <dest dir> [clip regex]
const fs = require('fs'), path = require('path'), run = require('util').promisify(require('child_process').execFile);
const FF = 'C:/Users/ethan/AppData/Local/CapCut/Apps/9.5.0.4050/ffmpeg.exe', [src, out, re] = process.argv.slice(2);
fs.mkdirSync(out, { recursive: true });
(async () => {
	for (const d of fs.readdirSync(src).filter(d => new RegExp(re || '.').test(d) && fs.existsSync(path.join(src, d, 'screenshots', 'f0003.png')))) {
		const dir = path.join(src, d, 'screenshots'), n = fs.readdirSync(dir).length, seq = path.join(dir, 'f%04d.png');
		const pick = [...Array(16).keys()].map(i => 'eq(n\\,' + Math.round(i * (n - 1) / 15) + ')').join('+');
		await Promise.all([run(FF, ['-y', '-v', 'error', '-framerate', '30', '-i', seq, '-c:v', 'h264_mf', '-b:v', '4M', '-pix_fmt', 'yuv420p', path.join(out, d + '.mp4')]),
			run(FF, ['-y', '-v', 'error', '-i', seq, '-vf', "select='" + pick + "',scale=426:-2,tile=4x4:padding=4", '-frames:v', '1', '-vsync', 'vfr', path.join(out, d + '_sheet.png')])]);
		console.log(d, n, 'frames');
	}
})();
