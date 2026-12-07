// ACT 4: the giant (after scratchpad/tusk_refs/1.png; the chest face from 2.png)
const L = require('./lib.js');
const { V, Model, smooth, clamp, hex, mix, ink, star, starPoly, frame, both, stack, goldStar, stud, shade, PINK, HOT, PALE, GOLD, SILVER, BLUE } = L;

module.exports = function () {
	const m = new Model('tusk_act4', 1024, 4.6), seam = hex(0x6E1044), bl = hex(0x0A1C38);
	m.bone('body', null, [0, 38, 0]);
	const chest = c => {
		const [x, y] = c.p, ax = Math.abs(x); let k = mix(PINK(c), HOT(c), 0.35);
		if (c.n[2] > 0) {
			const slot = (x0, y0, x1, y1, w) => {
				const dx = x1 - x0, dy = y1 - y0, t = clamp(((x - x0) * dx + (y - y0) * dy) / (dx * dx + dy * dy)), d = Math.hypot(x - x0 - dx * t, y - y0 - dy * t) - w;
				k = mix(k, hex(0x12040E), 1 - smooth(-0.05, 0.15, d)); k = ink(k, d - 0.35, 0.12, seam, 0.7);
			};
			slot(0.6, 56.2, 4.6, 57.8, 0.6); slot(0.8, 52.6, 3.6, 47.6, 0.6);
			k = ink(k, x - 0.1 - (y - 50) * 0.02, 0.12 * smooth(58, 59, y) + 1e-3, seam, 0.9);
		} else { k = ink(k, x, 0.16, seam, 0.8); k = ink(k, y - 53 + ax * 0.25, 0.14, seam, 0.8); k = ink(k, y - 46 + ax * 0.12, 0.14, seam, 0.8); }
		if (c.n[2] > 0.1) { k = ink(k, y - (47.2 - Math.sqrt(Math.max(0, 1 - ((ax - 6.2) / 6.6) ** 2)) * 1.6), 0.15 * smooth(12.8, 12, ax) * smooth(0.3, 0.8, ax) + 1e-3, seam, 0.8); k = ink(k, ax - 11.7 - (y - 50) * 0.08, 0.14 * smooth(41.5, 43, y) * smooth(60, 58, y) + 1e-3, seam, 0.8); }
		k = ink(k, y - 42.6 - ax * 0.12, 0.15, seam, 0.9);
		return mix(k, hex(0x7C1450), smooth(60.6, 62.6, y) * 0.55 * smooth(9, 5, ax));
	};
	m.on('body').loft(stack([[62.4, 0.02, 0.02, 0, -1.4], [62.6, 5, 3.4, 0, -1.6], [62.2, 10.5, 5.4, 0, -1.2, 2.3], [59, 13.4, 7.4, 0, -0.4, 2.5], [53, 13.6, 8.6, 0, 0.2, 2.6], [47, 11.9, 7.8, 0, 0.2, 2.5], [42, 10.2, 6.8, 0, 0, 2.4], [39, 9.6, 6.4, 0, 0, 2.3], [36, 9.0, 6.0, 0, -0.2, 2.2], [33, 5, 4, 0, -0.2], [32.8, 0.02, 0.02, 0, -0.2]], 20), chest, { nu: 28, res: 1.5 });
	// a raised collar, open in the middle: there is no head on these shoulders
	m.ring([0, 62.0, -1.4], [1, 0, 0], [0, -0.1, 1], 6.2, 4.4, 1.1, HOT, { nu: 8, n: 24 });
	m.ell([0, 62.3, -1.4], [5.4, 0.8, 3.7], () => hex(0x2A0A1E), { nu: 16, nv: 6, line: false });
	m.ring([0, 40.6, 0], [1, 0, 0], [0, 0, 1], 10.3, 6.95, 0.8, GOLD, { nu: 6, n: 32 });
	// the dotted plate on its left breast
	const pl = (rx, ry) => Array.from({ length: 24 }, (_, i) => { const t = 2 * Math.PI * i / 24; return [Math.sin(t) * rx, Math.cos(t) * ry * (Math.cos(t) < 0 ? 0.85 : 1)]; });
	m.plate(pl(3.9, 4.9), 1.0, 1.0, frame([7.6, 52.6, 7.35], [0.45, 0.02, 1], 0.15), c => {
		let k = PINK(c); for (const [a, b] of [[-1.5, 2.3], [1.2, 2.5], [0, 0.4], [-2, -0.4], [2.1, 0.2], [-0.9, -2.2], [1.3, -2]]) k = mix(k, hex(0x2A0818), 1 - smooth(0.16, 0.34, Math.hypot(c.lx - a, c.ly - b)));
		return ink(k, Math.hypot(c.lx / 3.9, c.ly / 4.9) - 0.84, 0.03, seam, 0.7);
	});
	// --- the face in its chest, under a horseshoe
	m.bone('face', 'body', [-4.6, 53.4, 7]);
	const F = frame([-4.7, 53.2, 8.1], [-0.28, 0.03, 1], 0);
	m.plate([[0, 6.4], [2.2, 6.1], [3.7, 4.9], [4.3, 2.4], [4.2, -0.4], [3.5, -3], [2.2, -5.1], [0.9, -6], [0, -6.2], [-0.9, -6], [-2.2, -5.1], [-3.5, -3], [-4.2, -0.4], [-4.3, 2.4], [-3.7, 4.9], [-2.2, 6.1]], 2.0, 1.9, F, c => {
		const x = c.lx, y = c.ly, ax = Math.abs(x); let k = mix(PALE(c), PINK(c), 0.3 + 0.5 * smooth(2.4, 4.2, Math.hypot(x, y * 0.7)));
		k = mix(k, hex(0xB83C78), 0.65 * (1 - smooth(0.5, 1.6, Math.hypot((ax - 1.75) / 1.1, (y + 0.5) / 0.8)))); // sunken eyes
		k = ink(k, y - (0.75 + (ax - 1.7) * -0.22), 0.16 * smooth(0.4, 0.8, ax) * smooth(3.2, 2.7, ax) + 1e-3, seam, 0.9); // brows
		k = ink(k, ax - (0.35 + (0.4 - y) * 0.12), 0.1 * smooth(-2.4, -2.0, y) * smooth(0.4, 0, y) + 1e-3, seam, 0.7); k = ink(k, y + 2.35 - ax * 0.1, 0.1 * smooth(0.95, 0.7, ax) + 1e-3, seam, 0.8); // nose
		k = ink(k, y + 3.75 + x * x * 0.1, 0.15 * smooth(1.9, 1.5, ax) + 1e-3, seam, 0.95); k = ink(k, ax - 2.5 - (y + 3) * 0.1, 0.08 * smooth(-4.4, -4, y) * smooth(-1.6, -2, y) + 1e-3, seam, 0.5);
		return k;
	}, { res: 2.4, bevel: 0.8 });
	const at = (x, y, z) => V.add(F.o, V.add(V.mul(F.x, x), V.add(V.mul(F.y, y), V.mul(F.z, z))));
	both(s => m.plate(starPoly(0.85, 0.38), 0.3, 0.15, Object.assign({}, F, { o: at(s * 1.7, -0.45, 2.2) }), () => hex(0x14060F), { line: false }));
	const shoe = []; for (let i = 0; i <= 10; i++) { const a = Math.PI * (-0.18 + 1.36 * i / 10); shoe.push(at(-Math.cos(a) * 1.45, 3.6 - Math.sin(a) * 1.6, 2.15)); }
	m.tube(shoe, shoe.map(() => [0.5, 0.36]), GOLD, { nu: 7, seg: 2, up: F.z });
	// --- pauldrons: wide domes, a gold star on each, rolled gold-studded rims
	both((s, S) => {
		m.bone('pad' + S, 'body', [s * 13, 60, 0]);
		const O = [s * 17.6, 58.8, -0.2], up = V.norm([s * 0.42, 1, 0.12]), T = frame(O, up, 0, [0, 0, -1]), R = 9.6, P = [];
		for (let j = 0; j <= 9; j++) { const t = j / 9 * 0.5 * Math.PI, rr = Math.max(1e-3, Math.sin(t)) * R, h = Math.cos(t) * 6.6; P.push({ c: V.add(O, V.mul(T.z, h)), a: V.mul(T.x, rr), b: V.mul(T.y, rr * 0.95) }); }
		P.push({ c: V.add(O, V.mul(T.z, -0.8)), a: V.mul(T.x, R * 0.85), b: V.mul(T.y, R * 0.8) }, { c: V.add(O, V.mul(T.z, 1.6)), a: V.mul(T.x, 1e-3), b: V.mul(T.y, 1e-3) });
		const C = V.add(O, V.mul(T.z, 2)), f = frame(C, V.norm([s * 0.5, 0.62, 1.05])), b = frame(C, V.norm([s * 0.5, 0.62, -1.1]));
		m.loft(P, c => {
			const q = V.sub(c.p, C), z = V.dot(q, f.z), zb = V.dot(q, b.z), g = z > zb ? f : b; let d = star(V.dot(q, g.x), V.dot(q, g.y), 4.1, 1.85);
			if (Math.max(z, zb) < 1) d = 9; return ink(mix(GOLD(c), PINK(c), smooth(-0.1, 0.14, d)), d, 0.24, seam, 0.95);
		}, { nu: 22, res: 1.35 });
		m.ring(O, T.x, T.y, R * 0.98, R * 0.94, 1.05, HOT, { nu: 6, n: 22 });
		for (let i = 0; i < 9; i++) { const a = i / 9 * 2 * Math.PI + 0.3, rd = V.add(V.mul(T.x, Math.cos(a)), V.mul(T.y, Math.sin(a) * 0.96)); stud(m, V.add(V.add(O, V.mul(rd, R + 0.95)), V.mul(T.z, 0.25)), rd, 0.72, GOLD, 'gstud'); }
	});
	// --- heavy plated arms, blue gloves
	both((s, S) => {
		m.bone('arm' + S, 'body', [s * 16.2, 57, 0]);
		const plates = (a, b) => c => { let k = mix(PINK(c), HOT(c), 0.2); for (const t of [a, b]) k = ink(k, c.v - t, 0.012, seam, 0.9); return c.cb > 0 ? ink(k, c.ca, 0.03, seam, 0.5) : k; };
		m.tube([[s * 16.2, 57.2, 0], [s * 19.2, 51, -0.4], [s * 21.2, 44.4, -0.8]], [4.4, 4.6, 3.6], plates(0.5, 0.75), { nu: 16 });
		m.bone('fore' + S, 'arm' + S, [s * 21.4, 43.6, -0.9]);
		m.ell([s * 21.6, 43.4, -1.0], [4.0, 3.6, 3.9], HOT, { nu: 16, nv: 9 });
		m.tube([[s * 21.6, 42.6, -0.6], [s * 22.6, 37.2, 1.2], [s * 22.8, 31.2, 3.4]], [3.6, 4.1, 3.0], plates(0.35, 0.7), { nu: 16 });
		for (let i = 0; i < 4; i++) { const t = i / 3; stud(m, [s * (24.9 + Math.sin(t * 3.14) * 1.3), 40.6 - t * 8.4, -0.2 + t * 3.2], [s, 0, 0.35], 0.75, GOLD, 'gstud'); }
		m.ring([s * 22.8, 30.6, 3.6], [1, 0, 0], V.norm([0, 0.35, 1]), 3.3, 3.3, 0.8, GOLD, { nu: 7, n: 18 });
		m.bone('hand' + S, 'fore' + S, [s * 22.8, 30.2, 3.7]);
		m.tube([[s * 22.8, 30.2, 3.7], [s * 22.8, 27.2, 4.6], [s * 22.7, 24.8, 5.2]], [[2.5, 2.0], [3.0, 1.9], [2.6, 1.6]], c => ink(BLUE(c), c.v - 0.35, 0.015, bl, 0.8), { nu: 12, up: [s, 0, 0] });
		for (let i = 0; i < 4; i++) { const z = 3.1 + i * 1.5, x = s * (23.0 - Math.abs(i - 1.5) * 0.15); m.tube([[x, 25.2, z], [x - s * 0.3, 22.6, z + 0.5], [x - s * 1.5, 20.6, z + 0.4], [x - s * 2.9, 20.0, z + 0.2]], [0.88, 0.85, 0.75, 0.6], c => ink(ink(BLUE(c), c.v - 0.42, 0.02, bl, 0.8), c.v - 0.62, 0.02, bl, 0.8), { nu: 6, seg: 2 }); }
		m.tube([[s * 22.0, 28.2, 6.2], [s * 20.4, 26.0, 7.8], [s * 19.4, 23.8, 7.8]], [0.95, 0.9, 0.7], BLUE, { nu: 8 });
	});
	// --- starred legs, blue pointed boots
	both((s, S) => {
		m.bone('leg' + S, 'body', [s * 5, 36, 0]);
		const P = c => ink(mix(HOT(c), hex(0xB02A70), 0.35), Math.sin(c.p[1] * 0.9 + c.p[0]) * 0.6 + (c.u % 0.25) * 4 - 0.5, 0.05, seam, 0.3);
		m.tube([[s * 4.8, 37, 0], [s * 6.4, 28, 0.8], [s * 7.6, 19.4, 1.0]], [5.0, 4.8, 3.6], P, { nu: 16 });
		m.bone('shin' + S, 'leg' + S, [s * 7.6, 19, 1.0]);
		m.tube([[s * 7.6, 19.8, 1.0], [s * 8.4, 13, 0], [s * 8.8, 7.6, -0.4], [s * 9, 5.2, -0.2]], [3.7, 3.8, 2.9, 4.1], c => ink(P(c), c.p[1] - 6.6, 0.16, seam, 0.9), { nu: 16, capLen: 0.2 });
		goldStar(m, [s * 8.0, 16.6, 4.35], [0, 0.12, 1], 2.5, 0.1 * s); goldStar(m, [s * 8.6, 10.8, 3.2], [0, 0.1, 1], 2.1, -0.15 * s); goldStar(m, [s * 12.0, 14.4, 0.2], [s, 0.1, 0.1], 2.2); goldStar(m, [s * 11.6, 9.4, -0.4], [s, 0, 0], 1.8);
		m.bone('boot' + S, 'shin' + S, [s * 9, 4.6, 0]);
		m.tube([[s * 8.8, 2.9, -3.0], [s * 9, 3.1, 0], [s * 9.4, 2.4, 4.4], [s * 10.6, 1.4, 9.4], [s * 11.4, 1.5, 12.6]], [[2.9, 2.8], [3.2, 3.0], [3.0, 2.3], [1.8, 1.3], [0.25, 0.25]], c => c.p[1] < 0.75 ? hex(0x14223E) : ink(BLUE(c), c.p[1] - 0.85, 0.1, hex(0x0A1428), 0.8), { nu: 14, up: [0, 1, 0], warp: p => [p[0], Math.max(p[1], 0), p[2]] });
	});
	// --- the skirt: strings of hanging ovals, flaring out, a little bell at each end
	const COL = 20, ROW = 5, OV = c => shade(c.n, hex(0xB03878), hex(0xF584B4), hex(0xFFE2EE), 0.75);
	for (let i = 0; i < COL; i++) {
		const a = (i + 0.5) / COL * 2 * Math.PI, dx = Math.sin(a), dz = Math.cos(a);
		const pos = k => { const f = k / ROW, fl = 1 + f * 0.42 + f * f * 0.14; return [dx * 10.6 * fl, 39.2 - k * 4.8, dz * 7.4 * (fl + f * 0.12)]; };
		let parent = 'body';
		for (let k = 0; k < ROW; k++) {
			if (k % 2 === 0) { const nm = 'sk' + i + '_' + k / 2; m.bone(nm, parent, pos(k)); parent = nm; }
			const p = pos(k + 0.5), q = V.norm(V.sub(pos(k), pos(k + 1))), T = frame(p, [dx / 10.6, 0, dz / 7.4], 0, q), Z = V.cross(T.x, q);
			m.ell(p, [1.78, 2.34, 0.62], OV, { ax: [T.x, q, Z], nu: 8, nv: 6, res: 1.3, key: 'oval' + (dz > 0.3 ? 'f' : dz < -0.3 ? 'b' : dx > 0 ? 'l' : 'r') });
			m.ell(V.add(p, V.mul(q, 2.4)), [0.34, 0.4, 0.34], SILVER, { nu: 4, nv: 2, key: 'link', line: false });
		}
		const e = pos(ROW);
		if (i % 2 === 0) m.loft([{ c: [e[0], e[1] + 0.3, e[2]], a: [0.2, 0, 0], b: [0, 0, 0.2] }, { c: [e[0], e[1] - 1.5, e[2]], a: [1.2, 0, 0], b: [0, 0, 1.2] }, { c: [e[0], e[1] - 1.6, e[2]], a: [1e-3, 0, 0], b: [0, 0, 1e-3] }], HOT, { nu: 8, key: 'bell' });
	}
	return m.bake();
};
