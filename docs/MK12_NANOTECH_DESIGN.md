# Mark 12 Wraith: nanotech suit-up

Status (2026-12-26): built for v0.18.11. The first version drew the skeleton and the under-armour as geometry; the user turned it down in the
game: "it creates thick skeleton models on the player and messes up with the players shadow, just make it look like a normal minecraft skin ...
work in pixels like pixel skeleton and then pixel underarmour and then the suit on top". So everything is painted skin pixels now.

**The rule:** nothing is drawn on the body but its own 64 x 64 textures. One texel is one skin pixel. No strands, plates or tips with thickness.

**What it folds into:** a chest unit, one flat box of 4 x 4 x 1 pixels in the style of the mod's arc reactor. Its red core lies where the suit's
own reactor is.

## Suit-up (4.06 s from the tap to the eyes)

| Time (s) | What happens |
|---|---|
| 0.00-0.38 | The right hand comes up and taps the unit; the wearer looks down at it |
| 0.40 | The unit's core lights up |
| 0.58-1.53 | **Pixel skeleton.** Grey one-pixel lines (three greys, a lighter pixel leading each) run out from the unit: collar bones, ribs, spine, arms to the fingers, legs to the toes, jaw, skull. The wearer's own skin shows between them |
| 1.40-2.4 | **Pixel under-armour.** A hand-drawn graphite and gunmetal skin fills in from the lines: chest and belly panels, shoulders, ribbed joints, forearms, thighs, knees, shins, boots, gloves, a segmented spine, a mask through which the wearer's eyes look out, a few dim red pixels |
| 2.42-3.84 | **The suit.** The worn Mk XII's own texture appears texel by texel on its normal armour layer, from the reactor outwards, behind a line of red pixels |
| 3.52-4.15 | The helmet, last: up from the neck; the face shuts from its rim to the eyes |
| 4.44 | The eyes flicker, then light. From here it is the worn suit, nothing changes over |

Suit-down (2.7 s): the eyes go out (0.12), the suit runs back from the head, hands and feet to the chest (0.2-1.15), the under-armour after it
(to 1.85), the skeleton draws back into the unit (1.72-2.42), and the core dims (2.46-2.7).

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

* `NanoPixels`: the whole look, without any game classes. It knows where every texel lies on the body and how far it is from the unit along the
  body (one shortest-path run over neighbouring texels); that is the order things grow in. For a moment of the clip it paints the wearer's skin
  (second layer included: a hair or jacket pixel carries the skeleton and is gone once the under-armour has its place) and the suit's texture.
* `textures/entity/ironman_nano/`: `nano_bones`, `nano_under` (each also `_slim`), `nano_unit`, `nano_unit_light`. They come from the drawings in
  `scratchpad/v01811/mk12_nanotech/pixel/art.js` (rows of palette digits) and `unit.js`.
* `NanoView`: hands the game those pictures. The skin goes in through `NanoSkinMixin` (`PlayerRenderer.getTextureLocation`), the suit through
  `SuperheroArmorRenderer.getRenderType` and its lights through `IronManSuitGlowLayer`. So the game's own render types, normals, light, hurt flash and
  shadow apply, and no extra shapes exist. Three small textures per player while a clip runs, repainted at most 40 times a second and freed after it.
  Also the pose, the unit's box and the view from inside.
* `NanoSounds`: the preview's sound timetable, played from the clip's clock.

`pixel/strip.sh` paints any moments of the clip from the game's own class, on any skin, without starting the game (`view.js` has the game's entity light).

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
