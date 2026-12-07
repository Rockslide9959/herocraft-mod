// ACT 1: the sad little larva, after the anime (round, wide head; gold nose); one pink all over (the purple in the pictures is shadow), red hearts
const L = require('./lib.js');
const { V, Model, smooth, hex, mix, ink, star, heartPoly, frame, both, stack, goldStar, stud, GOLD, ramp } = L;
const PINK = ramp(0xEE7EB2, 0xFF92C2, 0xFFA8CE, 0.2), DEEP = hex(0xB0447C), FOLD = hex(0xC85A92), MAROON = hex(0x4A1222), LINE = hex(0x6A1C44);

module.exports = function () {
	const m = new Model('tusk_act1', 1024, 9);
	m.bone('body', null, [0, 12, 0]); m.bone('tail', 'body', [0, 6, 0]); m.bone('head', 'body', [0, 17.5, 0]);
	// --- the body: a smooth fat grub
	const belly = PINK;
	m.on('body').loft(stack([[18.6, 3.4, 3.2], [16.4, 4.7, 4.1], [13, 5.4, 4.8, 0, 0.2], [9, 5.1, 4.6, 0, 0.5], [5.5, 3.8, 3.7, 0, 0.4]], 12), belly, { nu: 22 });
	m.on('tail').loft(stack([[5.8, 3.88, 3.76, 0, 0.42], [2.5, 2.7, 2.7, 0.1, 0.1], [-0.8, 1.6, 1.6, 0.5, -0.3], [-3.6, 0.65, 0.65, 1.2, -0.5], [-5.2, 0.02, 0.02, 1.7, -0.4]], 9), belly, { nu: 16 });
	// --- the head: wide, round, smooth
	const EX = 3.0, EY = 21.05, CH = [6.15, 20.2, 2.5];
	const browY = sx => EY + 0.62 - 0.3 * (sx - EX) - 0.05 * (sx - EX) * (sx - EX);
	/** The brow: the forehead hangs over the eyes a little, and falls away outwards. */
	const over = p => { const sx = Math.abs(p[0]); if (p[2] < 1) return p; const q = p[1] - browY(sx); return [p[0], p[1], p[2] + 0.95 * smooth(-0.18, 0.12, q) * (1 - smooth(0.2, 3.2, q)) * smooth(1.0, 2.0, sx) * (1 - smooth(3.6, 5.2, sx))]; };
	const face = c => {
		const [x, y, z] = c.p; let k = PINK(c);
		if (z > 0) {
			const sx = Math.abs(x), dy = y - 27.3;
			const b = star(x, dy * 1.02, 3.75, 2.6, 13, 0.1); if (b < 0.12) k = mix(MAROON, k, smooth(-0.06, 0.12, b)); // the spiky burst behind the star
			// sad brows: a line that falls away outwards, with a little hook at the nose end, and a thin shade under it
			const brow = browY(sx);
			if (sx > 1.25 && sx < 4.95) { const q = y - brow; k = mix(k, FOLD, 0.9 * smooth(0.02, -0.06, q) * smooth(-0.6, -0.15, q) * smooth(1.2, 1.7, sx) * smooth(4.9, 4.2, sx)); k = ink(k, q - 0.03, 0.07, LINE, 0.95 * smooth(4.95, 4.4, sx)); }
			const hook = Math.hypot(sx - 1.75, y - 22.65); if (sx < 1.75) k = ink(k, hook - 0.5, 0.1, DEEP, 0.95 * smooth(1.75, 1.4, sx));
			k = mix(k, hex(0xF080B0), 0.5 * (1 - smooth(0.9, 1.5, Math.hypot(sx - EX, (y - EY) * 1.1)))); // round the eyes
			k = ink(k, Math.hypot(sx - 3.7, (y - 20.15) * 1.6) - 0.35, 0.05, hex(0xCC5C90), y < 20.15 ? 0.7 : 0);
		}
		for (const s of [1, -1]) { // the holes the feelers come out of
			const d = V.sub(c.p, [s * CH[0], CH[1], CH[2]]); if (V.len(d) < 2.6) { const f = frame([0, 0, 0], [s, -0.1, 0.5]), b = star(V.dot(d, f.x), V.dot(d, f.y), 1.75, 0.95, 11, 0.2); if (b < 0.1) k = mix(MAROON, k, smooth(-0.05, 0.1, b)); }
		}
		return k;
	};
	m.on('head').loft(stack([[32, 0.02, 0.02], [31.7, 2.3, 2.0], [30.2, 4.9, 4.2, 0, -0.1], [27.4, 6.6, 5.6, 0, -0.2, 2.05], [24, 7.15, 6.1, 0, -0.2, 2.1], [20.8, 6.8, 5.9, 0, -0.05, 2.15], [18.4, 5.4, 4.8, 0, 0.3, 2.1], [16.8, 3.2, 3.0, 0, 0.4], [16.2, 0.02, 0.02, 0, 0.4]], 56), face, { nu: 48, res: 1.75, warp: over });
	const SN = V.norm([0, 0.3, 1]), SO = [0, 27.35, 5.42];
	goldStar(m, SO, SN, 2.35, 0, { res: 2 }); stud(m, V.add(SO, V.mul(SN, 0.75)), SN, 0.4, ramp(0x8A7440, 0xF0E0A0, 0xFFFBE0, 0.5));
	both((s, S) => {
		const C = [s * EX, EY, 4.6], R = 1.3, N = V.norm([s * 0.33, -0.06, 1]), F = frame(C, N);
		m.bone('eye' + S, 'head', C); m.bone('lid' + S, 'head', C); // looks and blinks (the awakening)
		// small cream eyes, quartered in black
		m.on('eye' + S).ell(C, [R, R, R], c => {
			const d = V.sub(c.p, C), x = V.dot(d, F.x), y = V.dot(d, F.y), r = Math.hypot(x, y);
			const a = x * 0.94 + y * 0.34, b = y * 0.94 - x * 0.34, th = Math.abs((((Math.atan2(b, a) - Math.PI / 4) % Math.PI) + 1.5 * Math.PI) % Math.PI - Math.PI / 2), e = Math.abs(th - 0.95) * r, q = th < 0.95 ? 1 : -1; // the cream quarters a little wider, so the eyes read from afar
			let k = mix(hex(0x1E0C1C), hex(0xFFF6CC), q > 0 ? 0.5 + 0.5 * smooth(0, 0.05, e) : 0.5 - 0.5 * smooth(0, 0.05, e));
			return mix(k, hex(0x1E0C1C), smooth(1.12, 1.2, r));
		}, { nu: 24, nv: 14, res: 4, line: false, flat: true });
		// the lid: a thin shell round the upper half, its edge sloping down outwards; it turns down to blink
		const pole = V.norm([s * -0.3, 0.95, -0.52]), f = frame(C, pole, 0, [0, 0, 1]), P = [];
		for (let j = 0; j <= 8; j++) { const row = [], t = j / 8 * Math.PI / 2, rr = R + 0.07; for (let i = 0; i <= 20; i++) { const u = i / 20 * 2 * Math.PI; row.push(V.add(C, V.add(V.mul(f.z, Math.cos(t) * rr), V.add(V.mul(f.x, Math.sin(t) * Math.cos(u) * rr), V.mul(f.y, Math.sin(t) * Math.sin(u) * rr))))); } P.push(row); }
		m.on('lid' + S).grid(P, c => mix(mix(PINK(c), hex(0xF088B8), 0.45), LINE, smooth(0.9, 0.95, c.v) * 0.95), { centre: C, res: 3, line: false }, null);
	});
	// the nose: a long gold cone in a ringed base, and the wire from the star's middle to its tip
	m.on('head'); const NB = [0, 19.75, 5.75], NT = [0, 15.7, 9.3], ND = V.norm(V.sub(NT, NB)), NF = frame(NB, ND);
	const gold = c => { let k = GOLD(c); return mix(k, hex(0x4E7A32), smooth(0.35, 0.75, c.n[0]) * smooth(0.2, -0.3, c.n[1]) * 0.75); };
	m.ring(V.add(NB, V.mul(ND, -0.1)), NF.x, NF.y, 1.55, 1.55, 0.46, gold, { nu: 8, n: 20 }); m.ring(V.add(NB, V.mul(ND, 0.45)), NF.x, NF.y, 1.2, 1.2, 0.3, gold, { nu: 6, n: 18, line: false });
	m.tube([V.sub(NB, V.mul(ND, 0.8)), V.add(NB, V.mul(ND, 0.6)), V.lerp(NB, NT, 0.62), NT], [1.5, 1.28, 0.66, 0.06], gold, { nu: 14, capLen: 0.2, res: 1.5 });
	m.tube([V.add(SO, V.mul(SN, 1.0)), V.add(NT, [0, 0.35, 0.22])], [0.1, 0.1], () => hex(0xF4E6B4), { nu: 6, seg: 1, flat: true });
	// --- long flat ears out to the sides, a deeper pink fold in each
	both((s, S) => {
		m.bone('ear' + S, 'head', [s * 6.0, 26.2, -0.2]);
		const ear = c => {
			const e = c.ca * s; let k = PINK(c);
			if (c.n[2] > 0) { const w = 0.34 * Math.sin(Math.PI * Math.min(1, Math.max(0, (c.v - 0.14) / 0.72))); k = mix(k, DEEP, smooth(w, w - 0.08, Math.abs(e + 0.12)) * smooth(0.15, 0.2, c.v)); }
			return k;
		};
		m.tube([[s * 5.0, 26.0, 0], [s * 8.6, 27.2, -0.2], [s * 12.4, 26.0, -0.1], [s * 16.4, 22.6, 0.4], [s * 20.2, 17.6, 1.0]], [[1.3, 0.8], [2.1, 0.6], [2.75, 0.5], [2.0, 0.45], [0.06, 0.06]], ear, { nu: 18, seg: 6, res: 1.5 });
	});
	// --- two wavy horns on top, a feeler out of each cheek: flame shapes
	const wavy = (a, b, n, amp, r0) => {
		const P = [], R = [], d = V.sub(b, a), side = V.norm([-d[1], d[0], 0]);
		for (let i = 0; i <= n; i++) { const t = i / n; P.push(V.add(V.add(a, V.mul(d, t)), V.mul(side, i === 0 || i === n ? 0 : (i % 2 ? amp : -amp)))); R.push([r0 * (0.7 + 0.75 * Math.sin(Math.min(1, t * 1.25) * Math.PI * 0.8)) * (1 - t * t * t * 0.96), r0 * 0.6 * (1 - t * 0.9)]); }
		return [P, R];
	};
		both((s, S) => {
		m.bone('ant' + S, 'head', [s * 3.5, 29.6, 0.3]);
		let [P, R] = wavy([s * 3.4, 29.6, 0.3], [s * 5.9, 38.4, 0.2], 4, 0.75 * s, 1.0); m.tube(P, R, PINK, { seg: 5, nu: 10, res: 1.3 });
		m.bone('whisk' + S, 'head', [s * CH[0], CH[1], CH[2]]);
		[P, R] = wavy([s * (CH[0] - 0.2), CH[1], CH[2]], [s * 12.2, 18.6, 4.2], 4, 0.45, 0.85); m.tube(P, R, PINK, { seg: 5, nu: 10, res: 1.3 });
	});
	// --- little arms, a star in a dark patch on each
	both((s, S) => {
		m.bone('arm' + S, 'body', [s * 4.2, 15.6, 0.8]);
		const skin = PINK;
		m.tube([[s * 4.0, 15.7, 0.8], [s * 6.2, 13.4, 1.6], [s * 6.5, 11.6, 2.6], [s * 6.5, 11.0, 2.9]], [1.6, 1.5, 1.25, 0.7], skin);
		const A = V.norm([s, 0.45, 0.25]), AO = V.add([s * 6.1, 13.5, 1.6], V.mul(A, 1.36)); stud(m, AO, A, 1.05, () => MAROON); goldStar(m, V.add(AO, V.mul(A, 0.55)), A, 0.8, 0.2);
		m.bone('fore' + S, 'arm' + S, [s * 6.5, 11.8, 2.5]);
		m.on('fore' + S).tube([[s * 6.5, 12.1, 2.3], [s * 6.5, 11.4, 2.7], [s * 6.2, 10.1, 3.6], [s * 5.4, 8.6, 5.0]], [0.9, 1.22, 1.08, 0.8], skin);
		m.ell([s * 5.1, 8.1, 5.5], [0.95, 0.8, 0.95], skin, { nu: 8, nv: 5 });
		for (let i = 0; i < 4; i++) { const a = -0.55 + i * 0.4, o = [s * (5.1 + Math.sin(a) * 0.6), 7.9, 5.9]; m.tube([o, V.add(o, [s * Math.sin(a) * 0.9, -0.5, 0.95]), V.add(o, [s * Math.sin(a) * 1.4, -1.5, 1.25])], [0.34, 0.3, 0.05], PINK, { nu: 5, seg: 2 }); }
	});
	// --- hearts on little stalks round the tail: red
	const H = [[-2.6, 4.2, 0.8, -7.2, -1.8, 1.6], [-1.2, 2.2, 2.4, -3.6, -5.4, 4.4], [2.2, 3.2, 1.6, 5.6, -3.8, 3.2], [2.8, 4.9, 0.2, 7.4, 1.2, 0.4], [0.2, 3.0, -2.4, 0.4, -4.6, -5.6]];
	const heart = ramp(0xC41830, 0xF03444, 0xFF8C8C, 0.7);
	H.forEach((h, i) => {
		m.bone('heart' + i, 'tail', [h[0], h[1], h[2]]);
		const e = [h[3], h[4], h[5]]; // from inside the tail, out, and down into the heart in one round bend
		const A = [h[0] * 0.35, h[1] + 0.5, h[2] * 0.35], B = [e[0] * 0.8, h[1] + 0.5, e[2] * 0.8], C = [e[0], e[1] + 1.2, e[2]], path = [];
		for (let k = 0; k <= 6; k++) { const x = k / 6, y = 1 - x; path.push(A.map((q, j) => q * y * y + 2 * B[j] * x * y + C[j] * x * x)); }
		m.tube(path, [0.55, 0.5, 0.46, 0.42, 0.4, 0.38, 0.36], PINK, { nu: 6, seg: 8 });
		m.plate(heartPoly(1.7), 1.1, 0.75, frame(e, [e[0] * 0.12, 0, i === 4 ? -1 : 1]), heart, { back: true, bevel: 0.75, cen: [0, 0.1], key: 'heart', res: 1.8 });
	});
	// --- the proportions: a big head on a short, plump body (the same height over all)
	const squash = p => [p[0] * 1.2, 17 - (17 - p[1]) * 0.8, p[2] * 1.16], big = p => [p[0] * 1.13, 17 + (p[1] - 17) * 1.13, p[2] * 1.13], seen = new Set();
	const move = {}; for (const b of m.bones) {
		const up = b.parent < 0 ? null : m.bones[b.parent].name, limb = /^(arm|heart)/.test(b.name);
		let to = b.name === 'head' || up === 'head' ? big : b.name === 'body' || b.name === 'tail' ? squash : null;
		if (limb) { const d = V.sub(squash(b.pivot), b.pivot); const k = b.name.startsWith('arm') ? 0.84 : 1; to = p => V.add(V.add(b.pivot, V.mul(V.sub(p, b.pivot), k)), d); } else if (!to) to = move[up];
		const go = move[b.name] = to, low = p => V.add(go(p), [0, -3.2, 0]);
		b.at = low(b.pivot); for (const q of b.quads) for (const v of q.vs) if (!seen.has(v)) { seen.add(v); v.p = low(v.p); }
	}
	for (const b of m.bones) b.pivot = b.at;
	m.soft = 0.6; // as StandMesh lights it
	return m.bake();
};
