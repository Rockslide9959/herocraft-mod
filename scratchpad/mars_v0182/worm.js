// v0.18.2 Sandworm: mesh + textures. node scratchpad/mars_v0182/worm.js -> space_gear/sandworm.json, textures/entity/sandworm.png (armour) and
// sandworm_flesh(.png, _glow.png) (the soft body under it, a tube SandwormRenderer bends along the spine). look_worm.png in %TMP%.
// 8 pixels = a block. Along z, front -z, up -y, middle of the body at 0. Parts: ring, ringb (armour), neck, jaw (top petal, hinge at 0,-22,0), throat, tail.
'use strict';
const path = require('path'), fs = require('fs');
const { Mesh, cl, hash, rot, render, sheet, kit, sub, cross } = require('../space_gear_v0182/mesh.js');
const A = path.join(__dirname, '../../src/main/resources/assets/projecthero');
const M = new Mesh(1024), R = 24;
const mix = (a, b, t) => a.map((v, i) => v + (b[i] - v) * t), mul = (c, k) => c.map(v => v * k);
const ramp = (r, t) => { t = cl(t, 0, 0.9999) * (r.length - 1); const i = Math.floor(t); return mix(r[i], r[i + 1], t - i); };
const PLATE = [[38, 17, 16], [66, 28, 23], [98, 43, 31], [132, 63, 42], [168, 92, 60], [206, 138, 94], [236, 190, 142]];
const FLESH = [[84, 16, 30], [138, 30, 42], [190, 56, 56], [226, 96, 74], [248, 150, 104]], GLOW = [[255, 92, 40], [255, 148, 60], [255, 214, 120], [255, 246, 206]], BONE = [[92, 60, 40], [150, 110, 74], [204, 170, 122], [238, 220, 178], [255, 250, 228]];
const vn = (x, y, s) => { const i = Math.floor(x), j = Math.floor(y), f = x - i, g = y - j, a = f * f * (3 - 2 * f), b = g * g * (3 - 2 * g), h = (p, q) => hash(p, q, s); return (h(i, j) * (1 - a) + h(i + 1, j) * a) * (1 - b) + (h(i, j + 1) * (1 - a) + h(i + 1, j + 1) * a) * b; };
// a quad turned so that its outside faces `out`
function Q(part, p, paint, out, o = {}) { const n = cross(sub(p[2], p[0]), sub(p[1], p[3])); if (n[0] * out[0] + n[1] * out[1] + n[2] * out[2] < 0) { p = [p[1], p[0], p[3], p[2]]; o = { ...o, flip: true }; } M.quad(part, p, paint, o); }
const polar = (a, r, z) => [Math.sin(a) * r, -Math.cos(a) * r, z];
// a patch of a bigger painting: pic(u, v) with u across, v along, both in pixels of the model
const cut = (pic, u0, u1, v0, v1) => (x, y, W, H) => pic(u0 + (u1 - u0) * (x + 0.5) / W, v0 + (v1 - v0) * (y + 0.5) / H);
// old armour: pale worn edges, growth lines, pits, darker toward the front where the next plate covers it
const plate = (w, l, s) => (u, v) => {
	const e = Math.min(u, w - u), t = v / l; let k = 0.34 + 0.2 * t + (vn(u / 5, v / 5, s) - 0.5) * 0.2 + (vn(u / 1.6, v / 1.6, s + 2) - 0.5) * 0.16 + (hash(Math.floor(u * 2), Math.floor(v * 2), s) - 0.5) * 0.08;
	const g = (v + vn(u / 9, v / 9, s + 3) * 1.6) % 6.5; if (g < 0.6) k -= 0.1; else if (g < 1.2) k += 0.05;
	if (e < 0.7) k -= 0.22; else if (e < 1.6) k += 0.16; if (l - v < 1.6) k += 0.36; else if (l - v < 3.4) k += 0.12; if (v < 3) k -= 0.16;
	const cx = Math.floor(u / 6), cy = Math.floor(v / 6); if (hash(cx, cy, s + 8) > 0.72) { const d = Math.hypot(u - cx * 6 - 3, v - cy * 6 - 3); if (d < 1.3) k -= 0.2; else if (d < 2) k += 0.1; }
	return ramp(PLATE, k);
};
const flesh = (s, k0 = 0.5) => (u, v) => ramp(FLESH, k0 + Math.sin(v * 1.5 + vn(u / 4, v / 4, s) * 3) * 0.16 + (vn(u / 2, v / 2, s + 4) - 0.5) * 0.4);
const tooth = (x, y, W, H) => ramp(BONE, 1 - y / H * 0.95 + (x < W * 0.4 ? 0.1 : -0.12));
function spike(part, base, dir, len, w, mat = tooth, key = 'tooth') {
	const n = Math.hypot(...dir), d = dir.map(v => v / n), u = (() => { const c = cross(d, Math.abs(d[1]) > 0.8 ? [1, 0, 0] : [0, 1, 0]), l = Math.hypot(...c); return c.map(v => v / l); })(), v = cross(d, u), tip = base.map((b, i) => b + d[i] * len);
	const c = [0, 1, 2, 3].map(k => { const a = k * Math.PI / 2 + 0.78; return base.map((b, i) => b + (u[i] * Math.cos(a) + v[i] * Math.sin(a)) * w); });
	for (let k = 0; k < 4; k++) { const a = c[k], b = c[(k + 1) % 4], out = a.map((q, i) => (q + b[i]) / 2 - base[i]); Q(part, [tip.map((t, i) => t + (a[i] - base[i]) * 0.06), tip.map((t, i) => t + (b[i] - base[i]) * 0.06), b, a], mat, out, { key: key + w }); }
}
// ---- an armour ring: six thick plates round the body, flaring backward, z from -L/2 to L/2
function ring(part, L, seed, rad, spikes) {
	const N = 6, F = 3, cuts = [0, 0.22, 0.6, 0.9, 1], prof = t => rad * (0.9 + 0.2 * Math.sin(Math.min(1, t * 1.25) * Math.PI / 2)) * (t === 1 ? 0.975 : 1);
	for (let i = 0; i < N; i++) {
		const a0 = (i - 0.5) / N * Math.PI * 2 + 0.035, a1 = (i + 0.5) / N * Math.PI * 2 - 0.035, w = rad * (a1 - a0), pic = plate(w, L, seed + i * 11), bulge = f => 1 + 0.045 * Math.sin(f * Math.PI), P = (f, t, k = 1) => polar(a0 + (a1 - a0) * f, prof(t) * bulge(f) * k, -L / 2 + L * t + (i % 2 ? 0.8 : -0.8));
		for (let f = 0; f < F; f++) for (let c = 0; c + 1 < cuts.length; c++) { const f0 = f / F, f1 = (f + 1) / F, am = a0 + (a1 - a0) * (f + 0.5) / F; Q(part, [P(f0, cuts[c]), P(f1, cuts[c]), P(f1, cuts[c + 1]), P(f0, cuts[c + 1])], cut(pic, f0 * w, f1 * w, cuts[c] * L, cuts[c + 1] * L), polar(am, 1, 0)); }
		for (let f = 0; f < F; f++) for (const t of [0, 1]) Q(part, [P(f / F, t), P((f + 1) / F, t), P((f + 1) / F, t, 0.84), P(f / F, t, 0.84)], (x, y, W, H) => ramp(PLATE, t ? 0.75 - y / H * 0.65 : 0.2), [0, 0, t ? 1 : -1], { key: part + 'lip' + t });
		for (const e of [0, 1]) for (let c = 0; c + 1 < cuts.length; c++) Q(part, [P(e, cuts[c]), P(e, cuts[c + 1]), P(e, cuts[c + 1], 0.86), P(e, cuts[c], 0.86)], (x, y, W, H) => ramp(PLATE, 0.3 - y / H * 0.25), polar((e ? a1 : a0) + (e ? 1.57 : -1.57), 1, 0), { key: part + 'side' });
		const up = Math.cos((a0 + a1) / 2); if (spikes && up > 0.2) for (const f of up > 0.9 ? [0.5] : [0.3, 0.75]) { const b = P(f, 0.82, 0.98), a = a0 + (a1 - a0) * f; spike(part, b, polar(a, 1, 0.95), up > 0.9 ? 10 : 6, up > 0.9 ? 3 : 2, (x, y, W, H) => ramp(PLATE, 0.98 - y / H * 0.7 + (x < W / 2 ? 0.06 : -0.06)), 'spine'); }
	}
}
ring('ring', 26, 3, R, true); ring('ringb', 26, 71, R, false); ring('neck', 14, 140, R * 1.02, true);
// ---- one jaw petal of four, the top one, closed; it opens round its hinge at (0, -22, 0)
{
	const L = 46, H = Math.PI / 4, S = 7, F = 4, rr = s => 25 * Math.pow(1 - Math.pow(s, 2.5), 0.62) + 0.6, wide = s => H * (1 - 0.1 * s), pic = plate(38, L, 201), P = (f, s, k = 0) => polar((f * 2 - 1) * wide(s), Math.max(0.3, rr(s) - k * (1 - s * 0.6)), -L * s - 1);
	for (let j = 0; j < S; j++) for (let f = 0; f < F; f++) {
		const s0 = j / S, s1 = (j + 1) / S, f0 = f / F, f1 = (f + 1) / F, mid = polar(((f + 0.5) / F * 2 - 1) * H, 1, -s0 * 0.9);
		Q('jaw', [P(f0, s0), P(f1, s0), P(f1, s1), P(f0, s1)], cut(pic, f0 * 38, f1 * 38, L * (1 - s0), L * (1 - s1)), mid);
		Q('jaw', [P(f0, s0, 4), P(f1, s0, 4), P(f1, s1, 4), P(f0, s1, 4)], cut(flesh(31, 0.55), f0 * 38, f1 * 38, L * s0, L * s1), mul(mid, -1));
	}
	for (let j = 0; j < S; j++) for (const f of [0, 1]) Q('jaw', [P(f, j / S), P(f, (j + 1) / S), P(f, (j + 1) / S, 4), P(f, j / S, 4)], (x, y, W, H2) => ramp(PLATE, 0.8 - y / H2 * 0.5), polar((f ? 1 : -1) * (H + 1.57), 1, 0), { key: 'jawedge' });
	// hooked teeth down both edges, three rows inside, and the pale beak at the tip
	for (let j = 0; j < 6; j++) for (const f of [0.04, 0.96]) { const s = 0.12 + j * 0.13, b = P(f, s, 3.6); spike('jaw', b, [-b[0] * 0.75, -b[1] * 0.75, 11], 8.5 - j * 0.7, 1.7); }
	for (const [f, n] of [[0.3, 4], [0.5, 5], [0.7, 4]]) for (let j = 0; j < n; j++) { const b = P(f, 0.16 + j * 0.15, 3.6); spike('jaw', b, [-b[0], -b[1], 14], 6 - j * 0.5, 1.4); }
	for (const f of [0.28, 0.5, 0.72]) spike('jaw', P(f, 0.3, -0.2), [polar((f * 2 - 1) * H, 1, 0)[0], -1, 1.1], f === 0.5 ? 9 : 6, 2.2, (x, y, W, H2) => ramp(PLATE, 0.98 - y / H2 * 0.7), 'spine');
	const b = P(0.5, 0.9, 0.5); spike('jaw', b, [0, 3.4, -10], 11, 3, tooth, 'beak');
}
// ---- the throat: a funnel of rings of teeth, lit from deep inside
{
	const N = 16, prof = [[24.5, -3.5], [20, 4], [17.5, 12], [14.5, 20], [11, 28], [7, 35]];
	for (let r = 0; r + 1 < prof.length; r++) for (let i = 0; i < N; i++) {
		const a = i / N * Math.PI * 2, b = (i + 1) / N * Math.PI * 2, [r0, z0] = prof[r], [r1, z1] = prof[r + 1], q = r / prof.length;
		Q('throat', [polar(a, r0, z0), polar(b, r0, z0), polar(b, r1, z1), polar(a, r1, z1)], (x, y, W, H) => { const k = q + y / H / prof.length, v = y < 2 ? 0.1 : 0.62 - q * 0.2 + (hash(x >> 1, (y >> 1) + r * 9, i % 4 + 6) - 0.5) * 0.3; return mix(ramp(FLESH, v), GLOW[0], k * 0.75); }, polar((a + b) / 2, -1, 0), { key: 'throat' + r + (i % 4), layer: r > 2 ? 'glow' : 'solid' });
	}
	for (const [r, z, n, l] of [[20.5, 2, 16, 8], [17.5, 11, 13, 7], [14, 20, 10, 6]]) for (let i = 0; i < n; i++) { const a = (i + (r % 2) / 2) / n * Math.PI * 2, b = polar(a, r, z); spike('throat', b, [-b[0], -b[1], 7], l, 1.5); }
	const c = [0, 0, 36]; for (let i = 0; i < 8; i++) Q('throat', [polar(i / 8 * 6.2832, 8, 34), polar((i + 1) / 8 * 6.2832, 8, 34), c, c], (x, y, W, H) => ramp(GLOW, 0.25 + y / H * 0.7), [0, 0, -1], { key: 'core', layer: 'glow' });
}
// ---- the tail: three shrinking cones and a blade
{
	const cone = (r0, r1, z0, z1, s) => { for (let i = 0; i < 8; i++) { const a = (i - 0.5) / 8 * 6.2832, b = (i + 0.5) / 8 * 6.2832, w = r0 * 0.785; Q('tail', [polar(a, r0, z0), polar(b, r0, z0), polar(b, r1, z1), polar(a, r1, z1)], cut(plate(w, z1 - z0, s + i), 0, w, 0, z1 - z0), polar((a + b) / 2, 1, 0.2)); Q('tail', [polar(a, r1, z1), polar(b, r1, z1), polar(b, r1 * 0.5, z1 - 1), polar(a, r1 * 0.5, z1 - 1)], (x, y, W, H) => ramp(PLATE, 0.6 - y / H * 0.5), [0, 0, 1], { key: 'tlip' + s }); } };
	cone(11.5, 12.5, -8, 6, 300); cone(8, 8.5, 5, 18, 320); cone(5, 4, 17, 30, 340);
	for (const [a, l] of [[0, 20], [0.7, 15], [-0.7, 15], [Math.PI, 14]]) spike('tail', [0, 0, 27], polar(a, 0.75, 1), l, 2.6, (x, y, W, H) => ramp(BONE, 1 - y / H), 'barb');
}
M.save(path.join(A, 'textures/entity/sandworm.png'), path.join(A, 'space_gear/sandworm.json'));

// ---- the soft body: 64 x 64, u round the body (4 repeats), v along it (a repeat each 4 blocks). Glow: bright veins
const soft = { w: 64, h: 64, px: Buffer.alloc(64 * 64 * 4) }, glow = { w: 64, h: 64, px: Buffer.alloc(64 * 64 * 4) };
const wrap = (x, y, n, s) => { const f = v => ((v % n) + n) % n, i = Math.floor(x), j = Math.floor(y), a = x - i, b = y - j, h = (p, q) => hash(f(p), f(q), s); return (h(i, j) * (1 - a) + h(i + 1, j) * a) * (1 - b) + (h(i, j + 1) * (1 - a) + h(i + 1, j + 1) * a) * b; };
for (let y = 0; y < 64; y++) for (let x = 0; x < 64; x++) {
	const i = (y * 64 + x) * 4, fold = Math.sin((y + wrap(x / 8, y / 8, 8, 3) * 5) / 8 * Math.PI * 2), n = wrap(x / 4, y / 4, 16, 9), vein = Math.abs(wrap(x / 8, y / 8, 8, 21) - 0.5) * 2 + Math.abs(fold) * 0.12, c = ramp(FLESH, 0.52 + fold * 0.24 + (n - 0.5) * 0.4);
	soft.px.set([...c.map(v => cl(Math.round(v), 0, 255)), 255], i);
	const g = cl(1 - vein / 0.3, 0, 1); glow.px.set([...ramp(GLOW, g * 0.85).map(Math.round), g > 0.05 ? 255 : 0], i); if (g <= 0.05) glow.px.set([...mul(c, 0.55).map(v => cl(Math.round(v), 0, 255)), 255], i);
}
for (const [n, t] of [['sandworm_flesh', soft], ['sandworm_flesh_glow', glow]]) fs.writeFileSync(path.join(A, 'textures/entity/' + n + '.png'), kit.encode(64, 64, t.px));

// ---- judge: the whole worm along a curve
const T = { w: 1024, h: 1024, px: M.px }, part = n => M.quads.filter(q => q.part === n), fat = s => s < 0.06 ? 0.94 + s : s < 0.4 ? 1 : 1 - Math.pow((s - 0.4) / 0.6, 1.6) * 0.62; // same curve as SandwormSpine.fat
function worm(curve, open) {
	const LEN = 480, out = [], at = s => curve(s), frame = s => { const p = at(s), q = at(s + 0.5), o = at(s - 0.5), b = sub(q, o), l = Math.hypot(...b), z = b.map(v => v / l), x0 = cross([0, 1, 0], z), lx = Math.hypot(...x0) || 1, x = x0.map(v => v / lx), y = cross(z, x); return { p, x, y, z }; };
	const place = (s, k = 1, pre = p => p) => { const f = frame(s); return q0 => { const q = pre(q0); return [0, 1, 2].map(i => f.p[i] + (f.x[i] * q[0] + f.y[i] * q[1]) * k + f.z[i] * q[2] * Math.sqrt(k)); }; };
	out.push({ tex: T, quads: part('throat'), m: place(46) }, { tex: T, quads: part('neck'), m: place(55) });
	for (let i = 0; i < 4; i++) out.push({ tex: T, quads: part('jaw'), m: place(46, 1, p => { const o = rot(p, [-open, 0, 0], [0, -22, 0]), a = i * Math.PI / 2; return [o[0] * Math.cos(a) - o[1] * Math.sin(a), o[0] * Math.sin(a) + o[1] * Math.cos(a), o[2]]; }) });
	for (let i = 0; i < 10; i++) { const s = 88 + i * 38; out.push({ tex: T, quads: part(i % 2 ? 'ringb' : 'ring'), m: place(s, fat(s / LEN)) }); }
	out.push({ tex: T, quads: part('tail'), m: place(450) });
	for (const [tex, layer] of [[glow, 'glow']]) { const q = []; for (let s = 52; s < 452; s += 8) for (let i = 0; i < 12; i++) { const c = (u, t) => { const f = frame(t), a = u / 12 * Math.PI * 2, r = 20 * fat(t / LEN); return [0, 1, 2].map(k => f.p[k] + (f.x[k] * Math.sin(a) - f.y[k] * Math.cos(a)) * r); }, v = (s % 32) / 32, u = i % 3 / 3; q.push({ p: [c(i, s), c(i + 1, s), c(i + 1, s + 8), c(i, s + 8)], layer, uv: [[u, v], [u + 1 / 3, v], [u + 1 / 3, v + 0.25], [u, v + 0.25]] }); } out.push({ tex, quads: q }); }
	return out;
}
const arc = s => { const a = s / 480 * 3.5 - 0.15; return [-Math.cos(a) * 150, -Math.sin(a) * 135, Math.sin(a * 0.8) * 30]; }, rear = s => s < 200 ? [-s * 0.15 * (1 - s / 400) - 10, -210 + s, -30 + s * 0.15] : [(s - 200) * 0.8 - 32.5, -10 + Math.sin((s - 200) / 40) * 8, (s - 200) * 0.6], line = s => [0, 0, s - 60];
sheet(path.join(process.env.TMP, 'look_worm.png'), [render(worm(arc, 50), 900, 620, 20, 12, 2.2, 0, -60, [176, 98, 66]), render(worm(line, 8), 900, 620, 62, 18, 4.2, 70, 0, [176, 98, 66]), render(worm(line, 62), 900, 620, 34, 14, 5, 20, 0, [176, 98, 66]), render(worm(line, 62), 900, 620, 0, 0, 6, 0, 0, [176, 98, 66])], 2);
