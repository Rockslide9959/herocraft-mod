// v0.18.11: the cloth Moon Knight is wrapped in (client MoonKnightWrap): textures/entity/moon_knight_bandage.png, 32x16, two strips of
// 32x8 (along, across), woven, dark at the edges where one lies over the next, frayed. Greyish white: each alter tints it.
// Run from the repo root:  node scratchpad/gen_moonknight_bandage.js
'use strict';
const fs = require('fs'), path = require('path');
const { encode } = require('./pngkit');
const W = 32, H = 16, px = Buffer.alloc(W * H * 4);
let seed = 11;
const rnd = () => (seed = (seed * 1103515245 + 12345) & 0x7fffffff) / 0x7fffffff;
for (let s = 0; s < 2; s++) for (let x = 0; x < W; x++) {
	const top = rnd() < 0.3, low = rnd() < 0.3, thread = rnd() < 0.12;
	for (let y = 0; y < 8; y++) {
		if (y === 0 && top || y === 7 && low) continue; // frayed
		let v = 236 + ((x + y) % 2 ? 6 : -8) + (rnd() - 0.5) * 14;
		if (y === 0 || y === 7) v -= 40;
		else if (y === 1 || y === 6) v -= 12;
		if (thread && y > 1 && y < 6) v -= 20;
		if (s && (y === 3 || y === 4)) v -= 10;
		v = Math.max(0, Math.min(255, Math.round(v)));
		px.set([v, Math.round(v * 0.985), Math.round(v * 0.94), 255], ((s * 8 + y) * W + x) * 4);
	}
}
fs.writeFileSync(path.join(__dirname, '..', 'src/main/resources/assets/projecthero/textures/entity/moon_knight_bandage.png'), encode(W, H, px));
