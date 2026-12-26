# Vision -- design (v0.17.3)

Requested by the user 2026-11-12: "add Vision to the game, make his abilities good and his powers good. Use this skin for the
power. Give him a power to project a hologram on himself that makes his skin the player's skin, similar to Cyborg. Make X a dash
and Shift+X a mobility attack move. Remove the cape from the back of the skin and add a cape model to the suit."

Drawn from the MCU (Avengers: Age of Ultron, Captain America: Civil War, Avengers: Infinity War, WandaVision) and the comics
(the synthezoid built by Ultron, density control, the solar jewel on his brow). Hero-Tier **Primary** power in the Guidebook's
**Marvel** section. House key rules: H = power selector only, no N, X = movement, V = utility/mode, the rest attacks. Flight is
**double-tap Space** like Starfire, Raven, Shazam and Doctor Fate.

## The skin (borrowed -- licence to check)

- "Vision" by **Doctor_Aurus** on PlanetMinecraft: https://www.planetminecraft.com/skin/vision-4192664/ (wide / Steve model,
  tagged Avengers: Age of Ultron). Original kept untouched in `docs/reference/vision/vision_doctor_aurus.png`, see `SOURCE.txt`.
- **No licence is stated on the page: ask the author / credit them before a public release.**
- `scratchpad/vision/make_vision_suit.js` builds, into `textures/entity/vision/`:
  - `suit.png` (wide arms) and `suit_slim.png` (3-px arms: each 4-wide arm face drops the middle column most like its
    neighbour, the Shazam suit's method, so bands and seams still line up);
  - the painted cape taken off: it is only on the outer layer (jacket back, the back edges of the jacket sides, the jacket's
    top and bottom faces, the backs, back edges and tops of both trouser legs). Those texels are cleared, so the suit's own
    green-and-maroon back (the base layer, which has no cape on it) shows;
  - `cape.png`, the real cape's cloth (64x48, the `FlowingCapeLayer` layout): the skin's mustard gold, darker toward the
    shoulders and lighter toward the hem, with the darker fold the painted cape had down its middle and a deeper gold edge.
- **The head is part of the suit** (Vision's face is the synthezoid's: maroon and green with the Mind Stone on the brow).
  The suit layer draws the whole body, head and hat layer included, a hair over the wearer's skin; the wearer's own outer layer
  is hidden while it shows (`PlayerModelMixin`, the Doctor Fate rule). The cape is `VisionCapeLayer` on the shared Superman
  cloth (full length: the painted cape reached the ankles).

## Getting it -- the Cradle

Ultron's last body, the one Helen Cho's Regeneration Cradle grew from vibranium for the Mind Stone.

- **Synthezoid Cradle** (new block): crafted from 3 Glass, 2 Vibranium Plating, an Ultron Core and 3 Iron Blocks -- all of it
  from purging Ultron (every clear drops plating and a core).
- **Right-click the Cradle holding the Mind Stone** (the first Ultron clear's reward): the stone sets into the synthetic body,
  lightning strikes the Cradle (harmless, it's the spark Thor gave it) and you wake up as **Vision**. The stone is used up
  (it's in your forehead now); the Cradle stays and can make another Vision with another stone.
- Like every Hero-Tier power it replaces your Primary. With the unique-powers gamerule on, a second player can't become Vision
  while someone is (the stone is not used).
- **Random serums never give it** (`PowerGrants.NOT_FROM_SERUMS`), like Shazam and Doctor Fate.
- Testing: `/projecthero power grant vision <player>` and `/projecthero power tune vision (energy <0-100> | cooldowns)`.

## Passives -- the synthezoid body

| | |
|---|---|
| Health | 45 (+25) |
| Damage resistance | 80% off every hit (v0.18.7, was 30%; Diamond Density makes it 90%) |
| Melee | +6 |
| Hunger | none: food stays at 18 with no saturation, so he self-repairs slowly like a well-fed player but never starves |
| Breathing | never drowns, never runs out of air |
| Immune | poison, wither, falls (density control lets him land softly), suffocation in a wall |

## Mind Stone Energy -- a Meter, Mind Stone gold

0..100. Pays for the moves. Regenerates **2.5 a second**, **4 a second in direct sunlight** (the comics' solar jewel), 1.5 in
the dark (caves, the Nether, the End). It doesn't regenerate while the beam, the Unleashed beam, Intangibility or Diamond Density
are draining it. Flight is free (it is his own density control, not the stone).

## Flight -- double-tap Space

20 blocks/s cruising, 36 sprinting, Kryptonian handling (shared directional flight). The cape streams out behind him. Diamond
Density is too heavy to fly: turning it on drops him out of the sky, and flight won't start while it's on.

## Keys (v0.18.11 layout)

| Key | Move | Energy | Cooldown | What it does |
|---|---|---|---|---|
| R tap | **Quick shot** | 4 | 0.4 s | 9 damage, 32 blocks. R becomes the beam after 5 ticks held. |
| R hold | **Mind Stone Beam** | 6 + 12/s | 1.5 s | 7 every 5 ticks (28/s), 32 blocks, up to 8 s. BeamClash-aware. |
| Shift+R hold | **Solar Lance** | 30 | 6 s | Piercing 48-block line: 20 after 0.6 s, evenly up to 40 after 2 s (fires by itself then). |
| G | **Density Combo** | 4 / 6 / 10 | 0.4 s, 1.5 s after the slam | Light 10; phased 11, ignores armour; slam 18 + 8 in 3 blocks + launch, 6 more into a wall. 1.5 s to throw the next hit. |
| Shift+G | **Phase Strike** | 15 | 4 s | 14 that ignores armour, 2 s stun. Up to 120 health (no boss, no player) it is lifted for 3 s: G throws (10 on impact), R blasts (22, 10 energy). |
| Z | **Mind Control** | 35 | 45 s | 24 blocks, one mob for 20 s. No bosses (150+ health or tagged), players or pets. |
| Shift+Z | **Mind Stone Unleashed** | 80 | 2 min | 3 s, 7 every 4 ticks; ends in a blast where it points: 30 falling to 15 at the edge of 5 blocks, no block damage. |
| X | **Phase Dash** | 8 | 1 s | 10 blocks in 5 ticks, intangible. |
| Shift+X | **Density Dive** | 25 | 5 s | Through a target 22; meteor 14 + 0.6 a block (up to +16); or a short rush 22. |
| C | **Entomb** | 20 | 10 s | 16 blocks: 10 damage, halfway into the ground for 5 s. A player is only rooted, 1.5 s. No bosses. |
| Shift+C | **Diamond Density** | 3/s | 1 s | 50% more off (90% in all), +6 melee, 35% slower, no flight. Landing from 2.5+ blocks: 6 + 0.5 a block (up to 16) in 4.5 blocks. |
| V | **Phase Veil** | 40 | 60 s | He, squad mates and their pets within 8 blocks can't be hurt for 3 s and can attack. |
| Shift+V | **Intangibility** | 8/s (10 to start) | 1 s | As before, flying freely through blocks (`flight.PhaseFlight`); whoever strikes him by hand is dazed 1 s (not bosses). |
| H | **Human Hologram** | free | 1.5 s | As before, on H (the user assigned it). Shift+H is the power selector; with a mutation selected H belongs to that. No HUD box; it is in the move list. |

### How the new ones stay safe
- **Mind Control** (`VisionMind`): an attachment on the mob that is never saved, so unloading or a restart frees it; time, death, log-out and a world change free it through `VisionMoves.endAll` / `tickMind`. `HeroTargets.ownerOf` names him as its owner meanwhile (squad rules), it only hunts what `HeroTargets.isHostile` allows, and `VisionDamage` drops any hit of it on him, his squad or their pets.
- **Entomb** (`VisionEntomb`): only the creature moves. Its standing height is a saved attachment; on load it is put back on top. In-wall damage is cancelled meanwhile.
- **Phase Veil** (`VisionVeil`): an end time on each covered creature, synced, never saved.
- The clips are `VisionPose` (body and first-person hand), played from the synced `VisionState.marks`.

## Decided details

- **HUD**: bottom right, the shared layout -- status tags (Flying, Hologram, Intangible, Diamond Density, Unleashed), the title,
  the Mind Stone **Meter** (gold), then the six key boxes; a move he can't pay for is greyed; yellow while Shift shows the Shift
  moves.
- **Intangible look**: the suit gets a flickering gold-white ghost shell (an additive copy just outside it) and drifts golden
  sparks; with the hologram up only the sparks show.
- **Diamond Density look**: the suit is drawn darker and heavier-grey, with stone dust at his feet.
- **Phasing** is the shared `flight/PhaseFlight` since v0.18.11 (`docs/PHASE_FLIGHT_REFERENCE.md`); it used to be sideways only and
  could not be switched off inside a block.
- **Phasing sight**: with his head inside a wall he sees normally -- no in-wall block texture over the screen
  (`PhaseFlightSightMixin`), and smart culling is switched off the way vanilla does for a spectator inside a solid block
  (`VisionPhaseCullMixin`, also covers the other phase fliers), so the world around him doesn't black out. A faint
  pulsing gold glow at the screen edges (first person, only while his eyes are in a block) tells him he's inside something.
- **The hologram doesn't drop on a move** (unlike Cyborg's): the user asked that powers still work with it on.
- **Mind Stone Unleashed** roots him in the air (no movement, he can look around to sweep it) and can't be cast while intangible.
- **Phase Strike's armour-ignoring damage** is indirect magic damage credited to him (so boss threat and squad rules see it).
- **Threat**: every hit goes through the mod's shared hit path (`AbilityHelpers.hurtBurst` with his own damage source), so every
  boss's threat table counts it; he has no taunt.
- **Balance**: between Doctor Fate (40 health, 30%) and Shazam (50 health, 35%, +10 melee): Vision's 45 / 30% / +6 melee
  with the strongest defensive toggles (Diamond Density, Intangibility) but no damage-boosting form.

### v0.18.7 -- S-tier toughness
80% off every hit (was 30%), the same as Thor; Diamond Density still halves what is left (90% in all). Falls were already off. See `HERO_TOUGHNESS_REFERENCE.md`.

## v0.18.7 S tier: natural diamond armour

Natural 20 armour / 8 toughness through the shared `combat/HeroNaturalArmour`; any armour item of this power is cosmetic (0 armour) apart from a +30% refill of its own meter. Per-power table: `docs/HERO_TOUGHNESS_REFERENCE.md` ("S tier: natural diamond armour, cosmetic suits").
