# The Incursion (v0.18.11, parts 1 to 3)

Doctor Doom's big event, built in seven parts. In the game: the Multiverse Gate and its opening (1), Latveria and its defenders (2), and
Doom's castle with the three witches (3), which took the Doomsday Clock's place. Still to come: the crash and Battleworld (4), the other
Earth (5), the lab, machines and defence (6), played through and balanced (7).

## Where things are
| File | What |
|---|---|
| `incursion/Incursion` | Two presses, room check, scene start and end, countdown, tremors, Heliodor's coming and going, commands |
| `incursion/IncursionState` | Saved: phase NONE, SCENE or COUNTDOWN, ticks left, gate, rest days |
| `incursion/WorldEnding` | One big event at a time: Doomsday Clock, Galactus, Viltrumite invasion, Incursion |
| `incursion/GateTimes` | When everything in the scene happens, in seconds of the approved preview; the full and the short cut |
| `incursion/entity/HeliodorEntity`, `HeliodorBoltEntity` | The first witch. Never saved |
| `client/incursion/GateScene` | The scene: cameras, poses, sounds, effects. Places are the preview's, from the machine's foot |
| `client/incursion/Hex` | Doom's magic: threads, dark fire, flakes, bindings, portals in squares, fog |
| `client/incursion/SceneFigure`, `ScenePose`, `GateMachine` | Figures that only exist in a scene, straight-limbed poses, the running machine |
| `client/incursion/IncursionClient` | The other Earth, the countdown display, Broken Mind |
| `scratchpad/incursion/*.js` | Make the textures and models |

## Rules
- The countdown is 4 days of 24000 ticks. It ignores sleep and the time of day, stops while nobody is online or the game is frozen.
- Until part 4, at the end nothing bad happens: the Earth drifts past, and the Gate rests for 3 days.
- A scene that is cut short (restart, everybody leaves) counts as seen: the countdown starts.
- Heliodor is not saved. She stands at the gate's place while a player is within 36 blocks, slips away when all are gone, and comes back
  whole. One hit takes at most 24 health (48 while stunned).
- `config/projecthero_incursion.json`: `enabled`, `countdownDays`, `restDays`, `tremors`, Heliodor's health.
- `/projecthero raid start|end|advancetimer|removetimer incursion`. `advancetimer` goes to the next day, or ends the scene.

## Shared cutscene additions (`cinematic/`)
`CinematicFx.view` (own camera and field of view), `solid`, `dim` (darkens the ground), `pose` (the players in the scene), and
`CinematicScript.skippable`: the jump key votes to skip, and it ends for everybody once all have voted.

## Latveria (`incursion/latveria/`)
| File | What |
|---|---|
| `LatveriaSite` | Where it lies: once per world, 6000 to 10000 blocks out, in land nobody has generated yet; saved. The shard and its door |
| `LatveriaPlan` | Reads `data/projecthero/latveria.bin` (made by `scratchpad/incursion/latveria/make_latveria.js`) |
| `Latveria` | Builds the land as its chunks load, protects the castle, regrows the rest; `at`, `exact`, `HILL` |
| `LatveriaDefence` | Outside the countdown: warning, 3 groups of Doombots, Captain, Heliodor, Doom (stages 1 and 2). In it: patrols. Falling, the way home, rewards |
| `LatveriaCastle` | In the countdown: Heliodor at the bridge, Emerald and Amethyst in the court, Doom in the hall (all 4 stages) |
| `LatveriaScenes` | The timing of scenes 2 to 5, 13 and 14; the client half is `client/incursion/LatveriaFx` |
| `ThroneBlock`, `FormBlock` | The throne (drawn by `ThroneRenderer` from `throne.bin`, `scratchpad/incursion/latveria/make_throne.js`) and its solid shape |

- Coordinates: `Latveria.exact(level, x, y, z)` are the castle's own. Hall x 104 to 136, z 84 to 136, floor y 70; court about [120, 70, 150]; bridge z 176 to 239.
- `IncursionState.castle` (HELIODOR, PAIR, THRONE) and `doomLeft` are saved, the fighters are not. Everybody out: he sits down again and gets 10% back.
- A witch who kneels alone for 45 s is raised by Doom once with half her health. Both down at once ends it.
- When Emerald holds somebody in crystal, Amethyst answers with the dead. Whoever enters the hall too early is put out.
- Falling: no death. Outside about 1500 blocks back, in the castle's zone during the countdown only to the road. 2 hearts, everything kept.
- Beating Doom in the castle ends the Incursion (`message.projecthero.incursion.stopped`), plays scene 14 and gives shard, tally, experience and, once, the trophy.

## Doom (`IncursionDoomEntity`)
One class for the hill and the castle. `castle()` gives him stages at 75, 50 and 25% (outside: one at 50%). Stage 3 borrows: hexes (scarlet), leap
(violet), beam (gold, in `BeamClash`), shield (blue, open from behind), a Sentinel whose beam makes him stagger. Stage 4 wears
`doom_unmasked.png` (`scratchpad/incursion/make_doom_unmasked.js`), steps through the air and chains two moves. On the throne (`SIT`) the client
draws a `SceneFigure` in `ThronePose`, the same as scene 13, so nothing jumps when the scene begins.

## The Doomsday Clock is retired
`DoctorDoom.RETIRED`: it never starts, neither by itself nor by command; scheduled ones are dropped, and one still running in an old save ends when
the server starts and puts its blocks back. The classes stay because the Embassy, Doombots, effects and items are used elsewhere.

## Signs on snow
Doom's light is added to what is behind it, so thin green on snow turns white. Warning rings and lines go through `Hex.sign`, which lays a dark
edge under the light.

## Test runs
`scratchpad/incursion/play.sh "<modes>" <out>`: `acts` (scenes), `moves` (Doom outside), `waves` (the defence played), `castle` (witches, scene 13,
stages 3 and 4), `siege` (the castle played).
