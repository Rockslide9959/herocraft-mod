# Mephisto's Hell Gate (v0.18.7, Tier 4 dungeon, Nether) — reference

The Nether's Tier 4 dungeon and a Ghost Rider tie-in. Patterns from `docs/ANCIENT_TEMPLE_REFERENCE.md` /
`docs/VAULT_DUNGEON_REFERENCE.md` (one code-built piece on `HideoutCanvas`, sealed vaults, gates opened by events), **no alarm
system** (the alarm framework is being removed). Ghost Rider rules: `docs/GHOST_RIDER_REFERENCE.md`.
Code: `com.projecthero.mod.hellgate` (+ `.block`, `.entity`, `.item`, `.worldgen`), client `com.projecthero.mod.client.hellgate`.
Tests: `HellGateGameTests` (6). Assets: `node scratchpad/v0187/gen_hellgate_v0187.js` (skins, blocks, items, loot, structure JSON,
tags) and `node scratchpad/v0187/make_mephisto_skin_v0187.js` (Mephisto's skin, True Form skin, glow layers, cloak; see **Mephisto's look**).
The old GeckoLib body (`gen_mephisto_v0187.js`, geo + clips) is retired: its assets were deleted with the retexture.

## Placement

Structure `projecthero:hell_gate` (type `projecthero:hell_gate`, `HellGateStructure`), biomes `#projecthero:has_structure/hell_gate`
(nether wastes, soul sand valley, crimson + warped forest, basalt deltas), step `surface_structures`. `random_spread` spacing 64 /
separation 26 (Nether chunks are 8x overworld distance), **salt 1866603187** (unique: a salt clash broke CI before),
`exclusion_zone` 10 chunks round `projecthero:grimoire_tower`. Start height: `getBaseColumn` scan y 31..90 for a solid floor with
10 air above (skips the lava sea and ceilings). Random rotation. **The start chunk sits under the Gate's middle** (local z 64, `HellGateStructure.originFor`), not its
front: vanilla only generates structure parts within 8 chunks of the start chunk and the Gate is ~165 blocks long (with the start
at the front, the throne's back and the hoard never generated). `wholeGateFitsInsideTheStartChunksReach` checks every rotation.
Signs are written through NBT (`loadCustomOnly`): `SignBlockEntity.setText` crashes chunk generation (no level yet). In `#projecthero:locator/tier4` (the Dungeon Locator).

## Layout (`HellGateBuilder`, local coords, entrance local north, y 0 = floor, runs +z)

Box x -22..17, y -7..23, z -18..146. Everything public on `HellGateBuilder` for tests; `HellGatePiece.world(local)`.

| Part | z | What |
|---|---|---|
| Approach | -18..8 | blackstone foundation, lava moat, two towers, the gatehouse; the **Warning at the Gate** lectern (3,1,5) |
| Gate courtyard | 8..30 | 24 Hellfire Vents in a grid (waves), soul-fire pits, pillars, demons |
| The bridge | 31..48 | a lava lake crossed by Brittle Basalt; one zigzag path (`safe(x,z)`) is solid; one Soul-Chain Anchor |
| Soul-cage galleries | 49..76 | balconies, hanging soul cages (two open, the Damned inside), a ramp, four anchors |
| Hall of Contracts | 77..102 | bookshelves, the **Ledger of Debts** lectern (0,1,80), six debt lecterns, the six **Infernal Contracts** (±9,1,83/89/95) with signs, the Reckoning sign over the **throne gate** (z 103) |
| Secret room | x -21..-14, z 86..92 | behind the **secret gate** (x -13), opened by the **Hidden Latch** (-13,2,86, beside a wither skull): a chest (`chests/hellgate_secret`, 35% Mephisto's Contract), a Tier 3 barrel, a sign |
| Throne room | 103..136 | lava channels (x ±11), pillars, a dais and throne; **Mephisto** at (0,1,122) |
| Hoard | 137..146 | the **vault gate** (z 137), three Infernal Vault Seals (-2/0/2,1,144) |

## The contract puzzle

The Year of Reckoning is `RECKONING = 1000`. Each contract's sign: "Contract of / <name> / Sealed: Year S / Term: T years". A debt is
**due** when S + T ≤ 1000. `HellGateBuilder.puzzle(canvas)` rolls from the structure seed so exactly 3 of 6 are due (the
`expired` blockstate property marks them). Right-click: **sign** (costs 2 HP, blood particles) → right-click: **burn**.

- Burning a due contract: "A debt burns away. N left."
- Burning one that is not due: every contract resets to unsigned, 6 magic damage + fire + knockback, ghast scream.
- The last due one burned: the THRONE gates within 24 open.

## Traps

| Block | Behaviour |
|---|---|
| `hellfire_vent` | BE, 80-tick cycle offset by `(x+z)*10` (so jets roll across the courtyard in waves). Smoke from tick 0, glow at 40, jet at 56: 3 blocks up, 4 magic every 10 ticks + 4 s fire. Spares Hell mobs and Mephisto. Only runs with a player within 24. |
| `soul_chain_anchor` (`facing`) | BE, scans every 4 ticks for a survival player within 9 with line of sight: soul-fire chain particles, 4 magic, Slowness III 2 s, pulled 0.75 towards it; 50-tick rest. |
| `brittle_basalt` (`stage` 0-2) | A survival player on it → shakes (12 ticks) → falls away → reforms after 300 ticks. |

## Foes (`HellGateGuards`, tag `projecthero.hellgate_guard`, player models)

| Mob | Stats |
|---|---|
| Hell Demon (`hell_demon`, skins demon_a/b) | 40 HP, 6 armour, golden sword, sets you alight |
| Demon Brute (`hell_demon` + Brute flag, `demon_brute` skin) | 70 HP, 10 armour, 9 damage, netherite axe, KB resist 0.5 |
| Damned Soul (`damned_soul`, damned_a/b) | 28 HP, hits slow you and heal it 2 |

About 24 placed through the fortress; Mephisto summons up to 4 more.

## Mephisto (`MephistoBoss`, player model)

1100 HP, 14 armour, 8 toughness, KB resist 1, speed 0.26 (0.32 in True Form), arena radius 18 round his home. Shared
`BossThreat` (range 48) picks and switches targets. Wakes when a player comes in (awake line differs if a Ghost Rider is there).
Boss bar `entity.projecthero.mephisto` → "Mephisto, True Form".

| Move | Windup / length (ticks) | What |
|---|---|---|
| Hellfire Brand | 24 / 34 | brands the floor under every player within 24 plus 1 spare ring each (2 in True Form); 2.2-block circles erupt for 10 + fire |
| Chains of Damnation | 16 / 30 | chains up to 3 players (5 in True Form) within 20: 7 damage, Slowness II, pulled in |
| Soul Drain | 10 / 60 | every 10 ticks 2 indirect magic to everyone within 14, heals 4 each; 60 damage in the channel breaks it and staggers him (40) |
| Summon the Damned | 30 / 40 | raises demons/damned up to 4 alive |
| Claw | 10 / 18 | a melee rake |
| True Form (rise) | snap 30 / 50 | at half HP once: fire nova (6 within 8), the charred `mephisto_true` skin, drawn 8% larger, faster |

### Ghost Rider tie-in

- Damage from a Ghost Rider ×1.5 (full Spirit) / ×1.25 (half-transformed), and +50% threat.
- **Penance Stare** on Mephisto: flat 40 damage (`PENANCE_DAMAGE`, not the usual boss cap) and a 60-tick stagger (he takes +50%
  while staggered). Hooked in `GhostRiderJudgement.penanceDamage` / `judge`.
- **Soul Drain backfires**: a Rider in range is not drained; Mephisto takes 8 instead.
- Every Rider who hurt him gets a **Torn Contract** on his death (GR only: fills Hellfire + Vengeance, Regen II 5 s, 5-minute
  cooldown in the stack's custom data).
- Ghost Rider's own night-only immortality is unchanged.

### Mephisto's look (v0.18.7 retexture)

The user disliked the GeckoLib demon, so he is now a **player model** (like every humanoid foe) in a borrowed PlanetMinecraft
skin, **"Mephisto Marvel"**: https://www.planetminecraft.com/skin/mephisto-marvel-6225418/ (file 19625650, wide; raw copy
`scratchpad/v0187/mephisto_skin/A_6225418.png`). Ships publicly like every borrowed skin. Runner-up candidates reviewed in
`docs/screenshots/v0.18.7/mephisto_skin/`: B https://www.planetminecraft.com/skin/mephisto-marvel/ (horned, legacy 64x32; the
Skindex's 23308450 is the same design) and C https://www.planetminecraft.com/skin/mephisto-marvel-comics-5273019/ (hooded).

- `client.hellgate.MephistoRenderer`: `HumanoidMobRenderer` + `PlayerModel`, scale 3.4/1.8 (fills his unchanged 1.1x3.4 hitbox);
  True Form x1.08 more, eased in over the rise's snap.
- Poses come from the synced `MephistoBoss.pose()` byte (`MOVE_*`, `POSE_STAGGER` 7, `POSE_DEATH` 8) and `poseTicks` (restarted
  client-side whenever it changes), keyed to the server windups: Brand (hands up, slam at 24), Chains (draw back, hurl at 16,
  haul), Drain (hands out, trembling, head back), Summon (arms raised wide), Claw (cocked high, rake at 10), Rise (crouched, arms
  crossed, flung wide at 30), Stagger (reeling), Death (arms up while he sinks 3.2 blocks; no tip-over). Head yaw is held to
  +-40 deg so it never cuts the collar.
- `CloakLayer`: its own mesh (`projecthero:mephisto_cloak`): since v0.18.11 the cloak itself is simulated cloth (`docs/CAPE_PHYSICS_REFERENCE.md`), mantle and collar are still boxes. Before that: an ankle-length cloak that swung with his stride (flares on the
  Brand slam, the rise and the death), a shoulder mantle, a high collar back panel and two flared side wings. Black outside,
  crimson lining (`mephisto_cape`); True Form `mephisto_cape_true` burns at the hem (embers emissive).
- `GlowLayer`: eyes and grin full-bright (`mephisto_glow`); True Form: charred near-black crimson skin with lava veins and
  white-hot eyes (`mephisto_true` + `_true_glow`).
- Textures: `textures/entity/hellgate/mephisto{,_glow,_true,_true_glow,_cape,_cape_true,_cape_true_glow}.png`, all from the script.
- Behaviour, health, damage, loot, timings and the threat table are unchanged. Review harness:
  `scratchpad/v0187/MephistoSkinHarness.v0187.java.txt` (candidates, both forms from 5 angles, the throne-room fight film).

## Clearing and rewards

Mephisto's death (`HellGateClearing.lordDefeated`): title "Hell Gate Cleared", the VAULT gates open, the three Infernal Vault
Seals become **Tier 4 Hero Vaults** (`HeroVault.place(..., 4, facing)`, everyone gets their own roll), Valor counts him as a mini
boss. Loot table `entities/mephisto`: always the **Chain of Damnation** (Legendary netherite whip-blade, +4 dmg; right-click lashes
a burning chain 16 blocks: 6 damage + fire, pulls small targets to you or you to big ones, 4 s cooldown).

## Static state

`HellfireVentBlockEntity` / `SoulChainAnchorBlockEntity` keep no static collections of worlds or entities; nothing new for
`ServerStateReset`.

## Skins (v0.18.7 retexture)

The player-model mobs wear hand-made skins borrowed from The Skindex (they ship publicly, like every borrowed skin).
Slim-armed skins on a wide model had their arms widened; `_glow` layers are built from each skin's bright head pixels
(`scratchpad/v0187/install_skins_v0187.js`). Review stills: `docs/screenshots/v0.18.7/dungeon_mob_skins/`.

| Texture | Source |
|---|---|
| `textures/entity/hellgate/demon_a.png` | https://www.minecraftskins.com/skin/20205708/brute/ |
| `textures/entity/hellgate/demon_b.png` | https://www.minecraftskins.com/skin/24134629/demon-steve-brute/ |
| `textures/entity/hellgate/demon_brute.png` | https://www.minecraftskins.com/skin/17458751/crimson-noir-emperor/ |
| `textures/entity/hellgate/damned_a.png` | https://www.minecraftskins.com/skin/21029913/trapped-souls----ce/ |
| `textures/entity/hellgate/damned_b.png` | https://www.minecraftskins.com/skin/21786970/a-lost-soul---/ |
