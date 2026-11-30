// v0.17.7 space travel, phase 3: every asset of the space mobs, the Ares Colossus and the new gear, reproducibly.
//   - the four mob skins (64x64 player skins) + their _glow.png emissive maps          textures/entity/space/
//   - the Ares Colossus: GeckoLib geometry, animations, texture + glowmask              geo/, animations/, textures/entity/
//   - item icons (Star Alloy tools + armour, Ares Charm, Ares Crystal Core, Helium-3 Reactor Cell), the Star Alloy armour layers
//   - item models (spawn eggs use the vanilla template), recipes, loot tables, sounds.json entries, lang (merged key by key)
// node scratchpad/space_v0177_phase3_assets.js
'use strict';
const fs = require('fs');
const path = require('path');
const PNG = require('./pnglib.js');

const RES = path.join(__dirname, '..', 'src', 'main', 'resources');
const A = path.join(RES, 'assets', 'projecthero');
const D = path.join(RES, 'data', 'projecthero');
const mk = p => fs.mkdirSync(path.dirname(p), { recursive: true });
const json = (p, o) => { mk(p); fs.writeFileSync(p, JSON.stringify(o, null, 2) + '\n'); };

// ------------------------------------------------------------------ shared helpers
function hash(x, y, s) { let h = (x * 374761393 + y * 668265263 + s * 1442695041) | 0; h = Math.imul(h ^ (h >>> 13), 1274126177); return ((h ^ (h >>> 16)) >>> 0) / 4294967296; }
const clamp = v => Math.max(0, Math.min(255, Math.round(v)));
const hex = h => [parseInt(h.slice(1, 3), 16), parseInt(h.slice(3, 5), 16), parseInt(h.slice(5, 7), 16)];
const mix = (a, b, t) => [a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t];
const mul = (c, k) => [c[0] * k, c[1] * k, c[2] * k];
function img(W, H) { return { W, H, px: Buffer.alloc(W * H * 4) }; }
function set(im, x, y, c, a = 255) { x = Math.floor(x); y = Math.floor(y); if (x < 0 || y < 0 || x >= im.W || y >= im.H || !c) return; const i = (y * im.W + x) * 4; im.px[i] = clamp(c[0]); im.px[i + 1] = clamp(c[1]); im.px[i + 2] = clamp(c[2]); im.px[i + 3] = clamp(c.length > 3 ? c[3] : a); }
function get(im, x, y) { const i = (y * im.W + x) * 4; return [im.px[i], im.px[i + 1], im.px[i + 2], im.px[i + 3]]; }
function save(im, rel) { const p = path.join(A, 'textures', rel + '.png'); mk(p); PNG.write(p, im.W, im.H, im.px); }

// ================================================================== 1. mob skins
// The player rig: each part's base and outer UV block, its dims (w, h, d).
const PARTS = {
  head: { uv: [0, 0], outer: [32, 0], dims: [8, 8, 8] },
  body: { uv: [16, 16], outer: [16, 32], dims: [8, 12, 4] },
  arm_r: { uv: [40, 16], outer: [40, 32], dims: [4, 12, 4] },
  arm_l: { uv: [32, 48], outer: [48, 48], dims: [4, 12, 4] },
  leg_r: { uv: [0, 16], outer: [0, 32], dims: [4, 12, 4] },
  leg_l: { uv: [16, 48], outer: [0, 48], dims: [4, 12, 4] },
};
function faceRects(w, h, d) {
  return { up: [d, 0, w, d], down: [d + w, 0, w, d], east: [0, d, d, h], north: [d, d, w, h], west: [d + w, d, d, h], south: [2 * d + w, d, w, h] };
}
// ctx: part, layer ('base'|'outer'), f (face), x, y (pixel in the face image, y down), w, h (face size), side (+1 left / -1 right part),
// u = x/(w-1) (0..1 across the face), v = y/(h-1)
function paintSkin(name, unit) {
  const tex = img(64, 64), glow = img(64, 64);
  for (const [pn, P] of Object.entries(PARTS)) for (const layer of ['base', 'outer']) {
    const [U, V] = layer === 'base' ? P.uv : P.outer;
    const [w, h, d] = P.dims;
    for (const [f, [du, dv, fw, fh]] of Object.entries(faceRects(w, h, d))) {
      for (let y = 0; y < fh; y++) for (let x = 0; x < fw; x++) {
        const ctx = { part: pn, layer, f, x, y, w: fw, h: fh, u: fw > 1 ? x / (fw - 1) : 0.5, v: fh > 1 ? y / (fh - 1) : 0.5,
          side: pn.endsWith('_l') ? 1 : pn.endsWith('_r') ? -1 : 0, seed: (U + du + x) * 131 + (V + dv + y) * 977, gx: U + du + x, gy: V + dv + y };
        const r = unit(ctx);
        if (!r) continue;
        let [col, g] = r;
        if (col) {
          // light from above: top faces brighter, bottoms and the lower part of side faces a touch darker
          const k = f === 'up' ? 1.1 : f === 'down' ? 0.72 : 1.0 - (f === 'north' || f === 'south' ? 0 : 0.06) - ctx.v * 0.08;
          set(tex, U + du + x, V + dv + y, [col[0] * k, col[1] * k, col[2] * k], col.length > 3 ? col[3] : 255);
        }
        if (g) set(glow, U + du + x, V + dv + y, g, 255);
      }
    }
  }
  save(tex, 'entity/space/' + name);
  save(glow, 'entity/space/' + name + '_glow');
}
const n = (ctx, amp, s = 0) => (hash(ctx.x + ctx.part.length * 7, ctx.y + (ctx.layer === 'outer' ? 50 : 0), ctx.seed % 997 + s) - 0.5) * amp;
const tint = (c, ctx, amp, s) => { const d = n(ctx, amp, s); return [c[0] + d, c[1] + d, c[2] + d]; };

// ---------------- Lunar Drone Sentinel: white/grey robot plating, cyan visor, chest lamp, joint seams, thruster soles
const SENT = { white: hex('#DCE3EA'), grey: hex('#8E99A6'), dark: hex('#3A424C'), black: hex('#1D2228'), cyan: hex('#37E6FF'), cyanDim: hex('#1A8FA6'), panel: hex('#B8C2CC') };
paintSkin('lunar_sentinel', c => {
  const P = SENT;
  if (c.layer === 'outer') {
    // an antenna crest on the helmet's top and a collar ring; everything else stays clear
    if (c.part === 'head' && c.f === 'up' && (c.x === 3 || c.x === 4)) return [tint(P.grey, c, 10)];
    if (c.part === 'head' && (c.f === 'east' || c.f === 'west') && c.y >= 2 && c.y <= 4 && c.x >= 3 && c.x <= 5) return [P.dark, c.y === 3 && c.x === 4 ? P.cyan : null];
    if (c.part === 'body' && c.f !== 'up' && c.f !== 'down' && c.y === 0) return [tint(P.grey, c, 8)];
    if ((c.part === 'arm_r' || c.part === 'arm_l') && c.y <= 3 && c.f !== 'down') return [tint(c.y === 3 ? P.dark : P.white, c, 8)]; // pauldron
    return null;
  }
  if (c.part === 'head') {
    if (c.f === 'north') {
      if (c.y >= 3 && c.y <= 4 && c.x >= 1 && c.x <= 6) return [c.y === 3 ? P.cyan : P.cyanDim, c.y === 3 ? P.cyan : mul(P.cyan, 0.7)]; // visor
      if (c.y >= 5 && c.y <= 6 && c.x >= 2 && c.x <= 5) return [c.x % 2 ? P.dark : P.black]; // grille
      if (c.y === 2 && c.x >= 1 && c.x <= 6) return [P.grey];
      if (c.x === 0 || c.x === 7) return [tint(P.panel, c, 6)];
      return [tint(P.white, c, 8)];
    }
    if (c.f === 'south') return [c.y === 4 ? P.grey : tint(P.white, c, 8)];
    if (c.f === 'down') return [P.dark];
    if (c.f === 'up') return [(c.x + c.y) % 7 === 0 ? P.panel : tint(P.white, c, 6)];
    return [c.y === 4 ? P.grey : c.y === 3 && c.x === 4 ? P.dark : tint(P.white, c, 8)];
  }
  if (c.part === 'body') {
    if (c.f === 'north') {
      const cx = c.x - 3.5, cy = c.y - 3.5;
      if (cx * cx + cy * cy <= 2.6) return [P.cyan, cx * cx + cy * cy <= 1.0 ? [220, 255, 255] : P.cyan]; // chest lamp
      if (cx * cx + cy * cy <= 4.8) return [P.dark];
      if (c.y >= 7 && c.y <= 10) return [c.y % 2 ? P.grey : P.dark]; // abdomen segments
      if (c.y === 11) return [P.black];
      if (c.x === 0 || c.x === 7) return [tint(P.panel, c, 6)];
      if (c.y === 1 && (c.x === 1 || c.x === 6)) return [P.grey];
      return [tint(P.white, c, 8)];
    }
    if (c.f === 'south') { // back: a thruster pack
      if (c.x >= 2 && c.x <= 5 && c.y >= 2 && c.y <= 8) return [c.y === 8 ? P.cyan : P.grey, c.y === 8 ? P.cyan : null];
      return [c.y >= 7 && c.y <= 10 ? (c.y % 2 ? P.grey : P.dark) : tint(P.white, c, 8)];
    }
    if (c.f === 'up') return [P.panel];
    if (c.f === 'down') return [P.dark];
    return [c.y >= 7 && c.y <= 10 ? (c.y % 2 ? P.grey : P.dark) : tint(P.white, c, 8)];
  }
  if (c.part.startsWith('arm')) {
    if (c.f === 'down') return [P.black];
    if (c.y >= 10) return [P.dark]; // hands
    if (c.y === 5 || c.y === 6) return [c.y === 5 ? P.grey : P.dark]; // elbow joint
    if (c.y === 8 && (c.f === 'north' || c.f === 'east' || c.f === 'west')) return [P.cyan, P.cyan]; // forearm light strip
    if (c.f === 'up') return [P.panel];
    return [tint(P.white, c, 8)];
  }
  // legs
  if (c.f === 'down') return [(c.x === 1 || c.x === 2) && (c.y === 1 || c.y === 2) ? P.cyan : P.black, (c.x === 1 || c.x === 2) && (c.y === 1 || c.y === 2) ? P.cyan : null];
  if (c.y >= 9) return [c.y === 9 ? P.grey : P.dark, c.y === 10 && c.f === 'north' && (c.x === 1 || c.x === 2) ? P.cyanDim : null]; // boots
  if (c.y === 5 || c.y === 6) return [c.y === 5 ? P.grey : P.dark]; // knee
  if (c.f === 'up') return [P.dark];
  return [tint(P.white, c, 8)];
});

// ---------------- Martian Raider: rust-red alien, bronze scale armour, crested helm, amber visor slit, tusks
const RAID = { skin: hex('#9A3B26'), skinDark: hex('#6B2416'), bronze: hex('#B07A33'), bronzeDark: hex('#6E4A1C'), bronzeLight: hex('#E0B060'),
  leather: hex('#4A2E1C'), cloth: hex('#7A1E1E'), amber: hex('#FFB52E'), tusk: hex('#EDE0C0'), black: hex('#1A0F0A') };
paintSkin('martian_raider', c => {
  const P = RAID;
  if (c.layer === 'outer') {
    if (c.part === 'head') {
      // crested helm: covers the top, back and sides, open face with a visor brow
      if (c.f === 'up') return [Math.abs(c.x - 3.5) < 1 ? tint(P.cloth, c, 14) : tint(P.bronze, c, 16)];
      if (c.f === 'north') {
        if (c.y <= 2) return [c.y === 2 ? P.bronzeDark : tint(P.bronze, c, 14)];
        if (c.x === 0 || c.x === 7) return [tint(P.bronze, c, 14)];
        return null;
      }
      if (c.f === 'down') return null;
      if (c.y >= 6 && (c.f === 'east' || c.f === 'west')) return null;
      return [c.y === 0 ? P.bronzeLight : (c.x + c.y) % 4 === 0 ? P.bronzeDark : tint(P.bronze, c, 14)];
    }
    if (c.part === 'body' && c.f !== 'up' && c.f !== 'down') {
      // scale armour: overlapping scales, a belt with a buckle, a red sash across the chest
      if (c.y === 9) return [c.f === 'north' && (c.x === 3 || c.x === 4) ? P.bronzeLight : P.leather];
      if (c.y >= 10) return [c.x % 2 ? tint(P.cloth, c, 10) : tint(P.leather, c, 10)];
      if (c.f === 'north' && Math.abs((c.x - 7) + c.y * 0.8) < 1.0) return [tint(P.cloth, c, 12)];
      const sc = ((c.x + (c.y % 2) * 1) % 2 === 0) ? P.bronze : P.bronzeDark;
      return [c.y % 2 === 0 && c.x % 2 === 0 ? P.bronzeLight : tint(sc, c, 12)];
    }
    if (c.part.startsWith('arm') && c.f !== 'down') {
      if (c.y <= 2) return [tint(c.y === 2 ? P.bronzeDark : P.bronze, c, 12)]; // pauldron
      if (c.y >= 7 && c.y <= 10) return [c.y === 7 || c.y === 10 ? P.bronzeLight : tint(P.bronze, c, 12)]; // bracer
      return null;
    }
    if (c.part.startsWith('leg') && c.f !== 'up' && c.f !== 'down') {
      if (c.y >= 4 && c.y <= 9 && c.f === 'north') return [c.y === 4 ? P.bronzeLight : tint(P.bronze, c, 12)]; // greaves
      return null;
    }
    return null;
  }
  if (c.part === 'head') {
    if (c.f === 'north') {
      if (c.y === 3 && c.x >= 1 && c.x <= 6) return [P.black];
      if (c.y === 4 && (c.x === 2 || c.x === 5)) return [P.amber, P.amber]; // eyes
      if (c.y === 4 && (c.x === 1 || c.x === 6)) return [P.amber, mul(P.amber, 0.6)];
      if (c.y === 6 && (c.x === 2 || c.x === 5)) return [P.tusk];
      if (c.y === 7 && (c.x === 2 || c.x === 5)) return [P.tusk];
      if (c.y === 6 && c.x >= 3 && c.x <= 4) return [P.black];
      if (c.y === 5 && (c.x === 3 || c.x === 4)) return [P.skinDark];
      return [tint(c.y >= 6 ? P.skinDark : P.skin, c, 14)];
    }
    if (c.f === 'up') return [tint(P.skinDark, c, 10)];
    return [tint(P.skin, c, 14)];
  }
  if (c.part === 'body') return [c.f === 'up' ? P.skinDark : tint(P.leather, c, 10)];
  if (c.part.startsWith('arm')) {
    if (c.f === 'down') return [P.skinDark];
    if (c.y >= 11) return [P.skinDark];
    // tribal markings: two dark chevrons on the upper arm
    if ((c.y === 4 || c.y === 5) && (c.f === 'north' || c.f === 'east' || c.f === 'west') && (c.x + c.y) % 3 === 0) return [P.black];
    return [tint(P.skin, c, 14)];
  }
  // legs: leather breeches, wrapped boots
  if (c.f === 'down') return [P.black];
  if (c.y >= 10) return [c.y === 10 ? P.leather : P.black];
  return [c.y % 3 === 0 ? mul(P.leather, 0.8) : tint(P.leather, c, 12)];
});

// ---------------- Cryo Stalker: dark navy body under pale ice crystal plates, frost-white eyes, shoulder spikes
const CRYO = { body: hex('#1E2A44'), bodyDark: hex('#121A2C'), ice: hex('#CFEFFF'), iceMid: hex('#8FCBEA'), iceDeep: hex('#3E7FBF'), frost: hex('#F4FCFF') };
paintSkin('cryo_stalker', c => {
  const P = CRYO;
  // chunky 2x2 crystal plates: one shade per plate, a bright edge on its top-left
  const cell = () => [Math.floor(c.x / 2), Math.floor(c.y / 2)];
  const crystal = () => { const [cx, cy] = cell(); const t = hash(cx + c.gx * 0, cy, c.part.length * 5 + c.f.length * 11 + (c.layer === "outer" ? 3 : 0)); const base = t < 0.35 ? P.iceMid : t < 0.85 ? P.ice : P.frost; return (c.x % 2 === 0 && c.y % 2 === 0) ? mix(base, P.frost, 0.5) : (c.x % 2 === 1 && c.y % 2 === 1) ? mul(base, 0.85) : base; };
  if (c.layer === 'outer') {
    if (c.f === 'down') return null;
    // jagged plates: present on a noise mask, more toward the top of each part
    const [kx, ky] = cell();
    const keep = hash(kx, ky, c.part.length * 13 + c.f.length * 3) < (c.part === "head" ? 0.6 : 0.68) - c.v * 0.3;
    if (c.part === 'head' && c.f === 'north' && c.y >= 3 && c.y <= 5) return null; // the face stays clear
    if (c.part.startsWith('arm') && c.y <= 2) return [crystal(), c.f === 'up' && c.x % 2 === 0 ? mul(P.ice, 0.5) : null]; // shoulder spikes
    return keep ? [crystal()] : null;
  }
  if (c.part === 'head') {
    if (c.f === 'north') {
      if (c.y === 4 && (c.x === 2 || c.x === 5)) return [P.frost, [235, 250, 255]]; // eyes
      if (c.y === 4 && (c.x === 1 || c.x === 6)) return [P.iceMid, mul(P.ice, 0.55)];
      if (c.y === 6 && c.x >= 2 && c.x <= 5) return [c.x % 2 ? P.iceDeep : P.bodyDark]; // a frosted maw
      return [tint(c.y <= 2 ? P.iceDeep : P.body, c, 12)];
    }
    return [tint(c.f === 'up' ? P.iceMid : P.body, c, 12)];
  }
  // body, arms, legs: the dark undersuit with frosted seams
  if (c.f === 'down') return [P.bodyDark];
  if (hash(c.gx, c.gy, 17) < 0.07) return [P.iceDeep, c.part === 'body' && c.f === 'north' ? mul(P.iceDeep, 0.6) : null]; // frost flecks
  if (c.part === 'body' && c.f === 'north') {
    const cx = c.x - 3.5, cy = c.y - 4;
    if (cx * cx + cy * cy <= 2.2) return [P.ice, P.ice]; // a frozen heart
  }
  return [tint(c.part.startsWith('leg') && c.y >= 10 ? P.bodyDark : P.body, c, 5)];
});

// ---------------- Space Pirate: patched grey flight suit, leather harness, breather mask + red goggles, bandana, jetpack
const PIR = { suit: hex('#4A505C'), suitDark: hex('#2E323A'), patch: hex('#C46A2A'), leather: hex('#6A4426'), leatherDark: hex('#3E2614'), metal: hex('#9AA0A8'),
  metalDark: hex('#5A6068'), red: hex('#E0402A'), bandana: hex('#9E1E1E'), skin: hex('#C9966E'), skinDark: hex('#94684A'), brass: hex('#C9A24A') };
paintSkin('space_pirate', c => {
  const P = PIR;
  if (c.layer === 'outer') {
    if (c.part === 'head') {
      if (c.f === 'up') return [tint(P.bandana, c, 14)];
      if (c.y <= 1 && c.f !== 'down') return [tint(P.bandana, c, 14)]; // bandana band
      if (c.f === 'south' && c.y === 2 && (c.x === 3 || c.x === 4)) return [P.bandana]; // the knot
      if (c.f === 'north') {
        if (c.y === 3 && c.x >= 1 && c.x <= 6) return [c.x === 1 || c.x === 6 || c.x === 3 || c.x === 4 ? P.metalDark : P.red, c.x === 2 || c.x === 5 ? P.red : null]; // goggles
        if (c.y >= 5 && c.y <= 7 && c.x >= 2 && c.x <= 5) return [c.y === 6 && (c.x === 3 || c.x === 4) ? P.metalDark : tint(P.metal, c, 10)]; // breather
        return null;
      }
      if ((c.f === 'east' || c.f === 'west') && c.y === 3) return [P.metalDark]; // goggle strap
      return null;
    }
    if (c.part === 'body') {
      if (c.f === 'south') { // jetpack: twin tanks and nozzles
        if (c.y <= 9 && (c.x === 1 || c.x === 2 || c.x === 5 || c.x === 6)) return [c.y === 0 ? P.metalDark : c.y === 9 ? P.patch : tint(P.metal, c, 10), c.y === 9 ? [255, 140, 40] : null];
        if (c.y >= 2 && c.y <= 7 && (c.x === 3 || c.x === 4)) return [P.metalDark];
        return null;
      }
      if (c.f === 'north') {
        if (Math.abs(c.x - c.y * 0.6 - 0.5) < 0.7 || Math.abs((7 - c.x) - c.y * 0.6 - 0.5) < 0.7) return [tint(P.leather, c, 10)]; // crossed harness
        if (c.y === 8) return [c.x === 3 || c.x === 4 ? P.brass : P.leatherDark]; // belt
        if (c.y === 9 && (c.x === 1 || c.x === 6)) return [P.leather]; // pouches
        return null;
      }
      if (c.y === 8 && c.f !== 'up' && c.f !== 'down') return [P.leatherDark];
      return null;
    }
    if (c.part.startsWith('arm') && c.y >= 9 && c.y <= 11 && c.f !== 'up') return [tint(P.leather, c, 10)]; // gloves
    if (c.part.startsWith('leg') && c.y >= 9 && c.f !== 'up') return [c.y === 9 ? P.leather : tint(P.leatherDark, c, 8)]; // boots
    return null;
  }
  if (c.part === 'head') {
    if (c.f === 'north') {
      if (c.y === 4 && (c.x === 2 || c.x === 5)) return [P.suitDark];
      if (c.x === 7 && c.y === 4) return [P.skinDark]; // a scar
      return [tint(c.y >= 6 ? P.skinDark : P.skin, c, 12)];
    }
    if (c.f === 'up' || c.f === 'south') return [tint(hex('#2A1A12'), c, 10)]; // hair
    return [tint(P.skin, c, 12)];
  }
  // the flight suit with orange patches
  if (c.f === 'down') return [P.suitDark];
  const patch = hash(Math.floor(c.gx / 3), Math.floor(c.gy / 3), 91) < 0.1 && hash(c.gx, c.gy, 3) < 0.9;
  if (patch) return [tint(P.patch, c, 14)];
  if (c.part === 'body' && c.f === 'north' && c.x === 4 && c.y < 8) return [P.metalDark]; // zip
  return [tint((c.y + c.x) % 6 === 0 ? P.suitDark : P.suit, c, 10)];
});

// ================================================================== 2. the Ares Colossus (GeckoLib)
{
  const TW = 256, TH = 256;
  const tex = img(TW, TH), glw = img(TW, TH);
  let sx = 0, sy = 0, sh = 0;
  const alloc = (w, h) => { if (sx + w > TW) { sx = 0; sy += sh; sh = 0; } const r = [sx, sy]; sx += w; sh = Math.max(sh, h); if (sy + h > TH) throw new Error('colossus texture full'); return r; };
  let seed = 4242;
  const rnd = () => { seed = (seed * 1103515245 + 12345) & 0x7fffffff; return seed / 0x7fffffff; };
  const C = { stone: hex('#8C3A24'), stoneDark: hex('#5A2214'), stoneLight: hex('#B8583A'), bronze: hex('#A8742E'), bronzeDark: hex('#5E3E14'),
    bronzeLight: hex('#E2B25A'), joint: hex('#2A1C18'), crystal: hex('#FF3A2A'), crystalHot: hex('#FFC0A0'), crystalDeep: hex('#A01410') };
  const gp = (x, y, c) => { set(tex, x, y, c); set(glw, x, y, c); };
  const painters = {
    stone(x0, y0, w, h, f) {
      for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
        const nn = (rnd() - 0.5) * 22;
        const edge = x === 0 || y === 0 || x === w - 1 || y === h - 1;
        const block = ((y % 6 === 0) || ((x + Math.floor(y / 6) * 3) % 8 === 0)) && w > 4 && h > 4; // carved block seams
        let c = edge ? C.stoneLight : block ? C.stoneDark : C.stone;
        const shade = f === 'up' ? 1.12 : f === 'down' ? 0.65 : 1 - (y / Math.max(1, h)) * 0.18;
        set(tex, x0 + x, y0 + y, mul([c[0] + nn, c[1] + nn * 0.6, c[2] + nn * 0.5], shade));
      }
      // weathering cracks and a few glowing crystal veins
      for (let k = 0; k < Math.max(1, (w * h) / 90); k++) {
        let x = rnd() * w, y = rnd() * h; const hot = rnd() < 0.35;
        for (let i = 0; i < 6; i++) { if (x < 0 || y < 0 || x >= w || y >= h) break; if (hot) gp(x0 + x, y0 + y, i % 3 ? C.crystal : C.crystalHot); else set(tex, x0 + x, y0 + y, C.joint); x += rnd() * 2 - 1; y += rnd() * 1.6 - 0.3; }
      }
    },
    bronze(x0, y0, w, h, f) {
      for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
        const nn = (rnd() - 0.5) * 18;
        const edge = x === 0 || y === 0 || x === w - 1 || y === h - 1;
        const rune = (x * 3 + y * 5) % 11 === 0 && !edge;
        const c = edge ? C.bronzeLight : rune ? C.bronzeDark : C.bronze;
        set(tex, x0 + x, y0 + y, mul([c[0] + nn, c[1] + nn, c[2] + nn * 0.6], f === 'down' ? 0.7 : 1));
      }
      if (w >= 6 && h >= 3) for (let x = 2; x < w - 2; x += 4) set(tex, x0 + x, y0 + 1, C.bronzeLight); // rivets
    },
    joint(x0, y0, w, h) { for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) set(tex, x0 + x, y0 + y, mul(C.joint, 0.8 + rnd() * 0.4)); },
    crystal(x0, y0, w, h) {
      for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
        const cx = (x + 0.5) / w - 0.5, cy = (y + 0.5) / h - 0.5; const r = Math.hypot(cx, cy) * 2;
        const facet = ((x + y) % 3 === 0) ? 0.25 : 0;
        gp(x0 + x, y0 + y, mix(C.crystalHot, C.crystal, Math.min(1, r + facet)));
      }
    },
    eye(x0, y0, w, h) { for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) gp(x0 + x, y0 + y, (y === Math.floor(h / 2)) ? C.crystalHot : C.crystal); },
    core(x0, y0, w, h) {
      for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
        const r = Math.hypot((x + 0.5) / w - 0.5, (y + 0.5) / h - 0.5) * 2;
        gp(x0 + x, y0 + y, r < 0.45 ? [255, 240, 220] : r < 0.8 ? C.crystalHot : C.crystal);
      }
    },
    spire(x0, y0, w, h, f) { // crystal pylons: glowing toward the tip (top)
      for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
        const t = 1 - y / Math.max(1, h - 1);
        const c = mix(C.crystalDeep, C.crystalHot, t * 0.9 + ((x + y) % 4 === 0 ? 0.1 : 0));
        if (t > 0.35 || f === 'up') gp(x0 + x, y0 + y, c); else set(tex, x0 + x, y0 + y, c);
      }
    },
  };
  const bones = [], bmap = {};
  const bone = (name, parent, pivot, rotation) => { const b = { name, pivot, cubes: [] }; if (parent) b.parent = parent; if (rotation) b.rotation = rotation; bones.push(b); bmap[name] = b; return b; };
  const cube = (b, origin, size, mat, o = {}) => {
    const [w, h, d] = size;
    const faces = { north: [w, h], south: [w, h], east: [d, h], west: [d, h], up: [w, d], down: [w, d] };
    const uv = {};
    for (const [f, [fw, fh]] of Object.entries(faces)) {
      const cw = Math.max(1, Math.ceil(fw)), ch = Math.max(1, Math.ceil(fh));
      const [u, v] = alloc(cw, ch);
      painters[(o.faceMat && o.faceMat[f]) || mat](u, v, cw, ch, f);
      uv[f] = { uv: [u, v], uv_size: [cw, ch] };
    }
    const c = { origin, size, uv };
    if (o.inflate) c.inflate = o.inflate;
    if (o.rotation) { c.rotation = o.rotation; c.pivot = o.pivot || [origin[0] + w / 2, origin[1] + h / 2, origin[2] + d / 2]; }
    bmap[b] ? bmap[b].cubes.push(c) : b.cubes.push(c);
  };
  bone('root', null, [0, 0, 0]);
  // legs
  for (const s of [-1, 1]) {
    const L = s < 0 ? 'r' : 'l', x = s * 7;
    const thigh = bone('thigh_' + L, 'root', [x, 30, 0]);
    cube(thigh, [x - 4.5, 18, -4.5], [9, 12, 9], 'stone');
    cube(thigh, [x - 5, 24, -5], [10, 5, 10], 'bronze');
    const shin = bone('shin_' + L, 'thigh_' + L, [x, 18, 0]);
    cube(shin, [x - 4, 5, -4], [8, 13, 8], 'stone');
    cube(shin, [x - 4.5, 13, -5.5], [9, 6, 2], 'bronze'); // knee plate
    cube(shin, [x - 1, 8, -4.6], [2, 4, 1], 'crystal');
    const foot = bone('foot_' + L, 'shin_' + L, [x, 5, 0]);
    cube(foot, [x - 5, 0, -7], [10, 5, 12], 'stone', { faceMat: { up: 'bronze' } });
    cube(foot, [x - 5.5, 0, -8], [11, 2, 2], 'bronze');
  }
  const body = bone('body', 'root', [0, 30, 0]);
  cube(body, [-9, 28, -6], [18, 7, 12], 'bronze');
  cube(body, [-7, 35, -5], [14, 6, 10], 'joint');
  const chest = bone('chest', 'body', [0, 40, 0]);
  cube(chest, [-12, 41, -8], [24, 15, 16], 'stone');
  cube(chest, [-12.5, 53, -8.5], [25, 3, 17], 'bronze'); // collar
  cube(chest, [-10, 41, -8.6], [20, 2, 1], 'bronze');
  cube(chest, [-3, 44, -9], [6, 7, 1], 'joint'); // core housing back
  const core = bone('core', 'chest', [0, 47.5, -9]);
  cube(core, [-2.5, 45, -10], [5, 5, 2], 'core');
  const plateL = bone('plate_l', 'chest', [6, 47, -10]);
  cube(plateL, [0, 43, -11], [6, 10, 2], 'bronze');
  const plateR = bone('plate_r', 'chest', [-6, 47, -10]);
  cube(plateR, [-6, 43, -11], [6, 10, 2], 'bronze');
  const pylons = bone('pylons', 'chest', [0, 52, 7]);
  cube(pylons, [-7, 50, 7], [3, 14, 3], 'spire', { rotation: [-15, 0, -12], pivot: [-5.5, 50, 8.5] });
  cube(pylons, [4, 50, 7], [3, 14, 3], 'spire', { rotation: [-15, 0, 12], pivot: [5.5, 50, 8.5] });
  cube(pylons, [-1.5, 50, 8], [3, 18, 3], 'spire', { rotation: [-22, 0, 0], pivot: [0, 50, 9.5] });
  const head = bone('head', 'chest', [0, 56, 0]);
  cube(head, [-6, 56, -6], [12, 9, 12], 'stone');
  cube(head, [-1.5, 64, -7.5], [3, 5, 15], 'bronze'); // crest
  cube(head, [-6.5, 58, -6.6], [13, 2, 1], 'bronze'); // brow
  cube(head, [-2.5, 60, -7], [5, 2, 1], 'eye');
  cube(head, [-4, 56, -6.6], [8, 2, 1], 'joint'); // jaw grille
  for (const s of [-1, 1]) {
    const L = s < 0 ? 'r' : 'l', x = s * 15;
    const arm = bone('arm_' + L, 'chest', [x, 52, 0]);
    cube(arm, [x - 5.5, 49, -6.5], [11, 8, 13], 'bronze'); // pauldron
    cube(arm, [x - 3.5, 38, -3.5], [7, 13, 7], 'stone');
    cube(arm, [x - 1, 52, -1], [2, 6, 2], 'spire', { rotation: [0, 0, s * 20], pivot: [x, 55, 0] });
    const fore = bone('forearm_' + L, 'arm_' + L, [x, 38, 0]);
    cube(fore, [x - 4.5, 25, -4.5], [9, 13, 9], 'stone');
    cube(fore, [x - 5, 29, -5], [10, 4, 10], 'bronze');
    cube(fore, [x - 1, 27, -5.2], [2, 8, 1], 'crystal');
    const fist = bone('fist_' + L, 'forearm_' + L, [x, 25, 0]);
    cube(fist, [x - 5, 17, -5], [10, 8, 10], 'stone', { faceMat: { north: 'bronze' } });
  }
  const geo = { format_version: '1.12.0', 'minecraft:geometry': [{
    description: { identifier: 'geometry.ares_colossus', texture_width: TW, texture_height: TH, visible_bounds_width: 6, visible_bounds_height: 6, visible_bounds_offset: [0, 2.5, 0] },
    bones: bones.map(b => { const o = { name: b.name }; if (b.parent) o.parent = b.parent; o.pivot = b.pivot; if (b.rotation) o.rotation = b.rotation; if (b.cubes.length) o.cubes = b.cubes; return o; }) }] };
  const gp2 = path.join(A, 'geo', 'ares_colossus.geo.json'); mk(gp2); fs.writeFileSync(gp2, JSON.stringify(geo, null, 1));
  save(tex, 'entity/ares_colossus');
  save(glw, 'entity/ares_colossus_glowmask');
  console.log('colossus: bones', bones.length, 'cubes', bones.reduce((a, b) => a + b.cubes.length, 0), 'texture rows', sy + sh);

  // ---------------- animations
  const r3 = v => Math.round(v * 1000) / 1000;
  const TAU = Math.PI * 2;
  const track = (len, steps, fn) => { const o = {}; for (let i = 0; i <= steps; i++) { const t = len * i / steps; o[t.toFixed(3)] = fn(t).map(r3); } return o; };
  const anims = {};
  const sinT = (t, L, k = 1, ph = 0) => Math.sin(TAU * k * t / L + ph);
  const ramp = (t, a, b) => t <= a ? 0 : t >= b ? 1 : (t - a) / (b - a);
  const ease = x => x * x * (3 - 2 * x);
  const env = (t, a, b, c, d) => ease(ramp(t, a, b)) * (1 - ease(ramp(t, c, d)));
  const loop = (name, len, fn) => { const b = {}; fn(b, len); anims['animation.ares_colossus.' + name] = { loop: true, animation_length: len, bones: b }; };
  const once = (name, len, fn, hold) => { const b = {}; fn(b, len); const a = { animation_length: len, bones: b }; if (hold) a.loop = 'hold_on_last_frame'; anims['animation.ares_colossus.' + name] = a; };
  // the kneeling pose (dormant): both knees down, body bowed, head low, fists on the ground
  const KNEEL = { root: [0, -11, 0], thigh_l: [-55, 0, 0], thigh_r: [-55, 0, 0], shin_l: [110, 0, 0], shin_r: [110, 0, 0], foot_l: [-55, 0, 0], foot_r: [-55, 0, 0],
    body: [28, 0, 0], head: [22, 0, 0], arm_l: [-38, 0, -6], arm_r: [-38, 0, 6], forearm_l: [-10, 0, 0], forearm_r: [-10, 0, 0] };
  const kneelAt = (b, L, steps, k) => { // k(t): 0 standing .. 1 kneeling
    for (const [bn, v] of Object.entries(KNEEL)) {
      if (bn === 'root') b.root = { position: track(L, steps, t => v.map(x => x * k(t))) };
      else b[bn] = { rotation: track(L, steps, t => v.map(x => x * k(t))) };
    }
  };
  loop('dormant', 4, (b, L) => {
    kneelAt(b, L, 8, () => 1);
    b.chest = { rotation: track(L, 8, t => [sinT(t, L) * 1.2, 0, 0]) }; // the slow breath of a sleeping machine
  });
  once('awaken', 3, (b, L) => {
    kneelAt(b, L, 24, t => 1 - ease(ramp(t, 0.6, 2.6)));
    b.head = { rotation: track(L, 24, t => [22 * (1 - ease(ramp(t, 0.0, 1.0))) - 18 * env(t, 1.0, 1.6, 2.4, 3.0), 0, 0]) };
    b.arm_l = { rotation: track(L, 24, t => { const k = 1 - ease(ramp(t, 0.6, 2.6)); return [-38 * k - 30 * env(t, 2.0, 2.5, 2.7, 3.0), 0, -6 * k - 35 * env(t, 2.0, 2.5, 2.7, 3.0)]; }) };
    b.arm_r = { rotation: track(L, 24, t => { const k = 1 - ease(ramp(t, 0.6, 2.6)); return [-38 * k - 30 * env(t, 2.0, 2.5, 2.7, 3.0), 0, 6 * k + 35 * env(t, 2.0, 2.5, 2.7, 3.0)]; }) };
  });
  once('kneel', 2, (b, L) => kneelAt(b, L, 16, t => ease(ramp(t, 0, 1.8))), true);
  const idleFn = (amp, speed) => (b, L) => {
    b.root = { position: track(L, 12, t => [0, sinT(t, L, speed) * 0.4 * amp, 0]) };
    b.chest = { rotation: track(L, 12, t => [sinT(t, L, speed) * 1.5 * amp, sinT(t, L, 1) * 2 * amp, 0]) };
    b.head = { rotation: track(L, 12, t => [sinT(t, L, speed, 1) * 2 * amp, sinT(t, L, 1, 2) * 6 * amp, 0]) };
    b.arm_l = { rotation: track(L, 12, t => [sinT(t, L, speed) * 3 * amp, 0, -4 - sinT(t, L, speed) * 1.5 * amp]) };
    b.arm_r = { rotation: track(L, 12, t => [-sinT(t, L, speed) * 3 * amp, 0, 4 + sinT(t, L, speed) * 1.5 * amp]) };
  };
  loop('idle', 4, idleFn(1, 1));
  loop('idle_frenzy', 1.6, idleFn(2.2, 2));
  const walkFn = (amp) => (b, L) => {
    b.root = { position: track(L, 16, t => [0, -Math.abs(sinT(t, L)) * 1.4 * amp, 0]) };
    b.thigh_l = { rotation: track(L, 16, t => [sinT(t, L) * 24 * amp, 0, 0]) };
    b.thigh_r = { rotation: track(L, 16, t => [-sinT(t, L) * 24 * amp, 0, 0]) };
    b.shin_l = { rotation: track(L, 16, t => [Math.max(0, -sinT(t, L, 1, 0.6)) * 30 * amp, 0, 0]) };
    b.shin_r = { rotation: track(L, 16, t => [Math.max(0, sinT(t, L, 1, 0.6)) * 30 * amp, 0, 0]) };
    b.arm_l = { rotation: track(L, 16, t => [-sinT(t, L) * 16 * amp, 0, -4]) };
    b.arm_r = { rotation: track(L, 16, t => [sinT(t, L) * 16 * amp, 0, 4]) };
    b.chest = { rotation: track(L, 16, t => [4 * amp, sinT(t, L) * 5 * amp, sinT(t, L) * 2]) };
  };
  loop('walk', 1.8, walkFn(1));
  loop('walk_frenzy', 1.1, walkFn(1.35));
  const slamFn = (impact) => (b, L) => {
    // both fists up overhead, then down onto the ground in front; the body follows through
    const up = t => ease(ramp(t, 0, impact * 0.85)), down = t => ease(ramp(t, impact * 0.85, impact)), rec = t => ease(ramp(t, impact + 0.3, L));
    const armX = t => -165 * up(t) * (1 - down(t)) + (-62) * down(t) * (1 - rec(t));
    for (const L2 of ['l', 'r']) {
      b['arm_' + L2] = { rotation: track(L, 24, t => [armX(t), 0, (L2 === 'l' ? -1 : 1) * (8 * up(t) * (1 - down(t)))]) };
      b['forearm_' + L2] = { rotation: track(L, 24, t => [-25 * up(t) * (1 - down(t)), 0, 0]) };
    }
    b.chest = { rotation: track(L, 24, t => [-12 * up(t) * (1 - down(t)) + 30 * down(t) * (1 - rec(t)), 0, 0]) };
    b.root = { position: track(L, 24, t => [0, -4 * down(t) * (1 - rec(t)), 0]) };
    b.thigh_l = { rotation: track(L, 24, t => [-18 * down(t) * (1 - rec(t)), 0, -6 * down(t) * (1 - rec(t))]) };
    b.thigh_r = { rotation: track(L, 24, t => [8 * down(t) * (1 - rec(t)), 0, 6 * down(t) * (1 - rec(t))]) };
    b.shin_l = { rotation: track(L, 24, t => [26 * down(t) * (1 - rec(t)), 0, 0]) };
  };
  once('slam', 1.7, slamFn(1.0));
  once('slam_fast', 1.4, slamFn(0.7));
  once('beam', 4.4, (b, L) => {
    const charge = t => ease(ramp(t, 0, 1.4)), fire = t => ease(ramp(t, 1.4, 1.55)), done = t => ease(ramp(t, 4.0, 4.4));
    b.head = { rotation: track(L, 32, t => [(-14 * charge(t)) * (1 - fire(t)) + (4 + Math.sin(t * 30) * 0.6) * fire(t) * (1 - done(t)), 0, 0]) };
    b.chest = { rotation: track(L, 32, t => [-10 * charge(t) * (1 - fire(t)) + 6 * fire(t) * (1 - done(t)), 0, 0]) };
    b.arm_l = { rotation: track(L, 32, t => [-20 * charge(t) * (1 - done(t)), 0, -40 * charge(t) * (1 - done(t))]) };
    b.arm_r = { rotation: track(L, 32, t => [-20 * charge(t) * (1 - done(t)), 0, 40 * charge(t) * (1 - done(t))]) };
    b.thigh_l = { rotation: track(L, 16, t => [0, 0, -8 * charge(t) * (1 - done(t))]) };
    b.thigh_r = { rotation: track(L, 16, t => [0, 0, 8 * charge(t) * (1 - done(t))]) };
    b.pylons = { scale: track(L, 32, t => { const s = 1 + 0.15 * charge(t) * (1 - done(t)) + 0.04 * Math.sin(t * 25) * fire(t) * (1 - done(t)); return [s, s, s]; }) };
  });
  once('stomp', 1.0, (b, L) => {
    const lift = t => ease(ramp(t, 0, 0.45)) * (1 - ease(ramp(t, 0.45, 0.55))), rec = t => ease(ramp(t, 0.6, 1.0));
    b.thigh_r = { rotation: track(L, 12, t => [-60 * lift(t), 0, 0]) };
    b.shin_r = { rotation: track(L, 12, t => [55 * lift(t), 0, 0]) };
    b.chest = { rotation: track(L, 12, t => [-6 * lift(t) + 10 * ease(ramp(t, 0.45, 0.55)) * (1 - rec(t)), 0, 0]) };
    b.root = { position: track(L, 12, t => [0, -2 * ease(ramp(t, 0.45, 0.55)) * (1 - rec(t)), 0]) };
  });
  const roarFn = (L, b, burst) => {
    const k = t => env(t, 0, 0.4, L - 0.4, L);
    b.head = { rotation: track(L, 24, t => [-30 * k(t) + Math.sin(t * 40) * 2 * k(t), 0, 0]) };
    b.chest = { rotation: track(L, 24, t => [-(burst ? 22 : 15) * k(t), 0, Math.sin(t * 35) * 1.5 * k(t)]) };
    b.arm_l = { rotation: track(L, 24, t => [-30 * k(t), 0, -65 * k(t)]) };
    b.arm_r = { rotation: track(L, 24, t => [-30 * k(t), 0, 65 * k(t)]) };
    b.forearm_l = { rotation: track(L, 24, t => [-35 * k(t), 0, 0]) };
    b.forearm_r = { rotation: track(L, 24, t => [-35 * k(t), 0, 0]) };
    if (burst) b.core = { scale: track(L, 24, t => { const s = 1 + 0.5 * env(t, 0.3, 0.6, 1.2, 2.0); return [s, s, s]; }) };
  };
  once('roar', 2.0, (b, L) => roarFn(L, b, false));
  once('core_burst', 2.0, (b, L) => roarFn(L, b, true));
  once('death', 3.5, (b, L) => {
    const knees = t => ease(ramp(t, 0, 1.4)), fall = t => ease(ramp(t, 1.6, 3.0));
    kneelAt(b, L, 28, knees);
    b.body = { rotation: track(L, 28, t => [28 * knees(t) + 52 * fall(t), 0, 6 * fall(t)]) };
    b.root = { position: track(L, 28, t => [0, -11 * knees(t) - 6 * fall(t), -4 * fall(t)]) };
    b.head = { rotation: track(L, 28, t => [22 * knees(t) + 20 * fall(t), 10 * fall(t), 0]) };
    b.arm_l = { rotation: track(L, 28, t => [-38 * knees(t) - 60 * fall(t), 0, -6 - 20 * fall(t)]) };
    b.arm_r = { rotation: track(L, 28, t => [-38 * knees(t) - 60 * fall(t), 0, 6 + 20 * fall(t)]) };
  }, true);
  loop('core_open', 1.2, (b, L) => {
    b.plate_l = { rotation: track(L, 4, () => [0, -105, 0]) };
    b.plate_r = { rotation: track(L, 4, () => [0, 105, 0]) };
    b.core = { scale: track(L, 12, t => { const s = 1.15 + 0.12 * Math.sin(TAU * t / L); return [s, s, s]; }) };
  });
  loop('core_shut', 2, (b, L) => {
    b.plate_l = { rotation: track(L, 2, () => [0, 0, 0]) };
    b.plate_r = { rotation: track(L, 2, () => [0, 0, 0]) };
  });
  const ap = path.join(A, 'animations', 'ares_colossus.animation.json'); mk(ap);
  fs.writeFileSync(ap, JSON.stringify({ format_version: '1.8.0', animations: anims }, null, 1));
  console.log('colossus: animations', Object.keys(anims).length);
}

// ================================================================== 3. item icons + armour layers
const STAR = { dark: hex('#2A2440'), mid: hex('#5E5486'), light: hex('#A89CD8'), shine: hex('#E8E4FF'), spark: hex('#FFFFFF') };
const HANDLE = { dark: hex('#3A2618'), mid: hex('#6B4A2E'), light: hex('#8E6A44') };
// masks: '.' empty, 'o' outline, 'x' head metal, 'h' handle, 's' sparkle, 'c' crystal, 'g' gold/bronze, 'w' glass/glow
function icon(rows, palette, name, extra) {
  const im = img(16, 16);
  rows.forEach((row, y) => [...row].forEach((ch, x) => {
    if (ch === '.') return;
    const c = palette[ch];
    if (!c) return;
    const k = 1 + (hash(x, y, name.length) - 0.5) * 0.08;
    set(im, x, y, typeof c === 'function' ? c(x, y) : mul(c, k));
  }));
  if (extra) extra(im);
  save(im, 'item/' + name);
}
const metal = (x, y) => (x + y) % 5 === 0 ? STAR.shine : (x - y + 16) % 4 === 0 ? STAR.light : STAR.mid;
const toolPal = { o: STAR.dark, x: metal, h: (x, y) => (x + y) % 2 ? HANDLE.mid : HANDLE.light, d: HANDLE.dark, s: STAR.spark };
icon(['..............oo', '.............oxo', '............oxxo', '...........oxxo.', '..........oxxo..', '.........oxxo...', '........oxxo....',
  '.......oxxo.....', '..o...oxxo......', '..oo.oxxo.......', '...oohxo........', '....ohdo........', '...ohoodo.......', '..ohd...oo......', '.ohd............', '.oo.............'],
  toolPal, 'star_alloy_sword');
icon(['................', '.....ooooo......', '...ooxxxxxoo....', '..oxxooooxxxo...', '.oxo.....ohxxo..', '.oo.....ohd.oxo.', '........ohd..oxo', '.......ohd....oo',
  '......ohd.......', '.....ohd........', '....ohd.........', '...ohd..........', '..ohd...........', '.ohd............', '.od.............', '................'],
  toolPal, 'star_alloy_pickaxe');
icon(['................', '......oo........', '.....oxxo.......', '....oxxxxo......', '....oxxxxho.....', '.....oxxhdxo....', '......oohd.o....', '.......ohd......',
  '......ohd.......', '.....ohd........', '....ohd.........', '...ohd..........', '..ohd...........', '.ohd............', '.od.............', '................'],
  toolPal, 'star_alloy_axe');
icon(['................', '...........ooo..', '..........oxxxo.', '.........oxxxxo.', '.........oxxxo..', '........ohooo...', '.......ohd......', '......ohd.......',
  '.....ohd........', '....ohd.........', '...ohd..........', '..ohd...........', '.ohd............', '.od.............', '................', '................'],
  toolPal, 'star_alloy_shovel');
icon(['................', '.......oooo.....', '......oxxxxo....', '.........ohxo...', '........ohd.o...', '.......ohd......', '......ohd.......', '.....ohd........',
  '....ohd.........', '...ohd..........', '..ohd...........', '.ohd............', '.od.............', '................', '................', '................'],
  toolPal, 'star_alloy_hoe');
const armPal = { o: STAR.dark, x: metal, s: STAR.spark, w: hex('#3AA8FF'), v: hex('#1C3A6A') };
icon(['................', '................', '....oooooooo....', '...oxxxxxxxxo...', '..oxxsxxxxxxxo..', '..oxxxxxxxxxxo..', '..oxvvvvvvvvxo..', '..oxvwwvvwwvxo..',
  '..oxo......oxo..', '..ooo......ooo..', '................', '................', '................', '................', '................', '................'], armPal, 'star_alloy_helmet');
icon(['................', '..ooo......ooo..', '.oxxxo....oxxxo.', '.oxxxxooooxxxxo.', '.oxxxxxxxxxxxxo.', '.ooxxxxwwxxxxoo.', '..oxxxxwwxxxxo..', '..oxxxxxxxxxxo..',
  '..oxxsxxxxxxxo..', '..oxxxxxxxxxxo..', '..oxxxxxxxxxxo..', '..oxxxxxxxxxxo..', '..oooooooooooo..', '................', '................', '................'], armPal, 'star_alloy_chestplate');
icon(['................', '..oooooooooooo..', '..oxxxxxxxxxxo..', '..oxxxxwwxxxxo..', '..oxxxxooxxxxo..', '..oxxxo..oxxxo..', '..oxxxo..oxxxo..', '..oxxso..oxxxo..',
  '..oxxxo..oxxxo..', '..oxxxo..oxsxo..', '..oxxxo..oxxxo..', '..ooooo..ooooo..', '................', '................', '................', '................'], armPal, 'star_alloy_leggings');
icon(['................', '................', '................', '................', '................', '..ooooo..ooooo..', '..oxxxo..oxxxo..', '..oxxxo..oxxxo..',
  '..oxsxo..oxxxo..', '.oxxxxo..oxxxxo.', 'oxxxxxo..oxxxxxo', 'owwwwwo..owwwwwo', 'ooooooo..ooooooo', '................', '................', '................'], armPal, 'star_alloy_boots');
const RED = { deep: hex('#8E1410'), mid: hex('#E0302A'), hot: hex('#FF9A80'), white: hex('#FFE8E0') };
const BR = { dark: hex('#5E3E14'), mid: hex('#A8742E'), light: hex('#E2B25A') };
icon(['.......oo.......', '......o..o......', '......o..o......', '.......oo.......', '......obbo......', '.....obccbo.....', '....obcwccbo....', '....obccccbo....',
  '....obccccbo....', '.....obccbo.....', '......obbo......', '.......oo.......', '................', '................', '................', '................'],
  { o: BR.dark, b: BR.mid, c: RED.mid, w: RED.white }, 'ares_charm');
icon(['................', '.......oo.......', '......obbo......', '.....obccbo.....', '....obcwwcbo....', '...obccwwccbo...', '..obcccwcccdbo..', '..obccccccddbo..',
  '..obcccccdddbo..', '...obcccdddbo...', '....obccddbo....', '.....obcdbo.....', '......obbo......', '.......oo.......', '................', '................'],
  { o: BR.dark, b: BR.light, c: RED.mid, d: RED.deep, w: RED.white }, 'ares_crystal_core');
icon(['................', '.....oooooo.....', '....oggggggo....', '....oommmmoo....', '....omwwwwmo....', '....omwccwmo....', '....omwccwmo....', '....omwccwmo....',
  '....omwwwwmo....', '....omwccwmo....', '....omwwwwmo....', '....oommmmoo....', '....oggggggo....', '.....oooooo.....', '................', '................'],
  { o: hex('#202830'), g: STAR.light, m: hex('#7A8490'), w: hex('#5AD8FF'), c: hex('#D8FAFF') }, 'helium3_reactor_cell');

// the Star Alloy armour layers (64x32): violet-silver plate with star glints, a blue visor on the helmet
{
  const layer = (n2, regions) => {
    const im = img(64, 32);
    for (const [x0, y0, w, h] of regions) for (let y = y0; y < y0 + h; y++) for (let x = x0; x < x0 + w; x++) {
      const t = hash(x, y, 77);
      const c = t > 0.985 ? STAR.spark : (x + y) % 9 === 0 ? STAR.light : (x * 2 + y) % 13 === 0 ? STAR.dark : STAR.mid;
      set(im, x, y, mul(c, 0.92 + hash(x, y, 5) * 0.16));
    }
    return im;
  };
  const l1 = layer(1, [[0, 0, 32, 16], [16, 16, 24, 16], [40, 16, 16, 16], [0, 16, 16, 16]]);
  // helmet visor (front face of the head: x 8..15, y 8..15) -> rows 11..12 a blue band
  for (let x = 9; x < 15; x++) for (let y = 11; y <= 12; y++) set(l1, x, y, y === 11 ? hex('#3AA8FF') : hex('#1C3A6A'));
  // chest emblem: a small star on the body front (x 20..27, y 20..31)
  for (const [dx, dy] of [[3, 2], [4, 2], [3, 1], [4, 3], [2, 2], [5, 2]]) set(l1, 20 + dx, 20 + dy, STAR.spark);
  const l2 = layer(2, [[0, 16, 16, 16], [16, 16, 24, 16]]);
  for (const [im, nm] of [[l1, 'star_alloy_layer_1'], [l2, 'star_alloy_layer_2']]) { const p = path.join(A, 'textures', 'models', 'armor', nm + '.png'); mk(p); PNG.write(p, 64, 32, im.px); }
}

// ================================================================== 4. models, recipes, loot, sounds, lang
const ITEMS = ['star_alloy_sword', 'star_alloy_pickaxe', 'star_alloy_axe', 'star_alloy_shovel', 'star_alloy_hoe', 'star_alloy_helmet', 'star_alloy_chestplate',
  'star_alloy_leggings', 'star_alloy_boots', 'ares_charm', 'ares_crystal_core', 'helium3_reactor_cell'];
for (const it of ITEMS) json(path.join(A, 'models', 'item', it + '.json'), { parent: it.match(/sword|pickaxe|axe|shovel|hoe/) ? 'minecraft:item/handheld' : 'minecraft:item/generated', textures: { layer0: 'projecthero:item/' + it } });
const EGGS = ['lunar_sentinel', 'martian_raider', 'cryo_stalker', 'space_pirate', 'ares_colossus'];
for (const e of EGGS) json(path.join(A, 'models', 'item', e + '_spawn_egg.json'), { parent: 'minecraft:item/template_spawn_egg' });

const I = id => ({ item: id.includes(':') ? id : 'projecthero:' + id });
const shaped = (name, pattern, key, result, count = 1) => json(path.join(D, 'recipe', name + '.json'), { type: 'minecraft:crafting_shaped', category: 'equipment', pattern,
  key: Object.fromEntries(Object.entries(key).map(([k, v]) => [k, I(v)])), result: { id: 'projecthero:' + result, count } });
const SA = 'star_alloy_ingot', ST = 'minecraft:stick';
shaped('star_alloy_sword', ['X', 'X', 'S'], { X: SA, S: ST }, 'star_alloy_sword');
shaped('star_alloy_pickaxe', ['XXX', ' S ', ' S '], { X: SA, S: ST }, 'star_alloy_pickaxe');
shaped('star_alloy_axe', ['XX', 'XS', ' S'], { X: SA, S: ST }, 'star_alloy_axe');
shaped('star_alloy_shovel', ['X', 'S', 'S'], { X: SA, S: ST }, 'star_alloy_shovel');
shaped('star_alloy_hoe', ['XX', ' S', ' S'], { X: SA, S: ST }, 'star_alloy_hoe');
shaped('star_alloy_helmet', ['XXX', 'X X'], { X: SA }, 'star_alloy_helmet');
shaped('star_alloy_chestplate', ['X X', 'XCX', 'XXX'], { X: SA, C: 'ares_crystal_core' }, 'star_alloy_chestplate');
shaped('star_alloy_leggings', ['XXX', 'X X', 'X X'], { X: SA }, 'star_alloy_leggings');
shaped('star_alloy_boots', ['X X', 'X X'], { X: SA }, 'star_alloy_boots');
shaped('ares_charm', ['SAS', 'AGA', ' A '], { S: 'minecraft:string', A: 'ares_crystal', G: 'minecraft:gold_ingot' }, 'ares_charm');
shaped('helium3_reactor_cell', ['CRC', 'CSC', 'CRC'], { C: 'helium3_canister', R: 'minecraft:redstone', S: SA }, 'helium3_reactor_cell');

const cnt = (min, max) => ({ function: 'minecraft:set_count', count: { type: 'minecraft:uniform', min, max } });
const looting = { function: 'minecraft:enchanted_count_increase', enchantment: 'minecraft:looting', count: { type: 'minecraft:uniform', min: 0, max: 1 } };
const killed = { condition: 'minecraft:killed_by_player' };
const pool = (name, min, max, extra = {}) => Object.assign({ rolls: 1, entries: [{ type: 'minecraft:item', name, functions: [cnt(min, max), looting] }] }, extra);
const chance = (name, p) => ({ rolls: 1, conditions: [killed, { condition: 'minecraft:random_chance_with_enchanted_bonus', enchantment: 'minecraft:looting', unenchanted_chance: p, enchanted_chance: { type: 'minecraft:linear', base: p + 0.02, per_level_above_first: 0.02 } }],
  entries: [{ type: 'minecraft:item', name }] });
const loot = (name, pools) => json(path.join(D, 'loot_table', 'entities', name + '.json'), { type: 'minecraft:entity', pools });
loot('lunar_sentinel', [pool('minecraft:iron_nugget', 1, 4), pool('minecraft:redstone', 0, 2), chance('projecthero:helium3_crystal', 0.35)]);
loot('martian_raider', [pool('projecthero:raw_martian_iron', 0, 2), pool('minecraft:bone', 0, 1), chance('projecthero:ares_crystal', 0.06)]);
loot('cryo_stalker', [pool('projecthero:cryo_ice', 0, 2), pool('projecthero:frozen_methane', 0, 1), chance('minecraft:blue_ice', 0.15)]);
loot('space_pirate', [pool('projecthero:stardust', 0, 2), pool('minecraft:gold_nugget', 1, 4), chance('projecthero:raw_meteoric_iron', 0.25), chance('projecthero:helium3_canister', 0.05)]);
const fixed = (name, min, max) => ({ rolls: 1, entries: [{ type: 'minecraft:item', name, functions: [cnt(min, max)] }] });
loot('ares_colossus', [fixed('projecthero:ares_crystal_core', 1, 1), fixed('projecthero:ares_crystal', 6, 12), fixed('projecthero:martian_iron_ingot', 8, 16),
  fixed('projecthero:star_alloy_ingot', 2, 4), fixed('projecthero:stardust', 4, 8), fixed('minecraft:diamond', 3, 6), fixed('projecthero:helium3_reactor_cell', 1, 1)]);

// sounds.json: re-pitched vanilla sounds, merged entry by entry
{
  const sp = path.join(A, 'sounds.json');
  const sounds = JSON.parse(fs.readFileSync(sp, 'utf8'));
  const S = (name, list, subtitle) => { sounds[name] = { subtitle: 'subtitles.projecthero.' + (subtitle || name), sounds: list.map(([n2, pitch, volume, stream]) => Object.assign({ name: n2, pitch: pitch || 1, volume: volume || 1 }, stream ? { stream: true } : {})) }; };
  S('lunar_sentinel_ambient', [['minecraft:block/beacon/ambient', 1.6, 0.5], ['minecraft:block/conduit/ambient_short1', 1.4, 0.6]]);
  S('lunar_sentinel_hurt', [['minecraft:mob/irongolem/hit1', 1.5], ['minecraft:mob/irongolem/hit2', 1.5]]);
  S('lunar_sentinel_death', [['minecraft:block/beacon/deactivate', 1.2], ['minecraft:mob/irongolem/death', 1.6]]);
  S('lunar_sentinel_shoot', [['minecraft:block/beacon/power_select', 2.0, 0.7], ['minecraft:mob/guardian/attack_loop', 1.8, 0.5]]);
  S('martian_raider_ambient', [['minecraft:mob/piglin/angry1', 0.7], ['minecraft:mob/piglin/angry2', 0.7], ['minecraft:mob/vindicator/idle1', 0.75]]);
  S('martian_raider_hurt', [['minecraft:mob/piglin_brute/hurt1', 0.8], ['minecraft:mob/piglin_brute/hurt2', 0.8]]);
  S('martian_raider_death', [['minecraft:mob/piglin_brute/death1', 0.75], ['minecraft:mob/vindicator/death1', 0.7]]);
  S('martian_raider_warcry', [['minecraft:mob/ravager/roar1', 1.4, 1.2], ['minecraft:mob/piglin_brute/angry1', 0.6, 1.4]]);
  S('cryo_stalker_ambient', [['minecraft:mob/stray/idle1', 0.6], ['minecraft:mob/stray/idle2', 0.6], ['minecraft:block/glass/step1', 0.5, 0.5]]);
  S('cryo_stalker_hurt', [['minecraft:block/glass/break1', 1.3, 0.8], ['minecraft:mob/stray/hurt1', 0.7]]);
  S('cryo_stalker_death', [['minecraft:block/glass/break2', 0.7], ['minecraft:mob/stray/death1', 0.6]]);
  S('cryo_stalker_freeze', [['minecraft:block/powder_snow/break1', 0.6, 1.2], ['minecraft:item/trident/hit1', 1.6, 0.6]]);
  S('space_pirate_ambient', [['minecraft:mob/pillager/idle1', 0.9], ['minecraft:mob/pillager/idle2', 0.9], ['minecraft:mob/pillager/idle3', 0.9]]);
  S('space_pirate_hurt', [['minecraft:mob/pillager/hurt1', 0.9], ['minecraft:mob/pillager/hurt2', 0.9]]);
  S('space_pirate_death', [['minecraft:mob/pillager/death1', 0.9], ['minecraft:mob/pillager/death2', 0.9]]);
  S('space_pirate_shoot', [['minecraft:mob/blaze/hit1', 1.9, 0.6], ['minecraft:item/crossbow/shoot1', 1.6, 0.8]]);
  S('space_pirate_jetpack', [['minecraft:item/firecharge/use', 1.4, 0.4], ['minecraft:mob/blaze/breathe1', 1.6, 0.4]]);
  S('space_bolt_hit', [['minecraft:block/amethyst/break1', 1.6, 0.6], ['minecraft:block/amethyst/break2', 1.6, 0.6]]);
  S('ares_colossus_wake', [['minecraft:mob/warden/emerge', 0.6, 2.0], ['minecraft:mob/irongolem/repair', 0.4, 1.5]]);
  S('ares_colossus_step', [['minecraft:mob/irongolem/walk1', 0.45, 1.5], ['minecraft:mob/irongolem/walk2', 0.45, 1.5], ['minecraft:mob/irongolem/walk3', 0.45, 1.5]]);
  S('ares_colossus_slam', [['minecraft:random/explode1', 0.6, 2.0], ['minecraft:mob/ravager/stun', 0.5, 2.0]]);
  S('ares_colossus_beam', [['minecraft:mob/guardian/attack_loop', 0.6, 1.5]]);
  S('ares_colossus_roar', [['minecraft:mob/ravager/roar1', 0.5, 2.5], ['minecraft:mob/warden/roar1', 0.7, 2.0]]);
  S('ares_colossus_hurt', [['minecraft:mob/irongolem/hit3', 0.5, 1.5], ['minecraft:mob/irongolem/hit4', 0.5, 1.5]]);
  S('ares_colossus_death', [['minecraft:mob/irongolem/death', 0.35, 3.0], ['minecraft:mob/warden/death', 0.6, 2.5]]);
  S('ares_colossus_music', [['minecraft:music/game/end/boss', 0.8, 1.0, true]]);
  fs.writeFileSync(sp, JSON.stringify(sounds, null, 2) + '\n');
}

// lang: merged key by key (never overwrite the file)
{
  // text-level merge (as space_v0177_assets.js does): new keys appended, changed values replaced in place, nothing else touched
  const lp = path.join(A, 'lang', 'en_us.json');
  const L = JSON.parse(fs.readFileSync(path.join(__dirname, 'space_v0177_phase3_lang.json'), 'utf8'));
  let s = fs.readFileSync(lp, 'utf8');
  const eol = s.includes('\r\n') ? '\r\n' : '\n';
  const have = JSON.parse(s);
  const add = Object.entries(L).filter(([k]) => !(k in have));
  if (add.length) {
    const body = add.map(([k, v]) => '  ' + JSON.stringify(k) + ': ' + JSON.stringify(v)).join(',' + eol);
    s = s.replace(/\s*\}\s*$/, ',' + eol + body + eol + '}' + eol);
  }
  const cur = JSON.parse(s);
  let changed = 0;
  for (const [k, v] of Object.entries(L)) if (cur[k] !== v) { s = s.replace(JSON.stringify(k) + ': ' + JSON.stringify(cur[k]), JSON.stringify(k) + ': ' + JSON.stringify(v)); changed++; }
  JSON.parse(s);
  fs.writeFileSync(lp, s);
  console.log('lang: added', add.length, 'changed', changed);
}
console.log('done');
