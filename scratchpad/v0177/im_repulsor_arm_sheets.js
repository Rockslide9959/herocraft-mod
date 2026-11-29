// v0.17.7 repulsor arm: frame sheets taken at each shot (3 ticks after the press) instead of evenly spaced frames.
// node scratchpad/v0177/im_repulsor_arm_sheets.js   (after im_repulsor_arm_films.js, from the checkout root)
const path = require('path');
const fs = require('fs');
const { execFileSync } = require('child_process');
const shots = path.join(process.cwd(), 'run', 'screenshots', 'screenshots');
const out = path.join(process.cwd(), 'docs', 'screenshots', 'v0177', 'ironman_misc');
const sheet = path.join(process.cwd(), 'scratchpad', 'contact_sheet.js');
// film tag -> [shots, gap]; shot n is pressed at film frame 4 + n * gap
const films = { mk7_centurion_behind: [12, 12], mk7_centurion_front: [12, 12], mk3_classic_behind: [12, 14], mk3_first_person: [8, 14] };
for (const [tag, [n, gap]] of Object.entries(films)) {
	const files = [];
	for (let i = 0; i < n; i++) {
		const f = path.join(shots, `arm_${tag}_${String(7 + i * gap).padStart(3, '0')}.png`);
		if (fs.existsSync(f)) files.push(f);
	}
	execFileSync('node', [sheet, path.join(out, tag + '_sheet.png'), '4', '0.5', ...files]);
	console.log(tag, files.length);
}
