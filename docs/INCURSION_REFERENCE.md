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
- The countdown is 4 days of 24000 ticks (`countdownDays`). It ignores sleep and the time of day, stops while nobody is online or the game is frozen.
- Days 1 to 3: an orb that grows. The last day: `OverheadEarth`, the ground of the other Earth over the whole sky. The orb takes 45 s to open up (`IncursionClient.TURN`), then it sinks from 130 to 42 of its own blocks. If there is only one day, its second half. From the other Earth ours looks the same. The crash scene begins with it (`IncursionClient.meets`).
- `OverheadEarth` is three meshes and a painted map per Earth, made once in the background, drawn at `AFTER_SETUP` (after the sky, before the first block) and scaled in front of the far plane. No chunks.
- **Holding it up** (`incursion/hold`, client `HoldClient`), only on the last day, on both Earths:
  - Who and where: `HoldRules`. Kryptonian, Thor, Sentry, Viltrumite, Saiyan from Super Saiyan 3 up (no apes, no Kaioken alone), Silver Surfer, Shazam, Adam Warlock, Vision and Doctor Fate, flying, from half way up (Y 632 when the day begins, 152 at the end). The Hulk only in the last 5 minutes, in a leap 12 blocks over the ground or standing at Y 100 or higher. Not Iron Man's suits. The use key begins it; sneaking keeps the key's normal use.
  - **Shang-Chi** (user, 2026-12-31) is the only one who does it from the ground, any time on the last day: standing under the open sky, looking up at least 40 degrees, all ten rings on his arms (`HoldRules.RINGS`). Same notes, strength, pace and rest. `shangchi/RingSky` sends the rings up (`RingShape.SKY`) and calls them home; `HoldPayloads.Sky` tells everybody in his world, however far away, and `client/shangchi/SkyRings` draws them right after `OverheadEarth`, in the sky's own pass: the rings stay small and race along huge paths round a point 30 blocks before him, with trails of light and teal veils. `tip` goes from flat circles (0) through a flower (half) to an upright pillar (1), by time and by how hard it pushes back; losing strength makes them wobble and thin. One buffer, one draw call. The planet stays where it is for him: it is not "in his hands" (`HoldClient.under`).
  - `HoldChart` makes the notes from a seed, the same on both sides. A step every 2 minutes: faster, double notes, long notes, cracks over the lanes, then faster and thicker. `Hold` counts strength (100): a hit gives 2.2 and less with every step, a miss costs 7 and more, and the weight grows until even perfect play ends (about 15 minutes).
  - The timing is judged on the player's computer; the server only checks that an answer is possible, counts each note once and takes 8 s of silence as a miss.
  - `Holding` sets `IncursionState.pace` (one 0.5, two or more 0.25) and `lift` (only to look at). No boss, bot or patrol may choose a holder (`BossTargets`, `LatveriaDefence`). A hit costs 8 strength but never ends it.
  - It ends when they are thrown down, let go, die, log out, lose the power or leave the place, or when the machines start or the Incursion ends. The landing never hurts. Then 3 minutes of rest (saved), except after letting go within 15 s or when the Incursion ended it.
- The money of Battleworld is called **Doom Tokens** (user, 2026-12-28; before: Doom Marks). The item id `doom_mark`, saved fields and guide keys keep the old word.
- **Space stays open** all the time (user, 2026-12-28; it was closed for a few hours of development). The other Earth hangs at `OtherEarth.IN_SPACE`; one flies into it and out of it again (`OtherEarth.travel`), or takes the Shard's gate. A fall out of its sky never hurts (`OtherEarth.FALLING`). Whoever is in space when the Earths meet sees the crash and wakes in Battleworld like everybody else; `ClosedWorld.HOME` brings them back to the same place in space.
- At the end the Earths collide (part 4). With `battleworld` off the other Earth drifts past instead, and the Gate rests for 3 days.
- A scene that is cut short (restart, everybody leaves) counts as seen: the countdown starts.
- Heliodor is not saved. She stands at the gate's place while a player is within 36 blocks, slips away when all are gone, and comes back
  whole. One hit takes at most 5% of her health (twice that while stunned).
- `config/projecthero_incursion.json`: `enabled`, `countdownDays`, `restDays`, `tremors`, health of the witches and Doom (version 2 resets those eight numbers).
- `/projecthero raid start|end|advancetimer|removetimer incursion`. `advancetimer` goes to the next day, or ends the scene.

## Shared cutscene additions (`cinematic/`)
`CinematicFx.view` (own camera and field of view), `solid`, `dim` (darkens the ground), `pose` (the players in the scene), and
`CinematicScript.skippable`: the jump key votes to skip, and it ends for everybody once all have voted.

## Latveria (`incursion/latveria/`)
| File | What |
|---|---|
| `LatveriaSite` | Where it lies: once per world, 6000 to 10000 blocks out, in land nobody has generated yet; saved. `of` is the one the story is about, `all` also the small first one of older worlds |
| `LatveriaPlan` | `get()`: today's land, 1104 blocks across, from `latveria2.bin` (made by `scratchpad/incursion/latveria2/make.js`). `first()`: the old 816 one from `latveria.bin`, for the rest of old lands and for Battleworld's castle |
| `LatveriaPlaces` | The one table of named places (hill, court, hall, seat, laboratory, balcony, the boxes and frames). Today's comes from `latveria2/places.js` through the file |
| `Latveria` | Builds the land as its chunks load, protects the castle, regrows the rest; `places(level)`, `at(level, place)`, `local(level, point)` |
| `LatveriaDefence` | Outside the countdown: warning, 3 groups of Doombots, Captain, Heliodor, Doom (stages 1 and 2). In it: patrols. Falling, the way home, rewards |
| `LatveriaCastle` | In the countdown: Heliodor at the bridge, Emerald and Amethyst in the court, Doom in the hall (all 4 stages) |
| `LatveriaScenes` | The timing of scenes 2 to 5, 13 and 14; the client half is `client/incursion/LatveriaFx` |
| `ThroneBlock`, `FormBlock` | The throne (drawn by `ThroneRenderer` from `throne.bin`, `scratchpad/incursion/latveria/make_throne.js`) and its solid shape |

- Coordinates are the land's own: `Latveria.at(level, Latveria.places(level).court())`. A y of 0 means "on the ground there". The scenes' preview numbers get a frame added (`hallFrame`, `hillFrame`, `labFrame`).
- Changing the land: edit the scripts in `scratchpad/incursion/latveria2/` (`land` terrain, `castle`, `rooms`, `town`, `outer`, `places`, `detail` for everything a walker sees up close: banners, stone guards, furniture, lamp strings, signs, stones; `snow`, `light`, `wild`), then `node make.js --check --write`. `--check` walks from the road to every place, house and chest and looks for floating blocks. `bash pic.sh h1,t3` draws views from `shots.js` with the game's own textures. The ground's materials, trees and `hash` exist twice, in `core.js`/`trees.js` and in `LatveriaPlan`: change both.
- Stone mixes (`@wall` and so on) are one entry in the file; which block stands where comes from `hash(u, y, v)`.
- Older worlds: the small first Latveria stays as a place without fights or repairs if anybody ever saw it, else it is forgotten. The new one is chosen once, in untouched ground. A running Incursion ends in the old one (`finishing`).
- Mist, birds and the hall's light: `client/incursion/LatveriaAir`. Loot: `loot_table/chests/latveria_*.json`.
- `IncursionState.castle` (HELIODOR, PAIR, THRONE) and `doomLeft` are saved, the fighters are not. Everybody out: he sits down again and gets 10% back.
- A witch who kneels alone for 45 s is raised by Doom once with half her health. Both down at once ends it.
- When Emerald holds somebody in crystal, Amethyst answers with the dead. Whoever enters the hall too early is put out.
- A deadly blow (`LatveriaDefence.falls`): thrown out, outside about 1500 blocks back, in the castle's zone during the countdown only to the road; 2 hearts, everything kept. **At most once in 10 minutes for each player** (`SPARED`, `spares`; user, 2026-12-28); otherwise a normal death by the world's rules, and powers that refuse death may do so. The user wants no hint of this anywhere in the game: no text, bar or Guidebook line.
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
| client `RoofGlow` | The glowing roof and its beam: drawn, no blocks, so older Earths have it too. Houses round the arrival square hide the roof, so `hidden()` draws its edge and beam through them (`Hex.through`, no depth test) from 30 blocks on. On while `OtherEarth.GUIDED` (synced) is set: until he has answered |
| `WebTrap`, `WebBarPayload` | The bar to break free. Part 6 uses it for the theft: `WebTrap.wrap(player, whatHappensWhenLost)` |
| `SuperiorSuitItem`, `SuperiorArmsItem`, `SuperiorGear` | What players get, and what it does by itself |
| `OtherScenes`, client `SuperiorFx` | Scenes 6a and 6b, in the previews' numbers |
| client `BentPose`, `SuperiorFigure`, `SuperiorRenderer` | Bending elbows and knees, the four arms, one pose per move |
| client `Strands`, `OtherClient` | Webs and solid one-colour shapes; suit, arms on players, web bar, the sign, the Earths in the sky |

- The answer is thrown once per Incursion (`superiorHelpsChance`), when the first player reaches the roof of the laboratory.
- Arriving says only where to go ("Go to the glowing rooftop"), never whose Earth it is, and only until he has answered. It comes 50 ticks after arriving (before that the loading screen hides it), and they are turned towards the roof.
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
log says how long he lasted and what he did). S tiers call a hit off and deal themselves a smaller one, so `Entity.hurt` says "missed": `SuperiorEntity.strike` looks at their health instead (they lose at least 22% of the hit, others 33%).
- Measured with 2400 health and one scripted hero: Superman 3:29 (no deaths), Sentry 4:05 (5 deaths). With 1800 health Superman needed 2:20. Thor and two players are not measured.
Measure at 20 ticks a second only: at 60 the scripted hero hits far less often and a fight of two minutes looks like four.
An opening lets 60 damage through and comes at most every 7 seconds, except after four dodges, a lost arm and a broken hold (`openAgain`); between them about 4 a second get through (`BURST`).

Battleworld: `bwscenes` (scenes, every place, the camp's screens), `bwwar`, `bwgod`, `bwsave` (compares every block, chest and animal of the
old world before, during and after, with a restart in the middle).

## The laboratory and the two machines (`incursion/machines/`, part 6)
| File | What |
|---|---|
| `latveria/LatveriaLab` | The hall under the castle, built with it; its red alarm lights |
| `MachineState` | Everything that is saved: where each machine is, the half hour, Doom's side, health and breaking (in `IncursionState`) |
| `Machines` | Taking, carrying (`CARRIES`), dropping, setting up, starting, the alarm, `/incursionmachines set/start/sense/sense_there/soon/end` |
| `Thief` | The Superior Spider-Man after a "no": takes a machine from a back or an empty square and breaks it on his roof |
| `Bots` | Waves of Doombots at both machines, from second 10: 4 to 12 at once, a Captain every fourth wave, every third bot goes for the machine |
| `Defence` | The 30 minutes: visits of Doom and the witches (150 s there, 120 s gone; surviving counts), gates between the machines, fallen players, his help, losing and winning |
| `MachineScenes`, client `MachineFx` | Previews 8 to 12 and "He gets back up". Each Earth sees its own half: `MachineFx.clock` turns a scene's second into the preview's |
| client `MachineClient`, `MachineModel` | The machine standing and on a back, its beam, the timer |

**How fast a machine breaks** (2026-12-28): 40 seconds with nobody there (`Defence.BREAKS` 800). While whoever fell is on the way back, only the Doombots tear at it (8 a second at most). Measured over the
30 minutes with scripted heroes: Superman and Thor hold both, at worst 37% broken, 55 falls together; Superman alone with the Superior Spider-Man's help holds them too, at worst 84%, 33 falls.

A loss takes the machines away until the next Incursion; the countdown never drops under 10 minutes then. A win ends the Incursion
(`message.projecthero.machines.saved`) and, like beating Doom in his castle, sets `IncursionState.visits`: from then on sneaking and using a Multiverse
Gate opens a way to his Earth while no Incursion runs, and a gate on his square leads back. While both machines run the countdown stands still.

## How strong they are (user, 2026-12-28)

"The witches should be as powerful as thragg and dr doom should be more powerful ... it should take at least 2 S tiers to defeat dr doom."
Everything is in `entity/Might`; the numbers at the moves are multiplied there. God Emperor Doom has his own numbers (below); his souls and the war commanders are left as they were.

| | Thragg | Each witch | Doom (outside, castle, machines) |
|---|---|---|---|
| Health | 2600, +50% per extra player | 2600, +1300 per extra player | 6500, +2600 from the third player on |
| One hit takes at most | 5% | 5% (10% stunned) | 3.5% (7% open) |
| Big hit, before armour | 38 | 29 to 50 | 22 to 38 (`doomDamage` 0.75) |
| Gets through the S tiers' defence | 20% | at least 22% | at least 25% |
| Most of somebody's health per hit | - | 40% (20% for what ticks) | 40% (20% for what ticks) |

- **Two attackers a target**: `Might.turn` (a third witch circles, places change every 8 s) and `Might.mayGoBig` (one big move a target).
- **Snare** (witches): whoever stays more than 4.5 blocks above her for 3 s is dragged down; breaking her line of sight in the first 1.5 s stops it.
- A witch who loses 6% of her health in a short time steps away in smoke and answers with bolts. Under half her health she pauses half as long.
- **Doom's force field** (`Might.field`), for each attacker by itself: 120 damage at once, then 12 a second (24 while he is open); of the rest 8% counts. The S tiers do about
  45 to 110 a second on paper, so without it two of them would need one to two minutes.
- **He mends** 0.2% of his health a second while only one player has hurt him within the last 2 minutes (not while he is open), so a friend who fell has time to walk back.
- **Measured** (scripted heroes with their real powers who dodge only part of it): a witch falls to one S tier in 55 to 90 seconds, who falls none to three times. One alone against Doom: 81 to 95% of him
  left after 3 minutes, up to 13 falls. (Doom hit harder then.)
- **Two against Doom since a deadly blow really kills** (heroes who back off when low and are gone 45 to 100 s after a fall), at `doomDamage` 1: Superman and Thor 869 s, Sentry and Hulk 1084 s with
  8 falls, Viltrumite and Superman not in 1200 s; Superman alone does nothing to him. At 0.75: 578 s, not in 1200 s (12 falls, a third of him left), 708 s; Superman alone takes a quarter of him in 600 s.
### God Emperor Doom takes four (user, 2026-12-28)

"god emporer doom needs like 4 players with powerful abilities to beat. this should be the most difficult event in the mod."

- Health 6000, +1500 from the fifth player on (`godHealth`, `godHealthPerExtraFighter`). Everything he does goes through `Might`: 4.4 times what is written at the move (2.4 for
  what ticks), times `godDamage` 0.35, at least 30% of it through an S tier's defence, never more than 40% of somebody's health in one hit. Mk XVI to XX keep their own shrug. Three lives each.
- **Three jobs and a fourth** (`GodThrone.charge`): all three sources shine at once. Somebody stands at each for 6 seconds; a full one stays full for 8 seconds after they leave. All three
  full: he is mortal for 15 seconds. For each fighter without lives it takes one source fewer (`GodThrone.sources`). Meanwhile somebody has to keep hitting him: after 2.5 seconds without a blow he appears at whoever fills a source (`hunts`), and at a quarter his dead rise there.
- **Measured** with Superman, Thor, Sentry and a Viltrumite: 24000 at full strength lost in 99 s, 9000 at 0.65 lost in 306 s with 7900 left, 6000 at 0.35 won in 434 s with 8 falls and one of them out.
- While he is a god a blow does 2%. While he is mortal his force field works as below, running off at 24 a second, and one blow takes at most 1% of him.
- Attacks on several at once: three smash rings, two or three beams of hexes, three rings of rot, and the four moves on the whole arena. He pauses a third less than Doom.
- Skin: `textures/entity/incursion/god_emperor.png`, chosen by the user, with a cape in its colours (`scratchpad/incursion/make_god_cape.js`). The Doom's Armour look IV for players is unchanged.

### Against the mod's other big fights

Numbers from each event's config or reference; "heaviest hit" is before anybody's defence. Meant to stay the hardest event (user): raise this one when another overtakes it.

| Fight | Health for one / two / four players | Heaviest hits | Through an S tier's defence | Made for |
|---|---|---|---|---|
| Darkseid | 3000 / 3600 / 4800 | 40 (Omega Annihilation) | what the power lets through, about 20% | 1 and up |
| Doomsday | three lives of 3000 / 3750 / 5250 | 26 leap, 60 breaking a grab | about 20% | 1 and up |
| Galactus | 4000 / 5000 / 7000 and his weak points | 20 | about 20% | 1 and up |
| Thragg | 2600 / 3900 / 6500 | 38 | about 20% | 1 and up |
| Superior Spider-Man | 2400 / 3500 / 5700 | 40% of somebody's health at most | at least 22% | 1 |
| One witch | 2600 / 3900 / 6500 | 50 | at least 22% | 1, falling two to four times |
| Doom | 6500 / 6500 / 11700, a force field against each attacker | 38 | at least 25% | 2 |
| God Emperor Doom | 6000, only hurt for 15 seconds at a time | 23, without a pause | at least 30% | 4 |

- Superman, Sentry and Thor cancel a hit and deal themselves a smaller one, so `hurt` returns false. `HeliodorEntity.strike` looks at the health instead.
