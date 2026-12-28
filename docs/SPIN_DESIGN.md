# the Spin (v0.17.3) -- approved design

The user approved this build on 2026-11-11 ("I like this build"), with X and Shift+X swapped from the first draft.
References: `docs/reference/spin/steel_ball_ref_1..5.png` (the ball), `docs/reference/spin/spin_sfx_source.mp4` (the user's
sound clip: "take the sfx from this video"). The clip is a fan-made sound; note the source before a public release.

## Power
- Hero-Tier **Primary** power, Guidebook: Other Heroes, next to Stands. Package `com.projecthero.mod.spin`, client `client/spin`.
- Spin isn't a Stand user: the power is the **Spin** through two **Steel Balls**. **Ball Breaker** (his late Stand) only appears for the
  Shift+Z ultimate, as a ghostly figure.
- **Getting it (v0.18.2):** win the **Steel Ball Run** quest line (last section). Its prize is the **Zeppeli Steel Balls**: right-click to
  learn the Spin; it replaces the Primary power. No loot drops them any more. Random serums never give it.
- **Look:** a player skin of Spin (hat, "GO!GO!" teeth, two balls on the belt).

## Passives
- 20 health (no extra hearts, user 2026-11-12), passive Regeneration I, +15% speed, +4 melee, 15% damage resistance. No skin change.
- **Spin bar** (100), refills 4/s. Moves cost Spin.
- **Two returning balls.** They always fly back. While a ball is out, moves that need it are greyed out.
- **Curving (2026-11-12).** An outgoing R / Shift+R ball bends after the thrower's look (capped turn rate, 120 degrees total, no
  steering when he looks away) and homes onto a creature under the crosshair only if the curve can reach it. Golden Spin stays straight.
  Numbers: `SpinConfig.CURVE_*`.
- **The balls are items (2026-11-12, user's pick).** Two `projecthero:steel_ball` items bound to their owner (`SpinBalls.BallId`:
  owner, index, generation). One in the main hand for R, G, Shift+G, Shift+Z, Z, C, V, Shift+V; one in each hand for Shift+R and
  Shift+C; none for X / Shift+X. Throwing empties the hand; the catch refills the same hand (else a free slot, else the hand,
  dropping what's there). Scan / Quake / Shield take them out while they run. Kept on death, owner-only pickup, R with an empty
  main hand recalls a dropped / chested ball, a destroyed ball respawns after 30 s. The old automatic hand / belt balls are gone.
- **Golden Rectangle.** Holding a Golden Spin move shrinks a gold rectangle onto the crosshair; release while it lines up = **Perfect
  Spin** (double damage, ignores armour).
- **Riding:** on a horse every Spin move hits 30% harder and Golden Spin charges twice as fast.

## Keys (H = power selector only; no N ability)
| Key | Move | Spec |
|---|---|---|
| R | Steel Ball | throw one ball (main hand, else the off-hand ball), 30 blocks, 10 dmg, returns; target spins 3 s (skin twists, stumbles off course, can't aim). 15 Spin |
| Shift+R | Twin Balls | both balls, 2 x 10, curving in from either side. 30 Spin |
| G | Spin Touch | melee: joints lock, can't move 2 s; a player drops their main-hand item. 20 Spin |
| Shift+G (hold) | Golden Spin | Golden Rectangle charge; Perfect: 70, pierces blocks and creatures in a line. 50 Spin, 12 s cd |
| Z | Scan | ball spins on the ground; creatures/players within 40 blocks glow through walls 8 s. 15 Spin |
| Shift+Z (hold) | Ball Breaker | needs a Perfect Spin; the figure bursts out and strikes: 100 dmg (was 60) + aging (Weakness II, Slowness III, Wither 10 s whose bites scale x5/3: 1.67 every 2 s, 8.33 total; skin greys and cracks). 100 Spin, 3 min cd |
| **X** | **Spin Leap** | spin your leg muscles: ~12 blocks forward, 5 up, no fall damage after. 10 Spin |
| **Shift+X** | **Whistle** (Valkyrie, or the quest horse since v0.18.2) | tap: whistle -- no horse out: she gallops in and you mount; already out: the same horse runs to you (stuck/far: brought to you), never a second. Hold 1 s while out: she runs off and despawns, call on 10 s cd. 60 s cd if she dies |
| C | Spin Quake | ball hammers the ground: 14 dmg within 6 blocks, knockdown + slow 2 s. 25 Spin |
| Shift+C | Spin Shield | both balls orbit you 4 s, knock away arrows/bullets/fireballs, hit anything close for 4 a tick. 30 Spin |
| V | Healing Spin | tap: heal self 6 hearts over 3 s, clear poison/slowness; aim at a squadmate to heal them. 25 Spin, 15 s cd |
| Shift+V | Face Spin | disguise 20 s: name tag hidden, mobs that haven't seen you attack ignore you. 20 Spin |

## Visuals and sound
- **VFX trails (2026-11-12, user: "replace the spin particles with a spin vfx trail").** `client/spin/SpinTrails`: one render type
  (`RenderType.lightning()`, additive). Thrown balls: a tapering ribbon through their last 14 positions with 3 helix strands turning
  with the ball (green-white; gold for Golden Spin / Ball Breaker). Golden Spin: a gold spiral ribbon fading over 0.5 s. Spin Shield:
  ribbon arcs behind the orbiting balls. Spun creatures: a rendered gold swirl. Spin Quake: a spinning shock ring (block dust kept).
- Steel balls: green metal sphere, a raised hexagon plate on each side, curved grooves wrapping round, glossy highlights
  (see the references). Spiralling golden trail in flight; twisting skin rings on spun targets; gold rectangle + spiral flash on
  Golden Spin; the lime, stud-covered Ball Breaker figure rushing out of the ball (see "Ball Breaker look" below).
- Sounds from the user's clip (quiet). The ids are fixed in `SpinSounds`.

## Shared contract (two build agents)
- `spin/SpinSounds.java`: the sound ids (ART supplies OGGs + `sounds.json`; POWER plays them).
- `client/spin/model/SteelBallRender.render(pose, buffers, light, radius, spinDeg, golden)`: ART implements; POWER calls it everywhere a
  ball is drawn.

## Ball Breaker look (2026-11-12)
The user picked the custom model out of two candidates (the other, a borrowed PlanetMinecraft skin, was dropped) and asked for the face
to match the references. Shift+Z now draws it in `SpinFx.renderBreaker` (solid, growing out of the ball, golden glow on the burst and
the strike, faint golden afterimages, fades at the end).
- **Model:** `client/spin/model/BallBreakerModel` (procedural ellipsoids/frustums/boxes in a bone hierarchy, floating crouch,
  `strike` 0..1 drives the right hand forward) + `textures/entity/spin/power/ball_breaker_model.png` (swatch atlas from
  `scratchpad/spin/gen_ball_breaker_model_tex.js`). Our own work, no licence issue.
- **Face:** smooth lime egg dome; a raised face shield outlined by a dark seam (rounded top, U-shaped bottom) over a dark recessed jaw;
  seven magenta oval studs on thin silver stems running down the shield (All-Star Battle render; the manga's pink bulbs on stalks).
- References: the user's `docs/reference/spin/ball_breaker_face_34.png` / `_35.png` and the jojowiki Ball Breaker page.
- Films: `docs/screenshots/v0173/spin/ball_breaker_*`. Harness: `scratchpad/spin/ball_breaker_harness_hook.js` +
  `BallBreakerHarness.v0173.java.txt` (write `face` into `run/bb.flag` for only the face close-ups); films: `ball_breaker_films.sh`.

## Round 2026-11-12 (user)
- Not-Perfect Golden Spin = a plain R throw (10 dmg, 15 Spin, R cooldown, no Golden cooldown).
- Held balls sit just under each fist (`models/item/steel_ball.json`, third person [0,-1.5,-2.3], first person lowered 2.2 -> 0.6). Screenshots: `docs/screenshots/v0173/spin_round/`.

## Round 2026-11-14 (v0.17.4, user)
- **Gyro's suit** (`spin/GyroSuitItem`): hat, coat, holster trousers, boots; leather-level, iron durability; crafted from leather + gold
  nuggets (`scratchpad/spin/gen_gyro_suit_items.js` writes the icons, models, recipes). Drawn by the skin-costume path (`QuirkCostume`) from
  `textures/entity/spin/gyro_suit_wide.png` / `_slim.png`. **Skin source:** the user's pick,
  https://www.planetminecraft.com/skin/gyro-zeppeli-costume-steel-ball-run-anime-palette/ -- the PNGs are NOT in git (author and
  licence unchecked: check both before a public release). `scratchpad/spin/fix_gyro_suit_skin.js` (originals kept in the ignored
  `scratchpad/spin/gyro_suit_before/`) paints the cape out of the back, fills the sleeve holes (the arms looked like loose panels
  floating off the shoulder), rebuilds the wide file from the slim one (arm faces 3 -> 4 px) and writes `gyro_cape.png`.
- **Cape** (`client/spin/GyroCapeLayer`): since v0.18.11 simulated cloth with two tails (`gyro_cape_cloth.png` from `scratchpad/capes/gyro_cloth.js`, see
  `docs/CAPE_PHYSICS_REFERENCE.md`), while the coat is on; the wearer's own Minecraft cape is hidden meanwhile (`GyroCoatCapeMixin`). No texture, no cape.
- **Suit = coat + trousers:** balls anywhere in the inventory work without holding them (`SpinBalls.inHand` falls back to the holsters),
  the throw takes the ball from its slot and the catch puts it back in the inventory (`owed` bit 4+i); the hand keeps what it holds.
- **Holsters** (`client/spin/SpinHolsterLayer`): two leather cups on the front of the belt while the trousers are on, a ball in each per
  holstered ball (other viewers read `owed` bits 6+i, synced every 5 ticks).
- **Spin bar refill** +30% in the suit, +30% on a horse; they add up (x1.6). HUD tag "Suit +30% Spin".
- **Side-hold stance** (`client/spin/SpinHoldPose`): only a ball actually in a hand hangs at the hip (an empty hand over the holsters hangs normally), arm
  a little out; the stance fades over the throw swing. Shots: `docs/screenshots/v0174/misc_models/spin_*`, `gyro_suit_*`.

## v0.17.7 City tier

> **v0.18.11 (user: old strengths back):** what this pass lowered is back at its value from before it (Golden Spin 70) and `SpinConfig.MAX_HIT` is gone; the raised numbers stay.
> Current numbers: [OLD_STRENGTHS_V01811.md](OLD_STRENGTHS_V01811.md). The tables below are history.

The Spin is a City-tier power (melee 11-14, abilities 11-15, ultimate 25-30). All numbers in `SpinConfig`; every move hit goes
through `Spin.hit`, which applies the riding x1.3 and then `SpinConfig.MAX_HIT` (30). Boss caps still apply on top.

| Hit | Before | After |
|---|---|---|
| Bare fist | 5 (+4) | 12 (+11) |
| Steel Ball / return hit / Twin Balls | 10 / 10 / 10 each | 12 / 12 / 12 each |
| Spin Touch | 6 | 11 |
| Golden Spin, Perfect (through armour) | 70 | 24 (x2 of 12; a missed timing is a plain 12 ball) |
| Spin Quake | 14 | 14 |
| Spin Shield | 4 every 10 ticks (4 s) | 4 every 10 ticks (unchanged tick damage) |
| Ball Breaker (ultimate, through armour) | 100 | 30 |
| Aging bite | 1.67 every 2 s (8.3) | 1 every 2 s (5), no longer scaled with the strike |
| Riding bonus | x1.3, no ceiling | x1.3, capped at 30 |

Toughness: 40% off every hit (was 15%). Health stays 20 (user). Test: `SpinGameTests.cityTierBallHitAndCap`.

## v0.17.7 revamp (user-approved 2026-12-01)

The whole key layout was redone. Damage numbers are placeholders the user sets later; every one is a named `SpinConfig` constant.
The Spin bar (100, regen) and the two Steel Balls stay; every move but Spin Step and Valkyrie needs a ball in the main hand.
Twin Balls, Spin Leap, the two-ball rule, the "Perfect or nothing" Ball Breaker, the aging Wither bites and the lime studded
Ball Breaker model (back in v0.18.2, see below) are gone.

| Key | Move | What it does | Numbers (`SpinConfig`) |
|---|---|---|---|
| R | Steel Ball | curving throw, hits, returns (unchanged) | `BALL_DAMAGE` 12, return 12, 15 Spin, 0.5 s |
| Shift+R | Wrecking Ball | thrown like R; where it lands its studs pop off, orbit, then pelt the target's left side; the target loses its left side (mobs veer right, stumble, can't target leftward; players get a blurred, wobbling screen) | `WRECK_BALL_DAMAGE` 12, `WRECK_STUDS` 6 x `WRECK_STUD_DAMAGE` 3, orbit 0.8 s, `WRECK_DISORIENT_TICKS` 5 s, 30 Spin, 6 s |
| G | Spin Touch | slowed (Slowness III 3 s); mobs drop their held item, players never do | `TOUCH_DAMAGE` 11, 20 Spin, 1 s |
| Shift+G | Spin Quake | cone 8 long, 35 deg each side: hit, thrown up, spun 2 s | `QUAKE_DAMAGE` 14, launch 0.9, 25 Spin, 3 s |
| hold Z | Golden Spin | the Golden Rectangle; Perfect = 70 through armour (v0.18.11, was 24) on a 40-block line; a miss = a plain R throw | `GOLDEN_PERFECT_DAMAGE` 70, 50 Spin, 12 s |
| hold Shift+Z | ULTIMATE Ball Breaker | **reworked in v0.18.3, see below**: a thrown golden ball; on a hit a tiny Ball Breaker explodes on the target | `BREAKER_DAMAGE` 150 flat, 100 Spin, 3 min, horseback only |
| X | Spin Step | low skating dash, 1.4 b/t for 8 ticks (~11 blocks), no fall damage; the horse skates when riding | 10 Spin, 1 s |
| Shift+X | Valkyrie | unchanged | |
| V | Spin Scan | mobs (not players) within 40 blocks glow through walls 6 s | 15 Spin, 8 s |
| Shift+V | Spin Heal | 6 hearts over 3 s + cure poison/slowness, on himself or the player he looks at | 25 Spin, 15 s |
| hold C | Spin Shield | one ball spins in front; front projectiles knocked back the way he faces (they become his); drains while held | 10 Spin + 10/s (net 6/s with regen), 10 s max, 1 s after |
| Shift+C | Face Spin | unchanged | 20 Spin |

- **Perfect streak (new passive):** each Perfect release in a row (Golden Spin; Ball Breaker too until v0.18.3) refunds `STREAK_REFUND` 10 Spin and makes
  the next Golden Spin rectangle close `STREAK_STEP_TICKS` 3 ticks sooner (up to `STREAK_MAX` 5: 30 -> 15 ticks, halved on a horse,
  floor `STREAK_MIN_CHARGE` 7). A miss resets it. Saved as `perfect_streak` in the Spin state; HUD tag "Perfect xN".
- **On Valkyrie:** plain G is the Ball Breaker hold (Shift would dismount); Z is the Golden Spin anyway.
- **Ball Breaker figure:** v0.17.7 drew a gold light skeleton (the Gyre Colossus). The user asked for the lime model back, so v0.18.2
  restored `BallBreakerModel` at 7 blocks tall (`SCALE` 2.7) with twice the facets and a 4x finer texture (same generator, `K` = 4).
  It is solid and green; the gold is a glow round it on the burst and the strike, stronger on a Perfect. It corkscrews one full turn and
  strikes from the caster's left (or right, if a wall is in the way), so it never stands between them and the target. The palm lands
  on the damage tick (`BREAKER_STRIKE_DELAY`). Films: `docs/screenshots/v0.18.2/ball_breaker`.
- **Wrecked player screen:** `SpinHud.renderWrecked` runs the game's blur pass through `SpinBlurAccessor` (pulsing radius, fades out over
  the last second) plus a grey smear over the left 45%; `SpinFx.tick` rocks the view.
- Tests: `SpinGameTests` (wreckingBallDisorientsAMob, spinTouchSlowsAndDisarmsMobsButNeverPlayers, spinQuakeConeThrowsUpAndSpins,
  spinStepSkatesLowAndFast, spinScanFindsMobsNotPlayers, spinShieldDeflectsArrowsFromTheFront, spinHealHealsSelfAndAlly,
  ballBreakerNeedsAFullBar, ballBreakerPerfectDoubles, perfectStreakSpeedsTheRectangleAndRefunds, keysRouteToTheSpinAndHAndNDoNothing).
- Lang changes: `scratchpad/spin/spin_revamp_lang.js` (key by key).

## v0.18.3 Ball Breaker rework (user)
"Player throws the steel ball and if it hits the target then it spawns in ball breaker, make ball breaker as big as the steel ball
please, then ball breaker explodes in energy and the target takes 500 damage." User answers: keep the full bar and 3 min cooldown, no
Perfect doubling (flat 500, later lowered to 150), a miss still spends the bar and starts the cooldown, bosses take the full 500 (no cap). **Later in v0.18.3 the user lowered it to 150**, everything else unchanged.

- **Throw:** hold Shift+Z (full bar) runs the Golden Rectangle as a wind-up only; releasing at any moment throws (`SpinMoves.ballBreaker`).
  No Perfect bonus, no Perfect flash, the streak is untouched. The bar and cooldown are paid as the ball leaves the hand. The ball is a
  real projectile (`SteelBallEntity.MODE_BREAKER`, golden, spiral trail), `BREAKER_BALL_SPEED` 1.5, curving after the look like R,
  `BREAKER_RANGE` 30. A block or the range end turns it home and says "Ball Breaker missed" (`breakerMissed`).
- **Hit:** the ball deals nothing itself (`SpinMoves.breakerLanded`). The client (`SpinFx.renderBreaker`) draws the lime `BallBreakerModel`
  at `TINY_SCALE` 0.18 (about 0.47 blocks, the ball is 0.4) where the ball hit, riding with the target: it bursts out and rises (5 ticks),
  spins two turns, winds back and palms the target. At `BREAKER_STRIKE_DELAY` 20 ticks it explodes: 150 through armour via `Spin.hit`
  (`GOLDEN_SPIN` damage type, the player as attacker, so the boss threat table records it), a white flash, a swelling gold + lime energy
  ball, two ground shockwave rings and a tilted ring, server particles (flash, explosions, gold/lime dust, end rods, sparks) and an
  explosion sound. Action bar: "BALL BREAKER! 150 damage".
- **Choices:** single target, no splash. The old Weakness II / Slowness III aging is gone (a big one-off hit, and on a boss it would
  only be a footnote); `SpinMarks.age` stays for now, unused. `MAX_HIT` 30 never applies to it (`Spin.hit` caps at `max(amount, 30)`).
  No boss caps it (there is no boss-side per-hit cap); a boss's own defences, like Doomsday's adaptation, work as on any hit.
- **Horseback only (user, later in v0.18.3):** "make it so that tusk and spin ultimates can only be used when on horseback".
  Ball Breaker needs `Spin.riding` (any `AbstractHorse`: horse, donkey, mule, skeleton/zombie horse, camel and llama, the same mounts
  the riding bonus already counts). On foot Shift+Z refuses before the wind-up ("Ball Breaker needs a horse", nothing spent, no cooldown);
  getting off during the wind-up refuses at release the same way; a ball already thrown still resolves after you dismount. The HUD Z slot
  greys Ball Breaker on foot. The riding +30% doesn't lift it past 150: `Spin.hit` caps at `max(amount, 30)`.
- Tests: `SpinGameTests.ballBreakerHitDeals150`, `ballBreakerMissStillSpends`. Both ride a horse; the hit test checks the on-foot refusal first.

## v0.18.2 Steel Ball Run (user-approved quest line)
Package `spin/quest` (client `client/spin/quest`), every number in `QuestConfig`, art `scratchpad/spin/gen_quest_art.js`, text
`scratchpad/spin/quest_lang.js`. It is the only survival way to the Spin. Removed: desert pyramid chests (1 in 12) and trail ruins rare
archaeology (1 in 20). Balls found earlier still work, for anyone.

- **Ticket:** any desert-type adult leatherworker sells it for 32 emeralds (`TicketTrade`, added when a player talks to them, so old
  villagers have it too). Owning one starts quest 1. Progress is the player's (`ModAttachments.SPIN_QUEST`, never synced; `QuestNet`
  sends it to its owner only).
- **Quests:** 1 tame, saddle and ride a horse; 2 ride 2,000 blocks and 3 biomes; 3 jump 15 fences; 4 defeat 15 hostiles from the saddle;
  5 land 5 Perfect Spins with Gyro's practice ball (`GyroVisit`, the real base timing); 6 beat Gyro (`SpinRace`).
- **What counts:** a saddled horse he tamed himself. Not Valkyrie, Slow Dancer, donkeys or mules. A fence within 3 blocks of the last 4
  counted doesn't count again.
- **Race:** 8 gates 75 blocks apart on fairly flat desert, planned off-thread from the generator and round buildings where it can (`RaceCourse`). Powers and machine keys are
  off (`PowerSuppression`, `AbilityRouter`), and one modifier holds the horse at its own base speed (`levelSpeed`). Gyro rides at
  0.74 to 0.93 of that speed depending on the gap (real ground keeps a well-ridden horse at about 0.87). 5 s to remount, 6 min limit. A loss is a free retry; a win can be repeated.
- **Prize:** the balls are bound to the winner. A Spin user gets none.
- **Quest horse (`QuestHorses`):** the horse of the first win answers Shift+X in Valkyrie's place. One exists at a time; sent away or dead it
  is kept as a snapshot and comes back with its gear. Without a quest horse Shift+X is still Valkyrie.
- **Valkyrie's armour (v0.18.2, user: "lock it"):** can't be taken off and never drops, so it can't be farmed (`PowerEquipmentLock.lockHorseArmour`,
  shared with Slow Dancer). An older Valkyrie's plain diamond armour is locked on the next call; other armour and the quest horse's stay free.
- **Admin:** `/projecthero power tune spin quest set <0-7> | complete | reset`.
