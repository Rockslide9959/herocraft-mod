// v0.18.2 Space Suit: mesh + texture. node scratchpad/space_gear_v0182/suit.js -> assets/projecthero/space_gear/space_suit.json and
// textures/entity/space_suit.png (+ look_suit.png in %TMP% to judge). A workshop-built suit: wool canvas, leather, copper, iron, redstone lamps.
// v0.18.7: refitted to hug the player (was a bulky shell): helmet 11 -> 9.8 px wide (vanilla helmet 10), crown 2.1 -> 1.3 px over the head,
// ear pods 6.9 -> 5.75 px out, chest box 1.9 -> 1 px proud, air pack + tanks 5.5 -> 3.9 px behind the back, smaller jets, arm/leg/boot
// shells 0.15-0.3 px closer. Every piece clears the skin's outer layer (0.5 px) and the hat layer (0.5 px) inside the helmet.
// v0.18.7 skin look: body, arms, legs and boots are now flat pixel-art layers (one cell per skin pixel, 0.3-0.45 px over the skin, like a
// skin outer layer). Only the helmet and the back pack (tanks, jets, shoulder thrusters) and the neck ring stay 3D.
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
// 4.9 px from the middle with 0.7 px bevels: the hat layer's corners (4.5, 4.5) stay inside
const OUT = [[-4.2, -4.9], [4.2, -4.9], [4.9, -4.2], [4.9, 0.3], [4.9, 4.2], [4.2, 4.95], [-4.2, 4.95], [-4.9, 4.2], [-4.9, 0.3], [-4.9, -4.2]];
const ring = (y, k = 1, dz = 0) => OUT.map(([x, z]) => [x * k, y, z * k + dz]);
const GLASS = new Set([0, 1, 2, 8, 9]);
{
	const shell = [0, 1, 2, 3, 4, 5].map(i => canvas({ q: 0, c: [226, 221, 208] }));
	const back = white({ deco: (x, y, W, H) => y > H - 6 && y < H - 2 ? mul(TEAL, 1.05 - 0.12 * (y - H + 5)) : y === H - 6 ? [150, 146, 136] : null });
	M.loft('head', [ring(-7.3), ring(-0.6)], (i, r) => GLASS.has(i) ? null : back, { key: 'hback' });
	M.loft('head', [ring(-8.6, 1.0), ring(-7.3, 1.0)], (i, r) => white(), {});
	M.loft('head', [ring(-9.3, 0.86), ring(-8.6, 1.0)], (i, r) => shell[i % 6], {});
	{ const t = ring(-9.3, 0.86), top = canvas({ q: 0, c: [230, 225, 212] }); for (const [a, b, c, d] of [[7, 4, 3, 8], [8, 3, 2, 9]]) M.quad('head', [t[a], t[b], t[c], t[d]], top, { key: 'crown' }); M.quad('head', [t[6], t[5], t[4], t[7]], top, { key: 'crown2' }); M.quad('head', [t[9], t[2], t[1], t[0]], top, { key: 'crown3' }); }
	M.box('head', [-0.8, -9.6, -3.4, 0.8, -9.15, 3.9], { all: canvas({ q: 0 }), u: flat(TEAL) }, { taper: { u: [0.8, 0.94], d: [1, 1] } });
	M.box('head', [-1.6, -6.2, 4.85, 1.6, -3.0, 5.45], dark({ rivet: true })); M.box('head', [-0.95, -5.55, 5.4, 0.95, -3.65, 5.7], copper());
	// collar: copper ring over a dark seal
	M.loft('head', [ring(-0.9, 1.0), ring(-0.6, 1.04), ring(0.3, 1.04), ring(0.45, 0.82)], (i, r) => r === 1 ? copper() : dark(), {});
	// the glass, drawn last
	const glass = (x, y, W, H) => { const d = (x + y * 0.8) % 100, g = W > 10 && ((d > 7 && d < 10) || (d > 11.5 && d < 12.6)) && y < H * 0.62; return g ? [235, 250, 255, 120] : y < 2 ? [150, 190, 205, 78] : [140, 190, 210, 30]; };
	M.loft('head', [ring(-7.3, 0.985), ring(-0.6, 0.985)], (i, r) => GLASS.has(i) ? glass : null, { layer: 'glass' });
	// rims round the opening
	for (const s of [-1, 1]) M.box('head', s < 0 ? [-5.2, -7.5, 0.1, -4.75, -0.7, 1.0] : [4.75, -7.5, 0.1, 5.2, -0.7, 1.0], copper());
	const brow = (k, y0, y1, m) => { const a = ring(y0, k), b = ring(y1, k); for (const i of [8, 9, 0, 1, 2]) M.quad('head', [a[i], a[(i + 1) % 10], b[(i + 1) % 10], b[i]], m); };
	brow(1.035, -7.65, -7.15, copper());
	// the gold sun visor, pushed up over the brow
	const gold = (x, y, W, H) => { const t = y / H, b = (x + y) % 9 === 3 && W > 8; return b ? [255, 240, 190] : t < 0.16 ? [250, 214, 130] : t > 0.82 ? [120, 70, 30] : [214 - t * 60, 152 - t * 62, 62 - t * 30]; };
	{ const a = ring(-9.05, 0.97, -0.1), b = ring(-7.65, 1.05, -0.1), c = ring(-7.65, 1.0); for (const i of [9, 0, 1]) { M.quad('head', [a[i], a[(i + 1) % 10], b[(i + 1) % 10], b[i]], gold); if (i === 9) M.quad('head', [c[9], a[9], b[9], b[9]], dark()); if (i === 1) M.quad('head', [a[2], c[2], b[2], b[2]], dark()); M.quad('head', [b[i], b[(i + 1) % 10], c[(i + 1) % 10], c[i]], dark()); } }
	// ear pods: a lamp on the right, the radio and its aerial on the left
	for (const s of [-1, 1]) {
		const X = (a, b) => s < 0 ? [-b, -a] : [a, b], b = (a, y0, z0, c, y1, z1) => { const [p, q] = X(a, c); return [p, y0, z0, q, y1, z1]; };
		M.box('head', b(4.8, -5.9, -0.8, 5.45, -2.5, 2.6), dark({ rivet: true }));
		M.box('head', b(5.45, -5.2, -0.05, 5.75, -3.2, 1.85), copper());
		if (s < 0) { M.box('head', b(4.8, -7.2, -1.9, 5.6, -5.9, 1.2), iron()); M.box('head', b(4.9, -7.05, -2.12, 5.5, -6.05, -1.9), { all: null, n: AMBER, u: AMBER, e: AMBER, w: AMBER, d: AMBER }, { layer: 'glow', key: 'amber' }); }
		else { M.box('head', b(5.0, -10.2, 1.3, 5.3, -5.9, 1.6), iron()); M.box('head', b(4.9, -10.75, 1.2, 5.4, -10.2, 1.7), RED, { layer: 'glow', key: 'red' }); }
	}
}

// ---- v0.18.7 skin look: body, arms, legs and boots are one thin box each (0.3-0.45 px over the skin, like a skin's outer layer),
// painted as crisp pixel art, one cell per skin pixel. Only the helmet and the life-support pack (tanks, jets, shoulder thrusters) stay 3D.
const SP = { W: [228, 222, 208], w: [206, 200, 186], s: [172, 168, 158], k: [60, 62, 68], t: [47, 128, 120], T: [32, 92, 86], c: [206, 120, 78], C: [150, 82, 52],
	l: [130, 86, 54], L: [92, 60, 38], g: [152, 156, 160], G: [70, 73, 80], r: [236, 66, 44], y: [104, 226, 214], a: [250, 182, 72], n: [32, 42, 80], o: [246, 212, 116], x: [0, 0, 0, 0] };
// rows: one string per skin-pixel row. Painted at one texel per cell, so the cells stay square-edged however the box is stretched
function skin(rows, pal = SP) {
	const s = seed++, f = (x, y) => { const ch = rows[y][x], c = pal[ch]; if (!c) throw new Error('no colour ' + ch); if (c[3] === 0) return c; return mul(c, (1 + (hash(x, y, s) - 0.5) * 0.07) * (x === 0 || x === rows[0].length - 1 ? 0.94 : 1)); };
	f.cells = [rows[0].length, rows.length]; return f;
}
const fill = (ch, w, h) => skin(Array(h).fill(ch.repeat(w)));
// a glow cell on a box face, just proud of it: face 'n'|'s'|'e'|'w', cell (cx, cy) of a cells grid (nx, ny)
function lamp(part, b, face, nx, ny, cx, cy, m, key) {
	const [x0, y0, z0, x1, y1, z1] = b, d = 0.02, Y0 = y0 + (y1 - y0) * cy / ny, Y1 = y0 + (y1 - y0) * (cy + 1) / ny;
	const along = (a, c, i) => a + (c - a) * i / nx;
	if (face === 'n') M.box(part, [along(x0, x1, cx), Y0, z0 - d, along(x0, x1, cx + 1), Y1, z0], { all: null, n: m }, { layer: 'glow', key });
	if (face === 's') M.box(part, [along(x1, x0, cx + 1), Y0, z1, along(x1, x0, cx), Y1, z1 + d], { all: null, s: m }, { layer: 'glow', key });
	if (face === 'w') M.box(part, [x0 - d, Y0, along(z1, z0, cx + 1), x0, Y1, along(z1, z0, cx)], { all: null, w: m }, { layer: 'glow', key });
	if (face === 'e') M.box(part, [x1, Y0, along(z0, z1, cx), x1 + d, Y1, along(z0, z1, cx + 1)], { all: null, e: m }, { layer: 'glow', key });
}

// ---- body
{
	const L = 0.3, b = [-4 - L, -L, -2 - L, 4 + L, 12 + L, 2 + L];
	M.box('body', b, {
		n: skin(['wWccccWw',
			'WlWWWWlW',
			'WlGGGGlW',
			'WlryaGlW',
			'WlggggLW',
			'WlWWWWlW',
			'tTttttTt',
			'WlWsWWlW',
			'wlWsWWlw',
			'LLLccLLL',
			'WWWsWWWW',
			'swwswwws']),
		s: skin(['wWccccWw',
			'WlWWWWlW',
			'WlWWWWlW',
			'WlWWWWlW',
			'WlWWWWlW',
			'WlWWWWlW',
			'tTttttTt',
			'WlWWWWlW',
			'wlWWWWlw',
			'LLLLLLLL',
			'WWWWWWWW',
			'swwwwwws']),
		e: skin(['wWWw', 'WWWW', 'WWsW', 'WWsW', 'WWsW', 'WWsW', 'tttt', 'WWsW', 'wWsw', 'LLLL', 'WWWW', 'swws']),
		w: skin(['wWWw', 'WsWW', 'WsWW', 'WsWW', 'WsWW', 'WsWW', 'tttt', 'WsWW', 'wsWw', 'LLLL', 'WWWW', 'swws']),
		u: skin(['cccccccc', 'cWWWWWWc', 'cWWWWWWc', 'cccccccc']), d: fill('w', 8, 4)
	});
	lamp('body', b, 'n', 8, 12, 2, 3, RED, 'red'); lamp('body', b, 'n', 8, 12, 3, 3, CYAN, 'cyan'); lamp('body', b, 'n', 8, 12, 4, 3, AMBER, 'amber');
	// neck ring under the helmet
	M.loft('body', [ring(-0.75, 0.86), ring(-0.75, 0.91), ring(0.5, 0.94)].map(r => r.map(p => [p[0], p[1], p[2] * 0.6])), (i, r) => r ? copper() : dark());

	// ---- the life-support pack and its jets
	const pb = [-3.8, -0.3, 2.4, 3.8, 9.9, 4.5];
	M.box('body', pb, { all: white({ rivet: true }), s: white({ rivet: true, deco: (x, y, W, H) => { const c = Math.abs(x - (W - 1) / 2); return c < 4 && y > 11 && y < 18 ? (y % 2 ? [54, 57, 63] : [112, 115, 120]) : c < 4.6 && (y === 11 || y === 18) ? [150, 146, 138] : null; } }), d: dark(), n: dark() });
	M.box('body', [-4.05, -0.7, 2.5, 4.05, 0.6, 4.8], { all: copper({ rivet: true }) }, { taper: { u: [0.88, 0.8], d: [1, 1] } });
	M.box('body', [-3.95, 8.9, 2.5, 3.95, 10.2, 4.75], copper());
	// two oxygen cylinders strapped to the sides of the spine
	const oct = (cx, cz, y, r) => [...Array(8)].map((_, i) => { const a = (i + 0.5) / 8 * Math.PI * 2 - Math.PI / 2; return [cx + Math.cos(a) * r, y, cz + Math.sin(a) * r]; });
	for (const s of [-1, 1]) {
		const x = 2.35 * s, z = 5.0, tank = metal([58, 136, 128], { deco: (q, y, W, H) => y === 4 || y === 5 ? [230, 224, 206] : null });
		M.loft('body', [oct(x, z, 0.9, 0.5), oct(x, z, 1.4, 0.95), oct(x, z, 8.2, 0.95), oct(x, z, 8.7, 0.55)], (i, r) => r === 1 ? tank : metal([58, 136, 128]), { key: 'tank' });
		M.loft('body', [oct(x, z, 0.35, 0.33), oct(x, z, 0.95, 0.33)], iron(), { key: 'valve' }); M.cap('body', oct(x, z, 0.35, 0.33), [x, 0.33, z], iron(), { key: 'vcap' });
		for (const y of [3.0, 6.3]) M.loft('body', [oct(x, z, y, 1.1), oct(x, z, y + 0.7, 1.1)], leather({}), { key: 'band' });
		// main jets: iron bells under the pack, splayed out
		const bell = [[0.6, 9.9], [0.55, 10.4], [1.05, 11.5]].map(([r, y]) => oct(0, 0, y - 9.9, r).map(p => { const t = p[1]; return [2.4 * s + p[0] + s * t * 0.18, 9.9 + t, 3.55 + p[2] + t * 0.12]; }));
		M.loft('body', bell, (i, r) => r ? dark() : iron()); for (const [d, m, o] of [[0.45, flat([24, 25, 28]), { key: 'jetoff' }], [0.2, flat([255, 178, 96], 1.1), { layer: 'jet', key: 'jet' }]]) M.cap('body', bell[2].map(p => [p[0], p[1] - d * 0.7, p[2]]), [2.4 * s + s * 0.29, 11.5 - d * 0.7 - 0.2, 3.75], m, o);
		// shoulder thrusters
		const sb = (a, y0, z0, b, y1, z1) => s < 0 ? [-b, y0, z0, -a, y1, z1] : [a, y0, z0, b, y1, z1]; M.box('body', sb(3.75, 1.1, 2.75, 4.35, 2.5, 4.1), iron()); M.box('body', sb(4.35, 0.9, 2.6, 4.65, 2.7, 4.25), { all: dark(), [s < 0 ? 'w' : 'e']: (x, y, W, H) => Math.min(x, y, W - 1 - x, H - 1 - y) ? [26, 27, 30] : [104, 108, 114] });
	}
	M.box('body', [-0.7, 1.0, 4.4, 0.7, 4.6, 4.95], dark()); M.box('body', [-0.4, 1.4, 4.85, 0.4, 2.2, 5.15], RED, { layer: 'glow', key: 'red' }); M.box('body', [-0.4, 2.6, 4.85, 0.4, 4.2, 5.1], CYAN, { layer: 'glow', key: 'cyan' });
}

// ---- arms (right arm space; mirrored for the left). wide: x -3..1, slim: x -2..1. One box, a skin sleeve
const ARM = ['WWWW', 'WWWW', 'WWWW', 'tttt', 'WWWW', 'WWWW', 'wwww', 'WWWW', 'WWWW', 'cccc', 'gggg', 'gsgs'];
for (const slim of [false, true]) for (const side of ['right', 'left']) {
	const part = side + '_arm' + (slim ? '_slim' : ''), w = slim ? 3 : 4, r = side === 'right', x0 = r ? 1 - w : -1, x1 = x0 + w, L = 0.3;
	const b = [x0 - L, -2 - L, -2 - L, x1 + L, 10 + L, 2 + L], cut = rows => rows.map(q => q.slice(0, w));
	const patch = ['WWWW', 'WnoW', 'WnnW', ...ARM.slice(3)], gadget = [...ARM.slice(0, 5), 'GyaG', 'GGGG', ...ARM.slice(7)];
	const outer = skin(r ? gadget : patch), inner = skin(ARM);
	M.box(part, b, { n: skin(cut(ARM)), s: skin(cut(ARM)), w: r ? outer : inner, e: r ? inner : outer, u: skin(cut(['wWWw', 'WWWW', 'WWWW', 'wWWw'])), d: fill('s', w, 4) });
	if (r) { lamp(part, b, 'w', 4, 12, 1, 5, CYAN, 'cyan'); lamp(part, b, 'w', 4, 12, 2, 5, AMBER, 'amber'); }
}

// ---- legs + boots (x -2..2, y 0..12). The legs stop flush at the top so they never fight the body's hem
const LEG = ['WWWW', 'WWWW', 'tttt', 'WWWW', 'WWWW', 'WWWW', 'WWWW', 'WWWW', 'WWWW', 'WWWW', 'WWWW', 'wwww'];
for (const side of ['right', 'left']) {
	const r = side === 'right', e = r ? 0 : 0.03, leg = side + '_leg', boot = side + '_boot';
	const lb = [-2.28 + e, 0, -2.28 + e, 2.28 - e, 12.28, 2.28 - e];
	const knee = LEG.map((q, i) => i === 4 ? 'WggW' : i === 5 ? 'WssW' : q), hip = (r ? ['WllW', 'WLLW'] : ['WggW', 'WsgW']).concat(LEG.slice(2));
	M.box(leg, lb, { n: skin(knee), s: skin(LEG), w: skin(r ? hip : LEG), e: skin(r ? LEG : hip), u: fill('W', 4, 4), d: fill('w', 4, 4) });
	const bb = [-2.42 + e, 7, -2.42 + e, 2.42 - e, 12.42, 2.42 - e];
	M.box(boot, bb, { n: skin(['cccc', 'WWWW', 'WWWW', 'ssss', 'GGGG']), s: skin(['cccc', 'WWWW', 'WggW', 'ssss', 'GGGG']), e: skin(['cccc', 'WWWW', 'WWWW', 'ssss', 'GrrG']), w: skin(['cccc', 'WWWW', 'WWWW', 'ssss', 'GrrG']),
		u: fill('c', 4, 4), d: skin(['GGGG', 'GkkG', 'GkkG', 'GGGG']) });
	for (const f of ['e', 'w']) for (const cx of [1, 2]) lamp(boot, bb, f, 4, 5, cx, 4, RED, 'mag');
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
