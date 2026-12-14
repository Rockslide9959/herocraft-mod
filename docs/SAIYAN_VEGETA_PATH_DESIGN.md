# Saiyan: the Vegeta path (v0.18.7)

User-approved design, built 2026-12-14. Code: `saiyan/SaiyanPath`, `saiyan/kit/VegetaKit`, `saiyan/SaiyanUltraEgo`,
client `saiyan/SaiyanPathScreen`. Tests: `SaiyanVegetaPathGameTests`. The general Saiyan rules are in `SAIYAN_DESIGN.md`.

## Choosing the path

- After winning **Vegeta's Saiyan Blood trial** (`trial/VegetaTrial.won` -> `SaiyanPath.offer`) the shared **grant chooser**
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
| tap Z (Base) | Power Pole Strike | **Dirty Fireworks** | aim at a target within 20: it bursts, 22-44 in r 2.5, 10 s |
| tap Z (SSJ3) | Dragon Fist | **Big Bang Attack** | fast one-palm blast, reach 50, bursts in a sphere: 45-90 at the heart, half at r 6; 20 s |
| tap Z (SSJ4) | Dragon Fist Explosion | **Primal Big Bang** | 30-60, r 7, 15 s |
| hold G (SSJ / Full Power) | Super Kamehameha | Super Galick Gun | 45-90, 25 s |
| hold G (SSJ2) | Lightning Kamehameha | Lightning Galick Gun | 48-96 + chain 4, 25 s |
| hold G (SSJ4) | 10x Kamehameha | Final Shine Attack (green) | 45-90, 25 s |
| hold G (God) | God Kamehameha | God Galick Gun (through walls) | 50-100, 25 s |
| hold G (Blue) | Blue Kamehameha Surge | Blue Galick Gun Surge | 60-120, 30 s |

All the beams keep the beam rules: `BeamClash.report` every live tick (the shared `SaiyanKitKi.tickBeam`), the clash
renderer's hide, and **30% slower while charging and firing**.

## The Prince's forms

SSJ1, SSJ2, SSJ3, SSJ4, God, Blue, **Blue Evolved**, **Ultra Ego**. Great Ape as before.

- **No Kaioken at all** (no x-steps, no Blue Kaioken) and **no Ultra Instinct**. Nothing replaces Kaioken: H goes
  Base -> SSJ on his ladder.
- **Super Saiyan Blue Evolved** (`SSB_EVOLVED`): 90% Power, shrugs off 85% (Blue: 80% / 80%), drains 1.75 Ki/s,
  cooldowns 15% shorter than Blue's, **no health drain**, heals normally. Darker deeper blue hair and a bigger, rougher
  deep-blue aura with arcs. Unlocks the way Blue Kaioken does (15 min in Blue), same clock. Z keys = Blue's three
  (Meteor Crash, Blue Ki Nova, Blue Blink Barrage); hold G = **Evolved Galick Cannon** (70-140, widest, 30 s).
- **Ultra Ego** (`ULTRA_EGO`), the ultimate: violet aura, magenta hair and eyes. Unlocks where Ultra Instinct does
  for Goku (the secret "calm beyond anger" trial) once Blue is unlocked. 85% Power, shrugs off only 65%, drains 2 Ki/s.
  **Never auto-dodges.** Every hit taken from someone else (at most one per 5 ticks) adds a stack: +3% Power each,
  capped at 10 (+30%). After 4 s unhit they fade one a second. Stacks show as a **Meter** ("Ego") over the Ki bar.
  No low-health gate, no Energy Cell, can power down by hand. Moves: tap Z **Destruction Strike** (blink, 50-100
  through armour, 12 s), hold Z **Ultra Ego Burst** (pay 4 HP, r 8 blast 45-90, +3 stacks, 15 s), Shift+Z
  **Ego Blitz** (blink through 4 times, 12-24 each, 12 s), hold G **Destruction Galick Gun** (65-130, 25 s).
- **Great Ape:** the Prince controls it straight away. No Chain Break surges, no rampage. (Summoning it from the wheel
  still goes through the Power Ball, which is a summon minigame, not a control one.)
- Switching path with the test command drops a form the new path doesn't allow back to Base and clears Ego stacks.

## Where it shows

HUD key boxes and the move list (path-aware ids), the Ego Meter, the form wheel and "next to unlock" (path-aware
ladders), the I menu's Forms tab (only your path's forms and moves; with no player both), the Guidebook Saiyan
chapter ("Kakarot's path or the Prince's path", Blue Evolved, Ultra Ego, the Prince's control rows).
