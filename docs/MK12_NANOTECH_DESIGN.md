# Mark 12 Wraith: nanotech

In the game since v0.18.11. It is Tony's first and simplest nanotech, a third way to take the Mark 12 off (next to Sentry Mode and Cloak): the suit dissolves into the
clothes you are wearing, and a tap of H brings it back. No chest unit; that belongs to the Mk XVI to XX (`docs/IRONMAN_ERA4_PLAN.md`).

**How it got here.** Two earlier versions ran the suit in and out of a chest unit, the second in three phases of 4 s in all. The user, 2026-12-28: "the mark 12 suitup still seems to
lag out the world [...] this suit was his first version of nanotech, so make it so that it doesnt go back into a chest housing unit, make it so that maybe it dissipates into clothes or something,
maybe make it unable to do nanotech then just remove that feature entirely". This is the clothes version. If it still lags for them, nanotech comes off the Mk XII altogether.

## What you see (1.5 s each way)

* **Off:** patches of two by two skin pixels glint in the Mk XII's red, then the clothes under them show, red for a moment. Hands, feet and the top of the head go first, then the
  arms, legs and body towards the chest; the reactor is last. The arms open a little and the head comes up.
* **On:** the same the other way round, from the reactor outwards.
* **In a fight** (hurt or hit something in the last 5 s, hunted, or falling more than 3 blocks) 2.2 times as fast: 0.7 s. Being hurt on the way speeds up the rest.
* **First person:** the hand does the same, with the sleeve underneath. The helmet's display is dark until the suit is whole, and from the first moment it goes.

## How it is built

**The rule: it costs nothing.** The game draws the player and the worn suit exactly as it always does, once each. Only the pictures they are drawn with are swapped: the suit's and its lights' with patches
missing, and the wearer's skin with the clothes (second layer) missing where the suit still covers them. No pieces, no particles, no transparency, no thread, nothing built during the clip.

* `client/ironman/nano/WraithShift`: which patch goes when (`turn`, worked out once off the render thread at the game's start), 36 pictures per texture (`Frames`), made two a tick while the suit
  is worn or packed and long before a clip, the clip's step, pose and sounds. Battered suits and skins up to 256 x 256 keep their detail. Pictures are let go on log-out and on a resource reload.
  If a picture is not there the plain texture shows, and the suit changes at the end of the clip.
* Where the pictures come in: `SuperheroArmorRenderer.getRenderType` (suit), `IronManSuitGlowLayer` (lights), `NanoSkinMixin` through `NanoView.skin` (skin), `PlayerModelMixin` (the skin shows under the
  worn armour during the clip), `NanoHandMixin` and `IronManFirstPersonGauntlets` (first person).
* `ironman/nano/NanoUnit` (server): the four pieces with all their data are a saved attachment on the player (`NANO_UNIT`). The suit is in exactly one place at any time. Coming back: all four are worn from the
  first tick. Dissolving: they stay worn until 1.5 s, then all four move in one tick. If it is cut short the suit stays on. `SHIFT` is the length of the clip.
* `NanoClip`: the synced attachment every viewer draws and hears from (kind, start, moment of danger).

Measuring and filming: `scratchpad/v01811/mk12_nanotech/` (`perf/run.sh`, `pack_film.sh`), in the finished jar with the modpack's mods and a copy of the user's world.

@@MEASURED@@

## Rules in game

* **Choosing it:** hold H in the Mk XII, steer up: Nanotech. Sentry Mode and Cloak are left and right. Not while flying, not in a broken suit.
* **Packed:** a state of the wearer, not an item. Nothing shows, it gives no armour and no powers, and any other armour can be worn. Tony's own arc reactor shows as ever.
* **Calling it back:** tap H with no suit on. It comes before parked and carried suits. It brings back only the suit you dissolved.
  Other armour goes to the inventory, or to the feet when that is full.
* **While it comes back:** the suit counts as worn from the first moment, and hits land (no suit-up immunity).
* **Integrity and energy:** kept exactly; packed, it neither repairs nor charges.
* **Death:** without keepInventory the four pieces drop like worn armour (Curse of Vanishing counts). With it, you keep it. Dying while
  the suit comes or goes is dying in a worn suit.
* **Log-out, dimension change:** the packed suit is saved. Half-way through, the suit is simply worn.
* **Losing the Tony Stark power:** you get the four pieces back.
* **Cloak:** dissolving ends a cloak first.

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
The Mk XII itself uses six cues (`NanoSounds.SHIFT_ON`, `SHIFT_OFF`); the rest of the cuts belong to the Mk XVI to XX.
