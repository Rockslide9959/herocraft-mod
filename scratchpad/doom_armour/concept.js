// Concept pictures of the worn Doom armour, from the real textures: node scratchpad/doom_armour/concept.js <out dir>
'use strict';
const P = require('../pnglib.js'), path = require('path'), fs = require('fs'), { slim } = require('./slim.js');
const ENT = path.join(__dirname, '../../src/main/resources/assets/projecthero/textures/entity/doctor_doom');
const OUT = process.argv[2]; fs.mkdirSync(OUT, { recursive: true });
const tex = {}; const T = (n, sl) => tex[n + sl] || (tex[n + sl] = sl ? slim(P.read(path.join(ENT, n + '.png'))) : P.read(path.join(ENT, n + '.png')));
const W = 300, H = 400, SS = 2, D = Math.PI / 180;
function scene(o) {
	const w = W * SS, h = H * SS, z = new Float32Array(w * h).fill(-1e9), px = new Float32Array(w * h * 3), glow = new Float32Array(w * h * 3);
	const bg = o.bg || [38, 44, 52];
	for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) { const k = 1.25 - 0.6 * Math.hypot(x / w - .5, y / h - .5); for (let c = 0; c < 3; c++) px[(y * w + x) * 3 + c] = bg[c] * k; }
	const cy = Math.cos(o.yaw * D), sy = Math.sin(o.yaw * D), cp = Math.cos((o.pitch || 8) * D), sp = Math.sin((o.pitch || 8) * D), sc = (o.zoom || 9.6) * SS, my = o.midY || 17;
	const view = ([x, y, zz]) => { y -= my; const X = x * cy + zz * sy, Z = -x * sy + zz * cy; return [X, y * cp - Z * sp, y * sp + Z * cp]; };
	const scr = (p) => { const v = view(p); return [w / 2 + v[0] * sc, h * .52 - v[1] * sc, v[2]]; };
	function tri(a, b, c, col, em, bias) {
		const x0 = Math.max(0, Math.floor(Math.min(a[0], b[0], c[0]))), x1 = Math.min(w - 1, Math.ceil(Math.max(a[0], b[0], c[0])));
		const y0 = Math.max(0, Math.floor(Math.min(a[1], b[1], c[1]))), y1 = Math.min(h - 1, Math.ceil(Math.max(a[1], b[1], c[1])));
		const den = (b[1] - c[1]) * (a[0] - c[0]) + (c[0] - b[0]) * (a[1] - c[1]); if (Math.abs(den) < 1e-9) return;
		for (let y = y0; y <= y1; y++) for (let x = x0; x <= x1; x++) {
			const l0 = ((b[1] - c[1]) * (x + .5 - c[0]) + (c[0] - b[0]) * (y + .5 - c[1])) / den, l1 = ((c[1] - a[1]) * (x + .5 - c[0]) + (a[0] - c[0]) * (y + .5 - c[1])) / den, l2 = 1 - l0 - l1;
			if (l0 < -1e-4 || l1 < -1e-4 || l2 < -1e-4) continue;
			const d = l0 * a[2] + l1 * b[2] + l2 * c[2] + (bias || 0), i = y * w + x;
			if (em === 2) { if (d >= z[i]) for (let k = 0; k < 3; k++) glow[i * 3 + k] = Math.max(glow[i * 3 + k], col[k]); continue; }
			if (d < z[i]) continue; z[i] = d;
			for (let k = 0; k < 3; k++) { px[i * 3 + k] = col[k]; glow[i * 3 + k] = em ? col[k] * em : 0; }
		}
	}
	const L = [-.35, .75, .56];
	function quad(q, col, em, bias) {
		const v = q.map(view), e1 = v[1].map((a, i) => a - v[0][i]), e2 = v[3].map((a, i) => a - v[0][i]);
		let n = [e1[1] * e2[2] - e1[2] * e2[1], e1[2] * e2[0] - e1[0] * e2[2], e1[0] * e2[1] - e1[1] * e2[0]]; const ln = Math.hypot(...n) || 1; n = n.map(a => a / ln); if (n[2] < 0) n = n.map(a => -a);
		const sh = em ? 1 : .58 + .62 * Math.max(0, n[0] * L[0] + n[1] * L[1] + n[2] * L[2]);
		const s = q.map(scr), c = em ? col : col.map(a => a * sh); tri(s[0], s[1], s[2], c, em, bias); tri(s[0], s[2], s[3], c, em, bias);
	}
	const rot = (p, pv, r) => { let [x, y, zz] = p.map((a, i) => a - pv[i]); const [rx, ry, rz] = r.map(a => a * D); let c = Math.cos(rx), s = Math.sin(rx); [y, zz] = [y * c + zz * s, -y * s + zz * c]; c = Math.cos(ry); s = Math.sin(ry);[x, zz] = [x * c + zz * s, -x * s + zz * c]; c = Math.cos(rz); s = Math.sin(rz);[x, y] = [x * c - y * s, x * s + y * c]; return [x + pv[0], y + pv[1], zz + pv[2]]; };
	// one textured player box; x0,y0,z0 = min corner, y up, front = +z, player's right = -x
	function box(im, gl, u, v, bw, bh, bd, x0, y0, z0, inf, pv, r, clip) {
		const X0 = x0 - inf, X1 = x0 + bw + inf, Y0 = y0 - inf, Y1 = y0 + bh + inf, Z0 = z0 - inf, Z1 = z0 + bd + inf;
		const lx = t => X0 + (X1 - X0) * t, ly = t => Y1 + (Y0 - Y1) * t, lz = t => Z0 + (Z1 - Z0) * t;
		const f = [[u + bd, v + bd, bw, bh, (a, b) => [lx(a), ly(b), Z1]], [u + 2 * bd + bw, v + bd, bw, bh, (a, b) => [lx(1 - a), ly(b), Z0]], [u, v + bd, bd, bh, (a, b) => [X0, ly(b), lz(a)]], [u + bd + bw, v + bd, bd, bh, (a, b) => [X1, ly(b), lz(1 - a)]], [u + bd, v, bw, bd, (a, b) => [lx(a), Y1, lz(b)]], [u + bd + bw, v, bw, bd, (a, b) => [lx(a), Y0, lz(b)]]];
		for (const [fu, fv, fw, fh, at] of f) for (let y = 0; y < fh; y++) for (let x = 0; x < fw; x++) {
			const i = ((fv + y) * 64 + fu + x) * 4; if (im.px[i + 3] < 20) continue;
			const c = [[x / fw, y / fh], [(x + 1) / fw, y / fh], [(x + 1) / fw, (y + 1) / fh], [x / fw, (y + 1) / fh]].map(([a, b]) => at(a, b));
			if (clip && !clip([(c[0][0] + c[2][0]) / 2, (c[0][1] + c[2][1]) / 2, (c[0][2] + c[2][2]) / 2], x * 7 + y * 13 + fu)) continue;
			const q = c.map(p => rot(p, pv, r)); let col = [im.px[i], im.px[i + 1], im.px[i + 2]];
			quad(q, col, 0);
			if (gl && gl.px[i + 3] > 20) { const g = [gl.px[i], gl.px[i + 1], gl.px[i + 2]].map(a => a * gl.px[i + 3] / 255); if (Math.max(...g) > 24) quad(q, g.map((a, k) => Math.min(255, a + col[k] * .4)), .9, pv[1] === 24 && bh === 8 ? .75 : .02); }
		}
	}
	const sl = !!o.slim, im = T(o.skin, sl), gl = o.glow && T(o.glow, sl), aw = sl ? 3 : 4, R = o.right || [0, 0, -4], Lf = o.left || [0, 0, 4], hd = o.head || [0, 0, 0], cl = o.clip;
	const parts = [[0, 0, 8, 8, 8, -4, 24, -4, [0, 24, 0], hd, 32, 0], [16, 16, 8, 12, 4, -4, 12, -2, [0, 24, 0], [0, 0, 0], 16, 32], [40, 16, aw, 12, 4, -4 - aw, 12, -2, [-5, 22, 0], R, 40, 32], [32, 48, aw, 12, 4, 4, 12, -2, [5, 22, 0], Lf, 48, 48], [0, 16, 4, 12, 4, -4, 0, -2, [-2, 12, 0], o.rleg || [0, 0, 0], 0, 32], [16, 48, 4, 12, 4, 0, 0, -2, [2, 12, 0], o.lleg || [0, 0, 0], 0, 48]];
	parts.forEach(([u, v, bw, bh, bd, x, y, zz, pv, r, u2, v2], k) => { if (o.noHead && k === 0) return; box(im, gl, u, v, bw, bh, bd, x, y, zz, 0, pv, r, cl); box(im, gl, u2, v2, bw, bh, bd, x, y, zz, k === 0 ? .5 : .28, pv, r, cl); });
	// cape + hood cloth sampled from the real cape texture
	const cp0 = T(o.cape || 'cape', false), samp = (u, v) => { const x = Math.min(cp0.W - 1, Math.floor(u * cp0.W)), y = Math.min(cp0.H - 1, Math.floor(v * cp0.H)), i = (y * cp0.W + x) * 4; return [cp0.px[i], cp0.px[i + 1], cp0.px[i + 2]]; };
	const len = o.capeLen === undefined ? 1 : o.capeLen, bl = o.billow || 0;
	if (len > 0) {
		const NX = 40, NY = 64, at = (u, v) => { const s = (u - .5), wd = 9.6 + v * 5.5 + bl * v * 7, fold = Math.sin(u * 19 + 1) * .55 * v + Math.sin(u * 9 + v * 2) * .5 * v; return [s * wd + bl * 3 * v * v, 24.2 - v * (21.6 - bl * 5) * len, -3.05 - v * 2.1 + fold - bl * 9 * v * v - (1 - Math.abs(s * 2)) * .3]; };
		for (let j = 0; j < NY; j++) for (let i = 0; i < NX; i++) { const u = i / NX, v = j / NY, q = [at(u, v), at(u + 1 / NX, v), at(u + 1 / NX, v + 1 / NY), at(u, v + 1 / NY)]; quad(q, samp(u * .5, v), 0); quad(q.map(p => [p[0], p[1], p[2] + .22]), samp(.5 + u * .5, v), 0); }
	}
	const hood = o.hood === undefined ? 1 : o.hood;
	if (hood) {
		const shape = ([x, y, zz]) => { const t = Math.max(0, (y - 28.5) / 4.5), bk = Math.max(0, -zz / 6); return y < 24.7 && Math.abs(x) > 2.7 && zz > -3 ? [x, y, zz] : [x * (1 - .2 * t * t), y - bk * bk * 1.1 * t + (zz > 3 ? .35 * t : 0), zz - (zz < -4 ? .9 * (1 - Math.abs(y - 28) / 6) : 0) + (zz > 4 ? .7 * t : 0)]; }; const pv = [0, 24, 0], cloth = (x0, y0, z0, x1, y1, z1, r, k) => { const f = (p, q, m) => { const nu = Math.max(1, Math.round(Math.hypot(...p[1].map((a, i) => a - p[0][i])))), nv = Math.max(1, Math.round(Math.hypot(...p[3].map((a, i) => a - p[0][i])))); for (let a = 0; a < nu; a++) for (let b = 0; b < nv; b++) { const g = (s, t) => p[0].map((c, i) => c + (p[1][i] - c) * s + (p[3][i] - c) * t); const c = samp(.02 + .46 * ((a + m) % 11) / 11, .08 + .45 * b / nv).map(c => c * (k || 1.12) * (1 + .06 * Math.sin(a * 2.1 + m))); quad([g(a / nu, b / nv), g((a + 1) / nu, b / nv), g((a + 1) / nu, (b + 1) / nv), g(a / nu, (b + 1) / nv)].map(shape).map(q2 => rot(q2, pv, r)), c, 0); } }; f([[x0, y1, z1], [x1, y1, z1], [x1, y0, z1], [x0, y0, z1]], 0, 1); f([[x1, y1, z0], [x0, y1, z0], [x0, y0, z0], [x1, y0, z0]], 0, 4); f([[x0, y1, z0], [x0, y1, z1], [x0, y0, z1], [x0, y0, z0]], 0, 7); f([[x1, y1, z1], [x1, y1, z0], [x1, y0, z0], [x1, y0, z1]], 0, 2); f([[x0, y1, z0], [x1, y1, z0], [x1, y1, z1], [x0, y1, z1]], 0, 9); };
		if (hood >= 1) { cloth(-5.1, 25.4, -5.2, -4.55, 32.4, 4.9, hd); cloth(4.55, 25.4, -5.2, 5.1, 32.4, 4.9, hd); cloth(-4.7, 32.35, -5.4, 4.7, 33, 5.3, hd, 1.25); cloth(-4.7, 24.6, -5.7, 4.7, 32.4, -5, hd); cloth(-3, 29, -6.6, 3, 32.6, -5.6, hd, .95); cloth(-5.1, 24.1, -5.4, -4.4, 25.4, 3, hd, .9); cloth(4.4, 24.1, -5.4, 5.1, 25.4, 3, hd, .9); }
		else { cloth(-4.4, 23.6, -6, 4.4, 26.4, -2.8, [0, 0, 0]); } // the hood lying down the back
		cloth(-5.6, 22.6, -2.9, 5.6, 24.5, -2.2, [0, 0, 0]); cloth(-5.4, 23.9, -2.6, -2.8, 24.6, 2.9, [0, 0, 0]); cloth(2.8, 23.9, -2.6, 5.4, 24.6, 2.9, [0, 0, 0]);
	}
	// light: rings, flames, beams
	const add = (q, c) => { const s = q.map(scr); tri(s[0], s[1], s[2], c, 2); tri(s[0], s[2], s[3], c, 2); };
	const ring = (c, r0, r1, n, col, ax, seg) => { for (let i = 0; i < n; i++) { if (seg && !seg(i)) continue; const f = (a, r) => ax === 'y' ? [c[0] + Math.cos(a) * r, c[1], c[2] + Math.sin(a) * r] : ax === 'x' ? [c[0] , c[1] + Math.cos(a) * r, c[2]+ Math.sin(a) * r] : [c[0] + Math.cos(a) * r, c[1] + Math.sin(a) * r, c[2]]; const a = Math.PI * 2 * i / n, b = Math.PI * 2 * (i + 1) / n; add([f(a, r0), f(b, r0), f(b, r1), f(a, r1)], col); } };
	if (o.fx) o.fx({ add, ring, rot, quad, box, T, samp });
	// bloom + downsample
	let g = glow; for (let pass = 0; pass < 2; pass++) for (const [dx, dy] of [[1, 0], [0, 1]]) { const n = new Float32Array(g.length), r = 6 * SS; for (let c = 0; c < 3; c++) for (let l = 0; l < (dx ? h : w); l++) { let s = 0; const m = dx ? w : h, ix = i => ((dx ? l * w + i : i * w + l) * 3 + c); for (let i = -r; i < m; i++) { if (i + r < m) s += g[ix(i + r)]; if (i - r - 1 >= 0) s -= g[ix(i - r - 1)]; if (i >= 0) n[ix(i)] = s / (2 * r + 1); } } g = n; }
	const out = Buffer.alloc(W * H * 4); for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) { for (let c = 0; c < 3; c++) { let s = 0; for (let j = 0; j < SS; j++) for (let i = 0; i < SS; i++) { const k = ((y * SS + j) * w + x * SS + i) * 3 + c; s += Math.min(255, Math.max(px[k], glow[k]) + g[k] * 1.1); } out[(y * W + x) * 4 + c] = s / SS / SS; } out[(y * W + x) * 4 + 3] = 255; }
	return out;
}
const save = (n, o) => { P.write(path.join(OUT, n + '.png'), W, H, scene(o)); };
module.exports = { scene, W, H, P };
const GREEN = [70, 255, 120], VIOLET = [176, 112, 255], GOLD = [255, 208, 64];
const halo = (col, crown) => ({ ring }) => { ring([0, 28.6, -6.9], 6.7, 7.7, 48, col, 'z'); ring([0, 28.6, -6.9], 7.7, crown ? 13 : 9, 48, col, 'z', i => i % 6 < 1); };
const hands = col => ({ add }) => { for (const s of [-1, 1]) for (let i = 0; i < 14; i++) { const a = i * 2.4, r = 1 + (i % 4) * .55, x = s * 9.6 + Math.cos(a) * r, y = 25.5 + (i % 7) * .75, z = 7 + Math.sin(a) * r, d = .5; add([[x - d, y, z], [x, y - d, z], [x + d, y, z], [x, y + d, z]], col); } };
const both = (...f) => k => f.forEach(g => g(k));
const LOOK = {
	tech: { skin: 'doctor_doom', glow: 'doctor_doom_glow', cape: 'cape' },
	sorcery: { skin: 'doctor_doom', glow: 'doctor_doom_sorcery_glow', cape: 'cape', fx: halo(GREEN), bg: [30, 40, 46] },
	god: { skin: 'doctor_doom_god', glow: 'doctor_doom_god_glow', cape: 'cape_god', fx: halo(GOLD, true), bg: [52, 46, 40] },
	d2099: { skin: 'doom_2099', glow: 'doom_2099_glow', cape: 'cape_2099', bg: [44, 36, 38] },
	supreme: { skin: 'doom_sorcerer', glow: 'doom_sorcerer_glow', cape: 'cape_sorcerer', fx: halo(VIOLET), bg: [38, 34, 50] },
};
const beam = ({ add }) => { for (const [r, c] of [[1.1, [30, 130, 60]], [.55, [120, 255, 160]]]) add([[-6 - r, 21.6, 10], [-6 + r, 21.6, 10], [-6 + r, 21.6, 34], [-6 - r, 21.6, 34]], c), add([[-6, 21.6 - r, 10], [-6, 21.6 + r, 10], [-6, 21.6 + r, 34], [-6, 21.6 - r, 34]], c); };
const POSE = { tech: { right: [90, 0, 4], left: [-8, 0, 12], fx: beam }, sorcery: { right: [100, -20, 0], left: [100, 20, 0], fx: both(LOOK.sorcery.fx, hands(GREEN)), billow: .5 }, god: { right: [150, 0, 26], left: [150, 0, -26], fx: LOOK.god.fx, billow: .7, head: [10, 0, 0] } };
if (require.main === module) {
	const only = process.argv[3];
	const jobs = {};
	for (const k of ['tech', 'sorcery', 'god']) { jobs[k + '_1front'] = { ...LOOK[k], yaw: 0 }; jobs[k + '_2side'] = { ...LOOK[k], yaw: 90 }; jobs[k + '_3back'] = { ...LOOK[k], yaw: 180 }; jobs[k + '_4pose'] = { ...LOOK[k], ...POSE[k], yaw: -38, pitch: 10, zoom: 8.6 }; }
	for (const s of [0, 1]) { const t = s ? 'slim' : 'wide'; jobs['arms_' + t + '_1front'] = { ...LOOK.tech, slim: s, yaw: 0, zoom: 13.5, midY: 21 }; jobs['arms_' + t + '_2threequarter'] = { ...LOOK.tech, slim: s, yaw: -35, zoom: 13.5, midY: 21 }; }
	jobs.up_1hood = { ...LOOK.tech, yaw: -30, zoom: 20, midY: 27, pitch: 6 }; jobs.up_2hoodback = { ...LOOK.tech, yaw: 145, zoom: 20, midY: 27, pitch: 14 };
	const ME = { W: 64, H: 64, px: Buffer.alloc(64 * 64 * 4) }; const fill = (u, v, w, h, c) => { for (let y = v; y < v + h; y++) for (let x = u; x < u + w; x++) { const n = 1 - .08 * ((x * 7 + y * 5) % 3); ME.px.set([c[0] * n, c[1] * n, c[2] * n, 255], (y * 64 + x) * 4); } };
	fill(0, 0, 32, 16, [196, 150, 120]); fill(0, 0, 32, 10, [92, 62, 40]); fill(8, 10, 8, 6, [196, 150, 120]); for (const x of [9, 13]) { fill(x, 12, 1, 1, [240, 240, 240]); fill(x + 1, 12, 1, 1, [60, 90, 150]); } fill(16, 16, 24, 16, [120, 60, 60]); for (const [u, v] of [[40, 16], [32, 48]]) { fill(u, v, 16, 16, [196, 150, 120]); fill(u, v, 16, 8, [120, 60, 60]); } for (const [u, v] of [[0, 16], [16, 48]]) { fill(u, v, 16, 13, [60, 66, 96]); fill(u, v + 13, 16, 3, [50, 40, 36]); }
	tex['me' + false] = ME;
	const over = (upTo, arms, headOn) => ({ box }) => { const im = T('doctor_doom', false), c = p => p[1] < upTo; const b = (u, v, w, x, y, z, u2, v2, pv, r, cl) => { box(im, null, u, v, w, 12, 4, x, y, z, .06, pv, r, cl); box(im, null, u2, v2, w, 12, 4, x, y, z, .3, pv, r, cl); }; b(0, 16, 4, -4, 0, -2, 0, 32, [0, 0, 0], [0, 0, 0], c); b(16, 48, 4, 0, 0, -2, 0, 48, [0, 0, 0], [0, 0, 0], c); if (upTo > 12) b(16, 16, 8, -4, 12, -2, 16, 32, [0, 0, 0], [0, 0, 0], c); if (arms) for (const s of [-1, 1]) for (const [y0, y1, d] of arms) b(s < 0 ? 40 : 32, s < 0 ? 16 : 48, 4, s < 0 ? -8 - d : 4 + d, 12, -2, s < 0 ? 40 : 48, s < 0 ? 32 : 48, [s * (5 + d), 22, 0], [0, 0, s * 4], p => p[1] >= y0 && p[1] < y1); };
	const mask = (x, y, z, red) => ({ box }) => box(T('doctor_doom', false), T('doctor_doom_glow', false), 0, 0, 8, 8, 8, -4 + x, y, z - 8, .02, [0, 0, 0], [0, 0, 0], p => p[2] > z - .1 && p[1] < y + 7 && Math.abs(p[0] - x) < 3.2);
	const fire = (r, n, h, y0) => ({ add }) => { for (let i = 0; i < n; i++) { const a = i * 2.399, k = (i % 9) / 9, x = Math.cos(a) * r, z = Math.sin(a) * r, y = (y0 || 0) + k * h, d = .75 * (1 - k * .6); add([[x - d, y, z], [x, y - d, z], [x + d, y, z], [x, y + d * 2, z]], k < .4 ? [150, 255, 170] : [40, 200, 90]); } };
	const circle = ({ ring }) => { ring([0, .1, 0], 8.6, 9.2, 60, GREEN, 'y'); ring([0, .1, 0], 6.4, 6.8, 60, GREEN, 'y'); ring([0, .1, 0], 6.8, 8.6, 60, GREEN, 'y', i => i % 5 === 0); };
	const bare = { skin: 'me', hood: 0.001 - .001, capeLen: 0, yaw: -28, pitch: 12, zoom: 9.2 };
	jobs.suitup_1 = { ...bare, right: [80, 0, 0], fx: both(circle, mask(-6, 20, 15)) };
	jobs.suitup_2 = { ...bare, right: [80, 0, 0], fx: both(circle, fire(5.6, 60, 14), over(13), mask(-5, 23, 15)) };
	jobs.suitup_3 = { ...bare, fx: both(circle, fire(5.8, 60, 12, 10), over(24, [[12, 16, 2.4], [16.6, 20, 1.6], [20.4, 24.4, .8]]), mask(0, 25.5, 15)) };
	jobs.suitup_4 = { ...LOOK.tech, yaw: -28, pitch: 12, zoom: 9.2, noHead: true, hood: .5, billow: 1, right: [0, 0, -40], left: [0, 0, 40], fx: both(circle, ({ box }) => box(ME, null, 0, 0, 8, 8, 8, -4, 24, -4, 0, [0, 24, 0], [0, 0, 0]), mask(0, 25, 11)) };
	jobs.suitup_5 = { ...LOOK.tech, yaw: -16, pitch: 2, zoom: 19, midY: 27.5, billow: 1, fx: both(({ ring }) => { ring([0, 27, 5.8], 7.4, 7.9, 60, GREEN, 'z'); ring([0, 27, 5.8], 9.6, 9.9, 60, [40, 160, 80], 'z'); }) };
	jobs.suitup_6 = { ...LOOK.tech, yaw: -24, pitch: -10, zoom: 9, billow: .7, right: [0, 0, -14], left: [0, 0, 14], fx: circle };
	jobs.look_2099 = { ...LOOK.d2099, yaw: -28 }; jobs.look_supreme = { ...LOOK.supreme, yaw: -28 };
	for (const [n, o] of Object.entries(jobs)) if (!only || n.startsWith(only)) save(n, o);
}
