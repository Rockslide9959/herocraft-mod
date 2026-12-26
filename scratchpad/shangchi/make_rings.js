// v0.18.11 Shang-Chi: the Ten Rings' textures (128 x 32 each): ring_rest (blue-teal, engraved, gold edges), ring_hot (dark bronze), ring_glow
// (the engraving alone, for the ember pass). node scratchpad/shangchi/make_rings.js   (from the repo root)
// Rows: 0-19 outer band (0-2 / 17-19 gold rims, 3 / 16 groove, 4-15 engraving), 20-23 the bevelled gold edge, 24-31 the inside.
const fs = require('fs'), path = require('path'), PNG = require('../pnglib.js');
const OUT = 'src/main/resources/assets/projecthero/textures/entity/shangchi';
const W = 256, H = 32;
let seed = 7; const rnd = () => ((seed = (seed * 1103515245 + 12345) & 0x7fffffff) / 0x7fffffff);
// four engraved motifs, 16 x 12 (# = cut): fret, cloud scroll, scales, script
const M = [[
'################','#..............#','#.##########.#.#','#.#........#.#.#','#.#.######.#.#.#','#.#.#....#.#.#.#','#.#.#.##.#.#.#.#','#.#.#..#.#.#.#.#','#.#.####.#.#.#.#','#.#......#...#.#','#.########.###.#','#..............#'],[
'....####....##..','..##....##.#..#.','.#..####..#....#','.#.#....#.#.##.#','#..#.##.#.#.#..#','#.#..#..#..##.#.','#.#...##..#...#.','.#.###...#..##..','.#.....##..#....','..##.##...#..###','....#...##..#...','###..###...#.##.'],[
'#..#..#..#..#..#','.##.##.##.##.##.','#..#..#..#..#..#','#..#..#..#..#..#','.##.##.##.##.##.','#..#..#..#..#..#','#..#..#..#..#..#','.##.##.##.##.##.','#..#..#..#..#..#','#..#..#..#..#..#','.##.##.##.##.##.','#..#..#..#..#..#'],[
'..#...###..#..#.','#####...#.####..','..#..####..#.###','.###.#..#.#####.','#.#.##.##..#....','..#...#...###.#.','.####.#####.#.#.','.#..#...#.#.###.','.####.###.#.#.#.','...#..#.#.###..#','.#####.###..###.','...#..#...##....']];
const order = [0, 1, 3, 0, 1, 2, 3, 1, 0, 3, 1, 2, 0, 1, 3, 2];
const cut = (x, y) => { x = ((x % W) + W) % W; if (y < 4 || y > 15) return false; const m = M[order[(x >> 4) % 16]]; return m[y - 4][x & 15] === '#'; };
const mix = (a, b, t) => a.map((v, i) => v + (b[i] - v) * t);
function make(kind) {
	const d = Buffer.alloc(W * H * 4);
	const P = kind === 'rest' ? { hi: [62, 126, 142], base: [26, 66, 82], cut: [10, 26, 36], gold: [190, 142, 68], goldD: [112, 76, 32], inn: [18, 38, 48] }
		: { hi: [150, 98, 58], base: [74, 44, 27], cut: [26, 12, 7], gold: [236, 170, 78], goldD: [132, 74, 28], inn: [40, 22, 14] };
	for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
		let c, a = 255; const n = rnd();
		if (kind === 'glow') {
			c = [0, 0, 0];
			if (cut(x, y)) c = mix([255, 92, 12], [255, 196, 88], n * 0.85);
			else if (y >= 4 && y <= 15 && (cut(x - 1, y) || cut(x + 1, y) || cut(x, y - 1) || cut(x, y + 1))) c = [92, 26, 3];
			else if (y === 3 || y === 16) c = [150, 48, 6];
			else if (y < 20) c = [34, 10, 1];
			else if (y >= 24) c = [30, 9, 2];
		} else if (y <= 2 || (y >= 17 && y <= 19)) {
			const k = y <= 2 ? [0.9, 0.55, -0.6][y] : [-0.6, 0.55, 0.8][y - 17];
			c = k < 0 ? mix(P.goldD, P.cut, 0.55) : mix(P.goldD, P.gold, k * (0.82 + n * 0.18)); if (((x + (y > 9 ? 4 : 0)) & 7) === 0) c = mix(c, P.goldD, 0.55); // milled edge
		} else if (y === 3 || y === 16) c = P.cut;
		else if (y < 20) {
			if (cut(x, y)) c = mix(P.cut, P.base, n * 0.18);
			else { c = mix(P.base, P.hi, 0.18 + n * 0.22); if (cut(x, y + 1)) c = mix(c, P.base, 0.35); if (cut(x, y - 1) || cut(x - 1, y)) c = mix(c, P.hi, 0.75); }
		} else if (y < 24) c = mix(P.goldD, P.gold, [0.3, 0.7, 0.55, 0.1][y - 20] * (0.85 + n * 0.15));
		else c = mix(P.inn, P.base, 0.15 + n * 0.25 + (y === 24 || y === 31 ? 0.35 : 0));
		const i = (y * W + x) * 4; for (let k = 0; k < 3; k++) d[i + k] = Math.max(0, Math.min(255, Math.round(c[k]))); d[i + 3] = a;
	}
	fs.mkdirSync(OUT, { recursive: true }); PNG.write(path.join(OUT, 'ring_' + kind + '.png'), W, H, d);
}
['rest', 'hot', 'glow'].forEach(make); console.log('ok');
