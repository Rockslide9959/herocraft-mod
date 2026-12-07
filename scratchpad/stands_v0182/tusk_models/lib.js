// Mesh + texture builder for the Tusk Acts (v0.18.2 round 2). y up, +z front, +x the Stand's left. Units: model px.
// Every surface is a grid; its texture rect is baked by calling mat(ctx) at each texel (ctx: p, n, u, v, ca, cb, lx, ly).
const pnglib = require('../../pnglib.js');
const V = {
	add: (a, b) => [a[0] + b[0], a[1] + b[1], a[2] + b[2]], sub: (a, b) => [a[0] - b[0], a[1] - b[1], a[2] - b[2]],
	mul: (a, k) => [a[0] * k, a[1] * k, a[2] * k], dot: (a, b) => a[0] * b[0] + a[1] * b[1] + a[2] * b[2],
	cross: (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]],
	len: a => Math.hypot(a[0], a[1], a[2]), norm: a => { const l = Math.hypot(a[0], a[1], a[2]) || 1; return [a[0] / l, a[1] / l, a[2] / l]; },
	lerp: (a, b, t) => [a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t],
};
const clamp = (x, a = 0, b = 1) => Math.max(a, Math.min(b, x));
const smooth = (a, b, x) => { x = clamp((x - a) / (b - a)); return x * x * (3 - 2 * x); };
const hex = h => [(h >> 16) & 255, (h >> 8) & 255, h & 255];
const mix = (a, b, t) => V.lerp(a, b, clamp(t));

// ---- materials
const LIGHT = V.norm([-0.3, 0.9, 0.22]), HALF = V.norm([-0.2, 0.55, 0.8]);
/** A glossy painted ramp: dark / base / light, with a soft highlight. */
function shade(n, dark, base, light, gloss = 0.6) {
	const d = V.dot(n, LIGHT);
	let c = d < 0 ? mix(base, dark, smooth(0, -0.85, d) * 1) : mix(base, light, smooth(0.35, 1, d) * 0.75);
	if (d < 0) c = mix(base, dark, smooth(0.05, 0.8, -d));
	const s = Math.max(0, V.dot(n, HALF));
	return mix(c, [255, 246, 250], gloss * smooth(0.93, 0.995, s));
}
const ramp = (dark, base, light, gloss) => c => shade(c.n, hex(dark), hex(base), hex(light), gloss);
const PINK = ramp(0xA02468, 0xF06CA8, 0xFFB8D6, 0.6), HOT = ramp(0x8C1658, 0xEA4C98, 0xFF9CCB, 0.6), PALE = ramp(0xC85C8C, 0xFFB4CC, 0xFFE4EC, 0.4);
const NAVY = ramp(0x0B1238, 0x233A86, 0x6A8EDC, 0.75), PURPLE = ramp(0x2C1650, 0x6B3F9C, 0xAA7FD4, 0.5), GOLD = ramp(0xA8700E, 0xF6C22C, 0xFFEE9A, 0.8);
const SILVER = ramp(0x4C5264, 0xB2B9C8, 0xF4F7FC, 0.9), DARK = ramp(0x0C0A14, 0x221C2E, 0x4C4460, 0.4), BLUE = ramp(0x12335E, 0x3172B4, 0x86BCEA, 0.6);
const INK = hex(0x1C0818);
/** Darkens c towards ink where the distance d (same units as w) is inside a line of half-width w. */
const ink = (c, d, w, col = INK, k = 0.9) => mix(c, col, k * (1 - smooth(w * 0.6, w * 1.4, Math.abs(d))));
/** Signed-ish distance to a 5-point star (n points, outer R, inner r); < 0 inside. */
function star(x, y, R, r = R * 0.42, n = 5, rot = 0) {
	const a = Math.PI / n;
	let th = Math.atan2(x, y) + rot;
	th = Math.abs(((th % (2 * a)) + 3 * a) % (2 * a) - a);
	const l = Math.hypot(x, y), px = l * Math.sin(th), py = l * Math.cos(th);
	const bx = r * Math.sin(a), by = r * Math.cos(a);
	const ex = bx, ey = by - R, L = Math.hypot(ex, ey);
	return (px * -ey + (py - R) * ex) / L;
}

class Model {
	constructor(name, tex, density) {
		this.name = name; this.tex = tex; this.density = density; this.bones = []; this.patches = []; this.rects = new Map(); this.x = 1; this.y = 1; this.row = 0;
		this.jobs = [];
	}
	bone(name, parent, pivot) {
		this.bones.push({ name, parent: parent == null ? -1 : this.bones.findIndex(b => b.name === parent), pivot, quads: [] });
		if (parent != null && this.bones[this.bones.length - 1].parent < 0) throw new Error('no bone ' + parent);
		this.cur = this.bones.length - 1;
	}
	on(name) { this.cur = this.bones.findIndex(b => b.name === name); if (this.cur < 0) throw new Error('no bone ' + name); return this; }
	/** A closed-around grid: rows of sections {c, a, b (half axes), e (superellipse exponent)}. */
	loft(secs, mat, o = {}) {
		const nu = o.nu || 14, nv = secs.length - 1, P = [], C = [];
		for (let j = 0; j <= nv; j++) {
			const s = secs[j], row = [];
			for (let i = 0; i <= nu; i++) {
				const t = (i / nu) * 2 * Math.PI, e = 2 / (s.e || 2);
				const ca = Math.cos(t), cb = Math.sin(t), k = v => Math.sign(v) * Math.pow(Math.abs(v), e);
				let p = V.add(s.c, V.add(V.mul(s.a, k(ca)), V.mul(s.b, k(cb))));
				if (o.warp) p = o.warp(p, i / nu, j / nv);
				row.push(p);
			}
			P.push(row); C.push(s.c);
		}
		return this.grid(P, mat, o, C);
	}
	grid(P, mat, o, C) {
		const nv = P.length - 1, nu = P[0].length - 1, N = P.map(r => r.map(() => [0, 0, 0]));
		for (let j = 0; j < nv; j++) for (let i = 0; i < nu; i++) {
			const a = P[j][i], b = P[j][i + 1], c = P[j + 1][i + 1], d = P[j + 1][i];
			let n = V.cross(V.sub(c, a), V.sub(d, b));
			const m = V.mul(V.add(V.add(a, b), V.add(c, d)), 0.25), ctr = C ? V.lerp(C[j], C[j + 1], 0.5) : o.centre;
			if (V.dot(n, V.sub(m, ctr)) < 0) n = V.mul(n, -1);
			for (const [q, r] of [[j, i], [j, i + 1], [j + 1, i + 1], [j + 1, i]]) N[q][r] = V.add(N[q][r], n);
		}
		// weld: seam columns and collapsed rows
		const key = p => p.map(x => Math.round(x * 500)).join(), map = new Map();
		P.forEach((r, j) => r.forEach((p, i) => { const k = key(p); map.set(k, V.add(map.get(k) || [0, 0, 0], N[j][i])); }));
		P.forEach((r, j) => r.forEach((p, i) => { N[j][i] = V.norm(map.get(key(p))); }));
		let rect = o.key && this.rects.get(o.key);
		if (!rect) {
			let wU = 0, wV = 0;
			for (let j = 0; j <= nv; j++) { let l = 0; for (let i = 0; i < nu; i++) l += V.len(V.sub(P[j][i + 1], P[j][i])); wU = Math.max(wU, l); }
			for (let i = 0; i <= nu; i++) { let l = 0; for (let j = 0; j < nv; j++) l += V.len(V.sub(P[j + 1][i], P[j][i])); wV = Math.max(wV, l); }
			const D = this.density * (o.res || 1), tw = Math.ceil(clamp(wU * D, 4, this.tex - 4)), th = Math.ceil(clamp(wV * D, 4, this.tex - 4));
			rect = { w: tw, h: th }; this.jobs.push({ rect, P, N, mat, nu, nv, loc: o.loc });
			if (o.key) this.rects.set(o.key, rect);
		}
		for (let j = 0; j < nv; j++) for (let i = 0; i < nu; i++) {
			const idx = [[j, i], [j, i + 1], [j + 1, i + 1], [j + 1, i]];
			const vs = idx.map(([q, r]) => ({ p: P[q][r], n: N[q][r], rect, u: r / nu, v: q / nv }));
			const gn = V.cross(V.sub(vs[2].p, vs[0].p), V.sub(vs[3].p, vs[1].p));
			if (V.len(gn) < 1e-9) continue;
			const an = vs.reduce((s, v) => V.add(s, v.n), [0, 0, 0]);
			if (V.dot(gn, an) < 0) vs.reverse();
			this.bones[this.cur].quads.push({ vs, line: o.line !== false });
		}
		return this;
	}
	/**
	 * A hard-edged box: centre c, size [w, h, d], in frame o.T (x, y, z axes). o.top / o.bot: [x, z] scale of that end.
	 * mat gets f ('front' 'back' 'left' 'right' 'top' 'bottom'), lx / ly from the face's middle, hw / hh its half sizes.
	 */
	box(c, [w, h, d], mat, o = {}) {
		const T = o.T || { x: [1, 0, 0], y: [0, 1, 0], z: [0, 0, 1] }, t = o.top || [1, 1], b = o.bot || [1, 1];
		const at = (x, y, z) => { const s = y > 0 ? t : b; return V.add(c, V.add(V.mul(T.x, x * w / 2 * s[0]), V.add(V.mul(T.y, y * h / 2), V.mul(T.z, z * d / 2 * s[1])))); };
		const F = { front: [w, h, (u, v) => at(u, v, 1)], back: [w, h, (u, v) => at(-u, v, -1)], left: [d, h, (u, v) => at(1, v, -u)], right: [d, h, (u, v) => at(-1, v, u)], top: [w, d, (u, v) => at(u, 1, -v)], bottom: [w, d, (u, v) => at(u, -1, v)] };
		for (const f in F) {
			if (o.skip && o.skip.includes(f)) continue;
			const [fw, fh, g] = F[f], P = [[g(-1, 1), g(1, 1)], [g(-1, -1), g(1, -1)]], loc = [[[-fw / 2, fh / 2], [fw / 2, fh / 2]], [[-fw / 2, -fh / 2], [fw / 2, -fh / 2]]];
			this.grid(P, k => mat(Object.assign(k, { f, hw: fw / 2, hh: fh / 2 })), { centre: c, loc, line: false, key: o.key && o.key + f }, null);
		}
		return this;
	}
	ell(c, r, mat, o = {}) {
		const nv = o.nv || 8, secs = [], ax = o.ax || [[1, 0, 0], [0, 1, 0], [0, 0, 1]];
		for (let j = 0; j <= nv; j++) {
			const t = (j / nv) * Math.PI, s = Math.max(1e-4, Math.sin(t)), y = Math.cos(t);
			secs.push({ c: V.add(c, V.mul(ax[1], r[1] * y)), a: V.mul(ax[0], r[0] * s), b: V.mul(ax[2], r[2] * s) });
		}
		// the ellipsoid's own centre decides "outside", not each ring's
		const P = secs.map(s => { const row = []; const nu = o.nu || 12; for (let i = 0; i <= nu; i++) { const t = i / nu * 2 * Math.PI; row.push(V.add(s.c, V.add(V.mul(s.a, Math.cos(t)), V.mul(s.b, Math.sin(t))))); } return row; });
		return this.grid(P, mat, Object.assign({ centre: c }, o), null);
	}
	/** A tube along a smooth path. pts: [[x,y,z], ...], r: radius per point (number or [ra, rb]); up: frame hint (b axis). */
	tube(pts, r, mat, o = {}) {
		const seg = o.seg || (pts.length > 2 ? 4 : 2), Q = [], R = [], get = i => pts[clamp(i, 0, pts.length - 1)], rr = i => { const v = r[clamp(i, 0, r.length - 1)]; return Array.isArray(v) ? v : [v, v]; };
		for (let i = 0; i < pts.length - 1; i++) for (let k = 0; k < seg + (i === pts.length - 2 ? 1 : 0); k++) {
			const t = k / seg, p0 = get(i - 1), p1 = get(i), p2 = get(i + 1), p3 = get(i + 2);
			Q.push(o.sharp ? V.lerp(p1, p2, t) : [0, 1, 2].map(a => 0.5 * (2 * p1[a] + (p2[a] - p0[a]) * t + (2 * p0[a] - 5 * p1[a] + 4 * p2[a] - p3[a]) * t * t + (3 * p1[a] - p0[a] - 3 * p2[a] + p3[a]) * t * t * t)));
			const a = rr(i), b = rr(i + 1), s = o.sharp ? t : t * t * (3 - 2 * t); R.push([a[0] + (b[0] - a[0]) * s, a[1] + (b[1] - a[1]) * s]);
		}
		const up = o.up || [0, 0, 1], secs = [];
		let lastT;
		for (let i = 0; i < Q.length; i++) {
			const T = V.norm(V.sub(Q[Math.min(i + 1, Q.length - 1)], Q[Math.max(i - 1, 0)]));
			let A = V.cross(T, up); if (V.len(A) < 1e-3) A = V.cross(T, [1, 0, 0.01]);
			A = V.norm(A); const B = V.cross(A, T);
			secs.push({ c: Q[i], a: V.mul(A, R[i][0]), b: V.mul(B, R[i][1]), e: o.e, T }); lastT = T;
		}
		// rounded ends
		const cap = (s, dir) => { const m = Math.min(V.len(s.a), V.len(s.b)), out = []; for (const k of (o.flat ? [0] : [0.55, 0.9])) { const q = Math.sqrt(1 - k * k) * (o.flat ? 0.001 : 1); out.push({ c: V.add(s.c, V.mul(s.T, dir * m * k * (o.capLen == null ? 1 : o.capLen))), a: V.mul(s.a, q), b: V.mul(s.b, q), e: s.e }); } if (!o.flat) out.push({ c: V.add(s.c, V.mul(s.T, dir * m * (o.capLen == null ? 1 : o.capLen))), a: V.mul(s.a, 1e-3), b: V.mul(s.b, 1e-3) }); return out; };
		const all = [...(o.noCapA ? [] : cap(secs[0], -1).reverse()), ...secs, ...(o.noCapB ? [] : cap(secs[secs.length - 1], 1))];
		return this.loft(all, mat, Object.assign({ nu: 8 }, o));
	}
	/** A ring of tube radius r, ring radii ra/rb in the plane of axes a, b (arc from t0 to t1 turns). */
	ring(c, a, b, ra, rb, r, mat, o = {}) {
		const n = o.n || 18, t0 = o.t0 || 0, t1 = o.t1 == null ? 1 : o.t1, secs = [], W = V.cross(a, b);
		for (let i = 0; i <= n; i++) { const t = (t0 + (t1 - t0) * i / n) * 2 * Math.PI, rad = V.add(V.mul(a, Math.cos(t)), V.mul(b, Math.sin(t))); secs.push({ c: V.add(c, V.add(V.mul(a, ra * Math.cos(t)), V.mul(b, rb * Math.sin(t)))), a: V.mul(rad, r), b: V.mul(W, o.flatR || r) }); }
		if (o.t1 != null && !o.open) { secs.unshift({ ...secs[0], a: V.mul(secs[0].a, 1e-3), b: V.mul(secs[0].b, 1e-3) }); const l = secs[secs.length - 1]; secs.push({ ...l, a: V.mul(l.a, 1e-3), b: V.mul(l.b, 1e-3) }); }
		return this.loft(secs, mat, Object.assign({ nu: 8 }, o));
	}
	/** A puffy plate: 2D outline (star-shaped about its centre), depth and dome, at frame T {o, x, y, z}. mat gets lx, ly. */
	plate(poly, depth, dome, T, mat, o = {}) {
		const w = (x, y, z) => V.add(T.o, V.add(V.mul(T.x, x), V.add(V.mul(T.y, y), V.mul(T.z, z)))), n = poly.length;
		const cen = o.cen || [0, 0], k = o.bevel || 0.86, ring = (s, z) => { const r = []; for (let i = 0; i <= n; i++) { const p = poly[i % n]; r.push(w(cen[0] + (p[0] - cen[0]) * s, cen[1] + (p[1] - cen[1]) * s, z)); } return r; };
		const L = (s) => { const r = []; for (let i = 0; i <= n; i++) { const p = poly[i % n]; r.push([cen[0] + (p[0] - cen[0]) * s, cen[1] + (p[1] - cen[1]) * s]); } return r; };
		const P = [ring(1e-3, -depth / 2 - (o.back ? dome : 0)), ring(k, -depth / 2 - (o.back ? dome * 0.45 : 0)), ring(1, 0), ring(k, depth / 2 + dome * 0.45), ring(1e-3, depth / 2 + dome)];
		const loc = [L(1e-3), L(k), L(1), L(k), L(1e-3)];
		return this.grid(P, mat, Object.assign({ centre: w(cen[0], cen[1], 0), loc, res: 1.4 }, o), null);
	}
	bake() {
		this.jobs.sort((a, b) => b.rect.h - a.rect.h);
		const px = Buffer.alloc(this.tex * this.tex * 4); let x = 1, y = 1, row = 0;
		for (const { rect, P, N, mat, nu, nv, loc } of this.jobs) {
			if (x + rect.w + 2 > this.tex) { x = 1; y += row + 2; row = 0; }
			if (y + rect.h + 2 > this.tex) throw new Error(this.name + ': atlas full');
			rect.x = x; rect.y = y; x += rect.w + 2; row = Math.max(row, rect.h);
			for (let ty = -1; ty <= rect.h; ty++) for (let tx = -1; tx <= rect.w; tx++) {
				const u = clamp((tx + 0.5) / rect.w, 0, 1), v = clamp((ty + 0.5) / rect.h, 0, 1);
				const i = Math.min(nu - 1, Math.floor(u * nu)), j = Math.min(nv - 1, Math.floor(v * nv)), fu = u * nu - i, fv = v * nv - j;
				const bil = G => { const a = G[j][i], b = G[j][i + 1], c = G[j + 1][i], d = G[j + 1][i + 1]; return a.map((_, k) => (a[k] * (1 - fu) + b[k] * fu) * (1 - fv) + (c[k] * (1 - fu) + d[k] * fu) * fv); };
				const l = loc ? bil(loc) : [0, 0];
				const c = mat({ p: bil(P), n: V.norm(bil(N)), u, v, ca: Math.cos(u * 2 * Math.PI), cb: Math.sin(u * 2 * Math.PI), lx: l[0], ly: l[1] });
				const o = ((rect.y + ty) * this.tex + rect.x + tx) * 4;
				px[o] = clamp(c[0], 0, 255); px[o + 1] = clamp(c[1], 0, 255); px[o + 2] = clamp(c[2], 0, 255); px[o + 3] = 255;
			}
		}
		this.px = px; this.used = y + row;
		for (const b of this.bones) for (const q of b.quads) for (const vt of q.vs) vt.uv = [(vt.rect.x + vt.u * vt.rect.w) / this.tex, (vt.rect.y + vt.v * vt.rect.h) / this.tex];
		return this;
	}
	count() { return this.bones.reduce((s, b) => s + b.quads.length, 0); }
	write(mesh, png) {
		const out = [], i32 = v => { const b = Buffer.alloc(4); b.writeInt32BE(v); out.push(b); }, f = v => { const b = Buffer.alloc(4); b.writeFloatBE(v); out.push(b); };
		i32(this.bones.length);
		for (const b of this.bones) {
			const n = Buffer.from(b.name); const l = Buffer.alloc(2); l.writeUInt16BE(n.length); out.push(l, n); i32(b.parent); b.pivot.forEach(f);
			i32(b.quads.length);
			// a quad: 1 byte (outlined), then 4 x (position int16 / 400, normal int8 / 127, uv uint16 / 65535)
			for (const q of b.quads) { const o = Buffer.alloc(53); let i = o.writeInt8(q.line ? 1 : 0, 0); for (const v of q.vs) { for (const x of v.p) i = o.writeInt16BE(Math.round(x * 400), i); for (const x of v.n) i = o.writeInt8(Math.round(x * 127), i); for (const x of v.uv) i = o.writeUInt16BE(Math.round(x * 65535), i); } out.push(o); }
		}
		require('fs').writeFileSync(mesh, Buffer.concat(out));
		pnglib.write(png, this.tex, this.tex, this.px);
		require('fs').writeFileSync(png + '.mcmeta', `{ "texture": { "blur": ${!this.pixel} } }\n`);
	}
}

// ---- preview rasteriser
/** Renders models into one PNG. views: [{m, yaw (deg, 0 = front), x, y (screen px of the model origin), s (px per unit), pitch}] */
function preview(file, W, H, views, line = 0.16) {
	const SS = 2, w = W * SS, h = H * SS, col = new Float32Array(w * h * 3).fill(236), zb = new Float32Array(w * h).fill(-1e9);
	for (const vw of views) {
		const m = vw.m, cy = Math.cos(vw.yaw * Math.PI / 180), sy = Math.sin(vw.yaw * Math.PI / 180), pt = (vw.pitch || 0) * Math.PI / 180, cp = Math.cos(pt), sp = Math.sin(pt), S = vw.s * SS;
		const rot = p => { const x = p[0] * cy - p[2] * sy, z = p[0] * sy + p[2] * cy; return [x, p[1] * cp - z * sp, p[1] * sp + z * cp]; };
		const tri = (a, b, c, black) => {
			const A = a.s, B = b.s, C = c.s, area = (B[0] - A[0]) * (C[1] - A[1]) - (B[1] - A[1]) * (C[0] - A[0]);
			if (Math.abs(area) < 1e-6) return; if (black && area < 0) return; // screen y down: front faces are negative
			const x0 = Math.max(0, Math.floor(Math.min(A[0], B[0], C[0]))), x1 = Math.min(w - 1, Math.ceil(Math.max(A[0], B[0], C[0]))), y0 = Math.max(0, Math.floor(Math.min(A[1], B[1], C[1]))), y1 = Math.min(h - 1, Math.ceil(Math.max(A[1], B[1], C[1])));
			for (let y = y0; y <= y1; y++) for (let x = x0; x <= x1; x++) {
				const px = x + 0.5, py = y + 0.5, wb = ((px - A[0]) * (C[1] - A[1]) - (py - A[1]) * (C[0] - A[0])) / area, wc = ((B[0] - A[0]) * (py - A[1]) - (B[1] - A[1]) * (px - A[0])) / area, wa = 1 - wb - wc;
				if (wa < 0 || wb < 0 || wc < 0) continue;
				const z = A[2] * wa + B[2] * wb + C[2] * wc, o = y * w + x; if (z <= zb[o]) continue; zb[o] = z;
				if (black) { col[o * 3] = 30; col[o * 3 + 1] = 8; col[o * 3 + 2] = 24; continue; }
				const u = a.uv[0] * wa + b.uv[0] * wb + c.uv[0] * wc, v = a.uv[1] * wa + b.uv[1] * wb + c.uv[1] * wc, t = (Math.min(m.tex - 1, Math.floor(v * m.tex)) * m.tex + Math.min(m.tex - 1, Math.floor(u * m.tex))) * 4, l = a.l * wa + b.l * wb + c.l * wc;
				for (let k = 0; k < 3; k++) col[o * 3 + k] = m.px[t + k] * l;
			}
		};
		for (const bn of m.bones) for (const q of bn.quads) {
			const mk = k => q.vs.map(v => { const r = rot(V.add(v.p, V.mul(v.n, k))), n = rot(V.norm(V.add(v.n, [0, vw.m.soft || 0, 0]))); return { s: [vw.x * SS + r[0] * S, vw.y * SS - r[1] * S, r[2] * S], uv: v.uv, l: Math.min(1, 0.45 + 0.6 * (Math.max(0, V.dot(n, V.norm([0.2, 1, -0.7]))) + Math.max(0, V.dot(n, V.norm([-0.2, 1, 0.7]))))) }; });
			const a = mk(0); tri(a[0], a[1], a[2]); tri(a[0], a[2], a[3]);
			if (q.line && line) { const b = mk(vw.line || line); tri(b[0], b[1], b[2], true); tri(b[0], b[2], b[3], true); }
		}
	}
	const out = Buffer.alloc(W * H * 4);
	for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) { const o = (y * W + x) * 4; for (let k = 0; k < 3; k++) { let s = 0; for (let j = 0; j < SS; j++) for (let i = 0; i < SS; i++) s += col[((y * SS + j) * w + x * SS + i) * 3 + k]; out[o + k] = s / SS / SS; } out[o + 3] = 255; }
	pnglib.write(file, W, H, out);
}
const starPoly = (R, r = R * 0.42, n = 5) => Array.from({ length: n * 2 }, (_, i) => { const a = Math.PI * i / n, k = i % 2 ? r : R; return [Math.sin(a) * k, Math.cos(a) * k]; });
const heartPoly = s => Array.from({ length: 20 }, (_, i) => { const t = 2 * Math.PI * i / 20; return [s * Math.pow(Math.sin(t), 3), s * (13 * Math.cos(t) - 5 * Math.cos(2 * t) - 2 * Math.cos(3 * t) - Math.cos(4 * t)) / 16]; });
/** A frame at o facing along n (z axis), its y as close to up as possible, rolled by rot. */
function frame(o, n, rot = 0, up = [0, 1, 0]) {
	const z = V.norm(n); let x = V.cross(up, z); if (V.len(x) < 1e-3) x = V.cross([0, 0, -1], z); x = V.norm(x); const y = V.cross(z, x), c = Math.cos(rot), s = Math.sin(rot);
	return { o, x: V.add(V.mul(x, c), V.mul(y, s)), y: V.add(V.mul(y, c), V.mul(x, -s)), z };
}
module.exports = { V, clamp, smooth, hex, mix, shade, ramp, ink, star, Model, preview, starPoly, heartPoly, frame, PINK, HOT, PALE, NAVY, PURPLE, GOLD, SILVER, DARK, BLUE, INK };

// ---- shared by the Acts
const both = f => { f(1, 'L'); f(-1, 'R'); };
/** Smooth vertical loft sections through [y, rx, rz, x, z, e] keys. */
function stack(keys, n) {
	const out = [], N = keys.length - 1, g = i => keys[clamp(i, 0, N)];
	for (let k = 0; k <= n; k++) {
		const f = k / n * N, i = Math.min(N - 1, Math.floor(f)), t = f - i;
		const v = [0, 1, 2, 3, 4].map(a => { const p = [g(i - 1), g(i), g(i + 1), g(i + 2)].map(q => q[a] || 0); return 0.5 * (2 * p[1] + (p[2] - p[0]) * t + (2 * p[0] - 5 * p[1] + 4 * p[2] - p[3]) * t * t + (3 * p[1] - p[0] - 3 * p[2] + p[3]) * t * t * t); });
		const e = (g(i)[5] || 2) * (1 - t) + (g(i + 1)[5] || 2) * t;
		out.push({ c: [v[3], v[0], v[4]], a: [Math.max(1e-3, v[1]), 0, 0], b: [0, 0, Math.max(1e-3, v[2])], e });
	}
	return out;
}
const goldStar = (m, o, n, R, rot = 0, opt = {}) => m.plate(starPoly(R, R * 0.45), R * 0.3, R * 0.22, frame(o, n, rot), c => ink(GOLD(c), Math.abs(star(c.lx, c.ly, R, R * 0.45)), R * 0.09, hex(0x9A5A08), 0.8), opt);
const stud = (m, p, n, r, mat, key) => { const f = frame(p, n); return m.ell(p, [r, r * 0.55, r], mat, { ax: [f.x, f.z, f.y], nu: 7, nv: 3, key, line: r > 0.9 }); };
Object.assign(module.exports, { both, stack, goldStar, stud });

// ---- block paint, for Model.box
// [dark edge, shadow, base, light]
const BLOCK = { pink: [0x8E1E5C, 0xD0468C, 0xF070AC, 0xFFA6CE], hot: [0x6E1044, 0xA82A6E, 0xD84A90, 0xF078B0], deep: [0x4A0A30, 0x7C1A52, 0xA82C70, 0xC84C8C], lit: [0x8E1E5C, 0xDC5C9C, 0xF88ABC, 0xFFB8D8], pale: [0xA83C74, 0xE886B4, 0xFFB0D0, 0xFFD6E6],
	gold: [0x8A5608, 0xD89A18, 0xF8C830, 0xFFEC90], blue: [0x0C2244, 0x1E4C84, 0x3070B0, 0x62A0D8], navy: [0x060A20, 0x101A48, 0x1E2E70, 0x4A66B8], purple: [0x1E0A38, 0x44206C, 0x68389C, 0x9868CC], dark: [0x14060F, 0x1C0A16, 0x280E20, 0x38162C], silver: [0x4C5264, 0x8C94A6, 0xBCC4D2, 0xF0F4FA] };
const SIDE = { top: 1, front: 0.62, left: 0.45, right: 0.45, back: 0.4, bottom: 0.05 };
/** Block paint in pixels of size o.px: lit by face, lighter at the top edge, an inked outline (o.edge wide, 0: none); extra(c) paints over it. */
const block = (name, extra, o = {}) => c0 => {
	const px = o.px || 0.8, nx = Math.max(1, Math.round(2 * c0.hw / px)), ny = Math.max(1, Math.round(2 * c0.hh / px));
	const tx = clamp(Math.floor((c0.lx / c0.hw + 1) / 2 * nx), 0, nx - 1), ty = clamp(Math.floor((1 - c0.ly / c0.hh) / 2 * ny), 0, ny - 1);
	const c = Object.assign({}, c0, { tx, ty, nx, ny, lx: ((tx + 0.5) / nx * 2 - 1) * c0.hw, ly: (1 - (ty + 0.5) / ny * 2) * c0.hh });
	const q = extra && extra(c); if (q) return q;
	const p = BLOCK[name].map(hex), g = (Math.abs(Math.sin(tx * 12.9 + ty * 78.2 + c.f.length) * 43758.5) % 1 - 0.5) * 0.16, l = SIDE[c.f] + c.ly / c.hh * 0.2 + g;
	let k = l > 0.8 ? p[3] : l > 0.5 ? mix(p[2], p[3], (l - 0.5) * 1.6) : mix(p[1], p[2], l * 2);
	if (o.edge !== 0 && Math.min(c0.hw - Math.abs(c0.lx), c0.hh - Math.abs(c0.ly)) < (o.edge || 0.3)) k = mix(k, p[0], o.ink || 0.85);
	else if (ty === 0 && ny > 2 && c.f !== 'bottom') k = mix(k, p[3], 0.6);
	return k;
};
/** A point in frame T. */
const inT = (T, x, y, z) => V.add(T.o, V.add(V.mul(T.x, x), V.add(V.mul(T.y, y), V.mul(T.z, z))));
Object.assign(module.exports, { BLOCK, block, inT });
