# Planet Viltrum (v0.18.7)

Package `com.projecthero.mod.space.viltrum` (client: `client/space/viltrum`). Lang keys live in their own file,
`assets/projecthero_viltrum/lang/en_us.json`, so this feature never conflicts in the big `en_us.json`.

## The world

| Thing | Where | Notes |
|---|---|---|
| Dimension `projecthero:viltrum` | `data/projecthero/dimension{,_type}/viltrum.json`, biome `worldgen/biome/viltrum.json` | min Y -64, height 384, effects `projecthero:viltrum`, beds work |
| Generator | `ViltrumChunkGenerator` (codec id `projecthero:viltrum`) | fully code-built, seeded from the world seed |
| Terrain | `ViltrumTerrain` (pure) | plains ~77, warped terraced mesas (7-block steps, up to ~44 high), stepped canyons ~42 deep + tributaries, crimson nylium/fungus in canyon floors, hoodoos |
| Gravity | `SpaceDimensions.VILTRUM_GRAVITY = 1.4` via `SpaceGravityMixin` | mayfly/flight powers ignore gravity, so fliers are unaffected |
| Air | `airThinness(VILTRUM) = 0` | breathable |
| Sky / fog | `SpaceClient.renderViltrum`, `SpaceFogMixin` | orange dome by day, red-black at night, dull big sun, a crimson moon; thick orange haze; no clouds or rain |
| Planet in space | `SpaceBodies.VILTRUM` (size 120, at -6400, 610, 4200), texture `SpaceTextures.viltrum` | crimson cube with dark scars and orange poles |
| Border | `/heroborder` works like every planet | |

### Fixed spots (`ViltrumPlan`)

- **Landing yard** at (0, 0), Y 80, flat out to 62 blocks with a ring/cross marking. Arrival from space lands here like other planets.
- **Imperial Arena** centre (0, -360), ground Y 80, raised floor top Y 83. A 7-wide road runs from the yard north to the arena's south gate.
- **Ruined cities**: one chance (75%) per 600x600 cell, radius 74, kept 330+ from the arena and 260+ from the yard.

## Imperial Arena (`ViltrumArenaBuilder`, `ImperialArenaStructure`)

~124 across. Raised round floor (r < 30) with rings, spokes and shroomlights; red-sand pit (30–34); stands rising
outward (35–54); a 28-high wall with arches, crenels and red bands (54–60); buttresses to 62. Gates east, south and
west (9 wide, 11 high). North sector is the throne balcony (Y 98) with a stair throne, gold, carpet, canopy, banners.
The **Challenge Dais** block (`projecthero:challenge_dais`, unbreakable, no item) sits on three steps in the middle (Y 86).

- `/locate structure projecthero:imperial_arena` works (the generator answers for the one fixed chunk), and the tag
  `locator/tier3` includes it.
- The structure is a marker; the generator draws the arena column by column. `ViltrumArenaBuilder.rebuild(level)`
  redraws it in place (only changed blocks) at the start and end of every duel.

### Contract for the Thragg duel (owned by the invasion session)

```java
ViltrumArena.setDuelStarter(ThraggDuelStarter s);           // interface: start(ServerLevel, BlockPos arenaCentre, List<ServerPlayer> fighters)
ViltrumArena.onDuelEnded(ServerLevel, BlockPos, boolean playersWon); // frees the dais, rebuilds the arena
```

- Right-clicking the dais on Viltrum gathers the challenger plus squadmates within 60 blocks and calls the starter.
  No starter: "The throne is empty... for now." A running duel: busy message.
- Replayable for every team. If nobody is within 120 blocks for 60 s, the duel ends itself (safety for a crash or a
  missing `onDuelEnded`). State is cleared in `ServerStateReset`.

## Getting there: the Star Chart

| Item | Use |
|---|---|
| `viltrumite_plating` | crafting material (drops from the invasion, city loot) |
| `coordinate_fragment` | crafting material (invasion drop) |
| `viltrum_star_chart` | 4 fragments + 4 plating around a recovery compass. Right-click: unlocks Viltrum for you **and your squad**, plays the star-map hologram (`ViltrumChartHud`). Not used up; on Viltrum it points to the arena |

- `ViltrumUnlock`: persistent, synced player attachment `viltrum_unlocked` plus squad SavedData (`projecthero_viltrum`),
  so later squadmates get it too (`reconcile` every 5 s). API: `isUnlocked(ServerPlayer)`, `unlock(ServerPlayer)`,
  `known(Player)` (client side), `lock`.
- Rocket menu: Viltrum shows as a dark "?" cube, "Unknown coordinates", not clickable until unlocked. The rocket also
  refuses (pilot check in `RocketEntity.lockedFor`). Flying in without a rocket, the sky pushes you back.
- Admin: `/phviltrum unlock|lock|arena|reset`, `/phspace viltrum`.

## Cities and mobs

- `ViltrumCityBuilder`: 6–10 hollow spires (most broken, with rubble and fallen tops; whole ones get a gold tip),
  roofless ruins, a ringed plaza, four roads, a broken outer wall, red banners and a statue. The tallest spire has a
  loot chest (`chests/space/viltrum_ruins`, squad loot applies).
- `ViltrumSpawns`: small groups (1–3) of `projecthero:viltrumite` inside city walls near players, cap 4 in 64 blocks.
  The entity is looked up at runtime and skipped if it isn't registered. Not during a duel near the arena.

## Tests

`gametest/ViltrumGameTests`: locked/unlocked destination, Star Chart unlocking a squad (and not being used up),
gravity/air values, dais with no starter + busy + replay, arena/city/terrain layout.

## Assets

`scratchpad/viltrum_v0187_assets.js` writes the item/block textures, models, recipe and the dimension/worldgen JSON
(`--items-only` for just the items, `--preview out.png` for a sheet).

## v0.18.11: Plating gear

`viltrumite_plating` now makes and repairs armour and weapons, and Thragg's arena gives the same share as the finale (trophy and cuirass once per player). See `VILTRUMITE_GEAR_REFERENCE.md`.
