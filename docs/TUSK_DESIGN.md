# Tusk (Johnny Joestar), Acts 1-4 -- design (v0.18.2, round 3)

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
- **Acts 1-3 crawl** (the vanilla swim pose, 0.6 x 0.6 to the blocks, so 1-block gaps work): 1.7 b/s, 3.0 with sprint. Jumps push forward.
- **What hits him is the lying body** (`TuskBody`): 0.6 wide, 0.6 high, 1.8 long, turned with him, plus the raised head (to 1.0).
  `TuskBodyBoxMixin` hands out a `TuskBody.Box`: its fields are the small box (blocks read those), its `intersects / contains / clip /
  distanceToSqr` also test the body (arrows, melee, areas). One entity, so nothing counts twice. F3+B draws it in green.
- **Act 4** stands: normal height, walk and jump, no sprint. He can move for the first 2 s of someone else's time stop.
- Any horse he rides runs 50% faster. In the saddle Shift is also the second layer: a tap without a move, or 1 s held, gets off.

## Moves (`TuskMoves`, `StandMove.TUSK_ACTS`; every number is an array by Act, none ever gets worse)
| Key | Act 1 | Act 2 | Act 3 | Act 4 |
|---|---|---|---|---|
| Left click | - | - | - | Tusk's fists, 8 |
| R | nail 6, 0.3 s | golden nail 8 | 9, 0.25 s | tap 10; hold: ORA Barrage (8 a hit, 5 s at most) |
| Shift+R (8 St) | 5 nails x 5, 4 s | they curve, x 6, 3.5 s | out of holes round the target, x 6, 3 s | x 8, 3 s |
| G (6 St) | Nail Slash 11 + 1 s stun, 4 s | 13 + knockdown, 3.75 s | 15 + knockdown, 3.5 s | Heavy Punch 22, breaks guards, 3.5 s |
| Shift+G (10 St) | Focused Nail 14, ignores shields, 6 s | Golden Rectangle Nail 18, a chasing hole, 5.5 s | 20, two holes, 5 s | 26, two holes, 4.5 s |
| X | Leap: 7 blocks, 6 St, 2.5 s | same | same | same |
| Hold X | Nail Glide 7 b/s, 6 St/s | 8, 5.5 | 9, 5 | 10, 4.5 |
| Shift+X (15 St) | - | - | Wormhole Travel 14 blocks, 8 s | 24 blocks, 6 s |
| Z (12 St) | - | Wormhole Nails: nails missed in the last 8 s (max 5) come back, x 5, 5 s | + 2 free, x 6, 4.5 s | + 3 free, x 7, 4 s |
| C (14 St) | - | - | Wormhole Uppercut 16, 8 s | 16 + three punches (28), 7 s |
| Shift+Z | - | - | - | Golden Spin, riding only: nail 10, 3 every 5 ticks for 6 s through armour, last blow 28. 30 St, 40 s |
| V / Shift+V | Slow Dancer (10 s) / Herbal Tea (20 St, 20 s) | same | same | same |

Golden Spin holds its target, except bosses, which also take at most 8% of their health a hit. Holes: 6 s, 3 damage every 0.5 s.
Ten nails; one grows back every 1.5 s. The tea takes 2 s to drink, then: ten nails, free shots for 2 s, Regeneration III for 7 s. Dying,
changing dimension, logging out or losing Tusk spills it (Stamina lost, cooldown handed back).

## Look
- **The hand** (`TuskHand`, `TuskCrawlPose.aim`): the right arm comes up, fingers out, a disc spins on each loaded nail, recoil per shot;
  first and third person, everyone sees it (`ModAttachments.TUSK_LOOK`). The nail is drawn from the rendered fingertip.
- **The nails** (`TuskFx`) after the anime: flat pale-cyan spinning discs, electric-blue spiral streaks with a white core, star glints;
  gold joins in from Act 2 (golden spiral and rectangle), bigger with every Act. All drawn in code.
- **Stars on the right arm** while Tusk is out, over the skin and over armour, wide and slim, both views, seen by everyone.
- **The Acts** are custom meshes: `assets/projecthero/stand_mesh/tusk_act1..4.mesh` + `textures/entity/stand/tusk_act1..4.png`, built by
  `node scratchpad/stands_v0182/tusk_models/build.js <previewDir> [act]` (edit the generator, never the output). Stand users only.
  **Act 4 is built from hard-edged blocks** with a pixel texture (`Model.box()` in `lib.js`): head in the centre of the chest, dotted plates
  each side of it, slim arms. Act 1 is a smooth mesh, Acts 2 and 3 are half blocky (boxes for head, body and limbs, smooth balls, claws and joints).
  **Sizes (the user's):** 6, 9 and 12 pixels (1/16 block), Act 4 as tall as a player (1.8 blocks): `SmallStandRender.SCALE`.
- **Sounds (the user's clips):** "chumimi" on every summon; `movere_crus` is the awakening scene.
- **The awakening** (`TuskAwakening`, `Tusk.tickAwakening`, 16.8 s, anime episodes 7-8): plays once per player, the first time they get Tusk and are lying
  on the ground. The wound on the left arm opens, Act 1 comes out, carves "movere crus" into the arm, looks at him, goes to his feet, the legs twitch and the
  toenails spin and fire. He is rooted and can't be hurt; Shift held 1 s skips. Saved in `TUSK_AWAKENING`. Ops replay it in Act 1:
  `/projecthero power tune stand awakening`.
- **Sound**: the ORA Barrage and Golden Spin play the user's clip, `sounds/stand/tusk/ora_barrage.ogg`.
- **The crawl** (`TuskCrawlPose`, applied last by `TuskCrawlAnimMixin`): one chain from the hips, chest propped 36 degrees, two-bone
  arms that reach and haul, legs flat. `ground()` puts the body on the floor (vanilla draws crawlers 0.18 blocks above it). Cape and elytra follow. **The tea cup**: `TuskTea`, `tea_cup.mesh`.
