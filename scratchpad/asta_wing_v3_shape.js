// v0.18.10 round 3 (round 4: curved arm, sharper tatters) Asta wing shape (user: "look at how his wings look, make the wings in the mod look like these wings please, please do a
// good job this time", refs: the Devil Union manga page and anime model sheet). A bat/dragon wing as ONE flat silhouette:
//   - a long thin leading-edge arm out of the shoulder blade, rising up and out at about 28 degrees to a sharp hooked tip above the head;
//   - one solid membrane hanging under the arm, a long triangle whose bottom (trailing) edge reaches the waist by the body and rises to
//     the tip in five jagged, scalloped points (sharp tips, notches bowed up towards the arm), mostly negative space round it;
//   - one small thorn on the arm.
// Used by asta_wing_v0189.js (Black Form, s = 0.75) and asta_union_parts_v0189.js (Devil Union, s = 1). Returns pixel art in the wing's
// own space: x out along the wing, y down, the root (RX, RY) at the shoulder blade; E / MEM / SPAR per pixel.
module.exports = function wingShape(s) {
	const E = 0, MEM = 1, SPAR = 2;
	const P = ([x, y]) => [x * s, y * s];
	// the arm (relative to the root), round 4 (user: "these wings are just straight on the top when they should have a bit of a curve to
	// them like in the reference images"): a smooth cubic arc -- up steeply out of the shoulder blade, bowing up and out like an elbow, then
	// sweeping on up and out to the tip -- sampled into 16 short segments so the curve steps smoothly; then the little hook bent down and out
	const bez = (p0, p1, p2, p3, n) => Array.from({ length: n + 1 }, (_, k) => {
		const t = k / n, u = 1 - t;
		return [0, 1].map(i => u * u * u * p0[i] + 3 * u * u * t * p1[i] + 3 * u * t * t * p2[i] + t * t * t * p3[i]);
	});
	const ARM = bez([0, 0], [5.5, -7.5], [19, -13], [31, -17.5], 16).map(P);
	const HOOK = [[31, -17.5], [32.8, -18.1], [33.7, -16.9]].map(P);
	const THORN = [[15, -11.6], [15.8, -13.9]].map(P);
	// the trailing edge, round 4 (user: "Sharper jagged edge"): from the tip back to the body, five long narrow tatters dripping DOWN to
	// sharp points, of varied lengths, deep notches cut up between them, and a small tatter in each notch
	const EDGE = [
		[32.2, -14.4], [32.8, -9.0],                 // 1: a drip off the tip
		[30.4, -13.0], [29.4, -10.4], [28.2, -12.0],  // notch, small tatter, notch
		[26.8, -1.0],                                // 2: long
		[24.6, -7.8], [23.4, -5.0], [22.0, -6.6],    // notch, small tatter, notch
		[20.6, 3.4],                                 // 3: medium
		[18.4, -2.6], [17.2, 0.6], [15.8, -1.6],     // notch, small tatter, notch
		[14.0, 9.6],                                 // 4: the longest
		[11.8, 2.4], [10.6, 5.4], [9.4, 3.6],        // notch, small tatter, notch
		[7.4, 12.0],                                 // 5
		[5.2, 7.4],
	].map(P);
	const SPIKES = [EDGE[1], EDGE[5], EDGE[9], EDGE[13], EDGE[17]];
	const NOTCHES = EDGE;
	const pad = 2;
	const allX = [...ARM, ...HOOK, ...SPIKES, ...NOTCHES].map(p => p[0]), allY = [...ARM, ...HOOK, ...SPIKES, ...NOTCHES].map(p => p[1]);
	const minY = Math.min(...allY), maxY = Math.max(...allY), maxX = Math.max(...allX);
	const RX = 1, RY = Math.ceil(-minY) + pad;
	const AW = Math.ceil(maxX) + RX + pad, AH = Math.ceil(maxY) + RY + pad;
	const art = Array.from({ length: AH }, () => new Array(AW).fill(E));
	const inb = (x, y) => x >= 0 && y >= 0 && x < AW && y < AH;
	const A = ([x, y]) => [x + RX, y + RY]; // to art space
	// membrane polygon: under the arm from the root to the tip, then the ragged trailing edge back to the body, then up the back
	const poly = [];
	ARM.forEach(p => poly.push(A([p[0], p[1] + 0.6 * s])));
	EDGE.forEach(p => poly.push(A(p)));
	poly.push(A([2.4 * s, 10.2 * s]), A([0.4, 6.5 * s]), A([-0.4, 1]));
	const inside = (px, py) => {
		let c = false;
		for (let i = 0, j = poly.length - 1; i < poly.length; j = i++) {
			const [xi, yi] = poly[i], [xj, yj] = poly[j];
			if ((yi > py) !== (yj > py) && px < (xj - xi) * (py - yi) / (yj - yi) + xi) c = !c;
		}
		return c;
	};
	for (let y = 0; y < AH; y++) for (let x = 0; x < AW; x++) if (inside(x + 0.5, y + 0.5)) art[y][x] = MEM;
	// a couple of small tears near the spikes
	for (const [hx, hy] of [[21, -5.5], [10, 0.5]].map(P).map(A)) {
		const x = Math.round(hx), y = Math.round(hy);
		if (inb(x, y) && art[y][x] === MEM) art[y][x] = E;
	}
	const stroke = (pts, t) => {
		for (let i = 0; i < pts.length - 1; i++) {
			const [x0, y0] = A(pts[i]), [x1, y1] = A(pts[i + 1]);
			const n = Math.ceil(Math.hypot(x1 - x0, y1 - y0) * 4);
			for (let k = 0; k <= n; k++) {
				const x = x0 + (x1 - x0) * k / n, y = y0 + (y1 - y0) * k / n, r = t(x - RX, y - RY) / 2;
				for (let yy = Math.floor(y - r - 1); yy <= Math.ceil(y + r); yy++) for (let xx = Math.floor(x - r - 1); xx <= Math.ceil(x + r); xx++) {
					if (inb(xx, yy) && Math.hypot(xx + 0.5 - x, yy + 0.5 - y) <= r + 0.1) art[yy][xx] = SPAR;
				}
			}
		}
	};
	// the arm: thick at the shoulder, thinning to a point
	stroke(ARM, (x, y) => Math.max(1.0, 2.1 - Math.hypot(x, y) / (30 * s) * 1.1));
	stroke(HOOK, () => 1.0);
	stroke(THORN, () => 1.0);
	// smoke points: the spike tips (wisps fall off them) and the hook
	const TIPS = [...SPIKES, HOOK[HOOK.length - 1]].map(([x, y]) => [x + 0.5, y + 0.5]);
	return { AW, AH, RX, RY, art, inb, TIPS, E, MEM, SPAR };
};

// The Devil Union shoulder wisps (anime sheet: two smoky black flame tendrils rising straight up from behind his shoulders, curling like
// smoke over his head): slim curling vertical lines, separate from the wing. Pixel art with the root (WX, WY) at the shoulder blade.
module.exports.wisps = function () {
	const LINES = [
		// the tall one: up past the head, curling over at the top
		[[0, 0], [0.8, -3.5], [-0.6, -7], [0.8, -10.5], [-0.4, -14], [-2.2, -16.2], [-3.4, -15.2], [-2.6, -13.8]],
		// a shorter one beside it, curling the other way
		[[1.2, -1], [2.4, -4.5], [1.6, -8], [2.8, -10.6], [4.2, -11.4], [4.6, -10.2]],
	];
	// curling OUT, away from his head (the anime sheet): mirror the lines so the tall one curls outward over his shoulder
	LINES.forEach(l => l.forEach(p => { p[0] = -p[0]; }));
	const WX = 6, WY = 18, W = 13, H = 20;
	const art = Array.from({ length: H }, () => new Array(W).fill(0));
	const inb = (x, y) => x >= 0 && y >= 0 && x < W && y < H;
	for (const pts of LINES) {
		const len = pts.length - 1;
		for (let i = 0; i < len; i++) {
			const [x0, y0] = pts[i], [x1, y1] = pts[i + 1];
			const n = Math.ceil(Math.hypot(x1 - x0, y1 - y0) * 4);
			for (let k = 0; k <= n; k++) {
				const t = (i + k / n) / len, x = x0 + (x1 - x0) * k / n + WX, y = y0 + (y1 - y0) * k / n + WY;
				const r = (1.5 - t * 0.7) / 2;
				for (let yy = Math.floor(y - r - 1); yy <= Math.ceil(y + r); yy++) for (let xx = Math.floor(x - r - 1); xx <= Math.ceil(x + r); xx++) {
					if (inb(xx, yy) && Math.hypot(xx + 0.5 - x, yy + 0.5 - y) <= r + 0.15) art[yy][xx] = 1;
				}
			}
		}
	}
	const tops = LINES.map(l => l[l.length - 1]).map(([x, y]) => [x + 0.5, y + 0.5]);
	return { W, H, WX, WY, art, tops };
};
