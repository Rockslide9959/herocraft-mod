// v0.18.7 Charybdis rework: copy CharybdisHarness stills into docs/screenshots/v0.18.7/atlantis/ and encode each film
// (film_<name>_NNN.png) into an MP4 + a frame sheet (never a GIF). Also a contact sheet of the stills.
//   node scratchpad/v0187/charybdis_films_v0187.js <shots dir>   (from the worktree root)
const fs = require('fs');
const path = require('path');
const { execFileSync } = require('child_process');
const FF = 'C:/Users/ethan/AppData/Local/CapCut/Apps/9.5.0.4050/ffmpeg.exe';
const root = process.cwd();
const shots = process.argv[2] || path.join(root, 'run', 'charybdis_shots', 'screenshots');
const out = path.join(root, 'docs', 'screenshots', 'v0.18.7', 'charybdis_rework');
fs.mkdirSync(out, { recursive: true });
const sheet = path.join(root, 'scratchpad', 'contact_sheet.js');
const FILMS = { ritual: ['ritual_and_rise_1_ritual', 15], rise: ['ritual_and_rise_2_rise', 10], fight: ['fight_bite_tail_gulp_jet_roar', 10], death: ['death', 10], turntable: ['model_turntable_360', 24, 1280] }; // fps: the ritual runs 12x, the rest real time

const files = fs.readdirSync(shots).filter(f => f.endsWith('.png')).sort();
const stills = files.filter(f => !f.startsWith('film_'));
for (const f of stills) fs.copyFileSync(path.join(shots, f), path.join(out, f));
if (stills.length) execFileSync('node', [sheet, path.join(out, process.argv[3] || 'contact_sheet.png'), '4', '0.35', ...stills.map(f => path.join(shots, f))]);
for (const [key, [name, fps, width = 854]] of Object.entries(FILMS)) {
	const film = files.filter(f => f.startsWith('film_' + key + '_'));
	if (!film.length) continue;
	const tmp = path.join(shots, '_seq_' + key);
	fs.rmSync(tmp, { recursive: true, force: true });
	fs.mkdirSync(tmp);
	film.forEach((f, i) => fs.copyFileSync(path.join(shots, f), path.join(tmp, String(i).padStart(4, '0') + '.png')));
	const mp4 = path.join(out, name + '.mp4');
	execFileSync(FF, ['-y', '-loglevel', 'error', '-framerate', String(fps), '-i', path.join(tmp, '%04d.png'), '-vf', 'scale=' + width + ':-2', '-c:v', 'h264_mf', '-b:v', '5M',
		'-pix_fmt', 'yuv420p', mp4]);
	fs.rmSync(tmp, { recursive: true, force: true });
	const step = Math.max(1, Math.floor(film.length / 12));
	const pick = [];
	for (let i = 0; i < film.length && pick.length < 12; i += step) pick.push(path.join(shots, film[i]));
	execFileSync('node', [sheet, path.join(out, name + '_sheet.png'), '4', '0.4', ...pick]);
	console.log(name, film.length, 'frames');
}
console.log('done ->', out);
