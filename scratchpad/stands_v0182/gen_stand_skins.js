// v0.18.2: the skins for The World, Tusk Acts 1-4 and Mandom (64x64 player skins, painted face by face).
// node scratchpad/stands_v0182/gen_stand_skins.js <out dir>
const path = require('path');
const png = require(path.join(__dirname, '..', 'pnglib.js'));
const out = process.argv[2];

const hex = h => [parseInt(h.slice(1, 3), 16), parseInt(h.slice(3, 5), 16), parseInt(h.slice(5, 7), 16), 255];
const mix = (a, b, t) => a.map((v, i) => Math.round(v + (b[i] - v) * t));
const shade = (c, f) => [Math.min(255, Math.round(c[0] * f)), Math.min(255, Math.round(c[1] * f)), Math.min(255, Math.round(c[2] * f)), c[3]];
function rnd(x, y, s) { let n = x * 374761393 + y * 668265263 + s * 2147483647; n = (n ^ (n >> 13)) * 1274126177; return ((n ^ (n >> 16)) >>> 0) / 4294967295; }

function skin() { return { px: Buffer.alloc(64 * 64 * 4) }; }
function set(im, x, y, c) { if (x < 0 || y < 0 || x >= 64 || y >= 64 || !c) return; const i = (y * 64 + x) * 4; im.px[i] = c[0]; im.px[i + 1] = c[1]; im.px[i + 2] = c[2]; im.px[i + 3] = c[3] === undefined ? 255 : c[3]; }

// A model box at (u, v) of w x h x d: paint(face, x, y, fw, fh) -> colour (null = leave clear). Faces: top bottom right front left back.
function box(im, u, v, w, h, d, paint) {
	const faces = [
		['top', u + d, v, w, d], ['bottom', u + d + w, v, w, d],
		['right', u, v + d, d, h], ['front', u + d, v + d, w, h], ['left', u + d + w, v + d, d, h], ['back', u + d + w + d, v + d, w, h],
	];
	for (const [f, fx, fy, fw, fh] of faces) for (let y = 0; y < fh; y++) for (let x = 0; x < fw; x++) set(im, fx + x, fy + y, paint(f, x, y, fw, fh));
}
// the standard parts
const P = {
	head: [0, 0, 8, 8, 8], hat: [32, 0, 8, 8, 8],
	body: [16, 16, 8, 12, 4], jacket: [16, 32, 8, 12, 4],
	rarm: [40, 16, 4, 12, 4], rsleeve: [40, 32, 4, 12, 4], larm: [32, 48, 4, 12, 4], lsleeve: [48, 48, 4, 12, 4],
	rleg: [0, 16, 4, 12, 4], rpants: [0, 32, 4, 12, 4], lleg: [16, 48, 4, 12, 4], lpants: [0, 48, 4, 12, 4],
};
function part(im, name, paint) { const [u, v, w, h, d] = P[name]; box(im, u, v, w, h, d, paint); }
/** a base colour lit from the top with a little grain */
function lit(c, y, fh, x, seed, grain = 0.06) { return shade(c, 1.08 - 0.22 * (y / Math.max(1, fh - 1)) + (rnd(x, y, seed) - 0.5) * grain); }
function heart(x, y, cx, cy) { // a 5x4 heart, top-left at (cx, cy)
	const m = ['.#.#.', '#####', '.###.', '..#..'];
	const r = m[y - cy], ch = r && r[x - cx];
	return ch === '#';
}

// ------------------------------------------------------------------ The World
function theWorld() {
	const im = skin();
	const G = hex('#E8B923'), GD = hex('#A87C12'), GL = hex('#FFE27A'), K = hex('#1E2A1E'), LIME = hex('#9BE34A'), W = hex('#FFF6D8'), FACE = hex('#F2D27A');
	part(im, 'head', (f, x, y, fw, fh) => {
		let c = lit(f === 'front' ? FACE : G, y, fh, x, 1);
		if (f === 'front') {
			if (y === 3 && (x === 1 || x === 2 || x === 5 || x === 6)) c = K; // the visor band
			if (y === 4 && (x === 1 || x === 6)) c = K;
			if (y === 4 && (x === 2 || x === 5)) c = W; // white eyes
			if (y === 6 && x >= 3 && x <= 4) c = hex('#3A1E10'); // the lips
			if (y <= 1) c = lit(G, y, fh, x, 2);
		}
		if (f === 'top' && (x === 3 || x === 4)) c = GD;
		return c;
	});
	part(im, 'hat', (f, x, y, fw, fh) => { // the helmet's rim and the heart on its brow
		if (f === 'front' && y === 0) return GL;
		if (f === 'front' && heart(x, y, 2, 0) && y > 0) return LIME;
		if ((f === 'left' || f === 'right') && y <= 2) return shade(G, 0.85);
		if (f === 'back' && y <= 3) return shade(G, 0.9);
		return null;
	});
	part(im, 'body', (f, x, y, fw, fh) => {
		let c = lit(G, y, fh, x, 3);
		if (f === 'front') {
			if (y >= 6 && (x === 0 || x === 7)) c = GD;
			if ((y === 2 || y === 3) && x >= 2 && x <= 5) c = shade(G, 1.12); // the chest plate
			if (y === 7 && x >= 1 && x <= 6) c = K; // the belt
			if (y >= 8 && y <= 9 && (x === 3 || x === 4)) c = GD;
			if (y === 4 && (x === 3 || x === 4)) c = LIME;
		}
		if (f === 'back' && y === 7) c = K;
		return c;
	});
	part(im, 'jacket', (f, x, y) => (f === 'front' && heart(x, y, 0, 0) && y < 4 ? null : null));
	for (const arm of ['rarm', 'larm']) part(im, arm, (f, x, y, fw, fh) => {
		let c = lit(G, y, fh, x, 4);
		if (y === 4 || y === 5) c = K; // the dark bands
		if (y >= 10) c = lit(GL, y, fh, x, 5); // the gloves
		return c;
	});
	for (const s of ['rsleeve', 'lsleeve']) part(im, s, (f, x, y) => (y <= 2 && f !== 'bottom' ? (heart(x, y, 0, 0) && f === 'front' ? LIME : GD) : null)); // shoulder pads
	for (const leg of ['rleg', 'lleg']) part(im, leg, (f, x, y, fw, fh) => {
		let c = lit(G, y, fh, x, 6);
		if (y >= 10) c = lit(GD, y, fh, x, 7); // the boots
		if (f === 'front' && y === 5 && x >= 1 && x <= 2) c = LIME;
		return c;
	});
	for (const s of ['rpants', 'lpants']) part(im, s, (f, x, y) => (f === 'front' && y >= 4 && y <= 6 && heart(x, y, -0.0 | 0, 4) && x < 4 ? LIME : null));
	return im;
}

// ------------------------------------------------------------------ Tusk (Acts 1-4)
function tusk(act) {
	const im = skin();
	const PK = hex(['#FF9FC8', '#FF8FC0', '#E58BD8', '#C9A2F0'][act - 1]);
	const PD = shade(PK, 0.72), GO = hex('#F2C230'), W = hex('#FFFFFF'), K = hex('#2A1838'), ST = hex('#FFE680');
	part(im, 'head', (f, x, y, fw, fh) => {
		let c = lit(PK, y, fh, x, 10 + act);
		if (f === 'front') {
			// big round eyes (Act 1 cute, Act 4 narrow)
			if (act < 4) {
				if (y >= 3 && y <= 4 && (x === 1 || x === 2 || x === 5 || x === 6)) c = W;
				if (y === 4 && (x === 2 || x === 5)) c = K;
			} else {
				if (y === 4 && (x >= 1 && x <= 2 || x >= 5 && x <= 6)) c = ST;
			}
			if (y === 6 && x >= 3 && x <= 4) c = PD;
			if (y === 1 && (x === 3 || x === 4)) c = ST; // the star on the brow
			if (y === 0 && (x === 3 || x === 4) && act >= 2) c = GO;
		}
		if (f === 'top' && rnd(x, y, act) > 0.75) c = PD;
		return c;
	});
	part(im, 'hat', (f, x, y) => {
		// Act 2+: the ridged crest; Act 3: holes (dark spirals) on the sides; Act 4: the gold horns
		if (act >= 2 && f === 'top' && (x === 3 || x === 4)) return GO;
		if (act >= 2 && f === 'front' && y === 0 && x >= 2 && x <= 5) return shade(GO, 0.9);
		if (act === 3 && (f === 'left' || f === 'right') && y >= 3 && y <= 5 && x >= 2 && x <= 5) return (x + y) % 2 ? K : PD;
		if (act === 4 && (f === 'left' || f === 'right') && y <= 1) return GO;
		return null;
	});
	part(im, 'body', (f, x, y, fw, fh) => {
		let c = lit(PK, y, fh, x, 20 + act);
		if (f === 'front') {
			if ((y === 2 || y === 3) && (x === 3 || x === 4)) c = ST; // the star
			if (y === 3 && (x === 2 || x === 5)) c = ST;
			if (act >= 2 && y === 6 && x >= 1 && x <= 6) c = GO; // the golden band
			if (act >= 3 && y >= 8 && (x + y) % 3 === 0) c = PD;
		}
		if (f === 'back' && act >= 2 && y === 6) c = GO;
		return c;
	});
	for (const arm of ['rarm', 'larm']) part(im, arm, (f, x, y, fw, fh) => {
		let c = lit(PK, y, fh, x, 30 + act);
		if (y >= 10) c = lit(act >= 2 ? GO : PD, y, fh, x, 31); // the nail-tipped hands
		if (act === 4 && y === 3) c = GO;
		return c;
	});
	for (const leg of ['rleg', 'lleg']) part(im, leg, (f, x, y, fw, fh) => {
		let c = lit(act < 4 ? PD : PK, y, fh, x, 40 + act);
		if (act < 4 && y >= 6) c = lit(shade(PD, 0.85), y, fh, x, 41); // Acts 1-3: a little tail-like lower half
		if (y >= 10) c = lit(act === 4 ? GO : PD, y, fh, x, 42);
		return c;
	});
	if (act === 4) for (const s of ['rsleeve', 'lsleeve']) part(im, s, (f, x, y) => (y <= 1 ? GO : null));
	return im;
}

// ------------------------------------------------------------------ Mandom
function mandom() {
	const im = skin();
	const PK = hex('#F59AC0'), PD = hex('#B8628C'), CY = hex('#7FD8E6'), CD = hex('#3E8E9C'), GO = hex('#E8C25A'), W = hex('#FFFFFF'), K = hex('#20202A');
	part(im, 'head', (f, x, y, fw, fh) => {
		let c = lit(PK, y, fh, x, 50);
		if (f === 'front') {
			if (y === 3 && (x === 2 || x === 5)) c = W;
			if (y === 4 && (x === 2 || x === 5)) c = K;
			if (y === 6 && x >= 2 && x <= 5) c = PD; // the wide mouth
		}
		return c;
	});
	part(im, 'hat', (f, x, y) => ((f === 'top' || y <= 1) && (x + y) % 2 === 0 ? PD : null)); // the tendrils
	part(im, 'body', (f, x, y, fw, fh) => {
		let c = lit(CY, y, fh, x, 51);
		if (f === 'front') {
			// a clock face on the chest
			const dx = x - 3.5, dy = y - 4.5, r = Math.sqrt(dx * dx + dy * dy);
			if (r <= 3.2) c = r > 2.4 ? GO : W;
			if (r <= 2.4 && ((x === 3 || x === 4) && y >= 2 && y <= 4)) c = K; // twelve
			if (r <= 2.4 && y === 4 && x === 5) c = K; // three
		}
		if (y >= 10) c = lit(CD, y, fh, x, 52);
		return c;
	});
	for (const arm of ['rarm', 'larm']) part(im, arm, (f, x, y, fw, fh) => (y >= 9 ? lit(PK, y, fh, x, 53) : lit(CD, y, fh, x, 54)));
	for (const leg of ['rleg', 'lleg']) part(im, leg, (f, x, y, fw, fh) => (y >= 8 ? lit(PD, y, fh, x, 55) : lit(CD, y, fh, x, 56)));
	return im;
}

const w = (name, im) => { png.write(path.join(out, name), 64, 64, im.px); console.log('wrote ' + name); };
w('the_world.png', theWorld());
for (let a = 1; a <= 4; a++) w('tusk_act' + a + '.png', tusk(a));
w('mandom.png', mandom());
