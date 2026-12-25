// v0.18.11 pet armour on the vanilla models, without a client. node preview.js <vanilla assets/minecraft/textures/entity> <out.png> <body,...> <suit,...>
'use strict';
const path = require('path'), PNG = require('../../pnglib.js'), { BODIES } = require('./tables.js'), { DOG } = require('../make_wolf_armor.js'), { SUITS, pack, paint } = require('./paint.js');
const [, , TEX, OUT, WHO = 'cat,parrot,horse', WEAR = 'mark_vii,mark_11'] = process.argv;
const M = (a, b) => { const o = []; for (let r = 0; r < 3; r++) for (let c = 0; c < 4; c++) o.push(a[r * 4] * b[c] + a[r * 4 + 1] * b[4 + c] + a[r * 4 + 2] * b[8 + c] + (c === 3 ? a[r * 4 + 3] : 0)); return o; };
const T = (x, y, z) => [1, 0, 0, x, 0, 1, 0, y, 0, 0, 1, z], S = k => [k, 0, 0, 0, 0, k, 0, 0, 0, 0, k, 0];
const RX = a => { const c = Math.cos(a), s = Math.sin(a); return [1, 0, 0, 0, 0, c, -s, 0, 0, s, c, 0]; }, RY = a => { const c = Math.cos(a), s = Math.sin(a); return [c, 0, s, 0, 0, 1, 0, 0, -s, 0, c, 0]; }, RZ = a => { const c = Math.cos(a), s = Math.sin(a); return [c, -s, 0, 0, s, c, 0, 0, 0, 0, 1, 0]; };
const part = (p, r = [0, 0, 0]) => M(T(...p), M(RZ(r[2]), M(RY(r[1]), RX(r[0])))), H = Math.PI / 2;
// vanilla models: bone -> [parent, pivot, rotation, boxes [u, v, x, y, z, w, h, d, inflate, mirror]]
const { MODELS } = require('./models.js');
function scene(kind, pose) {
	const m = MODELS[kind], bones = {}, get = n => bones[n] || (bones[n] = (() => { const q = { ...m.bones[n], ...(m.poses[pose] || {})[n] }; const own = part(q.at || [0, 0, 0], q.rot); return q.in ? M(get(q.in), own) : own; })());
	for (const n of Object.keys(m.bones)) get(n);
	return bones;
}
function render(img, W, ox, oy, w, h, quads, view, k, mid) {
	const z = new Float32Array(w * h).fill(1e9), C = M(RX(view[1]), RY(view[0]));
	for (const q of quads) {
		const v = q.v.map(p => { const x = p[0] - mid[0], y = p[1] - mid[1], zz = p[2] - mid[2]; const r = [0, 1, 2].map(i => C[i * 4] * x + C[i * 4 + 1] * y + C[i * 4 + 2] * zz); const f = 90 / (90 + r[2]); return [w / 2 + r[0] * k * f, h / 2 + r[1] * k * f, r[2]]; });
		for (const t of [[0, 1, 2], [0, 2, 3]]) {
			const [a, b, c] = t.map(i => v[i]), [ua, ub, uc] = t.map(i => q.uv[i]), den = (b[1] - c[1]) * (a[0] - c[0]) + (c[0] - b[0]) * (a[1] - c[1]);
			if (Math.abs(den) < 1e-6) continue;
			for (let y = Math.max(0, Math.floor(Math.min(a[1], b[1], c[1]))); y <= Math.min(h - 1, Math.ceil(Math.max(a[1], b[1], c[1]))); y++) for (let x = Math.max(0, Math.floor(Math.min(a[0], b[0], c[0]))); x <= Math.min(w - 1, Math.ceil(Math.max(a[0], b[0], c[0]))); x++) {
				const l = ((b[1] - c[1]) * (x + .5 - c[0]) + (c[0] - b[0]) * (y + .5 - c[1])) / den, n = ((c[1] - a[1]) * (x + .5 - c[0]) + (a[0] - c[0]) * (y + .5 - c[1])) / den, o = 1 - l - n;
				if (l < 0 || n < 0 || o < 0) continue;
				const d = l * a[2] + n * b[2] + o * c[2]; if (d >= z[y * w + x]) continue;
				const tx = Math.min(q.t.W - 1, Math.max(0, Math.floor(l * ua[0] + n * ub[0] + o * uc[0]))), ty = Math.min(q.t.H - 1, Math.max(0, Math.floor(l * ua[1] + n * ub[1] + o * uc[1]))), i = (ty * q.t.W + tx) * 4;
				if (q.t.px[i + 3] < 100) continue;
				z[y * w + x] = d; const g = q.t.gl && q.t.gl[i + 3] ? 1 : q.light, j = ((oy + y) * W + ox + x) * 4; for (let e = 0; e < 3; e++) img[j + e] = Math.min(255, q.t.px[i + e] * g + (g === 1 && q.t.gl && q.t.gl[i + 3] ? q.t.gl[i + e] : 0));
			}
		}
	}
}
function box(out, m, [x0, y0, z0, x1, y1, z1], u, t, w, h, d, tex, mirror) {
	const v = [[x0, y0, z0], [x1, y0, z0], [x1, y1, z0], [x0, y1, z0], [x0, y0, z1], [x1, y0, z1], [x1, y1, z1], [x0, y1, z1]].map(p => [0, 1, 2].map(i => m[i * 4] * p[0] + m[i * 4 + 1] * p[1] + m[i * 4 + 2] * p[2] + m[i * 4 + 3]));
	const R = [[u + d, t, u + d + w, t + d], [u + d + w, t + d, u + d + 2 * w, t], [u, t + d, u + d, t + d + h], [u + d, t + d, u + d + w, t + d + h], [u + d + w, t + d, u + 2 * d + w, t + d + h], [u + 2 * d + w, t + d, u + 2 * d + 2 * w, t + d + h]];
	const F = [[5, 4, 0, 1], [2, 3, 7, 6], [0, 4, 7, 3], [1, 0, 3, 2], [5, 1, 2, 6], [4, 5, 6, 7]], N = [[0, -1, 0], [0, 1, 0], [-1, 0, 0], [0, 0, -1], [1, 0, 0], [0, 0, 1]];
	F.forEach((f, i) => { const r = R[mirror && i === 2 ? 4 : mirror && i === 4 ? 2 : i], n = [0, 1, 2].map(e => m[e * 4] * N[i][0] + m[e * 4 + 1] * N[i][1] + m[e * 4 + 2] * N[i][2]); const a = mirror ? [r[0], r[2]] : [r[2], r[0]];
		out.push({ v: f.map(e => v[e]), uv: [[a[0], r[1]], [a[1], r[1]], [a[1], r[3]], [a[0], r[3]]].map(q => q.map(e => e * (tex.k || 1))), t: tex, light: 0.72 - n[1] * 0.22 - n[2] * 0.06 + Math.abs(n[0]) * -0.05 }); });
}
BODIES.wolf = DOG;
const Q = +(process.argv[6] || 1), cw = 300 * Q, ch = 270 * Q, VIEWS = [['stand', 0, 0], ['stand', H, 0.06], ['stand', Math.PI, 0.15], ['alt', 0.65, 0.35], ['alt', -2.4, 0.4]], rows = [];
for (const who of WHO.split(',')) for (const id of WEAR.split(',')) rows.push([who, id]);
const W = cw * VIEWS.length, HH = ch * rows.length, img = Buffer.alloc(W * HH * 4, 255); for (let i = 0; i < img.length; i += 4) { img[i] = 172; img[i + 1] = 202; img[i + 2] = 240; }

rows.forEach(([who, id], r) => {
	if (who === 'player') { // in the suit itself
		const s = PNG.read(`src/main/resources/assets/projecthero/textures/armor/${id}.png`), g = PNG.read(`src/main/resources/assets/projecthero/textures/armor/${id}_glowmask.png`), px = Buffer.from(s.px), gl = Buffer.from(g.px);
		for (let y = 0; y < 8; y++) for (let x = 0; x < 8; x++) { const a = (y * 64 + 56 + x) * 4, b = ((8 + y) * 64 + 40 + x) * 4; if (s.px[a + 3] > 100) { s.px.copy(px, b, a, a + 4); g.px.copy(gl, b, a, a + 4); } }
		const t = { W: 64, H: 64, px, gl };
		VIEWS.forEach(([pose, yaw, pitch], c) => { const q = []; for (const [u, v, x, y, z, w, h, d, u2, v2, gr] of [[0, 0, -4, -8, -4, 8, 8, 8, 32, 0, 0.5], [16, 16, -4, 0, -2, 8, 12, 4, 16, 32, 0.25], [40, 16, -8, 0, -2, 4, 12, 4, 40, 32, 0.25], [32, 48, 4, 0, -2, 4, 12, 4, 48, 48, 0.25], [0, 16, -4, 12, -2, 4, 12, 4, 0, 32, 0.25], [16, 48, 0, 12, -2, 4, 12, 4, 0, 48, 0.25]])
			for (const [uu, vv, e] of [[u, v, 0], [u2, v2, gr]]) box(q, T(0, 0, 0), [x - e, y - e, z - e, x + w + e, y + h + e, z + d + e], uu, vv, w, h, d, t);
			render(img, W, c * cw, r * ch, cw, ch, q, [yaw, pitch], 6.6 * Q, [0, 8, 0]); });
		return;
	}
	const [kind, body = who] = [who], B = BODIES[body], m = MODELS[kind]; const used = pack(B); const a = paint(B, SUITS[id.split(':')[0]] || 'mark_vii', +(id.split(':')[1] || 0), process.env.STYLE), tex = { W: a.T, H: a.T, px: a.px, gl: a.gl, k: a.T / B.tex };
	const coat = PNG.read(path.join(TEX, m.tex)); const van = { W: coat.W, H: coat.H, px: coat.px };
	if (r === 0 || rows[r - 1][0] !== who) console.log(who, B.plates.length, 'plates, texture to row', used, 'of', a.T);
	VIEWS.forEach(([pose, yaw, pitch], c) => {
		pose = pose === 'alt' ? m.alt : pose; const bones = scene(kind, pose), quads = [];
		for (const [n, q] of Object.entries(m.bones)) for (const [u, v, x, y, z, w, h, d, g = 0, mirror] of q.boxes || []) if (!(q.hide)) box(quads, bones[n], [x - g, y - g, z - g, x + w + g, y + h + g, z + d + g], u, v, w, h, d, van, mirror);
		if (id !== 'none') for (const b of B.plates) {
			const l = [b.u, b.v, b.w, b.h, b.d, tex];
			if (b.bone === 'EMITTER') for (const s of [0, 1]) { const e = B.emitter, X = s ? -e.at[0] : e.at[0], t = B.turned.includes(e.bone), at = t ? [X, e.at[2], -e.at[1]] : [X, e.at[1], e.at[2]], bone = bones[m.map[e.bone]], up = c >= 3;
				const rx = Math.atan2(bone[9], bone[5]); let mm = M(bone, M(T(...at), RX(up ? -rx : t ? -H : 0))); if (!up) mm = M(mm, M(T(0, 1.15 * e.size, 0), RY(s ? -H : H))); box(quads, mm, b.local, ...l); }
			else if (b.bone === 'LEG' && b.limb < 0) for (const n of m.map.LEG) box(quads, bones[n], b.local, ...l);
			else { const names = [].concat(m.map[b.bone]); box(quads, bones[names[b.limb > 0 && names.length > 1 ? b.limb : 0]], b.local, ...l); }
		}
		render(img, W, c * cw, r * ch, cw, ch, quads, [yaw, pitch], m.zoom * Q, m.mid);
	});
});
PNG.write(OUT, W, HH, img); console.log('->', OUT);
