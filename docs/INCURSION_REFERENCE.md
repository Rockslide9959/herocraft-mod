# The Incursion (v0.18.11)

Doctor Doom's big event, built in seven parts. In the game: the Multiverse Gate and its opening (1), Latveria and its defenders (2),
Doom's castle with the three witches (3), the crash, Battleworld and the way back (4), the other Earth (5), the lab, the machines and the
defence of both Earths (6). Part 7 played it through alone (harness modes `story`, `storygod`, `storydoom`) and with two clients (`duohost`, `duoguest`).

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
- At the end the Earths collide (part 4). With `battleworld` off the other Earth drifts past instead, and the Gate rests for 3 days.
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

## Battleworld (`incursion/battleworld/`)
| File | What |
|---|---|
| `ClosedWorld` | Closing and opening the old world, where everybody was (`HOME`), the two rules in `settle` that bring players over and back, who may cross |
| `Battleworld` | The crash, waking, falling asleep places, guarded places, the way home |
| `BattleworldState` | Saved: closed or not, epoch, land, supplies, war clock, sources, upgrades, stocks |
| `Lands`, `LandsPainter`, `BattleworldGenerator` | The ground of the four lands; all places are fixed numbers from the middle |
| `War`, `WarSoldiers` | The four battles; guards, patrols, vaults, cages, pits |
| `Sources`, `LoadEntity` | The three power sources and the crates. Carried things, never items |
| `Market`, `RuneItem`, `CampNet` | Goods, runes, the camp's screen and the operators' commands |
| `GodThrone`, `GodArena` | The door, God Emperor Doom's fight (his body is `IncursionDoomEntity.god`) in the `doom_throne` dimension |
| `BattleworldScenes`, client `BattleworldFx`, `BlockEarth` | Scenes 15 to 18 |

- **The old world is never deleted or copied.** Its levels stop: no entities, block entities, block ticks, crops, fire or spawns
  (`ClosedWorldLevelMixin`, `ClosedWorldChunksMixin`). Only its clock runs on, because the mod's timers read it; the time of day is put back.
- Every Battleworld gets a new number (`epoch`) and lies 4096 blocks further out, so the last one's buildings never show up again and nothing has to be deleted.
- `HeliodorEntity.strike` is the blow of every enemy here (witches, all forms of Doom, war commanders, Superior Spider-Man): at most 40% of somebody's health, at least 33% of the hit gets through armour. Only a worn nanotech suit (Mk XVI to XX, `Nanites.shrugs`) that isn't empty takes just what its own shrug lets through, decided before the hit.
- Alone it must be winnable: a vault's witch comes when two or fewer of its soldiers stand, beaten guards stay beaten for 5 minutes (`WarSoldiers.HELD`), and before God Emperor Doom everybody has three lives (`GodThrone.LIVES`). A deadly blow there never shows the death screen: `GodThrone.falls` runs before powers that refuse to die. While nobody stands he heals to the top of his last third.
- Players are moved by state, not by event: closed and no `HOME` of this epoch = over there; open and a `HOME` = back. That covers offline
  players, new players and a restart at any moment.
- Animals, suits and items don't cross by themselves (`ClosedWorldEntityMixin`); pets within 24 blocks come along with their owner.
- Other raids and world events wait (`EventManager`). Everything in Battleworld with a clock only runs while somebody is online.
- `/battleworld crash|begin|finish|sources|war <kind> <land>` for operators; `front` and `vote` are what the chat buttons send.
- Settings: `battleworld`, `oldWorldReturns` (off = the loss is permanent), `godHealth`, `godHealthPerExtraFighter`.

## The other Earth (`incursion/other/`)
| File | What |
|---|---|
| `OtherEarth` | Coming and going, guarded city, his answer, throwing players out, rewards at the end, `/otherearth` |
| `OtherPlan`, `OtherPainter`, `OtherGenerator` | The city, made with the City's public planner and painter; nothing in `city/` is changed. A new Incursion = a new city further out |
| `SuperiorEntity` | His fight (three stages) and his help. Never saved; `IncursionState` keeps answer, health left and time down |
| `WebPaths` | Where he can swing: a free curve, something real to fix the web to, a wall or roof to land on. No state |
| `SuperiorWebEntity`, `SpiderBotEntity` | Web shot, bomb, net, mine and the web that ties; the three kinds of robots |
| client `RoofGlow` | The glowing roof and its beam: drawn, no blocks, so older Earths have it too. On while `OtherEarth.GUIDED` (synced) is set: until he has answered |
| `WebTrap`, `WebBarPayload` | The bar to break free. Part 6 uses it for the theft: `WebTrap.wrap(player, whatHappensWhenLost)` |
| `SuperiorSuitItem`, `SuperiorArmsItem`, `SuperiorGear` | What players get, and what it does by itself |
| `OtherScenes`, client `SuperiorFx` | Scenes 6a and 6b, in the previews' numbers |
| client `BentPose`, `SuperiorFigure`, `SuperiorRenderer` | Bending elbows and knees, the four arms, one pose per move |
| client `Strands`, `OtherClient` | Webs and solid one-colour shapes; suit, arms on players, web bar, the sign, the Earths in the sky |

- The answer is thrown once per Incursion (`superiorHelpsChance`), when the first player reaches the roof of the laboratory.
- Arriving says only where to go ("Go to the glowing rooftop"), never whose Earth it is, and only until he has answered.
- **How he moves.** Between two attacks he nearly always swings to another place (`changesPlace`): a wall (`PERCH`, the arms hold and climb it),
  a roof, or straight into `KICK`, `SWOOP` (through somebody) or `ZIP`. The thread always ends on a block or on the sign. The other hand may shoot.
- **Flyers** (`aloft`: nothing within 3.2 blocks under them): `ZIP` up along a web, `AIR` (three blows), `SLAM` (their flight is switched off once, they
  can take off again at once; 14 more damage if they hit the ground). At most one `AIR` in 4.5 s. A shield or a wall stops the web, 30 damage knock him off.
- **Webs** never come more than twice in a row, and what takes the ground from under somebody's feet has a shared pause (`controlAt`).
- **Arms** come out when the fight begins and are gone out of fights. Stage 2 adds `JAM`, `SKEWER`, `HIDE`, mines; stage 3 is faster, adds `BLOSSOM`, and arms break off.
- **Spider-Bots** from the third second of the fight on, 1 + stage at a time, at most 2 + 2 x stage + further players, never over 8; gone when he is beaten.
- He dodges four blows in a row, then is open for 3 s. Two sides at once, wide blasts and his own attacks get through, but after 40 health (more
  with more players) without an opening he twists away for a moment, and an opening ends after 95. One blow takes at most
  26 health, 48 while he is open. The attack he has seen most is dodged more easily until it changes.
- Why he hardly swung, webbed or fought in the air before (until 2026-12-28): he swung only if his target was more than 15 blocks away or 4.5 above him
  and he stood on the ground with nothing else to do; against a flyer that swing ended on the ground *below* them, so he went up and down without
  ever attacking; every dodge cut off what he was doing, so against somebody quick he did nothing but dodge; and beams and blasts all got through with
  no limit, so his 900 health were gone before the webs, arms and robots of the later stages had a turn.
- A blow that would kill a visitor while he is hostile throws them home with everything they carry; back in after 60 s.
- Beaten = down for 20 minutes, then he gets up. Gifts once per player, ever (`superior_rewarded`).
- Settings: `otherEarth`, `superiorHelpsChance`, `superiorHealth`, `superiorHealthPerExtraFighter`, `superiorAllyHealth`.

## Test runs
`scratchpad/incursion/play.sh "<modes>" <out>`: `acts` (scenes), `moves` (Doom outside), `waves` (the defence played), `castle` (witches, scene 13,
stages 3 and 4), `siege` (the castle played).

His fight: `spmoves` (each move), `spglow` (the roof from everywhere), `spfight:<kryptonian|sentry|thor>[:fly][:film]` (a scripted hero with that power fights him; the
log says how long he lasted and what he did). S tiers call a hit off and deal themselves a smaller one, so `Entity.hurt` says "missed": `SuperiorEntity.strike` looks at their health instead.

Battleworld: `bwscenes` (scenes, every place, the camp's screens), `bwwar`, `bwgod`, `bwsave` (compares every block, chest and animal of the
old world before, during and after, with a restart in the middle).

## The laboratory and the two machines (`incursion/machines/`, part 6)
| File | What |
|---|---|
| `latveria/LatveriaLab` | The hall under the castle, built with it; its red alarm lights |
| `MachineState` | Everything that is saved: where each machine is, the half hour, Doom's side, health and breaking (in `IncursionState`) |
| `Machines` | Taking, carrying (`CARRIES`), dropping, setting up, starting, the alarm, `/incursionmachines set/start/sense/sense_there/soon/end` |
| `Thief` | The Superior Spider-Man after a "no": takes a machine from a back or an empty square and breaks it on his roof |
| `Defence` | The 30 minutes: Doom and the witches, gates between the machines, fallen players, his help, losing and winning |
| `MachineScenes`, client `MachineFx` | Previews 8 to 12 and "He gets back up". Each Earth sees its own half: `MachineFx.clock` turns a scene's second into the preview's |
| client `MachineClient`, `MachineModel` | The machine standing and on a back, its beam, the timer |

A loss takes the machines away until the next Incursion; the countdown never drops under 10 minutes then. A win ends the Incursion
(`message.projecthero.machines.saved`) and, like beating Doom in his castle, sets `IncursionState.visits`: from then on sneaking and using a Multiverse
Gate opens a way to his Earth while no Incursion runs, and a gate on his square leads back. While both machines run the countdown stands still.
