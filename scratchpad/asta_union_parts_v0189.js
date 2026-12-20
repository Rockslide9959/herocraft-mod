// v0.18.10 Asta's Devil Union wings, horns and tail (user: "Update the wing model to look like the reference image and the horn model
// please and the positioning"): a wide jagged devil wing (bones fanning out from the shoulder blade, a torn scalloped membrane, long hanging
// strips, flame-like tendrils curling up off its top edge, a dark red edge glow) drawn as pixel art and turned into solid column cubes; two
// thick ram horns that curl round the sides of his head; and a long thin tail with a spade tip. One 256x128 atlas plus a glow mask.
//
//   node scratchpad/asta_union_parts_v0189.js [preview.png]
//
// writes textures/entity/asta/asta_union_wing.png, asta_union_wing_glow.png and src/client/.../asta/AstaUnionModel.java
const fs = require('fs'), path = require('path');
const png = require('./pnglib.js');
const ROOT = path.join(__dirname, '..');
const TEX = path.join(ROOT, 'src/main/resources/assets/projecthero/textures/entity/asta');
const JAVA = path.join(ROOT, 'src/client/java/com/projecthero/mod/client/asta/AstaUnionModel.java');

// ------------------------------------------------------------------ the art (v0.18.10 round 3: scratchpad/asta_wing_v3_shape.js)
const SHAPE = require('./asta_wing_v3_shape.js')(1);
const { AW, AH, RX, RY, art, inb, E, MEM, SPAR } = SHAPE;
let seed = 7;
const rnd = () => ((seed = (seed * 1103515245 + 12345) & 0x7fffffff) / 0x7fffffff);
const fingers = {};
const TENDRILS = [];
const WISPS = require('./asta_wing_v3_shape.js').wisps();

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
		rgb = lead ? [34, 22, 25] : [20, 13, 15]; // round 3: black, as the refs
	} else {
		// veins: lines from the root out to the fingers, a shade lighter than the membrane
				rgb = [8, 5, 6];
	}
	if (c === MEM && !filled(x, y + 1)) { // round 3: only the trailing edge, a faint dark red (refs: black, red kept to a minimum)
		rgb = [46, 8, 12];
		glow[y][x] = [30, 4, 8];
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
const TW = 256, THt = 128;
const atlas = Buffer.alloc(TW * THt * 4), glowAtlas = Buffer.alloc(TW * THt * 4);
const put = (b, x, y, c, a = 255) => { if (x >= 0 && y >= 0 && x < TW && y < THt) b.set([...c, a], (y * TW + x) * 4); };
boxes.sort((a, b) => b.h - a.h);
let sx = 0, sy = 0, shelfH = 0;
for (const bx of boxes) {
	const fw = 2 * bx.d + 2, fh = bx.d + bx.h;
	if (sx + fw > TW) { sx = 0; sy += shelfH; shelfH = 0; }
	bx.u = sx; bx.v = sy; sx += fw; shelfH = Math.max(shelfH, fh);
	if (sy + fh > 96) throw new Error('atlas full');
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
// a solid-coloured region for a part cube: base everywhere, the front (north) face and the top a shade lighter
const paint = (u, v, w, h, d, base, hi) => {
	for (let y = 0; y < d + h; y++) for (let x = 0; x < 2 * d + 2 * w; x++) put(atlas, u + x, v + y, base);
	for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) put(atlas, u + d + x, v + d + y, hi);
	for (let x = 0; x < w; x++) for (let y = 0; y < d; y++) put(atlas, u + d + x, v + y, hi);
};
// the ram horn: nine segments (AstaLayer roots it at (-3.6, -6.4, 0.4) px on the head, turned YP -0.8, ZP -0.3, XP -0.6; with
// CURL -0.6 and OUT 0.2 the path rises to y -9, sweeps back to z 6, comes down to y -3 past the ear and ends forward at z 1.5, x never
// inside -5: found by a small search over those five numbers), thick at the root and tapering, each turned against the last so it curls round; texOffs (12 k, 100)
const HORN = [[3.0, 2.2], [2.8, 2.2], [2.6, 2.1], [2.3, 2.0], [2.0, 1.9], [1.7, 1.8], [1.4, 1.7], [1.1, 1.6], [0.8, 1.6]]; // [thickness, length]
HORN.forEach(([t, l], k) => {
	const w = Math.max(1, Math.floor(t)), h = Math.max(1, Math.floor(l));
	const s = 20 + k * 6;
	// ridged: every other segment a shade lighter, like the rings of a ram's horn
	const base = k % 2 ? [s + 14, s + 6, s + 8] : [s, s - 6, s - 4];
	paint(12 * k, 100, w, h, w, base, base.map(c => c + 18));
});
// the tail: twelve thin segments (texOffs (10 k, 110)) and a spade tip of flat slabs (texOffs (16 k, 118))
const TAIL = Array.from({ length: 12 }, (_, k) => [1.9 - k * 0.07, 2.3]);
TAIL.forEach((_, k) => paint(10 * k, 110, 1, 2, 1, [22 + (k % 2) * 6, 14, 16], [40, 22, 26]));
const SPADE = [[4.2, 1.2], [3.0, 1.2], [1.6, 1.2], [0.6, 1.0]]; // [width, height] of each slab, widest at the top
SPADE.forEach(([w], k) => paint(16 * k, 118, Math.max(1, Math.floor(w)), 1, 1, [120, 16, 28], [168, 30, 40]));

// round 3: the shoulder wisps, one solid smoke-black region at (240, 100) shared by all their column cubes
for (let y = 0; y < 1 + WISPS.H; y++) for (let x = 0; x < 4; x++) put(atlas, 240 + x, 100 + y, (x + y) % 3 ? [17, 12, 14] : [24, 16, 19]);
const wispBoxes = [];
for (let x = 0; x < WISPS.W; x++) {
	let y = 0;
	while (y < WISPS.H) {
		if (!WISPS.art[y][x]) { y++; continue; }
		let y1 = y;
		while (y1 + 1 < WISPS.H && WISPS.art[y1 + 1][x]) y1++;
		wispBoxes.push({ x, y, h: y1 - y + 1 });
		y = y1 + 1;
	}
}
png.write(path.join(TEX, 'asta_union_wing.png'), TW, THt, atlas);
png.write(path.join(TEX, 'asta_union_wing_glow.png'), TW, THt, glowAtlas);

// the smoke points: the strip tips (wisps falling off) and the tendril ends (smoke rising off the top)
const tips = [];
for (const fx of Object.keys(fingers).map(Number)) {
	let y = AH - 1;
	while (y >= 0 && art[y][fx] === E) y--;
	if (y > 0) tips.push([fx - RX + 0.5, y - RY + 1]);
}
tips.push(...SHAPE.TIPS);
const tops = WISPS.tops.map(([x, y]) => [x, y]);

// ------------------------------------------------------------------ Java
const f = v => (Math.round(v * 1000) / 1000) + 'f';
let parts = '';
boxes.sort((a, b) => a.x - b.x || a.y - b.y);
boxes.forEach((bx, i) => {
	parts += `\t\tw.addOrReplaceChild("c${i}", CubeListBuilder.create().texOffs(${bx.u}, ${bx.v}).addBox(${f(bx.x - RX)}, ${f(bx.y - RY)}, ${f(-bx.d / 2)}, 1, ${bx.h}, ${bx.d}), PartPose.ZERO);\n`;
});
let wisp = '';
wispBoxes.forEach((bx, i) => {
	wisp += `\t\twp.addOrReplaceChild("c${i}", CubeListBuilder.create().texOffs(240, 100).addBox(${f(bx.x - WISPS.WX)}, ${f(bx.y - WISPS.WY)}, -0.5f, 1, ${bx.h}, 1), PartPose.ZERO);\n`;
});
let horn = '';
HORN.forEach(([t, l], k) => {
	const parent = k === 0 ? 'hr' : 'h' + (k - 1);
	const y = k === 0 ? 0 : -HORN[k - 1][1];
	horn += `\t\tPartDefinition h${k} = ${parent}.addOrReplaceChild("h${k}", CubeListBuilder.create().texOffs(${12 * k}, 100).addBox(${f(-t / 2)}, ${f(-l)}, ${f(-t / 2)}, ${f(t)}, ${f(l)}, ${f(t)}),\n`
		+ `\t\t\t\tPartPose.offsetAndRotation(0f, ${f(y)}, 0f, ${k === 0 ? '0f' : 'CURL'}, 0f, ${k === 0 ? '0f' : 'OUT'}));\n`;
});
let tail = '';
TAIL.forEach(([t, l], k) => {
	const parent = k === 0 ? 'tr' : 't' + (k - 1);
	const y = k === 0 ? 0 : TAIL[k - 1][1] - 0.15;
	tail += `\t\tPartDefinition t${k} = ${parent}.addOrReplaceChild("t${k}", CubeListBuilder.create().texOffs(${10 * k}, 110).addBox(${f(-t / 2)}, 0f, ${f(-t / 2)}, ${f(t)}, ${f(l)}, ${f(t)}),\n`
		+ `\t\t\t\tPartPose.offset(0f, ${f(y)}, 0f));\n`;
});
const last = 't' + (TAIL.length - 1), ly = TAIL[TAIL.length - 1][1] - 0.2;
let sy2 = ly, spade = '';
SPADE.forEach(([w, h], k) => {
	spade += `\t\t${last}.addOrReplaceChild("s${k}", CubeListBuilder.create().texOffs(${16 * k}, 118).addBox(${f(-w / 2)}, ${f(sy2)}, -0.3f, ${f(w)}, ${f(h)}, 0.6f), PartPose.ZERO);\n`;
	sy2 += h;
});
// the barbs: two short slabs pointing back up off the spade's top corners
spade += `\t\t${last}.addOrReplaceChild("b0", CubeListBuilder.create().texOffs(0, 118).addBox(-0.45f, -1.4f, -0.3f, 0.9f, 1.6f, 0.6f), PartPose.offsetAndRotation(1.9f, ${f(ly + 0.4)}, 0f, 0f, 0f, 0.7f));\n`;
spade += `\t\t${last}.addOrReplaceChild("b1", CubeListBuilder.create().texOffs(0, 118).addBox(-0.45f, -1.4f, -0.3f, 0.9f, 1.6f, 0.6f), PartPose.offsetAndRotation(-1.9f, ${f(ly + 0.4)}, 0f, 0f, 0f, -0.7f));\n`;
const java = `package com.projecthero.mod.client.asta;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * v0.18.10 GENERATED by {@code scratchpad/asta_union_parts_v0189.js} -- edit the script, not this file. Asta's Devil Union extras on the
 * player model (user: "Update the wing model to look like the reference image and the horn model please and the positioning"): a wide
 * devil wing of ${boxes.length} solid column cubes (round 3: one rising arm to a hooked tip, a membrane hanging under it with five ragged
 * tatters, a faint dark red trailing edge); slim smoke wisps rising from behind each shoulder; a thick ram
 * horn of nine tapering segments that curls round; a long thin tail of twelve segments ending in a spade. In the wing's own space x runs
 * out along the wing, y down, the root (0, 0) at the shoulder blade.
 */
public final class AstaUnionModel {
	/** Where smoke falls off the wing: the strip tips, in the wing's own pixels. */
	public static final float[][] TIPS = { ${tips.map(t => '{ ' + f(t[0]) + ', ' + f(t[1]) + ' }').join(', ')} };
	/** Where black smoke rises: the shoulder wisps' curled ends, in the wisp's own pixels (round 3). */
	public static final float[][] TOPS = { ${tops.map(t => '{ ' + f(t[0]) + ', ' + f(t[1]) + ' }').join(', ')} };
	public static final int TAIL_SEGMENTS = ${TAIL.length};
	/** Each horn segment turns this far back from the last (radians, about x) and this far out (about z). */
	private static final float CURL = -0.6f, OUT = 0.2f;
	private static ModelPart wing, horn, tail, wisp;
	private static ModelPart[] segments;

	private AstaUnionModel() {
	}

	public static ModelPart wing() {
		bake();
		return wing;
	}

	/** Round 3: the smoky black flame wisps rising from behind each shoulder, separate from the wing. */
	public static ModelPart wisp() {
		bake();
		return wisp;
	}

	public static ModelPart horn() {
		bake();
		return horn;
	}

	/** The tail's root; its segments ({@link #segment}) each hang off the last. */
	public static ModelPart tail() {
		bake();
		return tail;
	}

	/** Tail segment k (0 at his back). */
	public static ModelPart segment(int k) {
		bake();
		return segments[k];
	}

	private static void bake() {
		if (wing != null) {
			return;
		}
		MeshDefinition wm = new MeshDefinition();
		PartDefinition w = wm.getRoot().addOrReplaceChild("wing", CubeListBuilder.create(), PartPose.ZERO);
${parts}		MeshDefinition pm = new MeshDefinition();
		PartDefinition wp = pm.getRoot().addOrReplaceChild("wisp", CubeListBuilder.create(), PartPose.ZERO);
${wisp}		wisp = LayerDefinition.create(pm, ${TW}, ${THt}).bakeRoot().getChild("wisp");
		MeshDefinition hm = new MeshDefinition();
		PartDefinition hr = hm.getRoot().addOrReplaceChild("horn", CubeListBuilder.create(), PartPose.ZERO);
${horn}		MeshDefinition tm = new MeshDefinition();
		PartDefinition tr = tm.getRoot().addOrReplaceChild("tail", CubeListBuilder.create(), PartPose.ZERO);
${tail}${spade}		horn = LayerDefinition.create(hm, ${TW}, ${THt}).bakeRoot().getChild("horn");
		tail = LayerDefinition.create(tm, ${TW}, ${THt}).bakeRoot().getChild("tail");
		segments = new ModelPart[TAIL_SEGMENTS];
		ModelPart p = tail;
		for (int i = 0; i < TAIL_SEGMENTS; i++) {
			p = p.getChild("t" + i);
			segments[i] = p;
		}
		wing = LayerDefinition.create(wm, ${TW}, ${THt}).bakeRoot().getChild("wing");
	}
}
`;
fs.writeFileSync(JAVA, java);
console.log(boxes.length, 'wing cubes,', tips.length, 'tips; wrote', path.relative(ROOT, JAVA));
