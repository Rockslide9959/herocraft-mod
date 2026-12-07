// Slow Dancer's plain white coat: the horse layout with its grey fur lifted to white (eyes, nose, hooves and tack kept).
// node make_slow_dancer.js <vanilla horse_white.png> <ffmpeg>
const { execFileSync } = require('child_process'), [, , src, ff] = process.argv;
const px = execFileSync(ff, ['-loglevel', 'error', '-i', src, '-f', 'rawvideo', '-pix_fmt', 'rgba', '-']);
for (let y = 13; y < 64; y++) for (let x = 0; x < 64; x++) {
	if (x >= 26 && x < 50 && y < 32) continue; // saddle and chest
	const o = (y * 64 + x) * 4, [r, g, b] = px.subarray(o, o + 3);
	if (!px[o + 3] || r < 125 || r > 235 || Math.max(r, g, b) - Math.min(r, g, b) > 14) continue;
	const v = 224 + (r - 125) / 97 * 28;
	px[o] = Math.min(255, v + 1); px[o + 1] = Math.min(255, v); px[o + 2] = v - 4;
}
execFileSync(ff, ['-y', '-loglevel', 'error', '-f', 'rawvideo', '-pix_fmt', 'rgba', '-s', '64x64', '-i', '-', '-frames:v', '1', '-pix_fmt', 'rgba',
	'src/main/resources/assets/projecthero/textures/entity/stand/slow_dancer.png'], { input: px });
