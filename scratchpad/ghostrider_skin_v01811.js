// v0.18.11 Ghost Rider's skin (user: "Use this skin for the new ghost rider model please"):
//   "Ghost Rider Revamped" by Kill3rCreeper  https://www.planetminecraft.com/skin/ghost-rider-revamped/  (64x64, wide arms)
// Original in scratchpad/ghost_rider_refs. Writes, from it:
//   ghost_rider.png        the skin; the flat flames on the hat layer are left out (the 3D skull fire is there instead)
//   ghost_rider_blue.png   the same with its painted fire burning blue (Vengeance full)
//   ghost_rider_glow.png / _glow_blue.png   the painted fire and the eyes alone, drawn full bright
//   ghost_rider_bone.png   before he ignites: bare bone all round the skull, dead sockets, an unlit collar
// node scratchpad/ghostrider_skin_v01811.js   (from the worktree root)
const p = require('./pnglib.js'), path = require('path');
const im = p.read(path.join(__dirname, 'ghost_rider_refs', 'pmc_ghost_rider_revamped.png'));
const OUT = path.join(__dirname, '..', 'src/main/resources/assets/projecthero/textures/entity/ghost_rider');
const at = (u, v) => (v * 64 + u) * 4;
const get = (px, u, v) => [...px.subarray(at(u, v), at(u, v) + 4)];
const set = (px, u, v, c) => { for (let i = 0; i < 4; i++) px[at(u, v) + i] = Math.max(0, Math.min(255, Math.round(c[i]))); };
const head = (u, v) => v < 16 && u < 32, hat = (u, v) => v < 16 && u >= 32;
const front = (u, v) => v >= 8 && v < 16 && (u % 32) >= 8 && (u % 32) < 16;
const burning = ([r, g, b, a]) => a > 10 && r > 185 && (r - b) / r > 0.3;
const eye = (u, v) => v >= 8 && v < 16 && u >= 8 && u < 16;

const skin = Buffer.from(im.px);
for (let v = 0; v < 16; v++) for (let u = 32; u < 64; u++) {
	// the hat keeps the raised bone of the face and jaw, and nothing that is fire
	const c = get(skin, u, v);
	if (!front(u, v) && c[3] > 10) set(skin, u, v, [0, 0, 0, 0]);
}
const blue = Buffer.from(skin), glow = Buffer.alloc(skin.length), glowBlue = Buffer.alloc(skin.length), bone = Buffer.from(skin);
const toBlue = ([r, g, b, a]) => { // the same light and dark, run from deep blue to near white
	const t = Math.min(1, (r * 0.3 + g * 0.6 + b * 0.1) / 235), k = Math.pow(t, 1.4);
	return [20 + 190 * k * k, 70 + 180 * t * t + 5, 170 + 85 * t, a];
};
let seed = 7;
const rnd = () => (seed = (seed * 16807) % 2147483647) / 2147483647;
const noise = [...Array(64 * 16)].map(rnd);
let fire = 0;
for (let v = 0; v < 64; v++) for (let u = 0; u < 64; u++) {
	const c = get(skin, u, v);
	if (!burning(c)) continue;
	if (head(u, v) && front(u, v) && (c[0] - c[2]) / c[0] < 0.6) continue; // (shaded bone, not fire)
	fire++;
	set(blue, u, v, toBlue(c));
	set(glow, u, v, c);
	set(glowBlue, u, v, toBlue(c));
	if (head(u, v) && !front(u, v)) continue;
	set(bone, u, v, v < 16 ? [34, 22, 16, 255] : [c[0] * 0.13 + 14, c[1] * 0.1 + 12, c[2] * 0.1 + 18, 255]); // dead sockets; a dark collar
}
// the skull behind the face: the face's own bone colours, darker low down and at the temple, with a suture and the ear hole
const B = [246, 241, 214], S = [201, 190, 150], D = [120, 101, 74];
const mix = (a, b, t) => [0, 1, 2].map(i => a[i] + (b[i] - a[i]) * t).concat(255);
for (let v = 0; v < 16; v++) for (let u = 0; u < 32; u++) {
	if (front(u, v) || (v < 8 && (u < 8 || u >= 24))) continue;
	const n = noise[v * 64 + u] - 0.5;
	if (v < 8) {
		if (u < 16) set(bone, u, v, mix(B, S, 0.12 + 0.2 * n + (u === 11 && v < 6 ? 0.45 : 0))); // the crown, its suture
		else set(bone, u, v, mix(S, D, 0.55 + 0.4 * n)); // under the jaw
		continue;
	}
	const y = v - 8, face = u < 8 ? 0 : u < 24 ? 2 : 3, x = face === 0 ? 7 - u : face === 2 ? u - 16 : u - 24; // x: back from the face
	let t = 0.1 + y * 0.055 + 0.22 * n;
	if (face !== 3) {
		if (y === 2 && x > 0 && x < 5 || y === 3 && (x === 1 || x === 5)) t += 0.42; // the temple's edge
		if (y === 5 && (x === 3 || x === 4)) t = 1.5; // the ear hole
		if (y >= 6 && x > 4) t += 0.5; // behind the jaw
	} else if (y === 4 && x > 1 && x < 6 || y === 5 && (x === 1 || x === 6)) t += 0.4;
	if (y === 7) t += 0.2;
	set(bone, u, v, t > 1 ? mix(D, [30, 20, 14], Math.min(1, t - 1)) : mix(B, S, Math.min(1, t)));
}
for (const [n, px] of [['ghost_rider', skin], ['ghost_rider_blue', blue], ['ghost_rider_glow', glow], ['ghost_rider_glow_blue', glowBlue], ['ghost_rider_bone', bone]])
	p.write(path.join(OUT, n + '.png'), 64, 64, px);
console.log('fire texels', fire);
