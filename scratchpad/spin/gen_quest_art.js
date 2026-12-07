// node scratchpad/spin/gen_quest_art.js      (run from the repo root; safe to re-run)
// v0.18.2 Steel Ball Run art: Gyro's NPC skin (his costume art plus a face and long blond hair under the hat) and the Entry Ticket icon.
const png = require('../pnglib.js');
const TEX = 'src/main/resources/assets/projecthero/textures/';
const hex = (h, a = 255) => [parseInt(h.slice(0, 2), 16), parseInt(h.slice(2, 4), 16), parseInt(h.slice(4, 6), 16), a];

// ---------------------------------------------------------------- the skin (wide arms, 64x64)
{
	const src = png.read(TEX + 'entity/spin/gyro_suit_wide.png');
	const px = Buffer.from(src.px);
	const at = (x, y) => (y * 64 + x) * 4;
	const set = (x, y, c) => { for (let k = 0; k < 4; k++) px[at(x, y) + k] = c[k]; };
	const clear = (x, y) => px[at(x, y) + 3] < 128;
	const P = {
		h: hex('e8c660'), H: hex('f6df8e'), d: hex('c39a3c'), D: hex('9a752b'), // hair
		s: hex('e2aa82'), S: hex('c98c66'), l: hex('efbf98'), // skin
		w: hex('f4f4ee'), g: hex('3f9a52'), b: hex('a8873a'), t: hex('f0c93c'), m: hex('7a3b34'), // eyes, brow/beard, gold teeth, mouth
	};
	// what shows under the hat: rows 12-15 of the head, right side / front / left side / back (8 columns each)
	const rows = [
		'DdhdhdhS' + 'SwgSSgwS' + 'ShdhdhdD' + 'dhDhdhDh',
		'dhdHhdhs' + 'lsssSssl' + 'shdhHdhd' + 'hdhHhdhd',
		'dHhdhHdb' + 'bsmttmsb' + 'bdHhdhHd' + 'dhHdHhdh',
		'hdhHdhdb' + 'SbsbbsbS' + 'bdhdHhdh' + 'hHdhdhHd',
	];
	rows.forEach((r, j) => [...r].forEach((c, i) => set(i, 12 + j, P[c])));
	// any hole left in the hat's own rows: hair at the sides and back, skin in front
	for (let y = 8; y < 12; y++) for (let x = 0; x < 32; x++) if (clear(x, y)) set(x, y, x >= 8 && x < 16 ? P.S : P.d);
	for (let y = 0; y < 8; y++) for (let x = 16; x < 24; x++) set(x, y, P.S); // under the chin
	// long hair over the shoulders, on the jacket layer: two locks in front, a full fall behind
	for (const x of [20, 21, 26, 27]) for (let y = 36; y < (x % 2 ? 42 : 41); y++) set(x, y, [P.h, P.H, P.d][(x + y) % 3]);
	for (let x = 33; x < 39; x++) for (let y = 36; y < 44 - (x === 33 || x === 38 ? 2 : 0); y++) set(x, y, [P.h, P.d, P.H, P.d][(x * 2 + (y >> 1)) % 4]);
	// the hands, and every hole in the base layer (the costume lets the wearer's own skin through there)
	const fill = (x0, y0, w, h, c) => { for (let y = y0; y < y0 + h; y++) for (let x = x0; x < x0 + w; x++) if (clear(x, y)) set(x, y, c); };
	fill(40, 20, 16, 12, P.s); fill(32, 52, 16, 12, P.s);
	fill(44, 16, 8, 4, P.s); fill(36, 48, 8, 4, P.s);
	fill(16, 20, 24, 12, hex('3a2148')); fill(20, 16, 16, 4, hex('3a2148'));
	fill(0, 16, 16, 16, hex('6b4a22')); fill(16, 48, 16, 16, hex('6b4a22'));
	png.write(TEX + 'entity/spin/gyro_npc.png', 64, 64, px);
}

// ---------------------------------------------------------------- the Entry Ticket (16x16)
{
	const P = { '.': [0, 0, 0, 0], o: hex('6b4a22'), c: hex('f3e3b4'), C: hex('e2cb8c'), r: hex('b5372f'), R: hex('8c2621'), g: hex('3f8f4c'), G: hex('8fd68f'), y: hex('e8c440'), k: hex('a58a52') };
	const art = [
		'................',
		'................',
		'.oooooooooooooo.',
		'.ocrrrrrrrrrrco.',
		'.ocRyRyyRyRyRco.',
		'.occcccccccccCo.',
		'..occcgggcccCo..',
		'..occgGggckkCo..',
		'..occggyggccCo..',
		'..occgggggkkCo..',
		'.occccgggccccCo.',
		'.ocCCCCCCCCCCCo.',
		'.ocrrrrrrrrrrCo.',
		'.oooooooooooooo.',
		'................',
		'................',
	];
	const px = Buffer.alloc(16 * 16 * 4);
	art.forEach((r, y) => [...r].forEach((c, x) => P[c].forEach((v, k) => { px[(y * 16 + x) * 4 + k] = v; })));
	png.write(TEX + 'item/steel_ball_run_ticket.png', 16, 16, px);
}
