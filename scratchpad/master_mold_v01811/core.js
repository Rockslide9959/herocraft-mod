// v0.18.11: the Master Mold Core item in the new body's colours: an indigo housing with four clamps round a furnace heart.
//   node scratchpad/master_mold_v01811/core.js
const fs = require('fs'), path = require('path'), { encode } = require('../pngkit'), { PAL } = require('./rig.js');
const px = Buffer.alloc(16 * 16 * 4), mix = (a, b, t) => a.map((v, i) => v + (b[i] - v) * t);
const put = (x, y, c) => { const i = (y * 16 + x) * 4; c.forEach((v, k) => px[i + k] = Math.round(Math.min(255, v))); px[i + 3] = 255; };
for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
	const X = x - 7.5, Y = y - 7.5, d = Math.hypot(X, Y), lit = (-X - Y) / 12, clamp = Math.min(Math.abs(X), Math.abs(Y)) < 1.1;
	if (d < 1.6) put(x, y, PAL.gW);
	else if (d < 3) put(x, y, PAL.gY);
	else if (d < 4.2) put(x, y, clamp ? PAL.indD : PAL.gO);
	else if (d < 6.6) put(x, y, clamp ? mix(PAL.steel, PAL.bone, .5 + lit) : mix(PAL.indD, PAL.indL, .5 + lit));
	else if (d < 7.7) put(x, y, clamp ? PAL.steel : PAL.ink);
}
fs.writeFileSync(path.join(__dirname, '../../src/main/resources/assets/projecthero/textures/item/master_mold_core.png'), encode(16, 16, px));
