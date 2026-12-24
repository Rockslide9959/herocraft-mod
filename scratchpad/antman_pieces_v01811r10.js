// v0.18.11 round 10: item icons and models for the Ant-Man suit pieces (helmet, leggings, boots; the chestplate keeps its icon),
// drawn from each suit's own skin (front faces, base + outer layer), with a dark outline. Run from the repo root.
const fs = require('fs'), path = require('path');
const png = require('./pnglib.js');
const A = 'src/main/resources/assets/projecthero/';
function rd(f) { return png.read(f); }
function px(img, x, y) { if (x < 0 || y < 0 || x >= img.W || y >= img.H) return null; const i = (y * img.W + x) * 4; const a = img.px[i + 3]; return a < 20 ? null : [img.px[i], img.px[i + 1], img.px[i + 2], 255]; }
function sample(img, x, y, ox, oy) { return px(img, ox + x, oy + y); }
function layer(img, bx, by, ox, oy) { return (x, y) => sample(img, x, y, ox, oy) || sample(img, x, y, bx, by); }
function blit(cv, fn, w, h, dx, dy, sc) {
	for (let y = 0; y < Math.round(h * sc); y++) for (let x = 0; x < Math.round(w * sc); x++) {
		const c = fn(Math.floor(x / sc), Math.floor(y / sc)); if (!c) continue;
		const i = ((dy + y) * 16 + dx + x) * 4; if (dx + x < 0 || dy + y < 0 || dx + x > 15 || dy + y > 15) continue;
		cv[i] = c[0]; cv[i + 1] = c[1]; cv[i + 2] = c[2]; cv[i + 3] = 255;
	}
}
function outline(cv) {
	const o = Buffer.from(cv);
	for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
		const i = (y * 16 + x) * 4; if (cv[i + 3]) continue;
		let n = false; for (const [a, b] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) { const xx = x + a, yy = y + b; if (xx >= 0 && yy >= 0 && xx < 16 && yy < 16 && cv[(yy * 16 + xx) * 4 + 3]) n = true; }
		if (n) { o[i] = 18; o[i + 1] = 14; o[i + 2] = 16; o[i + 3] = 255; }
	}
	return o;
}
function save(id, cv) {
	png.write(A + `textures/item/${id}.png`, 16, 16, outline(cv));
	fs.writeFileSync(A + `models/item/${id}.json`, JSON.stringify({ parent: 'minecraft:item/generated', textures: { layer0: `projecthero:item/${id}` } }, null, 2) + '\n');
	console.log('wrote', id);
}
for (const [id, skin] of [['hank_pym_ant_man', 'hank_wide'], ['scott_lang_ant_man', 'scott_wide']]) {
	const img = rd(A + `textures/entity/antman/${skin}.png`);
	// helmet: the pre-round-10 suit icon was the helmet (kept in git as the first version of *_suit.png)
	const helm = A + `textures/item/${id}_helmet.png`;
	if (!fs.existsSync(helm)) fs.copyFileSync(A + `textures/item/${id}_suit.png`, helm);
	fs.writeFileSync(A + `models/item/${id}_helmet.json`, JSON.stringify({ parent: 'minecraft:item/generated', textures: { layer0: `projecthero:item/${id}_helmet` } }, null, 2) + '\n');
	// chestplate: the body's front with the arms' fronts either side
	let cv = Buffer.alloc(16 * 16 * 4);
	blit(cv, layer(img, 20, 20, 20, 36), 8, 12, 4, 2, 1);
	blit(cv, layer(img, 44, 20, 44, 36), 3, 10, 1, 2, 1);
	blit(cv, layer(img, 36, 52, 52, 52), 3, 10, 12, 2, 1);
	png.write(A + `textures/item/${id}_suit.png`, 16, 16, outline(cv));
	console.log('wrote', id + '_suit');
	// leggings: the bottom of the body front (belt) over the two legs' fronts
	cv = Buffer.alloc(16 * 16 * 4);
	blit(cv, (x, y) => layer(img, 20, 20, 20, 36)(x, y + 7), 8, 5, 4, 1, 1);
	blit(cv, (x, y) => layer(img, 4, 20, 4, 36)(x, y), 4, 10, 4, 6, 1);
	blit(cv, (x, y) => layer(img, 20, 52, 4, 52)(x, y), 4, 10, 8, 6, 1);
	save(id + '_leggings', cv);
	// boots: the bottom of each leg's front, at 1.5x
	cv = Buffer.alloc(16 * 16 * 4);
	blit(cv, (x, y) => layer(img, 4, 20, 4, 36)(x, y + 7), 4, 5, 1, 6, 1.5);
	blit(cv, (x, y) => layer(img, 20, 52, 4, 52)(x, y + 7), 4, 5, 9, 6, 1.5);
	save(id + '_boots', cv);
}
