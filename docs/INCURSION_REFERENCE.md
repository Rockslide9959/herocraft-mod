# The Incursion (v0.18.11, part 1: the opening)

Doctor Doom's big event, built in seven parts. Only part 1 is in the game: the Multiverse Gate, the opening scene, Heliodor, the
countdown, the other Earth in the sky and the Latverian Shard. The Doomsday Clock (`doctordoom/`) stays until part 3 replaces it.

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
- At the end nothing bad happens: the Earth drifts past, and the Gate rests for 3 days. The shard never takes anybody anywhere yet.
- A scene that is cut short (restart, everybody leaves) counts as seen: the countdown starts.
- Heliodor is not saved. She stands at the gate's place while a player is within 36 blocks, slips away when all are gone, and comes back
  whole. One hit takes at most 24 health (48 while stunned).
- `config/projecthero_incursion.json`: `enabled`, `countdownDays`, `restDays`, `tremors`, Heliodor's health.
- `/projecthero raid start|end|advancetimer|removetimer incursion`. `advancetimer` goes to the next day, or ends the scene.

## Shared cutscene additions (`cinematic/`)
`CinematicFx.view` (own camera and field of view), `solid`, `dim` (darkens the ground), `pose` (the players in the scene), and
`CinematicScript.skippable`: the jump key votes to skip, and it ends for everybody once all have voted.
