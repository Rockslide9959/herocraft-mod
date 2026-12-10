// v0.18.3 Saiyan outfits from two new PlanetMinecraft skins (user picked them; replaces the v0.18.2 sources in ../../v0182/saiyan_outfits/).
//
//   node scratchpad/v0183/saiyan_outfits/make_outfits.js
//
// Sources (never modified; fetched from inside a browser tab, planetminecraft.com is behind Cloudflare and the download needs ?prerollDone=1):
//   goku_original.png   "Goku"                      https://www.planetminecraft.com/skin/goku-5795192/ (PMC file 16330167)       WIDE arms
//   vegeta_original.png "Vegeta - Dragon Ball Z"    https://www.planetminecraft.com/skin/vegeta-dragon-ball-z-6955666/ (file 19865308) SLIM arms
// Borrowed skins ship publicly (CLAUDE.md).
//
// Same rules as v0.18.2: every clothing texel of both layers, pixel for pixel; the whole head and hat go (no outfit piece is worn on the
// head, no helmet), and so does the bare skin, so the wearer's own skin shows there. Writes textures/entity/saiyan/<name>_<wide|slim>.png,
// the inventory icons and the vanilla-armour fallback layers.
//
// Bare skin is an explicit colour list per skin (the v0.18.2 colour test would cut Vegeta's gold armour trim and miss Goku's paler tones):
//   Goku: forearms, hands and the chest V (5 tones). Vegeta: none, his bodysuit covers everything below the head.
// A wide source makes its slim twin by dropping one arm column (as before); a slim source makes its wide twin by doubling the middle column.
const fs = require('fs'), path = require('path');
const PNG = require('../../pnglib.js');
const ROOT = path.resolve(__dirname, '..', '..', '..');
const OUT = path.join(ROOT, 'src/main/resources/assets/projecthero/textures/entity/saiyan');
fs.mkdirSync(OUT, { recursive: true });
const SKINS = {
	goku: { slim: false, skin: ['eea07a', 'f4c09e', 'f8d8be', 'fbe6d3', 'e18e69'] },
	vegeta: { slim: true, skin: [] },
};
class Img {
	constructor(w, h, px) { this.w = w; this.h = h; this.d = px ? Buffer.from(px) : Buffer.alloc(w * h * 4); }
	get(x, y) { if (x < 0 || y < 0 || x >= this.w || y >= this.h) return [0, 0, 0, 0]; const i = (y * this.w + x) * 4; return [this.d[i], this.d[i + 1], this.d[i + 2], this.d[i + 3]]; }
	set(x, y, c) { if (x < 0 || y < 0 || x >= this.w || y >= this.h) return; const i = (y * this.w + x) * 4; this.d[i] = c[0]; this.d[i + 1] = c[1]; this.d[i + 2] = c[2]; this.d[i + 3] = c[3] === undefined ? 255 : c[3]; }
	clear(x, y) { this.set(x, y, [0, 0, 0, 0]); }
	copy() { return new Img(this.w, this.h, this.d); }
	save(file) { PNG.write(file, this.w, this.h, this.d); console.log('wrote', path.relative(ROOT, file)); }
}
const load = f => { const s = PNG.read(f); return new Img(s.W, s.H, s.px); };
const hex = c => c.slice(0, 3).map(v => v.toString(16).padStart(2, '0')).join('');
const rgbDiff = (a, b) => { if (!a[3] && !b[3]) return 0; if (!a[3] || !b[3]) return 400; return Math.abs(a[0] - b[0]) + Math.abs(a[1] - b[1]) + Math.abs(a[2] - b[2]); };
const ARMS = [[40, 16], [40, 32], [32, 48], [48, 48]];
const armFaces = (u, v, w) => { const d = 4, h = 12; return { top: [u + d, v, w, d], bottom: [u + d + w, v, w, d], right: [u, v + d, d, h], front: [u + d, v + d, w, h], left: [u + d + w, v + d, d, h], back: [u + d + w + d, v + d, w, h] }; };
const readCols = (img, [fx, fy, fw, fh]) => { const cols = []; for (let x = 0; x < fw; x++) { const col = []; for (let y = 0; y < fh; y++) col.push(img.get(fx + x, fy + y)); cols.push(col); } return cols; };
function remapArms(src, fromW, toW, pick) {
	const out = src.copy();
	for (const [u, v] of ARMS) {
		const F = armFaces(u, v, fromW), T = armFaces(u, v, toW), cols = {};
		for (const f of Object.keys(F)) cols[f] = readCols(src, F[f]);
		const keepIdx = pick(cols);
		for (let y = v; y < v + 16; y++) for (let x = u; x < u + 16; x++) out.clear(x, y);
		for (const f of Object.keys(T)) { const [tx, ty] = T[f]; const keep = (f === 'right' || f === 'left') ? cols[f] : keepIdx.map(i => cols[f][i]); keep.forEach((col, x) => col.forEach((c, y) => out.set(tx + x, ty + y, c))); }
	}
	return out;
}
// wide -> slim: drop the front column (1 or 2) that is most like its neighbours
const wideToSlim = wide => remapArms(wide, 4, 3, cols => {
	let drop = 1, best = Infinity;
	for (const c of [1, 2]) { let cost = 0; for (let y = 0; y < 12; y++) cost += Math.min(rgbDiff(cols.front[c][y], cols.front[c - 1][y]), rgbDiff(cols.front[c][y], cols.front[c + 1][y])); if (cost < best) { best = cost; drop = c; } }
	return [0, 1, 2, 3].filter(i => i !== drop);
});
// slim -> wide: double the middle column
const slimToWide = slim => remapArms(slim, 3, 4, () => [0, 1, 1, 2]);
for (const [name, spec] of Object.entries(SKINS)) {
	const src = load(path.join(__dirname, name + '_original.png'));
	if (src.w !== 64 || src.h !== 64) throw new Error(name + ': expected 64x64');
	const suit = src.copy();
	let head = 0, skin = 0;
	for (let y = 0; y < 16; y++) for (let x = 0; x < 64; x++) if (suit.get(x, y)[3]) { suit.clear(x, y); head++; }
	for (let y = 16; y < 64; y++) for (let x = 0; x < 64; x++) { const c = suit.get(x, y); if (c[3] && spec.skin.includes(hex(c))) { suit.clear(x, y); skin++; } }
	const wide = spec.slim ? slimToWide(suit) : suit, slim = spec.slim ? suit : wideToSlim(suit);
	wide.save(path.join(OUT, name + '_wide.png'));
	slim.save(path.join(OUT, name + '_slim.png'));
	console.log(name, spec.slim ? '(slim source)' : '(wide source)', 'head texels', head, 'skin texels', skin);
}

// ---- inventory icons (16x16) and the vanilla-armour fallback layers (64x32), from the same cut texels
const TEX = path.join(ROOT, 'src/main/resources/assets/projecthero/textures');
const blit = (dst, src, sx, sy, w, h, dx, dy) => { for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) { const c = src.get(sx + x, sy + y); if (c[3]) dst.set(dx + x, dy + y, c); } };
const front = (dst, suit, base, over, w, h, dx, dy) => { blit(dst, suit, base[0], base[1], w, h, dx, dy); blit(dst, suit, over[0], over[1], w, h, dx, dy); };
for (const name of Object.keys(SKINS)) {
	const suit = load(path.join(OUT, name + '_wide.png'));
	const chest = new Img(16, 16), legs = new Img(16, 16), boots = new Img(16, 16);
	// the top: right arm, body, left arm (front faces, base + outer layer)
	front(chest, suit, [44, 20], [44, 36], 4, 12, 0, 2);
	front(chest, suit, [20, 20], [20, 36], 8, 12, 4, 2);
	front(chest, suit, [36, 52], [52, 52], 4, 12, 12, 2);
	// the trousers: both legs, the rows above the boots (QuirkCostume's BOOT_ROW split)
	front(legs, suit, [4, 20], [4, 36], 4, 7, 3, 3);
	front(legs, suit, [20, 52], [4, 52], 4, 7, 9, 3);
	// the boots: the lower legs, drawn larger at the bottom of the icon
	for (const [b, o, dx] of [[[4, 20], [4, 36], 2], [[20, 52], [4, 52], 9]]) front(boots, suit, [b[0], b[1] + 6], [o[0], o[1] + 6], 4, 6, dx, 6);
	for (const [img, part] of [[chest, 'chestplate'], [legs, 'leggings'], [boots, 'boots']]) img.save(path.join(TEX, 'item', name + '_outfit_' + part + '.png'));
	// the 64x32 armour layers share the skin's top-half layout: layer 1 body + arms (+ boots on the legs), layer 2 the legs
	const l1 = new Img(64, 32), l2 = new Img(64, 32);
	blit(l1, suit, 16, 16, 24, 16, 16, 16); blit(l1, suit, 40, 16, 16, 16, 40, 16); blit(l1, suit, 0, 16, 16, 16, 0, 16);
	blit(l2, suit, 0, 16, 16, 16, 0, 16); blit(l2, suit, 16, 16, 24, 16, 16, 16);
	l1.save(path.join(TEX, 'models/armor', name + '_outfit_layer_1.png'));
	l2.save(path.join(TEX, 'models/armor', name + '_outfit_layer_2.png'));
}
