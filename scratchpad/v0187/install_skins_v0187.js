// v0.18.7: installs the borrowed Skindex skins picked in scratchpad/v0187/skin_picks_v0187.txt
// (<texture path under textures/entity> <skindex id> <wide|slim> [glow]).
//   node scratchpad/v0187/install_skins_v0187.js <download dir with <role>/<id>.png> <all.txt: "role date/slug-id" lines>
// Slim skins going on a wide model get their arms widened (middle column doubled). "glow" rebuilds the <name>_glow.png
// full-bright layer from the bright, saturated pixels of the head (eyes / visor). Prints the source URL table.
const fs = require('fs'), path = require('path');
const png = require('../pnglib.js');
const [, , dl, allTxt] = process.argv;
const root = 'src/main/resources/assets/projecthero/textures/entity';
const pathsById = {};
for (const l of fs.readFileSync(allTxt, 'utf8').split(/\r?\n/)) {
	const [role, p] = l.trim().split(/\s+/);
	if (p) pathsById[p.split('-').pop()] = { role, p };
}
// pnglib ignores tRNS on truecolour (RGB) PNGs: apply the colour key so those skins keep their transparent overlay
function colourKey(file, im) {
	const b = fs.readFileSync(file);
	if (b[25] !== 2) return;
	for (let p = 8; p < b.length;) {
		const len = b.readUInt32BE(p), t = b.toString('ascii', p + 4, p + 8);
		if (t === 'tRNS') {
			const k = [b.readUInt16BE(p + 8), b.readUInt16BE(p + 10), b.readUInt16BE(p + 12)];
			for (let i = 0; i < im.px.length; i += 4) if (im.px[i] === k[0] && im.px[i + 1] === k[1] && im.px[i + 2] === k[2]) im.px[i + 3] = 0;
		}
		p += 12 + len;
	}
}
const isSlim = im => im.px[(25 * 64 + 54) * 4 + 3] === 0 && im.px[(25 * 64 + 55) * 4 + 3] === 0;
function widen(im) {
	const src = Buffer.from(im.px), out = im.px;
	const get = (x, y) => src.slice((y * 64 + x) * 4, (y * 64 + x) * 4 + 4);
	const put = (x, y, c) => c.copy(out, (y * 64 + x) * 4);
	const cols = [0, 1, 1, 2];
	for (const [ox, oy] of [[40, 16], [40, 32], [32, 48], [48, 48]]) {
		for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) put(ox + x, oy + y, Buffer.alloc(4));
		for (let y = 0; y < 4; y++) for (let i = 0; i < 4; i++) { put(ox + 4 + i, oy + y, get(ox + 4 + cols[i], oy + y)); put(ox + 8 + i, oy + y, get(ox + 7 + cols[i], oy + y)); }
		for (let y = 4; y < 16; y++) for (let i = 0; i < 4; i++) {
			put(ox + i, oy + y, get(ox + i, oy + y));
			put(ox + 4 + i, oy + y, get(ox + 4 + cols[i], oy + y));
			put(ox + 8 + i, oy + y, get(ox + 7 + i, oy + y));
			put(ox + 12 + i, oy + y, get(ox + 11 + cols[i], oy + y));
		}
	}
}
function glow(im) {
	const g = Buffer.alloc(64 * 64 * 4);
	const inHead = (x, y) => y >= 8 && y < 16 && ((x >= 8 && x < 16) || (x >= 40 && x < 48)); // face front + hat front only
	for (let y = 0; y < 64; y++) for (let x = 0; x < 64; x++) {
		const i = (y * 64 + x) * 4, [r, gg, b, a] = im.px.slice(i, i + 4);
		const mx = Math.max(r, gg, b), mn = Math.min(r, gg, b);
		if (a > 0 && inHead(x, y) && mx >= 170 && (mx - mn) >= 70) im.px.copy(g, i, i, i + 4);
	}
	return g;
}
const rows = [];
for (const l of fs.readFileSync('scratchpad/v0187/skin_picks_v0187.txt', 'utf8').split(/\r?\n/)) {
	const [target, id, model, extra] = l.trim().split(/\s+/);
	if (!id) continue;
	const src = pathsById[id];
	const file = path.join(dl, src.role, id + '.png');
	const im = png.read(file);
	colourKey(file, im);
	if (im.W !== 64 || im.H !== 64) throw new Error(id + ' is not 64x64');
	const slim = isSlim(im);
	if (slim && model === 'wide') widen(im);
	const dst = path.join(root, target);
	png.write(dst, 64, 64, im.px);
	if (extra === 'glow') png.write(dst.replace(/\.png$/, '_glow.png'), 64, 64, glow(im));
	const slug = src.p.split('/').pop().replace(/-\d+$/, '');
	rows.push(`${target}\thttps://www.minecraftskins.com/skin/${id}/${slug}/\t${slim ? 'slim' : 'wide'}${slim && model === 'wide' ? '->wide' : ''}`);
}
fs.writeFileSync('scratchpad/v0187/skin_sources_v0187.tsv', rows.join('\n') + '\n');
console.log(rows.join('\n'));
