// v0.18.2 Moon mob redesign: Lost Astronaut, Dust Lurker, Hollow, Lunar Drone Sentinel. 128x256 skins + glow maps, and the 3D parts' mesh.
//   node scratchpad/moon_mobs_v2.js     writes textures/entity/space/<name>(_glow).png and MoonMobMeshes.java
'use strict';
const fs = require('fs'), path = require('path');
const { hex, mix, mul, hash, paint, java, PNG, TW, TH } = require('./moon_mobs_v2_lib.js');
const ROOT = path.join(__dirname, '..'), OUT = path.join(ROOT, 'src/main/resources/assets/projecthero/textures/entity/space');
const at = (map, y, x) => (map[y] || '')[x] || '.';
const both = (name, fn) => [['r', -1], ['l', 1]].map(([s, k]) => fn(name + '_' + s, s, k));
// soft patches in model space, so dirt and plates run on round the corners
function soft(p, s, size) {
  const f = p.map(v => v / size), i = f.map(Math.floor), u = f.map((v, k) => { const t = v - i[k]; return t * t * (3 - 2 * t); }); let r = 0;
  for (let a = 0; a < 8; a++) { const o = [a & 1, a >> 1 & 1, a >> 2]; r += hash(i[0] + o[0], i[1] + o[1] + (i[2] + o[2]) * 71, s) * o.reduce((q, b, k) => q * (b ? u[k] : 1 - u[k]), 1); }
  return r;
}
// dried-mud plates: [plate id, distance to the nearest crack]
function plates(p, s, size) {
  const f = p.map(v => v / size), b = f.map(Math.floor); let d1 = 9, d2 = 9, id = 0;
  for (let x = -1; x < 2; x++) for (let y = -1; y < 2; y++) for (let z = -1; z < 2; z++) {
    const c = [b[0] + x, b[1] + y, b[2] + z], k = c[1] + c[2] * 71, q = Math.hypot(c[0] + hash(c[0], k, s) - f[0], c[1] + hash(c[0], k, s + 60) - f[1], c[2] + hash(c[0], k, s + 120) - f[2]);
    if (q < d1) { d2 = d1; d1 = q; id = hash(c[0], k, s + 180); } else if (q < d2) d2 = q;
  }
  return [id, (d2 - d1) * size];
}

// the seed whose cracks never run along a whole face of the body
function bestSeed(size) {
  const F = []; for (const [x0, x1, y0, y1, z0, z1] of [[-4, 4, -8, 0, -4, 4], [-4, 4, 0, 12, -2, 2], [-8, -4, 0, 12, -2, 2], [4, 8, 0, 12, -2, 2], [-4, 0, 12, 24, -2, 2], [0, 4, 12, 24, -2, 2]]) F.push([x0, x0, y0, y1, z0, z1], [x1, x1, y0, y1, z0, z1], [x0, x1, y0, y1, z0, z0], [x0, x1, y0, y1, z1, z1]);
  let best = -1, seed = 0;
  for (let s = 1; s < 60; s++) { let low = 1; for (const f of F) { let n = 0, ok = 0; for (let a = 0.5; a < 8; a++) for (let b = 0.5; b < 8; b++) { const u = a / 8, v = b / 8, w = f[0] === f[1] ? v : u, p = [f[0] + (f[1] - f[0]) * w, f[2] + (f[3] - f[2]) * (f[0] === f[1] ? u : v), f[4] + (f[5] - f[4]) * v]; n++; ok += plates(p, s, size)[1] > 0.6; } low = Math.min(low, ok / n); } if (low > best) { best = low; seed = s; } }
  return seed;
}

// ================================================================== Lost Astronaut
const astronaut = (() => {
  const P = { suit: hex('#D2CFC5'), lite: hex('#EEECE4'), fold: hex('#9C9A92'), deep: hex('#66665F'), dust: hex('#8B8476'), orange: hex('#CE6527'), orangeD: hex('#8C4018'), red: hex('#A22F24'), blue: hex('#2F4C86'),
    metal: hex('#8B929B'), metalL: hex('#BCC3CB'), metalD: hex('#474D56'), black: hex('#101115'), gold: hex('#C08F30'), goldL: hex('#FFE196'), goldD: hex('#70501A'), glass: hex('#FFF6DC'),
    bone: hex('#E3DBBE'), boneL: hex('#F7F1DC'), boneD: hex('#A2977A'), boneX: hex('#655C48'), eye: hex('#E4FFA0'), stain: hex('#5A4130') };
  const VISOR = [
    'ssssssssssssssss',
    'ssRRRRRRRRRRRRss',
    'sRrrrrrrrrrrrrRs',
    'RrGGgw....wggdrR',
    'RrGgw......wgdrR',
    'Rrgw........wgrR',
    'Rrw..........wrR',
    'Rr............rR',
    'Rr............rR',
    'Rr............rR',
    'Rr............rR',
    'Rrw..........wrR',
    'Rrgw........wdrR',
    'sRrrrrrrrrrrrrRs',
    'ssRRRRRRRRRRRRss',
    'ssssssssssssssss'];
  const SKULL = [
    'kkkkkkkkkkkkkkkk',
    'kkkkkkkkkkkkkkkk',
    'kkkkkkkkkkkkkkkk',
    'kkkkkbLLLLbkkkkk',
    'kkkkbLLLLxLbkkkk',
    'kkkbLLLLxLLLbkkk',
    'kkkbkkkbbkkkbkkk',
    'kkkbkekbbkekbkkk',
    'kkkbkkkbbkkkbkkk',
    'kkkkbbbkkbbbkkkk',
    'kkkkkbbbbbbkkkkk',
    'kkkkkbkbkbkkkkkk',
    'kkkkkkbkbkbkkkkk',
    'kkkkkkkkkkkkkkkk',
    'kkkkkkkkkkkkkkkk',
    'kkkkkkkkkkkkkkkk'];
  const VC = { s: P.suit, r: P.metalD, R: P.metal, G: P.goldL, g: P.gold, d: P.goldD, w: P.glass };
  const SC = { k: P.black, b: P.bone, L: P.boneL, d: P.boneD, x: P.boneX, t: P.boneL };
  const worn = (c, col, k = 1) => mix(col, P.dust, (Math.max(0, soft(c.p, 11, 3) - 0.52) * 1.5 + Math.max(0, (c.p[1] - 17) / 14)) * k);
  // a tear: bones in a dark hole, frayed cloth round it. f frayed edge, s stain, k hole, b/L/d bone
  const tear = (map, x0, y0, c) => { const k = at(map, c.y - y0, c.x - x0); return k === '.' ? null : [{ f: P.lite, s: mix(P.suit, P.stain, 0.55), k: P.black, b: P.bone, L: P.boneL, d: P.boneD }[k], null, k === 'k']; };
  const RIBS = ['..ffff..', '.fkkkkf.', 'fkLLbbkf', 'fkkkkkks', 'skLbbbks', 'fkkkkkkf', 'skLbbkks', '.fkkkkf.', '..fssf..'];
  const ARM = ['.f.ff.f.', 'fkfkkfkf', 'kLbkkLbk', 'kLbkkLbk', 'kLdkkLdk', 'kLbkkLbk', 'kLbkkLbk', 'kbdkkbdk', 'fkfkkfkf', '.f.sf.f.'];
  const KNEE = ['.ff.fff.', 'fkkfkkkf', 'kkkLbkkk', 'kkkLbkkk', 'kkLLbbkk', 'kkLbbdkk', 'kkkbdkkk', 'kkkLbkkk', 'kkkLbkkk', 'fkkkfkkf', '.ff.s.f.'];
  return {
    name: 'lost_astronaut', fn: 'astronaut', doc: 'Lost Astronaut: helmet lamp and brow, life-support pack with two tanks and hoses, chest box, knee pad.',
    bones: [
      { name: 'helmet', parent: 'head', at: [0, 0, 0], boxes: [{ id: 'brow', from: [-4, -8.5, -5.5], size: [8, 1, 1] }, { id: 'lamp', from: [-6, -7, -3.5], size: [1.5, 2, 3] }, { id: 'ear', from: [4.5, -5.5, -1.5], size: [0.5, 3, 3] }] },
      { name: 'pack', parent: 'body', at: [0, 1.25, 2.25], boxes: [{ id: 'pack', from: [-3.5, 2, 0], size: [7, 8, 1.5] }, { id: 'tank', from: [-3.5, 3, 1.5], size: [3, 7.5, 3] }, { id: 'tank2', from: [0.5, 3.5, 1.5], size: [3, 7, 3] },
        { id: 'valve', from: [-2.5, 2, 2.5], size: [1, 1, 1] }, { id: 'wheel', from: [-3, 1.5, 2], size: [2, 0.5, 2] }, { id: 'stub', from: [1.5, 2.5, 2.5], size: [1, 1, 1] }] },
      { name: 'hose_torn', parent: 'pack', at: [3, 9, 1.5], rot: [0.35, 0, -0.15], boxes: [{ id: 'hose', from: [-0.5, 0, -0.5], size: [1, 4, 1] }] },
      { name: 'hose_end', parent: 'hose_torn', at: [0, 3.75, 0], rot: [0.55, 0, 0.3], boxes: [{ id: 'hose2', from: [-0.5, 0, -0.5], size: [1, 2, 1] }] },
      { name: 'chest', parent: 'body', at: [0, 0, -2.25], boxes: [{ id: 'cbox', from: [-2, 4, -1], size: [4, 3, 1] }] },
      { name: 'chest_hose', parent: 'body', at: [1.5, 4.5, -2.75], rot: [0, 0, 0.35], boxes: [{ id: 'hose3', from: [-0.5, -3.5, -0.5], size: [1, 3.5, 1] }] },
      { name: 'knee', parent: 'leg_l', at: [0, 4.5, -2.25], boxes: [{ id: 'knee', from: [-1.5, 0, -0.5], size: [3, 2.5, 0.5] }] },
    ],
    extra: c => {
      switch (c.id) {
        case 'brow': return [c.f === 'front' && c.y === 1 ? P.metalD : c.x % 8 === 3 ? P.metalL : P.metal];
        case 'lamp': return c.f === 'front' ? [P.glass, hex('#8A7440'), true] : [c.side && c.y === 1 ? P.metalD : P.metal];
        case 'ear': return c.f === 'left' ? [Math.hypot(c.x - 2.5, c.y - 2.5) < 1.2 ? P.black : Math.hypot(c.x - 2.5, c.y - 2.5) < 2.4 ? P.metalL : P.metalD] : [P.metal];
        case 'pack': return [c.side && (c.y === 2 || c.y === 13) ? P.metalD : c.f === 'back' && (c.x < 1 || c.x > 12) ? P.fold : worn(c, P.suit)];
        case 'tank': case 'tank2': {
          if (!c.side) return [Math.hypot(c.x - 2.5, c.y - 2.5) > 3 ? P.metalD : P.metal];
          if (c.y === 0 || c.y === c.h - 1) return [P.metalD];
          if (c.y === 3 || c.y === c.h - 4) return [P.orange];
          if (c.y === 4 || c.y === c.h - 3) return [P.orangeD];
          if (c.id === 'tank2' && c.f === 'back') { const k = at(['', '', '', '', '', '..k...', '.kkLk.', '..kk..', '..k...'], c.y, c.x); if (k === 'k') return [P.black]; if (k === 'L') return [P.metalL]; } // where it ruptured
          return [c.x === 1 ? P.lite : c.x === 2 ? P.suit : c.x >= 4 ? P.fold : mix(P.suit, P.fold, 0.4)];
        }
        case 'valve': case 'stub': return [P.metalD];
        case 'wheel': return [c.f === 'up' && c.x % 3 && c.y % 3 ? P.black : P.red];
        case 'hose': case 'hose2': case 'hose3': return c.f === 'down' ? [P.black] : [c.y % 2 ? P.metalD : P.metal];
        case 'cbox': {
          if (c.f !== 'front') return [P.metalD];
          const k = at(['mmmmmmmm', 'mkkkmRrm', 'mkgkmRrm', 'mkkkmmmm', 'mbmymwmm', 'mmmmmmmm'], c.y, c.x);
          return k === 'R' ? [hex('#FF5A40'), hex('#E03A22'), true] : k === 'g' ? [hex('#6FC08A'), hex('#2C6A42'), true] : [{ m: P.metal, k: P.black, r: P.red, b: P.blue, y: P.gold, w: P.lite }[k]];
        }
        case 'knee': return [c.f === 'front' && (c.x === 1 || c.x === 4) && c.y === 1 ? P.metalD : P.metal];
      }
      throw new Error(c.id);
    },
    skin: c => {
      const suit = worn(c, P.suit);
      if (c.part === 'head') {
        if (c.layer === 'base') {
          if (c.f !== 'front') return [P.black];
          const k = at(SKULL, c.y, c.x);
          return k === 'e' ? [P.eye, c.x < 8 ? hex('#B6E25A') : hex('#7A9A34'), true] : [SC[k], null, k === 'k'];
        }
        if (c.f === 'front') { const k = at(VISOR, c.y, c.x); return k === '.' ? null : [k === 's' ? suit : VC[k], null, 'Ggdw'.includes(k)]; }
        if (c.f === 'down') return null;
        const X = c.f === 'right' ? 15 - c.x : c.x; // from the front edge, on the sides
        if (c.f === 'up') return [Math.abs(c.x - 7.5) < 2 ? worn(c, P.orange) : Math.abs(c.x - 7.5) < 3 ? P.fold : c.x === 1 || c.x === 14 ? mix(suit, P.fold, 0.5) : c.y === 8 ? mix(suit, P.fold, 0.6) : suit];
        if (c.y >= 14) return [c.y === 14 ? P.metalL : P.metalD]; // neck ring
        if (c.f === 'back') {
          if (Math.abs(c.x - 7.5) < 2 && c.y < 6) return [c.y === 5 ? P.orangeD : worn(c, P.orange)];
          const k = at(['', '', '', '', '', '', '', '..rRRRRRRRRRRr..', '..rmkmkmkmkmmr..', '..rmkmkmkmkmmr..', '..rmkmkmkmkmmr..', '..rrrrrrrrrrrr..'], c.y, c.x); // the vent
          if (k !== '.') return [{ r: P.metalD, R: P.metalL, m: P.metal, k: P.black }[k]];
          return [c.y === 6 || c.x === 1 || c.x === 14 ? mix(suit, P.fold, 0.55) : suit];
        }
        if (X <= 1) return [X ? P.metalD : P.metal];
        if (c.y === 2 || X === 12) return [mix(suit, P.fold, 0.7)];
        if (c.f === 'left' && X > 2 && X < 11 && Math.abs(c.y - 11 + (X - 4) * 0.4 + (X % 3 === 0 ? 1 : 0)) < 0.6) return [P.deep]; // a long crack in the shell
        return [c.y === 0 ? P.lite : suit];
      }
      if (c.layer === 'outer') {
        if (c.part === 'body') {
          if (!c.side) return null;
          if (c.y <= 1) return [c.y ? P.metalD : P.metalL];
          if (c.y >= 18 && c.y <= 20) return [c.y === 18 ? P.fold : c.f === 'front' && c.x >= 6 && c.x <= 9 ? P.metalL : c.y === 19 ? P.deep : P.metalD];
          return null;
        }
        if (c.limb === 'arm') {
          if (c.f === 'up') return [suit];
          if (c.f === 'down') return [P.deep];
          if (c.y <= 2) return [c.y === 2 ? P.fold : suit];
          if (c.y === 16 || c.y === 17) return [c.y === 16 ? P.metalL : P.metalD];
          return c.y >= 18 ? [c.y >= 21 && c.x % 2 ? P.deep : worn(c, P.fold)] : null;
        }
        if (!c.side) return c.f === 'down' ? [P.black] : null;
        if (c.y < 17) return null;
        return [c.y === 17 ? P.metalL : c.y === 18 ? P.metalD : c.y >= 22 ? (c.x % 3 === 0 && c.y === 23 ? P.deep : P.black) : c.f === 'front' && c.y === 20 ? P.deep : worn(c, P.fold, 0.6)];
      }
      if (!c.side) return [c.f === 'up' ? suit : P.black];
      const t = c.part === 'body' && c.f === 'front' ? tear(RIBS, 8, 8, c) : c.part === 'arm_l' && c.f === 'front' ? tear(ARM, 0, 6, c) : c.part === 'arm_r' && c.out ? tear(KNEE, 0, 7, c)
        : c.part === 'leg_r' && c.f === 'front' ? tear(KNEE, 0, 5, c) : c.part === 'leg_l' && c.f === 'back' ? tear(KNEE, 0, 5, c) : null;
      if (t) return t;
      if (c.part === 'body') {
        if (c.f === 'front') {
          const k = at(['', '', '', '.bbbb', '.brlb', '.blrb', '.bbbb'], c.y, c.x - 1); // mission patch
          if (k !== '.') return [{ b: P.blue, r: P.red, l: P.lite }[k]];
          if (c.x === 7 || c.x === 8) return [c.x === 7 ? P.fold : P.lite];
        }
        return [c.y === 7 || c.y === 15 || c.y === 22 ? mix(suit, P.deep, 0.5) : c.y === 8 || c.y === 16 ? mix(suit, P.lite, 0.5) : suit];
      }
      if (c.limb === 'arm') {
        if (c.y >= 4 && c.y <= 6) return [c.y === 6 ? P.orangeD : worn(c, P.orange)];
        return [c.y === 9 || c.y === 11 || c.y === 13 ? mix(suit, P.deep, 0.5) : c.y === 10 || c.y === 12 ? mix(suit, P.lite, 0.5) : suit];
      }
      // legs: thigh pocket, bellows at the knee, side stripe
      if (c.out && c.y >= 3 && c.y <= 7 && c.x >= 1 && c.x <= 6) return [c.y === 3 ? P.lite : c.y === 4 || c.x === 1 || c.x === 6 || c.y === 7 ? P.fold : suit];
      if (c.out && c.y >= 13 && (c.x === 3 || c.x === 4)) return [worn(c, P.orange)];
      if (c.y >= 9 && c.y <= 13) return [c.y % 2 ? mix(suit, P.deep, 0.5) : mix(suit, P.lite, 0.35)];
      if (c.f === 'back' && (c.x === 3 || c.x === 4) && c.y < 9) return [c.x === 3 ? P.fold : P.lite];
      return [suit];
    },
  };
})();

// ================================================================== Dust Lurker
const lurker = (() => {
  const P = { hide: hex('#BDB6A6'), hideL: hex('#E4DFD2'), hideD: hex('#8A8375'), crack: hex('#3B3530'), crack2: hex('#655D52'), dark: hex('#544C44'), spike: hex('#6E6559'), spikeL: hex('#C9BFA9'), claw: hex('#2B2727'), clawL: hex('#8D8376'),
    mouth: hex('#2C1316'), gum: hex('#8A4144'), tooth: hex('#F3EBD3'), toothD: hex('#B7A988'), eye: hex('#FBFFE6'), black: hex('#141113') };
  const SEED = bestSeed(3.7);
  const hide = (c, dark = 0) => { // dried-mud plates with a light lip and a dark crack, dust lying on what faces up
    const [id, d] = plates(c.p, SEED, 3.7);
    if (c.part === 'head' && c.f === 'up') return d < 0.36 ? P.hideD : mix(P.hide, P.hideL, 0.5 + id * 0.5);
    if (d < 0.36) return dark > 0.5 ? P.black : P.crack;
    if (d < 0.6) return mix(P.hideD, P.claw, dark);
    let col = mix(mix(P.hideD, P.hide, 0.35 + id * 0.9), P.hideL, d < 1.1 ? 0.35 : 0);
    if (c.f === 'up') col = mix(col, P.hideL, 0.5);
    return mix(col, P.dark, dark);
  };
  // heavy brow, small deep eyes, slit nose; the 3D jaw hangs over the bottom rows
  const FACE = [
    '................',
    '................',
    '................',
    'b..............b',
    'bbb..........bbb',
    'kbbbb..bb..bbbbk',
    'kkkbbbbbbbbbbkkk',
    'kkeekkbbbbkkeekk',
    'dkkkkdbddbdkkkkd',
    '.ddd..kddk..ddd.',
    'ggkggkgggggkggkg',
    'mtmmttmmmmttmmtm',
    'mtmmmtmmmmtmmmtm',
    'mmmmmmmmmmmmmmmm',
    'mmmmmmmmmmmmmmmm',
    'mmmmmmmmmmmmmmmm'];
  const FC = { b: P.hideL, k: P.black, d: P.hideD, g: P.gum, t: P.tooth, m: P.mouth };
  const spike = (name, x, y, rx, big) => [
    { name, parent: 'body', at: [x, y, 2], rot: [rx, 0, 0], boxes: [{ id: big ? 'spikeA' : 'spikeB', from: [big ? -1 : -0.75, -0.75, -0.5], size: big ? [2, 2, 2] : [1.5, 1.5, 1.5] }] },
    { name: name + '_tip', parent: name, at: [0, 0, big ? 1.25 : 0.75], rot: [-0.3, 0, 0], boxes: [{ id: big ? 'tipA' : 'tipB', from: [-0.5, -0.5, 0], size: [1, 1, big ? 3 : 2] }] },
    ...(big ? [{ name: name + '_point', parent: name + '_tip', at: [0, 0, 2.75], rot: [-0.25, 0, 0], boxes: [{ id: 'point', from: [-0.25, -0.25, 0], size: [0.5, 0.5, 2] }] }] : [])];
  const claws = s => {
    const out = [], k = s === 'r' ? -1 : 1;
    for (let i = 0; i < 3; i++) {
      const nm = 'claw' + i + '_' + s;
      out.push({ name: nm, parent: 'arm_' + s, at: [k, 9.5, -1.4 + i * 1.4], rot: [(i - 1) * 0.14, 0, k * -0.12], boxes: [{ id: 'claw', from: [-0.5, 0, -0.5], size: [1, 3, 1] }] },
        { name: nm + '_tip', parent: nm, at: [0, 2.75, 0], rot: [0, 0, k * 0.35], boxes: [{ id: 'clawtip', from: [-0.25, 0, -0.25], size: [0.5, 2.5, 0.5] }] });
    }
    return out;
  };
  return {
    name: 'dust_lurker', fn: 'lurker', doc: 'Dust Lurker: a wide jaw, spikes down the back, elbow spurs and long digging claws.',
    bones: [
      { name: 'jaw', parent: 'head', at: [0, -2.5, -1], rot: [0.1, 0, 0], boxes: [{ id: 'jaw', from: [-4.5, 0, -5], size: [9, 2.5, 6] }, { id: 'teeth', from: [-4.5, -2, -4.75], size: [9, 2, 0.5] }] },
      { name: 'crest', parent: 'head', at: [0, -8.25, 0], boxes: [{ id: 'crest', from: [-1, -0.25, -2], size: [2, 0.5, 5] }] },
      ...spike('spike1', 0, 3.6, -0.35, true), ...spike('spike2', 0, 6.6, -0.5, true), ...spike('spike3', 0, 9.4, -0.6, false),
      ...spike('spike4', -2.6, 4.8, -0.4, false), ...spike('spike5', 2.6, 4.8, -0.4, false), ...spike('spike6', -2.4, 7.9, -0.5, false), ...spike('spike7', 2.4, 7.9, -0.5, false),
      ...both('spur', (n, s, k) => ({ name: n, parent: 'arm_' + s, at: [k, 3.5, 2], rot: [0.5, 0, 0], boxes: [{ id: 'spur', from: [-0.5, -0.5, -0.5], size: [1, 1, 2.5] }] })),
      ...claws('r'), ...claws('l'),
    ],
    extra: c => {
      switch (c.id) {
        case 'jaw':
          if (c.f === 'up') return [c.y > 9 || c.x < 1 || c.x > 16 ? P.gum : P.mouth];
          if (c.f === 'front') return [c.y === 0 ? P.gum : c.y === 4 ? P.hideD : c.x === 5 && c.y < 4 || c.x === 12 && c.y > 1 || c.x === 6 && c.y === 3 ? P.crack : c.y === 1 ? P.hide : mix(P.hideD, P.hide, 0.3)];
          return [c.side && c.y === 0 ? P.gum : hide({ ...c, p: c.p.map(v => v + 40) })];
        case 'teeth': { // uneven fangs, two tusks at the ends
          if (!c.side) return null;
          if (c.f === 'right' || c.f === 'left') return c.y > 1 ? [P.toothD] : null;
          const len = [4, 3, 0, 2, 2, 0, 0, 3, 0, 0, 3, 0, 0, 2, 2, 0, 3, 4][c.x];
          return 4 - c.y <= len ? [c.y === 3 ? P.toothD : P.tooth] : null;
        }
        case 'crest': return [c.side ? P.hide : c.y % 4 === 0 ? P.hideD : P.hideL];
        case 'claw': return [c.side && c.y < 2 ? P.hideD : c.x ? P.claw : mix(P.claw, P.clawL, 0.35 + c.y * 0.06)];
        case 'clawtip': return [c.side ? mix(P.clawL, P.spikeL, c.y / 5) : P.spikeL];
      }
      const along = c.p[2] / { spikeA: 5, spikeB: 3.5, tipA: 4, tipB: 2.5, spur: 2.5, point: 1 }[c.id] + (c.id.startsWith('tip') ? 0.3 : 0);
      return [mix(c.f === 'down' || c.f === 'right' ? mul(P.spike, 0.75) : P.spike, P.spikeL, along)];
    },
    skin: c => {
      if (c.layer === 'outer') return null;
      if (c.part === 'head' && c.f === 'front') { const k = at(FACE, c.y, c.x); return k === 'e' ? [P.eye, hex('#DCE6B4'), true] : k === '.' ? [hide(c)] : [FC[k], null, 'km'.includes(k)]; }
      if (c.part === 'head' && (c.f === 'right' || c.f === 'left')) { const X = c.f === 'right' ? 15 - c.x : c.x; if (c.y >= 11 && X < 9) return [c.y === 11 ? P.gum : c.y === 12 && X % 2 === 0 ? P.tooth : P.mouth]; }
      if (c.limb === 'arm') return c.f === 'down' ? [P.claw] : [hide(c, c.side ? Math.max(0, (c.y - 11) / 11) * 0.95 : 0)];
      if (c.limb === 'leg') {
        if (c.f === 'down') return [P.black];
        if (c.f === 'front' && c.y >= 21) return [c.x % 3 === 2 ? P.black : c.y === 23 ? P.spikeL : P.clawL];
        return [hide(c, c.side ? Math.max(0, (c.y - 16) / 9) * 0.8 : 0)];
      }
      if (c.part === 'body' && c.f === 'front') { // a sunken belly under two rows of ribs
        const dx = Math.abs(c.x - 7.5);
        if (c.y >= 14 && c.y <= 20 && dx < 4.5 - Math.abs(c.y - 17) * 0.5) return [c.y === 14 ? P.crack : mix(P.dark, P.hideD, (c.y - 14) / 9)];
        if (c.y >= 5 && c.y <= 13 && dx > 1 && dx < 6.5) return [[P.crack2, P.hideL, P.hide][(c.y + (dx > 4 ? 1 : 0)) % 3]];
        if (dx < 1 && c.y >= 4 && c.y <= 13) return [c.y % 3 ? P.hideD : P.crack2];
      }
      return [hide(c)];
    },
  };
})();

// ================================================================== the Hollow
const hollow = (() => {
  const P = { skin: hex('#AEB4C4'), skinL: hex('#D6DAE6'), skinD: hex('#727A92'), deep: hex('#3C4258'), mask: hex('#E6E1D2'), maskL: hex('#FBF8EE'), maskD: hex('#B0AA9A'), maskX: hex('#7D786E'), black: hex('#07070B'),
    blue: hex('#9BE6FF'), blueM: hex('#3FB4FF'), cloth: hex('#262B3E'), clothL: hex('#434B68'), clothD: hex('#141724'), silver: hex('#B4C0D4'), silverD: hex('#6A748A') };
  const G = hex('#54C6FF'), G2 = hex('#1C5E9A'); // glow: the crack itself, its halo
  const lit = k => k === '#' ? [P.blue, G, true] : k === '+' ? [P.blueM, G2, true] : null;
  const V1 = ['.....+#+........', '......+#........', '.......#+.......', '......+##+......', '.....+#.+#+.....', '....+#+..+#+....', '...+#+....#+....', '...#+....+#.....', '..+#......#+....', '..+......+#+....', '..........+#....', '...........+....'];
  const V2 = ['.....+#+', '....+#+.', '.+..#+..', '.#++#...', '.+##+...', '...#+...', '...+#...', '....#+..', '...+#...', '...#+...', '..+#....', '..+.....'];
  const V4 = ['+#......', '.+#+....', '...#....', '...#+...', '...+#.+.', '....##+.', '....#+..', '...+#...', '...#+...', '....+...'];
  const V5 = ['......#+', '.....+#.', '....+#+.', '+...#...', '#+.+#...', '.+##+...', '..#+....', '.+#.....', '..+.....'];
  const V3 = ['.......##.......', '......+##.......', '.......#+.......', '.+#+..+#........', '..+#+.#+...+#+..', '....+##+..+#+...', '......+##+#+....', '.......#++......', '......+#........', '.......#+.......', '.......##+......', '......+#........', '.....+#+........', '....+#+.........'];
  // smooth and eyeless: shallow dents where eyes should be, one long crack running down into the jaw
  const MASK = [
    '...llllllllllll...',
    '.lllllllllll#lllm.',
    '.llllllllll#+llmm.',
    'llllllllllm#llmmmm',
    'llllllllll#+lmmmmm',
    'lllllllllm#mlmmmmm',
    'lmmmmmmlmll#mmmmmm',
    'lllmmmlllm+#+mmmmm',
    'llllllllll#lmmmmmm',
    'lllllllllm#+mmmmmd',
    'mllllllllm##mmmmmd',
    '.mmllllll#+#mmmmd.',
    '.dmmmmmm#xx+#mmdd.',
    '...ddddxxxxxddd...'];
  const JAW = ['l..x#x..xx..mm', 'lllm#+llmllmmd', 'lllll#mllmmmmd', '.mmmm#+mmmmdd.', '..dddd#ddddd..'];
  const MC = { l: P.maskL, m: P.mask, d: P.maskD, x: P.black };
  const fingers = s => {
    const out = [], k = s === 'r' ? -1 : 1;
    for (let i = 0; i < 4; i++) {
      const nm = 'finger' + i + '_' + s, mid = i % 3, L = mid ? 3.5 : 2.5;
      out.push({ name: nm, parent: 'arm_' + s, at: [k * 1.25, 9.75, -1.5 + i], rot: [(i - 1.5) * 0.1, 0, k * -0.1], boxes: [{ id: mid ? 'fingerA' : 'fingerB', from: [-0.5, 0, -0.25], size: [1, L, 0.5] }] },
        { name: nm + '_tip', parent: nm, at: [0, L - 0.25, 0], rot: [0, 0, k * 0.3], boxes: [{ id: mid ? 'tipA' : 'tipB', from: [-0.25, 0, -0.25], size: [0.5, L, 0.5] }] });
    }
    out.push({ name: 'thumb_' + s, parent: 'arm_' + s, at: [k * -0.5, 9, -1.75], rot: [-0.35, 0, k * 0.1], boxes: [{ id: 'tipA', from: [-0.25, 0, -0.25], size: [0.5, 3.5, 0.5] }] });
    return out;
  };
  return {
    name: 'hollow', fn: 'hollow', doc: 'Hollow: the bone mask and its hanging jaw, a bare spine and long fingers.',
    bones: [
      { name: 'mask', parent: 'head', at: [0, 0, 0], boxes: [{ id: 'mask', from: [-4.5, -8.5, -5.25], size: [9, 7, 1] }] },
      { name: 'jaw', parent: 'head', at: [0, -1.75, -3.75], rot: [0.1, 0, 0.09], boxes: [{ id: 'jaw', from: [-3.5, 0.25, -1.5], size: [7, 2.5, 1.5] }] },
      ...[0, 1, 2, 3, 4].map(i => ({ name: 'spine' + i, parent: 'body', at: [0, 2 + i * 2, 2], rot: [-0.35, 0, 0], boxes: [{ id: 'spine', from: [-0.75, -0.5, -0.25], size: [1.5, 1, 1.5] }] })),
      ...fingers('r'), ...fingers('l'),
    ],
    extra: c => {
      switch (c.id) {
        case 'mask': {
          if (c.f === 'back' && at(MASK, c.y, 17 - c.x) === '.') return null;
          if (c.f === 'back') return [P.black];
          if (c.f !== 'front') return [c.f === 'up' ? P.maskL : c.f === 'down' ? P.maskX : c.y > 10 ? P.maskD : P.mask];
          const k = at(MASK, c.y, c.x);
          return lit(k) || (k === '.' ? null : [MC[k], null, true]);
        }
        case 'jaw': {
          if (c.f !== 'front') return [c.f === 'up' ? P.black : c.y > 2 ? P.maskX : P.maskD];
          const k = at(JAW, c.y, c.x);
          return lit(k) || [k === '.' ? (c.y ? P.maskD : P.maskL) : MC[k]];
        }
        case 'spine': return [c.f === 'back' || c.f === 'up' ? P.skinL : P.skinD];
        case 'fingerA': case 'fingerB': return [c.side && c.y >= c.h - 2 ? P.skinL : mix(P.skin, P.deep, c.side ? c.y / c.h * 0.7 : 0.3)];
      }
      return [c.side ? mix(P.deep, P.black, c.y / c.h) : P.black];
    },
    skin: c => {
      const fold = X => X % 5 === 0 ? P.clothD : X % 5 === 2 ? P.clothL : P.cloth;
      if (c.layer === 'outer') {
        if (c.part === 'head') {
          if (c.f === 'front' || c.f === 'down') return null;
          if (c.f === 'up') return [Math.abs(c.x - 7.5) < 1 ? P.clothL : fold(c.x)];
          const X = c.f === 'right' ? 15 - c.x : c.x;
          if (c.f !== 'back' && X < 2) return c.y < 13 ? [P.clothD] : null;
          if (c.y >= 14 && hash(c.gx >> 1, 1, 3) < 0.5) return null; // a ragged hem
          if (c.f === 'back') { // the moon-folk's crescent
            const k = at(['', '', '', '.......ss.......', '.....ssSSss.....', '....sS....Ss....', '....sS..........', '....sS....Ss....', '.....ssSSss.....', '.......ss.......'], c.y, c.x);
            if (k !== '.') return [k === 's' ? P.silverD : P.silver];
          }
          return [c.y === 12 ? P.clothD : fold(c.x + (c.y > 7 ? 1 : 0))];
        }
        if (c.part === 'body') {
          if (c.f === 'up') return [P.cloth];
          if (!c.side) return null;
          if (c.y <= 2 + (c.x * 7 % 5 === 0 ? 2 : 0)) return [c.y === 2 && c.x % 3 === 1 ? P.silver : fold(c.x)];
          if (c.y >= 18) return [c.y === 18 ? P.clothL : c.y === 19 ? (c.f === 'front' && c.x >= 6 && c.x <= 9 ? P.silver : P.silverD) : fold(c.x)];
          const q = Math.abs(c.x - (c.y - 2) * 0.8); // a torn sash
          return c.f === 'front' && q < 1.6 ? [q < 0.8 ? P.clothL : P.cloth] : null;
        }
        if (c.limb === 'leg' && c.side && c.y < 7 + Math.floor(hash(c.gx >> 1, 7, 5) * 10)) return [c.y === 0 ? P.silverD : fold(c.x)];
        if (c.limb === 'arm' && c.side && c.y >= 13 && c.y <= 16) return [c.y === 13 ? P.clothL : c.y === 16 && c.x % 3 ? P.clothD : P.cloth];
        return null;
      }
      if (c.part === 'head') return [P.black];
      const V = { 'body front': [V1, 4], 'body back': [V3, 3], 'arm_l front': [V2, 2], 'arm_r right': [V4, 1], 'arm_r back': [V5, 4], 'arm_l left': [V5, 3], 'leg_l front': [V4, 11], 'leg_r right': [V5, 13], 'leg_r back': [V2, 10] }[c.part + ' ' + c.f];
      const v = V && lit(at(V[0], c.y - V[1], c.x));
      if (v) return v;
      if (c.f === 'down') return [P.deep];
      if (c.part === 'body') {
        const dx = Math.abs(c.x - 7.5);
        if (c.f === 'front') {
          if (c.y >= 5 && c.y <= 13 && dx > 0.6 && dx < 7) return [[P.deep, P.skinL, P.skin][(c.y + (dx > 4 ? 1 : 0)) % 3]];
          if (c.y > 13) return [dx < 4 ? mix(P.deep, P.skinD, (c.y - 13) / 10) : P.skinD];
          return [c.y === 4 ? P.skinL : P.skin];
        }
        if (c.f === 'back') {
          if (c.y >= 4 && c.y <= 9 && dx > 2.5 && dx < 6.5) return [Math.abs(dx - 2.5 - (9 - c.y) * 0.6) < 0.8 ? P.skinD : P.skinL]; // shoulder blades
          return [dx < 2 || c.y > 10 && c.y % 3 === 0 && dx < 7 ? P.skinD : P.skin];
        }
        return [c.side && c.y > 4 && c.y < 14 && c.y % 3 === 0 ? P.deep : P.skin];
      }
      if (c.f === 'up') return [P.skinL];
      if (c.limb === 'arm') return [c.y === 10 || c.y === 11 ? P.skinL : c.y >= 17 ? mix(P.skinD, P.deep, (c.y - 17) / 7) : c.m === 2 || c.m === 3 ? P.skinL : c.m >= 6 ? P.skinD : P.skin];
      if (c.y === 12 || c.y === 13) return [P.skinL];
      return [c.y >= 20 ? (c.f === 'front' && c.x % 3 === 2 ? P.black : P.deep) : c.m === 3 ? P.skinL : c.m >= 6 ? P.skinD : P.skin];
    },
  };
})();

// ================================================================== Lunar Drone Sentinel
const sentinel = (() => {
  const P = { white: hex('#D9DEE4'), lite: hex('#F6F9FB'), panel: hex('#AEB8C3'), grey: hex('#7F8B98'), dark: hex('#3B444F'), black: hex('#171B21'), steel: hex('#939CA6'), cyanM: hex('#37E6FF'), amber: hex('#D9A441') };
  const G = hex('#4FEFFF'), G2 = hex('#1A8CA4');
  const lamp = k => k === '#' ? [hex('#F2FFFF'), G, true] : k === '+' ? [P.cyanM, G2, true] : null;
  // paint rubbed through to the steel, with a dark chipped edge
  const wear = (c, col) => { const s = soft(c.p, 77, 1.7); return s > 0.8 ? P.steel : s > 0.75 ? mix(col, P.dark, 0.45) : mix(col, P.grey, Math.max(0, soft(c.p, 5, 5) - 0.5) * 0.6); };
  const FACE = [
    'wwwwwwwwwwwwwwww',
    'wpwwwwwllwwwwwpw',
    'wpwwwwwllwwwwwpw',
    'wpddddddddddddpw',
    'wdkkkkkkkkkkkkdw',
    'wk+##########+kw',
    'dk+##########+kd',
    'wk++++++++++++kw',
    'wdkkkkkkkkkkkkdw',
    'wpddpwwwwwwpddpw',
    'wpwwpddddddpwwpw',
    'ppwwdkgkkgkdwwpp',
    'gpwwdkgkkgkdwwpg',
    'gppwpddddddpwppg',
    'dgppppppppppppgd',
    'ddggggggggggggdd'];
  const ribs = y => y % 3 === 0 ? P.black : y % 3 === 1 ? P.grey : P.dark;
  const JET = ['pppppppppppp', 'pwwwwppwwwwp', 'pwddwppwddwp', 'pwwwwppwwwwp', 'pddddppddddp', 'pwwwwkkwwwwp', 'pddddkkddddp', 'pwwwwkkwwwwp', 'pddddppddddp', 'pwwwwppwwwwp', 'paaaappaaaap', 'gggggggggggg'];
  const NAPE = ['', '', '..pppppppppppp..', '..p..........p..', '..p.dddddddd.p..', '..p..........p..', '..p.dddddddd.p..', '..p..........p..', '..p.dddddddd.p..', '..p..........p..', '..pppp.++.pppp..', '.....p....p.....', '.....pppppp.....'];
  return {
    name: 'lunar_sentinel', fn: 'sentinel', doc: 'Lunar Drone Sentinel: visor hood, ear pods and antenna, shoulder plates, thruster pack, calf jets, knee plates.',
    bones: [
      { name: 'helm', parent: 'head', at: [0, 0, 0], boxes: [{ id: 'hood', from: [-4, -6.5, -4.5], size: [8, 0.5, 1] }, { id: 'chin', from: [-2, -3, -4.5], size: [4, 2, 1] }, { id: 'pod', from: [-5, -5.5, -1.5], size: [1, 3, 3] }, { id: 'pod', from: [4, -5.5, -1.5], size: [1, 3, 3] },
        { id: 'mast', from: [4.25, -11.5, -0.25], size: [0.5, 6, 0.5] }, { id: 'tip', from: [4, -12.5, -0.5], size: [1, 1, 1] }, { id: 'stub', from: [-4.75, -8, -0.25], size: [0.5, 2.5, 0.5] }] },
      ...both('plate', (n, s, k) => ({ name: n, parent: 'arm_' + s, at: [k, 0, 0], rot: [0, 0, k * 0.1], boxes: [{ id: 'plate', from: [s === 'r' ? -3.25 : -1.25, -2.5, -2.75], size: [4.5, 3, 5.5] }, { id: 'lip', from: [s === 'r' ? -3.75 : 2.75, -1, -2], size: [1, 3, 4] }] })),
      { name: 'core', parent: 'body', at: [0, 0, -2], boxes: [{ id: 'core', from: [-2, 2, -0.5], size: [4, 4, 1] }] },
      { name: 'jetpack', parent: 'body', at: [0, 0, 2], boxes: [{ id: 'jet', from: [-3, 1, 0], size: [6, 6, 2] }] },
      ...both('nozzle', (n, s, k) => ({ name: n, parent: 'jetpack', at: [k * 1.75, 6.75, 1.25], rot: [0.3, 0, k * -0.1], boxes: [{ id: 'nozzle', from: [-1, 0, -1], size: [2, 2.5, 2] }] })),
      ...both('calf', (n, s) => ({ name: n, parent: 'leg_' + s, at: [0, 6.5, 2], boxes: [{ id: 'calf', from: [-1, 0, -0.25], size: [2, 3.5, 1.5] }] })),
      ...both('knee', (n, s) => ({ name: n, parent: 'leg_' + s, at: [0, 4.5, -2], boxes: [{ id: 'knee', from: [-1.5, 0, -0.5], size: [3, 2, 1] }] })),
    ],
    extra: c => {
      switch (c.id) {
        case 'hood': return [c.f === 'up' ? P.panel : P.dark];
        case 'chin': return [c.f === 'front' ? (c.y === 0 || c.y === 3 || c.x === 0 || c.x === 7 ? P.grey : c.x % 2 ? P.black : P.dark) : P.grey];
        case 'pod': { const r = Math.hypot(c.x - 2.5, c.y - 2.5); return c.f === 'right' || c.f === 'left' ? (r < 1 ? lamp('#') : [r < 2 ? P.black : r < 3 ? P.grey : P.panel]) : [P.dark]; }
        case 'mast': case 'stub': return [c.side && c.y % 4 === 3 ? P.steel : P.dark];
        case 'tip': return lamp('#');
        case 'plate':
          if (c.f === 'down') return [P.black];
          if (c.f === 'up') return [c.x === 0 || c.y === 0 || c.x === c.w - 1 || c.y === c.h - 1 ? P.panel : c.x === 4 ? P.grey : (c.x === 2 || c.x === 6) && (c.y === 2 || c.y === 8) ? P.dark : wear({ p: [c.x / 2 + 20, 1, c.y / 2] }, P.white)];
          return [c.y === 5 ? P.dark : c.y === 4 ? P.amber : c.x === 0 || c.x === c.w - 1 ? P.panel : c.y === 2 && c.x % 4 === 1 ? P.grey : wear({ p: [c.x / 2 + 30, c.y / 2, c.f.length] }, P.white)];
        case 'lip': return [c.side && c.y >= 4 ? P.grey : c.side && c.y === 3 ? P.dark : P.panel];
        case 'core': { if (c.f !== 'front') return [P.dark]; const r = Math.hypot(c.x - 3.5, c.y - 3.5); return r < 1.6 ? lamp('#') : r < 2.7 ? lamp('+') : [r < 3.8 ? P.black : P.grey]; }
        case 'jet': return [c.f === 'back' ? { p: P.panel, w: P.white, d: P.dark, k: P.black, a: P.amber, g: P.grey }[at(JET, c.y, c.x)] : c.side && c.y % 4 === 3 ? P.dark : P.panel];
        case 'nozzle': return c.f === 'down' ? (c.x % 3 && c.y % 3 ? lamp('#') : [P.black]) : [c.y === 4 ? P.black : c.y === 3 ? P.steel : P.dark];
        case 'calf': return c.f === 'down' ? lamp('#') : c.f === 'back' && c.y === 6 ? lamp('+') : [c.y % 3 === 2 ? P.black : P.grey];
        case 'knee': return [c.f === 'front' && c.y === 3 ? P.grey : c.f === 'front' && c.x === 0 ? P.panel : P.white];
      }
      throw new Error(c.id);
    },
    skin: c => {
      if (c.layer === 'outer') return null;
      const w = wear(c, P.white);
      if (c.part === 'head') {
        if (c.f === 'front') { const k = at(FACE, c.y, c.x); return lamp(k) || [{ w, l: P.lite, p: P.panel, d: P.dark, k: P.black, g: P.grey }[k]]; }
        if (c.f === 'down') return [P.dark];
        if (c.f === 'up') return [Math.abs(c.x - 7.5) < 1 ? P.grey : Math.abs(c.x - 7.5) < 3 ? P.lite : c.y === 8 || c.x === 2 || c.x === 13 ? P.panel : w];
        if (c.y >= 14) return [P.grey];
        if (c.f === 'back') { const k = at(NAPE, c.y, c.x); return lamp(k) || [k === 'p' ? P.grey : k === 'd' ? P.dark : w]; }
        const X = c.f === 'right' ? 15 - c.x : c.x;
        if (X < 4 && c.y >= 4 && c.y <= 8) return c.y >= 5 && c.y <= 7 && X < 3 ? lamp(c.y === 7 || X === 2 ? '+' : '#') : [P.black]; // the visor wraps round
        return [c.y === 3 || c.y === 11 || X === 12 ? P.grey : w];
      }
      if (c.part === 'body') {
        if (!c.side) return [c.f === 'up' ? P.dark : P.black];
        if (c.y >= 14 && c.y <= 20) return [ribs(c.y - 14)];
        if (c.y >= 21) return [c.y === 21 ? P.lite : c.f === 'front' && Math.abs(c.x - 7.5) < 2 ? P.dark : P.panel];
        if (c.y === 13 || c.y === 0) return [c.y ? P.grey : P.dark];
        if (c.f === 'front') { const dx = Math.abs(c.x - 7.5); return [Math.abs(dx - 5 + Math.max(0, c.y - 9) * 0.7) < 0.6 ? P.grey : dx > 6 && c.y === 2 ? P.dark : c.y === 12 && dx < 2 ? P.amber : w]; }
        return [c.y === 7 ? P.grey : c.f !== 'back' && (c.x === 3 || c.x === 4) && c.y > 8 ? P.dark : w];
      }
      if (c.limb === 'arm') {
        if (!c.side) return [c.f === 'up' ? P.dark : P.black];
        if (c.y >= 19) return [c.y === 19 ? P.grey : c.x % 2 ? P.black : P.dark];
        if (c.y >= 9 && c.y <= 11) return [ribs(c.y)];
        if (c.out && c.y >= 13 && c.y <= 17 && (c.x === 3 || c.x === 4)) return lamp(c.y === 13 || c.y === 17 ? '+' : '#');
        return [c.y === 12 || c.y === 18 || c.x === 0 || c.x === 7 ? P.panel : c.y === 15 && !c.out ? P.grey : w];
      }
      if (c.f === 'down') return c.x >= 2 && c.x <= 5 && c.y >= 2 && c.y <= 5 ? lamp('#') : [P.black];
      if (c.f === 'up') return [P.dark];
      if (c.y >= 18) return [c.y === 18 ? P.lite : c.y === 19 ? P.grey : c.y === 23 || c.f === 'front' && c.x % 7 === 0 ? P.black : P.dark];
      if (c.y >= 9 && c.y <= 12) return [ribs(c.y)];
      return [c.x === 0 || c.x === 7 ? P.panel : c.y === 5 || c.y === 15 ? P.grey : c.out && c.y === 3 && c.x > 1 && c.x < 6 ? P.amber : w];
    },
  };
})();

const MOBS = [astronaut, lurker, hollow, sentinel];
for (const m of MOBS) m.tex = paint(m);
module.exports = { MOBS };
if (require.main === module) {
  for (const m of MOBS) {
    PNG.write(path.join(OUT, m.name + '.png'), TW, TH, m.tex.tex);
    PNG.write(path.join(OUT, m.name + '_glow.png'), TW, TH, m.tex.glow);
  }
  const src = `package com.projecthero.mod.client.space.mob;

import java.util.function.Consumer;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * v0.18.2: the Moon mobs' 3D parts, hung on the player model's limbs so they move with them. Generated with the skins by
 * {@code scratchpad/moon_mobs_v2.js}: change them there. The skin is the upper half of a 64x128 texture (painted at 2x), the parts the lower.
 */
public final class MoonMobMeshes {
	private MoonMobMeshes() {
	}

	public static ModelLayerLocation layer(String name) {
		return new ModelLayerLocation(ProjectHeroMod.id(name), "main");
	}

	static void initialize() {
${MOBS.map(m => `\t\tregister("${m.name}", MoonMobMeshes::${m.fn});`).join('\n')}
	}

	private static void register(String name, Consumer<PartDefinition> parts) {
		EntityModelLayerRegistry.registerModelLayer(layer(name), () -> {
			MeshDefinition mesh = PlayerModel.createMesh(CubeDeformation.NONE, false);
			parts.accept(mesh.getRoot());
			return LayerDefinition.create(mesh, 64, 128);
		});
	}

${MOBS.map(java).join('\n')}}
`;
  fs.writeFileSync(path.join(ROOT, 'src/client/java/com/projecthero/mod/client/space/mob/MoonMobMeshes.java'), src);
  console.log('4 mobs written');
}
