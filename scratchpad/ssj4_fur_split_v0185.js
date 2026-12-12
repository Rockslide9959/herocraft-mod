// v0.18.5 (user: "make the ss4 red fur and wastband and armband toggleable in the N menu"): split the masked SSJ4 overlay
// (ssj4_fur.png / ssj4_fur_slim.png, see ssj4_fur_mask_v0185.js) into three textures the renderer draws one by one:
//   ssj4_fur_red*.png   the red fur (torso and arms)
//   ssj4_sash*.png      the blue waist sash and yellow belt line (torso / jacket texels)
//   ssj4_bands*.png     the blue wristbands (arm / sleeve texels)
// node scratchpad/ssj4_fur_split_v0185.js
'use strict';
const fs = require('fs');
const path = require('path');
const { encodePng, decodePng } = require('./lib_png');
const DIR = path.join(__dirname, '..', 'src/main/resources/assets/projecthero/textures/entity/saiyan');
function hue(r, g, b) {
	const mx = Math.max(r, g, b), mn = Math.min(r, g, b), d = mx - mn;
	if (!d) return -1;
	let h = mx === r ? ((g - b) / d) % 6 : mx === g ? (b - r) / d + 2 : (r - g) / d + 4;
	h *= 60;
	return h < 0 ? h + 360 : h;
}
// the torso and jacket of the 64x64 player layout (everything else that carries texels here is an arm or sleeve)
const torso = (x, y) => x >= 16 && x < 40 && y >= 16 && y < 48;
for (const sfx of ['', '_slim']) {
	const img = decodePng(fs.readFileSync(path.join(DIR, 'ssj4_fur' + sfx + '.png')));
	const outs = { fur_red: Buffer.alloc(64 * 64 * 4), sash: Buffer.alloc(64 * 64 * 4), bands: Buffer.alloc(64 * 64 * 4) };
	const n = { fur_red: 0, sash: 0, bands: 0 };
	for (let y = 0; y < 64; y++) for (let x = 0; x < 64; x++) {
		const i = (y * 64 + x) * 4;
		if (!img.px[i + 3]) continue;
		const h = hue(img.px[i], img.px[i + 1], img.px[i + 2]);
		const red = h >= 300 || (h >= 0 && h <= 20);
		const kind = red ? 'fur_red' : torso(x, y) ? 'sash' : 'bands';
		for (let k = 0; k < 4; k++) outs[kind][i + k] = img.px[i + k];
		n[kind]++;
	}
	for (const k of Object.keys(outs)) fs.writeFileSync(path.join(DIR, 'ssj4_' + k + sfx + '.png'), encodePng(64, 64, outs[k]));
	console.log(sfx || 'wide', n);
}
