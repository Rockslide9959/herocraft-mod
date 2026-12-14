# Asta (Black Clover) - v0.18.7

Hero-Tier power, key `asta`, package `com.projecthero.mod.asta` (client: `client/asta`). The design the user approved is on 2026-12-14.

## How you get it

1. **Lost Grimoire Tower**, a Nether structure (`worldgen/GrimoireTowerStructure` + `GrimoireTowerPiece`, code-built like the Tomb of Nabu).
   - It spawns in `soul_sand_valley` and `nether_wastes` (`tags/worldgen/biome/has_structure/grimoire_tower.json`).
   - Structure set: random_spread, spacing 48, separation 20, frequency 0.6, salt 1857204613 (unique).
   - It's on the locator `tier2` tag, and `/locate structure projecthero:grimoire_tower` finds it.
   - **Layout:**
     - 5 floors, 7 blocks each. The wall has radius 9.
     - A helix ramp of slabs runs up the inside of the wall, and its last stretch goes through the roof.
     - The door is on the east side, with a 9-block tunnel into the hillside (a south door was blocked by the ramp).
     - Crumbling walls and windows, bookshelf arcs, lecterns, cobwebs and soul lanterns.
     - Drifting Pages blocks (`GrimoireAshBlock`) give off the burnt-page particles.
     - Chests on floor 2 (bastion_other) and floor 4 (bastion_treasure).
     - A broken dome over the altar.
   - **Guards:**

     | Floor | Guards |
     |---|---|
     | 0 | 2 mages |
     | 1 | 2 mages + 1 grimoire |
     | 2 | Archivist + 1 grimoire |
     | 3 | 2 mages + 2 grimoires |
     | 4 | 3 mages + 1 grimoire |

     - Fallen Mage (`entity/FallenMage`): a player model with a robe skin per element (fire / wind / thorn). 40 HP; it keeps its distance and casts every 45-75 ticks.
     - Cursed Grimoire (`entity/CursedGrimoire`): the vanilla BookModel with a charred texture. 24 HP; it orbits its target and fires 3-page volleys.
     - The Archivist (`entity/ArchivistBoss`): a mini-boss on a player model (1.1x scale). 260 HP, using the shared `BossThreat` and a boss bar.
       - Attacks: tome barrage, curse bolt, summoning grimoires (3 at most), and a page-step teleport.
       - Page Shield: blocks everything except bypass damage and anti-magic (an anti-magic hit breaks it).
2. **Grimoire Altar** (`worldgen/GrimoireAltarBlock`, HAS_GRIMOIRE). Using it calls `AstaGrimoire.offer`:
   - A player with **any** power is refused with `grimoire.powered`, and the altar keeps the book.
   - When the unique-powers gamerule is on and someone in the world already has Asta: `grimoire.taken`.
   - A powerless player empties the altar and wakes **the Grimoire's Devil**.
3. **The Grimoire's Devil** (`entity/GrimoireDevil`, a GeckoLib model, 1.5x scale):
   - 300 HP. Shared `BossThreat`, and it switches targets.
   - Attacks: claw, ground wave, leaping slam. At 50% it roars, then adds a curse ring (wither).
   - Bound to its challenger:
     - If the challenger is gone for 10 s, or dies, the book goes back on the altar.
     - When it dies, `AstaGrimoire.win` grants the power.
   - Random serums never give Asta (`PowerGrants.NOT_FROM_SERUMS`).

## The kit

- **A tier** (user changed it 2026-12-14 from the S tier in the first brief): 60% less damage in Base and both Black forms, 70% ("lower S") in Devil Union (`AstaDamage`, the HeroToughness pattern).
  - Void, `/kill` and BYPASSES_INVULNERABILITY damage is never cut. Armour applies on top.
  - Registered on the shared `HeroToughness.registerTier("asta", ...)` cut. A magic hit in a Black Form is cut once more, in the same single re-issued hit: 0.2 taken in the one-wing Black Form, 0.15 in the evolved two-wing form and Devil Union.
  - No fall damage (`HeroToughness.FALL_IMMUNE`).
- **Anti-Magic** (`combat/AntiMagic`, a registry other powers can join):
  - Asta's sword hits run inside `AntiMagic.strike`. While the flag is up, these shields let the hit through:
    - Green Lantern constructs and shields
    - Doctor Fate's ward and shield
    - Doctor Doom's sorcery shield (it breaks)
    - the Archivist's Page Shield
  - Registered magic sources and casters:
    - tower spells, Doom bolts, Raven dark bolts, Darkseid energy and omega beams
    - Doctor Fate, Raven, Shazam and Adam Warlock players, the tower mobs, Doom
- **Stamina**: a Meter bar, 100 max, regen 9/s.
  - The partial form drains 1.5/s and the full form 3/s; flight costs 1/s more.
  - At 0 he drops back to Base.
- **Training**: mastery 0-1000.
  - It comes from hits (+1, or +2 on a boss) and parries (+5), with a 5-tick gap between gains.
  - Unlocks: 150 partial, 300 katana, 450 full, 700 the Inner Devil fight.
  - The I menu shows his progress.
- **Swords** (V switches; they never break, and if dropped they go back into the grimoire):

  | Sword | What it does |
  |---|---|
  | Slayer | big and slow, breaks shields |
  | Dweller | soaks 50% of magic hits into a 60-point store, used by Magic Return (hold G) |
  | Destroyer | its cuts cleanse Asta and nearby squadmates |
  | Katana | +2 reach, shorter cooldowns |

- **Forms** (user, 2026-12-14: "base form, black form with 1 wing that can get evolved to black form with 2 wings and then finally devil union").
  H tap = Base / Black Form, H hold = the wheel (three slices: Base, Black Form, Devil Union; the Black Form slice is the evolved one once trained). Shift+H = the power wheel.
  Internal ids stay `black_partial` / `black_full` so saves keep working.

  | Form | Damage | What it adds |
  |---|---|---|
  | Base | low end of each band | |
  | Black Form (one wing) | a step up | one wing on his back, a horn, the black arm; X = wing dash (or leap) + about a second of hover, then a glide; no free flight |
  | Black Form, evolved (two wings) | another step | both wings, two horns, +15% speed, stronger anti-magic (magic 85% less), X = free flight. Same move names as the Black Form, stronger |
  | Devil Union | top of each band, up to 15% over, never past 60 | 30 s, then a 3-minute cooldown; GeckoLib body; flight |

- **Inner Devil** (`AstaHeart`):
  - Picking Union at 700+ training without the unlock pulls the player into `projecthero:asta_heart`. Each player gets a slot 1000 blocks apart along X, in a round blackstone arena.
  - The opponent is a 900 HP Devil that hits 2x harder.
  - **Win**: Devil Union unlocks, and the player goes home.
  - **Lose**: home at half health, and a retry in 5 minutes. Death is cancelled while inside.
  - Relogging inside counts as a loss.
- **Keys (Saiyan layout; no H/N abilities):**
  - R: combo
  - G: thrust, slash; hold G = Magic Return
  - X: leap / flight
  - Z: supers. Tap = single, hold = area, Shift+Z = teleport
  - V: switch sword
  - C: parry and dodge

  The full table is in the Guidebook chapter / `AstaAbilityManager`.
- **Damage** (v0.18.7 rework; user: "both powers do way too much damage", A-tier ranges):
  - Bands: regular 15-24, area 11-18, strong 22-28, supers 30-60. Devil Union (lower S) may go to 15% over a band's top, never past 60.
  - `AstaDamageTable` holds one row per move per form: the most ONE use deals ONE target. A `Cast` per use caps the total, so multi-hit
    moves (hurricane, storm, flurry, aura ticks, wave + cut) share it instead of stacking. Sword nudge: Slayer x1.1, Katana x0.9, kept in band.
  - Dweller's stored magic and the slash's carried magic only add a bonus up to the same cap. Form multipliers are gone.
  - Gametests `everyMoveIsInsideItsBand` (the table, every sword, a 999 bonus) and `everyMoveLandsInsideItsBand` (plays the moves in all
    four forms against a husk and checks every cast).

  | Move | Band | Base | Black | Evolved | Union |
  |---|---|---|---|---|---|
  | Combo cuts 1/2/3 | regular | 15/16/18 | 16/17/19 | 17/18/21 | 19/20/24 |
  | Thrust | regular | 18 | 20 | 21 | 24 |
  | Slash | regular | 16 | 18 | 19 | 22 |
  | Magic Return | strong | 22 | 24 | 25 | 28 |
  | Toss / Sword Rain / Sword Storm | reg / area / area | 17 | 15 | 16 | 20 |
  | Black Dash | regular | - | 17 | 18 | - |
  | Parry counter | strong | 22 | 23 | 24 | 27 |
  | Ground Smash / Meteorite | area / strong | 15 | 24 | 25 | 30 |
  | Devil Aura | area | - | - | - | 16 |
  | Cleave / Hurricane / Divider | super | 36 | 44 | 48 | 56 |
  | Bull Rush / Meteor Storm / Annihilation | super | 42 | 46 | 50 | 60 |
  | Blink / Devil Flash | super | 38 | 42 | 46 | 58 |

  - Boss caps apply, squadmates are never hit, and no blocks break.
- **Look and feel** (v0.18.7 rework; user: see-through forms "bad", Luffy's animations "really weird"):
  - Every move plays a body clip (`AstaAnim`, synced through `AstaState.anim`): wind-up, the cut, follow-through. `AstaPose` poses the
    arms and torso and draws the sword at his hand along the cut in third AND first person (the item models' third-person scale is 0).
  - The hit lands on the clip's hit tick, and the slash VFX is an `AstaSlash` crescent (black core, form-coloured edge) laid along the
    swing's plane at the eye-line he aims down. Waves fly from where he cuts.
  - Black Form wings are solid: a bar and five 1-px feathers (`asta_wing.png`, opaque), no holes.
  - Devil Union: cleaner black body with a red vein down each limb (no specks), outward horns, feathered wings, the sword in his hand,
    and the body clips (chop, raise, spin, swing) per move.
    At rest he holds it ready: right arm a little forward, blade up and out ahead of the fist (set by direction in the arm bone, AstaUnionRenderer UNION_BLADE / UNION_FACE), so it reads from the front, side and back.

## Commands

- `/projecthero power grant asta`
- `/projecthero power tune asta stamina <n> | mastery <n> | form base|partial|full|union | sword <0-3> | katana | devil | heart | cooldowns`

## Art

Everything is painted by `scratchpad/asta_assets.js`, with no downloads:
- the 4 Asta skins and the Union skin
- 3 mage skins and the Archivist skin
- horns and wings (`asta_parts.png`)
- the Devil and Union rig: geo, animations, textures and glowmasks
- the swords, the grimoire, and the altar models
- `cursed_grimoire.png`, a recoloured copy of the vanilla book texture (pass its path as the first argument)

Lang lives in its own namespace file, `assets/projecthero_asta/lang/en_us.json`, so it doesn't conflict with `en_us.json` in merges.

## Known limits / ideas

- Slim-arm players see the classic-arm Asta skin on a slim model.
- Ideas:
  - Yuno as a rival boss
  - Black Bulls squad banners
  - Zagred as a raid boss
  - a "Black Meteorite" combo finisher
  - Liebe's voice lines
