// Kharak's four weapons, drawn once: in his hands (kharak.js) and as the champions' items (items.js). Each is built along +Y, the grip at `at`.
'use strict';
const { FX, GLOW } = require('./mats.js');
const A = FX.all;
// p(x, y, z) -> model point; s = size factor; every builder gets (M, bone, at, s)
const put = (M, bone, at, s) => (c, sz, mat, o = {}) => M.b(bone, [at[0] + c[0] * s, at[1] + c[1] * s, at[2] + c[2] * s], sz.map(v => v * s), mat, o);
const edge = F => { if (F.f === 'up' || F.f === 'down') return; const W = F.w; for (let y = 0; y < F.h; y++) { for (const x of [0, 1]) F.add(x, y, 2.2 - x); for (const x of [0, 1]) F.add(W - 1 - x, y, 1.6 - x); } };
const runes = F => { if (F.w < 5 || F.h < 12 || !'north south'.includes(F.f)) return; const c = Math.floor(F.w / 2); for (let y = 2; y < F.h - 2; y++) { F.set(c, y, 1.5, 'crim'); const q = y % 8; const on = [[0], [0, 1], [0], null, [-1, 0], [0], [0, 1], null][q]; if (on) for (const d of on) if (F.in(c + d, y)) F.glow[y * F.w + c + d] = q % 3 ? GLOW.red : GLOW.hot; } };

function sword(M, bone, at, s = 1) { // a butcher's blade: broad, notched, hooked back at the tip
	const b = put(M, bone, at, s);
	b([0, 0, 0], [2, 8, 2], 'leather', { fx: FX.wrap(3) });
	b([0, -5, 0], [3.5, 3, 3.5], 'bronze', { fx: FX.rivets(2, 1) }); b([0, -7, 0], [2, 1.5, 2], 'crystal', { fx: FX.glowAll(GLOW.red) });
	b([0, 5, 0], [3.5, 2.5, 9], 'bronze', { fx: FX.rivets(3, 1) }); b([0, 5.8, -5.4], [3, 2, 3.5], 'bronze', { r: [-28, 0, 0] }); b([0, 5.8, 5.4], [3, 2, 3.5], 'bronze', { r: [28, 0, 0] });
	b([0, 13, 0], [1.5, 15, 6], 'crim', { fx: F => { edge(F); } }); b([0, 13, 0.3], [2.2, 15, 2.5], 'steel', { tone: -1, fx: F => { if ('east west'.includes(F.f)) for (let y = 2; y < F.h - 2; y++) { const c = Math.floor(F.w / 2); F.glow[y * F.w + c] = y % 5 === 4 ? null : GLOW.red; } } });
	b([0, 27, -0.6], [1.5, 15, 7.5], 'crim', { fx: A(edge, FX.dents(2)) }); b([0, 25, 0.3], [2.2, 10, 2], 'steel', { tone: -1 });
	b([0, 37, -1.6], [1.5, 8, 9], 'crim', { r: [8, 0, 0], fx: edge }); b([0, 42, -4.4], [1.4, 6, 6], 'crim', { r: [34, 0, 0], tone: 0.6, fx: edge }); b([0, 43.4, -7.4], [1.2, 4.5, 3], 'crim', { r: [58, 0, 0], tone: 1.2 });
	b([0, 17, 3.6], [1.2, 3, 2.6], 'crim', { r: [-30, 0, 0], tone: 0.6 }); b([0, 23, 3.4], [1.2, 3, 2.6], 'crim', { r: [-30, 0, 0], tone: 0.6 }); b([0, 29, 3.2], [1.2, 3, 2.6], 'crim', { r: [-30, 0, 0], tone: 0.6 });
}
function spear(M, bone, at, s = 1) {
	const b = put(M, bone, at, s);
	b([0, -2, 0], [1.8, 44, 1.8], 'leather', { tone: -0.4, fx: FX.on('north south east west', FX.fibres(4, 0.7)) });
	b([0, 0, 0], [2.4, 9, 2.4], 'cloth', { fx: FX.wrap(3) }); b([0, -24.6, 0], [2.6, 3, 2.6], 'bronze'); b([0, -27.4, 0], [1.6, 4, 1.6], 'steel', { tone: 0.6 });
	for (const y of [12, 18]) b([0, y, 0], [2.6, 1.5, 2.6], 'bronze');
	b([0, 21.5, 0], [3.4, 4, 3.4], 'bronze', { fx: FX.rivets(2, 1) });
	b([0, 28.5, 0], [1.6, 12, 5.5], 'crim', { fx: edge }); b([0, 28, 0], [2.4, 10, 1.6], 'steel', { tone: -0.8, fx: F => { if ('east west'.includes(F.f)) for (let y = 1; y < F.h - 1; y++) F.glow[y * F.w + 1] = y % 4 ? GLOW.red : null; } });
	b([0, 37, 0], [1.5, 8, 4], 'crim', { tone: 0.5, fx: edge }); b([0, 42.4, 0], [1.2, 5, 2.2], 'crim', { tone: 1.4 });
	b([0, 25.4, -4.2], [1.3, 6.5, 2.2], 'crim', { r: [-28, 0, 0], tone: 0.4 }); b([0, 25.4, 4.2], [1.3, 6.5, 2.2], 'crim', { r: [28, 0, 0], tone: 0.4 });
	b([0.8, 14.8, 1.6], [1.5, 7, 0.6], 'cloth', { r: [12, 0, 8], tone: 0.6 }); b([-0.9, 13.4, 1.6], [1.5, 9, 0.6], 'cloth', { r: [18, 0, -8] });
}
function hammer(M, bone, at, s = 1) { // a pillar's drum on a pole, bound in bronze, a crystal core showing through
	const b = put(M, bone, at, s);
	b([0, 6, 0], [2.4, 40, 2.4], 'leather', { tone: -0.2, fx: FX.on('north south east west', FX.fibres(4, 0.8)) });
	b([0, 0, 0], [3, 10, 3], 'leather', { tone: 0.6, fx: FX.wrap(3) }); b([0, -15, 0], [3.6, 3, 3.6], 'bronze', { fx: FX.rivets(2, 1) }); b([0, 14, 0], [3.4, 2, 3.4], 'bronze');
	b([0, 28, 0], [11, 11, 14], 'steel', { tone: -0.5, fx: A(FX.dents(5), F => { if ('east west'.includes(F.f)) { const cx = F.w / 2, cy = F.h / 2; for (let y = 0; y < F.h; y++) for (let x = 0; x < F.w; x++) { const d = Math.abs(x + 0.5 - cx) + Math.abs(y + 0.5 - cy); if (d < 5) F.glow[y * F.w + x] = d < 2 ? GLOW.hot : d < 4 ? GLOW.red : GLOW.redD; else if (d < 7) F.set(x, y, d < 6 ? 2 : 6, 'bronze'); } } }) });
	for (const z of [-1, 1]) { b([0, 28, z * 7.6], [13, 13, 3.5], 'crim', { tone: -0.3, fx: FX.trim(2, 'bronze') }); b([0, 28, z * 10.2], [10.5, 10.5, 3], 'crim', { tone: 0.3, fx: FX.dents(4) }); for (const x of [-3, 3]) for (const y of [-3, 3]) b([x, 28 + y, z * 12.2], [3, 3, 2], 'steel', { tone: 0.6 }); }
	b([0, 34.4, 0], [5, 3, 6], 'bronze', { fx: FX.rivets(2, 1) }); b([0, 37.4, 0], [2.5, 4, 2.5], 'steel', { tone: 0.8 });
}
function shield(M, bone, at, s = 1) { // faces -Z, held by the back. A gate's door cut round, a martian skull boss in the middle
	const b = put(M, bone, at, s);
	const R = [[0, 0, 19, 26], [0, 0, 25, 20], [0, 0, 22.5, 23]];
	R.forEach(([x, y, w, h], i) => b([x, y, -3 + i * 0.35], [w, h, 2 - i * 0.3], 'crim', { tone: -0.6 + i * 0.2, fx: A(F => { if (!'north south'.includes(F.f)) return; const cx = F.w / 2, cy = F.h / 2; for (let yy = 0; yy < F.h; yy++) for (let xx = 0; xx < F.w; xx++) { const d = Math.hypot(xx + 0.5 - cx, yy + 0.5 - cy) / 2 / s, a = Math.atan2(yy - cy, xx - cx), q = ((a / (Math.PI / 4)) % 1 + 1) % 1; if (F.f === 'south') { F.ramp[yy * F.w + xx] = 'leather'; continue; } if (d > 10.6) F.set(xx, yy, d < 11.1 ? 2.5 : 4.6 + (yy < cy ? 1.4 : 0), 'bronze'); else if (d > 6.2 && d < 6.9) F.set(xx, yy, 5.4, 'bronze'); else if (d > 6.9 && Math.abs(q - 0.5) < 0.6 / d) F.set(xx, yy, 2.2, 'crim'); } }, i === 1 ? FX.on('north', FX.dents(5)) : null) }));
	b([0, 0, -5], [9, 10, 3], 'bronze', { tone: 0.2, fx: FX.on('north', FX.map(['..............', '..kkkk..kkkk..', '..kggk..kggk..', '...kkk..kkk...', '......kk......', '......kk......', '..............', '.t.k.k..k.k.t.', '.T..........T.', '.T..........T.'], { k: [0.5, 'bronze'], g: { g: GLOW.red }, t: [6.5, 'tusk'], T: [8, 'tusk'] }, null, 4)) });
	b([0, 5.4, -5.2], [11, 2.5, 4], 'bronze', { tone: 0.8, r: [-10, 0, 0] });
	for (const [x, r] of [[-3.4, 12], [3.4, -12]]) { b([x, -5.6, -6], [1.6, 4.5, 1.6], 'tusk', { r: [-18, 0, r] }); }
	for (let i = 0; i < 8; i++) { const t = (i + 0.5) / 8 * Math.PI * 2, l = 13; b([Math.cos(t) * l, Math.sin(t) * l, -2.8], [2.2, 4.4, 2], 'steel', { r: [0, 0, -(t * 180 / Math.PI - 90)], tone: 0.4 }); }
	b([0, 0, -1], [2, 13, 1.6], 'leather', { tone: -0.5 });
}
module.exports = { sword, spear, hammer, shield };
