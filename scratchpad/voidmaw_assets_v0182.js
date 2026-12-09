// v0.18.2: the Voidmaw's textures (entity body/seams/crystal/maw, the plate and pickaxe items) and its data files.
// Run: node scratchpad/voidmaw_assets_v0182.js
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const RES = path.join(__dirname, '..', 'src', 'main', 'resources');
const CRC_TABLE = (() => { const t = new Uint32Array(256); for (let n = 0; n < 256; n++) { let c = n; for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1; t[n] = c >>> 0; } return t; })();
const crc32 = (buf) => { let c = 0xffffffff; for (let i = 0; i < buf.length; i++) c = CRC_TABLE[(c ^ buf[i]) & 0xff] ^ (c >>> 8); return (c ^ 0xffffffff) >>> 0; };
const chunk = (type, data) => { const len = Buffer.alloc(4); len.writeUInt32BE(data.length, 0); const td = Buffer.concat([Buffer.from(type, 'ascii'), data]); const crc = Buffer.alloc(4); crc.writeUInt32BE(crc32(td), 0); return Buffer.concat([len, td, crc]); };
function png(w, h, fn) {
	const data = Buffer.alloc(w * h * 4);
	for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
		const c = fn(x, y) || [0, 0, 0, 0];
		const i = (y * w + x) * 4;
		for (let k = 0; k < 4; k++) data[i + k] = Math.max(0, Math.min(255, Math.round(c[k] === undefined ? 255 : c[k])));
	}
	const stride = w * 4, raw = Buffer.alloc((stride + 1) * h);
	for (let y = 0; y < h; y++) { raw[y * (stride + 1)] = 0; data.copy(raw, y * (stride + 1) + 1, y * stride, y * stride + stride); }
	const ihdr = Buffer.alloc(13);
	ihdr.writeUInt32BE(w, 0); ihdr.writeUInt32BE(h, 4); ihdr[8] = 8; ihdr[9] = 6;
	return Buffer.concat([Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]), chunk('IHDR', ihdr), chunk('IDAT', zlib.deflateSync(raw, { level: 9 })), chunk('IEND', Buffer.alloc(0))]);
}
function hash(x, y, s = 0) {
	let h = (x * 374761393 + y * 668265263 + s * 2147483647) >>> 0;
	h = ((h ^ (h >>> 13)) * 1274126177) >>> 0;
	return ((h ^ (h >>> 16)) & 0xffff) / 0xffff;
}
const lerp = (a, b, t) => a.map((v, i) => v + (b[i] - v) * t);
function write(rel, buf) {
	const f = path.join(RES, rel);
	fs.mkdirSync(path.dirname(f), { recursive: true });
	fs.writeFileSync(f, buf);
	console.log('wrote', rel);
}
const json = (rel, obj) => write(rel, Buffer.from(JSON.stringify(obj, null, 2) + '\n'));

// ---------------------------------------------------------------- entity textures (tiles of 5x5 cells; the renderer maps 1/5 per quad)

// the skin: overlapping dark scales, deep violet to navy, flecked with stars
write('assets/projecthero/textures/entity/voidmaw_body.png', png(32, 32, (x, y) => {
	const sy = y % 8, sx = (x + (Math.floor(y / 8) % 2) * 4) % 8;
	const edge = Math.min(sy, 7 - sy) === 0 || (sy > 4 && Math.abs(sx - 3.5) > 7 - sy) ? 1 : 0;
	let c = lerp([26, 14, 46], [12, 16, 38], hash(x >> 2, y >> 2, 1));
	c = lerp(c, [6, 4, 14], edge * 0.7);
	c = lerp(c, [58, 30, 92], (1 - sy / 8) * 0.35 * (1 - edge));
	if (hash(x, y, 7) > 0.97) c = [210, 230, 255];
	else if (hash(x, y, 8) > 0.985) c = [170, 120, 255];
	return [...c, 255];
}));
// glowing seams between the scale rows (drawn additively over the skin)
write('assets/projecthero/textures/entity/voidmaw_seams.png', png(32, 32, (x, y) => {
	const sy = y % 8;
	if (sy === 0) return [70, 220, 255, 255];
	if (sy === 1 && hash(x, y, 3) > 0.5) return [150, 60, 220, 255];
	if (hash(x, y, 9) > 0.992) return [120, 255, 255, 255];
	return [0, 0, 0, 255];
}));
// crystal: faceted cyan-to-violet, bright core line
write('assets/projecthero/textures/entity/voidmaw_crystal.png', png(32, 32, (x, y) => {
	const t = y / 31, facet = (Math.floor((x + y * 0.5) / 4) % 2);
	let c = lerp([150, 250, 255], [110, 40, 200], t);
	c = lerp(c, [255, 255, 255], facet ? 0.12 : 0);
	c = lerp(c, [30, 10, 60], hash(x >> 1, y >> 1, 4) * 0.25);
	if (Math.abs((x % 16) - 8) < 1) c = lerp(c, [230, 255, 255], 0.6 * (1 - t));
	return [...c, 255];
}));
// the maw: a radial glow, white-hot in the middle through magenta to a violet rim
write('assets/projecthero/textures/entity/voidmaw_maw.png', png(32, 32, (x, y) => {
	const d = Math.hypot(x - 15.5, y - 15.5) / 16;
	const swirl = 0.5 + 0.5 * Math.sin(Math.atan2(y - 15.5, x - 15.5) * 5 + d * 12);
	let c = d < 0.25 ? lerp([255, 250, 255], [255, 90, 230], d / 0.25) : lerp([255, 90, 230], [70, 20, 160], Math.min(1, (d - 0.25) / 0.75));
	c = lerp(c, [120, 240, 255], swirl * 0.2 * d);
	return [...c, 255];
}));

// ---------------------------------------------------------------- items

const PLATE = [
	'................',
	'.......aa.......',
	'......abba......',
	'.....abccba.....',
	'....abcddcba....',
	'...abcdeedcba...',
	'..abcdeffedcba..',
	'..ggbcdeedcbgg..',
	'...gghcddchgg...',
	'....gghcchgg....',
	'.....gghhgg.....',
	'......gggg......',
	'.......gg.......',
	'................',
	'................',
	'................'];
const PLATE_COL = { a: [60, 30, 110], b: [100, 50, 180], c: [120, 200, 255], d: [170, 240, 255], e: [220, 255, 255], f: [255, 255, 255], g: [22, 12, 40], h: [70, 40, 120] };
write('assets/projecthero/textures/item/voidmaw_plate.png', png(16, 16, (x, y) => { const k = PLATE[y][x]; return k === '.' ? null : [...PLATE_COL[k], 255]; }));

// the pickaxe: a crystal arc (centre 4,12) over a dark handle along x + y = 15
write("assets/projecthero/textures/item/voidmaw_pickaxe.png", png(16, 16, (x, y) => {
	const d = Math.hypot(x + 0.5 - 4, y + 0.5 - 12);
	if (d > 9.6 && d < 12.4 && x >= 2 && y <= 11) {
		const t = (d - 9.6) / 2.8;
		if (d > 11.6 || d < 10.1) return [40, 20, 80, 255];
		return [...lerp([230, 255, 255], [110, 60, 200], t), 255];
	}
	if (x + y >= 14 && x + y <= 15 && x <= 10 && y >= 5) return x + y === 15 ? [70, 50, 40, 255] : [110, 80, 60, 255];
	return null;
}));

// ---------------------------------------------------------------- models and data

json('assets/projecthero/models/item/voidmaw_plate.json', { parent: 'minecraft:item/generated', textures: { layer0: 'projecthero:item/voidmaw_plate' } });
json('assets/projecthero/models/item/voidmaw_pickaxe.json', { parent: 'minecraft:item/handheld', textures: { layer0: 'projecthero:item/voidmaw_pickaxe' } });
json('assets/projecthero/models/item/voidmaw_spawn_egg.json', { parent: 'minecraft:item/template_spawn_egg' });

const count = (name, min, max) => ({ type: 'minecraft:item', name, functions: [{ function: 'minecraft:set_count', count: { type: 'minecraft:uniform', min, max } }] });
json('data/projecthero/loot_table/gameplay/voidmaw.json', {
	type: 'minecraft:gift',
	pools: [
		{ rolls: 1, entries: [count('projecthero:voidmaw_plate', 2, 4)] },
		{ rolls: 1, entries: [count('projecthero:raw_meteoric_iron', 8, 16)] },
		{ rolls: 1, entries: [count('projecthero:stardust', 6, 12)] },
		{ rolls: 1, entries: [count('minecraft:amethyst_shard', 4, 10)] },
		{ rolls: 1, conditions: [{ condition: 'minecraft:random_chance', chance: 0.5 }], entries: [count('minecraft:diamond', 1, 3)] },
		{ rolls: 1, conditions: [{ condition: 'minecraft:random_chance', chance: 0.3 }], entries: [count('minecraft:emerald', 1, 2)] },
		{ rolls: 1, conditions: [{ condition: 'minecraft:random_chance', chance: 0.25 }], entries: [count('projecthero:star_alloy_ingot', 1, 1)] },
	],
});
json('data/projecthero/recipe/voidmaw_pickaxe.json', {
	type: 'minecraft:crafting_shaped', category: 'equipment',
	pattern: ['PAP', ' S ', ' S '],
	key: { P: { item: 'projecthero:voidmaw_plate' }, A: { item: 'projecthero:star_alloy_ingot' }, S: { item: 'minecraft:stick' } },
	result: { id: 'projecthero:voidmaw_pickaxe', count: 1 },
});
json('data/projecthero/advancement/voidmaw.json', {
	parent: 'minecraft:adventure/root',
	display: { icon: { id: 'projecthero:voidmaw_plate' }, title: { translate: 'advancement.projecthero.voidmaw.title' }, description: { translate: 'advancement.projecthero.voidmaw.description' },
		frame: 'challenge', show_toast: true, announce_to_chat: true, hidden: false },
	criteria: { code_trigger: { trigger: 'minecraft:impossible' } },
	requirements: [['code_trigger']],
});
