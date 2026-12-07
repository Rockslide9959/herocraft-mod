// The Herbal Tea: a porcelain cup, a pink band with gold stars, tea in it, a leaf floating. Origin: the middle of the cup; y up, the
// rim he drinks from is -z, the handle +x... px of a player model.
const L = require('./lib.js');
const { Model, smooth, hex, mix, ink, star, ramp, GOLD } = L;

module.exports = function () {
	const m = new Model('tea_cup', 128, 9), CHINA = ramp(0xB4AEC8, 0xF6F2EE, 0xFFFFFF, 0.9);
	m.bone('cup', null, [0, 0, 0]);
	const r = (y, q) => ({ c: [0, y, 0], a: [q, 0, 0], b: [0, 0, q] });
	const out = c => {
		const y = c.p[1]; let k = CHINA(c);
		if (y > -0.35 && y < 0.95) { k = mix(hex(0xF06CA8), hex(0xFFA8CC), smooth(-0.3, 0.9, y)); const a = ((c.u * 8) % 1 - 0.5) * 1.35; if (star(a, y - 0.28, 0.46, 0.2) < 0) k = hex(0xFFD84A); }
		k = ink(k, y + 0.38, 0.06, hex(0xC89A28), 1); k = ink(k, y - 0.98, 0.06, hex(0xC89A28), 1); return y > 1.36 ? GOLD(c) : k;
	};
	m.loft([r(-1.62, 1e-3), r(-1.62, 0.85), r(-1.35, 0.78), r(-1.1, 1.05), r(-0.5, 1.5), r(0.4, 1.78), r(1.3, 1.95), r(1.5, 1.98)], out, { nu: 18 });
	m.grid([r(1.5, 1.98), r(1.48, 1.78), r(0.9, 1.68)].map(s => Array.from({ length: 19 }, (_, i) => { const t = i / 18 * 2 * Math.PI; return [s.a[0] * Math.cos(t), s.c[1], s.a[0] * Math.sin(t)]; })), c => c.p[1] > 1.4 ? GOLD(c) : hex(0xE8E0DC), { centre: [0, -20, 0], line: false });
	m.grid([r(0.95, 1.7), r(0.95, 1e-3)].map(s => Array.from({ length: 19 }, (_, i) => { const t = i / 18 * 2 * Math.PI; return [s.a[0] * Math.cos(t), s.c[1], s.a[0] * Math.sin(t)]; })), c => {
		const [x, , z] = c.p; let k = mix(hex(0xD9A63A), hex(0x9C6A1C), smooth(0.8, 1.7, Math.hypot(x, z))); const lx = x - 0.35, lz = z + 0.3, l = Math.abs(lx * 0.6 + lz * 0.8) / 0.3 + Math.abs(lx * 0.8 - lz * 0.6) / 0.75; return l < 1 ? hex(0x5E9A34) : k;
	}, { centre: [0, -20, 0], line: false, res: 1.5 });
	m.ring([1.9, 0.1, 0], [1, 0, 0], [0, 1, 0], 0.95, 0.95, 0.24, CHINA, { nu: 6, n: 12, t0: -0.3, t1: 0.3 });
	return m.bake();
};
