// v0.18.11: textures, item models and recipes of the anti-gamma weapons.   node scratchpad/gen_anti_gamma_items_v01811.js
const fs = require('fs'), zlib = require('zlib');
const A = 'src/main/resources/assets/projecthero/', D = 'src/main/resources/data/projecthero/recipe/';
function png(w, h, px) {
	const raw = Buffer.alloc((w * 4 + 1) * h);
	for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) (px[y * w + x] || [0, 0, 0, 0]).forEach((v, i) => { raw[y * (w * 4 + 1) + 1 + x * 4 + i] = v; });
	const crc = b => { let c = ~0; for (const v of b) { c ^= v; for (let k = 0; k < 8; k++) c = c & 1 ? (c >>> 1) ^ 0xEDB88320 : c >>> 1; } return ~c >>> 0; };
	const chunk = (t, d) => { const b = Buffer.concat([Buffer.from(t), d]), o = Buffer.alloc(b.length + 8); o.writeUInt32BE(d.length, 0); b.copy(o, 4); o.writeUInt32BE(crc(b), b.length + 4); return o; };
	const ih = Buffer.alloc(13); ih.writeUInt32BE(w, 0); ih.writeUInt32BE(h, 4); ih[8] = 8; ih[9] = 6;
	return Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', ih), chunk('IDAT', zlib.deflateSync(raw)), chunk('IEND', Buffer.alloc(0))]);
}
const hex = c => [parseInt(c.slice(0, 2), 16), parseInt(c.slice(2, 4), 16), parseInt(c.slice(4, 6), 16), 255];
const art = (rows, pal) => rows.flatMap(r => [...r.padEnd(16, '.')].map(c => c === '.' ? null : hex(pal[c])));
const pal = { k: '1c1a24', d: '34323f', m: '5a5868', l: '8a889a', w: 'c9c7d8', v: '5b2f9c', p: '8c55e0', q: 'b98bff', x: 'e9d8ff', c: '9a5f2e', o: 'd08a48' };
fs.writeFileSync(A + 'textures/item/anti_gamma_rounds.png', png(16, 16, art([
	'................', '................', '...k...k...k....', '..kqk.kqk.kqk...', '..kpk.kpk.kpk...', '.kqxpkqxpkqxpk..', '.kqppkqppkqppk..',
	'.kpvvkpvvkpvvk..', '.kocckocckocck..', '.kocckocckocck..', '.kocckocckocck..', '.kocckocckocck..', '.kdddkdddkdddk..', '.kkkkkkkkkkkkk..', '................', '................'], pal)));
fs.writeFileSync(A + 'textures/item/anti_gamma_grenade.png', png(16, 16, art([
	'................', '......kkkk......', '.....klwwlkkk...', '.....kmllmklwk..', '....kkkkkkk.klk.', '...kdmmmmmdk.kk.', '..kdkkkkkkkdk...', '..kmkqxqpvkmk...',
	'..kmkxqppvkmk...', '..kmkqqppvkmk...', '..kmkqppvvkmk...', '..kmkppvvvkmk...', '..kdkkkkkkkdk...', '...kdmmmmmdk....', '....kkkkkkk.....', '................'], pal)));
// 4x4 swatches on a 32 px sheet, a lit top edge and a dark bottom edge on each: 0 black, 1 dark, 2 steel, 3 light, 4 violet, 5 glow, 6 white-hot
const SW = ['1c1a24', '34323f', '5a5868', '8a889a', '6a38b8', 'b070ff', 'ecdcff'];
const sheet = new Array(32 * 32).fill(null);
SW.forEach((c, i) => { for (let y = 0; y < 8; y++) for (let x = 0; x < 8; x++) { const f = y === 0 ? 1.22 : y === 7 ? 0.76 : 1 + ((x * 7 + y * 5) % 3 - 1) * 0.035, h = hex(c);
	sheet[(Math.floor(i / 4) * 8 + y) * 32 + (i % 4) * 8 + x] = [...h.slice(0, 3).map(v => Math.min(255, Math.round(v * f))), 255]; } });
fs.writeFileSync(A + 'textures/item/anti_gamma_weapons.png', png(32, 32, sheet));
const box = (from, to, s, glow) => { const u = (s % 4) * 4, v = Math.floor(s / 4) * 4, faces = {};
	for (const f of ['north', 'south', 'east', 'west', 'up', 'down']) faces[f] = { uv: [u, v, u + 4, v + 4], texture: '#tex' };
	return Object.assign({ from, to, faces }, glow ? { shade: false, light_emission: 12 } : {}); };
// barrel toward -Z, grip toward -Y
const blaster = [
	box([6.5, 7, 3], [9.5, 10.5, 13], 1), box([6.9, 10.5, 5], [9.1, 11.3, 12], 2), box([7.1, 7.6, -3], [8.9, 9.4, 3], 2), box([6.7, 7.2, -4.2], [9.3, 9.8, -2.6], 0),
	box([7.5, 8, -4.4], [8.5, 9, -4.1], 6, true), box([6.2, 7.8, 5], [9.8, 9.8, 10.5], 5, true), box([6.1, 7.4, 4.4], [9.9, 10.2, 5.1], 3), box([6.1, 7.4, 10.4], [9.9, 10.2, 11.1], 3),
	box([6.1, 7.4, 7.4], [9.9, 10.2, 8.1], 3), box([6.8, 6.6, -1.5], [9.2, 7.6, 3], 1), box([7.6, 11.3, 6], [8.4, 12, 7], 0), box([7.6, 11.3, 10.5], [8.4, 12.2, 11.2], 0),
	Object.assign(box([7, 1.8, 9.6], [9, 7.2, 12.4], 0), { rotation: { origin: [8, 7, 11], axis: 'x', angle: 22.5 } }), box([7.6, 5, 6.6], [8.4, 5.5, 9.8], 2), box([7.6, 5.4, 6.4], [8.4, 7.1, 6.9], 2)];
const launcher = [
	box([5.5, 6.5, -6], [10.5, 11.5, 4], 1), box([5, 6, -7.4], [11, 12, -5.6], 2), box([6.6, 7.6, -7.6], [9.4, 10.4, -7.3], 5, true), box([5.2, 6.2, 1.8], [10.8, 11.8, 2.8], 3),
	box([4.4, 5.4, 4], [11.6, 12.6, 9.5], 0), box([4.1, 7.2, 4.6], [11.9, 10.8, 8.9], 5, true), box([6.2, 5.1, 4.6], [9.8, 12.9, 8.9], 4), box([6, 7, 9.5], [10, 11, 16], 1),
	box([6.6, 5, 15], [9.4, 11.4, 19], 0), box([7.4, 11.5, -4], [8.6, 13, -3], 0), box([7.2, 12.6, 5.5], [8.8, 13.8, 9], 2), box([7, 2.4, -3.4], [9, 6.6, -1], 0),
	Object.assign(box([7, 1.4, 10.4], [9, 7.2, 13], 0), { rotation: { origin: [8, 7, 11.5], axis: 'x', angle: 22.5 } }), box([7.6, 4.8, 7.6], [8.4, 5.4, 10.8], 2)];
const show = (s, y, fp) => ({
	thirdperson_righthand: { rotation: [0, 0, 0], translation: [0, 2.5 + y, -1], scale: [s, s, s] }, thirdperson_lefthand: { rotation: [0, 0, 0], translation: [0, 2.5 + y, -1], scale: [s, s, s] },
	firstperson_righthand: { rotation: [0, 0, 0], translation: [1, 2.6, 0], scale: [fp, fp, fp] }, firstperson_lefthand: { rotation: [0, 0, 0], translation: [1, 2.6, 0], scale: [fp, fp, fp] },
	ground: { translation: [0, 3, 0], scale: [0.5, 0.5, 0.5] }, gui: { rotation: [20, 135, 0], translation: [0.5, 0.5, 0], scale: [0.95, 0.95, 0.95] }, fixed: { rotation: [0, 90, 0], scale: [0.8, 0.8, 0.8] } });
const model = (el, d) => ({ credit: 'Project Hero v0.18.11 -- scratchpad/gen_anti_gamma_items_v01811.js', texture_size: [32, 32], textures: { tex: 'projecthero:item/anti_gamma_weapons', particle: 'projecthero:item/anti_gamma_weapons' }, display: d, elements: el });
const j = (f, o) => fs.writeFileSync(f, JSON.stringify(o, null, 2) + '\n');
for (const e of [...blaster, ...launcher]) delete e.light_emission; // 1.21.1 has none
const lg = show(0.8, 0, 0.42); lg.gui = { rotation: [20, 135, 0], translation: [1.6, -0.8, 0], scale: [0.7, 0.7, 0.7] };
j(A + 'models/item/anti_gamma_blaster.json', model(blaster, show(0.8, 0, 0.5)));
j(A + 'models/item/anti_gamma_launcher.json', model(launcher, lg));
for (const n of ['rounds', 'grenade']) j(A + `models/item/anti_gamma_${n}.json`, { parent: 'minecraft:item/generated', textures: { layer0: 'projecthero:item/anti_gamma_' + n } });
const it = i => ({ item: i });
j(D + 'anti_gamma_rounds.json', { type: 'minecraft:crafting_shapeless', category: 'equipment', ingredients: ['minecraft:gunpowder', 'minecraft:amethyst_shard', 'minecraft:amethyst_shard', 'minecraft:copper_ingot', 'minecraft:iron_nugget'].map(it), result: { id: 'projecthero:anti_gamma_rounds', count: 16 } });
j(D + 'anti_gamma_grenade.json', { type: 'minecraft:crafting_shaped', category: 'equipment', pattern: [' I ', 'AGA', ' I '], key: { I: it('minecraft:iron_ingot'), A: it('minecraft:amethyst_shard'), G: it('minecraft:gunpowder') }, result: { id: 'projecthero:anti_gamma_grenade', count: 4 } });
j(D + 'anti_gamma_blaster.json', { type: 'minecraft:crafting_shaped', category: 'equipment', pattern: ['WWI', 'BDR', ' W '], key: { W: it('projecthero:weapon_parts'), I: it('minecraft:iron_ingot'), B: it('projecthero:gun_barrel'), D: it('minecraft:diamond'), R: it('minecraft:amethyst_block') }, result: { id: 'projecthero:anti_gamma_blaster', count: 1 } });
j(D + 'anti_gamma_launcher.json', { type: 'minecraft:crafting_shaped', category: 'equipment', pattern: ['BWI', 'BDR', 'WWI'], key: { W: it('projecthero:weapon_parts'), I: it('minecraft:iron_block'), B: it('projecthero:gun_barrel'), D: it('minecraft:diamond'), R: it('minecraft:amethyst_block') }, result: { id: 'projecthero:anti_gamma_launcher', count: 1 } });
