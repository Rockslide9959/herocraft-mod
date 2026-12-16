// v0.18.7 Abyssal Research Rig: every resource except the boss model (see gen_benthos.js) --
//   * five player-model skins (two mercenary divers, the dive chief, the Angler and Eel specimens), painted from scratch on
//     the 64x64 player layout with a full overlay layer;
//   * block textures / models / blockstates / item models for the eight rig blocks; two item textures;
//   * loot tables (diver, specimen, Doctor Benthos), the structure + structure set + biome tag, the tier 4 locator tag and
//     the shared underwater_dungeons tag (both merged, never overwritten).
// Usage (repo root): node scratchpad/v0187/gen_abyssal_rig.js
const fs = require('fs');
const path = require('path');
const { encode } = require('../pngkit');

const ROOT = path.resolve(__dirname, '..', '..');
const A = path.join(ROOT, 'src/main/resources/assets/projecthero');
const D = path.join(ROOT, 'src/main/resources/data/projecthero');
const write = (p, data) => { fs.mkdirSync(path.dirname(p), { recursive: true }); fs.writeFileSync(p, data); };
const json = (p, o) => write(p, JSON.stringify(o, null, 2) + '\n');

let seed = 18707;
const rnd = () => { seed = (seed * 1103515245 + 12345) & 0x7fffffff; return seed / 0x7fffffff; };
const clamp = v => Math.max(0, Math.min(255, Math.round(v)));
const mix = (a, b, t) => a.map((v, i) => clamp(v + (b[i] - v) * t));
const shade = (c, f) => c.map(v => clamp(v * f));
const jit = (c, n) => { const d = (rnd() - 0.5) * n; return c.map(v => clamp(v + d)); };

function canvas(w, h) {
	const px = Buffer.alloc(w * h * 4);
	const c = {
		w, h, px,
		set(x, y, col, a = 255) { x = Math.round(x); y = Math.round(y); if (x < 0 || y < 0 || x >= w || y >= h) return; const i = (y * w + x) * 4; px[i] = clamp(col[0]); px[i + 1] = clamp(col[1]); px[i + 2] = clamp(col[2]); px[i + 3] = a; },
		get(x, y) { const i = (y * w + x) * 4; return [px[i], px[i + 1], px[i + 2], px[i + 3]]; },
		rect(x0, y0, x1, y1, f) { for (let y = y0; y <= y1; y++) for (let x = x0; x <= x1; x++) { const col = typeof f === 'function' ? f(x, y) : f; if (col) c.set(x, y, col); } },
		png() { return encode(w, h, px); },
	};
	return c;
}

// ================================================================ player skins
function partFaces(u, v, w, h, d) {
	return {
		top: [u + d, v, w, d], bottom: [u + d + w, v, w, d], right: [u, v + d, d, h], front: [u + d, v + d, w, h],
		left: [u + d + w, v + d, d, h], back: [u + 2 * d + w, v + d, w, h],
	};
}
const PARTS = {
	head: { base: partFaces(0, 0, 8, 8, 8), over: partFaces(32, 0, 8, 8, 8) },
	body: { base: partFaces(16, 16, 8, 12, 4), over: partFaces(16, 32, 8, 12, 4) },
	rarm: { base: partFaces(40, 16, 4, 12, 4), over: partFaces(40, 32, 4, 12, 4) },
	larm: { base: partFaces(32, 48, 4, 12, 4), over: partFaces(48, 48, 4, 12, 4) },
	rleg: { base: partFaces(0, 16, 4, 12, 4), over: partFaces(0, 32, 4, 12, 4) },
	lleg: { base: partFaces(16, 48, 4, 12, 4), over: partFaces(0, 48, 4, 12, 4) },
};
function skin(name, paint) {
	const c = canvas(64, 64);
	for (const [part, layers] of Object.entries(PARTS)) {
		for (const layer of ['base', 'over']) {
			for (const [face, [u, v, w, h]] of Object.entries(layers[layer])) {
				for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
					const col = paint(part, layer, face, x, y, w, h);
					if (col && (col[3] === undefined || col[3] > 0)) c.set(u + x, v + y, col, col[3] === undefined ? 255 : col[3]);
				}
			}
		}
	}
	write(path.join(A, 'textures/entity/abyssal_rig', name + '.png'), c.png());
}
const isSide = f => f === 'front' || f === 'back' || f === 'left' || f === 'right';

const NEO = [26, 28, 34], NEO_HI = [52, 56, 66], ORANGE = [236, 118, 30], VISOR = [70, 190, 210], VISOR_HI = [190, 245, 255];
const STEEL = [120, 128, 138], STEEL_D = [72, 78, 88], YELLOW = [238, 196, 40], OLIVE = [78, 86, 60], OLIVE_D = [52, 58, 40];
const BRASS = [196, 150, 64], BRASS_D = [128, 92, 36], COPPER = [184, 104, 64], RED = [168, 36, 30], RED_D = [98, 20, 18];
const RUBBER = [18, 18, 20];

/** Wetsuit fabric: a faint neoprene weave. */
function neo(base, x, y) { let c = jit(base, 8); if ((x + y * 2) % 5 === 0) c = shade(c, 0.88); return c; }

function diver(kind) {
	const suit = kind === 'b' ? OLIVE : kind === 'chief' ? [40, 30, 32] : NEO;
	const suitD = kind === 'b' ? OLIVE_D : kind === 'chief' ? [26, 18, 20] : [16, 17, 22];
	const trim = kind === 'b' ? YELLOW : kind === 'chief' ? RED : ORANGE;
	return (part, layer, face, x, y, w, h) => {
		const camo = (xx, yy) => kind === 'b' && ((xx * 7 + yy * 3) % 11 < 3) ? OLIVE_D : null;
		if (part === 'head') {
			if (layer === 'base') {
				if (kind === 'chief') {
					// a classic copper hard-hat helmet with a round porthole and brass bolts
					let c = jit(COPPER, 12);
					if (face === 'front') {
						const dx = x - 3.5, dy = y - 3.5, r = Math.sqrt(dx * dx + dy * dy);
						if (r < 2.6) c = r < 1.2 && dx < 0 && dy < 0 ? VISOR_HI : mix(VISOR, [20, 60, 70], r / 3);
						else if (r < 3.4) c = (Math.round(Math.atan2(dy, dx) * 2) % 2) ? BRASS : BRASS_D;
					}
					if (face === 'left' || face === 'right') {
						const r = Math.hypot(x - 3.5, y - 3.5);
						if (r < 1.8) c = mix(VISOR, [20, 60, 70], 0.4);
						else if (r < 2.5) c = BRASS;
					}
					if (face === 'top') c = (x + y) % 3 === 0 ? shade(COPPER, 1.2) : jit(COPPER, 10);
					if (y === 7 && isSide(face)) c = BRASS_D;
					return c;
				}
				// a neoprene hood; the face is a full-face mask: visor band, then the regulator
				let c = neo(suit, x, y);
				if (face === 'front') {
					if (y >= 2 && y <= 4 && x >= 1 && x <= 6) c = (y === 2 && x <= 3) ? VISOR_HI : mix(VISOR, [20, 70, 90], (y - 2) * 0.3 + x * 0.03);
					if ((y === 1 && x >= 1 && x <= 6) || ((x === 0 || x === 7) && y >= 1 && y <= 5)) c = kind === 'b' ? YELLOW : RUBBER;
					if (y >= 5 && y <= 6 && x >= 2 && x <= 5) c = (x === 3 || x === 4) && y === 6 ? STEEL_D : STEEL;
					if (y === 5 && (x === 1 || x === 6)) c = STEEL_D;
				}
				if (kind === 'b' && face !== 'bottom' && face !== 'front') c = jit(YELLOW, 14); // the hard helmet
				if (kind === 'b' && face === 'top' && (x === 3 || x === 4)) c = shade(YELLOW, 0.75);
				return c;
			}
			// overlay: the mask frame / helmet ridge, a head lamp
			if (kind === 'chief') {
				if (face === 'top' && x >= 3 && x <= 4 && y >= 3 && y <= 4) return BRASS;
				if (face === 'back' && y >= 3 && y <= 5 && x >= 2 && x <= 5) return BRASS_D; // air hose fitting
				return null;
			}
			if (face === 'front' && y === 0 && x >= 3 && x <= 4) return [255, 250, 210]; // head lamp
			if (face === 'front' && y === 1 && x >= 1 && x <= 6) return trim;
			if ((face === 'left' || face === 'right') && y === 3) return RUBBER; // mask strap
			if (face === 'back' && y === 3) return RUBBER;
			return null;
		}
		if (part === 'body') {
			if (layer === 'base') {
				let c = camo(x, y) || neo(suit, x, y);
				if ((face === 'left' || face === 'right') && (x === 1 || x === 2)) c = trim; // side stripe
				if (face === 'front' && y >= 1 && y <= 4 && x >= 3 && x <= 4) c = kind === 'chief' ? BRASS : STEEL_D; // zip / plate
				if (y === 9) c = RUBBER;
				if (kind === 'chief' && face === 'front' && y <= 1) c = BRASS; // the collar ring
				return c;
			}
			// overlay: harness, belt with pouches and a knife, the tanks on the back
			if (face === 'front') {
				if ((x === 1 || x === 6) && y <= 8) return shade(STEEL_D, 0.9);
				if (y === 4 && x >= 1 && x <= 6) return shade(STEEL_D, 0.9);
				if (y === 4 && (x === 3 || x === 4)) return STEEL; // buckle
				if (y === 9) return x === 2 || x === 5 ? [62, 52, 40] : [40, 34, 28];
				if (y >= 10 && y <= 11 && x === 6) return STEEL; // knife sheath
				if (kind === 'chief' && y >= 6 && y <= 7 && x >= 2 && x <= 5) return y === 6 ? [230, 190, 60] : null; // rank bars
				return null;
			}
			if (face === 'back') {
				// twin air tanks with a manifold
				const tank = x <= 3 ? 1.5 : 5.5;
				if (y >= 1 && y <= 10 && Math.abs(x - tank) <= 1.5) {
					const base = kind === 'b' ? [210, 210, 214] : kind === 'chief' ? BRASS : YELLOW;
					let c = shade(base, 1.08 - Math.abs(x - tank) * 0.15);
					if (y === 1) c = STEEL;
					if (y === 6) c = shade(base, 0.7);
					return c;
				}
				if (y === 0 && x >= 2 && x <= 5) return STEEL_D;
				return null;
			}
			if ((face === 'left' || face === 'right') && (y === 4 || y === 9)) return shade(STEEL_D, 0.9);
			if (face === 'top' && (x === 1 || x === 6)) return shade(STEEL_D, 0.9);
			return null;
		}
		if (part === 'rarm' || part === 'larm') {
			if (layer === 'base') {
				let c = camo(x, y + 20) || neo(suit, x, y);
				if (face === (part === 'rarm' ? 'right' : 'left') && (x === 1 || x === 2) && y < 9) c = trim;
				if (y >= 9) c = y === 9 ? suitD : jit(kind === 'chief' ? [70, 60, 50] : [44, 46, 52], 8); // gloves
				return c;
			}
			if (part === 'larm' && y >= 6 && y <= 8 && isSide(face)) return y === 7 && face === 'front' ? [90, 230, 140] : STEEL_D; // dive computer
			if (y <= 1 && (isSide(face) || face === 'top') && kind === 'chief') return BRASS_D; // shoulder plates
			if (y === 8 && isSide(face)) return RUBBER; // cuff seal
			return null;
		}
		// legs: suit, knee pads, fins
		if (layer === 'base') {
			let c = camo(x + 30, y) || neo(suit, x, y);
			if ((face === 'left' || face === 'right') && (x === 1 || x === 2) && y < 9) c = trim;
			if (y >= 10) c = y === 11 ? RUBBER : jit(kind === 'chief' ? BRASS_D : [30, 40, 70], 10); // boots / fin roots
			return c;
		}
		if (y >= 4 && y <= 6 && face === 'front') return y === 5 ? STEEL : STEEL_D; // knee pads
		if (y >= 10 && isSide(face)) return kind === 'chief' ? [90, 70, 40] : (face === 'front' ? [40, 90, 200] : [30, 70, 160]); // fins / weighted boots
		if (y === 2 && isSide(face)) return kind === 'chief' ? null : RUBBER; // thigh strap
		return null;
	};
}

// ---- specimens
const SCALE = [92, 112, 96], SCALE_D = [58, 74, 62], BELLY = [170, 176, 150], EYE = [250, 220, 60], PUPIL = [20, 16, 10];
const EEL = [26, 34, 54], EEL_D = [14, 18, 32], EEL_BELLY = [96, 112, 130], SPARK = [120, 230, 255];
const RAG = [214, 212, 200], RAG_D = [150, 146, 130];
function scales(base, dark, x, y) {
	const s = ((x + (Math.floor(y / 2) % 2)) % 2 === 0) && y % 2 === 0;
	let c = s ? jit(dark, 10) : jit(base, 14);
	if (rnd() < 0.03) c = mix(c, [180, 200, 160], 0.3);
	return c;
}
function mutant(eel) {
	const base = eel ? EEL : SCALE, dark = eel ? EEL_D : SCALE_D, belly = eel ? EEL_BELLY : BELLY;
	return (part, layer, face, x, y, w, h) => {
		if (part === 'head') {
			if (layer === 'base') {
				let c = scales(base, dark, x, y);
				if (face === 'front') {
					// wide-set bulging eyes, a gash of a mouth full of needles, gill slits on the cheeks
					if (y >= 2 && y <= 3 && (x <= 1 || x >= 6)) c = (y === 3 && (x === 1 || x === 6)) ? PUPIL : EYE;
					if (y >= 5 && y <= 6 && x >= 1 && x <= 6) c = y === 5 ? ((x % 2) ? [240, 240, 230] : [60, 10, 14]) : ((x % 2) ? [60, 10, 14] : [240, 240, 230]);
					if (y === 7 && x >= 2 && x <= 5) c = belly;
					if (eel && y === 1 && x >= 2 && x <= 5) c = SPARK;
				}
				if ((face === 'left' || face === 'right') && x >= 2 && x <= 5 && (y === 4 || y === 6)) c = [120, 30, 40]; // gills
				return c;
			}
			// overlay: the angler's lure stalk and glowing bulb / the eel's crest fin
			if (!eel) {
				if (face === 'front' && x >= 3 && x <= 4 && y <= 1) return y === 0 ? [255, 255, 160] : SCALE_D;
				if (face === 'top' && x >= 3 && x <= 4 && y <= 5) return y <= 1 ? [255, 250, 150] : SCALE_D;
				if (face === 'front' && y === 4 && (x === 0 || x === 7)) return [140, 150, 120]; // fin barbels
				return null;
			}
			if (face === 'top' && x >= 3 && x <= 4) return y % 2 ? [40, 70, 120] : [70, 110, 170];
			if (face === 'back' && x >= 3 && x <= 4) return [40, 70, 120];
			if ((face === 'left' || face === 'right') && y === 1 && x % 2 === 0) return SPARK;
			return null;
		}
		if (part === 'body') {
			if (layer === 'base') {
				let c = scales(base, dark, x, y);
				if (face === 'front' && x >= 2 && x <= 5 && y >= 2) c = jit(belly, 10);
				if (eel && (face === 'left' || face === 'right') && (y + x) % 4 === 0) c = SPARK;
				return c;
			}
			// overlay: the shreds of a lab coat (angler) / a dorsal fin and a broken restraint collar (eel)
			if (!eel) {
				if (face === 'front' && (x <= 1 || x >= 6) && y <= 9 - (x % 3)) return (y % 3 === 0) ? RAG_D : RAG;
				if (face === 'back' && y <= 8 - ((x * 3) % 4)) return RAG;
				if ((face === 'left' || face === 'right') && y <= 6) return RAG_D;
				if (face === 'front' && y === 1 && x >= 2 && x <= 5) return [60, 140, 200]; // a name badge
				return null;
			}
			if (face === 'back' && x >= 3 && x <= 4 && y <= 10) return y % 2 ? [40, 70, 120] : [70, 110, 170];
			if (y === 0 && isSide(face)) return STEEL;
			return null;
		}
		if (part === 'rarm' || part === 'larm') {
			if (layer === 'base') {
				let c = scales(base, dark, x, y);
				if (y >= 10) c = mix(c, [200, 210, 200], 0.15); // webbed claws
				if (y === 11 && x % 2 === 0) c = [230, 228, 210];
				return c;
			}
			if (!eel && y <= 3 && (face === 'front' || face === 'back')) return RAG; // sleeve shreds
			if (y >= 5 && y <= 7 && (face === 'left' || face === 'right') && x <= 1) return eel ? [40, 70, 120] : SCALE_D; // forearm fins
			if (eel && y === 6 && face === 'front') return SPARK;
			return null;
		}
		if (layer === 'base') {
			let c = scales(base, dark, x, y);
			if (!eel && y <= 7) c = (x + y) % 4 === 0 ? [70, 72, 90] : [52, 54, 70]; // torn trousers
			if (y >= 10) c = mix(c, [200, 210, 200], 0.15);
			return c;
		}
		if (!eel && y === 7 + (x % 2) && isSide(face)) return [52, 54, 70]; // ragged hems
		if (y >= 10 && isSide(face)) return eel ? [40, 70, 120] : SCALE_D; // finned feet
		return null;
	};
}

skin('diver_a', diver('a'));
skin('diver_b', diver('b'));
skin('diver_chief', diver('chief'));
skin('mutant_angler', mutant(false));
skin('mutant_eel', mutant(true));

// ================================================================ block textures
const T = path.join(A, 'textures/block/abyssal_rig');
const HULL = [52, 60, 66], HULL_HI = [92, 104, 112], HULL_D = [30, 34, 38];
function tex16(name, paint) {
	const c = canvas(16, 16);
	for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) { const col = paint(x, y, c); if (col) c.set(x, y, col, col[3] === undefined ? 255 : col[3]); }
	write(path.join(T, name + '.png'), c.png());
}
function plate(x, y, base = HULL) {
	let c = jit(base, 8);
	if (x === 0 || y === 0) c = mix(base, HULL_HI, 0.55);
	if (x === 15 || y === 15) c = shade(base, 0.6);
	if ((x === 2 || x === 13) && (y === 2 || y === 13)) c = mix(base, [200, 210, 215], 0.6); // rivets
	if ((x === 3 || x === 14) && (y === 3 || y === 14)) c = shade(base, 0.7);
	return c;
}
tex16('plate', (x, y) => plate(x, y));
tex16('plate_top', (x, y) => { let c = plate(x, y); if ((x + y) % 6 === 0) c = shade(c, 0.85); return c; });

/** A red hand-wheel whose spokes sit at {@code level} quarter-notches, with {@code level} green pips along the bottom. */
function valveFace(level) {
	return (x, y) => {
		let c = plate(x, y);
		const dx = x - 7.5, dy = y - 6.5, r = Math.hypot(dx, dy);
		if (r > 4.0 && r < 5.6) c = mix(RED, [255, 120, 100], dy < 0 ? 0.25 : 0) ;
		if (r > 4.0 && r < 5.6 && Math.abs(r - 4.8) > 0.55) c = shade(RED, 0.7);
		const a = Math.atan2(dy, dx) - level * Math.PI / 8;
		const k = ((a % (Math.PI / 2)) + Math.PI / 2) % (Math.PI / 2);
		if (r <= 4.0 && (k < 0.28 || k > Math.PI / 2 - 0.28)) c = shade(RED, 0.85);
		if (r < 1.5) c = [210, 200, 190];
		// marker notch on the rim
		const ma = -Math.PI / 2 + level * Math.PI / 2;
		if (Math.hypot(x - (7.5 + Math.cos(ma) * 4.8), y - (6.5 + Math.sin(ma) * 4.8)) < 1.0) c = [250, 250, 240];
		// pips: one per bar
		if (y === 13 && x >= 4 && x <= 11 && (x - 4) % 2 === 0) c = (x - 4) / 2 < level ? [90, 240, 120] : [26, 40, 30];
		return c;
	};
}
function gaugeFace(level) {
	return (x, y) => {
		let c = plate(x, y);
		const dx = x - 7.5, dy = y - 8.0, r = Math.hypot(dx, dy);
		if (r < 6.2) c = r > 5.4 ? [180, 150, 70] : mix([236, 234, 222], [200, 198, 186], r / 6);
		// scale ticks for 0..3 bar across the upper arc
		for (let i = 0; i <= 3; i++) {
			const a = Math.PI + i * Math.PI / 3;
			if (Math.hypot(x - (7.5 + Math.cos(a) * 4.6), y - (8 + Math.sin(a) * 4.6)) < 0.75) c = i === 3 ? [200, 40, 30] : [30, 30, 30];
		}
		// the needle
		const na = Math.PI + level * Math.PI / 3;
		for (let s = 0; s <= 4.2; s += 0.25) {
			if (Math.round(7.5 + Math.cos(na) * s) === x && Math.round(8 + Math.sin(na) * s) === y) c = [210, 30, 24];
		}
		if (r < 1.0) c = [40, 40, 40];
		if (y === 1 && x >= 5 && x <= 10) c = [70, 220, 235]; // the line's teal tag
		return c;
	};
}
for (let l = 0; l <= 3; l++) { tex16('ballast_valve_' + l, valveFace(l)); tex16('pressure_gauge_' + l, gaugeFace(l)); }
tex16('pressure_door', (x, y) => {
	const border = x <= 1 || x >= 14 || y <= 1 || y >= 14;
	let c = border ? (((x + y) >> 1) % 2 ? YELLOW : [26, 26, 26]) : plate(x, y, [90, 96, 104]);
	const r = Math.hypot(x - 7.5, y - 7.5);
	if (r < 3.4) c = r < 2.6 ? mix([60, 170, 190], [10, 40, 50], r / 3) : [150, 156, 160];
	if (r < 1.2 && x < 8 && y < 8) c = [200, 245, 255];
	return c;
});
tex16('shock_emitter', (x, y) => {
	let c = (x <= 1 || x >= 14 || y <= 1 || y >= 14) ? (((x + y) >> 1) % 2 ? YELLOW : [26, 26, 26]) : [40, 40, 44];
	if (x >= 4 && x <= 11 && y >= 3 && y <= 12) c = (y % 2) ? COPPER : shade(COPPER, 0.65);
	if (x >= 6 && x <= 9 && y >= 6 && y <= 9) c = [70, 80, 90];
	return c;
});
tex16('shock_emitter_live', (x, y) => {
	let c = (x <= 1 || x >= 14 || y <= 1 || y >= 14) ? (((x + y) >> 1) % 2 ? YELLOW : [26, 26, 26]) : [40, 40, 44];
	if (x >= 4 && x <= 11 && y >= 3 && y <= 12) c = (y % 2) ? [255, 210, 140] : COPPER;
	if (x >= 6 && x <= 9 && y >= 6 && y <= 9) c = [210, 250, 255];
	if ((x * 5 + y * 3) % 13 === 0 && c[0] < 100) c = [150, 230, 255];
	return c;
});
tex16('strain_sensor', (x, y) => {
	let c = (x % 3 === 0 || y % 3 === 0) ? [150, 90, 60] : [40, 34, 32]; // a copper grate
	const d = Math.abs(x - 7.5) + Math.abs(y - 7.5);
	if (d < 5) c = d > 3.6 ? [26, 26, 26] : [240, 140, 40];
	if (d < 1.6) c = [255, 60, 40];
	return c;
});
tex16('bulkhead', (x, y) => {
	let c = plate(x, y, [86, 90, 96]);
	if (y >= 6 && y <= 9) c = ((x + y) >> 1) % 2 ? YELLOW : [26, 26, 26];
	return c;
});
tex16('secret_hatch', (x, y) => {
	// passes for polished deepslate; a hairline seam and a rust weep give it away
	let c = jit([72, 72, 78], 10);
	if (x === 0 || y === 0) c = [92, 92, 98];
	if (x === 15 || y === 15) c = [48, 48, 52];
	if (x === 11 && y >= 2 && y <= 13) c = [40, 40, 44];
	if (x >= 11 && x <= 12 && y >= 9 && (x + y) % 2 === 0) c = mix(c, [150, 80, 40], 0.5);
	return c;
});
tex16('vault_seal', (x, y) => {
	let c = plate(x, y, [40, 92, 100]);
	const r = Math.hypot(x - 7.5, y - 7.5);
	if (r < 5.5 && r > 4.2) c = [180, 220, 225];
	if (r < 4.2) c = mix([40, 120, 130], [20, 60, 66], r / 5);
	if (r < 4.2 && (Math.abs(x - 7.5) < 0.6 || Math.abs(y - 7.5) < 0.6)) c = [200, 240, 245];
	if (r < 1.3) c = [80, 240, 230];
	return c;
});

// ---- items
const I = path.join(A, 'textures/item');
function itemTex(name, paint) {
	const c = canvas(16, 16);
	for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) { const col = paint(x, y); if (col) c.set(x, y, col); }
	write(path.join(I, name + '.png'), c.png());
}
itemTex('abyssal_harpoon', (x, y) => {
	// diagonal launcher: brass body lower-left, steel barrel up-right, a barbed harpoon head at the tip
	const t = (x + (15 - y)) / 2, off = x - (15 - y);
	if (Math.abs(off) <= 1 && t >= 3 && t <= 10) return t < 6 ? (off === 0 ? BRASS : BRASS_D) : (off === 0 ? STEEL : STEEL_D);
	if (Math.abs(off) <= 2 && t >= 4 && t <= 6) return off < 0 ? BRASS_D : BRASS;
	if (Math.abs(off) <= 0 && t > 10 && t <= 13) return [210, 214, 220];
	if (t > 12 && t <= 14 && Math.abs(off) === 2) return [230, 234, 240];
	if (x >= 2 && x <= 4 && y >= 11 && y <= 13) return RUBBER; // grip
	if (x === 5 && y === 12) return [70, 220, 235];
	return null;
});
itemTex('rig_torpedo', (x, y) => {
	if (y >= 6 && y <= 9 && x >= 3 && x <= 12) return x >= 11 ? [220, 40, 30] : (y === 6 ? [190, 196, 204] : y === 9 ? [90, 96, 104] : [140, 146, 154]);
	if ((x === 2 || x === 3) && (y === 4 || y === 5 || y === 10 || y === 11)) return YELLOW;
	if (x === 13 && y >= 7 && y <= 8) return [255, 90, 60];
	return null;
});

// ================================================================ models, blockstates
const M = path.join(A, 'models');
const B = path.join(A, 'blockstates');
const FACE_Y = { north: 0, east: 90, south: 180, west: 270 };
const tx = n => 'projecthero:block/abyssal_rig/' + n;
for (let l = 0; l <= 3; l++) {
	json(path.join(M, 'block/abyssal_rig/ballast_valve_' + l + '.json'), { parent: 'minecraft:block/orientable', textures: { front: tx('ballast_valve_' + l), side: tx('plate'), top: tx('plate_top') } });
	json(path.join(M, 'block/abyssal_rig/pressure_gauge_' + l + '.json'), { parent: 'minecraft:block/orientable', textures: { front: tx('pressure_gauge_' + l), side: tx('plate'), top: tx('plate_top') } });
}
for (const [block, model] of [['rig_ballast_valve', 'ballast_valve_'], ['rig_pressure_gauge', 'pressure_gauge_']]) {
	const variants = {};
	for (let ch = 0; ch <= 1; ch++) for (const f of Object.keys(FACE_Y)) for (let l = 0; l <= 3; l++) {
		const v = { model: 'projecthero:block/abyssal_rig/' + model + l };
		if (FACE_Y[f]) v.y = FACE_Y[f];
		variants[`channel=${ch},facing=${f},level=${l}`] = v;
	}
	json(path.join(B, block + '.json'), { variants });
	json(path.join(M, 'item/' + block + '.json'), { parent: 'projecthero:block/abyssal_rig/' + model + (block === 'rig_pressure_gauge' ? 2 : 0) });
}
const cubeAll = (name, texName) => json(path.join(M, 'block/abyssal_rig/' + name + '.json'), { parent: 'minecraft:block/cube_all', textures: { all: tx(texName || name) } });
cubeAll('pressure_door'); cubeAll('shock_emitter'); cubeAll('shock_emitter_live'); cubeAll('bulkhead'); cubeAll('secret_hatch');
json(path.join(M, 'block/abyssal_rig/strain_sensor.json'), { parent: 'minecraft:block/cube_bottom_top', textures: { top: tx('strain_sensor'), bottom: tx('plate'), side: tx('plate') } });
json(path.join(M, 'block/abyssal_rig/vault_seal.json'), { parent: 'minecraft:block/orientable', textures: { front: tx('vault_seal'), side: tx('plate'), top: tx('plate_top') } });
json(path.join(B, 'rig_pressure_door.json'), { variants: { 'channel=0': { model: 'projecthero:block/abyssal_rig/pressure_door' }, 'channel=1': { model: 'projecthero:block/abyssal_rig/pressure_door' } } });
json(path.join(B, 'rig_shock_emitter.json'), { variants: { 'live=false': { model: 'projecthero:block/abyssal_rig/shock_emitter' }, 'live=true': { model: 'projecthero:block/abyssal_rig/shock_emitter_live' } } });
json(path.join(B, 'rig_strain_sensor.json'), { variants: { '': { model: 'projecthero:block/abyssal_rig/strain_sensor' } } });
json(path.join(B, 'rig_bulkhead.json'), { variants: { '': { model: 'projecthero:block/abyssal_rig/bulkhead' } } });
json(path.join(B, 'rig_secret_hatch.json'), { variants: { '': { model: 'projecthero:block/abyssal_rig/secret_hatch' } } });
const sealVariants = {};
for (const f of Object.keys(FACE_Y)) { const v = { model: 'projecthero:block/abyssal_rig/vault_seal' }; if (FACE_Y[f]) v.y = FACE_Y[f]; sealVariants['facing=' + f] = v; }
json(path.join(B, 'rig_vault_seal.json'), { variants: sealVariants });
for (const [item, model] of [['rig_pressure_door', 'pressure_door'], ['rig_shock_emitter', 'shock_emitter'], ['rig_strain_sensor', 'strain_sensor'],
	['rig_bulkhead', 'bulkhead'], ['rig_secret_hatch', 'secret_hatch'], ['rig_vault_seal', 'vault_seal']]) {
	json(path.join(M, 'item/' + item + '.json'), { parent: 'projecthero:block/abyssal_rig/' + model });
}
json(path.join(M, 'item/abyssal_harpoon.json'), { parent: 'minecraft:item/handheld', textures: { layer0: 'projecthero:item/abyssal_harpoon' } });
json(path.join(M, 'item/rig_torpedo.json'), { parent: 'minecraft:item/generated', textures: { layer0: 'projecthero:item/rig_torpedo' } });

// ================================================================ loot tables
const count = (min, max) => [{ function: 'minecraft:set_count', count: min === max ? min : { type: 'minecraft:uniform', min, max } }];
const pool = (name, min, max, chance) => {
	const p = { rolls: 1, entries: [{ type: 'minecraft:item', name, functions: count(min, max) }] };
	if (chance !== undefined) p.conditions = [{ condition: 'minecraft:random_chance', chance }];
	return p;
};
json(path.join(D, 'loot_table/entities/rig_diver.json'), { type: 'minecraft:entity', pools: [
	pool('minecraft:iron_nugget', 2, 5), pool('minecraft:prismarine_crystals', 1, 2, 0.5), pool('minecraft:nautilus_shell', 1, 1, 0.08),
	pool('minecraft:experience_bottle', 1, 1, 0.25)] });
json(path.join(D, 'loot_table/entities/rig_mutant.json'), { type: 'minecraft:entity', pools: [
	pool('minecraft:prismarine_shard', 1, 3), pool('minecraft:glow_ink_sac', 1, 1, 0.3), pool('minecraft:pufferfish', 1, 1, 0.1)] });
json(path.join(D, 'loot_table/entities/doctor_benthos.json'), { type: 'minecraft:entity', pools: [
	pool('projecthero:abyssal_harpoon', 1, 1), pool('projecthero:celestial_core', 2, 3), pool('projecthero:vibranium_shard', 3, 5),
	pool('minecraft:experience_bottle', 8, 12), pool('minecraft:golden_apple', 2, 2), pool('minecraft:heart_of_the_sea', 1, 1, 0.5),
	pool('minecraft:nautilus_shell', 2, 4)] });

// ================================================================ worldgen + tags (merged, never overwritten)
json(path.join(D, 'worldgen/structure/abyssal_rig.json'), { type: 'projecthero:abyssal_rig', biomes: '#projecthero:abyssal_rig_biomes',
	step: 'top_layer_modification', terrain_adaptation: 'none', spawn_overrides: {} });
json(path.join(D, 'worldgen/structure_set/abyssal_rig.json'), { structures: [{ structure: 'projecthero:abyssal_rig', weight: 1 }],
	placement: { type: 'minecraft:random_spread', salt: 1871803, spacing: 200, separation: 80,
		exclusion_zone: { other_set: 'minecraft:ocean_monuments', chunk_count: 5 } } });
json(path.join(D, 'tags/worldgen/biome/abyssal_rig_biomes.json'), { replace: false, values: ['minecraft:deep_ocean', 'minecraft:deep_cold_ocean',
	'minecraft:deep_lukewarm_ocean', 'minecraft:deep_frozen_ocean'] });
function mergeTag(p, id) {
	let o = { replace: false, values: [] };
	if (fs.existsSync(p)) o = JSON.parse(fs.readFileSync(p, 'utf8'));
	if (!o.values.includes(id)) o.values.push(id);
	json(p, o);
}
mergeTag(path.join(D, 'tags/worldgen/structure/locator/tier4.json'), 'projecthero:abyssal_rig');
mergeTag(path.join(D, 'tags/worldgen/structure/underwater_dungeons.json'), 'projecthero:abyssal_rig');
// the rig's divers, specimens and Doctor Benthos breathe water (1.21's canBreatheUnderwater is this tag)
for (const id of ['projecthero:rig_diver', 'projecthero:rig_mutant', 'projecthero:doctor_benthos']) {
	mergeTag(path.join(ROOT, 'src/main/resources/data/minecraft/tags/entity_type/can_breathe_under_water.json'), id);
}
console.log('abyssal rig assets written');
