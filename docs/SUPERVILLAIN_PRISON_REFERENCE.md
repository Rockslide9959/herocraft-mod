# Supervillain Prison (v0.18.7)

Ironhold Maximum Security, after the breakout. A rare **Tier 3** overworld dungeon: package
`com.projecthero.mod.prison`, client `client/prison`, lang `assets/projecthero_prison/lang/en_us.json` (its own
namespace, so branches don't collide in the main `en_us.json`).

## Placement

- Structure `projecthero:supervillain_prison` (type `projecthero:supervillain_prison`), set salt **1807871**,
  spacing 160 / separation 64, frequency 0.9, kept 4 chunks from ocean monuments.
- Biomes `#projecthero:prison/supervillain_prison`: oceans (not frozen, not warm), stony shore, windswept hills.
- `PrisonStructure` puts the floor at `max(ground, sea level + 2)`. Out at sea it raises its own rocky island
  (`PrisonCanvas.footing` treats water as empty), on a cliff it cuts a terrace. Skipped above y 190 or in water deeper than 40.
- On the Tier 3 Locator (`tags/worldgen/structure/locator/tier3.json`).

## Build

Code-built per chunk like the hideouts: `PrisonPiece.postProcess` → `PrisonBuilder.build(PrisonCanvas)`. The canvas
rotates and clips every write, and only the chunk holding a mob's feet spawns it. All setup (kind, puppet flag, Subject
Zero's vault binding) happens **before** the entity is added, because worldgen serializes it right away.

Local layout (the gate faces local north, ground floor y 0):

| Area | Local x / z | Notes |
|---|---|---|
| Outer wall | ring at 29..30, y -1..9 | walk on top, crenels; the north gate is blown open, the east wall has a breach |
| Watchtowers | corners ±30 | cabin at y 16, marksmen in three; the NE tower is broken |
| Yard | north-west | court, weights, picnic tables, inner fence |
| Mess hall | x 4..27, z -27..-14 | **Guard Captain** (Security Keycard) and a riot |
| Security Wing | x 4..27, z -12..10 | blue gate at x 4; checkpoint, armoury with the **Warden** (Mesmera's puppet), shock corridor, generator hall with **Livewire** + breaker 2 |
| Warden's Office | x 4..27, z 12..27 | gold gate at x 4; records room; upstairs office with **Mesmera** + breaker 3 |
| Cell Block A | x -27..-2, z -5..27 | 3 tiers × 2 sides × 5 cells; **Ironjaw** on the floor; collapsed catwalks, rusted grates, shock floors; breaker 1 in the tier-3 breaker room |
| Containment bunker | x -1..3, z 19..27 | relay + red gate, then a ladder shaft down to y -26 |
| Deep level | y -26 | pod corridor (2 brawlers), round chamber with **Subject Zero**, evidence vault (violet gate) |
| Escape tunnel | behind the poster in the first west ground cell | down the wall, west under it, a stash chest, out through a hatch past the wall |

Positions the tests and the guide share are constants on `PrisonBuilder` (`BREAKERS`, `RELAY`, the four gates, boss spots).

## Mechanics

- **Security Gate** (`SecurityGateBlock`, unbreakable, `lock` = security / warden / containment / vault). Using a
  matching **keycard** opens the whole gate (flood fill up to 96 panels). Security Keycard opens blue; Warden's Keycard
  opens blue and gold. Containment and vault gates take no card. No `alarm` code is used.
- **Power puzzle:** three **Power Breakers** (block entity stores the relay), one **Containment Relay** (block entity
  stores the breakers and the gate). Flipping a breaker refreshes the relay; its lamps show 0-3, and the third breaker
  opens the containment gate once.
- **Shock Floor:** pulses 30 ticks on / 30 off, phase offset by position (a striped wave); sparks only while live;
  3 damage + Slowness. Prisoners, creative and spectators are safe.
- **Rusted Grate:** a player stepping on it cracks it; it falls 10 ticks later.

## Mobs (player models, detailed skins)

`PrisonMob`, two entity types: `escaped_convict` (Convict ×3 faces, Brawler, Lifer, Mirror Image) and `rogue_guard`
(Guard, Riot Guard, Marksman, Guard Captain, Warden). Each kind has its own name. Puppets glow and hit harder.
Prisoners ignore one another's damage.

## Villains (player models, shared `BossThreat`, boss bar, phase 2 at half health)

| Villain | HP | Moves (phase 2 move last) |
|---|---|---|
| Ironjaw (brute) | 320 | Ground Pound, Charge (dazed on a wall hit), Whirl, *Rubble Rain* |
| Livewire (electric) | 260 | Arc (chains), Shock Field, Blink Dash, *Surge* (lightning spots); immune to lightning |
| Mesmera (mind-controller) | 240 | Psychic Lance, Puppet Strings (turns guards), Mirror Images, *Mind Crush* |
| Subject Zero (final) | 700 | Leaping Slam, Life Drain tether, Shockwave rings, *Overload*; pods break at 75% / 25% |

Subject Zero's death opens the vault gate, places a **Tier 3 Hero Vault** and grants Valor nearby. No beams, so
`BeamClash` doesn't apply. No static collections, so nothing is added to `ServerStateReset`.

## Loot

Chests `chests/prison_mess`, `prison_contraband`, `prison_armoury`, `prison_warden`, `prison_stash`,
`prison_evidence`. Boss tables follow the hideout bosses (vibranium shards, a 25% Tier 4 locator, XP), Subject Zero
richer. New items: Security Keycard, Warden's Keycard, **Shock Baton** (stun on hit, use for a shock pulse).

## Assets

`scratchpad/v0187/gen_prison_v0187.js` writes every texture, model, blockstate, skin, loot table and worldgen file.

## Tests

`SupervillainPrisonGameTests`: full build + puzzle + vault; keycards; shock floor; grate; threat switching; phase 2; one
move per villain.

## Skins (v0.18.7 retexture)

The player-model mobs wear hand-made skins borrowed from The Skindex (they ship publicly, like every borrowed skin).
Slim-armed skins on a wide model had their arms widened; `_glow` layers are built from each skin's bright head pixels
(`scratchpad/v0187/install_skins_v0187.js`). Review stills: `docs/screenshots/v0.18.7/dungeon_mob_skins/`.

| Texture | Source |
|---|---|
| `textures/entity/prison/convict_0.png` | https://www.minecraftskins.com/skin/24160887/---prisoner---/ |
| `textures/entity/prison/convict_1.png` | https://www.minecraftskins.com/skin/22174499/the-coffee-class-inmate/ |
| `textures/entity/prison/convict_2.png` | https://www.minecraftskins.com/skin/21571880/prisoner-steve---xbox-360-default-skins/ |
| `textures/entity/prison/brawler.png` | https://www.minecraftskins.com/skin/15844678/boxer-3d/ |
| `textures/entity/prison/lifer.png` | https://www.minecraftskins.com/skin/21510588/weird-prison-member/ |
| `textures/entity/prison/guard.png` | https://www.minecraftskins.com/skin/23518153/policeman/ |
| `textures/entity/prison/riot.png` | https://www.minecraftskins.com/skin/14348086/swat/ |
| `textures/entity/prison/marksman.png` | https://www.minecraftskins.com/skin/22253426/u-s--tactical-police-team/ |
| `textures/entity/prison/captain.png` | https://www.minecraftskins.com/skin/23460634/united-states-of-america---new-jersey---state-police---trooper---law-enforcement/ |
| `textures/entity/prison/warden.png` | https://www.minecraftskins.com/skin/21086630/stanley-ferguson/ |
| `textures/entity/prison/ironjaw.png` | https://www.minecraftskins.com/skin/21594339/cell-operative-juggernaut--transparent-visor-/ |
| `textures/entity/prison/livewire.png` | https://www.minecraftskins.com/skin/20148433/-l--electro-man--l-/ |
| `textures/entity/prison/mesmera.png` | https://www.minecraftskins.com/skin/16866805/captain-mindseye/ |
| `textures/entity/prison/subject_zero.png` | https://www.minecraftskins.com/skin/22301993/varkolyn-abomination/ |
