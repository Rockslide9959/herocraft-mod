# Saiyan: the Vegeta path (v0.18.7)

User-approved design, built 2026-12-14. Code: `saiyan/SaiyanPath`, `saiyan/kit/VegetaKit`, `saiyan/SaiyanUltraEgo`,
client `saiyan/SaiyanPathScreen`. Tests: `SaiyanVegetaPathGameTests`. The general Saiyan rules are in `SAIYAN_DESIGN.md`.

## Choosing the path

- After winning **Vegeta's Saiyan Blood trial** (`trial/VegetaTrial.won` -> `SaiyanPath.offer`; v0.18.7 user: 65 damage in 25 s, he dodges 40%; see SAIYAN_DESIGN.md) the shared **grant chooser**
  (`hero/GrantChoices`, `SaiyanGrantChooser`) shows two cards: **Kakarot's path** (Goku, the existing kit) or **the Prince's path**
  (Vegeta). `/projecthero power grant saiyan` opens the same cards (the chooser framework routes the command);
  `/projecthero power grant saiyan <player> goku|vegeta` (aliases kakarot / prince) names it.
- Until the player picks they are on Kakarot's path. The choice stays pending (saved) and reopens on join,
  `/projecthero power choose`, or sneak + Guidebook. Once made it is not asked again.
- Stored in `SaiyanState.progress["path"]` (1 = Vegeta, absent = Goku), synced with the state. No codec change.
  Saiyans from before this update are on Kakarot's path.
- Test command: `/projecthero power tune saiyan path goku|vegeta|ask` (`ask` reopens the cards).
- Picking the Prince's path turns on Vegeta's hair (`HAIR_VEGETA`); it can be changed in the N looks menu.

## The Prince's moves

Everything not listed is the same on both paths. **Instant Transmission stays.** Keys unchanged (no H/N moves).

| Key | Kakarot | The Prince | Numbers |
|---|---|---|---|
| hold G (Base, SSJ3, Mastered) | Kamehameha | **Galick Gun** (purple) | Kamehameha's code and numbers; pose: both hands pulled back at the side, thrust forward |
| X while charging G | Instant Kamehameha | Instant Galick Gun | same move |
| hold Z (Base) | Spirit Bomb | **Final Flash** | huge yellow beam (half-width 3, 64 long); at least 3 s charge, up to 10 s; 150-300 from a short charge, ~3.5x full; 2x push; 3 min cooldown (the Spirit Bomb's). Pose: arms spread wide, palms slam together forward |
| tap Z (Base) | Power Pole Strike | **Dirty Fireworks** | aim at a target within 20: it bursts, 13-26 in r 2.5, 10 s |
| tap Z (SSJ3) | Dragon Fist | **Big Bang Attack** | fast one-palm blast, reach 50, bursts in a sphere: 24-48 at the heart, half at r 6; 20 s |
| tap Z (SSJ4) | Dragon Fist Explosion | **Primal Big Bang** | 25-50, r 7, 15 s |
| hold G (SSJ / Full Power) | Super Kamehameha | Super Galick Gun | 24-48, 25 s |
| hold G (SSJ2) | Lightning Kamehameha | Lightning Galick Gun | 25-50 + chain 4, 25 s |
| hold G (SSJ4) | 10x Kamehameha | Final Shine Attack (green) | 26-52, 25 s |
| hold G (God) | God Kamehameha | God Galick Gun (through walls) | 27-54, 25 s |
| hold G (Blue) | Blue Kamehameha Surge | Blue Galick Gun Surge | 28-56, 30 s |

All the beams keep the beam rules: `BeamClash.report` every live tick (the shared `SaiyanKitKi.tickBeam`), the clash
renderer's hide, and **30% slower while charging and firing**.

## The Prince's forms

SSJ1, SSJ2, SSJ3, SSJ4, God, Blue, **Blue Evolved**, **Ultra Ego**. Great Ape as before.

- **No Kaioken at all** (no x-steps, no Blue Kaioken) and **no Ultra Instinct**. Nothing replaces Kaioken: H goes
  Base -> SSJ on his ladder.
- **Super Saiyan Blue Evolved** (`SSB_EVOLVED`): 90% Power, shrugs off 85% (Blue: 80% / 80%), drains 1.75 Ki/s,
  cooldowns 15% shorter than Blue's, **no health drain**, heals normally. Darker deeper blue hair and a bigger, rougher
  deep-blue aura with arcs. Unlocks the way Blue Kaioken does (15 min in Blue), same clock. Z keys = Blue's three
  (Meteor Crash, Blue Ki Nova, Blue Blink Barrage); hold G = **Evolved Galick Cannon** (30-60, widest, 30 s).
- **Ultra Ego** (`ULTRA_EGO`), the ultimate: violet aura, magenta hair, **no eye glow** (the fullbright
  `ultra_ego_eyes.png` overlay in `ApeClient.Eyes` was removed in v0.18.8, user: "remove the eye glow on ultra ego";
  the skin's own eyes show). Unlocks where Ultra Instinct does
  for Goku (the secret "calm beyond anger" trial) once Blue is unlocked. 85% Power, shrugs off 70% bare, drains 2 Ki/s.
  **Never auto-dodges.** Every hit taken from someone else (at most one per 5 ticks) adds a stack: +5% Power and +2% toughness each,
  capped at 10 (+50% Power, 90% shrug-off; was +3% / +30% and a flat 65% before 2026-12-17, user). Toughness is
  `SaiyanUltraEgo.tough` = 0.70 + 0.02 x stacks, capped 0.90, applied in `SaiyanDamage.toughen` (after difficulty scaling,
  once a hit); the 100 per-hit cap still applies to his own hits after every bonus. After 4 s unhit they fade one a second. Stacks show as a **Meter** ("Ego") over the Ki bar.
  No low-health gate, no Energy Cell. **Exhaustion meter (v0.18.7, user: "give it exhaustion ... make it last as long as ultra
  instinct")**: fills for as long as Mastered UI's full Ki bar lasts (`SaiyanUltraEgo.strainMax` = max Ki / 2.25 x 20 ticks: 889 at
  100 Ki, 1778 at 200), read off the form's start time; a **Meter** "Exhaustion" with the time left, under the Ego stacks. Full, or Ki
  out, or **Shift+H** (still allowed): Base, Exhausted 15 s and the staged 5-minute recovery (SAIYAN_DESIGN.md, Ultra Instinct section). Moves: tap Z **Destruction Strike** (blink, 50-100
  through armour, 12 s), hold Z **Ultra Ego Burst** (pay 4 HP, r 8 blast 45-90, +3 stacks, 15 s), Shift+Z
  **Ego Blitz** (blink through 4 times, 10-20 each, 12 s), hold G **Destruction Galick Gun** (50-100, 25 s).
- **Great Ape:** the Prince controls it straight away. No Chain Break surges, no rampage. (Summoning it from the wheel
  still goes through the Power Ball, which is a summon minigame, not a control one.)
- Switching path with the test command drops a form the new path doesn't allow back to Base and clears Ego stacks.

## Super Saiyan 4 hair (v0.18.7)

User: "vegetas super saiyan 4 hair is still suppose to have the front locks and the long back hair like gokus super saiyan 4 hair".
`veg_ssj4` = Vegeta's GT flame (his widow's peak and the approved hairline untouched) + every Goku SSJ4 lock cube at or below y 11
(half pixels, head 0-16) that he doesn't already fill, in his ramp: the temple locks past the chin and the long mane down the back.
Built in `scratchpad/saiyan_hair_v2/HairLab.java` (`gokuSsj4Locks`). Trial Vegeta only wears `veg_base`, so it is unaffected.
Stills: `docs/screenshots/v0.18.7/vegeta_ssj4_hair/`.

## Damage (v0.18.7, matched to Thor)

At 100% Power the strikes sit near Thor's abilities (up to 30) and the areas, big hitters and form beams near his ultimates (45-60), the
lower forms below the higher. Ultra Instinct -Sign-, Mastered UI and Ultra Ego: 70-100. No hit over 60 (`SaiyanKitConfig.MAX_HIT`, Thor's
`MAX_HIT`), 100 in those three forms, after every bonus. The Spirit Bomb (500-1000) and Final Flash (150-300) are left as the user set them.

v0.18.7: the left-click combo is the shared `SaiyanKitConfig.PUNCH` / `FINISHER`, scaled by 15/12.6 so Super Saiyan Blue punches
15 (the Kryptonian's punch); Vegeta's forms read it at their Power % like Goku's. Ladder table: `SAIYAN_DESIGN.md`, Power %.

## Where it shows

HUD key boxes and the move list (path-aware ids), the Ego Meter, the form wheel and "next to unlock" (path-aware
ladders), the I menu's Forms tab (only your path's forms and moves; with no player both), the Guidebook Saiyan
chapter ("Kakarot's path or the Prince's path", Blue Evolved, Ultra Ego, the Prince's control rows).
