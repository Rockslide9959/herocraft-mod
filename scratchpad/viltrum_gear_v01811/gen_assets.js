// v0.18.11 Viltrumite gear: armour layers (128x192, on a 64x96 UV), item icons, 3D weapon models + textures, boss trophies (busts cut from
// the bosses' own skins). Node only.   node scratchpad/viltrum_gear_v01811/gen_assets.js [root of the assets, default this repo]
const fs = require('fs'), path = require('path'), PNG = require('../pnglib.js');
const repo = path.join(__dirname, '../..'), root = process.argv[2] || repo;
const A = path.join(root, 'src/main/resources/assets/projecthero'), SK = path.join(repo, 'src/main/resources/assets/projecthero/textures/entity/viltrumite');
const put = (f, d) => { fs.mkdirSync(path.dirname(f), { recursive: true }); fs.writeFileSync(f, d); };
const json = (rel, o) => put(path.join(A, rel), JSON.stringify(o, null, 2) + '\n');
let seed = 1811; const rnd = () => (seed = (seed * 1103515245 + 12345) & 0x7fffffff) / 0x7fffffff;
const cl = v => Math.max(0, Math.min(255, Math.round(v)));
class Tex {
	constructor(w, h) { this.w = w; this.h = h; this.px = Buffer.alloc(w * h * 4); }
	set(x, y, c, a = 255) { if (x < 0 || y < 0 || x >= this.w || y >= this.h) return; const i = (y * this.w + x) * 4; this.px[i] = cl(c[0]); this.px[i + 1] = cl(c[1]); this.px[i + 2] = cl(c[2]); this.px[i + 3] = a; }
	save(rel) { const f = path.join(A, 'textures', rel + '.png'); fs.mkdirSync(path.dirname(f), { recursive: true }); PNG.write(f, this.w, this.h, this.px); }
}
const M = { plate: [212, 218, 216], grey: [128, 136, 140], dark: [46, 51, 58], suit: [66, 72, 80], red: [168, 26, 34], glow: [255, 70, 62], gold: [218, 170, 66], blade: [226, 233, 236], cloth: [122, 16, 26], braid: [70, 82, 104], none: null };
const f = (c, k) => c.map(v => v * k);
/** A bevelled plate: soft gradient down, brushed noise, lit top/left edge, dark bottom/right edge. */
function plate(t, x, y, w, h, m, o = {}) {
	const c = M[m]; if (!c) return;
	for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) {
		let k = 1.04 - 0.16 * (j / Math.max(1, h - 1)) + (rnd() - 0.5) * (m === 'suit' || m === 'cloth' || m === 'braid' ? 0.14 : 0.05);
		if (!o.flat && w > 2 && h > 2) { if (j === 0 || i === 0) k *= 1.13; if (j === h - 1 || i === w - 1) k *= 0.66; }
		t.set(x + i, y + j, f(c, k));
	}
	if (o.rivets && w > 5 && h > 5) for (const [a, b] of [[1, 1], [w - 2, 1], [1, h - 2], [w - 2, h - 2]]) t.set(x + a, y + b, f(M.dark, 1.3));
}
// ---------------------------------------------------------------- armour (density 2: every UV unit is 2 px)
const S = 2;
const faces = (u, v, w, h, d) => ({ right: [u, v + d, d, h], front: [u + d, v + d, w, h], left: [u + d + w, v + d, d, h], back: [u + 2 * d + w, v + d, w, h], top: [u + d, v, w, d], bottom: [u + d + w, v, w, d] });
const P = (t, r, m, o = {}, dx = 0, dy = 0, w = r[2], h = r[3]) => plate(t, Math.round((r[0] + dx) * S), Math.round((r[1] + dy) * S), Math.round(w * S), Math.round(h * S), m, o);
const all = (t, box, m, o) => { for (const k in box) P(t, box[k], m, o); };
const line = (t, r, x, y, w, h, c) => { for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) t.set(r[0] * S + x + i, r[1] * S + y + j, f(c, 0.94 + rnd() * 0.12)); };
function armour(name, regent) {
	const main = 'plate', trim = regent ? 'gold' : 'grey', acc = M.red, t = new Tex(128, 192), n = new Tex(128, 192);
	// helmet: an open-faced war helm (the face stays the player's own)
	const hd = faces(0, 0, 8, 8, 8);
	P(t, hd.top, main); line(t, hd.top, 7, 0, 2, 16, acc);
	for (const k of ['right', 'left']) { P(t, hd[k], main, { rivets: true }); P(t, hd[k], trim, {}, 0, 2.5, 8, 1.5); P(t, hd[k], 'dark', {}, 2.5, 4.5, 3, 2.5); }
	P(t, hd.back, main, { rivets: true }); P(t, hd.back, trim, {}, 0, 2.5, 8, 1.5); line(t, hd.back, 7, 0, 2, 16, acc);
	P(t, hd.front, trim, {}, 0, 0, 8, 2); line(t, hd.front, 7, 0, 2, 5, acc); P(t, hd.front, main, {}, 0, 2, 1.5, 5.5); P(t, hd.front, main, {}, 6.5, 2, 1.5, 5.5);
	// cuirass
	const b = faces(16, 16, 8, 12, 4);
	for (const k of ['front', 'back']) {
		P(t, b[k], 'suit', { flat: true }); P(t, b[k], main, {}, 0, 0, 4, 5.5); P(t, b[k], main, {}, 4, 0, 4, 5.5);
		P(t, b[k], trim, {}, 0, 5.5, 8, 1); P(t, b[k], 'grey', {}, 1, 6.5, 6, 1.5); P(t, b[k], 'grey', {}, 1.5, 8, 5, 1.5); P(t, b[k], 'dark', {}, 0, 10, 8, 2); P(t, b[k], regent ? 'gold' : 'red', {}, 3, 10, 2, 2);
	}
	for (const k of ['right', 'left']) { P(t, b[k], 'suit', { flat: true }); P(t, b[k], main, {}, 0, 0, 4, 4); P(t, b[k], 'grey', {}, 0, 5.5, 4, 1); P(t, b[k], 'dark', {}, 0, 10, 4, 2); }
	P(t, b.top, main); P(t, b.bottom, 'dark');
	const a = faces(40, 16, 4, 12, 4);
	for (const k of ['right', 'front', 'left', 'back']) { P(t, a[k], 'suit', { flat: true }); P(t, a[k], main, {}, 0, 0, 4, 4); P(t, a[k], main, {}, 0, 7, 4, 4.5); line(t, a[k], 3, 15, 2, 7, acc); P(t, a[k], trim, {}, 0, 11, 4, 1); }
	P(t, a.top, main); P(t, a.bottom, 'dark');
	// boots on the outer sheet, leggings on the inner one
	const l = faces(0, 16, 4, 12, 4);
	for (const k of ['right', 'front', 'left', 'back']) {
		P(t, l[k], main, {}, 0, 6.5, 4, 4); P(t, l[k], trim, {}, 0, 6, 4, 1); P(t, l[k], 'dark', {}, 0, 10.5, 4, 1.5);
		P(n, l[k], 'suit', { flat: true }); P(n, l[k], main, {}, 0.5, 1, 3, 4); P(n, l[k], 'grey', {}, 0.5, 5.5, 3, 2); line(n, l[k], 3, 3, 2, 5, acc);
	}
	P(t, l.bottom, 'dark'); all(n, { a: b.right, b: b.front, c: b.left, d: b.back }, 'dark');
	for (const k of ['right', 'front', 'left', 'back']) for (let j = 0; j < 14; j++) for (let i = 0; i < b[k][2] * 2; i++) n.set(b[k][0] * 2 + i, b[k][1] * 2 + j, [0, 0, 0], 0); // only the belt
	P(n, b.front, regent ? 'gold' : 'red', {}, 3, 7.5, 2, 2.5);
	// the raised parts: pauldrons, lames, gorget, emblem, back plate, shins, bracers, crest
	const pa = faces(0, 32, 5, 4, 6); all(t, pa, main, { rivets: true }); for (const k of ['right', 'front', 'left', 'back']) { P(t, pa[k], trim, {}, 0, 3, pa[k][2], 1); } line(t, pa.top, 4, 0, 2, 12, acc);
	const la = faces(0, 42, 4, 2, 6); all(t, la, 'grey');
	const go = faces(22, 32, 10, 2, 6); all(t, go, trim); all(t, { a: go.top }, 'dark');
	const em = faces(22, 40, 6, 5, 1); all(t, em, main); for (let i = 0; i < 5; i++) { for (const q of [1 + i, 10 - i]) { line(t, em.front, q, 1 + i, 1, 3, acc); } } // the V
	const bk = faces(36, 40, 6, 8, 1); all(t, bk, main); line(t, bk.back, 5, 1, 2, 14, acc);
	const sh = faces(22, 46, 4, 5, 1); all(t, sh, trim); line(t, sh.front, 3, 1, 2, 7, acc);
	const br = faces(0, 50, 5, 3, 5); all(t, br, main); for (const k of ['right', 'front', 'left', 'back']) line(t, br[k], 0, 2, br[k][2] * 2, 1, acc);
	const cr = faces(44, 50, 1, 2, 8); all(t, cr, 'red');
	const ta = faces(0, 32, 4, 5, 1); all(n, ta, main); P(n, ta.front, trim, {}, 0, 4, 4, 1);
	if (regent) { const ca = faces(0, 64, 10, 16, 1); all(t, ca, 'cloth', { flat: true }); for (const k of ['front', 'back']) { for (let i = 1; i < 10; i += 3) for (let j = 0; j < 32; j++) for (let q = 0; q < 2; q++) t.set(ca[k][0] * 2 + i * 2 + q, ca[k][1] * 2 + j, f(M.cloth, 0.72)); P(t, ca[k], 'gold', {}, 0, 15, 10, 1); } }
	t.save('models/armor/' + name + '_outer'); if (!regent) n.save('models/armor/' + name + '_inner');
}
armour('viltrumite', false); armour('regent', true);
// ---------------------------------------------------------------- armour icons
const C = { o: [24, 27, 32], W: [246, 250, 248], P: [212, 218, 216], G: [168, 176, 178], g: [122, 130, 134], d: [58, 64, 72], R: [196, 34, 40], r: [128, 20, 28], Y: [244, 206, 96], y: [186, 134, 44], C: [140, 20, 30], c: [94, 12, 20] };
const ICON = {
	viltrumite_helmet: ['................', '......oooo......', '....ooRRRRoo....', '...oWWPRRPGGo...', '..oWPPPRRPPGGo..', '..oWPPPRRPPGGo..', '..ogggggggggdo..', '..oPPgddddgPGo..', '..oPPo....oPGo..', '..oPPo....oPGo..', '..oPGo....oGGo..', '..oGgo....oggo..', '...oo......oo...', '................', '................', '................'],
	viltrumite_chestplate: ['................', '.oooo.oooo.oooo.', 'oWWPGogddgoWPGgo', 'oWPPRGoddoGRPGgo', 'oggggWPooPWggggo', '.oggoWRPPRGoggo.', '..oooPPRRPGooo..', '....oWPPPPGo....', '....oggggggo....', '....odGPPGdo....', '....odGPPGdo....', '....oddGGddo....', '....odrRRrdo....', '.....oooooo.....', '................', '................'],
	viltrumite_leggings: ['................', '...oooooooooo...', '...oddrRRrddo...', '...oWPGddWPGo...', '...oWPGddWPGo...', '...oWRGooWRGo...', '...oGRgooGRgo...', '...oddo..oddo...', '...oGgo..oGgo...', '...oGgo..oGgo...', '...oddo..oddo...', '...oddo..oddo...', '...oddo..oddo...', '....oo....oo....', '................', '................'],
	viltrumite_boots: ['................', '................', '................', '................', '...oooo..oooo...', '...oggo..oggo...', '...oWRo..oWRo...', '...oPRo..oPRo...', '...oPRo..oPRo...', '..ooPGo..oPGoo..', '.oWPPGo..oPPPGo.', '.oPPGgo..oPPGgo.', '.oddddo..oddddo.', '..oooo....oooo..', '................', '................'],
	regent_cuirass: ['................', '.oooo.oooo.oooo.', 'oWWPYoyddyoWPYyo', 'oWPPRYoddoYRPYyo', 'oyyyyWPooPWyyyyo', '.oyyoWRPPRYoyyo.', '.oCooPPRRPYooCo.', '.oCCoWPPPPGoCco.', '.oCCoyyYYyyoCco.', '.oCCodGPPGdoCco.', '.oCCodGPPGdoCco.', '.oCCoddGGddoCco.', '.oCcodyYYydocco.', '.oCcooooooooCco.', '.oyyyyyyyyyyyyo.', '..oooooooooooo..'],
};
for (const k in ICON) { const t = new Tex(16, 16); ICON[k].forEach((r, y) => [...r].forEach((c, x) => C[c] && t.set(x, y, C[c]))); t.save('item/' + k); json('models/item/' + k + '.json', { parent: 'minecraft:item/generated', textures: { layer0: 'projecthero:item/' + k } }); }
// ---------------------------------------------------------------- 3D weapons: boxes [x0,y0,z0,x1,y1,z1,material,{rot}] with their own patch of a 128 px sheet
function weapon(name, boxes, display) {
	const T = 128, t = new Tex(T, T), els = []; let cx = 0, cy = 0, row = 0;
	const alloc = (w, h) => { if (cx + w > T) { cx = 0; cy += row; row = 0; } if (cy + h > T) throw new Error(name + ' sheet full'); const r = [cx, cy, w, h]; cx += w; row = Math.max(row, h); return r; };
	for (const [x0, y0, z0, x1, y1, z1, m, o = {}] of boxes) {
		const w = x1 - x0, h = y1 - y0, d = z1 - z0, px = v => Math.max(1, Math.min(96, Math.round(v * 2))), fc = {};
		const pat = (a, b) => { const r = alloc(px(a), px(b)); plate(t, ...r, m, { rivets: o.rivets }); return { uv: [r[0], r[1], r[0] + r[2], r[1] + r[3]].map(v => v * 16 / T), texture: '#t' }; };
		const n = pat(w, h), e = pat(d, h), u = pat(w, d); fc.north = n; fc.south = n; fc.east = e; fc.west = e; fc.up = u; fc.down = u;
		const el = { from: [x0, y0, z0], to: [x1, y1, z1], faces: fc }; if (o.rot) el.rotation = o.rot; if (m === 'glow') { el.shade = false; } els.push(el);
	}
	t.save('item/' + name);
	json('models/item/' + name + '.json', { textures: { t: 'projecthero:item/' + name, particle: 'projecthero:item/' + name }, gui_light: 'side', elements: els, display });
}
const mir = r => [r[0], -r[1], -r[2]];
function hold(third, tt, ts, first, ft, fs_, gui, gt, gs) {
	return { thirdperson_righthand: { rotation: third, translation: tt, scale: [ts, ts, ts] }, thirdperson_lefthand: { rotation: third, translation: tt, scale: [ts, ts, ts] }, firstperson_righthand: { rotation: first, translation: ft, scale: [fs_, fs_, fs_] }, firstperson_lefthand: { rotation: mir(first), translation: ft, scale: [fs_, fs_, fs_] },
		gui: { rotation: gui, translation: gt, scale: [gs, gs, gs] }, ground: { rotation: [0, 0, 0], translation: [0, 2, 0], scale: [0.5, 0.5, 0.5] }, fixed: { rotation: [0, 180, gui[2] ? 45 : 0], translation: [0, 0, 0], scale: [gs, gs, gs] } };
}
const L = { angle: 22.5, axis: 'z', origin: [8, 6, 8] }, R = { angle: -22.5, axis: 'z', origin: [8, 6, 8] };
weapon('viltrumite_war_blade', [
	[7, -4.5, 7, 9, -3, 9, 'grey'], [7.3, -3, 7.3, 8.7, 4, 8.7, 'dark'], [7.15, -2, 7.15, 8.85, -1.4, 8.85, 'red'], [7.15, 0.2, 7.15, 8.85, 0.8, 8.85, 'red'], [7.15, 2.4, 7.15, 8.85, 3, 8.85, 'red'],
	[4.6, 4, 6.8, 11.4, 5.6, 9.2, 'grey', { rivets: true }], [10.6, 4.4, 7, 12, 8, 9, 'grey'], [4, 4.4, 7, 5.2, 6.6, 9, 'grey'],
	[5.6, 5.6, 7.4, 9, 20, 8.6, 'plate'], [9, 5.8, 7.75, 10.6, 21.5, 8.25, 'blade'], [5, 8, 7.6, 5.6, 17, 8.4, 'grey'], [6.6, 20, 7.5, 9.6, 23, 8.5, 'plate'], [9.4, 21.5, 7.75, 10.4, 24, 8.25, 'blade'], [7.8, 23, 7.6, 9.8, 25.5, 8.4, 'blade'], [9, 25.5, 7.75, 10, 27.4, 8.25, 'blade'],
	[6.9, 6.6, 7.3, 7.5, 18.5, 8.7, 'glow'],
], hold([20, 90, 0], [0, 4.5, 0.6], 0.85, [-18, 80, 0], [1.1, 3.6, 0.6], 0.62, [0, 0, -45], [-2.2, -2.2, 0], 0.6));
weapon('viltrumite_spear', [
	[7.4, -14, 7.4, 8.6, 18, 8.6, 'dark'], [7.6, -16, 7.6, 8.4, -14, 8.4, 'blade'], [7.1, -13.6, 7.1, 8.9, -12, 8.9, 'grey'], [7.2, -1, 7.2, 8.8, 5, 8.8, 'red'], [7.1, 5, 7.1, 8.9, 5.8, 8.9, 'grey'], [7.1, -1.8, 7.1, 8.9, -1, 8.9, 'grey'],
	[6.8, 16.6, 6.8, 9.2, 18.6, 9.2, 'plate', { rivets: true }], [6.2, 18.6, 7.4, 9.8, 24, 8.6, 'plate'], [5.6, 19, 7.75, 10.4, 23.4, 8.25, 'blade'], [6.8, 24, 7.6, 9.2, 28, 8.4, 'blade'], [7.4, 28, 7.75, 8.6, 31.5, 8.25, 'blade'], [7.7, 18.8, 7.2, 8.3, 25.5, 8.8, 'glow'],
	[4.6, 17, 7.6, 5.8, 22, 8.4, 'grey', { rot: { angle: 22.5, axis: 'z', origin: [5.2, 17, 8] } }], [10.2, 17, 7.6, 11.4, 22, 8.4, 'grey', { rot: { angle: -22.5, axis: 'z', origin: [10.8, 17, 8] } }], [5.4, 16.4, 7.5, 10.6, 17.6, 8.5, 'grey'],
], hold([12, 90, 0], [0, 4.6, 0.6], 1.0, [-22, 80, 0], [1.1, 3.2, 0], 0.7, [0, 0, -45], [0, 0, 0], 0.47));
// gauntlets sit round the fist: +x/-x across the arm, z 7.4 is the knuckle end and grows up the arm, +y is the front of a hanging arm
const gaunt = (a, b, c, gl) => [
	[5.5, 3.5, 7.2, 10.5, 8.5, 11, a, { rivets: true }], [5.2, 8.1, 7, 10.8, 9.3, 9.4, b], [5.3, 3.4, 6.4, 6.5, 8.7, 7.4, b], [6.7, 3.4, 6.4, 7.9, 8.7, 7.4, b], [8.1, 3.4, 6.4, 9.3, 8.7, 7.4, b], [9.5, 3.4, 6.4, 10.7, 8.7, 7.4, b],
	[5.3, 3.3, 11, 10.7, 8.7, 11.8, c], [5, 3, 11.8, 11, 9, 14.4, a, { rivets: true }], [4.8, 2.8, 14.4, 11.2, 9.2, 15.4, b], [7.2, 8.8, 9.6, 8.8, 9.5, 14.2, gl], [4.4, 5, 12, 5.2, 7, 17, b], [10.8, 5, 12, 11.6, 7, 17, b],
];
const gd = hold([0, 0, 0], [0, 0, 0], 1.0, [12, 4, 0], [0, 2.5, -1], 0.95, [30, 135, 0], [0, 0, 0], 1.15);
weapon('viltrumite_gauntlet', gaunt('plate', 'grey', 'red', 'glow'), gd);
weapon('conquests_gauntlet', gaunt('dark', 'gold', 'grey', 'glow').concat([[5.4, 9.2, 7.2, 6.4, 11, 8.4, 'blade'], [7.5, 9.2, 7.2, 8.5, 11.6, 8.4, 'blade'], [9.6, 9.2, 7.2, 10.6, 11, 8.4, 'blade']]), gd);
const braid = [[7.2, -4, 7.2, 8.8, 4, 8.8, 'dark'], [6.9, -4.8, 6.9, 9.1, -3.8, 9.1, 'grey'], [6.8, 3.8, 6.8, 9.2, 5, 9.2, 'grey']];
for (let i = 0; i < 9; i++) { const y = 5 + i * 1.75, x = 8 + Math.sin(i * 0.55) * 1.1, r = 1.35 - i * 0.05; braid.push([x - r, y, 8 - r * 0.8, x + r, y + 2, 8 + r * 0.8, 'braid', { rot: { angle: i % 2 ? 22.5 : -22.5, axis: 'z', origin: [x, y + 1, 8] } }]); }
braid.push([6.2, 20.6, 7, 8.4, 22, 9, 'dark'], [5.6, 22, 7.6, 9, 27, 8.4, 'blade'], [5, 22.6, 7.8, 9.6, 26.4, 8.2, 'blade'], [6.4, 27, 7.75, 8.2, 31, 8.25, 'blade'], [7, 22.2, 7.4, 7.6, 27.5, 8.6, 'grey']);
weapon('thulas_braid_blade', braid, hold([18, 90, 0], [0, 4.5, 0.6], 0.9, [-20, 80, 0], [1.1, 3.4, 0.4], 0.65, [0, 0, -45], [-2.4, -2.4, 0], 0.52));
// ---------------------------------------------------------------- trophies: a bust on a hull plinth, cut from the boss's own skin
const u4 = r => r.map(v => v / 4);
function skinBox(from, to, u, v, w, h, d, crop) { // the front of the skin faces north
	const q = crop || h; return { from, to, faces: { north: { uv: u4([u + d, v + d, u + d + w, v + d + q]), texture: '#s' }, south: { uv: u4([u + 2 * d + w, v + d, u + 2 * d + 2 * w, v + d + q]), texture: '#s' }, east: { uv: u4([u, v + d, u + d, v + d + q]), texture: '#s' }, west: { uv: u4([u + d + w, v + d, u + 2 * d + w, v + d + q]), texture: '#s' }, up: { uv: u4([u + d + w, v + d, u + d, v]), texture: '#s' }, down: { uv: u4([u + d + w, v, u + d + 2 * w, v + d]), texture: '#s' } } }; }
const el = (from, to) => { const fc = {}; for (const k of ['north', 'south', 'east', 'west', 'up', 'down']) fc[k] = { uv: [0, 0, 16, 16], texture: '#h' }; return { from, to, faces: fc }; };
json('models/block/viltrum_trophy.json', { parent: 'minecraft:block/block', render_type: 'minecraft:cutout', textures: { h: 'projecthero:block/viltrumite_hull', particle: 'projecthero:block/viltrumite_hull' }, elements: [
	el([2, 0, 2], [14, 1.5, 14]), el([5, 1.5, 5], [11, 3, 11]), skinBox([4, 3, 6], [12, 7, 10], 16, 16, 8, 12, 4, 4), skinBox([4, 7, 4], [12, 15, 12], 0, 0, 8, 8, 8), skinBox([3.6, 6.6, 3.6], [12.4, 15.4, 12.4], 32, 0, 8, 8, 8)] });
for (const id of ['scout', 'anissa', 'lucan', 'vidor', 'kregg', 'thula', 'conquest', 'thragg']) {
	const s = PNG.read(path.join(SK, id + '.png')), t = new Tex(s.W, s.H); s.px.copy(t.px); for (let i = 3; i < t.px.length; i += 4) t.px[i] = t.px[i] > 60 ? 255 : 0;
	const n = id + '_trophy'; t.save('block/viltrum_trophy/' + id);
	json('models/block/' + n + '.json', { parent: 'projecthero:block/viltrum_trophy', textures: { s: 'projecthero:block/viltrum_trophy/' + id } });
	json('models/item/' + n + '.json', { parent: 'projecthero:block/' + n, display: { gui: { rotation: [15, 205, 0], translation: [0, 0, 0], scale: [0.85, 0.85, 0.85] } } });
	json('blockstates/' + n + '.json', { variants: Object.fromEntries([['north', 0], ['east', 90], ['south', 180], ['west', 270]].map(([d, y]) => ['facing=' + d, y ? { model: 'projecthero:block/' + n, y } : { model: 'projecthero:block/' + n }])) });
}
console.log('assets done');
