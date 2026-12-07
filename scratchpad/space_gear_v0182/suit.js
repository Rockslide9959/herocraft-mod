// v0.18.2 Space Suit: mesh + texture. node scratchpad/space_gear_v0182/suit.js -> assets/projecthero/space_gear/space_suit.json and
// textures/entity/space_suit.png (+ look_suit.png in %TMP% to judge). A workshop-built suit: wool canvas, leather, copper, iron, redstone lamps.
'use strict';
const path = require('path'), os = require('os');
const { Mesh, D, cl, hash, render, skinBox, sheet, kit } = require('./mesh.js');
const A = path.join(__dirname, '../../src/main/resources/assets/projecthero');
const M = new Mesh(256);

// ---- materials
const mul = (c, k) => [c[0] * k, c[1] * k, c[2] * k, ...c.slice(3)];
const edge = (x, y, W, H, k = 0.84) => (x === 0 || x === W - 1 ? k : 1) * (y === H - 1 ? k * 0.95 : y === 0 ? 1.04 : 1);
const CANVAS = [224, 216, 198], INK = [52, 54, 60], TEAL = [47, 118, 112], LEATHER = [122, 78, 48], COPPER = [198, 112, 74], IRON = [158, 162, 166];
let seed = 1;
// heavy canvas: weave, soft folds, quilt seams with stitches every `q` texels. deco(x,y,W,H) may return a colour to paint over
function canvas(o = {}) {
	const s = seed++, base = o.c || CANVAS, q = o.q === undefined ? 7 : o.q;
	return (x, y, W, H) => {
		const d = o.deco && o.deco(x, y, W, H); if (d) return d;
		let k = 1 + (hash(x, y, s) - 0.5) * 0.045 + ((x + y) & 1 ? 0.012 : -0.012);
		k *= 1.03 - 0.13 * (y / Math.max(1, H - 1)) ** 1.5; // light from above
		const e = Math.min(x, W - 1 - x); k *= e === 0 ? 0.8 : e === 1 ? 0.93 : 1;
		if (q) { const r = (y + (o.off || 0)) % q; if (r === 0) k *= 0.8; else if (r === 1) k *= 1.05; else if (r === q - 1) k *= 0.93; if (r === 0 && x % 3 === 1) k *= 0.82; }
		if (o.fold) { const f = Math.sin((x * 0.5 + y * 0.9) * 0.7 + s); if (f > 0.93) k *= 0.91; }
		const g = [base[0] * k, base[1] * k, base[2] * (k * 0.995)]; return k < 0.85 ? [g[0] * 0.98, g[1] * 0.95, g[2] * 0.93] : g;
	};
}
const ribs = (c = INK, p = 3) => (x, y, W, H) => mul(c, (y % p === 0 ? 1.45 : y % p === 1 ? 1.05 : 0.6) * (Math.min(x, W - 1 - x) === 0 ? 0.75 : 1));
const ribsX = (c = INK, p = 3) => (x, y, W, H) => ribs(c, p)(y, x, H, W);
function metal(c, o = {}) {
	const s = seed++;
	return (x, y, W, H) => {
		const d = o.deco && o.deco(x, y, W, H); if (d) return d;
		let k = 0.97 + (hash(x >> 1, y, s) - 0.5) * 0.07 - 0.12 * y / H; if (y === 0) k = 1.28; else if (x === 0) k *= 1.1; if (y === H - 1 && H > 1) k *= 0.7; else if (x === W - 1 && W > 1) k *= 0.8;
		if (o.rivet && W > 5 && H > 5 && (x === 2 || x === W - 3) && (y === 2 || y === H - 3)) return mul(c, 0.55);
		if (o.patina && hash(x >> 1, y >> 1, s + 9) > 0.9 && y > H * 0.4) return [92 * k + 10, 148 * k, 128 * k];
		return mul(c, k);
	};
}
const copper = o => metal(COPPER, { patina: true, ...o }), iron = o => metal(IRON, o), dark = o => metal([66, 69, 76], o), white = o => metal([216, 211, 200], o);
function leather(o = {}) { const s = seed++; return (x, y, W, H) => { const d = o.deco && o.deco(x, y, W, H); if (d) return d; let k = 1 + (hash(x, y, s) - 0.5) * 0.12 - 0.15 * y / H; const st = W > 6 && H > 6 && (x === 1 || x === W - 2 || y === 1 || y === H - 2); if (x === 0 || y === H - 1 || x === W - 1) k *= 0.72; if (y === 0) k *= 1.12; if (st && (x + y) % 2) return [196, 160, 112]; return mul(o.c || LEATHER, k); }; }
const flat = (c, r = 0) => (x, y, W, H) => mul(c, 1 - r * Math.hypot((x + 0.5) / W - 0.5, (y + 0.5) / H - 0.5));
const RED = flat([255, 72, 44], 0.5), AMBER = flat([255, 190, 84], 0.5), CYAN = flat([122, 244, 236], 0.4);
const art = (rows, pal, ox, oy) => (x, y) => { const r = rows[y - oy]; const c = r && r[x - ox]; return c && c !== '.' ? pal[c] : null; };

// ---- head: a bevelled helmet, glass from brow to collar, a lifted sun visor
const OUT = [[-4, -5.5], [4, -5.5], [5.5, -4.1], [5.5, 0.4], [5.5, 4.1], [4.1, 5.6], [-4.1, 5.6], [-5.5, 4.1], [-5.5, 0.4], [-5.5, -4.1]];
const ring = (y, k = 1, dz = 0) => OUT.map(([x, z]) => [x * k, y, z * k + dz]);
const GLASS = new Set([0, 1, 2, 8, 9]);
{
	const shell = [0, 1, 2, 3, 4, 5].map(i => canvas({ q: 0, c: [226, 221, 208] }));
	const back = white({ deco: (x, y, W, H) => y > H - 6 && y < H - 2 ? mul(TEAL, 1.05 - 0.12 * (y - H + 5)) : y === H - 6 ? [150, 146, 136] : null });
	M.loft('head', [ring(-7.7), ring(-0.6)], (i, r) => GLASS.has(i) ? null : back, { key: 'hback' });
	M.loft('head', [ring(-8.9, 1.0), ring(-7.7, 1.0)], (i, r) => white(), {});
	M.loft('head', [ring(-10.1, 0.8), ring(-8.9, 1.0)], (i, r) => shell[i % 6], {});
	{ const t = ring(-10.1, 0.8), top = canvas({ q: 0, c: [230, 225, 212] }); for (const [a, b, c, d] of [[7, 4, 3, 8], [8, 3, 2, 9]]) M.quad('head', [t[a], t[b], t[c], t[d]], top, { key: 'crown' }); M.quad('head', [t[6], t[5], t[4], t[7]], top, { key: 'crown2' }); M.quad('head', [t[9], t[2], t[1], t[0]], top, { key: 'crown3' }); }
	M.box('head', [-0.9, -10.45, -3.6, 0.9, -9.9, 4.2], { all: canvas({ q: 0 }), u: flat(TEAL) }, { taper: { u: [0.8, 0.94], d: [1, 1] } });
	M.box('head', [-1.7, -6.6, 5.4, 1.7, -3.2, 6.2], dark({ rivet: true })); M.box('head', [-1.0, -5.9, 6.1, 1.0, -3.9, 6.5], copper());
	// collar: copper ring over a dark seal
	M.loft('head', [ring(-0.9, 1.0), ring(-0.6, 1.07), ring(0.35, 1.07), ring(0.5, 0.8)], (i, r) => r === 1 ? copper() : dark(), {});
	// the glass, drawn last
	const glass = (x, y, W, H) => { const d = (x + y * 0.8) % 100, g = W > 10 && ((d > 7 && d < 10) || (d > 11.5 && d < 12.6)) && y < H * 0.62; return g ? [235, 250, 255, 120] : y < 2 ? [150, 190, 205, 78] : [140, 190, 210, 30]; };
	M.loft('head', [ring(-7.7, 0.985), ring(-0.6, 0.985)], (i, r) => GLASS.has(i) ? glass : null, { layer: 'glass' });
	// rims round the opening
	for (const s of [-1, 1]) M.box('head', s < 0 ? [-5.85, -7.9, 0.1, -5.2, -0.7, 1.1] : [5.2, -7.9, 0.1, 5.85, -0.7, 1.1], copper());
	const brow = (k, y0, y1, m) => { const a = ring(y0, k), b = ring(y1, k); for (const i of [8, 9, 0, 1, 2]) M.quad('head', [a[i], a[(i + 1) % 10], b[(i + 1) % 10], b[i]], m); };
	brow(1.045, -8.1, -7.5, copper());
	// the gold sun visor, pushed up over the brow
	const gold = (x, y, W, H) => { const t = y / H, b = (x + y) % 9 === 3 && W > 8; return b ? [255, 240, 190] : t < 0.16 ? [250, 214, 130] : t > 0.82 ? [120, 70, 30] : [214 - t * 60, 152 - t * 62, 62 - t * 30]; };
	{ const a = ring(-9.75, 0.98, -0.15), b = ring(-8.05, 1.07, -0.15), c = ring(-8.05, 1.0); for (const i of [9, 0, 1]) { M.quad('head', [a[i], a[(i + 1) % 10], b[(i + 1) % 10], b[i]], gold); if (i === 9) M.quad('head', [c[9], a[9], b[9], b[9]], dark()); if (i === 1) M.quad('head', [a[2], c[2], b[2], b[2]], dark()); M.quad('head', [b[i], b[(i + 1) % 10], c[(i + 1) % 10], c[i]], dark()); } }
	// ear pods: a lamp on the right, the radio and its aerial on the left
	for (const s of [-1, 1]) {
		const X = (a, b) => s < 0 ? [-b, -a] : [a, b], b = (a, y0, z0, c, y1, z1) => { const [p, q] = X(a, c); return [p, y0, z0, q, y1, z1]; };
		M.box('head', b(5.4, -6.4, -0.9, 6.5, -2.4, 2.9), dark({ rivet: true }));
		M.box('head', b(6.5, -5.6, -0.1, 6.9, -3.2, 2.1), copper());
		if (s < 0) { M.box('head', b(5.6, -7.9, -2.2, 6.9, -6.3, 1.4), iron()); M.box('head', b(5.75, -7.75, -2.45, 6.75, -6.45, -2.2), { all: null, n: AMBER, u: AMBER, e: AMBER, w: AMBER, d: AMBER }, { layer: 'glow', key: 'amber' }); }
		else { M.box('head', b(5.9, -11.4, 1.4, 6.3, -6.3, 1.8), iron()); M.box('head', b(5.75, -12.1, 1.25, 6.45, -11.4, 1.95), RED, { layer: 'glow', key: 'red' }); }
	}
}

// ---- body
{
	const L = 0.57, b = [-4 - L, -0.35, -2 - L, 4 + L, 12.2, 2 + L];
	const strap = (x, y, W, H) => { // the leather harness, a canvas zip flap down the middle
		const c = Math.min(x, W - 1 - x); if (y < H * 0.62 && c >= 3 && c <= 5) return mul(LEATHER, (c === 3 ? 1.15 : c === 5 ? 0.72 : 0.95) * (y % 6 === 2 && c === 4 ? 1.7 : 1));
		if (y >= H * 0.78 && y < H * 0.78 + 4) { const r = y - Math.ceil(H * 0.78); return mul(LEATHER, [1.2, 0.95, 0.9, 0.65][cl(r, 0, 3)]); } return null;
	};
	M.box('body', b, { n: canvas({ q: 6, fold: true, deco: strap }), s: canvas({ q: 6, deco: (x, y, W, H) => y >= H * 0.78 && y < H * 0.78 + 4 ? mul(LEATHER, 0.9) : null }), e: canvas({ q: 6, deco: (x, y, W, H) => y >= H * 0.78 && y < H * 0.78 + 4 ? mul(LEATHER, 0.85) : null }), w: canvas({ q: 6, deco: (x, y, W, H) => y >= H * 0.78 && y < H * 0.78 + 4 ? mul(LEATHER, 0.85) : null }), u: canvas({ q: 0 }), d: canvas({ q: 0 }) });
	// neck ring
	M.loft('body', [ring(-0.75, 0.83), ring(-0.75, 0.9), ring(0.5, 0.95)].map(r => r.map(p => [p[0], p[1], p[2] * 0.72])), (i, r) => r ? copper() : dark());
	// belt buckle
	M.box('body', [-1.1, 9.25, -3.05, 1.1, 11.0, -2.6], copper());
	// chest pack: iron case, dial, switches, lamps
	const face = (x, y, W, H) => {
		const m = art(['.kkkk..nnnn', 'kwwwrk.nggn', 'kwwrwk.nngn', 'kwrwwk.nnnn', '.kkkk..'], { k: [40, 42, 46], w: [236, 230, 210], r: [196, 48, 36], s: [226, 222, 208], n: [28, 46, 50], g: [110, 214, 190] }, 0, 1)(x, y); return m || null; };
	M.box('body', [-2.9, 2.7, -4.35, 2.9, 7.0, -2.5], { all: iron(), n: iron({ rivet: false, deco: face }), u: white(), d: dark() });
	M.box('body', [-3.15, 6.7, -4.55, 3.15, 7.3, -2.5], copper());
	M.box('body', [1.8, 5.65, -4.6, 2.35, 6.2, -4.3], RED, { layer: 'glow', key: 'red' }); M.box('body', [0.9, 5.65, -4.6, 1.45, 6.2, -4.3], CYAN, { layer: 'glow', key: 'cyan' }); M.box('body', [0.0, 5.65, -4.6, 0.55, 6.2, -4.3], AMBER, { layer: 'glow', key: 'amber' });
	// hoses: pack to collar, and one down to the hip port
	const hose = ribs([84, 87, 94], 2), H = { key: 'hose', sides: 6 };
	for (const s of [-1, 1]) { M.tube('body', [[2.0, 3.1, -3.7], [2.5, 2.1, -4.15], [3.3, 1.3, -4.1], [3.7, 0.4, -3.3]].map(p => [p[0] * s, p[1], p[2]]), 0.55, hose, H); M.tube('body', [[3.7, 0.75, -3.6], [3.72, 0.1, -3.0]].map(p => [p[0] * s, p[1], p[2]]), 0.78, copper(), { sides: 6 }); }
	M.tube('body', [[-2.6, 6.4, -3.6], [-3.7, 7.4, -4.1], [-4.0, 8.8, -3.9], [-3.6, 10.2, -3.1]], 0.55, hose, H); M.tube('body', [[-3.6, 9.9, -3.2], [-3.55, 10.6, -2.5]], 0.82, copper(), { sides: 6 });
	// left breast: the mission patch on a leather tab
	M.box('body', [3.05, 4.3, -2.95, 4.55, 6.3, -2.6], { all: leather(), n: leather({ deco: art(['nnn', 'nyn', 'nnt', 'tnn'], { n: [34, 44, 78], y: [246, 214, 120], t: TEAL }, 0, 0) }) });

	// ---- the life-support pack and its jets
	const pb = [-4.1, -0.6, 2.5, 4.1, 10.4, 5.6];
	M.box('body', pb, { all: white({ rivet: true }), s: white({ rivet: true, deco: (x, y, W, H) => { const c = Math.abs(x - (W - 1) / 2); return c < 4 && y > 11 && y < 18 ? (y % 2 ? [54, 57, 63] : [112, 115, 120]) : c < 4.6 && (y === 11 || y === 18) ? [150, 146, 138] : null; } }), d: dark(), n: dark() });
	M.box('body', [-4.5, -1.1, 2.6, 4.5, 0.5, 6.0], { all: copper({ rivet: true }) }, { taper: { u: [0.88, 0.8], d: [1, 1] } });
	M.box('body', [-4.3, 9.2, 2.6, 4.3, 10.8, 5.9], copper());
	// two oxygen cylinders strapped to the sides of the spine
	const oct = (cx, cz, y, r) => [...Array(8)].map((_, i) => { const a = (i + 0.5) / 8 * Math.PI * 2 - Math.PI / 2; return [cx + Math.cos(a) * r, y, cz + Math.sin(a) * r]; });
	for (const s of [-1, 1]) {
		const x = 2.75 * s, z = 6.2, tank = metal([58, 136, 128], { deco: (q, y, W, H) => y === 4 || y === 5 ? [230, 224, 206] : null });
		M.loft('body', [oct(x, z, 0.5, 0.7), oct(x, z, 1.1, 1.35), oct(x, z, 8.6, 1.35), oct(x, z, 9.2, 0.8)], (i, r) => r === 1 ? tank : metal([58, 136, 128]), { key: 'tank' });
		M.loft('body', [oct(x, z, -0.1, 0.45), oct(x, z, 0.55, 0.45)], iron(), { key: 'valve' }); M.cap('body', oct(x, z, -0.1, 0.45), [x, -0.12, z], iron(), { key: 'vcap' });
		for (const y of [2.9, 6.6]) M.loft('body', [oct(x, z, y, 1.52), oct(x, z, y + 0.75, 1.52)], leather({}), { key: 'band' });
		// main jets: iron bells under the pack, splayed out
		const bell = [[0.85, 10.5], [0.8, 11.1], [1.55, 12.7]].map(([r, y]) => oct(0, 0, y - 10.5, r).map(p => { const t = p[1]; return [2.9 * s + p[0] + s * t * 0.28, 10.5 + t, 4.3 + p[2] + t * 0.2]; }));
		M.loft('body', bell, (i, r) => r ? dark() : iron()); for (const [d, m, o] of [[0.45, flat([24, 25, 28]), { key: 'jetoff' }], [0.2, flat([255, 178, 96], 1.1), { layer: 'jet', key: 'jet' }]]) M.cap('body', bell[2].map(p => [p[0], p[1] - d, p[2]]), [2.9 * s + s * 0.45, 12.7 - d - 0.3, 4.7], m, o);
		// shoulder thrusters
		const sb = (a, y0, z0, b, y1, z1) => s < 0 ? [-b, y0, z0, -a, y1, z1] : [a, y0, z0, b, y1, z1]; M.box('body', sb(4.0, 1.2, 3.1, 4.8, 2.8, 4.7), iron()); M.box('body', sb(4.8, 0.95, 2.85, 5.25, 3.05, 4.95), { all: dark(), [s < 0 ? 'w' : 'e']: (x, y, W, H) => Math.min(x, y, W - 1 - x, H - 1 - y) ? [26, 27, 30] : [104, 108, 114] });
	}
	M.box('body', [-0.75, 1.0, 5.5, 0.75, 4.6, 6.1], dark()); M.box('body', [-0.4, 1.4, 5.95, 0.4, 2.2, 6.3], RED, { layer: 'glow', key: 'red' }); M.box('body', [-0.4, 2.6, 5.95, 0.4, 4.2, 6.2], CYAN, { layer: 'glow', key: 'cyan' });
}

// ---- arms (right arm space; mirrored for the left). wide: x -3..1, slim: x -2..1
const PATCH = ['..nnnnn..', '.nnnnnsn.', 'nnyynnnnn', 'nyynnrnnn', 'nyynrrrnn', 'nyynnwnnn', 'nnyyynynn', '.nnnnnnn.', '..nnnnn..'], PPAL = { n: [30, 40, 76], s: [240, 240, 250], y: [246, 212, 116], r: [206, 74, 50], w: [240, 236, 224] };
for (const slim of [false, true]) for (const side of ['right', 'left']) {
	const part = side + '_arm' + (slim ? '_slim' : ''), w = slim ? 3 : 4, r = side === 'right', x0 = r ? 1 - w : -1, x1 = x0 + w;
	const B = (y0, y1, i, iz = i) => [x0 - i, y0, -2 - iz, x1 + i, y1, 2 + iz], K = n => ({ key: 'arm' + n + (slim ? 's' : 'w') });
	M.box(part, B(-2.5, 7.2, 0.5), canvas({ q: 7, fold: true }), K('s'));
	M.box(part, B(-1.7, 0.7, 0.78), { all: canvas({ q: 0 }), d: ribs() }, K('cap')); M.box(part, B(-2.75, -1.7, 0.78), canvas({ q: 0, c: [232, 225, 208] }), { ...K('capt'), taper: { u: [0.78, 0.78], d: [1, 1] } });
	M.box(part, B(0.7, 1.15, 0.6), ribs(), K('r1')); M.box(part, B(3.4, 5.1, 0.7), ribs(), K('r2'));
	M.box(part, B(2.35, 2.95, 0.58), flat(TEAL), K('st'));
	M.box(part, B(6.5, 7.5, 0.85), copper(), K('cu')); M.box(part, B(7.5, 10.45, 0.62), { all: canvas({ q: 0, c: [176, 172, 164], deco: (x, y, W, H) => y >= H - 3 && x % 2 === 1 ? [120, 116, 110] : null }), d: dark() }, K('gl')); M.box(part, B(8.2, 8.85, 0.72), leather(), K('kn'));
	const X = r ? [x0 - 1.0, x0 - 0.7] : [x1 + 0.7, x1 + 1.0];
	if (!r) M.box(part, [X[0], -2.5, -2.25, X[1], 2.0, 2.25], { all: flat([30, 40, 76]), e: (x, y) => { const c = PATCH[y] && PATCH[y][x]; return c && c !== '.' ? PPAL[c] : [0, 0, 0, 0]; }, n: null, s: null, u: null, d: null });
	else { M.box(part, [X[0] - 0.1, 5.05, -1.5, X[1] + 0.3, 6.5, 1.5], iron()); M.box(part, [X[0] - 0.3, 5.3, -1.1, X[0], 6.2, 0.3], CYAN, { layer: 'glow', key: 'cyan' }); M.box(part, [X[0] - 0.3, 5.3, 0.6, X[0], 6.2, 1.1], AMBER, { layer: 'glow', key: 'amber' }); }
}

// ---- legs + boots (x -2..2, y 0..12)
for (const side of ['right', 'left']) {
	const r = side === 'right', e = r ? 0 : 0.03, B = (y0, y1, i, o = {}) => [-2 - i + e, y0, -2 - i + e, 2 + i - e, y1, 2 + i - e], leg = side + '_leg', K = n => ({ key: 'leg' + n });
	M.box(leg, B(-0.2, 9.5, 0.42), canvas({ q: 7, off: 3, fold: true }), K('s'));
	M.box(leg, B(0.5, 1.9, 0.56), ribs(), K('r')); M.box(leg, B(6.0, 7.0, 0.56), ribs(), K('r2')); M.box(leg, B(2.5, 3.1, 0.5), flat(TEAL), K('st'));
	M.box(leg, [-1.75, 4.2, -3.15, 1.75, 6.5, -2.3], leather(), { key: 'knee', taper: { u: [0.8, 1], d: [0.8, 1] } });
	if (r) { M.box(leg, [-3.3, 2.9, -1.5, -2.35, 5.9, 1.5], canvas({ q: 0 }), {}); M.box(leg, [-3.45, 2.7, -1.65, -2.35, 3.7, 1.65], leather()); }
	else { M.box(leg, [2.35, 3.2, -0.8, 3.1, 5.8, 0.8], dark()); M.box(leg, [2.5, 2.6, -0.4, 2.95, 3.2, 0.4], iron()); }
	const boot = side + '_boot', sh = leather({ c: [104, 70, 48] });
	M.box(boot, B(6.9, 7.8, 0.82), copper(), K('b0')); M.box(boot, B(7.8, 10.6, 0.7), { all: canvas({ q: 5, c: [206, 198, 180] }) }, K('b1'));
	M.box(boot, B(8.6, 9.3, 0.8), sh, K('b2'));
	M.box(boot, [-2.75 + e, 9.7, -3.5 + e, 2.75 - e, 11.2, 2.75 - e], sh, { key: 'b3' }); M.box(boot, [-2.55 + e, 9.5, -3.75 + e, 2.55 - e, 11.2, -2.0], copper({ rivet: true }), { key: 'b4', taper: { u: [0.86, 0.8], d: [1, 1] } });
	M.box(boot, [-2.95 + e, 11.15, -3.9 + e, 2.95 - e, 11.98, 2.95 - e], dark(), { key: 'sole' });
	for (const s of [-1, 1]) { const q = s < 0 ? [-3.12, 11.35, -2.0, -2.9, 11.7, 2.0] : [2.9, 11.35, -2.0, 3.12, 11.7, 2.0]; M.box(boot, q, RED, { layer: 'glow', key: 'mag' }); }
	M.box(boot, [-1.1, 8.0, 2.6, 1.1, 10.4, 3.3], dark({ rivet: true }), { key: 'b5' });
}
M.save(path.join(A, 'textures/entity/space_suit.png'), path.join(A, 'space_gear/space_suit.json'));

// ---- judge it
function look(file, views, o = {}) {
	const PIV = { head: [0, 0, 0], body: [0, 0, 0], right_arm: [-5, 2, 0], left_arm: [5, 2, 0], right_leg: [-1.9, 12, 0], left_leg: [1.9, 12, 0] };
	const imgs = views.map(([yaw, pitch, slim, scale = 13, cy = 7, W = 420, H = 560]) => {
		const tex = kit.decode(path.join(os.tmpdir(), 'mcskin/assets/minecraft/textures/entity/player', slim ? 'slim/alex.png' : 'wide/steve.png')), T = { w: M.size, h: M.size, px: M.px }, S = { w: tex.w, h: tex.h, px: tex.px };
		const at = p => v => [v[0] + PIV[p][0], v[1] + PIV[p][1] + (slim && p.includes('arm') ? 0.5 : 0), v[2]];
		const aw = slim ? 3 : 4, items = [['head', [0, 0, 8, 8, 8, [-4, -8, -4]], [32, 0, 8, 8, 8, [-4, -8, -4], 0.5]], ['body', [16, 16, 8, 12, 4, [-4, 0, -2]]], ['right_arm', [40, 16, aw, 12, 4, [1 - aw, -2, -2]]], ['left_arm', [32, 48, aw, 12, 4, [-1, -2, -2]]], ['right_leg', [0, 16, 4, 12, 4, [-2, 0, -2]]], ['left_leg', [16, 48, 4, 12, 4, [-2, 0, -2]]]].flatMap(([p, ...b]) => b.map(q => ({ tex: S, m: at(p), quads: skinBox(...q) })));
		for (const p of ['head', 'body', 'right_arm', 'left_arm', 'right_leg', 'left_leg', 'right_boot', 'left_boot']) { const q = p.replace('_boot', '_leg'), name = slim && p.includes('arm') ? p + '_slim' : p; items.push({ tex: T, m: at(q), quads: M.quads.filter(k => k.part === name) }); }
		return render(items, W, H, yaw, pitch, scale, 0, cy, [70, 80, 100]);
	});
	sheet(file, imgs, o.cols || 4);
}
module.exports = { look };
if (require.main === module && !process.argv.includes('-q')) { const t = process.env.TMP; look(path.join(t, 'look_suit.png'), [[25, 12, 0], [-35, 10, 1], [150, 24, 0], [205, -18, 1]]); look(path.join(t, 'look_close.png'), [[20, 8, 0, 30, -1], [-60, 8, 0, 30, -1], [170, 10, 0, 30, 3]], { cols: 3 }); }
