// v0.18.11 Shang-Chi's two outfits, cut out of the two skins the user picked: clothes only, every face, hair and skin texel is left out so the
// wearer's own shows. Out: suit(_slim).png (four pieces), film_suit(_slim).png (top and trousers), headband.png (see ShangHeadband).
//   four pieces: https://www.planetminecraft.com/skin/shang-chi-6774302      film suit: https://www.planetminecraft.com/skin/shang-chi-mcu-5227475
//   node scratchpad/shangchi/make_suit.js
const PNG = require('../pnglib.js'), path = require('path');
const OUT = 'src/main/resources/assets/projecthero/textures/entity/shangchi/', IN = path.join(__dirname, 'skins/');
const hex = (d, i) => d.subarray(i, i + 3).toString('hex'), at = (x, y) => (y * 64 + x) * 4;
const SKIN = {
	film: 'f7c29a fdceab f3b98c ffd5b4 ffdcbe f1ac75 ffe6d1'.split(' '),
	set: 'cf8350 c77b4a c17747 b97246 d48a59 c97f4d d99367 b77143 874137 813a31'.split(' '),
};
const SHOE = 'f2f2f2 e6e6e6 d9d9d9 cccccc bfbfbf'.split(' ');
const ARMS = [[40, 16], [32, 48], [40, 32], [48, 48]], LEGS = [[0, 16], [16, 48], [0, 32], [0, 48]];

/** The clothes of a wide skin; {@code bareFrom}: the first arm row (0 = shoulder) that is his own, {@code shoesOff}: the ankle row and soles too. */
function clothes(file, skin, bareFrom, shoesOff) {
	const { px } = PNG.read(IN + file), d = Buffer.from(px);
	const clear = (x, y, w, h) => { for (let j = y; j < y + h; j++) for (let i = x; i < x + w; i++) d.fill(0, at(i, j), at(i, j) + 4); };
	clear(0, 0, 64, 16); // head and hat
	for (const [u, v] of ARMS) { clear(u, v + 4 + bareFrom, 16, 12 - bareFrom); clear(u + 8, v, 4, 4); }
	if (shoesOff) for (const [u, v] of LEGS) { clear(u, v + 15, 16, 1); clear(u + 8, v, 4, 4); }
	for (let y = 0; y < 64; y++) for (let x = 0; x < 64; x++) {
		const i = at(x, y);
		if (d[i + 3] && (skin.includes(hex(d, i)) || (shoesOff && SHOE.includes(hex(d, i))))) throw `${file}: skin or shoe left at ${x},${y}`;
	}
	return d;
}

/** Three-pixel arms: the front / back / top / bottom faces lose the one of the two middle columns that differs least from its neighbours. */
function slim(src) {
	const d = Buffer.from(src);
	for (const [u, v] of ARMS) {
		const dif = c => { let s = 0; for (let y = v + 4; y < v + 16; y++) for (const x of [u + 4 + c, u + 15 - c]) for (const n of [-1, 1]) for (let k = 0; k < 4; k++) s += Math.abs(src[at(x, y) + k] - src[at(x + n, y) + k]); return s; };
		const c = dif(1) <= dif(2) ? 1 : 2, mid = [0, 1, 2, 3].filter(q => q !== c), rev = [0, 1, 2, 3].filter(q => q !== 3 - c);
		for (let y = v; y < v + 16; y++) for (let x = u; x < u + 16; x++) d.fill(0, at(x, y), at(x, y) + 4);
		const put = (x, y, sx) => src.copy(d, at(x, y), at(sx, y), at(sx, y) + 4);
		for (let y = v; y < v + 4; y++) for (let q = 0; q < 3; q++) { put(u + 4 + q, y, u + 4 + mid[q]); put(u + 7 + q, y, u + 8 + mid[q]); }
		for (let y = v + 4; y < v + 16; y++) {
			for (let q = 0; q < 4; q++) { put(u + q, y, u + q); put(u + 7 + q, y, u + 8 + q); }
			for (let q = 0; q < 3; q++) { put(u + 4 + q, y, u + 4 + mid[q]); put(u + 11 + q, y, u + 12 + rev[q]); }
		}
	}
	return d;
}

const film = clothes('suit1_mcu_5227475.png', SKIN.film, 7, true), set = clothes('set2_shang_chi_6774302.png', SKIN.set, 11, false);
for (const [n, d] of [['film_suit', film], ['suit', set]]) { PNG.write(OUT + n + '.png', 64, 64, d); PNG.write(OUT + n + '_slim.png', 64, 64, slim(d)); }

// ---- the headband: the red cloth round the skin's head, texel for texel. It is two boxes (front 8x2x2 at 0,0 on rows 9-10, back 8x2x6 at 0,8 on
// rows 10-11), their tops and undersides plain dark cloth; the knot and the two hanging ends are boxes of their own
const RED = '730b0b 660909 941010 800c0c 5a0707'.split(' '), src = PNG.read(IN + 'set2_shang_chi_6774302.png').px, b = Buffer.alloc(64 * 32 * 4);
const strip = (x, y, sx, sy, w) => { for (let j = 0; j < 2; j++) for (let i = 0; i < w; i++) { const q = at(sx + i, sy + j); if (!RED.includes(hex(src, q))) throw 'not cloth: ' + (sx + i) + ',' + (sy + j); src.copy(b, at(x + i, y + j), q, q + 4); } };
const p = (x, y, c) => b.set([...Buffer.from(RED[c], 'hex'), 255], at(x, y));
for (let y = 0; y < 4; y++) for (let x = 0; x < 20; x++) p(x, y, 1);
for (let y = 8; y < 16; y++) for (let x = 0; x < 28; x++) p(x, y, 1);
strip(0, 2, 6, 9, 2); strip(2, 2, 8, 9, 8); strip(10, 2, 16, 9, 2); // front piece: right, brow, left
strip(0, 14, 0, 10, 6); strip(14, 14, 18, 10, 6); strip(20, 14, 24, 10, 8); // back piece: right, left, back
for (let y = 16; y < 19; y++) for (let x = 0; x < 6; x++) p(x, y, (x + y) & 1 ? 0 : 3);
for (const u of [8, 14]) for (let y = 16; y < 21; y++) for (let x = u; x < u + 5; x++) p(x, y, y === 20 ? 4 : [2, 0, 3, 1][(x + 2 * y) & 3]);
PNG.write(OUT + 'headband.png', 64, 32, b);
console.log('ok');
