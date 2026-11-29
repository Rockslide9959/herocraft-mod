// v0.17.7 (user) Mk III Attache Fold: the procedural 16x16 Stark attache case icon (red case, gold trim, handle, latches,
// a small arc-reactor-blue lock light). Usage: node scratchpad/v0177/gen_stark_attache_icon.js <out.png>
'use strict';
const fs = require('fs');
const path = require('path');
const { encodePng } = require(path.join(__dirname, '..', 'lib_png.js'));

const W = 16, H = 16;
const px = Buffer.alloc(W * H * 4);
const set = (x, y, [r, g, b, a = 255]) => { if (x < 0 || y < 0 || x >= W || y >= H) return; const i = (y * W + x) * 4; px[i] = r; px[i + 1] = g; px[i + 2] = b; px[i + 3] = a; };
const OUT = [38, 10, 10];
const RED = [176, 26, 22], RED_HI = [214, 52, 40], RED_LO = [120, 16, 14];
const GOLD = [236, 186, 58], GOLD_HI = [255, 226, 120], GOLD_LO = [170, 120, 30];
const HANDLE = [64, 56, 52], HANDLE_HI = [110, 100, 92];
const ARC = [140, 230, 255];

// handle (rows 2-4)
for (let x = 5; x <= 10; x++) set(x, 2, x === 5 || x === 10 ? OUT : HANDLE_HI);
for (const x of [5, 10]) { set(x, 3, OUT); set(x, 4, OUT); }
for (const x of [6, 9]) { set(x, 3, HANDLE); set(x, 4, HANDLE); }
set(7, 3, [0, 0, 0, 0]); set(8, 3, [0, 0, 0, 0]);
// case body rows 5-13, cols 1-14
for (let y = 5; y <= 13; y++) {
	for (let x = 1; x <= 14; x++) {
		const edge = y === 5 || y === 13 || x === 1 || x === 14;
		let c = RED;
		if (y === 6) c = RED_HI;
		if (y >= 12 || x === 13) c = RED_LO;
		if (x === 2 && y > 5 && y < 13) c = RED_HI;
		set(x, y, edge ? OUT : c);
	}
}
// gold trim line across the lid seam (row 8) and gold corners
for (let x = 2; x <= 13; x++) set(x, 8, x % 4 === 0 ? GOLD_HI : GOLD);
for (let x = 2; x <= 13; x++) set(x, 9, GOLD_LO);
for (const [x, y] of [[2, 6], [13, 6], [2, 12], [13, 12]]) set(x, y, GOLD);
// latches (gold) at x 4 and 11, rows 7-9
for (const x of [4, 11]) { set(x, 7, GOLD_HI); set(x, 8, GOLD_LO); set(x, 9, GOLD_LO); set(x, 10, OUT); }
// lock light in the middle
set(7, 10, ARC); set(8, 10, ARC); set(7, 11, [70, 150, 190]); set(8, 11, [70, 150, 190]);
fs.writeFileSync(process.argv[2], encodePng(W, H, px));
console.log('wrote', process.argv[2]);
