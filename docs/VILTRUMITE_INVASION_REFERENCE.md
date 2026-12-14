# Viltrumite Invasion (v0.18.7)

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

`projecthero:viltrumite` (regular, player model, 16 skins: 0-7 wide men, 8-15 slim women; the variant is saved). Bosses each have
their own type id: `viltrumite_scout`, `anissa`, `lucan`, `vidor`, `kregg`, `thula`, `conquest`, `thragg`. Stats in `ViltrumKind`.

- Regular: 250 HP, Kryptonian-level punches (24), flies, combos, grab+throw, dive slam, sonic clap; targets the highest
  `powerScore` (hero tier, hero powers, experimental, attack, health, armour); regen 1 %/s after 5 s unhurt; flees below 25 %
  until 75 % or 30 s.
- Bosses (`ViltrumiteBossEntity`): shared `BossThreat` (range 64, held while mid-move), boss bar, per-hit damage cap, never flee.
  Anissa chain dives; Lucan+Vidor pincer, the survivor enrages (+35 % damage, +25 % speed); Kregg quake + grab drives into the
  ground; Thula hovers 7 up and dives; Conquest rampage + armour off at 50 %; Thragg scream, breaker (red ring, rise 22), summons
  2 soldiers in phase 2, phases at 66 % / 33 %. Thragg health = 3200 x (1 + 0.65 per extra fighter), only grows.
- Skins: the uniform is the PlanetMinecraft "Viltrumite (bucketblob)" skin (credited to velvet), faces/hands painted by
  `scratchpad/viltrumite_v0187/gen_viltrumite_skins.js`. Blocks/item art: `gen_viltrumite_assets.js`.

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
package-private steps).
