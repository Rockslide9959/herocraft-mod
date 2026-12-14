// v0.18.7 Doctor Doom textures from the user's PlanetMinecraft skin
// (https://www.planetminecraft.com/skin/doctor-doom-avengers-doomsday-7075602/ by M_X, saved as scratchpad/doctor_doom/pmc_doctor_doom_skin.png).
// node scratchpad/doctor_doom/make_doom_textures.js
//  - doctor_doom.png: the skin with the cape painted down the back taken off: the body back becomes the front's armour
//    (mirrored), each leg back its own front (mirrored), the back overlays are cleared. The hood stays (it is on the head).
//  - doctor_doom_cracked.png: phase 4+, a crack down the mask's left side showing the scarred face and a red eye.
//  - doctor_doom_glow.png: the eye slits (sorcery: green glow, drawn full-bright in game).
//  - cape.png (64x48, DoomCapeLayer: outside left half, lining right half): the painted cape (body back over the leg backs,
//    8x24) scaled up with fold shading; the lining a darker copy.
//  - doombot.png / doombot_glow.png: a Doombot painted from Doom's armour: no hood (steel head plating with rivets), every
//    green cloth panel turned to gunmetal, red eyes and a red chest light.
//  - item/shard_of_dooms_mask.png (16x16) and the core / rift textures.
'use strict';
const P = require('../pnglib.js');
const path = require('path');
const fs = require('fs');
const ENT = path.join(__dirname, '../../src/main/resources/assets/projecthero/textures/entity/doctor_doom');
const ITEM = path.join(__dirname, '../../src/main/resources/assets/projecthero/textures/item');
fs.mkdirSync(ENT, { recursive: true });
const src = P.read(path.join(__dirname, 'pmc_doctor_doom_skin.png'));
if (src.W !== 64 || src.H !== 64) throw new Error('want a 64x64 skin');

class Img {
	constructor(w, h, px) { this.w = w; this.h = h; this.px = px ? Buffer.from(px) : Buffer.alloc(w * h * 4); }
	get(x, y) { const i = (y * this.w + x) * 4; return [this.px[i], this.px[i + 1], this.px[i + 2], this.px[i + 3]]; }
	set(x, y, c) { const i = (y * this.w + x) * 4; for (let k = 0; k < 4; k++) this.px[i + k] = c[k]; }
	clear(x0, y0, w, h) { for (let y = y0; y < y0 + h; y++) for (let x = x0; x < x0 + w; x++) this.set(x, y, [0, 0, 0, 0]); }
	save(f) { P.write(f, this.w, this.h, this.px); }
}
const skin = new Img(64, 64, src.px);
const isGreen = (c) => c[3] > 0 && c[1] > c[0] + 6 && c[1] >= c[2] - 4;
const clamp = (v) => Math.max(0, Math.min(255, Math.round(v)));

// ---------------------------------------------------------------- Doom without the painted cape
const doom = new Img(64, 64, skin.px);
// body back (32..39, 20..31) <- body front (20..27) mirrored
for (let y = 0; y < 12; y++) for (let x = 0; x < 8; x++) doom.set(32 + x, 20 + y, skin.get(20 + (7 - x), 20 + y));
// right leg back (12..15, 20..31) <- right leg front (4..7) mirrored; left leg back (28..31, 52..63) <- left leg front (20..23)
for (let y = 0; y < 12; y++) for (let x = 0; x < 4; x++) {
	doom.set(12 + x, 20 + y, skin.get(4 + (3 - x), 20 + y));
	doom.set(28 + x, 52 + y, skin.get(20 + (3 - x), 52 + y));
}
// back overlays: body (32,36), right leg (12,36), left leg (12,52)
doom.clear(32, 36, 8, 12);
doom.clear(12, 36, 4, 12);
doom.clear(12, 52, 4, 12);
doom.save(path.join(ENT, 'doctor_doom.png'));

// ---------------------------------------------------------------- the cracked mask (phase 4+)
const cracked = new Img(64, 64, doom.px);
const CRACK = [6, 4, 4, 255], SCAR = [138, 64, 58, 255], SCAR_DK = [96, 40, 38, 255], EYE = [235, 40, 30, 255];
// head front is (8..15, 8..15); the crack runs from the brow down through his left eye (x 5) to the jaw
const crackPath = [[6, 0], [6, 1], [5, 2], [6, 3], [5, 4], [6, 5], [5, 6], [6, 7], [4, 5], [3, 6]];
for (const [x, y] of crackPath) cracked.set(8 + x, 8 + y, CRACK);
for (const [x, y] of [[7, 1], [7, 2], [7, 3], [7, 4], [6, 4], [7, 5]]) cracked.set(8 + x, 8 + y, (x + y) % 2 ? SCAR : SCAR_DK);
cracked.set(8 + 6, 8 + 2, EYE);
cracked.set(8 + 5, 8 + 3, EYE);
// the overlay's mask plate over that side is broken off
for (const [x, y] of [[5, 2], [5, 3], [5, 4], [6, 5], [5, 6], [6, 3]]) cracked.set(40 + x, 8 + y, [0, 0, 0, 0]);
cracked.save(path.join(ENT, 'doctor_doom_cracked.png'));

// ---------------------------------------------------------------- eye glow
const glow = new Img(64, 64);
const GLOW = [120, 255, 140, 255];
for (const [x, y] of [[2, 3], [5, 3], [2, 4], [5, 4]]) glow.set(8 + x, 8 + y, GLOW);
glow.save(path.join(ENT, 'doctor_doom_glow.png'));
const crackedGlow = new Img(64, 64);
for (const [x, y] of [[2, 3], [2, 4]]) crackedGlow.set(8 + x, 8 + y, GLOW);
for (const [x, y] of [[6, 2], [5, 3]]) crackedGlow.set(8 + x, 8 + y, [255, 70, 40, 255]);
crackedGlow.save(path.join(ENT, 'doctor_doom_cracked_glow.png'));

// ---------------------------------------------------------------- the cloth cape (64x48)
const strip = []; // 8 x 24: the body back over the two leg backs
for (let y = 0; y < 12; y++) { const row = []; for (let x = 0; x < 8; x++) row.push(skin.get(32 + x, 20 + y)); strip.push(row); }
for (let y = 0; y < 12; y++) { const row = []; for (let x = 0; x < 4; x++) row.push(skin.get(12 + x, 20 + y)); for (let x = 0; x < 4; x++) row.push(skin.get(28 + x, 52 + y)); strip.push(row); }
const cape = new Img(64, 48);
const CAPE_GREEN = [24, 58, 40];
for (let y = 0; y < 48; y++) for (let x = 0; x < 32; x++) {
	let c = strip[Math.min(23, y >> 1)][x >> 2];
	if (!isGreen(c)) c = [CAPE_GREEN[0] + 6, CAPE_GREEN[1] + 6, CAPE_GREEN[2] + 4, 255]; // the boots at the bottom of the strip: cloth instead
	const fold = 0.86 + 0.18 * Math.sin(x * 0.62) * Math.sin(x * 0.21 + 1.1); // vertical folds
	const hem = y >= 45 ? 0.62 : 1.0; // a dark hem
	const grain = 0.96 + ((x * 7 + y * 13) % 5) * 0.015;
	const k = fold * hem * grain;
	cape.set(x, y, [clamp(c[0] * k), clamp(c[1] * k), clamp(c[2] * k), 255]);
	const lining = [clamp(c[0] * k * 0.55), clamp(c[1] * k * 0.6), clamp(c[2] * k * 0.55), 255];
	cape.set(32 + x, y, lining);
}
cape.save(path.join(ENT, 'cape.png'));

// ---------------------------------------------------------------- the Doombot
const bot = new Img(64, 64, doom.px);
const steel = (c, k = 1) => { const l = (c[0] + c[1] + c[2]) / 3; const v = 70 + l * 1.25; return [clamp(v * 0.92 * k), clamp(v * 0.97 * k), clamp(v * 1.08 * k), c[3]]; };
for (let y = 0; y < 64; y++) for (let x = 0; x < 64; x++) {
	const c = bot.get(x, y);
	if (isGreen(c)) bot.set(x, y, steel(c, 0.8));
}
// the head: steel plating where the hood was (top, sides, back), rivets; the face keeps the mask
const PLATE = [118, 124, 138, 255], PLATE_DK = [82, 88, 100, 255], RIVET = [170, 176, 190, 255];
for (const [x0, y0] of [[8, 0], [16, 0], [0, 8], [16, 8], [24, 8]]) for (let y = 0; y < 8; y++) for (let x = 0; x < 8; x++) {
	const seam = (x === 0 || x === 7 || y === 0 || y === 7);
	bot.set(x0 + x, y0 + y, seam ? PLATE_DK : ((x === 2 || x === 5) && (y === 2 || y === 5) ? RIVET : PLATE));
}
// the face frame (was the hood's edge) and the hood overlay go
for (let y = 0; y < 8; y++) { bot.set(8, 8 + y, PLATE_DK); bot.set(15, 8 + y, PLATE_DK); }
for (let x = 0; x < 8; x++) bot.set(8 + x, 8, PLATE_DK);
bot.clear(32, 0, 32, 16);
// eyes red, a chest light
const RED = [230, 30, 24, 255];
for (const [x, y] of [[2, 3], [5, 3]]) bot.set(8 + x, 8 + y, RED);
bot.set(23, 23, [255, 70, 50, 255]); bot.set(24, 23, [255, 70, 50, 255]);
// a serial plate on the back
for (let x = 2; x < 6; x++) bot.set(32 + x, 23, [200, 200, 205, 255]);
bot.save(path.join(ENT, 'doombot.png'));
const botGlow = new Img(64, 64);
for (const [x, y] of [[10, 11], [13, 11], [23, 23], [24, 23]]) botGlow.set(x, y, [255, 60, 40, 255]);
botGlow.save(path.join(ENT, 'doombot_glow.png'));

// ---------------------------------------------------------------- small textures
function noiseTex(file, w, h, fn) { const im = new Img(w, h); for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) im.set(x, y, fn(x, y)); im.save(file); }
// the core crystal: dark violet-green facets
noiseTex(path.join(ENT, 'core.png'), 16, 16, (x, y) => {
	const f = ((x * 3 + y * 5) % 7) / 7;
	return [clamp(40 + 60 * f), clamp(120 + 110 * f), clamp(70 + 60 * f), 255];
});
// white for tinted shapes (dome, rift)
noiseTex(path.join(ENT, 'white.png'), 4, 4, () => [255, 255, 255, 255]);
// the shard: a grey mask fragment with a green edge and a crack
const shard = new Img(16, 16);
const SHARD_PTS = [];
for (let y = 2; y < 15; y++) for (let x = 3; x < 13; x++) {
	const inside = (x - 3) > (14 - y) * 0.35 && (12 - x) > (y - 2) * 0.28;
	if (inside) SHARD_PTS.push([x, y]);
}
for (const [x, y] of SHARD_PTS) {
	const l = 120 + ((x * 11 + y * 7) % 5) * 14;
	shard.set(x, y, [l, l + 4, l + 10, 255]);
}
for (const [x, y] of SHARD_PTS) {
	const edge = !SHARD_PTS.some(([a, b]) => a === x + 1 && b === y) || !SHARD_PTS.some(([a, b]) => a === x && b === y + 1);
	if (edge) shard.set(x, y, [40, 140, 80, 255]);
}
for (const [x, y] of [[7, 4], [8, 6], [7, 8], [8, 10], [7, 12]]) shard.set(x, y, [20, 22, 26, 255]);
shard.set(9, 7, [120, 255, 150, 255]); // the eye slit's last glow
shard.save(path.join(ITEM, 'shard_of_dooms_mask.png'));
console.log('done');
