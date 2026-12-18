// v0.18.7 Mephisto retexture: the boss is now a scaled-up player model in a borrowed PlanetMinecraft skin.
//   node scratchpad/v0187/make_mephisto_skin_v0187.js                 -> the shipped textures (skin A)
//   node scratchpad/v0187/make_mephisto_skin_v0187.js candidates      -> also the three review candidates under hellgate/cand/
// Sources (raw skins kept next to this script, borrowed, they ship publicly like every borrowed skin):
//   A_6225418.png  https://www.planetminecraft.com/skin/mephisto-marvel-6225418/        (file 19625650, wide 64x64)  <- shipped
//   B_10908063.png https://www.planetminecraft.com/skin/mephisto-marvel/                (file 10908063, legacy 64x32)
//   C_5273019.png  https://www.planetminecraft.com/skin/mephisto-marvel-comics-5273019/ (file 20387122, slim 64x64)
// Writes under src/main/resources/assets/projecthero/textures/entity/hellgate/:
//   mephisto.png / mephisto_glow.png            the skin, and its eyes + grin lit (drawn emissive)
//   mephisto_true.png / mephisto_true_glow.png  True Form: the same skin charred dark, lava cracks, white-hot eyes
//   mephisto_cape.png / mephisto_cape_true.png  the cloak + high collar (MephistoCapeModel's UV), True Form with embers
//   mephisto_cape_true_glow.png                 the embers, emissive
const fs = require('fs'), path = require('path');
const png = require('../pnglib.js');
const here = __dirname;
const out = path.join(here, '../../src/main/resources/assets/projecthero/textures/entity/hellgate');

const px = (im, x, y) => (y * im.W + x) * 4;
function legacyTo64(im) { // vanilla's processLegacySkin: the left limbs are the right ones mirrored
	const o = { W: 64, H: 64, px: Buffer.alloc(64 * 64 * 4) };
	im.px.copy(o.px, 0, 0, 64 * 32 * 4);
	const copy = (x, y, dx, dy, w, h) => {
		for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) {
			o.px.copy(o.px, px(o, x + dx + (w - 1 - i), y + dy + j), px(o, x + i, y + j), px(o, x + i, y + j) + 4);
		}
	};
	copy(4, 16, 16, 32, 4, 4); copy(8, 16, 16, 32, 4, 4); copy(0, 20, 24, 32, 4, 12); copy(4, 20, 16, 32, 4, 12);
	copy(8, 20, 8, 32, 4, 12); copy(12, 20, 16, 32, 4, 12); copy(44, 16, -8, 32, 4, 4); copy(48, 16, -8, 32, 4, 4);
	copy(40, 20, 0, 32, 4, 12); copy(44, 20, -8, 32, 4, 12); copy(48, 20, -16, 32, 4, 12); copy(52, 20, -8, 32, 4, 12);
	return o;
}
const isSlim = im => im.px[px(im, 54, 25) + 3] === 0 && im.px[px(im, 55, 25) + 3] === 0;
function widen(im) { // slim arms on the wide model: the middle column doubled (as install_skins_v0187.js does)
	const src = Buffer.from(im.px), o = im.px;
	const get = (x, y) => src.slice(px(im, x, y), px(im, x, y) + 4);
	const put = (x, y, c) => c.copy(o, px(im, x, y));
	const cols = [0, 1, 1, 2];
	for (const [ox, oy] of [[40, 16], [40, 32], [32, 48], [48, 48]]) {
		for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) put(ox + x, oy + y, Buffer.alloc(4));
		for (let y = 0; y < 4; y++) for (let i = 0; i < 4; i++) { put(ox + 4 + i, oy + y, get(ox + 4 + cols[i], oy + y)); put(ox + 8 + i, oy + y, get(ox + 7 + cols[i], oy + y)); }
		for (let y = 4; y < 16; y++) for (let i = 0; i < 4; i++) {
			put(ox + i, oy + y, get(ox + i, oy + y));
			put(ox + 4 + i, oy + y, get(ox + 4 + cols[i], oy + y));
			put(ox + 8 + i, oy + y, get(ox + 7 + i, oy + y));
			put(ox + 12 + i, oy + y, get(ox + 10 + cols[i], oy + y));
		}
	}
}
function load(file) {
	let im = png.read(path.join(here, 'mephisto_skin', file));
	if (im.H === 32) im = legacyTo64(im);
	if (isSlim(im)) widen(im);
	return im;
}
const inFace = (x, y) => y >= 8 && y < 16 && ((x >= 8 && x < 16) || (x >= 40 && x < 48));
/** Eyes and grin: the bright warm (orange / yellow / pale) pixels of the face, not the red skin. */
function faceGlow(im) {
	const g = Buffer.alloc(64 * 64 * 4);
	for (let y = 0; y < 64; y++) for (let x = 0; x < 64; x++) {
		const i = px(im, x, y), [r, gg, b, a] = im.px.slice(i, i + 4);
		if (a > 0 && inFace(x, y) && r >= 200 && gg >= 90) im.px.copy(g, i, i, i + 4);
	}
	return g;
}
const hash = (x, y, s) => { let h = (x * 374761393 + y * 668265263 + s * 2147483647) | 0; h = (h ^ (h >>> 13)) * 1274126177; return ((h ^ (h >>> 16)) >>> 0) / 4294967296; };
/** True Form: charred near-black crimson, a web of lava cracks (seeded, so stable), eyes white-hot. */
function trueForm(im) {
	const t = { W: 64, H: 64, px: Buffer.from(im.px) }, g = Buffer.alloc(64 * 64 * 4);
	for (let y = 0; y < 64; y++) for (let x = 0; x < 64; x++) {
		const i = px(t, x, y), a = t.px[i + 3];
		if (!a) continue;
		const [r, gg, b] = t.px.slice(i, i + 3);
		const face = inFace(x, y) && r >= 200 && gg >= 90;
		if (face) { t.px.set([255, 244, 196], i); t.px.copy(g, i, i, i + 4); continue; }
		const lum = (r * 0.5 + gg * 0.3 + b * 0.2);
		const dark = r < 40 && gg < 40 && b < 40; // the black hair stays black, smouldering
		const base = dark ? [18, 8, 8] : [Math.round(18 + r * 0.42), Math.round(4 + gg * 0.16), Math.round(4 + b * 0.16)]; // charred, its shading kept
		t.px.set(base, i);
		// cracks: thin lines where a coarse noise crosses a threshold, brighter in the body's middle
		// veins: a crack runs down a column for a few pixels from a seeded start, so they read as lines, not specks
		const col = hash(x, 0, 7), start = Math.floor(hash(x, 1, 9) * 64), len = 3 + Math.floor(hash(x, 2, 13) * 6);
		const start2 = Math.floor(hash(x, 3, 17) * 64);
		const inVein = col > 0.4 && (y >= start && y < start + len || y >= start2 && y < start2 + len - 1) && !dark;
		const m = hash(x, y, 3);
		if (inVein || (m > 0.985 && !dark)) {
			const hot = m > 0.97 ? [255, 214, 90] : [255, 112, 24];
			t.px.set(hot, i);
			t.px.copy(g, i, i, i + 4);
		}
	}
	return { skin: t.px, glow: g };
}
/** The cloak (12x23x1 at uv 0,0), the collar's back panel (10x7x1 at 0,32) and mantle (10x1x3 at 0,44) and wings (1x6x5 at 32,32 / 46,32). */
function cape(burning) {
	const W = 64, H = 64, p = Buffer.alloc(W * H * 4), g = Buffer.alloc(W * H * 4);
	const set = (x, y, c, glow) => { const i = (y * W + x) * 4; p.set([...c, 255], i); if (glow) g.set([...c, 255], i); };
	const box = (u, v, w, h, d, outer, lining) => {
		// whole net in the outer colour, then the -z face (towards his back) in the lining
		for (let y = v; y < v + d + h; y++) for (let x = u; x < u + 2 * (w + d); x++) {
			if (y < v + d && (x < u + d || x >= u + d + 2 * w)) continue;
			set(x, y, outer(x - u, y - v));
		}
		for (let y = v + d; y < v + d + h; y++) for (let x = u + d; x < u + d + w; x++) set(x, y, lining(x - u - d, y - v - d));
	};
	// deep crimson with vertical fold shading (every 3 columns a darker fold), a blood-red trim, a little grain
	const outer = (x, y) => {
		const n = hash(x, y, 11) * 10 - 5;
		if (y < 2) return [150, 18, 24];
		const fold = [0, -14, -26][x % 3];
		const c = [104 + fold + n, 12 + fold / 4, 18 + fold / 3];
		return c.map(v => Math.max(0, Math.round(v)));
	};
	const lining = (x, y) => (hash(x, y, 5) > 0.7 ? [150, 16, 22] : [178, 22, 28]);
	box(0, 0, 12, 23, 1, outer, lining);
	box(0, 32, 10, 7, 1, outer, (x, y) => (y >= 5 ? [120, 14, 18] : lining(x, y)));
	box(0, 44, 10, 1, 3, outer, outer);
	box(32, 32, 1, 6, 5, outer, lining);
	box(46, 32, 1, 6, 5, outer, lining);
	if (burning) {
		// the hem burns: embers along the bottom rows of the cloak's outer face and lining, a few up the folds
		for (let y = 0; y < 24; y++) for (let x = 0; x < 26; x++) {
			const i = (y * W + x) * 4;
			if (!p[i + 3]) continue;
			const fromHem = 23 - y, k = hash(x, y, 21);
			if ((fromHem < 3 && k > 0.35) || (fromHem < 8 && k > 0.86) || k > 0.975) {
				set(x, y, k > 0.7 ? [255, 160, 40] : [240, 80, 16], true);
			}
		}
	}
	return { px: p, glow: g };
}
function writeSet(prefix, im, withTrue) {
	png.write(path.join(out, prefix + '.png'), 64, 64, im.px);
	png.write(path.join(out, prefix + '_glow.png'), 64, 64, faceGlow(im));
	if (withTrue) {
		const t = trueForm(im);
		png.write(path.join(out, prefix + '_true.png'), 64, 64, t.skin);
		png.write(path.join(out, prefix + '_true_glow.png'), 64, 64, t.glow);
	}
}
fs.mkdirSync(out, { recursive: true });
writeSet('mephisto', load('A_6225418.png'), true);
const c = cape(false), ct = cape(true);
png.write(path.join(out, 'mephisto_cape.png'), 64, 64, c.px);
png.write(path.join(out, 'mephisto_cape_true.png'), 64, 64, ct.px);
png.write(path.join(out, 'mephisto_cape_true_glow.png'), 64, 64, ct.glow);
if (process.argv[2] === 'candidates') { // review only, removed before committing
	fs.mkdirSync(path.join(out, 'cand'), { recursive: true });
	for (const [n, f] of [['a', 'A_6225418.png'], ['b', 'B_10908063.png'], ['c', 'C_5273019.png']]) writeSet('cand/' + n, load(f), false);
}
console.log('mephisto textures written');
