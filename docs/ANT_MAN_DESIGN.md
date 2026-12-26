# Ant-Man (v0.18.11) — design

User request (2026-12-23): Ant-Man as a **Secondary power** from a crafted suit; H shrinks, Shift+H Giant-Man, N collapses
the helmet; good-looking ants; anthills; feeding ants grows red (shrink) or blue (grow) mushrooms; Pym Particles; Hank Pym's
old suit and Scott Lang's new suit; movie-style afterimages when he shrinks. Answers: anyone can wear it (on top of any Primary or
none), summoned ants (no taming), suits crafted at a Pym Workbench, Hank's first then upgraded into Scott's.

Public for everyone since 2026-12-25 (user: "dont make ant man held back anymore please"); it was behind the release gate while it was built.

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
| Grow to Giant-Man (Shift+V) | - | 10 |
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
| Armour | iron: 2/6/5/2, no toughness, iron durability (15) and enchantability (9) | diamond: 3/8/6/3, toughness 2, diamond durability and enchantability |
| Shrink / Giant-Man | 5 Red / 10 Blue, then 1 Blue every 2 s | 3 Red / 6 Blue, then 1 Blue every 3 s |
| Tiny scale | 0.035 (1 px tall) | 0.035 (1 px tall) |
| Giant scale | 9.44 (17 blocks) | 13.89 (25 blocks) |
| Ants per call / swarm | 4 / 4 | 8 / 8 (each swarm bite 3/4 as hard, so the swarm hits about what 6 did) |
| Damage | the table below | +1 on every hit |

**Round 10** (user: "when the player initially crafts the suit they should get 4 armour pieces like regular armour ... The ant man
suit should give diamond level armour"): each suit is four pieces, helmet / chestplate (the old `*_suit` id) / leggings / boots, and
the power needs the whole set of one suit. Each piece draws its part of the suit as segments over the wearer
(`AntManSuitModel`: helmet = head, chestplate = chest, upper arms, forearms, gloves; leggings = waist and thighs; boots = shins), and
vanilla's armour layer skips Ant-Man pieces (`QuirkSuitArmourMixin`). The Workbench gives a fresh set; the upgrade turns every Hank
piece and Hank miniature in your inventory (and worn) into Scott's, keeping enchantments, wear and names. A pre-round-10 suit (one
chestplate) hands over the other three pieces the first time it ticks in an inventory (marked with custom data so it only happens
once).

**The suit-up** (the Quantumania intro, 1:49-1:52, frames in the round-10 screenshots): a hand taps the chest and swings away, the suit
appears small at mid-chest and grows outward in order: chest plate, waist, upper arms, thighs, forearms, shins, gloves, each
snapping into place with a small overshoot. Clothes show until covered. `SUIT_ON_TICKS` 16 (0.8 s), no particles; the kit comes on
when it ends, and the helmet closes over his head as the last step (v0.18.11). The film's audio has music under the whole suit-up, so the grow sound plays instead.
Server state (`AntManState.anim`/`animStart`) drives it, so every viewer and first person see the same.

**Putting the set on piece by piece** (inventory, right-click, shift-click, dispenser, armour stand) is plain armour: no suit-up, the
power comes on the moment the set is complete, helmet on (user: "when putting on the armour 1 piece at a time like normal armour
dont do the suitup animation"). The suit-up only plays from the miniature.

**Tiny lock** (user: "dont let the player take off the suit while shrunken or take off the helmet"): tiny with the power on, N and H
say "Grow back first", and the worn pieces can't leave their armour slots: `AntManArmourSlotMixin` (ArmorSlot.mayPickup covers the
click, shift-click, number keys and drop key), right-click swapping (`TransformArmourUseMixin`) and the creative inventory
(`AntManCreativeSlotMixin`, resyncs). Death and /clear still take it; with the suit gone he is put back to full size. A move's
momentary shrink from full size (Pym Leap, Shrink Strike, Pym Barrage) doesn't lock anything (`AntManAbilities.momentaryShrink`).

**The helmet before a size change** (user: "player shouldnt be able to shrink or grow if the helmet isnt turned on, helmet should
auto equip first"): V, Shift+V (and the Surge) and Shift+X with the helmet folded close it with the full animation and the change
starts by itself once it is shut (`AntManAbilities.helmetFirst` queue, cleared with the session). Cost, room and cooldown are checked
first: if he can't, he is told and the helmet stays as it is. Repeat presses while it closes do nothing. A move that changes size for
a moment snaps the helmet shut in 4 ticks as it fires (`AntMan.setSize`, `HELMET_SNAP_TICKS`). The helmet stays on after until N.

**H** with the full set on: refused while tiny; otherwise the helmet opens first (if on), then back to normal size and the reverse (`SUIT_OFF_TICKS` 14), then the four pieces go into a **miniature**
(one item, `CONTAINER` holds the pieces) in your hand or inventory, or at your feet. Right-click the miniature: the pieces go on at
once (worn armour goes to the inventory, or drops) and the suit-up plays. The items always move at the start of the suit-up and the
end of the pack-away, so dying or logging out mid-animation loses nothing. A piece with Curse of Binding stops H (and cursed armour
in the way stops the miniature). Without the set, H is the power selector as usual. **N** puts the helmet on and folds it away again
(16 ticks); the armour is the same either way.

**Helmet v2** (user: "i want the mask to be split in half horizontally just above the mouth and then the bottom half folds away to
the sides around the back of the head and then the top folds away up and around to the back of the head ... make it so that the
second layer of the players skin shows as soon as that part is revealed"; then "dont make a new helmet model ... just use it normally
as how it is currently"): shut, the helmet is drawn exactly as before (the suit skin's head box at 0.05 and hat box at 0.55,
`AntManRender.drawHead`). Only while it moves does `AntManHelmet` cut that same helmet into slices with the same size and texture: a
seam 3 px up from the chin; below it 3 jaw slices a side (60-degree wedges about the vertical axis, parting at the front centre),
above it 4 slices of the top (45-degree wedges about the side-to-side axis through the seam's centre, together exactly 0-180
degrees, so nothing above the seam is left uncovered by the ear). The geometry is `AntManHelmetShape` (main source set), each slice
built from 2.5-degree strips so its edges stay straight round the corners; the gametest `theHelmetSlicesCoverTheHeadWithNoGaps`
checks every point of the head is in exactly one slice. The chin's underside isn't drawn while it moves, and slices are drawn from
both sides. Opening: the seam parts (0-20%), the jaw slides round
the sides to the back (12-60%), the top rolls up over the crown and down the back (42-90%), then every slice shrinks into the neck
(80-100%) so nothing is left; closing is the same backwards. A slice follows the head's square curve and rides half a pixel out while
it moves so it passes over the wearer's hair layer; that layer is drawn under each slice's home once the slice has slid half its
as soon as that slice has lifted clear and begun to slide (respecting their skin-layer setting), so mouth and jaw show first, then eyes, forehead and hair. Folded away, vanilla
draws their hat layer. Sounds per stage, from the server: a click as the seam opens, a servo for the jaw, a servo for the top, a lock
as it seats (`AntMan.helmetSound`).

## Keys (round 10, the user's layout)

H = the suit to a miniature. N = helmet. **V = size**, **C = the ants** (tap: Ant Command on what you look at; hold 6 ticks: the
ant wheel; Shift+C: Call Ants, a mixed fire / crazy / bullet group that follows you for 2 min and obeys C). X = movement, the rest
attack. The Primary's passives keep running and its keys come back the moment the suit comes off.

**The ant wheel** (`AntManWheelScreen`, the Max Steel wheel in red): Attack, Swarm, Bullet Ant Sting, Distract, Guard me, Gather food,
Recall. Point and let go of C.

| Key | Normal | Tiny | Giant |
|---|---|---|---|
| V | Shrink (5 Red) | Full Size | Full Size (hits miss for 0.5 s) |
| Shift+V | Giant-Man | Giant-Man | Size Surge |
| C / hold C / Shift+C | Ant Command / wheel / Call Ants | same | same |
| X | Pym Leap | Zip | Giant Stride |
| Shift+X | ride Antony | ride Antony | Titan Drop |
| R | Shrink Strike | Bullet Punch | Giant Swat (aimed low: Punt) |
| Shift+R | Red Pym Disc | **Ricochet** | Hammer Fist |
| G | Grow Uppercut | Pop-Up | Stomp |
| Shift+G | **Tank Toss** | Tank Toss | Fault Line |
| Z | **Giant Fist** | **Trip** | Grab & Throw (no mob: Rip & Hurl) |
| Shift+Z | Pym Barrage | Pym Barrage | Thunder Clap |

- **Ride Antony** (Shift+X): you shrink and are on his back at once (your own idle Antony within 24 blocks, else a new one, cd
  10 s). Shift+X again gets off; plain Shift no longer dismounts (`PlayerMixin#wantsToStopRiding`).
- **Ricochet**: bounce between up to 3 enemies within 7 blocks of each other, 10 each, cd 7 s, 6 Red.
- **Tank Toss**: a little tank (block displays) flies along your look and grows full size where it lands, 16 in 3.5 blocks, then
  shrinks away after 2 s. cd 15 s, 12 Blue.
- **Giant Fist**: one arm grows to about 3.6x for a long punch, 15 to the first thing in 8 blocks, cd 6 s, 6 Blue.
- **Trip**: tiny dash 9 blocks through their legs; everyone on the line takes 6 and is knocked down (Slowness + Weakness) for 2.5 s.
  cd 6 s, 2 Red.

The numbers of the older moves are below.

### Normal size

| Move | Numbers |
|---|---|
| **Shrink Strike**: shrink, zip 6 blocks at the target leaving afterimages, hit at full force, pop back to full size | 13, cd 1.5 s, 3 Red |
| **Red Pym Disc**: throw a red disc; the mob hit is shrunk for 8 s (half size, -50% damage) | 11, cd 8 s, 5 Red |
| **Ant Swarm** (wheel): fire ants pour out of the suit and swarm the target, biting and setting it alight | 2 a bite for 8 s, cd 12 s |
| **Bullet Ant Sting** (wheel): one bullet ant flies to the target and stings: agony (Slowness II + Weakness) | 14, cd 10 s |
| **Crazy-Ant Distraction** (wheel): crazy ants scatter round you; mobs in 10 blocks go after them for 5 s | cd 15 s |
| **Pym Barrage** (ultimate): shrink and blink between up to 5 enemies in 12 blocks, one hit each, then pop up | 26 each, cd 60 s, 15 Red |
| **Pym Leap**: shrink mid-jump, fly forward ~10 blocks with an afterimage trail, grow back on landing | cd 4 s, 3 Red |
| **Grow Uppercut**: grow to 1.6x for one swing and launch the target up | 14, cd 6 s, 3 Blue |

### Tiny (V)

Real 0.035 scale, 1 pixel tall (round 6, user: "make ant mans tiny form 1 pixel tall"; was 0.10): hitbox and camera shrink
(vanilla `SCALE`, whose 0.0625 floor `AntManMod` lowers to 0.01). The near plane follows the camera's scale below a quarter size
(`AntManNearPlaneMixin`, 0.007 at 1 px) so the ground and walls don't clip, and his pick radius is 0.06 (`AntManPickRadiusMixin`) so
other players can still click him. Walk speed, jump, reach and step height are in blocks, not body lengths. Walk speed -30%, jump
0.6x, reach 1.5 blocks, **no fall damage**, **40% of mob melee and arrows miss**. Punches keep full force, the "bullet" punch.
Bullet Punch 13, cd 0.6 s; Zip 5 blocks, cd 1.5 s, 1 Red; Pop-Up 14, cd 6 s, 3 Blue.

### Giant-Man (Shift+V)

Hank 17 blocks tall (9.44x), Scott 25 (13.89x) (round 8). +16 max health, Resistance I, walk -20% (but huge strides), step height
0.45 x scale, entity reach about his height, block reach his height + 1, ground shake out to about 50 / 55 blocks. Burns Blue.

| Move | Numbers |
|---|---|
| **Giant Swat**: a backhand that clears a 4-block arc; aimed more than 50 degrees down it is the **Punt** (one target launched far) | 14, cd 1 s (Punt cd 6 s) |
| **Hammer Fist**: an overhead two-fist slam on one target, with a dust burst | 16, cd 5 s |
| **Stomp**: shockwave ring, knocks everything in 6 blocks off its feet | 15, cd 6 s |
| **Fault Line**: a stomp that splits the ground 12 blocks forward; mobs on the line are launched | 15, cd 9 s |
| **Grab & Throw**: lift a mob overhead (0.6 s) and hurl it; with no mob in reach, **Rip & Hurl** tears up the ground and throws it | 15, cd 8 s |
| **Thunder Clap** (ultimate): clap shockwave in a 10-block cone | 30, cd 60 s, 15 Blue |
| **Giant Stride**: a long leap; the landing shakes the ground | 12 in 5 blocks, cd 5 s |
| **Titan Drop**: leap high and slam down; crater shockwave within 8 blocks | 15, cd 10 s |
| **Size Surge**: one step bigger for 10 s (x1.3), +2 damage, Blue burns 3x as fast | cd 20 s |

**Aim (round 10, user: "giant man should be able to hit something in the air or on the ground or above them"):** every giant move
goes where the crosshair points (`GiantAim`): a ray from his eye; the enemy nearest it wins, within the move's hit radius plus a
6-degree cone and never behind a wall; else the block it meets; else the end of his reach (the move's reach plus 1.1 x his eye height).
Giant Swat hits a sphere there: looking up more than 20 degrees it is an uppercut slap, level the backhand, more than 50 down the Punt.
Grab picks fliers out of the air and throws in an arc onto the crosshair. The Thunder Clap cone runs down his look from his eyes. Stomp
lands as far toward the crosshair as his leg reaches. The client marks the target with a faint spark over its head.
**Destruction:** Stomp, Hammer Fist, Fault Line (a trench), Titan Drop and Rip & Hurl (the slab is torn out, the impact cratered)
break blocks with the Hulk's rules (`AntManTerrain` -> `HulkCombat.canBreakBlocks` / `breakable`: the Hulk block-breaking switch and
mobGriefing, no block entities, fluids, unbreakables or blocks harder than the Hulk's limit, `mayInteract` for spawn protection and
claims), the Hulk's drop rule, at most 64 blocks a hit.

V while giant is Full Size with half a second of dodged hits (the old Shrink Dodge). Radii grow with the square root of his size past
3x (`AntManAbilities.grow`). Grab & Throw can't lift anything over 0.6 of his height (bosses).

## Ants

GeckoLib models (the user asked for ant models, which overrides the player-model rule for regular mobs). Three-part body, six
jointed legs, elbowed antennae, mandibles. Animations: idle (antennae twitch), walk (alternating tripod gait), carry (food held
over the head), and for the carpenter ant fly (wings buzz). Bite (head lunge and mandible snap) plays once on each hit.
Round 9 (user: "the ants legs are just pointing up"): GeckoLib keeps a bone's Z rotation while mirroring X, so the generator's
leg Z rotations are flipped (`ZS` in `scratchpad/antman_assets_v01811.js`) and the leg yaws reversed (they crossed under the thorax). Footage: `docs/screenshots/v0.18.11/ant_man/ant_anims/`.

| Kind | Look | Size | Role |
|---|---|---|---|
| **Carpenter ant** | big, black, translucent wings | 0.14 blocks (2 px) long | Antony, the flying mount (a 1 px Ant-Man fits on his back) |
| **Bullet ant** | long, rust-brown, big stinger | 0.09 (1.5 px) | the Bullet Ant Sting |
| **Crazy ant** | small, dark grey-brown, long legs, jittery | 0.0625 (1 px) | the distraction (taunts mobs) |
| **Fire ant** | small, red-orange, darker abdomen | 0.0625 (1 px) | the Ant Swarm (sets on fire), and the wild anthill ants |

**Round 10** (user: "Make the ants in the mod 1 pixel big please same as the shrunken player"): the sizes above. Speeds stay in
blocks, they render out to 40 blocks (vanilla would cull a 1 px hitbox past a few) and have a 0.18 pick radius so they stay clickable.

**Like bees** (user: "make the ant go inside the ant hill ... similar to how bees act"): a wild ant fed by hand, or one that spots food
lying within 10 blocks (sweets first: sugar, berries, cookies, honey, melon, pumpkin pie), carries one item home and goes **inside**
the anthill: `AnthillBlockEntity` saves it and lets it out 20-30 s later. Ants inside count toward the colony's four, are saved with
the block, and come out angry at whoever breaks it (other ways of removing it just let them out). No chat message.

**The saturation bar:** each anthill has 0-100, saved. Sweets add 18 + nutrition/2 (max 26), other food 6 + nutrition (6-16). A full
bar grows ONE mushroom and empties: red with chance 0.15 + 0.7 x the sweet share of that bar, otherwise blue. Look at an anthill
within 6 blocks to see the bar as a small Meter under the crosshair (`AnthillHud`).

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

## Later

The Quantum Realm (sub-tiny, a dimension), Yellowjacket as a boss, the Wasp suit, Pym-shrunk blocks.

## Build notes (phase 1, v0.18.11)

Choices made while building, where this doc left room:

- **Not unique.** Any number of players can wear an Ant-Man suit at once (it is gear, like the Falcon wings).
- **Tiny jump is a normal jump** (no jump boost): with the camera at ant height a normal jump already feels huge.
- **H is the size key while suited.** The power selector (H for the Primary) waits until the suit comes off, the same as the Falcon.
- **Phase 2 placeholder:** Shift+C at normal and tiny size says "coming in a later update". Every Giant-Man key has a move (round 3).
- **Anthills** generate 1 in 24 chunks in plains, meadows, forests, savannas, taigas and dark forests.
- **Lang** lives in its own file (`assets/projecthero_antman/lang/en_us.json`) so the shared `en_us.json` needs no merge.
- **Resize trail (round 4):** an in-place shrink or grow (V, Shift+V, standing or walking) leaves about six copies, one per tick, using the
  Pym Leap's alpha and life (0.35 s, linear fade). Shrinking, the bigger copies fan out sideways across the viewer's screen; growing, the
  smaller copies step out beside the body, a little on the viewer's side, so the growing body can't hide them. Round 5 (user: "remove the wind sound effects... remove the particles aswell only keep the afterimages"): no particles or
  dust ring on any size change, and the sound is the films' own (`AntManSounds`: shrink = the bathroom scene 0:49.3, grow = the lab fight
  3:00.8, pitched 0.8 for Giant-Man). Ground-impact moves keep their effects.
- **Camera shake** for the Stomp, Thunder Clap and giant footsteps is in (a short S2C payload, players within 24 blocks).
- **Public** since 2026-12-25: no release gate, no preview condition on the recipes. The Guidebook no longer mentions the phase 2 ideas (Quantum Realm, Yellowjacket, the Wasp), which aren't built.
