# Sunken Atlantean City (v0.18.7, Tier 4 dungeon) — reference

Patterns from `docs/ANCIENT_TEMPLE_REFERENCE.md` (one code-built piece, sealed vaults, SavedData, boss bar, threat table).
**No alarm framework** (the alarm package is being removed): the city's danger is water, traps and patrols instead.
Code: `com.projecthero.mod.atlantis` (+ `.block`, `.entity`, `.item`, `.worldgen`), client `com.projecthero.mod.client.atlantis`.
Tests: `SunkenCityGameTests`. Assets: `node scratchpad/v0187/gen_atlantis_v0187.js` (skins, Charybdis model / textures / clips with
a timing check against `CharybdisBoss`, block + item models, loot, structure JSON, biome tag, tier 4 locator). Lang:
`node scratchpad/v0187/lang_atlantis_v0187.js` (adds keys one by one). Films: `docs/screenshots/v0.18.7/atlantis/`.

## Placement

Structure `projecthero:sunken_city` (type `projecthero:sunken_city`, `AtlantisStructure`), biomes `#projecthero:sunken_city_biomes`
(deep ocean, deep cold / lukewarm / frozen ocean), step `top_layer_modification`, `random_spread` spacing 200 / separation 80,
salt 1807601, 5 chunks clear of ocean monuments. Placed on `OCEAN_FLOOR_WG`; skipped where the floor varies more than 14 blocks
over 8 probes at r 30 / 40; the city sits at `min(floor, sea - 2 - 22)` so its domes stay under water, sunk at most 10 into the
floor. Random rotation. In `#projecthero:locator/tier4` (the Dungeon Locator).

## Layout (`AtlantisBuilder`, local coords, y 0 = street level, gate at local north)

Box x/z -44..44, y -12..22. Everything public on `AtlantisBuilder` for tests; `AtlantisPiece.world(local)`.

| Ring | r | What |
|---|---|---|
| City wall | 40..42 | prismarine-brick wall with sea lanterns, broken gaps; the **gatehouse** at z -43..-35 (iron doors at both ends: the **gate lock**, a flood chamber with trigger tiles) |
| Streets | 24..40 | flooded avenues, ruined houses (underwater-ruin loot), three **collapsed towers** (each holds a **Tide Carving** low inside and a **Sentry Eye** above it), kelp and coral; four **air domes** (glass, r 5, street level) at (±25, ±25) with a door, Breath Coral and a chest, the SE one (TRAP_DOME) a flood trap (3x3 trigger tiles, sluice in its roof) |
| Terrace | 12..23 | raised one storey (S1 = 4), ramps at r 24..27 |
| Palace | 0..12 | the domed palace: the **Hall of Tides** (north, three **Tide Valves** at z -17 + the Tidekeeper's Note lectern), the **palace floodgate** (5x4, z -12), the **throne pit** with Charybdis at (0, 7, 0), two **air bells** (r 3) at (±6, 4), the **vault floodgate** (3x3, z 12), three **sealed vaults** at (-3/0/3, 4, 18) |
| West Hall | x -20..-13 | coral-grown hall; the **Sounding Conch** hidden in a coral bed at (-19, 4, 6) opens the 2x2 **secret hatch** (-17, 3, -3) into the treasury (chest `projecthero:chests/atlantis_treasury` + a Tier 3 HeroVault at (-16, 0, 0)) |
| East Hall | x 13..20 | coral-grown hall with a Tier 3 barrel |

## The puzzle: the Tide Valves

`AtlantisBuilder.targets(canvas)` and `starts(canvas)` are seeded from the piece (a start never equals its target). Each valve
holds INDEX / SETTING / TARGET; each carving shows INDEX (dots) and SETTING (the arrow, 0 up / 1 right / 2 down / 3 left). A
right-click turns a valve a quarter (`TideValveBlock.turn`), then `check` scans 20 blocks: three valves all on target ->
`AtlantisClearing.tidesTurned` opens the TIDES floodgate within 24. Gates (`AtlanteanGateBlock.open`) turn to water where they touch
water, else air.

## Traps

- **Flood chambers** (`FloodSluiceBlockEntity` + `FloodTriggerBlock`): a survival player stepping on a trigger tile (not sneaking)
  springs the sluice whose room holds them: doors shut, a layer of water every 12 ticks, a 100-tick hold, then it drains (only the
  blocks it flooded), opens the doors and rests 400 ticks. Doors never hold fluid, so open doors act as airlocks.
- **Sentry Eyes** (`SentryEyeBlockEntity`): scan every 5 ticks within 14 blocks for a survival player in clear line of sight,
  lock (LIT, red), charge 40 ticks (a dust beam), fire 6 magic damage, cool 60. Lose sight 10 ticks -> unlock. Breakable (pickaxe).
  Not a `BeamClash` beam (no living owner), like the temple's Sun Lens.

## People

- **Atlantean Soldiers** (`AtlanteanSoldier extends Drowned`): player model with detailed skins (`soldier_a`, `soldier_b`,
  `tide_captain`), trident (throws), swim AI, no sunburn/conversion/babies, persistent. HP 36, damage 6, armour 6; the **Tide
  Captain** (one, in the Hall of Tides) HP 60, damage 8, armour 10. 17 placed (index 0 = captain).
- Four vanilla **Guardians** circle at y 9.

## Charybdis, the Maelstrom (`CharybdisBoss`)

GeckoLib (`geo/charybdis.geo.json`, `charybdis(_enraged).png` + glow masks). 1000 HP. Shared `BossThreat` (range 40, holds
while a move runs), so it switches to the biggest attacker. Leashed to its pit (±16 horizontal, -3..+9 vertical), swims itself.

| Move | Wind-up / length (ticks) | Effect |
|---|---|---|
| Bite | 8 / 18 | 14 damage at the jaws |
| Tidal Slam | 24 / 40 | rises and crashes: 10 damage + knockback within 8 |
| Maelstrom | 20 + 60 (90 enraged) | pulls swimmers within 14 toward it with a swirl; the core (3.5) deals 3 and drains air every 10 ticks; air bells shelter |
| Call of the Deep | 30 / 40 | Guardians (phase 2: the last one an Atlantean Soldier), never past 4 alive |
| Roar | 40, flip at 20 | at 50% health: phase 2, red bar, faster swim, longer vortex |

Hit caps: one hit never takes more than 15% of max health (`HIT_CAP`, own-side; the powers' 8% / 15% boss caps apply too).
Death (`die`): minions vanish, `AtlantisClearing.bossDefeated` marks `AtlantisState` cleared, opens the VAULT gate and turns
the three seals into Tier 4 HeroVaults. Loot `entities/charybdis`: the **Crown of the Deep** (always), celestial cores,
vibranium shards, a heart of the sea, XP, maybe a trident / enchanted golden apple.

**Not in `BigBossKills`**: that list is the top-tier world bosses only; no Tier 4 dungeon boss (Ankhatep, the Vault's,
the Sky Fortress's) records there, so Charybdis doesn't either.

## Reward: the Crown of the Deep (`CrownOfTheDeepItem`)

Head slot (Equipable), epic, fire-resistant, stacks to 1. Every second while worn: in water or rain -> Conduit Power (13 s,
ambient); swimming / underwater -> Dolphin's Grace (3 s). 3D crown model on the head.

## Static state

None added: `AtlantisState` is SavedData, boss minions are UUIDs on the entity. Nothing for `ServerStateReset`.

## Skins (v0.18.7 retexture)

The player-model mobs wear hand-made skins borrowed from The Skindex (they ship publicly, like every borrowed skin).
Slim-armed skins on a wide model had their arms widened; `_glow` layers are built from each skin's bright head pixels
(`scratchpad/v0187/install_skins_v0187.js`). Review stills: `docs/screenshots/v0.18.7/dungeon_mob_skins/`.

| Texture | Source |
|---|---|
| `textures/entity/atlantis/soldier_a.png` | https://www.minecraftskins.com/skin/18002234/atlantean-guard--atlantis-will-rise---ce-/ |
| `textures/entity/atlantis/soldier_b.png` | https://www.minecraftskins.com/skin/18707396/undead-atlantean/ |
| `textures/entity/atlantis/tide_captain.png` | https://www.minecraftskins.com/skin/14313308/knight-of-atlantis/ |
