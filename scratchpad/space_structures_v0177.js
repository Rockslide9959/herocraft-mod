// v0.17.7 space travel, phase 2: the four space structures, reproducibly.
//   templates  src/main/resources/data/projecthero/structure/space/{lunar_base,martian_ruins,crashed_ship,pirate_outpost}.nbt
//   data       worldgen/structure + structure_set JSONs, loot_table/chests/space/*.json, the structure tags
// node scratchpad/space_structures_v0177.js          (prints each template's size, block count and marker positions)
//
// Facings in here are template-space (before the random rotation; the game rotates block states with the template).
// Coordinates: x east, y up, z south. 'air' carves; anything never set leaves the terrain alone.
'use strict';
const fs = require('fs');
const path = require('path');
const { Tpl, hash } = require('./space_structures_lib.js');

const RES = path.join(__dirname, '..', 'src', 'main', 'resources');
const D = path.join(RES, 'data', 'projecthero');
const NS = 'projecthero';
const json = (p, o) => { fs.mkdirSync(path.dirname(p), { recursive: true }); fs.writeFileSync(p, JSON.stringify(o, null, 2) + '\n'); };
const LOOT = n => `${NS}:chests/space/${n}`;
const report = {};

const dist2 = (x, z, cx, cz) => Math.hypot(x - cx, z - cz);
const facingFromAngle = a => { // the cardinal facing nearest to a direction (radians, atan2(dz, dx))
  const d = ((a % (2 * Math.PI)) + 2 * Math.PI) % (2 * Math.PI);
  return ['east', 'south', 'west', 'north'][Math.round(d / (Math.PI / 2)) % 4];
};
const inward = (x, z, cx, cz) => facingFromAngle(Math.atan2(cz - z, cx - x));
const outward = (x, z, cx, cz) => facingFromAngle(Math.atan2(z - cz, x - cx));

// ===================================================================================================== Abandoned Lunar Base
function lunarBase() {
  const SX = 55, SY = 24, SZ = 55, G = 4;
  const t = new Tpl(SX, SY, SZ);
  const HUB = [27, 30, 9], LAB = [47, 30, 6], HAB = [7, 30, 6];
  const markers = {};

  // a dome module: floor at G, hemisphere shell of radius r, glass above the base ring, ribs on 8 meridians, some panes broken
  function dome(cx, cz, r, salt) {
    for (let x = cx - r - 1; x <= cx + r + 1; x++) for (let z = cz - r - 1; z <= cz + r + 1; z++) {
      const hd = dist2(x, z, cx, cz);
      if (hd <= r + 0.5) {
        const ring = Math.abs(hd - Math.round(hd));
        let floor = 'ph:polished_moon_rock';
        if (Math.round(hd) % 4 === 0 && ring < 0.5 && hd > 1) floor = 'ph:moon_rock_bricks';
        if (hd < 1.6) floor = 'light_blue_concrete';
        t.set(x, G, z, floor);
        t.fill(x, G - 2, z, x, G - 1, z, 'ph:moon_rock_bricks');
      }
      for (let y = G + 1; y <= G + r + 1; y++) {
        const d = Math.hypot(x - cx, (y - G) * 1.0, z - cz);
        const h = y - G;
        if (d <= r - 0.5) { t.set(x, y, z, 'air'); continue; }
        if (d > r + 0.5) continue;
        const ang = Math.atan2(z - cz, x - cx);
        const f = ((ang / (Math.PI / 4)) % 1 + 1) % 1;
        const mer = Math.min(f, 1 - f) * (Math.PI / 4) * Math.max(1, hd) < 0.6;
        let b;
        if (h <= 2) b = mer ? 'white_concrete' : 'ph:polished_moon_rock';
        else if (h >= r - 1) b = 'white_concrete';
        else if (mer) b = 'iron_block';
        else b = hash(x, y, z, salt) < 0.13 ? 'air' : (h % 3 === 0 ? 'light_gray_stained_glass' : 'glass');
        t.set(x, y, z, b);
      }
    }
    t.set(cx, G + r, cz, 'sea_lantern');
    t.set(cx, G + r + 1, cz, 'white_concrete');
  }

  // a corridor tube from (x0, z0) to (x1, z1) (axis-aligned): octagonal, 5 wide, windows, ceiling lights, frame rings
  function corridor(x0, z0, x1, z1) {
    const alongX = z0 === z1;
    const a0 = alongX ? Math.min(x0, x1) : Math.min(z0, z1), a1 = alongX ? Math.max(x0, x1) : Math.max(z0, z1);
    const c = alongX ? z0 : x0;
    for (let a = a0; a <= a1; a++) for (let o = -2; o <= 2; o++) for (let h = 0; h <= 4; h++) {
      const x = alongX ? a : c + o, z = alongX ? c + o : a, y = G + h;
      const ao = Math.abs(o);
      const ring = (a - a0) % 5 === 0;
      if (h === 0) t.set(x, y, z, ao === 0 ? 'ph:polished_moon_rock' : ao === 1 ? 'smooth_stone' : 'ph:moon_rock_bricks');
      else if (ao <= 1 && h <= 3) t.set(x, y, z, 'air');
      else if (ao === 2 && h === 4) continue;
      else if (h === 4) t.set(x, y, z, ring ? 'ph:moon_rock_bricks' : 'white_concrete');
      else t.set(x, y, z, ring ? 'ph:moon_rock_bricks' : h === 2 && (a - a0) % 5 === 2 ? 'light_blue_stained_glass' : 'light_gray_concrete');
    }
    for (let a = a0 + 2; a <= a1 - 1; a += 4) t.set(alongX ? a : c, G + 3, alongX ? c : a, 'end_rod[facing=down]');
  }

  dome(HUB[0], HUB[1], HUB[2], 1);
  dome(LAB[0], LAB[1], LAB[2], 2);
  dome(HAB[0], HAB[1], HAB[2], 3);
  corridor(HUB[0] + HUB[2] - 1, 30, LAB[0] - LAB[2] + 1, 30);
  corridor(HAB[0] + HAB[2] - 1, 30, HUB[0] - HUB[2] + 1, 30);
  corridor(27, 18, 27, HUB[1] - HUB[2] + 1); // north to the airlock
  corridor(27, HUB[1] + HUB[2] - 1, 27, 43); // south to the extractor

  // ---- the hub: a ring of consoles round a holo-table, a map table, supply chest, regolith blown in through the broken panes
  const [hx, hz] = HUB;
  for (let x = hx - 4; x <= hx + 4; x++) for (let z = hz - 4; z <= hz + 4; z++) {
    const d = dist2(x, z, hx, hz);
    if (d > 3.5 && d <= 4.5 && Math.abs(x - hx) > 1 && Math.abs(z - hz) > 1) {
      t.set(x, G + 1, z, 'polished_deepslate');
      t.set(x, G + 2, z, (x + z) % 2 ? `observer[facing=${outward(x, z, hx, hz)}]` : 'polished_deepslate_slab[type=bottom]');
    }
  }
  t.fill(hx - 1, G + 1, hz - 1, hx + 1, G + 1, hz + 1, 'ph:polished_moon_rock');
  t.set(hx, G + 1, hz, 'light_blue_stained_glass');
  t.set(hx, G + 2, hz, 'end_rod[facing=up]');
  t.set(hx - 6, G + 1, hz + 3, 'cartography_table');
  t.set(hx - 6, G + 1, hz + 4, 'lectern[facing=east]');
  t.chest(hx + 6, G + 1, hz - 4, 'west', LOOT('lunar_base_storage'));
  t.set(hx + 6, G + 1, hz - 3, 'barrel[facing=up]', { id: 'minecraft:barrel', LootTable: LOOT('lunar_base_storage') });
  for (let i = 0; i < 9; i++) { // regolith drifts
    const a = hash(i, 7) * Math.PI * 2, r = 5 + hash(i, 8) * 3;
    const x = Math.round(hx + Math.cos(a) * r), z = Math.round(hz + Math.sin(a) * r);
    if (t.get(x, G + 1, z) === 'air') t.set(x, G + 1, z, hash(i, 9) < 0.5 ? 'ph:regolith' : 'ph:moon_rock_slab[type=bottom]');
  }

  // ---- the lab: benches round the wall, two specimen tanks with Helium-3, a research table, lab chests
  const [lx, lz] = LAB;
  for (let x = lx - 5; x <= lx + 5; x++) for (let z = lz - 5; z <= lz + 5; z++) {
    const d = dist2(x, z, lx, lz);
    if (d > 3.6 && d <= 4.6 && Math.abs(z - lz) > 1) {
      t.set(x, G + 1, z, 'smooth_quartz');
      const k = hash(x, z, 31);
      t.set(x, G + 2, z, k < 0.25 ? 'brewing_stand' : k < 0.4 ? 'cauldron' : k < 0.55 ? 'ph:polished_moon_rock_slab[type=bottom]' : k < 0.65 ? 'glass' : null);
    }
  }
  for (const [ox, oz] of [[0, -2], [0, 2]]) {
    t.set(lx + ox, G + 1, lz + oz, 'iron_block');
    t.set(lx + ox, G + 2, lz + oz, 'light_blue_stained_glass');
    t.set(lx + ox, G + 3, lz + oz, 'ph:helium3_ore');
    t.set(lx + ox, G + 4, lz + oz, 'light_blue_stained_glass');
    t.set(lx + ox, G + 5, lz + oz, 'iron_block');
  }
  t.set(lx + 2, G + 1, lz, 'smithing_table');
  t.set(lx - 2, G + 1, lz, 'lectern[facing=east]');
  t.chest(lx + 4, G + 1, lz - 1, 'west', LOOT('lunar_base_lab'));
  t.chest(lx + 4, G + 1, lz + 1, 'west', LOOT('lunar_base_lab'));
  t.set(lx + 3, G + 1, lz - 3, 'glass'); // a cracked sample case
  t.set(lx + 3, G + 2, lz - 3, 'ph:helium3_ore');

  // ---- the habitat: bunks, lockers, a galley, a mess table
  const [bx, bz] = HAB;
  for (const dz of [-3, -1, 1, 3]) { t.set(bx - 4, G + 1, bz + dz, 'white_bed[facing=west,part=head]'); t.set(bx - 3, G + 1, bz + dz, 'white_bed[facing=west,part=foot]'); }
  for (const dx of [-2, -1, 0, 1]) t.set(bx + dx, G + 1, bz - 5, 'barrel[facing=south]', { id: 'minecraft:barrel', LootTable: LOOT('lunar_base_storage') });
  t.set(bx + 2, G + 1, bz + 4, 'smoker[facing=north]');
  t.set(bx + 1, G + 1, bz + 4, 'furnace[facing=north]');
  t.set(bx + 3, G + 1, bz + 3, 'ph:polished_moon_rock');
  t.set(bx + 3, G + 2, bz + 3, 'lantern[hanging=false]');
  t.set(bx + 1, G + 1, bz, 'iron_bars'); t.set(bx + 1, G + 2, bz, 'smooth_quartz_slab[type=bottom]');
  t.set(bx + 2, G + 1, bz, 'ph:moon_rock_stairs[facing=west]'); t.set(bx, G + 1, bz, 'ph:moon_rock_stairs[facing=east]');

  // ---- the airlock (iron doors with buttons both sides, warning stripes) and the landing pad with a parked lander
  const AZ0 = 12, AZ1 = 18;
  for (let x = 24; x <= 30; x++) for (let z = AZ0; z <= AZ1; z++) for (let h = 0; h <= 5; h++) {
    const edge = x === 24 || x === 30 || z === AZ0 || z === AZ1;
    const y = G + h;
    if (h === 0) t.set(x, y, z, (x + z) % 2 && !edge ? 'yellow_concrete' : 'black_concrete');
    else if (h === 5) t.set(x, y, z, edge ? 'iron_block' : 'white_concrete');
    else if (edge) t.set(x, y, z, (x === 24 || x === 30) && (z === AZ0 || z === AZ1) ? 'iron_block' : 'white_concrete');
    else t.set(x, y, z, 'air');
  }
  t.set(27, G + 5, 15, 'sea_lantern');
  for (const z of [AZ0, AZ1]) {
    const f = z === AZ0 ? 'north' : 'south';
    t.set(27, G + 1, z, `iron_door[facing=${f},half=lower,hinge=left]`);
    t.set(27, G + 2, z, `iron_door[facing=${f},half=upper,hinge=left]`);
    t.set(26, G + 1, z, 'white_concrete'); t.set(28, G + 1, z, 'white_concrete');
    t.set(26, G + 2, z, 'white_concrete'); t.set(28, G + 2, z, 'white_concrete');
    t.set(28, G + 2, z - 1, 'stone_button[face=wall,facing=north]');
    t.set(28, G + 2, z + 1, 'stone_button[face=wall,facing=south]');
  }
  t.set(25, G + 1, 14, 'barrel[facing=up]', { id: 'minecraft:barrel', LootTable: LOOT('lunar_base_storage') });
  // the pad
  for (let x = 20; x <= 34; x++) for (let z = 0; z <= 10; z++) {
    const edge = x === 20 || x === 34 || z === 0 || z === 10;
    let b = edge ? 'ph:moon_rock_bricks' : 'ph:polished_moon_rock';
    const lx_ = x - 27, lz_ = z - 5; // the H
    if (!edge && ((Math.abs(lx_) === 3 && Math.abs(lz_) <= 3) || (lz_ === 0 && Math.abs(lx_) <= 3))) b = 'yellow_concrete';
    if ((x === 20 || x === 34) && (z === 0 || z === 10)) b = 'sea_lantern';
    t.set(x, G, z, b);
    t.set(x, G - 1, z, 'ph:moon_rock');
    t.fill(x, G + 1, z, x, G + 4, z, 'air');
  }
  // the lander: four legs, a boxy hull with a window, a ladder
  const LX = 30, LZ = 3;
  for (const [ox, oz] of [[-2, -2], [2, -2], [-2, 2], [2, 2]]) { t.set(LX + ox, G + 1, LZ + oz, 'end_rod[facing=up]'); t.set(LX + ox, G + 2, LZ + oz, 'iron_bars'); }
  t.fill(LX - 1, G + 3, LZ - 1, LX + 1, G + 4, LZ + 1, 'white_concrete');
  t.fill(LX - 1, G + 5, LZ - 1, LX + 1, G + 5, LZ + 1, 'ph:polished_moon_rock_slab[type=bottom]');
  t.set(LX, G + 4, LZ + 1, 'glass'); t.set(LX + 1, G + 3, LZ, 'iron_block'); t.set(LX - 1, G + 3, LZ, 'iron_block');
  t.set(LX, G + 2, LZ - 1, 'lightning_rod[facing=down]');
  t.set(LX, G + 3, LZ + 2, 'ladder[facing=south]'); t.set(LX, G + 4, LZ + 2, 'ladder[facing=south]');

  // ---- the Helium-3 extractor: a derrick over a drill housing, two glowing storage tanks, pipes, a control desk
  const EX = 27, EZ = 48;
  for (let x = EX - 5; x <= EX + 5; x++) for (let z = EZ - 5; z <= EZ + 5; z++) {
    const edge = Math.abs(x - EX) === 5 || Math.abs(z - EZ) === 5;
    t.set(x, G, z, edge ? 'iron_block' : (x + z) % 2 ? 'ph:polished_moon_rock' : 'smooth_stone');
    t.fill(x, G + 1, z, x, G + 3, z, 'air');
  }
  // the derrick legs (stepping inward going up) and the braces
  for (let h = 1; h <= 16; h++) {
    const k = Math.floor((h - 1) / 5);
    for (const [sx, sz] of [[-1, -1], [1, -1], [-1, 1], [1, 1]]) {
      const x = EX + sx * (4 - k), z = EZ + sz * (4 - k);
      t.set(x, G + h, z, 'iron_block');
      if (h % 5 === 0) {
        for (let i = -(3 - k); i <= 3 - k; i++) { t.set(EX + i, G + h, EZ + sz * (4 - k), 'iron_bars'); t.set(EX + sx * (4 - k), G + h, EZ + i, 'iron_bars'); }
      }
    }
  }
  t.fill(EX - 1, G + 17, EZ - 1, EX + 1, G + 17, EZ + 1, 'iron_block');
  t.set(EX, G + 18, EZ, 'lightning_rod[facing=up]');
  t.set(EX + 1, G + 18, EZ + 1, 'red_concrete'); t.set(EX - 1, G + 18, EZ - 1, 'end_rod[facing=up]');
  for (let y = G + 5; y <= G + 16; y++) t.set(EX, y, EZ, 'chain[axis=y]');
  t.fill(EX - 1, G + 1, EZ - 1, EX + 1, G + 3, EZ + 1, 'waxed_copper_block');
  t.fill(EX - 1, G + 4, EZ - 1, EX + 1, G + 4, EZ + 1, 'waxed_cut_copper_slab[type=bottom]');
  t.set(EX, G + 4, EZ, 'waxed_cut_copper');
  t.set(EX, G + 2, EZ - 2, 'blast_furnace[facing=north,lit=true]');
  for (let y = 0; y < G; y++) t.set(EX, y, EZ, 'polished_basalt[axis=y]'); // the drill string, into the ground
  // the tanks
  for (const tx of [EX - 9, EX + 9]) {
    for (let x = tx - 2; x <= tx + 2; x++) for (let z = EZ - 2; z <= EZ + 2; z++) {
      const d = dist2(x, z, tx, EZ);
      if (d > 2.5) continue;
      t.set(x, G, z, 'iron_block');
      for (let h = 1; h <= 6; h++) t.set(x, G + h, z, d > 1.5 ? (h === 1 || h === 6 ? 'iron_block' : 'light_blue_stained_glass') : h === 6 ? 'iron_block' : 'ph:helium3_ore');
      t.set(x, G + 7, z, d <= 1.5 ? 'iron_block' : null);
    }
    const dir = tx < EX ? 1 : -1;
    for (let x = tx + dir * 3; x !== EX + dir * -2; x += dir) t.set(x, G + 2, EZ, 'waxed_cut_copper'); // pipe to the housing
  }
  t.set(EX + 3, G + 1, EZ + 4, 'lectern[facing=north]');
  t.chest(EX - 3, G + 1, EZ + 4, 'north', LOOT('helium3_extractor'));
  t.chest(EX - 2, G + 1, EZ + 4, 'north', LOOT('helium3_extractor'));

  // ---- a solar array (some panels gone) and an antenna mast with a dish
  for (let x = 2; x <= 14; x += 2) for (let z = 40; z <= 50; z++) {
    if ((z - 40) % 4 === 3) continue;
    t.set(x, G + 1, z, 'iron_bars');
    if (hash(x, z, 51) > 0.18) t.set(x, G + 2, z, 'daylight_detector');
    if (hash(x, z, 52) > 0.18) t.set(x + 1, G + 2, z, 'daylight_detector');
  }
  const MX = 44, MZ = 14;
  for (let y = G + 1; y <= G + 11; y++) t.set(MX, y, MZ, 'iron_bars');
  t.set(MX, G, MZ, 'ph:polished_moon_rock');
  t.set(MX, G + 12, MZ, 'lightning_rod[facing=up]');
  for (let dx = -1; dx <= 1; dx++) for (let dz = -1; dz <= 1; dz++) t.set(MX + dx + 1, G + 8 + (dz + 1 > 1 ? 1 : 0), MZ + dz, dx === -1 && dz === 0 ? 'white_concrete' : 'smooth_quartz_slab[type=top]');

  // debris round the base
  for (let i = 0; i < 26; i++) {
    const x = Math.floor(hash(i, 61) * SX), z = Math.floor(hash(i, 62) * SZ);
    if (t.isSet(x, G + 1, z) || t.isSet(x, G, z)) continue;
    const k = hash(i, 63);
    t.set(x, G + 1, z, k < 0.4 ? 'ph:polished_moon_rock_slab[type=bottom]' : k < 0.6 ? 'iron_trapdoor[half=bottom,facing=north]' : k < 0.8 ? 'daylight_detector' : 'white_concrete');
  }
  report.lunar_base = { size: [SX, SY, SZ], ground: G, markers };
  return t;
}

// ===================================================================================================== Martian Ruins + arena
function martianRuins() {
  const SX = 85, SY = 36, SZ = 85, G = 16;
  const t = new Tpl(SX, SY, SZ);
  const C = 42, FLOOR = 2, ARENA = 14.5, TIERS = 22.5, WALL = 24.5;
  const tierTop = r => FLOOR + Math.min(G - FLOOR, Math.ceil((r - ARENA) * (G - FLOOR) / (TIERS - ARENA)));
  const markers = {};

  // ---- the pit: patterned floor, stepped seating, retaining wall, rim wall with crenellations
  for (let x = C - 26; x <= C + 26; x++) for (let z = C - 26; z <= C + 26; z++) {
    const r = dist2(x, z, C, C);
    if (r > WALL + 1) continue;
    t.fill(x, 0, z, x, FLOOR - 1, z, 'ph:martian_rock');
    if (r <= ARENA) {
      const ang = Math.atan2(z - C, x - C);
      const spoke = Math.abs(((ang / (Math.PI / 4)) % 1 + 1) % 1 - 0.5) > 0.5 - 0.55 / Math.max(r, 1);
      let b = 'ph:polished_martian_rock';
      if (Math.abs(r - 10) < 0.5) b = 'red_terracotta';
      else if (r > 13.5) b = 'ph:martian_rock_bricks';
      else if (spoke && r > 7) b = 'cut_red_sandstone';
      t.set(x, FLOOR, z, b);
      t.fill(x, FLOOR + 1, z, x, G + 2, z, 'air');
    } else if (r <= TIERS) {
      const top = tierTop(r);
      t.fill(x, FLOOR, z, x, top - 1, z, 'ph:martian_rock_bricks');
      t.set(x, top, z, hash(x, z, 5) < 0.08 ? 'ph:martian_sand' : `ph:martian_rock_brick_stairs[facing=${outward(x, z, C, C)},half=bottom]`);
      t.fill(x, top + 1, z, x, G + 2, z, 'air');
    } else if (r <= WALL) {
      t.fill(x, FLOOR, z, x, G, z, 'ph:martian_rock_bricks');
      t.fill(x, G + 1, z, x, G + 2, z, 'air');
    } else {
      t.set(x, G + 1, z, 'ph:martian_rock_bricks');
      const ang = Math.atan2(z - C, x - C);
      t.set(x, G + 2, z, Math.floor((ang + Math.PI) * 24 / Math.PI) % 2 ? 'ph:martian_rock_bricks' : 'ph:martian_rock_brick_slab[type=bottom]');
      t.set(x, G, z, 'ph:martian_rock_bricks');
    }
  }
  // eight crystal-topped pillars on the rim
  for (let k = 0; k < 8; k++) {
    const a = (k + 0.5) * Math.PI / 4;
    const x = Math.round(C + Math.cos(a) * 25), z = Math.round(C + Math.sin(a) * 25);
    t.fill(x, G + 1, z, x, G + 6, z, 'ph:martian_rock_bricks');
    t.set(x, G + 7, z, 'ph:polished_martian_rock');
    t.set(x, G + 8, z, 'ph:ares_crystal_cluster[facing=up]');
  }
  // ---- four stair entrances cut through the seating, gate pillars at the top, vault alcoves on two of them
  const AX = { east: [1, 0], west: [-1, 0], south: [0, 1], north: [0, -1] };
  for (const [f, [dx, dz]] of Object.entries(AX)) {
    const P = (a, o) => [C + dx * a - dz * o, C + dz * a + dx * o]; // a = along (outward), o = across
    for (let a = 15; a <= 30; a++) {
      const step = Math.min(G, FLOOR + (a - 14));
      for (let o = -2; o <= 2; o++) {
        const [x, z] = P(a, o);
        if (Math.abs(o) === 2) {
          t.fill(x, FLOOR, z, x, Math.max(step + 1, a <= 25 ? G : step + 1), z, 'ph:martian_rock_bricks');
          if (a > 25) t.fill(x, step + 2, z, x, G + 2, z, 'air');
          continue;
        }
        t.fill(x, FLOOR, z, x, step - 1, z, 'ph:martian_rock_bricks');
        t.set(x, step, z, step < G ? `ph:martian_rock_brick_stairs[facing=${f},half=bottom]` : 'ph:martian_rock_bricks');
        t.fill(x, step + 1, z, x, G + 4, z, 'air');
      }
    }
    for (const o of [-2, 2]) { // the gate at the top
      const [x, z] = P(31, o);
      t.fill(x, G - 1, z, x, G + 5, z, 'ph:polished_martian_rock');
      t.set(x, G + 6, z, 'chiseled_red_sandstone');
    }
    for (let o = -2; o <= 2; o++) { const [x, z] = P(31, o); t.set(x, G + 6, z, o === 0 ? 'ph:ares_crystal_ore' : 'ph:polished_martian_rock'); t.set(x, G, z, 'ph:martian_rock_bricks'); }
    for (let o = -1; o <= 1; o++) { const [x, z] = P(31, o); t.fill(x, G + 1, z, x, G + 5, z, 'air'); }
    // the arch at the bottom, onto the arena floor
    for (const o of [-2, 2]) { const [x, z] = P(14, o); t.fill(x, FLOOR + 1, z, x, FLOOR + 5, z, 'ph:polished_martian_rock'); }
    for (let o = -2; o <= 2; o++) { const [x, z] = P(14, o); t.set(x, FLOOR + 6, z, 'chiseled_red_sandstone'); }
    if (f === 'north' || f === 'south') { // a vault alcove in the stair wall, with a chest
      for (let a = 18; a <= 20; a++) for (let h = 1; h <= 3; h++) { const [x, z] = P(a, -3); t.set(x, FLOOR + (a - 14) + h, z, 'air'); }
      const [x, z] = P(19, -3);
      for (let a = 17; a <= 21; a++) for (let h = 0; h <= 4; h++) { const [wx, wz] = P(a, -4); t.set(wx, FLOOR + (19 - 14) + h, wz, 'ph:martian_rock_bricks'); }
      const across = facingFromAngle(Math.atan2(dx, -dz)); // facing back into the stairway
      t.chest(x, FLOOR + 6, z, across, LOOT('martian_ruins_vault'));
      const [cx, cz] = P(19, -3);
      t.set(cx, FLOOR + 8, cz, 'ph:ares_crystal_cluster[facing=down]');
    }
  }
  // ---- four broken pillars on the arena floor (cover), crystals round the floor's edge
  for (let k = 0; k < 4; k++) {
    const a = (k + 0.5) * Math.PI / 2;
    const px = Math.round(C + Math.cos(a) * 11), pz = Math.round(C + Math.sin(a) * 11);
    const h = 4 + Math.floor(hash(k, 3) * 5);
    t.fill(px, FLOOR + 1, pz, px + 1, FLOOR + h, pz + 1, 'ph:martian_rock_bricks');
    t.set(px, FLOOR + h + 1, pz, 'ph:martian_rock_brick_slab[type=bottom]');
    t.set(px + 2, FLOOR + 1, pz, 'ph:martian_rock_bricks'); t.set(px + 2, FLOOR + 1, pz + 1, 'ph:martian_rock_brick_stairs[facing=west]');
  }
  for (let k = 0; k < 16; k++) {
    const a = k * Math.PI / 8 + 0.2;
    const x = Math.round(C + Math.cos(a) * 13), z = Math.round(C + Math.sin(a) * 13);
    if (t.get(x, FLOOR + 1, z) === 'air') t.set(x, FLOOR + 1, z, 'ph:ares_crystal_cluster[facing=up]');
  }
  // ---- the central dais and the sealed chamber where the Ares Colossus sleeps
  for (let x = C - 9; x <= C + 9; x++) for (let z = C - 9; z <= C + 9; z++) {
    const r = dist2(x, z, C, C);
    if (r <= 6.5) t.fill(x, FLOOR + 1, z, x, FLOOR + 3, z, r > 5.5 ? 'ph:martian_rock_bricks' : 'ph:polished_martian_rock');
  }
  for (const [f, [dx, dz]] of Object.entries(AX)) for (let s = 0; s < 3; s++) for (let o = -1; o <= 1; o++) {
    const a = 9 - s, x = C + dx * a - dz * o, z = C + dz * a + dx * o;
    const inwardF = { east: 'west', west: 'east', north: 'south', south: 'north' }[f];
    t.fill(x, FLOOR + 1, z, x, FLOOR + s, z, 'ph:martian_rock_bricks');
    t.set(x, FLOOR + 1 + s, z, `ph:martian_rock_brick_stairs[facing=${inwardF},half=bottom]`);
  }
  const DY = FLOOR + 4, DR = 5; // the chamber floor rests on the dais top (FLOOR + 3)
  for (let x = C - DR - 1; x <= C + DR + 1; x++) for (let z = C - DR - 1; z <= C + DR + 1; z++) for (let y = DY; y <= DY + DR + 1; y++) {
    const d = Math.hypot(x - C, y - DY, z - C);
    if (d <= DR - 0.5) { t.set(x, y, z, 'air'); continue; }
    if (d > DR + 0.5) continue;
    const ang = Math.atan2(z - C, x - C), h = y - DY;
    const slit = Math.abs(((ang / (Math.PI / 4)) % 1 + 1) % 1 - 0.5) < 0.12 && h >= 1 && h <= 3;
    t.set(x, y, z, slit ? 'red_stained_glass' : h >= DR - 1 ? 'ph:martian_rock_bricks' : 'ph:polished_martian_rock');
  }
  for (let x = C - 4; x <= C + 4; x++) for (let z = C - 4; z <= C + 4; z++) {
    const r = dist2(x, z, C, C);
    if (r <= 4.5) t.set(x, DY - 1, z, r < 1.5 ? 'chiseled_red_sandstone' : r > 3.4 ? 'ph:ares_crystal_ore' : 'ph:polished_martian_rock');
  }
  for (const [ox, oz] of [[3, 0], [-3, 0], [0, 3], [0, -3]]) t.set(C + ox, DY, C + oz, 'ph:ares_crystal_cluster[facing=up]');
  t.set(C, DY + DR + 1, C, 'ph:ares_crystal_cluster[facing=up]');
  t.set(C, DY, C, 'ph:ares_colossus_marker');
  markers.ares_colossus_marker = [C, DY, C];

  // ---- the temple (north-east corner): a stepped base, a pillared portico, a stepped roof, an altar with the relic chest
  const TX = 69, TZ = 15;
  for (let k = 0; k < 3; k++) {
    const hw = 9 - k;
    for (let x = TX - hw; x <= TX + hw; x++) for (let z = TZ - hw; z <= TZ + hw; z++) {
      const edge = Math.abs(x - TX) === hw || Math.abs(z - TZ) === hw;
      t.set(x, G + k, z, edge && k > 0 ? `ph:martian_rock_brick_stairs[facing=${inward(x, z, TX, TZ)},half=bottom]` : 'ph:martian_rock_bricks');
      t.fill(x, G + k + 1, z, x, G + k + 3, z, 'air');
    }
  }
  const tx0 = TX - 5, tx1 = TX + 5, tz0 = TZ - 6, tz1 = TZ + 3, top = G + 2;
  for (let x = tx0; x <= tx1; x++) for (let z = tz0; z <= tz1; z++) for (let y = top + 1; y <= top + 6; y++) {
    const wall = x === tx0 || x === tx1 || z === tz0 || z === tz1;
    t.set(x, y, z, wall ? (y === top + 3 && !(x === tx0 || x === tx1) && z === tz0 ? 'red_glazed_terracotta[facing=south]' : 'ph:martian_rock_bricks') : 'air');
  }
  for (let x = tx0 + 1; x <= tx1 - 1; x++) for (let z = tz0 + 1; z <= tz1 + 5; z++) t.set(x, top, z, x === TX ? 'red_terracotta' : 'ph:polished_martian_rock');
  for (const z of [tz0 + 2, tz0 + 4, tz0 + 6]) for (const x of [tx0, tx1]) t.set(x, top + 3, z, `red_glazed_terracotta[facing=${x === tx0 ? 'east' : 'west'}]`);
  for (let y = top + 1; y <= top + 4; y++) for (let x = TX - 1; x <= TX + 1; x++) t.set(x, y, tz1, 'air'); // the doorway
  t.set(TX, top + 4, tz1, 'chiseled_red_sandstone');
  for (const x of [tx0, tx0 + 3, tx1 - 3, tx1]) { // the portico
    for (let y = top + 1; y <= top + 5; y++) t.set(x, y, tz1 + 4, 'ph:polished_martian_rock');
    t.set(x, top + 6, tz1 + 4, 'chiseled_red_sandstone');
  }
  for (let x = tx0; x <= tx1; x++) for (let z = tz1 + 1; z <= tz1 + 4; z++) t.set(x, top + 7, z, 'ph:martian_rock_brick_slab[type=bottom]');
  for (let k = 0; k <= 4; k++) { // the stepped roof
    for (let x = tx0 - 1 + k; x <= tx1 + 1 - k; x++) for (let z = tz0 - 1 + k; z <= tz1 + 1 - k; z++) {
      const edge = x === tx0 - 1 + k || x === tx1 + 1 - k || z === tz0 - 1 + k || z === tz1 + 1 - k;
      t.set(x, top + 7 + k, z, edge ? `ph:martian_rock_brick_stairs[facing=${inward(x, z, TX, (tz0 + tz1) / 2)},half=bottom]` : 'ph:martian_rock_bricks');
    }
  }
  t.set(TX, top + 12, Math.round((tz0 + tz1) / 2), 'ph:ares_crystal_cluster[facing=up]');
  // the altar
  t.fill(TX - 1, top + 1, tz0 + 2, TX + 1, top + 1, tz0 + 2, 'ph:polished_martian_rock');
  t.set(TX, top + 1, tz0 + 2, 'chiseled_red_sandstone');
  t.set(TX, top + 2, tz0 + 2, 'ph:ares_crystal_cluster[facing=up]');
  t.chest(TX, top + 1, tz0 + 1, 'south', LOOT('martian_ruins_temple'));
  for (const x of [tx0 + 1, tx1 - 1]) for (const z of [tz0 + 1, tz1 - 1]) { t.set(x, top + 1, z, 'decorated_pot[facing=south]'); t.set(x, top + 5, z, 'ph:ares_crystal_cluster[facing=down]'); }
  // the processional way from the temple steps to the north gate, half buried in sand, broken columns along it
  const wayFrom = [TX - 2, TZ + 10], wayTo = [C + 3, C - 33];
  for (let i = 0; i <= 40; i++) {
    const x = Math.round(wayFrom[0] + (wayTo[0] - wayFrom[0]) * i / 40), z = Math.round(wayFrom[1] + (wayTo[1] - wayFrom[1]) * i / 40);
    for (let o = -1; o <= 1; o++) for (let p = -1; p <= 1; p++) {
      if (t.get(x + o, G, z + p) === 'ph:martian_rock_bricks' && t.isSet(x + o, G + 1, z + p)) continue;
      t.set(x + o, G, z + p, hash(x + o, z + p, 9) < 0.3 ? 'ph:martian_sand' : 'ph:martian_rock_bricks');
    }
    if (i % 8 === 4) for (const s of [-3, 3]) {
      const h = 1 + Math.floor(hash(i, s, 11) * 4);
      t.fill(x + s, G + 1, z - s, x + s, G + h, z - s, 'ph:polished_martian_rock');
    }
  }
  // ---- the obelisk field (south-west), and a few more in the other corners; one fallen, one hiding a chest
  function obelisk(x, z, H, salt, chest) {
    t.fill(x - 1, G, z - 1, x + 2, G, z + 2, 'ph:martian_rock_bricks');
    t.fill(x - 1, G + 1, z - 1, x + 2, G + 1, z + 2, 'ph:martian_rock_brick_slab[type=bottom]');
    for (let y = G + 1; y <= G + 1 + H; y++) for (const [ox, oz] of [[0, 0], [1, 0], [0, 1], [1, 1]]) {
      const glyph = (y - G) % 3 === 0 && hash(x + ox, y, z + oz, salt) < 0.6;
      t.set(x + ox, y, z + oz, glyph ? 'chiseled_red_sandstone' : 'ph:polished_martian_rock');
    }
    t.set(x, G + 2 + H, z, 'ph:martian_rock_bricks');
    t.set(x, G + 3 + H, z, 'ph:polished_martian_rock_slab[type=bottom]');
    t.set(x + 1, G + 2 + H, z + 1, 'ph:martian_rock_brick_slab[type=bottom]');
    t.set(x, G + 4 + H, z, 'ph:ares_crystal_cluster[facing=up]');
    if (chest) t.chest(x, G, z, 'north', LOOT('martian_ruins_vault'));
  }
  const spots = [[10, 62, 12], [18, 70, 9], [8, 76, 14], [22, 60, 7], [16, 80, 11], [26, 76, 8], [12, 12, 10], [70, 70, 12], [76, 62, 7]];
  spots.forEach(([x, z, H], i) => obelisk(x, z, H, i, i === 1));
  for (let i = 0; i < 11; i++) { // the fallen one, broken in three
    if (i % 4 === 3) continue;
    for (const oz of [0, 1]) for (const oy of [0, 1]) t.set(30 + i, G + 1 + oy, 67 + oz, oy === 1 && i % 3 === 0 ? 'chiseled_red_sandstone' : 'ph:polished_martian_rock');
  }
  t.set(41, G + 1, 67, 'ph:martian_rock_bricks');
  report.martian_ruins = { size: [SX, SY, SZ], ground: G, markers };
  return t;
}

// ===================================================================================================== Crashed Alien Ship
function crashedShip() {
  const SX = 60, SY = 22, SZ = 30, G = 9;
  const t = new Tpl(SX, SY, SZ);
  const CX = 22, CY = 9, CZ = 15;
  const pitch = 9 * Math.PI / 180, roll = 6 * Math.PI / 180;
  // world -> ship frame (undo the nose-down pitch round z and the roll round x)
  const local = (x, y, z) => {
    let dx = x - CX, dy = y - CY, dz = z - CZ;
    // roll (about x)
    let y1 = dy * Math.cos(roll) + dz * Math.sin(roll), z1 = -dy * Math.sin(roll) + dz * Math.cos(roll);
    // pitch (about z): nose (+x) down
    let x2 = dx * Math.cos(pitch) - y1 * Math.sin(pitch), y2 = dx * Math.sin(pitch) + y1 * Math.cos(pitch);
    return [x2, y2, z1];
  };
  const A = 18, B = 4.6, Cc = 7.6;
  const body = (lx, ly, lz, s) => (lx / (A - s)) ** 2 + (ly / (B - s)) ** 2 + (lz / (Cc - s)) ** 2;
  const canopy = (lx, ly, lz, s) => ((lx - 9) / (5.5 - s)) ** 2 + ((ly - 3) / (3 - s)) ** 2 + (lz / (3.4 - s)) ** 2;
  const nacelle = (lx, ly, lz) => lx > -22 && lx < -10 && ((ly + 0.5) ** 2 + (Math.abs(lz) - 4.5) ** 2) < 2.6 ** 2;
  const wing = (lx, ly, lz) => { const a = Math.abs(lz); return a >= 6.5 && a <= 14 && Math.abs(ly + 0.5) <= 0.7 && lx <= 3 - (a - 6.5) * 1.4 && lx >= -12 + (a - 6.5) * 0.35; };
  const breach = (x, y, z) => Math.hypot(x - 30, y - 10, z - 22) < 3.6; // the torn side, by the cockpit
  for (let x = 0; x < SX; x++) for (let y = 0; y < SY; y++) for (let z = 0; z < SZ; z++) {
    const [lx, ly, lz] = local(x + 0.5, y + 0.5, z + 0.5);
    const outer = body(lx, ly, lz, 0) <= 1, inner = body(lx, ly, lz, 1.2) <= 1;
    const cOut = canopy(lx, ly, lz, 0) <= 1, cIn = canopy(lx, ly, lz, 1) <= 1;
    let b = null;
    if (outer || cOut) {
      if ((inner || cIn) && ly > -2.4) b = 'air';
      else if (inner && ly <= -2.4) b = ly > -3.4 ? 'polished_deepslate' : 'deepslate_tiles';
      else if (cOut && !outer) b = 'purple_stained_glass';
      else if (Math.abs(ly) < 0.6) b = 'prismarine_bricks'; // the equator band
      else if (Math.abs(lz) < 0.6 && ly > 0) b = 'sea_lantern'; // the spine light
      else b = hash(x, y, z, 3) < 0.1 ? 'warped_wart_block' : 'dark_prismarine';
      if (b !== 'air' && breach(x, y, z) && ly > -2.4) b = hash(x, y, z, 4) < 0.2 ? 'crying_obsidian' : 'air';
    } else if (nacelle(lx, ly, lz)) {
      b = lx < -20 ? 'sea_lantern' : lx < -18.5 ? 'amethyst_block' : 'dark_prismarine';
    } else if (wing(lx, ly, lz)) {
      b = Math.abs(lz) > 12.5 ? 'prismarine_bricks' : 'dark_prismarine';
      if (lz < 0 && lx < -6 && hash(x, z, 5) < 0.5) b = null; // the left wing snapped off
    }
    if (b) t.set(x, y, z, b);
  }
  // inside: bulkheads with doorways, the cockpit, the cargo bay, the engine room
  const deck = (x, z) => { for (let y = 0; y < SY; y++) { const [lx, ly, lz] = local(x + 0.5, y + 0.5, z + 0.5); if (ly > -2.4 && body(lx, ly, lz, 1.2) <= 1) return y; } return -1; };
  for (const bxw of [CX - 8, CX + 6]) for (let z = CZ - 6; z <= CZ + 6; z++) for (let y = 0; y < SY; y++) {
    const [lx, ly, lz] = local(bxw + 0.5, y + 0.5, z + 0.5);
    if (body(lx, ly, lz, 1.2) <= 1 && ly > -2.4) t.set(bxw, y, z, Math.abs(lz) <= 1.2 && ly < 0.9 ? 'air' : Math.abs(lz) <= 1.6 ? 'end_rod[facing=up]' : 'dark_prismarine');
  }
  const put = (x, z, spec, dy = 0, beNbt) => { const y = deck(x, z); if (y >= 0) t.set(x, y + dy, z, spec, beNbt); };
  // cockpit (nose, +x): seats, consoles, a lectern log
  for (const z of [CZ - 2, CZ + 2]) { put(CX + 11, z, 'polished_deepslate_stairs[facing=west]'); put(CX + 13, z, 'observer[facing=west]'); put(CX + 13, z, 'end_rod[facing=up]', 1); }
  put(CX + 13, CZ, 'lectern[facing=west]');
  put(CX + 14, CZ - 1, 'target'); put(CX + 14, CZ + 1, 'target');
  // cargo bay: chests, barrels, specimen tubes, spilled crystals
  t.set(0, 0, 0, null);
  put(CX - 2, CZ - 4, 'chest[facing=south]', 0, { id: 'minecraft:chest', LootTable: LOOT('crashed_ship') });
  put(CX + 2, CZ + 4, 'chest[facing=north]', 0, { id: 'minecraft:chest', LootTable: LOOT('crashed_ship') });
  put(CX - 4, CZ + 4, 'barrel[facing=up]', 0, { id: 'minecraft:barrel', LootTable: LOOT('crashed_ship') });
  for (const [ox, oz] of [[0, -4], [3, -4]]) { put(CX + ox, CZ + oz, 'light_blue_stained_glass'); put(CX + ox, CZ + oz, 'sea_pickle[pickles=4,waterlogged=false]', 1); }
  put(CX - 1, CZ + 2, 'amethyst_cluster[facing=up]'); put(CX + 1, CZ - 1, 'small_amethyst_bud[facing=up]');
  // engine room (rear): a cracked core in a cage
  put(CX - 12, CZ, 'amethyst_block'); put(CX - 12, CZ, 'crying_obsidian', 1); put(CX - 12, CZ, 'amethyst_block', 2);
  for (const [ox, oz] of [[-1, -1], [1, -1], [-1, 1], [1, 1], [0, -1], [0, 1], [-1, 0], [1, 0]]) put(CX - 12 + ox, CZ + oz, 'iron_bars');
  put(CX - 10, CZ - 3, 'chest[facing=south]', 0, { id: 'minecraft:chest', LootTable: LOOT('crashed_ship') });
  // debris in front of the nose, half sunk, and ice drifts on the hull
  for (let i = 0; i < 22; i++) {
    const x = 42 + Math.floor(hash(i, 21) * 17), z = 8 + Math.floor(hash(i, 22) * 15);
    const k = hash(i, 23);
    t.set(x, G, z, k < 0.5 ? 'dark_prismarine' : k < 0.75 ? 'prismarine_bricks' : 'purple_stained_glass');
    if (k < 0.3) t.set(x, G + 1, z, 'dark_prismarine');
  }
  for (let x = 0; x < SX; x++) for (let z = 0; z < SZ; z++) {
    let topY = -1;
    for (let y = SY - 1; y >= 0; y--) { const s = t.get(x, y, z); if (s && s !== 'air') { topY = y; break; } }
    if (topY > G && topY < SY - 1 && z > CZ && hash(x, z, 31) < 0.22) t.set(x, topY + 1, z, hash(x, z, 32) < 0.25 ? 'snow_block' : 'snow[layers=' + (1 + Math.floor(hash(x, z, 33) * 4)) + ']');
  }
  report.crashed_ship = { size: [SX, SY, SZ], ground: G, markers: {} };
  return t;
}

// ===================================================================================================== Pirate Outpost asteroid
function pirateOutpost() {
  const S = 43, C = 21;
  const t = new Tpl(S, S, S);
  const markers = {};
  // the rock: a lumpy sphere of asteroid rock with ore, tuff and basalt streaks
  const R = (x, y, z) => { const d = Math.hypot(x, y, z) || 1; const u = x / d, v = y / d, w = z / d; return 18 + 2.2 * Math.sin(u * 3.1 + w * 2.3) * Math.cos(v * 2.7) + 1.4 * Math.sin(v * 5 + u * 4); };
  for (let x = 0; x < S; x++) for (let y = 0; y < S; y++) for (let z = 0; z < S; z++) {
    const dx = x - C, dy = y - C, dz = z - C;
    const d = Math.hypot(dx, dy, dz);
    if (d > R(dx, dy, dz)) continue;
    const k = hash(x, y, z, 1);
    let b = 'ph:asteroid_rock';
    if (k < 0.03) b = 'ph:meteoric_iron_ore'; else if (k < 0.045) b = 'ph:stardust_ore';
    else if (Math.sin(dx * 0.4 + dy * 0.3) > 0.85) b = 'tuff'; else if (Math.sin(dz * 0.5 - dy * 0.2) > 0.9) b = 'smooth_basalt';
    t.set(x, y, z, b);
  }
  const carveBox = (x0, y0, z0, x1, y1, z1) => t.fill(x0, y0, z0, x1, y1, z1, 'air');
  const room = (x0, y0, z0, x1, y1, z1, wall, floor) => {
    for (let x = x0; x <= x1; x++) for (let y = y0; y <= y1; y++) for (let z = z0; z <= z1; z++) {
      const edge = x === x0 || x === x1 || y === y0 || y === y1 || z === z0 || z === z1;
      t.set(x, y, z, !edge ? 'air' : y === y0 ? floor : wall);
    }
  };
  // ---- the hub: a round hall with ribbed walls, hanging lanterns, a chart table
  const HY = C - 3; // hub floor
  for (let x = C - 7; x <= C + 7; x++) for (let z = C - 7; z <= C + 7; z++) for (let y = HY; y <= HY + 7; y++) {
    const r = dist2(x, z, C, C), h = y - HY;
    if (r > 7.5) continue;
    if (h === 0) t.set(x, y, z, r > 6.5 ? 'stripped_spruce_log[axis=y]' : (Math.floor(r) % 2 ? 'spruce_planks' : 'dark_oak_planks'));
    else if (h === 7) t.set(x, y, z, r < 1 ? 'shroomlight' : 'spruce_planks');
    else if (r > 6.5) t.set(x, y, z, (Math.round(Math.atan2(z - C, x - C) * 8 / Math.PI) % 2 === 0) ? 'stripped_spruce_log[axis=y]' : 'spruce_planks');
    else t.set(x, y, z, 'air');
  }
  for (const [ox, oz] of [[3, 3], [-3, 3], [3, -3], [-3, -3]]) { t.set(C + ox, HY + 6, C + oz, 'chain[axis=y]'); t.set(C + ox, HY + 5, C + oz, 'lantern[hanging=true]'); }
  t.set(C, HY + 1, C, 'cartography_table'); t.set(C + 1, HY + 1, C, 'spruce_stairs[facing=west]'); t.set(C - 1, HY + 1, C, 'spruce_stairs[facing=east]');
  t.set(C, HY + 1, C + 1, 'barrel[facing=up]', { id: 'minecraft:barrel', LootTable: LOOT('pirate_outpost') });
  t.set(C + 5, HY + 1, C - 3, 'red_banner[rotation=12]'); t.set(C - 5, HY + 1, C + 3, 'red_banner[rotation=4]');
  // tunnels with mine-style supports
  function tunnel(x0, z0, x1, z1, y) {
    const alongX = z0 === z1;
    for (let a = Math.min(alongX ? x0 : z0, alongX ? x1 : z1); a <= Math.max(alongX ? x0 : z0, alongX ? x1 : z1); a++) {
      for (let o = -1; o <= 1; o++) for (let h = 1; h <= 3; h++) t.set(alongX ? a : x0 + o, y + h, alongX ? z0 + o : a, 'air');
      for (let o = -1; o <= 1; o++) t.set(alongX ? a : x0 + o, y, alongX ? z0 + o : a, 'spruce_planks');
      if (a % 4 === 0) {
        for (const o of [-2, 2]) for (let h = 1; h <= 3; h++) t.set(alongX ? a : x0 + o, y + h, alongX ? z0 + o : a, 'spruce_fence');
        for (let o = -2; o <= 2; o++) t.set(alongX ? a : x0 + o, y + 4, alongX ? z0 + o : a, 'stripped_spruce_log[axis=' + (alongX ? 'z' : 'x') + ']');
        t.set(alongX ? a : x0, y + 3, alongX ? z0 : a, 'lantern[hanging=true]');
      }
    }
  }
  // ---- the dock (+x): a tunnel to the surface, an open mouth, a landing platform with guide lights and clamps
  tunnel(C + 7, C, S - 1, C, HY);
  for (let x = C + 15; x < S; x++) for (let o = -2; o <= 2; o++) for (let h = 1; h <= 4; h++) t.set(x, HY + h, C + o, 'air');
  for (let x = S - 6; x < S; x++) for (let o = -3; o <= 3; o++) {
    t.set(x, HY, C + o, Math.abs(o) === 3 ? 'stripped_spruce_log[axis=x]' : 'spruce_planks');
    if (Math.abs(o) === 3 && x % 2 === 0) t.set(x, HY + 1, C + o, 'glowstone');
  }
  t.set(S - 1, HY + 1, C - 2, 'anvil[facing=north]'); t.set(S - 1, HY + 1, C + 2, 'anvil[facing=north]');
  t.set(S - 2, HY + 1, C - 2, 'chain[axis=y]'); t.set(S - 2, HY + 1, C + 2, 'chain[axis=y]');
  // ---- barracks (-x)
  tunnel(C - 7, C, C - 10, C, HY);
  room(1, HY, C - 5, C - 10, HY + 5, C + 5, 'spruce_planks', 'dark_oak_planks');
  for (const z of [C - 4, C - 2, C + 2, C + 4]) { t.set(2, HY + 1, z, 'red_bed[facing=west,part=head]'); t.set(3, HY + 1, z, 'red_bed[facing=west,part=foot]'); }
  for (const z of [C - 4, C + 4]) t.set(C - 11, HY + 1, z, 'barrel[facing=west]', { id: 'minecraft:barrel', LootTable: LOOT('pirate_outpost') });
  t.set(6, HY + 1, C - 4, 'grindstone[face=floor,facing=north]'); t.set(7, HY + 1, C - 4, 'smithing_table');
  t.set(6, HY + 4, C, 'lantern[hanging=true]');
  t.set(C - 11, HY + 2, C - 1, 'cobweb'); t.set(2, HY + 4, C + 4, 'cobweb');
  // ---- the mess (+z)
  tunnel(C, C + 7, C, C + 10, HY);
  room(C - 5, HY, C + 10, C + 5, HY + 5, S - 3, 'spruce_planks', 'spruce_planks');
  t.set(C - 3, HY + 1, S - 5, 'smoker[facing=north]'); t.set(C - 2, HY + 1, S - 5, 'barrel[facing=north]', { id: 'minecraft:barrel', LootTable: LOOT('pirate_outpost') });
  t.set(C + 3, HY + 1, S - 5, 'campfire[lit=false,facing=north]');
  for (let x = C - 1; x <= C + 1; x++) { t.set(x, HY + 1, C + 13, 'spruce_fence'); t.set(x, HY + 2, C + 13, 'spruce_pressure_plate'); }
  t.set(C - 2, HY + 1, C + 13, 'spruce_stairs[facing=east]'); t.set(C + 2, HY + 1, C + 13, 'spruce_stairs[facing=west]');
  t.set(C, HY + 4, C + 13, 'lantern[hanging=true]');
  // ---- the loot vault (-z, one level down): an iron door with buttons, obsidian and iron walls, chests and gold
  tunnel(C, C - 7, C, C - 10, HY);
  const VY = HY - 4;
  for (let z = C - 10; z >= C - 12; z--) for (let o = -1; o <= 1; o++) { // stairs down
    const step = HY - (C - 10 - z) - 1;
    t.set(C + o, step, z, `spruce_stairs[facing=south]`);
    for (let h = 1; h <= 4; h++) t.set(C + o, step + h, z, 'air');
  }
  room(C - 5, VY, 1, C + 5, VY + 5, C - 13, 'obsidian', 'polished_blackstone');
  for (let x = C - 5; x <= C + 5; x += 5) for (let y = VY + 1; y <= VY + 4; y++) t.set(x, y, 1, 'iron_block');
  t.set(C, VY + 1, C - 13, 'iron_door[facing=north,half=lower,hinge=left]'); t.set(C, VY + 2, C - 13, 'iron_door[facing=north,half=upper,hinge=left]');
  t.fill(C, VY + 1, C - 12, C, VY + 3, C - 12, 'air'); t.fill(C - 1, VY + 1, C - 12, C + 1, VY + 3, C - 12, 'air');
  for (let z = C - 12; z <= C - 10; z++) for (let o = -1; o <= 1; o++) t.set(C + o, VY, z, 'polished_blackstone');
  t.set(C + 1, VY + 2, C - 12, 'stone_button[face=wall,facing=south]'); t.set(C + 1, VY + 2, C - 14, 'stone_button[face=wall,facing=north]');
  t.chest(C - 3, VY + 1, 3, 'south', LOOT('pirate_vault'));
  t.chest(C, VY + 1, 2, 'south', LOOT('pirate_vault'));
  t.chest(C + 3, VY + 1, 3, 'south', LOOT('pirate_vault'));
  t.set(C - 4, VY + 1, C - 15, 'gold_block'); t.set(C + 4, VY + 1, C - 15, 'raw_gold_block'); t.set(C + 4, VY + 2, C - 15, 'gold_block');
  t.set(C, VY + 4, 6, 'glowstone');
  // ---- the spawner room (above the hub, up a ladder shaft): a pedestal with the pirate_spawner_marker, iron-bar cages round it
  const SY0 = HY + 9;
  room(C - 4, SY0, C - 4, C + 4, SY0 + 5, C + 4, 'polished_blackstone_bricks', 'polished_blackstone');
  for (let y = HY + 7; y <= SY0; y++) { t.set(C + 3, y, C + 3, 'air'); t.set(C + 3, y, C + 4, 'polished_blackstone_bricks'); t.set(C + 3, y, C + 3, 'ladder[facing=north]'); }
  t.set(C + 3, SY0 + 1, C + 3, 'ladder[facing=north]');
  t.set(C, SY0 + 1, C, 'polished_blackstone_bricks');
  t.set(C, SY0 + 2, C, 'ph:pirate_spawner_marker');
  markers.pirate_spawner_marker = [C, SY0 + 2, C];
  for (const [ox, oz] of [[-2, -2], [2, -2], [-2, 2]]) for (let y = SY0 + 1; y <= SY0 + 3; y++) t.set(C + ox, y, C + oz, 'iron_bars');
  t.set(C, SY0 + 5, C, 'shroomlight');
  t.set(C - 3, SY0 + 1, C - 3, 'cobweb');
  report.pirate_outpost = { size: [S, S, S], ground: 0, markers };
  return t;
}

// ===================================================================================================== write
const builders = { lunar_base: lunarBase, martian_ruins: martianRuins, crashed_ship: crashedShip, pirate_outpost: pirateOutpost };
for (const [id, fn] of Object.entries(builders)) {
  const t = fn();
  const r = t.write(path.join(D, 'structure', 'space', id + '.nbt'));
  Object.assign(report[id], { blocks: r.blocks, palette: r.palette });
}

// structures, sets, tags
const STRUCT = {
  lunar_base: { ground: 4, flatten: true, max_slope: 18, spacing: 40, separation: 16, salt: 177070101 },
  martian_ruins: { ground: 16, flatten: true, max_slope: 16, spacing: 36, separation: 14, salt: 177070102 },
  crashed_ship: { ground: 9, flatten: false, sink: 1, max_slope: 14, spacing: 30, separation: 12, salt: 177070103 },
  pirate_outpost: { mode: 'belt', spacing: 22, separation: 8, salt: 177070104 },
};
for (const [id, s] of Object.entries(STRUCT)) {
  const o = { type: `${NS}:space_template`, biomes: `#${NS}:space/${id}`, step: 'surface_structures', terrain_adaptation: 'beard_thin', spawn_overrides: {},
    template: `${NS}:space/${id}` };
  if (s.mode) o.mode = s.mode;
  if (s.ground !== undefined) o.ground = s.ground;
  if (s.flatten !== undefined) o.flatten = s.flatten;
  if (s.sink) o.sink = s.sink;
  if (s.max_slope) o.max_slope = s.max_slope;
  json(path.join(D, 'worldgen', 'structure', id + '.json'), o);
  json(path.join(D, 'worldgen', 'structure_set', id + '.json'), { structures: [{ structure: `${NS}:${id}`, weight: 1 }],
    placement: { type: 'minecraft:random_spread', salt: s.salt, spacing: s.spacing, separation: s.separation } });
}
json(path.join(D, 'tags', 'worldgen', 'structure', 'space_structures.json'), { replace: false, values: Object.keys(STRUCT).map(id => `${NS}:${id}`) });
{
  const p = path.join(D, 'tags', 'worldgen', 'structure', 'locator', 'tier3.json');
  const raw = fs.readFileSync(p, 'utf8');
  const o = JSON.parse(raw);
  for (const id of Object.keys(STRUCT)) if (!o.values.includes(`${NS}:${id}`)) o.values.push(`${NS}:${id}`);
  const eol = raw.includes('\r\n') ? '\r\n' : '\n';
  fs.writeFileSync(p, JSON.stringify(o, null, 2).replace(/\n/g, eol) + eol);
}

// ===================================================================================================== loot tables
const item = (name, weight, min = 1, max = 1, extra = []) => ({ type: 'minecraft:item', name: name.includes(':') ? name : `${NS}:${name}`, weight,
  functions: [...(min !== 1 || max !== 1 ? [{ function: 'minecraft:set_count', count: { type: 'minecraft:uniform', min, max } }] : []), ...extra] });
const mc = n => 'minecraft:' + n;
const pool = (min, max, entries) => ({ rolls: { type: 'minecraft:uniform', min, max }, entries });
const table = (name, pools) => json(path.join(D, 'loot_table', 'chests', 'space', name + '.json'), { type: 'minecraft:chest', pools, random_sequence: `${NS}:chests/space/${name}` });
const enchBook = w => ({ type: 'minecraft:item', name: mc('book'), weight: w, functions: [{ function: 'minecraft:enchant_randomly' }] });

table('lunar_base_lab', [
  pool(1, 2, [item('research_note', 6), item('flight_reagent', 2), item('telekinesis_reagent', 2), item('laser_vision_reagent', 2), item('energy_absorption_reagent', 2)]),
  pool(2, 4, [item('helium3_crystal', 6, 2, 6), item('helium3_canister', 3), item('oxygen_tank', 2), item(mc('redstone'), 4, 3, 8), item(mc('glowstone_dust'), 3, 2, 6),
    item(mc('glass_bottle'), 2, 1, 3), item(mc('ender_pearl'), 1)]),
  pool(0, 1, [item('space_helmet', 2), enchBook(3), item(mc('experience_bottle'), 4, 2, 5)]),
]);
table('lunar_base_storage', [
  pool(2, 4, [item(mc('bread'), 4, 2, 5), item(mc('golden_carrot'), 2, 1, 4), item(mc('cooked_beef'), 3, 1, 4), item(mc('dried_kelp'), 3, 3, 8)]),
  pool(1, 3, [item('oxygen_tank', 3), item('helium3_canister', 2), item(mc('iron_ingot'), 5, 2, 6), item(mc('copper_ingot'), 4, 3, 8), item('moon_rock_bricks', 3, 4, 12),
    item(mc('torch'), 3, 4, 10), item(mc('white_concrete'), 2, 4, 10)]),
]);
table('helium3_extractor', [
  pool(2, 3, [item('helium3_crystal', 8, 4, 12), item('helium3_canister', 4, 1, 3)]),
  pool(1, 3, [item(mc('iron_ingot'), 4, 2, 6), item(mc('copper_ingot'), 4, 4, 10), item(mc('redstone'), 3, 3, 8), item(mc('chain'), 2, 2, 5)]),
]);
table('martian_ruins_temple', [
  pool(1, 3, [item('ares_crystal', 6, 1, 3), item('martian_iron_ingot', 5, 2, 5), item('raw_martian_iron', 3, 2, 6)]),
  pool(1, 3, [item(mc('gold_ingot'), 5, 2, 6), item(mc('emerald'), 3, 1, 4), item(mc('diamond'), 1, 1, 2), enchBook(3), item(mc('golden_apple'), 2)]),
  pool(0, 1, [item('energy_absorption_reagent', 2), item('flight_reagent', 2), item('research_note', 3)]),
]);
table('martian_ruins_vault', [
  pool(1, 2, [item('ares_crystal', 3, 1, 2), item('martian_iron_ingot', 4, 1, 4), item('raw_martian_iron', 4, 2, 5)]),
  pool(2, 4, [item(mc('gold_nugget'), 5, 4, 12), item(mc('bone'), 4, 2, 6), item(mc('red_sandstone'), 2, 2, 6), item('martian_rock_bricks', 3, 4, 10),
    item(mc('experience_bottle'), 2, 1, 3)]),
]);
table('crashed_ship', [
  pool(1, 2, [item('meteoric_iron_ingot', 5, 1, 3), item('stardust', 5, 2, 6), item('star_alloy_ingot', 1), item(mc('amethyst_shard'), 3, 2, 6)]),
  pool(1, 3, [item('energy_absorption_reagent', 3), item('telekinesis_reagent', 3), item('research_note', 4), item(mc('ender_pearl'), 3, 1, 2),
    item('oxygen_tank', 2), item(mc('experience_bottle'), 3, 2, 6), item(mc('prismarine_crystals'), 2, 2, 6)]),
  pool(0, 1, [item('cryo_ice', 3, 2, 6), item('frozen_methane', 3, 2, 6), enchBook(2)]),
]);
table('pirate_outpost', [
  pool(2, 4, [item('raw_meteoric_iron', 4, 1, 3), item('stardust', 3, 1, 4), item(mc('gold_ingot'), 4, 1, 4), item(mc('emerald'), 2, 1, 3), item(mc('gunpowder'), 3, 2, 6),
    item(mc('arrow'), 3, 4, 12), item('oxygen_tank', 2), item(mc('cooked_porkchop'), 3, 1, 4), item(mc('bread'), 3, 2, 4)]),
]);
table('pirate_vault', [
  pool(2, 3, [item('star_alloy_ingot', 2), item('meteoric_iron_ingot', 4, 2, 4), item('stardust', 4, 3, 8), item(mc('diamond'), 3, 1, 3), item(mc('gold_block'), 2)]),
  pool(1, 3, [item(mc('emerald'), 4, 2, 6), item(mc('gold_ingot'), 4, 3, 8), enchBook(3), item(mc('golden_apple'), 2), item(mc('enchanted_golden_apple'), 1)]),
]);

console.log(JSON.stringify(report, null, 1));
