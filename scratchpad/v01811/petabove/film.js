// node scratchpad/v01811/petabove/film.js <build dir> <out base> : cuts <build>/v_front, v_side, v_above (180 frames a second of show, f0000.png..) into the preview and its sheet
const cp = require('child_process'), fs = require('fs'), path = require('path');
const [B, out] = process.argv.slice(2), FF = process.env.FFMPEG || 'C:/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe', T0 = -24; // tick of frame 0, 9 frames a tick
const ff = a => cp.execFileSync(FF, ['-nostdin', '-y', '-v', 'error', ...a], { cwd: B, maxBuffer: 1e8 });
fs.copyFileSync('C:/Windows/Fonts/segoeuib.ttf', B + '/f.ttf');
const V = [['front', 'from the front'], ['side', 'from the side'], ['above', 'from above and behind']], list = [];
const label = (n, s, z) => { fs.writeFileSync(`${B}/${n}.txt`, s); return `drawtext=fontfile=f.ttf:textfile=${n}.txt:fontsize=${z}:fontcolor=white:box=1:boxcolor=black@0.55:boxborderw=8:x=16:y=16`; };
for (const slow of [0, 1]) for (const [v, name] of V) {
	const f = `c_${v}${slow}.mp4`, from = slow ? (4 - T0) * 9 : 0; list.push(`file ${f}`);
	ff(['-framerate', slow ? '60' : '180', '-start_number', String(from), '-i', `v_${v}/f%04d.png`, '-vf', `${slow ? '' : "select='not(mod(n,3))',setpts=N/60/TB,"}${label('l' + v + slow, `Mk XI onto the dog, ${name}${slow ? ' (3x slower)' : ''}`, 26)},fps=60,setsar=1`, '-r', '60', '-c:v', 'libx264', '-crf', '18', '-pix_fmt', 'yuv420p', '-threads', '6', f]);
}
fs.writeFileSync(B + '/list.txt', list.join('\n')); ff(['-f', 'concat', '-i', 'list.txt', '-c', 'copy', '-movflags', '+faststart', path.resolve(out + '.mp4')]);
const at = [-8, 6, 16, 24, 32, 40, 47, 54, 59, 63, 67, 70, 73, 77, 82, 92], rows = [];
for (const [v, name] of V) {
	at.forEach((t, i) => fs.copyFileSync(`${B}/v_${v}/f${String((t - T0) * 9).padStart(4, '0')}.png`, `${B}/s_${String(i).padStart(2, '0')}.png`));
	ff(['-i', 's_%02d.png', '-vf', `crop=1120:720,scale=480:-2,tile=8x2:padding=3,${label('s' + v, 'Mk XI onto the dog, ' + name, 22)}`, '-frames:v', '1', `r_${v}.png`]); rows.push('-i', `r_${v}.png`);
}
ff([...rows, '-filter_complex', '[0][1][2]vstack=inputs=3', '-q:v', '3', '-frames:v', '1', path.resolve(out + '_sheet.jpg')]);
