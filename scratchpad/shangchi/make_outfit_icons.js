// v0.18.11 Shang-Chi's outfit: the four 16x16 item icons and the headband's texture (64x32, see ShangHeadband).
//   node scratchpad/shangchi/make_outfit_icons.js
const PNG = require('../pnglib.js'), path = require('path');
const A = 'src/main/resources/assets/projecthero/textures/';
const P = { '.': null, k: [14, 14, 17], K: [26, 26, 31], q: [37, 37, 43], Q: [52, 52, 60], r: [70, 11, 15], R: [112, 18, 22], m: [146, 26, 29], M: [182, 42, 39], g: [122, 84, 34], G: [190, 142, 66], Y: [226, 188, 108], w: [96, 92, 88] };
const icons = {
	shang_chi_headband: ['................', '................', '................', '....kkkkkkk.....', '..kkMMMMMMMkk...', '.kMMrrrrrrrMMk..', '.kMrkkkkkkkrMk..', '.kRMkk...kkMRk..', '.krRMMMMMMMRRkk.', '..kkRRmGmRRkkRMk', '....kkkkkkk.kRmk', '...........kRmkk', '..........kRmkMk', '..........kmkRmk', '...........k.kmk', '..............k.'],
	shang_chi_jacket: ['................', '...kkk....kkk...', '..kRMMkkkkMMRk..', '.kRMmGrKKrGmMRk.', 'kRMmMRmGgmRMmMRk', 'kGmRmMRGmRMmRmGk', 'kRgkRmMGRMmRkgRk', 'kQqkmRmgmRmMkqQk', '.kkkRmRGRmRmkkk.', '...kmRmgmRmRk...', '...kRmRGRmRmk...', '...kKqKYKqKKk...', '...krRmgmRrRk...', '...kRrRGRrRrk...', '...kkkkkkkkkk...', '................'],
	shang_chi_trousers: ['................', '...kkkkkkkkkk...', '...kKKKYYKKKk...', '...kRqQqqQqRk...', '...kRqQqqQqRk...', '...kRqqqqqqRk...', '...kRqqkkqqRk...', '...kRqQkkQqRk...', '...kRqqkkqqRk...', '...kRKqkkqKRk...', '...kRKqkkqKRk...', '...kRKKkkKKRk...', '...kRKKkkKKRk...', '...kKKKkkKKKk...', '...kkkkkkkkkk...', '................'],
	shang_chi_shoes: ['................', '................', '................', '..kkkk..kkkk....', '..kqQk..kqQk....', '..kKqk..kKqk....', '..kRMk..kRMk....', '..kKqk..kKqk....', '..kKqqk.kKqqk...', '..kKKqqkkKKqqk..', '..kKKKqkkKKKqqk.', '..kkkkkkkkkkkkk.', '..kwwwwkkwwwwwk.', '...kkkk..kkkkk..', '................', '................'],
};
for (const [n, rows] of Object.entries(icons)) {
	const d = Buffer.alloc(16 * 16 * 4);
	rows.forEach((s, y) => { if (s.length !== 16) throw n + ' row ' + y + ' ' + s.length; [...s].forEach((c, x) => { if (P[c]) { d.set([...P[c], 255], (y * 16 + x) * 4); } }); });
	PNG.write(path.join(A, 'item', n + '.png'), 16, 16, d);
}
// the band: 8 x 1.5 x 8 at (0,0) (sides on rows 8-9), the knot 2x2x1 at (0,12), the ends 2x6 at (8,12) and (14,12)
const d = Buffer.alloc(64 * 32 * 4), px = (x, y, c) => d.set([...P[c], 255], (y * 64 + x) * 4);
for (let x = 0; x < 32; x++) { px(x, 8, x % 5 === 2 ? 'M' : 'm'); px(x, 9, x % 4 === 1 ? 'r' : 'R'); }
for (const x of [11, 12]) px(x, 8, 'G'); // the front, over the brow
for (let y = 0; y < 8; y++) for (let x = 8; x < 24; x++) if (y === 0 || y === 7 || x === 8 || x === 15 || x === 16 || x === 23) px(x, y, 'r');
for (let y = 12; y < 15; y++) for (let x = 0; x < 6; x++) px(x, y, (x + y) & 1 ? 'm' : 'R');
for (const u of [8, 14]) for (let y = 12; y < 19; y++) for (let x = u; x < u + 5; x++) px(x, y, y >= 17 ? 'g' : (x + y) % 3 === 0 ? 'M' : 'm');
PNG.write(path.join(A, 'entity/shangchi/headband.png'), 64, 32, d);
console.log('ok');
