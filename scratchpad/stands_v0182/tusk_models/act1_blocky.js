// ACT 1, the blocky take: hard boxes, one big pixel size (P) everywhere, flat hand-placed colours. Same bones as act1.js, so it swaps in.
// THE ONE IN THE GAME (the user's pick; act1.js is the smooth one it replaced). No outline, a pixel texture. preview_blocky.js renders the two side by side.
const L = require('./lib.js');
const { V, Model, hex, both, inT } = L;
const P = 1.8; // model units per texture pixel; every box is a whole number of these
const C = { l: 0xFFBAD9, p: 0xFF9AC8, d: 0xEE78AF, f: 0xD4558F, m: 0x5C1830, Y: 0xFFDD4A, G: 0xF6B92E, O: 0xEE8F2C, c: 0xFFF6CC, k: 0x24101E, r: 0xEE2E40, R: 0xC81C32 };
for (const k in C) C[k] = hex(C[k]);
/** Paint from letter maps per face, rows top down. 'side' is written front edge first and used on both sides; a short map repeats its last row / letter. */
const paint = maps => c => {
	const M = typeof maps === 'string' ? [maps] : maps[c.f] || (c.f === 'left' || c.f === 'right') && maps.side || maps.all || ['p'];
	const nx = Math.round(2 * c.hw / P), ny = Math.round(2 * c.hh / P);
	let x = Math.min(nx - 1, Math.max(0, Math.floor((c.lx + c.hw) / P))), y = Math.min(ny - 1, Math.max(0, Math.floor((c.hh - c.ly) / P)));
	if (c.f === 'right' || maps.mirror && (c.f === 'front' || c.f === 'top' || c.f === 'bottom')) x = nx - 1 - x;
	if (maps.mirror === false && c.f === 'back') x = nx - 1 - x;
	const row = M[Math.min(y, M.length - 1)];
	return C[row[Math.min(x, row.length - 1)]];
};
const rad = a => a * Math.PI / 180;
/** A frame at o turned by pitch (x), yaw (y), roll (z), in degrees; its axes are the box axes. */
function turn(o, rx = 0, ry = 0, rz = 0) {
	const [a, b, c] = [rx, ry, rz].map(rad), R = v => {
		let [x, y, z] = v; [y, z] = [y * Math.cos(a) - z * Math.sin(a), y * Math.sin(a) + z * Math.cos(a)];
		[x, z] = [x * Math.cos(b) + z * Math.sin(b), z * Math.cos(b) - x * Math.sin(b)]; return [x * Math.cos(c) - y * Math.sin(c), x * Math.sin(c) + y * Math.cos(c), z];
	};
	return { o, x: R([1, 0, 0]), y: R([0, 1, 0]), z: R([0, 0, 1]) };
}

module.exports = function () {
	const m = new Model('tusk_act1', 256, 3.999 / P);
	m.pixel = true; m.soft = 0.6;
	/** A box in frame T: middle at (x, y, z) px, size in px. */
	const box = (T, at, size, maps, o = {}) => m.box(inT(T, ...at.map(v => v * P)), size.map(v => v * P), paint(maps), Object.assign({ T }, o));
	const W = turn([0, 0, 0]);
	m.bone('body', null, [0, 9.8, 0]); m.bone('tail', 'body', [0, 5, 0]); m.bone('head', 'body', [0, 14.37, 0]);

	// --- the body: stacked blocks, a pale belly
	const B = turn([0, 4.7, 0]);
	m.on('body');
	box(B, [0, 4, 0], [5, 2, 4], { front: ['fdddf', 'dpppd'], side: ['dddd', 'pppd'], back: ['ddddd', 'ppppp'] });
	box(B, [0, 1.5, 0.1], [7, 3, 5], { front: ['dplllpd', 'plllllp', 'dplllpd'], side: ['ppppd', 'ppppp', 'dpppd'], back: ['ppppppp', 'pppdppp', 'ppppppp'], bottom: ['d'] });
	m.on('tail');
	box(B, [0, -0.6, 0], [5, 2, 4], { front: ['dpppd'], side: ['dppd'], bottom: ['d'] });
	box(B, [0, -2.5, -0.1], [3, 2, 3], { front: ['dpd', 'ppp'], side: ['dpd', 'ppp'], bottom: ['d'] });
	box(B, [0.6, -4.0, -0.2], [2, 1, 2], { all: ['dp'], bottom: ['d'] });

	// --- the head: a 9 x 9 x 8 block with two real eye sockets in its front
	const H = turn([0, 21.1, 0]), FZ = 4 * P, FACE = [
		'dppmYmppd',
		'pYYYOYYYp',
		'ppYYOYYpp',
		'ppYmOmYpp',
		'ppppOpppp',
		'p..pOp..p',
		'p..ppp..p',
		'plllplllp',
		'dplllllpd'];
	m.on('head');
	box(H, [0, 0, 0], [9, 9, 8], {
		side: ['dppppppd', 'pppppppp', 'pppppppp', 'pppppppd', 'pppppppd', 'pppppppd', 'pmmppppd', 'lmmppppd', 'dppppppd'],
		back: ['dpppppppd', 'ppppppppp', 'ppppppppp', 'ppppppppp', 'ppppppppp', 'dpppppppd', 'ddpppppdd', 'ddpppppdd', 'ddddddddd'],
		top: ['dpppppppd', 'ppppppppp', 'ppppppppp', 'ppppppppp', 'ppppppppp', 'ppppppppp', 'ppppppppp', 'dpppYpppd'], bottom: ['d'] }, { skip: ['front'] });
	const face = c => C[FACE[Math.min(8, Math.max(0, Math.floor((29.2 - c.p[1]) / P)))][Math.min(8, Math.max(0, Math.floor(c.p[0] / P + 4.5)))]] || C.f;
	for (const [x, y, w, h] of [[0, 0, 9, 5], [0, 5, 1, 2], [3, 5, 3, 2], [8, 5, 1, 2], [0, 7, 9, 2]]) {
		const q = (i, j) => [(x + i - 4.5) * P, 29.2 - (y + j) * P, FZ];
		m.grid([[q(0, 0), q(w, 0)], [q(0, h), q(w, h)]], face, { centre: [0, 21, 0], line: false }, null);
	}
	// the nose: a gold block and a beak out of it
	const N = turn([0, 29.2 - 7 * P, FZ], 0, 0, 0);
	box(N, [0, 0, 0.5], [3, 2, 1], { front: ['YYY', 'GGG'], side: ['G'], top: ['Y'], bottom: ['O'] }, { skip: ['back'] });
	box(turn(inT(N, 0, -0.1 * P, 0.8 * P), 35), [0, 0, 1], [1, 1, 2], { front: ['G'], top: ['Y'], side: ['G'], bottom: ['O'] });

	both((s, S) => {
		const mirror = s < 0, at = (x, y, z) => [s * x, y, z], T = (o, rx, ry, rz) => turn(o, rx, s * ry, s * rz);
		const EX = 2.5 * P, EY = 29.2 - 6 * P;
		// the eye: a block behind the socket, quartered cream and black; it turns about a point well behind, so the cross slides as he looks
		m.bone('eye' + S, 'head', at(EX, EY, FZ - 3));
		const eye = 2.75; m.grid([[[s * EX - eye, EY + eye, FZ - 0.8], [s * EX + eye, EY + eye, FZ - 0.8]], [[s * EX - eye, EY - eye, FZ - 0.8], [s * EX + eye, EY - eye, FZ - 0.8]]], c => (c.p[0] * s > EX) === (c.p[1] > EY) ? C.c : C.k, { centre: [s * EX, EY, 0], line: false }, null);
		// the lid: a shutter on a drum; open it lies flat inside the head, 1.45 rad brings it down over the socket
		const r = 1.86, LP = at(EX, EY, FZ + 0.06 - r); m.bone('lid' + S, 'head', LP);
		const K = turn(LP, -1.45 * 180 / Math.PI); box(K, [0, 0, r / P - 0.5], [2.1, 2.1, 1], { front: ['pp', 'ff'], all: ['d'] }, { skip: ['back', 'left', 'right', 'top', 'bottom'] });
		// a heavy brow, falling away outwards
		m.on('head'); box(T(at(2.75 * P, 29.2 - 4.75 * P, FZ), 0, 0, -14), [0, 0, 0.2], [4, 1, 2], { mirror, front: ['llll'], top: ['l'], side: ['d'], bottom: ['f'] });

		// --- ears: a thick root, a long flat tip, a deeper fold
		m.bone('ear' + S, 'head', at(6.78, 24.2, -0.23));
		const E1 = T(at(7.3, 24.2, -0.2), 0, 0, 7); box(E1, [s * 2, 0, 0], [4, 3, 2], { mirror, front: ['pppp', 'dfff', 'pppp'], back: ['p'], top: ['p'], bottom: ['d'] });
		const E2 = T(inT(E1, s * 3.6 * P, 0.2 * P, 0), 0, 0, -40); box(E2, [s * 2, 0, 0], [4, 2, 1], { mirror, front: ['pppp', 'ffdp'], back: ['p'], top: ['p'], bottom: ['d'] }); box(E2, [s * 5, -0.5, 0], [2, 1, 1], 'l');
		// --- horns
		m.bone('ant' + S, 'head', at(3.95, 28.04, 0.34));
		const A = T(at(2.6 * P, 28.6, 0.3), 0, 0, -24); box(A, [0, 1.3, 0], [2, 3, 2], { all: ['pp', 'pp', 'dd'], top: ['p'] });
		box(T(inT(A, 0, 2.7 * P, 0), 0, 0, -4), [0, 1, 0], [1, 2, 1], 'l');
		// --- cheek feelers
		m.bone('whisk' + S, 'head', at(6.95, 17.42, 2.82));
		box(T(at(7.6, 17.2 - 0.6, 4.5), 0, -12, -10), [s * 1.5, 0, 0], [3, 1, 1], { mirror, all: ['dpl'], side: ['l'] });
		// --- arms: a star on a dark patch at the shoulder, a pale paw
		m.bone('arm' + S, 'body', at(5.04, 12.68, 0.93));
		const U = T(at(4.6, 12.4, 0.9), -10, 0, 52); box(U, [0, -1.2, 0], [1, 3, 2], { mirror, [s > 0 ? 'left' : 'right']: ['mm', 'mY', 'pp'], all: ['p'] });
		m.bone('fore' + S, 'arm' + S, at(6.97, 9.49, 2.36));
		box(T(inT(U, 0, -2.3 * P, 0.2 * P), -30, 0, 22), [0, -1.2, 0], [1, 3, 1], { all: ['p', 'p', 'l'], bottom: ['l'] });
	});
	// --- hearts on bent stalks round the tail. yaw: which way the stalk goes out (0 = front, 90 = his left); flat: the heart faces along the stalk
	[[-3.12, 3.56, 0.93, -80, 3, 1, 0], [-2.7, 2.3, 2.78, -20, 2, 3, 1], [2.9, 2.76, 2.2, 16, 2, 2, 1], [3.36, 4.12, 0.23, 82, 3, 1, 0], [0.24, 2.6, -2.78, 180, 2, 2, 1]].forEach(([x, y, z, yaw, out, drop, flat], i) => {
		m.bone('heart' + i, 'tail', [x, y, z]);
		const D = turn([x, y, z], 0, flat ? yaw : yaw - Math.sign(yaw) * 90), k = Math.sign(yaw), go = v => flat ? [0, 0, v] : [k * v, 0, 0], add = (a, b) => a.map((q, j) => q + b[j]);
		box(D, go(out / 2), flat ? [1, 1, out] : [out, 1, 1], { all: ['p'], bottom: ['d'] });
		const e = go(out + 0.5); box(D, add(e, [0, 0.5 - (drop + 1) / 2, 0]), [1, drop + 1, 1], { all: ['p'] });
		// the heart: an L of three cubes stood on its corner, the stalk's end resting in the notch
		const h = inT(D, ...add(e, [0, -drop - 0.99, 0]).map(v => v * P)), c = Math.SQRT1_2, Q = { o: h, x: V.add(V.mul(D.x, c), V.mul(D.y, c)), y: V.sub(V.mul(D.y, c), V.mul(D.x, c)), z: D.z }, red = { front: ['r'], back: ['r'], left: ['R'], right: ['r'], all: ['R'], top: ['r'] };
		box(Q, [0, -0.5, 0], [2, 1, 1], red); box(Q, [-0.5, 0.5, 0], [1, 1, 1], red);
	});
	m.bake();
	// undersides take the light of a side: the paint does the shading, and nothing goes grey
	for (const b of m.bones) for (const q of b.quads) for (const v of q.vs) if (v.n[1] < -0.1) v.n = V.norm([v.n[0], -0.1, v.n[2] + (v.n[2] < -0.1 ? -0.2 : 0.2)]);
	// one quad a pixel: the awakening's cut (where he comes out of the hand) leaves out whole quads
	for (const b of m.bones) b.quads = b.quads.flatMap(q => {
		const [a, e, f, d] = q.vs, n = (u, v) => Math.max(1, Math.round(V.len(V.sub(u.p, v.p)) / P)), nu = n(a, e), nv = n(a, d), out = [];
		const at = (i, j) => { const u = i / nu, v = j / nv, g = k => a[k].map((_, x) => (a[k][x] * (1 - u) + e[k][x] * u) * (1 - v) + (d[k][x] * (1 - u) + f[k][x] * u) * v); return { p: g('p'), n: a.n, uv: g('uv') }; };
		for (let j = 0; j < nv; j++) for (let i = 0; i < nu; i++) out.push({ line: false, vs: [at(i, j), at(i + 1, j), at(i + 1, j + 1), at(i, j + 1)] });
		return out;
	});
	return m;
};
