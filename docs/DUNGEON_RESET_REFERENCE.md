# Dungeon resets (v0.18.7)

Package `com.projecthero.mod.dungeon`. Approved by the user ("Yes, add resets"): bosses and loot come back after a
while, blocks never regenerate, nobody may be near, loot is per player, puzzles relock.

## What players get

- A dungeon, hideout or site that was looted or fought in comes back: the boss and every guard respawn, Hero Vaults
  and structure loot chests refill, puzzles relock, boss-opened seals and gates close again.
- **When:** the clock starts at the first vault / loot chest / guard kill and **restarts when the boss dies**. After
  `projectheroDungeonResetDays` in-game days (default **3**, `0` = never, max 365) the dungeon is *due*. It resets the
  next time a player is on the way (within `APPROACH` = 96 blocks of the margin) while **nobody** is inside its box or
  within `MARGIN` = 24 blocks of it. So never mid-run, and an empty far-away dungeon is never loaded just to reset it.
- **Hint:** the first time each player walks into a reset dungeon (within 7 in-game days of the reset), they get an
  action-bar line "<name> stirs again..." plus a chat line saying what came back.
- **Guidebook:** Loot & Progression > Dungeon Resets (`projecthero.guide.loot.resets*`).

## How it works (one shared mechanism, no per-dungeon copies)

Every dungeon's structure pieces already build everything, mobs included, in `postProcess`, clipped to the chunk
being generated. A reset **re-runs the dungeon's own `StructureStart` pieces chunk by chunk over a `ResetLevel`** (a
`java.lang.reflect.Proxy` `WorldGenLevel` around the live `ServerLevel`). Methods are matched by signature, not by
name (dev and intermediary names differ). The proxy:

| Builder call | What a reset does |
|---|---|
| `addFreshEntity` / `addFreshEntityWithPassengers` | Added for real, tagged `projecthero.dungeon_mob` |
| `setBlock` of a block in `#projecthero:dungeon_reset` | Placed again only where the cell is now air or water, holds the same block (its block entity is dropped first so solved flags and progress start over), or holds the Hero Vault that a `#projecthero:dungeon_reset_seals` seal turned into (sealed again) |
| `setBlock` of a Hero Vault (vaults placed open at worldgen) | Not replaced; its looted list is cleared |
| any other `setBlock` | Dropped. Walls, floors, water and player builds are never touched |
| `removeBlock` / `destroyBlock` | Dropped |

Plain-block writes into cells that are now empty are kept in `ResetLevel.held`. After the pass, every
`PuzzleLockBlock.Entity` puts back its gate box (`gateMin..gateMax`) from that list. This brings back hideout and
space puzzle wings, whose gates are vanilla blocks.

**Order** (`DungeonReset.Run`):
1. `begin`: discard surviving dungeon mobs in the box +16. `isDungeonMob` = entity type in `#projecthero:dungeon_mobs` /
   `#projecthero:dungeon_bosses`, or a scoreboard tag in `GUARD_TAGS`. Owned pets are never removed.
2. `chunk` for every chunk of the start's box: `piece.postProcess(proxy, …, chunkBox, chunkPos, pivot)`, with a
   `WorldgenRandom` decoration seed per chunk like worldgen.
3. `finish`:
   - Every `HeroVaultBlockEntity` in the box forgets its looters (this covers vaults placed after worldgen, such as the
     prison's).
   - Every squad loot chest forgets its copies.
   - Puzzle gates are restored.
   - The `onReset` hooks run. They make the dungeons' own cleared records forget the dungeon via
     `forgetIn(BoundingBox)`: `AtlantisState`, `LeviathanState`, `SubPenState`, `TempleState`, `VaultDungeonState`,
     `HideoutState` (which also ends that hideout's raid calm).

**Live run** (`DungeonReset.Job`, one at a time per server):
- Region tickets (own `TicketType`, distance 2) go over the box +16.
- It waits until every chunk `isPositionEntityTicking`, so surviving mobs are really loaded before they are removed.
- It runs 4 chunks per tick, then removes the tickets.
- It aborts and retries later if a player walks into the margin while loading, or if loading takes more than 600 ticks.

**State:** `DungeonResetData` (SavedData `projecthero_dungeon_resets`, per dimension). There is one entry per structure
start, keyed `structure@startChunk`, holding: box, clockStart, bossDown, resets, lastReset, and the players hinted
(≤128). The only static is the running `job` (holds a level); `ServerStateReset.clearAll` calls
`DungeonReset.clearStatics()`.

**Which structures:** `#projecthero:resettable_dungeons` = `#locator/tier2` + `tier3` + `tier4`. That covers all 9
0.18.7 dungeons, the Tier 4 places, the Tier 3 hideouts (8 factions + the space ones) and the Tier 2 sites
(`SiteAnnexPiece` guards and Site Vault). Structures whose postProcess places nothing (moon_maw, martian_city,
imperial_arena) are harmless no-ops. Their encounters are run by their own systems (AresArena already respawns
outposts and the Colossus).

**Touches** (`DungeonReset.touch`):
- `HeroVault.open`, both OPENED and ALREADY_LOOTED. The second is what catches old saves' looted vaults.
- `SquadLoot.open` when a new copy is rolled.
- `AFTER_DEATH` of a dungeon mob. A boss (`#dungeon_bosses`) restarts the clock.

`startAt` looks up `StructureManager.getStructureAt` for each structure in the tag.

**Ritual bosses (the Sunken City, v0.18.7 rework):** Charybdis isn't placed by the builder any more. She is summoned
by the ritual in the Maelstrom Heart. A reset still brings the whole encounter back with the shared mechanism: `tide_altar` and
`maelstrom_heart` are in `#projecthero:dungeon_reset`, so broken altars are placed again (lit) and the heart is placed over
itself, which drops its block entity: the ritual starts over DORMANT with progress 0 and no silenced altars, and the builder
calls `setLayout` on the fresh one. The four Abyssal Chanters and the causeway guards are added again (tagged dungeon mobs),
and `begin` removes a living Charybdis (`#dungeon_bosses`) and her chanters. Her hit parts discard themselves once their
owner is gone. Tested in `SunkenCityGameTests.resetRestoresRitual`.

## Per-player loot chests

This reuses the v0.18.5 squad loot system (`space/loot/SquadLoot` and its mixins) instead of a second system.
`SquadLoot.isSquadTable` now claims **every `projecthero:chests/…` table except `chests/finds/…`** (world finds stay
first-come). What the squad system already guaranteed, now for every structure chest:

- the table is taken off vanilla when it is set, so the chest's own inventory stays empty: hoppers, droppers and
  comparators get nothing, and nothing can be hidden in it;
- each squad (a player in no squad counts as a squad of one) gets its own copy; squadmates share theirs; hopping squads
  can't re-roll;
- survival players can't break these chests, and explosions skip them;
- double chests show each player their own halves.

New in 0.18.7:
- A chest whose own inventory already holds items (an old opened chest used as storage) is never converted. A reset
  handing it its table again doesn't add loot either (`SquadLootContainerMixin`).
- `SquadLoot.resetCopies` / `SquadLootData.clearRolls` are called by the reset.
- Old saves: unopened structure chests become per-player when their chunk loads, as space chests did in 0.18.5.
  Chests opened before 0.18.7 have lost their table, so they stay ordinary until the dungeon's first reset gives them
  their table back (if empty).

Hero Vaults were already per player (each player rolls once; the vault remembers who). A reset clears that list.

## Choices made (decided, not asked)

- **3 days** default; the gamerule is in the SPAWNING category; 0 = never.
- The clock starts at the first loot or guard kill, and restarts on the boss kill. So a site with no boss resets 3
  days after it was first looted, and a dungeon resets 3 days after its boss fell.
- The approach ring: a reset needs someone within 96 blocks of the 24-block margin. With nobody around, nothing loads.
- Puzzle and trap blocks that were mined or used up (crumbling floors, broken cores, gates) are put back, because
  "puzzles relock" needs them. Every other block stays as the player left it.
- Squadmates share one chest fill (the existing squad rule); players outside a squad each get their own.
- **One-per-player rewards:**
  - **Torn Contract** (Mephisto, Ghost Riders only): a reset Mephisto gives none to a rider who already carries one.
  - **Boss drops** (Crown of the Deep, Chain of Damnation, Starforce Hammer, etc.) drop again from a respawned boss, so
    each friend can earn theirs and a cleared dungeon is worth returning to.
  - **Hero Vault rolls:** one per player per reset.
  - The **Captain's log pages** come back with the Galleon (chests re-roll and the captain carries his page again).
  - **Hideout raid calm** ends at the reset (the hideout is back).
- Old saves:
  - Dungeons in the dungeons' own cleared records (Atlantis, Leviathan, Sub Pen, Ancient Temple, The Vault, hideouts
    with the boss dead) start their 3-day clock the first time the dimension loads after the update.
  - Stateless ones (Rig, Galleon, Coral Temple, Hell Gate, Prison, Kree, Sky Fortress, sites) join when someone next
    tries a vault there (even an already-looted one) or kills a guard.
- 9 structure names that were missing from en_us.json were added: grimoire_tower, lunar_base, martian_ruins,
  crashed_ship, pirate_outpost, martian_city, imperial_arena, supervillain_prison, sunken_sub_pen. The Locator showed
  raw ids for these before.

## Tests

`DungeonResetGameTests`:
- `clockStepsAWholeDayAtATime`
- `resetsOnlyWhenNobodyIsNear`
- `lootChestsFillPerPlayerAndResetForgetsThem`
- `beatenCoralTempleComesBack`: Priestess once, guardians not doubled, wheels unturned, seal back, a player's block and
  a mined wall untouched
- `solvedHideoutPuzzleRelocks`: lock unsolved, plain gate back, core back, vault sealed

`SpaceReplayGameTests.ordinaryChestsStayVanilla` was updated: Earth structure tables are squad tables now; finds are not.

## Known limits

- A dungeon mob that wandered more than 16 blocks out of the box survives a reset, so there are two of it.
- Builders that read the world while building (footings, height checks) see the current, possibly player-changed
  world. Only mobs and tagged blocks come out of it, so the worst case is a mob placed a little differently.
- A puzzle/trap block a player mined comes back. A player block built **in** a gate cell blocks that gate cell from
  coming back (by design: never overwrite a player's block).
- The filler barrels in Atlantis and the Coral Temple use vanilla tables (`minecraft:chests/underwater_ruin_*`). They stay shared and are not refilled. Every Project Hero table is per player.
