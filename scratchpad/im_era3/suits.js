// Iron Man Era III (Sentry Age) concept suits: original art, painted here (no skin was copied).
// A suit = the vanilla player boxes skin-tight (128x128-class density, 2 texels per model pixel) + thin raised plates + a few fins.
// Every face is an ASCII panel map: a letter = a metal, lower case = its dark tone, '.' = under-suit, 0-2 = lights.
'use strict';
const L = require('../lib_concept_models.js');
const { Model, clamp, mix } = L;
const D = 2;
const ramp = s => t => { t = clamp(t, 0, 1) * (s.length - 1); const i = Math.min(s.length - 2, Math.floor(t)); return mix(s[i], s[i + 1], t - i); };
const R = {
	cobalt: ramp([[126, 176, 246], [58, 112, 214], [32, 74, 172], [20, 48, 124], [12, 28, 78]]),
	silver: ramp([[250, 252, 255], [208, 216, 226], [164, 174, 188], [112, 122, 138], [70, 78, 92]]),
	brass: ramp([[255, 236, 170], [236, 190, 92], [198, 146, 54], [142, 98, 32], [88, 58, 18]]),
	gun: ramp([[104, 112, 126], [70, 76, 88], [46, 50, 60], [30, 33, 41], [18, 20, 26]]),
	black: ramp([[86, 88, 100], [52, 53, 63], [33, 34, 42], [21, 21, 28], [12, 12, 17]]),
	ash: ramp([[226, 226, 236], [180, 180, 194], [138, 138, 154], [96, 96, 112], [62, 62, 76]]),
	teal: ramp([[112, 232, 214], [36, 172, 160], [16, 124, 122], [10, 84, 90], [6, 50, 60]]),
	copper: ramp([[255, 206, 160], [226, 142, 88], [184, 100, 54], [130, 66, 34], [80, 38, 20]]),
	abyss: ramp([[64, 96, 116], [38, 62, 80], [24, 42, 58], [15, 28, 40], [8, 17, 26]]),
	white: ramp([[255, 255, 255], [240, 243, 248], [214, 220, 230], [166, 174, 190], [116, 124, 142]]),
	gold: ramp([[255, 244, 178], [252, 208, 92], [222, 164, 44], [164, 112, 24], [104, 66, 12]]),
	orange: ramp([[255, 200, 130], [252, 146, 50], [220, 106, 22], [158, 70, 12], [100, 42, 8]]),
	cell: ramp([[96, 130, 230], [46, 70, 170], [28, 42, 112], [18, 26, 74], [10, 14, 46]]),
	purple: ramp([[190, 130, 246], [124, 60, 200], [86, 34, 152], [56, 20, 106], [32, 10, 66]]),
	wine: ramp([[226, 74, 72], [166, 22, 32], [118, 10, 22], [76, 5, 15], [42, 2, 9]]),
	crimson: ramp([[250, 110, 96], [206, 34, 36], [156, 16, 24], [106, 8, 18], [62, 4, 12]]),
};
const hash = L.hash3;

// -------------------------------------------------------------------------------- painted faces
function art(rows, w, h, mats, seed, half) {
	const g = []; for (const r of rows) { const m = /^(\d+):(.*)$/.exec(r); if (m) for (let i = 0; i < +m[1]; i++) g.push(m[2]); else g.push(r); }
	if (g.length !== h) throw new Error(`art ${seed}: ${g.length} rows, wanted ${h}: ${rows[0]}`);
	const G = g.map(r => { if (half) r = r + [...r].reverse().join(''); if (r.length !== w) throw new Error(`art ${seed}: row "${r}" is ${r.length} wide, wanted ${w}`); return r; });
	const at = (x, y) => (y < 0 || x < 0 || y >= h || x >= w) ? null : G[y][x];
	const col = [], glow = [];
	for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
		const ch = G[y][x], li = mats.lights[ch];
		if (li) { const edge = [[1, 0], [-1, 0], [0, 1], [0, -1]].some(([a, b]) => at(x + a, y + b) !== ch); glow.push(edge ? li : mix(li, [255, 255, 255], 0.55)); col.push(li); continue; }
		glow.push(null);
		const up = ch.toUpperCase(), m = mats[ch === '.' ? 'under' : up]; if (!m) throw new Error('no material ' + ch);
		const lower = ch !== up && ch !== '.';
		const df = (a, b) => { const o = at(x + a, y + b); return o !== null && o !== ch; };
		let t = (lower ? 0.66 : 0.36) + (y / h - 0.5) * 0.14 + (hash(x, y, seed) - 0.5) * 0.07;
		if (ch === '.') t = 0.5 + (y % 2 ? 0.12 : 0) + (hash(x, y, seed) - 0.5) * 0.1;
		else { if (df(0, -1)) t -= 0.24; if (df(-1, 0)) t -= 0.08; if (df(0, 1)) t += 0.24; if (df(1, 0)) t += 0.1; }
		col.push(m(t));
	}
	return { w, h, col, glow };
}
const get = (a, x, y) => { x = clamp(Math.floor(x), 0, a.w - 1); y = clamp(Math.floor(y), 0, a.h - 1); const i = y * a.w + x; return [a.col[i], a.glow[i]]; };

const BOX = { head: [-4, 24, -4, 4, 32, 4], body: [-4, 12, -2, 4, 24, 2], arm_r: [-8, 12, -2, -4, 24, 2], arm_l: [4, 12, -2, 8, 24, 2], leg_r: [-4, 0, -2, 0, 12, 2], leg_l: [0, 0, -2, 4, 12, 2] };
const BONES = [['root', null, [0, 12, 0]], ['body', 'root', [0, 12, 0]], ['head', 'body', [0, 24, 0]], ['arm_r', 'body', [-5, 22, 0]], ['arm_l', 'body', [5, 22, 0]], ['leg_r', 'root', [-1.9, 12, 0]], ['leg_l', 'root', [1.9, 12, 0]]];
const SZ = { head: { n: [16, 16], s: [16, 16], u: [16, 16] }, body: { n: [16, 24], s: [8, 24], u: [16, 8] }, limb: { n: [8, 24], s: [8, 24], u: [8, 8] } };

// spec: { mats, head:{front,side,back,top}, body:{front,back,side}, arm:{front,back,outer,inner,palm}, leg:{...,sole}, raise:[...], fins(M,h) }
function suit(name, spec) {
	const M = new Model(name, { TW: 256, D });
	for (const [b, p, v] of BONES) M.bone(b, p, v);
	const mats = spec.mats, A = {}; let seed = 1;
	const mk = (rows, [w, h], half) => art(rows, w, h, mats, seed++, half);
	const H = spec.head, B = spec.body, Ar = spec.arm, Le = spec.leg;
	A.head = { north: mk(H.front, [16, 16], true), south: mk(H.back, [16, 16], true), side: mk(H.side, [16, 16]), up: mk(H.top, [16, 16], true), down: mk(['16:....' + '....'], [16, 16], true) };
	A.body = { north: mk(B.front, [16, 24], true), south: mk(B.back, [16, 24], true), side: mk(B.side, [8, 24]), up: mk(['8:pppp....'], [16, 8], true), down: mk(['8:........'], [16, 8], true) };
	for (const [k, S] of [['arm', Ar], ['leg', Le]]) A[k] = { north: mk(S.front, [8, 24]), south: mk(S.back, [8, 24]), outer: mk(S.outer, [8, 24]), inner: mk(S.inner || S.back, [8, 24]), up: mk(['8:PPPPPPPP'], [8, 8]), down: mk(S.end, [8, 8]) };
	// which art (and is it mirrored) a face of a bone's box shows
	const pick = (bone, f) => {
		if (bone === 'head' || bone === 'body') { const a = A[bone]; return f === 'west' ? [a.side, false] : f === 'east' ? [a.side, true] : [a[f], false]; }
		const a = A[bone.slice(0, 3)], left = bone.endsWith('_l');
		if (f === 'west') return [left ? a.inner : a.outer, left]; if (f === 'east') return [left ? a.outer : a.inner, true && left || !left];
		return [a[f], left];
	};
	const texelOf = (bone, f, p) => { // rest-space point -> texel of the bone's own face f
		const [x0, y0, z0, x1, y1, z1] = BOX[bone];
		const u = { north: p[0] - x0, south: x1 - p[0], east: p[2] - z0, west: z1 - p[2], up: x1 - p[0], down: x1 - p[0] }[f];
		const v = f === 'up' ? p[2] - z0 : f === 'down' ? z1 - p[2] : y1 - p[1];
		return [u * 2, v * 2];
	};
	const sample = (bone, f, tx, ty) => { const [a, mir] = pick(bone, f); return get(a, mir ? a.w - 1 - Math.floor(tx) : tx, ty); };
	const G = 0.06;
	for (const b of Object.keys(BOX)) { const [x0, y0, z0, x1, y1, z1] = BOX[b]; const g = b === 'head' ? 0.1 : b === 'body' ? 0.08 : G; const lx = b === 'leg_r' ? 0 : g, hx = b === 'leg_l' ? 0 : g; M.box(b, x0 - (b === 'leg_l' ? 0 : lx), y0 - (b.startsWith('leg') ? 0 : g * 0.4), z0 - g, x1 + (b === 'leg_r' ? 0 : hx), y1 + g * 0.5, z1 + g, 'base'); }
	// raise a texel rectangle of a painted face into a thin plate; limbs get both sides
	const raise = (part, f, x0, y0, x1, y1, h, opt = {}) => {
		const bones = part === 'arm' || part === 'leg' ? (opt.only ? [part + '_' + opt.only] : [part + '_r', part + '_l']) : [part];
		for (const b of bones) {
			const left = b.endsWith('_l'); const both = (part === 'head' || part === 'body') && (f === 'side');
			const fs = f === 'side' ? ['west', 'east'] : f === 'outer' ? [left ? 'east' : 'west'] : f === 'inner' ? [left ? 'west' : 'east'] : [f];
			for (const ff of fs) {
				const w = pick(b, ff)[0].w; const mir = left || (both && ff === 'east');
				const a = mir ? w - x1 : x0, c = mir ? w - x0 : x1;
				const [X0, Y0, Z0, X1, Y1, Z1] = BOX[b]; const U = a / 2, V = c / 2, T = y0 / 2, S = y1 / 2, k = 0.05;
				let q;
				if (ff === 'north') q = [X0 + U, Y1 - S, Z0 - h, X0 + V, Y1 - T, Z0 + k]; else if (ff === 'south') q = [X1 - V, Y1 - S, Z1 - k, X1 - U, Y1 - T, Z1 + h];
				else if (ff === 'west') q = [X0 - h, Y1 - S, Z1 - V, X0 + k, Y1 - T, Z1 - U]; else if (ff === 'east') q = [X1 - k, Y1 - S, Z0 + U, X1 + h, Y1 - T, Z0 + V];
				else q = [X1 - V, Y1 - k, Z0 + T, X1 - U, Y1 + h, Z0 + S];
				M.box(b, ...q, 'raise', { tag: { b, f: ff, r: [a, y0, c, y1] } });
			}
		}
	};
	for (const r of spec.raise || []) raise(...r);
	// free plates: mat = letter; opts.rot / pivot / glow {face:[x0,y0,x1,y1]} / art rows on the big face
	const fin = (bone, box, mat, o = {}) => M.box(bone, ...box, 'fin', { rot: o.rot || null, pivot: o.pivot || (o.rot ? [(box[0] + box[3]) / 2, (box[1] + box[4]) / 2, (box[2] + box[5]) / 2] : null), tag: { mat, o, a: o.art ? art(o.art.rows, o.art.w, o.art.h, mats, seed++, o.art.half) : null } });
	const pair = (bone, box, mat, o = {}) => { // right side given, mirrored to the left
		const bl = bone.endsWith('_r') ? bone.slice(0, -2) + '_l' : bone;
		fin(bone, box, mat, o);
		fin(bl, [-box[3], box[1], box[2], -box[0], box[4], box[5]], mat, Object.assign({}, o, o.rot ? { rot: [o.rot[0], -(o.rot[1] || 0), -(o.rot[2] || 0)] } : {}, o.pivot ? { pivot: [-o.pivot[0], o.pivot[1], o.pivot[2]] } : {}, { mir: true }));
	};
	if (spec.fins) spec.fins(fin, pair);
	M.paint((c, f, s, t, p, n) => {
		if (c.mat === 'base') { const [a] = pick(c.bone, f); const [col, g] = sample(c.bone, f, s * a.w, t * a.h); return [col, 255, g]; }
		if (c.mat === 'raise') {
			const { b, f: ff, r } = c.tag; let [x, y] = texelOf(b, ff, p);
			x = clamp(x, r[0] + 0.01, r[2] - 0.01); y = clamp(y, r[1] + 0.01, r[3] - 0.01);
			const [col, g] = sample(b, ff, x, y);
			if (f === ff) return [col, 255, g];
			return [L.mul(col, f === 'up' ? 1.12 : f === 'down' ? 0.55 : 0.78), 255, null];
		}
		const { mat, o, a } = c.tag;
		if (a && (!o.art.faces || o.art.faces.includes(f))) { let x = s * a.w; if ((f === 'east' || f === 'south') !== !!o.art.flip) x = a.w - 0.001 - x; const [col, g] = get(a, x, t * a.h); return [col, 255, g]; }
		if (mats.lights[mat]) return [mats.lights[mat], 255, mix(mats.lights[mat], [255, 255, 255], 0.35)];
		const m = mats[mat.toUpperCase()]; let k = (mat === mat.toUpperCase() ? 0.36 : 0.66) + (t - 0.5) * 0.18 + (hash(n.i + (c.from[0] * 7 | 0), n.j, c.from[1] * 9 | 0) - 0.5) * 0.07;
		if (n.h > 2) { if (n.j === 0) k -= 0.24; if (n.j === n.h - 1) k += 0.22; } if (n.w > 2) { if (n.i === 0) k -= 0.08; if (n.i === n.w - 1) k += 0.1; }
		return [m(k), 255, null];
	});
	return M;
}

module.exports = { suit, art, R, ramp, BONES, BOX, D };
