// ACT 4: the player's own body (user: "it should basically have the regular player model and be the size of a regular player like the world
// and star platinum, keep its dress thing and make the head lower down in its chest"). Units: player px. Two texels a px.
const L = require('./lib.js');
const { V, Model, hex, frame, both, inT } = L;

const C = { k: 0x14060F, K: 0x4A0A30, s: 0x8E1E5C, d: 0xC03C80, m: 0xD84A90, p: 0xF070AC, l: 0xF88ABC, h: 0xFFB8D8, g: 0xF8C830, G: 0xFFEC90, o: 0xA86A10, b: 0x3070B0 };
/** Pixel art on one face: rows of letters (see C), '.' leaves the block paint. x, y: texels from the face's top left. */
const art = (rows, x = 0, y = 0) => c => { const r = rows[c.ty - y], ch = r && r[c.tx - x]; return ch && ch !== '.' ? hex(C[ch]) : null; };
const FACE = [
	'hhhhhhhhhhhh',
	'lloGllllGoll',
	'lloGllllGoll',
	'lloggllggoll',
	'llloggggolll',
	'lllloooollll',
	'llkllllllkll',
	'kkkkkllkkkkk',
	'lkkkllllkkkl',
	'lksklmmlkskl',
	'sllssllsslls',
	'dssddssddssd',
	'mddmmddmmddm',
	'mmmmmmmmmmmm',
];
const STAR = ['..g..', '.oGo.', 'gGGGg', '.gGg.', '.g.g.'];
const paint = (name, extra, o) => L.block(name, extra, Object.assign({ px: 0.5, edge: 0 }, o));

module.exports = function () {
	const m = new Model('tusk_act4', 256, 2);
	m.pixel = true;
	const seam = hex(0x8E1E5C), BK = hex(C.k), G = hex(C.g), GL = hex(C.G), GD = hex(C.o);
	m.bone('body', null, [0, 13, 0]);
	// --- the torso: 8 x 12 x 4, like anyone's
	m.box([0, 18, 0], [8, 12, 4], paint('pink', c => {
		if (c.f === 'front' && (c.ty === 1 || c.ty === 10) && (c.tx < 3 || c.tx > 12)) return BK; // the slots behind the head
		if (c.f === 'back' && (c.tx === 7 || c.tx === 8 ? c.ty < 12 : c.ty === 5 + Math.round(Math.abs(c.tx - 7.5) / 3))) return seam;
		return c.ty === 23 ? seam : null;
	}));
	m.box([0, 24.3, -0.5], [5.4, 0.9, 3], paint('hot'));
	// --- the chest plates, one each side of the head: dotted
	both(s => {
		const T = frame([s * 4.2, 20.9, 2.2], [s * 0.22, 0, 1]), dot = n => c => c.f === 'front' && (c.tx + c.ty * 2 + n) % 5 === 1 && c.tx > 0 ? hex(C.K) : null;
		m.box(inT(T, 0, 0.6, 0), [2.6, 3.5, 0.9], paint('lit', dot(0)), { T });
		m.box(inT(T, -s * 0.3, -1.9, 0), [2, 1.5, 0.8], paint('lit', dot(2)), { T, bot: [0.6, 1] });
	});
	// --- the head, sunk into the middle of the chest
	m.bone('face', 'body', [0, 23, 1]);
	const F = frame([0, 21.9, 2.2], [0, -0.08, 1]);
	m.box(F.o, [6, 7, 6], paint('lit', c => c.f === 'front' ? art(FACE)(c) : (c.f === 'left' || c.f === 'right') ? (c.ty === 10 ? seam : c.ty > 10 ? hex(C.d) : (c.f === 'left' ? c.tx : 11 - c.tx) === 4 ? seam : null)
		: c.f === 'top' && (c.tx === 5 || c.tx === 6) ? seam : null), { T: F });
	m.box(inT(F, 0, 3.8, -0.3), [4.4, 0.8, 4.6], paint('lit'), { T: F });
	m.box(inT(F, 0, -3.8, 0.4), [4, 0.8, 4], paint('hot'), { T: F });
	// --- pauldrons: a stepped block on each shoulder, gold zigzag, a star on top
	both((s, S) => {
		m.bone('pad' + S, 'body', [s * 5, 24, 0]);
		const T = frame([s * 6.7, 24.2, 0], [0, 0, 1], -s * 0.24), ring = c => c.f !== 'top' && c.f !== 'bottom';
		m.box(inT(T, 0, -0.5, 0), [5.6, 1.2, 5.8], paint('hot', c => ring(c) && c.ty === 1 && c.tx % 2 === 1 ? G : null), { T });
		m.box(inT(T, 0, 1.0, 0), [5, 2, 5.2], paint('pink', c => { if (!ring(c)) return null; const z = Math.abs((c.tx + 1) % 4 - 2); return c.ty <= z ? (c.ty === z ? GD : c.ty === 0 ? GL : G) : null; }), { T });
		m.box(inT(T, 0, 2.4, 0), [3.5, 0.9, 3.6], paint('pink', c => c.f === 'top' ? art(STAR, 1, 1)(c) : null), { T });
	});
	// --- arms, 4 x 12 x 4, held a little off the dress; blue gloves
	both((s, S) => {
		const T = frame([s * 6.1, 22, 0], [0, 0, 1], s * 0.1), out = s > 0 ? 'left' : 'right', p = y => inT(T, 0, y, 0);
		m.bone('arm' + S, 'body', [s * 6.1, 22, 0]);
		m.box(p(-0.9), [3.8, 5.8, 3.8], paint('pink', c => c.f === out ? art(STAR, 1, 5)(c) || (c.ty === 11 ? seam : null) : c.ty === 11 && c.f !== 'bottom' ? seam : null), { T });
		m.bone('fore' + S, 'arm' + S, p(-4));
		m.box(p(-4), [3.3, 1.6, 3.3], paint('deep'), { T });
		m.box(p(-5.6), [3.9, 3.4, 3.9], paint('pink', c => c.f === out || c.f === 'front' ? art(STAR, 1, 1)(c) : null), { T });
		m.box(p(-7.2), [4.2, 0.7, 4.2], paint('hot'), { T });
		m.bone('hand' + S, 'fore' + S, p(-7.4));
		m.box(p(-8.8), [3.7, 2.8, 3.7], paint('blue', c => c.ty > 2 && c.f !== 'bottom' && c.tx % 2 === 1 && (c.f === out || c.f === 'front') ? hex(0x0C2244) : null), { T });
	});
	// --- legs, 4 x 12 x 4, starred; blue boots with a toe
	both((s, S) => {
		const out = s > 0 ? 'left' : 'right', st = y => c => c.f === 'front' || c.f === out ? art(STAR, 1, y)(c) : null;
		m.bone('leg' + S, 'body', [s * 2, 12, 0]);
		m.box([s * 2.02, 9, 0], [4, 6, 4], paint('hot', st(5)));
		m.bone('shin' + S, 'leg' + S, [s * 2.02, 6, 0]);
		m.box([s * 2.02, 4.4, 0], [3.9, 3.6, 3.9], paint('hot', st(1)));
		m.box([s * 2.04, 2.8, 0], [4.3, 0.9, 4.3], paint('pink'));
		m.bone('boot' + S, 'shin' + S, [s * 2.04, 2.4, 0]);
		m.box([s * 2.04, 1.2, 0], [4, 2.4, 4], paint('blue'));
		m.box([s * 2.04, 0.75, 2.7], [3, 1.5, 1.6], paint('blue')); m.box([s * 2.04, 0.5, 3.9], [1.6, 1, 1], paint('blue'));
	});
	// --- the dress: strings of hanging plates from under the head, each a stepped oval, a little bell at the end
	const COL = 16, ROW = 6;
	for (let i = 0; i < COL; i++) {
		const a = (i + 0.5) / COL * 2 * Math.PI, dx = Math.sin(a), dz = Math.cos(a), sq = 1 / Math.pow(dx ** 4 + dz ** 4, 0.25);
		const pos = k => { const f = k / ROW; return [dx * sq * (4.35 + f * 1.5 + f * f * 0.6), 18.4 - k * 2.05, dz * sq * (2.6 + f * 1.5 + f * f * 0.6)]; };
		const dir = dz > 0.4 ? 'f' : dz < -0.4 ? 'b' : dx > 0 ? 'l' : 'r';
		let parent = 'body';
		for (let k = 0; k < ROW; k++) {
			if (k % 2 === 0) { const nm = 'sk' + i + '_' + k / 2; m.bone(nm, parent, pos(k)); parent = nm; }
			const p = pos(k + 0.5), q = V.norm(V.sub(pos(k), pos(k + 1))), z = V.norm([dx / 4.35, 0, dz / 2.6]), x = V.norm(V.cross(q, z)), T = { x, y: q, z: V.cross(x, q) };
			m.box(p, [2, 1.1, 0.4], paint('pink', c => c.ty === 1 && c.f !== 'top' ? hex(C.d) : null), { T, key: 'ova' + dir });
			m.box(p, [1.4, 1.75, 0.55], paint('lit', c => c.f === 'front' && c.ty === c.ny - 1 ? hex(C.d) : null), { T, key: 'ovb' + dir });
			m.box(V.add(p, V.mul(q, 1)), [0.4, 0.5, 0.3], paint('silver'), { T, key: 'link' });
		}
		const e = pos(ROW);
		m.box([e[0], e[1] - 0.1, e[2]], [0.9, 0.7, 0.6], paint('hot'), { key: 'bell' });
	}
	return m.bake();
};
