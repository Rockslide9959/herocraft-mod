// v0.18.2 Saiyan outfits: Goku's gi and Vegeta's battle suit as skin-tight costume skins (QuirkCostume path, like the Captain America suit).
//
//   node scratchpad/v0182/saiyan_outfits/make_outfits.js
//
// User: "add these armours for Saiyan (remove the regular skin and hair from it and just keep the clothes please so that the player can see
// their regular armour), give them diamond level armour". Sources (never modified; Steve = WIDE arms), fetched from inside a browser tab
// (planetminecraft.com is behind Cloudflare):
//   goku_original.png   "Son Goku (Dragon Ball Z)"  https://www.planetminecraft.com/skin/son-goku-dragon-ball-z-7038265/ (PMC file 20114257)
//   vegeta_original.png "Super Saiyan Vegeta (Dragon Ball Z)" https://www.planetminecraft.com/skin/super-saiyan-vegeta-dragon-ball-z/ (file 20134549)
// Borrowed skins ship publicly (CLAUDE.md).
//
// What goes: the whole head and hat (face, hair: no outfit piece is worn on the head) and every skin-tone texel elsewhere (Goku's bare
// forearms and chest, Vegeta's neck). The wearer's own skin shows there. Writes textures/entity/saiyan/<goku|vegeta>_<wide|slim>.png.
const fs = require('fs'), path = require('path');
const PNG = require('../../pnglib.js');
const ROOT = path.resolve(__dirname, '..', '..', '..');
const OUT = path.join(ROOT, 'src/main/resources/assets/projecthero/textures/entity/saiyan');
fs.mkdirSync(OUT, { recursive: true });
class Img {
	constructor(w, h, px) { this.w = w; this.h = h; this.d = px ? Buffer.from(px) : Buffer.alloc(w * h * 4); }
	get(x, y) { if (x < 0 || y < 0 || x >= this.w || y >= this.h) return [0, 0, 0, 0]; const i = (y * this.w + x) * 4; return [this.d[i], this.d[i + 1], this.d[i + 2], this.d[i + 3]]; }
	set(x, y, c) { if (x < 0 || y < 0 || x >= this.w || y >= this.h) return; const i = (y * this.w + x) * 4; this.d[i] = c[0]; this.d[i + 1] = c[1]; this.d[i + 2] = c[2]; this.d[i + 3] = c[3] === undefined ? 255 : c[3]; }
	clear(x, y) { this.set(x, y, [0, 0, 0, 0]); }
	copy() { return new Img(this.w, this.h, this.d); }
	save(file) { PNG.write(file, this.w, this.h, this.d); console.log('wrote', path.relative(ROOT, file)); }
}
const load = f => { const s = PNG.read(f); return new Img(s.W, s.H, s.px); };
const skinTone = ([r, g, b, a]) => a > 0 && r > 200 && g >= 130 && g < 200 && b >= 95 && b <= 150 && r - g >= 35;
const rgbDiff = (a, b) => { if (!a[3] && !b[3]) return 0; if (!a[3] || !b[3]) return 400; return Math.abs(a[0] - b[0]) + Math.abs(a[1] - b[1]) + Math.abs(a[2] - b[2]); };
const ARMS = [[40, 16], [40, 32], [32, 48], [48, 48]];
const armFaces = (u, v, w) => { const d = 4, h = 12; return { top: [u + d, v, w, d], bottom: [u + d + w, v, w, d], right: [u, v + d, d, h], front: [u + d, v + d, w, h], left: [u + d + w, v + d, d, h], back: [u + d + w + d, v + d, w, h] }; };
const readCols = (img, [fx, fy, fw, fh]) => { const cols = []; for (let x = 0; x < fw; x++) { const col = []; for (let y = 0; y < fh; y++) col.push(img.get(fx + x, fy + y)); cols.push(col); } return cols; };
function wideToSlim(wide) {
	const slim = wide.copy();
	for (const [u, v] of ARMS) {
		const W = armFaces(u, v, 4), S = armFaces(u, v, 3), cols = {};
		for (const f of Object.keys(W)) cols[f] = readCols(wide, W[f]);
		let drop = 1, best = Infinity;
		for (const c of [1, 2]) { let cost = 0; for (let y = 0; y < 12; y++) cost += Math.min(rgbDiff(cols.front[c][y], cols.front[c - 1][y]), rgbDiff(cols.front[c][y], cols.front[c + 1][y])); if (cost < best) { best = cost; drop = c; } }
		for (let y = v; y < v + 16; y++) for (let x = u; x < u + 16; x++) slim.clear(x, y);
		for (const f of Object.keys(S)) { const [sx, sy] = S[f]; const keep = (f === 'right' || f === 'left') ? cols[f] : cols[f].filter((_, i) => i !== drop); keep.forEach((col, x) => col.forEach((c, y) => slim.set(sx + x, sy + y, c))); }
	}
	return slim;
}
for (const name of ['goku', 'vegeta']) {
	const src = load(path.join(__dirname, name + '_original.png'));
	if (src.w !== 64 || src.h !== 64) throw new Error(name + ': expected 64x64');
	const suit = src.copy();
	let head = 0, skin = 0;
	for (let y = 0; y < 16; y++) for (let x = 0; x < 64; x++) if (suit.get(x, y)[3]) { suit.clear(x, y); head++; }
	for (let y = 16; y < 64; y++) for (let x = 0; x < 64; x++) if (skinTone(suit.get(x, y))) { suit.clear(x, y); skin++; }
	suit.save(path.join(OUT, name + '_wide.png'));
	wideToSlim(suit).save(path.join(OUT, name + '_slim.png'));
	console.log(name, 'head texels', head, 'skin texels', skin);
}
