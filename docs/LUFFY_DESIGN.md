# Luffy, the Gomu Gomu no Mi (v0.18.7)

A Hero-Tier power (replaces the Primary). Approved design from the coordinator session; this file is what was built.

Code: `luffy/` (`Luffy` API + tick, `LuffyGear`, `LuffyConfig`, `LuffyMoves` table, `LuffyKit` move engine, `LuffyAbilityManager` keys,
`LuffyDamage` rubber body, `LuffyScenes` eat + awakening, `LuffyItems` fruit + loot, `LuffyMod` init + `tune luffy`),
`data/LuffyState` (one attachment, synced), `network/LuffyActionPayload` (H) and `LuffyFxPayload` (stretched limbs),
`mixin/PlayerLuffyMixin` (toughness at `actuallyHurt`, meat at `Player.eat`). Client: `client/luffy/` (`LuffyClient` H,
`LuffyHud`, `LuffyGearWheelScreen`, `LuffyLimbs` pose, `LuffyTintLayer`). Tests: `gametest/LuffyGameTests`.

## Look (no character art)

The power does **not** draw or ship Luffy's likeness: no character skin, no straw hat, no copied form models. Every Gear uses the
player's **own skin**:
- Base: the player model; limbs stretch with `ElasticityClient.stretchArm` (aimed along the punch's pitch, out fast, a beat, snap back).
- Gear 2: a pink translucent tint over the skin + steam (cloud + pink dust).
- Gear 3: the stretched limb made fat (girth up to 4x) for the giant fist / foot.
- Gear 4: the player model reshaped (no GeckoLib yet): Boundman bulky (body 1.6x, arms 1.7x, scale +35%, bounces on the spot),
  Snakeman lean with black arms and curving punches, Tankman round (body 2.4x/2.8x, scale +25%). Smoke particles.
- Gear 5: a white glowing tint, wobbly cartoon sway, cloud wisps and white ash.
- Armament Haki blackens the arms.

The brief asked for a borrowed skin and custom GeckoLib bodies for Gear 4/5. Those were left out on purpose (see the session report);
the reshaped player model stands in. A GeckoLib body per form can be added later on the Great Ape pattern (`client/saiyan/ape`).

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

Damage matches Thor: 22-30 ordinary, 45-60 areas/big hitters, cap 60; Gear 5 supers 70-100, cap 100 (`LuffyMoves.cap`). Every blow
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
