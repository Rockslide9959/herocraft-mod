// v0.18.2 Mars: the fighters on the player model (recruit, guard, four prisoners, Dust Wraith, Cinderguard, the Twins). 128x256 skins + glow + 3D parts,
// through the Moon mobs' library. Poses are in people_clips.js.   node scratchpad/mars_fighters/people.js   writes textures, MarsFighterMeshes.java, FighterClips.java
'use strict';
const fs = require('fs'), path = require('path');
const { hex, mix, mul, hash, paint, java, PNG, TW, TH } = require('../moon_mobs_v2_lib.js');
const ROOT = path.join(__dirname, '../..');
const at = (map, y, x) => (map[y] || '')[x] || '.';
const H = o => Object.fromEntries(Object.entries(o).map(([k, v]) => [k, typeof v === 'string' ? hex(v) : v]));
function soft(p, s, size) {
	const f = p.map(v => v / size), i = f.map(Math.floor), u = f.map((v, k) => { const t = v - i[k]; return t * t * (3 - 2 * t); }); let r = 0;
	for (let a = 0; a < 8; a++) { const o = [a & 1, a >> 1 & 1, a >> 2]; r += hash(i[0] + o[0], i[1] + o[1] + (i[2] + o[2]) * 71, s) * o.reduce((q, b, k) => q * (b ? u[k] : 1 - u[k]), 1); }
	return r;
}
function plates(p, s, size) {
	const f = p.map(v => v / size), b = f.map(Math.floor); let d1 = 9, d2 = 9, id = 0;
	for (let x = -1; x < 2; x++) for (let y = -1; y < 2; y++) for (let z = -1; z < 2; z++) { const c = [b[0] + x, b[1] + y, b[2] + z], k = c[1] + c[2] * 71, q = Math.hypot(c[0] + hash(c[0], k, s) - f[0], c[1] + hash(c[0], k, s + 60) - f[1], c[2] + hash(c[0], k, s + 120) - f[2]); if (q < d1) { d2 = d1; d1 = q; id = hash(c[0], k, s + 180); } else if (q < d2) d2 = q; }
	return [id, (d2 - d1) * size];
}
const both = (name, fn) => [['r', -1], ['l', 1]].map(([s, k]) => fn(name + '_' + s, s, k));
const G = H({ amber: '#FFB02E', amberD: '#8A4A08', red: '#FF4A2A', redD: '#7A160A', hot: '#FFD27A', green: '#7CFFB0', greenD: '#1E6A44', violet: '#C08CFF', violetD: '#4A2488', teal: '#6FF0FF', tealD: '#1E6C80' });
// ------------------------------------------------------------------ materials
const BRONZE = H({ m: '#B5832F', l: '#EBC264', d: '#7C5319', k: '#46290D' }), CRIM = H({ m: '#8E1B22', l: '#CF3A36', d: '#5C1018', k: '#30080D' }), STEEL = H({ m: '#6F7480', l: '#A9B0BA', d: '#444854', k: '#24262E' }), LEA = H({ m: '#5F3B22', l: '#8A5C38', d: '#3C2413', k: '#1F1209' });
const CLOTH = H({ m: '#8A1F2E', l: '#B53A44', d: '#5A1220', k: '#330A13' }), MART = H({ m: '#B4482E', l: '#D8694A', d: '#82301F', k: '#4A1811' }), BONE = H({ m: '#D8CDB0', l: '#F5EEDA', d: '#9C9072', k: '#5E553F' }), BLACK = hex('#0C090B');
const metal = (c, P, s = 9) => { const w = soft(c.p, s, 1.6), q = soft(c.p, s + 5, 4.5); return w > 0.83 ? P.l : w < 0.16 ? P.d : mix(P.m, P.d, Math.max(0, q - 0.5) * 1.1); };
// muscles: l lit, d shaded, k deep line
const CHEST = ['................', 'd..............d', 'ddl..........ldd', 'dlllllldklllllld', '.lll...dk...lll.', '.ll....dk....ll.', '.l.....dk.....l.', 'd......dk......d', 'ddd...ddkd...ddd', 'ddkkkkdddkkkkkdd', 'd.dll..dk..lld.d', 'd.dl...dk...ld.d', 'dkd....dk....dkd', 'd.dddddddddddd.d', 'dkdll..dk..lldkd', 'd.d....dk....d.d', 'dkdddddddddddddk', '.ddll..dk..lldd.', '..d....dk....d..', '..dd...dk...dd..', '...ddddddddddd..', '................', '................', '................'];
const BACK = ['................', '..l..........l..', '.lll...dk...lll.', '.llll..dk..llll.', 'd.lll..dk..lll.d', 'dd..ll.dk.ll..dd', 'd.d....dk....d.d', 'dd.dd..dk..dd.dd', '.dd..ddkkdd..dd.', '..dd...dk...dd..', '...l...dk...l...', '..ll...dk...ll..', '..l....dk....l..', '..d....dk....d..', '...d...dk...d...', '...d...dk...d...', '....l..dk..l....', '....l..dk..l....', '....d..dk..d....', '.....d.dk.d.....', '................', '................', '................', '................'];
function flesh(c, P, o = {}) {
	const q = soft(c.p, o.seed || 3, 2.2), t = k => k === 'l' ? P.l : k === 'd' ? P.d : k === 'k' ? P.k : mix(P.m, q > 0.5 ? P.l : P.d, Math.abs(q - 0.5) * 0.5);
	if (c.part === 'body') return t(c.f === 'front' ? at(CHEST, c.y, c.x) : c.f === 'back' ? at(BACK, c.y, c.x) : c.side && c.y > 4 && c.y < 14 && (c.y + c.x) % 4 === 0 ? 'd' : '.');
	if (c.limb === 'arm' && c.side) { const x = c.x, y = c.y; if (y < 5) return t(y === 4 || x === 0 ? 'd' : x > 1 && x < 5 ? 'l' : '.'); if (y < 11) return t(y === 10 ? 'k' : x === 2 || x === 3 ? 'l' : x >= 6 ? 'd' : '.'); if (y < 19) return t(x === 3 && y < 17 ? 'l' : x === 5 || x === 0 ? 'd' : '.'); return t(y === 19 ? 'd' : y >= 21 && x % 2 ? 'k' : '.'); }
	if (c.limb === 'leg' && c.side) { const x = c.x, y = c.y; if (y < 10) return t(x === 2 || x === 3 ? 'l' : x >= 6 ? 'd' : '.'); if (y < 13) return t(c.f === 'front' ? (y === 10 ? 'l' : y === 12 ? 'k' : '.') : 'd'); return t(x === 3 ? 'l' : x === 6 || x === 0 ? 'd' : '.'); }
	return t(c.f === 'down' ? 'd' : '.');
}
// a lion-skirt of leather strips with metal ends; rows down to len
const strips = (c, len, P = LEA, M = BRONZE) => { const i = c.x >> 2, L = len - (i % 2); if (!c.side || c.y > L) return null; return c.x % 4 === 3 ? [P.k] : c.y >= L - 2 ? [c.y === L ? M.d : c.x % 4 === 1 ? M.l : M.m] : [c.y % 5 === 4 ? P.d : c.x % 4 === 0 ? P.l : P.m]; };
const belt = (c, y0, P = LEA, M = BRONZE) => c.side && c.y >= y0 && c.y < y0 + 4 ? [c.f === 'front' && Math.abs(c.x - 7.5) < 3 ? (c.y === y0 ? M.l : c.y === y0 + 3 ? M.d : Math.abs(c.x - 7.5) < 1 ? BLACK : M.m) : c.y === y0 || c.y === y0 + 3 ? P.d : c.x % 4 === 1 && c.y === y0 + 1 ? M.l : P.m] : null;
const boot = (c, y0, P, M) => !c.side ? (c.f === 'down' ? [P.k] : null) : c.y < y0 ? null : [c.y === y0 ? M.l : c.y === y0 + 1 ? M.d : c.y === 23 ? P.k : c.f === 'front' && c.x > 1 && c.x < 6 ? (c.x === 2 ? M.l : c.x === 5 ? M.d : c.y % 5 === 0 ? M.d : M.m) : (c.y + (c.f === 'back' ? c.x : 0)) % 4 === 0 ? P.d : P.m];
const bracer = (c, y0, y1, P, T) => !c.side || c.y < y0 || c.y > y1 ? null : [c.y === y0 ? T.l : c.y === y1 ? T.d : c.out && (c.x === 3 || c.x === 4) ? T.m : c.x === 0 || c.x === 7 ? P.d : c.y === y0 + 1 ? P.k : metal(c, P)];
const shackle = (c, y) => c.side && c.y >= y && c.y < y + 4 ? [c.y === y ? STEEL.l : c.y === y + 3 ? STEEL.k : c.f === 'front' && c.x > 2 && c.x < 5 ? STEEL.k : metal(c, STEEL)] : null;
const MFACE = ['dddddddddddddddd', 'd..............d', '..l..........l..', '.lll........lll.', '.llll......llll.', 'dkkllll..llllkkd', 'dkAakkkddkkkaAkd', '.dkkkkdlldkkkkd.', '..dddd.ll.dddd..', '.....d.ll.d.....', '.l...kkddkk...l.', '...T........T...', '.dTTkkkkkkkkTTd.', 'ddTt.dddddd.tTdd', 'ddd...llll...ddd', 'kddddd....dddddk'];
function martian(c, map = MFACE, P = MART) {
	if (c.f === 'front') { const k = at(map, c.y, c.x); if (k === 'A') return [hex('#FFF0A8'), G.amber, true]; if (k === 'a') return [hex('#FFC247'), G.amberD, true]; if (k === 'T') return [BONE.l]; if (k === 't') return [BONE.d]; if (k === 'w') return [hex('#E9DCC2')]; return [k === '.' ? flesh(c, P) : P[k]]; }
	const X = c.f === 'right' ? 15 - c.x : c.x; if ((c.f === 'left' || c.f === 'right') && X > 7 && X < 11 && c.y > 5 && c.y < 10) return [X === 8 ? P.l : c.y === 7 ? P.k : P.d]; return [c.f === 'back' && c.y > 11 && c.y % 2 ? P.d : flesh(c, P)];
}
// ------------------------------------------------------------------ 3D pieces: weapons run up (-y) from the grip; the bone's x turn is 90 degrees = square to the arm
const grip = (s, boxes, name = 'weapon', rx = 1.57) => ({ name: name + (s === 'l' ? '_l' : ''), parent: 'arm_' + s, at: [s === 'l' ? 1 : -1, 9, 0], rot: [rx, 0, 0], boxes });
const pole = (c, M = BRONZE) => [c.side ? (c.y % 13 === 0 ? M.l : c.y % 13 === 1 ? M.d : c.x ? LEA.d : LEA.m) : LEA.k];
const edge = (c, P, hot) => { const e = c.x === 0 || c.x === c.w - 1; return [e ? P.l : (c.x === c.w >> 1) ? P.d : metal(c, P), hot && !e && c.x === c.w >> 1 && c.y % 3 ? hot : null]; };
const tip = (c, P) => { if (c.f === 'up' || c.f === 'down') return null; const k = (c.y + 1) / c.h, d = Math.abs(c.x - (c.w - 1) / 2); return d <= k * c.w / 2 ? [d > k * c.w / 2 - 1 ? P.l : metal(c, P)] : null; };
const disc = (c, r, fn) => { if (c.f !== 'left' && c.f !== 'right') { const u = c.f === 'front' || c.f === 'back' ? c.y - c.h / 2 + 0.5 : c.y - c.h / 2 + 0.5; return Math.abs(u) < r * 0.42 ? [fn(r - 0.5, 0, 0, c)] : null; } const x = c.x - c.w / 2 + 0.5, y = c.y - c.h / 2 + 0.5, q = Math.hypot(x, y); return q < r ? [].concat(fn(q, x, y, c)).length === 3 && typeof fn(q, x, y, c)[0] === 'number' ? [fn(q, x, y, c)] : fn(q, x, y, c) : null; };
const pauld = (id, o = {}) => both('pauld', (n, s, k) => ({ name: n, parent: 'arm_' + s, at: [k, 0, 0], rot: [0, 0, k * 0.12], boxes: [{ id, from: [s === 'r' ? -3 : -2, -2.75, -2.75], size: [5, 3.5, 5.5] }, ...(o.lip ? [{ id: id + '2', from: [s === 'r' ? -3.25 : 0.25, 0.5, -2.5], size: [3, 2.5, 5] }] : [])] }));
const paintPauld = (c, P, T) => c.f === 'down' ? [P.k] : c.f === 'up' ? [c.x === 0 || c.y === 0 || c.x === c.w - 1 || c.y === c.h - 1 ? T.m : c.x === 4 || c.x === 5 ? T.d : metal(c, P)] : [c.y === c.h - 1 ? T.d : c.y === c.h - 2 ? T.l : c.y === 0 ? P.l : c.y === 2 && c.x % 4 === 1 ? T.l : metal(c, P)];
const tuskM = c => [c.side ? mix(BONE.d, BONE.l, 1 - c.y / c.h) : BONE.l];

// ================================================================== Recruit: bronze cap with a horsehair comb, half a breastplate, round shield, spear
const recruit = {
	name: 'mars_recruit', fn: 'recruit', doc: 'Recruit: combed cap, cheek guards, spear and round shield.',
	bones: [
		{ name: 'comb', parent: 'head', at: [0, -8.5, 0], boxes: [{ id: 'rail', from: [-0.5, -1, -4.5], size: [1, 1, 9] }, { id: 'hair', from: [-0.5, -4, -5], size: [1, 3, 10] }] },
		{ name: 'hair_tail', parent: 'comb', at: [0, -3, 4.5], rot: [0.35, 0, 0], boxes: [{ id: 'hairB', from: [-0.5, 0, -0.5], size: [1, 8, 2] }] },
		{ name: 'cheeks', parent: 'head', at: [0, 0, 0], boxes: [{ id: 'cheek', from: [-4.75, -4.5, -5], size: [0.5, 4, 3] }, { id: 'cheek', from: [4.25, -4.5, -5], size: [0.5, 4, 3] }, { id: 'browr', from: [-4.5, -6.5, -5], size: [9, 1, 0.5] }, { id: 'nose', from: [-0.5, -5.5, -5], size: [1, 2.5, 0.5] }] },
		{ name: 'pauld_l', parent: 'arm_l', at: [1, 0, 0], rot: [0, 0, 0.12], boxes: [{ id: 'pa', from: [-2, -2.75, -2.75], size: [5, 3.5, 5.5] }] },
		{ name: 'shield', parent: 'arm_l', at: [3.25, 6, 0], boxes: [{ id: 'shield', from: [0, -5.5, -5.5], size: [0.5, 11, 11] }, { id: 'boss', from: [0.5, -1.5, -1.5], size: [1, 3, 3] }] },
		grip('r', [{ id: 'pole', from: [-0.5, -17, -0.5], size: [1, 25, 1] }, { id: 'collar', from: [-0.75, -18, -0.75], size: [1.5, 1.5, 1.5] }, { id: 'blade', from: [-1, -22, -0.25], size: [2, 4, 0.5] }, { id: 'point', from: [-1, -24, -0.25], size: [2, 2, 0.5] }]),
	],
	extra: c => {
		switch (c.id) {
			case 'rail': return [c.f === 'up' ? BRONZE.l : BRONZE.d];
			case 'hair': case 'hairB': return !c.side ? [CLOTH.l] : (c.id === 'hair' && c.y === 0 && c.x % 3 === 0) || (c.id === 'hairB' && c.y > 13 && c.x % 2) ? null : [[CLOTH.m, CLOTH.l, CLOTH.d, CLOTH.m, CLOTH.k][(c.x * 3 + (c.y >> 2)) % 5]];
			case 'cheek': return (c.f === 'left' || c.f === 'right') && c.y > 5 && (c.f === 'right' ? 5 - c.x : c.x) > 3 ? null : [c.y === 0 || c.x === 0 ? BRONZE.l : c.y === c.h - 1 ? BRONZE.d : metal(c, BRONZE)];
			case 'browr': case 'nose': return [c.y === 0 ? BRONZE.l : c.id === 'browr' && c.x % 6 === 2 ? BRONZE.k : BRONZE.m];
			case 'pa': return paintPauld(c, LEA, BRONZE);
			case 'shield': return disc(c, 11, (q, x, y, c2) => c2.f === 'right' ? (Math.abs(y) < 1.6 ? LEA.l : c2.x % 5 === 0 ? LEA.k : LEA.d) : q > 9.4 ? BRONZE.m : q > 8.6 ? BRONZE.k : (Math.abs(Math.atan2(y, x) * 8 / Math.PI % 2) < 1) ? metal(c2, CRIM) : q > 5 && Math.hypot(Math.abs(x) - 5, Math.abs(y) - 5) < 1 ? BRONZE.l : metal(c2, H({ m: '#C9A15A', l: '#E9CB8A', d: '#94703A' })));
			case 'boss': return [c.x === 0 || c.y === 0 ? BRONZE.l : metal(c, BRONZE)];
			case 'pole': return pole(c); case 'collar': return [c.y === 0 ? BRONZE.l : BRONZE.m]; case 'blade': return edge(c, STEEL); case 'point': return tip(c, STEEL);
		} throw new Error(c.id);
	},
	skin: c => {
		if (c.part === 'head') { if (c.layer === 'base') return martian(c); if (c.f === 'down' || c.f === 'front' && c.y > 3) return null; if (c.f === 'up') return [Math.abs(c.x - 7.5) < 2 ? BRONZE.d : metal(c, BRONZE)]; if (c.f === 'front') return [c.y === 3 ? BRONZE.k : metal(c, BRONZE)]; if (c.f === 'back' ? c.y > 13 : c.y > 10) return null; return [c.y === (c.f === 'back' ? 13 : 10) ? BRONZE.l : c.y === 5 ? BRONZE.k : c.y === 4 ? BRONZE.l : metal(c, BRONZE)]; }
		if (c.layer === 'base') return [c.part === 'leg_r' || c.part === 'leg_l' ? (c.side && c.y < 7 ? CLOTH[c.x % 4 === 0 ? 'd' : 'm'] : flesh(c, MART)) : flesh(c, MART)];
		if (c.part === 'body') {
			if (c.f === 'up') return [LEA.m]; if (!c.side) return null; const b = belt(c, 18); if (b) return b; if (c.y > 21) return strips(c, 23);
			if (c.f === 'front') { const d = c.x + c.y * 0.55; if (c.y < 12 && c.x > 6) return [c.y === 11 || c.x === 7 ? BRONZE.d : c.y === 1 ? BRONZE.l : c.y === 6 && c.x > 9 && c.x < 13 ? BRONZE.l : c.x % 6 === 3 && c.y % 8 === 3 ? BRONZE.k : metal(c, BRONZE)]; if (Math.abs(d - 9) < 1.4) return [Math.abs(d - 9) < 0.6 ? LEA.l : LEA.d]; return null; }
			if (c.f === 'left' && c.y < 12) return [c.y === 11 ? BRONZE.d : metal(c, BRONZE)]; if (c.f === 'back' && Math.abs(c.x - 15 + c.y * 0.8) < 1.5) return [LEA.m]; return null;
		}
		if (c.limb === 'arm') return c.part === 'arm_r' ? bracer(c, 13, 18, LEA, BRONZE) : bracer(c, 12, 18, BRONZE, BRONZE);
		return strips(c, 8) || boot(c, 14, LEA, BRONZE);
	},
};
// ================================================================== Guard: closed crimson helm, lamellar, cloak, halberd (also takes prisoners and drives chariots)
const guard = {
	name: 'mars_guard', fn: 'guard', doc: 'Guard: a closed helm with horns and a fan, layered pauldrons, a cloak, a halberd.',
	bones: [
		{ name: 'helm', parent: 'head', at: [0, 0, 0], boxes: [{ id: 'beak', from: [-1, -6, -5.5], size: [2, 5.5, 1.5] }, { id: 'browg', from: [-4.75, -7, -5.25], size: [9.5, 1.5, 1] }, { id: 'neckg', from: [-4.5, -2, 3.5], size: [9, 2.5, 1.5] }] },
		...[-0.7, -0.35, 0, 0.35, 0.7].map((a, i) => ({ name: 'fan' + i, parent: 'head', at: [Math.sin(a) * 2, -8 - Math.cos(a), 1], rot: [0.2, 0, a], boxes: [{ id: 'fan', from: [-0.75, -5, 0], size: [1.5, 5, 0.5] }] })),
		...pauld('pg', { lip: true }),
		{ name: 'cloak', parent: 'body', at: [0, 0.5, 2.5], rot: [0.1, 0, 0], boxes: [{ id: 'cloak', from: [-5, 0, 0], size: [10, 18, 0.5] }] },
		grip('r', [{ id: 'pole', from: [-0.5, -18, -0.5], size: [1, 27, 1] }, { id: 'axe', from: [-0.25, -18, -5], size: [0.5, 6, 4.5] }, { id: 'hook', from: [-0.25, -16.5, 0.5], size: [0.5, 2.5, 2.5] }, { id: 'spike', from: [-0.5, -22, -0.25], size: [1, 4, 0.5] }]),
	],
	extra: c => {
		switch (c.id) {
			case 'beak': return [c.f === 'front' && c.x === 1 ? BRONZE.l : c.f === 'front' && c.y > 6 && c.y % 2 ? BLACK : BRONZE.m]; case 'browg': return [c.y === 2 ? BRONZE.k : c.x % 5 === 2 ? BRONZE.l : BRONZE.m]; case 'neckg': return [c.y % 2 ? CRIM.k : metal(c, CRIM)];
			case 'fan': return !c.side ? [BRONZE.l] : [c.y < 2 ? BRONZE.l : c.x === 1 ? CRIM.l : c.y > 7 ? BRONZE.d : CRIM.m];
			case 'pg': case 'pg2': return paintPauld(c, CRIM, BRONZE);
			case 'cloak': { if (!c.side) return [CLOTH.d]; if (c.y > 29 && hash(c.x >> 1, 4, 8) * 8 < c.y - 28) return null; if (c.f !== 'back') return [c.x % 5 ? CLOTH.k : BLACK]; const u = c.x - 8, v = c.y - 17, r = Math.hypot(u, v), a = u - 3, b = -v - 3; return [r < 5 && r > 3.6 || a > 0 && Math.abs(a - b) < 1 && a < 7 || a < 7.5 && a > 2.5 && b > 5.6 && b < 7.2 || b < 7.2 && b > 1.6 && a > 5.6 && a < 7.2 ? BRONZE.m : c.y < 2 ? BRONZE.d : [CLOTH.m, CLOTH.l, CLOTH.m, CLOTH.d, CLOTH.k][c.x % 5]]; }
			case 'pole': return pole(c); case 'axe': { if (c.f !== 'left' && c.f !== 'right') return [STEEL.l]; const X = c.f === 'right' ? c.x : c.w - 1 - c.x, r = Math.abs(c.y - 5.5); return r > 2 + X * 0.55 ? null : [X > 7 ? STEEL.l : X === 7 ? STEEL.d : r < 1.2 && X > 2 ? CRIM.m : metal(c, STEEL)]; } case 'hook': { if (c.f !== 'left' && c.f !== 'right') return null; const X = c.f === 'right' ? c.w - 1 - c.x : c.x; return c.y > X - 1 && c.y < 5 - X * 0.2 ? [STEEL.m] : null; } case 'spike': return tip(c, STEEL);
		} throw new Error(c.id);
	},
	skin: c => {
		if (c.part === 'head') {
			if (c.layer === 'base') return c.f === 'front' && (c.y === 6 || c.y === 7) && (c.x > 1 && c.x < 6 || c.x > 9 && c.x < 14) ? (c.y === 6 ? [hex('#FFE08A'), G.amber, true] : [hex('#C9741A'), G.amberD, true]) : [BLACK];
			if (c.f === 'down') return null; if (c.f === 'front') { if (c.y >= 5 && c.y <= 8 && c.x > 0 && c.x < 15 && Math.abs(c.x - 7.5) > 1.5) return c.y === 5 || c.y === 8 ? [BLACK] : null; if (c.y > 9 && Math.abs(c.x - 7.5) < 5 && c.x % 2 === 0 && c.y < 14) return [BLACK]; return [c.y === 9 || c.x === 2 || c.x === 13 ? BRONZE.m : metal(c, CRIM)]; }
			if (c.f === 'up') return [Math.abs(c.x - 7.5) < 1.5 ? BRONZE.m : c.y % 5 === 0 ? CRIM.k : metal(c, CRIM)]; const X = c.f === 'right' ? 15 - c.x : c.x; return [c.y === 15 ? BRONZE.d : c.y === 14 ? BRONZE.l : c.y === 9 ? BRONZE.k : c.f !== 'back' && X === 5 ? CRIM.k : metal(c, CRIM)];
		}
		if (c.layer === 'base') return [c.limb === 'arm' && c.side && c.y > 5 && c.y < 13 ? ((c.x + c.y) % 2 ? STEEL.d : STEEL.k) : c.limb === 'leg' && c.side && c.y < 14 ? CLOTH[c.x % 4 === 0 ? 'k' : c.x % 4 === 2 ? 'm' : 'd'] : c.part === 'body' ? CLOTH.k : flesh(c, MART)];
		if (c.part === 'body') { if (c.f === 'up') return [CRIM.d]; if (!c.side) return null; const b = belt(c, 17); if (b) return b; if (c.y > 20) return strips(c, 23, CLOTH); const u = Math.abs(c.x - 7.5); if (c.f === 'front' && Math.hypot(u, c.y - 6) < 3.2) return Math.hypot(u, c.y - 6) < 1.5 ? [hex('#FFB27A'), G.red, true] : [Math.hypot(u, c.y - 6) < 2.4 ? BRONZE.k : BRONZE.l]; return [c.y % 4 === 3 ? CRIM.k : c.y % 4 === 0 ? CRIM.l : (c.x + (c.y >> 2) * 2) % 4 === 0 ? CRIM.d : metal(c, CRIM)]; }
		if (c.limb === 'arm') return bracer(c, 12, 19, CRIM, BRONZE) || (c.f === 'down' || c.side && c.y > 19 ? [c.side && c.x % 2 ? LEA.k : LEA.d] : null);
		return strips(c, 9, CLOTH) || boot(c, 12, CRIM, BRONZE);
	},
};
// ================================================================== the Prisoners
// Urgh: blue-grey stone hide, one broken horn, a ball and chain
const STONE = H({ m: '#5E6C7C', l: '#93A3B0', d: '#3E4856', k: '#1D222B' });
const stone = c => { const [id, d] = plates(c.p, 21, 3.4); return d < 0.35 ? STONE.k : d < 0.6 ? STONE.d : mix(mix(STONE.d, STONE.m, 0.4 + id), STONE.l, d < 1 ? 0.45 : c.f === 'up' ? 0.35 : 0); };
const rags = (c, len, P = LEA) => c.side && c.y < len + Math.floor(hash(c.gx >> 1, 3, 9) * 5) ? [c.y === 0 ? P.k : c.x % 5 === 0 ? P.d : c.x % 5 === 2 ? P.l : P.m] : null;
const NUM = ['.kkk..kkk.', '.k.k....k.', '.k.k...k..', '.k.k..k...', '.kkk..kkk.'];
const brute = {
	name: 'prisoner_brute', fn: 'brute', doc: 'Prisoner, the brute: stone brow and shoulder slabs, a broken horn, a ball and chain.',
	bones: [
		{ name: 'brow', parent: 'head', at: [0, 0, 0], boxes: [{ id: 'browb', from: [-4.5, -7, -5.5], size: [9, 2, 2] }, { id: 'jawb', from: [-4.5, -2.5, -5.5], size: [9, 3, 5] }, { id: 'fang', from: [-3.5, -4, -5.25], size: [1, 2, 1] }, { id: 'fang', from: [2.5, -4, -5.25], size: [1, 2, 1] }] },
		{ name: 'horn_r', parent: 'head', at: [-3.5, -7.5, -1], rot: [-0.3, 0, -0.5], boxes: [{ id: 'hornb', from: [-1, -3, -1], size: [2, 3, 2] }] },
		{ name: 'horn_l', parent: 'head', at: [3.5, -7.5, -1], rot: [-0.3, 0, 0.5], boxes: [{ id: 'hornb', from: [-1, -3, -1], size: [2, 3, 2] }] }, { name: 'horn_tip', parent: 'horn_l', at: [0, -2.75, 0], rot: [-0.4, 0, -0.5], boxes: [{ id: 'hornt', from: [-0.5, -4, -0.5], size: [1, 4, 1] }] },
		...both('slab', (n, s, k) => ({ name: n, parent: 'arm_' + s, at: [k, 0, 0], rot: [0, 0, k * 0.2], boxes: [{ id: 'slab', from: [s === 'r' ? -3.25 : -1.75, -3.5, -3], size: [5, 4, 6] }] })), { name: 'hump', parent: 'body', at: [0, 0, 2], rot: [0.15, 0, 0], boxes: [{ id: 'hump', from: [-4, -0.5, -0.5], size: [8, 6, 2.5] }] },
		grip('r', [{ id: 'link', from: [-0.5, -2.5, -0.25], size: [1, 2.5, 0.5] }], 'weapon', 1.8), { name: 'chain2', parent: 'weapon', at: [0, -2.25, 0], rot: [0.5, 0, 0], boxes: [{ id: 'link2', from: [-0.25, -2.5, -0.5], size: [0.5, 2.5, 1] }] }, { name: 'chain3', parent: 'chain2', at: [0, -2.25, 0], rot: [0.4, 0, 0], boxes: [{ id: 'link', from: [-0.5, -2.5, -0.25], size: [1, 2.5, 0.5] }, { id: 'ball', from: [-2.5, -7, -2.5], size: [5, 5, 5] }, { id: 'stud', from: [-3.25, -5, -0.5], size: [0.75, 1, 1] }, { id: 'stud', from: [2.5, -5, -0.5], size: [0.75, 1, 1] }, { id: 'stud', from: [-0.5, -5, -3.25], size: [0.75, 1, 1] }] },
	],
	extra: c => { switch (c.id) { case 'fang': return [BONE.l]; case 'hornb': case 'hornt': return [c.side ? mix(BONE.k, BONE.m, 1 - (c.y + (c.id === 'hornb' ? 4 : 0)) / 12) : BONE.d]; case 'link': case 'link2': return c.side && c.w > 1 && c.y % 5 > 1 && c.y % 5 < 4 && c.x > 0 && c.x < c.w - 1 ? null : [c.y % 5 === 0 ? STEEL.l : STEEL.d]; case 'ball': return [c.x % 9 === 0 || c.y % 9 === 0 ? STEEL.k : (c.x % 4 === 2 && c.y % 4 === 2) ? STEEL.l : metal(c, STEEL)]; case 'stud': return [STEEL.l]; case 'jawb': return [c.f === 'up' ? STONE.k : c.f === 'front' && c.y === 0 ? STONE.k : stone({ ...c, p: c.p.map(v => v + 30) })]; } return [stone({ ...c, p: c.p.map(v => v + 17 + c.id.length) })]; },
	skin: c => {
		if (c.layer === 'base') { if (c.part === 'head' && c.f === 'front') { if (c.y === 6 || c.y === 7) { if (c.x === 4 || c.x === 11) return c.y === 6 ? [hex('#DFFBFF'), G.teal, true] : [hex('#4FA6C0'), G.tealD, true]; if (c.x > 1 && c.x < 14 && Math.abs(c.x - 7.5) > 1.5) return [STONE.k, null, true]; } if (c.y === 9 && Math.abs(Math.abs(c.x - 7.5) - 1.5) < 0.6) return [STONE.k]; } return [stone(c)]; }
		if (c.part === 'head') return null; if (c.part === 'body') { if (c.f === 'up' || !c.side) return null; const b = belt(c, 19, LEA, STEEL); if (b) return b; const d = Math.abs(c.x - (c.f === 'back' ? 3 + c.y * 0.6 : 12 - c.y * 0.6)); if ((c.f === 'front' || c.f === 'back') && d < 2) return [d > 1.2 ? LEA.k : c.y % 4 === 1 && d < 0.7 ? STEEL.l : LEA.m]; return null; }
		if (c.limb === 'arm') return shackle(c, 14) || null; return rags(c, 9) || shackle(c, 18);
	},
};
// Sylith: thin green insect folk, four eyes, feathered antennae, a crystal bow
const CHIT = H({ m: '#4E8A5E', l: '#8FD08A', d: '#2E5A42', k: '#12261E' });
const archer = {
	name: 'prisoner_archer', fn: 'archer', doc: 'Prisoner, the archer: antennae, back wings cut short, elbow blades, a crystal bow and quiver.',
	bones: [
		...both('ant', (n, s, k) => ({ name: n, parent: 'head', at: [k * 2, -8, -3], rot: [-0.5, 0, k * 0.45], boxes: [{ id: 'ant', from: [-0.25, -5, -0.25], size: [0.5, 5, 0.5] }] })), ...both('antb', (n, s, k) => ({ name: n, parent: 'ant_' + s, at: [0, -4.75, 0], rot: [1.1, 0, 0], boxes: [{ id: 'antb', from: [-0.75, -4, 0], size: [1.5, 4, 0.5] }] })),
		{ name: 'crestA', parent: 'head', at: [0, -7, 3], rot: [-0.5, 0, 0], boxes: [{ id: 'crA', from: [-3, -1.5, 0], size: [6, 3, 5] }] }, { name: 'mand', parent: 'head', at: [0, -1, -4], boxes: [{ id: 'mand', from: [-2.5, -1, -1.5], size: [1, 2.5, 1.5] }, { id: 'mand', from: [1.5, -1, -1.5], size: [1, 2.5, 1.5] }] },
		...both('wing', (n, s, k) => ({ name: n, parent: 'body', at: [k * 2, 1.5, 2], rot: [0.35, 0, k * -0.35], boxes: [{ id: 'wing', from: [-1.5, 0, 0], size: [3, 9, 0.5] }] })),
		...both('spur', (n, s, k) => ({ name: n, parent: 'arm_' + s, at: [k, 4, 2], rot: [0.5, 0, 0], boxes: [{ id: 'spurA', from: [-0.25, -1, 0], size: [0.5, 2, 3] }] })),
		{ name: 'quiver', parent: 'body', at: [-2, 8, 3.5], rot: [0, 0, 0.5], boxes: [{ id: 'quiver', from: [-1.25, -5, -1], size: [2.5, 8, 2] }, { id: 'shafts', from: [-1, -8, -0.75], size: [2, 3, 1.5] }] },
		grip('l', [{ id: 'bowG', from: [-0.5, -2, -0.5], size: [1, 4, 1] }], 'weapon', 1.57), ...[['up', -1], ['dn', 1]].flatMap(([q, k]) => [{ name: 'bow_' + q, parent: 'weapon_l', at: [0, k * 1.75, 0], rot: [k * 0.35, 0, 0], boxes: [{ id: 'bowA', from: [-0.5, k < 0 ? -5 : 0, -0.5], size: [1, 5, 1] }] }, { name: 'bowt_' + q, parent: 'bow_' + q, at: [0, k * 4.75, 0], rot: [k * 0.35, 0, 0], boxes: [{ id: 'bowB', from: [-0.25, k < 0 ? -4 : 0, -0.25], size: [0.5, 4, 0.5] }] }]),
	],
	extra: c => { switch (c.id) { case 'ant': return [CHIT.d]; case 'antb': return !c.side || (c.x !== 1 && c.y % 2) ? null : [c.x === 1 ? CHIT.d : CHIT.l]; case 'mand': return [c.y > 2 ? BONE.m : CHIT.k]; case 'wing': return !c.side ? null : c.y > 12 && hash(c.x, c.y >> 1, 3) < 0.45 ? null : [c.x === 0 || c.x === 5 || (c.x + c.y) % 6 === 0 ? CHIT.d : hex('#A9D8B8')]; case 'spurA': return [c.f === 'back' || c.y === 0 ? CHIT.l : CHIT.d]; case 'quiver': return [c.side && (c.y === 1 || c.y === 12) ? BRONZE.m : c.side && c.y === 6 ? LEA.k : c.x % 4 ? LEA.m : LEA.d]; case 'shafts': return !c.side ? null : c.x % 2 ? null : [c.y < 3 ? hex('#FF7A5A') : LEA.l, c.y < 3 ? G.redD : null]; case 'bowG': return [c.y % 2 ? LEA.d : LEA.m]; case 'bowA': case 'bowB': return [c.x ? hex('#B83A3A') : hex('#FF8A6A'), c.x ? null : G.red]; case 'crA': return [c.side ? CHIT.d : c.f === 'up' ? (Math.abs(c.x - 5.5) < 1 ? CHIT.l : c.y % 4 === 0 ? CHIT.k : CHIT.m) : CHIT.d]; } throw new Error(c.id); },
	skin: c => {
		const seg = (y, n) => y % n === 0 ? CHIT.k : y % n === 1 ? CHIT.l : mix(CHIT.m, CHIT.d, soft(c.p, 6, 2) * 0.7);
		if (c.layer === 'base') {
			if (c.part === 'head') { if (c.f === 'front') { const e = (x, y, r) => Math.hypot(Math.abs(c.x - 7.5) - x, c.y - y) < r; if (e(4.7, 6.5, 2.3)) return Math.hypot(Math.abs(c.x - 7.5) - 4.2, c.y - 5.8) < 1 ? [hex('#FFFFFF'), G.green, true] : [hex('#49E08A'), G.greenD, true]; if (e(1.8, 9.6, 1.1)) return [hex('#9BFFC0'), G.greenD, true]; if (e(4.7, 6.5, 3.2) || e(1.8, 9.6, 1.8)) return [CHIT.k]; if (c.y > 12 && Math.abs(c.x - 7.5) < 3) return [c.x % 2 ? BLACK : CHIT.d]; return [c.y < 3 ? CHIT.l : CHIT.m]; } return [c.f === 'down' ? CHIT.k : seg(c.y + 2, 6)]; }
			if (c.part === 'body' && c.f === 'front' && Math.abs(c.x - 7.5) < 4.5) return [c.y % 3 === 0 ? hex('#8AA06A') : hex('#C9D79A')]; return c.side ? [c.limb === 'arm' && c.y > 19 ? CHIT.k : seg(c.y, c.part === 'body' ? 5 : 8)] : [CHIT.d];
		}
		if (c.part === 'head') return null; if (c.part === 'body') { if (!c.side) return c.f === 'up' ? [LEA.d] : null; const b = belt(c, 18, LEA, STEEL); if (b) return b; if (c.y < 4) return [c.y === 3 ? LEA.k : c.x % 4 ? LEA.m : LEA.l]; const d = Math.abs(c.x - (c.f === 'back' ? 13 - c.y * 0.7 : 2 + c.y * 0.7)); return (c.f === 'front' || c.f === 'back') && d < 1.5 ? [d < 0.8 ? LEA.l : LEA.d] : null; }
		if (c.limb === 'arm') return c.part === 'arm_l' ? bracer(c, 12, 18, LEA, STEEL) : shackle(c, 15); return rags(c, 6) || shackle(c, 18);
	},
};
// Omna: a pale big-browed mind-healer with a split robe and a halo of shards
const PALE = H({ m: '#B9A9CC', l: '#E2D6EE', d: '#8472A0', k: '#42355C' }), ROBE = H({ m: '#4A3A6C', l: '#6E5A98', d: '#2E2348', k: '#191229' });
const healer = {
	name: 'prisoner_healer', fn: 'healer', doc: 'Prisoner, the healer: a swollen brow, hanging tendrils, a robe tail and floating shards.',
	bones: [
		{ name: 'dome', parent: 'head', at: [0, -6, 0.5], boxes: [{ id: 'dome', from: [-4.75, -5, -4.25], size: [9.5, 5, 9] }, { id: 'dome2', from: [-3.5, -6, -3], size: [7, 1, 6.5] }] },
		...[-3, -1, 1, 3].map((x, i) => ({ name: 'tend' + i, parent: 'head', at: [x, -1.5, -4], rot: [-0.12, 0, x * -0.03], boxes: [{ id: i % 3 ? 'tendA' : 'tendB', from: [-0.5, 0, -0.5], size: [1, i % 3 ? 5 : 3.5, 1] }] })),
		{ name: 'collar', parent: 'body', at: [0, 0, 0], boxes: [{ id: 'colr', from: [-4.75, -1.5, 1.5], size: [9.5, 3, 1.5] }] },
		{ name: 'tail', parent: 'body', at: [0, 11, 0], boxes: [{ id: 'robe', from: [-4.5, 0, -2.75], size: [9, 10, 5.5] }] },
		{ name: 'halo', parent: 'body', at: [0, -2, 6], boxes: [] }, ...[0, 1, 2, 3, 4].map(i => { const a = (i - 2) * 0.62; return { name: 'shard' + i, parent: 'halo', at: [Math.sin(a) * 9, -Math.cos(a) * 9 + 3, 0], rot: [0, 0, a], boxes: [{ id: 'shard', from: [-0.75, -2, -0.5], size: [1.5, 4, 1] }] }; }),
	],
	extra: c => { switch (c.id) { case 'dome': case 'dome2': { const v = soft(c.p, 8, 2.4); return [c.f === 'front' && c.y > 7 ? PALE.d : Math.abs(v - 0.5) < 0.05 ? hex('#A06AC8') : mix(PALE.m, PALE.l, v), Math.abs(v - 0.5) < 0.025 ? G.violetD : null]; } case 'tendA': case 'tendB': return [c.side ? (c.y % 3 === 2 ? PALE.d : mix(PALE.m, PALE.k, c.y / 14)) : PALE.k]; case 'colr': return [c.side && c.y === 0 ? BONE.d : c.x % 4 ? ROBE.m : ROBE.l]; case 'robe': return c.f === 'up' ? [ROBE.k] : c.f === 'down' ? null : c.y > 14 && hash(c.gx >> 1, 2, 12) * 6 < c.y - 14 ? null : [c.f === 'front' && Math.abs(c.x - 8.5) < 2 ? (Math.abs(c.x - 8.5) < 1 && c.y % 5 === 2 ? hex('#E6C8FF') : ROBE.d) : [ROBE.m, ROBE.l, ROBE.m, ROBE.d, ROBE.k][c.x % 5], c.f === 'front' && Math.abs(c.x - 8.5) < 1 && c.y % 5 === 2 ? G.violetD : null]; case 'shard': return [c.x ? hex('#B88AF0') : hex('#F0E0FF'), c.x ? G.violetD : G.violet]; } throw new Error(c.id); },
	skin: c => {
		if (c.layer === 'base') { if (c.part === 'head') { if (c.f === 'front') { const u = Math.abs(c.x - 7.5); if (Math.hypot((u - 3.6) / 1.5, c.y - 8) < 1.6) return c.y === 7 ? [hex('#FFFFFF'), G.violet, true] : [hex('#B070F0'), G.violetD, true]; if (Math.hypot((u - 3.6) / 1.4, c.y - 8) < 2.5) return [PALE.k]; if (u < 1 && c.y > 9 && c.y < 12) return [PALE.d]; return [c.y > 12 ? PALE.d : PALE.m]; } return [c.f === 'down' ? PALE.k : flesh(c, PALE)]; } if (c.limb === 'arm' && c.side && c.y > 15) return [c.y > 19 && c.x % 2 ? PALE.d : PALE.m]; return [ROBE[c.x % 5 === 0 ? 'k' : c.x % 5 === 2 ? 'm' : 'd']]; }
		if (c.part === 'head') return null; if (c.part === 'body') { if (!c.side) return c.f === 'up' ? [ROBE.l] : null; const b = belt(c, 18, ROBE, STEEL); if (b) return b; const u = Math.abs(c.x - 7.5); if (c.f === 'front') return u < 4 - c.y * 0.2 ? (c.y < 6 ? [PALE.d] : null) : [Math.abs(u - 4.5 + c.y * 0.2) < 0.8 ? BONE.d : ROBE[c.x % 4 === 0 ? 'k' : 'm']]; return [c.y === 17 ? ROBE.k : [ROBE.m, ROBE.l, ROBE.m, ROBE.d, ROBE.k][c.x % 5]]; }
		if (c.limb === 'arm') return !c.side ? null : c.y < 14 ? [c.y === 13 ? BONE.d : c.y === 12 ? ROBE.k : [ROBE.m, ROBE.l, ROBE.d, ROBE.m][c.x % 4]] : shackle(c, 16); return null;
	},
};
// Skarr: a black-scaled lizard with a tail, a ragged hood and two curved knives
const SCALE = H({ m: '#3A3E44', l: '#6E7478', d: '#23262B', k: '#101215' }), HOOD = H({ m: '#7A4A24', l: '#A56C38', d: '#4E2D14', k: '#2A170A' });
const blade = {
	name: 'prisoner_blade', fn: 'blade', doc: 'Prisoner, the blade: a snout under a ragged hood, a tail, two curved knives.',
	bones: [
		{ name: 'snout', parent: 'head', at: [0, -3, -4], rot: [0.08, 0, 0], boxes: [{ id: 'snout', from: [-2, -1.5, -4], size: [4, 2, 4] }, { id: 'sjaw', from: [-1.75, 0.75, -3.75], size: [3.5, 1, 4] }] },
		{ name: 'hoodtip', parent: 'head', at: [0, -8, 3], rot: [-0.5, 0, 0], boxes: [{ id: 'hoodt', from: [-2.5, -1, -1], size: [5, 4, 5] }] }, { name: 'scarf', parent: 'body', at: [2, 1, 2.5], rot: [0.5, 0, -0.2], boxes: [{ id: 'scarf', from: [-1.5, 0, 0], size: [3, 11, 0.5] }] },
		{ name: 'tail1', parent: 'body', at: [0, 10.5, 1.5], rot: [0.95, 0, 0], boxes: [{ id: 'tailA', from: [-1.5, 0, -1.5], size: [3, 6, 3] }] }, { name: 'tail2', parent: 'tail1', at: [0, 5.5, 0], rot: [0.35, 0, 0], boxes: [{ id: 'tailB', from: [-1, 0, -1], size: [2, 6, 2] }] }, { name: 'tail3', parent: 'tail2', at: [0, 5.5, 0], rot: [0.3, 0, 0], boxes: [{ id: 'tailC', from: [-0.5, 0, -0.5], size: [1, 5, 1] }] },
		...['r', 'l'].flatMap(s => [grip(s, [{ id: 'hilt', from: [-0.5, -1, -0.5], size: [1, 3, 1] }, { id: 'knA', from: [-0.25, -5, -1], size: [0.5, 4, 2] }], 'weapon', 1.4), { name: 'kn_' + s, parent: s === 'l' ? 'weapon_l' : 'weapon', at: [0, -4.75, 0], rot: [0.45, 0, 0], boxes: [{ id: 'knB', from: [-0.25, -4, -0.75], size: [0.5, 4, 1.5] }] }]),
	],
	extra: c => { const sc = () => [(c.x + (c.y >> 1) * 2) % 4 === 0 ? SCALE.k : c.y % 2 ? SCALE.m : mix(SCALE.m, SCALE.l, 0.5)]; switch (c.id) { case 'snout': return c.f === 'front' && c.y === 1 && (c.x === 2 || c.x === 5) ? [BLACK] : c.side && c.y === 3 ? (c.x % 2 ? [BONE.l] : [BLACK]) : sc(); case 'sjaw': return c.side && c.y === 0 ? (c.x % 2 ? [BLACK] : [BONE.m]) : [hex('#8A7A5A')]; case 'hoodt': return [[HOOD.m, HOOD.l, HOOD.d, HOOD.m, HOOD.k][c.x % 5]]; case 'scarf': return !c.side ? null : c.y > 16 && hash(c.x, 1, 4) * 6 < c.y - 16 ? null : [c.x % 3 === 0 ? HOOD.d : HOOD.l]; case 'hilt': return [c.y % 2 ? LEA.k : BRONZE.d]; case 'knA': case 'knB': { if (!c.side) return [STEEL.l]; if (c.f === 'front') return [hex('#FFB09A'), G.redD]; return [c.x === (c.f === 'right' ? c.w - 1 : 0) ? STEEL.l : c.id === 'knB' && c.y < 2 ? STEEL.l : metal(c, STEEL)]; } } return sc(); },
	skin: c => {
		const sc = [(c.x + (c.y >> 1) * 2) % 4 === 0 ? SCALE.k : c.y % 2 ? mix(SCALE.m, SCALE.d, soft(c.p, 4, 3)) : mix(SCALE.m, SCALE.l, 0.4)], cloth = [[HOOD.m, HOOD.l, HOOD.m, HOOD.d, HOOD.k][c.x % 5]];
		if (c.layer === 'base') { if (c.part === 'head' && c.f === 'front') { const u = Math.abs(c.x - 7.5); if (c.y === 7 && u > 2.5 && u < 5.5 || c.y === 6 && u > 4 && u < 6) return u < 4 && u > 3 ? [BLACK, null, true] : [hex('#FFD84A'), hex('#C08A10'), true]; if (c.y > 4 && c.y < 9 && u > 2 && u < 6.5) return [BLACK]; } if (c.part === 'body' && c.f === 'front' && Math.abs(c.x - 7.5) < 4) return [c.y % 3 === 0 ? hex('#6A5A3E') : hex('#A8966C')]; return sc; }
		if (c.part === 'head') { if (c.f === 'down') return null; if (c.f === 'front') { const u = Math.abs(c.x - 7.5), e = Math.hypot(u / 6.2, (c.y - 9) / 6.5); return e < 1 ? null : [e < 1.15 ? HOOD.k : HOOD.m]; } return c.side && c.y === 15 && c.x % 3 === 0 ? null : cloth; }
		if (c.part === 'body') { if (c.f === 'up') return cloth; if (!c.side) return null; if (c.y < 6 - (c.x % 4 === 0 ? 1 : 0)) return c.y === 5 ? [HOOD.k] : cloth; const b = belt(c, 18, LEA, STEEL); if (b) return b; const d = Math.abs(c.x - 14 + c.y * 0.65); return c.f === 'front' && d < 1.5 ? [c.y % 4 === 0 ? STEEL.l : LEA.m] : null; }
		if (c.limb === 'arm') return c.side && c.y > 10 && c.y < 19 ? [c.y === 18 || (c.y + c.x) % 4 === 0 ? BONE.k : (c.y + c.x) % 4 === 1 ? BONE.d : BONE.m] : null; return rags(c, 7, HOOD) || (c.side && c.y > 14 && c.y < 21 ? [(c.y + c.x) % 4 === 0 ? BONE.k : BONE.d] : null);
	},
};
// ================================================================== Dust Wraith: nobody in there any more, only sand in a dead gladiator's kit
const SAND = H({ m: '#B5703E', l: '#E0A468', d: '#7E4726', k: '#422112' });
const wraith = {
	name: 'dust_wraith', fn: 'wraith', doc: 'Dust Wraith: a cracked helm with embers inside, ragged shroud, long sand talons, no legs to speak of.',
	bones: [
		{ name: 'helmw', parent: 'head', at: [0, 0, 0], boxes: [{ id: 'browr', from: [-4.75, -6.75, -5], size: [9.5, 1, 0.5] }, { id: 'nosew', from: [-0.5, -5.75, -5], size: [1, 4, 0.5] }, { id: 'combw', from: [-0.5, -10.5, -4], size: [1, 2, 8] }] },
		{ name: 'shroud', parent: 'body', at: [0, 10, 0], boxes: [{ id: 'shr', from: [-5, 0, -3], size: [10, 10, 6] }] }, { name: 'shroud2', parent: 'shroud', at: [0, 9, 0], rot: [0.25, 0, 0], boxes: [{ id: 'shr2', from: [-3, 0, -2], size: [6, 5, 4] }] },
		{ name: 'cape', parent: 'body', at: [0, 0, 2.5], rot: [0.35, 0, 0], boxes: [{ id: 'cape', from: [-5, 0, 0], size: [10, 15, 0.5] }] },
		...both('claws', (n, s, k) => ({ name: n, parent: 'arm_' + s, at: [k, 9.5, 0], boxes: [] })), ...['r', 'l'].flatMap(s => [0, 1, 2].map(i => ({ name: `talon${i}_${s}`, parent: 'claws_' + s, at: [0, 0, -1.5 + i * 1.5], rot: [(i - 1) * 0.2, 0, (s === 'r' ? -1 : 1) * -0.12], boxes: [{ id: 'talon', from: [-0.5, 0, -0.5], size: [1, 6, 1] }] }))),
		{ name: 'pauld_l', parent: 'arm_l', at: [1, 0, 0], rot: [0, 0, 0.15], boxes: [{ id: 'paw', from: [-2, -2.75, -2.75], size: [5, 3.5, 5.5] }] },
	],
	extra: c => { const rust = H({ m: '#7A5636', l: '#AC8250', d: '#4C331F', k: '#24170E' }); switch (c.id) { case 'browr': case 'nosew': case 'combw': return [c.y === 0 ? rust.l : c.x % 5 === 3 ? rust.k : rust.m]; case 'paw': return paintPauld(c, rust, rust); case 'talon': return [c.side ? mix(SAND.d, SAND.l, c.y / 12) : SAND.l, c.side && c.y > 9 ? G.redD : null]; case 'shr': case 'shr2': case 'cape': { if (c.f === 'up') return [SAND.k]; if (c.f === 'down') return null; const L = c.id === 'cape' ? 17 : c.id === 'shr' ? 13 : 2; if (c.y > L && hash(c.gx >> 1, c.id.length, 5) * 13 < c.y - L) return null; const q = soft([c.x / 2, c.y / 5, c.f.length], 31, 1.4); return [c.id === 'cape' && c.f === 'front' ? SAND.k : q > 0.66 ? SAND.l : q < 0.3 ? SAND.k : q < 0.45 ? SAND.d : SAND.m]; } } throw new Error(c.id); },
	skin: c => {
		const rust = H({ m: '#7A5636', l: '#AC8250', d: '#4C331F', k: '#24170E' });
		const sand = () => { const q = soft([c.p[0], c.p[1] * 0.5, c.p[2]], 14, 1.2); return [q > 0.68 ? SAND.l : q < 0.3 ? SAND.k : q < 0.45 ? SAND.d : SAND.m, c.part === 'body' && c.f === 'front' && Math.hypot(c.x - 7.5, c.y - 8) < 2 + q * 3 && q < 0.42 ? G.red : null]; };
		if (c.part === 'head') { if (c.layer === 'base') { if (c.f === 'front') { const u = Math.abs(c.x - 7.5); if (Math.hypot(u - 3.5, (c.y - 7) * 1.4) < 1.5) return [hex('#FFE2A0'), G.hot, true]; if (Math.hypot(u - 3.5, (c.y - 7) * 1.2) < 2.6) return [hex('#C2451A'), G.redD, true]; } return [BLACK]; } if (c.f === 'down') return null; if (c.f === 'front') { const u = Math.abs(c.x - 7.5); if (c.y >= 5 && u > 1 && u < 6.5 && c.y < 10 || c.y >= 10 && u < 2.5) return null; return [c.y === 4 ? rust.k : metal(c, rust)]; } if (c.f === 'left' && Math.abs(c.x - 8 - (c.y % 5) + c.y * 0.4) < 1) return null; return [c.y === 13 ? rust.k : metal(c, rust)]; }
		if (c.layer === 'base') return c.limb === 'leg' ? null : sand(); if (c.part === 'body') { if (!c.side) return null; if (c.y < 10 && c.x + c.y < 13) return [c.y === 9 || c.x + c.y === 12 ? rust.k : c.x % 5 === 2 && c.y % 4 === 1 ? rust.l : metal(c, rust)]; return belt(c, 18, rust, rust); }
		if (c.limb === 'arm') return c.part === 'arm_r' ? bracer(c, 12, 17, rust, rust) : c.side && c.y > 8 && (c.x + c.y * 2) % 7 < 2 ? [BONE.d] : null; return null;
	},
};
// ================================================================== Cinderguard: black plate with the forge still in it, a two-pronged catch-pole
const CIND = H({ m: '#3A3032', l: '#6A5A58', d: '#231C1E', k: '#0F0B0C' });
const ember = c => { const [id, d] = plates(c.p, 33, 5.2); return d < 0.26 ? [hex('#FFC45A'), mix(G.red, G.hot, id), true] : d < 0.5 ? [hex('#8A2A12'), G.redD] : [d < 1.2 ? CIND.l : metal(c, CIND)]; };
const cinder = {
	name: 'cinderguard', fn: 'cinder', doc: 'Cinderguard: a furnace grille for a face, chimney stacks on the back, slab pauldrons, a catch-pole.',
	bones: [
		{ name: 'helmc', parent: 'head', at: [0, 0, 0], boxes: [{ id: 'grille', from: [-3.5, -5.5, -5.5], size: [7, 5.5, 1.5] }, { id: 'browc', from: [-4.75, -7.5, -5.25], size: [9.5, 2, 1.5] }, { id: 'crestc', from: [-1, -10, -3], size: [2, 2, 7] }] },
		...pauld('pc', { lip: true }), ...both('stack', (n, s, k) => ({ name: n, parent: 'body', at: [k * 2.25, 4, 3], rot: [-0.15, 0, k * 0.12], boxes: [{ id: 'stack', from: [-1.25, -7.5, -1], size: [2.5, 11, 2.5] }] })),
		{ name: 'apron', parent: 'body', at: [0, 11, -2.5], rot: [-0.06, 0, 0], boxes: [{ id: 'apron', from: [-2.5, 0, 0], size: [5, 9, 0.5] }] },
		grip('r', [{ id: 'polec', from: [-0.5, -15, -0.5], size: [1, 24, 1] }, { id: 'forkb', from: [-3.5, -16, -0.75], size: [7, 1.5, 1.5] }, { id: 'prong', from: [-3.5, -21, -0.5], size: [1, 5, 1] }, { id: 'prong', from: [2.5, -21, -0.5], size: [1, 5, 1] }]),
	],
	extra: c => { switch (c.id) { case 'grille': return c.f === 'front' && c.x % 3 !== 0 && c.y > 0 && c.y < 10 ? (c.y < 5 ? [hex('#FFE39A'), G.hot, true] : [hex('#FF8A2E'), G.red, true]) : [c.y === 0 ? CIND.l : CIND.d]; case 'browc': case 'crestc': return [c.y === 0 ? CIND.l : c.x % 6 === 2 ? CIND.l : CIND.m]; case 'pc': case 'pc2': return ember({ ...c, p: c.p.map(v => v + c.f.length * 3 + c.id.length * 9) }); case 'stack': return c.f === 'up' ? [hex('#FFB04A'), G.red, true] : [c.side && (c.y < 2 || c.y === 9 || c.y === 16) ? CIND.l : c.side && c.y === 2 ? CIND.k : metal(c, CIND), c.side && c.y === 12 && c.x % 2 ? G.redD : null]; case 'apron': return !c.side ? null : [c.x === 0 || c.x === 9 ? BRONZE.d : c.y % 6 === 5 ? LEA.k : c.y > 14 ? CIND.k : LEA.d]; case 'polec': return [c.side ? (c.y % 11 === 0 ? CIND.l : c.x ? CIND.k : CIND.m) : CIND.k]; case 'forkb': return [c.y === 0 ? CIND.l : CIND.m]; case 'prong': return [c.side ? mix(hex('#FFD27A'), CIND.m, c.y / 7) : hex('#FFE9B0'), c.side ? (c.y < 5 ? mix(G.hot, G.redD, c.y / 5) : null) : G.hot]; } throw new Error(c.id); },
	skin: c => {
		if (c.part === 'head') return c.layer === 'base' ? [CIND.k] : c.f === 'down' ? null : [c.side && (c.y === 8 || c.y === 15) ? CIND.l : c.y === 9 ? CIND.k : metal(c, CIND)];
		if (c.layer === 'base') return c.side && c.limb === 'arm' && c.y > 8 && c.y < 13 || c.side && c.limb === 'leg' && c.y > 8 && c.y < 13 ? [(c.x + c.y) % 2 ? CIND.l : CIND.k] : ember(c);
		if (c.part === 'body') return !c.side ? null : belt(c, 18, LEA, CIND) || (c.y < 2 ? [c.y ? CIND.k : CIND.l] : null); if (c.limb === 'arm') return bracer(c, 13, 19, CIND, CIND) || (c.side && c.y > 19 ? [c.x % 2 ? CIND.k : CIND.m] : null); return boot(c, 15, CIND, CIND);
	},
};
// ================================================================== the Twins: one mask broken in two. Phobos in black and red with two axes, Deimos in bone and gold with a glaive
const VOID = H({ m: '#2C2430', l: '#584A5C', d: '#1A141E', k: '#0B080D' });
function twin(dark) {
	const A = dark ? VOID : BONE, T = dark ? CRIM : BRONZE, K = dark ? CLOTH : H({ m: '#C9BFA6', l: '#EFE8D2', d: '#968B70', k: '#5C543F' }), S = dark ? H({ m: '#9A3A2A', l: '#C25A40', d: '#6C2519', k: '#3A120C' }) : H({ m: '#C78468', l: '#E6AC90', d: '#935A44', k: '#573022' }), side = dark ? -1 : 1, lit = dark ? G.red : G.amber, litD = dark ? G.redD : G.amberD, litC = dark ? hex('#FF8A6A') : hex('#FFE08A');
	return {
		name: dark ? 'phobos' : 'deimos', fn: dark ? 'phobos' : 'deimos', doc: dark ? 'Phobos: the left-hand horn, half a mask, two axes.' : 'Deimos: the right-hand horn, the other half, a glaive.',
		bones: [
			{ name: 'mask', parent: 'head', at: [0, 0, 0], boxes: [{ id: 'mask', from: [dark ? -4.75 : 0, -8.5, -5.25], size: [4.75, 8.5, 1] }, { id: 'mside', from: [dark ? -5 : 4, -8.5, -4.25], size: [1, 6, 5] }] },
			{ name: 'horn1', parent: 'head', at: [side * 4.5, -6.5, -1], rot: [0, 0, side * 1.1], boxes: [{ id: 'h1', from: [-1, -3.5, -1], size: [2, 3.5, 2] }] }, { name: 'horn2', parent: 'horn1', at: [0, -3.25, 0], rot: [0, 0, side * -0.75], boxes: [{ id: 'h2', from: [-0.75, -4, -0.75], size: [1.5, 4, 1.5] }] }, { name: 'horn3', parent: 'horn2', at: [0, -3.75, 0], rot: [0, 0, side * -0.4], boxes: [{ id: 'h3', from: [-0.5, -3.5, -0.5], size: [1, 3.5, 1] }] },
			{ name: 'braid', parent: 'head', at: [side * -2, -6, 4], rot: [0.25, 0, side * 0.1], boxes: [{ id: 'braid', from: [-1, 0, -0.5], size: [2, 12, 1.5] }] },
			...pauld('pt').filter(b => b.name === (dark ? 'pauld_r' : 'pauld_l')), { name: 'pspike', parent: dark ? 'pauld_r' : 'pauld_l', at: [side * 1.5, -2.5, 0], rot: [0, 0, side * 0.5], boxes: [{ id: 'h3', from: [-0.5, -3.5, -2], size: [1, 3.5, 1] }, { id: 'h3', from: [-0.5, -3.5, 1], size: [1, 3.5, 1] }] },
			{ name: 'sash', parent: 'body', at: [side * 2, 10.5, -2.5], rot: [-0.08, 0, side * -0.05], boxes: [{ id: 'sash', from: [-1.5, 0, 0], size: [3, 10, 0.5] }] }, { name: 'halfcape', parent: 'body', at: [side * 2, 0.5, 2.5], rot: [0.15, 0, side * -0.06], boxes: [{ id: 'hcape', from: [-3, 0, 0], size: [6, 16, 0.5] }] },
			...(dark ? ['r', 'l'].map(s => grip(s, [{ id: 'haft', from: [-0.5, -9, -0.5], size: [1, 13, 1] }, { id: 'axeT', from: [-0.25, -9.5, -5], size: [0.5, 6, 4.5] }, { id: 'backT', from: [-0.5, -8, 0.5], size: [1, 2, 2] }]))
				: [grip('r', [{ id: 'haftL', from: [-0.5, -13, -0.5], size: [1, 26, 1] }, { id: 'glA', from: [-0.25, -19, -1.5], size: [0.5, 6, 3] }, { id: 'collar', from: [-0.75, -13.5, -0.75], size: [1.5, 1.5, 1.5] }, { id: 'butt', from: [-0.75, 12.5, -0.75], size: [1.5, 2, 1.5] }]), { name: 'glB', parent: 'weapon', at: [0, -18.75, 0.25], rot: [0.35, 0, 0], boxes: [{ id: 'glB', from: [-0.25, -6, -1.25], size: [0.5, 6, 2.5] }] }]),
		],
		extra: c => {
			const bl = B => { if (!c.side) return [B.l]; if (c.f === 'front') return [litC, lit]; return [c.x === (c.f === 'right' ? c.w - 1 : 0) ? litC : metal(c, STEEL), c.x === (c.f === 'right' ? c.w - 1 : 0) ? litD : null]; };
			switch (c.id) {
				case 'mask': { if (c.f !== 'front') return [c.f === 'back' ? BLACK : A.d]; const X = dark ? 8 - Math.min(8, c.x) : c.x, jag = [0, 1, 0, 1, 1, 0, 2, 1, 0, 1, 2, 1, 0, 0, 1, 2, 1][c.y]; if (X < jag) return null; if (c.y > 5 && c.y < 9 && X > 1 && X < 7 && c.y - 5 > (X - 1) * 0.15) return c.y === 7 ? [litC, lit, true] : [BLACK, null, true]; if (c.y > 11 && c.y < 15 && X < 6) return X % 2 ? [BONE.l] : [BLACK]; if (Math.abs(c.y - 3 - X * 0.2) < 0.6 || X === 7 && c.y > 8) return [T.m]; return [X === jag ? A.l : metal(c, A)]; }
				case 'mside': return [c.y === 11 ? T.d : metal(c, A)]; case 'h1': case 'h2': case 'h3': return [c.side ? mix(dark ? VOID.l : BONE.l, dark ? VOID.k : BONE.d, (c.y + (c.id === 'h1' ? 8 : c.id === 'h2' ? 3 : 0)) / 15) : A.l]; case 'braid': return [c.side && c.y % 7 === 5 ? T.l : (c.x + c.y) % 3 === 0 ? BLACK : dark ? hex('#3A2226') : hex('#E8DCC0')];
				case 'pt': return paintPauld(c, A, T); case 'sash': case 'hcape': return !c.side ? null : c.y > (c.id === 'sash' ? 15 : 26) && hash(c.x >> 1, c.id.length, 6) * 6 < c.y - (c.id === 'sash' ? 15 : 26) ? null : [c.y < 2 ? T.m : c.id === 'sash' && (c.x === 0 || c.x === 5) ? T.d : [K.m, K.l, K.m, K.d, K.k][c.x % 5]];
				case 'haft': case 'haftL': return pole(c, T); case 'collar': case 'butt': return [c.y === 0 ? T.l : T.m]; case 'axeT': { if (c.f !== 'left' && c.f !== 'right') return c.f === 'front' ? [litC, lit] : null; const X = c.f === 'right' ? c.x : c.w - 1 - c.x, Y = c.y - 5.5; return Math.abs(Y) > 1.6 + X * 0.55 ? null : X > 7 ? [litC, lit] : [X === 6 ? A.k : metal(c, dark ? STEEL : BRONZE)]; } case 'backT': return [c.x ? STEEL.d : STEEL.l]; case 'glA': case 'glB': return bl(STEEL);
			} throw new Error(c.id);
		},
		skin: c => {
			const half = c.part === 'body' && (c.f === 'front' ? (dark ? c.x < 8 : c.x > 7) : c.f === 'back' ? (dark ? c.x > 7 : c.x < 8) : c.f === (dark ? 'right' : 'left'));
			if (c.part === 'head') { if (c.layer === 'base') return martian(c, MFACE, S); if (c.f === 'down' || c.f === 'front') return null; const hair = dark ? hex('#3A2226') : hex('#E8DCC0'); if (c.f === 'up') return [c.x % 3 ? hair : mul(hair, 0.7)]; if (c.f !== 'back' && (c.f === 'right' ? 15 - c.x : c.x) < 5 + (c.y >> 2) || c.y > 12 - (c.x % 3)) return null; return [c.x % 3 ? hair : mul(hair, 0.7)]; }
			if (c.layer === 'base') return [c.limb === 'leg' && c.side && c.y < 14 ? K[c.x % 4 === 0 ? 'k' : 'd'] : flesh(c, S)];
			if (c.part === 'body') { if (!c.side) return null; const b = belt(c, 18, LEA, T); if (b) return b; if (c.y > 21) return strips(c, 23, LEA, T); if (half) { const e = c.f === 'front' && (c.x === 7 || c.x === 8) || c.y === 17; return [e ? T.m : c.y === 1 ? T.l : c.y > 9 && c.y % 3 === 0 ? A.k : c.y === 9 ? T.d : metal(c, A)]; } const d = c.f === 'front' ? Math.abs(Math.abs(c.x - 7.5) - 7.5 + c.y * 0.6) : 9; return d < 1.2 ? [c.y % 4 === 1 ? T.l : LEA.m] : null; }
			if (c.limb === 'arm') { const main = c.part === (dark ? 'arm_r' : 'arm_l'); return main ? bracer(c, 10, 19, A, T) : c.side && c.y > 12 && c.y < 19 ? [(c.x + c.y) % 4 === 0 ? K.k : K.m] : c.side && (c.y === 6 || c.y === 8) ? [dark ? BONE.m : CRIM.m] : null; }
			return strips(c, 8, LEA, T) || boot(c, 12, A, T);
		},
	};
}
const MOBS = [recruit, guard, brute, archer, healer, blade, wraith, cinder, twin(true), twin(false)];
for (const m of MOBS) m.tex = paint(m);
module.exports = { MOBS };
if (require.main === module) {
	const OUT = path.join(ROOT, 'src/main/resources/assets/projecthero/textures/entity/mars'); fs.mkdirSync(OUT, { recursive: true });
	for (const m of MOBS) { PNG.write(path.join(OUT, m.name + '.png'), TW, TH, m.tex.tex); PNG.write(path.join(OUT, m.name + '_glow.png'), TW, TH, m.tex.glow); }
	fs.writeFileSync(path.join(ROOT, 'src/client/java/com/projecthero/mod/client/space/mars/fighters/MarsFighterMeshes.java'), `package com.projecthero.mod.client.space.mars.fighters;

import java.util.function.Consumer;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * v0.18.2 Mars: the gladiators' 3D parts (weapons included), hung on the player model's limbs. Generated with the skins by
 * {@code scratchpad/mars_fighters/people.js}: change them there.
 */
final class MarsFighterMeshes {
	private MarsFighterMeshes() {
	}

	static ModelLayerLocation layer(String name) {
		return new ModelLayerLocation(ProjectHeroMod.id(name), "main");
	}

	static void initialize() {
${MOBS.map(m => `\t\tregister("${m.name}", MarsFighterMeshes::${m.fn});`).join('\n')}
	}

	private static void register(String name, Consumer<PartDefinition> parts) {
		EntityModelLayerRegistry.registerModelLayer(layer(name), () -> {
			MeshDefinition mesh = PlayerModel.createMesh(CubeDeformation.NONE, false);
			parts.accept(mesh.getRoot());
			return LayerDefinition.create(mesh, 64, 128);
		});
	}

${MOBS.map(java).join('\n')}}
`);
	require('./people_clips.js').write(path.join(ROOT, 'src/main/java/com/projecthero/mod/space/mars/fighters/FighterClips.java'));
	console.log(MOBS.length + ' fighters written');
}
