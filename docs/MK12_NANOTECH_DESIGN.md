# Mark 12 Wraith: nanotech suit-up

Status (2026-12-26): in the game since v0.18.11. The user approved the preview film ("I like the nanotechnology suit up build preview, build it
please") with one change: "make the skeleton like Grey nanotech underarmour". It is the first suit in the mod to use nanotech, as another way
to take the Mark 12 off and put it back on.

**What it folds into:** a chest unit. Slim, dark navy, eight-sided, four claws, a small red reactor light and a red light bar under it, 3.7 x 5.2
model pixels and about 1 pixel thick, on the breastbone exactly where the suit's own reactor is. Everything can grow out from that one point.
The glow is the Mark 12's own red, not the films' blue.

## Suit-up (4.06 s from the tap to the eyes)

| Time (s) | What happens |
|---|---|
| 0.00-0.38 | The right hand comes up and taps the unit; the wearer looks down at it |
| 0.40-0.56 | The unit wakes: its claws slide apart, the light flares |
| 0.58-1.56 | **Skeleton.** Strands of overlapping gunmetal scales, with real thickness and only a faint light at the tips, run out: collar bones, over the shoulders, spine with ribs, arms to four fingers, legs to the toes, a strut up the neck, jaw, temples, brow, nape, crown. Every end is reached at about the same moment |
| 1.52-2.4 | **Under-armour**, an engineered undersuit (user approved 2026-12-26: "Yes, the new underarmour looks right"). Black hex mesh grows out of the strands as small scales, lies down and draws tight to the body (waist, elbows, wrists, knees, ankles, neck). Ribbed bands on the joints; gunmetal panels with dark seams slide out from the strands and lock on top (collar and chest frame, shoulders, forearms, thighs, kneecaps, shins, boots with soles, back, segmented spine, knuckles and fingers); round actuators on shoulders, elbows, hips, knees and ears; eight dim red strips; a cowl with brow, nose ridge, cheeks, jaw, breather and open eyes. The strands stay as thin channels. The plates press the panels flat as they close |
| 2.42-3.78 | **Plates.** The Mark 12's own texture in 148 plates. Each grows from one edge, its growing edge lifted 1 pixel with a glowing rim, then presses down; the joints light up once. The unit sinks into the chest (2.54-2.96) while the middle strip closes over it, and becomes the suit's reactor. Chest, back, arms and thighs, shins, hands, boots |
| 3.44-4.42 | **Helmet**, last: up from the nape, over the crown, round the sides; the face closes from its edges to the middle |
| 4.44 | The eyes flicker, then light |
| 4.74-5.49 | One ripple of the cloak runs from the boots to the head |

The wearer is never frozen; only the arm pose is played.

## Suit-down (2.7 s)

Not the suit-up backwards. The eyes go out (0.12). From the face, the hands and the feet towards the chest, the plates break into scales
(0.16-1.1), and the scales run along the surface to the nearest line and down the lines into the chest. The unit rises out of the breastplate
at 0.5. The under-armour pulls back into the lines (to 1.85), the strands draw back (1.72-2.46), the claws shut and the light dims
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
* `NanoSuitBodyMixin`: vanilla's own body is not drawn while a clip runs. The undersuit is tighter than the body's boxes, so `NanoPainter` draws the skin that still shows, hit flash included.
* `mark_12.png`: 18 pale grey pixels at the collar and inner armpits looked like gaps in the finished suit; they are dark now.
* `NanoRig`: the movement as data and maths, from the preview. `FRAME_LINES` (the skeleton as text), `CELLS` (6528 scales; one shortest-path
  run from the strands gives each its place, parent and time), `PLATES` (148 rectangles of the suit's texels). Built once, off the render thread.
* `NanoPainter`: draws a frame on the player's own model parts, so it follows every pose. White texture, the colours in the vertices. The
  wearer's outer skin layer is drawn texel by texel until it is covered. Faces turned away are skipped; past 24 blocks scales are twice as big.
* `NanoView`: the render layer, the pose, the view from inside (your own body with both hands raised, then the helmet closing over the
  screen), the unit. The worn armour's own model is hidden until 5.0 s and then takes over.
* `NanoSounds`: the preview's sound timetable, played from the clip's clock.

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
