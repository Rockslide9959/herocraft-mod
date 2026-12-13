// v0.18.7 Space Suit refit: SuitFitFilmHarness output (run/space_suit_out) -> docs/screenshots/v0.18.7/space_suit.
//   node scratchpad/space_gear_v0182/suitfit_film.js before   stills as before_*.png
//   node scratchpad/space_gear_v0182/suitfit_film.js after    stills as after_*.png, every film_* as MP4 (10 fps) + 16-frame sheet,
//                                                             and compare_*.png (before | after, labelled) for every still both runs have.
// Never a GIF. Deletes run/space_suit_out afterwards (keep disk use small).
const fs = require('fs');
const path = require('path');
const { execFileSync } = require('child_process');
const FF = 'C:/Users/ethan/AppData/Local/CapCut/Apps/9.5.0.4050/ffmpeg.exe';
const tag = process.argv[2] || 'after';
const root = process.cwd();
const base = path.join(root, 'run', 'space_suit_out');
const shots = path.join(base, 'screenshots');
const out = path.join(root, 'docs', 'screenshots', 'v0.18.7', process.env.SUIT_DIR || 'space_suit'); // SUIT_DIR=space_suit_skin for the skin-look round
const CS = path.join(root, 'scratchpad', 'contact_sheet.js');
fs.mkdirSync(out, { recursive: true });
for (const f of fs.readdirSync(shots).filter(f => f.endsWith('.png'))) fs.copyFileSync(path.join(shots, f), path.join(out, tag + '_' + f));
if (tag === 'after') {
	for (const dir of fs.readdirSync(base).filter(d => d.startsWith('film_'))) {
		const film = path.join(base, dir, 'screenshots');
		const frames = fs.readdirSync(film).filter(f => /^f\d{3}\.png$/.test(f)
			&& fs.readFileSync(path.join(film, f)).subarray(-8, -4).toString() === 'IEND').sort();
		if (frames.length < 4) continue;
		const name = dir.replace(/^film_/, '');
		const pick = [];
		for (let i = 0; i < 16; i++) pick.push(path.join(film, frames[Math.round(i * (frames.length - 1) / 15)]));
		execFileSync('node', [CS, path.join(out, name + '_sheet.png'), '4', '0.45', ...pick]);
		const tmp = path.join(film, '_seq');
		fs.rmSync(tmp, { recursive: true, force: true });
		fs.mkdirSync(tmp);
		frames.forEach((f, i) => fs.copyFileSync(path.join(film, f), path.join(tmp, String(i).padStart(4, '0') + '.png')));
		execFileSync(FF, ['-y', '-loglevel', 'error', '-framerate', '10', '-i', path.join(tmp, '%04d.png'), '-vf', 'scale=960:-2', '-c:v', 'h264_mf', '-b:v', '4M',
			'-pix_fmt', 'yuv420p', path.join(out, name + '.mp4')]);
		fs.rmSync(tmp, { recursive: true, force: true });
	}
	for (const f of fs.readdirSync(out).filter(f => f.startsWith('after_') && f.endsWith('.png'))) {
		const b = path.join(out, 'before_' + f.slice(6));
		if (!fs.existsSync(b)) continue;
		execFileSync('powershell', ['-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', path.join(__dirname, 'compare.ps1'), b, path.join(out, f), path.join(out, 'compare_' + f.slice(6))]);
	}
}
fs.rmSync(base, { recursive: true, force: true });
console.log('done', out);
