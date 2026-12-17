# Coral Temple of the Tide (v0.18.7, underwater Tier 3) — reference

One of the v0.18.7 underwater dungeons (Atlantis, two Epic, three Rare). This is a **Rare (Tier 3)** one.
Code: `com.projecthero.mod.coraltemple` (server/common), `com.projecthero.mod.client.coraltemple` (client).
Tests: `CoralTempleGameTests`. Assets / data: `node scratchpad/coral_temple_v0187/gen_coral_temple.js <vanilla-assets-dir>`
(the dir holds `assets/minecraft/textures/...` from the 1.21.1 client jar: guardian, prismarine, sea lantern). Lang:
`scratchpad/coral_temple_v0187/lang.json` + `lang_jei.json` via `scratchpad/v0177/lang_add.js` (key by key).

Self-contained: its own structure type / piece / canvas (`TempleCanvas`, a copy of the hideout canvas's core) so it
does not depend on the hideout or alarm code. No alarm zone.

## Placement

| | |
|---|---|
| Structure id | `projecthero:coral_temple` (type `projecthero:coral_temple`, `CoralTempleStructure`) |
| Biomes | `#projecthero:coral_temple_biomes`: warm ocean, lukewarm ocean, deep lukewarm ocean |
| Spread | `random_spread`, spacing 48, separation 16, salt 1871873 |
| Where exactly | chunk centre, only where the sea is at least 13 deep (`MIN_DEPTH`, so even the top shrine stays under water); temple floor = the sea bed's top block |
| Tags | `#projecthero:locator/tier3`, `#projecthero:underwater_dungeons` (the better underwater vault loot, built by the underwater-loot work) |

## Layout (local coordinates; entrance to local north = -z; y 0 = the temple floor)

`CoralTempleBuilder` draws it; `CoralTemplePiece.buildAll(ServerLevel)` builds it in one go (tests, film harness).
Bounds x -15..15, y -10..14, z -16..71.

- **Stepped temple** (flooded): great hall x -14..14, z -14..14, y 0..5; second step x -10..10 (y 6-8); third x -6..6
  (y 9-10); a sea-lantern crown on top. Outer shell = prismarine bricks / prismarine / dark prismarine grown over with
  live coral blocks; coral gardens on every terrace, only where the sea already is (a dry build never spills water).
- **Great hall**: six pillars with sea-lantern hearts, coral and seagrass on the floor, the shaft (x -1..1, z 9..11) under
  an arch. Two Coral Guardians, three cultists.
- **Side shrines** (x -13..-9 west, 9..13 east): a **Tide Wheel** each on the outer wall (`WEST_WHEEL` (-13,2,-1),
  `EAST_WHEEL` (13,2,-1)), an Acolyte and a Harpooner, a barrel (`minecraft:chests/underwater_ruin_big` / `_small`).
- **Secret shrine** (west, z 7..13): behind a wall whose two blocks at (-11, 1..2, 6) are plain prismarine with sea
  pickles at their foot. A dormant conduit, gold, and a chest (`projecthero:chests/coral_temple_secret`: one roll of
  `vault_tier3`, heart of the sea 35%, trident 15%, gold, nautilus shells, an enchanted book).
- **Antechamber** (z 9..12, y -7..-3, flooded) -> **outer gate** (z 13) -> **tide chamber** (z 14..33, y -7..-4) ->
  **inner gate** (z 34) -> dry **sanctum corridor** (z 35..38; two cultists, an urchin trap) -> **arena** (x -12..12,
  z 40..62, y -7..-1; four pillars, corner reflecting pools, the four **Tide Shrines** `SHRINES` on pedestals, the
  Priestess at `BOSS` (0,-7,52)) -> **vault room** (z 64..69; the sealed Tide Vault at `SEAL` (0,-7,69), facing north).
  A coral-crusted mound marks the sanctum on the sea bed.
- A dry build (gametests at y+60, the harness) glasses the entrance so the hall's water stays in.

## The tide chamber (`TideEngineBlockEntity`)

The Tide Engine at `ENGINE` (0,-3,13) (unbreakable, facing down the chamber) runs an airlock cycle in its block entity
(phase / timer / wheels saved; nothing static):

| Phase | Length | Gates | What happens |
|---|---|---|---|
| FLOODED | 160 ticks | outer open (water), inner shut | — |
| DRAINING | 5 layers x 12 ticks | outer shuts first | water falls a layer at a time, top down |
| DRY | 120 ticks (600 when held) | inner open (air) | the only time you can reach the sanctum |
| FILLING | 5 layers x 12 ticks | inner shuts first | water rises bottom up; a current (0.09/tick) sweeps everyone back towards the outer gate (none when held) |

Geometry in the engine's frame: chamber forward 1..20, right -2..2, up -5..-1 (only air / water cells are touched, so
walls, lanterns and spike coral stay put); gates at forward 0 and 21, right -1..1, up -4..-2. Anyone standing in a gate
as it shuts is moved out of it, away from the chamber. **Tide Wheels**: using one turns it for good (`TURNED`) and tells
every engine within two chunks (`addWheel`); with both (`held()`) the chamber stays dry 30 s at a time and refills calmly.
Test hooks: `forcePhase`, `tickFor`.

## Traps

| Block | Notes |
|---|---|
| `spike_coral` | No collision, slows (0.7), 2 damage (cactus source) per hurt cooldown. Spares `CoralTempleFoe`s. Pits at (-2..0, -8, 18..19), (0..2, -8, 24..25), (-2..2, -8, 29..30). Drops itself. |
| `urchin_trap` | Block entity: every 5 ticks watches 9 blocks out of its face (one block either side of its row), fires a poisoned spine (an arrow with Poison I 4 s, 1.5 base damage, no pickup) at the first player in clear sight, then rests 30 ticks. Pickaxe to break / disarm; drops itself. Four in the temple. |

## Guards

| Mob | Base | Notes |
|---|---|---|
| Tide Cultist (`tide_cultist`) | `Drowned` | Player model, a detailed skin per kind (`textures/entity/coral_temple/cultist_<kind>.png`). Acolyte (iron sword) / Harpooner (trident, thrown like a Drowned). 30 health, armour 4. Never babies, never burn, no reinforcements, hunt on land too (`okTarget`). |
| Coral Guardian (`coral_guardian`) | `Guardian` | The guardian body and laser in a coral-pink / gold recolour. 40 health, armour 4. Two in the hall, two outside over the first terrace (real sea only). |

All of them and the Priestess implement `CoralTempleFoe`: allied, never hurt one another, never pricked by spike coral.
Persistent, `restrictTo` their spawn spot.

## The Tide Priestess (`TidePriestess`)

`Monster`, slim player model x1.25 (`SCALE` attribute), skin `tide_priestess.png`, a trident. 380 health, armour 10,
toughness 4, knockback resistance 0.8, never drowns (oxygen bonus). Shared **`BossThreat`** table (range 48, holds while
busy; no `HurtByTargetGoal`), her own boss bar (players within 40), leash to her home (walks back past 22 with nobody
near, put back past 48).

| Move | Trigger | Effect | Cooldown |
|---|---|---|---|
| Water Jets | 4.5-24 blocks, in sight | 12-tick wind-up (spray at her hands), a fan of 3 `TideJet`s (5 in High Tide), 6 dmg + shove + Slowness I 2 s | 55-80 ticks (40-65 High Tide) |
| Tidal Wave | target within 9, or 2+ players within 10 | 20-tick wind-up (a spray ring at her feet), then a ring rolls out 0.55/tick to 14 blocks: 9 dmg + strong outward shove, once per target; anyone 1+ block above her feet jumped it | 150-190 (100-140) |
| Coral Cage | within 14, in sight | 14-tick wind-up (coral bits under the target), 17 `coral_cage` blocks (walls 2 high + roof, the victim's column open), 4 dmg; a jet comes soon after | 200-260 |
| Shrine Healing | below 80% and shrines within 20 of home | kneels 60 ticks; every 10 ticks heals 0.75% max per standing shrine; 30 damage taken interrupts it; first time: a chat warning | 300 (240) |
| High Tide | below 50% (once) | announcement, bar purple + renamed, +20% speed, then Summon | — |
| Summon | High Tide, fewer than 3 cultists near | two cultists (Acolyte + Harpooner) | 600 |

Coral Cage blocks crumble by themselves after 100 ticks (a scheduled tick set when placed, so a cage can never be left
behind) and remember water (waterlogged -> water). Test hooks: `start(action)`, `fireJets`, `cage`, `rescanShrines`,
`liveShrines`, `forceHighTide`.

**Death**: every `tide_seal` within 28 blocks of her home turns into an open **Tier 3 Hero Vault** (same facing) +
a chat line to players within 40. Using a seal with no living Priestess within 64 opens it too (Peaceful, /kill).
Drops (`loot_table/entities/tide_priestess.json`): the **Tide Charm** (always), 3-5 Vibranium Shards, 25% Tier 4
Locator, 4-8 XP bottles, a heart of the sea, 2-4 nautilus shells, 6-12 prismarine crystals.

## Tide Charm (`tide_charm`, Epic)

Carried anywhere: Water Breathing (refreshed every second, 16 s) and, while in water, Dolphin's Grace. Doesn't stack.

## Guidebook / JEI

Structures chapter: heading + body (`projecthero.guide.structures.coral_temple`). Villain Hideouts chapter: a
sub-section (`projecthero.guide.hideouts.coral_temple` + tide / traps / boss / reward). No new chapter, so chapter
counts are unchanged. JEI info: Tide Charm, Tide Shrine, Spike Coral, Urchin Trap, Tide Wheel.

## Statics

None. `ServerStateReset` needs nothing: the cycle is in the engine's block entity, the boss state in the entity.

## Skins (v0.18.7 retexture)

The player-model mobs wear hand-made skins borrowed from The Skindex (they ship publicly, like every borrowed skin).
Slim-armed skins on a wide model had their arms widened; `_glow` layers are built from each skin's bright head pixels
(`scratchpad/v0187/install_skins_v0187.js`). Review stills: `docs/screenshots/v0.18.7/dungeon_mob_skins/`.

| Texture | Source |
|---|---|
| `textures/entity/coral_temple/cultist_acolyte.png` | https://www.minecraftskins.com/skin/22922033/cryogenic-cultist/ |
| `textures/entity/coral_temple/cultist_harpooner.png` | https://www.minecraftskins.com/skin/23523031/unknown-cultist/ |
| `textures/entity/coral_temple/tide_priestess.png` | https://www.minecraftskins.com/skin/14001943/--sea-witch-sybil--/ |
