# Tusk (Johnny Joestar), Acts 1-4 -- design (v0.18.2, round 6)

The user's rules: "i want to almost give each different act of tusk a different moveset aswell, players cant change what act theyre
using, when they evolve to a new act then they stick with that act all the time and get the upgraded moveset, similar to how its
done in yba". Walk at Act 4. Until then the player is crippled like Johnny: he crawls, slow, about 1 block tall, fast on a horse.

Sources: jojowiki.com/Tusk, All-Star Battle R and Eyes of Heaven move lists, YBA guides; the Steel Ball Run anime (episode 7) for
the look of the nails.

## Evolution (`Tusk`)
- Every Tusk hit gives Tusk XP equal to its damage (at least 1), a kill +10. **Act 2 at 300, Act 3 at 1,000, Act 4 at 2,500** (totals).
- It happens by itself and for good. A scene plays (3 s; 5 s for Act 4, where he kneels, pushes up and stands). During it he is rooted,
  has no moves, and can't be hurt.
- Saves from before round 3 (`tusk_version` < 2) keep the Act they had earned at 150 / 400 / 800 XP and get at least that Act's new XP.
- Ops: `/projecthero power tune stand act <1-4> [player]`, up (with the scene) or down (at once), XP set to match.

## The body
- **Acts 1-3 crawl** (the vanilla swim pose, 0.6 x 0.6 to the blocks, so 1-block gaps work): 1.7 b/s, 3.0 with sprint. **Acts 1-3 can't jump** (the user's rule): Leap is the jump. Act 4 jumps like anyone.
- **What hits him is the lying body** (`TuskBody`): 0.6 wide, 0.6 high, 1.8 long, turned with him, plus the raised head (to 1.0).
  `TuskBodyBoxMixin` hands out a `TuskBody.Box`: its fields are the small box (blocks read those), its `intersects / contains / clip /
  distanceToSqr` also test the body (arrows, melee, areas). One entity, so nothing counts twice. F3+B draws it in green.
- **Act 4** stands: normal height, walks, jumps, sprints (v0.18.2: the no-sprint rule was dropped, user). Slow Dancer and Valkyrie drop nothing when they die (a new one comes saddled with every whistle). He can move for the first 4 s of someone else's time stop.
- Any horse he rides runs 50% faster. Slow Dancer is Minecraft's own white horse, no markings (the user: no coat of our own), in diamond horse armour like Valkyrie's. Older Slow Dancers get it on the next whistle unless they already wear some. The gift armour is bound and vanishing (no glint), so it can't be taken off or farmed; Valkyrie's is the same. In the saddle Shift is also the second layer: a tap without a move, or 1 s held, gets off.

## Moves (`TuskMoves`, `StandMove.TUSK_ACTS`; the user set the nails' damage per Act (7/5 in Act 1, 12/10/9 from Act 2 on); every other move keeps its damage; Act 4 has its own moveset, below)
| Key | Act 1 | Act 2 | Act 3 |
|---|---|---|---|
| R | nail 7, 0.3 s | golden nail 12 | 12, 0.25 s |
| Shift+R (8 St) | 5 nails x 5, one after the other at the live aim, 4 s | they curve, x 10, 3.5 s | out of holes round the target, x 10, 3 s |
| G (6 St) | Nail Slash 12 + 1 s stun, 4 s | 12 + knockdown, 3.75 s | 12 + knockdown, 3.5 s |
| Shift+G (10 St) | Ground Slash 15, 20 blocks along the ground, ignores shields, no nails, 6 s | Golden Rectangle Nail 18, a chasing hole, 5.5 s | 18, 5 s |
| X | Leap: 7 blocks, 4 St, 1 s, from the ground or water | same | same |
| Hold X | Nail Glide 15 b/s, 6 St/s | 15, 5.5 | 15, 5 |
| Shift+X (15 St) | - | - | Wormhole Travel 100 blocks, 8 s |
| Z (12 St) | - | Wormhole Nails: missed nails (max 5) come back, x 9, 5 s | + 2 free (5 in all), x 9, 4.5 s |
| C (14 St) | - | - | Wormhole Uppercut 16, 8 s |
| V / Shift+V | Slow Dancer (10 s) / Herbal Tea (20 St, 20 s) | same | same |

### Act 4 (`TuskAct4`; the user: "tusk act 4 needs a better moveset")
| Key | Move |
|---|---|
| Left click | Tusk's fists, 8, +1 Spin (only a charged swing, 70%+) |
| R / hold R | nail 12, +1 Spin, 0.25 s / ORA Barrage 8 a hit, +1 Spin each, 5 s at most, the last punch launches |
| Shift+R | Ten-Nail Storm: every nail circles him, then one every 3 ticks at the live aim, x 6. 12 St, 8 s |
| G | Infinite Punch 22, breaks guards, uses up the Spin for +2 each (42 at most). 8 St, 5 s |
| Shift+G | Golden Ripper: 30 blocks over the ground at 2 a tick, 20, through walls and shields, no block damage. 14 St, 8 s |
| X / hold X / Shift+X | Leap / Nail Glide 15 b/s, 4.5 St/s / Wormhole Travel 100 blocks, 6 s |
| Z | Wormhole Barrage: 6 fists out of holes round a target up to 40 blocks off, x 5, the last one launches. 16 St, 9 s |
| Shift+hold Z | **Infinite Rotation** (v0.18.3 ultimate, replaced Golden Spin). Horseback only (AbstractHorse minus llama/camel; on foot it refuses, nothing spent), caster stays mounted and he and the horse are immune during the scene. FULL Stamina bar, 3 min; a miss spends both. Hold 8+ ticks to charge (fires itself at 50), let go: 0-damage nail; on a hit a 15 s scene (see below), 120 damage, then the Spin Charge |
| Shift+Z (tap) | **Golden Rectangle** nail: 12 piercing, 10 St, 5 s. The only cure for a Spin Charge, and only the caster's |
| C | Dimension Tear: drags a target up to 30 blocks off to a safe spot in front of him, 16. Bosses, frozen targets and no safe spot: damage only. 14 St, 10 s |
| Shift+C | Spin Counter: 1 s; a hit with a living attacker behind it does nothing and spins them. Not for void, /kill or anything past a shield. 12 St, 12 s |
| V / Shift+V | same |

**Spin** (`TuskSpin`, a synced attachment, never saved): up to 10. At 10 the victim spins for 2 s (`TuskWhirlMixin` turns any renderer; bosses are slowed) and
keeps the count for the Infinite Punch. Fades 1 every half second after 6 s without a hit. After a spin: no new one for 4 s (mobs) or 10 s (players).

**His animation** (`TuskClips`, `Act4Render`): Star Platinum's system (keyframes, a pose that chases the wanted one, out in front to strike, back beside him)
on the blocky mesh. `clearanceProblems()` (a gametest) checks that no arm goes through him. The dress is simulated from his own movement. Preview:
`scratchpad/stands_v0182/tusk_models/pose_act4.js` (the same sums as the renderer).

**Missed nails:** a nail flies about 130 blocks (was 66), counts as missed from its 6th tick in the air (Z needn't wait for it to stop), and for 15 s
(was 8) after it hits a block, runs out or reaches the edge of the ticking world.

**Wormhole Travel** (`TuskTravel`, `TuskWormhole`): he aims at a spot in sight (marker while Shift is held) and shoots himself. A hole opens in
his chest, he spins into it while it sinks to his feet, and it slides to the spot, which may be a floor, a wall or a
ceiling (the upper half of a wall's top block means the ledge on top). The way is an A* search from block face to block face (`TuskTravel.search`, at most
3,000 faces and 1.6 times the direct way, never loads a chunk), pulled straight; where no surface leads there it crosses the gap in a straight line. 5 to 50
ticks. Server and clients each work it out from `TuskLook` (`from`, `to`, `side`). He hangs at the exit for the 9 ticks he spins out (`TuskCrawlPoseMixin`),
then drops without fall damage; exits over lava or the void are refused. He can't be hurt on the way; his own camera follows the hole and always
looks at the surface from outside.

Infinite Rotation (v0.18.3, `TuskFinale` server, `TuskFinaleLook` shared timeline, `TuskFinaleClient` camera/FX/HUD, `TuskClips.finale` poses). Timeline in ticks: fly 0-20, grab by the neck + kneel and stare 20-72, throw 72-86, air barrage 86-186 (200 punches x 0.36, two a tick), fall 186-200, ground pounding 200-262 (16 x 1.5, digging the crater), wind-up 264-282, final punch 282 (24) and explosion, end 300. Total 120 (retuned from 200 on 2026-12-10) through armour/resistance/hurt immunity (`tusk_finale` damage type in the bypass tags). The target is held at 1 HP (ALLOW_DEATH; /kill still works); overflow is owed and kills on the final punch. Mobs skip their tick while held (the time-stop tickNonPassenger cancel); players are teleported every tick, input-locked (TimeStop.actionsLocked + client KeyboardInput/handleKeybinds/turnPlayer) and watch the cinematic camera (POV shots for the victim). The caster is immune and pinned. Bosses get the full scene and damage. Crater: bowl up to 3 deep / 6 wide, only where mobGriefing + mayBuild allow, never bedrock, block entities, fluids, dragon/wither-immune or harder than obsidian-ish (30). Spin Charge: `SPIN_CHARGE` attachment (persistent, absolute due tick) + `spin_charged` marker effect re-applied every tick, 8 every 100 ticks (`spin_charge` type) plus 40 ticks of Slowness II, Weakness I and Nausea each tick (retuned from 30, no effects) until death or the caster's Golden Rectangle; offline caster: keeps ticking without credit. Holes: 6 s, 3 damage every 0.5 s. Holes: 6 s, 3 damage every 0.5 s.
Ten nails; one grows back every 1.5 s. The tea takes 2 s to drink, then: ten nails, free shots for 2 s, Regeneration III for 7 s. Dying,
changing dimension, logging out or losing Tusk spills it (Stamina lost, cooldown handed back).

## Look
- **The hand** (`TuskHand`, `TuskCrawlPose.aim`): the right arm comes up dead straight, no fingers, a disc spins on each loaded nail, recoil per shot;
  first and third person, everyone sees it (`ModAttachments.TUSK_LOOK`). The nail is drawn from the end of the rendered hand.
- **The nails** (`TuskFx`) after the anime: flat pale-cyan spinning discs, electric-blue spiral streaks with a white core, star glints;
  gold joins in from Act 2 (golden spiral and rectangle), bigger with every Act. All drawn in code.
- **Act 1 is blocky** (the user's pick over the smooth one): hard boxes, one big pixel size (1.8 px) everywhere, no outline, flat pinks, **plain red hearts, no purple** (the purple in the pictures is shadow).
  Wide cube head, pixel star with an orange stripe to the gold beak, eyes of 2 x 2 cream / black pixels in real sockets under tilted box brows. `lidL/R` are shutters: 1.45 rad closes them.
  `scratchpad/stands_v0182/tusk_models/act1_blocky.js`; the old smooth one is `act1.js` (same bones).
- **Acts 2 and 3 are blocky too** (`act2_blocky.js`, `act3_blocky.js`; shared paint and palette in `blocky.js`; `act2.js` / `act3.js` are the smooth spares). A pixel is the same size in the world in Acts 1-3.
  No purple: pinks, navy, gold, red, silver. Act 2: dot eyes that blink (`lidL/R`), red-eyed pods, sunburst drum, pincers. Act 3: stepped navy crest, star shoulders, claws (`digL/R`, `thumbL/R`).
  Idle: Act 2 looks about, tilts its head, hops, clicks its pincers; Act 3 treads the air, turns to look, works its claws (`SmallStandRender.act2 / act3`).
- **Stars on the right arm** (orange outline, warm yellow centre, about 70 small ones: dense on the hand, the last at mid-bicep; `scratchpad/stands_v0182/make_stars.js`) while Tusk is out, on the skin itself (`TuskStars`, a polygon-offset decal that writes depth; v0.18.3: no longer depth EQUAL, which Sodium + ImmediatelyFast broke by drawing it before the arm), wide and slim, both views. Armour sleeves cover them. Stand users only.
- **The Acts** are custom meshes: `assets/projecthero/stand_mesh/tusk_act1..4.mesh` + `textures/entity/stand/tusk_act1..4.png`, built by
  `node scratchpad/stands_v0182/tusk_models/build.js <previewDir> [act]` (edit the generator, never the output). Stand users only.
  **Act 4 is built from hard-edged blocks** with a pixel texture (`Model.box()` in `lib.js`): head in the centre of the chest, dotted plates
  each side of it, slim arms. 
  **Sizes (the user's):** 6, 9 and 12 pixels (1/16 block), Act 4 as tall as a player (1.8 blocks): `SmallStandRender.SCALE`.
- **Sounds (the user's clips):** "chumimi" on every summon; the awakening plays one 39 s track (`awakening.ogg`, `TuskAwakeningMusic`; a skip fades it out in
  half a second) made from the "movere crus" clip by `scratchpad/stands_v0182/make_awakening_track.js`: the clip's calm phrase carried on under the whispers, then its
  own loud bars. Soft taps and boings on each hop and landing, plus a few quiet vanilla noises. The whispers and subtitles sit at `Tusk.AWAKEN_VOICE`
  (scene clock; `Tusk.scene` slows the peek and the climb): 12.9 s on the hand, 17.7 s on his head, 22.0 s at his feet, 32.2 s while it carves, "chumimiii" at 36.1 s.
  **The user's rule:** no voice line or subtitle until all of it, tail and hearts too, is out of the hand (it lands at 12.5 s).
- **The awakening** (`TuskAwakening`, `Tusk.tickAwakening`, 39 s, our own scene from the user's storyboard): plays once per player, the first time they get
  Tusk and are lying on the ground. First person: the main hand aches and tears open, light pours out, Act 1 slowly peeks (horns, star, eyes),
  looks to each side, ducks, climbs out, wriggles free and lands on the hand.
  Third person: it bounces round him (shoulder, side, head; one bounce flows into the next), points at his feet, the toenails then the fingernails start one by one, and it cuts "movere crus" into
  the right forearm letter by letter, from the hand to the elbow, the letters' feet towards him so he can read them (the user's fix). First person: the forearm lies across the view, it comes to his face, the last "chumimiii", and the words turn into the arm stars. Everything is a pure
  function of the scene time (`Tusk.AWAKEN_*` are the shot times). Left-handers get the left hand in the first part; words and stars are always on the right
  arm. Only Stand users see Tusk, the tear and the words. He is rooted and can't be hurt; Shift held 1 s skips and stops every piece. Saved in
  `TUSK_AWAKENING`. Ops replay it in Act 1: `/projecthero power tune stand awakening`.
- **Sound**: the ORA Barrage and Infinite Rotation play the user's clip, `sounds/stand/tusk/ora_barrage.ogg`.
- **The crawl** (`TuskCrawlPose`, applied last by `TuskCrawlAnimMixin`): one chain from the hips, chest propped 36 degrees, two-bone
  arms that reach and haul, legs flat. `ground()` puts the body on the floor (vanilla draws crawlers 0.18 blocks above it). Cape and elytra follow. **The tea cup**: `TuskTea`, `tea_cup.mesh`.
