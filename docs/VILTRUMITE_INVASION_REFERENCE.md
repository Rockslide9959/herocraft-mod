# Viltrumite Invasion (v0.18.7, revamped v0.18.8)

Package `com.projecthero.mod.viltrumite`, client `client/viltrumite`. The planet, the rocket unlock, `viltrumite_plating`,
`coordinate_fragment`, `viltrum_star_chart` and the Thragg arena live in `space/viltrum/` (the viltrum-planet session); this
package only plugs into the arena through `ArenaLink`.

## Flow

1. **Trigger** (`ViltrumClears`, `ViltrumState.planets/informed`). Planet boss wins call `ViltrumClears.safeRecord(p, planet)`:
   `EclipseToads.reward` = MOON, `MarsWorm.reward` / `Trials.win` / `AresArena.reward` = MARS, `BeltWorm.reward` = BELT
   (ICY_MOON reserved, it has no boss). Recorded for the player and every member of their squad. Two distinct planets = informed
   (silent, log line only).
2. **Scout** (`ViltrumScout`). `RocketEntity.cross()` into CRUISE towards EARTH calls `homeward(riders)`: if any rider is informed
   and nothing else is going on, state FOLLOWED and riders get `Shadow(true)` (client draws a dark figure 22 blocks behind the rocket,
   riders only). `RocketEntity.land()` on Earth calls `landed()` -> INCOMING at +60 s. Arrival: scout boss 9 ahead / 5 up, cinematic
   `viltrum_scout` (215 ticks, three subtitle lines), then FIGHT with a 3:00 timer bar. Timer out -> `escape` (he flies off, chat line)
   -> `ViltrumInvasion.start`. Killed -> NONE, `nextScoutAt = now + 7 days` (the next scout goes to an informed player then).
3. **Invasion** (`ViltrumInvasion`, stage ACTIVE). Own SavedData (`projecthero_viltrum_invasion`, overworld; `projecthero_viltrum` is the planet unlock), not `EventInstance` (that is
   position-bound with abandon rules). One per world.
   - Day clock: `dayRate(p) = (0.6 + 0.8 p/100) / 24000` days a tick, paused on Peaceful.
   - Pressure: starts 5, `+ (1.2 + totalRadius/100)` a day, core -8, named boss -12, finale at day 30 or 100.
   - Lone Viltrumites: interval 9000 -> 2400 ticks over 30 days, cap `1 + day/5` (max 7).
   - Squads: first on day 3, then every 3-4 days, at a site 90-200 blocks from a random player.
   - Bosses on days 5 / 10 / 15 / 18 / 22 (Anissa, Lucan+Vidor, Kregg, Thula, Conquest), one at a time, fortified outpost.
4. **Outposts** (`ViltrumOutposts`). Code-built: octagon platform r3 (fortified r5), core, 4 pillars, crown, spire; fortified adds walls
   and 4 towers. 40-tick landing streak, then 24 blocks a tick. A block is placed only where `free()` (air / replaceable non-flower,
   no fluid, no block entity), and every placed position is recorded; collapse removes only recorded positions still holding our
   blocks. Sites: loaded chunks only, natural flat ground, >= 48 from other outposts, no block entity within 16.
   Territory radius `min(96, (boss ? 24 : 16) + 6 * whole days since landing)`. Crew of 2-5 patrol it (topped up every 20 s while a
   player is within 96). Boss cores are unbreakable while the boss lives (`mayBreakCore`).
5. **Finale** (stage FINALE). Site at the strongest player, 30 s warning, waves of 4 / 6 / 8 (next when <= 1 alive or 90 s), then
   Thragg 14 blocks away, health scaled to standing fighters. Win -> WON (all outposts collapse, soldiers fly off, Viltrumite Blood
   to every fighter). Loss: Thragg there and no standing fighter within 96 for 60 s (or nobody at all for 5 min) -> OCCUPIED.
6. **Occupied** (decision). Outposts stay (frozen, no growth, no crew top-up), one lone Viltrumite every 20 minutes, max 2, until
   Thragg is beaten on Viltrum (`endByArena`) or an operator runs `end`.

## Entities

`projecthero:viltrumite` (regular, player model, 20 skins from `scratchpad/viltrumite_faces` (v0.18.8, real-looking faces and hands from The Skindex on the bucketblob uniform): 0-10 wide men with moustaches, 11-19 slim women; the variant is saved, and a new soldier swaps to a face nobody within 48 blocks wears, so squads are never clones). Bosses each have
their own type id: `viltrumite_scout`, `anissa`, `lucan`, `vidor`, `kregg`, `thula`, `conquest`, `thragg`. Stats in `ViltrumKind`.

- **Numbers (v0.18.11, user: between a ravager and what they were, and no armour at all):** armour and toughness are 0 for every kind. Health / punch:
  soldier 150 / 16 (was 250 / 24); the named ones keep theirs (user): Scout 600 / 24, Anissa 1200 / 26, Lucan and Vidor 900 / 26 each, Kregg
  1800 / 32, Thula 1300 / 24, Conquest 2200 / 34 (was 2600), Thragg 2600 / 38 (was 3200; user, 2026-12-27: "Lower both please"), one blow takes at most about 130 of either (`hitCap` 0.06 / 0.05).
  Out of combat the named ones heal 0.5 %/s after 10 s unhurt (was 1 % after 5 s; soldiers still do). Moves are shares of the punch. Attributes are saved with the mob, so `refreshNumbers` gives one from an older
  save today's (no `Numbers` tag, or a lower one): same share of health, Thragg's `ScaledFor` kept. Raise `NUMBERS` when they change again.
- **At your height (v0.18.11, user: "kind of on the same Y level as you"):** `beside(t, gap, lift)` is where it fights from: level with the
  ground under the target (a jump or knock up doesn't count) or with a flier, `lift` 0 (standing) to 0.95 (`stance`, changes every 2-4 s), further
  round when a wall is there. `aroundBlocks` takes it over steps and walls, through doorways and down holes. It goes up only for dives,
  flybys, carries and the Planet Breaker: one shared cooldown (`ALOFT_CD` 200 ticks, Thula 130), straight back down after it, then `OPENING`
  25 ticks beside you with no dodge and no new move. Swinging at one makes it sidestep 35% of the time (a beam 60%), 4 blocks, cd 80.
  A thrown player is waited for below: only somebody who really flies (elytra, creative-style flight, no gravity, or off the
  ground for more than 40 ticks, `watchFlight`/`flying`) is followed up. Kregg's Shoulder Charge ends once he is 14 blocks past
  his target (he used to run on, far out of the fight).
  When it can't see its target or bumps into something, `route` asks Minecraft's flying path search for the way (a doorway, round a
  corner) and it starts no move until it sees them; not found, it looks further (slow: one such search a second for all of them, 5-20 s rest);
  no way at all, or one that gets it nowhere, and it climbs and claps as before.
  Measured in a real game with the player standing on the ground, within 1 block of their height: soldier 80 %, Scout 89, Anissa 86,
  Lucan and Vidor 82, Kregg 85, Thula 79, Conquest 80, Thragg 75. Script: `scratchpad/viltrum_height_v01811_segments.java.txt`.
  Measured by `ViltrumiteHeightGameTests` (`[viltrum height]` in the log).
- **Leaving (v0.18.11):** `leave()` flies it off; outside the entity-ticking area it is removed at once. "Leaving" is saved, and one that was
  unloaded when its invasion ended (won: all of them; occupied: Thragg) leaves when it is loaded again (`leaveIfOver`).
- Regular: 150 HP, punches of 16, flies, combos, grab+throw, dive slam, sonic clap; regen 1 %/s after 5 s unhurt; **never flees** (v0.18.7: the 25 %
  retreat is gone for every kind).
- **Flight (all kinds, v0.18.7):** `FLYING_SPEED` = `ViltrumKind.speed` stays the base of every move (enrage multiplies it).
  **Following you (v0.18.11, user: "they follow you too quickly")** is slower: closing in = `CRUISE` 0.4545 x base, full chase = `CHASE` 0.825 x base,
  and rage / Unleashed / Bloodlust add at most 10 % (`FOLLOW_BOOST`). `fly()` makes these the speeds it really reaches (a plain `steer` settles 13-23 %
  below what it is given: the old 7.7 / 14.3 b/s on paper were about 5.9 / 12.4). Blocks a second:

  | kind | base | cruise | chase |
  |---|---|---|---|
  | Regular | 0.55 | 5.0 | 9.1 |
  | Scout | 0.58 | 5.3 | 9.6 |
  | Anissa | 0.64 | 5.8 | 10.6 |
  | Lucan / Vidor | 0.60 | 5.5 | 9.9 |
  | Kregg (slowest) | 0.50 | 4.5 | 8.3 |
  | Thula (fastest) | 0.72 | 6.5 | 11.9 |
  | Conquest | 0.60 | 5.5 | 9.9 |
  | Thragg | 0.66 | 6.0 | 10.9 |

  A sprint is 5.6. Step out of its reach (3.4) and it waits `REACT_TICKS` 10 before it comes after you. A punch combo follows at 1.2 x cruise (was 1.2 x
  base), so you can walk out of it. The way down after a dive is still fast, but across no faster than a chase.

  `updateChase(gap)`: the ramp goes up 0.06 a tick (full in ~17 ticks) while the gap is > 12 or growing (> +0.03 a tick, gap > 6),
  down 0.1 a tick inside 8. Ramp > 0.4 = cloud trail, > 0.9 = end-rod sparks too. Creative-style flight (~10.9 b/s) outruns
  soldiers; only Thula is faster than that.
- **Dashes:** `pickDash` from the chase. Dash Strike (5..14 away, 1/15 a tick, cd 90): `DASH_WIND` 8 ticks (pose
  `POSE_DASH_WIND` = 12, brakes, FLASH + sparks + low sweep), direction locked, `DASH_SPEED` 2.0 b/t for up to 12 ticks, punch
  x1.25 within 2.2. Flyby (7..20, 1/25, cd 160): same tell, aims over the head (dir.y >= -0.35), one hit x0.9 within 2.6 on the
  way, `FLYBY_TURN` 12 ticks back at chase speed. Sidestep (`watchForAttack`): the target swings within 6 looking at it, or
  `BeamClash.aimedAt(target, it, 2)`; 60 % chance, cd 80 (10 after a miss), 0.8 b/t sideways for 4 ticks (35 % for a swing, v0.18.11). Bosses get all three
  (Thula from her hover too) on top of their own moves; any act holds the threat target as before.
- **Taking turns (v0.18.11, user: "they can overpower you easily by all attacking"):** at most `ATTACKERS` 2 fight one target at once, soldiers and named
  ones together, counted per target, and only one of those may be in a big move (`inBigMove`: everything but the punch combo, a sidestep and reeling;
  Rampage is big). The rest `circle` at `RING` 7 blocks, on your level, and may dodge. A turn lasts 90 ticks (named 200) once others are waiting, a
  soldier's also ends with its first big move, then a rest of 50 (25). `takeTurn` counts the Viltrumites near the target each time it asks: nothing is
  kept anywhere else, so one that dies, unloads or leaves simply no longer counts. A turn also ends on a stagger, a target switch (`keepTurn`, also in
  mid-move), 40 ticks out of sight or 28 blocks away. Lucan and Vidor's moves together ask nobody. Thragg's Command switches targets, not turns.
- **No grab chains (v0.18.11):** `noteGrab` / `mayGrab`: 4 s (`GRAB_REST`) after any grab, drag, carry or throw nobody can grab the same one. Ping-Pong is
  one grab. The map holds UUIDs only and is cleared in `ServerStateReset`.
- **Targeting (all of them, regulars, scout and named):** the shared `event/boss/BossThreat` table, an instance field on
  `ViltrumiteEntity` (`threat()`), range 64, filter `validTarget` (no knocked-down, cutscene, creative/spectator players).
  - Damage taken is threat (`hurt` -> `threat.record`; a target-less Viltrumite answers the first hit at once).
  - Every second, each valid player within 48 gets a **power floor** `powerScore x 0.1` (`POWER_THREAT`; hero tier ~20,
    netherite powerless ~5) via `BossThreat.atLeast` (raises, never lowers). That keeps "opens on the strongest hero".
  - `acquire()` runs `threat.tick()` every tick (re-think every 10): switch when a challenger passes the target by 20%
    (`SWITCH_MARGIN`), 1.5 s lockout after a switch, threat halves every 10 s. Empty table -> `strongest(48)` fallback.
  - Held while `act != NONE` (grab, throw, combo, dive, clap) so a move finishes on its victim, but an unbroken hold lapses
    after `BossThreat.MAX_HOLD_TICKS` (5 s; shared by every boss) so a boss chaining move into move still switches.
- Bosses (`ViltrumiteBossEntity`): the same table (inherited), boss bar, per-hit damage cap.
  Anissa chain dives; Lucan+Vidor pincer, the survivor enrages (+35 % damage, +25 % speed); Kregg quake + grab drives into the
  ground; Thula circles you in reach and dives (v0.18.11; she hung 7 up before); Conquest rampage (5 punches 6 ticks apart; 8 at 3 before v0.18.11) + Unleashed at 50 % (once "armour off"); Thragg scream, breaker (red ring, rise 22), summons
  2 soldiers in phase 2, phases at 66 % / 33 %. Thragg health = 2600 x (1 + 0.5 per extra fighter), only grows.
- Skins: the uniform is the PlanetMinecraft "Viltrumite (bucketblob)" skin (credited to velvet), faces/hands painted by
  `scratchpad/viltrumite_v0187/gen_viltrumite_skins.js`. Blocks/item art: `gen_viltrumite_assets.js`.

## v0.18.8 revamp (see docs/VILTRUM_INVASION_DESIGN.md for the full design)

- **Shared kit** (`ViltrumiteEntity`): ~~Punch Rush~~ (removed in v0.18.11 with Anissa's Blur Barrage, user: "too powerful"; Thragg's Bloodlust now means special moves a third more often), Grab and Drag (`Act.DRAG`, scrapes along the ground, throws when blocked), Hammer Fist on airborne targets (`Act.HAMMER`). Thrown bodies crash into walls/ground with block-crack particles and screen shake only: **no block is ever broken**. `shake(level, at, r, strength, ticks)` sends `TitanShakePayload`.
- **Clash**: a powered player swinging at (or flying into) a Dash Strike or Flyby clashes. Both fly apart; the Viltrumite staggers `STAGGER_TICKS`=30 and takes `STAGGER_DAMAGE`=1.5x.
- **Powerless rule**: `powered(ServerPlayer)` = `HeroTiers.hasAnyPower` or a projecthero item in the chest slot. Everyone else deals `POWERLESS_DAMAGE`=0.25x. Viltrumite weapons are the exception (v0.18.11, `VILTRUMITE_GEAR_REFERENCE.md`).
- **Boss looks (v0.18.8, later pass):** Thragg, Conquest, Kregg, Lucan, Anissa, Vidor and Thula are drawn on the **player model** (`ViltrumiteRenderer`, `PLAYER_MODEL_BOSSES`) with PlanetMinecraft skins in `textures/entity/viltrumite/<id>.png` (sources: `scratchpad/viltrumite_v0188/pmc/SOURCES.txt`; Thula's braid is painted out of both layers, leaving the back of her head clean for a 3D braid; Kregg, Anissa and Thula are slim-armed, so `ViltrumKind.KREGG.slim` is true). They keep their boss size (`scale()*0.9375`), poses, lean and kneel. Their GeckoLib rigs and Conquest's armour pieces are gone (the skin wins; the armour-off phase still runs, it just isn't drawn). Only the **Scout** still uses `ViltrumiteBossRenderer`. The old "doubled Thragg" in the lineup came from the GeckoLib heads: the hat-layer cube was the same size as the head, so the two z-fought and a second face showed.
- **Bosses** (`ViltrumiteBossEntity`, GeckoLib entity, renderers above): per-kind `pickMove` + specials (`signatures(kind)`), taunts `taunt.projecthero.<id>.<event>.<n>` (Vidor answers Lucan), Conquest armour-off phase, Thragg Bloodlust. Models/textures come from `scratchpad/viltrumite_v0188/gen_viltrumite_boss_models.js`; poses are code-driven (`ViltrumitePoses`, shared with the player-model renderer) and the animation file is empty. Sizes: `ViltrumKind.scale()` (Thragg 1.55, Kregg 1.15, Conquest 1.12).
- **Outposts**: Shield Pylons (`viltrumite_pylon`, 4 / fortified 8, at the old lit-band slots) shield the core (`mayBreakCore`). Pushback: `KILL_PUSHBACK`=4 per Viltrumite a player kills, `PYLON_PUSHBACK`=8 per pylon, never below the base radius. A broken core drops a Viltrumite Cache (`dropCache`). Outposts built before 0.18.8 have no pylons and start exposed.
- **Client** (`ViltrumClient`): sky beams within 320 (gold when exposed, dark red for a boss outpost), border wall within 48, shield dome particles, red edge vignette inside territory, HUD radar + outpost panel. `ViltrumNet.Zone` carries pylons/crew/boss kind.
- **Scenes** (`ViltrumScenes`): the scout descends from +40, says five lines (`END`=312 ticks), then opens with a Dash Strike. `viltrum_thragg` arrival (340 ticks: red sky, six escorts land on a ring, Thragg lands with a shockwave). `viltrum_thragg_down` (120 ticks) when Thragg falls on Earth: the fleet leaves, then he dies. `pack()` stores the height with a +50 offset.
- Tests: `ViltrumRevampGameTests`.

## Thula's braid (v0.18.8)

`client/viltrumite/ThulaBraidLayer` on `ViltrumiteRenderer` (draws only for Thula; her skin has the braid painted out). A Verlet chain of ~40 short
tapering links in world space, brought into the model frame each frame through the layer pose. At rest it springs onto a fixed wrap path
(nape, over her left shoulder, a coil across neck and chest, over the right shoulder, down her back to calf height). Any non-rest pose,
moving faster than 0.09 b/t, or getting hit (plus 1.5 s) lets it go tip first into a free rope (gravity, speed-scaled drag, ripple),
and it wraps back root first. Collides with her head/body/arm/leg boxes in their posed frames and the ground. State is a weak-keyed map,
client only (nothing for ServerStateReset). It ends in a forearm-long double-edged blade (two extra chain points held straight,
hinged at a dark wrap): point-down to the ankle at rest, trailing point-back when it flows. The plait is 0.053 thick at the root (0.78x of the
first cut), the wrap path ends at the knee.

**Braid Lash** (`S_LASH`, Thula only, in her pickMove rotation, target within 14): she closes to ~3 blocks, rears back 14 ticks with the
dash tell (low sweep, flash, sparks) while the braid whirls overhead, then on tick 14 whips the blade at her threat target: `punch()`,
0.7 knock back, if within 4.2 and in sight. The synced `LASH` (target id, -1 otherwise) drives the client whirl and fling. Test:
`ViltrumiteFlightGameTests.thulaBraidLashHitsFromAFewBlocks`. Texture: `scratchpad/viltrumite_v0188/gen_thula_braid_texture.js`; film harness
`scratchpad/viltrumite_v0188/ThulaBraidHarness.v0188.java.txt`.

## Thragg arena contract

`ArenaLink.wire()` sets `ViltrumArena.setDuelStarter((l, c, f) -> ThraggDuel.start(l, c, f))` and
`ThraggDuel.ended = ViltrumArena::onDuelEnded`. Thragg's death in the arena -> `onDuelEnded(level, centre, true)` + Earth invasion
ends (`endByArena`). 10 s with no standing fighter within 64 -> `onDuelEnded(..., false)` and he leaves.

## Static state

`ViltrumScout.timerBar` and `ViltrumInvasion.bar` are cleared in `ServerStateReset` (`clearStatics`). Everything else is in the
SavedData. Client statics reset on disconnect.

## Commands

`/projecthero viltrum status | start | end | skip <days> | pressure <0-100> | inform | scout | outpost [fortified] | finale |
boss <kind>`.

## Tests

`src/gametest/java/com/projecthero/mod/viltrumite/ViltrumInvasionGameTests.java` (in the feature package to reach the
package-private steps). `ViltrumiteThreatGameTests`: switch on out-damage, no switch mid-grab, the hold cap. `ViltrumiteFlightGameTests`: fights on at 10 %, chase > cruise when far (and per kind), Dash Strike closes then cools down. `ViltrumiteThreatGameTests`: switch on out-damage, no switch mid-grab, the hold cap.

## v0.18.11: rewards

Everyone who really fought gets their own share (`ViltrumRewards`), named ones leave trophies and special items, and only the first 12 soldiers of an outpost carry Plating. The Viltrumite Cache no longer spills on the ground. Numbers: `VILTRUMITE_GEAR_REFERENCE.md`.
