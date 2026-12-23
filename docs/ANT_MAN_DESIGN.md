# Ant-Man (v0.18.11, held back) — design

User request (2026-12-23): Ant-Man as a **Secondary power** from a crafted suit; H shrinks, Shift+H Giant-Man, N collapses
the helmet; good-looking ants; anthills; feeding ants grows red (shrink) or blue (grow) mushrooms; Pym Particles; Hank Pym's
old suit and Scott Lang's new suit; movie-style afterimages when he shrinks. Answers: anyone can wear it (on top of any Primary or
none), summoned ants (no taming), suits crafted at a Pym Workbench, Hank's first then upgraded into Scott's.

Held out of public builds by `ReleaseGate.HELD_FEATURES` (`ANT_MAN`). The test modpack has the preview file.

## Tier

**City** (`POWER_TIERS_REFERENCE.md`: melee 11-14, abilities 11-15, ultimate 25-30). Giant-Man hits at the top of that band;
only the Shift+Z ultimates reach 25-30. Bosses still take at most 8% of max health a hit (shared cap).

## The loop (progression and the Pym economy)

1. **Anthills** generate in plains, forests, meadows, savannas and taigas (about one per 6-8 chunks): a 5x5 mound of coarse dirt
   and dirt with an **Anthill** block on top. An anthill keeps up to **4 wild ants** around it (one comes out every ~30 s if
   fewer). Wild ants wander within 12 blocks and are neutral; hit one and the colony (8 blocks) bites back.
2. **Feeding:** right-click a wild ant with food. It takes **one** item, carries it on its back to the anthill and goes in.
   - Sweet food (Sugar, Sweet Berries, Glow Berries, Cookie, Honey Bottle, Melon Slice) -> 70% **Red Shrink Mushroom**.
   - Hearty food (Bread, Apple, Carrot, Potato, Beetroot, Wheat, any cooked or raw meat) -> 70% **Blue Grow Mushroom**.
   - About 6 s later the mushroom sprouts on a free grass / dirt / podzol / moss block within 5 blocks of the anthill.
     An anthill holds at most 6 of its mushrooms around it; past that it stores the food and sprouts when one is picked.
3. **Pym Particles** (crafting table, shapeless):
   - Red Pym Particles x2 = 3 Red Shrink Mushrooms + Glass Bottle + Redstone.
   - Blue Pym Particles x2 = 3 Blue Grow Mushrooms + Glass Bottle + Lapis Lazuli.
4. **Pym Workbench** (crafting table): Crafting Table + 4 Iron Ingots + Red Pym Particles + Blue Pym Particles + 2 Glass Panes.
5. **Suits** are made at the Workbench: right-click it with the ingredients in your inventory (it lists what's missing).
   - **Hank Pym's Ant-Man Suit** (the 60s-80s flashback suit): 6 Leather, 4 Iron Ingots, 3 Red Pym Particles, 1 Blue Pym
     Particles, 1 Glass Pane.
   - **Scott Lang's Ant-Man Suit** (2015): hold Hank's suit and right-click: + 2 Diamonds, 4 Gold Ingots, 4 Red and 4 Blue Pym
     Particles. Cooldowns and charges carry over.
6. **Suit charge:** the suit has a **Red** tank and a **Blue** tank (100 each). A vial in your inventory refills a tank by 50
   whenever it drops to 50 or less (automatic). HUD: two **Meter** bars (red, blue).

| Cost | Red | Blue |
|---|---|---|
| Shrink (H) | 5 | - |
| Grow to Giant-Man (Shift+H) | - | 10 |
| Staying giant | - | 1 every 2 s |
| Staying tiny | free (the regulator) | - |
| Shrink Strike / Pym Leap | 3 | - |
| Moves that grow you (Grow Uppercut) | - | 3 |
| Ultimates | 15 | 15 |

Run out of Red while tiny: nothing happens (you stay tiny until you unshrink). Run out of Blue while giant: you shrink back.

## Suits

| | Hank Pym (old) | Scott Lang (new) |
|---|---|---|
| Look | silver-grey helmet with big round red lenses and antennae, red tunic with black belt and shoulder straps, black gloves and boots | the 2015 suit: chrome helmet with red eye lenses and mouth grille, dark red chest panels, black-and-grey armoured legs |
| Armour | 6, toughness 1 | 8, toughness 2 |
| Tiny scale | 0.035 (1 px tall) | 0.035 (1 px tall) |
| Giant scale | 9.44 (17 blocks) | 13.89 (25 blocks) |
| Ants per summon | 4 | 6 |
| Damage | the table below | +1 on every hit |

One item each, worn in the **chestplate slot**: it draws the full suit over the wearer (the Falcon / Black Panther technique) and
the helmet over the head. **N** folds the helmet back into the collar (10 ticks: visor tips up, the shell shrinks back into the
collar) and puts it back on. Helmet off: you see normally, nothing else changes; helmet on is purely the look (and the ant comms
glow on the HUD).

## Keys

H = shrink / unshrink. Shift+H = Giant-Man / back. N = helmet. **The power selector:** while the suit is worn, H is the suit's,
like Power Armour and the Falcon swallow it; take the suit off to change your Primary's selection. The Primary's passives keep running
and its keys come back the moment the suit comes off.

### Normal size

| Key | Move | Numbers |
|---|---|---|
| R | **Shrink Strike**: shrink, zip 6 blocks at the target leaving afterimages, hit at full force, pop back to full size | 13, cd 1.5 s, 3 Red |
| Shift+R | **Red Pym Disc**: throw a red disc; the mob hit is shrunk for 8 s (half size, -50% damage) | 11, cd 8 s, 5 Red |
| G | **Ant Swarm**: fire ants pour out of the suit and swarm the target, biting and setting it alight | 2 a bite (4 ants Hank, 6 Scott) for 8 s, cd 12 s |
| Shift+G | **Bullet Ant Sting**: one bullet ant flies to the target and stings: agony (Slowness II + Weakness) | 14, cd 10 s |
| Z | **Crazy-Ant Distraction**: crazy ants scatter round you; mobs in 10 blocks go after them for 5 s | cd 15 s |
| Shift+Z | **Pym Barrage** (ultimate): shrink and blink between up to 5 enemies in 12 blocks, one hit each, then pop up | 26 each, cd 60 s, 15 Red |
| X | **Pym Leap**: shrink mid-jump, fly forward ~10 blocks with an afterimage trail, grow back on landing | cd 4 s, 3 Red |
| Shift+X | **Call Antony**: a carpenter ant flies to you; you shrink and ride it | cd 20 s (phase 2: flight) |
| C | **Grow Uppercut**: grow to 1.6x for one swing and launch the target up | 14, cd 6 s, 3 Blue |
| Shift+C | **Tank Toss**: throw a shrunken tank keychain; it grows full size on impact and crushes | 15 in 3 blocks, cd 18 s, 5 Blue (phase 2) |
| V | **Ant Command**: your ants (and wild ants in 16 blocks for 10 s) attack what you look at | cd 3 s |
| Shift+V | **Recall**: every ant you summoned goes home | - |

### Tiny (H)

Real 0.035 scale, 1 pixel tall (round 6, user: "make ant mans tiny form 1 pixel tall"; was 0.10): hitbox and camera shrink
(vanilla `SCALE`, whose 0.0625 floor `AntManMod` lowers to 0.01). The near plane follows the camera's scale below a quarter size
(`AntManNearPlaneMixin`, 0.007 at 1 px) so the ground and walls don't clip, and his pick radius is 0.06 (`AntManPickRadiusMixin`) so
other players can still click him. Walk speed, jump, reach and step height are in blocks, not body lengths, so they play the same as at 0.10. Walk speed -30% (still about 7x your size a second), jump 0.6x,
reach 1.5 blocks, **no fall damage**, **40% of mob melee and arrows miss**. Punches keep full force, the "bullet" punch.

| Key | Move | Numbers |
|---|---|---|
| R | **Bullet Punch**: full force plus a huge shove, with an afterimage | 13, cd 0.6 s |
| G / Shift+G / Z / V | same as normal size (ants) | |
| X | **Zip**: dash 5 blocks with afterimages | cd 1.5 s, 1 Red |
| Shift+X | ride Antony | |
| C | **Pop-Up**: grow to full size under the target's chin, launching it, then shrink again | 14, cd 6 s, 3 Blue |
| Shift+Z | Pym Barrage | |

### Giant-Man (Shift+H)

Hank 17 blocks tall (9.44x), Scott 25 (13.89x) (round 8, user: "make hanks giant man 17 blocks tall and scotts giant man 25 blocks
tall"; were 3x and 5x). +16 max health, Resistance I, walk -20% (but huge strides), step height 0.45 x scale (4.2 / 6.25 blocks),
entity reach about his height, block reach his height + 1, ground shake out to about 50 / 55 blocks.
Every footstep shakes the ground (dust and a camera tremor for players within 16 blocks). Burns Blue.

| Key | Move | Numbers |
|---|---|---|
| R | **Giant Swat**: a backhand that clears a 4-block arc | 14, cd 1 s |
| Shift+R | **Hammer Fist**: an overhead two-fist slam on one target, with a dust burst | 16, cd 5 s |
| G | **Stomp**: shockwave ring, knocks everything in 6 blocks off its feet | 15, cd 6 s |
| Shift+G | **Fault Line**: a stomp that splits the ground 12 blocks forward; rubble pops up and mobs on the line are launched | 15, cd 9 s |
| Z | **Grab & Throw**: lift a mob overhead (0.6 s) and hurl it; it takes the hit on landing, anything it lands on takes half | 15, cd 8 s |
| Shift+Z | **Thunder Clap** (ultimate): clap shockwave in a 10-block cone | 30, cd 60 s, 15 Blue |
| X | **Giant Stride**: a long leap; the landing shakes the ground | 12 in 5 blocks, cd 5 s |
| Shift+X | **Titan Drop**: leap high and slam down; crater shockwave within 8 blocks (harder near the middle) | 15, cd 10 s |
| C | **Rip & Hurl**: tear up a slab of ground, lift it overhead and throw it; it bursts where it lands (3 blocks) | 15, cd 10 s |
| Shift+C | **Punt**: a huge kick that launches one target far | 14, cd 6 s |
| V | **Size Surge**: one step bigger for 10 s (x1.3: Hank to 22 blocks, Scott to 28.8, vanilla's 16x ceiling), +2 damage, Blue burns 3x as fast | cd 20 s |
| Shift+V | **Shrink Dodge**: snap down to full size for half a second with afterimages; hits miss you, then you regrow | cd 8 s, 3 Red |

Built in v0.18.11 round 3 (user: "it doesnt have shifted move variants for all keys"). Radii and reach are the numbers at the old 3x
and grow with the square root of his size past it (Hank x1.8, Scott x2.15; `AntManAbilities.grow`), the way the Titan Shifter's
15-block body keeps a 6-block stomp, not with his height. Melee aim adds 0.9 x his eye height (he looks down from 16 / 23 blocks).
Throws, the Punt, the stride and Titan Drop launches grow with the square root of that. Damage stays City tier. The ground moves never change the terrain: the rubble,
the fissure and the thrown slab are particles. Grab & Throw can't lift anything over 0.6 of his height (bosses). While giant, V
and Shift+V are the Size Surge and Shrink Dodge (Ant Command and Recall are back at the other sizes).

## Ants

GeckoLib models (the user asked for ant models, which overrides the player-model rule for regular mobs). Three-part body, six
jointed legs, elbowed antennae, mandibles. Animations: idle (antennae twitch), walk (alternating tripod gait), carry (food held
over the head), and for the carpenter ant fly (wings buzz). Bite (head lunge and mandible snap) plays once on each hit.
Round 9 (user: "the ants legs are just pointing up"): GeckoLib keeps a bone's Z rotation while mirroring X, so the generator's
leg Z rotations are flipped (`ZS` in `scratchpad/antman_assets_v01811.js`) and the leg yaws reversed (they crossed under the thorax). Footage: `docs/screenshots/v0.18.11/ant_man/ant_anims/`.

| Kind | Look | Size | Role |
|---|---|---|---|
| **Carpenter ant** | big, black, translucent wings | 0.9 blocks long | Antony, the flying mount (phase 2: flight; phase 1 rideable on the ground) |
| **Bullet ant** | long, rust-brown, big stinger | 0.6 | the Bullet Ant Sting |
| **Crazy ant** | small, dark grey-brown, long legs, jittery | 0.4 | the distraction (taunts mobs) |
| **Fire ant** | small, red-orange, darker abdomen | 0.4 | the Ant Swarm (sets on fire), and the wild anthill ants |

Wild ants are fire ants mostly (1 in 4 crazy, 1 in 8 bullet); carpenter ants only come from the suit. Summoned ants despawn after
their move (or 20 s), never drop loot and never hurt their owner or each other.

## The shrink look (from the films)

The lab fight (`scratchpad/antman_refs/lab_afterimage_*.jpg`) reads as 4-6 overlapping **cool silver-blue translucent copies** of
the whole suit, each offset along the path and at its in-between size, fading in about 6-8 frames (~0.3 s). The bathtub shrink is a
2-frame blur with a puff of displaced air and a whoosh. So:

- **Afterimages** (client, every viewer): while the size is changing, while dashing (Shrink Strike, Zip, Pym Leap, Barrage) and
  while tiny and sprinting, the client records a snapshot of the player (position, body yaw, limb swing, scale, suit) every frame
  and draws the last 8 as translucent copies of the suit model, tinted silver-blue, alpha 0.5 fading to 0 over 0.35 s.
- **Size change**: 6 ticks, geometric ease (a fast squeeze, not a slow balloon); a ring of white dust and a short "whoomp"
  (pitched down for growing, up for shrinking); a tiny red spark trail for shrink, blue for grow.
- **The pop back to full size**: one bigger dust ring and the knockback on the punch.

## Phase 2 (not in this build)

Antony's flight, Grab & Throw, Rip & Hurl, Tank Toss, the Quantum Realm (sub-tiny, a dimension), Yellowjacket as a boss,
Wasp suit, Pym-shrunk blocks.

## Build notes (phase 1, v0.18.11)

Choices made while building, where this doc left room:

- **Not unique.** Any number of players can wear an Ant-Man suit at once (it is gear, like the Falcon wings).
- **Tiny jump is a normal jump** (no jump boost): with the camera at ant height a normal jump already feels huge.
- **H is the size key while suited.** The power selector (H for the Primary) waits until the suit comes off, the same as the Falcon.
- **Phase 2 placeholder:** Shift+C at normal and tiny size says "coming in a later update". Every Giant-Man key has a move (round 3).
- **Anthills** generate 1 in 24 chunks in plains, meadows, forests, savannas, taigas and dark forests.
- **Lang** lives in its own file (`assets/projecthero_antman/lang/en_us.json`) so the shared `en_us.json` needs no merge.
- **Resize trail (round 4):** an in-place shrink or grow (H, Shift+H, standing or walking) leaves about six copies, one per tick, using the
  Pym Leap's alpha and life (0.35 s, linear fade). Shrinking, the bigger copies fan out sideways across the viewer's screen; growing, the
  smaller copies step out beside the body, a little on the viewer's side, so the growing body can't hide them. Round 5 (user: "remove the wind sound effects... remove the particles aswell only keep the afterimages"): no particles or
  dust ring on any size change, and the sound is the films' own (`AntManSounds`: shrink = the bathroom scene 0:49.3, grow = the lab fight
  3:00.8, pitched 0.8 for Giant-Man). Ground-impact moves keep their effects.
- **Camera shake** for the Stomp, Thunder Clap and giant footsteps is in (a short S2C payload, players within 24 blocks).
- **Held back** behind `ReleaseGate.ANT_MAN` (testers / dev only) until the user releases it.
