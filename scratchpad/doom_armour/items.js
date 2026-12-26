// The two Masks of Doom (item pictures), from the boss's own face pixels: node scratchpad/doom_armour/items.js
'use strict';
const P = require('../pnglib.js'), path = require('path');
const T = path.join(__dirname, '../../src/main/resources/assets/projecthero/textures/item');
const ROWS = [ // . none, o outline, d dark, m mid, l light, h highlight, e eye, s slot
	'................', '....oooooooo....', '...ollhhhhllo...', '..olmmmllmmmlo..', '..omddmmmmddmo..', '..odddmmmmdddo..', '..oeeedmmdeeeo..',
	'..odeemmmmeedo..', '..ommmmllmmmmo..', '..ommmdlldmmmo..', '..odmmmddmmmdo..', '..odmssssssmdo..', '...odmmmmmmdo...', '...odssssssdo...', '....oddmmddo....', '.....oooooo.....'];
const PAL = {
	mask_of_doom: { o: [22, 26, 28], d: [62, 70, 72], m: [104, 114, 114], l: [142, 152, 150], h: [182, 192, 186], e: [12, 16, 14], s: [30, 34, 36] },
	mask_of_doom_burning: { o: [70, 16, 8], d: [168, 44, 14], m: [226, 96, 24], l: [250, 156, 44], h: [255, 224, 120], e: [40, 8, 4], s: [255, 240, 170] },
};
for (const n in PAL) {
	const px = Buffer.alloc(16 * 16 * 4);
	ROWS.forEach((r, y) => {
		if (r.length !== 16) throw new Error('row ' + y + ' is ' + r.length);
		[...r].forEach((c, x) => {
			const q = PAL[n][c];
			if (q) { px[(y * 16 + x) * 4] = q[0]; px[(y * 16 + x) * 4 + 1] = q[1]; px[(y * 16 + x) * 4 + 2] = q[2]; px[(y * 16 + x) * 4 + 3] = 255; }
			else if (c !== '.') throw new Error('?' + c);
		});
	});
	P.write(path.join(T, n + '.png'), 16, 16, px);
}
