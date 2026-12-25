// A small software rasteriser for the Hulkbuster V2 pictures: textured faces, smooth normals, sun shadow, sky light, contact darkening, bloom.
'use strict';
const L = require('../../lib_concept_models.js'); const LIN = new Float32Array(256); for (let i = 0; i < 256; i++) LIN[i] = Math.pow(i / 255, 2.2);
const norm = v => { const l = Math.hypot(...v) || 1; return v.map(x => x / l); }, dot = (a, b) => a[0] * b[0] + a[1] * b[1] + a[2] * b[2], cross = (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]], sub = (a, b) => [a[0] - b[0], a[1] - b[1], a[2] - b[2]];
// items: { faces, k (blocks per px), pos, yaw, flat:[r,g,b] (grey blockout), metal }   cam: { eye, look, fov } or { ortho: blocks high }
function render(items, cam, W0, H0, o = {}) {
	const S = o.ss || 2, W = W0 * S, H = H0 * S, dir = norm(sub(cam.look, cam.eye)), rt = norm(cross([0, 1, 0], dir)).map(v => -v), R = norm(cross(cam.up || [0, 1, 0], dir)), U = cross(dir, R);
	const sun = norm(o.sun || [-0.5, 0.75, -0.75]), sr = norm(cross([0, 1, 0], sun)), su = cross(sun, sr), SM = 1400, smap = new Float32Array(SM * SM).fill(-1e9), ext = o.shadow || 5, sc0 = o.center || cam.look;
	const f = cam.ortho ? 0 : 1 / Math.tan(cam.fov * Math.PI / 360), tris = [];
	for (const it of items) { const m = L.Ry((it.yaw || 0) * L.DEG), k = it.k || 1 / 16, q = it.pos || [0, 0, 0]; for (const F of it.faces) { const P = F.p.map(p => { const v = L.mv3(m, p); return [v[0] * k + q[0], v[1] * k + q[1], v[2] * k + q[2]]; }), N = F.n.map(n => L.mv3(m, n)); tris.push([P, N, F, it, 0, 1, 2], [P, N, F, it, 0, 2, 3]); } }
	const proj = p => { const v = sub(p, cam.eye), x = dot(v, R), y = dot(v, U), z = dot(v, dir); if (cam.ortho) { const s = H / cam.ortho; return [W / 2 + x * s, H / 2 - y * s, z, 1]; } const w = 1 / Math.max(0.01, z); return [W / 2 + x * w * f * H / 2, H / 2 - y * w * f * H / 2, z, w]; };
	const tri = (a, b, c, w, h, cb) => { const A = (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0]); if (Math.abs(A) < 1e-9) return; const x0 = Math.max(0, Math.floor(Math.min(a[0], b[0], c[0]))), x1 = Math.min(w - 1, Math.ceil(Math.max(a[0], b[0], c[0]))), y0 = Math.max(0, Math.floor(Math.min(a[1], b[1], c[1]))), y1 = Math.min(h - 1, Math.ceil(Math.max(a[1], b[1], c[1]))); for (let y = y0; y <= y1; y++) for (let x = x0; x <= x1; x++) { const X = x + 0.5, Y = y + 0.5; const u = ((b[0] - X) * (c[1] - Y) - (b[1] - Y) * (c[0] - X)) / A, v = ((c[0] - X) * (a[1] - Y) - (c[1] - Y) * (a[0] - X)) / A, t = 1 - u - v; if (u >= -1e-6 && v >= -1e-6 && t >= -1e-6) cb(x, y, u, v, t); } };
	const sp = p => { const v = sub(p, sc0); return [(dot(v, sr) / ext * 0.5 + 0.5) * SM, (dot(v, su) / ext * 0.5 + 0.5) * SM, dot(v, sun)]; };
	for (const [P, , F, , i, j, k] of tris) { const a = sp(P[i]), b = sp(P[j]), c = sp(P[k]); tri(a, b, c, SM, SM, (x, y, u, v, t) => { const z = a[2] * u + b[2] * v + c[2] * t; if (z > smap[y * SM + x]) smap[y * SM + x] = z; }); }
	const lit = (p, n) => { const s = sp(p), bias = 0.03 + 0.05 * (1 - Math.max(0, dot(n, sun))); let k = 0; for (let j = -1; j <= 1; j++) for (let i = -1; i <= 1; i++) { const x = Math.floor(s[0] + i * 1.6), y = Math.floor(s[1] + j * 1.6); if (x < 0 || y < 0 || x >= SM || y >= SM || smap[y * SM + x] < s[2] + bias) k++; } return k / 9; };
	const Z = new Float32Array(W * H).fill(1e9), ID = new Int32Array(W * H).fill(-1), BU = new Float32Array(W * H), BV = new Float32Array(W * H);
	const PT = tris.map(t => [proj(t[0][t[4]]), proj(t[0][t[5]]), proj(t[0][t[6]])]);
	tris.forEach((t, id) => { const [a, b, c] = PT[id]; if (!cam.ortho && (a[2] < 0.1 || b[2] < 0.1 || c[2] < 0.1)) return; tri(a, b, c, W, H, (x, y, u, v, w) => { const iw = a[3] * u + b[3] * v + c[3] * w, z = cam.ortho ? a[2] * u + b[2] * v + c[2] * w : 1 / iw, i = y * W + x; if (z < Z[i]) { Z[i] = z; ID[i] = id; BU[i] = a[3] * u / iw; BV[i] = b[3] * v / iw; } }); });
	const C = new Float32Array(W * H * 3), G = new Float32Array(W * H * 3), mask = new Uint8Array(W * H), bg = (o.bg || [0.2, 0.215, 0.25]), skyT = [0.5, 0.54, 0.62], skyB = [0.2, 0.21, 0.25], sunC = [2.0, 1.92, 1.8], rim = norm([0.8, 0.3, 0.7]);
	for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
		const i = y * W + x, id = ID[i]; let c;
		const px = cam.ortho ? 0 : (x + 0.5 - W / 2) / (f * H / 2), py = cam.ortho ? 0 : -(y + 0.5 - H / 2) / (f * H / 2), rd = cam.ortho ? dir : norm([0, 1, 2].map(k => dir[k] + R[k] * px + U[k] * py));
		if (id < 0) { c = bg.slice(); if (o.floor !== false && rd[1] < -1e-3) { const t = -cam.eye[1] / rd[1], p = [cam.eye[0] + rd[0] * t, 0, cam.eye[2] + rd[2] * t], s = lit(p, [0, 1, 0]), fd = Math.exp(-Math.max(0, t - (o.fog || 24)) * 0.09); const d = 0.115; c = c.map((v, k) => v + (d * (skyT[k] * 0.9 + sunC[k] * 0.75 * s) - v) * fd); } }
		else {
			mask[i] = 1; const [P, N, F, it, a, b, e] = tris[id], u = BU[i], v = BV[i], w = 1 - u - v, mixv = A => A[a].map((q, k) => q * u + A[b][k] * v + A[e][k] * w); let n = norm(mixv(N)); const p = mixv(P); let vd = cam.ortho ? dir : norm(sub(p, cam.eye)); if (dot(n, vd) > 0.12) n = n.map(q => -q);
			const M = F.M, uv = [0, 1].map(k => F.uv[a][k] * u + F.uv[b][k] * v + F.uv[e][k] * w), umin = Math.min(...F.uv.map(q => q[0])), umax = Math.max(...F.uv.map(q => q[0])), vmin = Math.min(...F.uv.map(q => q[1])), vmax = Math.max(...F.uv.map(q => q[1])); const tx = Math.max(Math.floor(umin + 1e-4), Math.min(Math.ceil(umax - 1e-4) - 1, Math.floor(uv[0]))), ty = Math.max(Math.floor(vmin + 1e-4), Math.min(Math.ceil(vmax - 1e-4) - 1, Math.floor(uv[1])));
			const ti = (ty * M.TW + tx) * 4; const al = it.flat ? it.flat : [LIN[M.tex[ti]], LIN[M.tex[ti + 1]], LIN[M.tex[ti + 2]]]; const nl = Math.max(0, dot(n, sun)) * lit(p.map((q, k) => q + n[k] * 0.02), n), hy = 0.5 + 0.5 * n[1], rl = Math.max(0, dot(n, rim)) * 0.4;
			c = al.map((q, k) => q * ((skyB[k] + (skyT[k] - skyB[k]) * hy) * 0.95 + sunC[k] * nl + [0.5, 0.7, 1][k] * rl));
			const mt = it.flat ? 0 : it.metal == null ? 0 : it.metal; if (mt) { const dn = dot(vd, n), rf = vd.map((q, k) => q - 2 * dn * n[k]), spc = Math.pow(Math.max(0, dot(rf, sun)), 14) * (nl > 0 ? 1 : 0) * 0.5 * mt, env = (0.05 + 0.25 * Math.pow(Math.max(0, 1 + dn), 3)) * Math.max(0, rf[1] * 0.6 + 0.45) * mt; c = c.map((q, k) => q + (al[k] * 0.8 + 0.06) * spc * sunC[k] + (al[k] * 0.8 + 0.05) * env * 1.5); }
			if (!it.flat && M.glow && M.glow[ti + 3] > 0 && it.lights !== false) { const g = [0, 1, 2].map(k => LIN[M.glow[ti + k]]); c = c.map((q, k) => q * 0.2 + g[k] * 1.5); for (let k = 0; k < 3; k++) G[i * 3 + k] = g[k]; }
		}
		C[i * 3] = c[0]; C[i * 3 + 1] = c[1]; C[i * 3 + 2] = c[2];
	}
	// contact darkening from the depth buffer
	const off = []; for (let k = 0; k < 14; k++) { const a = k * 2.4, r = (0.25 + 0.75 * k / 14) * H * 0.02; off.push([Math.round(Math.cos(a) * r), Math.round(Math.sin(a) * r)]); }
	for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) { const i = y * W + x; if (!mask[i]) continue; let k = 0; for (const [a, b] of off) { const X = x + a, Y = y + b; if (X < 0 || Y < 0 || X >= W || Y >= H) continue; const d = Z[i] - Z[Y * W + X]; if (d > 0.035 && d < 0.5) k++; } const s = 1 - 0.6 * k / off.length; C[i * 3] *= s; C[i * 3 + 1] *= s; C[i * 3 + 2] *= s; }
	const e1 = Float32Array.from(G); for (let k = 0; k < 3; k++) L.boxBlur(e1, W, H, Math.max(1, Math.round(H * 0.007)), 3); const px = Buffer.alloc(W0 * H0 * 4, 255), mk = new Uint8Array(W0 * H0);
	for (let y = 0; y < H0; y++) for (let x = 0; x < W0; x++) { const a = [0, 0, 0]; let m = 0; for (let j = 0; j < S; j++) for (let i = 0; i < S; i++) { const q = ((y * S + j) * W + x * S + i); m += mask[q]; for (let k = 0; k < 3; k++) { let v = C[q * 3 + k] + e1[q * 3 + k] * 0.7; v = v < 0.6 ? v : 0.6 + 0.4 * (1 - Math.exp(-(v - 0.6) / 0.4)); a[k] += v; } } const i = (y * W0 + x) * 4; for (let k = 0; k < 3; k++) px[i + k] = Math.max(0, Math.min(255, Math.round(255 * Math.pow(a[k] / S / S, 1 / 2.2)))); mk[y * W0 + x] = m * 2 >= S * S ? 1 : 0; }
	return { W: W0, H: H0, px, mask: mk };
}
const orbit = (yaw, pitch, dist, look) => { const a = yaw * L.DEG, b = pitch * L.DEG; return { eye: [look[0] + Math.sin(a) * Math.cos(b) * dist, look[1] + Math.sin(b) * dist, look[2] - Math.cos(a) * Math.cos(b) * dist], look }; };
module.exports = { render, orbit };
