// v0.18.7 Kree Warship (Tier 4, End outer islands): every resource --
//   * block textures, models, blockstates and item models for the 11 ship blocks;
//   * item textures + models (Power Cell, the soldiers' rifle, the Starforce Warhammer);
//   * the four soldier skins (riflemen x2, shield troopers x2) on the 64x64 player layout with a full overlay layer, plus
//     their full-bright glow masks (visors, armour seams);
//   * Commander Kal-Vorr: GeckoLib model, two textures (normal / Starforce Surge) with glow masks, every animation clip
//     (contact frames checked against KreeCommanderBoss's tick constants at the end);
//   * loot tables (soldier, commander, the brig's secret chest), the structure + structure set + biome tag, the pickaxe tag.
// The tier 4 locator tag and en_us.json are edited by hand (other sessions touch them too).
// Usage (repo root): node scratchpad/v0187/gen_kree_warship.js
const fs = require('fs');
const path = require('path');
const { encode } = require('../pngkit');

const ROOT = path.resolve(__dirname, '..', '..');
const A = path.join(ROOT, 'src/main/resources/assets/projecthero');
const D = path.join(ROOT, 'src/main/resources/data/projecthero');
const write = (p, data) => { fs.mkdirSync(path.dirname(p), { recursive: true }); fs.writeFileSync(p, data); };
const json = (p, o) => write(p, JSON.stringify(o, null, 2) + '\n');

let seed = 18707;
const rnd = () => { seed = (seed * 1103515245 + 12345) & 0x7fffffff; return seed / 0x7fffffff; };
const clamp = v => Math.max(0, Math.min(255, Math.round(v)));
const mix = (a, b, t) => a.map((v, i) => clamp(v + (b[i] - v) * t));
const shade = (c, f) => c.map(v => clamp(v * f));
const jit = (c, n) => { const d = (rnd() - 0.5) * n; return c.map(v => clamp(v + d)); };

function canvas(w, h) {
	const px = Buffer.alloc(w * h * 4);
	const c = {
		w, h, px,
		set(x, y, col, a = 255) { x = Math.round(x); y = Math.round(y); if (x < 0 || y < 0 || x >= w || y >= h) return; const i = (y * w + x) * 4; px[i] = clamp(col[0]); px[i + 1] = clamp(col[1]); px[i + 2] = clamp(col[2]); px[i + 3] = a; },
		get(x, y) { const i = (y * w + x) * 4; return [px[i], px[i + 1], px[i + 2], px[i + 3]]; },
		rect(x0, y0, x1, y1, f) { for (let y = y0; y <= y1; y++) for (let x = x0; x <= x1; x++) { const col = typeof f === 'function' ? f(x, y) : f; if (col) c.set(x, y, col, col[3] === undefined ? 255 : col[3]); } },
		png() { return encode(w, h, px); },
	};
	return c;
}

// ---- palette
const GUN = [52, 60, 72], GUN_D = [30, 34, 42], GUN_L = [88, 98, 112];
const TEAL = [58, 92, 96], TEAL_D = [34, 56, 60];
const KGREEN = [46, 120, 52], KGREEN_D = [24, 66, 30], KGREEN_L = [92, 170, 84];
const GLOW = [170, 255, 96], GLOW_HOT = [236, 255, 200];
const GOLD = [222, 182, 64], GOLD_D = [150, 108, 30], GOLD_L = [255, 232, 150];
const BLACK = [20, 22, 26];
const BLUESKIN = [74, 116, 196], BLUESKIN_D = [46, 74, 142], BLUESKIN_L = [110, 150, 224];
const ORANGE = [255, 140, 40], ORANGE_HOT = [255, 230, 150];

// ================================================================ block textures
const BT = path.join(A, 'textures/block/kree');
const tex = (name, c) => write(path.join(BT, name + '.png'), c.png());

function plating(c, base, dark, light) {
	c.rect(0, 0, 15, 15, () => jit(base, 10));
	// plate seams: a 2x2 plate grid offset per row
	for (let i = 0; i < 16; i++) { c.set(i, 7, dark); c.set(i, 15, dark); }
	for (let y = 0; y < 7; y++) { c.set(5, y, dark); }
	for (let y = 8; y < 15; y++) { c.set(11, y, dark); }
	for (let i = 0; i < 16; i++) { c.set(i, 0, mix(base, light, 0.5)); c.set(i, 8, mix(base, light, 0.5)); }
	for (const [x, y] of [[2, 2], [8, 2], [13, 4], [3, 11], [8, 12], [14, 10]]) { c.set(x, y, light); c.set(x + 1, y + 1, dark); }
}
{
	const c = canvas(16, 16); plating(c, GUN, GUN_D, GUN_L); tex('kree_hull', c);
}
function panel(c, loose) {
	c.rect(0, 0, 15, 15, (x, y) => jit(mix(TEAL, TEAL_D, (y % 4 === 0) ? 0.35 : 0.0), 8));
	c.rect(0, 0, 15, 0, GUN_L); c.rect(0, 15, 15, 15, GUN_D); c.rect(0, 0, 0, 15, mix(TEAL, GUN_L, 0.4)); c.rect(15, 0, 15, 15, TEAL_D);
	// the glowing seam
	for (let x = 1; x < 15; x++) { c.set(x, 7, x % 3 === 0 ? GLOW_HOT : GLOW); c.set(x, 8, mix(GLOW, TEAL_D, 0.5)); }
	for (const [x, y] of [[2, 2], [13, 2], [2, 13], [13, 13]]) c.set(x, y, GOLD);
	if (loose) {
		// knocked loose: a dark gap down one side and the seam a pixel out of line
		for (let y = 1; y < 15; y++) c.set(14, y, BLACK);
		for (let x = 9; x < 14; x++) { c.set(x, 7, mix(GLOW, TEAL_D, 0.6)); c.set(x, 8, GLOW); }
		c.set(13, 13, GUN_D);
	}
}
{ const c = canvas(16, 16); panel(c, false); tex('kree_panel', c); }
{ const c = canvas(16, 16); panel(c, true); tex('kree_loose_panel', c); }
{
	const c = canvas(16, 16);
	c.rect(0, 0, 15, 15, (x, y) => (x % 4 === 0 || y % 4 === 0) ? jit(GUN, 8) : jit(BLACK, 6));
	for (let i = 0; i < 16; i += 4) for (let j = 0; j < 16; j += 4) c.set(i, j, GUN_L);
	tex('kree_deck', c);
}
{
	// the energy shield: translucent green-gold hex lattice
	const c = canvas(16, 16);
	c.rect(0, 0, 15, 15, (x, y) => {
		const hx = (x + (Math.floor(y / 4) % 2) * 2) % 4;
		const edge = hx === 0 || y % 4 === 0;
		return edge ? [...mix(GLOW, GOLD_L, 0.3), 190] : [...jit(mix(GLOW, KGREEN, 0.5), 20), 90];
	});
	tex('kree_energy_shield', c);
}
{
	// shield generator: a coil drum; side + top
	const s = canvas(16, 16);
	s.rect(0, 0, 15, 15, () => jit(GUN_D, 8));
	s.rect(0, 0, 15, 1, GUN_L); s.rect(0, 14, 15, 15, GUN);
	for (let y = 3; y <= 12; y += 2) for (let x = 2; x <= 13; x++) s.set(x, y, (x + y) % 5 === 0 ? GLOW_HOT : GLOW);
	for (let y = 2; y <= 13; y++) { s.set(1, y, GOLD_D); s.set(14, y, GOLD_D); }
	tex('kree_shield_generator', s);
	const t = canvas(16, 16);
	t.rect(0, 0, 15, 15, () => jit(GUN, 8));
	for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) { const d = Math.hypot(x - 7.5, y - 7.5); if (d < 6 && d > 4) t.set(x, y, GLOW); if (d <= 2.2) t.set(x, y, GLOW_HOT); if (d >= 6 && d < 7) t.set(x, y, GOLD_D); }
	tex('kree_shield_generator_top', t);
}
function consoleSide(on) {
	const c = canvas(16, 16);
	c.rect(0, 0, 15, 15, () => jit(GUN, 8));
	c.rect(2, 2, 13, 9, on ? [10, 30, 14] : [12, 14, 18]);
	if (on) {
		for (let x = 3; x <= 12; x++) c.set(x, 8 - Math.round(2 + 2 * Math.sin(x * 0.9)), GLOW);
		for (let x = 3; x <= 9; x += 2) c.set(x, 3, GOLD_L);
	} else {
		c.set(4, 4, [40, 50, 50]); c.set(10, 7, [40, 50, 50]); // a cracked dead screen
		for (let i = 0; i < 5; i++) c.set(6 + i, 3 + i, [50, 56, 60]);
	}
	for (let x = 3; x <= 12; x += 3) c.set(x, 12, on ? GLOW : [40, 70, 40]);
	c.rect(0, 15, 15, 15, GUN_D);
	return c;
}
tex('kree_power_console', consoleSide(false));
tex('kree_power_console_on', consoleSide(true));
{
	const t = canvas(16, 16);
	t.rect(0, 0, 15, 15, () => jit(GUN_D, 6));
	t.rect(5, 5, 10, 10, [14, 16, 20]);
	t.rect(6, 6, 9, 9, () => jit([60, 30, 30], 10));
	t.rect(7, 7, 8, 8, ORANGE);
	tex('kree_power_console_top', t);
}
{
	// plasma turret: armoured housing, a glowing muzzle on every face
	const c = canvas(16, 16);
	plating(c, GUN_D, BLACK, GUN);
	for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) { const d = Math.hypot(x - 7.5, y - 7.5); if (d < 4.5) c.set(x, y, d < 2 ? GLOW_HOT : d < 3 ? GLOW : BLACK); if (d >= 4.5 && d < 5.5) c.set(x, y, GOLD_D); }
	tex('kree_plasma_turret', c);
}
function ventTop(stage) {
	const c = canvas(16, 16);
	const hot = stage === 2 ? ORANGE_HOT : stage === 1 ? ORANGE : [70, 40, 30];
	const warm = stage === 2 ? ORANGE : stage === 1 ? [150, 70, 24] : [40, 28, 24];
	c.rect(0, 0, 15, 15, () => jit(GUN, 6));
	c.rect(2, 2, 13, 13, BLACK);
	for (let y = 3; y <= 12; y += 2) for (let x = 3; x <= 12; x++) c.set(x, y, Math.abs(x - 7.5) < 3 ? hot : warm);
	for (const [x, y] of [[1, 1], [14, 1], [1, 14], [14, 14]]) c.set(x, y, GOLD_D);
	return c;
}
tex('kree_reactor_vent', ventTop(0));
tex('kree_reactor_vent_warn', ventTop(1));
tex('kree_reactor_vent_vent', ventTop(2));
{
	const c = canvas(16, 16);
	const PURP = [170, 90, 255], PURP_HOT = [236, 210, 255];
	c.rect(0, 0, 15, 15, () => jit(GUN_D, 6));
	for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) { const d = Math.hypot(x - 7.5, y - 7.5); if (d < 6.5 && d > 5) c.set(x, y, PURP); if (d < 3.5 && d > 2.5) c.set(x, y, PURP_HOT); if (d < 1.2) c.set(x, y, PURP_HOT); }
	for (let i = 0; i < 16; i += 15) for (let j = 0; j < 16; j++) { c.set(i, j, GOLD_D); c.set(j, i, GOLD_D); }
	tex('kree_gravity_emitter', c);
}
{
	// vault seal: a heavy green-gold strongbox door with the Starforce sigil
	const f = canvas(16, 16);
	f.rect(0, 0, 15, 15, () => jit(KGREEN_D, 8));
	f.rect(0, 0, 15, 1, GOLD); f.rect(0, 14, 15, 15, GOLD_D); f.rect(0, 0, 1, 15, GOLD); f.rect(14, 0, 15, 15, GOLD_D);
	// the sigil: a gold star-burst in a ring
	for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
		const d = Math.hypot(x - 7.5, y - 7.5), a = Math.atan2(y - 7.5, x - 7.5);
		if (d > 4.6 && d < 5.6) f.set(x, y, GOLD_L);
		if (d < 4.2 && Math.abs(Math.sin(a * 4)) > 0.85 - d * 0.08) f.set(x, y, GOLD);
		if (d < 1.3) f.set(x, y, GLOW_HOT);
	}
	tex('kree_vault_seal_front', f);
	const s = canvas(16, 16); plating(s, KGREEN_D, BLACK, KGREEN); s.rect(0, 0, 15, 0, GOLD); s.rect(0, 15, 15, 15, GOLD_D); tex('kree_vault_seal_side', s);
}

// ---- block models, blockstates, item models
const BM = path.join(A, 'models/block/kree');
const model = (name, o) => json(path.join(BM, name + '.json'), o);
const t = n => 'projecthero:block/kree/' + n;
const m = n => 'projecthero:block/kree/' + n;
const bs = (name, o) => json(path.join(A, 'blockstates', name + '.json'), o);
const itemModel = (name, parent) => json(path.join(A, 'models/item', name + '.json'), { parent });
const cubeAll = (name, texName = name) => model(name, { parent: 'minecraft:block/cube_all', textures: { all: t(texName) } });
for (const n of ['kree_hull', 'kree_panel', 'kree_deck', 'kree_loose_panel', 'kree_plasma_turret']) {
	cubeAll(n);
	bs(n, { variants: { '': { model: m(n) } } });
	itemModel(n, m(n));
}
cubeAll('kree_energy_shield');
bs('kree_energy_shield', { variants: { '': { model: m('kree_energy_shield') } } });
itemModel('kree_energy_shield', m('kree_energy_shield'));
model('kree_shield_generator', { parent: 'minecraft:block/cube_column', textures: { side: t('kree_shield_generator'), end: t('kree_shield_generator_top') } });
bs('kree_shield_generator', { variants: { '': { model: m('kree_shield_generator') } } });
itemModel('kree_shield_generator', m('kree_shield_generator'));
for (const on of [false, true]) {
	const n = on ? 'kree_power_console_on' : 'kree_power_console';
	model(n, { parent: 'minecraft:block/cube_bottom_top', textures: { side: t(n), top: t('kree_power_console_top'), bottom: t('kree_hull') } });
}
bs('kree_power_console', { variants: { 'powered=false': { model: m('kree_power_console') }, 'powered=true': { model: m('kree_power_console_on') } } });
itemModel('kree_power_console', m('kree_power_console'));
for (const [stage, n] of [['idle', 'kree_reactor_vent'], ['warn', 'kree_reactor_vent_warn'], ['vent', 'kree_reactor_vent_vent']]) {
	model(n, { parent: 'minecraft:block/cube_bottom_top', textures: { side: t('kree_hull'), top: t(n), bottom: t('kree_hull') } });
}
bs('kree_reactor_vent', { variants: { 'stage=idle': { model: m('kree_reactor_vent') }, 'stage=warn': { model: m('kree_reactor_vent_warn') }, 'stage=vent': { model: m('kree_reactor_vent_vent') } } });
itemModel('kree_reactor_vent', m('kree_reactor_vent'));
model('kree_gravity_emitter', { parent: 'minecraft:block/cube_bottom_top', textures: { side: t('kree_hull'), top: t('kree_gravity_emitter'), bottom: t('kree_hull') } });
bs('kree_gravity_emitter', { variants: { '': { model: m('kree_gravity_emitter') } } });
itemModel('kree_gravity_emitter', m('kree_gravity_emitter'));
model('kree_vault_seal', { parent: 'minecraft:block/orientable', textures: { front: t('kree_vault_seal_front'), side: t('kree_vault_seal_side'), top: t('kree_vault_seal_side') } });
bs('kree_vault_seal', { variants: { 'facing=north': { model: m('kree_vault_seal') }, 'facing=east': { model: m('kree_vault_seal'), y: 90 },
	'facing=south': { model: m('kree_vault_seal'), y: 180 }, 'facing=west': { model: m('kree_vault_seal'), y: 270 } } });
itemModel('kree_vault_seal', m('kree_vault_seal'));

// ================================================================ item textures
const IT = path.join(A, 'textures/item/kree');
const itex = (name, c) => write(path.join(IT, name + '.png'), c.png());
const itemFlat = (name, parent = 'minecraft:item/generated') => json(path.join(A, 'models/item', name + '.json'), { parent, textures: { layer0: 'projecthero:item/kree/' + name } });
{
	// the Power Cell: a gold-capped glass cylinder with a green core
	const c = canvas(16, 16);
	for (let y = 2; y <= 13; y++) for (let x = 5; x <= 10; x++) {
		const cap = y <= 3 || y >= 12;
		const edge = x === 5 || x === 10;
		c.set(x, y, cap ? (edge ? GOLD_D : GOLD) : edge ? GUN : (x === 7 || x === 8) ? (y % 3 === 0 ? GLOW_HOT : GLOW) : KGREEN_L);
	}
	c.rect(7, 1, 8, 1, GUN_L); c.rect(7, 14, 8, 14, GUN_D);
	itex('kree_power_cell', c); itemFlat('kree_power_cell');
}
{
	// the rifle: long, angular, a glowing cell
	const c = canvas(16, 16);
	for (let i = 0; i < 13; i++) { const x = 2 + i, y = 13 - i; c.set(x, y, GUN); c.set(x, y - 1, i > 8 ? GUN_L : GUN_D); }
	for (let i = 0; i < 3; i++) { c.set(3 + i, 14 - i, KGREEN_D); c.set(2 + i, 14 - i, KGREEN); }
	c.set(6, 12, BLACK); c.set(6, 13, BLACK); c.set(7, 13, GUN_D); // the grip
	c.set(8, 7, GLOW); c.set(9, 6, GLOW_HOT); c.set(9, 7, GLOW);
	c.set(14, 1, GLOW_HOT); c.set(13, 2, GOLD);
	itex('kree_rifle', c); itemFlat('kree_rifle', 'minecraft:item/handheld');
}
{
	// the Starforce Warhammer: a long black haft, a heavy green-gold head with a burning core
	const c = canvas(16, 16);
	for (let i = 0; i < 11; i++) { const x = 1 + i, y = 14 - i; c.set(x, y, i % 3 === 0 ? GOLD_D : [34, 30, 28]); }
	const cx = 11.5, cy = 4.5;
	for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
		const u = ((x - cx) + (y - cy)) / Math.SQRT2, v = ((x - cx) - (y - cy)) / Math.SQRT2;
		if (Math.abs(u) <= 2.1 && Math.abs(v) <= 4.4) {
			const edge = Math.abs(u) > 1.4 || Math.abs(v) > 3.7;
			c.set(x, y, edge ? GOLD : Math.abs(v) < 1.2 ? GLOW_HOT : KGREEN);
		}
	}
	itex('starforce_hammer', c); itemFlat('starforce_hammer', 'minecraft:item/handheld');
}

// ================================================================ soldier skins
function partFaces(u, v, w, h, d) {
	return { top: [u + d, v, w, d], bottom: [u + d + w, v, w, d], right: [u, v + d, d, h], front: [u + d, v + d, w, h], left: [u + d + w, v + d, d, h], back: [u + 2 * d + w, v + d, w, h] };
}
const PARTS = {
	head: { base: partFaces(0, 0, 8, 8, 8), over: partFaces(32, 0, 8, 8, 8) },
	body: { base: partFaces(16, 16, 8, 12, 4), over: partFaces(16, 32, 8, 12, 4) },
	rarm: { base: partFaces(40, 16, 4, 12, 4), over: partFaces(40, 32, 4, 12, 4) },
	larm: { base: partFaces(32, 48, 4, 12, 4), over: partFaces(48, 48, 4, 12, 4) },
	rleg: { base: partFaces(0, 16, 4, 12, 4), over: partFaces(0, 32, 4, 12, 4) },
	lleg: { base: partFaces(16, 48, 4, 12, 4), over: partFaces(0, 48, 4, 12, 4) },
};
const isSide = f => f === 'front' || f === 'back' || f === 'left' || f === 'right';
// paint(part, layer, face, x, y, w, h) -> [colour, glow?]
function skin(name, paint) {
	const c = canvas(64, 64), g = canvas(64, 64);
	for (const [part, layers] of Object.entries(PARTS)) for (const layer of ['base', 'over']) for (const [face, [u, v, w, h]] of Object.entries(layers[layer])) {
		for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
			const r = paint(part, layer, face, x, y, w, h);
			if (!r) continue;
			const [col, glow] = Array.isArray(r[0]) ? r : [r, false];
			c.set(u + x, v + y, col, col[3] === undefined ? 255 : col[3]);
			if (glow) g.set(u + x, v + y, col);
		}
	}
	write(path.join(A, 'textures/entity/kree', name + '.png'), c.png());
	write(path.join(A, 'textures/entity/kree', name + '_glow.png'), g.png());
}
function soldier(heavy, variant) {
	const ARM = variant === 'a' ? KGREEN : [36, 96, 110];      // B: a teal-trimmed unit
	const ARM_D = variant === 'a' ? KGREEN_D : [20, 56, 66];
	return (part, layer, face, x, y, w, h) => {
		if (part === 'head') {
			if (layer === 'base') {
				// the blue Kree face
				let c = jit(BLUESKIN, 10);
				if (face === 'front') {
					if (y === 3 && (x === 2 || x === 5)) return [[220, 240, 255], false];
					if (y === 3 && (x === 1 || x === 6)) c = BLUESKIN_D;
					if (y === 6 && x >= 3 && x <= 4) c = BLUESKIN_D;
					if (y >= 5 && (x === 0 || x === 7)) c = BLUESKIN_D;
				}
				if (face === 'top') c = BLACK;
				return c;
			}
			// the helmet (heavy: full helm with a crest; rifle: open-faced helm with a visor band)
			if (face === 'front') {
				if (y === 2 || y === 3) return x >= 1 && x <= 6 ? [y === 2 ? GLOW_HOT : GLOW, true] : [ARM_D];
				if (heavy) return y >= 4 ? (x === 0 || x === 7 || y === 7 ? jit(ARM, 8) : ((x + y) % 2 ? jit(BLACK, 6) : null)) : jit(ARM, 8);
				return y <= 1 ? (y === 1 ? GOLD : jit(ARM, 8)) : (x === 0 || x === 7) ? jit(ARM_D, 8) : null;
			}
			if (face === 'top') return heavy && (x === 3 || x === 4) ? GOLD : jit(ARM, 8);
			if (face === 'bottom') return null;
			if (y === 1) return GOLD;
			if (!heavy && y >= 6) return null;
			return (x + y) % 5 === 0 ? jit(ARM_D, 6) : jit(ARM, 8);
		}
		if (layer === 'base') {
			if (part === 'body') {
				if (face === 'front') {
					// the Starforce sigil on the chest, gold seams down to the belt
					if (y >= 2 && y <= 5 && x >= 2 && x <= 5) { const star = (x === 3 || x === 4) || (y === 3 || y === 4); return star ? [GOLD_L, false] : [ARM_D]; }
					if (y === 9) return x === 3 || x === 4 ? [GLOW, true] : GOLD;
					if (x === 0 || x === 7) return jit(BLACK, 6);
					return (y >= 6) ? jit(BLACK, 8) : jit(ARM, 8);
				}
				if (y === 9) return GOLD;
				return (y < 6) ? jit(ARM, 8) : jit(BLACK, 8);
			}
			if (part === 'rarm' || part === 'larm') {
				if (y <= 3) return jit(ARM, 8);             // pauldron
				if (y >= 10) return y === 10 ? GOLD : jit(BLACK, 6); // gauntlet
				if (y === 6 && isSide(face)) return [GLOW, true];
				return jit(BLACK, 8);
			}
			// legs
			if (y === 0) return GOLD;
			if (y >= 4 && y <= 6) return (isSide(face) && y === 5 && face === 'front') ? [GLOW, true] : jit(ARM, 8); // knee guards
			if (y >= 10) return jit(ARM_D, 6);
			return jit(BLACK, 8);
		}
		// overlay: plate armour pieces with depth
		if (part === 'body') {
			if (heavy && isSide(face) && y <= 5) return y === 0 ? GOLD : jit(mix(ARM, BLACK, 0.2), 8);
			if (face === 'front' && y >= 10) return y === 11 ? GOLD_D : jit(ARM_D, 6); // the tasset
			return null;
		}
		if (part === 'rarm' || part === 'larm') {
			if (y <= (heavy ? 4 : 2)) return y === 0 ? GOLD : jit(mix(ARM, ARM_D, 0.3), 8);
			return null;
		}
		if ((part === 'rleg' || part === 'lleg') && isSide(face) && y >= 9) return y === 9 ? GOLD_D : jit(ARM, 8);
		return null;
	};
}
skin('trooper_a', soldier(false, 'a'));
skin('trooper_b', soldier(false, 'b'));
skin('guard_a', soldier(true, 'a'));
skin('guard_b', soldier(true, 'b'));

// ================================================================ Commander Kal-Vorr (GeckoLib)
const bones = [];
const bone = (name, parent, pivot) => { const b = { name, parent, pivot, cubes: [] }; bones.push(b); return b; };
const cube = (b, from, size, mat) => { b.cubes.push({ from, size, mat }); };
const MI = side => (a, w) => side > 0 ? a : -a - w;
// ~46 px tall = 2.9 blocks
const root = bone('root', null, [0, 0, 0]);
for (const side of [1, -1]) {
	const n = side > 0 ? 'right' : 'left';
	const lo = MI(side);
	const leg = bone(`${n}_leg`, 'root', [side * 2.8, 19, 0]);
	cube(leg, [lo(0.6, 4.4), 9.5, -2.2], [4.4, 9.5, 4.4], 'under');      // thigh
	cube(leg, [lo(0.4, 4.8), 12, -2.6], [4.8, 6, 0.8], 'plate');         // thigh plate
	cube(leg, [lo(0.7, 4.2), 1.8, -2.1], [4.2, 7.8, 4.2], 'plate');      // greave
	cube(leg, [lo(0.4, 4.8), 8.4, -2.8], [4.8, 2.4, 1.2], 'gold');       // knee cop
	cube(leg, [lo(0.5, 4.6), 0, -3.4], [4.6, 2, 5.8], 'boot');
	cube(leg, [lo(1.8, 1), 4, -2.3], [1, 3.6, 0.3], 'seam');             // a glowing seam
}
const hips = bone('hips', 'root', [0, 20, 0]);
cube(hips, [-5.6, 17.4, -3.0], [11.2, 3.4, 6.0], 'under');
cube(hips, [-5.8, 19.6, -3.2], [11.6, 1.6, 6.4], 'gold');              // belt
cube(hips, [-1.2, 19.4, -3.6], [2.4, 2, 0.6], 'gem');                  // the belt core
cube(hips, [-5.4, 12.5, -3.4], [3.6, 5.4, 0.6], 'plate');              // tassets
cube(hips, [1.8, 12.5, -3.4], [3.6, 5.4, 0.6], 'plate');
const torso = bone('torso', 'hips', [0, 21, 0]);
cube(torso, [-5.2, 21, -3.0], [10.4, 11, 6.0], 'under');
cube(torso, [-5.8, 25, -3.6], [11.6, 7.4, 1.0], 'plate');              // breastplate
cube(torso, [-5.8, 25, 2.6], [11.6, 7.4, 1.0], 'plate');               // backplate
cube(torso, [-2.2, 27.2, -4.0], [4.4, 4.4, 0.5], 'sigil');             // Starforce sigil
cube(torso, [-6.2, 31.8, -3.4], [12.4, 1.4, 6.8], 'gold');             // gorget
cube(torso, [-0.4, 21.5, -3.3], [0.8, 3.4, 0.3], 'seam');
const cape = bone('cape', 'torso', [0, 32.5, 3.4]);
cube(cape, [-5.8, 6, 3.4], [11.6, 26.4, 0.6], 'cape');
const head = bone('head', 'torso', [0, 33, 0]);
cube(head, [-1.6, 32.6, -1.6], [3.2, 2, 3.2], 'skin');                 // neck
cube(head, [-3.4, 34.4, -3.6], [6.8, 7.2, 6.8], 'face');               // face (blue)
cube(head, [-3.9, 38.8, -4.1], [7.8, 3.6, 7.8], 'helm');               // helm cap
cube(head, [-3.9, 34.4, -1.0], [1.2, 4.6, 5.0], 'helm');               // cheek guards
cube(head, [2.7, 34.4, -1.0], [1.2, 4.6, 5.0], 'helm');
cube(head, [-3.6, 37.4, -4.25], [7.2, 1.0, 0.4], 'visor');             // visor band
const crest = bone('crest', 'head', [0, 42.4, 0]);
cube(crest, [-0.6, 42.2, -3.6], [1.2, 3.6, 7.6], 'gold');               // the crest
cube(crest, [-0.4, 44.6, -1.0], [0.8, 1.8, 5.0], 'crestfin');
for (const side of [1, -1]) {
	const n = side > 0 ? 'right' : 'left';
	const lo = MI(side);
	const arm = bone(`${n}_arm`, 'torso', [side * 6.6, 30.5, 0]);
	cube(arm, [lo(4.6, 5.4), 28.6, -3.0], [5.4, 4.4, 6.0], 'plate');     // pauldron
	cube(arm, [lo(4.4, 5.8), 32.4, -3.2], [5.8, 0.8, 6.4], 'gold');
	cube(arm, [lo(5.2, 3.6), 23.2, -1.8], [3.6, 6, 3.6], 'under');       // upper arm
	const fore = bone(`${n}_forearm`, `${n}_arm`, [side * 7, 23.4, 0]);
	cube(fore, [lo(5.0, 4.0), 17.2, -2.0], [4.0, 6.4, 4.0], 'plate');    // vambrace
	cube(fore, [lo(5.2, 3.6), 14.8, -1.8], [3.6, 2.6, 3.6], 'skin');     // hand
	cube(fore, [lo(4.9, 4.2), 21.2, -2.1], [4.2, 0.8, 4.2], 'gold');
	cube(fore, [lo(6.6, 0.3), 18, -0.5], [0.3, 4, 1.0], 'seam');
}
// the energy hammer, in the right hand: a long haft, a great head with a burning core
const hammer = bone('hammer', 'right_forearm', [7, 16.2, 0]);
cube(hammer, [6.4, -4, -0.6], [1.2, 30, 1.2], 'haft');
for (const y of [2, 8, 14]) cube(hammer, [6.2, y, -0.8], [1.6, 1, 1.6], 'gold');
cube(hammer, [3.2, 24, -2.6], [7.6, 5.6, 5.2], 'hammerhead');
cube(hammer, [2.4, 24.8, -1.9], [0.8, 4, 3.8], 'gold');
cube(hammer, [10.8, 24.8, -1.9], [0.8, 4, 3.8], 'gold');
cube(hammer, [5.6, 25.2, -2.9], [2.8, 3.2, 0.4], 'core');
cube(hammer, [5.6, 25.2, 2.5], [2.8, 3.2, 0.4], 'core');
cube(hammer, [6.6, 29.6, -0.4], [0.8, 1.6, 0.8], 'gold');

const DENS = 2;
const FACES = ['north', 'south', 'east', 'west', 'up', 'down'];
const faceDims = (s, f) => (f === 'north' || f === 'south') ? [s[0], s[1]] : (f === 'east' || f === 'west') ? [s[2], s[1]] : [s[0], s[2]];
const rects = [];
for (const b of bones) for (const c of b.cubes) {
	c.uv = {};
	for (const f of FACES) {
		const [w, h] = faceDims(c.size, f).map(v => Math.max(1, Math.round(v * DENS)));
		const r = { c, f, w, h };
		c.uv[f] = r;
		rects.push(r);
	}
}
const TW = 256;
let TH;
{
	const order = [...rects].sort((a, b) => b.h - a.h || b.w - a.w);
	let x = 0, y = 0, rowH = 0;
	for (const r of order) {
		if (x + r.w > TW) { x = 0; y += rowH; rowH = 0; }
		r.u = x; r.v = y; x += r.w; rowH = Math.max(rowH, r.h);
	}
	TH = Math.ceil((y + rowH) / 16) * 16;
}
const CAPE = [26, 70, 36], CAPE_D = [12, 36, 18];
function commanderTex(surge) {
	const texb = Buffer.alloc(TW * TH * 4), glow = Buffer.alloc(TW * TH * 4);
	const put = (buf, x, y, c, a = 255) => { const i = (y * TW + x) * 4; buf[i] = c[0]; buf[i + 1] = c[1]; buf[i + 2] = c[2]; buf[i + 3] = a; };
	seed = 4242;
	const G = surge ? [255, 220, 110] : GLOW, GH = surge ? [255, 250, 220] : GLOW_HOT;
	for (const r of rects) {
		const { c, f, w, h, u, v } = r;
		const side = f !== 'up' && f !== 'down';
		for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
			const edge = x === 0 || y === 0 || x === w - 1 || y === h - 1;
			let col = [255, 0, 255], a = 255, g = null;
			switch (c.mat) {
				case 'under': col = mix(BLACK, GUN_D, rnd() * 0.5); if (y % 4 === 0) col = mix(col, GUN, 0.4); break;
				case 'plate': col = mix(KGREEN, KGREEN_D, rnd() * 0.3 + (edge ? 0.4 : 0)); if (edge && side && y === 0) col = GOLD; if (side && (x + y * 3) % 23 === 0) col = KGREEN_L;
					if (surge && side && rnd() < 0.04) { col = G; g = col; } break;
				case 'gold': col = mix(GOLD, GOLD_D, rnd() * 0.3 + (edge ? 0.3 : 0)); if (y % 3 === 0 && side) col = mix(col, GOLD_L, 0.4); break;
				case 'boot': col = mix(BLACK, GUN_D, rnd() * 0.4); if (y === 0 && side) col = GOLD_D; break;
				case 'seam': case 'gem': case 'core': col = mix(GH, G, rnd() * 0.6); g = col; break;
				case 'sigil': {
					col = KGREEN_D;
					if (f === 'north') { const cx = (w - 1) / 2, cy = (h - 1) / 2, d = Math.hypot(x - cx, y - cy); if (Math.abs(x - cx) < 1 || Math.abs(y - cy) < 1 || Math.abs(Math.abs(x - cx) - Math.abs(y - cy)) < 0.8) col = GOLD_L; if (d < 1.5) { col = GH; g = col; } }
					break;
				}
				case 'skin': col = mix(BLUESKIN, BLUESKIN_D, rnd() * 0.4); break;
				case 'face': {
					col = mix(BLUESKIN, BLUESKIN_D, rnd() * 0.25);
					if (f === 'north') {
						const cx = (w - 1) / 2;
						const eye = Math.round(h * 0.42);
						for (const ex of [cx - 3, cx + 3]) if (Math.abs(x - ex) <= 1.5 && y === eye) { col = surge ? GH : [230, 245, 255]; g = surge ? col : null; }
						if (y === eye - 2 && Math.abs(x - cx) > 1 && Math.abs(x - cx) < 5) col = BLUESKIN_D;   // the heavy brow
						if (Math.abs(x - cx) <= 0.5 && y > eye && y < eye + 4) col = BLUESKIN_L;             // nose ridge
						if (y === eye + 6 && Math.abs(x - cx) <= 2) col = [34, 40, 80];                       // the scowl
						// Kree war markings: two gold lines down the cheeks
						if ((Math.abs(x - (cx - 4.5)) < 0.6 || Math.abs(x - (cx + 4.5)) < 0.6) && y > eye && y < eye + 6) col = GOLD;
					}
					break;
				}
				case 'helm': col = mix(KGREEN_D, BLACK, rnd() * 0.3); if (edge && side) col = GOLD_D; if (f === 'north' && y > h - 3) col = GOLD; break;
				case 'visor': col = mix(GH, G, rnd() * 0.5); g = col; break;
				case 'crestfin': col = surge ? [200, 40, 30] : [180, 30, 30]; if (y === 0) col = GOLD; break;
				case 'cape': {
					col = mix(CAPE, CAPE_D, rnd() * 0.4);
					if (side) {
						if (x <= 1 || x >= w - 2) col = GOLD_D;
						if (y >= h - 6 && rnd() < (y - (h - 6) + 1) / 7) a = 0; // a torn hem
						if (f === 'south' && Math.abs(x - (w - 1) / 2) < 3 && Math.abs(y - h * 0.3) < 3) col = GOLD; // the sigil on the back
					}
					break;
				}
				case 'haft': col = mix([30, 28, 30], [14, 14, 16], rnd() * 0.5); if (y % 10 === 0) col = GOLD_D; break;
				case 'hammerhead': col = mix(GUN, GUN_D, rnd() * 0.4 + (edge ? 0.3 : 0)); if (side && y === Math.floor(h / 2)) { col = G; g = col; } break;
			}
			put(texb, u + x, v + y, col, a);
			if (g && a) put(glow, u + x, v + y, g);
		}
	}
	return { texb, glow };
}
fs.mkdirSync(path.join(A, 'textures/entity'), { recursive: true });
for (const [name, surge] of [['kree_commander', false], ['kree_commander_surge', true]]) {
	const { texb, glow } = commanderTex(surge);
	write(path.join(A, 'textures/entity', name + '.png'), encode(TW, TH, texb));
	write(path.join(A, 'textures/entity', name + '_glowmask.png'), encode(TW, TH, glow));
}
const round = n => Math.round(n * 1000) / 1000;
json(path.join(A, 'geo/kree_commander.geo.json'), {
	format_version: '1.12.0',
	'minecraft:geometry': [{
		description: { identifier: 'geometry.kree_commander', texture_width: TW, texture_height: TH, visible_bounds_width: 4, visible_bounds_height: 5, visible_bounds_offset: [0, 2, 0] },
		bones: bones.map(b => {
			const out = { name: b.name };
			if (b.parent) out.parent = b.parent;
			out.pivot = b.pivot.map(round);
			if (b.cubes.length) out.cubes = b.cubes.map(c => {
				const uv = {};
				for (const f of FACES) { const r = c.uv[f]; uv[f] = { uv: [r.u, r.v], uv_size: [r.w, r.h] }; }
				return { origin: c.from.map(round), size: c.size.map(round), uv };
			});
			return out;
		}),
	}],
});
console.log(`geo: ${bones.length} bones, ${bones.reduce((n, b) => n + b.cubes.length, 0)} cubes, texture ${TW}x${TH}`);

// ---- animations (negative X swings a hanging limb's free end forward; the hammer hangs from the right hand pointing up)
const REST = {
	root: [0, 0, 0], hips: [0, 0, 0], torso: [0, 0, 0], head: [0, 0, 0], cape: [6, 0, 0],
	right_arm: [-14, 0, 6], right_forearm: [-34, 0, 0], hammer: [34, 0, 0],
	left_arm: [-8, 0, -8], left_forearm: [-20, 0, 0], right_leg: [0, 0, 0], left_leg: [0, 0, 0],
};
const TRACKS = Object.keys(REST);
const pose = (o = {}) => { const p = {}; for (const k of TRACKS) p[k] = o[k] !== undefined ? (typeof o[k] === 'number' ? [o[k], 0, 0] : o[k]) : REST[k]; return p; };
const R = pose();
const animations = {};
const kf = entries => { const out = {}; for (const [tm, val, e] of entries) { const r = val.map(n => Math.round(n * 1000) / 1000); out[tm.toFixed(2)] = e ? { vector: r, easing: e } : r; } return out; };
function clip(name, length, loop, frames) {
	const bonesOut = {};
	for (const track of TRACKS) {
		const entries = frames.map(([tm, p, e]) => [tm, p[track], e]);
		if (entries.every(([, v]) => v.every((n, i) => n === entries[0][1][i])) && entries[0][1].every(n => n === 0) && REST[track].every(n => n === 0)) continue;
		const channel = track === 'root' ? 'position' : 'rotation';
		bonesOut[track] = { [channel]: kf(entries) };
	}
	const a = { animation_length: length, bones: bonesOut };
	if (loop === true) a.loop = true; else if (loop === 'hold') a.loop = 'hold_on_last_frame';
	animations['animation.kree_commander.' + name] = a;
}
const sec = ticks => ticks / 20;
clip('idle', 3.0, true, [
	[0, R],
	[1.5, pose({ torso: -2, head: 3, cape: 10, root: [0, 0.4, 0], left_forearm: -26 }), 'easeinoutsine'],
	[3.0, R, 'easeinoutsine'],
]);
clip('walk', 1.3, true, [
	[0, pose({ right_leg: -24, left_leg: 24, left_arm: [16, 0, -8], cape: 14 })],
	[0.325, pose({ root: [0, 0.8, 0], cape: 18 })],
	[0.65, pose({ right_leg: 24, left_leg: -24, left_arm: [-22, 0, -8], cape: 14 })],
	[0.975, pose({ root: [0, 0.8, 0], cape: 18 })],
	[1.3, pose({ right_leg: -24, left_leg: 24, left_arm: [16, 0, -8], cape: 14 })],
]);
const T = { smash: [26, 14], beam: [70, 20, 60], orbital: [40, 30], summon: [36, 24], surge: [40, 26] };
// Hammer Smash: both hands, raised overhead, brought down at 0.7 s
clip('smash', sec(T.smash[0]), false, [
	[0, R],
	[sec(T.smash[1]) - 0.2, pose({ torso: -14, head: -8, right_arm: [-175, -10, 10], right_forearm: -10, hammer: 10, left_arm: [-165, 20, -10], left_forearm: -20, cape: 20, root: [0, 1.0, 0] }), 'easeoutquad'],
	[sec(T.smash[1]), pose({ torso: 30, head: 12, right_arm: [-60, -10, 6], right_forearm: -20, hammer: 70, left_arm: [-56, 24, -6], left_forearm: -24, cape: 2, root: [0, -2.4, 0] }), 'easeinquad'],
	[sec(T.smash[1]) + 0.35, pose({ torso: 24, head: 8, right_arm: [-54, -10, 6], right_forearm: -20, hammer: 66, left_arm: [-50, 24, -6], left_forearm: -24, root: [0, -2, 0] })],
	[sec(T.smash[0]), R, 'easeinoutsine'],
]);
// Nega-Beam: the hammer swung up level, head forward, braced, charging 1 s, firing until 3 s, lowered
const BEAM = { torso: 6, head: 4, right_arm: [-80, 0, 10], right_forearm: -6, hammer: 90, left_arm: [-70, 30, -4], left_forearm: -30, right_leg: -12, left_leg: 16, cape: 18 };
clip('beam', sec(T.beam[0]), false, [
	[0, R],
	[sec(T.beam[1]) - 0.4, pose({ ...BEAM, torso: -6, root: [0, 0.4, 0] }), 'easeoutquad'],
	[sec(T.beam[1]), pose({ ...BEAM, root: [0, -0.8, 0] }), 'easeinquad'],
	[sec(T.beam[2]), pose({ ...BEAM, torso: 8, root: [0, -1.0, 0], cape: 24 })],
	[sec(T.beam[0]), R, 'easeinoutsine'],
]);
// Orbital Strike: the hammer thrust to the sky, held, a call to the fleet
clip('orbital', sec(T.orbital[0]), false, [
	[0, R],
	[0.6, pose({ torso: -10, head: -22, right_arm: [-170, 0, 8], right_forearm: -4, hammer: 4, left_arm: [-30, 0, -40], left_forearm: -20, cape: 14 }), 'easeoutquad'],
	[sec(T.orbital[1]), pose({ torso: -14, head: -26, right_arm: [-178, 0, 4], right_forearm: 0, hammer: 0, left_arm: [-40, 0, -50], left_forearm: -10, cape: 18, root: [0, 0.6, 0] })],
	[sec(T.orbital[0]), R, 'easeinoutsine'],
]);
// Call the Guard: the left fist raised, the hammer planted
clip('summon', sec(T.summon[0]), false, [
	[0, R],
	[0.5, pose({ torso: -6, head: -10, left_arm: [-160, 0, -20], left_forearm: -30, right_arm: [-30, 0, 10], right_forearm: -60, hammer: 60 }), 'easeoutquad'],
	[sec(T.summon[1]), pose({ torso: -10, head: -14, left_arm: [-172, 0, -14], left_forearm: -10, right_arm: [-30, 0, 10], right_forearm: -60, hammer: 60, root: [0, 0.6, 0] })],
	[sec(T.summon[0]), R, 'easeinoutsine'],
]);
// Starforce Surge: crouched, gathering, then thrown wide at 1.3 s with a roar
clip('surge', sec(T.surge[0]), false, [
	[0, R],
	[0.6, pose({ torso: 26, head: 14, right_arm: [10, 0, 26], left_arm: [10, 0, -26], right_forearm: -70, left_forearm: -70, hammer: 40, right_leg: -30, left_leg: 20, root: [0, -3, 0] }), 'easeoutquad'],
	[sec(T.surge[1]) - 0.05, pose({ torso: 30, head: 18, right_arm: [14, 0, 30], left_arm: [14, 0, -30], right_forearm: -76, left_forearm: -76, hammer: 40, right_leg: -34, left_leg: 24, root: [0, -3.6, 0] })],
	[sec(T.surge[1]) + 0.1, pose({ torso: -24, head: -28, right_arm: [-60, 0, 90], left_arm: [-60, 0, -90], right_forearm: -6, left_forearm: -6, hammer: 30, cape: 34, root: [0, 1.2, 0] }), 'easeoutquad'],
	[sec(T.surge[0]), R, 'easeinoutsine'],
]);
// Death: to one knee, the hammer dropped, toppling (3 s, the entity bursts at the end)
clip('death', 3.0, 'hold', [
	[0, R],
	[0.7, pose({ torso: 24, head: 20, right_leg: -90, left_leg: 10, right_arm: [10, 0, 20], left_arm: [-30, 0, -20], hammer: 100, root: [0, -5, 0] }), 'easeoutquad'],
	[2.0, pose({ torso: 40, head: 30, right_leg: -90, left_leg: -40, right_arm: [20, 0, 30], left_arm: [-10, 0, -30], hammer: 110, cape: 40, root: [0, -7, 0] })],
	[3.0, pose({ torso: 80, head: 40, right_leg: -90, left_leg: -90, right_arm: [40, 0, 40], left_arm: [30, 0, -40], hammer: 120, cape: 60, root: [0, -11, 0] })],
]);
json(path.join(A, 'animations/kree_commander.animation.json'), { format_version: '1.8.0', animations });
{
	const BOSS = fs.readFileSync(path.join(ROOT, 'src/main/java/com/projecthero/mod/kree/entity/KreeCommanderBoss.java'), 'utf8');
	const constant = n => +(BOSS.match(new RegExp(`int ${n} = (\\d+);`)) || [])[1];
	const checks = [['SMASH_WINDUP', T.smash[1]], ['SMASH_TICKS', T.smash[0]], ['BEAM_CHARGE', T.beam[1]], ['BEAM_END', T.beam[2]], ['BEAM_TICKS', T.beam[0]],
		['ORBITAL_CAST', T.orbital[1]], ['ORBITAL_TICKS', T.orbital[0]], ['SUMMON_CAST', T.summon[1]], ['SUMMON_TICKS', T.summon[0]], ['SURGE_BLAST', T.surge[1]], ['SURGE_TICKS', T.surge[0]]];
	for (const [n, val] of checks) if (constant(n) !== val) throw new Error(`${n} = ${constant(n)} in KreeCommanderBoss but the clip uses ${val}`);
	console.log(`animations: ${Object.keys(animations).length} clips, timings match KreeCommanderBoss`);
}

// ================================================================ data
const lootEntity = (name, pools) => json(path.join(D, 'loot_table/entities', name + '.json'), { type: 'minecraft:entity', pools });
const item = (name, min, max, extra = {}) => ({ type: 'minecraft:item', name, ...extra, functions: [{ function: 'minecraft:set_count', count: { type: 'minecraft:uniform', min, max } }] });
const pool = (entries, cond) => ({ rolls: 1, entries, ...(cond ? { conditions: cond } : {}) });
const chance = c => [{ condition: 'minecraft:random_chance', chance: c }];
const killed = [{ condition: 'minecraft:killed_by_player' }];
lootEntity('kree_soldier', [
	pool([item('minecraft:iron_nugget', 2, 6)]),
	pool([item('minecraft:gold_nugget', 1, 4)], chance(0.6)),
	pool([item('minecraft:emerald', 1, 2)], chance(0.25)),
	pool([item('projecthero:kree_rifle', 1, 1)], [...killed, ...chance(0.06)]),
	pool([item('projecthero:kree_power_cell', 1, 1)], [...killed, ...chance(0.04)]),
]);
lootEntity('kree_commander', [
	pool([item('projecthero:starforce_hammer', 1, 1)]),
	pool([item('projecthero:celestial_core', 2, 3)]),
	pool([item('projecthero:vibranium_shard', 3, 5)]),
	pool([item('minecraft:experience_bottle', 6, 10)]),
	pool([item('minecraft:diamond', 2, 4)]),
	pool([item('minecraft:shulker_shell', 2, 4)]),
	pool([item('minecraft:enchanted_golden_apple', 1, 1)], chance(0.25)),
]);
json(path.join(D, 'loot_table/chests/kree_brig_secret.json'), {
	type: 'minecraft:chest',
	pools: [
		{ rolls: 1, entries: [{ type: 'minecraft:loot_table', value: 'projecthero:chests/vault_tier3' }] },
		pool([item('projecthero:kree_power_cell', 1, 2)]),
		pool([item('minecraft:diamond', 2, 5)]),
		pool([item('projecthero:vibranium_shard', 1, 3)], chance(0.6)),
		pool([item('minecraft:enchanted_golden_apple', 1, 1)], chance(0.2)),
		pool([item('minecraft:experience_bottle', 4, 8)]),
	],
});
json(path.join(D, 'worldgen/structure/kree_warship.json'), {
	type: 'projecthero:kree_warship', biomes: '#projecthero:kree_warship_biomes', step: 'surface_structures', terrain_adaptation: 'none', spawn_overrides: {},
});
json(path.join(D, 'worldgen/structure_set/kree_warship.json'), {
	structures: [{ structure: 'projecthero:kree_warship', weight: 1 }],
	placement: { type: 'minecraft:random_spread', salt: 1871807, spacing: 56, separation: 24, exclusion_zone: { other_set: 'minecraft:end_cities', chunk_count: 6 } },
});
json(path.join(D, 'tags/worldgen/biome/kree_warship_biomes.json'), { replace: false, values: ['minecraft:end_highlands', 'minecraft:end_midlands'] });
// mineable with a pickaxe: the blocks a player is meant to break
{
	const p = path.join(ROOT, 'src/main/resources/data/minecraft/tags/block/mineable/pickaxe.json');
	const o = JSON.parse(fs.readFileSync(p, 'utf8'));
	for (const id of ['projecthero:kree_shield_generator', 'projecthero:kree_plasma_turret', 'projecthero:kree_loose_panel']) if (!o.values.includes(id)) o.values.push(id);
	const raw = fs.readFileSync(p, 'utf8');
	const eol = raw.includes('\r\n') ? '\r\n' : '\n';
	fs.writeFileSync(p, JSON.stringify(o, null, 2).replace(/\n/g, eol) + eol);
}
console.log('done');
