// v0.18.7 the Fate unlock order: Caliburn (the golden Sword of Selection), its fragments, and the Lady of the Lake's arm.
// Writes textures/item/caliburn.png (32x32, flat handheld), textures/item/caliburn_fragments.png (16x16),
// textures/entity/arthur/lady_hand.png (64x32, LadyHandRenderer's arm, fist and samite sleeve) and the two item models.
// Usage (repo root): node scratchpad/arthur/gen_caliburn.js
const fs = require('fs');
const path = require('path');
const png = require('../pnglib.js');
const A = path.join(__dirname, '../../src/main/resources/assets/projecthero/');
const hash = (x, y) => { let h = (x * 374761393 + y * 668265263) | 0; h = (h ^ (h >>> 13)) * 1274126177; return ((h ^ (h >>> 16)) >>> 0) / 4294967296; };
function img(W, H) {
	const px = Buffer.alloc(W * H * 4);
	return {
		W, H, px,
		put(x, y, c, a = 255) { if (x < 0 || y < 0 || x >= W || y >= H) return; const i = (y * W + x) * 4; px[i] = c[0]; px[i + 1] = c[1]; px[i + 2] = c[2]; px[i + 3] = a; },
		get(x, y) { const i = (y * W + x) * 4; return px[i + 3]; },
		save(f) { fs.mkdirSync(path.dirname(f), { recursive: true }); png.write(f, W, H, px); console.log('wrote', path.relative(A, f)); },
	};
}
const grain = (c, x, y, k) => c.map(v => Math.max(0, Math.min(255, Math.round(v + (hash(x, y) - 0.5) * k))));

// ------------------------------------------------------------------ Caliburn: a golden blade along the diagonal (grip bottom-left)
const GOLD = [236, 186, 58], GOLD_HI = [255, 232, 140], GOLD_DK = [150, 98, 24], BLADE = [255, 240, 178], BLADE_HI = [255, 252, 228],
	EDGE = [204, 150, 40], GRIP = [128, 32, 36], GRIP_HI = [176, 58, 56], GEM = [56, 120, 232], GEM_HI = [170, 210, 255], OUT = [58, 36, 12];
{
	const im = img(32, 32);
	// diagonal coordinate t along the blade (0 at the pommel corner (2,29) .. 1 at the tip (29,2)), s across it
	for (let y = 0; y < 32; y++) for (let x = 0; x < 32; x++) {
		const u = (x - 2 + (29 - y)) / 2; // along, 0..27
		const v = (x - 2 - (29 - y)) / 2; // across
		const av = Math.abs(v);
		let c = null;
		if (u >= 10 && u <= 27) { // blade, narrowing to the tip
			const half = u > 23 ? 1.6 * (27 - u) / 4 + 0.2 : 1.8;
			if (av <= half) c = av < 0.6 ? BLADE_HI : (v > 0 ? BLADE : EDGE);
			if (av <= half && u > 11 && u < 22 && av < 0.4 && Math.round(u) % 3 === 0) c = GOLD; // the engraved fuller
		} else if (u >= 8 && u < 10) { // crossguard, wide
			if (av <= 3.6) c = av < 1.2 ? GEM : (u < 9 ? GOLD_DK : GOLD);
			if (av < 0.6 && u >= 8.5) c = GEM_HI;
			if (av > 2.8 && av <= 3.6) c = GOLD_HI;
		} else if (u >= 2.5 && u < 8) { // grip
			if (av <= 1.1) c = Math.round(u * 2) % 2 ? GRIP : GRIP_HI;
		} else if (u >= 0 && u < 2.5) { // pommel
			if (av <= 1.6) c = av < 0.7 ? GOLD_HI : GOLD;
		}
		if (c) im.put(x, y, grain(c, x, y, 14));
	}
	// a dark outline round the shape
	const sh = Buffer.from(im.px);
	for (let y = 0; y < 32; y++) for (let x = 0; x < 32; x++) {
		const i = (y * 32 + x) * 4;
		if (sh[i + 3]) continue;
		let n = false;
		for (const [dx, dy] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) { const xx = x + dx, yy = y + dy; if (xx >= 0 && yy >= 0 && xx < 32 && yy < 32 && sh[(yy * 32 + xx) * 4 + 3]) n = true; }
		if (n) im.put(x, y, OUT);
	}
	im.save(A + 'textures/item/caliburn.png');
}
// ------------------------------------------------------------------ the fragments: four gold shards and the hilt
{
	const im = img(16, 16);
	const shard = (pts, c) => { // filled triangle
		const [a, b, d] = pts;
		for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
			const s = (p, q, r) => (p[0] - r[0]) * (q[1] - r[1]) - (q[0] - r[0]) * (p[1] - r[1]);
			const P = [x + 0.5, y + 0.5], d1 = s(P, a, b), d2 = s(P, b, d), d3 = s(P, d, a);
			if (!((d1 < 0 || d2 < 0 || d3 < 0) && (d1 > 0 || d2 > 0 || d3 > 0))) im.put(x, y, grain(c, x, y, 18));
		}
	};
	shard([[9, 1], [14, 3], [10, 7]], BLADE);
	shard([[11, 7], [15, 9], [12, 12]], BLADE_HI);
	shard([[6, 4], [9, 7], [5, 9]], EDGE);
	// the hilt and a stub of blade, along the diagonal from (1,14)
	for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
		const u = (x - 1 + (14 - y)) / 2, v = (x - 1 - (14 - y)) / 2, av = Math.abs(v);
		let c = null;
		if (u >= 0 && u < 1.5 && av <= 1) c = GOLD_HI;
		else if (u >= 1.5 && u < 4 && av <= 0.6) c = Math.round(u * 2) % 2 ? GRIP : GRIP_HI;
		else if (u >= 4 && u < 5 && av <= 2.2) c = av < 0.6 ? GEM : GOLD;
		else if (u >= 5 && u < 6.5 && av <= 0.9) c = v > 0 ? BLADE : EDGE;
		if (c) im.put(x, y, grain(c, x, y, 12));
	}
	im.save(A + 'textures/item/caliburn_fragments.png');
}
// ------------------------------------------------------------------ the Lady of the Lake's arm: 64x32
// forearm 3x12x3 at uv (0,0): [3+3+3+3] wide x [3+12] high; fist 4x4x4 at uv (16,0); sleeve 4x7x4 at uv (0,16), white samite
{
	const im = img(64, 32);
	const SKIN = [240, 220, 206], SKIN_DK = [214, 186, 170], SAMITE = [236, 242, 250], SAMITE_DK = [196, 212, 232], SAMITE_HI = [255, 255, 255];
	const box = (u, v, w, h, d, f) => { // cube net like vanilla's: top / bottom strip then the 4 sides
		for (let x = u + d; x < u + d + w * 2; x++) for (let y = v; y < v + d; y++) im.put(x, y, f(x, y, 'cap'));
		for (let x = u; x < u + 2 * (d + w); x++) for (let y = v + d; y < v + d + h; y++) im.put(x, y, f(x, y, (y - v - d) / h));
	};
	box(0, 0, 3, 12, 3, (x, y, t) => grain(t === 'cap' ? SKIN_DK : (t > 0.85 ? SKIN_DK : SKIN), x, y, 10));
	box(16, 0, 4, 4, 4, (x, y, t) => grain((x - 16) % 4 === 0 ? SKIN_DK : SKIN, x, y, 12)); // knuckle lines
	box(0, 16, 4, 7, 4, (x, y, t) => {
		if (t === 'cap') return SAMITE_DK;
		const fold = Math.sin(x * 1.7) > 0.6;
		return grain(t > 0.8 ? SAMITE_HI : fold ? SAMITE_DK : SAMITE, x, y, 8);
	});
	im.save(A + 'textures/entity/arthur/lady_hand.png');
}
// ------------------------------------------------------------------ item models
// v0.18.8: Caliburn's hand transforms are vanilla handheld's raised up the blade (the fist was on the cross guard)
const CALIBURN_DISPLAY = {"thirdperson_righthand":{"rotation":[0,-90,55],"translation":[0,6,0.5],"scale":[0.85,0.85,0.85]},"thirdperson_lefthand":{"rotation":[0,90,-55],"translation":[0,6,0.5],"scale":[0.85,0.85,0.85]},"firstperson_righthand":{"rotation":[0,-90,25],"translation":[1.13,4.6,1.13],"scale":[0.68,0.68,0.68]},"firstperson_lefthand":{"rotation":[0,90,-25],"translation":[1.13,4.6,1.13],"scale":[0.68,0.68,0.68]}};
const model = (name, parent, tex, display) => {
	const f = A + 'models/item/' + name + '.json';
	fs.writeFileSync(f, JSON.stringify(Object.assign({ parent, textures: { layer0: 'projecthero:item/' + tex } }, display ? { display } : {}), null, 2) + '\n');
	console.log('wrote', path.relative(A, f));
};
model('caliburn', 'minecraft:item/handheld', 'caliburn', CALIBURN_DISPLAY);
model('caliburn_fragments', 'minecraft:item/generated', 'caliburn_fragments');
