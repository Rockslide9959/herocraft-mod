# Mark 12 Wraith: nanotech suit-up (design, preview only)

Status (2026-12-26): a preview film exists, no game code. The user asked to see it "before building it for real". This would be the first
suit in the mod to use nanotech, as another way to take the Mark 12 off and put it back on.

**What it folds into:** a chest unit. Slim, dark navy, eight-sided, four claws, a small red reactor light and a red light bar under it, 3.7 x 5.2
model pixels and about 1 pixel thick, on the breastbone exactly where the suit's own reactor is. Everything can grow out from that one point.
The glow is the Mark 12's own red, not the films' blue.

## Suit-up (4.06 s from the tap to the eyes)

| Time (s) | What happens |
|---|---|
| 0.00-0.38 | The right hand comes up and taps the unit; the wearer looks down at it |
| 0.40-0.56 | The unit wakes: its claws slide apart, the light flares |
| 0.58-1.56 | **Frame.** Raised, glowing lines run out with white-hot tips: collar bones, over the shoulders, spine with ribs, arms to four fingers, legs to the toes, a strut up the neck, jaw, temples, brow, nape, crown. Every end is reached at about the same moment, then one pulse of light runs down the whole frame |
| 1.52-2.47 | **Under-armour.** Dark scales half a pixel wide sprout from the lines. Each grows out of the scale before it, stands up, then lies down. Nearest the chest first, until the gaps close |
| 2.42-3.78 | **Plates.** The Mark 12's own texture in 148 plates. Each grows from one edge, its growing edge lifted 1 pixel with a glowing rim, then presses down; the joints light up once. The unit sinks into the chest (2.54-2.96) while the middle strip closes over it, and becomes the suit's reactor. Chest, back, arms and thighs, shins, hands, boots |
| 3.44-4.42 | **Helmet**, last: up from the nape, over the crown, round the sides; the face closes from its edges to the middle |
| 4.44 | The eyes flicker, then light |
| 4.74-5.49 | One ripple of the cloak runs from the boots to the head |

The wearer is never frozen; only the arm pose is played.

## Suit-down (2.7 s)

Not the suit-up backwards. The eyes go out (0.12). From the face, the hands and the feet towards the chest, the plates break into scales
(0.16-1.1), and the scales run along the surface to the nearest line and down the lines into the chest. The unit rises out of the breastplate
at 0.5. The under-armour pulls back into the lines (to 1.85), the lines draw back with white tips (1.72-2.46), the claws shut and the light dims
(2.46-2.7).

## Quick version (combat)

Same movement at 2.2x speed without the tap or the ripple, about 1.8 s. It plays when the wearer was hurt or hit something in the last 5 s.
Not in the film.

## How it is built

`scratchpad/v01811/mk12_nanotech/`:

* `NanoRig.java`: the movement as data and maths, no drawing. `FRAME_LINES` (the frame as text), `CELLS` (6528 scales; one shortest-path run
  from the lines gives each its place, parent and time), `PLATES` (rectangles of the suit's texels). Everything is a function of time.
  It uses the in-game boxes: base layer 0.05, outer layer 0.25, helmet 0.5. It checks itself: every texel has exactly one plate, no line jumps.
* `NanoFilm.java`: the software renderer. `sounds.js`: the sound cuts. `film.js`: the shots, the sound timeline, the frame sheet. `make_skin.js`: the wearer.

For the game, `NanoRig` moves over nearly as it is. The drawing goes in a render layer over the player's model parts, so it follows walking,
sneaking and flying. Things to solve there:

* **Player skin:** skin and its outer layer must be hidden scale by scale under finished scales; vanilla only hides whole parts. Draw the skin
  ourselves for the length of the suit-up (the preview does this).
* **Slim arms:** squeeze the arm faces by a pixel, as `SuperheroArmorRenderer` does.
* **Cost:** the preview's worst moment is 6528 blocks of 5 faces. Merge scales that lie still and cap how many full suit-ups play at once
  (far away: lines and plates only).
* **First person:** the lines, scales and plates on the arm. Needs its own short preview before it is built.
* **Hand-over:** the last frame is the normal armour's boxes and texels, so switching to the normal renderer should not show. To be checked in game.

## Rules in game (proposal)

* **Choosing it:** a third choice in the Mark 12's hold-H menu, beside Sentry Mode and Cloak: **Nanotech Unit**. The menu is being changed by
  another session (mk12-cloak); this adds one entry to whatever that ends up as.
* **Wearing it:** the unit is a state of the wearer, not an item. The four suit pieces are kept, with all their data, in a saved player
  attachment that is sent to everyone nearby, so nothing can be lost or duplicated by moving it. It gives no armour and no powers.
* **Calling it back:** tap H while the unit is on. It comes before parked suits and carried suits. It works in the air and while falling (quick version).
* **While it grows:** armour counts per finished area: chest at 2.9 s, limbs at 3.8 s, helmet at 4.4 s. Powers start when the eyes light.
* **Integrity and charge:** kept exactly. The unit does not repair the suit. Charge returns at the suit's normal idle rate, never faster.
  At 0 integrity the suit can't fold into the unit; the Emergency Exit works as it does now.
* **Other chest items:** the unit uses no armour slot, so a chestplate, Elytra or backpack can be worn. Under a chestplate it is hidden and only its light
  shows. Calling the suit puts the other armour in the inventory; with no free slots it is refused with a line, and nothing changes.
* **Death:** the four pieces drop like worn armour. With keep-inventory the unit stays on. Dying in the middle counts as wearing all four pieces.
* **Log-out:** in the middle of a suit-up it finishes at once (suit on), in the middle of a suit-down too (unit on). The unit is saved.
* **Sentry Mode:** a suit in the unit is not in the world, so it can't be a sentry, be lent or be called by others. Step out into Sentry Mode as before.
* **Cloak:** a cloaked wearer decloaks first; the ripple at the end is only for show.
* **Sneak + hold H:** in the unit, it puts the four pieces in the inventory.
* **Also needed:** Guidebook page, HUD line ("Wraith ready"), subtitles, gametests for all of the above.

## Sounds

Cut from the user's reel with the tools of `docs/IRONMAN_SUITUP_SOUNDS.md` (same rights note). 14 new cuts, not in the assets yet; exact times
in `sounds.js`.

| Cut | From |
|---|---|
| `nano_tap`, `nano_wake`, `nano_spread_1/2`, `nano_plate_3`, `nano_helmet` | 10:53-10:57, Stark taps the unit and the suit runs out, Endgame |
| `nano_crawl_1/2/3`, `nano_plate_1/2` | 9:07-9:09, plates crawl down the arm, Infinity War |
| `nano_form` | 10:02, cannon forms over the hand, Infinity War |
| `nano_off_1`, `nano_off_2` | 9:22 and 9:39, helmet melts away, Infinity War |

Held notes were filtered out and the cuts were checked on spectrograms, not by ear. `nano_off_2` keeps only its high end because there is speech under it.
The film also uses seven existing cuts (`reactor_on`, `lock`, `lock_heavy`, `faceplate_shut`). The slow shots play the sounds lower and longer.

## Open questions

1. Is the chest unit the right thing for it to fold into? (Pick: yes.)
2. Should the unit also be a way to put on a Mark 12 that stands somewhere in Sentry Mode? (Pick: no, only the suit that folded into it.)
