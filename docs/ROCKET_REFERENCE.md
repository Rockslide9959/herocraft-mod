# The rocket (v0.18.2)

How players without a flying power get to space. Code: `space/rocket`, `client/space/rocket`. Text and sounds have their own namespace,
`assets/projecthero_rocket`. Art, data and sounds come from `scratchpad/rocket_v0182_model.js` and `rocket_v0182_assets.js`.

| Class | What it does |
|---|---|
| `RocketData` | The truth: one saved record per rocket (owner, stage, fuel, where it stands, home pad, where it's flying to). `epoch` marks old bodies as leftovers |
| `RocketEntity` | Only the body. No physics: both sides place it from the phase and its tick, so position packets are ignored |
| `RocketMath` | Every number and curve: fuel, phases, climb, cruise, descent, thrust |
| `RocketLanding` | Finds a safe flat spot (not in a structure, the Maw, shade, vents or crystals), or the home pad |
| `Rockets` | Registration, who may fly, building, recall, and what happens after a logout or crash |
| `LaunchPadBlock` | `rocket_pad` (the Sky Fortress owns the id `launch_pad`). 25 lock into one painted pad |
| `RocketCamera`, `RocketRenderer`, `RocketClient`, `RocketScreen` | The launch film, the model's moving parts, smoke/sound/HUD, the flight computer |

**Phases:** PARKED, COUNTDOWN 200 ticks, then the flight: liftoff to touchdown is always `FLIGHT` = 1200 ticks (v0.18.7, user: one minute).
ASCENT 320 (260 off a planet), CRUISE in the space dimension = the rest (`cruiseTicks`: 580 / 640), DESCENT 300.

**The film (v0.18.7):** `RocketCamera.ascent/cruise/descent` cut each phase into shots by fraction, so planet launches cut at the same beats.
Climb: ground tripod, from above, from below as the sky turns black, it pulls away. Cruise: ahead looking back, an orbit round it, down by the
engine, a still camera it streaks past, over the shoulder as the body grows. Descent: from above, alongside as the burn lights, the tripod.
`RocketClient.stream` hangs END_ROD dust ahead of the nose so the cruise has speed. The cruise line (`RocketMath.cruiseLine`) starts
`CRUISE_SPEED` x cruise ticks out, stretched level, stopped short of the belt, the giant and its ring, other bodies' air and the Earth
(`openSpace`); if the sunlit side is blocked it swings round the body. The landing spot keeps a radius-4 ticket the whole flight.

**Fuel:** tank 100. Earth to Moon 20, Mars 35, icy moon 50. Launching needs the leg plus the way home to Earth.

**Nobody gets lost**
- The crew carry the `rocket_ticket` attachment in flight. After a logout they go back to their seat, or out beside the landed rocket.
- If everyone logs out, or the server stops, `Rockets.finish` stands the rocket at its landing spot.
- A missing body respawns from the record. A rocket dug out from under sinks to the next ground.
- An empty hand on an empty finished pad shows where it is; sneaking calls it there. The Distress Signal takes a player home.

**Hooks elsewhere:** `SpaceOxygen.registerCabin` (cabin air), `SpaceTravel.tickPlayer` (the rocket moves its own crew), `PlayerMixin` (no getting out in flight).
If the helmet or tank rules change, update `Rockets.airFor`.

Tests: `RocketGameTests`. GameTestServer has no planet dimensions, so whole flights are only checked by the film harness
(`scratchpad/RocketFilmHarness.v0182.java.txt`).
