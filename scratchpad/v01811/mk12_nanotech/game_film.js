// The game film's frames (three a tick, 60 fps) -> one MP4 per take with the sounds the game started laid on it, and a frame sheet.
//   FFMPEG=<ffmpeg.exe> node scratchpad/v01811/mk12_nanotech/game_film.js <frames dir> <films dir> [take,take]
const fs = require('fs'), path = require('path'), cp = require('child_process');
const [dir, to, only] = process.argv.slice(2), FF = process.env.FFMPEG || 'ffmpeg', SLOW = +process.env.SLOW || 1, A = 'src/main/resources/assets/projecthero/';
fs.mkdirSync(to, { recursive: true });
const ff = a => { const r = cp.spawnSync(FF, ['-nostdin', '-y', '-v', 'error', ...a], { encoding: 'utf8' }); if (r.status) console.log(r.stderr.slice(0, 900)); };
for (const take of fs.readdirSync(dir).filter(d => d !== 'screenshots' && fs.statSync(path.join(dir, d)).isDirectory() && (!only || only.split(',').includes(d)))) {
	const d = path.join(dir, take); if (fs.existsSync(path.join(d, 'screenshots'))) for (const f of fs.readdirSync(path.join(d, 'screenshots'))) fs.renameSync(path.join(d, 'screenshots', f), path.join(d, f)); // where the game puts them
	const frames = fs.readdirSync(d).filter(f => f.endsWith('.png')).sort();
	if (!frames.length) continue;
	const no = f => +f.slice(1, 5), last = no(frames[frames.length - 1]), list = path.join(d, 'list.txt');
	fs.writeFileSync(list, frames.map((f, i) => `file '${f}'\nduration ${((i + 1 < frames.length ? no(frames[i + 1]) : last + 1) - no(f)) / 60 * SLOW}`).join('\n') + '\n');
	const inp = ['-f', 'concat', '-safe', '0', '-i', list], mix = [];
	const heard = SLOW === 1 && fs.existsSync(path.join(d, 'sounds.txt')) ? fs.readFileSync(path.join(d, 'sounds.txt'), 'utf8').trim().split('\n') : [];
	let n = 0, fl = '';
	for (const l of heard) {
		const [fr, id, vol, pit] = l.split(' '), file = id.replace(/^projecthero:/, A);
		if (id.startsWith('projecthero:') && fs.existsSync(file)) {
			inp.push('-i', file); n++;
			fl += `[${n}:a]aresample=48000,asetrate=${Math.round(48000 * pit)},aresample=48000,volume=${vol},adelay=${Math.max(0, Math.round(fr / 60 * 1000))}:all=1,aformat=channel_layouts=stereo[a${n}];`;
			mix.push(`[a${n}]`);
		}
	}
	const out = path.join(to, take + (SLOW > 1 ? '_slow' : '') + '.mp4');
	ff([...inp, ...(n ? ['-filter_complex', fl + mix.join('') + `amix=inputs=${n}:normalize=0,alimiter=limit=.9,apad[a]`, '-map', '0:v', '-map', '[a]', '-t', String((last + 1) / 60)] : []), '-r', '60', '-c:v', 'h264_mf', '-b:v', '7M', '-pix_fmt', 'yuv420p', '-movflags', '+faststart', out]);
	ff(['-i', out, '-vf', `fps=${16 / ((last + 1) / 60 * SLOW)},scale=480:-2,tile=4x4`, '-frames:v', '1', path.join(to, take + (SLOW > 1 ? '_slow' : '') + '_sheet.jpg')]);
	console.log(take, frames.length + '/' + (last + 1), 'frames', n, 'sounds');
}
