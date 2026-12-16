// v0.18.7 Coral Temple of the Tide: every asset and data file -- block / item textures, the cultist + priestess skins
// (detailed 64x64 player skins painted part by part), the Coral Guardian recolour, blockstates, models, loot tables,
// the structure + set + biome tag, the locator / underwater_dungeons tags.
//   node scratchpad/coral_temple_v0187/gen_coral_temple.js <vanilla-assets-dir>
// <vanilla-assets-dir> holds assets/minecraft/textures/... extracted from the 1.21.1 client jar (guardian.png, prismarine, sea lantern).
const fs = require('fs');
const path = require('path');
const png = require('../pnglib.js');

const V = process.argv[2];
if (!V) throw new Error('usage: gen_coral_temple.js <vanilla-assets-dir>');
const R = path.join(__dirname, '..', '..', 'src', 'main', 'resources');
const A = path.join(R, 'assets', 'projecthero');
const D = path.join(R, 'data', 'projecthero');

const hash = (x, y, s) => { let h = (x * 374761393 + y * 668265263 + s * 2246822519) >>> 0; h = Math.imul(h ^ (h >>> 13), 1274126177) >>> 0; return ((h ^ (h >>> 16)) >>> 0) / 4294967295; };
const clamp = v => Math.max(0, Math.min(255, Math.round(v)));
const shade = (c, f) => [clamp(c[0] * f), clamp(c[1] * f), clamp(c[2] * f)];
const mix = (a, b, t) => a.map((v, i) => clamp(v + (b[i] - v) * t));
const noisy = (c, x, y, s, amt = 14) => { const n = (hash(x, y, s) - 0.5) * amt; return c.map(v => clamp(v + n)); };

function canvas(w, h, px) {
  px = px || Buffer.alloc(w * h * 4);
  const c = {
    w, h, px,
    set(x, y, col, a) { x = Math.round(x); y = Math.round(y); if (x < 0 || y < 0 || x >= w || y >= h) return; const i = (y * w + x) * 4; px[i] = clamp(col[0]); px[i + 1] = clamp(col[1]); px[i + 2] = clamp(col[2]); px[i + 3] = a === undefined ? (col[3] === undefined ? 255 : col[3]) : a; },
    get(x, y) { const i = (y * w + x) * 4; return [px[i], px[i + 1], px[i + 2], px[i + 3]]; },
    clear(x, y) { const i = (y * w + x) * 4; px[i] = px[i + 1] = px[i + 2] = px[i + 3] = 0; },
    write(p) { fs.mkdirSync(path.dirname(p), { recursive: true }); png.write(p, w, h, px); },
  };
  return c;
}
const load = rel => { const im = png.read(path.join(V, 'assets/minecraft/textures', rel)); return canvas(im.W, im.H, Buffer.from(im.px)); };
/** First 16x16 frame of a (possibly animated) vanilla block texture. */
const frame = rel => { const src = load(rel); const c = canvas(16, 16); for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) c.set(x, y, src.get(x, y)); return c; };
const write = (p, s) => { fs.mkdirSync(path.dirname(p), { recursive: true }); fs.writeFileSync(p, s); };
const json = (p, o) => write(p, JSON.stringify(o, null, 2) + '\n');
const BTEX = n => path.join(A, 'textures/block', n + '.png');

// ---------------------------------------------------------------- palette
const TEAL = [36, 168, 160], TEAL_D = [18, 92, 96], TEAL_L = [110, 222, 206], AQUA = [120, 255, 236];
const CORAL = [236, 96, 92], CORAL_L = [255, 150, 130], GOLD = [222, 182, 74], GOLD_D = [150, 112, 40];
const NAVY = [24, 48, 70], PEARL = [236, 244, 240], INK = [12, 22, 30];

// ---------------------------------------------------------------- block textures
{ // Tide Engine: dark prismarine with a glowing wave-rune ring
  const c = frame('block/dark_prismarine.png');
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const d = Math.hypot(x - 7.5, y - 7.5);
    if (d > 4.6 && d < 6.0) c.set(x, y, mix(AQUA, TEAL, (d - 4.6) / 1.4));
    if (d < 2.2) c.set(x, y, mix(PEARL, AQUA, d / 2.2));
  }
  for (let x = 4; x <= 11; x++) { const y = Math.round(7.5 + Math.sin((x - 4) / 7 * Math.PI * 2) * 1.6); c.set(x, y, AQUA); } // the wave
  c.write(BTEX('tide_engine'));
}
{ // Tide Gate: dark frame, teal bars, bubbles
  const c = frame('block/dark_prismarine.png');
  for (let y = 1; y < 15; y++) for (let x = 1; x < 15; x++) c.set(x, y, noisy(INK, x, y, 3, 8));
  for (const bx of [2, 5, 10, 13]) for (let y = 1; y < 15; y++) { c.set(bx, y, noisy(TEAL, bx, y, 4, 20)); c.set(bx + 1, y, shade(TEAL, 0.65)); }
  for (const by of [3, 12]) for (let x = 1; x < 15; x++) c.set(x, by, shade(TEAL_L, 0.9));
  for (const [x, y] of [[7, 5], [8, 8], [7, 10], [8, 2]]) c.set(x, y, [170, 240, 255]);
  c.write(BTEX('tide_gate'));
}
function wheel(turned) {
  const c = frame('block/prismarine_bricks.png');
  const rot = turned ? Math.PI / 8 : 0;
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const dx = x - 7.5, dy = y - 7.5, d = Math.hypot(dx, dy);
    if (d > 4.7 && d < 6.3) c.set(x, y, noisy(d > 5.6 ? GOLD_D : GOLD, x, y, 5, 18));
    if (d < 1.8) c.set(x, y, turned ? mix(AQUA, PEARL, d / 1.8) : GOLD_D);
  }
  for (let k = 0; k < 8; k++) {
    const a = rot + k * Math.PI / 4;
    for (let r = 1.6; r < 7.6; r += 0.4) { const x = 7.5 + Math.cos(a) * r, y = 7.5 + Math.sin(a) * r; c.set(x, y, r > 6.2 ? GOLD_D : GOLD); }
  }
  return c;
}
wheel(false).write(BTEX('tide_wheel'));
wheel(true).write(BTEX('tide_wheel_turned'));
{ // Spike Coral (cross): red branches with pale tips, transparent
  const c = canvas(16, 16);
  const branch = (x0, y0, x1, y1, w) => { const n = 24; for (let i = 0; i <= n; i++) { const t = i / n; const x = x0 + (x1 - x0) * t, y = y0 + (y1 - y0) * t; const col = t > 0.82 ? [255, 228, 214] : mix(shade(CORAL, 0.7), CORAL_L, t); for (let k = 0; k < w; k++) c.set(x + k, y, col); } };
  branch(7, 15, 7, 1, 2); branch(7, 10, 2, 3, 1); branch(8, 9, 14, 2, 1); branch(7, 13, 3, 8, 1); branch(8, 12, 13, 7, 1); branch(4, 6, 1, 4, 1); branch(12, 5, 15, 4, 1);
  c.write(BTEX('spike_coral'));
}
{ // Urchin Trap front: a black-purple urchin on dark prismarine
  const c = frame('block/dark_prismarine.png');
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) { const d = Math.hypot(x - 7.5, y - 7.5); if (d < 3.6) c.set(x, y, mix([60, 30, 70], [20, 10, 26], d / 3.6)); }
  for (let k = 0; k < 16; k++) { const a = k * Math.PI / 8 + 0.2; for (let r = 3.4; r < 7.4; r += 0.5) c.set(7.5 + Math.cos(a) * r, 7.5 + Math.sin(a) * r, r > 6.6 ? [200, 160, 220] : [40, 20, 50]); }
  c.set(7, 7, [230, 120, 200]); c.set(8, 8, [230, 120, 200]);
  c.write(BTEX('urchin_trap'));
}
{ // Tide Shrine: a pearl lantern in a gold frame with coral corners
  const c = canvas(16, 16);
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
    const edge = x === 0 || y === 0 || x === 15 || y === 15, inner = x === 1 || y === 1 || x === 14 || y === 14;
    const d = Math.hypot(x - 7.5, y - 7.5);
    let col = edge ? GOLD_D : inner ? GOLD : mix(PEARL, [150, 240, 230], Math.min(1, d / 7));
    if (!edge && !inner && (x + y) % 5 === 0) col = shade(col, 0.93);
    if ((x < 3 || x > 12) && (y < 3 || y > 12)) col = CORAL;
    c.set(x, y, col);
  }
  c.write(BTEX('tide_shrine'));
}
{ // Sealed Tide Vault front: a dark door behind teal bars, a gold scallop lock
  const c = frame('block/dark_prismarine.png');
  for (let y = 2; y < 14; y++) for (let x = 2; x < 14; x++) c.set(x, y, noisy([34, 40, 48], x, y, 6, 10));
  for (const bx of [3, 6, 9, 12]) for (let y = 2; y < 14; y++) c.set(bx, y, noisy(TEAL, bx, y, 7, 18));
  for (let y = 0; y < 5; y++) for (let x = -y; x <= y; x++) c.set(7.5 + x, 6 + y, (Math.abs(x) % 2 === 0) ? GOLD : GOLD_D); // scallop
  c.set(7, 11, AQUA); c.set(8, 11, AQUA);
  c.write(BTEX('tide_seal'));
}
{ // Tide Charm (item): a scallop shell with an aqua pearl on a cord
  const c = canvas(16, 16);
  for (let x = 3; x <= 12; x++) { const y = Math.round(1 + Math.pow((x - 7.5) / 4.5, 2) * 4); c.set(x, y, [120, 84, 52]); }
  for (let y = 0; y < 8; y++) for (let x = -(y + 1); x <= y + 1; x++) {
    const px = 7.5 + x, py = 6 + y; const rib = Math.abs(Math.round(x * 1.0)) % 2 === 0;
    c.set(px, py, rib ? mix(PEARL, CORAL_L, y / 8) : mix(CORAL_L, CORAL, y / 8));
  }
  for (let x = 4; x <= 11; x++) c.set(x, 14, shade(CORAL, 0.75));
  c.set(7, 9, AQUA); c.set(8, 9, AQUA); c.set(7, 10, [60, 200, 200]); c.set(8, 10, [200, 255, 250]);
  c.write(path.join(A, 'textures/item/tide_charm.png'));
}
{ // Coral Guardian: the vanilla guardian, its teal shell recoloured coral, its tan spikes gilded
  const g = load('entity/guardian.png');
  for (let y = 0; y < g.h; y++) for (let x = 0; x < g.w; x++) {
    const [r, gg, b, a] = g.get(x, y); if (!a) continue;
    const l = (0.299 * r + 0.587 * gg + 0.114 * b) / 255;
    if (gg > r + 8 || b > r + 8) g.set(x, y, mix([110, 40, 46], CORAL_L, Math.min(1, l * 1.35)), a); // shell
    else if (r > 150 && gg > 110 && b < 140) g.set(x, y, mix(GOLD_D, [255, 230, 150], l), a);   // spikes
  }
  g.write(path.join(A, 'textures/entity/coral_temple/coral_guardian.png'));
}

// ---------------------------------------------------------------- player skins
const WIDE = {
  head: [0, 0, 8, 8, 8], hat: [32, 0, 8, 8, 8], body: [16, 16, 8, 12, 4], jacket: [16, 32, 8, 12, 4],
  rarm: [40, 16, 4, 12, 4], rsleeve: [40, 32, 4, 12, 4], larm: [32, 48, 4, 12, 4], lsleeve: [48, 48, 4, 12, 4],
  rleg: [0, 16, 4, 12, 4], rpants: [0, 32, 4, 12, 4], lleg: [16, 48, 4, 12, 4], lpants: [0, 48, 4, 12, 4],
};
const SLIM = Object.assign({}, WIDE, { rarm: [40, 16, 3, 12, 4], rsleeve: [40, 32, 3, 12, 4], larm: [32, 48, 3, 12, 4], lsleeve: [48, 48, 3, 12, 4] });
const faces = (w, h, d) => ({ top: [d, 0, w, d], bottom: [d + w, 0, w, d], right: [0, d, d, h], front: [d, d, w, h], left: [d + w, d, d, h], back: [d + w + d, d, w, h] });
function paint(c, parts, part, fn) {
  const [u, v, w, h, d] = parts[part];
  for (const [face, [du, dv, fw, fh]] of Object.entries(faces(w, h, d))) {
    for (let y = 0; y < fh; y++) for (let x = 0; x < fw; x++) {
      const col = fn(face, x, y, fw, fh);
      if (col == null) c.clear(u + du + x, v + dv + y); else c.set(u + du + x, v + dv + y, col);
    }
  }
}
/** Cloth: top-lit with folds every few columns. */
const cloth = (base, f, x, y, fh, s) => {
  let col = noisy(base, x, y, s, 12);
  if (f === 'top') return shade(col, 1.2);
  if (f === 'bottom') return shade(col, 0.6);
  col = shade(col, 1.12 - (y / fh) * 0.3);
  if (x % 3 === 2) col = shade(col, 0.86);
  return col;
};
const scales = (base, x, y, s) => { const row = Math.floor(y / 2), off = row % 2; const edge = (x + off) % 2 === 0 && y % 2 === 1; return shade(noisy(base, x, y, s, 10), edge ? 0.7 : 1.08 - (y % 2) * 0.12); };

function cultist(o) {
  const c = canvas(64, 64), P = WIDE;
  // head: a gilled face under a hood
  paint(c, P, 'head', (f, x, y, fw, fh) => {
    let col = noisy(o.skin, x, y, 1, 10);
    if (f === 'top' || f === 'back' || (y < 2 && f !== 'bottom')) col = noisy(o.hair, x, y, 2, 14);
    if (f === 'front') {
      if (y === 3 && (x === 2 || x === 5)) col = o.eye;
      if (y === 3 && (x === 1 || x === 6)) col = shade(o.skin, 0.8);
      if (y === 2 && x >= 1 && x <= 6) col = shade(o.skin, 0.78); // brow
      if (y === 5 && (x === 3 || x === 4)) col = shade(o.skin, 0.62);
      if (o.paint && (x === 1 || x === 6) && y >= 4 && y <= 6) col = o.paint; // warpaint stripes
      if (y === 6 && x >= 3 && x <= 4) col = shade(o.skin, 0.75);
    }
    if ((f === 'right' || f === 'left') && y >= 4 && y <= 6 && (x === 3 || x === 5)) col = shade(o.skin, 0.62); // gills
    return col;
  });
  paint(c, P, 'hat', (f, x, y) => {
    if (o.hood) {
      if (f === 'front') return (x === 0 || x === 7 || y === 0) ? noisy(o.robe2, x, y, 3, 14) : null;
      if (f === 'bottom') return null;
      return noisy(f === 'top' ? shade(o.robe, 1.15) : o.robe, x, y, 3, 14);
    }
    if (o.fin && f === 'top' && (x === 3 || x === 4)) return o.fin;
    if (o.fin && (f === 'left' || f === 'right') && y === 2) return GOLD; // a headband
    if (o.fin && (f === 'front' || f === 'back') && y === 2) return x % 3 === 0 ? CORAL : GOLD;
    if (o.fin && f === 'back' && y < 2 && (x === 3 || x === 4)) return o.fin;
    return null;
  });
  paint(c, P, 'body', (f, x, y, fw, fh) => {
    let col = o.leather ? scales(o.robe, x, y, 4) : cloth(o.robe, f, x, y, fh, 4);
    if ((f === 'front' || f === 'back') && y === 7) col = o.sash;                       // sash
    if (f === 'front' && y === 7 && (x === 3 || x === 4)) col = GOLD;                    // shell clasp
    if (f === 'front' && !o.leather && (x === 3 || x === 4) && y < 7) col = shade(o.robe, 0.78); // the robe's opening
    if (f === 'front' && o.necklace && y === 1 && x >= 1 && x <= 6) col = (x % 2) ? [240, 236, 220] : o.necklace;
    if (f === 'front' && o.necklace && y === 2 && (x === 3 || x === 4)) col = [250, 250, 240]; // the shark tooth
    return col;
  });
  paint(c, P, 'jacket', (f, x, y, fw, fh) => {
    if (y <= 2 && f !== 'bottom') return scales(o.mantle, x, y, 5);                       // a scaled mantle
    if (!o.leather && y >= 8 && (f === 'front' || f === 'back' || f === 'right' || f === 'left')) return noisy(o.robe2, x, y, 6, 12); // robe hem
    return null;
  });
  for (const [arm, sl, s] of [['rarm', 'rsleeve', 8], ['larm', 'lsleeve', 9]]) {
    paint(c, P, arm, (f, x, y, fw, fh) => {
      let col = y < 8 ? cloth(o.robe, f, x, y, fh, s) : noisy(o.skin, x, y, s, 10);
      if (y === 8 || y === 9) col = noisy(o.bracer, x, y, s + 3, 12);
      if (f === 'bottom') col = shade(o.skin, 0.8);
      return col;
    });
    paint(c, P, sl, (f, x, y) => (y <= 3 && f !== 'bottom') ? scales(o.mantle, x, y, s + 20) : null);
  }
  for (const [leg, pants, s] of [['rleg', 'rpants', 11], ['lleg', 'lpants', 12]]) {
    paint(c, P, leg, (f, x, y, fw, fh) => {
      let col = y < 9 ? cloth(o.legs, f, x, y, fh, s) : noisy(o.boots, x, y, s, 10);
      if (y === 9) col = shade(o.boots, 1.25);
      return col;
    });
    paint(c, P, pants, (f, x, y) => (!o.leather && y <= 5 && f !== 'top' && f !== 'bottom') ? noisy(o.robe2, x, y, s + 30, 12) : null);
  }
  return c;
}
const SKIN_SEA = [146, 186, 178];
cultist({ skin: SKIN_SEA, hair: [30, 70, 74], eye: AQUA, robe: TEAL, robe2: TEAL_D, sash: CORAL, mantle: [60, 120, 150], bracer: GOLD_D,
  legs: TEAL_D, boots: [52, 40, 32], hood: true })
  .write(path.join(A, 'textures/entity/coral_temple/cultist_acolyte.png'));
cultist({ skin: [170, 140, 112], hair: [36, 26, 20], eye: [250, 220, 90], paint: [60, 150, 230], robe: NAVY, robe2: [16, 30, 44], sash: [180, 150, 90],
  mantle: [40, 110, 120], bracer: [140, 110, 70], legs: [44, 54, 60], boots: [40, 32, 26], leather: true, fin: CORAL, necklace: [120, 84, 52] })
  .write(path.join(A, 'textures/entity/coral_temple/cultist_harpooner.png'));

{ // the Tide Priestess: pearl-white robe trimmed gold over sea-silk, a branching red coral crown, long dark-teal hair
  const c = canvas(64, 64), P = SLIM;
  const SK = [214, 228, 222], HAIR = [20, 74, 82], ROBE = [226, 240, 236], SILK = [40, 170, 168];
  paint(c, P, 'head', (f, x, y) => {
    let col = noisy(SK, x, y, 31, 8);
    if (f === 'top' || f === 'back' || f === 'right' || f === 'left' || (f === 'front' && y < 2)) col = noisy(HAIR, x, y, 32, 16);
    if (f === 'front') {
      if (y === 2 && (x === 0 || x === 7)) col = noisy(HAIR, x, y, 32, 16);
      if (y === 3 && (x === 2 || x === 5)) col = AQUA;
      if (y === 3 && (x === 1 || x === 6)) col = PEARL;
      if (y === 2 && (x === 2 || x === 5)) col = shade(HAIR, 0.8); // brows
      if (y === 6 && (x === 3 || x === 4)) col = [80, 160, 170];   // sea-blue lips
      if (y === 5 && (x === 2 || x === 5)) col = [190, 236, 232];  // pearl freckles
      if (x === 0 || x === 7) col = y >= 2 ? noisy(HAIR, x, y, 32, 16) : col;
    }
    if (f === 'right' || f === 'left') { if (y >= 3 && y <= 4 && x >= 2 && x <= 4 && hash(x, y, 33) > 0.4) col = noisy(SK, x, y, 31, 8); }
    return col;
  });
  paint(c, P, 'hat', (f, x, y) => {
    // the coral crown: red branches rising round the brow, a pearl at the front
    if (f === 'front' && y <= 2 && [0, 2, 3, 4, 5, 7].includes(x)) return y === 2 ? GOLD : (x === 3 || x === 4) && y === 1 ? PEARL : CORAL;
    if ((f === 'right' || f === 'left' || f === 'back') && y <= 2 && (x % 2 === 0 || y === 2)) return y === 2 ? GOLD : mix(CORAL, CORAL_L, y / 2);
    if (f === 'back' && y >= 3) return noisy(HAIR, x, y, 34, 18); // hair volume
    if ((f === 'right' || f === 'left') && y >= 4 && (x <= 1 || x >= 6)) return noisy(HAIR, x, y, 35, 18);
    return null;
  });
  paint(c, P, 'body', (f, x, y, fw, fh) => {
    let col = cloth(SILK, f, x, y, fh, 36);
    if (f === 'front' || f === 'back') {
      if (y >= 2 && (x <= 1 || x >= 6)) col = cloth(ROBE, f, x, y, fh, 37);
      if (f === 'front' && y === 1 && x >= 1 && x <= 6) col = x % 2 ? PEARL : [200, 220, 216]; // pearl necklace
      if (f === 'front' && y === 2 && (x === 3 || x === 4)) col = AQUA;
      if (f === 'front' && y >= 3 && y <= 5 && x >= 2 && x <= 5) col = (y === 3 || x === 2 || x === 5) ? GOLD : GOLD_D; // shell breastplate
      if (y === 7) col = GOLD;                                                                                         // girdle
    }
    if (f === 'back' && y < 12) col = y < 9 ? noisy(HAIR, x, y, 38, 16) : col; // hair down the back
    return col;
  });
  paint(c, P, 'jacket', (f, x, y) => {
    if (f === 'back' && y < 10) return noisy(shade(HAIR, 1.1), x, y, 39, 18);
    if ((f === 'front' || f === 'right' || f === 'left' || f === 'back') && y >= 8) return (y === 11 ? GOLD : noisy(ROBE, x, y, 40, 10)); // robe skirt
    if (y <= 1 && f !== 'bottom') return GOLD; // shoulder trim
    return null;
  });
  for (const [arm, sl, s] of [['rarm', 'rsleeve', 41], ['larm', 'lsleeve', 42]]) {
    paint(c, P, arm, (f, x, y, fw, fh) => {
      let col = y < 6 ? cloth(ROBE, f, x, y, fh, s) : noisy(SK, x, y, s, 8);
      if (y === 6 || y === 9) col = GOLD;                     // gold armlets
      if (y >= 10 && f === 'front' && x === 1) col = [190, 236, 232];
      return col;
    });
    paint(c, P, sl, (f, x, y) => (y >= 2 && y <= 6 && f !== 'top' && f !== 'bottom') ? noisy(shade(ROBE, 0.95), x, y, s + 9, 8) : null); // flowing sleeves
  }
  for (const [leg, pants, s] of [['rleg', 'rpants', 43], ['lleg', 'lpants', 44]]) {
    paint(c, P, leg, (f, x, y, fw, fh) => y < 10 ? cloth(SILK, f, x, y, fh, s) : noisy(GOLD_D, x, y, s, 10)); // gold sandals
    paint(c, P, pants, (f, x, y) => (f !== 'top' && f !== 'bottom' && y <= 8) ? (y === 8 ? GOLD : noisy(ROBE, x, y, s + 5, 10)) : null);
  }
  c.write(path.join(A, 'textures/entity/coral_temple/tide_priestess.png'));
}

// ---------------------------------------------------------------- blockstates + models
const BS = n => path.join(A, 'blockstates', n + '.json');
const BM = n => path.join(A, 'models/block', n + '.json');
const IM = n => path.join(A, 'models/item', n + '.json');
const ROT = { north: 0, east: 90, south: 180, west: 270 };
json(BM('tide_engine'), { parent: 'minecraft:block/cube_all', textures: { all: 'projecthero:block/tide_engine' } });
json(BS('tide_engine'), { variants: { '': { model: 'projecthero:block/tide_engine' } } });
json(BM('tide_gate'), { parent: 'minecraft:block/cube_all', textures: { all: 'projecthero:block/tide_gate' } });
json(BS('tide_gate'), { variants: { '': { model: 'projecthero:block/tide_gate' } } });
json(BM('tide_shrine'), { parent: 'minecraft:block/cube_all', textures: { all: 'projecthero:block/tide_shrine' } });
json(BS('tide_shrine'), { variants: { '': { model: 'projecthero:block/tide_shrine' } } });
json(BM('coral_cage'), { parent: 'minecraft:block/cube_all', textures: { all: 'minecraft:block/fire_coral_block' } });
json(BS('coral_cage'), { variants: { '': { model: 'projecthero:block/coral_cage' } } });
json(BM('spike_coral'), { parent: 'minecraft:block/cross', textures: { cross: 'projecthero:block/spike_coral' }, render_type: 'minecraft:cutout' });
json(BS('spike_coral'), { variants: { '': { model: 'projecthero:block/spike_coral' } } });
const orient = (name, front, side, top) => json(BM(name), { parent: 'minecraft:block/orientable', textures: { front, side, top } });
orient('tide_wheel', 'projecthero:block/tide_wheel', 'minecraft:block/prismarine_bricks', 'minecraft:block/dark_prismarine');
orient('tide_wheel_turned', 'projecthero:block/tide_wheel_turned', 'minecraft:block/prismarine_bricks', 'minecraft:block/dark_prismarine');
orient('urchin_trap', 'projecthero:block/urchin_trap', 'minecraft:block/prismarine_bricks', 'minecraft:block/dark_prismarine');
orient('tide_seal', 'projecthero:block/tide_seal', 'minecraft:block/dark_prismarine', 'minecraft:block/dark_prismarine');
const facingVariants = (model, extra) => Object.fromEntries(Object.entries(ROT).map(([f, y]) => [`facing=${f}${extra || ''}`, y ? { model, y } : { model }]));
json(BS('tide_wheel'), { variants: Object.assign(facingVariants('projecthero:block/tide_wheel', ',turned=false'), facingVariants('projecthero:block/tide_wheel_turned', ',turned=true')) });
json(BS('urchin_trap'), { variants: facingVariants('projecthero:block/urchin_trap') });
json(BS('tide_seal'), { variants: facingVariants('projecthero:block/tide_seal') });
for (const n of ['tide_shrine', 'tide_wheel', 'urchin_trap', 'tide_seal']) json(IM(n), { parent: `projecthero:block/${n}` });
json(IM('spike_coral'), { parent: 'minecraft:item/generated', textures: { layer0: 'projecthero:block/spike_coral' } });
json(IM('tide_charm'), { parent: 'minecraft:item/generated', textures: { layer0: 'projecthero:item/tide_charm' } });

// ---------------------------------------------------------------- loot tables
const L = n => path.join(D, 'loot_table', n + '.json');
const count = (min, max) => [{ function: 'minecraft:set_count', count: { type: 'minecraft:uniform', min, max } }];
const pool = (name, min, max, chance) => Object.assign({ rolls: 1, entries: [{ type: 'minecraft:item', name, functions: min === undefined ? undefined : count(min, max) }] },
  chance ? { conditions: [{ condition: 'minecraft:random_chance', chance }] } : {});
const selfDrop = n => ({ type: 'minecraft:block', pools: [{ rolls: 1, entries: [{ type: 'minecraft:item', name: `projecthero:${n}` }], conditions: [{ condition: 'minecraft:survives_explosion' }] }] });
json(L('blocks/urchin_trap'), selfDrop('urchin_trap'));
json(L('blocks/spike_coral'), selfDrop('spike_coral'));
json(L('entities/tide_cultist'), { type: 'minecraft:entity', pools: [pool('minecraft:prismarine_shard', 0, 2), pool('minecraft:cod', 0, 1), pool('minecraft:nautilus_shell', undefined, undefined, 0.05)] });
json(L('entities/coral_guardian'), { type: 'minecraft:entity', pools: [pool('minecraft:prismarine_shard', 1, 3), pool('minecraft:prismarine_crystals', 0, 2), pool('minecraft:wet_sponge', undefined, undefined, 0.05)] });
json(L('entities/tide_priestess'), { type: 'minecraft:entity', pools: [
  pool('projecthero:tide_charm'),
  pool('projecthero:vibranium_shard', 3, 5),
  { rolls: 1, conditions: [{ condition: 'minecraft:random_chance', chance: 0.25 }],
    entries: [{ type: 'minecraft:item', name: 'projecthero:locator', functions: [{ function: 'minecraft:set_components',
      components: { 'projecthero:locator_target': { tier: 4 }, 'projecthero:hero_rarity': 'epic' } }] }] },
  pool('minecraft:experience_bottle', 4, 8),
  pool('minecraft:heart_of_the_sea'),
  pool('minecraft:nautilus_shell', 2, 4),
  pool('minecraft:prismarine_crystals', 6, 12),
] });
json(L('chests/coral_temple_secret'), { type: 'minecraft:chest', pools: [
  { rolls: 1, entries: [{ type: 'minecraft:loot_table', value: 'projecthero:chests/vault_tier3' }] },
  pool('minecraft:heart_of_the_sea', undefined, undefined, 0.35),
  pool('minecraft:trident', undefined, undefined, 0.15),
  pool('minecraft:gold_ingot', 3, 8),
  pool('minecraft:nautilus_shell', 1, 3),
  { rolls: 1, entries: [{ type: 'minecraft:item', name: 'minecraft:book', functions: [{ function: 'minecraft:enchant_randomly' }] }] },
] });
// strip undefined function lists
for (const f of ['entities/tide_cultist', 'entities/coral_guardian', 'entities/tide_priestess', 'chests/coral_temple_secret']) json(L(f), JSON.parse(fs.readFileSync(L(f), 'utf8')));

// ---------------------------------------------------------------- worldgen + tags
json(path.join(D, 'worldgen/structure/coral_temple.json'), { type: 'projecthero:coral_temple', biomes: '#projecthero:coral_temple_biomes',
  step: 'surface_structures', terrain_adaptation: 'none', spawn_overrides: {} });
json(path.join(D, 'worldgen/structure_set/coral_temple.json'), { structures: [{ structure: 'projecthero:coral_temple', weight: 1 }],
  placement: { type: 'minecraft:random_spread', salt: 1871873, spacing: 48, separation: 16 } });
json(path.join(D, 'tags/worldgen/biome/coral_temple_biomes.json'), { replace: false, values: ['minecraft:warm_ocean', 'minecraft:lukewarm_ocean', 'minecraft:deep_lukewarm_ocean'] });
function tagAdd(rel, id) {
  const f = path.join(D, rel);
  const t = fs.existsSync(f) ? JSON.parse(fs.readFileSync(f, 'utf8')) : { replace: false, values: [] };
  if (!t.values.includes(id)) t.values.push(id);
  let text = JSON.stringify(t, null, 2) + '\n';
  if (fs.existsSync(f) && fs.readFileSync(f, 'utf8').includes('\r\n')) text = text.replace(/\n/g, '\r\n');
  write(f, text);
}
tagAdd('tags/worldgen/structure/locator/tier3.json', 'projecthero:coral_temple');
tagAdd('tags/worldgen/structure/underwater_dungeons.json', 'projecthero:coral_temple');
console.log('coral temple assets written');
