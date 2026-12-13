// v0.18.7 film aid: a vanilla skin repainted with long black hair down the back of the head (base AND hat layer), so the Vegeta hair's
// back coverage shows.   node scratchpad/dark_hair_skin_v0187.js <in.png> <out.png>
const p = require('./pnglib.js');
const [, , inp, out] = process.argv;
const im = p.read(inp);
const set = (x, y, c) => { const i = (y * im.W + x) * 4; im.px[i] = c[0]; im.px[i + 1] = c[1]; im.px[i + 2] = c[2]; im.px[i + 3] = 255; };
const hair = (x, y) => [(x * 7 + y * 3) % 3 === 0 ? 40 : 26, 20, (x + y) % 4 === 0 ? 30 : 22];
for (const ox of [0, 32]) {
	for (let y = 0; y < 8; y++) for (let x = 8; x < 16; x++) set(ox + x, y, hair(x, y));            // top
	for (let y = 8; y < 16; y++) for (let x = 24; x < 32; x++) set(ox + x, y, hair(x, y));          // back, to the bottom
	for (let y = 8; y < 16; y++) for (let x = 0; x < 8; x++) if (y < 11 || x < 4) set(ox + x, y, hair(x, y));    // right side: upper + back half
	for (let y = 8; y < 16; y++) for (let x = 16; x < 24; x++) if (y < 11 || x >= 20) set(ox + x, y, hair(x, y)); // left side
	for (let x = 8; x < 16; x++) set(ox + x, 8, hair(x, 8));                                        // fringe
}
p.write(out, im.W, im.H, im.px);
console.log('ok', out);
