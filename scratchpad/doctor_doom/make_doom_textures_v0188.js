// v0.18.8 Doctor Doom phase looks, made from the v0.18.7 textures (run make_doom_textures.js first; it makes doctor_doom.png from
// the user's PlanetMinecraft skin by M_X, planetminecraft.com/skin/doctor-doom-avengers-doomsday-7075602).
// node scratchpad/doctor_doom/make_doom_textures_v0188.js
//  - doctor_doom_sorcery_glow.png: phase 2: the eyes plus green runes along the hood's edge, the tunic hem and the gauntlets.
//  - doctor_doom_rift_glow.png:    phase 3: violet eyes and rift static over the armour.
//  - doctor_doom_god.png / _glow:  phase 5: God Emperor -- the green cloth turned to white robes, the steel to gold, gold mask.
//  - doom_2099.png / _glow:        the Council's Doom 2099: black-and-crimson tech armour, red eyes.
//  - doom_sorcerer.png / _glow:    the Council's Sorcerer Supreme Doom: violet robes, dark silver, gold trim.
//  - cape_rift.png, cape_god.png, cape_2099.png, cape_sorcerer.png: the cloth cape in each look (DoomCapeLayer).
//  - doombot_glow_white.png: the Doombot glow in white, tinted per role (DoombotRenderer).
'use strict';
const P = require('../pnglib.js');
const path = require('path');
const ENT = path.join(__dirname, '../../src/main/resources/assets/projecthero/textures/entity/doctor_doom');

class Img {
	constructor(w, h, px) { this.w = w; this.h = h; this.px = px ? Buffer.from(px) : Buffer.alloc(w * h * 4); }
	get(x, y) { const i = (y * this.w + x) * 4; return [this.px[i], this.px[i + 1], this.px[i + 2], this.px[i + 3]]; }
	set(x, y, c) { const i = (y * this.w + x) * 4; for (let k = 0; k < 4; k++) this.px[i + k] = c[k]; }
	save(f) { P.write(path.join(ENT, f), this.w, this.h, this.px); console.log('wrote', f); }
}
const load = (f) => { const s = P.read(path.join(ENT, f)); return new Img(s.W, s.H, s.px); };
const clamp = (v) => Math.max(0, Math.min(255, Math.round(v)));
const lum = (c) => (c[0] * 0.3 + c[1] * 0.59 + c[2] * 0.11);
const isGreen = (c) => c[3] > 0 && c[1] > c[0] + 6 && c[1] >= c[2] - 4;
const isSteel = (c) => c[3] > 0 && !isGreen(c) && Math.max(c[0], c[1], c[2]) - Math.min(c[0], c[1], c[2]) < 28 && lum(c) > 40;
const ramp = (c, lo, hi) => { const k = Math.min(1, lum(c) / 200); return [clamp(lo[0] + (hi[0] - lo[0]) * k), clamp(lo[1] + (hi[1] - lo[1]) * k), clamp(lo[2] + (hi[2] - lo[2]) * k), c[3]]; };
// a seeded random so the textures don't change run to run
let seed = 0xD00D;
const rnd = () => { seed = (seed * 1103515245 + 12345) & 0x7fffffff; return seed / 0x7fffffff; };

const doom = load('doctor_doom.png');
const eyes = [[2, 3], [5, 3], [2, 4], [5, 4]];

// ---------------------------------------------------------------- recolours
function recolour(src, cloth, steel, other) {
	const out = new Img(64, 64, src.px);
	for (let y = 0; y < 64; y++) for (let x = 0; x < 64; x++) {
		const c = src.get(x, y);
		if (c[3] === 0) continue;
		if (isGreen(c)) out.set(x, y, cloth(c, x, y));
		else if (isSteel(c)) out.set(x, y, steel(c, x, y));
		else if (other) out.set(x, y, other(c, x, y));
	}
	return out;
}
// God Emperor: white robes with a warm gold shade, gold armour, a gold mask
const god = recolour(doom, (c) => ramp(c, [150, 138, 110], [255, 250, 236]), (c) => ramp(c, [120, 82, 18], [255, 214, 92]),
	(c) => lum(c) < 40 ? [clamp(c[0] * 0.8 + 40), clamp(c[1] * 0.7 + 26), clamp(c[2] * 0.5), c[3]] : c);
// gold trim down the robe's front (body front centre column) and the hood edge
for (let y = 20; y < 32; y++) { god.set(23, y, [255, 206, 70, 255]); god.set(24, y, [236, 180, 52, 255]); }
for (let x = 40; x < 48; x++) god.set(x, 8, [255, 210, 80, 255]);
god.save('doctor_doom_god.png');
// Doom 2099: black armour, crimson cloth
const d2099 = recolour(doom, (c) => ramp(c, [60, 6, 10], [190, 26, 30]), (c) => ramp(c, [16, 16, 20], [86, 88, 96]));
for (let y = 20; y < 32; y += 3) { d2099.set(20, y, [255, 40, 30, 255]); d2099.set(27, y, [255, 40, 30, 255]); } // red circuit lines
d2099.save('doom_2099.png');
// Sorcerer Supreme: violet robes, dark silver, gold trim at the hem
const sorc = recolour(doom, (c) => ramp(c, [40, 12, 70], [150, 70, 210]), (c) => ramp(c, [40, 40, 50], [150, 150, 165]));
for (let x = 20; x < 28; x++) sorc.set(x, 31, [230, 180, 60, 255]);
sorc.save('doom_sorcerer.png');

// ---------------------------------------------------------------- glows (drawn full-bright)
function glowWith(colour, extra) {
	const g = new Img(64, 64);
	for (const [x, y] of eyes) g.set(8 + x, 8 + y, colour);
	if (extra) extra(g);
	return g;
}
const RUNE = [90, 255, 130, 255];
glowWith([120, 255, 140, 255], (g) => {
	// runes: every other pixel along the hood overlay's front edge, the tunic hem, a sigil on the chest, the gauntlets' cuffs
	for (let x = 40; x < 48; x += 2) g.set(x, 8, RUNE);
	for (let y = 9; y < 16; y += 2) { g.set(40, y, RUNE); g.set(47, y, RUNE); }
	for (let x = 20; x < 28; x += 2) g.set(x + ((x / 2) % 2), 31, RUNE);
	for (const [x, y] of [[23, 23], [24, 23], [22, 24], [25, 24], [23, 25], [24, 25]]) g.set(x, y, RUNE);
	for (let x = 44; x < 48; x++) g.set(x, 30, RUNE); // right gauntlet cuff (front)
	for (let x = 36; x < 40; x++) g.set(x, 62, RUNE); // left gauntlet cuff (front)
	for (let x = 40; x < 44; x++) g.set(x, 30, RUNE);
	for (let x = 32; x < 36; x++) g.set(x, 62, RUNE);
}).save('doctor_doom_sorcery_glow.png');
const VIOLET = [200, 110, 255, 255];
glowWith(VIOLET, (g) => {
	// rift static: short broken scan lines over the body, arms and legs (front and back)
	const regions = [[20, 20, 8, 12], [32, 20, 8, 12], [44, 20, 4, 12], [36, 52, 4, 12], [4, 20, 4, 12], [20, 52, 4, 12]];
	for (const [x0, y0, w, h] of regions) for (let y = y0; y < y0 + h; y++) {
		if (rnd() < 0.3) { const x = x0 + Math.floor(rnd() * w); const len = 1 + Math.floor(rnd() * 3); for (let k = 0; k < len && x + k < x0 + w; k++) g.set(x + k, y, [VIOLET[0], VIOLET[1], VIOLET[2], 200]); }
	}
}).save('doctor_doom_rift_glow.png');
glowWith([255, 250, 215, 255], (g) => {
	for (let y = 20; y < 32; y += 2) g.set(23, y, [255, 220, 120, 255]); // the robe's gold seam shines
}).save('doctor_doom_god_glow.png');
glowWith([255, 40, 30, 255], (g) => { for (let y = 20; y < 32; y += 3) { g.set(20, y, [255, 50, 40, 255]); g.set(27, y, [255, 50, 40, 255]); } }).save('doom_2099_glow.png');
glowWith([210, 140, 255, 255], (g) => { for (let x = 44; x < 48; x++) g.set(x, 30, [220, 150, 255, 255]); for (let x = 36; x < 40; x++) g.set(x, 62, [220, 150, 255, 255]); })
	.save('doom_sorcerer_glow.png');

// ---------------------------------------------------------------- capes (64x48: outside left half, lining right half)
const cape = load('cape.png');
function capeAs(file, lo, hi, hem) {
	const out = new Img(cape.w, cape.h, cape.px);
	for (let y = 0; y < cape.h; y++) for (let x = 0; x < cape.w; x++) {
		const c = cape.get(x, y);
		if (c[3] === 0) continue;
		// the original cape is dark green: map its brightness onto the new ramp
		const k = Math.min(1, (c[0] + c[1] + c[2]) / 3 / 70);
		let o = [clamp(lo[0] + (hi[0] - lo[0]) * k), clamp(lo[1] + (hi[1] - lo[1]) * k), clamp(lo[2] + (hi[2] - lo[2]) * k), 255];
		if (x >= 32) o = [clamp(o[0] * 0.55), clamp(o[1] * 0.55), clamp(o[2] * 0.55), 255];
		if (hem && x < 32 && y >= 44) o = hem;
		out.set(x, y, o);
	}
	out.save(file);
}
capeAs('cape_rift.png', [14, 6, 24], [86, 40, 140], [170, 90, 255, 255]);
capeAs('cape_god.png', [170, 150, 110], [255, 248, 230], [255, 200, 70, 255]);
capeAs('cape_2099.png', [20, 4, 6], [120, 18, 22], [20, 20, 24, 255]);
capeAs('cape_sorcerer.png', [30, 8, 54], [120, 54, 170], [230, 180, 60, 255]);

// ---------------------------------------------------------------- the Doombot glow, white (tinted per role)
const bg = load('doombot_glow.png');
const white = new Img(64, 64);
for (let y = 0; y < 64; y++) for (let x = 0; x < 64; x++) { const c = bg.get(x, y); if (c[3] > 0) white.set(x, y, [255, 255, 255, c[3]]); }
white.save('doombot_glow_white.png');
