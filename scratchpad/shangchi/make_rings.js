// v0.18.11 Shang-Chi: the Ten Rings' textures. The player picks the colour, so everything but the dark metal is grey and is tinted when it is drawn:
// ring_metal (dark metal, worn edges), ring_ink (the engraving: tinted, in the world's own light), ring_glow (the engraving lit up, added on top)
// and ring_points (the many small bright points along the rims, added on top).   node scratchpad/shangchi/make_rings.js   (from the repo root)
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
const P = { hi: [104, 108, 116], base: [46, 49, 56], cut: [15, 16, 19], edge: [158, 156, 152], edgeD: [70, 69, 70], inn: [30, 32, 37] };
// the points: strewn unevenly along both rims and a few over the face
const pts = []; for (const row of [2, 3, 16, 17]) for (let x = 0; x < W; x += 3 + Math.floor(rnd() * 5)) pts.push([x, row, 0.35 + 0.65 * rnd() * rnd()]);
for (let k = 0; k < 46; k++) pts.push([Math.floor(rnd() * W), 5 + Math.floor(rnd() * 10), 0.2 + 0.5 * rnd()]);
function make(kind) {
	const d = Buffer.alloc(W * H * 4);
	for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
		let c, a = 255; const n = rnd(), g = v => [v, v, v];
		if (kind === 'ink') {
			if (cut(x, y)) c = g(205 + n * 50); else if (y === 3 || y === 16) c = g(150 + n * 30); else { c = g(200); a = 0; }
		} else if (kind === 'glow') {
			if (cut(x, y)) c = g(130 + n * 110);
			else if (y >= 4 && y <= 15 && (cut(x - 1, y) || cut(x + 1, y) || cut(x, y - 1) || cut(x, y + 1))) c = g(46);
			else if (y === 3 || y === 16) c = g(105); else c = g(y < 20 ? 16 : 10);
		} else if (kind === 'points') {
			let v = 0; for (const [px, py, k] of pts) { const dx = Math.min(Math.abs(x - px), W - Math.abs(x - px)), dy = Math.abs(y - py); if (dx < 3 && dy < 3) v += k * [1, 0.34, 0.08][Math.max(dx, dy)]; }
			c = g(Math.min(255, v * 255));
		} else if (y <= 2 || (y >= 17 && y <= 19)) {
			const k = y <= 2 ? [0.9, 0.55, -0.6][y] : [-0.6, 0.55, 0.8][y - 17];
			c = k < 0 ? mix(P.edgeD, P.cut, 0.55) : mix(P.edgeD, P.edge, k * (0.8 + n * 0.2)); if (((x + (y > 9 ? 4 : 0)) & 7) === 0) c = mix(c, P.edgeD, 0.55); // milled edge
		} else if (y === 3 || y === 16) c = P.cut;
		else if (y < 20) {
			if (cut(x, y)) c = mix(P.cut, P.base, n * 0.18);
			else { c = mix(P.base, P.hi, 0.18 + n * 0.22); if (cut(x, y + 1)) c = mix(c, P.base, 0.35); if (cut(x, y - 1) || cut(x - 1, y)) c = mix(c, P.hi, 0.75); }
		} else if (y < 24) c = mix(P.edgeD, P.edge, [0.3, 0.7, 0.55, 0.1][y - 20] * (0.85 + n * 0.15));
		else c = mix(P.inn, P.base, 0.15 + n * 0.25 + (y === 24 || y === 31 ? 0.35 : 0));
		const i = (y * W + x) * 4; for (let k = 0; k < 3; k++) d[i + k] = Math.max(0, Math.min(255, Math.round(c[k]))); d[i + 3] = a;
	}
	fs.mkdirSync(OUT, { recursive: true }); PNG.write(path.join(OUT, 'ring_' + kind + '.png'), W, H, d);
}
['metal', 'ink', 'glow', 'points'].forEach(make); console.log('ok');
