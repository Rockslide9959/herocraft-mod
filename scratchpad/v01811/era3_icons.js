// v0.18.11 Era III blueprint icons: the Mk IX blueprint's sheet without its flame, a small gem in the suit's colours and the Mark in
// Roman numerals (shown number, not the id: mark_14 = XIII, mark_15 = XIV). node scratchpad/v01811/era3_icons.js [preview.png]
const P = require('../pnglib.js'), T = 'src/main/resources/assets/projecthero/textures/item/';
const S = { mark_11: ['XI', [47, 144, 212], [163, 255, 255]], mark_12: ['XII', [30, 32, 46], [255, 52, 58]],
	mark_14: ['XIII', [240, 243, 247], [255, 176, 84]], mark_15: ['XIV', [200, 40, 34], [242, 207, 138]],
	mark_16: ['XVI', [170, 26, 18], [255, 168, 72]], mark_17: ['XVII', [110, 8, 8], [127, 228, 255]], mark_18: ['XVIII', [184, 200, 216], [244, 251, 255]],
	mark_19: ['XIX', [190, 28, 60], [53, 232, 255]], mark_20: ['XX', [24, 24, 26], [255, 208, 32]] };
for (const id of process.argv[3] ? Object.keys(S).filter(k => !process.argv[3].split(',').includes(k)) : []) delete S[id];
const G = { X: ['101', '101', '010', '101', '101'], I: ['1', '1', '1', '1', '1'], V: ['101', '101', '101', '101', '010'] };
for (const [id, [num, a, b]] of Object.entries(S)) {
	const s = P.read(T + 'mark_9_blueprint.png'), px = s.px;
	const put = (x, y, c) => px.set([...c, 255], (y * 16 + x) * 4), get = (x, y) => [...px.subarray((y * 16 + x) * 4, (y * 16 + x) * 4 + 3)];
	const paper = get(7, 9);
	for (let y = 9; y < 14; y++) for (let x = 2; x < 14; x++) put(x, y, paper);
	// widths: letters 3 or 1 wide, one pixel apart; right-aligned to x 13
	const w = [...num].reduce((n, c) => n + G[c][0].length + 1, -1);
	let x = Math.max(2, 14 - w); // (XVIII fills the sheet)
	for (const c of num) { G[c].forEach((r, y) => [...r].forEach((v, i) => { if (v === '1') put(x + i, 9 + y, [238, 245, 255]); })); x += G[c][0].length + 1; }
	if (w < 10) { put(2, 10, a); put(3, 10, a); put(2, 11, a); put(3, 11, b); put(2, 12, a); put(3, 12, a); }
	P.write(T + id + '_blueprint.png', 16, 16, px);
}
if (process.argv[2]) {
	const n = Object.keys(S).flatMap(s => ['helmet', 'chestplate', 'leggings', 'boots'].map(p => 'iron_man_' + s + '_' + p).concat(s + '_blueprint'));
	const Z = 8, C = 17 * Z, W = 5 * C, H = 4 * C, o = Buffer.alloc(W * H * 4, 70);
	n.forEach((f, i) => { const s = P.read(T + f + '.png'), ox = i % 5 * C, oy = (i / 5 | 0) * C; for (let y = 0; y < 16 * Z; y++) for (let x = 0; x < 16 * Z; x++) { const p = ((y / Z | 0) * 16 + (x / Z | 0)) * 4; if (s.px[p + 3] > 9) s.px.copy(o, ((oy + y) * W + ox + x) * 4, p, p + 4); } });
	for (let i = 3; i < o.length; i += 4) o[i] = 255;
	P.write(process.argv[2], W, H, o);
}
