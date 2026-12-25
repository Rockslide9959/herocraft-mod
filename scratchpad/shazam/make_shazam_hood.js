// v0.18.11 Shazam's hood, a second skin layer like Moon Knight's (user): textures/entity/shazam/shazam_hood.png, 128x64, the head's own
// layout at two texels a pixel. Left half: cloth all round, just off the skin, open at the face, dark just inside the edge. Right half: the hood itself, with its
// corners and lower edge cut away so it looks rounded and draped; folds from the brow over the top and down the back; a thin broken gold
// line round a curved opening. Two versions, a and b:   node scratchpad/shazam/make_shazam_hood.js [a|b] [out.png]
'use strict';
const path = require('path');
const PNG = require('../pnglib.js');
const W = 128, H = 64, px = Buffer.alloc(W * H * 4);
const dot = (x, y, tone) => px.set(TONE[tone], (y * W + x) * 4);
const hex = (h) => [parseInt(h.slice(0, 2), 16), parseInt(h.slice(2, 4), 16), parseInt(h.slice(4, 6), 16), 255];
// near white to blue-grey, and the gold
const TONE = { a: hex('fbf9fd'), b: hex('dcd7e6'), c: hex('bcb5cc'), d: hex('9189a8'), e: hex('686184'), L: hex('fed57b'), G: hex('f0a62f'), g: hex('cf8a28') };
const paint = (u, v, rows) => rows.forEach((r, y) => { if (r.length !== 8) throw r; [...r].forEach((t, x) => { if (TONE[t]) for (let i = 0; i < 4; i++) dot((u + x) * 2 + (i & 1), (v + y) * 2 + (i >> 1), t); }); });
const flip = (rows) => rows.map((r) => [...r].reverse().join(''));
/** right: his right side, back to front. top: back to brow. */
function layer(u, f) {
	paint(u + 8, 0, f.top);
	if (f.under) paint(u + 16, 0, f.under);
	paint(u, 8, f.right);
	paint(u + 8, 8, f.front);
	paint(u + 16, 8, flip(f.right));
	paint(u + 24, 8, f.back);
}
const which = process.argv[2] || 'a';
layer(0, {
	top: ['dccccccd', 'cccccccc', 'cbccccbc', 'cbccccbc', 'cbbccbbc', 'cbbbbbbc', 'cbbbbbbc', 'dcbbbbcd'],
	under: ['eeeeeeee', 'eeeeeeee', 'eeeeeeee', 'ee....ee', 'e......e', 'e......e', '........', '........'],
	right: ['dccbbbbc', 'ccbbbbcc', 'ccbbbccd', 'ccbbbccd', 'cccbcccd', 'dcccccdd', 'ddcccdde', 'eddddeee'],
	front: ['dcbbbbcd', 'cddeeddc', 'de....ed', 'd......d', 'd......d', 'd......d', 'de....ed', 'dd....dd'],
	back: ['dccddccd', 'ccbddbcc', 'ccbccbcc', 'ccbccbcc', 'cccccccc', 'dccddccd', 'dddddddd', 'eeeeeeee'],
});
layer(32, which === 'a' ? {
	// a: close folds side by side from the brow over the crown and down the back, the gold a hair-thin line
	top: ['..dbbd..', '..cbbc..', '.bcaacb.', '.bcaacb.', '.acaaca.', 'bacaacab', 'bacaacab', '.baaaab.'],
	right: ['..badaa.', '.abdaaca', 'babdabca', 'bacdabda', 'cadcabda', 'cbdcbada', 'dcebcaeb', '.d.ecb.c'],
	front: ['.baaaab.', 'bacbbcab', 'ab....ba', 'a......a', 'b......b', 'a......a', 'ca....ac', '.c....c.'],
	back: ['..dbbd..', '.bdaadb.', 'abcaacba', 'abdaadba', 'acdaadca', 'bcdbbdcb', 'cdebbedc', '.e.dd.e.'],
} : {
	// b: gold a full pixel wide, a seam over the middle, the cloth falling away from it in long slanting folds to the nape
	top: ['..cdec..', '.bcdecb.', '.abdeba.', 'aabddbaa', 'abacdaba', 'babccbab', 'aabaabaa', '..baab..'],
	right: ['...abca.', '.cabdaba', 'bcaadbaa', 'cbaacdba', 'dcbaacda', 'edcbaacb', 'cedcbbac', '.e.d.cb.'],
	front: ['..baab..', '.abGGba.', 'baG..Gab', 'G......G', 'g......g', 'L......L', 'aG....Ga', '.g....g.'],
	back: ['..bdeb..', '.abdeba.', 'aacdecaa', 'abadeaba', 'bacdecab', 'cbadeabc', 'dcbdebcd', '.d.ee.d.'],
});
/** The opening's edge at half a pixel: on the cloth beside it (tones in turn), or just inside it. */
function edge(u, inside, tones) {
	const x0 = (u + 8) * 2, y0 = 16, clear = (x, y) => x >= 0 && x < 16 && y > 2 && y < 16 && px[((y0 + y) * W + x0 + x) * 4 + 3] === 0;
	const hole = (x, y) => clear(x, y) && x > 1 - (y > 5 && y < 12 ? 1 : 0) * 1 && x < 14 + (y > 5 && y < 12 ? 1 : 0);
	const list = [];
	for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
		const near = [[1, 0], [-1, 0], [0, 1], [0, -1]];
		if (inside ? hole(x, y) && near.some(([a, b]) => y + b < 16 && x + a >= 0 && x + a < 16 && !clear(x + a, y + b)) : !clear(x, y) && px[((y0 + y) * W + x0 + x) * 4 + 3] && near.some(([a, b]) => hole(x + a, y + b))) list.push([x, y]);
	}
	for (const [x, y] of list) dot(x0 + x, y0 + y, tones[(y * 2 + (x < 8 ? x : 15 - x)) % tones.length]);
}
edge(0, true, 'e');
if (which === 'a') edge(32, false, 'GGLGg');
const OUT = process.argv[3] || path.join(__dirname, '..', '..', 'src', 'main', 'resources', 'assets', 'projecthero', 'textures', 'entity', 'shazam', 'shazam_hood.png');
PNG.write(OUT, W, H, px);
const S = 6, pv = Buffer.alloc(W * S * H * S * 4);
for (let y = 0; y < H * S; y++) for (let x = 0; x < W * S; x++) {
	const i = ((y / S | 0) * W + (x / S | 0)) * 4, bg = ((x >> 3) + (y >> 3)) & 1 ? 90 : 60;
	pv.set(px[i + 3] ? [px[i], px[i + 1], px[i + 2], 255] : [bg, bg, bg, 255], (y * W * S + x) * 4);
}
PNG.write(path.join(__dirname, 'preview_hood.png'), W * S, H * S, pv);
