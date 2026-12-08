// v0.18.2 Divine Ki Core: a crimson-gold sun held in a ring of gold, 16 x 16. Run from the repo root.
const fs = require('fs');
const P = require('../andy/png.js');
const o = P.blank(16, 16);
const hex = h => [(h >> 16) & 255, (h >> 8) & 255, h & 255, 255];
const ring = { hi: 0xFFF3A8, mid: 0xF7C83C, lo: 0xB9791A, out: 0x5A3208 };
for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
	const dx = x - 7.5, dy = y - 7.5, d = Math.hypot(dx, dy), l = (-dx - dy) / (d || 1) / 1.414;
	let c = null;
	if (d < 4.2) { // the core: white heart, gold, crimson rim, lit from the upper left
		const e = Math.hypot(dx + 0.9, dy + 0.9);
		c = e < 1.3 ? 0xFFFFFF : e < 2.3 ? 0xFFE9A0 : e < 3.2 ? 0xFF9A4A : e < 4.2 ? 0xE8403A : 0xA01E34;
	} else if (d < 5.2) c = 0x4A0F1E;
	else if (d < 6.9) c = l > 0.45 ? ring.hi : l > -0.35 ? ring.mid : ring.lo;
	else if (d < 7.7) c = ring.out;
	if (c !== null) P.set(o, x, y, hex(c));
}
// four claws of gold across the gap, and the points of the sun
for (const [x, y] of [[7, 3], [8, 3], [7, 12], [8, 12], [3, 7], [3, 8], [12, 7], [12, 8]]) P.set(o, x, y, hex(ring.mid));
for (const [x, y, c] of [[7, 0, ring.hi], [8, 0, ring.mid], [0, 7, ring.hi], [0, 8, ring.mid], [15, 7, ring.mid], [15, 8, ring.lo], [7, 15, ring.mid], [8, 15, ring.lo]]) P.set(o, x, y, hex(c));
const R = 'src/main/resources/';
P.write(R + 'assets/projecthero/textures/item/divine_ki_core.png', o);
fs.writeFileSync(R + 'assets/projecthero/models/item/divine_ki_core.json', '{"parent":"minecraft:item/generated","textures":{"layer0":"projecthero:item/divine_ki_core"}}');
fs.writeFileSync(R + 'data/projecthero/recipe/divine_ki_core.json', JSON.stringify({ type: 'minecraft:crafting_shaped', category: 'misc', pattern: ['GGG', 'GNG', 'GGG'],
	key: { G: { item: 'minecraft:gold_block' }, N: { item: 'minecraft:nether_star' } }, result: { id: 'projecthero:divine_ki_core', count: 1 } }, null, 2) + '\n');
fs.writeFileSync(R + 'data/projecthero/advancement/recipes/divine_ki_core.json', JSON.stringify({ parent: 'minecraft:recipes/root', criteria: {
	has_the_recipe: { trigger: 'minecraft:recipe_unlocked', conditions: { recipe: 'projecthero:divine_ki_core' } },
	has_nether_star: { trigger: 'minecraft:inventory_changed', conditions: { items: [{ items: ['minecraft:nether_star'] }] } } },
	requirements: [['has_the_recipe', 'has_nether_star']], rewards: { recipes: ['projecthero:divine_ki_core'] } }, null, 2) + '\n');
// a big copy to look at
const b = P.blank(256, 256);
for (let y = 0; y < 256; y++) for (let x = 0; x < 256; x++) P.set(b, x, y, P.get(o, x >> 4, y >> 4));
if (process.argv[2]) P.write(process.argv[2], b);
