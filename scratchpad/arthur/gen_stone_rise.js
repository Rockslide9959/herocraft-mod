// v0.18.7 the Trial of the Stone: writes sword_in_the_stone_rise1/2.json (the sword drawn 1.5 / 3 px up; the blade keeps its foot in
// the stone so no gap shows) and the blockstate with the rise variants. Run from the repo root.
const fs = require('fs');
const A = 'src/main/resources/assets/projecthero/';
const base = JSON.parse(fs.readFileSync(A + 'models/block/sword_in_the_stone.json', 'utf8'));
for (const r of [1, 2]) {
	const d = 1.5 * r;
	const m = JSON.parse(JSON.stringify(base));
	m.elements.forEach((e, i) => {
		if (i < 2) return; // the stone and its cap
		if (i === 2) { e.to[1] += d; return; } // the blade: longer, foot still in the stone
		e.from[1] += d; e.to[1] += d;
	});
	fs.writeFileSync(A + `models/block/sword_in_the_stone_rise${r}.json`, JSON.stringify(m, null, 2) + '\n');
}
fs.writeFileSync(A + 'blockstates/sword_in_the_stone.json', JSON.stringify({ variants: {
	'pulled=false,rise=0': { model: 'projecthero:block/sword_in_the_stone' },
	'pulled=false,rise=1': { model: 'projecthero:block/sword_in_the_stone_rise1' },
	'pulled=false,rise=2': { model: 'projecthero:block/sword_in_the_stone_rise2' },
	'pulled=true,rise=0': { model: 'projecthero:block/sword_in_the_stone_pulled' },
	'pulled=true,rise=1': { model: 'projecthero:block/sword_in_the_stone_pulled' },
	'pulled=true,rise=2': { model: 'projecthero:block/sword_in_the_stone_pulled' },
} }, null, 2) + '\n');
console.log('written');
