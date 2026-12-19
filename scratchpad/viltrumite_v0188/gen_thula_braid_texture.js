// v0.18.8: Thula's braid texture (ThulaBraidLayer) -> textures/entity/viltrumite/thula_braid.png, 32x16.
//   x 0..15: one plait link, wrapped round the tube (u = round, v = along): two strands crossing in a chevron, light grey with dark partings
//   x 16..23: the tie near the end, dark charcoal
//   x 24..31: the blade, polished steel: bright edges (x 24) darkening to the ridge (x 27-28), lighter again on the far flat
// node scratchpad/viltrumite_v0188/gen_thula_braid_texture.js [hex grey to match the skin, default aaafb5, her skin's hair]
const P = require('../andy/png.js'), path = require('path');
const hex = process.argv[2] || 'aaafb5', base = [0, 2, 4].map(i => parseInt(hex.slice(i, i + 2), 16));
const img = P.blank(32, 16);
const tone = (f) => [...base.map(c => Math.max(0, Math.min(255, Math.round(c * f)))), 255];
for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
	// the left strand leans one way, the right the other, half a link apart: a herringbone round the tube
	const left = x < 8, s = left ? (y + x * 0.9) % 8 : (y + (15 - x) * 0.9 + 4) % 8;
	let f = 0.62 + 0.5 * Math.sin(Math.PI * s / 8);
	if (s < 0.9) f = 0.5; // the parting between lobes
	if (x === 7 || x === 8) f *= 0.82; // where the strands meet
	f *= 0.96 + 0.08 * (((x * 7 + y * 13) % 5) / 4); // a few stray hairs
	P.set(img, x, y, tone(f));
}
for (let y = 0; y < 16; y++) for (let x = 16; x < 24; x++) {
	const rim = y < 2 || y > 13;
	P.set(img, x, y, rim ? [88, 88, 96, 255] : [52, 52, 58, 255]);
}
for (let y = 0; y < 16; y++) for (let x = 24; x < 32; x++) {
	const d = Math.abs(x - 27.5) / 3.5, f = 0.66 + 0.34 * d, glint = (y === 3 || y === 9) && x === 26 ? 1.12 : 1;
	P.set(img, x, y, [210, 216, 226].map(c => Math.min(255, Math.round(c * f * glint))).concat(255));
}
const out = path.join(__dirname, '../../src/main/resources/assets/projecthero/textures/entity/viltrumite/thula_braid.png');
P.write(out, img);
console.log('wrote', out);
