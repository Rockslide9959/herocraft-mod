// v0.18.7 Planet Viltrum: item + block textures, item/block models, blockstate, recipe, the dimension/biome/structure data.
// Run from the repo root: node scratchpad/viltrum_v0187_assets.js
// Lang lives in scratchpad/viltrum_v0187_lang.json and is merged into en_us.json key by key (never overwrites the file).
const fs = require('fs'), path = require('path'), zlib = require('zlib');
const ROOT = path.resolve(__dirname, '..');
const A = p => path.join(ROOT, 'src/main/resources/assets/projecthero', p);
const D = p => path.join(ROOT, 'src/main/resources/data/projecthero', p);
function write(p, s) { fs.mkdirSync(path.dirname(p), { recursive: true }); fs.writeFileSync(p, s); }
function json(p, o) { write(p, JSON.stringify(o, null, 2) + '\n'); }

// ---------------------------------------------------------------- png
const CRC = (() => { const t = []; for (let n = 0; n < 256; n++) { let c = n; for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1; t[n] = c >>> 0; } return t; })();
function crc(b) { let c = 0xffffffff; for (const x of b) c = CRC[(c ^ x) & 255] ^ (c >>> 8); return (c ^ 0xffffffff) >>> 0; }
function chunk(type, data) { const len = Buffer.alloc(4); len.writeUInt32BE(data.length); const td = Buffer.concat([Buffer.from(type), data]); const c = Buffer.alloc(4); c.writeUInt32BE(crc(td)); return Buffer.concat([len, td, c]); }
function png(w, h, px) { // px[y][x] = [r,g,b,a]
	const raw = Buffer.alloc((w * 4 + 1) * h);
	for (let y = 0; y < h; y++) { raw[y * (w * 4 + 1)] = 0; for (let x = 0; x < w; x++) { const p = px[y][x] || [0, 0, 0, 0]; raw.set(p, y * (w * 4 + 1) + 1 + x * 4); } }
	const ihdr = Buffer.alloc(13); ihdr.writeUInt32BE(w, 0); ihdr.writeUInt32BE(h, 4); ihdr[8] = 8; ihdr[9] = 6;
	return Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', ihdr), chunk('IDAT', zlib.deflateSync(raw)), chunk('IEND', Buffer.alloc(0))]);
}
function canvas(n = 16) { return Array.from({ length: n }, () => Array.from({ length: n }, () => null)); }
const hex = (s, a = 255) => [parseInt(s.slice(1, 3), 16), parseInt(s.slice(3, 5), 16), parseInt(s.slice(5, 7), 16), a];
function put(c, x, y, col) { if (y >= 0 && y < c.length && x >= 0 && x < c.length) c[y][x] = col; }
function rnd(seed) { let s = seed >>> 0; return () => ((s = (s * 1664525 + 1013904223) >>> 0) / 4294967296); }

// ---------------------------------------------------------------- items
function plating() { // a curved dark armour plate, red trim, gold rivets
	const c = canvas(), dark = hex('#1d1a1f'), mid = hex('#2f2a33'), hi = hex('#4a4350'), red = hex('#b3241f'), redd = hex('#6e1412'), gold = hex('#e2b13c'), out = hex('#0c0a0d');
	for (let y = 2; y <= 13; y++) for (let x = 2; x <= 13; x++) {
		const curve = Math.abs(x - 7.5) * 0.35; if (y < 2 + curve * 0.8 || y > 13 - curve * 0.5) continue;
		put(c, x, y, x < 5 ? hi : x < 10 ? mid : dark);
	}
	for (let x = 2; x <= 13; x++) { const curve = Math.abs(x - 7.5) * 0.35; const yt = Math.ceil(2 + curve * 0.8); put(c, x, yt, red); put(c, x, yt + 1, redd); }
	for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) if (!c[y][x]) { for (const [dx, dy] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) { const yy = y + dy, xx = x + dx; if (yy >= 0 && yy < 16 && xx >= 0 && xx < 16 && c[yy][xx] && c[yy][xx] !== out) { c[y][x] = out; break; } } }
	put(c, 4, 7, gold); put(c, 11, 7, gold); put(c, 4, 11, gold); put(c, 11, 11, gold);
	put(c, 7, 9, red); put(c, 8, 9, red); put(c, 7, 10, redd); put(c, 8, 10, redd); // the Viltrumite mark
	return c;
}
function fragment() { // a jagged black crystal with red star points
	const c = canvas(), glass = hex('#26121a'), glassL = hex('#46202c'), edge = hex('#7a2a35'), star = hex('#ff5a43'), starW = hex('#ffd6c6'), out = hex('#0b0507');
	const poly = [[7, 1], [11, 4], [13, 9], [10, 14], [5, 13], [2, 8], [4, 4]];
	const inside = (x, y) => { let k = false; for (let i = 0, j = poly.length - 1; i < poly.length; j = i++) { const [xi, yi] = poly[i], [xj, yj] = poly[j]; if ((yi > y) !== (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) k = !k; } return k; };
	for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) if (inside(x + 0.5, y + 0.5)) put(c, x, y, x + y < 13 ? glassL : glass);
	for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) if (c[y][x] === glass || c[y][x] === glassL) { for (const [dx, dy] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) if (!c[y + dy] || !c[y + dy][x + dx]) { c[y][x] = edge; break; } }
	for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) if (!c[y][x]) for (const [dx, dy] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) { const r = c[y + dy]; if (r && r[x + dx] && r[x + dx] !== out) { c[y][x] = out; break; } }
	put(c, 6, 5, starW); put(c, 9, 8, star); put(c, 7, 10, star); put(c, 5, 8, star); put(c, 8, 11, starW); put(c, 10, 6, star);
	put(c, 7, 6, hex('#a8343a')); put(c, 8, 7, hex('#a8343a')); put(c, 6, 9, hex('#a8343a')); // a faint line between stars
	return c;
}
function chart() { // a round holo-chart: gold rim, navy face, a red planet, star lines
	const c = canvas(), rim = hex('#e2b13c'), rimD = hex('#8a6420'), face = hex('#0f1630'), faceL = hex('#1b2a52'), red = hex('#d0362c'), redD = hex('#7a1b16'), line = hex('#5fd3ff'), dot = hex('#d8f6ff'), out = hex('#06070d');
	for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
		const d = Math.hypot(x - 7.5, y - 7.5);
		if (d <= 7.2) put(c, x, y, d > 6.1 ? (x + y < 15 ? rim : rimD) : (x < y ? face : faceL));
		else if (d <= 7.9) put(c, x, y, out);
	}
	const lines = [[3, 6], [6, 4], [9, 5], [12, 8]]; for (let i = 0; i < lines.length - 1; i++) { const [x0, y0] = lines[i], [x1, y1] = lines[i + 1]; for (let t = 0; t <= 1; t += 0.2) put(c, Math.round(x0 + (x1 - x0) * t), Math.round(y0 + (y1 - y0) * t), line); }
	for (const [x, y] of lines) put(c, x, y, dot);
	for (let y = 8; y <= 12; y++) for (let x = 6; x <= 10; x++) if (Math.hypot(x - 8, y - 10) <= 2.3) put(c, x, y, x + y < 18 ? red : redD); // Viltrum
	put(c, 7, 9, hex('#ff8a6a'));
	return c;
}
// ---------------------------------------------------------------- the dais block
function daisTop() {
	const c = canvas(), r = rnd(7), base = hex('#25222a'), b2 = hex('#2e2a34'), gold = hex('#d9a531'), goldD = hex('#8a6420'), red = hex('#c42a22'), redG = hex('#ff6a3d');
	for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) put(c, x, y, r() < 0.3 ? b2 : base);
	for (let i = 0; i < 16; i++) { put(c, i, 0, goldD); put(c, i, 15, goldD); put(c, 0, i, goldD); put(c, 15, i, goldD); }
	for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) { const d = Math.hypot(x - 7.5, y - 7.5); if (d > 5.2 && d < 6.3) put(c, x, y, gold); }
	// the Viltrum mark: a red V inside the gold ring
	for (let y = 4; y <= 11; y++) { const k = (y - 4) * 0.45; put(c, Math.round(4.5 + k), y, red); put(c, Math.round(10.5 - k), y, red); }
	put(c, 7, 11, redG); put(c, 8, 11, redG); put(c, 7, 10, red); put(c, 8, 10, red);
	return c;
}
function daisSide() {
	const c = canvas(), r = rnd(9), brick = hex('#2a262e'), brick2 = hex('#332e38'), mortar = hex('#16131a'), gold = hex('#d9a531'), red = hex('#9e211b');
	for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
		const row = Math.floor(y / 4), off = row % 2 ? 4 : 0;
		put(c, x, y, y % 4 === 3 || (x + off) % 8 === 7 ? mortar : r() < 0.25 ? brick2 : brick);
	}
	for (let x = 0; x < 16; x++) { put(c, x, 0, gold); put(c, x, 1, red); }
	return c;
}

function writePng(rel, c) { write(A(rel), png(c[0].length, c.length, c)); }
writePng('textures/item/viltrumite_plating.png', plating());
writePng('textures/item/coordinate_fragment.png', fragment());
writePng('textures/item/viltrum_star_chart.png', chart());
writePng('textures/block/challenge_dais_top.png', daisTop());
writePng('textures/block/challenge_dais_side.png', daisSide());

for (const id of ['viltrumite_plating', 'coordinate_fragment', 'viltrum_star_chart']) json(A(`models/item/${id}.json`), { parent: 'minecraft:item/generated', textures: { layer0: `projecthero:item/${id}` } });
json(A('models/block/challenge_dais.json'), { parent: 'minecraft:block/cube_bottom_top', textures: { top: 'projecthero:block/challenge_dais_top', bottom: 'projecthero:block/challenge_dais_side', side: 'projecthero:block/challenge_dais_side' } });
json(A('blockstates/challenge_dais.json'), { variants: { '': { model: 'projecthero:block/challenge_dais' } } });

// ---------------------------------------------------------------- recipe
json(D('recipe/viltrum_star_chart.json'), {
	type: 'minecraft:crafting_shaped', category: 'misc',
	pattern: ['FPF', 'PCP', 'FPF'],
	key: { F: { item: 'projecthero:coordinate_fragment' }, P: { item: 'projecthero:viltrumite_plating' }, C: { item: 'minecraft:recovery_compass' } },
	result: { id: 'projecthero:viltrum_star_chart', count: 1 }
});

// ---------------------------------------------------------------- the dimension
if (!process.argv.includes('--items-only')) {
json(D('dimension_type/viltrum.json'), {
	ultrawarm: false, natural: false, piglin_safe: false, respawn_anchor_works: true, bed_works: true, has_raids: false, has_ceiling: false,
	coordinate_scale: 1, infiniburn: '#minecraft:infiniburn_overworld', monster_spawn_light_level: 0, monster_spawn_block_light_limit: 0,
	has_skylight: true, ambient_light: 0.06, min_y: -64, height: 384, logical_height: 384, effects: 'projecthero:viltrum'
});
json(D('dimension/viltrum.json'), { type: 'projecthero:viltrum', generator: { type: 'projecthero:viltrum', biome_source: { type: 'minecraft:fixed', biome: 'projecthero:viltrum' } } });
const none = { ambient: [], axolotls: [], creature: [], misc: [], monster: [], underground_water_creature: [], water_ambient: [], water_creature: [] };
json(D('worldgen/biome/viltrum.json'), {
	carvers: {}, downfall: 0, has_precipitation: false, temperature: 1.6, spawn_costs: {}, spawners: none,
	features: Array.from({ length: 11 }, () => []),
	effects: { fog_color: 0xC8673A, sky_color: 0xE07A3E, water_color: 0x7A2A2A, water_fog_color: 0x3A0E0E, grass_color: 0x8A3A2A, foliage_color: 0x7A2A20,
		particle: { options: { type: 'minecraft:ash' }, probability: 0.004 } }
});
// the arena: a structure only so /locate (and the Locator) find it; the generator builds it and answers where it is
json(D('worldgen/structure/imperial_arena.json'), { type: 'projecthero:imperial_arena', biomes: '#projecthero:space/imperial_arena', step: 'surface_structures', spawn_overrides: {} });
json(D('worldgen/structure_set/imperial_arena.json'), { structures: [{ structure: 'projecthero:imperial_arena', weight: 1 }], placement: { type: 'projecthero:imperial_arena', salt: 0 } });
json(D('tags/worldgen/biome/space/imperial_arena.json'), { values: ['projecthero:viltrum'] });

}
console.log('viltrum assets written');

// node scratchpad/viltrum_v0187_assets.js --items-only --preview <out.png>: the five textures x12 side by side
const pv = process.argv.indexOf('--preview');
if (pv > 0) {
	const list = [plating(), fragment(), chart(), daisTop(), daisSide()], S = 12, W = list.length * (16 * S + 8);
	const big = Array.from({ length: 16 * S }, () => Array.from({ length: W }, () => [40, 40, 48, 255]));
	list.forEach((c, i) => { for (let y = 0; y < 16 * S; y++) for (let x = 0; x < 16 * S; x++) { const p = c[Math.floor(y / S)][Math.floor(x / S)]; if (p) big[y][i * (16 * S + 8) + x] = p; } });
	fs.writeFileSync(process.argv[pv + 1], png(W, 16 * S, big));
}
