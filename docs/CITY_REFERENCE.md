# City Reference

The City is a very rare, very large village that grew into a town and then a downtown. The design (and the user's
approval) is `docs/CITY_DESIGN.md`. This file documents what is built.

* **Part A** (this section): the worldgen, the layout, the buildings and the templates.
* **Part B** (City systems: Precinct Desk / Repair Bench / Safe Deposit blocks, City Cops, Repair Workers, the repair
  system, the bank and the newspaper) is documented in its own section.

---

## Part A: worldgen and buildings (v0.16.2)

### Ids

| What | Id |
|---|---|
| Structure | `projecthero:city` (`worldgen/structure/city.json`) |
| Structure type | `projecthero:city` (`com.projecthero.mod.city.CityStructure`, registered in `CityWorldgen`) |
| Structure set | `projecthero:city` (`worldgen/structure_set/city.json`) |
| Structure tags | `#projecthero:city` (for `/locate structure #projecthero:city`), `#projecthero:on_city_maps` (City Map target) |
| Biome tag | `#projecthero:city_biomes`: plains, sunflower plains, meadow, savanna |
| Template pools | `projecthero:city/...` (`worldgen/template_pool/city/`, 45 pools) |
| Templates | `projecthero:city/street/*`, `city/block/*`, `city/building/*` (`structure/city/`, 46 NBT files) |
| City Map | cartographer level 3 (Journeyman), 16 emeralds + compass, item name `filled_map.projecthero.city` |

### Rarity and placement

* `random_spread`, **spacing 160 chunks, separation 100**, salt `1621016024`: one candidate per 2560 x 2560 blocks.
* **Exclusion zone** 10 chunks against `minecraft:villages`.
* The candidate must be in a City biome (checked first, before anything expensive) and pass the **terrain check**
  (`CityStructure.siteProblem`): the downtown core (+-48, 5 x 5 samples) varies by at most 14 blocks and has no water;
  the whole footprint (+-104, 9 x 9 samples) varies by at most 36 and is at most 25% water. All four limits are in
  `city.json` (`max_core_height_variation`, `max_height_variation`, `max_water_percent`). A rejected site costs a few
  noise-column lookups and bails out at the first broken limit.
* `/locate structure projecthero:city` and `/place structure projecthero:city` work (`/place` skips the biome test but
  not the terrain test).

### Generation

`CityStructure.findGenerationPoint` calls vanilla `JigsawPlacement.addPieces` (start pool `projecthero:city/center`,
`size` 20, `max_distance_from_center` 116, expansion hack on like villages, start projected to `WORLD_SURFACE_WG`).
Every piece is a vanilla `PoolElementStructurePiece`, placed chunk by chunk at the `surface_structures` step like a
village. `terrain_adaptation` is `beard_box` (foundations under buildings, hills carved out of their boxes).

**Village style by biome:** the village-edge connectors point at three alias pools that the structure redirects by the
centre's biome (`BiomeTags.HAS_VILLAGE_SAVANNA` -> savanna, otherwise plains):

| Alias pool (its JSON is the plains copy) | Savanna city | Plains / meadow city |
|---|---|---|
| `projecthero:city/village/houses` | `minecraft:village/savanna/houses` | `minecraft:village/plains/houses` |
| `projecthero:city/village/streets` | `minecraft:village/savanna/streets` | `minecraft:village/plains/streets` |
| `projecthero:city/villagers` | `minecraft:village/savanna/villagers` | `minecraft:village/plains/villagers` |

### The layout

Coordinates are relative to the centre crossing (`+x` = whichever arm the random start rotation points east).

```
            village edge (vanilla houses + streets, ~100-116)
     +----------------- ring road (R = 96) -----------------+
     |  town lots          | radial lane |        town lots |
     |      +--------------+--- avenue --+--------------+   |
     |      | block (48x48)|             | block        |   |
     |------+--- avenue ---+  crossing   +--- avenue ---+---|
     |      | block        |             | block        |   |
     |      +--------------+--- avenue --+--------------+   |
     |  town lots          | radial lane |        town lots |
     +-----------------------------------------------------+
```

* **Crossing** (start, 15 x 15) with four connectors, each to its own arm pool (`city/arms/a..d`), so every arm is a
  fixed chain: **avenue** (48 x 15, x 8..55) -> **blend** avenue-to-lane (8 x 9, 56..63) -> **radial lane** (28 x 9,
  64..91) -> **junction** (9 x 9, 92..100). Street templates attach only by their back connector
  (`projecthero:street`; forward connectors are named `projecthero:street_out`).
* Each avenue carries a **city block** on its left (counter-clockwise) side, so the four quadrants are owned by one arm
  each (a pinwheel) and never compete:

  | Arm | Block | Front-left lot | Front-right lot | Back lot (faces the other avenue) | Radial lane, left / right |
  |---|---|---|---|---|---|
  | a | `civic` | Police Precinct | Office Skyscraper | City Bank | Market Square / random town lot |
  | b | `medical` | Hospital | Apartment Tower | Apartment or Office | Central Park / random town lot |
  | c | `news` | Daily Bulletin | Clock Tower | Walk-up, Apartment or Office | Maintenance Depot / random town lot |
  | d | `station` | Train Station (whole block) | | | Fire Station / random town lot |

  A block is a 48 x 48 rigid ground plate (box 64 tall, void above the ground) with lot jigsaws on its edges; its
  buildings are its children, placed inside its box. The corner no building uses is a courtyard garden.
* Each junction turns left onto the **ring road** (`ring_1`, `ring_2`, `ring_3`, `ring_corner`, `ring_4`, `ring_5`,
  `ring_6`, each 29 long), which ends exactly at the next arm's junction, closing the square ring at R = 96. The ring
  road is the village-edge road (mostly dirt path with cobble). Its inner side has a town lot per segment; its outer
  side has one vanilla house connector (`minecraft:building_entrance`) and one short dirt `edge_path` (two more
  house connectors) per segment; the junctions and corners send a full vanilla street (`minecraft:street`) outward.
* Depth: crossing 0, avenue 1, block 2, buildings 3, villagers 4; ring segments reach depth 11, vanilla streets grow
  from there to the `size` limit of 20. Everything stays inside 116 blocks of the centre (inside the 8-chunk reference
  range of the start chunk).

**Town lot pools** (`city/lots/...`): `town_big` (radial lanes' right side: construction site, docks, walk-up, 4- and
5-unit townhouse rows), `ring` (ring road inner side: 3- and 4-unit townhouse rows, walk-up, pocket park, garden plot),
fallback `town_small` (pocket park, garden plot, kiosk plaza). Where two lots want the same ground the jigsaw keeps the
first and the second falls back to a smaller lot or nothing.

### Templates

| Template | Size (x y z) | Notes |
|---|---|---|
| `street/crossing` | 15 8 15 | asphalt, kerbs, four zebras, four lamps |
| `street/avenue_a..d` | 48 8 15 | identical surface; differ in their block and blend pools |
| `street/blend_a..d` | 8 8 9 | asphalt breaks up into cobble |
| `street/radial_a..d` | 28 8 9 | cobble lane, dirt-path shoulders, plains lamps; differ in the guaranteed lot pool |
| `street/junction`, `street/ring_corner` | 9 8 9 | lane squares |
| `street/ring_1..6` | 29 8 9 | the village-edge ring road |
| `block/civic`, `medical`, `news`, `station` | 48 64 48 | ground plate, lot jigsaws, courtyard |
| `building/police_precinct` | 28 26 25 | 3 Precinct Desks, armoury, 5 cell bunks |
| `building/office_skyscraper` | 18 60 22 | 2 cartography tables, 2 lecterns |
| `building/city_bank` | 21 28 23 | open vault door, 18 Safe Deposits, 2 lecterns |
| `building/hospital` | 25 32 26 | 7 ward beds, 2 brewing stands |
| `building/apartment_tower` | 20 35 18 | 12 beds, smoker, switchback stairwell |
| `building/daily_bulletin` | 32 42 19 | 6 lecterns, stairs to the first floor |
| `building/clock_tower` | 15 47 15 | bell, iron golem |
| `building/train_station` | 47 34 46 | 2 cartography tables, platforms, train |
| `building/brownstone_walkup` | 27 35 20 | 8 beds, roof garden + composter, HERO COLA billboard |
| `building/fire_station` | 27 40 26 | 5 bunks, 2 water cauldrons |
| `building/market_square` | 35 20 35 | 6 stall job sites, bell, iron golem |
| `building/central_park` | 33 15 34 | fountain, statue, pavilion bell, iron golem |
| `building/construction_site` | 33 49 27 | stonecutter, smithing table |
| `building/warehouse_docks` | 33 23 41 | 4 barrels, 2 smokers, quay and basin (street side is the warehouse's back) |
| `building/maintenance_depot` | 23 17 23 | 2 Repair Benches, 2 bunks, workshop |
| `building/townhouse_row_3/4/5` | 21/28/35 15 24 | per unit: 2 beds upstairs, 1 job site, stairs, back garden |
| `building/pocket_park`, `garden_plot`, `kiosk_plaza` | small | fillers |

Template conventions (all generated by the exporter, see below):

* **Buildings and blocks are rigid.** The street side is the template's max-z edge: a one-row apron carrying the lot
  jigsaw (`projecthero:lot` / `projecthero:block`) at template y = ground + 1. Below the ground layer only placed
  blocks are saved (terrain shows through); above it every empty cell is saved as air, so a building clears its box.
* **Downtown is flat, the rest follows the land.** The crossing and the four avenues are rigid (one plane at the
  centre's height, so the blocks line up with their sidewalks; the terrain check keeps the core within 14 blocks and
  beard_box blends it in). Blends, lanes, the ring road and the edge paths are terrain-matching. Street templates:
  road surface at template y 0, two rows of air above it (clears grass that neighbouring chunks plant early), lamps
  as single columns (a sloped street can't shear them), structure void elsewhere, box 8 tall.
* **No random processors** on any City template, so part B's repair blueprint can read them as-is. (The vanilla
  village-edge pieces keep vanilla's own processors, e.g. `mossify_10_percent`; they are not blueprint material.)
* **Villagers** arrive like in vanilla: floor jigsaws (`minecraft:bottom`) into `projecthero:city/villagers`;
  **iron golems** the same way into `minecraft:village/common/iron_golem` (clock square, market, park).
* Multi-storey homes have **stairs** (villagers path up stairs, not ladders), so every bed and job site is claimable.

### Building ids part B recognises

Part B finds a building by a substring of the template id of the piece holding a job site:

| Part B role | Substring | Template id |
|---|---|---|
| Doctor + ward Regeneration | `hospital` | `projecthero:city/building/hospital` |
| Firefighter | `fire_station` | `projecthero:city/building/fire_station` |
| Daily Bulletin newspaper | `bulletin` | `projecthero:city/building/daily_bulletin` |
| Bank | `bank` | `projecthero:city/building/city_bank` |
| Police | `police`, `precinct` | `projecthero:city/building/police_precinct` |
| Repair Workers' home | `depot`, `maintenance` | `projecthero:city/building/maintenance_depot` |

Every building piece is rigid, processor-free and single-palette. Note that the downtown buildings sit inside a block
piece (`city/block/civic|medical|news|station`) whose box also contains them, so a lookup must take the building
piece, not the first piece whose box contains the position.

### Notes for part B (blueprint)

* A position is "in a City" when `level.structureManager().getStructureWithPieceAt(pos, <projecthero:city>)` is
  valid. City pieces are `PoolElementStructurePiece`s whose element is a `single_pool_element` with a
  `projecthero:city/...` location; vanilla village pieces (`legacy_single_pool_element`, `minecraft:village/...`) are
  part of the City too but are randomised by vanilla processors.
* **Buildings nest inside blocks.** A downtown block piece's box contains its buildings' boxes; the block template is
  just ground. For a position, take the **last** piece in the start's piece list whose template has a non-void block
  there (children are placed after their parents).
* **Jigsaw blocks** in a template become their `final_state` when placed (`minecraft:air`, `minecraft:structure_void`
  = nothing, or a floor block for villager/golem spots).
* **Lanes, the ring road and edge paths are terrain-matching** (the crossing and avenues are rigid): each column is shifted to `WORLD_SURFACE_WG - 1` at placement, so a street
  block's expected y is not the template y + piece y (and a block may sit slightly outside the piece box on a slope).
* Containers (barrels, chests) are empty in the templates; there are no loot tables.

### Regenerating the templates

The builder routines live in the gametest source set (never shipped): `gametest/city/CityBuilder.java` (every building
and the street kit) and `gametest/city/CityTemplateExporter.java` (sizes, jigsaws, block layouts and all the pool JSON).

```
PROJECTHERO_CITY_EXPORT=1 ./gradlew runGameTest -PtestFilter=exportCityTemplates
```

rewrites `src/main/resources/data/projecthero/structure/city/**` and `worldgen/template_pool/city/**` (about 10 s).
Without the variable the test is a no-op. The block layouts are computed from the measured building sizes, so a
building that grows moves its lot jigsaw automatically (the exporter logs a WARN if a lot no longer fits).

### Tests

`CityV0162GameTests` (`-PtestFilter=CityV0162`): structure/set/tags load (spacing, separation, biomes), every template
and pool loads and stays within 48 x 64 x 48, the buildings' beds / job sites / bells / part B blocks / villager and
golem spots, stairs in multi-storey homes, a real piece placed through its pool element, the whole layout assembled in
memory (every guaranteed building, 4 junctions and corners, vanilla edge pieces, extent and timing), and the City Map
trade.

### Temporary: part B block placeholders

`com.projecthero.mod.city.CityBlocksPlaceholder` registers bare `projecthero:precinct_desk`, `projecthero:repair_bench`
and `projecthero:safe_deposit` (horizontal `facing`, no item, no model) so the templates load in part A's branch. Part
B's real blocks replace it at merge (delete the file and its `initialize()` line in `ProjectHeroMod`).

# The City (v0.16.2)

The City is a very rare, very large village that grew into a town and a downtown (design: `docs/CITY_DESIGN.md`).
Part A is the worldgen (the `projecthero:city` jigsaw structure and its buildings). Part B is the systems that run
inside it. Each part has its own section here.

<!-- City part A (worldgen and buildings) goes in its own section above or below part B. -->

## Part B: the systems

Package `com.projecthero.mod.city`. The entry point is `City.initialize()` (called from `ProjectHeroMod` after
`CityConfig.load()`). Everything finds Cities through `CityLocator`, so part B works on any City built from jigsaw
pieces, and on a test City registered by hand.

### The shared contract with part A

| Thing | Id | Notes |
|---|---|---|
| Structure | `projecthero:city` | `CityLocator.CITY_KEY`. Membership: `level.structureManager().getStructureWithPieceAt(pos, city)`. |
| City Cop job site | `projecthero:precinct_desk` | Block + POI type (1 ticket). Horizontal `facing`. Use it to read the crime reports. |
| Repair Worker job site | `projecthero:repair_bench` | Block + POI type (1 ticket). Horizontal `facing`. Use it to see the repair board. |
| Bank vault | `projecthero:safe_deposit` | Horizontal `facing`. Opens the user's own emerald account. |
| Professions | `projecthero:city_cop`, `projecthero:repair_worker` | Both POI types are in `#minecraft:acquirable_job_site`, so unemployed villagers claim them like any job site. |
| Newspaper | `projecthero:daily_bulletin` | Item. |

Part A must register no blocks with these ids itself. Its `CityBlocksPlaceholder` is replaced by `city/CityBlocks`
at merge.

**Which building is which.** A doctor, a firefighter and the newspaper seller are vanilla professions whose job site is
in a certain building. `CityBuilding` reads this from the template id of the piece that holds the job site, by a
substring of its path:

| Building | Substrings |
|---|---|
| Hospital | `hospital` |
| Fire station | `fire_station`, `firestation`, `fire_hall` |
| Daily Bulletin | `bulletin`, `newspaper` |
| Bank | `bank` |
| Police | `police`, `precinct` |
| Depot | `depot`, `maintenance` |

So `projecthero:city/core/hospital_base` and `.../hospital_tower` are both the hospital.

### Classes

| Class | Job |
|---|---|
| `City` | Entry point. Registers the hooks, the `projectheroCityRepair` gamerule (default on), and the crime listener. Has `repairActive(level)` and `clearSessionState()` (in `ServerStateReset`). |
| `CityLocator`, `CityArea` | Finds which City a position is in. `cityAt` gives the City with a piece at the position; `cityAround` gives the City whose outer bounds hold it. A per-level set of loaded City chunks (from `CHUNK_LOAD` structure references) is the one-hash-lookup filter. `register`/`unregister` add a City made of hand-built pieces (gametests). |
| `CityLayout`, `TemplateCityLayout` | v0.18.11: what belongs at a position, and is it building, road or ground (see the repair system). |
| `CityBlueprint` | The expected block at a position, read from the placed pieces (see below). |
| `CitySavedData` | Per dimension (`projecthero_city`). Holds each City's damage queue, its opt-out cells and its hire clock, plus the level-wide no-drop positions and any repair scaffolding still standing. |
| `CityDamageTracker` | The block-change hook, what is damage and what is a player's, the audit sweep and the fire list. |
| `CityOldHoles` | v0.18.11: finds holes from before the City remembered its ground. |
| `CityRepair` | The building crew: planning, builders' jobs, scaffolding, hiring and relief, the anti-dupe drop check, the counts and the repair board. |
| `CityCops` | City Cop stats, targeting, combat, patrol and crime calls. |
| `CityServices` | Doctor, firefighter and the newspaper seller's trade. |
| `CityVillagers` | The per-villager dispatcher (`CityVillagerMixin`). |
| `CityBuilding` | Which building a piece is. |
| `bank/BankAccounts`, `bank/SafeDepositBlock`, `bank/SafeDepositMenu` | The bank. |
| `DailyBulletin`, `DailyBulletinItem` | The newspaper. |
| `CityBlocks`, `CityTrades`, `CityCommands`, `CityConfig` | Registration, trades, `/projecthero city`, the config. |

Mixins: `CityLevelChunkMixin` (`LevelChunk.setBlockState` RETURN), `CityBlockDropMixin` (`Block.popResource` HEAD),
`CityBlockItemMixin` (marks a player's `BlockItem.place`), `CityHandDigMixin` (marks a player's own digging), `CityVillagerMixin` (`Villager.customServerAiStep` TAIL),
`CityVillagerPanicMixin` (`VillagerPanicTrigger.hasHostile`/`isHurt`), plus two accessors:
`CitySinglePoolElementAccessor` and `CityStructureTemplateAccessor`. On the client, `CityVillagerSwingMixin`
bobs a villager's folded arms on a swing, and `client/city/SafeDepositScreen` draws the vault screen.

### The blueprint (`CityBlueprint`)

No copy of the City is stored. For a `PoolElementStructurePiece` whose element is a `SinglePoolElement`:

- The piece has a template, a corner (`getPosition()`) and a rotation. Pool pieces are never mirrored and rotate
  about their corner.
- `local = transform(world - corner, NONE, inverse(rotation), ZERO)`.
- The expected state is `template[local].rotate(rotation)`.

Each template's palette is indexed once by local position and kept in an LRU of 96 templates. Only non-air blocks are
indexed. Jigsaw, structure and structure-void blocks are left out, because placement replaces them.

These have no expectation (null): other piece kinds, multi-palette templates, and terrain-matching pieces (village
streets get bent onto the ground). `forEachExpected` walks a piece's expected blocks inside a box, for the sweep.
`templateId` gives the template id, which is how `CityBuilding` tells buildings apart.

### Repair system (rebuilt in v0.18.11 for City v2)

**What belongs where (`CityLayout`).** The repair system knows a City only through this interface: `at(pos)` gives the
block and its kind (`GROUND`, `ROAD`, `BUILDING`), `forEach` lists a chunk's parts for the sweep, `streetLevel(x, z)`
gives the City's reach and rough height. Today's City uses `TemplateCityLayout`, read from its placed pieces. A City with
its own plan hands out its layout through `CityLayout.Provider` or `CityLocator.Source`.

**The ground is remembered as it breaks.** No copy of the City or its ground is stored. The block-change hook sees the old
block, so when natural ground or a bent street breaks inside the City (12 blocks around its pieces, down to 32 under the
street), that block is written down with the damage. This needs no preparation, works in every existing City, and only ever
restores something that was really there. Saved: 8 bytes for a broken spot (none for whole ones), 16 for a 4x4x4 cell a
player worked in.

**What counts as damage, and what doesn't:**

| Happens | Result |
|---|---|
| A street or building block turns to air, water, lava or fire, by anyone or anything | Damage |
| Natural ground is broken by a blast, a power, a mob | Damage. Ore comes back as plain rock |
| A player digs natural ground **by hand** | Theirs, stays open. Except right under a broken street or building: a hole dug down through the street is a hole in the street |
| A player places a block | That spot is theirs |
| ... in a broken building spot, or within `renovationWindowTicks` of building damage in the same 4x4x4 cell, or three in one cell of a crater | The whole cell is theirs (opted out) |
| A player puts the City's own block back, or any earth into a hole | Fixed |
| Caves, ponds, dips that were always there | Never damage: nothing broke |
| Natural trees and plants, crops | Not repaired |

**Holes from before v0.18.11 (`CityOldHoles`).** Each chunk is searched once, with its sweep. Found: gaps in bent streets
(their height is worked out from the street around them), missing ground under broken pavement and floors, and the closed
pit in the grass beside such a hole. Columns with something built in them stay. A dip in open grass, away from any street
or building, stays, because nothing says it wasn't always there.

**The audit sweep.** One loaded City chunk every `sweepIntervalTicks` (40), each at most once per `sweepChunkEveryTicks`,
is compared with the layout. Vanilla pieces with processors are included now: rule processors roll from the position, so
their result can be worked out again.

**Order.** Damage is kept in 16x16 areas, each sorted by kind and height: ground from the bottom up, then road, then
buildings from the bottom up. A road waits while an area next to it still has a hole, and a building waits for both. Building blocks
that would hang in the air go last.

**The crew (`CityRepair.plan`, once a second).**

- An area is worked once it and its neighbours were quiet for `repairDelayTicks` (600, 30 s).
- Worst first: each builder goes to the area with the most left to do per builder there, 4 an area at most.
- Up to `roundTheClockBlocks` (40) broken blocks, builders come by day (0-12000). From there on, day and night.
- A City keeps one builder for every 50 blocks it is wide (`buildersFor`: about 5 today, 12 at 600), or `builders`. The
  depot hires a missing one every `hireDelayTicks` (a day), or `hireDelayDamagedTicks` (2 min) while something is broken.
- Relief builders (`RELIEF_TAG`) arrive near the damage, one every `reliefEveryTicks`, when it is big or no builder is
  loaded nearby, up to twice the normal crew. They leave when the work is done.
- `CitySavedData.Builder` is the staff list: a builder in an unloaded chunk still counts, a dead one is off at once.

**One builder's job (`CityRepair.Job`):** walk, build, climb, come down.

- He works from a safe spot: solid ground outside the damage, never on or under a block still to come.
- Holes are filled from the rim, `groundBlocksPerSwing` (3) blocks a swing (up to three times that in a crater of thousands), thrown in from up to 26 blocks. Roads and
  buildings go one block a swing, within 5.5 blocks, on scaffolding (40 high at most) for high spots.
- Stuck (user: "like the video", `callForHelp`): getting no nearer for 5 s, or nothing done for 60 s. He waves for 3 s with
  "STUCK" over his head (`CityBuilderMarkPayload`, it runs out by itself). The nearest teammate, in the same area or free,
  says "I take over" and gets his spot; he is put back on the street and rests. If nobody can come, he clambers over to
  his spot himself. An area that beat two builders is worked from afar. So every repair ends.
- Looks (`CityBuilderArms`): Repair Workers have two loose arms, extra parts of the villager model with the folded arms'
  texture. They swing the tool, or carry the next road or building block (the offhand item, drop chance 0).
- Monsters within 10 blocks or a raid stop the work, for 5 minutes after the last damage at most.
- With no builder at all, damage fills in on its own after `selfRepairAfterTicks`.

**Nobody gets sealed in.** Villagers and mobs in a hole are lifted out. A player never is: the fill goes on around them but
never above their feet, and the action bar asks them to step out.

**Performance.** The hook only queues the change. The queue is worked through for at most 2 ms a tick, and at most three
work-spot searches run in a tick, all builders together. `City.lastTickNanos()` is what it all took in the last tick.

**Counts.** `CityRepair.stats(level, city)`: one `Team` per area with builders at work (its step HOLE / GROUND / STREET / WALLS and the percentage of its repair, for the City Table), builders alive and wanted, builders at work (where, on what, blocks placed),
ground, road and building blocks left, areas left, repairs finished, blocks rebuilt. Shown at the Repair Bench and by
`/projecthero city status`; the Mayor's City Table reads the same.

**Safety (checked again when each block is placed).**

- A spot is only filled while it is air, fluid, fire, a small plant or earth that slid in. Anything else drops the spot and
  opts its cell out.
- Nothing inside vanilla spawn protection is recorded or filled (dedicated servers, Overworld, unless
  `repairInsideSpawnProtection`).
- Blocks are placed with `UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE`, so half-built doors and beds don't pop off. Containers are
  emptied, and no block entity data or loot table is ever copied.
- **The bank vault comes back as filler.** Emerald, gold, diamond, iron, netherite, lapis, copper and raw-ore blocks,
  ancient debris and beacons are rebuilt as stone bricks.
- **Anti-dupe.** A rebuilt block drops nothing for `noDropTicks` (24000, a day), whoever breaks it (`CityBlockDropMixin`).
- Repair changes, scaffolding included, are never recorded as damage. Entities are never respawned by repairs.
- A builder left frozen by a restart gets his AI back when he loads (`FROZEN_TAG`). Leftover scaffolding is removed within
  10 s.

### City Cop (`projecthero:city_cop`)

**Look.** A navy uniform with a gold badge, a duty belt and a police cap (`textures/entity/villager/profession/city_cop.png`,
with a zombie copy). It carries a stick as a baton.

**Stats** (`syncStats`, permanent modifiers, removed again if the villager loses the job). It is a weaker iron golem in
a villager body:

| Stat | Value |
|---|---|
| Health | 40 |
| Armour | 8 |
| Baton damage | 6 |
| Swing | one every 20 ticks |
| Reach | 2.4 blocks |
| Healing out of combat | 0.5 HP a second |

Above a quarter of its health a cop doesn't panic at monsters or wounds (`CityVillagerPanicMixin`). Below that, vanilla
panic takes over and it flees.

**Who it fights** (rechecked every 10 ticks):

1. A player who hit it in the last 10 s, if that player is not in creative or spectator.
2. The nearest monster (`Enemy`) within 12 blocks that it can see.
3. A crime crook within 16 blocks, but only once its crime has run `crimeEngageDelaySeconds` (20). Crooks take
   `crookDamageMultiplier` (0.5) of the damage. Cops help, but the hero still matters.

It never attacks any other player.

**Crime calls.** `Crimes.addListener` (a new hook in the crime system) tells the cops when a crime begins. Cops within
`crimeResponseRange` (64) head to the scene. Between fights, a cop near a running crime keeps walking to the nearest
crook.

**Patrol.** In work hours an idle cop walks to random street spots within `patrolRadius` (32) of its desk.

**Trades.** Bread and beef, a shield, an iron sword, chainmail, a crossbow and a spyglass. At Master: the Police
Scanner (starts a Syndicate Bust) and the Daily Bulletin.

### Repair Worker (`projecthero:repair_worker`)

A hi-vis yellow vest with reflective stripes, a grey work shirt, jeans and a yellow hard hat. Outside a City it only
trades building blocks: stone bricks, planks, glass, bricks, scaffolding, polished andesite, lanterns, smooth quartz,
cut copper, deepslate tiles and tuff bricks. It buys cobblestone and iron.

### Doctor (a cleric with its job site in the hospital)

- **Ward.** Every 2 s, every player and villager inside a hospital piece within 48 blocks of the doctor's job site gets
  Regeneration II (`wardRegenAmplifier`) for 5 s.
- **Splash.** Once every `splashCooldownTicks` (1200), a doctor throws a Healing splash potion at the most hurt player
  or villager within 8 blocks that it can see. Creative players don't count.
- **Paid heal.** Sneak and use a doctor while holding `healCostEmeralds` (2) emeralds for a full heal. It also clears
  poison, wither and hunger and adds 10 s of Regeneration I. Normal use opens the trades as usual.

### Firefighter (a leatherworker with its job site in the fire station)

Every fire block that appears inside a City's bounds goes on the fire list. Every 10 ticks a firefighter picks the
nearest fire within `responseRange` (128) of its station and walks to it. Within `extinguishRadius + 1.5` blocks it
puts out one fire within 3 blocks of the target every `ticksPerFire` (10), with an extinguish sound and splash and
cloud particles. A fire it hasn't reached after 30 s, within 16 blocks, it douses from where it is. Firefighters
answer street-crime arson too.

### The bank (`safe_deposit`, `bank/BankAccounts`)

- **One account per player.** It is stored in the Overworld (`projecthero_bank`). Every Safe Deposit opens the same
  account, so the block itself holds nothing. Breaking it, or a repair rebuilding it, can never lose or duplicate
  anyone's emeralds.
- **The vault.** 27 slots. Only emeralds and emerald blocks fit, through slot clicks and shift-clicks alike. The block
  has no block entity, so hoppers can't reach it.
- **The screen.** The 3-row chest frame. The title bar shows the vault's emerald value and the interest earned out of
  the cap: "195 em  +9/64".
- **Interest.** `interestPercentPerDay` (1%) of the emerald value per in-game day. It is worked out when the owner next
  opens a vault, day by day, so it compounds. Fractions carry over. The whole emeralds go into the vault; if there is
  no room, they wait in the books. Interest stops at `interestCapEmeralds` (64) emeralds per account, ever.
- **Heist hook.** `BankAccounts.addListener` sees every vault opening (player, block, account).
  `takeForHeist(player, maxValue)` removes emeralds from an account, emeralds first and then blocks. A future
  bank-heist event can use both. Nothing calls them yet.
- **Recipe.** Eight iron ingots around an emerald block.

### The Daily Bulletin (`daily_bulletin`)

Librarians whose job site is in the Daily Bulletin building always sell it, for `priceEmeralds` (1). It is an extra
trade, added every 10 s if missing. Master cops sell it too.

Reading it opens the vanilla book screen. The server fills `WRITTEN_BOOK_CONTENT` and sends `ClientboundOpenBookPacket`.
The paper is reprinted every time it is opened, and has two kinds of page:

- **Page 1:** the "THE DAILY BULLETIN" masthead, "Day N edition", and a count of the stories.
- **Then:** three stories a page, nearest first, each with "~190 m E" directions from where it was read. A story is
  one of these:
  - every running crime ("CRIME: Arson at Hollowgate")
  - every running world event from `EventManager` ("ALERT: ...")
  - the nearest vanilla raid
  
  Only those within `reportRange` (1024) are listed.

The Precinct Desk reads out the same reports in chat.

### Commands (op)

| Command | What it does |
|---|---|
| `/projecthero city status` | Shows the City you stand in: damage left by kind, renovated cells, builders alive and at work (where, on what), repairs finished. |
| `/projecthero city repair` | Sends every free builder now, ignoring the delay and the time of day. With no builder, it fills in on its own. |
| `/projecthero city sweep` | Diffs your chunk against the blueprint now. |
| `/projecthero city optout <radius>` / `reset <radius>` | Marks or clears renovated cells around you. |

Gamerule `projectheroCityRepair` (default true) turns repairs, and damage recording, off.

### Config: `config/projecthero_city.json` (`CityConfig`, VersionedConfig v2)

| Section | Keys (defaults) |
|---|---|
| `repair` (the server's) | `enabled` true, `repairDelayTicks` 600, `ticksPerBlock` 10, `groundBlocksPerSwing` 3, `builders` 0 (by size), `hireDelayTicks` 24000, `hireDelayDamagedTicks` 2400, `reliefBuilders` true, `reliefEveryTicks` 100, `roundTheClockBlocks` 40, `reachTimeoutTicks` 1200, `selfRepairAfterTicks` 24000, `selfRepairTicksPerBlock` 40, `noDropTicks` 24000, `renovationWindowTicks` 2400, `sweepIntervalTicks` 40, `sweepChunkEveryTicks` 48000, `repairInsideSpawnProtection` false, `workHoursOnly` true. v2 (v0.18.11) moves the old default wait (12000) to 600 and a `workersPerCity` the server changed to `builders`; `blocksPerTrip` is gone |
| `cops` | `maxHealth` 40, `armor` 8, `attackDamage` 6, `attackCooldownTicks` 20, `attackReach` 2.4, `monsterRange` 12, `patrolRadius` 32, `crimeResponseRange` 64, `crimeEngageDelaySeconds` 20, `crookDamageMultiplier` 0.5, `fleeHealthFraction` 0.25, `regenPerSecond` 0.5 |
| `doctor` | `splashRange` 8, `splashCooldownTicks` 1200, `wardRegenAmplifier` 1, `healCostEmeralds` 2 |
| `firefighter` | `extinguishRadius` 3, `ticksPerFire` 10, `responseRange` 128 |
| `bank` (the server's) | `interestEnabled` true, `interestPercentPerDay` 1.0, `interestCapEmeralds` 64 |
| `bulletin` | `reportRange` 1024, `priceEmeralds` 1 |

### Shared-file touches

- `ProjectHeroMod`: `CityConfig.load()` and `City.initialize()`.
- `ProjectHeroCommand`: the `city` subtree.
- `ServerStateReset`: `City.clearSessionState()`.
- Crime: `Crimes.addListener` / `CrimeListener`, and `CrimeEvent.onTick` fires it once a crime has begun.
- `HeroPackGuide`: chapter `CH_CITY = 37`, "City Services", in the World section. The power chapters now start at 38,
  so `HeroPackGameTests` expects 38 framing chapters.
- Mixin lists, lang, `#minecraft:acquirable_job_site`, `mineable/pickaxe` (vault) and `mineable/axe` (desk and bench).

### Tests: `CityV0162GameTests`

Every test builds its own City. It places blocks, captures them into a template with `fillFromWorld`, wraps it in a real
`PoolElementStructurePiece`, and registers it with `CityLocator.register`.

| Test | Batch | Checks |
|---|---|---|
| `cityConfigDefaults` | default | Defaults, the stamp, and that the server's switch survives a load. |
| `cityBlueprintResolvesPlacedPieces` | default | A piece placed with each of the four rotations matches the blueprint block for block, rotated stairs and chest included. |
| `cityRepairWorkerRebuildsButNeverOverwrites` | `city_repair` | Broken and burnt slots are queued. A player's block opts its cell out. A Repair Worker rebuilds the queued slots and leaves the player's block alone. Rebuilt blocks drop nothing. The worker gets its AI back. |
| `cityRepairClimbsScaffoldingForHighBlocks` | `city_repair` | The top of a 9-high pillar is rebuilt from a scaffold, and no scaffolding is left afterwards. |
| `cityDepotHiresAWorker` | `city_repair` | A free Repair Bench gets a new Repair Worker with that job site. A bench takes one worker. |
| `cityCopClaimsThePrecinctDesk` | `city_cop` | An unemployed villager claims the desk and becomes a 40-health City Cop. |
| `cityCopFightsZombiesNotPlayers` | `city_cop` | The cop hits a zombie and never targets or hits a survival player, until that player hits it. |
| `cityVaultDepositWithdrawAndInterest` | default | 100 emeralds pay 1, then 2 over two days; the 64 cap holds; dirt is refused; shift-click withdraws and deposits; the block opens the menu. |
| `cityDoctorHeals` | default | A cleric in the hospital is a doctor, and a hurt villager in the ward gets Regeneration and heals. |
| `cityFirefighterPutsOutFires` | default | A leatherworker in the fire station puts out a netherrack fire. |
| `cityBulletinListsActiveCrime` | `city_bulletin` | A running arson is listed with its distance and direction. Reading the item fills in its pages. A newspaper-office librarian sells it. |

`CityRepairV01811GameTests` (one batch each) checks the v0.18.11 crew block for block: a deep crater under a road, a hole
under a house, a hole with water and lava, a hillside with a natural hollow, a builder killed halfway, a save and reload
halfway, what a player dug or built, and an old hole in a bent street. Every one also checks the order on every tick.
Film: `scratchpad/CityRepairFilmHarness.v01811.java.txt` (a real City; second flag line `big` measures a huge attack).

### Gotchas

- **A villager's brain is built for its profession.** After `setVillagerData(...setProfession(x))`, call
  `refreshBrain(level)`. If you don't, `ValidateNearbyPoi` still checks against the old profession's job site and
  erases `JOB_SITE` every tick. Vanilla's `AssignProfessionFromJobSite` does the same.
- **The gametest mock player always counts as creative** (`isCreative()` is overridden). The cop test builds a real
  survival `ServerPlayer` on an embedded connection.
- **A template is no blueprint** for terrain-matching pieces and multi-palette templates. Hence the null expectations;
  bent streets are recognised by their column (`CityBlueprint.bentRow`).

### Not done yet

- The 6-tick "ghost block" scale-in, the "build mode" for the construction site, and claim-mod protection. Only
  vanilla spawn protection is respected.
- The Doctor "injured villagers walk to the hospital" behaviour.
- The bank heist itself (only the hook exists).

---

## Part C: the 600-block City (v0.18.11, City v2 part 2)

Design: `docs/CITY_V2_DESIGN.md`. Code: `com.projecthero.mod.city.big`. The Cities above (parts A and B) are untouched: a
world that has one keeps it, with all its systems; only new land gets big ones.

### Switches and settings

* `BigCities.READY` turns the feature on for players; `-Dprojecthero.bigcity=true` forces it for tests.
* `config/projecthero_city.json`, section `bigCity`: `enabled`, `sizeBlocks` (600; 300 to 1200), `spacingBlocks` (3200),
  `villagers` (250 for a 600-block City; others get their share by area).

### Ids

| What | Id |
|---|---|
| Structure, type, piece | `projecthero:big_city`, `projecthero:big_city`, `projecthero:big_city_chunk` |
| Structure set / placement types | `projecthero:big_city` / `projecthero:big_city` and `projecthero:old_city` |
| Tags | `#projecthero:city` and `#projecthero:on_city_maps` hold both kinds, so City Maps and `/locate` find either |
| `/place structure projecthero:big_city` | builds one here, spread over ticks (35 ms per tick) |

### Why it is not a jigsaw

A structure start can only be referenced from 8 chunks away, so no jigsaw reaches 300 blocks. Instead the whole City is
**planned at once from the seed** (`CityPlanner` -> `CityPlan`) and every chunk of the footprint carries its own small
structure start with one piece that **paints only its own 16 x 16** (`CityPainter` -> `ChunkCanvas` -> `CityWriter`).
Painting reads the plan and nothing from the world but the natural heights at the outer edge (saved in the piece), so
the order in which chunks generate can never matter and nothing is cut off at a chunk edge.

### Choosing a site (`CitySites`, `SiteFinder`)

The map is cut into cells of `spacingBlocks`; each has at most one City. The first question about a cell decides it for
good and writes it to `<dimension>/data/projecthero_big_cities/` (with the plan once it is laid out), so a later version
or another config never moves a City. Ground heights come from the noise router's depth, about 300 times faster than a
real height lookup. A site with any chunk that is already explored is turned down.

### The plan

3 x 3 districts at 600 blocks (`n` grows with the size), each on one level, split by 16-wide green steps the streets run
down. Avenues (15 wide) run through the middle of every row and column; streets, alleys and footpaths divide the
districts into lots; a 44-wide ring of farms runs into the wild land. Coordinates `(u, v)` are blocks from the centre.
`CityPlan` answers for any position without loading anything: `districtAt`, `groundAt`, `surfaceAt`, `lotAt`, `roadAt`,
`water`.

### Buildings

`Buildings` lists the types (size, floors, districts); `Architect` draws one (`Homes`, `Towers`, `Civic`, `Works`,
`Greens`; toolbox `Kit` -> `Draft` -> `Rooms`), and `Templates` brings in part A's buildings as `old/<name>`. A building
is a `Model` in its own coordinates, front at the highest z, `y = 0` the ground. `Models` keeps drawn ones.

* `Draft.brighten()` floods the building with light and hangs a lamp wherever something could spawn in the dark.
* `Draft.reach()` walks it from its doors and takes out any bed, workplace or villager spot nobody can get to.
* **Marks** (`Model.Mark`): `VILLAGER`, `DOOR`, `CITY_TABLE` (City Hall) and `CRIME_BOARD` (Police HQ) for part 4,
  `BASE_WAREHOUSE / BASEMENT / PENTHOUSE / LAB / SEWER / METRO` for hidden bases.

### Streets as data (`StreetNet`)

`StreetNet.of(plan)` is a graph of nodes and links (`WALK, CROSSING, BRIDGE, DOOR, STAIRS, SEWER, METRO`) with
`nearest(pos)`, `doors(lot)` and `route(from, to)`. It is worked out on a worker thread; `of` returns null until then.

### Below ground (`Underground`)

Sewers under every avenue (walkway 12 below the street), reached by manholes; side chambers. Two metro lines cross under
the middle, 28 and 37 below the lowest district, one station per district on the middle row and column. Trains: see The metro.

### What stays out (`BigCityGuard` and the `BigCity*Mixin`s)

No other surface structure within 7 chunks, no trees, ponds or cave features inside, no herds at generation.
`BigCityBreedMixin` stops villagers from having children once a City is full (it has about seven beds per villager).

### Repair

`BigCityLayout` implements `CityLayout` (what belongs at a position: building, road or ground) by painting the chunk again.

### Tests

`BigCityGameTests` (same seed same City, chunks independent of order, doors on the street net, marks, old spread
unchanged). In-game harness: `scratchpad/v01811/bigcity/`.

### The people (`Citizens`, City v2 part 3)

Everybody in a 600-block City has a name, a bed, usually a workplace, and a day of their own.

- **`CityPlaces`** reads homes, workplaces and places to go out to from the plan and its models (worked out once, off the
  server thread). `jobs` is in the order it should be filled: police, builders, hospital, fire station, then a mix.
- **`Citizens`** (SavedData `projecthero_citizens`, one per level) holds one `Town` per City with about 500 `Citizen` records (`bigCity.villagers`).
  They are made the first time a player comes within 200 blocks of the City. The villagers put down with the blocks are
  not placed any more (`CityWriter`); any that carry `projecthero_city_founder` are swapped for records.
- **Record or villager.** within about 128 blocks of a player (less with a short simulation distance) a citizen is a real
  villager. Beyond about 160 they are a record again, and where they are follows from the clock (`DayPlan.whereAt`).
  Repair Workers stay villagers wherever the City is loaded, because repairs look for builders among the villagers.
- **Never twice.** The entity carries the tag `projecthero_citizen:<city>:<number>:<serial>`; the serial goes up each time
  somebody appears. An entity loaded from an old chunk with a smaller serial, or whose citizen is a record, is discarded.
- **`DayPlan`**: home, walk to work by about 1700-2200, lunch near work with the people from the same building, work until
  about 9000, shops and parks, home by about 13000. Children go to school. Routes come from `StreetNet`.
  Two in five work the morning, two the late afternoon (both are off around midday, when the avenues are fullest), the rest (and all police and builders) the whole day with an errand and
  a staggered lunch. The free half of the day is a chain of outings (`DayPlan.free`), every other one a **stroll**
  (`Doing.STROLL`, `Outing.AVENUE`) up and down 36 blocks of avenue pavement, three in four of those right at the middle crossing.
- **`Indoors`** searches each building model from its doors over floors, stairs and slabs. Only beds, workplaces and outings
  that can be reached from the street are handed out (police and builders are placed anyway). A way through a building has a
  point about every four cells, **never in a doorway**: nobody can be sent into a closed door, only past it. Routes drop
  the street network's door points for the same reason.
- **Fuller streets.** `StreetNet` makes avenues cheaper than side streets (`AVENUE`), and `CityPlaces.quiet` prefers homes
  and jobs near the middle. `Citizens.lane` spreads people one block to either side so they do not walk in single file.
- **`Citizens.steer`** runs after the villager's brain (`CityVillagers`) and only sets walk targets, point by point. It
  leaves them alone while they trade, panic, sleep at home, fight, put out fires, repair, or are a crime's victim.
  Somebody stuck for 8 seconds is put at the next point once no player can see them.
- **Filling up again.** Deaths leave a gap. Every in-game hour a City below its number may get a child (born at home) or a
  newcomer by train, more often the safer the City (`Town.safety`: deaths and crimes lower it, time brings it back).
- **Speed.** `CityPoiSearchMixin`, `CityJobScanMixin`: citizens look for free beds, workplaces and bells two seconds a minute instead of all the time.
  `Citizens.thinks`: beyond 24 blocks from every player their brain works every 2nd tick, beyond 56 every 3rd (not cops, builders,
  anybody hurt, trading or frightened). `CityPassingMixin`: two who meet in a narrow place let each other through.
- Switch: `bigCity.villagerLives` (on). The older 240-block Cities keep ordinary villagers.

### The City Table and the Crime Board (City v2 part 4)

- **Blocks** (`CityFurnitureBlock`): `city_table` (2 x 2) and `crime_board` (5 x 3 on a wall). Each block has `facing` and a `part`
  number, stands on its own (a blast can take one, a builder puts it back) and opens the screen. Breaking one by hand
  takes all of it; only part 0 drops the item. They are part of the models of City Hall and Police HQ (`Kit.furniture`),
  so in a City that was generated before, the builders add them like any other missing block.
  Assets come from `scratchpad/v01811/bigcity/office_assets.js`.
- **`CityOffice`** (server): who has which screen open; sends everything afresh each second and at once after a payment.
  Checks payments (screen open, within 10 blocks, enough emeralds). In a City without a `CityPlan` (the 240-block ones) the
  table shows repairs, crimes and reputation and says the rest is not kept there.
- **`CityLedger`** (SavedData `projecthero_city_ledger`): per City and day crimes stopped / succeeded, births, newcomers, deaths;
  reputation per player (0-1000; ranks at 150, 400, 750, 1000), wanted crooks, projects paid for. The screens show nothing
  that is not in here, in `Citizens` or in `CityRepair.stats`.
- **Projects** (`CityOffice.pay`): two police officers for 64 emeralds, up to 8 (`Citizen.officer`: no desk, on the avenues all day,
  replaced when they die, City's full number +2); street lights in the next district for 40 (`CityLights`: real lamps between the
  old ones, put up again hourly, three in five night crimes there called off); a bigger hospital for 128 (half of the citizens
  who are killed come back the next day).
- **Safety** settles at 75% plus 3% per hired officer. Deaths -8, crimes -1 (and -4 if they succeed), a stopped crime +2.
- **Reputation**: 20 for helping to stop a crime, 30 for the one who did most, 25 for a wanted crook, a quarter of what a
  project cost; -50 for killing a villager. Part 5 (trades, jobs) builds on it.
- **Wanted**: a crook who got away gets a name and a reward (at most three posters). Two in three later crimes in that City
  have one of them in it, with their name over their head; whoever catches them is paid. Getting away again raises it.
- **The map** (`CityMap`): the plan painted from above once, on a worker thread, and sent once per player and City.
- **Names**: `CityOffice.nameAt` for the City (crimes there use it too), `StreetNames.at` for "Main Street 14".
- **Client** (`client/city`): `CityOfficeScreen` draws a sheet in units of its own at the largest whole pixel size that fits,
  whatever the GUI scale; `text` shrinks and then shortens a line that is too wide.
- Hidden base clues say "Nothing yet." until part 6.

### Jobs for players (City v2 part 5, `city/jobs`)

The Job Board (`job_board`, 3 x 2, `CityFurnitureBlock.Jobs`) hangs on the ground floor of City Hall and can be crafted. `Civic.jobBoard` places it as the last step, on free cells and without the building's random numbers, so in a City that stands already the builders simply put it up (missing block = damage) and nothing else moves.

- `CityJob`: the seven jobs, ranks at 0 / 5 / 15 / 35 / 70 finished tasks, pay x1 / 1.25 / 1.5 / 1.75 / 2. Detective needs 150 reputation in that City, bounty hunter any power.
- `CityJobs`: shifts, pay, the board, saving. `CAREER` is a persistent player attachment (tasks by job, kept through death, one career for all Cities). A shift on the way out is saved in `city_shift` and goes on at the next login; its task is not saved, a new one is given.
- `Shift` holds one `Task` (`Tasks`: Patrol, Call, Fire, Rebuild, Pothole, Delivery, Patients, Case, Bounty). A task picks its place from the plan (`CityStreets.pavement` / `door`), sets its scene up when the player is within 40 blocks, and takes everything out again in `clear` (done, lost, shift over, logout, server stopping).
- `CityStreets` answers for the 600-block City from its plan and for v0.16.2's City from what is loaded. Nothing in here asks for the overworld.
- Fires burn only on spots `ArsonCrime.safeFireSpot` allows and are lit and doused with the damage tracker switched off. Potholes are real damage on the City's list: if nobody comes, the builders lay them.
- The trowel puts blocks back through `CityHandRepair`, which uses the builders' own list, order and checks (`CityRepair.validate` / `place`); the repair code itself is unchanged.
- Patients are real citizens: `CityJobs.held` stops their brain and their day (`Citizens.busy` / `thinks`) and all damage until they are let go.
- Crooks of a case or bounty carry the tag `projecthero_city_job_mob` and vanish with the task (or when loaded without one). If the Crime Board has a poster, the target is somebody from it, and `CityOffice.bringIn` pays that bounty too. Beaten or cuffed both count.
- `JobItems`: the work tools and the gear of ranks 2 to 5 (first one free on promotion, more at the board for emeralds). Every three tasks of a shift add one crate of goods and 5 reputation at its end.
- Screens: `JobBoardScreen` (on `CityOfficeScreen`), `CityShiftHud` (the box on the left and the signs in the street, both only for the player at work).
- Config, section `jobs`: `enabled`, `shiftMinutes` (10), `payMultiplier` (1), `reputationTrades`.

### The City's own trades (City v2 part 5, `CityProfessions`)

Fourteen professions: mayor, detective, banker, chef, mechanic, engineer, scientist, jeweller, tailor, courier, paramedic, dock_worker, reporter, shopkeeper. Nobody takes one up by themselves (`acquirableJobSite` never matches); `CityPlaces.cityTrades` gives them out by the building a vanilla workplace stands in, after the filling order is decided, so nobody's workplace changes. The first two clerics of a hospital stay doctors, the first two librarians of the newspaper keep selling the Bulletin, firefighters, cops and builders stay. In an older save a citizen changes over when seen, unless somebody has traded with them.

The trade tables are filled in at `SERVER_STARTING`, when every item is registered. `CityVillagerTradesMixin` calls `opened` / `closed`: 0 / 5 / 10 / 15 / 25% off by reputation rank for every villager in a City, and "specials" by rank, added to the offers only while the trade is open, with today's sales kept on the villager.

Textures, models, loot and recipes come from `scratchpad/v01811/bigcity/job_assets.js`. Tests: `CityJobsGameTests`, `BigCityGameTests.everyCityHasJobs`.

### Hidden bases (City v2 part 6, `city/lair`)

- **`Lairs`** (SavedData per level, `projecthero_city_lairs`): at most `bases.perCity` in a City, opened only while a player is in it. States: digging, open, beaten (a day), closing.
- **`LairKind`**: warehouse, cellar, sewer, metro, lab, penthouse; each with a look and a boss. **`LairDesign`** draws the rooms on a `Kit` with named places (`boss`, `guard`, `cell`, `vault`, `plate`, `beam`, `hatch`...). All but the penthouse are a 25 x 21 hall below with straight stairs up to a piece of floor or wall that opens.
- **`big/LairPlaces`** finds the place: only plain ground (no City pipe, tunnel or cellar, no block entity), no cell a player built (`isByHand`, `isOptedOut`), the entrance undamaged.
- **`Lair`** remembers every block it replaces (palette + int array) and puts it back 1500 a tick. A block that is neither the base's nor the old one stays. Container contents come out at the entrance. Players inside are moved to the door.
- While a base stands, `BigCityLayout.at/forEach` say "not the City's" for its cells (`Lairs.covers`), so builders leave it alone.
- The crew exists only while somebody is near. Guards that were beaten stay beaten; the boss heals. Entities with the tag `projecthero_lair` that belong to nobody are removed on load.
- **Clues**: lights and strangers (once each), a caught crook (`talkChance`), a detective's case, a map. Three give the address. `big/CityOffice.board` sends them as `Bases`.
- **`LairBoss`**: one entity type, four kinds (by skin). Moves 1 to 4 in the order of the class comment; every big one shows where it lands. Shared `BossThreat`.
- A base older than a day: crimes near it come twice as often (`badCorner`), and the City's resting safety sinks (`fear`, up to `fearEach` each after four days).
- Ops: `/projecthero city base list | create [kind] | reveal | beat | close`.
- Tests: `LairGameTests` (every hall can be walked, a base leaves nothing behind, the bosses use the threat table, clues). In the running game: `scratchpad/v01811/bigcity/LairHarness.java.txt`.

### Supervillain attacks (City v2 part 7, `city/attack`)

- **`CityAttacks`** (SavedData per level, `projecthero_city_attacks`): when the next one comes, per City (or bell of an old one). First after 3 to 5 days, then every 7 to 10. The clock only runs while somebody is in the City. Off with `trigger.cityAttacks`, on Peaceful, and with the game rule `projectheroCrimes`.
- Order: warning (`warningTicks`, 5 minutes: banner, chat, Crime Board), waiting for somebody to come near (`waitTicks`, then they come to the player), `CityAttack`.
- **`CityAttack`** (event `city_attack`): ARRIVAL, PLAN, SHOWDOWN, then BEATEN or LEAVING. The plan is up to three `AttackGoal`s out of BANK, HOSTAGES, BOMBS, RAMPAGE, by the villain's taste and what there is near by.
- **`VillainKind`**: Crypt Lord, Overload, Cinder Queen, Landslide; each with an army. **`CityVillain`**: one entity type, shared `BossThreat`, moves 1 to 3 each, SMASH on a building, LEAP (Landslide). They can't fall below `planFloor` until the plan is over. Damage they take grows with `weakness()`, the steps that were stopped.
- Blocks break only through `CityBlast` (the City's own, never a player's), at most `mostBlocks` in one attack. The builders do the rest.
- **People**: `Citizens.shelter / calm / celebrate` are drills that replace a citizen's day. Shelters are `CityPlaces.Outing.SHELTER` (metro stations), else home. The spots lie down in the corridor to the trains; `Underground.wayDown` gives the stair landings, `Citizens.wayFrom` leads people down and up by them. More than about nine in one place go "further down the platform": they are taken out of the world and come up again there afterwards, a few at a time. In an old City the villagers get the raid's hiding.
- Hostages are real citizens (`Citizens.snatch`). Taken away: into a cell of a hidden base, or missing for some days.
- While one runs or is announced, no street crime starts by itself in that City. After a lost one `shaken` halves the wait between crimes for `shakenDays`.
- Saved while running: an attack doesn't go on after a restart. It is called off without a loser and a new one comes later; whoever carries the tag `projecthero_city_attack` without belonging to anybody is removed on load.
- Ops: `/projecthero city attack ...` (start a villain, warn, stop, status).
- Client: `CityAlertHud` (banner), `CrimeBoardScreen` (first card), sound `city.siren` (made with ffmpeg, no recording).
- Tests: `CityAttackGameTests`. In the running game: `scratchpad/v01811/bigcity/AttackHarness.java.txt` (`attack:<villain>:test|film|lose`, `attackwarn`, `attackbase`).

### Which look a City has, and bringing older ones up to date (`CityLook`, `CityRenewal`, 2026-12-31)

- Every chunk of a big City remembers the `CityLook` it was drawn with (`BigCityPiece` "Look": 0 before, 1 `DOORS`, 2 `TRAINS`,
  3 `CARS`). **Anything that changes the drawing from now on needs a new number**, asks `CityLook.since(...)` and keeps the old
  way as it was, or builders and the renewal get it wrong.
- When a chunk with an older look loads, both drawings are compared in the background. Only cells that differ change, and only
  where the old drawing's own block still stands and no player built or dug (`CitySavedData.isByHand`). Chunks under a hidden base wait.
- 240-block Cities: `CityDoorFixes` does the same for the four templates that changed (`data/projecthero/city/door_fixes.txt`) and
  for their vehicles of blocks (`TemplateCars`), once per chunk (attachment `city_door_fixes`).

### Doors (`DoorCheck`)

Walks through every building like a player: two blocks high through every door, from the street to every villager's place, up all
stairs. `CityDoorGameTests` runs it over all old templates and every lot of planned Cities. A new building type has to pass it.

### The metro (`city/metro`, `MetroStations`)

- `MetroStations.of(plan)`: every station with name, line, stop, entrance and platform, for maps and guidance.
- `MetroSchedule`: where a train is follows from the game time alone, so both sides agree and nothing is saved. Two trains a line,
  one on each track. An entity exists only while a player is within 112 blocks of it (26 up or down) or aboard. No chunk is kept loaded.
- Riders are passengers who may walk: the rider's own game moves them (`MetroPayloads.Walk`), the server checks and passes it on.
  Whoever leaves the game in a train is put on the nearest platform; after a crash that happens at the next join (`RIDING`).
- A train waits if the next land isn't loaded, and while a robbery is on (`Metro.hold`, used by the train heist).
- Trains pass through what players built in the tunnel, and break minecarts on their track.

### Cars (`city/cars`)

- `CityCarEntity` is a `Mob` without a mind, so that every power that lifts, holds or throws living things can do that with a car.
  2.2 wide, 60 health: keep below the limits in `HulkGrab`, `AbilityHelpers.isValidGrabTarget` and the Hulkbuster's hurl.
- The driver's game moves it (`travel`). Speed, turning and seats are in `CarKind`. Damage goes to `wear`, not health; 1 is a wreck,
  gone after 75 seconds.
- Flying faster than 0.55 a tick without a driver it is *flung*: it hits whoever is in the way and takes damage where it lands.
- `CarPark` (saved per world) knows every parking place. An empty one gets a car after 8 minutes, if its land is awake, nobody looks
  and there is room. Cars left in a City are towed after 10 minutes with nobody within 64 blocks; outside a City they stay.
- A resting car doesn't tick (`asleep`). The getaway car uses the same models (`CarModel`).

### Drawings and other places (v0.18.11)

- `Drawings`: a chunk of a big City is drawn on its own low-priority thread as soon as it loads, and kept in a small form
  (about 13 KB) until it unloads, plus the last 48. `BigCityLayout.at` / `forEach` read only that. A question that comes
  before a chunk's turn draws it on the asking thread.
- `BigCityGuard`: no structure of any step starts within 8 chunks of a big City, except the deep steps (strongholds,
  underground decoration, ores) and deep places such as ancient cities and trial chambers.
- Repair Benches: 12 per City (five in each of `depot_west` and `depot_east`, two in the old maintenance depot).
- `BigCityOreMixin`: no pocket of ore, gravel, dirt or stone varieties above `Underground.lowest - 18` in or beside a big
  City's chunks. Without it coal turned up in the pavement, and which chunk came first decided where.
- Builders are counted once their chunk has been loaded: a player who has not been near `depot_west` or `depot_east` sees
  fewer than 12 in `CityRepair.stats`. Each depot starts with one Repair Worker per bench, 12 in all
  (`CityPlan.benches`, `CityWriter.people`). The City hires one every 20 minutes while the count is short.

### Checked in the running game (2026-12-26, seed 1)

Harness: `scratchpad/v01811/bigcity` (`client.sh`, `pack.sh` for the finished jar with the modpack's mods, `cmp.js`).

- All 1,444 chunks from the middle outwards and in random order: 18,772 sections identical.
- 6,366,294 planned blocks: only frozen water and snow on top differ from the plan.
- Blast into a street and a shop: 1,358 blocks broken, all back within five minutes.
- An old City, half of it generated before the big ones were switched on: same bounds, same 431 pieces, 11 to 16 of 5,776
  sections differ from an ordinary run. Two ordinary runs differ in 11, in the same chunks: that is the game's own randomness.
- Server cost without a window (`CityProfileGameTests.java.txt`, `prof.sh`; middle 17 x 17 chunks awake, 4 processor cores, low
  priority): 94 villagers cost about 9 ms a tick, 0.09 ms each. A third of that is looking for a bed or a job. After five
  minutes 40 of the 94 had no bed and 38 no job, though the City has far more of both: part 3 (homes and jobs) should give them out.
- Speed with the modpack's mods, one normal build slot, other builds running beside both (2026-12-27, server ms a tick after a
  minute there, slowest twentieth in brackets): new City street 13.9 (31.8), over the City 9.8 (18.9), roof height 8.4 (13.2),
  wild 7.7 (9.7). The 240-block City: 16.0 (25.5), 11.5 (15.1), 13.7 (31.9), wild 7.5 (9.5). The first seconds in new land
  are slower in both (27 and 45 in the street), because the land is being made. The 44 ms seen once at roof height did not come back.
- `BigCityPlacer.chunk` loads the land around first: a scarecrow's pumpkin at a chunk's edge looks for a snow golem beside it
  and brought the server down when that land was not loaded (`/place` only, never natural Cities).
