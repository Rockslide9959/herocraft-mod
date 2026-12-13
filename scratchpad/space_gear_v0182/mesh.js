// v0.18.2 space gear: a tiny mesh + texture builder (free quads, painted atlas) and a software renderer to judge it without the game.
'use strict';
const fs = require('fs'), path = require('path');
const kit = require('../pngkit.js');
const D = 2; // texels per model pixel
const cl = (v, a, b) => Math.max(a, Math.min(b, v));
const hash = (x, y, s) => { let h = (x * 374761393 + y * 668265263 + s * 982451653) | 0; h = Math.imul(h ^ (h >>> 13), 1274126177); return ((h ^ (h >>> 16)) >>> 0) / 4294967296; };

class Mesh {
	constructor(size) { this.size = size; this.px = Buffer.alloc(size * size * 4); this.quads = []; this.shelf = { x: 0, y: 0, h: 0 }; this.cache = new Map(); }
	patch(w, h, paint, key) {
		const W = paint.cells ? paint.cells[0] : Math.max(1, Math.round(w * D)), H = paint.cells ? paint.cells[1] : Math.max(1, Math.round(h * D)); // cells: a pixel-art painter, one texel per cell
		const k = key ? key + '|' + W + 'x' + H : null;
		if (k && this.cache.has(k)) return this.cache.get(k);
		const s = this.shelf;
		if (s.x + W > this.size) { s.x = 0; s.y += s.h; s.h = 0; }
		if (s.y + H > this.size) throw new Error('atlas full');
		const r = { x: s.x, y: s.y, W, H };
		for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) { const c = paint(x, y, W, H), i = ((r.y + y) * this.size + r.x + x) * 4; for (let j = 0; j < 3; j++) this.px[i + j] = cl(Math.round(c[j]), 0, 255); this.px[i + 3] = c.length > 3 ? c[3] : 255; }
		s.x += W; s.h = Math.max(s.h, H);
		if (k) this.cache.set(k, r);
		return r;
	}
	// p: 4 points, top-left, top-right, bottom-right, bottom-left seen from outside
	quad(part, p, paint, o = {}) {
		const len = (a, b) => Math.hypot(a[0] - b[0], a[1] - b[1], a[2] - b[2]);
		const w = Math.max(len(p[0], p[1]), len(p[3], p[2])), h = Math.max(len(p[0], p[3]), len(p[1], p[2]));
		const r = this.patch(w, h, paint, o.key);
		const S = this.size, u0 = r.x / S, u1 = (r.x + r.W) / S, v0 = r.y / S, v1 = (r.y + r.H) / S;
		const uv = o.flip ? [[u1, v0], [u0, v0], [u0, v1], [u1, v1]] : [[u0, v0], [u1, v0], [u1, v1], [u0, v1]];
		this.quads.push({ part, layer: o.layer || 'solid', p, uv });
	}
	// a box; mat: painter or {n,s,e,w,u,d}; null skips a face. rot [x,y,z] degrees about piv. taper: {u:[sx,sz], d:[sx,sz]} scales the top / bottom
	box(part, b, mat, o = {}) {
		const [x0, y0, z0, x1, y1, z1] = b, cx = (x0 + x1) / 2, cz = (z0 + z1) / 2;
		const P = (x, y, z) => { const t = o.taper && (y === y0 ? o.taper.u : o.taper.d); let q = t ? [cx + (x - cx) * t[0], y, cz + (z - cz) * t[1]] : [x, y, z]; return o.rot ? rot(q, o.rot, o.piv || [cx, (y0 + y1) / 2, cz]) : q; };
		const f = { n: [P(x0, y0, z0), P(x1, y0, z0), P(x1, y1, z0), P(x0, y1, z0)], s: [P(x1, y0, z1), P(x0, y0, z1), P(x0, y1, z1), P(x1, y1, z1)],
			w: [P(x0, y0, z1), P(x0, y0, z0), P(x0, y1, z0), P(x0, y1, z1)], e: [P(x1, y0, z0), P(x1, y0, z1), P(x1, y1, z1), P(x1, y1, z0)],
			u: [P(x0, y0, z1), P(x1, y0, z1), P(x1, y0, z0), P(x0, y0, z0)], d: [P(x0, y1, z0), P(x1, y1, z0), P(x1, y1, z1), P(x0, y1, z1)] };
		for (const k of 'nsewud') { const m = typeof mat === 'function' ? mat : mat[k] === undefined ? mat.all : mat[k]; if (m) this.quad(part, f[k], shade(m, k === 'u' ? 1.06 : k === 'd' ? 0.72 : 1), { ...o, key: o.key && o.key + k }); }
	}
	// rings lofted into a tube. rings: [[points...]...] top to bottom, same count, wound so the outside is right. mat(i, r) -> painter or null
	loft(part, rings, mat, o = {}) {
		for (let r = 0; r + 1 < rings.length; r++) { const A = rings[r], B = rings[r + 1], n = A.length; for (let i = 0; i < n; i++) { const j = (i + 1) % n, m = typeof mat === 'function' && mat.length === 2 ? mat(i, r) : mat; if (m) this.quad(part, [A[i], A[j], B[j], B[i]], m, o); } }
	}
	// fan cap
	cap(part, ring, c, mat, o = {}) { for (let i = 0; i < ring.length; i += 2) { const n = ring.length; this.quad(part, [ring[i], ring[(i + 1) % n], ring[(i + 2) % n], c], mat, o); } }
	// a round hose along points
	tube(part, pts, rad, mat, o = {}) {
		const N = o.sides || 6, rings = [];
		pts.forEach((p, i) => {
			const a = pts[Math.max(0, i - 1)], b = pts[Math.min(pts.length - 1, i + 1)]; let t = norm(sub(b, a)); let u = norm(cross(t, Math.abs(t[0]) > 0.8 ? [0, 0, 1] : [1, 0, 0])), v = cross(t, u);
			const R = typeof rad === 'function' ? rad(i) : rad; rings.push([...Array(N)].map((_, k) => { const g = -k / N * Math.PI * 2 + 0.3; return [0, 1, 2].map(j => p[j] + (u[j] * Math.cos(g) + v[j] * Math.sin(g)) * R); }));
		});
		for (let r = 0; r + 1 < rings.length; r++) for (let i = 0; i < N; i++) { const j = (i + 1) % N; this.quad(part, [rings[r][i], rings[r][j], rings[r + 1][j], rings[r + 1][i]], mat, o); }
		return rings;
	}
	save(png, json) {
		fs.mkdirSync(path.dirname(png), { recursive: true }); fs.mkdirSync(path.dirname(json), { recursive: true });
		fs.writeFileSync(png, kit.encode(this.size, this.size, this.px));
		const r = v => Math.round(v * 1000) / 1000, parts = {};
		for (const q of this.quads) { const k = q.part + '/' + q.layer; (parts[k] = parts[k] || []).push(q.p.flatMap((p, i) => [...p.map(r), Math.round(q.uv[i][0] * 1e5) / 1e5, Math.round(q.uv[i][1] * 1e5) / 1e5])); }
		fs.writeFileSync(json, '{\n' + Object.entries(parts).map(([k, v]) => JSON.stringify(k) + ': [' + v.map(q => q.join(',')).join(',') + ']').join(',\n') + '\n}\n');
		console.log(this.quads.length + ' quads, atlas row ' + (this.shelf.y + this.shelf.h) + '/' + this.size);
	}
}
const sub = (a, b) => a.map((v, i) => v - b[i]), cross = (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]], norm = a => { const l = Math.hypot(...a) || 1; return a.map(v => v / l); };
function rot(p, r, c) { let [x, y, z] = sub(p, c); for (const [ax, d] of [[0, r[0]], [1, r[1]], [2, r[2]]]) { const a = d * Math.PI / 180, s = Math.sin(a), k = Math.cos(a); if (ax === 0) [y, z] = [y * k - z * s, y * s + z * k]; else if (ax === 1) [x, z] = [x * k + z * s, -x * s + z * k]; else [x, y] = [x * k - y * s, x * s + y * k]; } return [x + c[0], y + c[1], z + c[2]]; }
const shade = (m, k) => { if (k === 1) return m; const f = (x, y, W, H) => { const c = m(x, y, W, H); return [c[0] * k, c[1] * k, c[2] * k, ...c.slice(3)]; }; f.cells = m.cells; return f; };

// ---- renderer. Model space: +y down, -z front. items: [{quads, tex:{w,h,px}, m: point=>point}]
function render(items, W, H, yaw, pitch, scale, cx, cy, bg) {
	const SS = 2, w = W * SS, h = H * SS, out = new Float32Array(w * h * 3), zb = new Float32Array(w * h).fill(1e9);
	for (let i = 0; i < w * h; i++) { const t = Math.floor(i / w) / h; for (let c = 0; c < 3; c++) out[i * 3 + c] = bg ? bg[c] * (1.15 - t * 0.4) : 60; }
	const ya = yaw * Math.PI / 180, pa = pitch * Math.PI / 180;
	const view = p => { const x = p[0] * Math.cos(ya) + p[2] * Math.sin(ya), z = -p[0] * Math.sin(ya) + p[2] * Math.cos(ya); return [x, p[1] * Math.cos(pa) - z * Math.sin(pa), z * Math.cos(pa) + p[1] * Math.sin(pa)]; };
	const L1 = norm([-0.35, -1, -0.75]), L2 = norm([0.5, -0.6, 0.7]);
	for (const pass of ['solid', 'glow', 'glass']) for (const it of items) for (const q of it.quads) {
		if ((q.layer || 'solid') !== pass) continue;
		const P = q.p.map(it.m || (p => p)), V = P.map(p => { const v = view(p); return [w / 2 + (v[0] - cx) * scale * SS, h / 2 + (v[1] - cy) * scale * SS, v[2]]; });
		const n = norm(cross(sub(P[2], P[0]), sub(P[1], P[3]))); let lit = Math.min(1, 0.42 + 0.6 * Math.max(0, -(0) + n[0] * L1[0] + n[1] * L1[1] + n[2] * L1[2]) + 0.45 * Math.max(0, n[0] * L2[0] + n[1] * L2[1] + n[2] * L2[2]));
		if (pass === 'glow') lit = 1.1;
		for (const t of [[0, 1, 2], [0, 2, 3]]) {
			const [a, b, c] = t.map(i => V[i]), [ua, ub, uc] = t.map(i => q.uv[i]); const ar = (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0]); if (Math.abs(ar) < 1e-6) continue;
			for (let y = Math.max(0, Math.floor(Math.min(a[1], b[1], c[1]))); y <= Math.min(h - 1, Math.max(a[1], b[1], c[1])); y++) for (let x = Math.max(0, Math.floor(Math.min(a[0], b[0], c[0]))); x <= Math.min(w - 1, Math.max(a[0], b[0], c[0])); x++) {
				const X = x + 0.5, Y = y + 0.5, l1 = ((X - a[0]) * (c[1] - a[1]) - (Y - a[1]) * (c[0] - a[0])) / ar, l2 = ((b[0] - a[0]) * (Y - a[1]) - (b[1] - a[1]) * (X - a[0])) / ar, l0 = 1 - l1 - l2; if (l0 < 0 || l1 < 0 || l2 < 0) continue;
				const z = a[2] * l0 + b[2] * l1 + c[2] * l2, i = y * w + x; if (z > zb[i]) continue;
				const T = it.tex, tx = cl(Math.floor((ua[0] * l0 + ub[0] * l1 + uc[0] * l2) * T.w), 0, T.w - 1), ty = cl(Math.floor((ua[1] * l0 + ub[1] * l1 + uc[1] * l2) * T.h), 0, T.h - 1), k = (ty * T.w + tx) * 4, A = T.px[k + 3] / 255; if (A < 0.05) continue;
				const al = pass === 'glass' ? A : 1; for (let c2 = 0; c2 < 3; c2++) out[i * 3 + c2] = out[i * 3 + c2] * (1 - al) + T.px[k + c2] * lit * al; if (pass !== 'glass') zb[i] = z;
			}
		}
	}
	const px = Buffer.alloc(W * H * 4); for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) { for (let c = 0; c < 3; c++) { let s = 0; for (let j = 0; j < SS; j++) for (let i = 0; i < SS; i++) s += out[((y * SS + j) * w + x * SS + i) * 3 + c]; px[(y * W + x) * 4 + c] = cl(s / SS / SS, 0, 255); } px[(y * W + x) * 4 + 3] = 255; }
	return { w: W, h: H, px };
}
// a vanilla skin's box as quads (texture 64x64)
function skinBox(u, v, w, h, d, at, infl = 0) {
	const [x0, y0, z0] = at.map(a => a - infl), x1 = at[0] + w + infl, y1 = at[1] + h + infl, z1 = at[2] + d + infl, R = (p, x, y, a, b) => ({ p, uv: [[x, y], [x + a, y], [x + a, y + b], [x, y + b]].map(q => [q[0] / 64, q[1] / 64]) });
	return [R([[x0, y0, z1], [x0, y0, z0], [x0, y1, z0], [x0, y1, z1]], u, v + d, d, h), R([[x0, y0, z0], [x1, y0, z0], [x1, y1, z0], [x0, y1, z0]], u + d, v + d, w, h), R([[x1, y0, z0], [x1, y0, z1], [x1, y1, z1], [x1, y1, z0]], u + d + w, v + d, d, h), R([[x1, y0, z1], [x0, y0, z1], [x0, y1, z1], [x1, y1, z1]], u + 2 * d + w, v + d, w, h), R([[x0, y0, z1], [x1, y0, z1], [x1, y0, z0], [x0, y0, z0]], u + d, v, w, d)];
}
function sheet(file, imgs, cols) { const w = imgs[0].w, h = imgs[0].h, r = Math.ceil(imgs.length / cols), px = Buffer.alloc(w * cols * h * r * 4); imgs.forEach((im, i) => { for (let y = 0; y < h; y++) im.px.copy(px, ((Math.floor(i / cols) * h + y) * w * cols + (i % cols) * w) * 4, y * w * 4, (y + 1) * w * 4); }); fs.writeFileSync(file, kit.encode(w * cols, h * r, px)); }
module.exports = { Mesh, D, cl, hash, rot, shade, render, skinBox, sheet, kit, norm, sub, cross };
