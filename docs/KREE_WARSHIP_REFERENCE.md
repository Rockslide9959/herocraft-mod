# Kree Warship (Tier 4 dungeon, v0.18.7)

A huge Kree warship crashed nose-first into the End's outer islands, half buried in end stone with its hull torn open.
Package `com.projecthero.mod.kree` (client: `client/kree/KreeClient`). Gametests: `KreeWarshipGameTests`.

## Where

- Structure `projecthero:kree_warship`, type `projecthero:kree_warship`, one procedural piece (`KreeWarshipPiece` ->
  `KreeWarshipBuilder`, drawn through `HideoutCanvas`, clipped per chunk, random rotation).
- Biomes `#projecthero:kree_warship_biomes` = `end_highlands`, `end_midlands`. Structure set salt **1871807**,
  random_spread spacing 56 / separation 24, kept 6 chunks from End Cities.
- `KreeWarshipStructure` samples 10 points along the hull: all must be at least y 30 and within 14 blocks of each other.
- In the Tier 4 Dungeon Locator tag (`tags/worldgen/structure/locator/tier4.json`).
- No SavedData: the ship's state is its blocks (doors, generators, seals) and the Commander.

## Layout (local coords, x across, z bow to stern; floor y -7)

| Deck | z | What's there |
|---|---|---|
| Breach + Hangar | -18..27 | crater ramp into the torn stern, two wrecked fighters, two armoury shield generators (±10,-1,14), 2 turrets, soldiers, flight log lectern |
| Armoury | 27..45 | racks, the gravity shaft (east corner, plate (8,-7,38), cell locker barrel (10,3,40) on a ledge), the ENGINE console (4,-6,44), 2 turrets |
| Corridor | 45..54 | gravity plates in the floor |
| Engine Core | 54..79 | reactor vent grid, three bridge generators, engineer's notes, stairs (west) down to the brig |
| Brig | under the engine, z 56..76 | four cells; the last cell's back wall is a Loose Kree Panel; prisoner's note lectern |
| Secret room | behind the panel | `chests/kree_brig_secret` chest |
| Bridge | 80..103 | Commander Kal-Vorr (home (0,-6,92)), consoles, turrets |
| Strongroom | 104..112 | VAULT shield, three Kree Strongroom Seals -> Tier 4 Hero Vaults |

## Doors (`EnergyShieldBlock`, `ShieldGroup` ARMOURY / ENGINE / BRIDGE / VAULT)

Hard light, unbreakable. `KreeShip.generatorDown` drops a group's shields (within 48) when the last generator of that group
(within 40) goes. Generators: mine them, or 3 projectile hits (ship fire doesn't count). The ENGINE door: use a Kree Power Cell
on the console (`PowerConsoleBlock.power`). VAULT: only `KreeShip.commanderDefeated`. **Does not use `alarm`.**

## Traps

- **Plasma Turret**: range 14, scans every 5 ticks, locks a survival player in sight, charges 14 ticks, fires a 5-damage bolt
  (`SpaceBoltEntity`, crew-tagged), 30-tick cooldown.
- **Reactor Vent**: 120-tick cycle, warn 30 then vent 30 (fire jet 4 high, 3 damage every 5 ticks + fire). Checkerboard
  neighbours are half a cycle apart.
- **Gravity Emitter**: field up to 16 blocks of open air above it; Levitation + Slow Falling. Flying players and crew ignored.

## Crew (`KreeSoldier`, player model, 4 skins + glow)

Riflemen keep 6-12 blocks, aim 16 ticks, burst of 2 (5 damage), rest 34. Shield Troopers block frontal (70°) projectiles fully
and frontal melee to 40%. All carry tag `projecthero.kree_crew`: ship fire, vents and gravity skip them.

## Commander Kal-Vorr (`KreeCommanderBoss`, GeckoLib)

1100 HP, 14 armour, 8 toughness, KB resist 1, leashed 20 blocks from home. Shared `BossThreat` (range 48).
- Hammer Smash: windup 14, 14 damage within 4.2 in front.
- Nega-Beam: charge 20, live to tick 60, turns 3.5°/tick, 3 damage every 4 ticks, range 26. `BeamClash.report` every live
  tick; no damage during a clash; renderer hides it via `BeamClashClient.hides`.
- Orbital Strike: 3 marks (5 in phase 2) under targets, detonate 40 ticks later, 12 damage radius 2.5.
- Call the Guard: 2-3 soldiers beamed in, max 4 alive.
- Starforce Surge at 50%: immune 40 ticks, blast at 26, phase 2 (faster, shorter cooldowns, surge texture, red bar).
- Death (3 s): drops the strongroom shield, unseals the vaults, Valor clear, loot `entities/kree_commander` (always the
  Starforce Warhammer, celestial cores, vibranium, diamonds, shulker shells, XP).

## Rewards

- Three Tier 4 Hero Vaults in the strongroom.
- **Starforce Warhammer** (Legendary, netherite tier, 2400 durability): right-click slam, 9 damage radius 4.5, 8 s cooldown.
- Kree Power Cell, Kree Energy Rifle (trophy, rare soldier drop).

## Assets

`scratchpad/v0187/gen_kree_warship.js` writes every texture, model, blockstate, skin, the commander geo/animations (checked
against the Java tick constants) and the data files. `scratchpad/v0187/kree_lang.js` adds the en_us keys.

## Skins (v0.18.7 retexture)

The player-model mobs wear hand-made skins borrowed from The Skindex (they ship publicly, like every borrowed skin).
Slim-armed skins on a wide model had their arms widened; `_glow` layers are built from each skin's bright head pixels
(`scratchpad/v0187/install_skins_v0187.js`). Review stills: `docs/screenshots/v0.18.7/dungeon_mob_skins/`.

| Texture | Source |
|---|---|
| `textures/entity/kree/trooper_a.png` | https://www.minecraftskins.com/skin/22843683/starship-trooper/ |
| `textures/entity/kree/trooper_b.png` | https://www.minecraftskins.com/skin/19942958/kree-warrior/ |
| `textures/entity/kree/guard_a.png` | https://www.minecraftskins.com/skin/15563603/kree-soldier/ |
| `textures/entity/kree/guard_b.png` | https://www.minecraftskins.com/skin/20351016/tell-karr-kree/ |
