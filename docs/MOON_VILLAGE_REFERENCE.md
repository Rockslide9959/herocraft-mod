# Moon villages, the Moonfolk and the Elder's quest (v0.18.2)

Player view: a glowing crack in the Moon's ground leads down past a sheet of air (the veil) into a big lived-in cave.
The Moonfolk trade for Helium-3 crystals. Nine trades earn the Elder's trust; three finds earn the Bone Horn and a compass
to the nearest Maw; the horn, blown at the Maw's bottom, wakes the thing below.

## Code

| Where | What |
|---|---|
| `space/village/MoonVillageStructure` | Where one may stand: slope, distance to any Maw (`MAW_CLEAR + 100`), the fixed depths |
| `space/village/VillageBuilder` | Builds one whole village from a seed into a `VillageVolume` (128x128, null = untouched ground) |
| `space/village/MoonVillagePiece` | Copies the volume into the world chunk by chunk (about 250 ms per village, last 3 cached) |
| `space/village/VillagePlan` | Where people work, sit, sleep and stroll, and who lives there. Kept by the heart block |
| `space/village/VillageHeartBlock(Entity)` | The Hearth: spawns the people, replaces a lost one after 24,000 ticks |
| `space/village/MoonVillages` | `at`, `hasAir` (oxygen and spawn checks), `bossBeaten` |
| `space/moonfolk/MoonfolkEntity` | The people: work, sit, sleep, stroll, cheer; grudges for 1,200 ticks after being hit |
| `space/moonfolk/MoonfolkTrades` | Offers, stock per player (12,000 tick restock), 30% hero discount |
| `space/moonfolk/MoonfolkQuest` | The per-player `State` attachment, hand-over, compass, party, tracker |
| `space/moonfolk/MoonMaw` | `nearest` (pure maths, loads no chunks), `bottom`, **`onHorn`** |
| `client/space/village/*` | Renderer (poses, blinking), Elder screen, tracker HUD |

## Hooks for the boss

- `MoonMaw.onHorn(level, pos, player)` runs once per horn blown at a Maw's bottom. It wakes the Eclipse Toad (`EclipseToads.hornBlown`, docs/SPACE_REFERENCE.md).
- `MoonVillages.bossBeaten(players)`: `EclipseToads.reward` calls it for each fighter. Lower prices for good, and a party in their next village.

## Village layout

Three cave shapes (HALL, RIFT, TWIN), mirrored either way, with a random entrance side. Always there: crack, spiral ledge in the
well, look-out, two wall roads with homes, one or two rope bridges, pool, Hearth, smithy, Elder's hall, mushroom farm, mine, huts, stalls.
Walking heights are in half blocks: `v.reach(from, 1)` is a walk without jumping, `2` allows one-block steps (ordinary jumps, and the Moonfolk's step height).
Every place must be reachable with 2; most villages can be walked from crack to pool with 1.

## Rules

- The quest belongs to the player, not the village. Nobody else's progress touches it, and any Elder carries on where the last one left off.
- Hit -2 trust, kill -5. Once the horn is earned trust can't lock you out. A lost horn or compass is given again for free.
- Moonsteel is diamond level. It must stay below Star Alloy and Vibranium.
- v0.18.5: the village chests (`MoonVillagePiece.LOOT`, `chests/space/moon_village`) roll once per squad (`space/loot/SquadLoot`, see
  `SPACE_REFERENCE.md`, "Replayable for every team").

## Assets

`scratchpad/v0182/moon_village_{paint,skins,data,lang,sounds}.js` make every texture, skin, model, data file, text and sound.
The test harness is `scratchpad/MoonVillageHarness.v0182.java.txt` (modes `tour`, `quest`, `walk`), installed with `scratchpad/v0182/moon_village_harness.js`.
