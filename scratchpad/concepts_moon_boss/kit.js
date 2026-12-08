// Modelling / pixel-painting / render kit for the Moon boss concepts.
// Conventions are the Titan generator's (Bedrock geo, +Y up, faces -Z, the creature's right is -X, rot X > 0 tips the top forward).
// 4 model units = 1 block, 2 texels per unit = 8 texels per block everywhere (no stretched pixels: sizes snap to 0.5 units).
//
// Texturing is ramp-based pixel art, not noise: every texel holds an INDEX into a hand-picked hue-shifted ramp. Baked ambient
// occlusion, face direction and drawn strokes (folds, cracks, craters, scars, dust, worn edges) only move that index up or down.
'use strict';
const fs = require('fs');
const path = require('path');
const L = require('../lib_concept_models.js');
const { vadd, vsub, vsc, vdot, vnorm, vlen, mv3, affApply, affMul, pivotRot, clamp, FACES, facePoint, hash3, vnoise, seeded, encodePng } = L;

const U = 4; // units per block
const snap = v => Math.max(0.5, Math.round(v * 2) / 2);
const FN = { north: [0, 0, -1], south: [0, 0, 1], east: [1, 0, 0], west: [-1, 0, 0], up: [0, 1, 0], down: [0, -1, 0] };

// dark -> light, hue shifted: cold violet-blue shadows, neutral mids, warm dusty lights
const hex = a => a.map(h => [parseInt(h.slice(0, 2), 16), parseInt(h.slice(2, 4), 16), parseInt(h.slice(4, 6), 16)]);
const RAMP = {
	hide: hex(['14121b', '1f1d28', '2e2b36', '403d47', '545058', '6a666a', '838080', '9e9a95', 'bab4aa']),
	belly: hex(['201a24', '332b36', '4b414a', '685c61', '867879', 'a39490', 'bdafa7', 'd3c7bc', 'e6dccf']),
	dark: hex(['0c0b12', '14141c', '1d1e28', '292a35', '373943', '484b53', '5e6165', '7a7a79', '9a9791']),
	crust: hex(['1e1d26', '30303b', '474852', '62646a', '7f8080', '9a9994', 'b4b0a7', 'cbc6ba', 'e0dbce']),
	bone: hex(['2a2226', '453935', '685846', '8c7b5f', 'ae9d7c', 'cbbc9a', 'e0d5b7', 'efe8d2', 'f8f4e6']),
	flesh: hex(['12070d', '230c17', '3a1322', '55202f', '70303c', '8c454c', 'a65f60', 'bd7d78', 'd09c92']),
	horn: hex(['0d0c12', '16151d', '22222b', '30313a', '44464d', '5d5f62', '7d7c79', 'a19c90', 'c4bca8']),
	suit: hex(['3a1608', '5c230c', '843413', 'ad4a18', 'd4641f', 'ee8330', 'f9a44c', 'fdc474', 'ffe0a6']),
	visor: hex(['0c141c', '13222e', '1c3444', '28495c', '386378', '507f94', '77a3b4', 'a7c8d3', 'dceff2']),
};
const EYE = { core: [255, 250, 214], mid: [255, 226, 132], edge: [214, 140, 48] };

class Beast extends L.Model {
	constructor(name) { super(name, { D: 2, TW: 1024 }); this.k = 1 / U; this.n = 0; this.poses = {}; }
	// centred box, rotated about its own centre unless o.at is given
	b(bone, c, s, mat, o = {}) {
		s = s.map(snap);
		const q = this.cbox(bone, c, s, mat, { rot: o.r || null, pivot: o.r ? (o.at || c).slice() : null });
		Object.assign(q, { o, seed: ++this.n * 7919 % 100003 });
		return q;
	}
	// same box on both sides (bone name with # replaced by r / l); f(side) may tweak
	m(bone, c, s, mat, o = {}) {
		for (const d of [-1, 1]) {
			const r = o.r ? [o.r[0], o.r[1] * d, o.r[2] * d] : null;
			this.b(bone.replace('#', d < 0 ? 'r' : 'l'), [c[0] * d, c[1], c[2]], s, mat, Object.assign({}, o, r ? { r } : {}));
		}
	}
	// limb piece from a to z with cross-section [w, d]
	limb(bone, a, z, w, mat, o = {}) {
		const dir = vsub(z, a), len = vlen(dir), e = o.over || 0;
		const c = vsc(vadd(a, z), 0.5), r = L.aimRot(dir);
		if (o.spin) r[1] = 0;
		return this.b(bone, c, [w[0], len + e * 2, w[1]], mat, Object.assign({}, o, { r }));
	}
	// rounded mass: two crossed boxes (a stepped, bevelled profile) along a -> z
	mass(bone, a, z, w, mat, o = {}) { const q = o.q || 4; this.limb(bone, a, z, [w[0], w[1] - q], mat, o); this.limb(bone, a, z, [w[0] - q, w[1]], mat, Object.assign({}, o, { over: (o.over || 0) - 0.5, tone: (o.tone || 0) + 0.3 })); }
	mm(bone, a, z, w, mat, o) { for (const d of [-1, 1]) this.mass(bone.replace('#', d < 0 ? 'r' : 'l'), [a[0] * d, a[1], a[2]], [z[0] * d, z[1], z[2]], w, mat, o); }
	// hand-made tapering spike / tooth / claw: pts with a width at each segment
	taper(bone, pts, ws, mat, o = {}) {
		for (let i = 0; i < pts.length - 1; i++) {
			const w = ws[i];
			this.limb(bone, pts[i], pts[i + 1], Array.isArray(w) ? w : [w, w], mat, Object.assign({}, o, { over: i ? 0.5 : 0.25, seg: [i, pts.length - 1] }));
		}
	}
	finish(bakePose) {
		const g = checks(this); this.report = g;
		this.layoutCulled(bakePose || {});
		paintAll(this);
		return this;
	}
	layoutCulled(pose) {
		const W = this.world(pose), cubes = this.cubes();
		const obb = cubes.map(c => { const a = this.cubeWorld(c, W); const ctr = affApply(a, [0, 1, 2].map(i => (c.from[i] + c.to[i]) / 2)); const h = [0, 1, 2].map(i => (c.to[i] - c.from[i]) / 2); return { c, a, ctr, h, ax: [0, 1, 2].map(j => [a.m[0][j], a.m[1][j], a.m[2][j]]), rad: vlen(h) }; });
		const inside = (q, o, e) => { const d = vsub(q, o.ctr); return Math.abs(vdot(d, o.ax[0])) < o.h[0] - e && Math.abs(vdot(d, o.ax[1])) < o.h[1] - e && Math.abs(vdot(d, o.ax[2])) < o.h[2] - e; };
		const hit = (p, d, o, max) => {
			let t0 = 0.02, t1 = max; const e = vsub(o.ctr, p);
			for (let i = 0; i < 3; i++) { const f = vdot(d, o.ax[i]), g = vdot(e, o.ax[i]); if (Math.abs(f) < 1e-6) { if (Math.abs(g) > o.h[i]) return max; continue; } let a = (g - o.h[i]) / f, b = (g + o.h[i]) / f; if (a > b) { const t = a; a = b; b = t; } if (a > t0) t0 = a; if (b < t1) t1 = b; if (t0 > t1) return max; }
			return t0;
		};
		// fixed cosine-ish hemisphere directions
		const dirs = []; for (let i = 0; i < 22; i++) { const r = Math.sqrt((i + 0.5) / 22), th = i * 2.39996; dirs.push([r * Math.cos(th), r * Math.sin(th), Math.sqrt(1 - r * r)]); }
		const MAX = 18; let culled = 0;
		for (const o of obb) {
			const c = o.c; c.uv = {}; c.ao = {}; c.wn = {}; c.cull = {};
			const near = obb.filter(q => q !== o && !(this.aoSkip && this.aoSkip(c, q.c)) && vlen(vsub(q.ctr, o.ctr)) < q.rad + o.rad + MAX);
			for (const f of FACES) {
				const sz = [0, 1, 2].map(i => c.to[i] - c.from[i]);
				const [fw, fh] = f === 'north' || f === 'south' ? [sz[0], sz[1]] : f === 'east' || f === 'west' ? [sz[2], sz[1]] : [sz[0], sz[2]];
				const n = vnorm(mv3(o.a.m, FN[f])); c.wn[f] = n;
				const t1 = vnorm(Math.abs(n[1]) < 0.9 ? [n[2], 0, -n[0]] : [1, 0, 0]);
				const t2 = [n[1] * t1[2] - n[2] * t1[1], n[2] * t1[0] - n[0] * t1[2], n[0] * t1[1] - n[1] * t1[0]];
				const gw = clamp(Math.round(fw / 1.5), 2, 24), gh = clamp(Math.round(fh / 1.5), 2, 24);
				const g = new Float32Array(gw * gh); let vis = 0;
				for (let j = 0; j < gh; j++) for (let i = 0; i < gw; i++) {
					const p = affApply(o.a, facePoint(c, f, (i + 0.5) / gw, (j + 0.5) / gh));
					const p1 = vadd(p, vsc(n, 0.05));
					if (near.some(q => inside(p1, q, 0))) { g[j * gw + i] = -1; if (near.some(q => q.c.bone === c.bone && inside(p1, q, 0.2))) continue; vis++; continue; }
					vis++; let acc = 0;
					for (const h of dirs) { const d = [0, 1, 2].map(k => t1[k] * h[0] + t2[k] * h[1] + n[k] * h[2]); let t = MAX; for (const q of near) { const x = hit(p1, d, q, t); if (x < t) t = x; } acc += Math.min(1, t / MAX); }
					g[j * gw + i] = acc / dirs.length;
				}
				// texels inside another cube borrow the darkest nearby value
				for (let k = 0; k < g.length; k++) if (g[k] < 0) g[k] = 0.25;
				c.ao[f] = { g, gw, gh };
				// edges can poke out where grid samples do not: only cull when the whole face incl. its corners is buried
				if (!vis) { const ok = [[0, 0], [1, 0], [0, 1], [1, 1]].every(([s, t]) => { const p = vadd(affApply(o.a, facePoint(c, f, s, t)), vsc(n, 0.02)); return near.some(q => q.c.bone === c.bone && inside(p, q, 0)); }); if (ok) { c.cull[f] = true; culled++; } }
				c.uv[f] = { c, f, fw, fh, w: c.cull[f] ? 1 : Math.max(1, Math.round(fw * this.D)), h: c.cull[f] ? 1 : Math.max(1, Math.round(fh * this.D)) };
			}
		}
		const rects = cubes.flatMap(c => FACES.map(f => c.uv[f])), order = [...rects].sort((a, b) => b.h - a.h || b.w - a.w);
		let x = 0, y = 0, rowH = 0;
		for (const r of order) { if (x + r.w > this.TW) { x = 0; y += rowH; rowH = 0; } r.u = x; r.v = y; x += r.w; rowH = Math.max(rowH, r.h); }
		this.TH = Math.ceil((y + rowH) / 16) * 16; this.rects = rects; this.report.culled = culled;
	}
}

// ================================================================ checks: floating parts + coplanar faces (z-fighting)
function checks(M) {
	const W = M.world({}), cs = M.cubes();
	const mk = c => { const a = M.cubeWorld(c, W); return { c, a, ctr: affApply(a, [0, 1, 2].map(i => (c.from[i] + c.to[i]) / 2)), h: [0, 1, 2].map(i => (c.to[i] - c.from[i]) / 2), ax: [0, 1, 2].map(j => [a.m[0][j], a.m[1][j], a.m[2][j]]) }; };
	let O = cs.map(mk);
	const cross = (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]];
	const touch = (p, q, tol) => {
		const d = vsub(q.ctr, p.ctr);
		const axes = [...p.ax, ...q.ax]; for (const a of p.ax) for (const b of q.ax) { const x = cross(a, b); if (vlen(x) > 1e-4) axes.push(vnorm(x)); }
		for (const a of axes) { const R = [0, 1, 2].reduce((s, i) => s + p.h[i] * Math.abs(vdot(p.ax[i], a)) + q.h[i] * Math.abs(vdot(q.ax[i], a)), 0); if (Math.abs(vdot(d, a)) > R + tol) return false; } return true;
	};
	// coplanar pass: nudge the smaller cube's face until nothing shares a plane with an overlapping cube
	let fixed = 0, left = 0;
	for (let pass = 0; pass < 6; pass++) {
		left = 0;
		for (let i = 0; i < O.length; i++) for (let j = i + 1; j < O.length; j++) {
			const p = O[i], q = O[j]; if (vlen(vsub(p.ctr, q.ctr)) > vlen(p.h) + vlen(q.h)) continue;
			for (let a = 0; a < 3; a++) for (const s of [-1, 1]) for (let b = 0; b < 3; b++) for (const t of [-1, 1]) {
				const n1 = vsc(p.ax[a], s), n2 = vsc(q.ax[b], t); if (vdot(n1, n2) < 0.9995) continue;
				const c1 = vadd(p.ctr, vsc(n1, p.h[a])), c2 = vadd(q.ctr, vsc(n2, q.h[b])); if (Math.abs(vdot(vsub(c1, c2), n1)) > 0.035) continue;
				if (!touch(p, q, -0.1)) { // only touching edge-on: do the face rectangles overlap at all?
					continue;
				}
				left++; const small = p.h[0] * p.h[1] * p.h[2] < q.h[0] * q.h[1] * q.h[2] ? [p, a, s] : [q, b, t];
				const [o, ax, sg] = small; if (sg > 0) o.c.to[ax] -= 0.06; else o.c.from[ax] += 0.06; Object.assign(o, mk(o.c)); fixed++;
			}
		}
		if (!left) break;
	}
	const seen = new Set([0]), q = [0]; while (q.length) { const i = q.pop(); O.forEach((o, j) => { if (!seen.has(j) && touch(O[i], o, 0.02)) { seen.add(j); q.push(j); } }); }
	const floating = O.filter((o, j) => !seen.has(j)).map(o => `${o.c.bone}:${o.c.mat}@${o.ctr.map(v => v.toFixed(0))}`);
	return { cubes: cs.length, bones: M.bones.length, coplanarFixed: fixed, coplanarLeft: left, floating };
}

// ================================================================ pixel painter
class Face {
	constructor(M, r) {
		Object.assign(this, { M, r, c: r.c, f: r.f, w: r.w, h: r.h, n: r.c.wn[r.f], o: r.c.o || {} });
		this.v = new Float32Array(r.w * r.h); this.ramp = new Array(r.w * r.h).fill(r.c.mat); this.glow = new Array(r.w * r.h).fill(null);
		this.rnd = seeded(r.c.seed * 31 + FACES.indexOf(r.f) * 977 + 5);
	}
	in(x, y) { return x >= 0 && y >= 0 && x < this.w && y < this.h; }
	add(x, y, d) { x = Math.round(x); y = Math.round(y); if (this.in(x, y)) this.v[y * this.w + x] += d; }
	set(x, y, v, ramp) { x = Math.round(x); y = Math.round(y); if (this.in(x, y)) { this.v[y * this.w + x] = v; if (ramp) this.ramp[y * this.w + x] = ramp; } }
	ao(x, y) {
		const { g, gw, gh } = this.c.ao[this.f]; const fx = clamp((x + 0.5) / this.w * gw - 0.5, 0, gw - 1), fy = clamp((y + 0.5) / this.h * gh - 0.5, 0, gh - 1);
		const x0 = Math.floor(fx), y0 = Math.floor(fy), x1 = Math.min(gw - 1, x0 + 1), y1 = Math.min(gh - 1, y0 + 1), a = fx - x0, b = fy - y0;
		return (g[y0 * gw + x0] * (1 - a) + g[y0 * gw + x1] * a) * (1 - b) + (g[y1 * gw + x0] * (1 - a) + g[y1 * gw + x1] * a) * b;
	}
	// a fold: dark line with a lit lip under it, tapered ends
	fold(x, y, dx, dy, len, k = 1) {
		let px = x, py = y, wob = 0; const R = this.rnd;
		for (let i = 0; i < len; i++) {
			const e = Math.min(i, len - 1 - i) < 1 ? 0.6 : 1;
			this.add(px, py, -1.3 * k * e);
			if (e === 1) { if (Math.abs(dx) >= Math.abs(dy)) this.add(px, py + 1, 0.75 * k); else this.add(px + 1, py, 0.6 * k); }
			if (R() < 0.22) wob = clamp(wob + (R() < 0.5 ? -1 : 1), -1, 1);
			px += dx; py += dy; if (wob && R() < 0.3) { if (Math.abs(dx) >= Math.abs(dy)) py += wob; else px += wob; }
		}
	}
	crack(x, y, ang, len, k = 1, depth = 0) {
		const R = this.rnd; let a = ang;
		for (let i = 0; i < len; i++) {
			this.add(x, y, -2.1 * k); this.add(x + 1, y + 1, 0.55 * k);
			if (R() < 0.35) a = ang + (R() - 0.5) * 1.8;
			if (depth < 1 && R() < 0.09 && i > 3) this.crack(x, y, a + (R() < 0.5 ? 1 : -1), Math.floor(len * 0.4), k * 0.8, depth + 1);
			x += Math.cos(a); y += Math.sin(a);
		}
	}
	// pixel crater: shadowed upper-left wall, lit lower-right wall, raised pale rim broken in places
	crater(cx, cy, r, k = 1) {
		for (let y = Math.floor(cy - r - 2); y <= cy + r + 2; y++) for (let x = Math.floor(cx - r - 2); x <= cx + r + 2; x++) {
			const dx = x - cx, dy = y - cy, d = Math.hypot(dx, dy * 1.08), l = (dx + dy) / (d || 1);
			if (d <= r * 0.55) this.add(x, y, -1.2 * k);
			else if (d <= r) this.add(x, y, (l < -0.2 ? -2.2 : l > 0.5 ? 0.6 : -0.9) * k);
			else if (d <= r + 1.05 && !(Math.atan2(dy, dx) > 1.9 && Math.atan2(dy, dx) < 2.5)) this.add(x, y, (l < 0.6 ? 1.3 : -0.5) * k);
		}
	}
	// leathery cells: wandering fold rows joined by short offset uprights, like elephant hide; only where mask(x, y) says so
	cells(sz, mask, vert) {
		const R = this.rnd, w = vert ? this.h : this.w, h = vert ? this.w : this.h, P = (x, y, d) => vert ? this.add(y, x, d) : this.add(x, y, d), K = (x, y) => vert ? mask(y, x) : mask(x, y);
		// every wrinkle is its own short arc that bows with the mass; neighbours nest, some fork at the end
		const ph = R() * 6.28, rows = Math.max(1, Math.floor(h / sz));
		for (let r0 = 0; r0 <= rows; r0++) {
			let x = -R() * 8; const y0 = r0 * sz + (R() - 0.5) * 2.2;
			while (x < w) {
				const len = 5 + Math.floor(R() * R() * 22), bow = (R() - 0.35) * 3, my = clamp(Math.round(y0), 0, h - 1), mx = clamp(Math.round(x + len / 2), 0, w - 1);
				if (K(mx, my)) {
					const deep = R() < 0.3;
					for (let i = 0; i < len; i++) { const t = i / (len - 1 || 1), y = y0 + bow * 4 * t * (1 - t) + Math.sin((x + i) * 0.11 + ph) * 1.6, q = Math.round(y), end = i < 1 || i > len - 2; P(Math.round(x + i), q, end ? -0.6 : deep ? -1.9 : -1.1); if (!end) P(Math.round(x + i), q + 1, 0.7); }
					if (R() < 0.45) { let fx = x + len * (0.3 + R() * 0.6), fy = y0 + bow * 0.8 + 1; const sl = R() < 0.5 ? -0.6 : 0.6; for (let i = 0; i < 2 + R() * 3; i++) { P(Math.round(fx), Math.round(fy), -1); fx += sl; fy++; } }
				}
				x += len + 2 + R() * 7;
			}
		}
	}
	// whale-throat pleats: long grooves down the face, uneven ends, each ridge lit on one side
	pleats(sz) {
		const R = this.rnd; let x = Math.floor(1 + R() * 3);
		while (x < this.w) { const a = R() < 0.35 ? Math.floor(R() * this.h * 0.25) : 0, b = this.h - (R() < 0.35 ? Math.floor(R() * this.h * 0.3) : 0); for (let y = a; y < b; y++) { this.add(x, y, -2); this.add(x + 1, y, 0.9); this.add(x - 1, y, -0.6); } x += sz + (R() < 0.3 ? 1 : 0) - (R() < 0.25 ? 1 : 0); }
	}
	// snake belly: wide scutes, each drooping in the middle over the next, some chipped at the ends
	scales(sz) {
		const R = this.rnd, w = this.w; let y = Math.floor(R() * sz);
		while (y < this.h + 4) { const a = Math.floor(R() * 3), b = w - Math.floor(R() * 3), sag = 2.2 + R(); for (let x = a; x < b; x++) { const t = x / w, q = Math.round(y - 2 + sag * Math.sin(Math.PI * t)); this.add(x, q, -2); this.add(x, q - 1, -0.7); this.add(x, q + 1, 1); if (t > 0.2 && t < 0.7) this.add(x, q + 2, 0.5); } y += sz + Math.round((R() - 0.4) * 2); }
	}
	// broken edge of a slab of ground: stepped layers
	strata() {
		const R = this.rnd; let y = 2 + Math.floor(R() * 2);
		while (y < this.h) { let j = 0; const d = R() < 0.5 ? -1.5 : -1; for (let x = 0; x < this.w; x++) { if (R() < 0.1) j = clamp(j + (R() < 0.5 ? -1 : 1), -1, 1); if (R() < 0.9) { this.add(x, y + j, d); this.add(x, y + j + 1, 0.6); } } y += 3 + Math.floor(R() * 4); }
		for (let yy = 0; yy < this.h; yy++) for (let x = 0; x < this.w; x++) this.v[yy * this.w + x] -= 1.5 * yy / this.h;
	}
	// wart: lit crown, hard shadow below-right, sunk middle on the big ones
	wart(cx, cy, r) { for (let y = Math.floor(cy - r - 1); y <= cy + r + 1; y++) for (let x = Math.floor(cx - r - 1); x <= cx + r + 1; x++) { const dx = x - cx, dy = y - cy, d = Math.hypot(dx, dy), l = (dx + dy) / (d || 1); if (d <= r) this.add(x, y, l < 0.2 ? 1.2 : 0.5); else if (d <= r + 0.9 && l > 0.35) this.add(x, y, -1.2); } }
	// one big wart with smaller ones strung out from it, the way they grow
	cluster(x, y, r, n) { const R = this.rnd, a = R() * 6.28; this.wart(x, y, r); let d = r + 2; for (let i = 0; i < n; i++) { const q = Math.max(0.8, r * (0.65 - i * 0.12)), t = a + (R() - 0.5) * 1.9; d += q + 1; this.wart(x + Math.cos(t) * d, y + Math.sin(t) * d * 0.8, q); } }
	// old slash: dark raw groove, pale healed lips
	scar(x, y, dx, dy, len, w = 1) {
		for (let i = 0; i < len; i++) {
			const e = Math.min(i, len - 1 - i), ww = e < 3 ? 0 : w;
			for (let q = 0; q <= ww; q++) this.set(x, y + q, e < 2 ? 3 : 2, 'flesh');
			this.add(x, y - 1, 1.5); this.add(x, y + ww + 1, 1.8);
			x += dx; y += dy;
		}
	}
}

const base = { hide: 4.6, belly: 4.9, dark: 4.1, crust: 4.7, bone: 5.6, flesh: 4.3, horn: 3.2, suit: 5, visor: 4 };
function paintAll(M) {
	const { TW, TH } = M; M.tex = Buffer.alloc(TW * TH * 4); M.glow = Buffer.alloc(TW * TH * 4);
	for (const r of M.rects) {
		if (r.c.cull[r.f]) continue;
		const F = new Face(M, r); paintFace(F);
		for (let y = 0; y < r.h; y++) for (let x = 0; x < r.w; x++) {
			const i = y * r.w + x, d = ((r.v + y) * TW + r.u + x) * 4, g = F.glow[i];
			const R = RAMP[F.ramp[i]] || RAMP.hide, col = g || R[clamp(Math.round(F.v[i]), 0, R.length - 1)];
			for (let k = 0; k < 3; k++) M.tex[d + k] = col[k]; M.tex[d + 3] = 255;
			if (g) { for (let k = 0; k < 3; k++) M.glow[d + k] = g[k]; M.glow[d + 3] = 255; }
		}
	}
}
function paintFace(F) {
	const { c, f, w, h, n, o, rnd } = F, mat = c.mat, up = n[1];
	if (mat === 'eye') return paintEye(F);
	const side = Math.abs(up) < 0.75, tone = o.tone || 0;
	const wrap = o.foldDir || 'h';
	for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
		const p = facePoint(c, f, (x + 0.5) / w, (y + 0.5) / h), i = y * w + x, a = F.ao(x, y);
		let v = (base[mat] || RAMP[mat].base || 4.6) + tone + (up > 0 ? up * 0.9 : up * 1.3);
		// occlusion in steps; the step edge wanders a little so it reads as brushed, not as a gradient
		const wa = a + (vnoise(p[0] * 0.45 + 9, p[1] * 0.45, p[2] * 0.45) - 0.5) * 0.16;
		v -= wa < 0.2 ? 3 : wa < 0.34 ? 2 : wa < 0.5 ? 1 : 0;
		// broad two-tone patches, at most one step
		const big = vnoise(p[0] * 0.11 + c.seed % 7, p[1] * 0.11, p[2] * 0.11) + 0.25 * vnoise(p[0] * 0.5, p[1] * 0.5, p[2] * 0.5);
		if (mat === 'crust') { if (big > 0.84) v += 0.7; else if (big < 0.4) v -= 0.7; } else if (big < 0.34) v -= 0.7;
		F.v[i] = v;
	}
	const area = w * h, small = Math.min(w, h) < 5;
	// ---- material strokes
	if ((mat === 'hide' || mat === 'dark' || mat === 'belly') && !small) {
		if (o.scales) F.scales(o.scales);
		else if (o.pleat) F.pleats(o.pleat === true ? 5 : o.pleat);
		else {
			F.cells(o.cell || 5, (x, y) => { const p = facePoint(c, f, (x + 0.5) / w, (y + 0.5) / h), k = vnoise(p[0] * 0.16 + 70, p[1] * 0.16, p[2] * 0.16), j = wrap === 'h' ? Math.min(y, h - 1 - y) / h : Math.min(x, w - 1 - x) / w; return k + (j < 0.22 ? 0.2 : 0) + (F.ao(x, y) < 0.62 ? 0.14 : 0) > 0.57 - 0.1 * ((o.folds == null ? 1 : o.folds) - 1); }, wrap === 'v');
			for (let i = 0; i < area / 420; i++) F.fold(rnd() * w * 0.7, 3 + rnd() * (h - 6), wrap === 'h' ? 1 : 0, wrap === 'h' ? 0 : 1, 6 + rnd() * 12, 1);
		}
	}
	if (o.warts && area > 250 && f !== 'down') for (let i = 0; i < o.warts * Math.min(3, area / 900); i++) F.cluster(w * (0.12 + rnd() * 0.76), h * (0.15 + rnd() * 0.6), 1.5 + rnd() * 1.8, 1 + Math.floor(rnd() * 4));
	if (mat === 'crust' && !small) {
		for (let i = 0; i < area / 120; i++) { // chipped flat facets
			const x0 = Math.floor(rnd() * w), y0 = Math.floor(rnd() * h), ww = 3 + Math.floor(rnd() * 7), hh = 2 + Math.floor(rnd() * 3), d = rnd() < 0.5 ? -0.8 : 0.8;
			for (let y = 0; y < hh; y++) for (let x = (y === 0 || y === hh - 1 ? 1 : 0); x < ww - (y === hh - 1 ? 2 : 0); x++) F.add(x0 + x, y0 + y, d);
		}
		if (!o.scute && f !== 'up' && f !== 'down' && h > 6) F.strata();
		if (o.scute && side) for (let y = 4; y < h; y += 4 + Math.floor(rnd() * 4)) { const a = Math.floor(rnd() * 3), b = w - Math.floor(rnd() * 4); for (let x = a; x < b; x++) { const q = y + Math.round(2 * Math.sin(Math.PI * x / w)); F.add(x, q, -0.9); F.add(x, q + 1, 0.6); } }   // growth rings
		if (!o.plain && rnd() < 0.7) F.crack(rnd() * w, rnd() * h * 0.3, 1.2 + rnd() * 0.8, Math.min(26, Math.max(w, h) * 0.7));
		if (!o.plain && up > 0.4 && area > 300) for (let i = 0; i < Math.min(5, area / 420); i++) F.crater(3 + rnd() * (w - 6), 3 + rnd() * (h - 6), 1.2 + rnd() * rnd() * 4);
	}
	if (mat === 'bone' || mat === 'horn') {
		const seg = o.seg ? (o.seg[0] + 0.5) / o.seg[1] : 0.5;
		for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
			// teeth: stained root, clean tip; horn: the reverse is a worn pale tip
			const t = o.seg ? (o.seg[0] + 1 - (y + 0.5) / h) / o.seg[1] : 0.6;
			F.v[y * w + x] += mat === 'bone' ? (t < 0.18 ? -2 : t < 0.36 ? -1 : t > 0.75 ? 1 : 0) : (t > 0.84 ? 3 : t > 0.68 ? 1 : 0);
			if (side && w > 3 && x === w - 1) F.v[y * w + x] -= 1; if (side && w > 2 && x === 0) F.v[y * w + x] += 0.6;
		}
		if (area > 40) for (let i = 0; i < area / 70; i++) { const x = Math.floor(rnd() * w), y = rnd() * h, l = 3 + rnd() * h * 0.4; for (let j = 0; j < l; j++) F.add(x, y + j, mat === 'bone' ? -0.9 : 0.7); }
	}
	if (mat === 'flesh' && !small) {
		const ridge = o.ridge || 5;
		for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) { // palate / tongue ridges: 3-texel soft bars, uneven spacing
			const q = (o.ridgeDir === 'v' ? x : y) + Math.round(1.2 * Math.sin((o.ridgeDir === 'v' ? y : x) * 0.35 + c.seed)), m = ((q % ridge) + ridge) % ridge;
			F.v[y * w + x] += m === 0 ? -1.4 : m === 1 ? 1 : 0;
		}
		for (let i = 0; i < area / 160; i++) { const x = rnd() * w, y = rnd() * h; F.add(x, y, 2.2); F.add(x + 1, y, 1.4); } // wet glints
	}
	// ---- worn upper edge / dark lower edge, broken up
	const soft = mat === 'hide' || mat === 'dark' || mat === 'belly' || RAMP[mat].soft;
	if (soft && h > 9) for (let x = 0; x < w; x++) { const d = 2 + Math.round(3 * vnoise(x * 0.17 + c.seed, 2, 2)); for (let y = h - d; y < h; y++) F.add(x, y, -0.7); }
	if (mat !== 'flesh' && !o.noEdge) {
		for (let x = 0; x < w; x++) { const k = vnoise(x * 0.23 + c.seed, 3, FACES.indexOf(f)); if (h > 3 && k > (soft ? 0.62 : 0.36)) F.add(x, 0, soft ? 0.6 : 1.2); if (h > 3 && k < 0.74) F.add(x, h - 1, -1); }
		for (let y = 1; y < h - 1; y++) { const k = vnoise(y * 0.23 + c.seed, 8, FACES.indexOf(f)); if (!soft && w > 5 && k > 0.56) F.add(0, y, 0.7); if (w > 5 && k < 0.5) F.add(w - 1, y, -0.8); }
	}
	// ---- moon dust: lies on top faces, spills over the top edge of side faces in short uneven tongues
	const dust = o.dust == null ? (mat === 'crust' ? 1 : mat === 'hide' ? 0.7 : mat === 'dark' ? 0.45 : 0) : o.dust;
	if (dust > 0 && up > 0.62 && area > 60) {
		for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) { const p = facePoint(c, f, (x + 0.5) / w, (y + 0.5) / h), k = vnoise(p[0] * 0.17 + 40, p[1] * 0.17, p[2] * 0.17); if (k > 1 - dust * 0.42 && F.v[y * w + x] > 2) { F.ramp[y * w + x] = 'crust'; F.v[y * w + x] = Math.max(F.v[y * w + x], 5.4) + (k > 1.1 - dust * 0.42 ? 0.4 : 0); } }
	} else if (dust > 0.5 && side && c.wn.up[1] > 0.62 && h > 10 && F.ao(w / 2, 0) > 0.45) {
		for (let x = 0; x < w; x++) { const k = vnoise(x * 0.31 + c.seed, 1, 5), L0 = k > 0.55 ? Math.floor((k - 0.55) * 14) : 0; for (let y = 0; y < L0; y++) { F.ramp[y * w + x] = 'crust'; F.v[y * w + x] = 5 - (y === L0 - 1 ? 1 : 0); } }
	}
	if (o.fx) o.fx(F);
}
// long thin eye: pale core, warm ends, a narrow slit pupil
function paintEye(F) {
	const { w, h, o } = F;
	for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
		const e = Math.min(x, w - 1 - x) / Math.max(1, w);
		let g = e < 0.06 ? EYE.edge : e < 0.17 || (h > 2 && y === h - 1) ? EYE.mid : EYE.core;
		if (o.pupil && F.f === (o.pf || 'north') && w > 8 && Math.abs(x - Math.round(w * o.pupil)) < 1) g = [58, 26, 14];
		// pointed ends: the slit closes to a single row of texels, then to nothing
		const E = Math.min(x, w - 1 - x); if (w > 8 && h >= 3 && ((y === 0 && E < w * 0.2) || (y === h - 1 && E < w * 0.1) || E < 1)) { F.ramp[y * w + x] = 'horn'; F.v[y * w + x] = 0; continue; }
		F.glow[y * w + x] = g;
	}
}

// ================================================================ player for scale (1.8 blocks, orange suit so it reads on a phone)
const player = (() => {
	const P = new Beast('player'); P.bone('root', null, [0, 0, 0]); const b = (c, s, m, o) => P.b('root', c, s, m, o);
	b([-0.5, 1.35, 0], [1, 2.7, 1], 'suit'); b([0.5, 1.35, 0.1], [1, 2.7, 1], 'suit'); b([0, 4.05, 0], [2, 2.7, 1], 'suit', { tone: 1 });
	b([-1.5, 4.1, 0], [1, 2.7, 1], 'suit'); b([1.5, 4.1, 0], [1, 2.7, 1], 'suit'); b([0, 6.3, 0], [2, 2, 2], 'suit', { tone: 2 }); b([0, 6.35, -0.9], [1.5, 1, 0.5], 'visor', { tone: 2 }); b([0, 4.2, 0.8], [1.5, 2, 1], 'visor');
	P.report = checks(P); P.layoutCulled({}); paintAll(P); return P;
})();

// ================================================================ renderer: perspective, shadow map, ground plane
// o: { W, H, items:[{model,pose,pos,yaw}], eye:[blocks], at:[blocks], fov, ss, ground:true }
function shot(o) {
	const ss = o.ss || 2, W = o.W * ss, H = o.H * ss;
	const faces = L.gather(o.items.map(i => Object.assign({ scale: i.model.k }, i))).filter(f => !f.c.cull[f.r.f]);
	const fw = vnorm(vsub(o.at, o.eye)); const cr = (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]];
	const rt = vnorm(cr([0, 1, 0], fw)), upv = cr(fw, rt), fl = H / 2 / Math.tan((o.fov || 30) * Math.PI / 360);
	const view = q => { const d = vsub(q, o.eye); return [vdot(d, rt), vdot(d, upv), vdot(d, fw)]; };
	const key = vnorm(vadd(vadd(vsc(rt, o.keySide == null ? -0.62 : o.keySide), [0, 0.78, 0]), vsc([fw[0], 0, fw[2]], -0.62)));
	const rim = vnorm(vadd(vadd(vsc(rt, 0.8), [0, 0.5, 0]), vsc([fw[0], 0, fw[2]], 0.75)));
	// shadow map (orthographic along the key light)
	const S = 1400, sa = vnorm(cr([0, 1, 0], key)), sb = cr(key, sa); let R = 1; const ctr = o.at;
	for (const f of faces) for (const q of f.P) R = Math.max(R, Math.abs(vdot(vsub(q, ctr), sa)), Math.abs(vdot(vsub(q, ctr), sb)));
	const sk = S / 2 / (R * 1.02), sm = new Float32Array(S * S).fill(-1e9), toS = q => { const d = vsub(q, ctr); return [S / 2 + vdot(d, sa) * sk, S / 2 + vdot(d, sb) * sk, vdot(d, key)]; };
	for (const f of faces) { const T = f.P.map(toS); for (const t of [[0, 1, 2], [1, 3, 2]]) { const [A, B, C] = t.map(i => T[i]); L.rasterTri(S, S, A, B, C, (x, y, a, b, c) => { const z = a * A[2] + b * B[2] + c * C[2], i = y * S + x; if (z > sm[i]) sm[i] = z; }); } }
	const lit = (q, n) => { const s = toS(vadd(q, vsc(n, 0.12))); let a = 0; for (const [dx, dy] of [[0, 0], [2, 1], [-2, -1], [1, -2], [-1, 2]]) { const x = Math.round(s[0] + dx), y = Math.round(s[1] + dy); if (x < 0 || y < 0 || x >= S || y >= S || sm[y * S + x] < s[2] + 0.12) a += 0.2; } return a; };
	const zb = new Float32Array(W * H).fill(1e9), col = new Float32Array(W * H * 3), emi = new Float32Array(W * H * 3), idb = new Int32Array(W * H).fill(-1);
	const K = o.keyK || 0.88, amb = o.amb || 0.4;
	faces.forEach((f, fi) => {
		const n = f.n; if (vdot(n, vsub(o.eye, f.P[0])) <= 0) return;
		const V = f.P.map(view); if (V.some(v => v[2] < 0.5)) return;
		const T = V.map(v => [W / 2 + v[0] / v[2] * fl, H / 2 - v[1] / v[2] * fl, 1 / v[2]]), UV = [[0, 0], [1, 0], [0, 1], [1, 1]];
		const d = Math.max(0, vdot(n, key)), rk = Math.pow(Math.max(0, vdot(n, rim)), 1.5) * 0.3, am = amb + 0.1 * n[1];
		for (const t of [[0, 1, 2], [1, 3, 2]]) {
			const [A, B, C] = t.map(i => T[i]), [ua, ub, uc] = t.map(i => UV[i]), [pa, pb, pc] = t.map(i => f.P[i]);
			L.rasterTri(W, H, A, B, C, (x, y, a, b, c) => {
				const iz = a * A[2] + b * B[2] + c * C[2], z = 1 / iz, i = y * W + x; if (z >= zb[i]) return;
				a *= A[2] * z; b *= B[2] * z; c *= C[2] * z;
				const q = [0, 1, 2].map(k => a * pa[k] + b * pb[k] + c * pc[k]);
				if (o.ground !== false && q[1] < -0.02 && o.eye[1] > 0) return;
				const ti = f.M.texel(f.r, a * ua[0] + b * ub[0] + c * uc[0], a * ua[1] + b * ub[1] + c * uc[1]); if (f.M.tex[ti + 3] < 128) return;
				zb[i] = z; idb[i] = f.id; const j = i * 3, g = f.M.glow[ti + 3] > 0, l = d > 0 ? d * lit(q, n) : 0;
				const sh = [am * 0.94 + K * l * 1.0 + rk * 0.7, am * 0.97 + K * l * 0.98 + rk * 0.9, am * 1.1 + K * l * 0.93 + rk * 1.25];
				for (let k = 0; k < 3; k++) { const tx = f.M.tex[ti + k]; col[j + k] = g ? tx : tx * sh[k]; emi[j + k] = g ? f.M.glow[ti + k] : 0; }
			});
		}
	});
	// ground (8 texels per block, flat chunky regolith) + backdrop
	const top = o.sky || [[20, 22, 32], [52, 57, 74]];
	for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
		const i = y * W + x, j = i * 3; const vx = (x + 0.5 - W / 2) / fl, vy = (H / 2 - y - 0.5) / fl, d = [0, 1, 2].map(k => fw[k] + rt[k] * vx + upv[k] * vy);
		const ty = y / H, bg = [0, 1, 2].map(k => top[0][k] + (top[1][k] - top[0][k]) * Math.min(1, ty * 1.45));
		if (o.ground !== false && d[1] < -1e-5) {
			const t = -o.eye[1] / d[1]; if (t < zb[i]) {
				const q = [0, 1, 2].map(k => o.eye[k] + d[k] * t); zb[i] = t; idb[i] = -2;
				const gx = Math.floor(q[0] * 8), gz = Math.floor(q[2] * 8), bx = Math.floor(q[0]), bz = Math.floor(q[2]);
				const h = 0.6 * vnoise(gx * 0.33, 0, gz * 0.33) + 0.4 * hash3(bx, 3, bz); let v = h > 0.66 ? 98 : h > 0.38 ? 87 : 77;
				const far = L.smooth(26, 75, Math.hypot(q[0] - o.at[0], q[2] - o.at[2])), l = 0.42 + 0.68 * lit(q, [0, 1, 0]) * key[1] * 1.2;
				for (let k = 0; k < 3; k++) col[j + k] = [v, v, v * 1.06][k] * l * (1 - far) + bg[k] * far;
				continue;
			}
		}
		if (idb[i] === -1) for (let k = 0; k < 3; k++) col[j + k] = bg[k];
	}
	// thin outline where depth breaks, plus small contact occlusion
	const px = W * H, mulk = new Float32Array(px).fill(1), r = Math.round(H / 150);
	for (let y = r; y < H - r; y++) for (let x = r; x < W - r; x++) {
		const i = y * W + x; if (idb[i] < 0) continue; let e = 0, oc = 0;
		for (const s of [ss, -ss, ss * W, -ss * W]) if (zb[i + s] < zb[i] - 0.7) e = 1;
		for (const [a, b] of [[r, 0], [-r, 0], [0, r], [0, -r]]) { const q = zb[i] - zb[i + a + b * W]; if (q > 0.25 && q < 2.5) oc++; }
		mulk[i] = (e ? 0.6 : 1) * (1 - 0.07 * oc);
	}
	const w = o.W, h = o.H, img = new Float32Array(w * h * 3), em = new Float32Array(w * h * 3);
	for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) { const s = y * W + x, d = (Math.floor(y / ss) * w + Math.floor(x / ss)) * 3; for (let k = 0; k < 3; k++) { img[d + k] += col[s * 3 + k] * mulk[s] / ss / ss; em[d + k] += emi[s * 3 + k] / ss / ss; } }
	const e1 = Float32Array.from(em), rr = Math.max(2, Math.round(h / 160)); for (let k = 0; k < 3; k++) L.boxBlur(e1, w, h, rr, 3);
	const out = Buffer.alloc(w * h * 4); for (let i = 0; i < w * h; i++) { for (let k = 0; k < 3; k++) out[i * 4 + k] = clamp(Math.round(img[i * 3 + k] + e1[i * 3 + k] * 0.55)); out[i * 4 + 3] = 255; }
	return out;
}
// orbit camera around a point: yaw 0 = front, positive = toward the creature's left (+X)
const orbit = (at, yaw, pitch, dist) => { const a = yaw * Math.PI / 180, p = pitch * Math.PI / 180; return { at, eye: [at[0] + Math.sin(a) * Math.cos(p) * dist, at[1] + Math.sin(p) * dist, at[2] - Math.cos(a) * Math.cos(p) * dist] }; };

// frame every item exactly: centres it and picks the distance so it fills the picture (pad = fraction left free: [left/right, top, bottom])
function frame(items, yaw, pitch, W, H, pad = [0.05, 0.05, 0.05], fixed, fov = 30) {
	const pts = L.gather(items.map(i => Object.assign({ scale: i.model.k }, i))).flatMap(f => f.P).map(p => [p[0], Math.max(0, p[1]), p[2]]);
	let at = [0, 10, 0], d = fixed || 60; const t = Math.tan(fov * Math.PI / 360), cr = (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]];
	for (let it = 0; it < 30; it++) {
		const o = orbit(at, yaw, pitch, d), fw = vnorm(vsub(at, o.eye)), rt = vnorm(cr([0, 1, 0], fw)), up = cr(fw, rt); let x0 = 9, x1 = -9, y0 = 9, y1 = -9;
		for (const p of pts) { const q = vsub(p, o.eye), z = vdot(q, fw) * t, x = vdot(q, rt) / z * H / W, y = vdot(q, up) / z; x0 = Math.min(x0, x); x1 = Math.max(x1, x); y0 = Math.min(y0, y); y1 = Math.max(y1, y); }
		const need = Math.max((x1 - x0) / (2 - 4 * pad[0]), (y1 - y0) / (2 - 2 * pad[1] - 2 * pad[2]));
		at = vadd(at, vadd(vsc(rt, (x0 + x1) / 2 * d * t * W / H), vsc(up, ((y0 + y1) / 2 + (pad[1] - pad[2])) * d * t))); if (!fixed) d *= need;
	}
	return orbit(at, yaw, pitch, d);
}

module.exports = { frame, Beast, RAMP, shot, orbit, player, L, U, snap, encodePng };
