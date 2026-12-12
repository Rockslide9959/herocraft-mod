// v0.18.5 Potara fusion suit (user: "take the suit from this skin and make the fusion wear this throughout the fusion").
//
//   node scratchpad/v0185/potara_suit/make_suit.js
//
// Source (never modified; novaskin is behind Cloudflare, the texture was read from the post page's own texture request):
//   vegito_blue_original.png  "Vegito Blue"  https://minecraft.novaskin.me/post/2589563027/vegito-blue
//   texture https://t.novaskin.me/85993ab8436b92badd209c510215e91fa719b9afe4e707af73093717a14dddcb   64x64, WIDE arms
// Borrowed skins ship publicly (CLAUDE.md).
//
// The Saiyan outfit rules (../../v0183/saiyan_outfits/make_outfits.js): every clothing texel of both layers, pixel for pixel. The whole
// head and hat go (the fused body keeps its own face and hair), and so does the bare skin (the forearms and the neck above the orange
// undershirt), so the fused skin shows there. Kept: the blue gi, the orange undershirt, the dark-blue sash, the white wristbands and the
// white-and-brown boots. Unused texture corners are cleared too. Writes textures/entity/saiyan/potara_suit_<wide|slim>.png, the
// three item icons and the vanilla-armour fallback layers.
const fs = require('fs'), path = require('path');
const PNG = require('../../pnglib.js');
const ROOT = path.resolve(__dirname, '..', '..', '..');
const TEX = path.join(ROOT, 'src/main/resources/assets/projecthero/textures');
const OUT = path.join(TEX, 'entity/saiyan');
// bare skin: forearm tones and the neck/chest above the undershirt V
const SKIN = ['ffd9a1', 'fcc38d', 'f2aa77', 'ffe7ad', 'ffd5a6', 'f3b58f'];
class Img {
	constructor(w, h, px) { this.w = w; this.h = h; this.d = px ? Buffer.from(px) : Buffer.alloc(w * h * 4); }
	get(x, y) { if (x < 0 || y < 0 || x >= this.w || y >= this.h) return [0, 0, 0, 0]; const i = (y * this.w + x) * 4; return [this.d[i], this.d[i + 1], this.d[i + 2], this.d[i + 3]]; }
	set(x, y, c) { if (x < 0 || y < 0 || x >= this.w || y >= this.h) return; const i = (y * this.w + x) * 4; this.d[i] = c[0]; this.d[i + 1] = c[1]; this.d[i + 2] = c[2]; this.d[i + 3] = c[3] === undefined ? 255 : c[3]; }
	clear(x, y) { this.set(x, y, [0, 0, 0, 0]); }
	copy() { return new Img(this.w, this.h, this.d); }
	save(file) { fs.mkdirSync(path.dirname(file), { recursive: true }); PNG.write(file, this.w, this.h, this.d); console.log('wrote', path.relative(ROOT, file)); }
}
const load = f => { const s = PNG.read(f); return new Img(s.W, s.H, s.px); };
const hex = c => c.slice(0, 3).map(v => v.toString(16).padStart(2, '0')).join('');
const rgbDiff = (a, b) => { if (!a[3] && !b[3]) return 0; if (!a[3] || !b[3]) return 400; return Math.abs(a[0] - b[0]) + Math.abs(a[1] - b[1]) + Math.abs(a[2] - b[2]); };

// the texels a 64x64 wide player model actually samples (below the head): legs, body, arms, both layers
const USED = [];
const box = (u, v, w, h, d) => { USED.push([u + d, v, w * 2, d]); USED.push([u, v + d, (w + d) * 2, h]); };
box(0, 16, 4, 12, 4); box(16, 16, 8, 12, 4); box(40, 16, 4, 12, 4); // right leg, body, right arm
box(0, 32, 4, 12, 4); box(16, 32, 8, 12, 4); box(40, 32, 4, 12, 4); // their outer layers
box(16, 48, 4, 12, 4); box(32, 48, 4, 12, 4); box(0, 48, 4, 12, 4); box(48, 48, 4, 12, 4); // left leg, left arm + outer layers
const used = (x, y) => USED.some(([u, v, w, h]) => x >= u && x < u + w && y >= v && y < v + h);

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

const src = load(path.join(__dirname, 'vegito_blue_original.png'));
if (src.w !== 64 || src.h !== 64) throw new Error('expected 64x64');
const suit = src.copy();
let head = 0, skin = 0, unused = 0;
for (let y = 0; y < 16; y++) for (let x = 0; x < 64; x++) if (suit.get(x, y)[3]) { suit.clear(x, y); head++; }
for (let y = 16; y < 64; y++) for (let x = 0; x < 64; x++) {
	const c = suit.get(x, y);
	if (!c[3]) continue;
	if (!used(x, y)) { suit.clear(x, y); unused++; } else if (SKIN.includes(hex(c))) { suit.clear(x, y); skin++; }
}
const slim = wideToSlim(suit);
suit.save(path.join(OUT, 'potara_suit_wide.png'));
slim.save(path.join(OUT, 'potara_suit_slim.png'));
console.log('head texels', head, 'skin texels', skin, 'unused texels', unused);

// ---- inventory icons (16x16) and the vanilla-armour fallback layers (64x32), from the same cut texels
const blit = (dst, s, sx, sy, w, h, dx, dy) => { for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) { const c = s.get(sx + x, sy + y); if (c[3]) dst.set(dx + x, dy + y, c); } };
const front = (dst, s, base, over, w, h, dx, dy) => { blit(dst, s, base[0], base[1], w, h, dx, dy); blit(dst, s, over[0], over[1], w, h, dx, dy); };
const chest = new Img(16, 16), legs = new Img(16, 16), boots = new Img(16, 16);
front(chest, suit, [44, 20], [44, 36], 4, 12, 0, 2);
front(chest, suit, [20, 20], [20, 36], 8, 12, 4, 2);
front(chest, suit, [36, 52], [52, 52], 4, 12, 12, 2);
front(legs, suit, [4, 20], [4, 36], 4, 7, 3, 3);
front(legs, suit, [20, 52], [4, 52], 4, 7, 9, 3);
for (const [b, o, dx] of [[[4, 20], [4, 36], 2], [[20, 52], [4, 52], 9]]) front(boots, suit, [b[0], b[1] + 6], [o[0], o[1] + 6], 4, 6, dx, 6);
for (const [img, part] of [[chest, 'chestplate'], [legs, 'leggings'], [boots, 'boots']]) img.save(path.join(TEX, 'item', 'potara_suit_' + part + '.png'));
const l1 = new Img(64, 32), l2 = new Img(64, 32);
blit(l1, suit, 16, 16, 24, 16, 16, 16); blit(l1, suit, 40, 16, 16, 16, 40, 16); blit(l1, suit, 0, 16, 16, 16, 0, 16);
blit(l2, suit, 0, 16, 16, 16, 0, 16); blit(l2, suit, 16, 16, 24, 16, 16, 16);
l1.save(path.join(TEX, 'models/armor', 'potara_suit_layer_1.png'));
l2.save(path.join(TEX, 'models/armor', 'potara_suit_layer_2.png'));
