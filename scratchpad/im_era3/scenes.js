// Scenes for the Era III pictures: build(name, arg) -> scene for rt.js
'use strict';
const path = require('path');
const L = require('../lib_concept_models.js');
const pk = require('../pngkit.js');
const { suit, R, BONES, BOX } = require('./suits.js');
const { at } = require('./rt.js');
const DZ = require('./designs.js');
const cache = {};
const get = (k, f) => cache[k] || (cache[k] = f());
const S = k => get(k, () => DZ[k]());

const STAND = { arm_r: [0, 0, 4], arm_l: [0, 0, -4], leg_r: [0, 0, 1.5], leg_l: [0, 0, -1.5] };
const it = (model, o = {}) => Object.assign({ model, pose: STAND, metal: 1 }, o);

// a plain 64x64 skin worn on the vanilla player boxes (the suits already in the game, read from their real textures)
function skinModel(name, file, glowFile, hatG = 0.5, outG = 0.25) {
	const im = pk.decode(file), gl = glowFile ? pk.decode(glowFile) : null;
	const M = new L.Model(name, { TW: 64, D: 1 }); M.TH = 64; M.tex = im.px; M.glow = gl ? gl.px : Buffer.alloc(64 * 64 * 4);
	for (const [b, p, v] of BONES) M.bone(b, p, v);
	const UV = { head: [0, 0, 32, 0], body: [16, 16, 16, 32], arm_r: [40, 16, 40, 32], arm_l: [32, 48, 48, 48], leg_r: [0, 16, 0, 32], leg_l: [16, 48, 0, 48] };
	for (const b in BOX) for (let k = 0; k < 2; k++) {
		const [x0, y0, z0, x1, y1, z1] = BOX[b], g = k ? (b === 'head' ? hatG : outG) : 0.05, U = UV[b][k * 2], V = UV[b][k * 2 + 1], w = x1 - x0, h = y1 - y0, d = z1 - z0;
		const c = M.box(b, x0 - g, y0 - g, z0 - g, x1 + g, y1 + g, z1 + g, 'skin');
		c.uv = { north: [U + d, V + d, w, h], south: [U + 2 * d + w, V + d, w, h], west: [U, V + d, d, h], east: [U + d + w, V + d, d, h], up: [U + d, V, w, d], down: [U + d + w, V, w, d] };
		for (const f in c.uv) { const [u, v, a, e] = c.uv[f]; c.uv[f] = { u, v, w: a, h: e, f }; }
	}
	M.texel = (r, s, t) => { if (r.f === 'up') { s = 1 - s; t = 1 - t; } else if (r.f === 'down') s = 1 - s; const x = Math.max(0, Math.min(r.w - 1, Math.floor(s * r.w))), y = Math.max(0, Math.min(r.h - 1, Math.floor(t * r.h))); return ((r.v + y) * 64 + r.u + x) * 4; };
	return M;
}
const ARM = path.join(__dirname, '../../src/main/resources/assets/projecthero/textures/armor/');
const mark = id => get('m' + id, () => skinModel(id, ARM + id + '.png', ARM + id + '_glowmask.png'));

// simple people and mobs, painted here
function folk(kind) {
	return get('f' + kind, () => {
		const M = new L.Model(kind, { TW: 128, D: 1 }); for (const [b, p, v] of BONES) M.bone(b, p, v);
		const thin = kind === 'skeleton';
		for (const b in BOX) { let [x0, y0, z0, x1, y1, z1] = BOX[b]; if (thin && b !== 'head' && b !== 'body') { const c = (x0 + x1) / 2; x0 = c - 1; x1 = c + 1; z0 = -1; z1 = 1; } M.box(b, x0, y0, z0, x1, y1, z1, b); }
		if (kind === 'player') M.box('head', -4.3, 29.6, -4.3, 4.3, 32.4, 4.3, 'hair');
		const C = {
			player: { skin: [206, 158, 124], top: [74, 82, 98], leg: [44, 52, 84], foot: [70, 62, 58], hair: [66, 42, 28], eye: [60, 96, 150] },
			zombie: { skin: [98, 146, 84], top: [40, 128, 128], leg: [66, 60, 140], foot: [80, 80, 84], eye: [14, 18, 14] },
			drowned: { skin: [104, 172, 150], top: [58, 88, 84], leg: [58, 74, 92], foot: [70, 92, 84], eye: [150, 255, 236] },
			skeleton: { skin: [196, 196, 196], top: [168, 168, 170], leg: [186, 186, 186], foot: [170, 170, 170], eye: [30, 30, 32] },
		}[kind];
		M.paint((c, f, s, t, p, n) => {
			const y = Math.floor(t * n.h), x = Math.floor(s * n.w); let k = C.top, g = null;
			if (c.mat === 'head') { k = C.skin; if (f === 'north') { if (y === 4 && (x === 1 || x === 2 || x === 5 || x === 6)) { k = kind === 'player' && (x === 1 || x === 6) ? [240, 240, 240] : C.eye; if (kind === 'drowned') g = k; } if (y === 6 && x > 1 && x < 6 && kind !== 'drowned') k = L.mul(C.skin, 0.72); } if (kind === 'player' && (f === 'south' || f === 'up' || ((f === 'west' || f === 'east') && y < 5))) k = C.hair; }
			else if (c.mat === 'hair') k = C.hair; else if (c.mat.startsWith('arm')) k = y < (thin ? 0 : 5) && c.mat ? C.top : C.skin; else if (c.mat.startsWith('leg')) k = y > 9 ? C.foot : C.leg;
			if (thin && c.mat === 'body' && y % 2) k = [96, 96, 100];
			return [L.mul(k, 0.9 + L.hash3(p[0] * 2 | 0, p[1] * 2 | 0, p[2] * 2 | 0) * 0.2), 255, g];
		});
		return M;
	});
}
// blocks: list of [x, y, z, type]; 16 px textures painted here
const BLK = {
	grass: (f, i, j, r) => f === 'up' ? [84 + r * 26, 140 + r * 34, 58 + r * 18] : j < 3 + (r > 0.6 ? 1 : 0) && f !== 'down' ? [84 + r * 26, 138 + r * 30, 58] : [126 + r * 24, 88 + r * 20, 58 + r * 14],
	stone: (f, i, j, r) => { const k = 112 + r * 26; return [k, k, k + 4]; },
	brick: (f, i, j, r) => { const row = j >> 2, off = (row & 1) * 4; const m = j % 4 === 3 || (i + off) % 8 === 7; const k = m ? 66 : 118 + r * 24; return [k, k, k + 3]; },
	planks: (f, i, j, r) => { const m = j % 4 === 3 || (i + (j >> 2) * 5) % 16 === 0; return m ? [104, 80, 46] : [166 + r * 18, 132 + r * 16, 80 + r * 12]; },
	log: (f, i, j, r) => { const k = 0.8 + (i % 3 ? 0.2 : 0) + r * 0.1; return [94 * k, 72 * k, 44 * k]; },
	leaves: (f, i, j, r) => r < 0.12 ? null : [40 + r * 30, 88 + r * 50, 34 + r * 20],
	sand: (f, i, j, r) => [206 + r * 18, 192 + r * 16, 146 + r * 14],
	glass: (f, i, j, r) => [255, 214, 130],
	metal: (f, i, j, r) => { const m = i === 0 || j === 0 || i === 15 || j === 15; return m ? [70, 76, 86] : [126 + r * 10, 134 + r * 10, 146 + r * 10]; },
	kelp: (f, i, j, r) => (i + (j >> 2)) % 5 < 2 ? null : [50 + r * 30, 110 + r * 40, 60],
	water: (f, i, j, r) => [30 + r * 12, 82 + r * 20, 158 + r * 24],
	roof: (f, i, j, r) => { const m = j % 5 === 4; return m ? [54, 34, 26] : [104 + r * 16, 62 + r * 10, 46]; },
};
function blocks(list, name) {
	const M = new L.Model(name, { TW: 512, D: 1 }); M.bone('w', null, [0, 0, 0]);
	const types = {}; const names = Object.keys(BLK); M.TH = 96; M.tex = Buffer.alloc(512 * 96 * 4); M.glow = Buffer.alloc(512 * 96 * 4);
	names.forEach((t, k) => { types[t] = {}; L.FACES.forEach((f, q) => { const u = k * 16, v = q * 16; types[t][f] = { u, v, w: 16, h: 16 }; for (let j = 0; j < 16; j++) for (let i = 0; i < 16; i++) { const c = BLK[t](f, i, j, L.hash3(i + k * 31, j, q)); const o = ((v + j) * 512 + u + i) * 4; if (!c) continue; M.tex[o] = Math.min(255, c[0]); M.tex[o + 1] = Math.min(255, c[1]); M.tex[o + 2] = Math.min(255, c[2]); M.tex[o + 3] = 255; if (t === 'glass') { M.glow[o] = 255; M.glow[o + 1] = 190; M.glow[o + 2] = 96; M.glow[o + 3] = 200; } } }); });
	for (const [x, y, z, t] of list) { const c = M.box('w', x * 16, y * 16, z * 16, x * 16 + 16, y * 16 + 16, z * 16 + 16, 'b'); c.uv = types[t]; }
	return { model: M, metal: 0 };
}
const floorModel = () => get('floor', () => { const M = new L.Model('floor', { TW: 16, D: 1 }); M.bone('w', null, [0, 0, 0]); M.TH = 16; M.tex = Buffer.alloc(1024, 255); for (let i = 0; i < 256; i++) { M.tex[i * 4] = 92; M.tex[i * 4 + 1] = 96; M.tex[i * 4 + 2] = 106; } M.glow = Buffer.alloc(1024); const c = M.box('w', -4000, -16, -4000, 4000, 0, 4000, 'b'); c.uv = {}; for (const f of L.FACES) c.uv[f] = { u: 0, v: 0, w: 16, h: 16 }; return M; });
const studio = (items, cam, o = {}) => Object.assign({ items: [...items, { model: floorModel(), metal: 0 }], cam, spp: 3, skyTop: [0.5, 0.54, 0.62], skyBot: [0.2, 0.21, 0.25], fog: { c: [0.2, 0.215, 0.25], k: 0.09, near: 13 }, bg: () => [0.2, 0.215, 0.25], sun: [-0.5, 0.75, -0.75], sunCol: [2.0, 1.92, 1.8], rim: [0.8, 0.3, 0.7], rimK: 0.5 }, o);
const orbit = (yaw, pitch, dist, look) => { const a = yaw * L.DEG, b = pitch * L.DEG; return { eye: [look[0] + Math.sin(a) * Math.cos(b) * dist, look[1] + Math.sin(b) * dist, look[2] - Math.cos(a) * Math.cos(b) * dist], look }; };

const SCENES = {
	view: ({ k, yaw }) => studio([it(S(k))], Object.assign(orbit(yaw, 7, 8.2, [0, 1.12, 0]), { fov: 21 })),
	helmet: ({ k }) => studio([it(S(k), { pose: Object.assign({}, STAND, { head: [0, 0, 0] }) })], Object.assign(orbit(-30, 7, 5, [0, 1.76, 0]), { fov: 13.5 })),
	detail: ({ k }) => { const [yaw, y, d, x] = { sentinel: [62, 1.05, 5.6, 0], wraith: [142, 0.85, 7, 0], leviathan: [128, 1.35, 6.4, 0], starbound: [150, 1.25, 6.6, 0], legion: [-160, 1.2, 7.4, 0] }[k]; return studio([it(S(k))], Object.assign(orbit(yaw, 14, d, [x, y, 0]), { fov: 16 })); },
	lineup: ({ ks, player }) => {
		const items = ks.map((k, i) => it(k.startsWith('mark') ? mark(k) : S(k), { pos: [(i + (player ? 1 : 0)) * 1.75, 0, 0], yaw: 0 }));
		if (player) items.unshift(it(folk('player'), { metal: 0, pos: [0, 0, 0] }));
		const n = items.length, w = (n - 1) * 1.75;
		return studio(items, { eye: [w / 2, 1.9, -(w / 2 + 1) / 0.42], look: [w / 2, n > 7 ? 1.05 : 1.15, 0], fov: 2 * Math.atan(0.42 / (n > 7 ? 4 : 2.2)) * 180 / Math.PI }, { fog: { c: [0.2, 0.215, 0.25], k: 0.05, near: (w / 2 + 1) / 0.42 + 2 } });
	},
};

// ---------------------------------------------------------------- sentry scenes
const face = (dx, dz) => Math.atan2(-dx, -dz) / L.DEG;
const rn = L.seeded(41);
const ground = (x0, x1, z0, z1, t, hole) => { const o = []; for (let x = x0; x < x1; x++) for (let z = z0; z < z1; z++) if (!hole || !hole(x, z)) o.push([x, -1, z, typeof t === 'function' ? t(x, z) : t]); return o; };
const tree = (x, y, z, h = 4) => { const o = []; for (let i = 0; i < h; i++) o.push([x, y + i, z, 'log']); for (let a = -2; a <= 2; a++) for (let b = -2; b <= 2; b++) for (let c = 0; c < 3; c++) if (Math.abs(a) + Math.abs(b) + c * 1.2 < 4 && (a || b || c > 0)) o.push([x + a, y + h - 1 + c, z + b, 'leaves']); return o; };
const mob = (k, x, z, yaw, o = {}) => it(folk(k), Object.assign({ metal: 0, pos: [x, 0, z], yaw, pose: k === 'player' ? STAND : { arm_r: [-86, 0, 4], arm_l: [-84, 0, -4], leg_r: [18, 0, 0], leg_l: [-18, 0, 0] } }, o));
const NIGHT = { skyTop: [0.13, 0.17, 0.32], skyBot: [0.05, 0.065, 0.12], sun: [-0.5, 0.7, -0.55], sunCol: [0.42, 0.5, 0.78], rimCol: [0.3, 0.45, 0.9], rimK: 0.35 };
const stars = (d, base) => { const u = Math.floor((Math.atan2(d[0], d[2]) + 4) * 90), v = Math.floor(d[1] * 90); const h = L.hash3(u, v, 5); return d[1] > 0.02 && h > 0.992 ? base.map(c => c + 0.5 * (h - 0.992) / 0.008) : base; };
Object.assign(SCENES, {
	sentry_sentinel: () => {
		const b = ground(-22, 24, -14, 26, 'grass');
		for (let x = 1; x < 8; x++) for (let y = 0; y < 4; y++) for (let z = 3; z < 9; z++) if (x === 1 || x === 7 || z === 3 || z === 8) { const corner = (x === 1 || x === 7) && (z === 3 || z === 8); if (z === 3 && x === 4 && y < 2) continue; b.push([x, y, z, corner ? 'log' : (y === 1 || y === 2) && (z === 3 && (x === 2 || x === 6) || (x === 1 && z === 5)) ? 'glass' : 'planks']); }
		for (let i = 0; i < 4; i++) for (let x = 0; x < 9; x++) { b.push([x, 4 + i, 2 + i, 'roof']); b.push([x, 4 + i, 9 - i, 'roof']); if (x === 1 || x === 7) for (let z = 3 + i; z < 9 - i; z++) b.push([x, 4 + i, z, 'planks']); }
		b.push(...tree(-9, 0, 9, 5), ...tree(13, 0, 13, 5), ...tree(-14, 0, 3, 4));
		const s = it(S('sentinel'), { pos: [-1.6, 0, -2.2], yaw: 18, pose: { arm_l: [-72, 0, 26], arm_r: [-14, 0, 14], leg_r: [10, 0, 5], leg_l: [-14, 0, -5], head: [0, 10, 0] } });
		const em = at(s, 'arm_l', [9, 16, 0]), c = [2, 0, 2.5], r = 9;
		return { items: [blocks(b, 'base'), s, mob('player', 1.4, 0.6, 24), mob('zombie', -9.0, -2.4, face(1, 0.35)), mob('zombie', -6.6, -4.9, face(1, 0.8), { pose: { arm_r: [-120, 0, 4], arm_l: [-70, 0, -4], leg_r: [-10, 0, 0] } }), mob('zombie', 5.8, -7.6, face(-0.4, 1)), mob('skeleton', -11.5, 2.2, face(1, 0), { pose: { arm_r: [-88, 0, 0], arm_l: [-88, 25, 0] } })],
			fx: [{ type: 'dome', c, r, col: [0.16, 0.5, 0.95], k: 0.55, cells: 13, hits: [[-6.0, 1.5, -1.6], [-4.4, 1.5, -3.6], [5.0, 1.3, -5.9]] }, { type: 'beam', a: em, b: [c[0], r - 0.1, c[2]], r: 0.05, r1: 0.4, col: [0.3, 0.75, 1.3], k: 0.4, core: 0.3 }, { type: 'ring', c: [c[0], 0.03, c[2]], r, w: 0.12, col: [0.3, 0.8, 1.4], k: 0.9 }, { type: 'glow', a: em, r: 0.4, col: [0.4, 0.8, 1.3], k: 0.8 }],
			lights: [{ p: [4.5, 2, 1.5], c: [1.5, 0.95, 0.42], q: 0.12 }, { p: em, c: [0.5, 0.9, 1.4], q: 0.4 }, { p: [2, 6, -3], c: [0.3, 0.6, 1.1], k: 2, q: 0.05 }],
			cam: { eye: [-6.2, 4.6, -15.5], look: [0.6, 2.35, 0], fov: 44 }, spp: 3, ...NIGHT, bg: d => stars(d, [0.035 + 0.05 * (1 - d[1]), 0.05 + 0.06 * (1 - d[1]), 0.12 + 0.1 * (1 - d[1])]), fog: { c: [0.06, 0.08, 0.17], k: 0.02, near: 18 }, exposure: 1.35 };
	},
	sentry_wraith: () => {
		const b = ground(-16, 20, -12, 22, (x, z) => z > 2 ? 'stone' : 'grass');
		for (let x = -4; x < 14; x++) for (let y = 0; y < 4; y++) { b.push([x, y, 2, 'brick']); if (y < 4) b.push([x, y, 11, 'brick']); } for (let z = 2; z < 12; z++) for (let y = 0; y < 4; y++) { b.push([-4, y, z, 'brick']); b.push([13, y, z, 'brick']); }
		for (let x = -4; x < 14; x += 2) b.push([x, 4, 2, 'brick']); for (let z = 4; z < 12; z += 2) b.push([-4, 4, z, 'brick']);
		b.push(...tree(-10, 0, 6, 5), ...tree(-8, 0, -1, 4), [-7, 0, -5, 'log'], [-6, 0, -5, 'log']);
		const s = it(S('wraith'), { pos: [-2.6, 2.9, -1.1], yaw: face(0.9, -0.42), alpha: 0.62, ghost: [0.35, 0.12, 0.8], pose: { root: [12, 0, 0], arm_r: [-34, 0, 14], arm_l: [-104, 0, 10], leg_r: [26, 0, 3], leg_l: [6, 0, -3], head: [6, -24, 0] } });
		const E = [mob('zombie', 0.4, 5.2, 200), mob('zombie', 3.0, 7.0, 150), mob('skeleton', 5.4, 4.8, 190, { pose: { arm_r: [-88, 0, 0], arm_l: [-88, 25, 0] } }), mob('zombie', 8.4, 6.0, 230)];
		const palm = at(s, 'arm_l', [6, 11.6, 0]);
		return { items: [blocks(b, 'fort'), s, ...E, mob('player', -6.2, -4.0, face(1, 0.7), { pose: { root: [14, 0, 0], arm_r: [-20, 0, 4], arm_l: [-20, 0, -4], leg_r: [-40, 0, 0], leg_l: [20, 0, 0] } })], marks: E, markCol: [0.85, 0.32, 1.7],
			fx: [{ type: 'ring', c: [palm[0], palm[1], palm[2]], n: [0.6, 0, 0.8], r: 0.6, w: 0.03, col: [0.6, 0.25, 1.2], k: 0.7 }, { type: 'ring', c: palm, n: [0.6, 0, 0.8], r: 1.2, w: 0.04, col: [0.6, 0.25, 1.2], k: 0.4 }, { type: 'ring', c: palm, n: [0.6, 0, 0.8], r: 2.0, w: 0.05, col: [0.6, 0.25, 1.2], k: 0.22 }, { type: 'glow', a: palm, r: 0.25, col: [0.7, 0.3, 1.3], k: 0.8 }],
			lights: [{ p: palm, c: [0.6, 0.3, 1.2], q: 0.5 }, { p: [4, 5, -4], c: [0.5, 0.6, 1.0], k: 2, q: 0.05 }], cam: { eye: [-1.4, 3.8, -13.6], look: [1.0, 2.35, 2], fov: 40 }, spp: 3, ...NIGHT, bg: d => stars(d, [0.03 + 0.04 * (1 - d[1]), 0.04 + 0.045 * (1 - d[1]), 0.1 + 0.08 * (1 - d[1])]), fog: { c: [0.05, 0.06, 0.13], k: 0.02, near: 18 }, exposure: 1.5 };
	},
	sentry_leviathan: () => {
		const h = (x, z) => Math.floor(L.vnoise(x * 0.16, 3, z * 0.16) * 3); const b = []; for (let x = -18; x < 20; x++) for (let z = -8; z < 26; z++) { const y = h(x, z); b.push([x, y - 1, z, 'sand']); if (y > 0) b.push([x, y - 2, z, 'sand']); if (L.hash3(x, 9, z) > 0.94 && z > 3) for (let i = 0; i < 3 + (L.hash3(x, 2, z) * 4 | 0); i++) b.push([x, y + i, z, 'kelp']); }
		for (const [x, z] of [[9, 9], [10, 9], [9, 10], [-9, 12], [-10, 12], [-10, 13]]) for (let i = 0; i < 4 + (x & 1); i++) b.push([x, i, z, 'stone']);
		const s = it(S('leviathan'), { pos: [-0.6, 3.9, 1.0], yaw: -62, pose: { root: [118, 0, 0], arm_r: [-20, 0, 10], arm_l: [150, 0, -6], leg_r: [10, 0, 3], leg_l: [-10, 0, -3], head: [-52, 0, 0] } });
		const g = at(s, 'arm_l', [6, 12, 0]);
		const D = it(folk('drowned'), { metal: 0, pos: [g[0] + 0.1, g[1] - 0.35, g[2] + 0.1], yaw: 30, pose: { root: [0, 0, 10], arm_r: [-160, 0, 20], arm_l: [-150, 0, -26], leg_l: [16, 0, 0], head: [-14, 0, 0] } });
		const bub = []; const q = L.seeded(9); for (let i = 0; i < 46; i++) { const t = q(); bub.push({ type: 'glow', a: [s.pos[0] - 1.2 + (q() - 0.5) * 3.2 * (0.4 + t), 3.5 + t * 6, 1.3 + (q() - 0.5) * 2], r: 0.035 + q() * 0.06, col: [0.35, 0.75, 0.85], k: 0.5, core: 0.4, bloom: 0.15 }); }
		const boat = blocks([[-1, 0, 0, 'planks'], [0, 0, 0, 'planks'], [1, 0, 0, 'planks'], [-2, 0.6, 0, 'planks'], [2, 0.6, 0, 'planks']], 'boat'); boat.pos = [3.4, 9.6, 6]; boat.scale = 1 / 22;
		return { items: [blocks(b, 'sea'), s, D, boat, mob('zombie', 5.6, 8.0, 40, { pos: [6.2, 3.2, 6.5], pose: { root: [-20, 0, 24], arm_r: [-150, 0, 20], arm_l: [-140, 0, -30], leg_r: [20, 0, 0] } })],
			fx: [...bub, ...[1.6, 3.2, 5.2].map((r, i) => ({ type: 'ring', c: [s.pos[0], 4.9, 1.0], n: [0.15, 1, 0.1], r, w: 0.05 + i * 0.03, col: [0.2, 0.95, 0.8], k: 0.55 - i * 0.14 })), ...[-6, -2, 3, 8].map((x, i) => ({ type: 'beam', a: [x, 11, 9 + i], b: [x + 3, -1, 6 + i], r: 0.5, r1: 1.3, col: [0.12, 0.34, 0.4], k: 0.28, core: 0, bloom: 0 }))],
			lights: [{ p: at(s, 'head', [0, 28, -9]), c: [0.6, 1.4, 1.2], q: 0.25 }, { p: [-3, 6, -5], c: [0.6, 1.1, 1.2], k: 2.2, q: 0.05 }], cam: { eye: [-3.0, 3.5, -8.6], look: [0.4, 4.4, 2], fov: 50 }, spp: 3,
			skyTop: [0.3, 0.72, 0.82], skyBot: [0.05, 0.16, 0.22], sun: [-0.2, 0.95, -0.35], sunCol: [0.8, 1.35, 1.35], rimCol: [0.2, 0.8, 0.8], rimK: 0.4, soft: 0.25, bg: d => { const t = Math.max(0, Math.min(1, d[1] * 1.7 + 0.35)); return [0.012 + 0.13 * t * t, 0.09 + 0.42 * t * t, 0.15 + 0.46 * t * t]; }, fog: { c: [0.02, 0.17, 0.24], k: 0.045, near: 8 }, exposure: 1.2 };
	},
	sentry_starbound: () => {
		const h = (x, z) => Math.floor(L.vnoise(x * 0.07 + 5, 1, z * 0.07) * 7) - 2; const lvl = 0; const b = [];
		for (let x = -34; x < 44; x++) for (let z = -14; z < 62; z++) { const y = h(x, z); if (y < lvl) b.push([x, lvl - 1, z, y < lvl - 0 && y <= -1 ? 'water' : 'sand']); else { b.push([x, y, z, y === 0 ? 'sand' : 'grass']); if (h(x - 1, z) < y - 1 || h(x, z - 1) < y - 1) b.push([x, y - 1, z, 'grass']); if (y > 0 && L.hash3(x, 7, z) > 0.985) b.push(...tree(x, y + 1, z, 4)); } }
		const tx = 7.5, tz = 17.5, ty = h(7, 17) + 1;
		const s = it(S('starbound'), { pos: [-2.2, 26.4, -1.5], yaw: face(-0.25, -0.9), pose: { root: [16, 0, 0], arm_r: [-10, 0, 26], arm_l: [-34, 0, -42], leg_r: [14, 0, 4], leg_l: [26, 0, -4], head: [16, 26, 0] } });
		const palm = at(s, 'arm_l', [6, 11.4, 0]), hit = [tx, ty, tz], px = 2, pz = 14;
		return { items: [blocks(b, 'land'), s, mob('zombie', tx, tz, 200, { pos: hit }), mob('player', 0, 0, face(1, 0.5), { pos: [px + 0.5, h(px, pz) + 1, pz + 0.5], pose: { arm_r: [-88, 0, 0], arm_l: [0, 0, -4] } })],
			fx: [{ type: 'beam', a: palm, b: hit, r: 0.1, r1: 0.62, col: [0.3, 0.8, 1.5], k: 0.95, core: 1.2 }, { type: 'glow', a: palm, r: 0.42, col: [0.4, 0.9, 1.5], k: 1 }, { type: 'glow', a: hit, r: 2.2, col: [0.4, 0.9, 1.5], k: 0.8 }, ...[2.2, 3.4].map(r => ({ type: 'ring', c: [hit[0], hit[1] + 0.08, hit[2]], r, w: 0.12, col: [0.4, 0.95, 1.6], k: 0.8 }))],
			lights: [{ p: [hit[0], hit[1] + 2, hit[2] - 0.5], c: [0.6, 1.2, 2], k: 4, q: 0.06 }, { p: palm, c: [0.5, 0.9, 1.3], q: 0.6 }], cam: { eye: [-4.6, 29.4, -8.2], look: [1.1, 22.6, 3], fov: 46 }, spp: 3,
			skyTop: [0.42, 0.5, 0.78], skyBot: [0.16, 0.18, 0.26], sun: [-0.62, 0.55, -0.55], sunCol: [1.9, 1.35, 0.95], rimCol: [0.5, 0.6, 1], fog: { c: [0.3, 0.3, 0.46], k: 0.012, near: 26 }, bg: d => stars(d, [0.3 - 0.25 * Math.max(0, d[1]), 0.3 - 0.22 * Math.max(0, d[1]), 0.46]), exposure: 1.05 };
	},
	sentry_legion: () => {
		const b = ground(-24, 24, -14, 34, 'grass'); b.push(...tree(-13, 0, 14, 5), ...tree(12, 0, 16, 5), ...tree(3, 0, 22, 6), ...tree(-6, 0, 24, 5)); for (const [x, z, n] of [[-10, 8, 2], [-9, 8, 1], [10, 9, 3], [11, 9, 1], [10, 10, 1]]) for (let y = 0; y < n; y++) b.push([x, y, z, 'brick']);
		const aim = (o, hand, t) => { const sh = [(hand === 'arm_r' ? -1 : 1) * 5, 22, 0]; const p = at(o, 'body', sh); return p; };
		const pose = (r, l, ex = {}) => Object.assign({ arm_r: r, arm_l: l, leg_r: [0, 0, 4], leg_l: [0, 0, -4] }, ex);
		const lead = it(S('legion'), { pos: [0, 0, 0], yaw: 8, pose: pose([-92, 0, 0], [12, 0, -20], { head: [0, 0, 0] }) });
		const A = it(mark('mark_6'), { pos: [-3.9, 1.5, 1.6], yaw: face(0.05, -1), pose: pose([-84, 0, 0], [8, 0, -14], { leg_r: [12, 0, 4], leg_l: [22, 0, -4] }) });
		const B = it(mark('mark_9'), { pos: [3.7, 1.9, 2.2], yaw: face(-0.12, -1), pose: pose([8, 0, 14], [-80, 0, 0], { leg_r: [22, 0, 4], leg_l: [12, 0, -4] }) });
		const C = it(S('sentinel'), { pos: [2.1, 0, -0.4], yaw: -6, pose: pose([-10, 0, 10], [-62, 0, 24]) });
		const Z = [mob('zombie', -3.9, -5.6, face(0.2, 1)), mob('zombie', -0.9, -6.4, face(0, 1)), mob('skeleton', 3.3, -5.4, face(-0.1, 1)), mob('zombie', 5.6, -3.8, face(-0.8, 1))];
		const pr = at(lead, 'arm_r', [-6, 11.6, 0]), pa = at(A, 'arm_r', [-6, 11.6, 0]), pb = at(B, 'arm_l', [6, 11.6, 0]); const org = at(lead, 'body', [0, 26.5, 5]);
		const link = [A, B, C].flatMap(o => { const e = at(o, 'body', [0, 20.5, -2.6]); return [{ type: 'beam', a: org, b: e, r: 0.025, col: [1.5, 1.05, 0.35], k: 0.55, core: 0.15, bloom: 0.3 }]; });
		const rep = (a, z, col) => [{ type: 'beam', a, b: [z.pos[0], 1.25, z.pos[2] + 0.2], r: 0.07, col, k: 1, core: 1.2 }, { type: 'glow', a: [z.pos[0], 1.25, z.pos[2] + 0.2], r: 0.5, col, k: 0.9 }, { type: 'glow', a, r: 0.3, col, k: 0.9 }];
		return { items: [blocks(b, 'field'), lead, A, B, C, ...Z], fx: [...link, ...rep(pr, Z[1], [0.5, 1.0, 1.5]), ...rep(pa, Z[0], [0.5, 1.0, 1.5]), ...rep(pb, Z[2], [1.6, 0.35, 0.42]), ...[[0, 0, 1.15], [2.1, -0.4, 0.8], [-3.9, 1.6, 0.8], [3.7, 2.2, 0.8]].map(([x, z, r]) => ({ type: 'ring', c: [x, 0.03, z], r, w: 0.05, col: [1.5, 1.05, 0.35], k: 0.9 }))],
			lights: [{ p: [0, 1.4, -5.6], c: [0.5, 1, 1.5], q: 0.3 }, { p: [-2, 5, -9], c: [1.2, 0.95, 0.75], k: 2.4, q: 0.03 }], cam: { eye: [-3.4, 3.3, -13.2], look: [0.1, 1.85, 0.4], fov: 38 }, spp: 3,
			skyTop: [0.62, 0.5, 0.56], skyBot: [0.24, 0.2, 0.22], sun: [-0.75, 0.5, -0.45], sunCol: [2.2, 1.5, 0.95], rimCol: [1, 0.6, 0.4], bg: d => { const t = Math.max(0, Math.min(1, d[1] * 2.4)); return [0.85 - 0.6 * t, 0.42 - 0.2 * t, 0.26 + 0.1 * t]; }, fog: { c: [0.62, 0.34, 0.26], k: 0.014, near: 20 }, exposure: 1.0 };
	},
});
module.exports = { build: (n, a) => SCENES[n](a || {}), SCENES, S, it, folk, blocks, mark, STAND, orbit, at };
