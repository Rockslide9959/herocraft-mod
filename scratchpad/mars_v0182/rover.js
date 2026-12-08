// v0.18.2 Mars Rover: mesh + texture. node scratchpad/mars_v0182/rover.js -> space_gear/mars_rover.json + textures/entity/mars_rover.png
// (+ look_rover.png in %TMP%). Pixels, y down with 0 = the ground, front -z. Parts drawn one by one by RoverRenderer: body, cargo, canopy, frame,
// motor, battery, wheel (round its own middle), arm (one side's suspension, mirrored), dish, helm.
'use strict';
const path = require('path');
const { Mesh, cl, hash, render, sheet, kit } = require('../space_gear_v0182/mesh.js');
const A = path.join(__dirname, '../../src/main/resources/assets/projecthero');
const M = new Mesh(1024);
const mul = (c, k) => [c[0] * k, c[1] * k, c[2] * k, ...c.slice(3)];
const ENAMEL = [226, 220, 206], IRON = [150, 154, 160], DARK = [58, 61, 68], COPPER = [200, 114, 74], TEAL = [47, 118, 112], ORANGE = [224, 116, 44], DUST = [176, 92, 54];
let seed = 1;
// painted metal. dust: red Mars dust gathers toward the bottom; rivet, deco as in the suit
function metal(c, o = {}) {
	const s = seed++, du = o.dust === undefined ? 0.5 : o.dust;
	return (x, y, W, H) => {
		const d = o.deco && o.deco(x, y, W, H); let c0 = d || c;
		let k = 0.98 + (hash(x >> 1, y >> 1, s) - 0.5) * 0.07 - 0.1 * y / H;
		if (!d) { if (y === 0) k = 1.2; else if (x === 0) k *= 1.08; if (y === H - 1 && H > 2) k *= 0.68; else if (x === W - 1 && W > 2) k *= 0.8; }
		if (o.panel && !d) { const px = x % o.panel, py = y % o.panel; if (px === 0 && x || py === 0 && y) k *= 0.76; else if (px === 1 || py === 1) k *= 1.05; if ((px === 3 || px === o.panel - 2) && (py === 3 || py === o.panel - 2)) k *= 0.7; }
		if (o.rivet && W > 8 && H > 8 && (x === 2 || x === W - 3) && (y === 2 || y === H - 3)) k *= 0.55;
		if (o.chip && hash(x >> 1, y >> 1, s + 5) > 0.965) { c0 = [120, 116, 110]; k *= 0.9; }
		const q = cl((y / H - 1 + du) * 1.5 + (hash(x >> 2, y >> 1, s + 9) - 0.5) * 0.5, 0, 0.75) * (du ? 1 : 0);
		return [0, 1, 2].map(i => (c0[i] * (1 - q) + DUST[i] * q) * k);
	};
}
const enamel = o => metal(ENAMEL, { chip: true, ...o }), iron = o => metal(IRON, o), dark = o => metal(DARK, o), copper = o => metal(COPPER, o), orange = o => metal(ORANGE, { chip: true, ...o });
const flat = (c, r = 0) => (x, y, W, H) => mul(c, 1 - r * Math.hypot((x + 0.5) / W - 0.5, (y + 0.5) / H - 0.5));
const LAMP = flat([255, 244, 204], 0.5), RED = flat([255, 72, 44], 0.5), CYAN = flat([122, 244, 236], 0.4), AMBER = flat([255, 190, 84], 0.4);
const glass = (x, y, W, H) => { const d = (x + y * 0.8) % 60, g = (d > 16 && d < 21) || (d > 24 && d < 26); return g ? [235, 250, 255, 104] : y < 2 || x < 1 || x > W - 2 ? [170, 208, 218, 90] : [140, 196, 214, 34]; };
const oct = (n, r, f) => [...Array(n)].map((_, i) => { const a = (i + 0.5) / n * Math.PI * 2; return f(Math.cos(a) * r, Math.sin(a) * r); });

// ---- the chassis
const stripe = (x, y, W, H) => y > H * 0.28 && y < H * 0.52 ? (y === Math.ceil(H * 0.28) ? mul(ORANGE, 1.15) : ORANGE) : null;
M.box('body', [-15, -17, -31, 15, -11, 33], { all: dark({ dust: 0.7 }), d: dark({ dust: 0 }) });
M.box('body', [-17, -24, -27, 17, -17, 11], { all: enamel({ rivet: true }), e: enamel({ deco: stripe }), w: enamel({ deco: stripe }), u: dark({ dust: 0.2 }) });
M.box('body', [-16, -23, 11, 16, -17, 34], { all: enamel({ rivet: true }), e: enamel({ deco: stripe }), w: enamel({ deco: stripe }), u: dark({ panel: 12, dust: 0.9 }), s: enamel({ deco: (x, y, W, H) => y > 3 && y < H - 3 && (x + y) % 8 < 4 && x > 22 && x < W - 22 ? [226, 168, 58] : null }) });
// the nose: a sloping bonnet, a bull bar, two big lamps
M.box('body', [-14, -24, -37, 14, -15, -27], { all: enamel({ rivet: true }), n: dark({ deco: (x, y, W, H) => x > 14 && x < W - 15 && y > 3 && y < H - 4 ? (y % 3 ? [34, 36, 42] : [130, 134, 138]) : null }), u: orange() }, { taper: { u: [0.86, 0.6], d: [1, 1] } });
for (const s of [-1, 1]) {
	const X = (a, b) => s < 0 ? [-b, -a] : [a, b], B = (a, y0, z0, b, y1, z1) => { const [p, q] = X(a, b); return [p, y0, z0, q, y1, z1]; };
	M.box('body', B(8, -22, -39.5, 14, -16, -35), dark({ dust: 0.3 })); M.box('body', B(8.8, -21.2, -40.1, 13.2, -16.8, -39.4), LAMP, { layer: 'glow', key: 'lamp' });
	M.box('body', B(9.5, -15, -40, 12, -9, -30), iron({ dust: 0.8 }));
	M.box('body', B(12, -20.5, 33.9, 15, -18.5, 34.7), RED, { layer: 'glow', key: 'tail' });
	// steps, side tanks (air) strapped along the hull
	M.box('body', B(16.5, -14.4, -12, 21, -13, 2), { all: iron({ dust: 0.4 }), u: iron({ deco: (x, y) => (x + y) % 4 === 0 ? [92, 96, 100] : null, dust: 0.2 }) });
	for (const z of [-11, 1]) M.box('body', B(15, -18, z - 0.7, 18.5, -13, z + 0.7), dark());
	const t0 = oct(8, 3.1, (a, b) => [s * 18.6 + a, -20.5 + b, 13]), t1 = t0.map(p => [p[0], p[1], 29]), tank = metal(TEAL, { dust: 0, deco: (x, y, W, H) => y > 3 && y < 7 ? [232, 226, 208] : null });
	M.loft('body', [t0.map(p => [p[0] * 0.2 + s * 18.6 * 0.8, p[1] * 0.2 - 20.5 * 0.8, 11.2]), t0, t1, t1.map(p => [p[0] * 0.2 + s * 18.6 * 0.8, p[1] * 0.2 - 20.5 * 0.8, 30.8])], (i, r) => r === 1 ? tank : metal(TEAL, { dust: 0 }), { key: 'tank' });
	for (const z of [16, 25]) M.loft('body', [oct(8, 3.5, (a, b) => [s * 18.6 + a, -20.5 + b, z]), oct(8, 3.5, (a, b) => [s * 18.6 + a, -20.5 + b, z + 1.6])], copper({ dust: 0 }), { key: 'band' });
	// seats
	M.box('body', B(2.6, -25.6, -4, 12.6, -23.4, 6), { all: metal([120, 78, 50], { dust: 0 }) }); M.box('body', B(2.6, -38, 4.6, 12.6, -24, 7), { all: metal([120, 78, 50], { dust: 0, deco: (x, y, W, H) => x > 2 && x < W - 3 && y > 2 && y % 7 === 0 ? [88, 56, 36] : null }) });
	M.box('body', B(4.8, -42, 5, 10.4, -38.6, 7), metal([96, 62, 42], { dust: 0 }));
}
M.box('body', [-19, -11.5, -42, 19, -8.5, -39.5], { all: iron({ dust: 0.3 }), n: iron({ deco: (x, y, W) => x < 10 || x > W - 11 ? ((x >> 2) % 2 ? [226, 168, 58] : [44, 46, 52]) : null }) });
// the dashboard: dials, screen, switches
const dash = (x, y, W, H) => { const r1 = Math.hypot(x - 9, y - 6), r2 = Math.hypot(x - 19, y - 6); if (r1 < 4.4 || r2 < 4.4) { const r = Math.min(r1, r2); return r > 3.5 ? COPPER : Math.abs(x - y * 0.6 - (r1 < 4.4 ? 5 : 16)) < 0.8 ? [196, 48, 36] : [238, 232, 214]; } if (x > 30 && x < 48 && y > 2 && y < 11) return x === 31 || x === 47 || y === 3 || y === 10 ? [30, 32, 38] : (x + y * 3) % 7 === 0 ? [112, 226, 204] : [24, 52, 54]; return null; };
M.box('body', [-15, -31, -20, 15, -24, -14], { all: dark({ dust: 0 }), s: dark({ dust: 0, deco: dash }) }, { taper: { u: [1, 0.6], d: [1, 1] } });
for (let i = 0; i < 3; i++) M.box('body', [-11.5 + i * 2.4, -25.8, -14.2, -10.1 + i * 2.4, -24.8, -13.6], [CYAN, AMBER, RED][i], { layer: 'glow', key: 'sw' + i });
M.box('body', [-16, -46.5, 8, 16, -24, 11], { all: enamel({ dust: 0.2, panel: 16 }), n: dark({ dust: 0 }) }); // bulkhead
// ---- cabin frame and glass (a bevelled bubble)
const P = { a: [[-14, -24, -27], [14, -24, -27]], b: [[-12.5, -40, -15], [12.5, -40, -15]], c: [[-12.5, -42.5, 8], [12.5, -42.5, 8]] };
const post = (a, b, w = 0.9) => M.tube('frame', [a, b], w, orange({ dust: 0 }), { sides: 4, key: 'post' });
const SB = s => ({ lf: [s * 16.4, -24, -24], lb: [s * 16.4, -24, 8], mf: [s * 16.4, -33, -18], mb: [s * 16.4, -36, 8], tf: [s * 11.5, -45, -9], tb: [s * 11.5, -46.5, 8], nf: [s * 10, -24, -28.5], nt: [s * 9, -33, -22.5] });
const L = SB(-1), R = SB(1);
for (const q of [L, R]) { post(q.lf, q.mf); post(q.mf, q.tf); post(q.nf, q.nt); post(q.nt, q.tf); post(q.mf, q.mb); post(q.tf, q.tb); post(q.mb, q.tb); post(q.lb, q.mb); post(q.lf, q.nf); post(q.nt, q.mf); const m = [q.lb[0], -24, -4], n = [q.lb[0], -34, -4], o = [q.tb[0], -45.5, -4]; post(m, n); post(n, o); }
post(L.nt, R.nt); post(L.tf, R.tf); post(L.nf, R.nf);
const G = (...p) => M.quad('canopy', p, glass, { layer: 'glass' });
G(R.nt, L.nt, L.nf, R.nf); G(R.tf, L.tf, L.nt, R.nt); G(L.nt, L.mf, L.lf, L.nf); G(R.mf, R.nt, R.nf, R.lf); G(L.tf, L.mf, L.nt, L.nt); G(R.mf, R.tf, R.nt, R.nt);
G(L.mf, L.mb, L.lb, L.lf); G(R.mb, R.mf, R.lf, R.lb); G(L.tf, L.tb, L.mb, L.mf); G(R.tb, R.tf, R.mf, R.mb); G(L.tb, L.tf, R.tf, R.tb);
// the broken canopy: shards left in the frame
const S = (...p) => M.quad('shards', p, glass, { layer: 'glass' });
S(R.nf, [2, -24, -28.5], [6, -27, -26.4], R.nt); S(L.lf, [-16.4, -24, -14], [-16.4, -29, -19], L.mf); S(R.lb, [16.4, -24, 0], [16.4, -28, 4], R.mb);
// roll lamps on the roof
M.box('frame', [-10, -48.6, -9.5, 10, -45.8, -6.5], dark({ dust: 0 })); for (const x of [-7.5, -2.5, 2.5, 7.5]) M.box('frame', [x - 1.6, -48.2, -10, x + 1.6, -46, -9.4], LAMP, { layer: 'glow', key: 'roof' });
// ---- behind the cabin: cargo, motor, battery
const crate = (b, c, o = {}) => M.box('cargo', b, { all: metal(c, { rivet: true, dust: 0.25, deco: o.d }), u: metal(c, { dust: 0.9, panel: 14 }) });
crate([-14, -33, 13, 0, -23, 24], [206, 198, 178], { d: (x, y, W, H) => (y === 8 || y === 9) ? [104, 70, 46] : Math.abs(x - W / 2) < 2 && y < 12 && y > 6 ? COPPER : null }); crate([1.5, -30, 13, 14, -23, 22], [184, 104, 58], { d: (x, y, W, H) => (x + y) % 10 < 2 ? [150, 78, 44] : null }); crate([-13, -38, 14.5, -3, -33, 22.5], [84, 122, 112]);
M.tube('cargo', [[-14, -26, 24.6], [14, -26, 24.6]], 1.9, metal([196, 190, 172], { dust: 0.2 }), { sides: 8 });
M.box('motor', [-13, -29, 26.5, 13, -23, 33.5], { all: iron({ rivet: true, dust: 0.3 }), s: iron({ deco: (x, y, W, H) => y > 2 && y < H - 2 && x > 5 && x < W - 6 ? (x % 4 < 2 ? [46, 48, 54] : [170, 174, 178]) : null }) });
for (const x of [-8, 0, 8]) M.loft('motor', [oct(8, 2.6, (a, b) => [x + a, -31.5, 30 + b]).reverse(), oct(8, 2.6, (a, b) => [x + a, -29, 30 + b]).reverse()], copper({ dust: 0 }), { key: 'coil' }), M.box('motor', [x - 1.9, -31.8, 28.1, x + 1.9, -31.4, 31.9], dark({ dust: 0.6 }));
M.box('battery', [4.5, -36, 23, 13, -29.8, 26.4], { all: dark({ rivet: true, dust: 0 }) }); M.box('battery', [5.6, -35, 22.7, 11.9, -31, 26.7], { all: flat([255, 74, 58], 0.5), u: null, d: null }, { layer: 'glow', key: 'cell' });
// ---- the dish on its mast (round its own foot), whip aerial
M.tube('dish', [[0, 0, 0], [0, -8, 0]], 0.8, iron({ dust: 0 }), { sides: 5 });
{ const c = (r, z) => oct(10, r, (a, b) => [a, -10 + b, z]).reverse(); M.loft('dish', [c(6, -3.4), c(4, -1.2), c(1.2, 0)], enamel({ dust: 0 }), { key: 'dsh' }); M.loft('dish', [c(1.2, 0.4), c(4, -0.7), c(6.2, -3.3)], iron({ dust: 0 }), { key: 'dsb' }); M.tube('dish', [[0, -10, 0], [0, -10, -5]], 0.5, copper({ dust: 0 }), { sides: 4 }); M.box('dish', [-0.9, -10.9, -5.8, 0.9, -9.1, -4.6], RED, { layer: 'glow', key: 'red' }); }
M.tube('cargo', [[13, -23, 12.4], [13.4, -46, 13.4], [14.6, -62, 15.4]], i => [0.6, 0.45, 0.3][i], dark({ dust: 0 }), { sides: 4 }); M.box('cargo', [13.6, -64, 14.6, 15.6, -62, 16.6], RED, { layer: 'glow', key: 'red' });
// ---- helm (round its hub, facing +z)
{ const c = oct(8, 3, (a, b) => [a, b, 0]); for (let i = 0; i < 8; i++) M.tube('helm', [c[i], c[(i + 1) % 8]], 0.45, dark({ dust: 0 }), { sides: 4, key: 'rim' }); M.tube('helm', [[-3, 0, 0], [3, 0, 0]], 0.4, copper({ dust: 0 }), { sides: 4 }); M.tube('helm', [[0, 0, 0], [0, 1.6, -5]], 0.6, iron({ dust: 0 }), { sides: 4 }); }
// ---- a wheel: woven metal tyre with cleats, copper spokes. x out
{
	const N = 14, R0 = 9.6, W = 4.2, ring = (r, x) => oct(N, r, (a, b) => [x, a, b]);
	const tread = (x, y, W, H) => { const k = (x + y) % 4 === 0 || (x - y + 64) % 4 === 0 ? 1.15 : 0.72; const q = hash(x, y, 3) > 0.55 ? 0.45 : 0.15; return [0, 1, 2].map(i => ([112, 114, 120][i] * k) * (1 - q) + DUST[i] * q); };
	M.loft('wheel', [ring(R0 - 1.2, -W), ring(R0, -W + 1), ring(R0, W - 1), ring(R0 - 1.2, W)], (i, r) => r === 1 ? tread : metal([92, 94, 100], { dust: 0 }), { key: 'tyre' });
	M.loft('wheel', [ring(R0 - 1.2, W), ring(R0 - 3, W - 1)], iron({ dust: 0 }), { key: 'rimo' }); M.loft('wheel', [ring(R0 - 3, -W + 1), ring(R0 - 1.2, -W)], iron({ dust: 0 }), { key: 'rimi' });
	M.loft('wheel', [ring(R0 - 3, W - 1), ring(R0 - 3, -W + 1)], dark({ dust: 0 }), { key: 'in' });
	for (let i = 0; i < N; i++) { const a = i / N * Math.PI * 2, d = a * 180 / Math.PI; M.box('wheel', [-W + 0.4, -R0 - 0.7, -0.8, W - 0.4, -R0 + 0.4, 0.8], iron({ dust: 0 }), { rot: [d, 0, 0], piv: [0, 0, 0], key: 'cleat' }); }
	for (let i = 0; i < 7; i++) M.box('wheel', [1.2, -R0 + 2.4, -0.9, 2.4, -1.5, 0.9], copper({ dust: 0 }), { rot: [i / 7 * 360, 0, 0], piv: [0, 0, 0], key: 'spoke' });
	M.loft('wheel', [ring(2.6, 3.6), ring(3.2, 1), ring(3.2, -W)].map(r => r.filter((_, i) => i % 2 === 0)), orange({ dust: 0 }), { key: 'hub' }); M.cap('wheel', ring(2.6, 3.6).filter((_, i) => i < 14 && i % 2 === 0).concat([ring(2.6, 3.6)[0]]).slice(0, 8), [4.2, 0, 0], iron({ dust: 0 }), { key: 'cap' });
}
// ---- one side's rocker-bogie: front wheel z -30, middle 2, back 30; pivot at (0, -14, -6)
{
	const t = (a, b, w = 1.5, m = enamel({ dust: 0.4 })) => M.tube('arm', [a, b], w, m, { sides: 4 });
	t([0, -15, -6], [0, -19, -22]); t([0, -19, -22], [0, -17, -30]); t([0, -17, -30], [0, -9.6, -30], 1.2, iron()); t([0, -15, -6], [0, -17, 16]); t([0, -17, 16], [0, -15, 4]); t([0, -15, 4], [0, -9.6, 2], 1.2, iron()); t([0, -17, 16], [0, -15, 28]); t([0, -15, 28], [0, -9.6, 30], 1.2, iron());
	for (const p of [[0, -15, -6], [0, -17, 16]]) M.box('arm', [-2.2, p[1] - 2.2, p[2] - 2.2, 2.2, p[1] + 2.2, p[2] + 2.2], copper({ dust: 0, rivet: true }), { key: 'joint' });
}
M.save(path.join(A, 'textures/entity/mars_rover.png'), path.join(A, 'space_gear/mars_rover.json'));

// ---- judge
const T = { w: 1024, h: 1024, px: M.px }, part = n => M.quads.filter(q => q.part === n), at = (x, y, z, f = 1, t = 0) => p => { const c = Math.cos(t), s = Math.sin(t); return [(f * p[0]) + x, p[1] * c - p[2] * s + y, p[1] * s + p[2] * c + z]; };
const spin = (x, z, t) => p => { const s = x < 0 ? -1 : 1, q = at(0, 0, 0, 1, t)(p); return [s * q[0] + x, q[1] - 9.6, s * q[2] + z]; };
function parts(wreck) {
	const o = ['body', 'frame', 'cargo', wreck ? 'shards' : 'canopy', ...(wreck ? [] : ['motor', 'battery'])].map(n => ({ tex: T, quads: part(n) }));
	for (const x of [-21.5, 21.5]) { o.push({ tex: T, quads: part('arm'), m: at(x * 0.83, 0, 0) }); for (const z of [-30, 2, 30]) if (!(wreck && (x < 0 ? z === -30 : z === 2))) o.push({ tex: T, quads: part('wheel'), m: spin(x, z, z) }); }
	o.push({ tex: T, quads: part('dish'), m: at(-8, -46.5, 9.5) }, { tex: T, quads: part('helm'), m: at(-7.6, -31, -10) });
	return o;
}
module.exports = { M, parts };
if (require.main === module) sheet(path.join(process.env.TMP, 'look_rover.png'), [[32, 18], [-145, 22], [90, 6], [0, 4], [-40, 30, 1], [180, 20]].map(([y, p, w]) => render(parts(w), 640, 480, y, p, 7.2, 0, -24, [150, 92, 64])), 3);
