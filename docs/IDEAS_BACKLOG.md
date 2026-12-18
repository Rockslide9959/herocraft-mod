# Ideas backlog

Ideas the user liked enough to keep for later (not scheduled). Pick from here when planning a release.

## Miraculous -- closer to the show (proposed 2026-10-19, v0.16.7; secret identity + Kwami chatter were built then)

- **Luck & misfortune passives**: Ladybug a small good-luck passive (more crits, better drops); Cat Noir a bad-luck aura --
  enemies near him sometimes trip, miss, or their arrows go wide.
- **Kwami power-ups (Season 3)**: feed your Kwami a special power-up food to unlock a themed form for a while -- e.g.
  **Aqua** (water breathing, fast swimming, aqua suit recolour), **Ice** (frost-themed hits). Bigger feature.
- **Lending a Miraculous**: Guardian-style -- hand your jewel to a squadmate for one fight; they become that hero until
  they detransform, then it returns to you automatically.
- **Transformation sequences**: a short unique cinematic per hero -- the camera pulls back, the suit forms piece by piece
  in their colours, like the show's transformation scenes.

## Power Rangers (release polish, not approved)

Proposed 2026-12-18 by the v0.18.7 Rangers release review. None of these are built.

- **Own sound set** (medium): every Ranger, Zord and Megazord sound is a vanilla one (ravager roar, trident, note block);
  a morph sting, a Zord roar per dinosaur and a Megazord servo/footstep set would sell it more than anything else.
- ~~On-foot damage up to the A-tier table~~ **done differently in v0.18.7**: the user picked "on par with Miraculous and
  Super Soldier" (foot moves 12-15, Zord Strike 40, cap 45, plus 20 armour + Resistance I). DINO_CHARGE_DESIGN.md section 14.
- **Morph sequence** (medium): the morph is a flash and a suit swap; a short show-style sequence (Energem glow, suit
  forming from the chest out, helmet visor last) would make "Energize!" feel like an event.
- **Megazord formation cinematic polish** (medium): Zords fly into place, but there's no camera pull-back or
  "Megazord Formation!" title card; a 3-second cinematic camera for every member would make it the payoff moment.
- **Raptor Cyclone spin you can see** (small): the server spins the Raptor Zord but the rider's client owns its yaw, so
  the spin barely shows; spin it client-side (render only) for the duration.
- **Zord charges keep gravity** (small): charge moves set the Zord's vertical speed on the server from a stale value,
  so a charge off a ledge floats for a moment; keep the rider's current y speed.
- **Ranger friendly-fire rule for Zords** (small): Zord moves never hit anyone riding any Zord (all Rangers count as
  allies); with Squads available, only skip squad mates so two rival Ranger teams can fight.
- **Two-player rider assists in the Guidebook** (small): the rider assists only work with a second Ranger, and the
  Guidebook doesn't say so; one line per Zord would save confusion in single player.
- **Super Charge camera** (small): the third-person camera can clip into the ground for a frame during the Super Charge
  burst; push the camera out or freeze it for the 2 ticks.
- **Final Strike glow follows the hand** (small): the sword's Energem glow is drawn at the hand's rest-pose spot, so
  while the Megazord raises the sword the glow hangs at chest height; read the GeckoLib bone position instead.
- **Per-Ranger HUD colour** (small): the move boxes use the same grey for all five; tinting the active box in the
  Ranger's colour (Red/Black/Blue/Green/Pink) makes the HUD read at a glance.
- **More Energems** (large): Gold (Ptera), Graphite (Pachy), Purple (Plesio), Aqua (Ankylo), Silver (Titano) as rare
  Temple finds, each with its own kit and a sixth+ Zord that can swap into the Megazord's arm.
- **Villain for the Rangers** (large): Sledge's ship as a raid (Vivix waves, Fury/Poisandra/Wrench mini-bosses, a
  giant monster that only the Megazord can fight) so the Megazord has a purpose-built fight.
