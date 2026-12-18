# Sunken Atlantean City (v0.18.7, Tier 4 dungeon) — reference

Patterns from `docs/ANCIENT_TEMPLE_REFERENCE.md` (one code-built piece, sealed vaults, SavedData, boss bar, threat table).
**No alarm framework** (the alarm package is being removed): the city's danger is water, traps and patrols instead.
Code: `com.projecthero.mod.atlantis` (+ `.block`, `.entity`, `.item`, `.worldgen`), client `com.projecthero.mod.client.atlantis`.
Tests: `SunkenCityGameTests`. Assets: `node scratchpad/v0187/gen_atlantis_v0187.js` (skins,
the old Charybdis, superseded), block + item models, loot, structure JSON, biome tag, tier 4 locator). Charybdis rework + the ritual blocks + the chanter skin: `node scratchpad/v0187/gen_charybdis_v2_v0187.js`
(run it after the old script). Lang: `node scratchpad/v0187/lang_atlantis_v0187.js` (adds keys one by one). Films: `docs/screenshots/v0.18.7/atlantis/`.

## Placement

Structure `projecthero:sunken_city` (type `projecthero:sunken_city`, `AtlantisStructure`), biomes `#projecthero:sunken_city_biomes`
(deep ocean, deep cold / lukewarm / frozen ocean), step `top_layer_modification`, `random_spread` spacing 200 / separation 80,
salt 1807601, 5 chunks clear of ocean monuments. Placed on `OCEAN_FLOOR_WG`; skipped where the floor varies more than 14 blocks
over 8 probes at r 30 / 40; the city sits at `min(floor, sea - 2 - 22)` so its domes stay under water, sunk at most 10 into the
floor. Random rotation. In `#projecthero:locator/tier4` (the Dungeon Locator).

## Layout (`AtlantisBuilder`, local coords, y 0 = street level, gate at local north)

Box x -44..44, z -44..133, y -52..22 (the Maw adds the south part). Everything public on `AtlantisBuilder` for tests; `AtlantisPiece.world(local)`.

| Ring | r | What |
|---|---|---|
| City wall | 40..42 | prismarine-brick wall with sea lanterns, broken gaps; the **gatehouse** at z -43..-35 (iron doors at both ends: the **gate lock**, a flood chamber with trigger tiles) |
| Streets | 24..40 | flooded avenues, ruined houses (underwater-ruin loot), three **collapsed towers** (each holds a **Tide Carving** low inside and a **Sentry Eye** above it), kelp and coral; four **air domes** (glass, r 5, street level) at (±25, ±25) with a door, Breath Coral and a chest, the SE one (TRAP_DOME) a flood trap (3x3 trigger tiles, sluice in its roof) |
| Terrace | 12..23 | raised one storey (S1 = 4), ramps at r 24..27 |
| Palace | 0..12 | the domed palace: the **Hall of Tides** (north, three **Tide Valves** at z -17 + the Tidekeeper's Note lectern), the **palace floodgate** (5x4, z -12), the **throne pit** (empty since the rework; still the clearing anchor `BOSS_HOME`), two **air bells** (r 3) at (±6, 4), the **vault floodgate** (3x3, z 12), three **sealed vaults** at (-3/0/3, 4, 18) |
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

## The Maw and the ritual (v0.18.7 rework)

The user: "rework the dungeon to maybe almost summon charibdys and then make him twice as big as a titan". The palace dome
can't hold her, so she sleeps in **the Maw**, an open basin south of the city (built by `AtlantisBuilder.maw`).

| Piece | Local coords | What |
|---|---|---|
| Causeway | z 38..48, \|x\| ≤ 5 | a gap in the south city wall, lantern posts at x ±6; two Atlantean Soldiers guard it (`MAW_GUARDS`) |
| Basin | centre (0, -32, 90), r 38, ledge to 42, rim 43 | cliff walls with quartz ribs and lantern bands, a mosaic whirlpool spiral on the floor, 8 broken columns at r 40.5 |
| Pit | r 8 down to y -50 | the **Maelstrom Heart** (`maelstrom_heart`, unbreakable, a block entity) at (0, -50, 90) |
| Tide Altars | (0,0,50) (40,0,90) (0,0,130) (-40,0,90) | `tide_altar` (lit / dark), each on a dais with an **Abyssal Chanter** (`AtlanteanSoldier`, `Skin.CHANTER`) |

The box grew to y -52 and z 133 (structure references reach 8 chunks from the start chunk, so ~135 is the limit). The
placement probes include five Maw points, rotated with the piece.

**Ritual** (`MaelstromHeartBlockEntity`, phases DORMANT / RITUAL / RISEN / SLAIN):
- Starts when a survival player is within 40 blocks (horizontal) of the heart. Chat: the begin line + how many altars sing.
- 1500 ticks (75 s), purple boss bar "The Ritual" (darkens the screen). The water turns: everyone within 40 is pulled toward
  the centre (0.008 + 0.032 x progress per tick) with a swirl. The sea and sky tint from 0x1C3E5C to 0x0B0519
  (`RaidSkyPayload`, radius 56).
- Every 160 ticks the heart pulses: 20-tick warning, then 4 magic damage + a push of 1.2 within 7.
- Two defender waves (2 soldiers each) at 1/3 and 2/3.
- It **can't be stopped**. An altar is silenced when its block is gone or unlit, or when no chanter is near it on two checks
  in a row (checks run every 20 ticks and only while the area's entities are loaded). Each silenced altar takes 10% off
  her health (`SILENCED_SHARE`), so all four = 60%.
- Chanters: 50 HP, knockback x0.3, hold their altar, a telegraphed violet bolt every 70 ticks (15-tick wind-up, 24 range, 4 magic).
- No player near for 200 ticks: the ritual fades back to DORMANT (progress 0).
- At the end: the remaining chanters are consumed, the altars go dark, Charybdis spawns at the heart and **rises**
  (`beginRise`, 4.4 s, invulnerable, a title "CHARYBDIS RISES" with full / weakened subtitle). RISEN: if she is gone for
  600 ticks while a player is within 32, the heart goes back to DORMANT. `onSlain` -> SLAIN.
- The vault seals say "the Maelstrom still sleeps" while the ritual is pending (`AtlantisClearing.ritualPending`).

## Charybdis, the Maelstrom (`CharybdisBoss`, reworked v0.18.7)

**Size:** twice the Titan Shifter's Titan (`TitanShifterConfig` height 15): she rears **30 blocks** (`REAR_HEIGHT`) and is
**72 blocks** long (`CharybdisSpine.LENGTH`). A path-following spine (`CharybdisSpine`, the sandworm pattern): the head
plus 14 segments 4.375 apart, half-widths 4.06 -> 1.0, and a 5-block fan. 9 hit parts (`CharybdisPart`, the Voidmaw
pattern) sit along it, so every part of her body can be hit. Path synced to newcomers (`CharybdisNet.Path`). She and her parts are `GiantTracking.AlwaysTracked` (sent, ticked and drawn for every player within 256 blocks whatever their render distance; at render distance 2 vanilla dropped her past 32 blocks). Render
distance 240 blocks, culling by the spine's bounds. Swims with no physics between 6 and 34 above the basin floor, leash 32.

**Model:** `geo/charybdis.geo.json` from `node scratchpad/v0187/gen_charybdis_v2_v0187.js` (54 bones, 232 cubes): an armoured
plated skull with a spine crest, three glowing violet eyes a side, an eight-petal lamprey maw with rings of needle teeth and
crown spines (petals hinge open), four whisker tendrils, a spiked back ridge, side spine rows, a dorsal sail, big pectoral
flippers, pelvic fins and a fan tail. `head` and `seg0..seg13` are top-level bones the renderer places along the spine
(`CharybdisRenderer`, `SCALE` 10). Per-face UVs into hand-drawn 256x256 regions (scales, plates, belly, teeth, fins). Glow
masks: eyes, lateral-line dots, throat. Enraged textures turn the eyes and dots red. Clips: swim, idle, maw_idle, rise,
roar, bite, gulp, spit, jet, tail_slam, summon, hurt, death.

**Numbers** (in line with Bone Leviathan 1150 / Mephisto 1100, scaled for size): **1600 HP** x ritual share (0.6..1),
armour 14, toughness 8, knockback resistance 1. One hit never takes more than **5%** of max health (`HIT_CAP`; 80 at full).
Shared `BossThreat`, so she switches to the biggest attacker. XP 800.

| Move | Wind-up / length (ticks) | Effect |
|---|---|---|
| Bite (lunge) | 14 / 34 | rears back, lunges at 1.35/tick up to 20 away: 14 damage + Slowness II 3 s within 4.5 of the maw |
| Tail Slam | 22 / 40 | when the target is near her back half: lifts the tail, 12 damage + knockback within 7.5 of the tail |
| Gulp | 30 + 100 (140 enraged) + spit 12 | pulls everyone within 30 toward the maw; within 5 of it: 4 damage every 10 ticks and -40 air. Spit: 10 damage + fling within 14. Every 3rd is a **Great Gulp** (38 blocks, pull x1.25). Stone between you and the maw shelters you |
| Water Jet | 18 + lock 12 / 30 | a 40-block beam 2 wide at targets 18-40 away, 9 damage |
| Call of the Deep | 30 / 40 | 2 Guardians (3 enraged, the last an Atlantean Soldier), never past 4 alive |
| Roar | 40, flip at 20 | at 50% health: phase 2, red eyes and bar, faster swim, longer gulps |

**Death:** minions vanish, `AtlantisClearing.bossDefeated` at the palace anchor (so the vault gate and seals still open),
the heart goes SLAIN; she sinks into the pit over 100 ticks. Loot `entities/charybdis` unchanged.

**Not in `BigBossKills`**: that list is the top-tier world bosses only; no Tier 4 dungeon boss (Ankhatep, the Vault's,
the Sky Fortress's) records there, so Charybdis doesn't either.

## Reward: the Crown of the Deep (`CrownOfTheDeepItem`)

Head slot (Equipable), epic, fire-resistant, stacks to 1. Every second while worn: in water or rain -> Conduit Power (13 s,
ambient); swimming / underwater -> Dolphin's Grace (3 s). 3D crown model on the head.

## Static state

None added: `AtlantisState` is SavedData, boss minions are UUIDs on the entity, the ritual lives in the heart block entity (player UUIDs only). The client keeps `AtlantisClient.PATHS` (entity id -> spine points, no worlds or entities), cleared on disconnect. Nothing for `ServerStateReset`.

## Skins (v0.18.7 retexture)

The player-model mobs wear hand-made skins borrowed from The Skindex (they ship publicly, like every borrowed skin).
Slim-armed skins on a wide model had their arms widened; `_glow` layers are built from each skin's bright head pixels
(`scratchpad/v0187/install_skins_v0187.js`). Review stills: `docs/screenshots/v0.18.7/dungeon_mob_skins/`.

| Texture | Source |
|---|---|
| `textures/entity/atlantis/soldier_a.png` | https://www.minecraftskins.com/skin/18002234/atlantean-guard--atlantis-will-rise---ce-/ |
| `textures/entity/atlantis/soldier_b.png` | https://www.minecraftskins.com/skin/18707396/undead-atlantean/ |
| `textures/entity/atlantis/tide_captain.png` | https://www.minecraftskins.com/skin/14313308/knight-of-atlantis/ |
