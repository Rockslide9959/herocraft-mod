// v0.18.2 Eclipse Toad: measures how well hit-boxes cover the posed model (prototype of ToadPose.java). node scratchpad/eclipse_toad_v0182_hitboxes.js [old]
'use strict';
const R = '../src/main/resources/assets/projecthero/', G = require(R + 'geo/eclipse_toad.geo.json')['minecraft:geometry'][0], AN = require(R + 'animations/eclipse_toad.animation.json').animations;
const PX = 1 / 4.7, D = Math.PI / 180;
const mul = (a, b) => { const o = new Array(12); for (let r = 0; r < 3; r++) for (let c = 0; c < 4; c++) o[r * 4 + c] = a[r * 4] * b[c] + a[r * 4 + 1] * b[4 + c] + a[r * 4 + 2] * b[8 + c] + (c === 3 ? a[r * 4 + 3] : 0); return o; };
const ap = (m, p) => [0, 1, 2].map(r => m[r * 4] * p[0] + m[r * 4 + 1] * p[1] + m[r * 4 + 2] * p[2] + m[r * 4 + 3]);
// translate(pos + pivot) Rz Ry Rx scale translate(-pivot), in GeckoLib's baked space
function mat(pv, rot, pos, sc) {
	const [x, y, z] = rot, cx = Math.cos(x), sx = Math.sin(x), cy = Math.cos(y), sy = Math.sin(y), cz = Math.cos(z), sz = Math.sin(z);
	const m = [cz * cy, cz * sy * sx - sz * cx, cz * sy * cx + sz * sx, 0, sz * cy, sz * sy * sx + cz * cx, sz * sy * cx - cz * sx, 0, -sy, cy * sx, cy * cx, 0];
	for (let r = 0; r < 3; r++) { for (let c = 0; c < 3; c++) m[r * 4 + c] *= sc[c]; m[r * 4 + 3] = pv[r] + pos[r] - m[r * 4] * pv[0] - m[r * 4 + 1] * pv[1] - m[r * 4 + 2] * pv[2]; }
	return m;
}
const gr = r => r ? [-r[0] * D, -r[1] * D, r[2] * D] : [0, 0, 0];
const bones = G.bones.map(b => ({ name: b.name, parent: b.parent, pv: [-b.pivot[0], b.pivot[1], b.pivot[2]], rot: gr(b.rotation), cubes: (b.cubes || []).map(c => ({ o: [-(c.origin[0] + c.size[0]), c.origin[1], c.origin[2]], s: c.size, m: mat([-(c.pivot || [0])[0], (c.pivot || [0, 0])[1], (c.pivot || [0, 0, 0])[2]], gr(c.rotation), [0, 0, 0], [1, 1, 1]) })) }));
const val = (ch, t, d) => { if (!ch) return d; if (Array.isArray(ch)) return ch; const k = ch._ || (ch._ = null, Object.defineProperty(ch, '_', { enumerable: false, value: Object.entries(ch).filter(e => e[0] !== '_').map(([a, v]) => [+a * 20, v]) }), ch._); if (t <= k[0][0]) return k[0][1]; for (let i = 1; i < k.length; i++) if (t <= k[i][0]) { const f = (t - k[i - 1][0]) / (k[i][0] - k[i - 1][0]); return k[i][1].map((v, j) => k[i - 1][1][j] + (v - k[i - 1][1][j]) * f); } return k[k.length - 1][1]; };
function pose(clip, t) { const A = AN['animation.eclipse_toad.' + clip].bones, W = {}; for (const b of bones) { const c = A[b.name] || {}, r = gr(val(c.rotation, t, [0, 0, 0])), p = val(c.position, t, [0, 0, 0]), s = val(c.scale, t, [1, 1, 1]); const l = mat(b.pv, b.rot.map((v, i) => v + r[i]), [-p[0], p[1], p[2]], s); W[b.name] = b.parent ? mul(W[b.parent], l) : l; } return W; }
// ---------------------------------------------------------------- chunks: [bones, cells right, up, back]
const GROUPS = require('./eclipse_toad_v0182_hitbox_groups.json');
const STEP = 3, PAD = 0.05;
const chunks = [], DIRS = []; for (let i = 0; i < 80; i++) { const y = 1 - 2 * (i + 0.5) / 80, r = Math.sqrt(1 - y * y), a = i * 2.39996; DIRS.push([r * Math.cos(a), y, r * Math.sin(a)]); }
function surf(b, step) { const out = []; for (const c of b.cubes) { const n = c.s.map(v => Math.max(1, Math.ceil(v / step))); for (let i = 0; i <= n[0]; i++) for (let j = 0; j <= n[1]; j++) for (let k = 0; k <= n[2]; k++) if (i % n[0] === 0 || j % n[1] === 0 || k % n[2] === 0) out.push(ap(c.m, [c.o[0] + c.s[0] * i / n[0], c.o[1] + c.s[1] * j / n[1], c.o[2] + c.s[2] * k / n[2]])); } return out; }
for (const g of GROUPS) {
	const pts = []; for (const n of g.bones) for (const p of surf(bones.find(b => b.name === n), STEP)) pts.push([n, p]);
	const lo = [0, 1, 2].map(i => Math.min(...pts.map(q => q[1][i]))), hi = [0, 1, 2].map(i => Math.max(...pts.map(q => q[1][i]))), cells = {};
	for (const q of pts) for (const k of new Set([0, 1, 2, 3, 4, 5, 6, 7].map(c => q[1].map((v, i) => Math.max(0, Math.min(g.n[i] - 1, Math.floor((v + (c >> i & 1 ? STEP : -STEP) - lo[i]) / (hi[i] - lo[i]) * g.n[i])))).join()))) (cells[k] = cells[k] || []).push(q);
	for (const k in cells) { if ((g.skip || []).includes(k)) continue; const keep = new Set(); for (const n of g.bones) { const l = cells[k].filter(q => q[0] === n); if (l.length) for (const d of DIRS) { let b = null, bv = -1e9; for (const q of l) { const v = q[1][0] * d[0] + q[1][1] * d[1] + q[1][2] * d[2]; if (v > bv) { bv = v; b = q; } } keep.add(b); } } chunks.push({ name: g.bones[0] + ':' + k, pts: [...keep] }); }
}
const world = (p, yaw) => { const c = Math.cos(yaw), s = Math.sin(yaw); return [(p[0] * c + p[2] * s) * PX, p[1] * PX, (p[2] * c - p[0] * s) * PX]; };
const boxOf = (W, yaw, pts) => { const b = [1e9, 1e9, 1e9, -1e9, -1e9, -1e9]; for (const [n, p] of pts) world(ap(W[n], p), yaw).forEach((v, i) => { b[i] = Math.min(b[i], v - PAD); b[i + 3] = Math.max(b[i + 3], v + PAD); }); return b; };
const MAIN = [-6.5, 0, -6.5, 6.5, 12, 6.5]; // the old pillar
const OLD = [[5, 1, 6, 8, 12], [-5, 1, 6, 8, 12], [13, 0, 1.2, 7, 9.5], [-13, 0, 1.2, 7, 9.5], [11, 0, -7, 7.5, 9.5], [-11, 0, -7, 7.5, 9.5], [0, 0, -10, 8, 9]];
const old = yaw => [MAIN, ...OLD.map(([r, u, f, w, h]) => { const p = world([r / PX, u / PX, -f / PX], yaw); return [p[0] - w / 2, p[1], p[2] - w / 2, p[0] + w / 2, p[1] + h, p[2] + w / 2]; })];
const ray = (b, o, d) => { let a = 0, z = 1e9; for (let i = 0; i < 3; i++) { if (Math.abs(d[i]) < 1e-9) { if (o[i] < b[i] || o[i] > b[i + 3]) return 1e9; continue; } let t1 = (b[i] - o[i]) / d[i], t2 = (b[i + 3] - o[i]) / d[i]; if (t1 > t2) [t1, t2] = [t2, t1]; a = Math.max(a, t1); z = Math.min(z, t2); } return a <= z ? a : 1e9; };
// exact model hit: the ray in each cube's own space
const inv = m => { const [a, b, c, , d, e, f, , g, h, i] = m, A = e * i - f * h, B = f * g - d * i, C = d * h - e * g, q = 1 / (a * A + b * B + c * C), r = [A * q, (c * h - b * i) * q, (b * f - c * e) * q, 0, B * q, (a * i - c * g) * q, (c * d - a * f) * q, 0, C * q, (b * g - a * h) * q, (a * e - b * d) * q, 0]; for (let k = 0; k < 3; k++) r[k * 4 + 3] = -(r[k * 4] * m[3] + r[k * 4 + 1] * m[7] + r[k * 4 + 2] * m[11]); return r; };
function modelHits(W, yaw, rays) { const L = []; for (const b of bones) if (!/pupil|tongue/.test(b.name)) for (const c of b.cubes) L.push([inv(mul(W[b.name], c.m)), [...c.o, ...c.o.map((v, i) => v + c.s[i])]]); return rays.map(([o, d]) => { const P = world([o[0], o[1], o[2]], -yaw).map(v => v / PX / PX), V = world(d, -yaw).map(v => v / PX / PX); let best = 1e9; for (const [m, b] of L) { const a = ap(m, P), e = ap(m, [P[0] + V[0], P[1] + V[1], P[2] + V[2]]); best = Math.min(best, ray(b, a, e.map((v, i) => v - a[i]))); } return best; }); }
let seed = 7; const rnd = () => (seed = seed * 16807 % 2147483647) / 2147483647;
const ACTS = process.env.CLIPS ? process.env.CLIPS.split(',') : ['idle', 'crawl', 'roar', 'bite', 'slam', 'swat_r', 'inhale_start', 'inhale_loop', 'chomp', 'gag', 'stun_loop', 'tongue_ready', 'gulp', 'spit', 'leap_ready', 'leap_air', 'leap_fall', 'land', 'dive', 'burst'];
console.log(chunks.length, 'boxes; per clip: rays at the model | missed outright | box surface > 1 block behind the skin || box hit, model not: share of hits | gap from where the box is hit to the nearest skin: mean, p95');
for (const mode of process.argv[2] === 'old' ? ['old', 'new'] : ['new']) for (const clip of ACTS) {
	let n = 0, miss = 0, deep = 0, air = 0, hits = 0, front = [], by = {}; const vol = {}, len = AN['animation.eclipse_toad.' + clip].animation_length * 20;
	for (let q = 0; q < 24; q++) {
		const yaw = q * 0.2731, W = pose(clip, len * ((q * 0.618) % 1)), B = mode === 'old' ? old(yaw) : [...(process.env.NOMAIN ? [] : [MAIN]), ...chunks.map(c => boxOf(W, yaw, c.pts))], rays = [];
		if (mode === 'new') chunks.forEach((c, i) => { const b = B[i + (process.env.NOMAIN ? 0 : 1)]; vol[c.name] = Math.max(vol[c.name] || 0, b[3] - b[0], b[5] - b[2], b[4] - b[1]); });
		for (let i = 0; i < 120; i++) { const a = rnd() * 6.283, r = 24, o = [Math.cos(a) * r, 0.5 + rnd() * (i % 4 ? 5 : 22), Math.sin(a) * r], t = [(rnd() - 0.5) * 30, rnd() * 12, (rnd() - 0.5) * 24], l = Math.hypot(...t.map((v, k) => v - o[k])); rays.push([o, t.map((v, k) => (v - o[k]) / l)]); }
		const skin = []; for (const b of bones) if (!/pupil|tongue/.test(b.name)) for (const p of (b.surf = b.surf || surf(b, 4))) skin.push(world(ap(W[b.name], p), yaw));
		modelHits(W, yaw, rays).forEach((m, i) => { let b = 1e9, w = 0; B.forEach((x, j) => { const v = ray(x, ...rays[i]); if (v < b) { b = v; w = j; } }); if (m < 1e8 && m > 0) { n++; if (b > 1e8) miss++; else if (b > m + 1) deep++; } else if (b < 1e8) air++; if (b < 1e8) { hits++; const h = rays[i][0].map((v, k) => v + rays[i][1][k] * b); let d = 1e9; for (const q of skin) d = Math.min(d, (q[0] - h[0]) ** 2 + (q[1] - h[1]) ** 2 + (q[2] - h[2]) ** 2); d = Math.max(0, Math.sqrt(d) - 0.3); front.push(d); const nm = mode === 'old' ? 'box' + w : process.env.NOMAIN ? chunks[w].name : w ? chunks[w - 1].name : 'main'; (by[nm] = by[nm] || []).push(d); } });
	}
	front.sort((a, b) => a - b); const pc = v => (100 * v).toFixed(1).padStart(5) + '%';
	console.log(mode, clip.padEnd(13), String(n).padStart(5), pc(miss / n), pc(deep / n), '||', pc(air / hits), (front.reduce((a, b) => a + b, 0) / front.length).toFixed(2), front[Math.floor(front.length * 0.95)].toFixed(1));
	if (process.env.BIG) console.log('   ', Object.entries(by).map(([k, v]) => [k, v.sort((a, b) => a - b)[Math.floor(v.length * 0.9)], v.length]).sort((a, b) => b[1] - a[1]).slice(0, 14).map(e => e[0] + ' ' + e[1].toFixed(1) + ' x' + e[2]).join('  '));
}
