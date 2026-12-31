// v0.18.11: MasterMoldFilmHarness output -> one labelled MP4 per move, a frame sheet per move, one MP4 of everything and a sheet of the stills.
//   node scratchpad/master_mold_v01811/film.js <film dir> <dest dir>
const fs = require('fs'), path = require('path'), run = require('util').promisify(require('child_process').execFile);
const FF = process.env.FFMPEG || 'ffmpeg', [src, out] = process.argv.slice(2), FONT = "C\\:/Windows/Fonts/arialbd.ttf";
const N = { a_arrival: 'Arrival', b_idle: 'Standing', c_walk: 'Walking', d_stomp: 'Stomp', e_sweep: 'Claw sweep', f_beam: 'Purge Beam', f_beam_close: 'Purge Beam, close', g_fabricate: 'Builds a Sentinel',
	g_fabricate_phase3: 'Builds two Sentinels (phase 3)', h_roar_phase2: 'Roar, phase 2', h_roar_phase3: 'Roar, phase 3', i_death: 'Death' };
const ST = { still_1_front: 'Front', still_2_right: 'His right side', still_3_back: 'Back', still_4_left: 'His left side', still_5_heads: 'Heads', still_6_night: 'Night', still_7_phase2: 'Phase 2', still_8_phase3: 'Phase 3', still_9_phase3_back: 'Phase 3, back' };
const text = (t, x, y, s) => `drawtext=fontfile='${FONT}':text='${t}':x=${x}:y=${y}:fontsize=${s}:fontcolor=white:box=1:boxcolor=black@0.6:boxborderw=5`;
const dir = n => path.join(src, n, 'screenshots');
(async () => {
	fs.mkdirSync(out, { recursive: true });
	const list = Object.keys(N).filter(n => fs.existsSync(dir(n)));
	const jobs = list.flatMap(n => { const len = fs.readdirSync(dir(n)).length, step = Math.max(1, len / 12), pick = Array.from({ length: 12 }, (_, i) => Math.min(len - 1, Math.round(i * step))), seq = ['-framerate', '20', '-i', path.join(dir(n), 'f%04d.png')];
		return [() => run(FF, ['-y', '-v', 'error', ...seq, '-vf', `scale=960:540:force_original_aspect_ratio=increase,crop=960:540,${text(N[n], 10, 10, 24)}`, '-c:v', 'h264_mf', '-b:v', '5M', '-pix_fmt', 'yuv420p', '-r', '20', path.join(out, n + '.mp4')]),
			() => run(FF, ['-y', '-v', 'error', ...seq, '-vf', `select='${pick.map(p => `eq(n,${p})`).join('+')}',scale=480:270:force_original_aspect_ratio=increase,crop=480:270,${text('%{pts\\:flt}', 6, 6, 14)},tile=4x3`, '-frames:v', '1', '-q:v', '3', path.join(out, n + '_sheet.jpg')])]; });
	await Promise.all([0, 1, 2].map(async () => { while (jobs.length) await jobs.shift()(); }));
	if (list.length > 1) { const l = path.join(src, 'list.txt'); fs.writeFileSync(l, list.map(n => `file '${path.resolve(out, n + '.mp4').replace(/\\/g, '/')}'`).join('\n')); await run(FF, ['-y', '-v', 'error', '-f', 'concat', '-safe', '0', '-i', l, '-c', 'copy', path.join(out, 'master_mold_all_moves.mp4')]); }
	const s = Object.keys(ST).map(n => [n, path.join(src, 'screenshots', n + '.png')]).filter(x => fs.existsSync(x[1]));
	if (s.length) await run(FF, ['-y', '-v', 'error', ...s.flatMap(x => ['-i', x[1]]), '-filter_complex', s.map((x, i) => `[${i}]scale=800:450:force_original_aspect_ratio=increase,crop=800:450,${text(ST[x[0]], 8, 8, 18)}[v${i}]`).join(';') + ';' + s.map((_, i) => `[v${i}]`).join('') + (s.length > 1 ? `xstack=inputs=${s.length}:fill=black:layout=${s.map((_, i) => `${i % 3 * 800}_${Math.floor(i / 3) * 450}`).join('|')}` : 'null'), '-frames:v', '1', '-q:v', '3', path.join(out, 'master_mold_stills.jpg')]);
	console.log(list.join(' '), s.length + ' stills');
})();
