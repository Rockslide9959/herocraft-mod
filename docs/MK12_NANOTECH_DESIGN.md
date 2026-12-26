# Mark 12 Wraith: nanotech suit-up

Status (2026-12-26): in the game since v0.18.11. The user approved the preview film ("I like the nanotechnology suit up build preview, build it
please") with one change: "make the skeleton like Grey nanotech underarmour". It is the first suit in the mod to use nanotech, as another way
to take the Mark 12 off and put it back on.

**What it folds into:** a chest unit. Slim, dark navy, eight-sided, four claws, a small red reactor light and a red light bar under it, 3.7 x 5.2
model pixels and about 1 pixel thick, on the breastbone exactly where the suit's own reactor is. Everything can grow out from that one point.
The glow is the Mark 12's own red, not the films' blue. Everything hot (line tips, growing edges, seams) has a soft red halo in the game too (`NanoMesh.halos`).

## Suit-up (4.06 s from the tap to the eyes)

| Time (s) | What happens |
|---|---|
| 0.00-0.38 | The right hand comes up and taps the unit; the wearer looks down at it |
| 0.40-0.56 | The unit wakes: its claws slide apart, the light flares |
| 0.58-1.56 | **Skeleton.** Thin grey lines lying flat on the skin and clothes (about half a skin pixel wide, no height: the user rejected the thick 3D strands on 2026-12-26), with a short bright red tip where they still crawl: collar bones, over the shoulders, spine with ribs, arms to four fingers, legs to the toes, jaw, temples, brow, nape, crown. Every end is reached at about the same moment |
| 1.52-2.4 | **Under-armour**, an engineered undersuit (user approved 2026-12-26: "Yes, the new underarmour looks right"). Drawn in square pixels, 2 to a skin pixel (user 2026-12-26: "make it more pixelated but keep it looking basically the same"; `NanoUndersuit.GRID`): stepped edges, flat shades, heights in steps of 1/8. Dark mesh (a light and dark check) grows out of the lines as small scales and takes them in, lies down and draws tight to the body (waist, elbows, wrists, knees, ankles, neck). Ribbed bands on the joints; gunmetal panels with dark seams slide out and lock on top (collar and chest frame, shoulders, forearms, thighs, kneecaps, shins, boots with soles, back, segmented spine, knuckles and fingers); round actuators on shoulders, elbows, hips, knees and ears; eight dim red strips; a cowl with brow, nose ridge, cheeks, jaw, breather and open eyes. No line lies over it, and the panels stay close to the body so the outline is still a player's. The plates press the panels flat as they close |
| 2.42-3.78 | **Plates.** The Mark 12's own texture in 148 plates. Each grows from one edge, its growing edge lifted 0.7 pixel with a glowing rim, then presses down; the joints light up once. The unit sinks into the chest (2.54-2.96) while the middle strip closes over it, and becomes the suit's reactor. Chest, back, arms and thighs, shins, hands, boots |
| 3.44-4.42 | **Helmet**, last: up from the nape, over the crown, round the sides; the face closes from its edges to the middle |
| 4.44 | The eyes flicker, then light |
| 4.74-5.49 | One ripple of the cloak runs from the boots to the head |

The wearer is never frozen; only the arm pose is played.

## Suit-down (2.7 s)

Not the suit-up backwards. The eyes go out (0.12). From the face, the hands and the feet towards the chest, the plates break into scales
(0.16-1.1), and the scales run along the surface to the nearest line and along the lines into the chest, a thin loose swarm. The unit rises out of the breastplate
at 0.5. The under-armour pulls back into the lines (to 1.85), the lines draw back (1.72-2.46), the claws shut and the light dims
(2.46-2.7).

## Quick version (combat)

The same clip from 0.52 s (no tap) at 2.2x speed: 1.8 s. It plays when the wearer was hurt or hit something in the last 5 s, is being hunted,
or falls more than 3 blocks. Being hurt during a slow one speeds the rest of it up; nothing interrupts it.

## How it is built

Server, `ironman/nano/`:

* `NanoUnit`: folding, growing back, death, power loss. The unit is a saved attachment on the player (`NANO_UNIT`: the four pieces with all
  their data, energy and integrity stamped on them). The suit is in exactly one place at any time. Growing: all four pieces are worn from the
  first tick. Folding: they stay worn until 2.7 s, then all four move into the unit in one tick. A fold that is cut short leaves the suit on.
* `NanoClip`: the synced attachment every viewer draws and hears from (kind, start, moment of danger). No static state on the server.

Client, `client/ironman/nano/`:

* `NanoUndersuit`: the undersuit's pieces as outlines on the body's faces, and their timing. One file for the game and the preview (`scratchpad/v01811/mk12_nanotech/`), only the package line differs: change both.
* `NanoSkinMixin` and `NanoBody.skin`: the game draws the wearer's own body as ever, so its light, hit flash and shadow are vanilla's. Its skin is a copy with holes where the nanotech covers it, because the undersuit is tighter than the body; only repainted when the holes change. (Drawing the skin ourselves gave the grey smudge on the face.) The hook sits in `LivingEntityRenderer.getRenderType`: with the user's modpack one at the return of `PlayerRenderer.getTextureLocation` was never reached.
* `NanoRig`: the movement as data and maths, from the preview. `FRAME_LINES` (the skeleton as text), `CELLS` (6528 scales; one shortest-path
  run from the lines gives each its place, parent and time), `PLATES` (148 rectangles of the suit's texels). Built once, off the render thread.
* `NanoPainter`: works a moment out as pieces on the player's model parts, so they follow every pose. It runs on its own thread
  ("Project Hero nanotech", gone 10 s after the last clip). Faces turned away or walled in are left out, still plates and mesh are merged; past 24 blocks scales are twice as big.
* `NanoMesh`: a finished moment. The render thread only puts it in place. `NanoEye`: the part poses and the camera it was worked out for.
* `NanoBody`: what is kept per player while a clip runs: up to 60 moments a second for the world, 30 for the HUD figure, and two small pictures. If a moment
  is late, the one before it stays up. If it cannot be drawn at all, the suit goes on without the show. Let go when the clip ends, on log-out and on a resource reload.
* `NanoView`: the render layer, the pose, the view from inside (your own body with both hands raised, then the helmet closing over the
  screen), the unit. The worn armour's own model is hidden until 5.0 s and then takes over.
* `NanoSounds`: the preview's sound timetable, played from the clip's clock.

### Why it closed the game, and what it costs now (2026-12-26)

The Iron Man HUD's small player drew the whole nanotech into the HUD's own buffer, up to 8 MB of it. When Windows had no memory left, that buffer could not grow.
The `OutOfMemoryError` was lost, and the next thing the HUD drew used the dead buffer: "Buffer has been freed". So:

* Every small figure in the HUD and the suit menus is drawn by `gui/HudDoll`, into buffers of its own. If it can't be drawn, only the figure is gone, for 10 s. New small figures go through it too.
* Nothing of the clip is worked out on the render thread, and nothing twice.

`scratchpad/v01811/mk12_nanotech/perf/run.sh` measures it in the finished jar with the modpack's mods (`perf`), refuses the HUD memory on purpose (`refuse`, `refuseall`: the old
build closes with the user's crash report, this one plays on), and cuts clips short in every way (`bugs`). It can't be a gametest: those have no screen. `perf/compare` puts old and new pictures side by side.

| First clips after the game starts, ms (typical / slowest 5%) | Whole frame, old | new | World + HUD drawing, old | new |
|---|---|---|---|---|
| Suit-up, third person | 21.7 / 35.5 | 12.9 / 18.2 | 7.6 + 8.5 | 4.3 + 3.8 |
| Suit-down, third person | 14.6 / 33.2 | 12.3 / 17.7 | 5.0 + 6.0 | 4.0 + 3.4 |
| Suit-up, first person | 13.1 / 22.2 | 12.2 / 17.6 | 4.8 + 4.9 | 4.1 + 3.7 |
| Suit-down, first person | 13.1 / 36.2 | 10.9 / 16.5 | 4.9 + 5.2 | 3.3 + 3.2 |

Wearing the finished suit and its HUD costs as much as the new clip. The first suit-up after a start still has a few long frames (the suit's HUD and sounds load); the later ones had none.
The offline preview (`scratchpad/v01811/mk12_nanotech/`) still works for trying out changes to the movement.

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
* **Cloak:** folding ends a cloak first; the ripple at the end is only for show.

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
