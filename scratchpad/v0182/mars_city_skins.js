// v0.18.2: the Martians' skins (64x64; men have wide arms, women slim ones): textures/entity/martian/<job>_<m|f><look>.png + _glow, and lids_<tone>.
// node scratchpad/v0182/mars_city_skins.js      (PREVIEW=<dir> also draws a sheet of them all, front and back)
'use strict';
const path = require('path');
const { hash, hex, mix, img, set, get, save } = require('./moon_village_paint.js');
const DARK = hex('#1C0A16'), WARM = hex('#FFE2B0');
const lit = (c, t) => t < 0.5 ? mix(c, DARK, (0.5 - t) * 1.1) : mix(c, WARM, (t - 0.5) * 0.8);
const faces = (w, h, d) => ({ up: [d, 0, w, d], down: [d + w, 0, w, d], right: [0, d, d, h], front: [d, d, w, h], left: [d + w, d, d, h], back: [2 * d + w, d, w, h] });
const parts = a => ({ head: [[0, 0], [32, 0], [8, 8, 8]], body: [[16, 16], [16, 32], [8, 12, 4]], arm_r: [[40, 16], [40, 32], [a, 12, 4]], arm_l: [[32, 48], [48, 48], [a, 12, 4]], leg_r: [[0, 16], [0, 32], [4, 12, 4]], leg_l: [[16, 48], [0, 48], [4, 12, 4]] });
const sheet = [];

function paint(name, arm, f) {
  const tex = img(64), glow = img(64);
  for (const [part, [uv, outer, [w, h, d]]] of Object.entries(parts(arm))) for (const layer of [0, 1]) {
    const [U, V] = layer ? outer : uv;
    for (const [face, [du, dv, fw, fh]] of Object.entries(faces(w, h, d))) for (let y = 0; y < fh; y++) for (let x = 0; x < fw; x++) {
      const r = face === 'right' ? x : face === 'front' ? d + x : face === 'left' ? d + w + x : face === 'back' ? 2 * d + w + x : 0;
      const o = f({ part: part.split('_')[0], side: part.endsWith('_l') ? 1 : part.endsWith('_r') ? -1 : 0, layer, face, x, y, w: fw, h: fh, r, flat: face === 'up' || face === 'down' });
      if (!o) continue;
      const [col, t = 0.5, g] = o, shape = face === 'up' ? 0.12 : face === 'down' ? -0.3 : face === 'back' ? -0.04 : face === 'left' ? -0.07 : 0;
      const edge = (face === 'front' || face === 'back') && (x === 0 || x === fw - 1) ? -0.07 : 0;
      set(tex, U + du + x, V + dv + y, g || lit(col, t + shape + edge + (hash(U + du + x, V + dv + y, 77) - 0.5) * 0.08));
      if (g) set(glow, U + du + x, V + dv + y, g);
    }
  }
  save(tex, 'entity/martian/' + name); save(glow, 'entity/martian/' + name + '_glow'); sheet.push([tex, arm]);
}

const SKIN = ['#B5553A', '#964030', '#C87A52', '#7F3730'].map(hex);
const C = Object.fromEntries(Object.entries({ blood: '#8E1F24', rust: '#A34A26', ochre: '#C08434', sand: '#CDAA7A', bone: '#E4D3B0', umber: '#5A3426', coal: '#2B2226', iron: '#5C5558', bronze: '#B9752F', gold: '#E2A63C', plum: '#5E2A44', teal: '#2F6F6A', moss: '#6B6A34', black: '#1C1519', white: '#E9E0D6', grey: '#9A8F8C', crimson: '#B32030', leather: '#6A3D28' }).map(([k, v]) => [k, hex(v)]));
const EYE = hex('#FFC44A'), EYE2 = hex('#FF8A2E'), EMB = hex('#FF7A2A'), GLY = hex('#FFB25A');
const metal = (c, x, y, s = 0) => [c, 0.5 + ((x * 2 + y + s) % 7 === 0 ? 0.28 : 0) + ((x + y * 3 + s) % 5 === 0 ? -0.1 : 0.03)];

function folk(name, o) {
  const skin = SKIN[o.tone], hair = C[o.hairC], robe = C[o.robe], trim = C[o.trim], sash = C[o.sash || 'leather'], { job, female: f, seed: s, hair: style } = o;
  const soldier = job === 'guard' || job === 'gatekeeper', plate = C[job === 'gatekeeper' ? 'coal' : o.look ? 'iron' : 'bronze'], bare = job === 'smith' || job === 'fighter';
  const fold = (c, depth = 1) => { const a = c.r * 2.1 + s * 1.7; return (Math.sin(a) * 0.6 + Math.sin(a * 0.47 + s) * 0.4) * (0.05 + 0.13 * c.y / c.h) * depth; };
  paint(name, f ? 3 : 4, c => {
    const { part, layer, face, x, y, w } = c, front = face === 'front', back = face === 'back', sideF = face === 'right' || face === 'left';
    const toBack = face === 'right' ? 7 - x : face === 'left' ? x : 0, m = x < w / 2 ? x : w - 1 - x, key = (c.r + (y % 2)) % 4 < 2;
    // muscles: light on top of each, a line under
    const flesh = t => [skin, t];
    if (part === 'head' && !layer) {
      const line = style === 'bald' || style === 'hawk' ? -1 : 1 + (hash(x, 0, s) > 0.6 ? 1 : 0);
      if (line > 0) {
        if (face === 'up') return [hair, 0.5 + Math.sin(x * 2 + s) * 0.09];
        if (back) return [hair, 0.46 - y * 0.02 + Math.sin(x * 2.3 + s) * 0.09];
        if (sideF && (y <= line || toBack >= 3 && (toBack >= 5 || y < 4))) return [hair, 0.5 - y * 0.02 + Math.sin((x + y * 0.3) * 2.1) * 0.08];
        if (front && y < line) return [hair, 0.54 - y * 0.06 + (x % 3 ? 0.04 : -0.06)];
      }
      if (sideF && (toBack === 3 || toBack === 4) && y >= 2 && y <= 5) return toBack === 4 && y === 2 || toBack === 3 && y > 2 ? flesh(0.62) : toBack === 4 && y < 5 ? flesh(0.36) : flesh(0.5); // a pointed ear
      if (front) {
        if (y === 3) return m === 1 || m === 2 ? [o.old ? C.white : mix(skin, DARK, 0.7), o.old ? 0.55 : 0.42] : flesh(m === 3 ? 0.42 : 0.5);
        if (y === 4) return m === 2 ? [EYE, 0.5, EYE] : m === 1 ? [EYE2, 0.5, f ? EYE2 : EYE2] : m === 3 ? flesh(0.6) : flesh(0.44);
        if (y === 5) return m === 3 ? flesh(x === 4 ? 0.4 : 0.6) : m === 2 ? flesh(0.36) : o.old && m === 1 ? flesh(0.36) : flesh(0.55);
        if (y === 6) return m >= 2 ? [mix(skin, hex(f ? '#6E1620' : '#4A1A1A'), 0.65), 0.42] : flesh(0.5);
        if (y === 7) return flesh(m === 3 ? 0.5 : 0.36);
        // the mark on the brow: everyone has one
        if (y === 2 && o.paint === 0 && m === 3 || y === 1 && o.paint === 1 && m >= 2) return [C.gold, 0.55];
        return flesh(0.62 - m * -0.01 - (m === 0 ? 0.1 : 0));
      }
      if (face === 'down') return flesh(0.4);
      return flesh(face === 'up' ? 0.6 + ((x + y) % 4 === 0 ? -0.05 : 0) : 0.5 - y * 0.02);
    }
    if (part === 'head') {
      if (soldier) { // a crested helmet: cheek plates, a slit the eyes burn through
        const crest = C[job === 'gatekeeper' ? 'gold' : 'crimson'];
        if (face === 'up') return x === 3 || x === 4 ? [crest, (y % 2) ? 0.62 : 0.4] : metal(plate, x, y);
        if (face === 'down') return null;
        if (back && (x === 3 || x === 4)) return [crest, (y % 2) ? 0.58 : 0.38];
        if (front) {
          if ((x === 3 || x === 4) && y <= 1) return [crest, y ? 0.45 : 0.62];
          if (y === 2) return [C.gold, 0.62 - m * 0.04];
          if (y === 4 && m >= 1 && m <= 2) return null;
          if (y >= 5 && m === 3) return job === 'gatekeeper' ? metal(C.gold, x, y) : null;
          if (y === 3 && m >= 1 && m <= 2) return [C.black, 0.4];
          if (m === 3 && y >= 3 && y <= 4) return [C.gold, 0.6];
          return metal(job === 'gatekeeper' ? C.gold : plate, x, y, 2);
        }
        return y === 2 ? [C.gold, 0.55] : y === 7 && toBack < 4 && sideF ? null : metal(plate, x, y, 1);
      }
      if (o.ruler && (c.flat ? face === 'up' && (x === 0 || x === 7 || y === 0 || y === 7) : y <= 2)) return y === 1 && c.r % 4 === 2 && !c.flat ? [C.gold, 0.6, EYE] : y === 2 ? [C.gold, key ? 0.4 : 0.6] : [C.gold, 0.72 - y * 0.06]; // the crown of Ares
      if (job === 'herald') { // a tall gold circlet with burning stones
        if (!c.flat && y <= 1) return y === 1 && c.r % 4 === 2 ? [C.gold, 0.5, EMB] : y === 0 && c.r % 2 ? null : [C.gold, y ? 0.45 : 0.7];
        if (!f && front && y >= 6 && m > 0) return [hair, 0.5 - (x % 2) * 0.14];
        return null;
      }
      if (job === 'cook' && (face === 'up' || !c.flat && y <= 1)) return [C.bone, y === 1 ? 0.4 : 0.55 + fold(c, 2)];
      if (job === 'farmer') { if (face === 'up') return [C.ochre, 0.5 + ((x + y) % 2 ? 0.1 : -0.06)]; if (!c.flat && y <= 2 - (front ? 1 : 0)) return y === 1 ? [C.blood, 0.5] : [C.ochre, ((c.r + y) % 2 ? 0.58 : 0.42)]; }
      if (job === 'smith' && !c.flat && (y === 1 || y === 2)) return front && (m === 1 || m === 2) ? (y === 2 ? [C.coal, 0.35] : [C.bronze, 0.6]) : y === 1 ? [C.leather, 0.5] : null; // goggles pushed up
      if (job === 'apothecary' || job === 'scholar' && o.look) { if (face === 'up' || back || sideF && toBack >= 2 || !c.flat && y === 0) return [robe, 0.48 + fold(c, 0.8) - y * 0.01]; if (front && m === 0 && y < 6) return [trim, 0.5]; return null; }
      if (job === 'outfitter' && !c.flat && y <= 1) return y === 1 ? [C.gold, key ? 0.6 : 0.4] : [C.teal, 0.5];
      if (job === 'jeweller' && !c.flat && y === 1) return front && m === 3 ? [C.gold, 0.5, GLY] : [C.gold, x % 2 ? 0.65 : 0.42];
      if (job === 'fighter' && o.look === 0 && !c.flat && y === 1) return [C.crimson, 0.5 - (x % 3 === 0 ? 0.12 : 0)];
      if (o.old && !f && (front && (y === 7 || y === 6 && m < 2) || sideF && toBack < 3 && y >= 6)) return [hair, 0.58 - (x % 2) * 0.16];
      if (style === 'hawk' && ((face === 'up' || back && y < 6) && (x === 3 || x === 4) || front && y === 0 && m === 3)) return [hair, y % 2 ? 0.64 : 0.42];
      if (style === 'knot' && (face === 'up' && Math.hypot(x - 3.5, y - 3) < 2.2 || back && y <= 3 && m === 3)) return face === 'up' && Math.hypot(x - 3.5, y - 3) > 1.6 ? [C.gold, 0.5] : [hair, 0.6 - (x % 2) * 0.12];
      if (style === 'long' && (back || sideF && toBack >= 5) && y >= 1) return y === 6 && back ? [C.gold, 0.5] : [hair, 0.54 - y * 0.018 + Math.sin(x * 2.4 + s) * 0.1];
      if (style === 'braids' && sideF && toBack >= 1 && toBack <= 2 && y >= 3) return y === 7 ? [C.gold, 0.6] : [hair, (y + toBack) % 2 ? 0.62 : 0.36];
      return null;
    }
    // ------------------------------------------------ body
    if (part === 'body' && !layer) {
      if (face === 'up') return flesh(0.5);
      if (face === 'down') return [robe, 0.35];
      if (soldier) { // a moulded breastplate
        if (y >= 9) return y === 9 ? [C.leather, 0.5] : [C.blood, 0.46 + fold(c)];
        if (front) return m === 3 && y > 1 ? metal(plate, x, y)[1] && [plate, 0.36] : y === 4 && m < 3 ? [plate, 0.34] : y === 0 ? [C.gold, 0.6] : [plate, 0.64 - (y % 4) * 0.07];
        return y === 0 ? [C.gold, 0.5] : metal(plate, x, y);
      }
      if (bare && !f || job === 'fighter') { // a bare chest, straps, scars
        if (f && y >= 1 && y <= 4) return y === 4 ? [C.gold, 0.5] : [C.blood, 0.54 + fold(c) - (front && m === 3 ? 0.12 : 0)];
        if (y >= 9) return y === 9 ? [C.gold, key ? 0.62 : 0.42] : [robe, 0.5 + fold(c)];
        if (job === 'fighter' && Math.abs((back ? 7 - x : x) - y * 0.85) < 0.8 && (front || back)) return [C.leather, 0.5];
        if (front) { if (y === 4 && m > 0 || m === 3 && y > 0) return flesh(0.38); if (y === 6 || y === 8) return flesh(m > 0 ? 0.4 : 0.5); if (o.paint === 2 && (y === 2 || y === 1) && m === 1) return [C.gold, 0.6, job === 'fighter' ? GLY : null]; return flesh(0.6 - y * 0.01 - (m === 0 ? 0.08 : 0)); }
        return back && (x === 3 || x === 4) ? flesh(0.4) : flesh(0.52 - y * 0.01 + (back && y === 3 ? 0.08 : 0));
      }
      if (front || back) { // a draped tunic pinned at one shoulder
        const k = back ? 7 - x : x, edge = 1.5 + k * 0.75;
        if (y < edge - 1) return f && y >= 1 && front ? [C.bone, 0.5] : flesh(y === 0 ? 0.42 : 0.56 - (m === 3 ? 0.08 : 0));
        if (y < edge + 0.3) return [trim, key ? 0.66 : 0.45];
        if (front && k === 1 && y === 2) return [C.gold, 0.8];
      }
      if (y === 8 || y === 9) return y === 8 ? [sash, 0.6] : [sash, 0.4];
      return [robe, 0.55 - y * 0.012 + fold(c) - (y === 10 ? 0.1 : 0)];
    }
    if (part === 'body') {
      if (c.flat) return null;
      if (soldier) { if (back && y >= 1) return y === 1 ? [C.gold, 0.5] : [C[job === 'gatekeeper' ? 'plum' : 'crimson'], 0.5 + fold(c, 1.5)]; // the cape
        if (front && job === 'gatekeeper' && y >= 2 && y <= 6 && Math.abs(Math.abs(x - 3.5) + Math.abs(y - 4) - 2) < 0.6) return [C.gold, 0.5, EMB]; return y <= 1 && !back ? [C.gold, y ? 0.4 : 0.6] : y === 9 ? metal(C.gold, x, y) : null; }
      if (o.ruler) { if (back) return y <= 1 ? [C.white, 0.6 - (hash(x, y, s) > 0.7 ? 0.35 : 0)] : [C.crimson, 0.5 + fold(c, 1.6)]; // fur and a cape
        if (y <= 1) return [C.white, 0.62 - (hash(c.r, y, s) > 0.7 ? 0.35 : 0)]; if (front && y <= 7) return Math.abs(x - 3.5) + Math.abs(y - 4) < 1.2 ? [C.gold, 0.5, EMB] : y === 7 ? [C.gold, 0.36] : metal(C.gold, x, y); return sideF ? [C.crimson, 0.45 + fold(c)] : null; }
      if (job === 'herald') return y <= 3 ? y === 3 ? [C.gold, key ? 0.7 : 0.45] : y === 1 && c.r % 4 === 1 ? [C.gold, 0.5, GLY] : [C.black, 0.52] : front && m === 3 ? (y % 3 === 1 ? [C.gold, 0.5, GLY] : [C.gold, 0.42]) : null;
      if (job === 'smith') return front && m >= 1 && y >= 2 ? [C.leather, 0.5 - y * 0.012 + (m === 1 || y === 11 ? 0.14 : 0) - (hash(x, y, s) > 0.82 ? 0.16 : 0)] : front && m === 1 || back && (Math.abs(x - y) < 0.8 || Math.abs(7 - x - y) < 0.8 || y === 8) ? [C.leather, 0.5] : null;
      if (job === 'cook') return front && m >= 1 && y >= 4 ? [C.bone, 0.56 - y * 0.012 - (hash(x, y, s) > 0.86 ? 0.14 : 0)] : y === 8 ? [C.bone, 0.45] : null;
      if (job === 'farmer') return (front || back) && m === 1 && y < 8 ? [C.leather, 0.5] : front && m >= 2 && y >= 5 && y < 9 ? [C.leather, y === 5 ? 0.64 : 0.46] : null;
      if (job === 'jeweller' && front) { const q = 1.6 + (1 - ((x - 3.5) / 3.5) ** 2) * 3; return Math.abs(y - q) < 0.6 ? (m === 3 ? [C.gold, 0.5, EMB] : [C.gold, x % 2 ? 0.75 : 0.5]) : Math.abs(y - q + 1.6) < 0.6 ? [C.gold, 0.45] : null; }
      if (job === 'outfitter') return y >= 8 && y <= 10 && (c.r % 4 < 3) ? [C.leather, y === 8 ? 0.64 : 0.42] : (front || back) && Math.abs((back ? 7 - x : x) - (7 - y * 0.8)) < 0.9 ? [C.coal, 0.55] : null;
      if (job === 'apothecary') return front && y >= 6 && y <= 8 && x % 2 ? (y === 6 ? [C.leather, 0.6] : [C.teal, 0.5, x === 3 ? hex('#8CF0C8') : x === 1 ? EMB : hex('#E85A8A')]) : y === 5 ? [C.leather, 0.5] : null;
      if (job === 'weaver') return y <= 3 - (front && m === 3 ? 1 : 0) ? y === 3 ? [C.gold, key ? 0.62 : 0.4] : [(c.r >> 1) % 2 ? C.crimson : C.ochre, 0.52] : null;
      if (job === 'scholar') return y <= 2 ? [trim, 0.5 + fold(c, 1.4) - y * 0.05] : front && m === 2 && y < 10 ? [trim, y % 3 ? 0.5 : 0.64] : null;
      if (o.look === 2 && y <= 3) return y === 3 ? [trim, 0.6] : [C.umber, 0.52 + fold(c, 1.3)];
      if (o.look === 1 && front && Math.abs(y - 2 - (1 - ((x - 3.5) / 3.5) ** 2) * 2) < 0.6) return m === 3 ? [C.gold, 0.5, GLY] : [C.bone, x % 2 ? 0.66 : 0.42];
      return null;
    }
    // ------------------------------------------------ arms
    if (part === 'arm' && !layer) {
      if (face === 'down') return flesh(0.45);
      if (face === 'up') return soldier ? metal(plate, x, y) : job === 'herald' ? [robe, 0.5] : flesh(0.56);
      if ((soldier || job === 'fighter' && c.side < 0) && y >= 6 && y <= 9) return y === 6 || y === 9 ? [C.gold, 0.55] : metal(soldier ? plate : C.bronze, x, y);
      if (y === 8 || y === 9 && bare) return y === 9 ? [C.leather, 0.38] : job === 'jeweller' || soldier ? [C.gold, 0.7] : [bare ? C.leather : C.bronze, 0.6];
      if (y === 3 && c.side > 0 && !soldier) return [C.bronze, key ? 0.7 : 0.45]; // an arm ring
      if (job === 'herald' && y < 8) return [robe, 0.5 + fold(c)];
      if (o.paint === 2 && y >= 4 && y <= 6 && (c.r + y) % 5 === 0) return [mix(skin, C.black, 0.6), 0.5]; // a tattoo
      return flesh(0.58 - y * 0.012 - (y === 4 || y === 5 && front ? 0.06 : 0) + (y === 1 ? 0.06 : 0));
    }
    if (part === 'arm') {
      if (soldier) return face === 'down' ? null : face === 'up' ? metal(plate, x, y, 3) : y <= 3 ? y === 3 ? [C.gold, 0.6] : metal(plate, x, y, 3) : null;
      if (job === 'fighter') return c.side > 0 && face !== 'down' && (face === 'up' || y <= 3) ? y === 3 ? [C.gold, 0.6] : metal(C.bronze, x, y) : null;
      if (c.flat || job === 'smith') return null;
      if (job === 'herald' || job === 'scholar' || job === 'apothecary') return y >= 1 && y <= 8 ? y === 8 ? [trim, key ? 0.66 : 0.42] : [robe, 0.54 - y * 0.01 + fold(c, 1.4)] : null;
      return c.side > 0 && y <= 2 ? y === 2 ? [trim, key ? 0.66 : 0.42] : [robe, 0.56 + fold(c)] : null; // the pinned shoulder
    }
    // ------------------------------------------------ legs: kilt or robe, greaves or sandals
    const hem = soldier || bare ? 4 : job === 'farmer' || job === 'outfitter' ? 5 : f || ['herald', 'scholar', 'apothecary', 'jeweller'].includes(job) ? 9 : 6;
    const inner = c.side > 0 ? face === 'right' : face === 'left';
    if (!layer) {
      if (face === 'down') return [C.leather, 0.4];
      if (face === 'up') return [robe, 0.3];
      if (y === 11) return [C.leather, 0.48];
      if (soldier || job === 'fighter' && o.look) return y >= 6 ? y === 6 ? [C.gold, 0.6] : metal(soldier ? plate : C.bronze, x, y) : y > 3 ? flesh(0.48) : [C.blood, 0.4 + fold(c)];
      if (y === 10 || y > hem && (y + c.r) % 4 === 0 && y > 6) return [C.leather, 0.5];
      if (y > hem) return flesh(0.54 - y * 0.01);
      return [robe, 0.46 - y * 0.012 + fold({ ...c, y: y + 6, h: 16 })];
    }
    if (c.flat || y > hem || inner) return null;
    if (soldier || job === 'fighter') return c.r % 2 === 0 ? (y === hem ? [C.gold, 0.6] : [C.leather, 0.54 - y * 0.02]) : y < hem ? [soldier ? C.blood : robe, 0.42] : null; // leather strips
    if (y === hem) return [trim, key ? 0.68 : 0.44];
    if (front && (job === 'smith' || job === 'cook') && y < 4) return [job === 'smith' ? C.leather : C.bone, 0.48 - y * 0.03];
    return [robe, 0.53 - y * 0.014 + fold({ ...c, y: y + 6, h: 16 }, 1.2)];
  });
}

const J = {
  // robe, trim, hair colour, hair (men), hair (women)
  smith: [['umber', 'bronze', 'black', 'bald', 'knot'], ['coal', 'gold', 'crimson', 'hawk', 'braids']],
  farmer: [['rust', 'bone', 'black', 'short', 'braids'], ['moss', 'ochre', 'umber', 'short', 'long']],
  cook: [['blood', 'bone', 'black', 'short', 'knot'], ['ochre', 'blood', 'umber', 'bald', 'braids']],
  jeweller: [['plum', 'gold', 'black', 'knot', 'long'], ['teal', 'gold', 'white', 'bald', 'knot']],
  outfitter: [['teal', 'ochre', 'black', 'short', 'braids'], ['rust', 'gold', 'crimson', 'knot', 'long']],
  weaver: [['ochre', 'crimson', 'umber', 'short', 'long'], ['crimson', 'gold', 'black', 'knot', 'braids']],
  apothecary: [['moss', 'bone', 'black', 'short', 'long'], ['plum', 'ochre', 'grey', 'short', 'long']],
  guard: [['blood', 'gold', 'black', 'short', 'short'], ['blood', 'gold', 'black', 'short', 'short']],
  gatekeeper: [['plum', 'gold', 'black', 'short', 'short'], ['plum', 'gold', 'black', 'short', 'short']],
  herald: [['black', 'gold', 'black', 'long', 'long'], ['blood', 'gold', 'white', 'long', 'long']],
  fighter: [['blood', 'gold', 'black', 'short', 'braids'], ['umber', 'gold', 'crimson', 'hawk', 'hawk'], ['coal', 'bronze', 'black', 'knot', 'knot']],
  scholar: [['bone', 'blood', 'white', 'long', 'long'], ['plum', 'bone', 'grey', 'short', 'long']],
  folk: [['blood', 'gold', 'black', 'short', 'long'], ['ochre', 'blood', 'umber', 'knot', 'braids'], ['sand', 'rust', 'crimson', 'hawk', 'knot'], ['teal', 'ochre', 'black', 'short', 'long'], ['rust', 'bone', 'black', 'long', 'braids'], ['plum', 'ochre', 'umber', 'bald', 'knot']],
  old: [['sand', 'umber', 'white', 'long', 'long'], ['blood', 'ochre', 'grey', 'bald', 'knot']],
};
let seed = 3;
for (const [job, looks] of Object.entries(J)) looks.forEach(([robe, trim, hairC, m, w], look) => ['m', 'f'].forEach((sex, k) => { seed += 7;
  folk(`${job}_${sex}${look}`, { job, look, female: !!k, seed, tone: (look * 2 + k + job.length) % 4, robe, trim, hairC, hair: k ? w : m, old: job === 'old' || job === 'scholar', paint: (seed >> 1) % 3 }); }));
folk('ruler_m0', { job: 'herald', ruler: true, look: 0, female: false, seed: 991, tone: 3, robe: 'blood', trim: 'gold', hairC: 'white', hair: 'long', old: true, paint: 0 }); // the arena's ruler

if (process.env.PREVIEW) { // every one, front and back, both layers
  const PNG = require('../pnglib.js'), S = 5, CW = 20, CH = 34, N = 13, n = sheet.length, rows = Math.ceil(n * 2 / N / 2) * 2, m = img(N * CW * S, rows * CH * S);
  for (let i = 0; i < m.W * m.H; i++) m.px.set([74, 58, 58, 255], i * 4);
  sheet.forEach(([t, a], i) => [0, 1].forEach(b => { const ox = (i % N) * CW + 2, oy = ((i / N | 0) * 2 + b) * CH + 1;
    const put = (u, v, w, h, X, Y) => { for (let y = 0; y < h * S; y++) for (let x = 0; x < w * S; x++) { const c = get(t, u + (x / S | 0), v + (y / S | 0)); if (c[3]) set(m, (ox + X) * S + x, (oy + Y) * S + y, [c[0], c[1], c[2]]); } };
    const F = (P, X, Y) => { const [uv, out, [w, h, d]] = parts(a)[P]; for (const [U, V] of [uv, out]) put(U + d + (b ? w + d : 0), V + d, w, h, X, Y); };
    F('head', 4, 0); F('body', 4, 8); F(b ? 'arm_l' : 'arm_r', 4 - a, 8); F(b ? 'arm_r' : 'arm_l', 12, 8); F(b ? 'leg_l' : 'leg_r', 4, 20); F(b ? 'leg_r' : 'leg_l', 8, 20); }));
  PNG.write(path.join(process.env.PREVIEW, 'martians.png'), m.W, m.H, m.px); }
