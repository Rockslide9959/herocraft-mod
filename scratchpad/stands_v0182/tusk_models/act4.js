// ACT 4: the giant, built from blocks with a pixel texture (user: "act 4s arms should be smaller, also his head is in the center and those
// chest plates are supposed to be next to the head", "isnt as blocky as it should be"; after the user's four pictures)
const L = require('./lib.js');
const { V, Model, hex, mix, star, frame, both } = L;

// [dark edge, shadow, base, light]
const P = { pink: [0x8E1E5C, 0xD0468C, 0xF070AC, 0xFFA6CE], hot: [0x6E1044, 0xA82A6E, 0xD84A90, 0xF078B0], deep: [0x4A0A30, 0x7C1A52, 0xA82C70, 0xC84C8C], lit: [0x8E1E5C, 0xDC5C9C, 0xF88ABC, 0xFFB8D8], pale: [0xA83C74, 0xE886B4, 0xFFB0D0, 0xFFD6E6],
	gold: [0x8A5608, 0xD89A18, 0xF8C830, 0xFFEC90], blue: [0x0C2244, 0x1E4C84, 0x3070B0, 0x62A0D8], dark: [0x14060F, 0x1C0A16, 0x280E20, 0x38162C], silver: [0x4C5264, 0x8C94A6, 0xBCC4D2, 0xF0F4FA] };
const SIDE = { top: 1, front: 0.62, left: 0.45, right: 0.45, back: 0.4, bottom: 0.05 };
/** Block paint: lit by face, lighter at the top edge, darker at the foot, an inked outline; extra(c, set) paints over it. */
const paint = (name, extra, o = {}) => c => {
	const p = P[name].map(hex), y = c.ly / c.hh, grain = (Math.abs(Math.sin(Math.round(c.lx * 2.5) * 12.9 + Math.round(c.ly * 2.5) * 78.2) * 43758.5) % 1 - 0.5) * 0.14;
	const l = SIDE[c.f] + y * 0.2 + grain;
	let k = l > 0.8 ? p[3] : l > 0.5 ? mix(p[2], p[3], (l - 0.5) * 1.6) : mix(p[1], p[2], l * 2);
	const ex = c.hw - Math.abs(c.lx), ey = o.open && Math.sign(c.ly) === o.open && c.f !== 'top' && c.f !== 'bottom' ? 9 : c.hh - Math.abs(c.ly), e = Math.min(ex, ey);
	if (o.edge !== false) { if (e < 0.4) k = mix(k, p[0], 0.85); else if (c.hh - c.ly < 0.8 && c.f !== 'bottom' && c.hh > 1.2 && o.open !== 1) k = mix(k, p[3], 0.7); }
	const q = extra && extra(c, e);
	return q ? q : k;
};
const at = (T, x, y, z) => V.add(T.o, V.add(V.mul(T.x, x), V.add(V.mul(T.y, y), V.mul(T.z, z))));
const G = hex(0xF8C830), GL = hex(0xFFEC90), GD = hex(0x8A5608), BK = hex(0x14060F), SEAM = hex(0x7A164C);
/** A gold pixel star with a dark edge. */
const gstar = (x, y, R) => { const d = star(x, y, R, R * 0.48); return d < -R * 0.3 ? GL : d < 0 ? G : d < 0.42 ? GD : null; };

module.exports = function () {
	const m = new Model('tusk_act4', 1024, 2.5);
	m.pixel = true;
	m.bone('body', null, [0, 38, 0]);
	// --- the trunk: a broad block, no neck
	m.box([0, 54, -0.6], [24, 14, 13], paint('pink', c => {
		const x = c.lx, y = c.ly, ax = Math.abs(x);
		if (c.f === 'front') { // the black slots that run in behind the head
			if (Math.abs(y - 5.9 + (ax - 4.5) * 0.2) < 0.6 && ax > 4 && ax < 11) return BK;
			if (Math.abs(y + 5.4 - (ax - 4.5) * 0.3) < 0.6 && ax > 4 && ax < 9) return BK;
		}
		if (c.f === 'back' && (ax < 0.4 || Math.abs(y - 1 + ax * 0.3) < 0.35)) return SEAM;
		return null;
	}), { bot: [0.9, 0.94] });
	m.box([0, 61.8, -1.4], [15, 2.4, 10], paint('hot'), { top: [0.84, 0.84] });
	m.box([0, 41.6, -0.4], [18.4, 11.6, 11], paint('hot', c => c.f !== 'top' && Math.abs(c.ly - 1) < 0.3 ? SEAM : null), { bot: [0.94, 0.94] });
	// --- the chest plates, one each side of the head: dotted, cut away at the bottom outside corner
	both(s => {
		const T = frame([s * 7.9, 54.2, 6.5], [s * 0.2, -0.03, 1]), dots = [[-1.4, 2.9], [1.3, 3.1], [0, 1.1], [-1.7, -0.6], [1.6, -0.4], [-0.3, -2.6]];
		const dot = c => c.f === 'front' && dots.some(([a, b]) => Math.max(Math.abs(c.lx * s - a), Math.abs(c.ly - b)) < 0.42) ? hex(0x4A0A30) : null;
		m.box(at(T, 0, 1.9, 0), [6.6, 5.6, 2.4], paint('lit', c => dot(Object.assign({}, c, { ly: c.ly + 1.9 })), { open: -1 }), { T });
		m.box(at(T, 0, -2.9, 0), [6.6, 4.0, 2.4], paint('lit', c => dot(Object.assign({}, c, { ly: c.ly - 2.9 })), { open: 1 }), { T, bot: [0.5, 0.8] });
	});
	// --- the head: a helmet slung low in the middle of the chest
	m.bone('face', 'body', [0, 57, 6]);
	const F = frame([0, 56.2, 9.0], [0, -0.1, 1]);
	const face = c => {
		const x = c.lx, y = c.ly, ax = Math.abs(x);
		if (c.f === 'front') {
			const e = star(ax - 2.25, y + 0.5, 1.45, 0.62); // two black stars for eyes
			if (e < 0.1) return BK; if (e < 0.45) return hex(0xC24C88);
			// a horseshoe on the brow, open at the top
			const h = y > 3.1 ? Math.abs(ax - 1.45) : Math.abs(Math.hypot(x, y - 3.1) - 1.45);
			if (y < 5.1 && h < 0.5) return y > 4.5 ? GL : G; if (y < 5.5 && h < 0.92) return GD;
			// the mouth guard: a darker jaw whose top edge runs down in drips
			const drip = -2.9 - [0.4, 0.4, 1.5, 1.5, 0.1, 1.0][Math.min(5, Math.floor(ax / 0.8))];
			if (Math.abs(y - drip) < 0.3) return SEAM;
			if (y < drip && y > -5.4) return mix(hex(0xF070AC), hex(0xD0468C), (drip - y) / 3);
			if (ax > 3.9 && ax < 4.25) return SEAM;
		}
		if (c.f === 'left' || c.f === 'right') { const f = c.f === 'left' ? -x : x; if (Math.abs(f - 0.8) < 0.25) return SEAM; if (Math.hypot(f + 1.6, y - 3) < 0.6 || Math.hypot(f + 1.6, y + 3) < 0.6) return hex(0x4A0A30); if (y < -3.5) return hex(0xC03C80); }
		if (c.f === 'top') { if (ax < 0.3) return SEAM; if (Math.hypot(ax - 2.5, y) < 0.6) return hex(0x4A0A30); }
		return null;
	};
	m.box(F.o, [9.6, 11.6, 7.6], paint('lit', face), { T: F, bot: [0.9, 0.94] });
	m.box(at(F, 0, 6.5, -0.4), [7.6, 1.6, 6.0], paint('lit', c => c.f === 'top' && Math.abs(c.lx) < 0.3 ? SEAM : null), { T: F });
	m.box(at(F, 0, -6.5, 0.3), [6.4, 1.6, 5.4], paint('hot'), { T: F });
	// --- pauldrons: stepped domes over the shoulders, a gold zigzag round each, studs on the rim
	both((s, S) => {
		m.bone('pad' + S, 'body', [s * 12, 60, 0]);
		const T = frame([s * 15.6, 59.6, -0.6], [0, 0, 1], -s * 0.3);
		m.box(at(T, 0, -1.4, 0), [12.6, 2.6, 14.6], paint('hot', c => c.f !== 'top' && c.f !== 'bottom' && Math.abs(c.ly) < 0.6 && Math.abs(((c.lx + 60) % 2.8) - 1.4) < 0.6 ? G : null), { T });
		const zig = c => { if (c.f === 'top' || c.f === 'bottom') return null; const z = Math.abs(((c.lx + 60) % 4) - 2) - 0.9 + 0.2; return c.ly > z * 1.1 - 0.4 ? (c.ly > z * 1.1 + 0.5 ? G : GL) : c.ly > z * 1.1 - 0.85 ? GD : null; };
		m.box(at(T, 0, 1.5, 0), [11.6, 4.0, 13.2], paint('pink', zig), { T, top: [0.88, 0.88] });
		m.box(at(T, 0, 4.5, 0), [8.6, 2.2, 9.8], paint('pink', c => c.f === 'top' ? gstar(c.lx, c.ly, 3.8) : null), { T });
	});
	// --- arms, slim beside the trunk; blue gloves
	both((s, S) => {
		m.bone('arm' + S, 'body', [s * 15, 57, -0.4]);
		const out = frame([s * 15.6, 51.6, -0.4], [0, 0, 1], s * 0.1), st = c => c.f === (s > 0 ? 'left' : 'right') ? gstar(c.lx, c.ly + 2.4, 1.5) : null;
		m.box(out.o, [5.6, 12, 5.8], paint('pink', c => Math.abs(c.ly + 0.4) < 0.25 && c.f !== 'top' ? SEAM : st(c)), { T: out });
		m.bone('fore' + S, 'arm' + S, [s * 16.2, 45.8, -0.4]);
		m.box([s * 16.2, 45.4, -0.5], [5.0, 2.4, 5.2], paint('deep'));
		const f = frame([s * 16.6, 40.6, 0.1], [0, 0.12, 1], s * 0.06);
		m.box(f.o, [5.4, 8.4, 5.6], paint('pink', c => c.f === (s > 0 ? 'left' : 'right') || c.f === 'front' ? gstar(c.lx, c.ly - 0.6, 1.5) : null), { T: f, bot: [0.9, 0.9] });
		m.box(at(f, 0, -4.6, 0), [5.8, 1.6, 6.0], paint('hot'), { T: f });
		m.bone('hand' + S, 'fore' + S, [s * 16.9, 35.4, 0.7]);
		m.box([s * 16.9, 33.4, 0.9], [3.6, 4.0, 5.0], paint('blue', c => c.f === (s > 0 ? 'left' : 'right') ? gstar(c.lx, c.ly, 1.4) : null));
		for (let i = 0; i < 4; i++) { m.box([s * 16.9, 30.3, -1.0 + i * 1.27], [2.2, 2.6, 1.2], paint('blue')); m.box([s * 16.2, 28.5, -1.0 + i * 1.27], [2.0, 1.4, 1.15], paint('blue')); }
		m.box([s * 15.7, 32.0, 3.8], [1.6, 3.2, 1.5], paint('blue'));
	});
	// --- starred legs, blue pointed boots
	both((s, S) => {
		m.bone('leg' + S, 'body', [s * 5, 36, 0]);
		const side = s > 0 ? 'left' : 'right', stars = (a, b) => c => c.f === 'front' ? gstar(c.lx, c.ly - a, 2.2) : c.f === side ? gstar(c.lx, c.ly - b, 2.2) : null;
		const t = frame([s * 5.8, 28, 0.3], [0, 0, 1], s * 0.07);
		m.box(t.o, [8.0, 18, 8.4], paint('hot', stars(-5.4, -2)), { T: t, bot: [0.9, 0.9] });
		m.bone('shin' + S, 'leg' + S, [s * 6.5, 19.2, 0.4]);
		m.box([s * 6.8, 12.6, 0.2], [6.8, 13.4, 7.2], paint('hot', stars(2.6, 0.4)), { bot: [0.92, 0.92] });
		m.box([s * 6.9, 5.2, 0.2], [8.4, 2.8, 8.8], paint('pink'));
		m.bone('boot' + S, 'shin' + S, [s * 7, 4.2, 0]);
		const toe = frame([s * 7.2, 0, 0], [s * 0.16, 0, 1]);
		m.box(at(toe, 0, 2.2, 0.6), [6.0, 4.4, 9.0], paint('blue'), { T: toe });
		m.box(at(toe, 0, 1.4, 6.6), [4.8, 2.8, 3.4], paint('blue'), { T: toe });
		m.box(at(toe, 0, 0.9, 9.4), [2.8, 1.8, 2.6], paint('blue'), { T: toe });
	});
	// --- the curtain: strings of hanging plates from under the head, each a stepped oval, a little bell at the end
	const COL = 20, ROW = 6;
	for (let i = 0; i < COL; i++) {
		const a = (i + 0.5) / COL * 2 * Math.PI, dx = Math.sin(a), dz = Math.cos(a), sq = 1 / Math.pow(dx ** 4 + dz ** 4, 0.25);
		const pos = k => { const f = k / ROW, fl = 1 + f * 0.3 + f * f * 0.12; return [dx * sq * 10.9 * fl, 47.6 - k * 4.95, dz * sq * 7.0 * (fl + f * 0.1)]; };
		const dir = dz > 0.4 ? 'f' : dz < -0.4 ? 'b' : dx > 0 ? 'l' : 'r';
		let parent = 'body';
		for (let k = 0; k < ROW; k++) {
			if (k % 2 === 0) { const nm = 'sk' + i + '_' + k / 2; m.bone(nm, parent, pos(k)); parent = nm; }
			const p = pos(k + 0.5), q = V.norm(V.sub(pos(k), pos(k + 1))), z = V.norm([dx / 10.9, 0, dz / 7.0]), x = V.norm(V.cross(q, z)), T = { x, y: q, z: V.cross(x, q) };
			const rib = c => c.f === 'front' && c.hw > 1 && c.ly > 0.7 && c.ly < 1.7 && Math.abs(c.lx) < 1.1 && Math.abs(c.lx % 0.8) < 0.2 ? hex(0xD0468C) : null;
			m.box(p, [4.2, 2.7, 0.9], paint('pink', null), { T, key: 'ova' + dir });
			m.box(p, [2.8, 4.3, 1.1], paint('lit', rib, {}), { T, key: 'ovb' + dir });
			m.box(V.add(p, V.mul(q, 2.4)), [0.6, 1.0, 0.6], paint('silver', null, { edge: false }), { T, key: 'link' });
		}
		const e = pos(ROW);
		m.box([e[0], e[1] - 0.2, e[2]], [1.8, 1.4, 1.2], paint('hot'), { top: [0.4, 0.4], key: 'bell' });
	}
	return m.bake();
};
