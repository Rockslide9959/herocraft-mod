// v0.18.2 Moon update: the three Moon mobs' 64x64 player skins + emissive maps -> textures/entity/space/<name>(_glow).png
// node scratchpad/moon_v0182_skins.js   (previews: node scratchpad/skin_views.js <skin.png> <out.png>)
'use strict';
const fs = require('fs'), path = require('path'), PNG = require('./pnglib.js');
const OUT = path.join(__dirname, '..', 'src', 'main', 'resources', 'assets', 'projecthero', 'textures', 'entity', 'space');
const hex = h => [1, 3, 5].map(i => parseInt(h.slice(i, i + 2), 16));
const mix = (a, b, t) => a.map((v, i) => v + (b[i] - v) * t);
const mul = (c, k) => c.map(v => v * k);
function hash(x, y, s) { let h = (x * 374761393 + y * 668265263 + s * 1442695041) | 0; h = Math.imul(h ^ (h >>> 13), 1274126177); return ((h ^ (h >>> 16)) >>> 0) / 4294967296; }
const PARTS = {
  head: [[0, 0], [32, 0], [8, 8, 8]], body: [[16, 16], [16, 32], [8, 12, 4]], arm_r: [[40, 16], [40, 32], [4, 12, 4]],
  arm_l: [[32, 48], [48, 48], [4, 12, 4]], leg_r: [[0, 16], [0, 32], [4, 12, 4]], leg_l: [[16, 48], [0, 48], [4, 12, 4]],
};
// smooth blotches over the whole texture (value noise), 0..1
function blot(x, y, s, size) {
  const fx = x / size, fy = y / size, ix = Math.floor(fx), iy = Math.floor(fy), sm = t => t * t * (3 - 2 * t), u = sm(fx - ix), v = sm(fy - iy);
  return (hash(ix, iy, s) * (1 - u) + hash(ix + 1, iy, s) * u) * (1 - v) + (hash(ix, iy + 1, s) * (1 - u) + hash(ix + 1, iy + 1, s) * u) * v;
}
function paint(name, unit) {
  const tex = Buffer.alloc(64 * 64 * 4), glow = Buffer.alloc(64 * 64 * 4);
  const put = (b, x, y, c) => { const i = (y * 64 + x) * 4; for (let k = 0; k < 3; k++) b[i + k] = Math.max(0, Math.min(255, Math.round(c[k]))); b[i + 3] = 255; };
  for (const [part, [base, outer, [w, h, d]]] of Object.entries(PARTS)) for (const layer of ['base', 'outer']) {
    const [U, V] = layer === 'base' ? base : outer;
    const F = { up: [d, 0, w, d], down: [d + w, 0, w, d], right: [0, d, d, h], front: [d, d, w, h], left: [d + w, d, d, h], back: [2 * d + w, d, w, h] };
    for (const [f, [du, dv, fw, fh]] of Object.entries(F)) for (let y = 0; y < fh; y++) for (let x = 0; x < fw; x++) {
      const gx = U + du + x, gy = V + dv + y, side = f !== 'up' && f !== 'down';
      // m: 0 at the part's outer side, going inward, so both arms/legs mirror each other
      const c = { part, layer, f, x, y, w: fw, h: fh, gx, gy, side, limb: part.slice(0, 3), m: part.endsWith('_l') ? fw - 1 - x : x,
        out: (part.endsWith('_r') && f === 'right') || (part.endsWith('_l') && f === 'left') };
      const r = unit(c);
      if (!r) continue;
      let [col, g, flat] = r;
      if (col) {
        // shaded like a round limb: light from the upper front, edges and undersides fall off, soft hue shift into the shadows
        const ex = Math.abs((x + 0.5) / fw - 0.5) * 2;
        let k = f === 'up' ? 1.1 : f === 'down' ? 0.62 : (f === 'front' ? 1.04 : f === 'back' ? 0.92 : 0.95) * (1.03 - 0.17 * ex * ex) * (1.06 - 0.17 * (y / fh));
        if (flat) k = 1;
        k *= 1 + (hash(gx, gy, 9) - 0.5) * (flat ? 0 : 0.07);
        const lit = mul(col, k);
        put(tex, gx, gy, k < 1 && !flat ? mix(lit, [lit[0] * 0.92, lit[1] * 0.96, lit[2] * 1.08], Math.min(1, (1 - k) * 2)) : lit);
      }
      if (g) put(glow, gx, gy, g);
    }
  }
  fs.mkdirSync(OUT, { recursive: true });
  PNG.write(path.join(OUT, name + '.png'), 64, 64, tex);
  PNG.write(path.join(OUT, name + '_glow.png'), 64, 64, glow);
}
const at = (map, y, x) => (map[y] || '')[x] || '.';

// ------------------------------------------------------------------ Lost Astronaut
{
  const P = { suit: hex('#CFCCC2'), fold: hex('#98968F'), deep: hex('#6A6A68'), dust: hex('#8E877A'), orange: hex('#C8632A'), red: hex('#A22F24'), blue: hex('#2F4C86'),
    metal: hex('#80868E'), metalD: hex('#454A52'), black: hex('#15161A'), gold: hex('#B98B32'), goldL: hex('#F0CE78'), goldD: hex('#6B4A18'),
    flesh: hex('#76846C'), fleshD: hex('#49553F'), bone: hex('#CFC8AC'), eye: hex('#E9F6B8'), blood: hex('#4E2620') };
  // g gold visor, G its highlight, d its shade, c crack, k hole, f/F flesh, e eye, b teeth, s shell, r rim
  const VISOR = ['ssssssss', 'srrrrrrs', 'rGGgcgdr', 'rGgckkcr', 'rgckfekr', 'rgdcfFkr', 'rddgcbkr', 'srrrrrrs'];
  const VC = { s: P.suit, r: P.metalD, G: P.goldL, g: P.gold, d: P.goldD, c: hex('#F4EBD0'), k: P.black, f: P.flesh, F: P.fleshD, e: P.eye, b: P.bone };
  const worn = (c, col, s) => { const b = blot(c.gx, c.gy, s, 3.2); const t = c.side ? c.y / c.h : 0; return mix(col, P.dust, Math.max(0, b - 0.5) * 1.1 + (c.limb === 'leg' ? t * 0.45 : t * 0.1)); };
  paint('lost_astronaut', c => {
    const suit = worn(c, P.suit, 11);
    if (c.layer === 'outer') {
      if (c.part === 'head') {
        if (c.f === 'front') { const k = at(VISOR, c.y, c.x); if (k === 'k' || k === 'f' || k === 'F' || k === 'e' || k === 'b') return null; return [k === 's' ? suit : VC[k], null, k !== 's']; }
        if (c.f === 'down') return null;
        if (c.f === 'up') return [c.x === 0 || c.x === 7 ? P.fold : Math.abs(c.x - 3.5) < 1 ? worn(c, P.orange, 5) : suit];
        if (c.y === 7) return [P.metal];
        if (c.f !== 'back' && c.y >= 2 && c.y <= 5) { const q = c.f === 'right' ? 7 - c.x : c.x; if (q <= 1) return [P.metalD]; if (q >= 3 && q <= 5 && c.y >= 3) return [q === 4 && c.y === 4 ? P.black : P.metal]; }
        return [c.y === 0 ? mix(suit, [255, 255, 255], 0.2) : suit];
      }
      if (c.part === 'body') {
        if (c.f === 'back') { // the life-support pack: two tanks, the ruptured one venting, a valve wheel
          if (c.y > 9) return null;
          if (c.x === 0 || c.x === 7) return [P.fold];
          if (c.y === 0 || c.y === 9) return [P.metalD];
          if (c.x === 3 || c.x === 4) return [c.y >= 2 && c.y <= 3 ? P.red : c.y === 6 ? P.gold : P.metalD];
          if (c.x === 6 && c.y >= 4 && c.y <= 5) return [P.black];
          return [c.y === 2 || c.y === 7 ? P.orange : c.x === 1 || c.x === 5 ? mix(P.suit, [255, 255, 255], 0.25) : P.fold];
        }
        if (c.f === 'front') {
          if (c.y >= 4 && c.y <= 7 && c.x >= 2 && c.x <= 5) { // chest control box, one lamp still blinking red
            if (c.y === 4 || c.y === 7) return [P.metal];
            if (c.y === 5 && c.x === 5) return [hex('#FF4A36'), hex('#C8301F'), true];
            return [c.y === 5 ? P.metalD : c.x % 2 ? P.black : P.metal];
          }
          if (c.y === 0) return [P.metal];
          if ((c.x === 1 || c.x === 6) && c.y < 4) return [c.y % 2 ? P.metalD : P.metal]; // hoses
          return null;
        }
        if (!c.side) return null;
        return c.y === 0 ? [P.metal] : c.y >= 9 && c.y <= 10 ? [P.metalD] : null;
      }
      if (c.limb === 'arm' && c.side) { if (c.y === 8) return [P.metal]; if (c.y <= 1) return [suit]; if (c.y >= 9) return [worn(c, P.fold, 3)]; return null; }
      if (c.limb === 'leg' && c.side) { if (c.y >= 9) return [c.y === 11 ? P.black : c.y === 9 ? P.metalD : worn(c, P.fold, 3)]; if (c.y >= 4 && c.y <= 5 && c.f === 'front') return [worn(c, P.metal, 4)]; return null; }
      return null;
    }
    if (c.part === 'head') {
      if (c.f === 'front') {
        const k = at(VISOR, c.y, c.x);
        if (k === 'e') return [P.eye, hex('#C4D880'), true];
        if (c.y === 4 && c.x === 2) return [P.black];
        if (k === 'k') return [mix(P.black, P.fleshD, 0.35)];
        if (k === 'b' || (c.y === 6 && c.x % 2)) return [P.bone];
        if (k === 'f') return [P.flesh];
        return [P.fleshD];
      }
      return [c.f === 'down' ? P.metalD : P.fleshD];
    }
    if (!c.side) return [c.f === 'up' ? suit : P.black];
    // tears: rotten flesh with a dark torn edge and an old stain round it
    const tear = (x, y, r) => { const q = Math.hypot(c.x - x, (c.y - y) * 0.8); return q < r ? [q < r * 0.55 ? P.flesh : P.fleshD] : q < r + 0.8 ? [P.black] : q < r + 1.6 ? [mix(suit, P.blood, 0.55)] : null; };
    let t = null;
    if (c.part === 'arm_l' && c.f === 'front') t = tear(1.5, 6, 1.1);
    if (c.part === 'leg_r' && c.f === 'front') t = tear(2, 7, 1.2);
    if (c.part === 'body' && c.f === 'right') t = tear(2, 6.5, 1.2);
    if (c.part === 'body' && c.f === 'front') t = tear(6.6, 9.4, 0.9);
    if (t) return t;
    if (c.part === 'body') {
      if (c.f === 'front' && c.y >= 1 && c.y <= 2 && (c.x === 2 || c.x === 3)) return [c.y === 1 ? P.blue : c.x === 2 ? P.red : P.suit]; // mission patch
      if (c.y === 9) return [P.metalD];
      if (c.y === 3 || c.y === 8) return [mix(suit, P.fold, 0.7)];
      return [suit];
    }
    if (c.limb === 'arm') { if (c.y === 2 || c.y === 3) return [worn(c, P.orange, 5)]; if (c.y === 5 || c.y === 7) return [mix(suit, P.deep, 0.45)]; return [c.y >= 9 ? P.fold : suit]; }
    if (c.y === 2 && c.out) return [worn(c, P.orange, 5)];
    return [c.y === 4 || c.y === 6 ? mix(suit, P.deep, 0.45) : suit];
  });
}

// ------------------------------------------------------------------ Dust Lurker
{
  const P = { hide: hex('#B9B4A8'), hideL: hex('#DDD9CE'), hideD: hex('#7D786F'), deep: hex('#4A4642'), shell: hex('#8B867C'), shellL: hex('#C9C4B7'), shellD: hex('#57534D'),
    claw: hex('#2C2A2B'), clawL: hex('#6C6660'), mouth: hex('#3A1E22'), gum: hex('#7C3F42'), tooth: hex('#EFE9D6'), eye: hex('#F4F7E4'), black: hex('#191719') };
  const FACE = ['hhhhhhhh', 'lhhllhhl', 'ddhddhdd', 'keedheek'.replace('h', 'd'), 'dkkhhkkd', 'gtgtgtgt', 'mmmmmmmm', 'tgtgtgtg'];
  const FC = { h: P.hide, l: P.hideL, d: P.hideD, k: P.black, g: P.gum, t: P.tooth, m: P.mouth };
  const hide = c => { const b = blot(c.gx, c.gy, 21, 2.6); return b < 0.38 ? mix(P.hide, P.hideD, 0.6) : b > 0.66 ? P.hideL : P.hide; };
  // overlapping shell bands, light lip and dark under-edge
  const band = (c, n) => { const k = (c.y + (Math.abs(c.x - (c.w - 1) / 2) > c.w * 0.3 ? 1 : 0)) % n; return k === 0 ? P.shellL : k === n - 1 ? P.shellD : mix(P.shell, P.hide, blot(c.gx, c.gy, 4, 2) * 0.5); };
  paint('dust_lurker', c => {
    if (c.layer === 'outer') {
      if (c.part === 'head') { // a low shell cap with a brow ridge over the eyes
        if (c.f === 'up') return [(c.x === 3 || c.x === 4) ? P.shellD : band({ ...c, y: c.y }, 3)];
        if (c.f === 'down') return null;
        if (c.f === 'front') return c.y <= 1 || (c.y === 2 && (c.x < 1 || c.x > 6)) ? [c.y === 1 ? P.shellD : P.shellL] : c.y === 5 && (c.x === 0 || c.x === 7) || c.y === 6 && (c.x === 0 || c.x === 7) ? [P.clawL] : null;
        if (c.f === 'back') return [band(c, 3)];
        return c.y <= 3 || (c.f === 'right' ? c.x < 4 : c.x > 3) ? [band(c, 3)] : null;
      }
      if (c.part === 'body') { if (c.f === 'back') return [c.x === 3 || c.x === 4 ? (c.y % 3 === 0 ? P.shellL : P.shellD) : band(c, 3)]; if (c.f === 'front' || !c.side) return c.f === 'up' ? [P.shell] : null; return (c.f === 'right' ? c.x < 2 : c.x > 1) ? [band(c, 3)] : null; }
      if (c.limb === 'arm') { // plated shoulders, then heavy digging claws
        if (c.f === 'up') return [P.shellL];
        if (c.f === 'down') return [P.claw];
        if (c.y <= 3) return [band(c, 4)];
        if (c.y >= 7) { if (c.y === 7) return [P.shellL]; if (c.y >= 10) return c.x % 2 ? null : [c.y === 11 ? P.clawL : P.claw]; return [c.x % 2 ? P.claw : mix(P.claw, P.clawL, 0.5)]; }
        return null;
      }
      if (c.side && c.y >= 4 && c.y <= 6 && c.f === 'front') return [c.y === 4 ? P.shellL : c.y === 6 ? P.shellD : P.shell];
      return null;
    }
    if (c.part === 'head' && c.f === 'front') { const k = at(FACE, c.y, c.x); return k === 'e' ? [P.eye, hex('#E6EECB'), true] : [FC[k]]; }
    if (c.f === 'down') return [P.deep];
    if (c.part === 'body' && c.f === 'front') { // a sunken ribbed belly
      if (c.y >= 2 && c.y <= 9 && c.x >= 1 && c.x <= 6) return [c.y % 2 ? P.hideL : c.x === 3 || c.x === 4 ? P.deep : P.hideD];
      return [hide(c)];
    }
    if (c.limb === 'arm' && c.y >= 8) return [mix(P.deep, P.claw, 0.5)];
    if (c.limb === 'leg' && c.side && c.y >= 9) return [c.y === 11 && c.f === 'front' && c.x % 2 ? P.clawL : c.y >= 10 ? P.claw : P.hideD];
    return [hide(c)];
  });
}

// ------------------------------------------------------------------ the Hollow
{
  const P = { skin: hex('#B4B9C6'), skinL: hex('#DADDE6'), skinD: hex('#777E93'), deep: hex('#454B60'), mask: hex('#E9E6DB'), maskL: hex('#FBFAF3'), maskD: hex('#A9A69F'),
    black: hex('#08080C'), blue: hex('#58C4FF'), blueD: hex('#245C96'), cloth: hex('#262A3A'), clothL: hex('#3E455C'), clothD: hex('#151824'), silver: hex('#A4AFC2') };
  // the boss's face: long thin eyes, a mouth from ear to ear. l light, m mask, d shade, k black, t tooth, c blue crack
  const MASK = ['mllllllm', 'lllllclm', 'kkkmckkk', 'dmkmmkmd', 'kmmmmmmk', 'ktktktkt', 'kkkkkkkk', 'tktktktk'];
  const crack = c => { const line = (a, b, s) => Math.abs(c.x - (a + Math.sin((c.y + s) * 1.35) * 1.1 + b * c.y)) < 0.5;
    return (c.part === 'body' && c.f === 'front' && c.y < 7 && line(4.4, -0.25, 1)) || (c.part === 'body' && c.f === 'back' && line(3.2, 0.15, 0)) || (c.part === 'arm_l' && c.f === 'front' && c.y > 3 && line(1.2, 0.05, 2)) || (c.part === 'arm_r' && c.f === 'right' && c.y < 8 && line(1.8, 0, 0)) || (c.part === 'leg_l' && c.f === 'left' && c.y < 7 && line(1.5, 0, 1)); };
  const BC = P.blueD.map(v => v * 0.9);
  paint('hollow', c => {
    if (c.layer === 'outer') {
      if (c.part === 'head') {
        if (c.f === 'front') { const k = at(MASK, c.y, c.x); if (k === 'c') return [P.blue, BC, true]; return [{ l: P.maskL, m: P.mask, d: P.maskD, k: P.black, t: P.maskL }[k], null, k === 'k']; }
        if (c.f === 'down') return null;
        if (c.f === 'up') return c.y >= 6 ? [P.mask] : [Math.abs(c.x - 3.5) < 1 ? P.clothL : P.cloth];
        const q = c.f === 'right' ? 7 - c.x : c.f === 'left' ? c.x : 9; // q = distance behind the mask
        if (q === 0) return [c.y >= 4 ? (c.y === 5 ? P.black : P.maskD) : P.mask];
        if (q === 1 && c.y <= 6) return [P.maskD];
        return c.y <= 6 || hash(c.gx, 1, 3) < 0.5 ? [c.f === 'back' && c.y === 3 ? P.silver : c.x % 3 === 0 ? P.clothD : P.cloth] : null; // hood
      }
      if (c.part === 'body') {
        if (c.f === 'up') return [P.cloth];
        if (!c.side) return null;
        if (c.y <= 1) return [c.y === 1 && hash(c.gx, 2, 3) < 0.4 ? P.silver : P.cloth]; // the collar of old moon-folk silver
        if (c.y >= 9) return [c.y === 9 ? (c.f === 'front' && (c.x === 3 || c.x === 4) ? P.silver : P.clothL) : c.x % 3 === 0 ? P.clothD : P.cloth];
        return c.f === 'front' && Math.abs(c.x - c.y * 0.75) < 0.8 ? [P.clothL] : null;
      }
      if (c.limb === 'leg' && c.side && c.y < 4 + Math.floor(hash(c.gx, 7, 5) * 5)) return [c.x % 3 === 0 ? P.clothD : c.y === 0 ? P.clothL : P.cloth]; // ragged skirt
      if (c.limb === 'arm' && c.side && (c.y === 7 || c.y === 8)) return [c.y === 7 ? P.clothL : P.cloth];
      return null;
    }
    if (crack(c)) return [P.blue, BC, true];
    if (c.part === 'head') return [c.f === 'front' ? P.deep : c.f === 'down' ? P.deep : P.skinD];
    if (c.f === 'down') return [c.limb === 'leg' ? P.deep : P.skinD];
    if (c.part === 'body' && (c.f === 'front' || c.f === 'back')) {
      if (c.f === 'back') return [c.x === 3 || c.x === 4 ? (c.y % 2 ? P.skinL : P.skinD) : c.y === 2 && c.x !== 0 && c.x !== 7 ? P.skinL : P.skin];
      if (c.y >= 3 && c.y <= 7) return [c.x === 3 || c.x === 4 ? (c.y < 6 ? P.skin : P.deep) : c.y % 2 ? P.skinL : P.skinD]; // ribs over a hollow belly
      return [c.y >= 8 ? P.skinD : P.skin];
    }
    if (c.limb === 'arm') { if (c.y >= 10) return [c.x % 2 ? P.black : P.deep]; if (c.y === 5) return [P.skinL]; return [c.y >= 8 ? mix(P.skinD, P.deep, (c.y - 8) / 2) : c.m === 1 ? P.skinL : P.skin]; }
    if (c.limb === 'leg') return [c.y === 6 ? P.skinL : c.y >= 10 ? P.deep : c.m === 1 ? P.skin : mix(P.skin, P.skinD, 0.5)];
    return [P.skin];
  });
}
console.log('3 skins painted');
