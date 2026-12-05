// v0.18.2 Dino Charge: writes the Ranger suit skins (the user's PlanetMinecraft skins, copied from a folder given as
// argv[2]), the Vivix / Vivix Brute skins, the five Energem item textures and the Energem Altar's textures and models.
// node scratchpad/dino_assets.js <folder with red.png black.png blue.png green.png pink.png>
'use strict';
const fs = require('fs');
const path = require('path');
const { encodePng, decodePng } = require('./lib_png.js');

const ROOT = path.join(__dirname, '..', 'src', 'main', 'resources', 'assets', 'projecthero');
const ENT = path.join(ROOT, 'textures', 'entity', 'dinocharge');
const ITEM = path.join(ROOT, 'textures', 'item');
const BLOCK = path.join(ROOT, 'textures', 'block');
for (const d of [ENT, ITEM, BLOCK, path.join(ROOT, 'models', 'item'), path.join(ROOT, 'models', 'block'), path.join(ROOT, 'blockstates')]) {
	fs.mkdirSync(d, { recursive: true });
}

// ---- 1. the suits
const src = process.argv[2];
if (src) {
	for (const c of ['red', 'black', 'blue', 'green', 'pink']) {
		const png = decodePng(fs.readFileSync(path.join(src, c + '.png')));
		if (png.w !== 64 || png.h !== 64) throw new Error(c + ' is not 64x64');
		fs.copyFileSync(path.join(src, c + '.png'), path.join(ENT, c + '_ranger.png'));
	}
}

// ---- helpers
function canvas(w, h) {
	const px = Buffer.alloc(w * h * 4);
	return {
		w, h, px,
		set(x, y, rgb, a = 255) {
			if (x < 0 || y < 0 || x >= w || y >= h) return;
			const i = (y * w + x) * 4;
			px[i] = (rgb >> 16) & 255; px[i + 1] = (rgb >> 8) & 255; px[i + 2] = rgb & 255; px[i + 3] = a;
		},
		rect(x, y, rw, rh, f) { for (let j = 0; j < rh; j++) for (let i = 0; i < rw; i++) this.set(x + i, y + j, typeof f === 'function' ? f(i, j) : f); },
		save(file) { fs.writeFileSync(file, encodePng(w, h, px)); },
	};
}
function hash(x, y, s = 0) { let h = (x * 374761393 + y * 668265263 + s * 982451653) | 0; h = Math.imul(h ^ (h >>> 13), 1274126177); h ^= h >>> 16; return ((h >>> 0) & 0xffff) / 65535; }
function shade(rgb, k) {
	const f = v => Math.max(0, Math.min(255, Math.round(v * k)));
	return (f((rgb >> 16) & 255) << 16) | (f((rgb >> 8) & 255) << 8) | f(rgb & 255);
}
function grain(rgb, x, y, s, amt = 0.12) { return shade(rgb, 1 - amt / 2 + amt * hash(x, y, s)); }

// ---- 2. the Vivix skins (64x64 player layout; base layer only, plus a few overlay plates)
function vivix(brute) {
	const c = canvas(64, 64);
	const GREY = brute ? 0x5a5a62 : 0x8d9097, GREY_D = brute ? 0x3e3e45 : 0x63666d, BLACK = 0x17171b, BLACK_L = 0x2a2a31;
	const EYE = brute ? 0xff3a2a : 0xffa321, ACC = brute ? 0x8a1b1b : 0x4b4e55;
	const S = brute ? 7 : 3;
	// head (0..32 x 0..16): a ridged grey dome
	c.rect(0, 0, 32, 16, (i, j) => {
		const ridge = (i + (j >> 1)) % 4 === 0;
		return grain(ridge ? GREY_D : GREY, i, j, S, 0.18);
	});
	// the face (8..16 x 8..16): a black mask over the lower half, two glowing eyes, teeth
	c.rect(8, 8, 8, 8, (i, j) => grain(j < 3 ? GREY : BLACK, i, j, S + 1, 0.15));
	c.set(9, 11, EYE); c.set(10, 11, shade(EYE, 0.8)); c.set(13, 11, shade(EYE, 0.8)); c.set(14, 11, EYE);
	for (let i = 9; i <= 14; i += 1) c.set(i, 14, i % 2 ? GREY : GREY_D);
	c.rect(8, 8, 8, 1, GREY_D);
	// body (16..40 x 16..32): black torso with grey rib plates and a belt
	c.rect(16, 16, 24, 16, (i, j) => grain(BLACK_L, i, j, S + 2, 0.2));
	for (let j = 21; j <= 27; j += 2) c.rect(20, j, 8, 1, (i) => grain(i === 0 || i === 7 ? GREY_D : GREY, i, j, S + 3));
	c.rect(20, 29, 8, 2, (i) => (i === 3 || i === 4) ? ACC : GREY_D);
	c.rect(32, 21, 8, 8, (i, j) => grain(j % 3 === 0 ? GREY_D : BLACK, i, j, S + 4));
	c.rect(16, 29, 4, 2, GREY_D); c.rect(28, 29, 4, 2, GREY_D); c.rect(32, 29, 8, 2, GREY_D);
	// arms (right 40..56 x 16..32; left 32..48 x 48..64): grey with black bands and dark hands
	const arm = (x0, y0) => {
		c.rect(x0, y0, 16, 16, (i, j) => {
			if (j >= 13) return BLACK;
			if (j === 6 || j === 7 || j === 11) return BLACK_L;
			return grain(GREY, i, j, S + 5, 0.2);
		});
		if (brute) c.rect(x0 + 4, y0 + 4, 4, 2, ACC);
	};
	arm(40, 16); arm(32, 48);
	// legs (right 0..16 x 16..32; left 16..32 x 48..64): black with grey knee plates
	const leg = (x0, y0) => {
		c.rect(x0, y0, 16, 16, (i, j) => grain(BLACK_L, i, j, S + 6, 0.2));
		c.rect(x0 + 4, y0 + 8, 4, 3, (i, j) => grain(GREY, i, j, S + 7));
		c.rect(x0, y0 + 14, 16, 2, BLACK);
	};
	leg(0, 16); leg(16, 48);
	// overlay: shoulder plates (jacket layer at 16..40 x 32..48 left blank; the right sleeve 40..56 x 32..48)
	if (brute) {
		c.rect(44, 32, 4, 4, GREY_D); // sleeve top
		c.rect(40, 36, 16, 3, (i) => grain(i % 4 === 0 ? ACC : GREY_D, i, 0, 9));
		c.rect(52, 48, 4, 4, GREY_D);
		c.rect(48, 52, 16, 3, (i) => grain(i % 4 === 0 ? ACC : GREY_D, i, 1, 9));
		// a spiked crest on the hat layer
		for (let i = 0; i < 8; i += 2) c.set(40 + i, 0 + 7, ACC);
		c.rect(40, 8, 8, 1, ACC);
	}
	return c;
}
vivix(false).save(path.join(ENT, 'vivix.png'));
vivix(true).save(path.join(ENT, 'vivix_brute.png'));

// ---- 3. the Energems (16x16 faceted gems)
const GEMS = { red: 0xd8202a, black: 0x3a3a40, blue: 0x2a62d8, green: 0x2fae3a, pink: 0xe860a8 };
for (const [name, col] of Object.entries(GEMS)) {
	const c = canvas(16, 16);
	const dark = name === 'black';
	for (let y = 0; y < 16; y++) {
		for (let x = 0; x < 16; x++) {
			const dx = x - 7.5, dy = y - 7.5;
			const d = Math.abs(dx) * 1.0 + Math.abs(dy) * 0.85;
			if (d > 6.6) continue;
			let k = 1.0;
			if (dx < 0 && dy < 0) k = 1.25; else if (dx >= 0 && dy < 0) k = 1.05; else if (dx < 0 && dy >= 0) k = 0.9; else k = 0.72;
			if (Math.abs(dx) < 1 || Math.abs(dy) < 1) k *= 1.08;
			let rgb = shade(col, k);
			if (dark) rgb = shade(0x50505a, k + 0.15);
			if (d > 5.6) rgb = shade(dark ? 0x1a1a1e : col, 0.55);
			c.set(x, y, rgb);
		}
	}
	// the glint and a silver Dino Charge mount
	c.set(5, 4, 0xffffff); c.set(6, 4, 0xf0f0ff); c.set(5, 5, 0xf0f0ff); c.set(4, 6, dark ? 0xc8ced6 : 0xffffff);
	c.set(10, 10, shade(col, 1.4));
	for (let x = 6; x <= 9; x++) c.set(x, 14, 0xc8ced6);
	c.set(7, 15, 0x8a9099); c.set(8, 15, 0x8a9099);
	c.save(path.join(ITEM, name + '_energem.png'));
	fs.writeFileSync(path.join(ROOT, 'models', 'item', name + '_energem.json'),
		JSON.stringify({ parent: 'minecraft:item/generated', textures: { layer0: 'projecthero:item/' + name + '_energem' } }, null, '\t') + '\n');
}

// ---- 4. the Energem Altar
const SAND = 0xd8c48c, SAND_D = 0xb59e66, SAND_L = 0xe8d8a8, GOLD = 0xe2b23a, BONE = 0xe6e0cc;
{
	const side = canvas(16, 16);
	side.rect(0, 0, 16, 16, (i, j) => grain(SAND, i, j, 21, 0.14));
	side.rect(0, 0, 16, 1, SAND_D); side.rect(0, 15, 16, 1, SAND_D);
	side.rect(0, 3, 16, 1, GOLD); side.rect(0, 12, 16, 1, GOLD);
	// a little T-Rex skull carved in the middle band
	const skull = ['..XXXX..', '.XXXXXX.', 'XX.XX.XX', 'XXXXXXXX', '.X.X.X.X', '.XXXXXX.'];
	skull.forEach((row, j) => [...row].forEach((ch, i) => { if (ch === 'X') side.set(4 + i, 5 + j, BONE); else if (ch === '.') side.set(4 + i, 5 + j, grain(SAND_D, i, j, 22)); }));
	side.save(path.join(BLOCK, 'energem_altar_side.png'));
	const top = canvas(16, 16);
	top.rect(0, 0, 16, 16, (i, j) => grain(SAND_L, i, j, 23, 0.12));
	top.rect(0, 0, 16, 1, SAND_D); top.rect(0, 15, 16, 1, SAND_D); top.rect(0, 0, 1, 16, SAND_D); top.rect(15, 0, 1, 16, SAND_D);
	const ring = [[0x0, 'red'], [0, 'black'], [0, 'blue'], [0, 'green'], [0, 'pink']];
	const spots = [[7, 3], [12, 6], [10, 12], [5, 12], [3, 6]];
	spots.forEach(([x, y], i) => { const col = GEMS[ring[i][1]]; top.set(x, y, col); top.set(x + 1, y, shade(col, 0.8)); top.set(x, y + 1, shade(col, 0.8)); top.set(x + 1, y + 1, shade(col, 0.6)); });
	top.rect(6, 6, 4, 4, GOLD); top.rect(7, 7, 2, 2, 0xfff0b0);
	top.save(path.join(BLOCK, 'energem_altar_top.png'));
	const bottom = canvas(16, 16);
	bottom.rect(0, 0, 16, 16, (i, j) => grain(SAND_D, i, j, 24, 0.12));
	bottom.save(path.join(BLOCK, 'energem_altar_bottom.png'));
}
const T = 'projecthero:block/energem_altar_';
const face = (tex, uv) => ({ texture: tex, uv });
const all = (from, to, sideUv) => ({
	from, to,
	faces: {
		down: face('#bottom', [from[0], from[2], to[0], to[2]]),
		up: face('#top', [from[0], from[2], to[0], to[2]]),
		north: face('#side', sideUv), south: face('#side', sideUv), west: face('#side', sideUv), east: face('#side', sideUv),
	},
});
fs.writeFileSync(path.join(ROOT, 'models', 'block', 'energem_altar.json'), JSON.stringify({
	parent: 'minecraft:block/block',
	textures: { particle: T + 'side', side: T + 'side', top: T + 'top', bottom: T + 'bottom' },
	elements: [
		all([1, 0, 1], [15, 4, 15], [1, 12, 15, 16]),
		all([3, 4, 3], [13, 11, 13], [3, 5, 13, 12]),
		all([2, 11, 2], [14, 14, 14], [2, 0, 14, 3]),
	],
}, null, '\t') + '\n');
fs.writeFileSync(path.join(ROOT, 'blockstates', 'energem_altar.json'),
	JSON.stringify({ variants: { '': { model: 'projecthero:block/energem_altar' } } }, null, '\t') + '\n');
fs.writeFileSync(path.join(ROOT, 'models', 'item', 'energem_altar.json'),
	JSON.stringify({ parent: 'projecthero:block/energem_altar' }, null, '\t') + '\n');

// ---- 5. worldgen
const DATA = path.join(__dirname, '..', 'src', 'main', 'resources', 'data', 'projecthero');
for (const d of ['worldgen/structure', 'worldgen/structure_set', 'tags/worldgen/biome']) fs.mkdirSync(path.join(DATA, d), { recursive: true });
fs.writeFileSync(path.join(DATA, 'worldgen/structure/dino_temple.json'), JSON.stringify({
	type: 'projecthero:dino_temple', biomes: '#projecthero:dino_temple_biomes', spawn_overrides: {}, step: 'surface_structures', terrain_adaptation: 'beard_thin',
}, null, '  ') + '\n');
fs.writeFileSync(path.join(DATA, 'worldgen/structure_set/dino_temple.json'), JSON.stringify({
	structures: [{ structure: 'projecthero:dino_temple', weight: 1 }],
	placement: { type: 'minecraft:random_spread', salt: 18082026, spacing: 40, separation: 12 },
}, null, '  ') + '\n');
fs.writeFileSync(path.join(DATA, 'tags/worldgen/biome/dino_temple_biomes.json'), JSON.stringify({
	values: ['minecraft:desert', 'minecraft:badlands', 'minecraft:eroded_badlands', 'minecraft:wooded_badlands'],
}, null, '  ') + '\n');
console.log('dino assets written');
