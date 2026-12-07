// ACT 1: the sad little larva (after scratchpad/tusk_refs/1.png)
const L = require('./lib.js');
const { V, Model, smooth, hex, mix, ink, heartPoly, frame, both, stack, goldStar, stud, PINK, HOT, PALE, SILVER, DARK, ramp } = L;

module.exports = function () {
	const m = new Model('tusk_act1', 1024, 9);
	m.bone('body', null, [0, 12, 0]); m.bone('tail', 'body', [0, 6, 0]); m.bone('head', 'body', [0, 17.5, 0]);
	// --- the body: a fat grub tapering to a point
	const belly = c => {
		let k = mix(PINK(c), PALE(c), 0.2); const front = smooth(0.1, 0.8, c.n[2]);
		k = mix(k, PALE(c), front * 0.75);
		const y = c.p[1]; // soft rolls across the belly
		const roll = Math.abs(((y + c.p[0] * c.p[0] * 0.05 + 40) % 2.7) - 1.35);
		k = mix(k, hex(0xC44A80), 0.5 * (1 - smooth(0.06, 0.45, roll)) * (0.35 + 0.65 * front) * smooth(-3, 1, y));
		return mix(k, hex(0xE0457F), smooth(3, -3.5, y) * 0.75);
	};
	m.on('body').loft(stack([[18.6, 3.2, 3.0], [16.4, 4.5, 3.9], [13, 5.1, 4.5, 0, 0.2], [9, 4.7, 4.3, 0, 0.5], [5.5, 3.7, 3.6, 0, 0.4]], 12), belly, { nu: 20 });
	m.on('tail').loft(stack([[5.8, 3.78, 3.66, 0, 0.42], [2.5, 2.7, 2.7, 0.1, 0.1], [-0.8, 1.6, 1.6, 0.5, -0.3], [-3.6, 0.65, 0.65, 1.2, -0.5], [-5.2, 0.02, 0.02, 1.7, -0.4]], 9), belly, { nu: 16 });
	both(s => { for (const [y, r, z, R] of [[14.4, 4.9, -0.6, 1.0], [10.4, 4.9, 0.2, 1.15], [6.2, 3.85, 0.3, 0.85]]) goldStar(m.on('body'), [s * (r - 0.05), y, z], [s, 0.05, 0.12], R, s * 0.25); });
	// --- the head: a tall dome, heavy cheeks
	const face = c => {
		const [x, y] = c.p; let k = mix(PINK(c), PALE(c), 0.2 + smooth(0.35, 0.95, c.n[2]) * 0.6 * smooth(30, 25, y));
		if (c.n[2] > 0.1) {
			k = ink(k, x, 0.11 * smooth(17.4, 18.5, y) * smooth(28.4, 27.5, y) + 1e-3, hex(0x6A2446), 0.85); // the seam from the star to the beak
			for (const s of [1, -1]) { // tired hollows round the eyes, a crease down each cheek
				const ex = (x - s * 2.35) / 1.9, ey = (y - 21.7 + (x * s - 2.3) * 0.25) / 1.45; k = mix(k, hex(0xB24C86), 0.6 * (1 - smooth(0.5, 1.25, Math.hypot(ex, ey))));
				const cx = x * s - (3.3 + (20.5 - y) * 0.18); if (y < 20.4 && y > 17.6) k = ink(k, cx, 0.1, hex(0xA83A70), 0.55);
			}
			k = mix(k, hex(0x8C4468), 0.65 * (1 - smooth(1.5, 2.5, Math.hypot(x, (y - 18.9) * 1.05)))); // the beak's socket
		}
		return k;
	};
	m.on('head').loft(stack([[32.3, 0.02, 0.02], [31.9, 1.9, 1.9], [30.2, 3.9, 3.8], [27, 5.0, 4.8, 0, 0.1, 2.1], [23.4, 5.25, 5.0, 0, 0.25, 2.3], [20, 5.0, 4.8, 0, 0.45, 2.4], [17.6, 3.9, 3.9, 0, 0.5, 2.2], [16.6, 2.2, 2.4, 0, 0.4], [16.4, 0.02, 0.02, 0, 0.4]], 22), face, { nu: 26, res: 1.35 });
	goldStar(m, [0, 27.9, 4.75], [0, 0.16, 1], 2.1, 0, { res: 1.8 }); stud(m, [0, 27.95, 5.45], [0, 0.16, 1], 0.42, SILVER);
	both((s, S) => {
		m.bone('eye' + S, 'head', [s * 2.35, 21.6, 4.1]); m.bone('lid' + S, 'head', [s * 2.35, 23, 4.5]); // looks and blinks (the awakening)
		// eyes: violet, half hidden by lids that slope down outwards
		m.on('eye' + S).ell([s * 2.35, 21.6, 4.55], [1.25, 1.0, 0.9], c => {
			const dx = c.p[0] - s * 2.2, dy = c.p[1] - 21.45, d = Math.hypot(dx, dy); let k = mix(hex(0x5D3FB8), hex(0x9C86EE), smooth(0.1, -0.8, dy));
			k = mix(k, hex(0x1A0E40), 1 - smooth(0.3, 0.48, d)); if (Math.hypot(dx + 0.32, dy - 0.3) < 0.24) k = [255, 255, 255];
			return mix(k, hex(0x2A1450), smooth(0.85, 1.2, Math.hypot(dx, dy * 1.2)));
		}, { nu: 14, res: 3 });
		const lid = c => mix(PALE(c), hex(0xF08AB0), 0.35);
		m.on('lid' + S).tube([[s * 0.9, 23.35, 5.05], [s * 2.3, 23.05, 5.25], [s * 3.7, 22.0, 4.5], [s * 4.5, 20.9, 3.5]], [[0.55, 0.6], [0.95, 0.95], [0.85, 0.85], [0.3, 0.3]], lid, { res: 1.3 });
		m.on('head').tube([[s * 1.3, 20.55, 5.0], [s * 2.5, 20.25, 5.05], [s * 3.6, 20.4, 4.4]], [0.2, 0.42, 0.2], lid);
	});
	// the beak: a silver cone in a dark ring
	m.ring([0, 18.9, 5.15], [1, 0, 0], V.norm([0, 1, 0.12]), 1.4, 1.5, 0.36, DARK, { nu: 7 });
	m.tube([[0, 18.95, 4.8], [0, 18.6, 6.2], [0, 17.7, 7.6], [0, 16.3, 8.4]], [1.35, 1.15, 0.7, 0.04], c => ink(SILVER(c), c.n[2] > 0 || c.n[1] < 0 ? c.p[0] : 9, 0.1, hex(0x30343E), 0.8), { nu: 10, capLen: 0.2, res: 1.4 });
	// --- big drooping ears: dark inside, a pale rim
	both((s, S) => {
		m.bone('ear' + S, 'head', [s * 4.6, 25.6, -0.2]);
		const ear = c => {
			const edge = Math.abs(c.ca); let k = PINK(c);
			if (c.n[2] > 0) { const in_ = smooth(0.82, 0.66, edge) * smooth(0.2, 0.3, c.v) * smooth(0.93, 0.86, c.v); k = mix(mix(k, PALE(c), 0.5), mix(hex(0x5E1C3A), hex(0xB05478), smooth(0.6, 0, edge) * 0.85), in_); }
			return mix(k, hex(0xD8407E), smooth(0.85, 1, c.v) * 0.5);
		};
		m.tube([[s * 4.0, 25.6, 0], [s * 7.4, 27.0, -0.3], [s * 11.4, 26.2, -0.2], [s * 14.8, 22.2, 0.4], [s * 18.2, 15.6, 1.2]], [[1.1, 0.8], [1.5, 0.6], [2.5, 0.55], [2.3, 0.5], [0.06, 0.06]], ear, { nu: 16, seg: 5, res: 1.15 });
	});
	// --- wavy antennae on top, two whiskers at each cheek
	const wavy = (a, b, n, amp, r0) => {
		const P = [], R = [], d = V.sub(b, a), side = V.norm([-d[1], d[0], 0]);
		for (let i = 0; i <= n; i++) { const t = i / n; P.push(V.add(V.add(a, V.mul(d, t)), V.mul(side, i === 0 || i === n ? 0 : (i % 2 ? amp : -amp)))); R.push([r0 * (0.75 + 0.5 * Math.sin(t * Math.PI)) * (1 - t * t * 0.95), r0 * 0.6 * (1 - t * 0.9)]); }
		return [P, R];
	};
	const feel = tip => c => mix(HOT(c), tip ? hex(0x3A0E22) : hex(0xC22C60), smooth(0.72, 0.95, c.v));
	both((s, S) => {
		m.bone('ant' + S, 'head', [s * 2.6, 30.4, 0.3]);
		let [P, R] = wavy([s * 2.5, 30.2, 0.3], [s * 6.0, 38.2, 0.2], 6, 0.72 * s, 0.78); m.tube(P, R, feel(true), { seg: 3 });
		m.bone('whisk' + S, 'head', [s * 5, 21, 1]);
		[P, R] = wavy([s * 4.8, 22.9, 1.2], [s * 11.0, 20.6, 2.2], 5, 0.6, 0.8); m.tube(P, R, feel(), { seg: 3 });
		[P, R] = wavy([s * 4.6, 19.4, 1.6], [s * 10.0, 17.0, 2.8], 5, 0.55, 0.75); m.tube(P, R, feel(), { seg: 3 });
	});
	// --- little arms in ragged sleeves
	both((s, S) => {
		m.bone('arm' + S, 'body', [s * 4.2, 15.6, 0.8]);
		const skin = c => mix(PALE(c), PINK(c), 0.25);
		m.tube([[s * 4.0, 15.7, 0.8], [s * 6.2, 13.4, 1.6], [s * 6.5, 11.6, 2.6], [s * 6.5, 11.0, 2.9]], [1.5, 1.45, 1.25, 0.7], skin);
		m.bone('fore' + S, 'arm' + S, [s * 6.5, 11.8, 2.5]);
		m.on('fore' + S).tube([[s * 6.5, 12.1, 2.3], [s * 6.5, 11.4, 2.7], [s * 6.2, 10.1, 3.6], [s * 5.4, 8.6, 5.0]], [0.9, 1.22, 1.08, 0.8], skin);
		m.on('arm' + S);
		const rag = [[-1.5, 1.2], [1.4, 1.3], [1.7, -0.6], [1.0, -2.1], [0.6, -1.0], [0.1, -3.4], [-0.5, -1.3], [-1.1, -2.6], [-1.7, -0.5]];
		m.plate(rag, 0.35, 0.3, frame([s * 4.5, 14.6, 2.6], [s * 0.35, 0.15, 1], s * 0.2), c => ink(PALE(c), (c.lx * 1.3 + 20) % 1 - 0.5, 0.06, hex(0xD07098), 0.5), { back: true });
		m.plate(rag.map(p => [p[0] * 0.75, p[1] * 0.7]), 0.3, 0.2, frame([s * 7.3, 11.8, 2.4], [s, 0.1, 0.3]), PALE, { back: true });
		m.on('fore' + S).ell([s * 5.1, 8.1, 5.5], [0.95, 0.8, 0.95], skin, { nu: 8, nv: 5 });
		for (let i = 0; i < 4; i++) { const a = -0.55 + i * 0.4, o = [s * (5.1 + Math.sin(a) * 0.6), 7.9, 5.9]; m.tube([o, V.add(o, [s * Math.sin(a) * 0.9, -0.5, 0.95]), V.add(o, [s * Math.sin(a) * 1.4, -1.5, 1.25])], [0.34, 0.3, 0.05], PALE, { nu: 5, seg: 2 }); }
	});
	// --- hearts on little stalks round the tail
	const H = [[-2.6, 4.2, 0.8, -7.2, -1.8, 1.6], [-1.2, 2.2, 2.4, -3.6, -5.4, 4.4], [2.2, 3.2, 1.6, 5.6, -3.8, 3.2], [2.8, 4.9, 0.2, 7.4, 1.2, 0.4], [0.2, 3.0, -2.4, 0.4, -4.6, -5.6]];
	H.forEach((h, i) => {
		m.bone('heart' + i, 'tail', [h[0], h[1], h[2]]);
		const e = [h[3], h[4], h[5]]; m.tube([[h[0], h[1], h[2]], [h[0] + (e[0] - h[0]) * 0.7, h[1] + 0.2, h[2] + (e[2] - h[2]) * 0.7], [e[0], e[1] + 1.5, e[2]]], [0.5, 0.38, 0.36], PINK, { nu: 6, seg: 4 });
		m.plate(heartPoly(1.7), 1.1, 0.75, frame(e, [e[0] * 0.12, 0, i === 4 ? -1 : 1]), ramp(0x9C0E36, 0xF0406C, 0xFFA8BC, 0.95), { back: true, bevel: 0.75, cen: [0, 0.1], key: 'heart', res: 1.8 });
	});
	return m.bake();
};
