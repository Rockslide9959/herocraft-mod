// Shaped-block meshes for the Hulkbuster V2: every piece is a grid of points (rows bottom -> top, columns round the piece) that becomes
// 4-corner faces, with an optional inside wall and rims, so plates can taper and curve without gaps. json space: +Y up, faces -Z, right = -X.
'use strict';
const L = require('../../lib_concept_models.js'), { encodePng, hash3, vnoise, fbm, clamp, mix, mul } = L;
const sub = (a, b) => [a[0] - b[0], a[1] - b[1], a[2] - b[2]], add = (a, b) => [a[0] + b[0], a[1] + b[1], a[2] + b[2]], sc = (a, k) => [a[0] * k, a[1] * k, a[2] * k], dot = (a, b) => a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
const cross = (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]], len = v => Math.hypot(v[0], v[1], v[2]), norm = v => { const l = len(v) || 1; return sc(v, 1 / l); };
const mid = (...p) => sc(p.reduce(add), 1 / p.length);
class Mesh {
	constructor(name, D = 2) { this.name = name; this.D = D; this.bones = []; this.B = {}; this.quads = []; this.gid = 0; }
	bone(name, parent, pivot) { const b = { name, parent, pivot, rot: [0, 0, 0] }; this.bones.push(b); this.B[name] = b; return b; }
	// q: points in order round the face (a,b = lower edge, c,d = upper edge). out = a point inside the piece (the face looks away from it)
	quad(bone, p, mat, o = {}) {
		if (!this.B[bone]) throw new Error('no bone ' + bone); let n = cross(sub(p[1], p[0]), sub(p[3], p[0])); if (len(n) < 1e-6) n = cross(sub(p[2], p[1]), sub(p[3], p[1])); if (len(n) < 1e-7) return null; n = norm(n);
		const c = mid(...p); let e = o.e || [0, 0, 0, 0]; if (o.from && dot(n, sub(c, o.from)) < 0 || o.dir && dot(n, o.dir) < 0) { p = [p[1], p[0], p[3], p[2]]; n = sc(n, -1); e = [e[0], e[3], e[2], e[1]]; }
		const q = { bone, p, n, mat, e, g: o.g == null ? ++this.gid : o.g, D: o.D || this.D, vn: null, tag: o.tag || '' }; this.quads.push(q); return q;
	}
	// rows[j][i]; o: mat(i,j)|name, closed (columns wrap), axis (row j -> inner point), t = wall thickness (adds an inside + rims), inner material
	grid(bone, rows, o) {
		const J = rows.length - 1, n = rows[0].length, I = o.closed ? n : n - 1, at = (j, i) => rows[j][((i % n) + n) % n], matOf = (i, j) => typeof o.mat === 'function' ? o.mat(i, j) : o.mat, g = ++this.gid;
		const axis = j => o.axis ? o.axis(j) : mid(...rows[j]), ex = (i, j) => (o.closed || i >= 0 && i < I) && j >= 0 && j < J ? matOf(((i % I) + I) % I, j) : null;
		const cut = (i, r) => o.cuts && o.cuts.some(c => ((c[0] - i) % n + n) % n === 0 && r >= c[1] && r < c[2]) ? 1 : 0; // cuts: [column edge, from row, to row]
		const edge = (m, i, j) => { const k = ex(i, j); return k === m ? 0 : k == null ? 2 : 1; };
		const N = rows.map((r, j) => r.map((_, i) => { let s = [0, 0, 0]; const w = k => o.closed ? k : Math.max(0, Math.min(n - 1, k)), a = at(j, w(i - 1)), b = at(j, w(i + 1)), c = at(Math.max(0, j - 1), i), d = at(Math.min(J, j + 1), i); s = norm(cross(sub(b, a), sub(d, c))); if (dot(s, sub(at(j, i), axis(j))) < 0) s = sc(s, -1); return s; }));
		const inn = o.t ? rows.map((r, j) => r.map((p, i) => sub(p, sc(N[j][i], o.t)))) : null, ia = (j, i) => inn[j][((i % n) + n) % n];
		for (let j = 0; j < J; j++) for (let i = 0; i < I; i++) {
			const m = matOf(i, j); if (!m) continue; const from = mid(axis(j), axis(j + 1)), P = [at(j, i), at(j, i + 1), at(j + 1, i + 1), at(j + 1, i)];
			this.quad(bone, P, m, { from, g, D: o.D, e: [edge(m, i, j - 1), edge(m, i + 1, j) || cut(i + 1, j), edge(m, i, j + 1), edge(m, i - 1, j) || cut(i, j)], tag: o.tag });
			if (!o.t) continue; const Q = [ia(j, i), ia(j, i + 1), ia(j + 1, i + 1), ia(j + 1, i)], im = o.inner || 'dark', c = mid(...P);
			if (o.inner !== null) this.quad(bone, Q, im, { dir: sub(from, c), g: g + 0.5, D: o.D && Math.min(o.D, 2) });
			const rm = o.rim || m, rim = (a, b, a2, b2) => this.quad(bone, [a, b, b2, a2], rm, { from: mid(...P, ...Q), D: o.D, e: [0, 0, 0, 0] });
			if (ex(i, j - 1) == null) rim(P[0], P[1], Q[0], Q[1]); if (ex(i, j + 1) == null) rim(P[3], P[2], Q[3], Q[2]); if (ex(i - 1, j) == null) rim(P[0], P[3], Q[0], Q[3]); if (ex(i + 1, j) == null) rim(P[1], P[2], Q[1], Q[2]);
		}
		return rows;
	}
	// a flat (or domed by h along dir) lid on a closed ring
	cap(bone, ring, mat, dir, o = {}) { const n = ring.length, h = n / 2; for (let i = 0; i < h - 1; i++) { const a = ring[i], b = ring[i + 1], c = ring[n - 2 - i], d = ring[n - 1 - i]; this.quad(bone, [a, b, c, d], mat, { dir, D: o.D, g: ++this.gid, e: [i === 0 ? 2 : 0, 0, 0, 0] }); } }
	mirror(fn) { // run fn once, then copy what it made to the other side (bones ending _l -> _r)
		const a = this.quads.length; fn(); const k = this.quads.length, G = 100000; for (let i = a; i < k; i++) { const q = this.quads[i], f = v => [-v[0], v[1], v[2]]; this.quads.push(Object.assign({}, q, { bone: q.bone.endsWith('_l') ? q.bone.slice(0, -2) + '_r' : q.bone, p: [q.p[1], q.p[0], q.p[3], q.p[2]].map(f), n: f(q.n), e: [q.e[0], q.e[3], q.e[2], q.e[1]], g: q.g + G })); }
	}
	// smooth normals inside one grid where the turn is under the crease angle
	normals(crease = 52) { const by = {}, key = (q, p) => q.g + '|' + p.map(v => Math.round(v * 50)).join(); for (const q of this.quads) q.p.forEach(p => (by[key(q, p)] = by[key(q, p)] || []).push(q)); const cc = Math.cos(crease * Math.PI / 180); for (const q of this.quads) q.vn = q.p.map(p => norm(by[key(q, p)].filter(r => dot(r.n, q.n) > cc).reduce((s, r) => add(s, r.n), [0, 0, 0]))); }
	layout(TW) {
		this.TW = TW; for (const q of this.quads) { const [a, b, c, d] = q.p; q.wpx = Math.max(len(sub(b, a)), len(sub(c, d))); q.hpx = Math.max(len(sub(d, a)), len(sub(c, b))); q.w = Math.max(1, Math.round(q.wpx * q.D)); q.h = Math.max(1, Math.round(q.hpx * q.D)); }
		let x = 0, y = 0, H = 0; for (const q of [...this.quads].sort((a, b) => b.h - a.h || b.w - a.w)) { if (x + q.w > TW) { x = 0; y += H; H = 0; } q.u = x; q.v = y; x += q.w; H = Math.max(H, q.h); } this.TH = Math.ceil((y + H) / 16) * 16;
	}
	at(q, s, t) { const [a, b, c, d] = q.p, lo = add(sc(a, 1 - s), sc(b, s)), hi = add(sc(d, 1 - s), sc(c, s)); return add(sc(hi, 1 - t), sc(lo, t)); } // t = 0 at the top
	nat(q, s, t) { const [a, b, c, d] = q.vn, lo = add(sc(a, 1 - s), sc(b, s)), hi = add(sc(d, 1 - s), sc(c, s)); return norm(add(sc(hi, 1 - t), sc(lo, t))); }
	paint(shade) {
		const { TW, TH } = this; this.tex = Buffer.alloc(TW * TH * 4); this.glow = Buffer.alloc(TW * TH * 4);
		for (const q of this.quads) for (let y = 0; y < q.h; y++) for (let x = 0; x < q.w; x++) { const s = (x + 0.5) / q.w, t = (y + 0.5) / q.h, r = shade(q, this.at(q, s, t), this.nat(q, s, t), { s, t, x, y, d: [(1 - t) * q.hpx, (1 - s) * q.wpx, t * q.hpx, s * q.wpx] }); const i = ((q.v + y) * TW + q.u + x) * 4; for (let k = 0; k < 3; k++) this.tex[i + k] = clamp(Math.round(r.c[k])); this.tex[i + 3] = 255; if (r.g) { for (let k = 0; k < 3; k++) this.glow[i + k] = clamp(Math.round(r.g[k])); this.glow[i + 3] = 255; } }
	}
	world(pose = {}) { // pose[b] = { p, r, s, hide }
		const W = {}, hid = {}; for (const b of this.bones) { const q = pose[b.name] || {}, m = L.rotJ(q.r || [0, 0, 0]), S = q.s || [1, 1, 1], M = m.map(r => r.map((v, k) => v * S[k])), mp = L.mv3(M, b.pivot), o = q.p || [0, 0, 0]; const l = L.aff(M, [0, 1, 2].map(i => b.pivot[i] + o[i] - mp[i])); W[b.name] = b.parent ? L.affMul(W[b.parent], l) : l; hid[b.name] = q.hide || b.parent && hid[b.parent]; } this.hid = hid; return W;
	}
	// posed faces for the rasteriser
	faces(pose, hide) { const W = this.world(pose), H = this.hid, o = []; for (const q of this.quads) { if (H[q.bone] || hide && hide(q)) continue; const a = W[q.bone]; o.push({ p: q.p.map(p => L.affApply(a, p)), n: q.vn.map(n => norm(L.mv3(a.m, n))), uv: [[q.u, q.v + q.h], [q.u + q.w, q.v + q.h], [q.u + q.w, q.v], [q.u, q.v]], M: this }); } return o; }
}
// a box-pixel model (Model of lib_concept_models, or the game's) as faces
const FN = { north: [0, 0, -1], south: [0, 0, 1], east: [1, 0, 0], west: [-1, 0, 0], up: [0, 1, 0], down: [0, -1, 0] };
function boxFaces(M, pose, hide) { const W = M.world(pose || {}), o = []; for (const c of M.cubes()) { if (hide && hide(c)) continue; const a = M.cubeWorld(c, W); for (const f of L.FACES) { const r = c.uv[f]; if (!r) continue; const P = [[0, 1], [1, 1], [1, 0], [0, 0]]; o.push({ p: P.map(([s, t]) => L.affApply(a, L.facePoint(c, f, s, t))), n: Array(4).fill(norm(L.mv3(a.m, FN[f]))), uv: P.map(([s, t]) => [r.u + s * r.w, r.v + t * r.h]), M }); } } return o; }
module.exports = { Mesh, boxFaces, sub, add, sc, dot, cross, len, norm, mid };
