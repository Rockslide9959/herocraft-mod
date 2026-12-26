// v0.18.11 laser visions: LaserVisionsFilmHarness output (before / after dirs) -> one sheet and one MP4.
//   node scratchpad/laser_visions_film_v01811.js <before dir> <after dir> <dest dir>
// Rows: Superman first, then every other beam; columns: before | after for beside, face, first person (heroes) or beside, aimed at you (bosses).
const fs = require('fs'), path = require('path'), { promisify } = require('util');
const run = promisify(require('child_process').execFile);
const FF = 'C:/Users/ethan/AppData/Local/Medal/recorder-2643.3040.1/ffmpeg7.exe';
const [before, after, out] = process.argv.slice(2);
const FONT = "C\\:/Windows/Fonts/arialbd.ttf";
const NAMES = { superman: 'Superman', laser: 'Laser Vision', laser_maximum: 'Laser Vision - Maximum Output', laser_pierce: 'Laser Vision - Piercing Blast', laser_sweep: 'Laser Vision - Sweeping Arc',
	laser_recoil: 'Laser Vision - Recoil Blast', laser_ignite: 'Laser Vision - Ignite', sentry: 'Sentry', sentry_hot: 'Sentry, running hot', starfire: 'Starfire', vision: 'Vision',
	vision_unleashed: 'Vision - Unleashed', adam_warlock: 'Adam Warlock', eye_guy_laser: 'Eye Guy - Eye Laser', eye_guy_sweep: 'Eye Guy - Sweeping Laser', eye_guy_volley: 'Eye Guy - Laser Volley',
	eye_guy_freeze: 'Eye Guy - Freeze Beam', eye_guy_fire: 'Eye Guy - Fire Beam', eye_guy_thermal: 'Eye Guy - Thermal Shock', eye_guy_chest: 'Eye Guy - Chest Eye Beam', upgrade: 'Upgrade - Optic Beam',
	upgrade_charged: 'Upgrade - Charged Beam', jetray: 'Jetray', laser_boss: 'Laser Vision boss', doomsday: 'Doomsday', master_mold: 'Master Mold', ares_colossus: 'Ares Colossus',
	darkseid_sweep: 'Darkseid - Omega Sweep', darkseid_beams: 'Darkseid - Omega Beams', galactus: 'Galactus' };
const QUICK = new Set(['laser_pierce', 'laser_sweep', 'laser_recoil', 'laser_ignite', 'eye_guy_laser', 'eye_guy_volley', 'eye_guy_freeze', 'eye_guy_fire', 'eye_guy_chest', 'jetray', 'upgrade_charged']);
const shots = d => path.join(d, 'screenshots');
const count = d => fs.existsSync(shots(d)) ? fs.readdirSync(shots(d)).filter(f => /^f\d{4}\.png$/.test(f)).length : 0;
/** The frames shown on the sheet. One-shots: soon after they fire. */
const OWN = { eye_guy_chest: [6, 36, 74], eye_guy_volley: [9, 38, 59], upgrade_charged: [5, 48, 58], master_mold: [38, 80] };
const picks = n => OWN[n] || (n === 'galactus' ? [70] : NAMES[n] && fs.existsSync(path.join(after, n)) && count(path.join(after, n)) < 91 && !BOSS.has(n) ? (QUICK.has(n) ? [6, 37, 58] : [18, 44, 70]) : n === 'darkseid_beams' ? [16, 64] : [28, 66]);
const BOSS = new Set(['laser_boss', 'doomsday', 'master_mold', 'ares_colossus', 'darkseid_sweep', 'darkseid_beams', 'galactus']);
const list = Object.keys(NAMES).filter(n => count(path.join(after, n)));
const tmp = path.join(out, 'parts');
fs.mkdirSync(tmp, { recursive: true });
const text = (t, x, y, size) => `drawtext=fontfile='${FONT}':text='${t}':x=${x}:y=${y}:fontsize=${size}:fontcolor=white:box=1:boxcolor=black@0.6:boxborderw=5`;
async function row(n) {
	const p = picks(n), dirs = [before, after], args = ['-y', '-v', 'error'], f = [];
	let k = 0;
	for (const i of p) for (const d of dirs) {
		const file = path.join(shots(path.join(d, n)), 'f' + String(i).padStart(4, '0') + '.png');
		if (fs.existsSync(file)) args.push('-i', file); else args.push('-f', 'lavfi', '-i', 'color=black:s=854x480:d=0.1');
		f.push(`[${k}]scale=400:224:force_original_aspect_ratio=increase,crop=400:224,${text(d === before ? (fs.existsSync(file) ? 'before' : 'before - not filmed') : 'after', 6, 200, 13)}[v${k}]`);
		k++;
	}
	for (; k < 6; k++) { args.push('-f', 'lavfi', '-i', 'color=0x202020:s=400x224:d=0.1'); f.push(`[${k}]null[v${k}]`); }
	f.push('[v0][v1][v2][v3][v4][v5]hstack=6,' + text(NAMES[n], 6, 6, 18) + '[o]');
	await run(FF, [...args, '-filter_complex', f.join(';'), '-map', '[o]', '-frames:v', '1', path.join(tmp, n + '.png')]);
}
async function clip(n) {
	const seq = d => path.join(shots(path.join(d, n)), 'f%04d.png'), len = count(path.join(after, n)), has = count(path.join(before, n)) > 0;
	const scale = 'scale=640:360:force_original_aspect_ratio=increase,crop=640:360';
	const args = has ? ['-framerate', '20', '-i', seq(before)] : ['-f', 'lavfi', '-i', `color=black:s=640x360:r=20:d=${len / 20}`];
	await run(FF, ['-y', '-v', 'error', ...args, '-framerate', '20', '-i', seq(after), '-filter_complex',
		`[0]${scale},${text(has ? 'before' : 'before - not filmed', 8, 330, 16)}[a];[1]${scale},${text('after', 8, 330, 16)}[b];[a][b]hstack=2:shortest=1,${text(NAMES[n], 8, 8, 22)}[o]`,
		'-map', '[o]', '-c:v', 'h264_mf', '-b:v', '6M', '-pix_fmt', 'yuv420p', '-r', '20', path.join(tmp, n + '.mp4')]);
}
(async () => {
	const jobs = list.flatMap(n => [() => row(n), () => clip(n)]);
	await Promise.all([0, 1, 2, 3].map(async () => { while (jobs.length) await jobs.shift()(); }));
	const half = Math.ceil(list.length / 2);
	for (const [i, part] of [list.slice(0, half), ['superman', ...list.slice(half).filter(n => n !== 'superman')]].entries()) {
		const rows = part.filter(n => fs.existsSync(path.join(tmp, n + '.png')));
		await run(FF, ['-y', '-v', 'error', ...rows.flatMap(n => ['-i', path.join(tmp, n + '.png')]), '-filter_complex', rows.length > 1 ? `vstack=${rows.length}` : 'null', '-frames:v', '1',
			path.join(out, `laser_visions_sheet_${i + 1}.png`)]);
	}
	fs.writeFileSync(path.join(tmp, 'list.txt'), list.map(n => `file '${n}.mp4'`).join('\n'));
	await run(FF, ['-y', '-v', 'error', '-f', 'concat', '-safe', '0', '-i', path.join(tmp, 'list.txt'), '-c', 'copy', path.join(out, 'laser_visions.mp4')]);
	console.log(list.length + ' beams: ' + list.join(' '));
})();
