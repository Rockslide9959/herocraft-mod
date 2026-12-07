// ACT 2: the little machine (after scratchpad/tusk_refs/1.png). Half blocks, half smooth (user: "kinda blocky while still having smooth
// elements"): head, drum, spine, chest and gauntlets are boxes; the ball pods, round ends, claws, collar and spikes stay smooth.
const L = require('./lib.js');
const { V, Model, smooth, clamp, hex, mix, ink, star, frame, both, stack, goldStar, stud, PINK, HOT, PALE, NAVY, PURPLE, SILVER, DARK, block, inT } = L;

module.exports = function () {
	const m = new Model('tusk_act2', 1024, 7.5);
	m.bone('body', null, [0, 14, -1]); m.bone('base', 'body', [0, 11, -2]); m.bone('head', 'body', [0, 24, -0.4]);
	/** The orange-on-navy sunburst on its round ends. */
	const zig = (c, yc, zc, R) => {
		const y = c.p[1] - yc, z = c.p[2] - zc, d = star(z, y, R, R * 0.5, 7, 0.2);
		let k = mix(hex(0xFF7A2C), hex(0xE8303C), smooth(R * 0.5, 0, Math.hypot(y, z))); k = mix(k, NAVY(c), smooth(-0.12, 0.12, d)); return mix(k, hex(0xFFD84A), 1 - smooth(0.22, 0.42, Math.abs(d)));
	};
	// --- studded base drum with navy, starred ends
	m.on('base').box([0, 5.4, -2], [10.6, 8.6, 10.6], block('hot', c => c.f === 'top' && Math.abs(c.lx) < 3.6 && Math.abs(c.ly) < 3.2 ? hex(0x1E2E70) : c.f !== 'top' && c.f !== 'bottom' && Math.abs(c.ly + 2.8) < 0.4 ? hex(0x8C1658) : null), { bot: [0.86, 0.8], top: [0.94, 0.86] });
	both(s => m.ell([s * 5.0, 5.6, -2], [2.5, 4.5, 4.5], c => c.n[0] * s > 0.2 ? zig(c, 5.6, -2, 3.4) : NAVY(c), { nu: 22, nv: 12 }));
	if (0) m.ell([0, 5.6, -2], [7.4, 6.0, 6.2], c => {
		const ax = Math.abs(c.p[0]); if (ax > 5.1) return ink(zig(c, 5.6, -2, 3.6), ax - 5.1, 0.16);
		let k = HOT(c); k = ink(k, ax - 5.1, 0.16);
		if (c.p[1] > 9.4) k = mix(k, NAVY(c), 1 - smooth(-0.1, 0.1, Math.max(ax - 3.9, Math.abs(c.p[2] + 2) - 3.5)));
		return ink(k, c.p[1] - 2.2, 0.06, hex(0x8C1658), 0.6);
	}, { nu: 28, nv: 16 });
	for (const sz of [1, -1]) for (let i = -1; i <= 1; i++) for (const y of [7.4, 4.6]) {
		const x = i * 3.0, p = [x, y, -2 + sz * (4.78 + (y - 5.4) * 0.037)], n = [0, 0, sz];
		stud(m, p, n, 0.95, c => ink(NAVY(c), Math.hypot(c.p[0] - p[0], c.p[1] - p[1]) - 0.75, 0.1, hex(0xF8A8CC), 0.8));
	}
	// spider legs
	[[4.2, 1.4], [-4.2, 1.4], [4.0, -5.2], [-4.0, -5.2]].forEach(([x, z], i) => {
		m.bone('leg' + i, 'base', [x, 1.8, z]); const s = Math.sign(x), f = z > -2 ? 1 : -1;
		m.tube([[x, 2.2, z], [x + s * 2.2, 1.3, z + f * 1.2]], [0.55, 0.5], PURPLE, { nu: 6 }); m.ell([x + s * 2.3, 1.2, z + f * 1.3], [0.7, 0.7, 0.7], NAVY, { nu: 7, nv: 5 });
		m.tube([[x + s * 2.3, 1.2, z + f * 1.3], [x + s * 2.7, -1.6, z + f * 1.6], [x + s * 1.7, -5.4, z + f * 1.3]], [0.62, 0.5, 0.04], c => mix(SILVER(c), PURPLE(c), smooth(0.5, 0.1, c.v) * 0.6), { nu: 6 });
	});
	// --- segmented spine, curving back
	m.on('body');
	const sp = [[0, 10.6, -2.4], [0, 14.2, -4.0], [0, 18.2, -3.4], [0, 22.8, -1.0]];
	m.tube(sp, [1.7, 1.5, 1.45, 1.6], DARK, { nu: 8 });
	for (let i = 0; i < 9; i++) {
		const t = 0.04 + i / 8 * 0.9, f = t * 3, k = Math.min(2, Math.floor(f)), p = V.lerp(sp[k], sp[k + 1], f - k), d = V.norm(V.sub(sp[k + 1], sp[k])); p[2] -= Math.sin((f - k) * Math.PI) * 0.25;
		m.box(p, [4.2, 1.15, 3.6], block('purple', null, { edge: 0.2 }), { T: { x: [1, 0, 0], y: d, z: V.cross([1, 0, 0], d) }, key: 'vert' });
	}
	// --- shoulder girdle, winged collar, the little fork on the chest
	both(s => {
		m.on('body').tube([[s * 0.4, 20.4, 0.2], [s * 3.2, 21.2, 0.4], [s * 6.2, 23.0, 0.2]], [1.0, 0.85, 0.8], PURPLE, { e: 3 });
		m.tube([[s * 6.2, 23.2, -1.2], [s * 6.2, 23.2, 1.8]], [1.75, 1.75], c => { const d = Math.hypot(c.p[0] - s * 6.2, c.p[1] - 23.2); let k = PURPLE(c); if (Math.abs(c.n[2]) > 0.5) { k = ink(k, d - 1.25, 0.1); if (d < 0.55) k = NAVY(c); } return k; }, { nu: 14, capLen: 0.25, res: 1.6 });
		const wing = [[-3.2, 0.9], [-0.5, 1.5], [3.0, 1.9], [6.6, 3.0], [4.4, 0.3], [2.0, -0.9], [-1.0, -1.2], [-3.2, -0.8]].map(p => [p[0] * s, p[1]]);
		m.plate(wing, 0.5, 0.35, { o: [s * 4.8, 25.2, -0.6], x: V.norm([1, 0.02, -s * 0.12]), y: V.norm([0, 0.55, -0.83]), z: V.norm([0, 0.83, 0.55]) }, c => ink(HOT(c), c.ly - 0.35 - Math.abs(c.lx) * 0.16, 0.09, hex(0x7C1450), 0.8), { back: true, cen: [s * 1.0, 0.4] });
	});
	m.on('body').box([0, 18.8, 1.2], [4.6, 5.6, 2.8], block('purple', c => c.f === 'front' && c.ty > 0 && c.ty < c.ny - 1 && c.tx > 0 && c.tx < c.nx - 1 ? hex(c.tx % 2 ? 0xD84A90 : 0x4A0A34) : null), { bot: [0.76, 0.8] });
	if (0) m.tube([[0, 21.2, 0.8], [0, 16.2, 1.6]], [[2.1, 1.3], [1.6, 1.1]], c => {
		let k = PURPLE(c); if (c.n[2] > 0.2 && c.p[1] < 20.6 && c.p[1] > 17.2) { const f = Math.abs(((c.p[0] + 10.55) % 1.1) - 0.55); k = mix(HOT(c), hex(0x4A0A34), 1 - smooth(0.13, 0.24, f)); } return k;
	}, { nu: 14, e: 3.5, capLen: 0.3, res: 1.5 });
	// --- the helmet
	const visor = c => {
		const [x, y] = c.p; let k = mix(PINK(c), PALE(c), smooth(0.2, 0.95, c.n[2]) * 0.85 * smooth(27, 30.5, y)); k = mix(k, HOT(c), smooth(29, 26.5, y) * 0.6);
		if (c.n[2] > 0) { // the drip-shaped mouth guard
			for (const gx of [-3.0, -1.8, -0.6, 0.6, 1.8, 3.0]) {
				const top = 28.2 - (Math.abs(gx) < 1 ? 0.9 : 0) + (Math.abs(gx) > 2 ? 0.3 : 0), bot = 24.8, yy = clamp(y, bot + 0.36, top - 0.36), d = Math.hypot(x - gx, y - yy) - 0.36;
				k = mix(k, hex(0x8E1450), 1 - smooth(-0.08, 0.06, d)); k = ink(k, d - 0.05, 0.07);
			}
			k = ink(k, y - (29.0 - Math.abs(Math.sin(x * 1.31)) * 0.55), 0.08 * smooth(3.9, 3.4, Math.abs(x)) + 1e-3, hex(0x9C1C5C), 0.8);
		}
		if (c.n[2] > -0.3) k = ink(k, Math.abs(x) - 4.05, 0.09, hex(0x8C1658), 0.7);
		return k;
	};
	const mask = c => {
		const x = c.lx, y = c.ly, ax = Math.abs(x);
		if (c.f === 'front') {
			if (ax > 1 && ax < 2 && y > 0.2 && y < 2.2) return hex(0x120818); // the eyes
			const drip = -1.2 - [0, 0.8, 0, 0.8, 0.8, 0][Math.min(5, Math.floor(ax / 0.8))]; // the drip-shaped mouth guard
			if (y < drip && y > drip - 0.8) return hex(0x9C1C5C);
			if (y < drip - 0.8 && y > -4.6) return hex(Math.floor((ax + 0.4) / 0.8) % 2 ? 0x8E1450 : 0xE86CA8);
			if (y > -1.2 && y < 3.4) return hex(y > 2.6 ? 0xFFD6E6 : 0xFFB0D0);
		}
		return null;
	};
	m.on('head').box([0, 29.4, 0], [9.4, 10.6, 9.2], block('lit', mask), { bot: [0.86, 0.88] });
	m.box([0, 35.4, -0.3], [7.4, 1.8, 7.2], block('lit'));
	if (0) m.on('head').loft(stack([[36.6, 0.02, 0.02, 0, -0.4], [36.2, 2.3, 2.3, 0, -0.4], [34.2, 4.2, 4.2, 0, -0.3], [31, 4.75, 4.8, 0, -0.1, 2.2], [27.6, 4.7, 4.7, 0, 0.1, 2.4], [25, 4.1, 4.1, 0, 0.2, 2.5], [23.6, 2.8, 3.0, 0, 0.1], [23.3, 0.02, 0.02, 0, 0.1]], 20), visor, { nu: 26, res: 1.5 });
	goldStar(m, [0, 33.4, 4.75], [0, 0, 1], 1.05);
	m.tube([[-3.2, 36.9, -0.6], [0, 37.7, -0.6], [3.2, 36.9, -0.6]], [[0.95, 1.2], [0.95, 1.2], [0.95, 1.2]], c => Math.abs(c.p[0]) < 1.1 ? HOT(c) : ink(NAVY(c), Math.abs(c.p[0]) - 1.15, 0.12), { nu: 8 });
	both((s, S) => {
		goldStar(m.on('head'), [s * 2.9, 33.2, 4.75], [0, 0, 1], 0.85);
		m.ell([s * 4.5, 30.6, -0.8], [1.7, 5.0, 4.9], c => c.n[0] * s > 0.25 ? zig(c, 30.6, -0.8, 3.1) : NAVY(c), { nu: 20, nv: 12, res: 1.2 });
		// headset arms with their navy pods
		m.bone('pod' + S, 'head', [s * 3.8, 36.4, -0.6]);
		m.tube([[s * 3.0, 36.9, -0.6], [s * 4.9, 36.5, -0.6]], [1.25, 1.25], NAVY, { nu: 10, capLen: 0.4 });
		m.tube([[s * 4.6, 36.6, -0.6], [s * 8.4, 35.4, -0.2], [s * 12.0, 32.8, 0.4]], [0.85, 0.75, 0.75], c => ink(HOT(c), ((c.v * 13) % 1 - 0.5) / 2.2, 0.06, hex(0x7C1450), 0.85), { nu: 9, seg: 6, res: 1.3 });
		const pc = [s * 13.8, 31.2, 0.8];
		m.ell(pc, [3.5, 3.5, 3.0], NAVY, { nu: 18, nv: 12 });
		m.ring(V.add(pc, [0, 0, 2.3]), [1, 0, 0], [0, 1, 0], 1.75, 1.75, 0.55, NAVY, { nu: 8, n: 18 });
		m.ell(V.add(pc, [0, 0, 2.8]), [1.6, 1.6, 0.45], c => { const d = Math.hypot(c.p[0] - pc[0] - 0.2, c.p[1] - pc[1]); return mix(hex(0x0A0618), hex(0xC0203C), smooth(0.85, 1.35, d) * (c.p[0] < pc[0] + 0.3 ? 1 : 0.25)); }, { nu: 14, nv: 6, line: false, res: 1.6 });
	});
	// --- jointed arms: a rod, a slotted gauntlet, a pincer
	both((s, S) => {
		m.bone('arm' + S, 'body', [s * 6.2, 23.2, 0.3]);
		{ const y = V.norm([s * 4.2, -2.2, -0.2]), x = V.norm(V.cross(y, [0, 0, 1])); m.box([s * 8.5, 21.9, 0.3], [1.6, 4.6, 1.6], block('purple', null, { edge: 0.2 }), { T: { x, y, z: V.cross(x, y) } }); } m.ell([s * 10.9, 20.6, 0.2], [1.25, 1.25, 1.25], NAVY, { nu: 10, nv: 7 });
		m.bone('fore' + S, 'arm' + S, [s * 10.9, 20.6, 0.2]);
		const A = [s * 11.2, 20.9, -0.6], B = [s * 10.0, 16.4, 8.2], d = V.norm(V.sub(B, A)), at = t => V.lerp(A, B, t);
		let U = V.norm(V.cross(d, [1, 0, 0])); if (U[1] < 0) U = V.mul(U, -1); const X = V.cross(U, d), len = V.len(V.sub(B, A));
		m.ring(V.sub(A, V.mul(d, 1.3)), U, d, 0.9, 0.9, 0.2, SILVER, { nu: 5, n: 10 });
		m.box(at(0.5), [4.0, len + 1, 4.0], block('hot', c => (c.f === 'front' || c.f === 'back') && Math.abs(c.lx) < 1.3 && c.ty > 1 && c.ty < c.ny - 2 && c.ty % 2 ? hex(0x4A0A34) : null), { T: { x: X, y: V.mul(d, -1), z: V.cross(X, V.mul(d, -1)) } });
		if (0) m.tube([A, at(0.33), at(0.66), B], [2.0, 2.2, 2.25, 2.1], c => {
			let k = HOT(c); const t = V.dot(V.sub(c.p, A), d), h = V.dot(V.sub(c.p, at(t / len)), U);
			if (h > 0.2) for (let i = 0; i < 5; i++) k = ink(k, Math.max(0, Math.abs(t - 1.8 - i * 1.15) - 0.16, Math.abs(V.dot(V.sub(c.p, A), X)) - 1.3), 0.12);
			k = ink(k, t - 8.4, 0.12); return ink(k, t - 0.6, 0.1);
		}, { nu: 14, seg: 2, res: 1.5, capLen: 0.45 });
		m.ring(at(0.93), U, X, 2.25, 2.25, 0.45, PINK, { nu: 6, n: 14 });
		m.ell(V.add(B, V.mul(d, 0.7)), [1.6, 1.6, 1.6], DARK, { nu: 10, nv: 6 });
		for (const [nm, k, w] of [['clawU', 1, 1.5], ['clawD', -1, 1.15]]) {
			m.bone(nm + S, 'fore' + S, V.add(B, V.mul(U, k * 1.2)));
			const q = (a, b) => V.add(V.add(B, V.mul(d, a)), V.mul(U, k * b));
			m.tube([q(-0.4, 1.35), q(2.0, 2.0), q(4.4, 1.5), q(6.6, 0.15)], [[w, 0.75], [w * 1.05, 0.7], [w * 0.75, 0.5], [0.04, 0.04]], c => V.dot(c.n, U) * k < -0.2 ? mix(DARK(c), hex(0x6A1040), 0.35) : mix(HOT(c), PALE(c), smooth(0.4, 0.95, c.v) * 0.5), { nu: 10, up: U });
		}
	});
	return m.bake();
};
