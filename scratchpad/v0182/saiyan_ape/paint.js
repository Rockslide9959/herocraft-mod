// v0.18.2 Great Ape painter: ramps of flat pixel colours (no gradients), fur in staggered clumps that end in points.
'use strict';
const L = require('./lib.js');
const h = (a, b, c = 0) => L.hash3(Math.round(a * 7.13 + 1000), Math.round(b * 5.7 + 1000), Math.round(c * 3.3 + 1000));
const hex = s => s.split(' ').map(x => [0, 2, 4].map(i => parseInt(x.substr(i, 2), 16)));
const PAL = {
	brown: { fur: hex('1b100d 2a1812 3c2319 533122 6c432c 875738 a37049'), belly: hex('3a251b 553625 704a31 8b6041 a67852 be9268'),
		skin: hex('2b1813 47291e 65402e 825740 9d7052 b68a68'), nail: [42, 32, 28], eye: hex('5a0606 c8140c ff3a1e ffb08a') },
	gold: { fur: hex('6b3606 925008 b96f0c dc9516 f3b92c ffd957 fff0a0'), belly: hex('9a5c10 c08020 dca338 f0c154 fbd97c fff0b4'),
		skin: hex('3f2110 633619 875026 a86c38 c58a50 dca870'), nail: [70, 42, 20], eye: hex('6a0606 d8140c ff4020 ffc09a') },
};
const PLATE = hex('6f6a62 98928a bdb7ab d9d4c7 eeeade fbf9f0'), OCHRE = hex('54330f 7c4d17 a56c22 c88c34 e0aa50 f2c878');
const TOOTH = hex('8c7650 c2ad80 e6d8b0 f8f0d6'), GUM = hex('2a0708 4a0f10 701a1a 96302a');
const pick = (ramp, v) => ramp[Math.max(0, Math.min(ramp.length - 1, Math.floor(v * ramp.length)))];

function shader(pal) {
	const P = PAL[pal], gold = pal === 'gold';
	// perimeter coordinate so clumps run round the corners
	const around = (c, f, p) => {
		const w = c.to[0] - c.from[0], d = c.to[2] - c.from[2];
		return f === 'north' ? p[0] - c.from[0] : f === 'east' ? w + p[2] - c.from[2] : f === 'south' ? w + d + c.to[0] - p[0] : f === 'west' ? 2 * w + d + c.to[2] - p[2] : p[0] + 40;
	};
	// 0..1 brightness of a fur pixel at strand coords (u across, v down)
	const fur = (u, v, seed, cw = 5, ch = 9) => {
		const col = Math.floor(u / cw), shift = Math.floor(h(col, seed, 3) * ch);
		const vv = v + shift, row = Math.floor(vv / ch);
		let cu = u - col * cw, cv = vv - row * ch;
		const tip = Math.abs(cu - cw / 2 + 0.01) / (cw / 2); // 0 middle .. 1 edge
		const len = ch - 3 * tip, k = h(col, row, seed);
		if (cv > len) return 0.2;                                 // between two points: the shadow of the row below
		const q = cv / len;
		return 0.3 + (q < 0.25 ? -0.04 : q < 0.6 ? 0.08 : q < 0.85 ? 0.2 : 0.32) - (tip > 0.7 ? 0.1 : 0) + 0.16 * (k - 0.5) + (h(Math.floor(u), row, seed + 5) > 0.7 ? -0.09 : 0);
	};
	return (c, f, s, t, p, I) => {
		const seed = c.seed * 11 + c.from[1] * 3 + Math.abs(c.from[0]) + c.from[2], m = c.paint;
		const u = Math.floor(around(c, f, p)), v = I.j, side = f !== 'up' && f !== 'down';
		const face = f === 'up' ? 0.1 : f === 'down' ? -0.24 : 0;
		const edge = Math.min(I.i, I.w - 1 - I.i), n = h(p[0] * 3, p[1] * 3, p[2] * 3 + c.seed);
		const pickF = v => pick(P.fur, gold ? 0.56 + (v - 0.5) * 0.72 : v);
		const G = (col, val) => gold && val > 0.6 ? [col, 255, col.map(q => q * 0.42)] : [col];
		switch (m) {
			case 'fur': case 'skull': case 'tail': case 'jawfur': {
				let val = m === 'tail' && side ? fur(v + c.seed * 5, p[2] * 1 + 60, c.seed, 3, 5) : fur(u, v, seed) ;
				val += face + (L.fbm(p[0] * 0.07 + 9, p[1] * 0.07, p[2] * 0.07) - 0.5) * 0.22 + (gold ? 0.07 : 0.04);
				if (m === 'skull' && f === 'north') val -= 0.12;
				return G(pickF(val), val);
			}
			case 'shag': {
				if (f === 'down') return [[0, 0, 0], 0];
				if (f === 'up') { const val = fur(u, v, seed) + 0.1; return G(pickF(val), val); }
				const cw = 4, col = Math.floor(u / cw), cu = Math.abs(u - col * cw - 1.5) / 2;
				const reach = I.h * (0.66 + 0.34 * h(col, seed, 9)) - cu * 4.2;
				if (v > reach) return [[0, 0, 0], 0];
				const val = fur(u, v, seed) + (v > reach - 2 ? 0.14 : 0) + (v < 2 ? 0.05 : 0);
				return G(pickF(val), val);
			}
			case 'spike': case 'spike_tip': {
				const val = (m === 'spike' ? 0.5 : 0.72) + (side ? (edge === 0 ? -0.16 : 0.06) : 0.05) + (side ? (f === 'north' || f === 'east' ? 0.05 : -0.08) : 0) + (1 - t) * 0.1;
				return G(pickF(val), val);
			}
			case 'lock': case 'lock_tip': {
				const val = (m === 'lock' ? 0.36 : 0.56) + (side ? (edge === 0 ? -0.12 : 0.04) : 0.05) + (I.i % 2 ? 0.07 : 0) + (side && m === 'lock_tip' ? 0.1 * (1 - t) : 0);
				return G(pickF(val), val);
			}
			case 'belly': case 'pec': {
				if (m === 'belly' && f !== 'north') { const val = fur(u, v, seed) + face; return G(pickF(val), val); }
				let val = fur(u, v, seed, 3, 5) * 0.7 + 0.22 + face;
				if (m === 'pec') val += (t < 0.25 ? 0.12 : t > 0.82 ? -0.26 : 0);
				else val += (Math.abs(p[0]) < 1 ? -0.14 : 0) + (v % 6 === 5 ? -0.14 : 0);
				return G(pick(P.belly, val), val * 0.8);
			}
			case 'brow': {
				if (f === 'north' && t > 0.6) return [pick(P.skin, 0.16 + 0.12 * n)];
				const val = fur(u, v, seed, 3, 4) + face + 0.06; return G(pickF(val), val);
			}
			case 'eyes': {
				if (f !== 'north') return [P.skin[0]];
				const x = Math.floor(Math.abs(p[0])), y = I.j; // 20 x 7 plate; no pupils: a burning red wedge, higher at the outside
				const top = x >= 7 ? 1 : x >= 5 ? 2 : 3, bot = x >= 8 ? 3 : 5;
				if (x >= 4 && x <= 8 && y >= top && y <= bot) {
					const e = x === 6 && y === 3 ? P.eye[3] : y === top || x === 8 ? P.eye[1] : P.eye[2];
					return [e, 255, e];
				}
				return [pick(P.skin, y === 6 && x >= 4 ? 0.36 : 0.04 + n * 0.12)];
			}
			case 'snout': {
				let val = 0.56 + (n - 0.5) * 0.14 + face * 0.8;
				if (f === 'up') val = 0.66 - (Math.abs(p[0]) > 3 ? 0.25 : 0) + (I.j % 3 === 2 && Math.abs(p[0]) > 1 ? -0.2 : 0); // wrinkles
				else if (side) val += (I.i % 3 === 0 && t < 0.6 ? -0.2 : 0) - t * 0.12;
				return [pick(P.skin, val)];
			}
			case 'cheekbone': return [pick(P.skin, 0.44 + face + (n - 0.5) * 0.16 + (f === 'up' ? 0.1 : 0))];
			case 'muzzle': {
				let val = 0.66 - t * 0.22 + (n - 0.5) * 0.12 + (f === 'up' ? 0.08 : 0);
				if (f === 'down') return [GUM[1]];
				if (side && I.j === I.h - 1) return [pick(P.skin, 0.1)];
				if (f === 'north' && Math.abs(p[0]) < 1) val -= 0.25;
				if (side && n > 0.84) val -= 0.22; // whisker dots
				return [pick(P.skin, val)];
			}
			case 'nose': {
				if (f === 'north') { const x = Math.floor(Math.abs(p[0])); if ((x === 1 || x === 2) && I.j >= 1 && I.j <= 2) return [[14, 6, 6]]; }
				return [pick(P.skin, (f === 'up' ? 0.34 : 0.22) + n * 0.1)];
			}
			case 'ear': case 'ear_tip': {
				if (f === 'north' && edge > 0 && I.j > 0 && (m === 'ear' ? I.j < I.h : true)) return [pick(P.skin, 0.3 + n * 0.16 + (m === 'ear' ? 0 : 0.15))];
				return [pick(m === 'ear' ? P.fur : P.skin, 0.5 + (n - 0.5) * 0.2)];
			}
			case 'gum': return [GUM[1 + (n > 0.5 ? 1 : 0)]];
			case 'tongue': return [f === 'up' ? (Math.abs(p[0]) < 1 ? GUM[2] : GUM[3]) : GUM[1]];
			case 'jaw': return [f === 'up' ? GUM[0] : pick(P.skin, 0.5 - (side ? t * 0.25 : 0.2) + (n - 0.5) * 0.14)];
			case 'fang': case 'fang_low': case 'teeth': {
				if (m === 'teeth' && side && (f === 'north' || f === 'south' ? I.i : I.i) % 2 === 1 && I.w > 2) return [TOOTH[1]];
				const root = m === 'fang' ? 1 - t : t;
				return [pick(TOOTH, 0.95 - root * 0.6)];
			}
			case 'hand': case 'foot': {
				const back = m === 'hand' ? (f === 'east' || f === 'west') : f === 'up';
				if (m === 'hand' && side && I.j < 2 + h(u, 4, seed) * 4) { const val = 0.45 + n * 0.2; return G(pickF(val), val); }
				if (m === 'foot' && f === 'up' && p[2] > -4 + h(p[0], 2, seed) * 4) { const val = 0.4 + n * 0.25; return G(pickF(val), val); }
				return [pick(P.skin, (back ? 0.52 : 0.38) + (n - 0.5) * 0.18 + face * 0.6 - (side ? t * 0.1 : 0))];
			}
			case 'finger': case 'fingertip': case 'toe': {
				if (m === 'toe' && f === 'north' && I.j <= 1 || m === 'fingertip' && f !== 'up' && f !== 'down' && I.j === I.h - 1 && (f === 'east' || f === 'west')) return [P.nail];
				const knuckle = m === 'finger' && side && (I.j === 0 || I.j === 3);
				return [pick(P.skin, (knuckle ? 0.72 : 0.48) + (n - 0.5) * 0.14 + face * 0.6 - (side ? t * 0.14 : 0))];
			}
			// ---- armour
			case 'plate': {
				const bord = I.ePx < 1, wear = L.fbm(p[0] * 0.21 + 3, p[1] * 0.21, p[2] * 0.21 + 8);
				let val = 0.94 - (side ? t * 0.22 : 0) + (bord ? -0.28 : 0) + (wear < 0.34 ? -0.15 : 0);
				if (c.tag === 'front' && f === 'north' && I.h > 8) {
					if (Math.abs(p[0]) < 1) val -= 0.34;                     // the centre seam
					const a = Math.abs(p[0]) - 1; if (I.j === I.h - 3 + Math.round(a / 9) * -1) val -= 0.24; // pec line
				}
				if (c.tag === 'back' && f === 'south' && Math.abs(p[0]) < 1) val -= 0.3;
				return [pick(PLATE, val)];
			}
			case 'rib': case 'pad': case 'strap': case 'belt': case 'flap': {
				let val = 0.72 - (side ? t * 0.16 : 0) + (I.ePx < 1 ? -0.22 : 0) + face * 0.6;
				if (m === 'rib' && side) val += [0.14, 0, -0.3][I.j % 3];
				if (m === 'pad' && f === 'up') val = I.j < 2 || I.j > I.h - 3 ? 0.46 : I.j < 4 ? 0.92 : I.j > I.h - 6 ? 0.62 : 0.78; // a moulded shell: rim, lit front edge, smooth middle
				if (m === 'flap' && (f === 'north' || f === 'south' || f === 'east' || f === 'west') && I.w > 3) val += I.j % 5 === 4 ? -0.28 : I.j % 5 === 0 ? 0.1 : 0;
				if (m === 'belt') return [pick(PLATE, val + 0.04)];
				return [pick(OCHRE, val)];
			}
			default: return [[255, 0, 255]];
		}
	};
}
module.exports = { shader };
