// v0.18.2 the rocket's model and texture. node scratchpad/rocket_v0182_model.js [preview.png]
// -> geo/rocket.geo.json, textures/entity/rocket.png + rocket_glowmask.png. 16 units = 1 block, 1 texel per unit. Front = -Z.
// "The Long Shot": a home-built iron rocket dressed as a superhero. Mask-shaped windshield, belt, chest emblem, cape on the back.
'use strict';
const fs = require('fs'), path = require('path'), L = require('./lib_concept_models.js');
const { Model, FACES, facePoint, affApply, mv3, hash3, vnoise, encodePng, Canvas, rasterTri } = L;
const hex = s => s.split(' ').map(h => [0, 2, 4].map(i => parseInt(h.substr(i, 2), 16)));
// dark -> light, hue shifted
const R = {
	cream: hex('5d4b4a 84706a a8947f c5b394 dccba6 ebdfbd f6eed4 fffbe9'), navy: hex('0c1028 141b3b 1d2950 283a68 365081 4a6a9b 6788b4 8fabca'),
	red: hex('3a0d1c 5a1422 7f1d26 a32a28 c43d2c d95a38 e87d50 f4a679'), gold: hex('54270f 7d3f12 a65d17 c97f1f e2a12e f0bf4c f9db7c fff2b4'),
	copper: hex('35161a 552621 7a3a2a 9f5436 bd7145 d38f5c e5b07e f3d1a8'), iron: hex('14151c 20232c 2f333e 434853 5b616b 787e86 999da1 bdbfbe'),
	glass: hex('0a1730 10284a 184068 236089 3686a8 5caec3 93d3db d6f5f2'), amber: hex('6a2608 9c4208 cf6a0c f2951a ffb93c ffd56c ffeaa0 fffbdc'), rubber: hex('0b0b10 121218 1b1b22 25262d 32333a 42434a 56575d 6c6d72'),
};
const M = new Model('rocket', { D: 1, TW: 512 });
const B = (n, p, piv) => M.bone(n, p, piv);
B('root', null, [0, 0, 0]); B('engine', 'root', [0, 28, 0]); B('gimbal', 'engine', [0, 28, 0]); B('hull', 'root', [0, 30, 0]); B('fins', 'root', [0, 30, 0]); B('head', 'root', [0, 134, 0]);
// ---------------------------------------------------------------- the round body: octagon rings
const T = Math.tan(Math.PI / 8);
function ring(bone, y0, y1, r, mat, o = {}) {
	const w = 2 * r * T, d = Math.min(r, o.depth || 5);
	for (let k = 0; k < 8; k++) { const c = M.box(bone, -w / 2, y0, -r, w / 2, y1, -r + d, mat, { rot: [0, 45 * k, 0], pivot: [0, 0, 0], tag: { ring: 1, r, k } }); c.faces = o.faces || ['north', 'up', 'down']; }
}
function body(bone, mat, pts) { for (let i = 0; i < pts.length; i++) { const [y, r, m] = pts[i], n = pts[i + 1]; if (n) ring(bone, y, n[0], r, m || mat, { depth: 7 }); } }
body('engine', 'lower', [[28, 13], [30, 15], [33, 17], [37, 18.5], [42, 20], [48, 21]]);
body('hull', 'lower', [[48, 21], [54, 22], [62, 23, 'belt'], [69, 23, 'hull'], [76, 24, 'hull'], [107, 23.4, 'hull'], [127, 21.8, 'hull'], [132, 20]]);
ring('hull', 61.5, 69.5, 24, 'belt', { depth: 4 });
body('head', 'collar', [[131, 23], [137, 20, 'mask'], [160, 19, 'nose'], [165, 18, 'nose'], [170, 16.5, 'nose'], [175, 14.5, 'nose'], [180, 12, 'tip'], [185, 9.5, 'tip'], [189, 7, 'tip'], [193, 4.5, 'tip'], [197, 0]]);
const box = (b, x0, y0, z0, x1, y1, z1, m, o) => M.box(b, x0, y0, z0, x1, y1, z1, m, o);
// nose: lightning rod with two rings and a ball
box('head', -1, 196, -1, 1, 213, 1, 'copper'); box('head', -2.5, 199, -2.5, 2.5, 200, 2.5, 'gold'); box('head', -2, 204, -2, 2, 205, 2, 'gold'); box('head', -2, 212, -2, 2, 216, 2, 'red');
// ---------------------------------------------------------------- windshield: the eyes of the mask, lenses stand proud of the band
for (const s of [-1, 1]) for (const [a, b, lo, hi] of [[1.5, 4, 146, 151], [4, 6.5, 145, 152.5], [6.5, 8.2, 145, 154]]) box('head', Math.min(s * a, s * b), lo, -20.8, Math.max(s * a, s * b), hi, -19, 'lens');
for (const s of [-1, 1]) for (const [a, b, lo, hi] of [[-8.2, -4, 146, 155.5], [-4, 0, 148, 157], [0, 3, 151, 158]]) { const x0 = s < 0 ? -b : a, x1 = s < 0 ? -a : b; box('head', x0, lo, -20.8, x1, hi, -19, 'lens', { rot: [0, -s * 45, 0], pivot: [0, 0, 0] }); }
// brow ridge over the eyes (what makes it look determined)
for (const s of [-1, 1]) { box('head', s < 0 ? -9 : 0.8, 152, -22, s < 0 ? -0.8 : 9, 154, -19.5, 'brow', { rot: [0, 0, s * -17], pivot: [s * 4.5, 153, 0] }); }
// ---------------------------------------------------------------- portholes: front-left, front-right, left, right
for (const k of [-2, -1, 1, 2]) {
	const o = { rot: [0, 45 * k, 0], pivot: [0, 0, 0] }, z = -25.2;
	for (const [x0, y0, x1, y1] of [[-4, 121, 4, 123.2], [-4, 110.8, 4, 113], [-6.2, 113, -4, 121], [4, 113, 6.2, 121]]) box('hull', x0, y0, z, x1, y1, -21.5, 'copper', o);
	for (const [x, y] of [[-5.1, 112], [5.1, 112], [-5.1, 122], [5.1, 122]]) box('hull', x - 1, y - 1, z + 0.6, x + 1, y + 1, -21.5, 'copper', o);
	const g = box('hull', -4, 113, -23.9, 4, 121, -22.5, 'port', o); g.faces = ['north'];
}
// ---------------------------------------------------------------- front: hatch, lamp, ladder
B('hatch', 'hull', [-7, 72, -24]);
box('hatch', -7, 72, -25.6, 7, 100, -23.5, 'hatch'); box('hatch', 4, 84, -27, 5.5, 89, -25, 'gold'); box('hull', -8.5, 100, -26, 8.5, 102, -23, 'copper'); box('hull', -8.5, 70, -26.5, 8.5, 72, -22, 'iron');
box('hull', -1.5, 103, -27, 1.5, 106, -23, 'lamp');
B('ladder', 'hull', [0, 66, -27]); B('ladder_low', 'ladder', [0, 40, -27]);
const rail = (b, lo, hi, w, z) => { for (const s of [-1, 1]) box(b, s * w - 0.75, lo, z - 0.75, s * w + 0.75, hi, z + 0.75, 'iron'); for (let y = lo + 2; y < hi - 1; y += 5) box(b, -w, y, z - 0.5, w, y + 1, z + 0.5, 'gold'); };
rail('ladder', 36, 72, 5, -27.5); rail('ladder_low', 1, 38, 3.4, -27.5);
for (const y of [44, 56]) for (const s of [-1, 1]) box('ladder', s * 5 - 0.5, y, -27, s * 5 + 0.5, y + 1, -19, 'iron');
// ---------------------------------------------------------------- right side: the copper fuel line and its valve; left side: the patch
for (const [a, b] of [[34, 106]]) { box('hull', 23.6, a + 14, 12, 26.1, b, 14.5, 'copper'); box('hull', 14, a + 12, 12, 26.1, a + 14.5, 14.5, 'copper'); box('hull', 16, b - 0.5, 12, 26.1, b + 2, 14.5, 'copper'); }
for (const y of [60, 78, 96]) box('hull', 18, y, 11, 26.6, y + 2, 15.5, 'iron');
box('hull', 25.6, 86, 12.6, 28.6, 87.2, 13.8, 'iron'); for (const [y0, z0, y1, z1] of [[83, 9.6, 84.2, 16.8], [89, 9.6, 90.2, 16.8], [84.2, 9.6, 89, 10.8], [84.2, 15.6, 89, 16.8], [86, 10.8, 87.2, 15.6]]) box('hull', 28, y0, z0, 29.2, y1, z1, 'red');
box('hull', -25.2, 76, 2, -23.6, 90, 9.5, 'patch');
// ---------------------------------------------------------------- engine bell
for (const [y0, y1, r] of [[24, 29, 7], [21, 24, 8.5], [18, 21, 10], [14, 18, 11.5], [10, 14, 13]]) ring('gimbal', y0, y1, r, 'bell', { depth: 2.5, faces: ['north', 'south', 'up', 'down'] });
ring('gimbal', 8.5, 10.5, 14, 'bellrim', { depth: 3, faces: ['north', 'south', 'up', 'down'] }); box('gimbal', -7, 23, -7, 7, 25, 7, 'core');
for (let k = 0; k < 4; k++) box('gimbal', -1, 13, -15, 1, 28, -13, 'iron', { rot: [0, 90 * k, 0], pivot: [0, 0, 0] });
// ---------------------------------------------------------------- four swept fins on the diagonals, a pod and a folding foot on each
for (let k = 0; k < 4; k++) {
	const f = `fin${k}`, yaw = 45 + 90 * k; M.bone(f, 'fins', [0, 0, 0], [0, yaw, 0]);
	for (let r = 17.4; r < 47; r += 3) { const u = (r - 17.4) / 30, top = 88 - 52 * Math.pow(u, 0.72) + 4 * u * u, bot = 38 - 18 * Math.pow(u, 1.25); M.box(f, -2, Math.round(bot), -(r + 3), 2, Math.round(top), -r, 'fin', { tag: { fin: 1 } }); }
	const z = -50; const bx = (x0, y0, z0, x1, y1, z1, m) => box(f, x0, y0, z + z0, x1, y1, z + z1, m);
	bx(-4, 14, -3, 4, 44, 3, 'pod'); bx(-3, 14, -4, 3, 44, 4, 'pod'); bx(-3, 44, -3, 3, 48, 3, 'pod'); bx(-2, 48, -2, 2, 52, 2, 'copper'); bx(-0.75, 52, -0.75, 0.75, 57, 0.75, 'copper'); bx(-4.6, 26, -4.6, 4.6, 28, 4.6, 'gold'); bx(-4.5, 11, -4.5, 4.5, 14, 4.5, 'iron');
	const g = `leg${k}`; M.bone(g, f, [0, 11, z]); box(g, -1.5, 2, z - 1.5, 1.5, 14, z + 1.5, 'steel'); box(g, -2.5, 1, z - 2.5, 2.5, 4, z + 2.5, 'iron');
	for (let q = 0; q < 4; q++) { const p = `pad${k}${q}`; M.bone(p, g, [0, 1, z], [0, 90 * q, 0]); M.bone(p + 'f', p, [0, 1, z - 2.5]); box(p + 'f', -3, 0, z - 8, 3, 2, z - 1.5, 'foot'); }
}
// ---------------------------------------------------------------- the cape: seven segments from the collar down the back
let up = 'head'; const CAPE = 8, SEG = 11;
for (let i = 0; i < CAPE; i++) { const y = 136 - i * SEG, w = 13 + i * 1.5, z = 24.5; M.bone('cape' + i, up, [0, y, z]); const c = box('cape' + i, -w, y - SEG, z, w, y, z + 1, 'cape', { tag: { cape: i } }); c.faces = ['north', 'south', ...(i ? [] : ['up']), 'east', 'west']; up = 'cape' + i; }
for (const s of [-1, 1]) { box('head', s * 10 - 3, 131.5, -25.5, s * 10 + 3, 137, -20, 'gold'); }
box('head', -14, 133, 21, 14, 137, 25, 'capefold');

// ================================================================ paint
const FONT = { L: '10001000100010001111', O: '01101001100110010110', N: '10011101101110011001', G: '01111000101110010111', S: '01111000011000011110', H: '10011001111110011001', T: '11110110011001100110' };
const word = (t, x, y) => { x = Math.floor(x); y = Math.floor(y); if (y < 0 || y > 4 || x < 0) return false; const i = Math.floor(x / 5); return i < t.length && x % 5 < 4 && FONT[t[i]][y * 4 + x % 5] === '1'; };
// the emblem, 19 x 19: r red star, R its light side, w the trail, g / G gold, n the rim
const BADGE = ['......nnnnnnn......','....nnGGGGGGGnn....','...nGGGGGGGRGGGn...','..nGGGGGGGGRrGGgn..','.nGGGGGGGGRRrGGggn.','.nGGGRRRRRRRrrrrrn.','nGGGGGRRRRRRrrrrggn','nGGGGGGRRRRrrrrgggn','nGGGGGGGRRRrrrggggn','nGGGGGGwRRRrrrggggn','nGGGGGwwRRrgrrrgggn','nGGGGwwwRrgggrrgggn','nGGGwwwGrggwggrgggn','.nGGwwGggwwgggggggn'.slice(0, 18) + '.','.nGwwGggwwggggggn..'.slice(0, 16) + 'gn.','..nwGggwwggggggnn..','...nggwwgggggggn...','....nnwggggggnn....','......nnnnnnn......'];
const pick = (ramp, v) => R[ramp][Math.max(0, Math.min(7, Math.round(v)))];
// returns [rgb, glow, alpha]; p = world rest point, n = world normal, s/t texel in the face, w/h texels of the face
function shade(c, f, p, n, i, j, w, h) {
	const m = c.mat, tg = c.tag || {}, x = i - (w - 1) / 2, y = p[1], noise = vnoise(p[0] / 5 + 40, p[1] / 5, p[2] / 5 + 40), grit = hash3(Math.round(p[0] * 2), Math.round(p[1] * 2), Math.round(p[2] * 2));
	const side = f === 'up' ? 1 : f === 'down' ? -2 : 0, edge = i === 0 || j === 0 ? 1 : i === w - 1 || j === h - 1 ? -1 : 0;
	const a = Math.atan2(p[0], -p[2]), arc = a * 24; // arc px round the body, 0 = front
	const fc = tg.ring ? ((Math.round(Math.atan2(n[0], -n[2]) / (Math.PI / 4)) % 8) + 8) % 8 : -1; // facet: 0 front, 2 right, 4 back, 6 left
	// hull plating: seams, rivets, streaks, chips
	const plating = (ramp, base, seams) => {
		let v = base + (noise > 0.62 ? 0.6 : noise < 0.34 ? -0.6 : 0); const seamY = seams.find(q => Math.floor(y) === q), lipY = seams.find(q => Math.floor(y) === q - 1);
		if (tg.ring && i === 0) v += 0.9; if (tg.ring && i === w - 1) v -= 1.1;
		if (seamY !== undefined) v -= 2; else if (lipY !== undefined) v += 1;
		const near = seams.some(q => Math.floor(y) === q + 2 || Math.floor(y) === q - 3); if (near && i % 4 === 2) v -= 1.8; else if (near && i % 4 === 1) v += 1;
		const drip = hash3(Math.round(arc), 7, 3); const above = seams.filter(q => q > y).sort((q, r) => q - r)[0]; if (above !== undefined && drip > 0.8 && above - y < (drip - 0.8) * 70 && above - y > 0) v -= 1;
		return pick(ramp, v + side);
	};
	switch (m) {
		case 'hull': {
			if (fc === 2 || fc === 6) { if (word('LONG', x + 9.6, 103 - y) || word('SHOT', x + 9.6, 96 - y)) return [pick('navy', grit > 0.86 ? 4 : 2.4)]; if (y < 89 && y > 86.9 && Math.abs(x) < 8) return [pick('red', 4)]; }
			if (fc === 0 && y > 107 && y < 128) { // the emblem: a red star leaving a trail, on a gold disc
				const q = (BADGE[Math.floor(126.5 - y)] || '')[Math.floor(x + 9.5)]; const C = { r: ['red', 3.6], R: ['red', 5], w: ['cream', 7], g: ['gold', 4], G: ['gold', 5], n: ['navy', 2] }[q]; if (C) return [pick(...C)];
			}
			return [plating('cream', 5.4, [76, 92, 107, 127])];
		}
		case 'lower': { const zig = 57 + Math.abs(((arc + 400) % 12) - 6) * 0; return [plating(y > zig ? 'gold' : 'navy', y > zig ? 4 : 3, [42, 54])]; }
		case 'belt': { if (fc === 0 && Math.abs(x) < 7.5) { const b = Math.max(Math.abs(x) / 7, Math.abs(y - 65.5) / 4); return [b > 0.72 ? pick('gold', 6 - j * 0.35) : pick('iron', 3 + (j < 3 ? 1 : 0))]; } let v = j === 0 ? 6 : j >= h - 1 ? 2 : 4; if (i === 0) v++; if (i === w - 1) v--; if (Math.abs(x) < 2.6 && fc % 2) { return [pick('iron', j % 7 === 0 ? 2 : 4 - (i % 2))]; } return [pick('gold', v + side)]; }
		case 'collar': case 'capefold': { let v = 4 + (j === 0 ? 1.5 : j === h - 1 ? -1.5 : 0); const fold = (Math.round(arc) % 5 + 5) % 5; v += fold === 0 ? -1.3 : fold === 1 ? 0.9 : 0; return [pick('red', v + side)]; }
		case 'mask': { // navy band wider at the temples, cream face round it
			const t = Math.min(1, Math.abs(arc) / 40), lo = 143 - 1 * t + (Math.abs(arc) < 5 ? 2.5 : 0), hi = 155 + 4 * t - (Math.abs(arc) < 3 ? 2.5 : 0); if (y > lo && y < hi) { let v = 2.6 + (y > hi - 1.1 ? 1.6 : y < lo + 1.1 ? -1.1 : 0) + (i === 0 ? 0.7 : i === w - 1 ? -0.7 : 0); return [pick('navy', v)]; }
			if (fc === 0 && y < 142 && y > 138.4 && Math.abs(x) < 6) return [pick('iron', i % 2 ? 1 : 5)]; return [plating('cream', 5, [160])];
		}
		case 'nose': return [plating(y > 178 ? 'navy' : 'cream', y > 178 ? 3 : 5, [170, 177])];
		case 'tip': { let v = 4.2 + (i === 0 ? 1 : i === w - 1 ? -1.2 : 0) + (j === 0 ? 0.8 : 0) + side; const ver = vnoise(p[0] / 3 + 9, y / 6, p[2] / 3); return ver > 0.66 && f === 'north' ? [[[58, 118, 106], [86, 152, 132], [124, 184, 158]][grit > 0.5 ? 1 : i === 0 ? 2 : 0]] : [pick('copper', v)]; }
		case 'lens': { if (f !== 'north') return [pick('copper', 5)]; const k = p[0] + y; const v = 4 + (y > 151 ? 1 : 0) + ([0, 1].includes(((Math.floor(k) % 13) + 13) % 13) ? 2 : 0); return [pick('amber', v), pick('amber', v)]; }
		case 'brow': return [pick('navy', 1.4 + (j === 0 ? 1.5 : 0) + side)];
		case 'port': return [pick('glass', 1 + (i + j < 5 && i + j > 2 ? 3 : i + j === 12 ? 1 : 0))];
		case 'hatch': { if (f !== 'north') return [pick('iron', 4 + side)]; const bx = Math.min(i, w - 1 - i), by = Math.min(j, h - 1 - j); if (bx + by < 2) return [pick('iron', 1)]; if (bx === 0 || by === 0) return [pick('red', 2)]; if (bx === 1 || by === 1) return [pick('red', i < 3 || j < 3 ? 6 : 3)]; if (j > 4 && j < 11 && i > 3 && i < 10) { const gx = Math.min(i - 4, 9 - i, j - 5, 10 - j); return gx === 0 ? [pick('copper', j === 5 ? 6 : 4)] : [pick('glass', i + j === 13 || i + j === 14 ? 5 : 2)]; } if (j === 14 || j === 21) return [pick('red', 2)]; if (j === 15 || j === 22) return [pick('red', 5)]; if (j > 22 && (i + j) % 6 < 3 && j < h - 2) return [pick('gold', 4)]; return [pick('red', 4 + (noise > 0.6 ? 0.6 : noise < 0.35 ? -0.6 : 0))]; }
		case 'lamp': return [pick('amber', 6), pick('amber', 6)];
		case 'patch': { if (f !== 'west') return [pick('iron', 3)]; const b = Math.min(i, w - 1 - i, j, h - 1 - j); return [(i % 3 === 1 && (j === 1 || j === h - 2)) ? pick('iron', 2) : pick('iron', b === 0 ? (j === 0 ? 7 : 4) : 5.6 + (noise - 0.5) * 2)]; }
		case 'bell': { if (f === 'south' || f === 'down') return [pick('rubber', 2 + (y < 14 ? 1 : 0))]; const heat = (y - 10) / 18; let v = 3 + (i === 0 ? 1 : i === w - 1 ? -1 : 0) + (j === 0 ? 1.2 : 0) + side; if (heat < 0.35) return [pick(heat < 0.15 ? 'navy' : 'copper', v - (heat < 0.15 ? 0 : 1))]; return [pick('copper', v)]; }
		case 'bellrim': return [pick('iron', 4 + (j === 0 ? 1 : 0) + (i === 0 ? 1 : 0) + side)];
		case 'core': { const d = Math.hypot(x, j - (h - 1) / 2); return f === 'down' ? [pick('amber', 5 - d * 0.7), pick('amber', 5 - d * 0.7)] : [pick('iron', 2)]; }
		case 'fin': { const r = Math.hypot(p[0], p[2]), u = (r - 17) / 30, top = 88 - 52 * Math.pow(Math.max(0, u), 0.72) + 4 * u * u, bot = 38 - 18 * Math.pow(Math.max(0, u), 1.25); if (f === 'up') return [pick('gold', 6)]; if (f === 'north' || f === 'south' || f === 'down') return [pick(f === 'north' && y > top - 7 ? 'gold' : 'red', 3)]; if (y > top - 4.5) return [pick('gold', y > top - 1.2 ? 6 : 4.4)]; if (y > top - 5.7) return [pick('red', 1)]; let v = 4 + (noise > 0.6 ? 0.5 : noise < 0.36 ? -0.5 : 0) - (y < bot + 1.3 ? 1.6 : 0); const rib = Math.abs(((y - bot) / Math.max(1, top - bot) * 4) % 1 - 0.5) * Math.max(1, top - bot) / 4; if (u > 0.04 && Math.abs(((r - 17) % 10) - 5) < 0.6) v -= 1.3; else if (Math.abs(((r - 17) % 10) - 6) < 0.6) v += 0.9; if (y < 34 && grit > 0.7) v -= 1; return [pick('red', v)]; }
		case 'pod': { let v = 5 + (i === 0 ? 1 : i === w - 1 ? -1.4 : 0) + side; return [y < 20 ? pick('navy', v - 2) : y > 40 ? pick('navy', v - 2) : pick('cream', v)]; }
		case 'cape': { const gone = tg.cape === CAPE - 1 && j > h - 2 - [1, 3, 5, 2, 0, 1, 4, 2, 6, 3, 1, 0, 2, 5, 3, 1][(i + (tg.cape * 3)) % 16] * 0.9; if (gone && (f === 'north' || f === 'south')) return [[0, 0, 0], null, 0]; const fold = Math.sin(p[0] * 0.62 + Math.sin(y / 23) * 1.4) + 0.35 * Math.sin(p[0] * 1.7 + 2); let v = (f === 'south' ? 4.2 : 2.4) + fold * 1.15 - (tg.cape === 0 && j < 2 ? 1 : 0); const b = Math.min(i, w - 1 - i); if (b < 2 && f === 'south') return [pick('gold', 4 + fold)]; return [pick('red', v)]; }
		case 'foot': return [pick('rubber', (f === 'up' ? (j % 3 === 0 ? 6 : 4.6) : 3) + edge * 0.5)];
		case 'steel': return [pick('iron', 6 + (i === 0 ? 1 : i === w - 1 ? -2 : 0))];
		default: return [pick(m, 4 + (edge * 1.1) + side + (noise > 0.65 ? 0.5 : noise < 0.3 ? -0.5 : 0))];
	}
}
function build() {
	const W = M.world({}), rects = [];
	for (const c of M.cubes()) { c.a = M.cubeWorld(c, W); c.uv = {}; const z = [0, 1, 2].map(i => c.to[i] - c.from[i]); for (const f of c.faces || FACES) { const [fw, fh] = /north|south/.test(f) ? [z[0], z[1]] : /east|west/.test(f) ? [z[2], z[1]] : [z[0], z[2]]; rects.push(c.uv[f] = { c, f, w: Math.max(1, Math.round(fw)), h: Math.max(1, Math.round(fh)) }); } }
	let x = 0, y = 0, rh = 0; for (const r of [...rects].sort((a, b) => b.h - a.h || b.w - a.w)) { if (x + r.w > M.TW) { x = 0; y += rh; rh = 0; } r.u = x; r.v = y; x += r.w; rh = Math.max(rh, r.h); }
	M.TH = 1; while (M.TH < y + rh) M.TH *= 2; M.tex = Buffer.alloc(M.TW * M.TH * 4); M.glow = Buffer.alloc(M.TW * M.TH * 4);
	const N = { north: [0, 0, -1], south: [0, 0, 1], east: [1, 0, 0], west: [-1, 0, 0], up: [0, 1, 0], down: [0, -1, 0] };
	for (const r of rects) { const n = mv3(r.c.a.m, N[r.f]); for (let j = 0; j < r.h; j++) for (let i = 0; i < r.w; i++) { const p = affApply(r.c.a, facePoint(r.c, r.f, (i + 0.5) / r.w, (j + 0.5) / r.h)); const [col, gl, al] = shade(r.c, r.f, p, n, i, j, r.w, r.h), o = ((r.v + j) * M.TW + r.u + i) * 4; M.tex.set([...col, al === undefined ? 255 : al], o); if (gl) M.glow.set([...gl, 255], o); } }
	M.rects = rects;
}
build();
const rd = v => Math.round(v * 1000) / 1000;
function geo() {
	return { format_version: '1.12.0', 'minecraft:geometry': [{ description: { identifier: 'geometry.rocket', texture_width: M.TW, texture_height: M.TH, visible_bounds_width: 10, visible_bounds_height: 16, visible_bounds_offset: [0, 7, 0] }, bones: M.bones.map(b => ({ name: b.name, ...(b.parent ? { parent: b.parent } : {}), pivot: b.pivot.map(rd), ...(b.rot.some(v => v) ? { rotation: b.rot } : {}), ...(b.cubes.length ? { cubes: b.cubes.map(c => ({ origin: c.from.map(rd), size: c.to.map((v, i) => rd(v - c.from[i])), ...(c.rot ? { pivot: c.pivot, rotation: c.rot } : {}), uv: Object.fromEntries(Object.entries(c.uv).map(([f, r]) => [f, { uv: [r.u, r.v], uv_size: [r.w, r.h] }])) })) } : {}) })) }] };
}
// ---------------------------------------------------------------- offline look
function look(o) { // o: {W,H,yaw,pitch,dist,at:[x,y,z] (blocks),fov,pose}
	const { W, H } = o, ss = 2, w = W * ss, h = H * ss, Z = new Float32Array(w * h).fill(1e9), px = new Float32Array(w * h * 3), wr = M.world(o.pose || {}), cy = Math.cos(o.yaw * L.DEG), sy = Math.sin(o.yaw * L.DEG), cp = Math.cos(o.pitch * L.DEG), sp = Math.sin(o.pitch * L.DEG), F = h / 2 / Math.tan(o.fov / 2 * L.DEG);
	for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) { const t = y / h; px.set([120 + 60 * t, 158 + 40 * t, 205 + 15 * t], (y * w + x) * 3); }
	// screen x = json x seen from -Z
	const pr = p => { const q = [p[0] / 16 - o.at[0], p[1] / 16 - o.at[1], p[2] / 16 - o.at[2]]; const x = q[0] * cy + q[2] * sy, z0 = -q[0] * sy + q[2] * cy, y = q[1] * cp - z0 * sp * -1 * -1, z = z0 * cp + q[1] * sp; const d = z + o.dist; return [w / 2 + x * F / d, h / 2 - (q[1] * cp - z0 * sp) * F / d, d]; };
	const floor = 60; for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) { const dx = (x - w / 2) / F, dy = -(y - h / 2) / F; const vy = dy * cp + sp * 1, vz = cp - dy * sp; /* ray dir in yaw frame */ const cyy = o.at[1] - sp * o.dist, cz = -o.dist * cp; if (vy > -1e-3) continue; const t = -cyy / vy; if (t <= 0 || t > floor * 3) continue; const gx0 = dx * t, gz0 = cz + vz * t, gx = gx0 * cy - gz0 * sy + o.at[0], gz = gx0 * sy + gz0 * cy + o.at[2], d = hash3(Math.floor(gx * 16), 0, Math.floor(gz * 16)) * 14 + ((Math.floor(gx) + Math.floor(gz)) & 1) * 6, k = Math.hypot(gx, gz) < 2.6 ? 0.6 : 1; px.set([(92 + d) * k, (128 + d) * k, (72 + d) * k], (y * w + x) * 3); Z[y * w + x] = t; }
	for (const r of M.rects) {
		const a = M.cubeWorld(r.c, wr), n = L.vnorm(mv3(a.m, { north: [0, 0, -1], south: [0, 0, 1], east: [1, 0, 0], west: [-1, 0, 0], up: [0, 1, 0], down: [0, -1, 0] }[r.f])), lit = Math.min(1, 0.4 + 0.6 * (Math.max(0, n[0] * -0.25 + n[1] * 0.85 - n[2] * 0.46) + Math.max(0, n[0] * 0.25 + n[1] * 0.85 + n[2] * 0.46)));
		const q = [[0, 0], [1, 0], [1, 1], [0, 1]].map(([s, t]) => [...pr(affApply(a, facePoint(r.c, r.f, s, t))), s, t]); if (q.some(v => v[2] < 0.1)) continue;
		for (const [A, C, D] of [[q[0], q[1], q[2]], [q[0], q[2], q[3]]]) rasterTri(w, h, A, C, D, (x, y, l1, l2, l3) => { const iz = l1 / A[2] + l2 / C[2] + l3 / D[2], z = 1 / iz, k = y * w + x; if (z >= Z[k]) return; const s = (l1 * A[3] / A[2] + l2 * C[3] / C[2] + l3 * D[3] / D[2]) * z, t = (l1 * A[4] / A[2] + l2 * C[4] / C[2] + l3 * D[4] / D[2]) * z, e = ((r.v + Math.min(r.h - 1, Math.max(0, Math.floor(t * r.h)))) * M.TW + r.u + Math.min(r.w - 1, Math.max(0, Math.floor(s * r.w)))) * 4; if (!M.tex[e + 3]) return; Z[k] = z; const g = M.glow[e + 3] ? 1 : lit; px.set([M.tex[e] * g, M.tex[e + 1] * g, M.tex[e + 2] * g], k * 3); });
	}
	const out = Buffer.alloc(W * H * 4); for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) { for (let c = 0; c < 3; c++) { let v = 0; for (let j = 0; j < ss; j++) for (let i = 0; i < ss; i++) v += px[((y * ss + j) * w + x * ss + i) * 3 + c]; out[(y * W + x) * 4 + c] = v / ss / ss; } out[(y * W + x) * 4 + 3] = 255; } return out;
}
module.exports = { M, look, geo, R };
if (require.main === module) {
	const A = path.join(__dirname, '../src/main/resources/assets/projecthero'), put = (f, d) => { fs.mkdirSync(path.dirname(path.join(A, f)), { recursive: true }); fs.writeFileSync(path.join(A, f), d); };
	put('geo/rocket.geo.json', JSON.stringify(geo())); put('textures/entity/rocket.png', encodePng(M.TW, M.TH, M.tex)); put('textures/entity/rocket_glowmask.png', encodePng(M.TW, M.TH, M.glow));
	console.log(M.cubes().length, 'cubes', M.TW + 'x' + M.TH);
	if (process.argv[2]) { const W = 520, H = 900, cv = new Canvas(W * 4, H); [[25, 4], [-35, 8], [90, 4], [200, 6]].forEach(([yaw, pitch], i) => cv.blit(look({ W, H, yaw, pitch: -pitch, dist: 24, at: [0, 6.6, 0], fov: 36 }), W, H, i * W, 0)); cv.save(process.argv[2]);
		const c2 = new Canvas(1800, 900); c2.blit(look({ W: 900, H: 900, yaw: 15, pitch: -2, dist: 11, at: [0, 8.6, 0], fov: 36 }), 900, 900, 0, 0); c2.blit(look({ W: 900, H: 900, yaw: 30, pitch: -10, dist: 13, at: [0, 2.6, 0], fov: 36 }), 900, 900, 900, 0); c2.save(process.argv[2].replace('.png', '_near.png')); }
}
