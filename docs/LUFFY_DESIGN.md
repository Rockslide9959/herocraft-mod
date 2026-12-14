# Luffy, the Gomu Gomu no Mi (v0.18.7)

A Hero-Tier power (replaces the Primary). Approved design from the coordinator session; this file is what was built.

Code: `luffy/` (`Luffy` API + tick, `LuffyGear`, `LuffyConfig`, `LuffyMoves` table, `LuffyKit` move engine, `LuffyAbilityManager` keys,
`LuffyDamage` rubber body, `LuffyScenes` eat + awakening, `LuffyItems` fruit + loot, `LuffyMod` init + `tune luffy`),
`data/LuffyState` (one attachment, synced), `network/LuffyActionPayload` (H) and `LuffyFxPayload` (stretched limbs),
`mixin/PlayerLuffyMixin` (toughness at `actuallyHurt`, meat at `Player.eat`). Client: `client/luffy/` (`LuffyClient` H,
`LuffyHud`, `LuffyGearWheelScreen`, `LuffyLimbs` pose, `LuffyTintLayer`). Tests: `gametest/LuffyGameTests`.

## Look (v0.18.7 rework: solid, aimed, no character art)

The user's feedback on the first build: the arms didn't reach where he aimed, the move animations were weak, and the Gears were
see-through. The rework:

- **Limbs = the Elasticity renderer.** `LuffyLook` (server) feeds the same synced `p17.*` channels the Elasticity mutation uses.
  `ElasticityHandlers.registerVisuals` falls back to it for a non-Elasticity player. The channels are length, start tick, draw mode,
  the aim vector from the shoulder (or hip) to the exact point the blow lands, girth and the giant fist.
  `ElasticityClient.applyLimbs` then draws it: extend in 3 ticks, hold, wobbling snap-back. The same limb shows in third person and in
  the first-person body.
- **Shared additions to Elasticity:**
  - `ARM_LEG` / `ARM_LEG_HOLD` (legs aimed from the hip)
  - `p17.arm_girth` (thick limbs)
  - the left arm aimed too for two-arm modes
  - `MutationVisuals.sync` (no 4-tick lag)
  A gametest checks that the hand and the foot end on their target.
- **Poses:** `client/luffy/LuffyPoses` (`luffy.*` in the mutation pose library) give every move a wind-up, extend, impact and
  snap-back. Punches and palms have one variant per wind-up length (`.w2`..`.w10`), so the strike frame lands on the server's hit
  tick. The limb goes out after the wind-up; the blow lands as it arrives.
- **Moves:**
  - Gear 3 blows the limb up (bite pose), then it goes out 2.4-3.4x thick with the giant skin-textured fist.
  - Slams hold the limb up high (`ARM_HOLD`/`LEG_HOLD`) through the wind-up, then bring it down on the aimed spot.
  - The Whip sweeps one stretched leg round him.
  - Rocket, Swing and dashes keep the hands gripped on the anchor as he flies.
  - The guards are the Elasticity balloon body (solid).
  - Ground Grab's hands hold the lifted ground; Lightning Grab's arm holds the bolt.
- **Solid Gears** (`LuffyTintLayer`): an opaque recolour of the player's own skin (read back once, cached per skin and style), drawn
  over the body with a cutout render type. Nothing translucent.
  - Gear 2: flushed pink-red, steam as particles.
  - Boundman: red-brown with black arms. Snakeman: plum with black arms. Tankman: orange.
  - Gear 5: white, the clothes in light shades, the hat layer turned into a white cloud of hair.
  - Armament: black arms.
- **Bodies** (`LuffyLimbs`, before the stretch so it still ends on target): Boundman bulky, Snakeman lean, Tankman round, Gear 5 sway.
  They are player-model reshapes, not GeckoLib.

## Getting it

- The **Gomu Gomu no Mi** (item id `gum_gum_fruit`, "The Gum-Gum Fruit" in the tooltip; purple with swirls, texture drawn by
  `scratchpad/luffy/make_fruit.js`). Found ONLY in shipwreck treasure + buried treasure: 1 in 33 each (user: no boss drops).
- Eating (32 ticks, like food) plays `luffy_eat` (3 s: bite, gag, limbs stretch) and then grants. Cut short = granted at once.
- One per body: `ateFruit` survives revoke; a second fruit `kill()`s (totems don't save you).
- `NOT_FROM_SERUMS` contains `luffy`.

## Body

- **Toughness (user: A tier, Gear 5 a lower S tier):** 60% less damage (take 0.4), Gear 5 70% (0.3); S tier (Thor and co.) stays 80% less (0.2).
  `LuffyDamage.takenFactor` is registered with `combat/HeroToughness.registerTier`; HeroToughness cancels the hit in its late
  `CUT_PHASE` and re-issues it once at that factor (armour still applies). Tankman x0.7, Balloon x0.5, Brace x0.6 multiply into the
  same one factor, floored at 0.2. Sharp weapons count the same as any hit. `/kill`, the void and bypass damage are never cut.
- Rubber (`LuffyDamage`): no fall damage (a bounce over 4 blocks; sneak to land flat), lightning immune, arrows and bullets bounce
  back (projectile damage cancelled, velocity reversed, owner swapped). The Balloon throws melee attackers back.
- Water: eyes under water = submerged: Base, no moves/Gears/Haki, sinks (-0.06/tick), 1 extra air a tick, Weakness. Waist deep
  (fluid height >= 0.6): moves cost x1.5, hit x0.75, -30% speed. Every rubber passive and the damage cut are off underwater.
- Stamina 100 (Meter). Base regen 1/s, resting (no move 3 s) 4/s. Meat (`ItemTags.MEAT`) +30. Gear drains: G2 1.25/s, G4 2.5/s,
  G5 4/s; Haki 0.5/s each. 0 in a Gear = back to Base.

## Gears (H)

Tap H = next unlocked Gear, hold H = wheel, Shift+H = Base (Shift+H in Base = the power wheel).
- Gear 2 at once. Gear 3: 100 Gear 2 moves. Gear 4 (all three): 60 Gear 3 moves. Progress on the wheel and the I menu's Gears tab.
- Gear 4 entry 30 stamina; leaving it = 30 s shrunk (scale -45%) and powerless (no moves, no Gears, Haki off-limits).
- Gear 5: the first hit in Gear 4 that would bring you to <= 20% health is cancelled and `luffy_awaken` plays (6 s, bass-drum
  heartbeat speeding up, clouds, a knock-back burst). Then Gear 5 is unlocked and on, stamina full, health at least 60%. Entry 40;
  leaving = 60 s exhausted (no Gears, half regen, Slowness).
- Hold V in Gear 5 = Conqueror's Haki: weak hostiles (max health <= 30, not bosses) within 24 die, the rest are slowed/weakened 4 s,
  bosses 2 s. 90 s cooldown.

## Moves

Keys: R / Shift+R, G (tap) / hold G / Shift+G, X / Shift+X, C / Shift+C, tap Z / hold Z / Shift+Z; V = Armament (x1.2, 30% as magic
through armour), Shift+V = Observation (hostiles glow, 25% dodge). Hold = 6 ticks. The full table with names is in `LuffyMoves`
(numbers per move: damage, reach, radius, cost, cooldown, hits, knockback, limb size, flags).

Damage (v0.18.7 rework, the user's A-tier ranges; `LuffyMoves.Band` per move):
- regular 15-24
- area 11-18
- strong 22-28
- ultimate up to 60 by the move

Multi-blow moves are banded on the total one target takes. Gear 5 may go up to 1.25x a band's top, never past 60. The cap is 60 in
every Gear. Tankman's Release is 28-50. The `everyMoveInItsBand` gametest checks the table. Every blow
goes through `LuffyKit.hit` -> `HeroTargets.canHarm` (squadmates, pets never hit) -> `AbilityHelpers.hurtBurst`, so the bosses' own
per-hit caps and the threat table still apply.

Kinds: PUNCH (look line, or HOMING cone / NO_WALLS), GATLING, BAZOOKA, WHIP, SLAM (wind-up, ring of block-dust, screen shake),
STORM, DASH_STRIKE, ROCKET, SWING, BLINK, GUARD / ABSORB / BRACE stances, RELEASE (Tankman fires back what Absorb stored, capped),
FLIGHT (Bounce Flight / Cloud Step), LEAP, ROLL, DODGE, GROUND_GRAB (block displays copied from the ground; the real blocks never
change, the displays are removed after 21 ticks or on death/logout), LIGHTNING_GRAB (visual-only bolts + a damage line).

Nothing breaks blocks.

## Commands (ops)

`/projecthero power grant luffy <player>`; `/projecthero power tune luffy unlock gear3|boundman|snakeman|tankman|gear5|all | lock |
gear <gear> | stamina <n> | uses <g2> <g3> | awaken | cooldowns`.

## Static state

`Luffy.LAST_TICK/LAST_SAY`, `LuffyKit.TASKS` (lambdas capture the player), `LuffyKit.DISPLAYS`, `LuffyAbilityManager.DOWN/SHIFT` --
all UUID-keyed, cleared by `ServerStateReset` via `LuffyMod.clearSessionState` and on disconnect. Client: `LuffyLimbs.ACTIVE` (entity
ids), cleared on disconnect.
