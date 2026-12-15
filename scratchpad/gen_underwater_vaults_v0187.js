// v0.18.7 underwater dungeons: the shared tag, the Deep Pearl (texture, model, recipes) and the four "deep vault" bonus
// loot tables (chests/vault_underwater_tier<N>), which HeroVault.open rolls ON TOP of the normal tier table when the vault
// stands inside a structure in #projecthero:underwater_dungeons.
// The bonus tables copy the tier's Valuables pool (1 roll) and Extras pools straight from vault_tier<N>.json, so re-run this
// after editing those tables.   Run from the repo (or worktree) root:   node scratchpad/gen_underwater_vaults_v0187.js [root]
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const root = process.argv[2] || process.cwd();
const A = path.join(root, 'src/main/resources/assets/projecthero');
const D = path.join(root, 'src/main/resources/data/projecthero');

const CRC = new Uint32Array(256).map((_, n) => { let c = n; for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1; return c >>> 0; });
const crc32 = b => { let c = 0xffffffff; for (let i = 0; i < b.length; i++) c = CRC[(c ^ b[i]) & 0xff] ^ (c >>> 8); return (c ^ 0xffffffff) >>> 0; };
const chunk = (ty, d) => { const l = Buffer.alloc(4); l.writeUInt32BE(d.length, 0); const td = Buffer.concat([Buffer.from(ty, 'ascii'), d]); const cc = Buffer.alloc(4); cc.writeUInt32BE(crc32(td), 0); return Buffer.concat([l, td, cc]); };
function png(w, h, px) {
  const raw = Buffer.alloc((w * 4 + 1) * h);
  for (let y = 0; y < h; y++) { raw[y * (w * 4 + 1)] = 0; px.copy(raw, y * (w * 4 + 1) + 1, y * w * 4, (y + 1) * w * 4); }
  const ihdr = Buffer.alloc(13); ihdr.writeUInt32BE(w, 0); ihdr.writeUInt32BE(h, 4); ihdr[8] = 8; ihdr[9] = 6;
  return Buffer.concat([Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]), chunk('IHDR', ihdr), chunk('IDAT', zlib.deflateSync(raw)), chunk('IEND', Buffer.alloc(0))]);
}
const clamp = v => Math.max(0, Math.min(255, Math.round(v)));
const mix = (a, b, t) => a.map((v, i) => clamp(v + (b[i] - v) * t));
const write = (p, data) => { fs.mkdirSync(path.dirname(p), { recursive: true }); fs.writeFileSync(p, data); };
const json = (p, o) => write(p, JSON.stringify(o, null, 2) + '\n');

// ---------------------------------------------------------------- Deep Pearl texture: a dark teal pearl with a sheen
function deepPearl() {
  const w = 16, h = 16, px = Buffer.alloc(w * h * 4);
  const set = (x, y, c, a = 255) => { const i = (y * w + x) * 4; px[i] = c[0]; px[i + 1] = c[1]; px[i + 2] = c[2]; px[i + 3] = a; };
  const cx = 7.5, cy = 8.0, r = 5.6;
  for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
    const d = Math.hypot(x - cx, y - cy);
    if (d <= r) {
      // light from the top-left
      const l = Math.max(0, Math.min(1, 1 - Math.hypot(x - (cx - 2.2), y - (cy - 2.4)) / (r * 1.7)));
      let col = mix([10, 40, 70], [60, 190, 200], l);
      if (d > r - 1) col = mix(col, [8, 22, 48], 0.6); // dark rim
      set(x, y, col);
    } else if (d <= r + 1) {
      set(x, y, [6, 16, 34]); // outline
    }
  }
  // sheen + a pale iridescent arc
  for (const [x, y] of [[5, 5], [6, 5], [5, 6]]) set(x, y, [230, 255, 250]);
  for (const [x, y] of [[9, 11], [10, 10], [11, 9]]) set(x, y, [150, 120, 220]);
  // bubbles
  for (const [x, y] of [[13, 2], [14, 4], [1, 3]]) set(x, y, [170, 230, 255], 200);
  return png(w, h, px);
}
write(path.join(A, 'textures/item/deep_pearl.png'), deepPearl());
json(path.join(A, 'models/item/deep_pearl.json'), { parent: 'minecraft:item/generated', textures: { layer0: 'projecthero:item/deep_pearl' } });

// ---------------------------------------------------------------- recipes
// 3 Deep Pearls + a Vibranium Shard + a Hero Alloy Ingot -> a Celestial Core (the deep's Tier IV shortcut)
json(path.join(D, 'recipe/celestial_core_from_deep_pearls.json'), {
  type: 'minecraft:crafting_shapeless', category: 'misc',
  ingredients: [...Array(3).fill({ item: 'projecthero:deep_pearl' }), { item: 'projecthero:vibranium_shard' }, { item: 'projecthero:hero_alloy_ingot' }],
  result: { id: 'projecthero:celestial_core', count: 1 },
});
// 8 Deep Pearls around a Nautilus Shell -> a Heart of the Sea
json(path.join(D, 'recipe/heart_of_the_sea_from_deep_pearls.json'), {
  type: 'minecraft:crafting_shaped', category: 'misc',
  pattern: ['PPP', 'PNP', 'PPP'],
  key: { P: { item: 'projecthero:deep_pearl' }, N: { item: 'minecraft:nautilus_shell' } },
  result: { id: 'minecraft:heart_of_the_sea', count: 1 },
});

// ---------------------------------------------------------------- the tag (dungeon sessions add their ids here)
const tagPath = path.join(D, 'tags/worldgen/structure/underwater_dungeons.json');
if (!fs.existsSync(tagPath)) json(tagPath, { replace: false, values: [] });

// ---------------------------------------------------------------- the bonus tables
const uniform = (min, max) => (min === max ? min : { type: 'minecraft:uniform', min, max });
const count = (min, max) => (min === 1 && max === 1 ? [] : [{ function: 'minecraft:set_count', count: uniform(min, max) }]);
const item = (name, weight, min = 1, max = 1) => {
  const e = { type: 'minecraft:item', name, weight };
  const f = count(min, max);
  if (f.length) e.functions = f;
  return e;
};
const pool = (rolls, entries, chance) => {
  const p = { rolls, entries };
  if (chance !== undefined) p.conditions = [{ condition: 'minecraft:random_chance', chance }];
  return p;
};
const names = p => p.entries.map(e => e.name || '');
const has = (p, n) => names(p).includes(n);

// per tier: [serum, celestial core, notched apple] extra chances, ocean rolls, deep pearls
const TUNE = {
  1: { serum: 0, core: 0, notch: 0, ocean: [1, 1], pearls: [1, 1], heart: 1, trident: 1 },
  2: { serum: 0.04, core: 0, notch: 0.02, ocean: [1, 2], pearls: [1, 2], heart: 1, trident: 1 },
  3: { serum: 0.12, core: 0.15, notch: 0.06, ocean: [2, 2], pearls: [2, 3], heart: 3, trident: 2 },
  4: { serum: 0.25, core: 0.4, notch: 0.15, ocean: [2, 3], pearls: [3, 5], heart: 4, trident: 3 },
};
const SERUMS = [item('projecthero:mutagenic_serum', 6), item('projecthero:heroic_serum', 3), item('projecthero:prismatic_serum', 2)];

for (const t of [1, 2, 3, 4]) {
  const main = JSON.parse(fs.readFileSync(path.join(D, `loot_table/chests/vault_tier${t}.json`), 'utf8'));
  const pools = [];
  // one extra Valuables roll: the big vanilla-goods pool (the one holding iron / diamond)
  const valuables = main.pools.find(p => has(p, 'minecraft:diamond') || has(p, 'minecraft:iron_ingot'));
  if (!valuables) throw new Error('no valuables pool in tier ' + t);
  pools.push({ ...JSON.parse(JSON.stringify(valuables)), rolls: 1 });
  // one extra Extras roll: golden apples + enchanted book (same chance as the main table, 1 roll)
  for (const p of main.pools) {
    if (has(p, 'minecraft:golden_apple') || has(p, 'minecraft:book')) pools.push({ ...JSON.parse(JSON.stringify(p)), rolls: 1 });
  }
  const k = TUNE[t];
  // better odds on the rare drops: independent extra pools on top of the main table's
  if (k.serum) pools.push(pool(1, SERUMS, k.serum));
  if (k.core) pools.push(pool(1, [item('projecthero:celestial_core', 1)], k.core));
  if (k.notch) pools.push(pool(1, [item('minecraft:enchanted_golden_apple', 1)], k.notch));
  // the guaranteed ocean pool
  pools.push(pool(uniform(k.ocean[0], k.ocean[1]), [
    item('minecraft:heart_of_the_sea', k.heart),
    item('minecraft:trident', k.trident),
    item('minecraft:nautilus_shell', 4, 1, 2),
    item('minecraft:prismarine_shard', 5, 3, 8),
    item('minecraft:prismarine_crystals', 5, 3, 8),
    item('minecraft:sponge', 3, 1, 3),
  ]));
  // Deep Pearls, always
  pools.push(pool(1, [item('projecthero:deep_pearl', 1, k.pearls[0], k.pearls[1])]));
  json(path.join(D, `loot_table/chests/vault_underwater_tier${t}.json`), { type: 'minecraft:chest', pools });
}
console.log('underwater vault resources written');
