'use strict';
const V = {
	sub: (a, b) => [a[0] - b[0], a[1] - b[1], a[2] - b[2]], add: (a, b) => [a[0] + b[0], a[1] + b[1], a[2] + b[2]], mul: (a, k) => [a[0] * k, a[1] * k, a[2] * k],
	dot: (a, b) => a[0] * b[0] + a[1] * b[1] + a[2] * b[2], cross: (a, b) => [a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]],
	len: a => Math.hypot(a[0], a[1], a[2]), norm: a => { const l = Math.hypot(a[0], a[1], a[2]) || 1; return [a[0] / l, a[1] / l, a[2] / l]; },
	mix: (a, b, t) => a.map((v, i) => v + (b[i] - v) * t),
};
const M4 = {  // column-major
	mul(a, b) { const r = new Float32Array(16); for (let c = 0; c < 4; c++) for (let i = 0; i < 4; i++) { let s = 0; for (let k = 0; k < 4; k++) s += a[k * 4 + i] * b[c * 4 + k]; r[c * 4 + i] = s; } return r; },
	persp(fov, asp, n, f) { const t = 1 / Math.tan(fov * Math.PI / 360), r = new Float32Array(16); r[0] = t / asp; r[5] = t; r[10] = (f + n) / (n - f); r[11] = -1; r[14] = 2 * f * n / (n - f); return r; },
	ortho(l, r, b, t, n, f) { const m = new Float32Array(16); m[0] = 2 / (r - l); m[5] = 2 / (t - b); m[10] = -2 / (f - n); m[12] = -(r + l) / (r - l); m[13] = -(t + b) / (t - b); m[14] = -(f + n) / (f - n); m[15] = 1; return m; },
	look(e, c, up) { const z = V.norm(V.sub(e, c)), x = V.norm(V.cross(up, z)), y = V.cross(z, x); return new Float32Array([x[0], y[0], z[0], 0, x[1], y[1], z[1], 0, x[2], y[2], z[2], 0, -V.dot(x, e), -V.dot(y, e), -V.dot(z, e), 1]); },
	inv(m) { const a = Array.from(m), r = [1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1]; for (let i = 0; i < 4; i++) { let p = i; for (let j = i; j < 4; j++) if (Math.abs(a[i * 4 + j]) > Math.abs(a[i * 4 + p])) p = j; if (p !== i) for (let k = 0; k < 4; k++) { [a[k * 4 + i], a[k * 4 + p]] = [a[k * 4 + p], a[k * 4 + i]];[r[k * 4 + i], r[k * 4 + p]] = [r[k * 4 + p], r[k * 4 + i]]; } const d = a[i * 4 + i]; for (let k = 0; k < 4; k++) { a[k * 4 + i] /= d; r[k * 4 + i] /= d; } for (let j = 0; j < 4; j++) if (j !== i) { const f = a[i * 4 + j]; for (let k = 0; k < 4; k++) { a[k * 4 + j] -= f * a[k * 4 + i]; r[k * 4 + j] -= f * r[k * 4 + i]; } } } return new Float32Array(r); },
};
const clamp = (v, a = 0, b = 1) => v < a ? a : v > b ? b : v, lerp = (a, b, t) => a + (b - a) * t;
const smooth = (a, b, x) => { const t = clamp((x - a) / (b - a)); return t * t * (3 - 2 * t); };
function hash(x, y, z) { let h = (Math.imul(x | 0, 374761393) + Math.imul(y | 0, 668265263) + Math.imul(z | 0, 1440662683)) | 0; h = Math.imul(h ^ (h >>> 13), 1274126177); return ((h ^ (h >>> 16)) >>> 0) / 4294967296; }
function noise2(x, z) { const xi = Math.floor(x), zi = Math.floor(z), s = t => t * t * (3 - 2 * t), a = s(x - xi), b = s(z - zi); return lerp(lerp(hash(xi, 7, zi), hash(xi + 1, 7, zi), a), lerp(hash(xi, 7, zi + 1), hash(xi + 1, 7, zi + 1), a), b); }
function rng(seed) { let s = seed >>> 0 || 1; return () => { s = (s + 0x6D2B79F5) | 0; let t = Math.imul(s ^ (s >>> 15), 1 | s); t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t; return ((t ^ (t >>> 14)) >>> 0) / 4294967296; }; }
/** Smooth path through timed keys [[t, [values...]], ...] (Catmull-Rom on uneven times). */
function path(keys, t) {
	if (t <= keys[0][0]) return keys[0][1]; const n = keys.length; if (t >= keys[n - 1][0]) return keys[n - 1][1];
	let i = 0; while (t > keys[i + 1][0]) i++;
	const k = j => keys[clamp(j, 0, n - 1)], [t1, p1] = k(i), [t2, p2] = k(i + 1), [t0, p0] = k(i - 1), [t3, p3] = k(i + 2), h = t2 - t1, u = (t - t1) / h, u2 = u * u, u3 = u2 * u;
	return p1.map((a, d) => { const b = p2[d], m1 = i > 0 ? (b - p0[d]) / (t2 - t0) * h : 0, m2 = i < n - 2 ? (p3[d] - a) / (t3 - t1) * h : 0; return (2 * u3 - 3 * u2 + 1) * a + (u3 - 2 * u2 + u) * m1 + (-2 * u3 + 3 * u2) * b + (u3 - u2) * m2; });
}
