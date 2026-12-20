// v0.18.10 Asta's Black Form wing and horn (user: "upgrade his wing model to look like the wings in the reference images ... make the horn
// look better"). The wing is drawn as pixel art (a ragged, tattered devil wing: a spar rising from the shoulder blade and hooking over at
// the top, a membrane with torn fingers hanging from it, thorns on the outer edge), then every column of the art becomes solid cubes
// (spar 2 px deep, membrane 1 px), so the silhouette is exact from the front and back and still reads edge-on. The horn is six tapering
// segments that curve back. One 128x128 atlas for both, plus a glow mask (the violet edge) drawn full-bright.
//
//   node scratchpad/asta_wing_v0189.js [preview.png]
//
// writes textures/entity/asta/asta_wing.png, asta_wing_glow.png and src/client/.../asta/AstaWingModel.java
const fs = require('fs'), path = require('path');
const png = require('./pnglib.js');
const ROOT = path.join(__dirname, '..');
const TEX = path.join(ROOT, 'src/main/resources/assets/projecthero/textures/entity/asta');
const JAVA = path.join(ROOT, 'src/client/java/com/projecthero/mod/client/asta/AstaWingModel.java');

// ------------------------------------------------------------------ the art (v0.18.10 round 3: scratchpad/asta_wing_v3_shape.js)
const SHAPE = require('./asta_wing_v3_shape.js')(0.75);
const { AW, AH, RX, RY, art, inb, E, MEM, SPAR } = SHAPE;
let seed = 7;
const rnd = () => ((seed = (seed * 1103515245 + 12345) & 0x7fffffff) / 0x7fffffff);
const fingers = {};

// ------------------------------------------------------------------ colours
const filled = (x, y) => inb(x, y) && art[y][x] !== E;
const edge = (x, y) => !filled(x - 1, y) || !filled(x + 1, y) || !filled(x, y - 1) || !filled(x, y + 1);
const col = Array.from({ length: AH }, () => new Array(AW).fill(null));
const glow = Array.from({ length: AH }, () => new Array(AW).fill(null));
for (let y = 0; y < AH; y++) for (let x = 0; x < AW; x++) {
	const c = art[y][x];
	if (c === E) continue;
	const n = Math.round((rnd() - 0.5) * 8);
	let rgb;
	if (c === SPAR) {
		const lead = !filled(x + 1, y) || !filled(x, y - 1);
		rgb = lead ? [40, 30, 52] : [24, 18, 30]; // round 3: purple-black
	} else {
		// veins: lines from the root out to the fingers, a shade lighter than the membrane
				rgb = [12, 8, 18]; // round 3: the purple-black anti-magic tint
	}
	if (c === MEM && !filled(x, y + 1)) { // round 3: only the trailing edge, the anti-magic violet, faint
		rgb = [44, 22, 70];
		glow[y][x] = [34, 16, 58];
	}
	col[y][x] = rgb.map(v => Math.max(0, Math.min(255, v + n)));
}

// ------------------------------------------------------------------ preview
if (process.argv[2]) {
	const S = 12, b = Buffer.alloc(AW * S * AH * S * 4);
	for (let y = 0; y < AH * S; y++) for (let x = 0; x < AW * S; x++) {
		const c = col[Math.floor(y / S)][Math.floor(x / S)];
		b.set(c ? [...c, 255] : [170, 200, 240, 255], (y * AW * S + x) * 4);
	}
	png.write(process.argv[2], AW * S, AH * S, b);
}

// ------------------------------------------------------------------ boxes: every vertical run of one class in one column
const boxes = [];
for (let x = 0; x < AW; x++) {
	let y = 0;
	while (y < AH) {
		if (art[y][x] === E) { y++; continue; }
		const c = art[y][x];
		let y1 = y;
		while (y1 + 1 < AH && art[y1 + 1][x] === c) y1++;
		boxes.push({ x, y, h: y1 - y + 1, d: c === SPAR ? 2 : 1, cls: c });
		y = y1 + 1;
	}
}
// pack box UVs (box UV footprint: (2d + 2w) x (d + h), w = 1) on shelves in a 128x128 atlas; the horn gets the last shelf
const TW = 128, THt = 128;
const atlas = Buffer.alloc(TW * THt * 4), glowAtlas = Buffer.alloc(TW * THt * 4);
const put = (b, x, y, c, a = 255) => { if (x >= 0 && y >= 0 && x < TW && y < THt) b.set([...c, a], (y * TW + x) * 4); };
boxes.sort((a, b) => b.h - a.h);
let sx = 0, sy = 0, shelfH = 0;
for (const bx of boxes) {
	const fw = 2 * bx.d + 2, fh = bx.d + bx.h;
	if (sx + fw > TW) { sx = 0; sy += shelfH; shelfH = 0; }
	bx.u = sx; bx.v = sy; sx += fw; shelfH = Math.max(shelfH, fh);
	if (sy + fh > 100) throw new Error('atlas full');
	// faces (w = 1): top (u+d, v) 1 x d; bottom (u+d+1, v); then at v+d: west (u) d x h, north (u+d) 1 x h, east (u+d+1) d x h, south (u+2d+1) 1 x h
	const { u, v, d, h, x } = bx;
	for (let k = 0; k < d; k++) { put(atlas, u + d, v + k, col[bx.y][x]); put(atlas, u + d + 1, v + k, col[bx.y + h - 1][x]); }
	for (let r = 0; r < h; r++) {
		const c = col[bx.y + r][x], g = glow[bx.y + r][x];
		for (let k = 0; k < d; k++) { put(atlas, u + k, v + d + r, c); put(atlas, u + d + 1 + k, v + d + r, c); }
		put(atlas, u + d, v + d + r, c); put(atlas, u + 2 * d + 1, v + d + r, c);
		if (g) {
			for (let k = 0; k < d; k++) { put(glowAtlas, u + k, v + d + r, g); put(glowAtlas, u + d + 1 + k, v + d + r, g); }
			put(glowAtlas, u + d, v + d + r, g); put(glowAtlas, u + 2 * d + 1, v + d + r, g);
		}
	}
}
// the horn: six tapering segments; texOffs at (16 * k, 104); each region painted for its floored size, the front a shade lighter
const HORN = [[2.6, 1.7], [2.2, 1.7], [1.9, 1.6], [1.5, 1.6], [1.1, 1.5], [0.7, 1.6]]; // [thickness, length]
HORN.forEach(([t, l], k) => {
	const w = Math.max(1, Math.floor(t)), h = Math.max(1, Math.floor(l)), d = w;
	const u = 16 * k, v = 104;
	const shade = 26 + k * 7; // darker at the base, a little lighter towards the tip
	const base = [shade + 4, shade - 4, shade + 2], hi = [shade + 34, shade + 24, shade + 34];
	for (let y = 0; y < d + h + 2; y++) for (let x = 0; x < 2 * d + 2 * w + 2; x++) put(atlas, u + x, v + y, base);
	for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) put(atlas, u + d + x, v + d + y, hi); // the north face: the highlight
	put(atlas, u + d, v, hi); // the top's first pixel
});

png.write(path.join(TEX, 'asta_wing.png'), TW, THt, atlas);
png.write(path.join(TEX, 'asta_wing_glow.png'), TW, THt, glowAtlas);

// the wisp points: the torn finger tips (the lowest pixel of each finger column) and the hook
const tips = [];
for (const fx of Object.keys(fingers).map(Number)) {
	let y = AH - 1;
	while (y >= 0 && art[y][fx] === E) y--;
	if (y > 0 && (fingers[fx] || 0) >= 6) tips.push([fx - RX + 0.5, y - RY + 1]);
}
tips.push(...SHAPE.TIPS);

// ------------------------------------------------------------------ Java
const f = v => (Math.round(v * 1000) / 1000) + 'f';
let parts = '';
boxes.sort((a, b) => a.x - b.x || a.y - b.y);
boxes.forEach((bx, i) => {
	parts += `\t\tw.addOrReplaceChild("c${i}", CubeListBuilder.create().texOffs(${bx.u}, ${bx.v}).addBox(${f(bx.x - RX)}, ${f(bx.y - RY)}, ${f(-bx.d / 2)}, 1, ${bx.h}, ${bx.d}), PartPose.ZERO);\n`;
});
let horn = '';
HORN.forEach(([t, l], k) => {
	const parent = k === 0 ? 'hr' : 'h' + (k - 1);
	const y = k === 0 ? 0 : -HORN[k - 1][1];
	horn += `\t\tPartDefinition h${k} = ${parent}.addOrReplaceChild("h${k}", CubeListBuilder.create().texOffs(${16 * k}, 104).addBox(${f(-t / 2)}, ${f(-l)}, ${f(-t / 2)}, ${f(t)}, ${f(l)}, ${f(t)}),\n`
		+ `\t\t\t\tPartPose.offsetAndRotation(0f, ${f(y)}, 0f, ${k === 0 ? '0f' : '-0.24f'}, 0f, ${k === 0 ? '0f' : '-0.035f'}));\n`;
});
const java = `package com.projecthero.mod.client.asta;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * v0.18.10 GENERATED by {@code scratchpad/asta_wing_v0189.js} -- edit the script, not this file. Asta's Black Form wing (user: "upgrade his
 * wing model to look like the wings in the reference images"): a ragged devil wing of ${boxes.length} solid column cubes -- a spar rising from the
 * shoulder blade and hooking over at the top, a torn membrane with long fingers and thorns, violet at the torn edges -- and his horn, six
 * tapering segments curving back. In the wing's own space x runs out along the wing, y down, the root (0, 0) at the shoulder blade.
 */
public final class AstaWingModel {
	/** Where wisps of smoke leave the wing: the long finger tips and the hook, in the wing's own pixels. */
	public static final float[][] TIPS = { ${tips.map(t => '{ ' + f(t[0]) + ', ' + f(t[1]) + ' }').join(', ')} };
	private static ModelPart wing, horn;

	private AstaWingModel() {
	}

	public static ModelPart wing() {
		bake();
		return wing;
	}

	public static ModelPart horn() {
		bake();
		return horn;
	}

	private static void bake() {
		if (wing != null) {
			return;
		}
		MeshDefinition wm = new MeshDefinition();
		PartDefinition w = wm.getRoot().addOrReplaceChild("wing", CubeListBuilder.create(), PartPose.ZERO);
${parts}		wing = LayerDefinition.create(wm, ${TW}, ${THt}).bakeRoot().getChild("wing");
		MeshDefinition hm = new MeshDefinition();
		PartDefinition hr = hm.getRoot().addOrReplaceChild("horn", CubeListBuilder.create(), PartPose.ZERO);
${horn}		horn = LayerDefinition.create(hm, ${TW}, ${THt}).bakeRoot().getChild("horn");
	}
}
`;
fs.writeFileSync(JAVA, java);
console.log(boxes.length, 'wing cubes,', tips.length, 'tips; wrote', path.relative(ROOT, JAVA));
