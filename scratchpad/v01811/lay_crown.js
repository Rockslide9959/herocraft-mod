// v0.18.11: lay a loose helmet crown down. Some of the suit skins paint the middle of the hat layer's top but nothing round its
// upper edge, so that paint hung in the air half a pixel over the helmet (two red dashes when seen level with it). For those suits
// the paint moves onto the head's own top: the same colours, no gap. Suits whose crown runs on down the hat's sides keep it.
// Safe to run again; make_im_suits.js and make_im_battle_damage.js run it when they have written the textures.
//   node scratchpad/v01811/lay_crown.js
'use strict';
const fs = require('fs');
const path = require('path');
const PNG = require('../pnglib.js');
const ARMOR = path.resolve(__dirname, '..', '..', 'src/main/resources/assets/projecthero/textures/armor');
const SUITS = ['mark_iii', 'mark_4', 'mark_2', 'mark_6', 'mark_9', 'mark_11', 'mark_12'];

for (const suit of SUITS) {
	for (const [dir, skin, lights] of [['', suit, ['_glowmask']], ['damage', suit, ['_glow', '_hot']]]) {
		const file = s => path.join(ARMOR, dir, skin + s + '.png');
		if (!fs.existsSync(file(''))) continue;
		const base = PNG.read(file('')), n = base.W, k = n / 64, opaque = [];
		for (let tile = 0; tile < base.H / n; tile++) {
			for (let y = 0; y < 8 * k; y++) for (let x = 40 * k; x < 48 * k; x++) opaque.push(base.px[((tile * n + y) * n + x) * 4 + 3] > 0);
		}
		for (const s of ['', ...lights]) {
			if (!fs.existsSync(file(s))) continue;
			const img = PNG.read(file(s));
			let moved = 0, at = 0;
			for (let tile = 0; tile < img.H / n; tile++) {
				for (let y = 0; y < 8 * k; y++) for (let x = 40 * k; x < 48 * k; x++) {
					const from = ((tile * n + y) * n + x) * 4, to = from - 32 * k * 4;
					if (opaque[at++] || img.px[from + 3] > 0) {
						for (let c = 0; c < 4; c++) { img.px[to + c] = img.px[from + c]; img.px[from + c] = 0; }
						moved++;
					}
				}
			}
			if (moved > 0) PNG.write(file(s), img.W, img.H, img.px);
			console.log(path.basename(file(s)), dir, moved);
		}
	}
}
