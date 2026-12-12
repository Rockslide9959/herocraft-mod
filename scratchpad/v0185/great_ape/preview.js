'use strict';
const path = require('path'); const L = require('./lib.js'); const { build } = require('./ape.js'); const { shader } = require('./paint.js');
const out = process.argv[2], what = process.argv[3] || 'quick';
function make(pal) { const M = build(); M.paint(shader(pal)); return M; }
// a plain Steve-sized dummy for scale
function dummy() { const M = new L.Model('player', { D: 1, TW: 128 }); M.bone('root', null, [0, 0, 0]); const X = (x, y, z, w, h, d, m) => M.box('root', x, y, z, x + w, y + h, z + d, m);
	X(-4, 0, -2, 4, 12, 4, 'leg'); X(0, 0, -2, 4, 12, 4, 'leg'); X(-4, 12, -2, 8, 12, 4, 'shirt'); X(-8, 12, -2, 4, 12, 4, 'arm'); X(4, 12, -2, 4, 12, 4, 'arm'); X(-4, 24, -4, 8, 8, 8, 'head');
	M.setHeight(1.8); M.paint((c, f, s, t, p, I) => { const C = { leg: [58, 52, 140], shirt: [0, 150, 150], arm: t < 0.35 ? [0, 140, 140] : [178, 126, 100], head: t < 0.3 || f === 'up' || f === 'south' ? [60, 38, 22] : [186, 134, 106] }; let k = C[c.paint]; if (c.paint === 'head' && f === 'north' && I.j === 4 && [1, 2, 5, 6].includes(I.i)) k = [2, 5].includes(I.i) ? [70, 60, 160] : [245, 245, 245]; return [k]; }); return M; }
const brown = make('brown'), gold = make('gold'), P = dummy();
const hb = c => c.bone === 'gold_mane', hg = () => false;
const it = (M, hide, pose, o = {}) => Object.assign({ model: M, hide, pose, floorR: 2.6 }, o);
console.log('cubes', brown.cubes().length, 'tex', brown.TW, brown.TH, 'height px', brown.restHeightPx);
const BG = { top: [112, 120, 136], bottom: [70, 76, 88] };
if (what === 'quick') L.sheet(path.join(out, 'quick.png'), 'GREAT APE', '', [
	{ label: 'front', cam: { yaw: 0, pitch: 6 }, items: [it(brown, hb)] }, { label: '3/4', cam: { yaw: 38, pitch: 10 }, items: [it(brown, hb)] },
	{ label: 'side', cam: { yaw: 90, pitch: 4 }, items: [it(brown, hb)] }, { label: 'gold', cam: { yaw: 38, pitch: 10 }, items: [it(gold, hg)] }], { panelH: 900, minW: 1800, maxW: 2600, bg: BG, ss: 2, bloom: 0.35 });
module.exports = { brown, gold, P, it, hb, hg, BG };
if (what === 'close') {
	const only = (re, h) => c => h(c) || !re.test(c.bone); const R = /head|jaw|ear|neck|gold_mane|chest/;
	L.sheet(path.join(out, 'close.png'), 'CLOSE', '', [
		{ label: 'brown', cam: { yaw: 30, pitch: 4 }, items: [it(brown, only(R, hb))] }, { label: 'gold', cam: { yaw: 30, pitch: 4 }, items: [it(gold, only(R, hg))] }, { label: 'back', cam: { yaw: 150, pitch: 8 }, items: [it(brown, hb)] }, { label: 'gold back', cam: { yaw: 205, pitch: 8 }, items: [it(gold, hg)] }], { panelH: 1000, minW: 1800, maxW: 2900, bg: BG, ss: 2, bloom: 0.3 });
}

if (what === 'approve') {
	const S = 96 / brown.restHeightPx / 16, o = { scale: S }, pl = { model: P, pos: [-3.6, 0, -1.2], floorR: 1 };
	for (const [n, title, M, h] of [['great_ape', 'GREAT APE', brown, hb], ['golden_great_ape', 'GOLDEN GREAT APE', gold, hg]])
		L.sheet(path.join(out, n + '_model.png'), title, '6 blocks tall - standing pose', [
			{ label: 'front', cam: { yaw: 0, pitch: 4 }, items: [it(M, h, {}, o)] }, { label: 'side', cam: { yaw: 90, pitch: 4 }, items: [it(M, h, {}, o)] },
			{ label: 'back', cam: { yaw: 180, pitch: 6 }, items: [it(M, h, {}, o)] }, { label: 'next to a player', cam: { yaw: 32, pitch: 7 }, items: [it(M, h, {}, o), pl] }],
			{ panelH: 1000, minW: 2400, maxW: 3400, bg: BG, ss: 2, bloom: 0.3 });
}
if (what === 'pair') L.sheet(path.join(out, 'both_apes_model.png'), 'GREAT APE AND GOLDEN GREAT APE', 'front, side, back', [0, 90, 180].flatMap(yaw => [['brown', brown, hb], ['golden', gold, hg]].map(([n, M, h]) =>
	({ label: n + ' ' + { 0: 'front', 90: 'side', 180: 'back' }[yaw], cam: { yaw, pitch: 5 }, items: [it(M, h)] }))), { panelH: 900, minW: 2400, maxW: 3600, bg: BG, ss: 2, bloom: 0.3 });
