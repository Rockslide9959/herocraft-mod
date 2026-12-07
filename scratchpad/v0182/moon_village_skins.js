// v0.18.2: the Moonfolk's skins (64x64, slim arms): textures/entity/moonfolk/<job>_<m|f><look>.png + _glow, and the eyelids.
// node scratchpad/v0182/moon_village_skins.js
'use strict';
const { hash, hex, mix, img, set, save, GLOW } = require('./moon_village_paint.js');

const PARTS = { head: [[0, 0], [32, 0], [8, 8, 8]], body: [[16, 16], [16, 32], [8, 12, 4]], arm_r: [[40, 16], [40, 32], [3, 12, 4]], arm_l: [[32, 48], [48, 48], [3, 12, 4]], leg_r: [[0, 16], [0, 32], [4, 12, 4]], leg_l: [[16, 48], [0, 48], [4, 12, 4]] };
const faces = (w, h, d) => ({ up: [d, 0, w, d], down: [d + w, 0, w, d], right: [0, d, d, h], front: [d, d, w, h], left: [d + w, d, d, h], back: [2 * d + w, d, w, h] });
const DARK = hex('#1B1C3C'), WARM = hex('#FFF3DC');
/** A colour lit to t (0 deep shadow .. 1 lit), shadows turning blue and lights warm. */
const lit = (c, t) => t < 0.5 ? mix(c, DARK, (0.5 - t) * 1.05) : mix(c, WARM, (t - 0.5) * 0.75);

function paint(name, f) {
  const tex = img(64), glow = img(64);
  for (const [part, [uv, outer, [w, h, d]]] of Object.entries(PARTS)) for (const layer of [0, 1]) {
    const [U, V] = layer ? outer : uv;
    let ring = 0;
    for (const [face, [du, dv, fw, fh]] of Object.entries(faces(w, h, d))) {
      for (let y = 0; y < fh; y++) for (let x = 0; x < fw; x++) {
        // r: how far round the part the pixel is (right, front, left, back), so cloth folds run on round the corners
        const r = face === 'right' ? x : face === 'front' ? d + x : face === 'left' ? d + w + x : face === 'back' ? 2 * d + w + x : 0;
        const c = { part: part.split('_')[0], side: part.endsWith('_l') ? 1 : part.endsWith('_r') ? -1 : 0, layer, face, x, y, w: fw, h: fh, r, around: 2 * (w + d), flat: face === 'up' || face === 'down',
          // mirrored so that 0 is the outer edge on both arms / legs
          nz: hash(U + du + x, V + dv + y, 77) - 0.5 };
        const o = f(c);
        if (!o) continue;
        const [col, t = 0.5, g] = o;
        const shape = face === 'up' ? 0.12 : face === 'down' ? -0.3 : face === 'back' ? -0.04 : face === 'right' ? 0.02 : face === 'left' ? -0.08 : 0;
        const edge = !c.flat && (face === 'front' || face === 'back') && (x === 0 || x === fw - 1) ? -0.07 : 0;
        set(tex, U + du + x, V + dv + y, g ? g : lit(col, t + shape + edge + c.nz * 0.07));
        if (g) set(glow, U + du + x, V + dv + y, g);
      }
    }
  }
  save(tex, 'entity/moonfolk/' + name);
  save(glow, 'entity/moonfolk/' + name + '_glow');
}

const SKIN = ['#C9D1DE', '#BCC6D8', '#D6D6E0'].map(hex);
const C = { indigo: '#3E4A92', ochre: '#B97B30', rose: '#A25069', teal: '#2F7F82', plum: '#5D3F73', cream: '#DDD3BC', leather: '#6E5240', char: '#3A3A48', moss: '#4C7A62', sand: '#B7A685', ink: '#2A2F5A', silver: '#D9E2EE', coal: '#343546', slate: '#76819B', ash: '#9FA3B4', rust: '#93492C' };
for (const k in C) C[k] = hex(C[k]);
const glowC = hex(GLOW[3]), glowD = hex(GLOW[4]), ember = hex('#FFB45A');

// the cloth's folds: soft vertical creases that deepen towards the hem
const fold = (c, s, depth = 1) => { const a = c.r * 2.15 + s * 1.7, k = Math.sin(a) * 0.6 + Math.sin(a * 0.47 + s) * 0.4; return k * (0.05 + 0.13 * c.y / c.h) * depth; };

/**
 * One villager. job: what they wear; hair: 'long' | 'short' | 'bun' | 'braids' | 'bald' | 'crop'
 */
function folk(name, o) {
  const skin = SKIN[o.tone], hair = C[o.hairC], robe = C[o.robe], trim = C[o.trim], under = C[o.under], sash = C[o.sash || 'leather'];
  const job = o.job, f = o.female, s = o.seed;
  paint(name, c => {
    const { part, layer, face, x, y, w } = c;
    const front = face === 'front', back = face === 'back', sideF = face === 'right' || face === 'left';
    // ---------------------------------------------------------------- head
    if (part === 'head' && !layer) {
      // hairline
      const line = o.hair === 'bald' ? -1 : o.hair === 'crop' ? 1 : 1 + (hash(x, 0, s) > 0.55 ? 1 : 0);
      const toBack = face === 'right' ? 7 - x : face === 'left' ? x : 0; // 7 at the back
      if (o.hair !== 'bald') {
        if (face === 'up') return [hair, 0.5 + (Math.abs(x - 3.5) < 1 ? -0.1 : 0) + Math.sin(x * 2 + s) * 0.07];
        if (back) return [hair, 0.46 - y * 0.02 + Math.sin(x * 2.3 + s) * 0.08];
        if (sideF && (y <= line || toBack >= 3 && y < (o.hair === 'crop' ? 5 : 8) && (toBack >= 5 || y < 4))) return [hair, 0.5 - y * 0.02 + Math.sin((x + y * 0.3) * 2.1) * 0.08];
        if (front && y <= line - (x > 2 && x < 5 && f ? 1 : 0)) return [hair, 0.55 - y * 0.05 + (x % 3 ? 0.04 : -0.06)];
      }
      if (sideF && toBack === 3 && (y === 4 || y === 5)) return [skin, y === 4 ? 0.5 : 0.34]; // a small ear
      if (front) {
        const m = x < 4 ? x : 7 - x; // 0 cheek .. 3 nose
        // eyes: big and dark, 2 wide and 2-3 tall, a glint top inside, a lilac rim under
        if ((m === 1 || m === 2) && y >= 3 && y <= 5) {
          if (y === 3 && (x === 1 || x === 5)) return [hex('#8C93D8'), 0.62];
          return [y === 5 ? hex('#2C2A58') : hex('#0D0C1E'), y === 5 ? 0.5 : 0.45];
        }
        if (y === 2 && (m === 1 || m === 2)) return o.old ? [hex('#E8EDF4'), 0.6] : [skin, 0.4]; // brow
        if (m === 0 && y === 5) return [mix(skin, hex('#9A8FC0'), 0.35), 0.5]; // cheek
        if (m === 3 && y === 5) return [skin, x === 4 ? 0.36 : 0.52]; // nose
        if (y === 6 && m === 3) return [mix(skin, hex('#6B5078'), 0.6), 0.42]; // mouth
        if (o.paint && (o.paint === 1 ? m === 3 && y === 3 : o.paint === 2 ? m === 1 && y === 6 : m === 0 && y === 4)) return [mix(skin, C[o.paintC || 'indigo'], 0.55), 0.52];
        if (y === 7) return [skin, 0.34 + (m === 3 ? 0.06 : 0)];
        return [skin, 0.6 - y * 0.025 - (m === 0 ? 0.08 : 0)];
      }
      if (face === 'down') return [skin, 0.4];
      return [skin, face === 'up' ? 0.62 : 0.5 - y * 0.025];
    }
    if (part === 'head') {
      const toBack = face === 'right' ? 7 - x : face === 'left' ? x : 0;
      const wrapAt = y === 1 && !c.flat;
      if (job === 'elder') { // a circlet with a crystal, long hair over the shoulders, a beard
        if (wrapAt) return front && (x === 3 || x === 4) ? [trim, 0.5, x === 3 ? glowD : glowC] : [C.silver, (x + y) % 2 ? 0.62 : 0.4];
        if (front && y === 0 && (x === 3 || x === 4)) return [trim, 0.5, glowC];
        if (!f && front && (y === 7 || y === 6 && x > 0 && x < 7 && x !== 3 && x !== 4)) return [hair, 0.62 - (x % 2) * 0.14];
        if (!f && sideF && toBack < 3 && y >= 6) return [hair, 0.5 - (x % 2) * 0.1];
        if (back || sideF && toBack >= 4) return y >= 2 ? [hair, 0.52 - y * 0.02 + Math.sin(x * 2.6) * 0.1] : null;
        return null;
      }
      if (job === 'miner') { // a leather band with a crystal lamp, goggles pushed up on some
        if (!c.flat && (y === 1 || y === 2 && !front)) return front && x >= 3 && x <= 4 ? [trim, 0.5, glowD] : [C.leather, y === 1 ? 0.56 : 0.38];
        if (front && y === 2 && x >= 2 && x <= 5) return x === 3 || x === 4 ? [trim, 0.5, glowC] : [hex('#9AA2AE'), 0.4];
        if (front && y === 0 && x >= 2 && x <= 5) return [hex('#9AA2AE'), 0.62];
        if (face === 'up' && o.look === 1) return [C.leather, 0.5 + ((x + y) % 5 === 0 ? -0.14 : 0)];
        if (!c.flat && y === 0 && o.look === 1) return [C.leather, 0.58];
        return null;
      }
      if (job === 'farmer') { // a wide mushroom-cap hat: the crown on top, a deep band, glowing spots
        const spot = hash(x * 3 + c.r, y * 5, s) > 0.86;
        if (face === 'up') return [C.rust, 0.6 - Math.hypot(x - 3.5, y - 3.5) * 0.035, spot ? glowC : null];
        if (!c.flat && y <= 1) return [C.rust, y ? 0.36 : 0.52, y === 0 && spot ? glowC : null];
        if (!c.flat && y === 2 && !front) return [C.cream, 0.4 + (x % 2) * 0.1];
      }
      if (job === 'smith' && !c.flat && (y === 1 || y === 2 && back)) return [C.rust, y === 2 ? 0.4 : 0.52 - (x % 3 === 0 ? 0.1 : 0)]; // a knotted headband
      if (job === 'air_keeper') { // a leaf crown with blooms
        if (!c.flat && y <= 1) { const b = (c.r + (s % 3)) % 7; if (b === 2 && y === 1) return [C.teal, 0.5, glowD]; if ((b === 1 || b === 3) && y === 1 || b === 2 && y === 0) return [C.teal, 0.5, glowC]; return (c.r + y) % 2 ? [C.moss, 0.6 - y * 0.16] : y ? [C.moss, 0.36] : null; }
      }
      // long hair over the base
      if (o.hair === 'long' && (back || sideF && toBack >= 5) && y >= 2) return [hair, 0.54 - y * 0.018 + Math.sin(x * 2.4 + s) * 0.1];
      if (o.hair === 'braids' && sideF && toBack >= 2 && toBack <= 3 && y >= 4) return [hair, (y + toBack) % 2 ? 0.6 : 0.36];
      if (o.hair === 'bun' && (face === 'up' && Math.hypot(x - 3.5, y - 2) < 2.5 || back && y <= 2 && x >= 2 && x <= 5)) return [hair, 0.6 - (x % 2) * 0.1];
      if (o.hair === 'hood' && (!front && face !== 'down' || front && (y === 0 || x === 0 || x === 7))) return [robe, 0.5 + fold(c, s, 0.8) - (front ? 0.06 : 0) - y * 0.01];
      return null;
    }
    // ---------------------------------------------------------------- body
    const zig = (c.r + (y % 2)) % 4 < 2, weaveT = (c.r + y) % 2 ? 0.03 : -0.02;
    if (part === 'body' && !layer) {
      if (face === 'up') return [skin, 0.5];
      if (face === 'down') return [robe, 0.35];
      if (front) { // a wrapped robe: the collar crosses over, the under-cloth shows in the V
        const m = x - 3.5, v = 2.6 - y * 0.75;
        if (Math.abs(m) < v - 0.8) return y === 0 ? [skin, 0.44] : [under, 0.52];
        if (Math.abs(m) < v + 0.4 || y >= 3 && y < 8 && Math.abs(m - (y - 3) * 0.55) < 0.75) return [trim, zig ? 0.62 : 0.44];
      }
      if (y === 8 || y === 9) return [sash, y === 8 ? 0.6 : 0.4];
      if (f && front && y === 4) return [robe, 0.6 + weaveT];
      return [robe, 0.55 - y * 0.012 + fold(c, s) + weaveT - (y === 10 ? 0.1 : 0)];
    }
    if (part === 'body') {
      if (c.flat) return null;
      if (job === 'elder') { // a heavy mantle with a rune border, the hair and beard falling over it
        if (!f && front && y <= 6 - Math.abs(x - 3.5) * 1.1) return [hair, 0.64 - (x % 2) * 0.16 - y * 0.02];
        if (f && front && (x === 1 || x === 6) && y < 8) return [hair, y % 2 ? 0.62 : 0.4];
        if (back && y < 5 && x > 0 && x < 7) return [hair, 0.5 + Math.sin(x * 2.6) * 0.1];
        if (y <= 4) return y === 4 ? [C.ochre, zig ? 0.7 : 0.45] : y === 3 && c.r % 4 === 1 ? [trim, 0.5, glowC] : [C.ink, 0.52 - y * 0.03 + fold(c, s)];
        if (front && x >= 3 && x <= 4 && y >= 10) return [C.ochre, zig ? 0.66 : 0.42];
        return null;
      }
      if (job === 'miner') { // rope over the shoulder, pouches
        if ((front || back) && Math.abs((back ? 7 - x : x) - (7 - y * 0.8)) < 0.9) return [C.sand, (x + y) % 2 ? 0.62 : 0.36];
        if (y >= 9 && y <= 11 && (front && (x <= 1 || x >= 6) || sideF && x > 0 && x < 3)) return [C.leather, y === 9 ? 0.62 : 0.42];
        return null;
      }
      if (job === 'smith') { // a scorched leather apron, sparks of crystal in the buckles
        if (front && x >= 1 && x <= 6 && y >= 2) return (x === 1 || x === 6) && y === 2 ? [C.char, 0.5, ember] : [C.char, 0.52 - y * 0.014 + (hash(x, y, s) > 0.85 ? -0.12 : 0) + (x === 1 || x === 6 || y === 11 ? 0.12 : 0)];
        if (back && (Math.abs(x - y) < 0.8 || Math.abs(7 - x - y) < 0.8 || y === 8)) return [C.char, 0.5];
        if (front && y < 2 && (x === 1 || x === 6)) return [C.char, 0.55];
        return null;
      }
      if (job === 'air_keeper') { // a collar of leaves, a flask of air at the belt
        if (y <= 2 - ((c.r * 3 + s) % 3 === 0 ? 1 : 0)) return [C.moss, (c.r + y) % 2 ? 0.66 - y * 0.08 : 0.42];
        if (front && x >= 5 && x <= 6 && y >= 8 && y <= 11) return y === 8 ? [C.leather, 0.5] : [C.teal, 0.5, x === 5 ? glowD : glowC];
        return null;
      }
      if (job === 'farmer') { // a cream apron with a pocket of caps
        if (front && x >= 1 && x <= 6 && y >= 4) return y === 7 && x >= 2 && x <= 5 ? [C.teal, 0.5, x % 2 ? glowC : hex(GLOW[2])] : [C.cream, (y === 8 && x >= 2 && x <= 5 ? 0.4 : 0.56) - (y - 4) * 0.014 + (x % 3 === 0 ? -0.06 : 0)];
        if (y === 8 && !front) return [C.cream, 0.45];
        return null;
      }
      // the others: a shawl on some, beads on some
      if (o.look % 2 === 0 && y <= 3 - (front && (x === 3 || x === 4) ? 2 : 0)) return y === 3 ? [C.cream, zig ? 0.62 : 0.4] : [C[o.shawl], 0.54 - y * 0.03 + fold(c, s, 1.2)];
      if (o.look % 2 === 1 && front && Math.abs(y - (2 + (1 - ((x - 3.5) / 3.5) ** 2) * 2.4)) < 0.6) return x === 3 || x === 4 ? [C.teal, 0.5, glowC] : [C.cream, x % 2 ? 0.66 : 0.4];
      return null;
    }
    // ---------------------------------------------------------------- arms
    if (part === 'arm' && !layer) {
      const bare = job === 'smith' ? y >= 3 : y >= 9;
      if (face === 'down') return [skin, 0.5];
      if (face === 'up') return [robe, 0.55];
      if (y >= 10) return job === 'miner' || job === 'smith' ? [C.leather, y === 10 ? 0.58 : 0.42] : [skin, y === 11 ? 0.42 : 0.54];
      if (job === 'smith' && (y === 8 || y === 9)) return [C.leather, y === 8 ? 0.62 : 0.4];
      if (bare) return [skin, 0.54 - (y - 3) * 0.012];
      return [robe, 0.54 - y * 0.008 + fold(c, s) + weaveT];
    }
    if (part === 'arm') {
      if (c.flat) return face === 'up' && job === 'elder' ? [C.ink, 0.55] : null;
      if (job === 'elder' && y <= 3) return y === 3 ? [C.ochre, zig ? 0.7 : 0.45] : [C.ink, 0.54 - y * 0.03 + fold(c, s)];
      if (job === 'smith') return y <= 2 ? [robe, 0.54 - y * 0.05] : null;
      if (job === 'miner') return y === 8 || y === 9 ? [C.sand, (c.r + y) % 2 ? 0.6 : 0.4] : null;
      // wide sleeves, trimmed
      if (y >= 5 && y <= 9) return y === 9 ? [trim, zig ? 0.66 : 0.42] : y === 8 ? [trim, 0.42] : [robe, 0.55 - (y - 5) * 0.02 + fold(c, s, 1.4) + weaveT];
      return null;
    }
    // ---------------------------------------------------------------- legs: the skirt of the robe, wrapped shins, sandals
    const hem = job === 'miner' || job === 'smith' ? 5 : 9;
    if (!layer) {
      if (face === 'down') return [C.leather, 0.4];
      if (face === 'up') return [robe, 0.3];
      if (y === 11) return [C.leather, 0.5];
      if (y === 10) return (c.r + 1) % 3 === 0 ? [C.leather, 0.45] : [skin, 0.46];
      if (y > hem) return [under, (y + (c.r >> 1)) % 2 ? 0.52 : 0.38];
      return [robe, 0.5 - y * 0.012 + fold({ ...c, y: y + 6, h: 16 }, s + c.side)];
    }
    if (c.flat || y > hem) return null;
    const inner = c.side > 0 ? face === 'right' : face === 'left';
    if (inner) return null;
    if (y === hem) return [trim, zig ? 0.66 : 0.42];
    if (y === hem - 1) return [trim, 0.4];
    if (job === 'elder' && front && (c.side > 0 ? x === 0 : x === 3)) return [C.ochre, zig ? 0.66 : 0.42];
    if ((job === 'smith' || job === 'farmer') && front && y < 4) return [job === 'smith' ? C.char : C.cream, 0.46 - y * 0.03];
    return [robe, 0.53 - y * 0.014 + fold({ ...c, y: y + 6, h: 16 }, s + c.side, 1.2) + weaveT];
  });
}

const J = {
  elder: [['indigo', 'cream', 'cream', 'silver', 'long'], ['plum', 'ochre', 'cream', 'silver', 'long']],
  miner: [['ochre', 'rust', 'sand', 'slate', 'crop'], ['slate', 'ochre', 'cream', 'coal', 'short']],
  air_keeper: [['teal', 'cream', 'cream', 'silver', 'short'], ['moss', 'ochre', 'sand', 'slate', 'long']],
  farmer: [['rose', 'cream', 'cream', 'ash', 'short'], ['sand', 'rose', 'cream', 'coal', 'short']],
  smith: [['rust', 'ochre', 'sand', 'coal', 'crop'], ['char', 'rust', 'slate', 'silver', 'crop']],
  folk: [['indigo', 'ochre', 'cream', 'silver', 'short'], ['rose', 'cream', 'sand', 'coal', 'long'], ['teal', 'rose', 'cream', 'slate', 'short'], ['plum', 'ochre', 'cream', 'ash', 'hood']],
};
let seed = 5;
for (const [job, looks] of Object.entries(J)) looks.forEach(([robe, trim, under, hairC, hair], look) => ['m', 'f'].forEach((sex, k) => {
  seed += 7;
  const fem = sex === 'f';
  folk(`${job}_${sex}${look}`, { job, look, female: fem, seed, tone: (look + k) % 3, robe, trim, under, hairC: fem && job === 'folk' && look === 0 ? 'slate' : hairC, shawl: ['rose', 'ochre', 'ochre', 'teal'][look],
    hair: fem ? (hair === 'crop' ? 'bun' : hair === 'short' ? (look ? 'long' : 'braids') : hair) : job === 'folk' && look === 1 ? 'crop' : hair, old: job === 'elder', paint: (seed >> 1) % 4, paintC: ['indigo', 'rust', 'teal'][seed % 3] });
}));
// the eyelids: closed eyes over any of the three tones (skin t matches (look + sex) % 3)
SKIN.forEach((skin, t) => { const m = img(64); for (const x of [1, 2, 5, 6]) for (const y of [3, 4, 5]) set(m, 8 + x, 8 + y, y === 5 ? lit(skin, 0.18) : lit(skin, 0.5 - (y - 3) * 0.05)); save(m, 'entity/moonfolk/lids_' + t); });
