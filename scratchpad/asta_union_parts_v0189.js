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

// ------------------------------------------------------------------ the art (x out along the wing, y down; root = the shoulder blade)
const AW = 36, AH = 46, RX = 1, RY = 26;
let seed = 7;
const rnd = () => ((seed = (seed * 1103515245 + 12345) & 0x7fffffff) / 0x7fffffff);
const E = 0, MEM = 1, SPAR = 2;
const art = Array.from({ length: AH }, () => new Array(AW).fill(E));
const inb = (x, y) => x >= 0 && y >= 0 && x < AW && y < AH;
const lerp = (pts, y) => { // x of a polyline at row y (pts sorted by descending y)
	for (let i = 0; i < pts.length - 1; i++) {
		const [x0, y0] = pts[i], [x1, y1] = pts[i + 1];
		if (y <= y0 && y >= y1) return y0 === y1 ? x0 : x0 + (x1 - x0) * (y0 - y) / (y0 - y1);
	}
	return null;
};
// the bones: from the root (the shoulder blade) out to the tips -- the main spar rises and hooks over at the top, the others fan out
const BONES = [
	[[RX, RY], [4, 17], [8, 9], [11, 5]],
	[[RX, RY], [9, 15], [17, 7]],
	[[RX, RY], [13, 18], [25, 11]],
	[[RX, RY], [16, 22], [32, 17]],
	[[RX, RY], [16, 26], [34, 26]],
	[[RX, RY], [13, 30], [29, 34]],
];
// flame-like tendrils curling up off the top of the wing (thin, solid, tapering)
// v0.18.10 slim pass (user: "the wings are wayyy too huge"): three slim curls along the top edge, not six thick ones
const TENDRILS = [
	[[11, 5], [10.5, 2.5], [12, 0.6], [14, 0.5]],
	[[17, 7], [17.5, 4], [19.5, 2.6], [20.5, 4]],
	[[25, 11], [26.5, 8], [28.5, 7.6]],
];

const thick = (x, y) => Math.max(1.0, 2.3 - Math.hypot(x - RX, y - RY) * 0.06);
const stroke = (pts, t) => {
	for (let i = 0; i < pts.length - 1; i++) {
		const [x0, y0] = pts[i], [x1, y1] = pts[i + 1];
		const n = Math.ceil(Math.hypot(x1 - x0, y1 - y0) * 4);
		for (let k = 0; k <= n; k++) {
			const x = x0 + (x1 - x0) * k / n, y = y0 + (y1 - y0) * k / n, r = t(x, y) / 2;
			for (let yy = Math.floor(y - r - 1); yy <= Math.ceil(y + r); yy++) for (let xx = Math.floor(x - r - 1); xx <= Math.ceil(x + r); xx++) {
				if (inb(xx, yy) && Math.hypot(xx + 0.5 - x, yy + 0.5 - y) <= r + 0.1) art[yy][xx] = SPAR;
			}
		}
	}
};
// the membrane: a polygon through the bone tips, each edge between two tips sagging in towards the root (a bat-like scallop),
// then along a torn bottom of hanging strips back to the root
const tipsB = BONES.map(b => b[b.length - 1]);
const poly = [[RX, RY]];
const sag = (p, q, amt) => { // points along p->q bowed towards the root
	const out = [];
	for (let k = 1; k <= 6; k++) {
		const t = k / 6, x = p[0] + (q[0] - p[0]) * t, y = p[1] + (q[1] - p[1]) * t, s = Math.sin(Math.PI * t) * amt;
		const dx = RX - x, dy = RY - y, l = Math.hypot(dx, dy) || 1;
		out.push([x + dx / l * s, y + dy / l * s]);
	}
	return out;
};
poly.push(tipsB[0]);
for (let i = 0; i < tipsB.length - 1; i++) poly.push(...sag(tipsB[i], tipsB[i + 1], i === 0 ? 2.2 : 3.6));
// torn bottom: from the last tip back to the root, strips hanging down between notches
const STRIPS = [[27, 43, 36], [23.5, 40, 35], [20, 45, 34], [16.5, 41, 35], [13, 44, 34], [9.5, 40, 34], [6, 43, 33], [3, 38, 32]]; // [x, tip y, notch y]
let prev = tipsB[tipsB.length - 1];
for (const [x, y, ny] of STRIPS) {
	poly.push([x + 1.9, ny]);          // the tear before the strip
	poly.push([x + 0.9, y - 3]);
	poly.push([x + 0.5, y]);           // the strip tip
	poly.push([x - 0.6, y - 4]);
	prev = [x - 1, ny];
}
poly.push([0.2, 32], [0, RY + 1]);
const inside = (px, py) => {
	let c = false;
	for (let i = 0, j = poly.length - 1; i < poly.length; j = i++) {
		const [xi, yi] = poly[i], [xj, yj] = poly[j];
		if ((yi > py) !== (yj > py) && px < (xj - xi) * (py - yi) / (yj - yi) + xi) c = !c;
	}
	return c;
};
for (let y = 0; y < AH; y++) for (let x = 0; x < AW; x++) if (inside(x + 0.5, y + 0.5)) art[y][x] = MEM;
// thorns off the bone tips
for (const [tx, ty, dx, dy] of [[34, 26, 1, 0], [29, 34, 1, 1], [32, 17, 1, -1]]) {
	for (let k = 0; k <= 1; k++) if (inb(Math.round(tx + dx * k), Math.round(ty + dy * k))) art[Math.round(ty + dy * k)][Math.round(tx + dx * k)] = SPAR;
}
// a few torn holes in the membrane
for (const [hx, hy] of [[14, 22], [9, 27], [20, 27], [24, 20]]) if (inb(hx, hy) && art[hy][hx] === MEM) art[hy][hx] = E;
for (const b of BONES) stroke(b, thick);
for (const t of TENDRILS) stroke(t, (x, y) => Math.max(0.8, 1.2 - Math.hypot(x - t[0][0], y - t[0][1]) * 0.1));
const fingers = {}; STRIPS.forEach(([x, y, ny]) => { fingers[Math.round(x)] = 8; });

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
		rgb = lead ? [52, 34, 38] : [30, 20, 23];
	} else {
		// veins: lines from the root out to the fingers, a shade lighter than the membrane
				rgb = [13, 8, 10];
	}
	if (c === MEM && (!filled(x, y + 1) || !filled(x + 1, y) || (!filled(x, y - 1) && x > 9))) {
		const low = !filled(x, y + 1); // torn bottoms glow the most
		rgb = low ? [128, 18, 30] : [84, 12, 22];
		glow[y][x] = low ? [104, 12, 24] : [52, 6, 14];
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

png.write(path.join(TEX, 'asta_union_wing.png'), TW, THt, atlas);
png.write(path.join(TEX, 'asta_union_wing_glow.png'), TW, THt, glowAtlas);

// the smoke points: the strip tips (wisps falling off) and the tendril ends (smoke rising off the top)
const tips = [];
for (const fx of Object.keys(fingers).map(Number)) {
	let y = AH - 1;
	while (y >= 0 && art[y][fx] === E) y--;
	if (y > 0) tips.push([fx - RX + 0.5, y - RY + 1]);
}
const tops = TENDRILS.map(t => t[t.length - 1]).map(([x, y]) => [x - RX, y - RY]);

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
 * jagged devil wing of ${boxes.length} solid column cubes with flame-like tendrils curling up off its top and dark red torn edges; a thick ram
 * horn of nine tapering segments that curls round; a long thin tail of twelve segments ending in a spade. In the wing's own space x runs
 * out along the wing, y down, the root (0, 0) at the shoulder blade.
 */
public final class AstaUnionModel {
	/** Where smoke falls off the wing: the strip tips, in the wing's own pixels. */
	public static final float[][] TIPS = { ${tips.map(t => '{ ' + f(t[0]) + ', ' + f(t[1]) + ' }').join(', ')} };
	/** Where black smoke rises off the wing: the tendril ends. */
	public static final float[][] TOPS = { ${tops.map(t => '{ ' + f(t[0]) + ', ' + f(t[1]) + ' }').join(', ')} };
	public static final int TAIL_SEGMENTS = ${TAIL.length};
	/** Each horn segment turns this far back from the last (radians, about x) and this far out (about z). */
	private static final float CURL = -0.6f, OUT = 0.2f;
	private static ModelPart wing, horn, tail;
	private static ModelPart[] segments;

	private AstaUnionModel() {
	}

	public static ModelPart wing() {
		bake();
		return wing;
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
${parts}		MeshDefinition hm = new MeshDefinition();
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
