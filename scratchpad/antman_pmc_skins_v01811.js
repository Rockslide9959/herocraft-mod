// v0.18.11 Ant-Man suits from the user's PlanetMinecraft skins (user: "Use this skins for the suits please"):
//   Hank Pym       "Ant-Man | Avengers"   by outofspace2   https://www.planetminecraft.com/skin/ant-man-avengers/   (slim arms)
//   Hank, giant    "Giant-Man | Avengers" by outofspace2   https://www.planetminecraft.com/skin/giant-man-avengers/ (wide arms)
//   Scott Lang     "Ant-Man"              by DoctorBuster  https://www.planetminecraft.com/skin/ant-man-3394674/    (wide arms)
// Originals in scratchpad/antman_refs/pmc. The suit follows the wearer's arm cut, so each is written as a wide and a slim copy
// (arms stretched 3->4 px or trimmed 4->3 px). node scratchpad/antman_pmc_skins_v01811.js  (from the worktree root)
const p = require('./pnglib.js'), path = require('path');
const SRC = path.join(__dirname, 'antman_refs', 'pmc'), OUT = path.join(__dirname, '..', 'src/main/resources/assets/projecthero/textures/entity/antman');
const ARMS = [[40, 16], [32, 48], [40, 32], [48, 48]]; // right arm, left arm, right sleeve, left sleeve
const W2S = [0, 1, 3], S2W = [0, 0, 1, 2];
// v0.18.11 (user: "remove the regular skin so that the players skin can be seen as per usual"): Hank's open-face helmet had the
// PMC character's own face painted in (skin-tone nose, mouth, chin, ears and his blue eyes). That window is cut to transparent, so the
// wearer's own face shows through it (the suit is drawn over the wearer's model). Scott's helmet is closed: nothing to cut.
const flesh = (r, g, b) => r >= 0xe0 && g >= 0x90 && g <= 0xd8 && b >= 0x70 && b <= 0xc0 && r - b > 40;
function faceWindow(im) {
	const px = Buffer.from(im.px);
	let n = 0;
	for (let y = 0; y < 16; y++) for (let x = 0; x < 32; x++) {
		const i = (y * 64 + x) * 4;
		const [r, g, b, a] = px.subarray(i, i + 4);
		const front = x >= 8 && x < 16 && y >= 8;
		const eye = front && ((r === 0xff && g === 0xff && b === 0xff) || (r === 0x49 && g === 0xa0 && b === 0xe7));
		if (a > 20 && (flesh(r, g, b) || eye)) {
			px.fill(0, i, i + 4);
			n++;
		}
	}
	return { px, n };
}
function convert(im, toSlim) {
	const o = Buffer.from(im.px);
	const get = (x, y) => im.px.subarray((y * 64 + x) * 4, (y * 64 + x) * 4 + 4);
	const set = (x, y, c) => c.copy(o, (y * 64 + x) * 4);
	for (const [ox, oy] of ARMS) {
		for (let y = oy; y < oy + 16; y++) for (let x = ox; x < ox + 16; x++) o.fill(0, (y * 64 + x) * 4, (y * 64 + x) * 4 + 4);
		// faces: [srcX, srcW, dstX, dstW, rows] in the source cut and the target cut
		const wide = { top: [4, 4], bot: [8, 4], r: [0, 4], f: [4, 4], l: [8, 4], b: [12, 4] };
		const slim = { top: [4, 3], bot: [7, 3], r: [0, 4], f: [4, 3], l: [7, 4], b: [11, 3] };
		const [from, to] = toSlim ? [wide, slim] : [slim, wide];
		for (const k of Object.keys(wide)) {
			const [sx, sw] = from[k], [dx, dw] = to[k];
			const [y0, y1] = k === 'top' || k === 'bot' ? [0, 4] : [4, 16];
			for (let y = y0; y < y1; y++) for (let d = 0; d < dw; d++) {
				const s = sw === dw ? d : (dw < sw ? W2S[d] : S2W[d]);
				set(ox + dx + d, oy + y, get(ox + sx + s, oy + y));
			}
		}
	}
	return o;
}
for (const [file, key, slimSrc] of [['hank_ant_man_avengers_slim.png', 'hank', true], ['hank_giant_man_avengers_wide.png', 'hank_giant', false],
	['scott_ant_man_3394674_wide.png', 'scott', false]]) {
	const raw = p.read(path.join(SRC, file));
	const cut = faceWindow(raw);
	const im = { px: cut.px };
	p.write(path.join(OUT, `${key}_${slimSrc ? 'slim' : 'wide'}.png`), 64, 64, im.px);
	p.write(path.join(OUT, `${key}_${slimSrc ? 'wide' : 'slim'}.png`), 64, 64, convert(im, !slimSrc));
	console.log(key, 'face window', cut.n, 'px');
}
// the worn armour's own layer (only seen off a player, e.g. on an armour stand): the wide skin's top half is the armour layout.
// Run after antman_assets_v01811.js, which paints its own.
const AR = path.join(__dirname, '..', 'src/main/resources/assets/projecthero/textures/models/armor');
for (const [key, name] of [['hank', 'hank_pym_ant_man'], ['scott', 'scott_lang_ant_man']]) {
	const im = p.read(path.join(OUT, key + '_wide.png'));
	p.write(path.join(AR, name + '_layer_1.png'), 64, 32, Buffer.from(im.px.subarray(0, 64 * 32 * 4)));
}
console.log('armour layers');
