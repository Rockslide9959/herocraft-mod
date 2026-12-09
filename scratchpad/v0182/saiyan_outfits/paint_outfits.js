// v0.18.2 Saiyan outfits, round 2: Goku's gi and Vegeta's battle suit PAINTED texel by texel (they replace the PlanetMinecraft cuts that
// make_outfits.js made; those skins are kept as the colour reference).
//
//   node scratchpad/v0182/saiyan_outfits/paint_outfits.js
//
// User (play-test): "remove the helmets ... change the armour textures to match how the armours actually look". So no head at all, and:
//   Goku   orange gi top with the blue undershirt in the V neck and short blue sleeves, the turtle-school circle on the chest and back, the
//          blue belt with its knot and a tail, orange trousers bunched into blue boots with a yellow cuff and red laces, blue wristbands.
//   Vegeta blue bodysuit, white chest armour with gold shoulder straps and the gold belly band (in the overlay layer so it stands off the
//          suit), gold shoulder pads, white gloves, white boots with gold toe caps.
// Bare skin (Goku's arms) stays transparent so the wearer's own skin shows. Writes:
//   textures/entity/saiyan/<goku|vegeta>_<wide|slim>.png   costume skins (64x64, QuirkCostume draws them)
//   textures/item/<goku|vegeta>_outfit_<chestplate|leggings|boots>.png   inventory icons (16x16)
//   textures/models/armor/<goku|vegeta>_outfit_layer_<1|2>.png   the vanilla armour fallback (only if another mod draws vanilla armour)
const fs = require('fs'), path = require('path');
const PNG = require('../../pnglib.js');
const ROOT = path.resolve(__dirname, '..', '..', '..');
const ASSETS = path.join(ROOT, 'src/main/resources/assets/projecthero/textures');

class Img {
	constructor(w, h) { this.w = w; this.h = h; this.d = Buffer.alloc(w * h * 4); }
	get(x, y) { const i = (y * this.w + x) * 4; return [this.d[i], this.d[i + 1], this.d[i + 2], this.d[i + 3]]; }
	set(x, y, c) { if (!c || x < 0 || y < 0 || x >= this.w || y >= this.h) return; const i = (y * this.w + x) * 4; this.d[i] = c[0]; this.d[i + 1] = c[1]; this.d[i + 2] = c[2]; this.d[i + 3] = c[3] === undefined ? 255 : c[3]; }
	save(file) { fs.mkdirSync(path.dirname(file), { recursive: true }); PNG.write(file, this.w, this.h, this.d); console.log('wrote', path.relative(ROOT, file)); }
}
const hex = h => [parseInt(h.slice(1, 3), 16), parseInt(h.slice(3, 5), 16), parseInt(h.slice(5, 7), 16), 255];
const shade = (c, k) => c && [Math.max(0, Math.min(255, Math.round(c[0] * k))), Math.max(0, Math.min(255, Math.round(c[1] * k))), Math.max(0, Math.min(255, Math.round(c[2] * k))), 255];
// a little cloth grain, the same every run
const grain = (x, y, s) => { let h = (x * 374761393 + y * 668265263 + s * 2147483647) >>> 0; h = ((h ^ (h >>> 13)) * 1274126177) >>> 0; return 0.96 + ((h & 255) / 255) * 0.07; };

/** Paints a Minecraft box (u, v, w wide, h tall, d deep) face by face: fn(face, x, y, faceW, faceH) gives a colour or null. */
function box(img, u, v, w, h, d, fn, seed) {
	const faces = { top: [u + d, v, w, d], bottom: [u + d + w, v, w, d], right: [u, v + d, d, h], front: [u + d, v + d, w, h], left: [u + d + w, v + d, d, h], back: [u + d + w + d, v + d, w, h] };
	for (const [f, [fx, fy, fw, fh]] of Object.entries(faces)) {
		for (let y = 0; y < fh; y++) for (let x = 0; x < fw; x++) {
			const c = fn(f, x, y, fw, fh);
			if (c) img.set(fx + x, fy + y, shade(c, grain(fx + x, fy + y, seed) * (f === 'back' ? 0.93 : f === 'right' || f === 'left' ? 0.96 : 1)));
		}
	}
}

// ------------------------------------------------------------------ Goku
const G = { o: hex('#F28A1E'), oL: hex('#FFAA45'), oD: hex('#C9650F'), oDD: hex('#A34F0A'), b: hex('#2856B0'), bL: hex('#3C74D0'), bD: hex('#1A3A80'),
	y: hex('#F2C230'), r: hex('#C42A22'), w: hex('#F4F1EA'), k: hex('#1C1C1C') };
function gokuBody(f, x, y, w) {
	if (f === 'top') return x >= 2 && x <= 5 && y >= 1 && y <= 2 ? G.b : G.o;
	if (f === 'bottom') return G.oD;
	if (y === 9) return G.b; // belt
	if (y === 10) return G.bD;
	if (f === 'front') {
		const vee = (y === 0 && x >= 2 && x <= 5) || (y === 1 && x >= 3 && x <= 5) || (y === 2 && x >= 3 && x <= 4) || (y === 3 && x === 4);
		if (vee) return y === 0 ? G.bD : G.b;
		const lapel = (y === 0 && x === 1) || (y === 1 && x === 2) || (y === 2 && x === 2) || (y === 3 && x === 3) || (y === 4 && x === 4);
		if (lapel) return G.oL;
		if (x >= 5 && x <= 6 && y >= 4 && y <= 5) return x === 6 && y === 5 ? G.k : G.w; // the school symbol on the chest
		if (y === 11 && x === 2) return G.b; // the knot's tail
		if (y === 8) return G.oD; // the gi blouses over the belt
		return x === 0 || x === w - 1 ? G.oD : G.o;
	}
	if (f === 'back') {
		const disc = (y === 2 || y === 6) ? x >= 3 && x <= 4 : y >= 3 && y <= 5 && x >= 2 && x <= 5;
		if (disc) return [[3, 3], [4, 3], [3, 4], [4, 5], [3, 5]].some(([a, b]) => a === x && b === y) ? G.k : G.w;
		if (y === 8) return G.oD;
		return x === 0 || x === w - 1 ? G.oD : G.o;
	}
	return y === 8 ? G.oD : y >= 2 && y <= 6 && x === 0 ? G.oD : G.o; // sides
}
function gokuArm(f, x, y) {
	if (f === 'top') return G.b;
	if (f === 'bottom') return null;
	if (y <= 2) return y === 0 ? G.bL : G.b; // undershirt sleeve
	if (y === 3) return G.bD;
	if (y >= 7 && y <= 9) return y === 7 ? G.bL : y === 9 ? G.bD : G.b; // wristband
	return null; // bare arm and hand: the wearer's own skin
}
const gokuLeg = right => (f, x, y, w) => {
	if (f === 'top') return G.o;
	if (f === 'bottom') return G.bD;
	if (right && f === 'front' && x >= 1 && x <= 2 && y <= 1) return y === 0 || x === 1 ? G.b : G.o; // belt tail over the thigh
	if (y <= 5) return (f === 'front' && (x === 0 || x === w - 1)) || (f !== 'front' && x === 0) ? G.oD : y === 0 ? G.oL : G.o;
	if (y <= 7) return y === 7 ? G.oDD : G.oD; // bunched into the boots
	if (y === 8) return G.y;
	if (f === 'front' && y <= 10 && x >= 1 && x <= 2) return (x + y) % 2 ? G.r : shade(G.r, 0.8); // laces
	return y === 11 ? G.bD : G.b;
};

// ------------------------------------------------------------------ Vegeta
const V = { b: hex('#22509E'), bL: hex('#3468BC'), bD: hex('#163872'), w: hex('#F2F2F0'), wS: hex('#D3D6DC'), wD: hex('#AEB3BC'),
	g: hex('#EBB826'), gL: hex('#FFD658'), gD: hex('#B88412'), gl: hex('#F7F7F7') };
function vegetaBodyBase(f, x, y, w) {
	if (f === 'front' || f === 'back') return x === 0 || x === w - 1 ? V.bD : V.b;
	return f === 'top' ? V.bL : V.b;
}
function vegetaArmour(f, x, y, w) { // the chest armour, in the overlay
	if (f === 'bottom') return null;
	if (f === 'top') return x <= 1 || x >= w - 2 ? V.g : y === 0 || y === 3 ? V.wS : null;
	if (y >= 9) return null;
	if (y === 7) return V.g; // belly band
	if (y === 8) return V.gD;
	if (f === 'front' || f === 'back') {
		if (y <= 1 && (x <= 1 || x >= w - 2)) return y === 0 ? V.gL : V.g; // shoulder straps
		if (y === 0) return null; // the suit's collar
		if (f === 'front' && y === 4 && (x === 1 || x === 2 || x === 5 || x === 6)) return V.wS; // chest plates
		if (f === 'front' && (x === 3 || x === 4) && y >= 2 && y <= 6) return x === 3 ? V.w : V.wS;
		return y === 6 ? V.wS : V.w;
	}
	return y <= 1 ? V.g : x === 0 ? V.wS : V.w; // sides
}
function vegetaArmBase(f, x, y) {
	if (f === 'top') return V.bL;
	if (f === 'bottom') return V.gl;
	if (y >= 8) return y === 8 ? V.wS : V.gl; // gloves
	return y === 7 ? V.bD : V.b;
}
const vegetaArmOver = outer => (f, x, y) => { // gold shoulder pad and the glove cuff
	if (f === 'top') return V.g;
	if (f === 'bottom') return null;
	if (y <= 1 && (f === outer || f === 'front' || f === 'back')) return y === 0 ? V.gL : V.gD;
	if (y === 8) return V.w;
	return null;
};
function vegetaLeg(f, x, y, w) {
	if (f === 'top') return V.b;
	if (f === 'bottom') return V.wD;
	if (y <= 7) return (f === 'front' || f === 'back') && (x === 0 || x === w - 1) ? V.bD : y === 7 ? V.bD : V.b;
	if (f === 'front' && y >= 10) return y === 10 ? V.gL : V.g; // toe caps
	return y === 8 ? V.wS : y === 11 ? V.wS : V.gl;
}
const vegetaLegOver = (f, x, y) => (f !== 'top' && f !== 'bottom' && y === 8 ? V.w : null); // boot cuff

function skin(slim, parts) {
	const img = new Img(64, 64), a = slim ? 3 : 4;
	box(img, 16, 16, 8, 12, 4, parts.body, 1);
	if (parts.bodyOver) box(img, 16, 32, 8, 12, 4, parts.bodyOver, 2);
	box(img, 40, 16, a, 12, 4, parts.arm, 3);
	box(img, 32, 48, a, 12, 4, parts.arm, 4);
	if (parts.armOverR) box(img, 40, 32, a, 12, 4, parts.armOverR, 5);
	if (parts.armOverL) box(img, 48, 48, a, 12, 4, parts.armOverL, 6);
	box(img, 0, 16, 4, 12, 4, parts.legR, 7);
	box(img, 16, 48, 4, 12, 4, parts.legL, 8);
	if (parts.legOver) { box(img, 0, 32, 4, 12, 4, parts.legOver, 9); box(img, 0, 48, 4, 12, 4, parts.legOver, 10); }
	return img;
}
const OUTFITS = {
	goku: { body: gokuBody, arm: gokuArm, legR: gokuLeg(true), legL: gokuLeg(false) },
	vegeta: { body: vegetaBodyBase, bodyOver: vegetaArmour, arm: vegetaArmBase, armOverR: vegetaArmOver('right'), armOverL: vegetaArmOver('left'),
		legR: vegetaLeg, legL: vegetaLeg, legOver: vegetaLegOver },
};

// ------------------------------------------------------------------ icons (16x16)
const ICONS = {
	goku_outfit_chestplate: { K: '#3A1D08', O: G.o, L: G.oL, o: G.oD, B: G.b, b: G.bD, W: G.w, k: G.k, rows: [
		'................',
		'..KKKKK..KKKKK..',
		'.KBBOOKBBKOOBBK.',
		'KBBBOOLBBOOOBBBK',
		'KBBKOOOLBOOOKBBK',
		'KbbKOOOOLOWkKbbK',
		'.KKKOOOOOLOOKKK.',
		'...KoOOOOOLOK...',
		'...KoOOOOOOoK...',
		'...KBBBBBBBBK...',
		'...KbbBbbbbbK...',
		'...KoOBoOOOoK...',
		'...KoOOBOOOoK...',
		'...KooooooooK...',
		'...KKKKKKKKKK...',
		'................'] },
	goku_outfit_leggings: { K: '#3A1D08', O: G.o, L: G.oL, o: G.oD, B: G.b, b: G.bD, rows: [
		'................',
		'...KKKKKKKKKK...',
		'...KBBBBBBBBK...',
		'...KbbBbbbbbK...',
		'...KOLBOOOOoK...',
		'...KOLOBOOOoK...',
		'...KOLOKKOLoK...',
		'...KOLoKKOLoK...',
		'...KOLoKKOLoK...',
		'...KOLoKKOLoK...',
		'...KOLoKKOLoK...',
		'...KOLoKKOLoK...',
		'...KoooKKoooK...',
		'...KKKK..KKKK...',
		'................',
		'................'] },
	goku_outfit_boots: { K: '#0E1A3A', B: G.b, b: G.bD, L: G.bL, Y: G.y, R: G.r, rows: [
		'................',
		'................',
		'................',
		'..KKKK....KKKK..',
		'..KYYK....KYYK..',
		'..KLRK....KLRK..',
		'..KBRK....KBRK..',
		'..KBRK....KBRK..',
		'..KBRBK...KBRBK.',
		'..KBBBBK..KBBBBK',
		'..KBBBBK..KBBBBK',
		'..KbbbbK..KbbbbK',
		'..KKKKKK..KKKKKK',
		'................',
		'................',
		'................'] },
	vegeta_outfit_chestplate: { K: '#0E1A3A', W: V.w, w: V.wS, d: V.wD, G: V.g, g: V.gD, l: V.gL, B: V.b, b: V.bD, rows: [
		'................',
		'.KKKKKK..KKKKKK.',
		'KllllGKBBKGllllK',
		'KGGGgGWKKWGgGGGK',
		'KggKgWWWwWWgKggK',
		'KBBKWwwWwwwWKBBK',
		'KbBKWWWWwWWWKBbK',
		'.KKKWWWWwWWWKKK.',
		'...KwWWWwWWwK...',
		'...KlllllllGK...',
		'...KGGGGGGGGK...',
		'...KgGgGGgGgK...',
		'...KggggggggK...',
		'...KKKKKKKKKK...',
		'................',
		'................'] },
	vegeta_outfit_leggings: { K: '#0E1A3A', B: V.b, L: V.bL, b: V.bD, rows: [
		'................',
		'...KKKKKKKKKK...',
		'...KLLLLLLLbK...',
		'...KLBBBBBBbK...',
		'...KLBBBBBBbK...',
		'...KLBBBBBBbK...',
		'...KLBBKKLBbK...',
		'...KLBbKKLBbK...',
		'...KLBbKKLBbK...',
		'...KLBbKKLBbK...',
		'...KLBbKKLBbK...',
		'...KLBbKKLBbK...',
		'...KbbbKKbbbK...',
		'...KKKK..KKKK...',
		'................',
		'................'] },
	vegeta_outfit_boots: { K: '#0E1A3A', W: V.gl, w: V.wS, d: V.wD, G: V.g, l: V.gL, g: V.gD, rows: [
		'................',
		'................',
		'................',
		'..KKKK....KKKK..',
		'..KWWK....KWWK..',
		'..KWwK....KWwK..',
		'..KWwK....KWwK..',
		'..KWwK....KWwK..',
		'..KWwWK...KWwWK.',
		'..KWWWlK..KWWWlK',
		'..KWWlGK..KWWlGK',
		'..KddggK..KddggK',
		'..KKKKKK..KKKKKK',
		'................',
		'................',
		'................'] },
};
function icon(name, spec) {
	const img = new Img(16, 16);
	spec.rows.forEach((row, y) => {
		if (row.length !== 16) throw new Error(name + ' row ' + y + ' is ' + row.length + ' wide');
		[...row].forEach((ch, x) => {
			if (ch === '.') return;
			const c = spec[ch];
			if (!c) throw new Error(name + ': no colour for ' + ch);
			img.set(x, y, typeof c === 'string' ? hex(c) : c);
		});
	});
	img.save(path.join(ASSETS, 'item', name + '.png'));
}

/** The vanilla armour texture (64x32, the old skin layout): only drawn if some other mod renders vanilla armour over the costume skip. */
function armourLayer(wide, file, legsOnly) {
	const img = new Img(64, 32);
	for (let y = 16; y < 32; y++) for (let x = 0; x < 56; x++) {
		const inLeg = x < 16, inBody = x >= 16 && x < 40;
		if (legsOnly ? (inLeg || inBody) : true) img.set(x, y, wide.get(x, y)[3] ? wide.get(x, y) : null);
	}
	img.save(file);
}

for (const [name, parts] of Object.entries(OUTFITS)) {
	const wide = skin(false, parts);
	wide.save(path.join(ASSETS, 'entity/saiyan', name + '_wide.png'));
	skin(true, parts).save(path.join(ASSETS, 'entity/saiyan', name + '_slim.png'));
	armourLayer(wide, path.join(ASSETS, 'models/armor', name + '_outfit_layer_1.png'), false);
	armourLayer(wide, path.join(ASSETS, 'models/armor', name + '_outfit_layer_2.png'), true);
}
for (const [name, spec] of Object.entries(ICONS)) icon(name, spec);
