# Mark 12 Wraith: nanotech suit-up

Status (2026-12-26): in the game since v0.18.11. The user approved the preview film ("I like the nanotechnology suit up build preview, build it
please") with one change: "make the skeleton like Grey nanotech underarmour". It is the first suit in the mod to use nanotech, as another way
to take the Mark 12 off and put it back on. Redone on 2026-12-27: 4 s each way in three phases, the under-armour as pixels on the skin (films: `docs/screenshots/v0.18.11/mk12_nanotech/redo/`).

**What it folds into:** a chest unit. Slim, dark navy, eight-sided, four claws, a small red reactor light and a red light bar under it, 3.7 x 5.2
model pixels and about 1 pixel thick, on the breastbone exactly where the suit's own reactor is. Everything can grow out from that one point.
The glow is the Mark 12's own red, not the films' blue. Everything hot (line tips, growing edges, seams) has a soft red halo in the game too (`NanoMesh.halos`).

## Suit-up (4.0 s from the tap to lit eyes)

Redone on 2026-12-27. The user: "it should take around 4 seconds to fully suit up and have 3 phases, the skeleton, the underarmour and then the armour on top ... maybe remake that part
[the under-armour] to be just pixels like a skin instead of the underarmour model so that it loads better ... it should take 4 seconds to unequip aswell". They saw the film and approved it: "Yes, looks right".

| Time (s) | What happens |
|---|---|
| 0.00-0.35 | The right hand taps the unit; its claws slide apart, the light flares |
| 0.35-1.30 | **Skeleton.** Thin grey lines lying flat on the skin and clothes (about half a skin pixel wide, no height: the user rejected thick 3D strands), with a short bright red tip where they still crawl. Every end is reached at about the same moment |
| 1.32-2.42 | **Under-armour**, nothing but pixels on the wearer's skin, 2 to a skin pixel: a pale pixel, then dark mesh, then the gunmetal panels, out from the lines. Finished at about 2.35. The eyes stay the wearer's own |
| 2.42-3.73 | **Armour.** The Mark 12's own texture in 148 plates, each growing from one edge with a glowing rim, then pressed down. The unit sinks into the chest and becomes the suit's reactor. Helmet last: nape, crown, sides, then the face closes |
| 3.75-4.00 | The eyes flicker, then light. The worn armour's own model takes over at 4.0 |

The cloak ripple at the end is gone (it made a long tail). The wearer is never frozen; only the arm pose is played.

## Suit-down (4.0 s)

| Time (s) | What happens |
|---|---|
| 0.00-1.55 | **Armour off.** The eyes go out; from the face, hands and feet towards the chest the plates break into scales that run along the lines into the chest. The unit rises out of the breastplate at 0.5 |
| 1.55-1.80 | The under-armour on its own |
| 1.80-2.68 | **Under-armour** goes, pixel by pixel, back into the lines |
| 2.68-3.58 | **Skeleton**, whole for a moment, then drawn in |
| 3.58-4.00 | The claws shut, the light dims; at 4.0 the four pieces change over into the unit |

## Quick version (combat)

The same clip from 0.30 s (no tap) at 2.2x speed: 1.7 s, the same three phases. Suit-down: 1.8 s. It plays when the wearer was hurt or hit something in the last 5 s, is being hunted,
or falls more than 3 blocks. Being hurt during a slow one speeds the rest of it up; nothing interrupts it.

## How it is built

Server, `ironman/nano/`:

* `NanoUnit`: folding, growing back, death, power loss. The unit is a saved attachment on the player (`NANO_UNIT`: the four pieces with all
  their data, energy and integrity stamped on them). The suit is in exactly one place at any time. Growing: all four pieces are worn from the
  first tick. Folding: they stay worn until 4.0 s, then all four move into the unit in one tick. A fold that is cut short leaves the suit on.
* `NanoClip`: the synced attachment every viewer draws and hears from (kind, start, moment of danger). No static state on the server.

Client, `client/ironman/nano/`:

* `NanoSkin`: the under-armour. `textures/entity/nano/underarmour.png` (and `_slim`) is laid out like a 128 x 128 skin: the first layer holds the finished under-armour, the second
  layer's place the bare mesh that comes first, clear pixels stay the wearer's own. It may be edited by hand; `scratchpad/v01811/mk12_nanotech/paint/paint.sh` painted it from the outlines of the 3D undersuit it replaced.
  When each pixel changes is worked out once per game as a list in the order of time, so a moment only touches the pixels that change in it. Only the changed part goes to the graphics card, at most 30 times a second.
  Skins up to 512 x 512 keep their own detail.
* `NanoSkinMixin`: the game draws the wearer's body as ever, with that copy of the skin, so light, hit flash and shadow are vanilla's. The hook sits in
  `LivingEntityRenderer.getRenderType`: with the user's modpack one at the return of `PlayerRenderer.getTextureLocation` was never reached.
* `NanoRig`: the movement as data and maths. `FRAME_LINES` (the skeleton as text), `CELLS` (6528 half pixels of the body; one shortest-path
  run from the lines gives each its place, parent and time), `PLATES` (148 rectangles of the suit's texels). All times are at its top. Built once, off the render thread.
* `NanoPainter`: works a moment out as pieces on the player's model parts, so they follow every pose. It runs on its own thread
  ("Project Hero nanotech", gone 10 s after the last clip). Faces turned away or walled in are left out, still plates are merged; past 24 blocks scales are twice as big.
* `NanoMesh`: a finished moment. The render thread only puts it in place. `NanoEye`: the part poses and the camera it was worked out for.
* `NanoBody`: what is kept per player while a clip runs: up to 60 moments a second for the world, 30 for the HUD figure, their skin and a small picture of the suit. If a moment
  is late, the one before it stays up. If it cannot be drawn at all, the suit goes on without the show. Let go when the clip ends, on log-out and on a resource reload.
* `NanoView`: the render layer, the pose, the view from inside (your own body with both hands raised, then the helmet closing over the
  screen), the unit. The worn armour's own model is hidden until 4.0 s and then takes over.
* `NanoSounds`: the preview's sound timetable, played from the clip's clock.
* `NanoShow`, `NanoLook`: the clip as it is drawn: whose suit, how fast, in which colours, which parts. The Era IV suits play this same clip through them
  (`docs/IRONMAN_ERA4_PLAN.md`); the Mk XII is speed 1 with the painter's own numbers. Changing a time in `NanoRig` changes all six suits.

### Why it closed the game, and what it costs now (2026-12-26)

The Iron Man HUD's small player drew the whole nanotech into the HUD's own buffer, up to 8 MB of it. When Windows had no memory left, that buffer could not grow.
The `OutOfMemoryError` was lost, and the next thing the HUD drew used the dead buffer: "Buffer has been freed". So:

* Every small figure in the HUD and the suit menus is drawn by `gui/HudDoll`, into buffers of its own. If it can't be drawn, only the figure is gone, for 10 s. New small figures go through it too.
* Nothing of the clip is worked out on the render thread, and nothing twice.

`scratchpad/v01811/mk12_nanotech/perf/run.sh` measures it in the finished jar with the modpack's mods (`perf`), refuses the HUD memory on purpose (`refuse`, `refuseall`: the old
build closes with the user's crash report, this one plays on), and cuts clips short in every way (`bugs`). It can't be a gametest: those have no screen. `perf/compare` puts old and new pictures side by side.

Before and after the redo of 2026-12-27, back to back in the same modpack and scene (`phases`, table by `perf/table.js`), whole frame in ms, average / slowest 5% / worst:

| From outside, everything loaded | Old | New |
|---|---|---|
| Just wearing the suit | 4.1 / 6.2 / 9.4 | 3.0 / 4.7 / 9.2 |
| Up: tap | 4.1 / 6.2 / 11.5 | 3.1 / 4.7 / 7.8 |
| Up: skeleton | 4.1 / 6.4 / 8.9 | 3.2 / 5.0 / 7.1 |
| Up: under-armour | 4.6 / 6.7 / 9.8 | 2.9 / 4.5 / 27.5 |
| Up: armour | 4.1 / 6.3 / 34.5 | 2.9 / 4.5 / 7.6 |
| Down: armour off | 4.9 / 7.5 / 28.8 | 3.3 / 5.0 / 10.8 |
| Down: under-armour | 4.9 / 7.3 / 9.0 | 2.6 / 4.0 / 7.8 |
| Down: skeleton | 4.3 / 6.8 / 14.6 | 2.8 / 4.4 / 7.5 |

"Just wearing" is the same code in both, so about 1 ms of the difference is the computer, not the redo. Read each phase against the "wearing" line of its own column: the old under-armour cost up to 0.8 ms
a frame on top, and 1.4 to 2.5 ms with two players at once; the new one costs nothing that can be measured. The background thread's work in that phase fell from 12-27% of a processor thread to 0-2%, and what goes
to the graphics card from 2.3-4 MB to 1 MB a second. The heaviest phase left was the armour breaking up; see the next paragraph.

**The armour breaking up** (the suit-down still lagged in the user's own game). Every scale was a block of its own. Now the resting armour and nearly all running scales are pixels of one 128x128 picture on two layers
(`NanoMesh.paint`, `NanoPainter.layers`, `NanoBody.picture`); only 1 scale in 14 is a loose block. `NanoBody.rehearse` runs that code in the background once per game start (about 0.7 s), before the first clip.
Measured without a window (`scratchpad/v01811/mk12_nanotech/perf/compare/Bench.java.txt`, 70 frames a second, body and HUD figure): faces per drawing 5,115 on average and 10,293 at most before, 453 and 910 now;
drawing per frame in the first suit-down 2.5-2.8 ms before (slowest 5% 5.7-6.2), 0.06-0.07 now (0.10-0.11); in the third 0.75-0.78 before, 0.05 now. `NanoSkin.rehearse` and `NanoView.practise` do the
same for the under-armour's pixels and the helmet's squares.

**In the user's kind of game it is not a clear win** (their mods, settings and a copy of their world, 2026-12-28; frame limit 70). The first suit-down after a start, four games per version, armour breaking up, old / new: typical frame
15.0-17.5 / 15.0-16.0 ms; slowest 5% 19.7-24.3 / 21.5-29.1; worst frame 61, 60, 72, 64 / 74, 51, 50, 40; frames over 25 ms 3, 3, 4, 4 / 5, 5, 3, 2. Other programs used 0-4 processor threads, once 8.5 (the old version's 72).
Later suit-downs (one long game each, before the under-armour's pixels were rehearsed): both typical 14 ms, no difference. Garbage collection ran in some of the new version's long frames; whether by chance is not known.

**The first suit-up after a start** hitched for another reason: Java loads classes the first time they are used. The worn suit's own model did that in the very frame it took over (75 ms). Now `NanoView.warm` draws its four
pieces into nothing while the unit still rests on the chest, one a tick, and `NanoPainter.load` / `NanoBody.load` practise in the background when the game starts. The worst frame at the hand-over is now 12-21 ms.
One frame of about 40 ms stays at the first tap (the Iron Man display starting up), and one of about 30 ms when the plates first break up (the game enlarges its shared index buffer). Each happens once per game start.

**On 4 processor threads** (both versions limited, one run each, an hour apart; average ms, old / new): just wearing 4.2 / 4.5, up under-armour 5.1 / 5.1, up armour 3.8 / 4.0, down armour off 4.0 / 4.2, down under-armour 5.8 / 3.6.
The two runs were an hour apart on a computer doing other things, so small differences mean nothing. Single frames of 50-190 ms came up in both versions, also while only wearing the suit (49 / 124), so these runs say nothing reliable about hitches.
The worst for the new version was the skeleton with two players: 193 ms, slowest 5% 84 ms (old 10 and 6.7). Not repeated, so not explained.

Measure with nothing else running: with other games and builds on the same computer the same frame was 510 ms. `why` prints what every slow frame was busy with, `THREADS=4` limits the whole game to so many processor threads.

The offline preview of the first version (`scratchpad/v01811/mk12_nanotech/`, own copies of the classes) still draws the old times and the old 3D undersuit.

## Rules in game

* **Choosing it:** hold H in the Mk XII, steer up: Nanotech. Sentry Mode and Cloak are left and right. Not while flying, not in a broken suit.
* **Wearing it:** the unit is a state of the wearer, not an item. It gives no armour and no powers. Any other armour can be worn; over a
  chestplate the unit sits further out. Tony's own arc reactor is hidden under it. Another Iron Man suit hides it.
* **Calling it back:** tap H with no suit on. It comes before parked and carried suits. The unit brings back only the suit folded into it.
  Other armour goes to the inventory, or to the feet when that is full.
* **While it grows:** the suit counts as worn from the first moment, and hits land (no suit-up immunity).
* **Integrity and energy:** kept exactly; the unit neither repairs nor charges.
* **Death:** without keepInventory the four pieces drop like worn armour (Curse of Vanishing counts). With it, the unit stays on. Dying while
  the suit grows or folds is dying in a worn suit.
* **Log-out, dimension change:** the unit is saved. Half-way through, the suit is simply worn.
* **Losing the Tony Stark power:** the unit gives the four pieces back.
* **Cloak:** folding ends a cloak first.

## Sounds

Cut from the user's reel with the tools of `docs/IRONMAN_SUITUP_SOUNDS.md` (same rights note). 14 new cuts in `sounds/ironman/suitup/`; exact times
in `sounds.js`.

| Cut | From |
|---|---|
| `nano_tap`, `nano_wake`, `nano_spread_1/2`, `nano_plate_3`, `nano_helmet` | 10:53-10:57, Stark taps the unit and the suit runs out, Endgame |
| `nano_crawl_1/2/3`, `nano_plate_1/2` | 9:07-9:09, plates crawl down the arm, Infinity War |
| `nano_form` | 10:02, cannon forms over the hand, Infinity War |
| `nano_off_1`, `nano_off_2` | 9:22 and 9:39, helmet melts away, Infinity War |

Held notes were filtered out and the cuts were checked on spectrograms, not by ear. `nano_off_2` keeps only its high end because there is speech under it.
The film also uses seven existing cuts (`reactor_on`, `lock`, `lock_heavy`, `faceplate_shut`). The slow shots play the sounds lower and longer.

`nano_wake_rev`, `nano_spread_rev` and `reactor_off` are the same cuts backwards, for the suit-down.

## Answered by the user's approval

1. It folds into a chest unit.
2. The unit does not call a Mark 12 that stands in Sentry Mode.
