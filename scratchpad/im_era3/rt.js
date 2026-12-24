// Small CPU ray tracer for the Iron Man Era III (Sentry Age) concept pictures.
// It draws the same boxes + textures a GeckoLib model has (lib_concept_models.Model), so a picture shows the buildable model.
// Scenes are plain functions (scenes.js); each worker rebuilds the scene and renders interleaved rows into shared memory.
'use strict';
const { Worker, isMainThread, workerData, parentPort } = require('worker_threads');
const os = require('os');
const path = require('path');
const L = require('../lib_concept_models.js');
const F = L.FACES;
const FN = { north: [0, 0, -1], south: [0, 0, 1], east: [1, 0, 0], west: [-1, 0, 0], up: [0, 1, 0], down: [0, -1, 0] };
const LIN = new Float32Array(256); for (let i = 0; i < 256; i++) LIN[i] = Math.pow(i / 255, 2.2);
const lin = c => [LIN[c[0] | 0], LIN[c[1] | 0], LIN[c[2] | 0]];
const norm = v => { const l = Math.hypot(v[0], v[1], v[2]) || 1; return [v[0] / l, v[1] / l, v[2] / l]; };
const sub = (a, b) => [a[0] - b[0], a[1] - b[1], a[2] - b[2]];
const dot = (a, b) => a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
const cross = (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]];

// world transform of an item, for placing effects on a posed bone: at(item, bone, [x,y,z] in model px) -> world point
function at(it, bone, q) {
	const W = it.model.world(it.pose || {}, it.root || [0, 0, 0]);
	const p = L.affApply(W[bone], q);
	const k = it.scale || 1 / 16, R = L.Ry((it.yaw || 0) * L.DEG), v = L.mv3(R, p), o = it.pos || [0, 0, 0];
	return [v[0] * k + o[0], v[1] * k + o[1], v[2] * k + o[2]];
}

function compile(items) {
	const boxes = [];
	for (const it of items) {
		const M = it.model, W = M.world(it.pose || {}, it.root || [0, 0, 0]);
		const R = L.Ry((it.yaw || 0) * L.DEG), k = it.scale || 1 / 16, o = it.pos || [0, 0, 0];
		for (const c of M.cubes()) {
			if (it.hide && it.hide(c)) continue;
			const a = M.cubeWorld(c, W);
			const m = L.mm3(R, a.m), t0 = L.mv3(R, a.t);
			const t = [t0[0] * k + o[0], t0[1] * k + o[1], t0[2] * k + o[2]];
			const lo = [1e9, 1e9, 1e9], hi = [-1e9, -1e9, -1e9];
			for (const x of [c.from[0], c.to[0]]) for (const y of [c.from[1], c.to[1]]) for (const z of [c.from[2], c.to[2]]) {
				for (let i = 0; i < 3; i++) { const v = (m[i][0] * x + m[i][1] * y + m[i][2] * z) * k + t[i]; if (v < lo[i]) lo[i] = v; if (v > hi[i]) hi[i] = v; }
			}
			const inv = [];
			for (let i = 0; i < 3; i++) inv.push(m[0][i] / k, m[1][i] / k, m[2][i] / k, -(m[0][i] * t[0] + m[1][i] * t[1] + m[2][i] * t[2]) / k);
			boxes.push({ inv, f: c.from, t: c.to, m, lo, hi, uv: F.map(f => c.uv[f]), M, metal: it.metal == null ? 0 : it.metal, alpha: it.alpha == null ? 1 : it.alpha, ghost: it.ghost || null, tint: it.tint || null });
		}
	}
	const nodes = [];
	const build = list => {
		const n = { lo: [1e9, 1e9, 1e9], hi: [-1e9, -1e9, -1e9], l: -1, r: -1, b: null };
		const id = nodes.push(n) - 1;
		for (const b of list) for (let i = 0; i < 3; i++) { n.lo[i] = Math.min(n.lo[i], b.lo[i]); n.hi[i] = Math.max(n.hi[i], b.hi[i]); }
		if (list.length <= 3) { n.b = list; return id; }
		const e = [0, 1, 2].map(i => n.hi[i] - n.lo[i]), ax = e.indexOf(Math.max(...e));
		list.sort((a, b) => a.lo[ax] + a.hi[ax] - b.lo[ax] - b.hi[ax]);
		const h = list.length >> 1;
		n.l = build(list.slice(0, h)); n.r = build(list.slice(h));
		return id;
	};
	if (boxes.length) build(boxes);
	return nodes;
}

let SEED = 1;
const rnd = () => { SEED = (SEED + 0x6D2B79F5) | 0; let t = Math.imul(SEED ^ (SEED >>> 15), 1 | SEED); t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t; return ((t ^ (t >>> 14)) >>> 0) / 4294967296; };

const H = { t: 0, box: null, face: 0, ti: 0 };
const stack = new Int32Array(128);
// nearest hit (any = true: stop at the first blocker). Fills H. Cut-out texels and see-through items let the ray on.
function trace(nodes, ox, oy, oz, dx, dy, dz, tmax, any) {
	H.t = tmax; H.box = null;
	if (!nodes.length) return false;
	const ix = 1 / (dx || 1e-12), iy = 1 / (dy || 1e-12), iz = 1 / (dz || 1e-12);
	let sp = 0; stack[sp++] = 0;
	while (sp) {
		const n = nodes[stack[--sp]];
		let a = (n.lo[0] - ox) * ix, b = (n.hi[0] - ox) * ix; let t0 = Math.min(a, b), t1 = Math.max(a, b);
		a = (n.lo[1] - oy) * iy; b = (n.hi[1] - oy) * iy; t0 = Math.max(t0, Math.min(a, b)); t1 = Math.min(t1, Math.max(a, b));
		a = (n.lo[2] - oz) * iz; b = (n.hi[2] - oz) * iz; t0 = Math.max(t0, Math.min(a, b)); t1 = Math.min(t1, Math.max(a, b));
		if (t1 < Math.max(t0, 0) || t0 > H.t) continue;
		if (!n.b) { stack[sp++] = n.l; stack[sp++] = n.r; continue; }
		for (const q of n.b) {
			const I = q.inv;
			const lx = I[0] * ox + I[1] * oy + I[2] * oz + I[3], ly = I[4] * ox + I[5] * oy + I[6] * oz + I[7], lz = I[8] * ox + I[9] * oy + I[10] * oz + I[11];
			const vx = I[0] * dx + I[1] * dy + I[2] * dz || 1e-12, vy = I[4] * dx + I[5] * dy + I[6] * dz || 1e-12, vz = I[8] * dx + I[9] * dy + I[10] * dz || 1e-12;
			let tn = -1e9, tf = 1e9, fn = 0, ff = 0;
			a = (q.f[0] - lx) / vx; b = (q.t[0] - lx) / vx;
			if (a < b) { tn = a; fn = 3; tf = b; ff = 2; } else { tn = b; fn = 2; tf = a; ff = 3; }
			a = (q.f[1] - ly) / vy; b = (q.t[1] - ly) / vy;
			if (a < b) { if (a > tn) { tn = a; fn = 5; } if (b < tf) { tf = b; ff = 4; } } else { if (b > tn) { tn = b; fn = 4; } if (a < tf) { tf = a; ff = 5; } }
			a = (q.f[2] - lz) / vz; b = (q.t[2] - lz) / vz;
			if (a < b) { if (a > tn) { tn = a; fn = 0; } if (b < tf) { tf = b; ff = 1; } } else { if (b > tn) { tn = b; fn = 1; } if (a < tf) { tf = a; ff = 0; } }
			if (tf < tn || tf < 1e-5) continue;
			for (let side = 0; side < 2; side++) {
				const t = side ? tf : tn, f = side ? ff : fn;
				if (t < 1e-5 || t >= H.t) continue;
				const x = lx + vx * t, y = ly + vy * t, z = lz + vz * t;
				const A = q.f, B = q.t; let s, v;
				switch (f) {
					case 0: s = (x - A[0]) / (B[0] - A[0]); v = (B[1] - y) / (B[1] - A[1]); break;
					case 1: s = (B[0] - x) / (B[0] - A[0]); v = (B[1] - y) / (B[1] - A[1]); break;
					case 2: s = (z - A[2]) / (B[2] - A[2]); v = (B[1] - y) / (B[1] - A[1]); break;
					case 3: s = (B[2] - z) / (B[2] - A[2]); v = (B[1] - y) / (B[1] - A[1]); break;
					case 4: s = (B[0] - x) / (B[0] - A[0]); v = (z - A[2]) / (B[2] - A[2]); break;
					default: s = (B[0] - x) / (B[0] - A[0]); v = (B[2] - z) / (B[2] - A[2]);
				}
				const ti = q.M.texel(q.uv[f], s, v);
				if (q.M.tex[ti + 3] < 128) continue;
				if (q.alpha < 1 && (any || rnd() > q.alpha)) continue;
				H.t = t; H.box = q; H.face = f; H.ti = ti;
				if (any) return true;
				break;
			}
		}
	}
	return H.box !== null;
}

// ---------------------------------------------------------------- one scene, some rows
function renderRows(sc, W, Hh, y0, step, out, emi, mask) {
	const nodes = compile(sc.items), marks = sc.marks ? sc.marks.map(m => compile([m])) : [];
	const cam = sc.cam, eye = cam.eye, dir = norm(sub(cam.look, eye));
	const right = norm(cross(cam.up || [0, 1, 0], dir)), up = cross(dir, right);
	const th = Math.tan((cam.fov || 30) * Math.PI / 360), asp = W / Hh;
	const sun = norm(sc.sun || [-0.45, 0.75, -0.6]), sunC = sc.sunCol || [2.1, 2.0, 1.85];
	const rim = norm(sc.rim || [0.8, 0.35, 0.6]), rimC = sc.rimCol || [0.5, 0.7, 1.0];
	const skyT = sc.skyTop || [0.42, 0.46, 0.55], skyB = sc.skyBot || [0.16, 0.17, 0.2];
	const ambK = sc.amb == null ? 0.9 : sc.amb;
	const fx = sc.fx || [], lights = sc.lights || [], fog = sc.fog;
	const n = sc.spp || 3;
	const bg = sc.bg || ((d) => { const t = Math.max(0, Math.min(1, 0.5 + d[1] * 1.6)); return [0, 1, 2].map(i => skyB[i] + (skyT[i] - skyB[i]) * t); });
	for (let y = y0; y < Hh; y += step) for (let x = 0; x < W; x++) {
		SEED = (y * W + x) * 7919 + 13;
		let R = 0, G = 0, B = 0, eR = 0, eG = 0, eB = 0;
		for (let sy = 0; sy < n; sy++) for (let sx = 0; sx < n; sx++) {
			const px = ((x + (sx + 0.5) / n) / W * 2 - 1) * th * asp, py = (1 - (y + (sy + 0.5) / n) / Hh * 2) * th;
			const d = norm([dir[0] + right[0] * px + up[0] * py, dir[1] + right[1] * px + up[1] * py, dir[2] + right[2] * px + up[2] * py]);
			let c, tHit = 1e6, eA = 0, eBb = 0, eC = 0;
			if (trace(nodes, eye[0], eye[1], eye[2], d[0], d[1], d[2], 1e6, false)) {
				const t = H.t, q = H.box, ti = H.ti, fnv = FN[F[H.face]];
				tHit = t;
				let N = [q.m[0][0] * fnv[0] + q.m[0][1] * fnv[1] + q.m[0][2] * fnv[2], q.m[1][0] * fnv[0] + q.m[1][1] * fnv[1] + q.m[1][2] * fnv[2], q.m[2][0] * fnv[0] + q.m[2][1] * fnv[1] + q.m[2][2] * fnv[2]];
				if (dot(N, d) > 0) N = [-N[0], -N[1], -N[2]];
				const P = [eye[0] + d[0] * t + N[0] * 0.003, eye[1] + d[1] * t + N[1] * 0.003, eye[2] + d[2] * t + N[2] * 0.003];
				const T = q.M.tex, g = q.M.glow;
				let al = [LIN[T[ti]], LIN[T[ti + 1]], LIN[T[ti + 2]]];
				if (q.tint) al = [al[0] * q.tint[0], al[1] * q.tint[1], al[2] * q.tint[2]];
				let nl = Math.max(0, dot(N, sun));
				if (nl > 0) { const j = sc.soft == null ? 0.05 : sc.soft; const s = norm([sun[0] + (rnd() - 0.5) * j, sun[1] + (rnd() - 0.5) * j, sun[2] + (rnd() - 0.5) * j]); if (trace(nodes, P[0], P[1], P[2], s[0], s[1], s[2], 200, true)) nl = 0; }
				let ao = 0;
				for (let k = 0; k < 2; k++) { const u1 = rnd() * 2 - 1, ph = rnd() * 6.2832, r = Math.sqrt(1 - u1 * u1); const s = norm([N[0] + r * Math.cos(ph) * 0.98, N[1] + u1 * 0.98, N[2] + r * Math.sin(ph) * 0.98]); if (!trace(nodes, P[0], P[1], P[2], s[0], s[1], s[2], sc.aoR || 1.2, true)) ao += 0.5; }
				ao = 0.25 + 0.75 * ao;
				const hy = 0.5 + 0.5 * N[1], rl = Math.max(0, dot(N, rim));
				const li = [0, 1, 2].map(i => (skyB[i] + (skyT[i] - skyB[i]) * hy) * ambK * ao + sunC[i] * nl + rimC[i] * rl * (sc.rimK == null ? 0.35 : sc.rimK) * ao);
				for (const l of lights) { const v = sub(l.p, P), dd = Math.hypot(v[0], v[1], v[2]), k = Math.max(0, dot(N, v) / dd) * (l.k || 1) / (1 + dd * dd * (l.q || 0.35)); li[0] += l.c[0] * k; li[1] += l.c[1] * k; li[2] += l.c[2] * k; }
				c = [al[0] * li[0], al[1] * li[1], al[2] * li[2]];
				if (q.metal) { // polished plate: a sharp key highlight + a soft sky reflection
					const dn = dot(d, N), rf = [d[0] - 2 * dn * N[0], d[1] - 2 * dn * N[1], d[2] - 2 * dn * N[2]];
					const sp = Math.pow(Math.max(0, dot(rf, sun)), 18) * (nl > 0 ? 1 : 0) * 0.8 * q.metal;
					const env = (0.06 + 0.3 * Math.pow(1 + dn, 3)) * Math.max(0, rf[1] * 0.6 + 0.45) * ao * q.metal;
					for (let i = 0; i < 3; i++) c[i] += (al[i] * 0.75 + 0.12) * sp * sunC[i] + (al[i] * 0.7 + 0.1) * env * skyT[i] * 3;
				}
				if (g && g[ti + 3] > 0) { const e = [LIN[g[ti]], LIN[g[ti + 1]], LIN[g[ti + 2]]]; const ek = (sc.glowK || 1) * g[ti + 3] / 255; c = [e[0] * 1.5 * ek + c[0] * 0.2, e[1] * 1.5 * ek + c[1] * 0.2, e[2] * 1.5 * ek + c[2] * 0.2]; eA += e[0] * ek; eBb += e[1] * ek; eC += e[2] * ek; }
				if (q.ghost) { const fr = Math.pow(1 - Math.abs(dot(N, d)), 2) + 0.1; for (let i = 0; i < 3; i++) c[i] = c[i] * 0.8 + q.ghost[i] * fr; }
			} else c = bg(d, eye);
			if (fog) { const k = 1 - Math.exp(-Math.max(0, Math.min(tHit, 300) - (fog.near || 0)) * fog.k); c = [0, 1, 2].map(i => c[i] + (fog.c[i] - c[i]) * k); }
			for (const e of fx) {
				let k = 0, core = 0;
				if (e.type === 'beam' || e.type === 'glow') {
					const a = e.a, v = e.type === 'glow' ? [0, 0, 0] : sub(e.b, e.a), w0 = sub(eye, a);
					const A = 1, b = dot(d, v), cc = dot(v, v), dd = dot(d, w0), ee = dot(v, w0), den = A * cc - b * b;
					let s = cc < 1e-9 ? 0 : den < 1e-9 ? 0 : (ee - b * dd) / den; s = Math.max(0, Math.min(1, s));
					const t = b * s - dd;
					if (t < 0 || t > tHit + 0.12) continue;
					const p = [eye[0] + d[0] * t - a[0] - v[0] * s, eye[1] + d[1] * t - a[1] - v[1] * s, eye[2] + d[2] * t - a[2] - v[2] * s];
					const m = Math.hypot(p[0], p[1], p[2]) / (e.r1 != null ? e.r + (e.r1 - e.r) * s : e.r);
					k = Math.exp(-m * m) * (e.k || 1); core = Math.exp(-m * m * 8) * (e.core == null ? 1 : e.core) * (e.k || 1);
				} else if (e.type === 'ring') {
					const N = e.n || [0, 1, 0], dn = dot(d, N); if (Math.abs(dn) < 1e-5) continue;
					const t = dot(sub(e.c, eye), N) / dn; if (t < 0 || t > tHit + 0.05) continue;
					const r = Math.hypot(eye[0] + d[0] * t - e.c[0], eye[1] + d[1] * t - e.c[1], eye[2] + d[2] * t - e.c[2]);
					k = Math.exp(-Math.pow((r - e.r) / e.w, 2)) * (e.k || 1); if (e.fill && r < e.r) k += e.fill;
				} else if (e.type === 'dome') {
					const w0 = sub(eye, e.c), b = dot(d, w0), cc = dot(w0, w0) - e.r * e.r, disc = b * b - cc; if (disc < 0) continue;
					const sq = Math.sqrt(disc);
					for (const t of [-b - sq, -b + sq]) {
						if (t < 0 || t > tHit) continue;
						const p = [w0[0] + d[0] * t, w0[1] + d[1] * t, w0[2] + d[2] * t];
						if (p[1] < (e.floor || 0)) continue;
						const nn = [p[0] / e.r, p[1] / e.r, p[2] / e.r], fr = 1 - Math.abs(dot(nn, d));
						// hexagon seams on an unrolled map
						const lat = Math.asin(nn[1]), lon = Math.atan2(nn[0], nn[2]); const S = e.cells || 9;
						const uu = lon * S * 0.62, vv = lat * S * 0.72; const row = Math.round(vv), cx = Math.round(uu - (row & 1) * 0.5) + (row & 1) * 0.5;
						const hx = Math.abs(uu - cx), hy = Math.abs(vv - row); const hd = Math.max(hx, hx * 0.5 + hy * 0.87);
						const seam = lat < 1.25 ? L.smooth(0.43, 0.5, hd) : 0;
						k += (0.05 + 0.9 * Math.pow(fr, 3) + 0.16 * seam) * (e.k || 1);
						if (e.hits) for (const h of e.hits) { const dh = Math.hypot(p[0] + e.c[0] - h[0], p[1] + e.c[1] - h[1], p[2] + e.c[2] - h[2]); k += (e.k || 1) * (0.9 * Math.exp(-dh * dh * 3) + 0.5 * Math.exp(-Math.pow((dh - 0.9) / 0.09, 2))); }
					}
				}
				if (!k && !core) continue;
				const q = [e.col[0] * k + core, e.col[1] * k + core, e.col[2] * k + core];
				c = [c[0] + q[0], c[1] + q[1], c[2] + q[2]];
				const ek = e.bloom == null ? 0.5 : e.bloom; eA += q[0] * ek; eBb += q[1] * ek; eC += q[2] * ek;
			}
			R += c[0]; G += c[1]; B += c[2]; eR += eA; eG += eBb; eB += eC;
			if (sx === 1 && sy === 1) for (let m = 0; m < marks.length; m++) if (trace(marks[m], eye[0], eye[1], eye[2], d[0], d[1], d[2], 1e6, false)) { mask[y * W + x] = m + 1; if (H.t < tHit + 0.1) mask[y * W + x] |= 128; break; }
		}
		const i = (y * W + x) * 3, k = 1 / (n * n);
		out[i] = R * k; out[i + 1] = G * k; out[i + 2] = B * k; emi[i] = eR * k; emi[i + 1] = eG * k; emi[i + 2] = eB * k;
	}
}

module.exports = { render, at, lin, norm, sub, dot, cross };
if (!isMainThread && workerData && workerData.rt) {
	const { scenes, name, arg, W, H: Hh, y0, step, a, b, m } = workerData;
	renderRows(require(scenes).build(name, arg), W, Hh, y0, step, new Float32Array(a), new Float32Array(b), new Uint8Array(m));
	parentPort.postMessage('ok');
}

// render(scene name, arg) -> { W, H, px: RGB bytes }
async function render(scenes, name, arg, W, Hh, sc) {
	const a = new SharedArrayBuffer(W * Hh * 12), b = new SharedArrayBuffer(W * Hh * 12), m = new SharedArrayBuffer(W * Hh);
	const n = Math.max(2, Math.min(10, Math.floor(os.cpus().length * 0.6)));
	await Promise.all(Array.from({ length: n }, (_, i) => new Promise((ok, no) => {
		const w = new Worker(__filename, { workerData: { rt: true, scenes, name, arg, W, H: Hh, y0: i, step: n, a, b, m } });
		w.on('message', ok); w.on('error', no);
	})));
	const col = new Float32Array(a), emi = new Float32Array(b), mask = new Uint8Array(m);
	const s = Hh / 1000, e1 = Float32Array.from(emi), e2 = Float32Array.from(emi);
	for (let k = 0; k < 3; k++) { L.boxBlur(e1, W, Hh, Math.max(1, Math.round(4 * s)), 3); L.boxBlur(e2, W, Hh, Math.max(1, Math.round(18 * s)), 3); }
	const bk = sc.bloom == null ? 1 : sc.bloom;
	for (let i = 0; i < col.length; i++) col[i] += (e1[i] * 0.55 + e2[i] * 0.5) * bk;
	if (sc.marks) { // the outline of what the Wraith has marked, drawn through walls
		const r = Math.max(2, Math.round(2.6 * s)), mc = sc.markCol || [0.75, 0.3, 1.6];
		for (let y = 0; y < Hh; y++) for (let x = 0; x < W; x++) {
			const v = mask[y * W + x] & 127; let edge = 0;
			for (let j = -r; j <= r; j++) for (let k = -r; k <= r; k++) { const X = x + k, Y = y + j; if (X < 0 || Y < 0 || X >= W || Y >= Hh || j * j + k * k > r * r) continue; if ((mask[Y * W + X] & 127) !== v) edge = 1; }
			const i = (y * W + x) * 3; const f = v ? 0.16 : 0;
			for (let c = 0; c < 3; c++) col[i + c] = col[i + c] * (edge ? 0.2 : 1) + mc[c] * (edge ? 1 : f);
		}
	}
	const px = Buffer.alloc(W * Hh * 3);
	const ex = sc.exposure || 1;
	for (let i = 0; i < px.length; i++) { let v = col[i] * ex; v = v < 0.6 ? v : 0.6 + 0.4 * (1 - Math.exp(-(v - 0.6) / 0.4)); px[i] = Math.max(0, Math.min(255, Math.round(255 * Math.pow(Math.max(0, v), 1 / 2.2)))); }
	return { W, H: Hh, px };
}
