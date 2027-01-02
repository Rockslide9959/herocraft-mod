// v0.17.7 Iron Man battle damage (user: "make the damage states of the armour look better please, the scratches and broken parts
// need to look better, they look low quality right now"). Repeatable:
//
//   node scratchpad/v0177/make_im_battle_damage.js [--old <dir>]
//
// Derives the nine damage tiers (IronManDamageTiers: 45 / 40 / ... / 5 % integrity) of every Iron Man suit FROM ITS CURRENT
// TEXTURE, so re-run it after any re-skin (make_im_suits.js, a repainted mark, ...). Writes, per suit
// (src/main/resources/assets/projecthero/textures/armor/damage/):
//   <set>.png        the suit texture at 2x (128 x 128) for tiers 1..9, stacked top to bottom (128 x 1152)
//   <set>_glow.png   the glowmask for each tier (lights on): cracked / dimmed / dead lenses + reactor, hot torn edges, wiring
//   <set>_hot.png    the same with the lights off (what still glows while the suit's lights flicker out): hot edges + sparks
// IronManBattleDamage slices them into one texture per tier. Offline previews go to docs/screenshots/v0177/ironman_damage/;
// with --old <dir> (the old procedural textures, <set>_t<N>.png, rendered by the old generator) they sit next to the old look.
//
// The look (every tier keeps everything from the tier before and adds to it; deterministic per suit):
//   * the damage is placed on the skin's real box faces (head / body / arms / legs, both layers) and concentrated where hits
//     land -- chest front, arm fronts and outer sides, shoulders, helmet front and sides -- around a fixed list of impact sites
//     per suit; legs, backs and soles get little; lenses / reactor / palms (glowmask texels) are never painted over
//   * colours always come from the texel underneath: bare metal = the paint's own luminance turned to steel with a hint of the
//     paint, shadows = the paint darkened, never flat grey stamps. Light comes from the top left: recesses are dark on their
//     top-left wall and lit on the bottom-right one
//   * tier 1+: paint chips + scuffs at the impact sites, worn bare-metal plate edges (more every tier)
//   * tier 2+: scratch strokes (bright bare-metal core, dark shadow line on the lower-right side), in grazing sets of 2-3
//   * tier 3+: dents (shadowed top-left wall, lit bottom-right wall, lit rim)
//   * tier 4+: cracks with dark interiors that follow the plate seams; lens / reactor cracks; scorch round older impacts
//   * tier 6+: broken-off plates -- the outer layer torn away (cleared) so the base shows, the hole painted as the dark ribbed
//     under-suit with an inner-frame strut, a bright torn plate lip, scorched surround; the hole shape follows the plate it
//     sits on
//   * tier 7+: torn edges and the deepest cracks glow hot orange (emissive); tier 8+: exposed wiring in the holes; tier 9: electric
//     cracks, the reactor's glow leaking through the chest holes, sparking wire ends
// The lifted faceplate (PMC suits: its own corner u 56-63 / 24-31, v 0-7) is re-composited from the DAMAGED face + hat front, so
// the plate and the closed head always show the same damage (Era II faceplates use the face texels directly).
'use strict';
const fs = require('fs');
const path = require('path');
const PNG = require('../pnglib.js');

const ROOT = path.resolve(__dirname, '..', '..');
const ARMOR = path.join(ROOT, 'src/main/resources/assets/projecthero/textures/armor');
const OUT = path.join(ARMOR, 'damage');
const SHOTS = path.join(ROOT, process.argv.includes('--only') ? 'docs/screenshots/v0.18.11/iron_man_sentry_age/round2/damage' : 'docs/screenshots/v0177/ironman_damage');

// hulkbuster_body: since v0.18.12 a 512x512 sheet of its own, see scratchpad/v01812/hb_classic/make_damage.js
const SETS = ['mark_1', 'mark_1_v2', 'mark_iii', 'mark_4', 'mark_v', 'mark_2', 'mark_6', 'mark_vii', 'mark_9', 'mark_8', 'mark_11', 'mark_12', 'mark_14', 'mark_15', 'hulkbuster_2', 'mark_16', 'mark_17', 'mark_18', 'mark_19', 'mark_20']
	.filter(s => !process.argv.includes('--only') || process.argv[process.argv.indexOf('--only') + 1].split(',').includes(s)); // v0.18.11: --only a,b
const NAMES = { mark_1: 'MK I', mark_1_v2: 'MK II', mark_iii: 'MK III', mark_4: 'MK IV HYDRO', mark_v: 'MK V', mark_2: 'MK VI',
	mark_6: 'MK VII CENTURION', mark_vii: 'MK VIII SPACE', mark_9: 'MK IX INFERNO', mark_8: 'HULKBUSTER I', hulkbuster_body: 'HULKBUSTER',
	mark_11: 'MK XI SENTINEL', mark_12: 'MK XII WRAITH', mark_14: 'MK XIII STARBOUND', mark_15: 'MK XIV LEGION', hulkbuster_2: 'MK XV HULKBUSTER V2', mark_16: 'MK XVI EXTREMIS', mark_17: 'MK XVII BLEEDING EDGE', mark_18: 'MK XVIII ENDO-SYM', mark_19: 'MK XIX MODEL PRIME', mark_20: 'MK XX GODKILLER' };
/** Suits whose lifted faceplate has its own texture corner (make_im_suits.js paintPlate). */
const PLATE_SETS = new Set(['mark_1', 'mark_1_v2', 'mark_iii', 'mark_4', 'mark_v', 'mark_2', 'mark_6', 'mark_vii', 'mark_9', 'mark_11', 'mark_12', 'mark_14', 'mark_15', 'hulkbuster_2', 'mark_16', 'mark_17', 'mark_18', 'mark_19', 'mark_20'].filter(s => SETS.includes(s)));
const TIERS = 9, LIGHTS_TIER = 4, PLATE_TIER = 6;
const THRESHOLDS = [0.45, 0.40, 0.35, 0.30, 0.25, 0.20, 0.15, 0.10, 0.05];
const tierOf = f => THRESHOLDS.filter(t => f <= t + 1e-4).length;
const K = 2;            // output scale: 2 px per skin texel
const N = 64 * K;       // 128

// ---------------------------------------------------------------- small helpers
const clamp = (v, a, b) => v < a ? a : v > b ? b : v;
const mix = (c, d, t) => [c[0] + (d[0] - c[0]) * t, c[1] + (d[1] - c[1]) * t, c[2] + (d[2] - c[2]) * t];
const mul = (c, k) => [c[0] * k, c[1] * k, c[2] * k];
const lum = c => 0.3 * c[0] + 0.59 * c[1] + 0.11 * c[2];
const lift = (c, t) => [c[0] + (255 - c[0]) * t, c[1] + (255 - c[1]) * t, c[2] + (255 - c[2]) * t];
/** The paint scraped off: the texel's own brightness as steel, with a fifth of the paint's hue left in it. */
const bare = c => { const m = Math.min(246, 0.5 * lum(c) + 118); return mix([m - 3, m - 1, m + 5], c, 0.2); };
/** Soot over a texel (keeps a trace of its colour). */
const soot = c => [24 + c[0] * 0.12, 20 + c[1] * 0.1, 17 + c[2] * 0.1];
function fnv(s) { let h = 0x811c9dc5; for (const ch of s) { h ^= ch.charCodeAt(0); h = Math.imul(h, 0x01000193); } return h >>> 0; }
function rngOf(seed) { let a = seed >>> 0; return () => { a = (a + 0x6D2B79F5) >>> 0; let t = a; t = Math.imul(t ^ (t >>> 15), t | 1); t ^= t + Math.imul(t ^ (t >>> 7), t | 61); return ((t ^ (t >>> 14)) >>> 0) / 4294967296; }; }
function hash(x, y, s) { let h = (s ^ Math.imul(x, 0x1B873593) ^ Math.imul(y, 0x5BD1E995)) >>> 0; h ^= h >>> 15; h = Math.imul(h, 0x2C1B3C6D); h ^= h >>> 12; h = Math.imul(h, 0x297A2D39); h ^= h >>> 15; return (h >>> 8) / 16777216; }

// ---------------------------------------------------------------- skin layout: boxes and faces (texel space)
const PARTS = {
	head: { b: [0, 0], o: [32, 0], w: 8, h: 8, d: 8 },
	body: { b: [16, 16], o: [16, 32], w: 8, h: 12, d: 4 },
	rarm: { b: [40, 16], o: [40, 32], w: 4, h: 12, d: 4 },
	larm: { b: [32, 48], o: [48, 48], w: 4, h: 12, d: 4 },
	rleg: { b: [0, 16], o: [0, 32], w: 4, h: 12, d: 4 },
	lleg: { b: [16, 48], o: [0, 48], w: 4, h: 12, d: 4 },
};
const faceRect = (u, v, w, h, d, f) => ({ right: [u, v + d, d, h], front: [u + d, v + d, w, h], left: [u + d + w, v + d, d, h],
	back: [u + 2 * d + w, v + d, w, h], top: [u + d, v, w, d], bottom: [u + d + w, v, w, d] })[f];
// how likely a hit lands on each face (x its area): chest front, arm fronts + outer sides, shoulders, helmet front + sides
const WEIGHT = {
	head: { front: 1.0, right: 0.75, left: 0.75, top: 0.5, back: 0.3, bottom: 0 },
	body: { front: 1.6, back: 0.55, right: 0.3, left: 0.3, top: 0.35, bottom: 0 },
	rarm: { front: 0.9, right: 1.05, left: 0.2, back: 0.45, top: 0.9, bottom: 0 },
	larm: { front: 0.9, left: 1.05, right: 0.2, back: 0.45, top: 0.9, bottom: 0 },
	rleg: { front: 0.45, right: 0.3, left: 0.1, back: 0.2, top: 0, bottom: 0 },
	lleg: { front: 0.45, left: 0.3, right: 0.1, back: 0.2, top: 0, bottom: 0 },
};
const FACES = [];
for (const [part, p] of Object.entries(PARTS)) for (const f of ['front', 'right', 'left', 'back', 'top', 'bottom']) {
	const b = faceRect(p.b[0], p.b[1], p.w, p.h, p.d, f), o = faceRect(p.o[0], p.o[1], p.w, p.h, p.d, f);
	FACES.push({ part, name: f, b, o, tw: b[2], th: b[3], W: b[2] * K, H: b[3] * K, weight: WEIGHT[part][f] });
}

// ---------------------------------------------------------------- one suit
class Suit {
	constructor(set) {
		this.set = set;
		const s = PNG.read(path.join(ARMOR, set + '.png'));
		if (s.W !== 64 || s.H !== 64) throw new Error(set + ': expected a 64x64 suit texture');
		this.src = s.px;
		const g = path.join(ARMOR, set + '_glowmask.png');
		this.glowSrc = fs.existsSync(g) ? PNG.read(g) : null;
		this.seed = fnv('ironman_battle_damage:' + set);
		// texel-level lit map (glowmask), both layers protected (a lens may sit on either)
		this.litT = new Uint8Array(64 * 64);
		if (this.glowSrc) {
			const G = this.glowSrc;
			for (let y = 0; y < 64; y++) for (let x = 0; x < 64; x++) {
				const gx = Math.floor(x * G.W / 64), gy = Math.floor(y * G.H / 64), i = (gy * G.W + gx) * 4;
				if (G.px[i + 3] > 16 && G.px[i] + G.px[i + 1] + G.px[i + 2] > 48) this.litT[y * 64 + x] = 1;
			}
		}
		this.features = this.plan();
	}

	srcT(x, y) { const i = (y * 64 + x) * 4; return [this.src[i], this.src[i + 1], this.src[i + 2], this.src[i + 3]]; }

	/** Texel coords of face-local px (x, y) on the base / outer layer. */
	tex(face, layer, x, y) { const r = layer ? face.o : face.b; return [r[0] + (x >> 1), r[1] + (y >> 1)]; }
	/** The visible layer at a face px in the ORIGINAL texture: 1 = outer (opaque there), 0 = base, -1 = nothing. */
	origLayer(face, x, y) {
		const [ox, oy] = this.tex(face, 1, x, y);
		if (this.srcT(ox, oy)[3] >= 128) return 1;
		const [bx, by] = this.tex(face, 0, x, y);
		return this.srcT(bx, by)[3] ? 0 : -1;
	}
	origColour(face, x, y) { const l = this.origLayer(face, x, y); if (l < 0) return null; const [tx, ty] = this.tex(face, l, x, y); return this.srcT(tx, ty); }
	lit(face, x, y) {
		const [bx, by] = this.tex(face, 0, x, y), [ox, oy] = this.tex(face, 1, x, y);
		return this.litT[by * 64 + bx] || this.litT[oy * 64 + ox];
	}
	/** How strongly a plate seam / colour edge runs along this px (0..1), from the original texels. */
	seam(face, x, y) {
		const tx = x >> 1, ty = y >> 1, c = this.origColour(face, x, y);
		if (!c) return 0;
		const nx = (x & 1) ? tx + 1 : tx - 1, ny = (y & 1) ? ty + 1 : ty - 1;
		let best = 0;
		const cmp = (ax, ay) => {
			if (ax < 0 || ay < 0 || ax >= face.tw || ay >= face.th) return;
			const d = this.origColour(face, ax * 2, ay * 2);
			const diff = d ? Math.abs(d[0] - c[0]) + Math.abs(d[1] - c[1]) + Math.abs(d[2] - c[2]) : 300;
			best = Math.max(best, diff);
		};
		cmp(nx, ty); cmp(tx, ny);
		return clamp(best / 160, 0, 1);
	}

	// ------------------------------------------------ the plan: every mark this suit will ever get, each with its tier
	plan() {
		const rnd = rngOf(this.seed);
		const R = (a, b) => a + rnd() * (b - a);
		const feats = [];
		const pickFace = () => {
			let tot = 0;
			for (const f of FACES) tot += f.weight * f.tw * f.th;
			let r = rnd() * tot;
			for (const f of FACES) { r -= f.weight * f.tw * f.th; if (r <= 0) return f; }
			return FACES[0];
		};
		const spot = (face, margin) => {
			for (let k = 0; k < 40; k++) {
				const x = Math.floor(R(margin, face.W - margin)), y = Math.floor(R(margin, face.H - margin));
				if (this.origColour(face, x, y) && !this.lit(face, x, y)) return [x, y];
			}
			return null;
		};
		// impact sites: where the hits land, the first ones from 45%, more every tier
		const SITE_TIERS = [1, 1, 1, 2, 2, 3, 3, 4, 4, 5, 5, 6, 6, 7, 7, 8, 9];
		const sites = [];
		for (const t of SITE_TIERS) {
			// spread out: a new site keeps 6 px clear of the earlier ones on the same face
			const clear = (face, at) => at && sites.every(o => o.face !== face || Math.hypot(o.x - at[0], o.y - at[1]) >= 6);
			let face = pickFace();
			let at = spot(face, 3);
			for (let k = 0; !clear(face, at) && k < 24; k++) { face = pickFace(); at = spot(face, 3); }
			if (!at) continue;
			sites.push({ t, face, x: at[0], y: at[1], s: R(0.6, 1) });
		}
		this.sites = sites;
		for (const st of sites) {
			const { face, x, y, s, t } = st;
			// chips + a scuff where it hit
			const chips = 3 + Math.floor(rnd() * 3);
			for (let k = 0; k < chips; k++) feats.push({ t, kind: 'chip', face, x: x + R(-4, 4), y: y + R(-4, 4), r: R(1.1, 2.2) });
			feats.push({ t, kind: 'scuff', face, x: x + R(-2, 2), y: y + R(-2, 2), a: R(0, Math.PI), len: R(4, 8) });
			// a grazing set of scratches through it
			const sa = rnd() < 0.7 ? R(0.35, 1.2) * (rnd() < 0.5 ? 1 : -1) + (rnd() < 0.5 ? 0 : Math.PI) : R(-0.25, 0.25);
			const n = 2 + (rnd() < 0.5 ? 1 : 0);
			const len0 = R(5, 11) * (0.7 + 0.5 * s);
			for (let k = 0; k < n; k++) {
				const off = (k - (n - 1) / 2) * R(1.8, 2.6);
				const along = R(-2, 2);
				feats.push({ t: k === 0 ? t : t + 1, kind: 'scratch', face, x: x - Math.sin(sa) * off + Math.cos(sa) * (along - len0 / 2),
					y: y + Math.cos(sa) * off + Math.sin(sa) * (along - len0 / 2), a: sa, len: len0 * R(0.6, 1.05), bend: R(-0.05, 0.05) });
			}
			// the dent the hit left
			const dr = R(2, 3.6) * (0.75 + 0.35 * s);
			feats.push({ t: t + 2, kind: 'dent', face, x, y, rx: dr * R(0.85, 1.25), ry: dr * R(0.85, 1.15) });
			// cracks running out of the dent, then scorch round it
			const cracks = 2 + (rnd() < 0.5 ? 1 : 0);
			const a0 = R(0, Math.PI * 2);
			for (let k = 0; k < cracks; k++) {
				const a = a0 + k * (Math.PI * 2 / cracks) + R(-0.5, 0.5);
				feats.push({ t: Math.max(LIGHTS_TIER, t + 3), kind: 'crack', face, x: x + Math.cos(a) * dr * 0.7, y: y + Math.sin(a) * dr * 0.7,
					a, len: R(5, 12) * (0.7 + 0.5 * s), seed: Math.floor(rnd() * 1e9), hot: rnd() < 0.55, electric: rnd() < 0.3 });
			}
			feats.push({ t: Math.max(LIGHTS_TIER, t + 2), kind: 'scorch', face, x, y, r: R(4, 7) * (0.8 + 0.4 * s) });
			// the plate gives way
			if (face.weight >= 0.5) {
				feats.push({ t: Math.max(PLATE_TIER, t + 3), kind: 'hole', face, x, y, r: R(2.2, 3.8) * (0.8 + 0.4 * s), seed: Math.floor(rnd() * 1e9) });
			}
		}
		// loose wear away from the sites: single scratches + small dents, spread over the tiers
		for (let k = 0; k < 16; k++) {
			const face = pickFace(), at = spot(face, 2);
			if (!at) continue;
			feats.push({ t: 3 + Math.floor(k * 7 / 16), kind: 'scratch', face, x: at[0], y: at[1], a: R(0, Math.PI * 2), len: R(3, 7), bend: R(-0.06, 0.06) });
		}
		for (let k = 0; k < 10; k++) {
			const face = pickFace(), at = spot(face, 3);
			if (!at) continue;
			feats.push({ t: 3 + Math.floor(k * 7 / 10), kind: 'dent', face, x: at[0], y: at[1], rx: R(1.6, 2.6), ry: R(1.6, 2.4) });
		}
		// a few long seam cracks of their own from 25%
		for (let k = 0; k < 6; k++) {
			const face = pickFace(), at = spot(face, 2);
			if (!at) continue;
			feats.push({ t: 5 + Math.floor(k * 5 / 6), kind: 'crack', face, x: at[0], y: at[1], a: R(0, Math.PI * 2), len: R(7, 14),
				seed: Math.floor(rnd() * 1e9), hot: rnd() < 0.4, electric: rnd() < 0.3 });
		}
		return feats;
	}

	// ------------------------------------------------ painting one tier
	render(tier) {
		const px = new Float32Array(N * N * 4);
		for (let y = 0; y < N; y++) for (let x = 0; x < N; x++) {
			const c = this.srcT(x >> 1, y >> 1), i = (y * N + x) * 4;
			px[i] = c[0]; px[i + 1] = c[1]; px[i + 2] = c[2]; px[i + 3] = c[3];
		}
		const glow = new Float32Array(N * N * 3), hot = new Float32Array(N * N * 3);
		if (this.glowSrc) {
			const G = this.glowSrc;
			for (let y = 0; y < N; y++) for (let x = 0; x < N; x++) {
				const gx = Math.floor((x >> 1) * G.W / 64), gy = Math.floor((y >> 1) * G.H / 64), j = (gy * G.W + gx) * 4, a = G.px[j + 3] / 255, i = (y * N + x) * 3;
				glow[i] = G.px[j] * a; glow[i + 1] = G.px[j + 1] * a; glow[i + 2] = G.px[j + 2] * a;
			}
		}
		const ctx = { tier, px, glow, hot, holes: new Map() };
		if (tier > 0) {
			this.grime(ctx);
			const live = this.features.filter(f => f.t <= tier);
			const order = ['scorch', 'edges', 'chip', 'scuff', 'dent', 'scratch', 'crack', 'hole'];
			for (const kind of order) {
				if (kind === 'edges') { this.edgeWear(ctx); continue; }
				for (const f of live) if (f.kind === kind) this[kind](ctx, f);
			}
			this.paintHoles(ctx);
			if (tier >= LIGHTS_TIER) this.lights(ctx);
		}
		if (PLATE_SETS.has(this.set)) this.plate(ctx);
		return ctx;
	}

	// px access on the VISIBLE layer of a face (outer where the outer layer is opaque, else base); null = nothing / protected
	idx(ctx, face, x, y, layer) {
		x = Math.round(x); y = Math.round(y);
		if (x < 0 || y < 0 || x >= face.W || y >= face.H) return -1;
		const r = layer ? face.o : face.b;
		return ((r[1] * K + y) * N + r[0] * K + x) * 4;
	}
	vis(ctx, face, x, y) {
		x = Math.round(x); y = Math.round(y);
		if (x < 0 || y < 0 || x >= face.W || y >= face.H || this.lit(face, x, y)) return -1;
		const hk = face.part + face.name;
		if (ctx.holes.get(hk) && ctx.holes.get(hk)[y * face.W + x]) return -1;
		const io = this.idx(ctx, face, x, y, 1);
		if (ctx.px[io + 3] >= 128) return io;
		const ib = this.idx(ctx, face, x, y, 0);
		return ctx.px[ib + 3] ? ib : -1;
	}
	get(ctx, i) { return [ctx.px[i], ctx.px[i + 1], ctx.px[i + 2]]; }
	put(ctx, i, c) { if (c.some(Number.isNaN)) throw new Error('NaN colour'); ctx.px[i] = clamp(c[0], 0, 255); ctx.px[i + 1] = clamp(c[1], 0, 255); ctx.px[i + 2] = clamp(c[2], 0, 255); }
	op(ctx, face, x, y, fn) { const i = this.vis(ctx, face, x, y); if (i >= 0) this.put(ctx, i, fn(this.get(ctx, i))); }

	/** A whisper of wear over the whole suit: a little duller and darker every tier. */
	grime(ctx) {
		const desat = 0.03 * ctx.tier, dark = 1 - 0.018 * ctx.tier;
		for (const face of FACES) for (let y = 0; y < face.H; y++) for (let x = 0; x < face.W; x++) {
			for (const layer of [0, 1]) {
				const i = this.idx(ctx, face, x, y, layer);
				if (!ctx.px[i + 3] || this.lit(face, x, y)) continue;
				const c = this.get(ctx, i), L = lum(c);
				this.put(ctx, i, mul(mix(c, [L, L, L], desat), dark));
			}
		}
	}

	/** Bare metal showing on the worn plate edges (outer-layer outlines and colour seams), a few more texels every tier. */
	edgeWear(ctx) {
		const dens = 0.01 + 0.014 * ctx.tier;
		for (const face of FACES) {
			if (face.weight < 0.5) continue;
			for (let ty = 0; ty < face.th; ty++) for (let tx = 0; tx < face.tw; tx++) {
				const h = hash(face.b[0] + tx, face.b[1] + ty, this.seed ^ 0x5EA1);
				if (h >= dens * Math.min(1.3, face.weight + 0.3)) continue;
				// which side of the texel is an edge? (another colour or the outline of the outer layer)
				const x = tx * 2, y = ty * 2;
				const sides = [];
				const diff = (ax, ay) => {
					const a = this.origColour(face, x, y), b = this.origColour(face, ax, ay);
					if (!a) return 0;
					if (!b) return 300;
					return Math.abs(a[0] - b[0]) + Math.abs(a[1] - b[1]) + Math.abs(a[2] - b[2]) + (this.origLayer(face, x, y) !== this.origLayer(face, ax, ay) ? 200 : 0);
				};
				if (ty > 0 && diff(x, y - 2) > 90) sides.push('t');
				if (tx > 0 && diff(x - 2, y) > 90) sides.push('l');
				if (ty < face.th - 1 && diff(x, y + 2) > 90) sides.push('b');
				if (tx < face.tw - 1 && diff(x + 2, y) > 90) sides.push('r');
				if (!sides.length) continue;
				const sd = sides[Math.floor(hash(tx, ty, this.seed ^ 0x77) * sides.length)];
				const pts = sd === 't' ? [[x, y], [x + 1, y]] : sd === 'b' ? [[x, y + 1], [x + 1, y + 1]] : sd === 'l' ? [[x, y], [x, y + 1]] : [[x + 1, y], [x + 1, y + 1]];
				// edges facing the light (top / left) wear bright, the others a duller steel
				const lit = sd === 't' || sd === 'l';
				const p = pts[hash(tx, ty, this.seed ^ 0x99) < 0.5 ? 0 : 1];
				this.op(ctx, face, p[0], p[1], c => lit ? mix(c, lift(bare(c), 0.1), 0.7) : mix(c, mul(bare(c), 0.8), 0.55));
			}
		}
	}

	chip(ctx, f) {
		const pts = [];
		const r = f.r, ri = Math.ceil(r);
		for (let dy = -ri; dy <= ri; dy++) for (let dx = -ri; dx <= ri; dx++) {
			const wob = 0.75 + 0.5 * hash(Math.round(f.x) + dx, Math.round(f.y) + dy, this.seed ^ 0xC41);
			if (dx * dx + dy * dy <= r * r * wob) pts.push([Math.round(f.x) + dx, Math.round(f.y) + dy]);
		}
		const set = new Set(pts.map(p => p[0] + ',' + p[1]));
		for (const [x, y] of pts) {
			const top = !set.has(x + ',' + (y - 1)) || !set.has((x - 1) + ',' + y);
			const bot = !set.has(x + ',' + (y + 1)) || !set.has((x + 1) + ',' + y);
			this.op(ctx, f.face, x, y, c => top ? mul(bare(c), 0.5) : bot ? mul(bare(c), 1.02) : mul(bare(c), 0.74));
		}
	}

	scuff(ctx, f) {
		const dx = Math.cos(f.a), dy = Math.sin(f.a);
		const seen = new Set();
		for (let k = 0; k < f.len; k++) for (const w of [0, 1]) {
			const x = Math.round(f.x + dx * k - dy * w), y = Math.round(f.y + dy * k + dx * w), key = x + ',' + y;
			if (seen.has(key)) continue;
			seen.add(key);
			const t = Math.max(0, Math.sin(Math.PI * Math.min(1, (k + 0.5) / f.len))) * 0.45;
			this.op(ctx, f.face, x, y, c => { const L = lum(c); return mix(c, lift(mix(c, [L, L, L], 0.6), 0.18), t); });
		}
	}

	dent(ctx, f) {
		const rx = f.rx, ry = f.ry, ri = Math.ceil(Math.max(rx, ry) * 1.35);
		for (let dy = -ri; dy <= ri; dy++) for (let dx = -ri; dx <= ri; dx++) {
			const x = Math.round(f.x) + dx, y = Math.round(f.y) + dy;
			const nx = dx / rx, ny = dy / ry, d = Math.sqrt(nx * nx + ny * ny);
			const slope = (nx + ny) / 1.414;
			if (d < 1) {
				const k = slope * Math.min(1, d * 1.25);
				this.op(ctx, f.face, x, y, c => {
					c = mul(c, 0.9);
					return k < 0 ? mul(c, 1 + 0.55 * k) : lift(c, 0.38 * k);
				});
			} else if (d < 1.35) {
				// the rim: lit on the top-left lip, a soft crease on the bottom-right
				if (slope < -0.25) this.op(ctx, f.face, x, y, c => lift(c, 0.2));
				else if (slope > 0.35) this.op(ctx, f.face, x, y, c => mul(c, 0.84));
			}
		}
	}

	scratch(ctx, f) {
		let a = f.a, x = f.x, y = f.y;
		const seen = new Set();
		for (let k = 0; k < f.len; k++) {
			const t = Math.pow(Math.max(0, Math.sin(Math.PI * Math.min(1, (k + 0.5) / f.len))), 0.6);
			const dx = Math.cos(a), dy = Math.sin(a);
			// the side of the stroke facing away from the light gets the shadow line
			let sx = -dy, sy = dx;
			if (sx + sy < 0) { sx = -sx; sy = -sy; }
			const cx = Math.round(x), cy = Math.round(y), key = cx + ',' + cy;
			if (!seen.has(key)) {
				seen.add(key);
				this.op(ctx, f.face, cx, cy, c => mix(c, lift(bare(c), 0.12), 0.88 * t));
				const shx = Math.round(x + sx), shy = Math.round(y + sy);
				if (!seen.has(shx + ',' + shy)) this.op(ctx, f.face, shx, shy, c => mul(c, 1 - 0.42 * t));
			}
			x += dx; y += dy; a += f.bend;
		}
	}

	crack(ctx, f) {
		const rnd = rngOf(f.seed);
		const face = f.face;
		const walk = (x, y, a, len, depth, w0) => {
			let ix = Math.round(x), iy = Math.round(y);
			for (let k = 0; k < len; k++) {
				const prog = k / len;
				const wide = w0 && prog < 0.45;
				this.crackPx(ctx, face, ix, iy, wide, f, prog);
				// next px: one of the three ahead, preferring the seam
				let best = null, bs = -1e9;
				for (const da of [-Math.PI / 4, 0, Math.PI / 4]) {
					const na = a + da, nx = ix + Math.round(Math.cos(na)), ny = iy + Math.round(Math.sin(na));
					if (nx === ix && ny === iy) continue;
					const sc = Math.cos(da) * 1.0 + this.seam(face, nx, ny) * 1.3 + rnd() * 0.7;
					if (sc > bs) { bs = sc; best = [nx, ny, na]; }
				}
				if (!best || best[0] < 0 || best[1] < 0 || best[0] >= face.W || best[1] >= face.H) return;
				a = a * 0.6 + best[2] * 0.4 + (rnd() - 0.5) * 0.25;
				ix = best[0]; iy = best[1];
				if (depth > 0 && rnd() < 0.13) walk(ix, iy, a + (rnd() < 0.5 ? 0.8 : -0.8), Math.ceil((len - k) * 0.5), depth - 1, false);
			}
		};
		walk(f.x, f.y, f.a, Math.round(f.len), 1, true);
	}

	crackPx(ctx, face, x, y, wide, f, prog) {
		const i = this.vis(ctx, face, x, y);
		if (i < 0) return;
		const c = this.get(ctx, i);
		this.put(ctx, i, [c[0] * 0.13 + 6, c[1] * 0.12 + 5, c[2] * 0.12 + 5]);
		// lit far wall below-right, a soft shadow above-left
		this.op(ctx, face, x + 1, y + 1, d => lift(d, 0.26));
		this.op(ctx, face, x - 1, y - 1, d => mul(d, 0.82));
		if (wide) this.op(ctx, face, x - 1, y, d => [d[0] * 0.3, d[1] * 0.28, d[2] * 0.28]);
		const t = ctx.tier;
		if (t >= 7 && f.hot && prog < 0.6) {
			const k = (1 - prog / 0.6) * (t >= 8 ? 1 : 0.7);
			this.put(ctx, i, mix(this.get(ctx, i), [255, 128, 40], 0.75 * k));
			this.glowAt(ctx.hot, face, x, y, [235 * k, 92 * k, 14 * k]);
		} else if (t >= 9 && f.electric && prog < 0.7) {
			const k = 1 - prog / 0.7;
			this.put(ctx, i, mix(this.get(ctx, i), [170, 230, 255], 0.7 * k));
			this.glowAt(ctx.hot, face, x, y, [110 * k, 200 * k, 255 * k]);
		}
	}

	/** Write an emissive px on the face (base-layer UV and, where the outer layer covers it, the outer one too). */
	glowAt(buf, face, x, y, col) {
		x = Math.round(x); y = Math.round(y);
		if (x < 0 || y < 0 || x >= face.W || y >= face.H) return;
		for (const layer of [0, 1]) {
			const r = layer ? face.o : face.b, j = ((r[1] * K + y) * N + r[0] * K + x) * 3;
			buf[j] = Math.max(buf[j], col[0]); buf[j + 1] = Math.max(buf[j + 1], col[1]); buf[j + 2] = Math.max(buf[j + 2], col[2]);
		}
	}

	scorch(ctx, f) {
		const strength = Math.min(0.7, 0.34 + 0.06 * (ctx.tier - f.t));
		const r = f.r * (1 + 0.1 * (ctx.tier - f.t)); // the scorch spreads as the suit keeps taking hits
		const ri = Math.ceil(r * 1.2);
		for (let dy = -ri; dy <= ri; dy++) for (let dx = -ri; dx <= ri; dx++) {
			const x = Math.round(f.x) + dx, y = Math.round(f.y) + dy;
			// lumpy, not round: a soft low-frequency wobble on the radius
			const wob = 0.8 + 0.4 * hash(Math.floor(x / 3), Math.floor(y / 3), this.seed ^ 0x5C0);
			const d = Math.sqrt(dx * dx + dy * dy) / (r * wob);
			if (d >= 1) continue;
			const t = strength * (1 - d * d);
			this.op(ctx, f.face, x, y, c => {
				let o = mix(c, soot(c), t);
				// heat tint at the edge of the scorch (straw, then a little blue) on the deeper tiers
				if (ctx.tier >= 5 && d > 0.72) o = mix(o, d > 0.86 ? [80, 86, 150] : [160, 116, 56], 0.14);
				return o;
			});
		}
	}

	/** Mark a hole's px (the shape follows the plate it sits on); painted all together in paintHoles. */
	hole(ctx, f) {
		const face = f.face, rnd = rngOf(f.seed), hk = face.part + face.name;
		if (!ctx.holes.has(hk)) ctx.holes.set(hk, new Uint8Array(face.W * face.H));
		const mask = ctx.holes.get(hk);
		// a torn, jagged outline: uneven radii with one long shard
		const nv = 8, radii = [];
		for (let k = 0; k < nv; k++) radii.push(0.5 + rnd() * 0.6);
		radii[Math.floor(rnd() * nv)] = 1.35 + rnd() * 0.3;
		const rot = rnd() * Math.PI * 2;
		const polyR = ang => { let a = ((ang - rot) / (Math.PI * 2)) % 1; if (a < 0) a += 1; const p = a * nv, i0 = Math.floor(p) % nv, i1 = (i0 + 1) % nv, t = p - Math.floor(p); return radii[i0] * (1 - t) + radii[i1] * t; };
		const cx = Math.round(f.x), cy = Math.round(f.y), centre = this.origColour(face, cx, cy);
		if (!centre) return;
		// the plate under the impact: px of a similar colour connected to the centre
		const same = new Uint8Array(face.W * face.H), stack = [[cx, cy]];
		const fr = f.r * (1 + 0.14 * (ctx.tier - f.t));
		const lim = fr * 1.25;
		while (stack.length) {
			const [x, y] = stack.pop();
			if (x < 0 || y < 0 || x >= face.W || y >= face.H || same[y * face.W + x]) continue;
			if (Math.hypot(x - cx, y - cy) > lim) continue;
			const c = this.origColour(face, x, y);
			if (!c || Math.abs(c[0] - centre[0]) + Math.abs(c[1] - centre[1]) + Math.abs(c[2] - centre[2]) > 70) continue;
			same[y * face.W + x] = 1;
			stack.push([x + 1, y], [x - 1, y], [x, y + 1], [x, y - 1]);
		}
		const ri = Math.ceil(lim) + 1;
		for (let dy = -ri; dy <= ri; dy++) for (let dx = -ri; dx <= ri; dx++) {
			const x = cx + dx, y = cy + dy;
			if (x < 0 || y < 0 || x >= face.W || y >= face.H) continue;
			if (!this.origColour(face, x, y)) continue;
			// keep a px clear of any lens
			let nearLit = false;
			for (const [ax, ay] of [[0, 0], [1, 0], [-1, 0], [0, 1], [0, -1]]) if (this.lit(face, clamp(x + ax, 0, face.W - 1), clamp(y + ay, 0, face.H - 1))) nearLit = true;
			if (nearLit) continue;
			const d = Math.hypot(dx, dy) / (fr * polyR(Math.atan2(dy, dx)));
			if (d < 0.8 || (d < 1.15 && same[y * face.W + x])) mask[y * face.W + x] = 1;
		}
	}

	paintHoles(ctx) {
		for (const face of FACES) {
			const hk = face.part + face.name, mask = ctx.holes.get(hk);
			if (!mask) continue;
			const W = face.W, H = face.H, t = ctx.tier;
			const at = (x, y) => x >= 0 && y >= 0 && x < W && y < H && mask[y * W + x];
			// the hole's own extent (for the frame strut) per connected blob
			const blob = new Int32Array(W * H).fill(-1), boxes = [];
			for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
				if (!mask[y * W + x] || blob[y * W + x] >= 0) continue;
				const id = boxes.length, st = [[x, y]], bx = [x, y, x, y];
				while (st.length) {
					const [a, b] = st.pop();
					if (!at(a, b) || blob[b * W + a] >= 0) continue;
					blob[b * W + a] = id;
					bx[0] = Math.min(bx[0], a); bx[1] = Math.min(bx[1], b); bx[2] = Math.max(bx[2], a); bx[3] = Math.max(bx[3], b);
					st.push([a + 1, b], [a - 1, b], [a, b + 1], [a, b - 1]);
				}
				boxes.push(bx);
			}
			for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
				if (!mask[y * W + x]) continue;
				const ib = this.idx(ctx, face, x, y, 0), io = this.idx(ctx, face, x, y, 1);
				const plateCol = this.get(ctx, ctx.px[io + 3] >= 128 ? io : ib);
				// the outer plate is gone
				if (ctx.px[io + 3]) ctx.px[io + 3] = 0;
				// the dark ribbed under-suit
				const rib = ((y >> 1) & 1) ? 27 : 20;
				let c = [rib, rib + 1, rib + 5];
				const bx = boxes[blob[y * W + x]], bw = bx[2] - bx[0] + 1, bh = bx[3] - bx[1] + 1;
				const midX = Math.floor((bx[0] + bx[2]) / 2) & ~1;
				if (bw >= 8 && bh >= 5 && (x === midX || x === midX + 1)) c = x === midX ? [74, 76, 82] : [48, 50, 56]; // inner-frame strut
				// recess shading: the plate rim shades the top-left of the hole; the bottom-right wall is the torn plate's cut edge
				const up = !at(x, y - 1), left = !at(x - 1, y), down = !at(x, y + 1), right = !at(x + 1, y);
				if (up || left) c = mul(c, 0.45);
				else if (down || right) c = mul(bare(plateCol), 0.78);
				this.put(ctx, ib, c);
				// wires (tier 8+): sagging strands across the bigger holes
				// hot torn edges (tier 7+)
				const edge = up || left || down || right;
				if (t >= 7 && edge) {
					// glowing in runs round part of the rim (by angle round the hole), more of it on the last tiers
					const bxh = boxes[blob[y * W + x]], ang = Math.atan2(y - (bxh[1] + bxh[3]) / 2, x - (bxh[0] + bxh[2]) / 2);
					const run = hash(Math.floor((ang + Math.PI) / (Math.PI / 4)), blob[y * W + x], this.seed ^ 0x407 ^ face.b[0] * 97) < (t >= 9 ? 0.6 : t >= 8 ? 0.45 : 0.3);
					if (run) {
						const k = t >= 8 ? 1 : 0.75;
						this.put(ctx, ib, mix(this.get(ctx, ib), [255, 150, 60], 0.8));
						this.glowAt(ctx.hot, face, x, y, [235 * k, 100 * k, 20 * k]);
					}
				}
			}
			// wiring + reactor leak
			boxes.forEach((bx, id) => {
				const bw = bx[2] - bx[0] + 1, bh = bx[3] - bx[1] + 1;
				if (t >= 8 && bw >= 6 && bh >= 4) {
					const wr = rngOf(this.seed ^ (id * 7919 + face.b[0] * 131 + face.b[1]));
					const cols = [[132, 36, 28], [176, 112, 52], [44, 74, 128]];
					const wires = 1;
					for (let k = 0; k < wires; k++) {
						const col = cols[Math.floor(wr() * cols.length)];
						const y0 = bx[1] + 1 + Math.floor(wr() * Math.max(1, bh - 3)), sag = 0.6 + wr() * 1.0, ph = wr() * 3;
						let last = null;
						for (let x = bx[0]; x <= bx[2]; x++) {
							const u = (x - bx[0]) / Math.max(1, bw - 1);
							const y = Math.round(y0 + Math.sin(u * Math.PI) * sag + Math.sin(u * 5 + ph) * 0.4);
							if (!at(x, y)) continue;
							this.put(ctx, this.idx(ctx, face, x, y, 0), col);
							last = [x, y];
						}
						if (t >= 9 && last) {
							this.put(ctx, this.idx(ctx, face, last[0], last[1], 0), [200, 240, 255]);
							this.glowAt(ctx.hot, face, last[0], last[1], [150, 225, 255]);
						}
					}
				}
				if (t >= 9 && face.part === 'body' && face.name === 'front') {
					// the reactor's light leaking through the chest holes
					for (let y = bx[1]; y <= bx[3]; y++) for (let x = bx[0]; x <= bx[2]; x++) {
						if (!at(x, y) || !at(x, y - 1) || !at(x - 1, y)) continue;
						this.glowAt(ctx.glow, face, x, y, [24, 70, 92]);
					}
				}
			});
			// the surviving plate round the hole: a bright torn lip, then scorch
			for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
				if (mask[y * W + x]) continue;
				let d1 = false, d2 = false, lightSide = false;
				for (let dy = -2; dy <= 2; dy++) for (let dx = -2; dx <= 2; dx++) {
					if (!at(x + dx, y + dy)) continue;
					if (Math.abs(dx) + Math.abs(dy) === 1) { d1 = true; if (dx > 0 || dy > 0) lightSide = true; }
					else d2 = true;
				}
				// the lip facing the light (top-left of the hole) is bright torn metal; the far lip just a dark broken paint edge
				if (d1) this.op(ctx, face, x, y, c => lightSide ? mul(bare(c), 1.04) : mul(c, 0.55));
				else if (d2 && hash(x >> 1, y >> 1, this.seed ^ 0x50C) < 0.65) this.op(ctx, face, x, y, c => mix(c, soot(c), 0.3));
			}
		}
	}

	/** Lenses, reactor and palms (tier 4+): dimmer, cracked across, dead texels; the glass itself darkens where it died. */
	lights(ctx) {
		const t = ctx.tier, dim = 1 - 0.055 * (t - LIGHTS_TIER + 1);
		const dead = [0, 0, 0, 0, 0, 0, 0.07, 0.13, 0.2, 0.3][t];
		const lines = [];
		const head = FACES.find(f => f.part === 'head' && f.name === 'front'), chest = FACES.find(f => f.part === 'body' && f.name === 'front');
		const rnd = rngOf(this.seed ^ 0x1E45);
		const crackLine = (face, k) => {
			// a jagged diagonal through the face's lit texels
			let x0 = 1e9, y0 = 1e9, x1 = -1, y1 = -1;
			for (let y = 0; y < face.H; y++) for (let x = 0; x < face.W; x++) if (this.lit(face, x, y)) { x0 = Math.min(x0, x); y0 = Math.min(y0, y); x1 = Math.max(x1, x); y1 = Math.max(y1, y); }
			if (x1 < 0) return;
			const pts = [];
			const startX = x0 + Math.floor(rnd() * (x1 - x0 + 1)), dir = rnd() < 0.5 ? 1 : -1;
			let x = startX;
			for (let y = y0 - 1; y <= y1 + 1; y++) { pts.push([x, y]); if (rnd() < 0.6) x += dir; }
			lines.push({ face, pts, k });
		};
		crackLine(head, 4);
		if (t >= 6) crackLine(chest, 6);
		if (t >= 8) crackLine(head, 8);
		const onLine = new Set();
		for (const L of lines) if (L.k <= t) for (const [x, y] of L.pts) onLine.add(L.face.part + L.face.name + ':' + x + ',' + y);
		for (const face of FACES) for (let y = 0; y < face.H; y++) for (let x = 0; x < face.W; x++) {
			if (!this.lit(face, x, y)) continue;
			const key = face.part + face.name + ':' + x + ',' + y;
			const isDead = hash(face.b[0] * 2 + (x >> 1), face.b[1] * 2 + (y >> 1), this.seed ^ 0xDEAD) < dead;
			const k = onLine.has(key) ? 0.08 : isDead ? 0 : dim;
			for (const layer of [0, 1]) {
				const r = layer ? face.o : face.b, j = ((r[1] * K + y) * N + r[0] * K + x) * 3;
				ctx.glow[j] *= k; ctx.glow[j + 1] *= k; ctx.glow[j + 2] *= k;
				const i = this.idx(ctx, face, x, y, layer);
				if (ctx.px[i + 3] && (onLine.has(key) || isDead)) {
					const c = this.get(ctx, i);
					this.put(ctx, i, onLine.has(key) ? mul(c, 0.25) : mix(mul(c, 0.38), [40, 46, 52], 0.3));
				}
			}
		}
	}

	/** PMC suits: the lifted plate's corners again, from the damaged face + hat front (make_im_suits.js paintPlate). */
	plate(ctx) {
		for (let y = 0; y < 8 * K; y++) for (let x = 0; x < 8 * K; x++) {
			const io = ((8 * K + y) * N + 40 * K + x) * 4, ib = ((8 * K + y) * N + 8 * K + x) * 4;
			const oa = ctx.px[io + 3] / 255;
			const c = [0, 1, 2].map(k => ctx.px[io + k] * oa + ctx.px[ib + k] * (1 - oa));
			const a = Math.max(ctx.px[ib + 3], ctx.px[io + 3]);
			const f = ((0 * K + y) * N + 56 * K + x) * 4, bk = ((0 * K + y) * N + 24 * K + x) * 4;
			ctx.px.set([c[0], c[1], c[2], a], f);
			ctx.px.set(a ? [c[0] * 0.25, c[1] * 0.25, c[2] * 0.3, 255] : [0, 0, 0, 0], bk);
		}
	}
}

// ---------------------------------------------------------------- output
function toBytes(px) { const o = Buffer.alloc(N * N * 4); for (let i = 0; i < px.length; i++) o[i] = clamp(Math.round(px[i]), 0, 255); return o; }
function glowBytes(buf) {
	const o = Buffer.alloc(N * N * 4);
	for (let p = 0; p < N * N; p++) {
		const r = buf[p * 3], g = buf[p * 3 + 1], b = buf[p * 3 + 2];
		if (r + g + b > 3) o.set([clamp(Math.round(r), 0, 255), clamp(Math.round(g), 0, 255), clamp(Math.round(b), 0, 255), 255], p * 4);
	}
	return o;
}
function maxGlow(a, b) { const o = new Float32Array(a.length); for (let i = 0; i < a.length; i++) o[i] = Math.max(a[i], b[i]); return o; }

// ---------------------------------------------------------------- previews (flat front / back views, any texture scale)
const VIEWPARTS = (view) => {
	const C = {
		head: { b: [0, 0], o: [32, 0], w: 8, h: 8, d: 8, x: 4, y: 0 }, body: { b: [16, 16], o: [16, 32], w: 8, h: 12, d: 4, x: 4, y: 8 },
		rarm: { b: [40, 16], o: [40, 32], w: 4, h: 12, d: 4, x: 0, y: 8 }, larm: { b: [32, 48], o: [48, 48], w: 4, h: 12, d: 4, x: 12, y: 8 },
		rleg: { b: [0, 16], o: [0, 32], w: 4, h: 12, d: 4, x: 4, y: 20 }, lleg: { b: [16, 48], o: [0, 48], w: 4, h: 12, d: 4, x: 8, y: 20 },
	};
	const out = [];
	for (const k of ['rarm', 'larm', 'rleg', 'lleg', 'body', 'head']) {
		const c = C[k], f = view === 'back' ? 'back' : 'front';
		const [bu, bv, w, h] = faceRect(c.b[0], c.b[1], c.w, c.h, c.d, f), [ou, ov] = faceRect(c.o[0], c.o[1], c.w, c.h, c.d, f);
		out.push({ bu, bv, ou, ov, w, h, x: view === 'back' ? 16 - c.x - c.w : c.x, y: c.y });
	}
	return out;
};
class Canvas {
	constructor(w, h, bg = [34, 36, 42]) { this.w = w; this.h = h; this.d = Buffer.alloc(w * h * 4); for (let i = 0; i < w * h; i++) this.d.set([...bg, 255], i * 4); }
	set(x, y, c) { if (x < 0 || y < 0 || x >= this.w || y >= this.h) return; this.d.set([c[0], c[1], c[2], 255], (y * this.w + x) * 4); }
	save(f) { PNG.write(f, this.w, this.h, this.d); console.log('wrote', path.relative(ROOT, f)); }
	/** A suit figure: img = {W, H, px} (64 * s square), drawn at `ppt` screen px per skin texel; glow (same size) = night view. */
	figure(img, view, ox, oy, ppt, glow) {
		const s = img.W / 64;
		const under = [22, 22, 26];
		for (const p of VIEWPARTS(view)) {
			for (let ty = 0; ty < p.h * s; ty++) for (let tx = 0; tx < p.w * s; tx++) {
				const sx = view === 'back' ? p.w * s - 1 - tx : tx;
				const sample = (u, v) => { const i = ((v * s + ty) * img.W + u * s + sx) * 4; return [img.px[i], img.px[i + 1], img.px[i + 2], img.px[i + 3]]; };
				const b = sample(p.bu, p.bv), o = sample(p.ou, p.ov);
				let col = under;
				for (const l of [b, o]) { const a = l[3] / 255; col = [0, 1, 2].map(k => l[k] * a + col[k] * (1 - a)); }
				if (glow) {
					col = col.map(v => v * 0.22);
					for (const [u, v] of [[p.bu, p.bv], [p.ou, p.ov]]) {
						const i = ((v * s + ty) * glow.W + u * s + sx) * 4;
						if (glow.px[i + 3]) col = col.map((c, k) => Math.min(255, c + glow.px[i + k]));
					}
				}
				const q = ppt / s;
				for (let yy = 0; yy < q; yy++) for (let xx = 0; xx < q; xx++) this.set(Math.round(ox + (p.x * s + tx) * q + xx), Math.round(oy + (p.y * s + ty) * q + yy), col.map(Math.round));
			}
		}
	}
	text(str, x, y, sc = 3, col = [230, 232, 236]) {
		for (const ch of str.toUpperCase()) {
			const g = FONT[ch] || FONT[' '];
			for (let r = 0; r < 5; r++) for (let c = 0; c < 3; c++) if (g[r * 3 + c] === '1') for (let a = 0; a < sc; a++) for (let b = 0; b < sc; b++) this.set(x + c * sc + b, y + r * sc + a, col);
			x += 4 * sc;
		}
	}
}
const FONT = {
	' ': '000000000000000', 'A': '010101111101101', 'B': '110101110101110', 'C': '011100100100011', 'D': '110101101101110', 'E': '111100110100111',
	'F': '111100110100100', 'G': '011100101101011', 'H': '101101111101101', 'I': '111010010010111', 'J': '001001001101010', 'K': '101101110101101',
	'L': '100100100100111', 'M': '101111111101101', 'N': '110101101101101', 'O': '010101101101010', 'P': '110101110100100', 'Q': '010101101110011',
	'R': '110101110101101', 'S': '011100010001110', 'T': '111010010010010', 'U': '101101101101111', 'V': '101101101101010', 'W': '101101111111101',
	'X': '101101010101101', 'Y': '101101010010010', 'Z': '111001010100111', '0': '111101101101111', '1': '010110010010111', '2': '110001010100111',
	'3': '110001010001110', '4': '101101111001001', '5': '111100110001110', '6': '011100111101111', '7': '111001010010010', '8': '111101111101111',
	'9': '111101111001110', '%': '101001010100101', '-': '000000111000000', '.': '000000000000010', '/': '001001010100100', '(': '010100100100010', ')': '010001001001010',
};

// ---------------------------------------------------------------- run
const args = process.argv.slice(2);
const oldDir = args.includes('--old') ? args[args.indexOf('--old') + 1] : null;
fs.mkdirSync(OUT, { recursive: true });
fs.mkdirSync(SHOTS, { recursive: true });
const results = {};
for (const set of SETS) {
	const suit = new Suit(set);
	const base = Buffer.alloc(N * N * 4 * TIERS), glow = Buffer.alloc(N * N * 4 * TIERS), hot = Buffer.alloc(N * N * 4 * TIERS);
	const tiers = [];
	for (let t = 0; t <= TIERS; t++) {
		const ctx = suit.render(t);
		const b = toBytes(ctx.px), g = glowBytes(maxGlow(ctx.glow, ctx.hot)), h = glowBytes(ctx.hot);
		tiers.push({ base: { W: N, H: N, px: b }, glow: { W: N, H: N, px: g } });
		if (t === 0) continue;
		b.copy(base, (t - 1) * N * N * 4); g.copy(glow, (t - 1) * N * N * 4); h.copy(hot, (t - 1) * N * N * 4);
	}
	PNG.write(path.join(OUT, set + '.png'), N, N * TIERS, base);
	PNG.write(path.join(OUT, set + '_glow.png'), N, N * TIERS, glow);
	PNG.write(path.join(OUT, set + '_hot.png'), N, N * TIERS, hot);
	console.log('wrote textures/armor/damage/' + set + '{,_glow,_hot}.png  (' + suit.sites.length + ' impact sites, ' + suit.features.length + ' marks)');
	results[set] = tiers;
}

// all suits, every tier, front + back
{
	const ppt = 4, fw = 16 * ppt, fh = 32 * ppt, gap = 10, colW = fw * 2 + gap * 2, rowH = fh + 34;
	const cv = new Canvas(150 + colW * (TIERS + 1), 40 + rowH * SETS.length);
	for (let t = 0; t <= TIERS; t++) cv.text(t === 0 ? 'CLEAN' : 'T' + t + ' ' + Math.round(THRESHOLDS[t - 1] * 100) + '%', 150 + t * colW + 6, 12, 3);
	SETS.forEach((set, r) => {
		cv.text(NAMES[set], 6, 40 + r * rowH + fh / 2, 2);
		for (let t = 0; t <= TIERS; t++) {
			cv.figure(results[set][t].base, 'front', 150 + t * colW + 4, 40 + r * rowH + 10, ppt);
			cv.figure(results[set][t].base, 'back', 150 + t * colW + 4 + fw + gap, 40 + r * rowH + 10, ppt);
		}
	});
	cv.save(path.join(SHOTS, 'new_all_suits_all_tiers.png'));
}
// night view of the deep tiers (the glow: lenses, hot edges, wiring)
{
	const ppt = 6, fw = 16 * ppt, fh = 32 * ppt, show = [0, 4, 6, 7, 8, 9], keys = process.argv.includes('--only') ? SETS : ['mark_iii', 'mark_6', 'mark_vii'];
	const cv = new Canvas(190 + show.length * (fw + 14), 40 + keys.length * (fh + 30), [8, 8, 12]);
	show.forEach((t, c) => cv.text(t === 0 ? 'CLEAN' : 'T' + t, 190 + c * (fw + 14), 12, 3));
	keys.forEach((set, r) => {
		cv.text(NAMES[set], 6, 40 + r * (fh + 30) + fh / 2, 2);
		show.forEach((t, c) => cv.figure(results[set][t].base, 'front', 190 + c * (fw + 14), 40 + r * (fh + 30), ppt, results[set][t].glow));
	});
	cv.save(path.join(SHOTS, 'new_glow_at_night.png'));
}
// the faceplate: closed head front vs the lifted plate's own corner, every tier (PMC suits)
{
	const ppt = 6, keys = [...PLATE_SETS];
	const cv = new Canvas(190 + (TIERS + 1) * (16 * ppt + 20), 40 + keys.length * (8 * ppt + 24));
	for (let t = 0; t <= TIERS; t++) cv.text(t === 0 ? 'CLEAN' : 'T' + t, 190 + t * (16 * ppt + 20), 12, 3);
	keys.forEach((set, r) => {
		cv.text(NAMES[set], 6, 40 + r * (8 * ppt + 24) + 14, 2);
		for (let t = 0; t <= TIERS; t++) {
			const img = results[set][t].base, s = img.W / 64, q = ppt / s;
			const ox = 190 + t * (16 * ppt + 20), oy = 40 + r * (8 * ppt + 24);
			for (let y = 0; y < 8 * s; y++) for (let x = 0; x < 8 * s; x++) {
				const at = (u, v) => { const i = ((v * s + y) * img.W + u * s + x) * 4; return [img.px[i], img.px[i + 1], img.px[i + 2], img.px[i + 3]]; };
				const b = at(8, 8), o = at(40, 8), a = o[3] / 255, closed = [0, 1, 2].map(k => Math.round(o[k] * a + b[k] * (1 - a))), plate = at(56, 0);
				for (let yy = 0; yy < q; yy++) for (let xx = 0; xx < q; xx++) { cv.set(ox + x * q + xx, oy + y * q + yy, closed); cv.set(ox + 8 * ppt + 4 + x * q + xx, oy + y * q + yy, plate); }
			}
		}
	});
	cv.save(path.join(SHOTS, 'new_faceplate_closed_vs_lifted.png'));
}
// old vs new contact sheets at 100 / 66 / 33 / 10 % integrity
if (oldDir) {
	const loadOld = (set, t) => t === 0 ? { ...PNG.read(path.join(ARMOR, set + '.png')) } : PNG.read(path.join(oldDir, set + '_t' + t + '.png'));
	const pcts = [1, 0.66, 0.33, 0.10];
	const keys = ['mark_1', 'mark_iii', 'mark_6', 'mark_vii', 'mark_9'];
	const ppt = 6, fw = 16 * ppt, fh = 32 * ppt, gap = 8, colW = fw * 2 + gap + 26;
	for (const set of keys) {
		const cv = new Canvas(110 + colW * pcts.length, 60 + 2 * (fh + 30));
		cv.text(NAMES[set] + ' - OLD (TOP) VS NEW (BOTTOM) - FRONT / BACK', 10, 8, 3);
		pcts.forEach((p, c) => cv.text(Math.round(p * 100) + '% T' + tierOf(p), 110 + c * colW, 36, 3));
		['OLD', 'NEW'].forEach((lab, r) => {
			cv.text(lab, 10, 60 + r * (fh + 30) + fh / 2, 4);
			pcts.forEach((p, c) => {
				const t = tierOf(p);
				const img = r === 0 ? loadOld(set, t) : results[set][t].base;
				cv.figure(img, 'front', 110 + c * colW, 60 + r * (fh + 30), ppt);
				cv.figure(img, 'back', 110 + c * colW + fw + gap, 60 + r * (fh + 30), ppt);
			});
		});
		cv.save(path.join(SHOTS, 'old_vs_new_' + set + '.png'));
	}
	// every tier old vs new, front only, for the same suits, at a small (in-game-ish) scale
	const ppt2 = 3, fw2 = 16 * ppt2, fh2 = 32 * ppt2;
	const cv = new Canvas(150 + (TIERS + 1) * (fw2 + 10), 40 + keys.length * 2 * (fh2 + 12));
	for (let t = 0; t <= TIERS; t++) cv.text(t === 0 ? 'CLEAN' : 'T' + t, 150 + t * (fw2 + 10), 12, 2);
	keys.forEach((set, r) => {
		for (const [k, lab] of [[0, 'OLD'], [1, 'NEW']]) {
			const oy = 40 + (r * 2 + k) * (fh2 + 12);
			cv.text(NAMES[set].slice(0, 10), 4, oy + 30, 2);
			cv.text(lab, 4, oy + 46, 2);
			for (let t = 0; t <= TIERS; t++) cv.figure(k === 0 ? loadOld(set, t) : results[set][t].base, 'front', 150 + t * (fw2 + 10), oy, ppt2);
		}
	});
	cv.save(path.join(SHOTS, 'old_vs_new_all_tiers_small.png'));
}
// v0.18.11: no helmet crown hanging loose over the head
require('child_process').execFileSync(process.execPath, [path.join(__dirname, '..', 'v01811', 'lay_crown.js')], { stdio: 'inherit' });
