// Block states -> baked quads, from the game's own blockstate and model files.
'use strict';
let B = null;                                   // the bundle
const TEX = { names: new Map(), list: [] };     // texture array layers
const ST = { ids: new Map(), str: ['air'], base: ['air'], props: [{}], quads: [[[]]], opaque: [0], emit: [0], layer: [0], leaf: [0], solid: [0], glass: [0] };
ST.ids.set('air', 0);
const DEF = { axis: 'y', half: 'bottom', type: 'bottom', facing: 'north', shape: 'straight', waterlogged: 'false', lit: 'false', snowy: 'false', open: 'false', powered: 'false', hinge: 'left', age: '7', moisture: '7', face: 'floor', hanging: 'false', level: '0', layers: '1', north: 'false', south: 'false', east: 'false', west: 'false', up: 'false', part: 'foot', occupied: 'false', attachment: 'floor', rotation: '0', persistent: 'true', distance: '7', berries: 'false', attached: 'false', disarmed: 'false', in_wall: 'false', orientation: 'north_up', active: 'false', pickles: '3', candles: '3', eye: 'false', has_book: 'false', signal_fire: 'false', unstable: 'false', bottom: 'false', extended: 'false', inverted: 'false', power: '0', delay: '1', locked: 'false', hatch: '0' };
const EMIT = { lantern: 15, soul_lantern: 10, sea_lantern: 15, glowstone: 15, shroomlight: 15, end_rod: 14, torch: 14, wall_torch: 14, campfire: 15, fire: 15, lava: 15, redstone_torch: 7, jack_o_lantern: 15, ochre_froglight: 15, pearlescent_froglight: 15, verdant_froglight: 15, redstone_lamp: 15, magma_block: 5, beacon: 15, crying_obsidian: 10, respawn_anchor: 11 };
const DIRS = { down: [0, -1, 0], up: [0, 1, 0], north: [0, 0, -1], south: [0, 0, 1], west: [-1, 0, 0], east: [1, 0, 0] }, DN = Object.keys(DIRS);
const dirOf = v => { let b = 0, bi = 0; DN.forEach((d, i) => { const k = V.dot(DIRS[d], v); if (k > b) { b = k; bi = i; } }); return bi; };
function texId(n) { n = n.replace('minecraft:', ''); if (!B.tex[n]) { if (!TEX.names.has(n)) LOG('missing texture ' + n); n = B.tex[n] ? n : 'block/stone'; } if (!TEX.names.has(n)) { TEX.names.set(n, TEX.list.length); TEX.list.push(n); } return TEX.names.get(n); }
function model(n) { n = n.replace('minecraft:', ''); const m = B.models[n]; if (!m) return { textures: {}, elements: null }; if (m.$r) return m.$r; const p = m.parent && !/builtin/.test(m.parent) ? model(m.parent) : { textures: {}, elements: null }; return m.$r = { textures: { ...p.textures, ...m.textures }, elements: m.elements || p.elements }; }
const rot = (p, ax, a, o = [.5, .5, .5]) => { const c = Math.cos(a), s = Math.sin(a), x = p[0] - o[0], y = p[1] - o[1], z = p[2] - o[2]; return ax === 0 ? [o[0] + x, o[1] + y * c - z * s, o[2] + y * s + z * c] : ax === 1 ? [o[0] + x * c + z * s, o[1] + y, o[2] - x * s + z * c] : [o[0] + x * c - y * s, o[1] + x * s + y * c, o[2] + z]; };
// face corners in the game's order (top-left, bottom-left, bottom-right, top-right of the texture)
const corners = { up: (a, b) => [[a[0], b[1], a[2]], [a[0], b[1], b[2]], [b[0], b[1], b[2]], [b[0], b[1], a[2]]], down: (a, b) => [[a[0], a[1], b[2]], [a[0], a[1], a[2]], [b[0], a[1], a[2]], [b[0], a[1], b[2]]], north: (a, b) => [[b[0], b[1], a[2]], [b[0], a[1], a[2]], [a[0], a[1], a[2]], [a[0], b[1], a[2]]], south: (a, b) => [[a[0], b[1], b[2]], [a[0], a[1], b[2]], [b[0], a[1], b[2]], [b[0], b[1], b[2]]], west: (a, b) => [[a[0], b[1], a[2]], [a[0], a[1], a[2]], [a[0], a[1], b[2]], [a[0], b[1], b[2]]], east: (a, b) => [[b[0], b[1], b[2]], [b[0], a[1], b[2]], [b[0], a[1], a[2]], [b[0], b[1], a[2]]] };
const autoUv = (d, p) => { const [x, y, z] = p; switch (d) { case 'up': return [x, z]; case 'down': return [x, 1 - z]; case 'north': return [1 - x, 1 - y]; case 'south': return [x, 1 - y]; case 'west': return [z, 1 - y]; default: return [1 - z, 1 - y]; } };
/** quad: {p:[4][3], uv:[4][2], t:layer, cull:dir or -1, n:dir index, tint, lit} */
function bakeModel(name, rx, ry, uvlock, tintOf) {
	const m = model(name), out = []; if (!m.elements) return out;
	const resolve = t => { let k = 0; while (t && t[0] === '#' && k++ < 9) t = m.textures[t.slice(1)]; return t; };
	for (const e of m.elements) for (const d of Object.keys(e.faces)) {
		const f = e.faces[d], tn = resolve(f.texture); if (!tn) continue;
		const a = e.from.map(v => v / 16), b = e.to.map(v => v / 16); let p = corners[d](a, b), n = DIRS[d];
		let uv; if (f.uv) { const [u0, v0, u1, v1] = f.uv.map(v => v / 16); uv = [[u0, v0], [u0, v1], [u1, v1], [u1, v0]]; } else uv = p.map(q => autoUv(d, q));
		if (f.rotation) { const k = f.rotation / 90; uv = uv.map((_, i) => uv[(i + k) % 4]); }   // turn the texture
		if (e.rotation) { const ax = 'xyz'.indexOf(e.rotation.axis), an = e.rotation.angle * Math.PI / 180, o = e.rotation.origin.map(v => v / 16); p = p.map(q => { if (e.rotation.rescale) { const s = 1 / Math.cos(an); q = q.map((v, i) => i === ax ? v : o[i] + (v - o[i]) * s); } return rot(q, ax, an, o); }); n = rot(n, ax, an, [0, 0, 0]); }
		if (rx) { p = p.map(q => rot(q, 0, -rx * Math.PI / 180)); n = rot(n, 0, -rx * Math.PI / 180, [0, 0, 0]); }
		if (ry) { p = p.map(q => rot(q, 1, -ry * Math.PI / 180)); n = rot(n, 1, -ry * Math.PI / 180, [0, 0, 0]); }
		const ni = dirOf(n), rn = DN[ni]; if (uvlock && !e.rotation) uv = p.map(q => autoUv(rn, q));
		let cull = -1; if (f.cullface && !e.rotation) cull = ni;
		out.push({ p, uv, t: texId(tn), cull, n: ni, tint: f.tintindex !== undefined ? tintOf : 0, lit: 0, noshade: e.shade === false });
	}
	return out;
}
const box = (a, b, tex, tint = 0) => { const t = typeof tex === 'string' ? { all: tex } : tex, q = []; for (const d of DN) { const n = t[d] || t.side && d !== 'up' && d !== 'down' && t.side || t.all; if (!n) continue; const p = corners[d](a.map(v => v / 16), b.map(v => v / 16)); q.push({ p, uv: p.map(c => autoUv(d, c)), t: texId('block/' + n), cull: -1, n: DN.indexOf(d), tint, lit: 0 }); } return q; };
const turn = (q, ry) => q.map(o => { const p = o.p.map(c => rot(c, 1, -ry * Math.PI / 180)); return { ...o, p, n: dirOf(rot(DIRS[DN[o.n]], 1, -ry * Math.PI / 180, [0, 0, 0])) }; });
const YAW = { north: 0, east: 90, south: 180, west: 270 };
/** Blocks the game draws in code (beds, chests, bells, signs) get simple boxes. */
function special(id, p) {
	const y = YAW[p.facing || 'north'];
	if (/_bed$/.test(id)) { const w = id.replace('_bed', '_wool'); const h = p.part === 'head'; const q = [...box([0, 3, 0], [16, 5, 16], 'oak_planks'), ...box([0, 5, 0], [16, 9, 16], w)]; if (h) q.push(...box([1, 9, 1], [15, 10, 8], 'white_wool')); if (h) q.push(...box([0, 0, 0], [3, 3, 3], 'oak_planks'), ...box([13, 0, 0], [16, 3, 3], 'oak_planks')); else q.push(...box([0, 0, 13], [3, 3, 16], 'oak_planks'), ...box([13, 0, 13], [16, 3, 16], 'oak_planks')); return turn(q, y); }
	if (/chest$/.test(id)) return turn([...box([1, 0, 1], [15, 9, 15], 'barrel_side'), ...box([1, 9, 1], [15, 14, 15], { side: 'barrel_side', up: 'spruce_planks' }), ...box([7, 7, 0], [9, 11, 1], 'iron_block')], y);
	if (id === 'bell') return [...box([5, 6, 5], [11, 13, 11], 'gold_block'), ...box([4, 4, 4], [12, 6, 12], 'gold_block'), ...box([0, 13, 7], [16, 15, 9], 'dark_oak_planks')];
	if (/_sign$/.test(id)) return box([0, 6, 7], [16, 14, 9], id.replace(/_wall|_hanging|_sign/g, '') + '_planks');
	if (id === 'water') return null;
	return null;
}
const TINT = id => id === 'grass_block' || id === 'short_grass' || id === 'tall_grass' || id === 'fern' || id === 'large_fern' || id === 'potted_fern' || id === 'sugar_cane' ? 1 : id === 'birch_leaves' ? 3 : id === 'spruce_leaves' ? 4 : id === 'water' || id === 'water_cauldron' ? 5 : id === 'redstone_wire' ? 6 : id === 'lily_pad' ? 7 : /^(oak|jungle|acacia|dark_oak|mangrove)_leaves$|vine/.test(id) ? 2 : 0;
function S(s) {
	let id = ST.ids.get(s); if (id !== undefined) return id;
	id = ST.str.length; ST.ids.set(s, id); const m = /^([^\[]+)(?:\[(.*)\])?$/.exec(s), name = m[1], props = {}; if (m[2]) for (const kv of m[2].split(',')) { const [k, v] = kv.split('='); props[k] = v; }
	ST.str.push(s); ST.base.push(name); ST.props.push(props);
	const P = { ...DEF, ...(name === 'campfire' || /furnace|smoker/.test(name) ? { lit: 'true' } : {}), ...props }, sets = [], t = TINT(name);
	const bs = B.blockstates[name], bake = a => (Array.isArray(a) ? a : [a]).map(v => bakeModel(v.model, v.x || 0, v.y || 0, v.uvlock, t));
	const sp = special(name, P);
	if (sp) sets.push(sp);
	else if (name === 'water') { const h = props.level && props.level !== '0' ? 10 : 14.2; sets.push(box([0, 0, 0], [16, h, 16], 'water_still', 5).map(q => ({ ...q, cull: q.n }))); }
	else if (!bs) { LOG('no blockstate ' + s); sets.push(box([0, 0, 0], [16, 16, 16], 'stone').map(q => ({ ...q, cull: q.n }))); }
	else if (bs.variants) { let best = null; for (const k of Object.keys(bs.variants)) if (k === '' || k.split(',').every(e => { const [a, v] = e.split('='); return P[a] === v; })) { best = bs.variants[k]; break; } if (!best) { LOG('no variant ' + s); best = Object.values(bs.variants)[0]; } sets.push(...bake(best)); }
	else { let q = []; const ok = w => !w || (w.OR ? w.OR.some(ok) : w.AND ? w.AND.every(ok) : Object.keys(w).every(k => w[k].split('|').includes(P[k]))); for (const c of bs.multipart) if (ok(c.when)) q = q.concat(bake(c.apply)[0]); sets.push(q); }
	const q0 = sets[0], leaf = /_leaves$|^azalea_leaves/.test(name), glass = /glass/.test(name);
	const full = new Set(); let solidTex = true; for (const q of q0) if (q.cull >= 0 && q.p.every(c => c.every(v => v < 0.001 || v > 0.999))) full.add(q.n);
	const clear = leaf || glass || name === 'water' || name === 'ice' || /grate|spawner|scaffolding|barrier|slime|honey/.test(name);
	ST.quads.push(sets); ST.opaque.push(full.size === 6 && !clear ? 1 : 0); ST.solid.push(full.size === 6 ? 1 : 0); ST.leaf.push(leaf || name === 'water' ? 1 : 0);
	let em = EMIT[name] || 0; if (props.lit === 'false' || (name === 'redstone_lamp' && props.lit !== 'true')) em = 0; if (/furnace|smoker/.test(name)) em = 0; if (name === 'projecthero:alarm_lamp') em = 9;
	ST.emit.push(em); ST.layer.push(name === 'water' || /stained_glass/.test(name) || name === 'ice' ? 1 : 0); ST.glass.push(glass ? 1 : 0);
	if (em) for (const st of sets) for (const q of st) q.lit = /lantern$|torch|campfire/.test(name) && !/sea/.test(name) ? 170 : 230;
	if (/^(gray|light_gray|black|light_blue|white|blue)_stained_glass|^glass/.test(name)) for (const st of sets) for (const q of st) q.win = 1;
	return id;
}
