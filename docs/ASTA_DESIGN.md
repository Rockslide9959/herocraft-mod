# Asta (Black Clover) - v0.18.7, revamped v0.18.8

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

- **Toughness per form** (v0.18.8 revamp, user: "make base form asta as powerful as a super soldier and then devil union asta form as
  powerful as an A tier power"; `AstaDamage`, the HeroToughness pattern):

  | Form | Less damage | Magic hits |
  |---|---|---|
  | Base | 30% (= Super Soldier, `SuperSoldierConfig.DAMAGE_TAKEN_FACTOR`) | 30% |
  | Black Form (one wing) | 45% | 80% (0.2 taken) |
  | Black Form evolved (two wings) | 55% | 85% (0.15 taken) |
  | Devil Union | 60% (A tier; was 70%) | 85% (my pick: keeps the evolved form's 0.15) |

  - Void, `/kill` and BYPASSES_INVULNERABILITY damage is never cut. Armour applies on top.
  - Registered on the shared `HeroToughness.registerTier("asta", ...)` cut. A magic hit in a Black form lands at its own share instead
    (`min(tier, magic)`), in the same single re-issued hit.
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
- **Stamina**: a Meter bar, 100 max, regen 9/s in Base.
  - The partial form drains 1.5/s and the full form 3/s; flight costs 1/s more. At 0 he drops back to Base.
  - v0.18.8: Devil Union drains 4/s on top of moves and flight (about 25 s from a full bar), and ends when the bar is empty.
  - A Black form or Devil Union needs 20 stamina to enter. A cutscene holds the bar where it is.
- **Unlocks** (v0.18.8, Saiyan-style; `AstaUnlocks`, progress in `AstaState`). The training counter is gone (removed, not kept for display).
  A "then" step only counts once the step before it is done.

  | Unlock | Requirement | Moment |
  |---|---|---|
  | Base Asta + Demon-Slayer | beat the Grimoire's Devil | the grant title |
  | Demon-Dweller | cancel 25 magic attacks with Demon-Slayer drawn: a spell parried or sliced (parry, slash waves, Cleanse), a magic hit parried, or a magic shield broken (`AntiMagic.onPierce`) | the grimoire opens at his hip, enchant glyphs and black dust, the new blade is drawn |
  | Black Form (one wing) | 100 kills as Asta (any mob or player, not armour stands), **then** under 25% health in a boss fight (traded blows with a `c:bosses` / 150+ HP mob in the last 15 s); a killing blow from that fight is turned aside into it | **awakening cutscene** `AstaScenes.AWAKEN` (6 s): heartbeat, the grimoire bleeds black smoke, the devil's arm crawls up his own, the wing tears out at tick 72 (the form changes), sky darkens; ends at half health (at least), full stamina, in the Black Form, foes within 8 thrown back. Cut short: still given |
  | Demon-Destroyer | the Archivist dies with him in a Black form, as the killer or within 32 blocks | grimoire moment |
  | Black Form evolved | 20 min in the Black Form (either Black form), **then** 300 anti-magic hits: a caster mob struck (`AntiMagic.isCaster`), a spell sliced, a shield broken; one every 5 ticks | the second wing tears out: burst, title, he is put in the evolved form at once |
  | Demon-Slayer Katana | 200 parries in any form, one per parry window | grimoire moment |
  | Devil Union | 30 min in the evolved Black Form, **then** win the Inner Devil fight | **Union cutscene** `AstaScenes.UNION` (7 s), 1 s after he is home: the Devil stands before him (a no-AI prop), they reach out (a black/red thread), it breaks into smoke at 70 that pours into him, the Union body forms at 92, sky burns red; full stamina, in Devil Union |

  - Save migration (`AstaState.migrate`, `rev` 0 -> 2): every old Asta keeps Dweller and Destroyer (they were free); mastery 150 -> Black,
    300 -> katana, 450 -> evolved, 700 -> the Inner Devil fight open (its 30 min clock counts as done); Devil Union won brings everything before it.
  - The HUD shows "Next: <form>: <progress>" (wrapped), the H wheel shows a locked slice's progress, the I menu lists every unlock with its progress.
- **Swords** (V switches; they never break, and if dropped they go back into the grimoire):

  | Sword | What it does |
  |---|---|
  | Slayer | big and slow, breaks shields |
  | Dweller | soaks 50% of magic hits into a 60-point store, used by Magic Return (hold G) |
  | Destroyer | its cuts cleanse Asta and nearby squadmates |
  | Katana | +2 reach, shorter cooldowns (not the parry's) |

  V only cycles the swords he has earned.

- **Forms** (user, 2026-12-14: "base form, black form with 1 wing that can get evolved to black form with 2 wings and then finally devil union").
  H tap = Base / Black Form, H hold = the wheel (three slices: Base, Black Form, Devil Union; the Black Form slice is the evolved one once trained). Shift+H = the power wheel.
  Internal ids stay `black_partial` / `black_full` so saves keep working.

  | Form | Damage | What it adds |
  |---|---|---|
  | Base | low end of each band | |
  | Black Form (one wing) | a step up (B tier) | one wing on his back, a horn, the black arm; X = wing dash (or leap) + about a second of hover, then a glide; no free flight |
  | Black Form, evolved (two wings) | another step (lower A) | both wings, two horns, +15% speed, stronger anti-magic (magic 85% less), X = free flight. Same move names as the Black Form, stronger |
  | Devil Union | the A tier, never past 60 | v0.18.8: as long as his stamina lasts (4/s drain), then a 90 s cooldown; GeckoLib body; flight |

- **Inner Devil** (`AstaHeart`):
  - Picking Union after 30 min in the evolved form without the unlock pulls the player into `projecthero:asta_heart`. Each player gets a slot 1000 blocks apart along X, in a round blackstone arena.
  - The opponent is a 900 HP Devil that hits 2x harder.
  - **Win**: Devil Union unlocks, the player goes home, and the Union cutscene plays there.
  - **Lose**: home at half health, and a retry in 5 minutes. Death is cancelled while inside.
  - Relogging inside counts as a loss.
- **Keys (Saiyan layout; no H/N abilities):**
  - R: combo
  - G: thrust, slash; hold G = Magic Return
  - X: leap / flight
  - Z: supers. Tap = single, hold = area, Shift+Z = teleport
  - V: switch sword
  - C: parry (v0.18.8: 5 s cooldown, 100 ticks, the same with every sword; it was 25 ticks). Shift+X dodge already had its own id and
    keeps its 30-tick cooldown (sword-scaled), so nothing needed splitting.

  The full table is in the Guidebook chapter / `AstaAbilityManager`.
- **Damage** (v0.18.8 revamp; v0.18.7 had one A-tier band set for every form):
  - Each form has its own bands (`AstaDamageTable.Band.lo(form)` / `max(form)`); Devil Union keeps the user's A-tier bands exactly.

    | Band | Base | Black | Evolved | Union |
    |---|---|---|---|---|
    | regular | 6-12 | 10-16 | 14-20 | 15-24 |
    | area | 4-9 | 8-13 | 11-16 | 11-18 |
    | strong | 11-15 | 16-20 | 20-24 | 22-28 |
    | supers | 18-26 | 26-36 | 36-46 | 30-60 |

  - `AstaDamageTable` holds one row per move per form: the most ONE use deals ONE target. A `Cast` per use caps the total, so multi-hit
    moves (hurricane, storm, flurry, aura ticks, wave + cut) share it instead of stacking. Sword nudge: Slayer x1.1, Katana x0.9, kept in band.
  - Dweller's stored magic and the slash's carried magic only add a bonus up to the same cap. No form multipliers.
  - Gametests `everyMoveIsInsideItsBand` (each row in its form's band for every sword, a 999 bonus, and every row climbing form to form)
    and `everyMoveLandsInsideItsBand` (plays the moves in all four forms against a husk and checks every cast).

  | Move | Band | Base | Black | Evolved | Union |
  |---|---|---|---|---|---|
  | Combo cuts 1/2/3 | regular | 6/8/10 | 11/12/14 | 15/16/18 | 19/20/24 |
  | Thrust | regular | 10 | 15 | 19 | 24 |
  | Slash | regular | 9 | 13 | 17 | 22 |
  | Magic Return | strong | 14 | 18 | 22 | 28 |
  | Toss / Sword Rain / Sword Storm | reg / area / area | 9 | 10 | 13 | 18 (was 20) |
  | Black Dash | regular | - | 12 | 16 | - |
  | Parry counter | strong | 12 | 17 | 21 | 27 |
  | Ground Smash / Meteorite | area / strong | 7 | 18 | 22 | 28 (was 30) |
  | Devil Aura | area | - | - | - | 16 |
  | Cleave / Hurricane / Divider | super | 20 | 28 | 38 | 56 |
  | Bull Rush / Meteor Storm / Annihilation | super | 25 | 35 | 45 | 60 |
  | Blink / Devil Flash | super | 22 | 32 | 42 | 58 |

  - Union's Sword Storm and Meteorite were trimmed to the top of the A-tier band (18, 28), since Union is no longer allowed 15% over.
  - Boss caps apply, squadmates are never hit, and no blocks break.
- **Look and feel** (v0.18.7 rework; user: see-through forms "bad", Luffy's animations "really weird"):
  - Every move plays a body clip (`AstaAnim`, synced through `AstaState.anim`): wind-up, the cut, follow-through. `AstaPose` poses the
    arms and torso and draws the sword at his hand along the cut in third AND first person (the item models' third-person scale is 0).
  - The hit lands on the clip's hit tick, and the slash VFX is an `AstaSlash` crescent (black core, form-coloured edge) laid along the
    swing's plane at the eye-line he aims down. Waves fly from where he cuts.
  - Black Form wings are solid: a bar and five 1-px feathers (`asta_wing.png`, opaque), no holes.
  - Devil Union: cleaner black body with a red vein down each limb (no specks), outward horns, feathered wings, the sword in his hand,
    and the body clips (chop, raise, spin, swing) per move.
    (v0.18.10: Devil Union is now the player model too, so it uses the same `AstaPose` clips and sword as the other forms; the GeckoLib rig is gone.)

## Commands

- `/projecthero power grant asta`
- `/projecthero power tune asta stamina <n> | form base|partial|full|union | sword <0-3> | heart | cooldowns`
- v0.18.8: `unlock <black|evolved|union|dweller|destroyer|katana|all>` (black and union play their cutscene every time, the rest their
  moment; `all` gives everything quietly), `lock <same>` (a form takes the ones after it too), `progress <kills|cancels|anti_magic|parries|
  black_seconds|evolved_seconds> <n>`, `cutscene awaken|union|stop`. The old `mastery`, `katana` and `devil` are gone.

## Art

Everything is painted by `scratchpad/asta_assets.js`, with no downloads, except the v0.18.10 Black Form pieces below:
- the Base skin (the Black Form and Union skins were replaced by overlays in v0.18.10)
- 3 mage skins and the Archivist skin
- the Grimoire Devil rig: geo, animations, textures and glowmask (the Union rig was removed in v0.18.10)
- the swords, the grimoire, and the altar models
- `cursed_grimoire.png`, a recoloured copy of the vanilla book texture (pass its path as the first argument)

Lang lives in its own namespace file, `assets/projecthero_asta/lang/en_us.json`, so it doesn't conflict with `en_us.json` in merges.

### v0.18.10 Black Form look and the transformation orb

- **Skin (overlay, not a replacement).** The Black Forms and Devil Union keep the player's own skin. Only Base still swaps it for the
  Black Bull robe. `AstaOverlay` draws the devil's parts over their skin on a second player model, 0.04 px larger (the way vanilla
  draws armour) and posed as theirs every frame. So the overlay sits just above their skin without flickering into it, and follows
  every pose and sword clip. The first-person arm gets it too. The outer layer that would cover it is hidden: the sleeve over the devil's
  arm in Black Form (both sleeves in the evolved form), and in Devil Union everything except the hat, so their hair still shows.
  `scratchpad/asta_overlays_v0189.js` writes each overlay twice: `_slim` (the PMC skins' own 3-px arms) and a 4-px-arm copy for
  wide players. Which one is drawn depends on the player's own model.
  - **Black Form** (user: "take the black anti magic parts of the skin and put it on the players skin"): from the PlanetMinecraft skin
    "Mada Mada! (Black Clover)", https://www.planetminecraft.com/skin/mada-mada-black-clover/ (file 14428565, original in
    `scratchpad/asta_v0189/pmc_mada_mada_black_clover.png`), only the anti-magic on his right side:
    - the red eye and veins on the face, and the black devil's mark round the eye on the hat layer;
    - the black patch over the right of his chest (not the belt);
    - the whole black-and-red right arm.
    His hair, skin, white clothes and trousers are dropped, so the face stays the player's. The evolved form mirrors it onto his left.
  - **Devil Union** (user: "remove the regular skin parts so that the players skin can show"): the PlanetMinecraft skin
    "Asta Devil Union (Black Clover)", https://www.planetminecraft.com/skin/asta-devil-union-black-clover/ (file 13999319, original in
    `scratchpad/asta_v0189/pmc_asta_devil_union.png`). It keeps the black armour with its red markings and claws. It drops his head (hair and
    face) except a band round the forehead above the eyes, and every bare-skin and white pixel.
- **Wing (round 5, v0.18.10, current).** The user: "dont make the wing pixelated and blocky, make them smooth please, make them smooth and
  copy the reference image exactly". The wing is no longer voxels. `scratchpad/asta_wing_hd_v01810.js` traces it straight off the anime
  model sheet (`wings_union_anime_sheet.png`, front view, his left wing): threshold the black, flood-fill the wing from a seed, then
  sample a blurred coverage field (bicubic, 2x2 supersampled) with a narrow smoothstep. That gives smooth anti-aliased edges.
  - **Textures:** `textures/entity/asta/hd/wing.png` (1024 x 800) and `wing_glow.png` (rim only). They are grey: a black body with a
    lighter rim, tinted per form by vertex colour (`AstaLayer.BLACK_TINT` purple-black, `UNION_TINT` dark red, plus the glow tints).
    `AstaHdTexture` loads them with 4 mip levels and linear filtering, so they are smooth up close and fade evenly far away.
  - **Quads:** two flat two-sided quads (`entityTranslucent`) hinged at `AstaWingArt.WING_HINGE` (13 px). The outer part flexes back
    through the beat and folds back a little at rest. `AstaWingArt` (generated) holds the rectangles and the tatter/tip points.
  - **Size:** root to hooked tip 34 px (Union), the tip about 22 px over the root; Black Form and evolved draw it at 0.75. The pose
    (spread, rest fold, flight rise and beat) is unchanged from round 4.
  - **Shoulder wisps (Union):** also traced off the sheet (`wisp_curl.png`, `wisp_tall.png`): the small curl arcing out over his right
    shoulder and the tall flame (26 px) over his left, as in the reference, two crossed sheets each, tinted dark red at the rim.
  - The old voxel wing parts (`AstaWingModel.wing`, `AstaUnionModel.wing` / `wisp`) and their `*_glow` textures are no longer drawn;
    the horns and tail still come from those models.
- **Wing (round 3-4, v0.18.10, replaced by round 5).** The user: "look at how his wings look, make the wings in the mod look like these wings please, please do
  a good job this time" (the Devil Union manga page and anime model sheet). Earlier passes: five fanned bones and torn strips (too
  thick, too big), then scaled down, then squashed in height. Now every form shares one shape, `scratchpad/asta_wing_v3_shape.js`.
  `asta_wing_v0189.js` (Black Form, at 0.75) and `asta_union_parts_v0189.js` (Union, at 1) turn it into column cubes and textures.
  Edit the scripts, not the Java.
  - **Shape:** a bat or dragon wing as one flat silhouette.
    - One thin arm (2.1 px down to 1 px) rises out of the shoulder blade to a sharp tip with a small hook, plus one thorn.
      Round 4 (user: "these wings are just straight on the top when they should have a bit of a curve to them"): the arm is a smooth
      cubic arc in 16 short segments. It rises steeply out of the shoulder, bows up and out like an elbow, then sweeps level to the tip.
    - One solid membrane hangs under the arm. Its trailing edge runs from the waist by his body up to the tip. Round 4 (user: "Sharper
      jagged edge"): it has five long, narrow tatters of varied lengths dripping down to sharp points, a deep notch between each, and a
      small tatter in each notch. There are two small tears.
  - **Size:** Union is 34 px out, with the tip 16 px over the shoulder blade and the tatters down to the waist. Black Form is 25 x 20 px.
  - **Depth:** the membrane is 0.75 px and the arm 1.5 px (`AstaLayer.WING_DEPTH`).
  - **Colour:** near black. Black Form has a purple-black tint and Union a red-black one. Only the trailing edge is tinted (faint violet
    or dark red), with a faint full-bright glow.
  - **Pose:**
    - In flight it rises (ZP -0.22), spreads wide (0.14-0.22 rad back) and beats, so the pair frames him in a V with the tips over his
      head.
    - At rest it folds down in its own plane (`REST_FOLD` 0.62, the tip about shoulder high) and back (1.05 rad), a little more as he
      runs.
  - **Smoke:** wisps (and violet motes in Black Form, dark red embers in Union) fall off the tatter points and the hook.
  - Black Form wears it on his right; the evolved form mirrors it onto his left.
- **Horn.** Six tapering segments (2.6 px down to 0.7 px thick), dark with a lighter front face. It comes up out of the hair above
  his right temple, leans out a little and curves back.
- **Evolved form.** The wing, the horn and the skin's marks are mirrored onto his left (`pose.scale(-1, 1, 1)`), so both sides match.
- **Devil Union body** (user: "Update the wing model to look like the reference image and the horn model please and the
  positioning"): the player model with the armour overlay, plus `AstaUnionModel`, generated by `scratchpad/asta_union_parts_v0189.js`
  (`asta_union_wing.png` and `asta_union_wing_glow.png`).
  - **Wings:** two of the round-5 wing above, at full size, with the faint dark red rim.
  - **Shoulder wisps** (round 3, from the anime sheet): two slim, smoky black flame lines per side, separate from the wings.
    - They rise straight up from behind each shoulder to about 7 px over his head and curl outward at the top (`AstaUnionModel.wisp`,
      drawn at 1.5x as two crossed sheets so they read from the side too).
    - They sway like smoke, and black smoke rises off their curled ends. They replace the old tendrils on the wing edge.
  - The waist ring of smoky tatters from the anime sheet was left out. It would clip through his legs in the walk and sword clips.
  - **Horns:** two thick ram horns of nine tapering, ridged segments. They come out of the hair over each ear, rise out from the head,
    then curl back, down and round.
  - **Tail:** twelve thin segments ending in a red spade with two barbs, from the base of his spine. It hangs and sways (more as he
    walks), curls up a little at the tip, and streams out behind him in flight.
  - The grimoire isn't shown in Union, as before.
- **Orb.** Every change into the Black Form, the evolved Black Form or Devil Union starts the orb (`Asta.transform`). That covers the
  H wheel, the evolved unlock, the tune `form` command and both cutscenes.
  - A black swirling sphere (radius 1.5) closes round him for 2 s (`AstaConfig.ORB_TICKS` = 40), with violet anti-magic crackle
    drawn full-bright over it. He is not drawn inside it.
  - While it is closed he can't move or use a move, can't pick another form, and takes no harm (the void and `/kill` still get
    through).
  - Then it bursts: black ink shards, violet dust, a smoke ring, a violet shockwave ring racing out along the ground with a shell of
    light, and a Warden sonic boom plus an explosion. The new form is revealed.
  - The burst pushes anyone within 4 blocks back a little (0.5) and does no damage.
  - The state is two synced `AstaState` fields (`orbForm`, `orbAt`), so everyone nearby sees it. An orb cut short by death is
    dropped on respawn.
  - Dropping back to Base is instant.
- **Cutscenes.** Each scene starts the orb itself, 2 s before its reveal, and the orb's burst is the reveal. The scenes keep only
  their own wing flap or Union red, so nothing doubles up. Both scenes grew a second so their build-up isn't hidden:
  - the awakening: 6 → 7 s; the orb closes at 2.6 s and bursts at 4.6 s
  - Union: 7 → 8 s; the orb closes as the Devil turns to smoke at 3.5 s, and the smoke pours into the orb until it bursts at 5.5 s

## Known limits / ideas

- Slim-arm players see the classic-arm Asta skin on a slim model.
- v0.18.8: Guidebook chapter: an Unlocks page (own page) with every requirement, toughness and damage per form, the parry cooldown and
  the Union duration. Text in `assets/projecthero_asta/lang/en_us.json` (`projecthero.asta.unlock.*`, `projecthero.guide.asta.unlocks*`).
- Ideas:
  - Yuno as a rival boss
  - Black Bulls squad banners
  - Zagred as a raid boss
  - a "Black Meteorite" combo finisher
  - Liebe's voice lines
