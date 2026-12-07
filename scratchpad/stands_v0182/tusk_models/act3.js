// ACT 3: the crested walker (after scratchpad/tusk_refs/1.png). Half blocks, half smooth (user: "kinda blocky while still having smooth
// elements"): shell, face, belly, hips, arms and legs are boxes; the ball shoulders, crest, joints, feelers and claws stay smooth.
const L = require('./lib.js');
const { V, Model, smooth, hex, mix, ink, star, frame, both, stack, stud, PINK, HOT, PALE, NAVY, GOLD, SILVER, block } = L;

module.exports = function () {
	const m = new Model('tusk_act3', 1024, 7.6), seam = hex(0x7C1450);
	m.bone('body', null, [0, 26, 0]);
	const shell = c => {
		const [x, y, z] = c.p, ax = Math.abs(x); let k = mix(HOT(c), PINK(c), 0.4);
		if (c.n[2] > -0.1) { k = ink(k, y - (36.2 - ax * ax * 0.035 + (z < 2 ? 0.6 : 0)), 0.14 * smooth(3.4, 4, ax) + 1e-3, seam, 0.9); k = ink(k, ax - (6.6 - (y - 34) * 0.18), 0.12 * smooth(36, 37, y) * smooth(46, 43, y) + 1e-3, seam, 0.8); }
		else { k = ink(k, y - 36.5, 0.14, seam, 0.9); k = ink(k, ax - 4.4, 0.12 * smooth(30, 32, y) + 1e-3, seam, 0.8); k = ink(k, y - 42.5, 0.12 * smooth(4.6, 4.2, ax) + 1e-3, seam, 0.8); }
		return ink(k, y - 31.1, 0.16);
	};
	/** A box along a limb from a to b. */
	const limb = (a, b, w, d, name, extra, o = {}) => { const y = V.norm(V.sub(a, b)), x = V.norm(V.cross(y, [0, 0, 1])); m.box(V.lerp(a, b, 0.5), [w, V.len(V.sub(a, b)), d], block(name, extra), Object.assign({ T: { x, y, z: V.cross(x, y) } }, o)); };
	const plateSeam = c => c.f !== 'top' && c.f !== 'bottom' && c.ty === Math.floor(c.ny * 0.6) ? seam : c.f === 'back' && Math.abs(Math.abs(c.lx) - 4.4) < 0.4 ? seam : null;
	m.on('body').box([0, 35.2, -0.3], [17.2, 8.6, 13.6], block('hot', plateSeam), { bot: [0.86, 0.9] });
	m.box([0, 42.4, -0.9], [14.4, 6.2, 11.6], block('pink', c => c.f === 'back' && Math.abs(Math.abs(c.lx) - 4.4) < 0.4 ? seam : null), { top: [0.86, 0.88] });
	m.box([0, 46.8, -0.8], [9.4, 3.0, 7.6], block('pink'), { top: [0.8, 0.8] });
	m.box([0, 30.2, 0.1], [12, 2.2, 10.4], block('hot'), { bot: [0.8, 0.8] });
	if (0) m.on('body').loft(stack([[49, 0.02, 0.02, 0, -0.4], [48.5, 2.8, 2.6, 0, -0.5], [46, 5.6, 5.0, 0, -0.9], [41.5, 8.0, 7.0, 0, -1.0], [36.5, 9.2, 7.6, 0, -0.5, 2.1], [32.5, 8.7, 7.2, 0, 0.1, 2.2], [29.6, 6.6, 5.8, 0, 0.2], [28.4, 3, 3, 0, 0], [28.3, 0.02, 0.02]], 24), shell, { nu: 30 });
	// the face: two tall panels either side of the crest
	both(s => {
		const slots = c => { if (c.f !== 'front') return null; const x = Math.abs(c.lx); return c.ty >= c.ny - 3 && c.ty < c.ny - 1 && x < 0.9 ? hex(0x3A0A24) : c.ty > 1 && c.ty < c.ny - 4 && c.ty % 2 && x < 0.5 ? hex(0x14060F) : null; };
		m.on('body').box([s * 2.5, 36.2, 7.2], [3.6, 8.4, 3.4], block('lit', slots));
		{ const y = V.norm([0, 1, -0.55]); m.box([s * 2.4, 42.8, 5.3], [3.4, 6.4, 3], block('lit'), { T: { x: [1, 0, 0], y, z: V.cross([1, 0, 0], y) } }); }
		if (0) m.on('body').tube([[s * 1.95, 47.0, 2.4], [s * 2.1, 43.0, 6.2], [s * 2.15, 37.5, 8.1], [s * 1.9, 32.6, 8.0]], [[0.9, 0.8], [1.75, 1.2], [1.95, 1.3], [1.5, 1.1]], c => {
			const [x, y] = c.p, dx = x * s - 2.1; let k = mix(PINK(c), PALE(c), smooth(0.3, 0.9, c.n[2]) * 0.55);
			if (c.n[2] > 0.2 || c.n[1] > 0.4) {
				for (const g of [-0.85, 0.85]) k = ink(k, dx - g, 0.09 * smooth(32.9, 33.6, y) * smooth(46, 45, y) + 1e-3, hex(0x8C1658), 0.85);
				for (const yy of [38.2, 37.1, 36.0]) k = mix(k, hex(0x14060F), 1 - smooth(0.2, 0.34, Math.hypot(dx - 0.05, y - yy)));
				k = mix(k, hex(0x3A0A24), 1 - smooth(0.3, 0.5, Math.hypot(dx / 0.7, (y - 33.7) / 1.25)));
			}
			return k;
		}, { nu: 14, res: 1.3 });
		for (const p of [[2.5, 42.6, 7.1], [2.5, 39.6, 8.95]]) stud(m, [s * p[0], p[1], p[2]], [0, 0.3, 1], 0.5, GOLD, 'riv');
		for (const p of [[5.6, 33.4, 6.3], [7.0, 35.4, 6.45], [5.8, 38.2, 6.55]]) stud(m, [s * p[0], p[1], p[2]], [s * p[0] / 9, 0, p[2] / 7], 0.62, GOLD, 'riv2');
		for (const p of [[4.6, 31.4, 5.6], [6.6, 31.4, 4.0]]) m.ell([s * p[0], p[1], p[2]], [0.85, 0.85, 0.85], SILVER, { nu: 9, nv: 6, key: 'bolt' });
		// feelers with ball tips
		m.bone(s > 0 ? 'antL' : 'antR', 'body', [s * 5, 44.5, 0]);
		m.tube([[s * 4.6, 44.4, 1], [s * 8.2, 46.4, 2], [s * 11.6, 43.6, 3]], [0.36, 0.3, 0.3], GOLD, { nu: 6 }); m.ell([s * 11.9, 43.0, 3.1], [1.0, 1.0, 1.0], NAVY, { nu: 10, nv: 7 });
	});
	// the crest: a navy blade from the brow over the back
	const crest = [[8.4, 32.8], [9.4, 34.6], [9.95, 37.4], [9.9, 40.2], [9.2, 43.4], [7.9, 46.6], [6.1, 49.6], [4.1, 52.2], [2.0, 54.0], [0.2, 54.9], [0.0, 53.2], [-1.2, 51.4], [-3.2, 49.5], [-5.4, 47.4], [-7.2, 45.2], [-8.5, 42.8], [-9.1, 40.2], [-7.6, 40.0], [-3, 43], [2, 42], [6, 38]];
	m.on('body').plate(crest, 1.5, 0.25, { o: [0, 0, 0], x: [0, 0, 1], y: [0, 1, 0], z: [1, 0, 0] }, c => { const d = Math.hypot(c.lx + 0.5, (c.ly - 41.5) * 0.85); return mix(NAVY(c), hex(0x070A20), smooth(11, 6, d) * 0.6); }, { back: true, cen: [2, 44.5], bevel: 0.9, res: 0.8 });
	// --- navy belly, held in a frame of rods
	m.box([0, 26.4, 0.4], [9.8, 6.2, 8.8], block('navy', c => c.f === 'front' && c.ty === 2 && Math.abs(c.lx) < 3 ? hex(0x8FB0F0) : c.f === 'front' && Math.abs(Math.abs(c.lx) - 3.2) < 0.4 ? hex(0x060A20) : null));
	m.box([0, 21, 0.3], [8, 5, 7.6], block('navy'), { bot: [0.7, 0.75] });
	if (0) m.loft(stack([[30.5, 4.9, 4.4, 0, 0.2, 2.6], [27.5, 5.2, 4.9, 0, 0.5, 2.8], [23, 4.7, 4.6, 0, 0.5, 2.8], [19.2, 3.4, 3.5, 0, 0.1, 2.4], [16.6, 1.6, 1.8], [16, 0.02, 0.02]], 14), c => {
		const [x, y] = c.p, dk = hex(0x060A20); let k = NAVY(c);
		if (c.n[2] > 0.3) { k = ink(k, Math.abs(x) - 2.9 + (28 - y) * 0.05, 0.12, dk, 0.9); if (Math.abs(x) < 2.8) k = mix(k, hex(0x8FB0F0), 0.55 * (1 - smooth(0.2, 1.1, Math.abs(y - 26.2 + x * x * 0.08)))); }
		for (const yy of [28.9, 24.0, 20.0]) k = ink(k, y - yy + x * x * 0.03, 0.13, dk, 0.9);
		return k;
	}, { nu: 20, res: 1.2 });
	m.box([0, 18.6, -1.5], [10.6, 4.6, 6.6], block('hot'), { bot: [0.8, 0.84] });
	if (0) m.loft(stack([[21.9, 0.02, 0.02, 0, -1.6, 2.6], [21.6, 5.0, 3.0, 0, -1.6, 2.6], [20.6, 5.7, 3.5, 0, -1.6, 2.6], [18.8, 5.8, 3.6, 0, -1.6, 2.6], [16.6, 4.2, 2.9, 0, -1.4], [15.6, 0.02, 0.02, 0, -1.4]], 10), HOT, { nu: 16 });
	both(s => {
		const J = [[s * 6.0, 30.0, 3.2], [s * 7.0, 25.0, 2.4], [s * 4.9, 19.6, 1.6]];
		for (let i = 0; i < 2; i++) m.on('body').tube([J[i], J[i + 1]], [0.6, 0.6], i ? HOT : SILVER, { nu: 7 });
		J.forEach(p => m.ell(p, [1.0, 1.0, 1.0], SILVER, { nu: 9, nv: 6, key: 'bolt' }));
	});
	// --- big navy ball shoulders with their stars, long thin arms
	both((s, S) => {
		m.bone('arm' + S, 'body', [s * 12.2, 37, 0]);
		const O = [s * 12.4, 37.2, 0], T = frame(O, [s * 0.62, 0.22, 1]);
		m.ell(O, [4.9, 4.9, 4.9], c => {
			const q = V.sub(c.p, O), z = V.dot(q, T.z), x = V.dot(q, T.x), y = V.dot(q, T.y); let k = NAVY(c);
			if (z > 0) { const d = star(x, y, 4.1, 2.1, 5, 0.25); k = mix(mix(hex(0xF0502C), hex(0xA01C28), smooth(-2.5, 2.5, -y)), k, smooth(-0.1, 0.14, d)); k = mix(k, hex(0xFFC93C), 1 - smooth(0.24, 0.46, Math.abs(d))); }
			else { const d = star(x, y, 3.6, 1.8, 5, 0.25); k = mix(k, hex(0xFFC93C), 1 - smooth(0.18, 0.34, Math.abs(d))); }
			return k;
		}, { nu: 24, nv: 14, res: 1.2 });
		m.tube([[s * 8.0, 41.2, 0.4], [s * 11.2, 41.8, 0.4]], [0.55, 0.55], SILVER, { nu: 7 });
		limb([s * 13.8, 33.4, 0], [s * 15.5, 25.4, -0.7], 3.6, 3.6, 'pink', c => c.ty === 2 ? seam : null, { bot: [0.8, 0.8] });
		m.bone('fore' + S, 'arm' + S, [s * 15.7, 24.6, -0.9]);
		m.ell([s * 15.8, 24.4, -0.9], [1.65, 1.65, 1.65], SILVER, { nu: 12, nv: 8 }); m.tube([[s * 17.2, 24.4, -0.9], [s * 18.2, 24.4, -0.9]], [0.8, 0.8], NAVY, { nu: 8, capLen: 0.3 });
		limb([s * 15.9, 23.4, -0.6], [s * 14.8, 13.8, 4.0], 3.4, 3.4, 'pink', c => c.ty === 2 || c.ty === c.ny - 3 ? seam : null, { bot: [0.7, 0.7] });
		m.bone('hand' + S, 'fore' + S, [s * 14.6, 13.6, 4.3]);
		m.ell([s * 14.5, 13.0, 4.6], [2.7, 1.15, 2.5], NAVY, { nu: 16, nv: 7 });
		for (const [x, z] of [[-1.7, 1.2], [0.2, 2.0], [1.8, 0.8], [0, -1.8]]) m.tube([[s * 14.5 + x, 12.6, 4.6 + z], [s * 14.5 + x * 1.35, 9.6, 4.7 + z * 1.3], [s * 14.5 + x * 1.1, 5.8, 4.9 + z * 1.1]], [0.42, 0.32, 0.03], SILVER, { nu: 6 });
	});
	// --- long jointed legs on spiked feet
	both((s, S) => {
		m.bone('leg' + S, 'body', [s * 4.2, 18, -0.6]);
		m.ell([s * 4.4, 18.0, -0.6], [1.7, 1.7, 1.7], SILVER, { nu: 10, nv: 7 });
		limb([s * 4.5, 17.8, -0.5], [s * 7.1, 11.4, 2.7], 3.8, 3.8, 'hot', c => c.ty === 2 ? seam : null, { bot: [0.86, 0.86] });
		m.bone('shin' + S, 'leg' + S, [s * 7.3, 11.0, 2.9]);
		m.ell([s * 7.3, 11.0, 2.9], [1.7, 1.7, 1.7], SILVER, { nu: 12, nv: 8 });
		limb([s * 7.3, 10.4, 2.6], [s * 7.2, 4.2, -0.8], 3.2, 3.2, 'pink', null, { bot: [0.66, 0.66] });
		m.ell([s * 7.2, 4.0, -0.7], [1.0, 1.0, 1.0], SILVER, { nu: 8, nv: 6, key: 'bolt2' });
		for (const a of [0, 2.1, -2.1]) {
			const X = Math.sin(a + s * 0.25), Z = Math.cos(a + s * 0.25), e = [s * 7.2 + X * 3.6, 2.5, -0.6 + Z * 3.6];
			m.tube([[s * 7.2, 3.7, -0.6], e], [[0.95, 0.85], [0.75, 0.5]], HOT, { nu: 8, up: [0, 1, 0] }); m.tube([e, [e[0] + X * 0.3, -0.9, e[2] + Z * 0.3]], [0.42, 0.03], SILVER, { nu: 6, seg: 3 });
		}
	});
	return m.bake();
};
