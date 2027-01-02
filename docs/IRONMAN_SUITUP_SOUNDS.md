# Iron Man suit-up sounds (v0.18.11)

The user asked for the sounds of the film suit-ups in the game's suit-ups. They are cut from a reel the user supplied, "All Iron Man
Suit Up Scenes (2008-2019)" (YouTube id `vVABHvARASk`). The video and its raw audio are never committed; only the short oggs are.

* **What they are:** 71 mono oggs, 547 KB in all, 0.09-1.6 s each, in `assets/projecthero/sounds/ironman/suitup/`. No speech and no score:
  cuts were picked between lines, and held musical notes were filtered out and checked on spectrograms.
* **Recreated, not from the film:** only `reactor_hum`. In the film the reactor's low end is all score.
* **Lowered:** the Hulkbuster motors, steps, helmet and boot jets are other film sounds played lower (marked below).
* **Rights:** the recordings belong to Marvel Studios / Disney. The repository and the mod are public, so a takedown request is possible.
  To remove them, delete the oggs and point the `ironman_suitup_*` events in `sounds.json` at other sounds; no code changes.
* **Cutting:** `node scratchpad/v01811/suitup_sounds.js "<video or wav>" [only]` cuts them again and writes `sounds.json` and the subtitles.
* **Playing:** `IronManSuitUpSounds`. The server plays each once, on the tick its part moves, at the part, so everyone nearby hears it. They
  use the Players volume (the Gantry floor: Blocks). At most 3 of the same sound start in one tick within 24 blocks. `cut()` stops the
  longer ones when a suit-up is cut short.
* **Checks and films:** `scratchpad/v01811/suitup_harness.js` logs every sound the client starts (`[SND]`) and
  `suitup_film_sound.js` lays those same files under the films.

The Hydro's glass dome, footsteps, the Mark I's anvil and strap sounds and the delivery pod's landing keep their old sounds: the reel has none.

| Event | Subtitle | Plays when | Cut from (time in the reel) |
|---|---|---|---|
| `arm_servo` | Robot arm whirs | Gantry arms and lift; platform and home suit-ups; Era I hand suit-up | 1:39.45 helmet's motors, Iron Man 2; 2:29.20 tower arms take the chest off; 6:46.62 standing suit lifts its arm; 0:03.00 forearm motors on the bench, 2008; 6:43.40 standing suit shuts, motors |
| `bolt` | Bolt driven in | Gantry jaws gripping a part; wrench work; hands on the suitcase | 6:51.89 glove locks on the wrist; 6:52.17 glove locks on the wrist; 6:52.39 glove locks on the wrist; 6:53.02 glove locks on the wrist; 2:28.78 chest unlatched at the tower |
| `ratchet` | Bolts ratchet tight | Gantry bolts driven in and out; the suitcase frame running down the arms | 1:29.80 Mark V forearm plates, one tick each; 1:32.64 Mark V shin plates |
| `lock` | Armor plate locks | any plate landing home: Gantry, suitcase, Micro-Repeaters, Sentry plates | 1:33.73 Mark V leg plate; 1:33.95 Mark V leg plate; 1:33.53 Mark V leg plate; 0:34.74 Mark III jaw piece; 0:48.46 arm on a Mark III plate; 1:36.07 Mark V collar |
| `unlock` | Armor plate unlatches | any plate or part coming off; Gantry floor panels unlatching | 0:47.04 arms pull a Mark III plate off; 0:48.27 arms pull a Mark III plate off; 0:50.08 arms pull a Mark III plate off; 0:51.12 arms pull a Mark III plate off; 2:30.71 boot comes off at the tower |
| `lock_heavy` | Armor clunks home | chest and back plates, parts going under the floor, the suitcase landing and shutting | 7:55.99 armor lands, Civil War; 7:56.13 armor lands, Civil War; 3:29.01 mask dropped, Avengers |
| `slide` | Armor plates slide | chest front in and out; plates folding away; the Sentry faceplate dropping | 0:18.27 Mark III leg plate, 2008; 0:28.29 Mark III arm plate, 2008; 0:34.05 Mark III jaw closes, 2008; 0:23.18 Mark III back plate, 2008 |
| `helmet_close` | Helmet closes | suitcase helmet from behind the neck | 7:44.38 helmet folds shut, Civil War |
| `faceplate_shut` | Faceplate shuts | every faceplate shutting, H key included | 0:36.45 Mark III faceplate, 2008; 3:24.50 Mark VII faceplate, Avengers |
| `faceplate_open` | Faceplate lifts | every faceplate lifting, H key included | 7:48.71 helmet opens, Civil War; 7:49.20 helmet opens, Civil War |
| `reactor_on` | Arc reactor powers up | reactor lighting at the end of (or, Gantry and suitcase, during) a suit-up | 1:28.72 Mark V reactor lights; 1:31.30 Mark V palm lights |
| `reactor_hum` | Arc reactor hums | quietly under `reactor_on` | **recreated** |
| `thruster` | Armor piece flies in | each Micro-Repeater part launching; suit parts flying in | 3:35.55 glove launches, Iron Man 3; 5:19.24 glove arrives, Iron Man 3; 3:51.60 pieces fly in, Iron Man 3 |
| `piece_hit` | Armor piece slams on | each Micro-Repeater part hitting the body | 3:39.69 piece hits, Iron Man 3; 3:44.19 piece hits, Iron Man 3; 3:46.09 piece hits, Iron Man 3; 3:27.99 mask torn off, Avengers |
| `floor_open` | Floor panels slide open | three of the eight Gantry floor panels opening (they overlap); walk-off strip | 2:29.70 tower floor opens |
| `floor_shut` | Floor panels close | each Gantry floor panel dropping flush | 3:28.72 mask lands on concrete, Avengers; 7:56.60 armor settles, Civil War |
| `case_open` | Suitcase armor unfolds | the suitcase lifted and unfolding | 1:25.62 Mark V shoulders unfold |
| `case_plates` | Armor plates fan out | suitcase opening, shoulders falling into place, folding up | 1:27.10 Mark V arm plates; 1:28.18 Mark V chest plates; 1:38.29 Mark V helmet plates |
| `suit_open` | Armor opens up | Sentry suit opening (out, in, click); a Micro-Repeater suit coming apart; delivery pod opening; mid-air catch | 6:42.25 standing suit opens, Age of Ultron |
| `suit_close` | Armor closes up | Sentry suit closing; mid-air catch closing | 7:57.15 armor folds, Civil War; 7:28.18 watch glove closes, Civil War |
| `hb_servo` | Hulkbuster motors grind | Hulkbuster V2 (placed by its own code) | 1:39.45 helmet's motors, Iron Man 2, lowered; 6:43.40 standing suit motors, lowered |
| `hb_arm_in` | Hulkbuster arm locks on | Hulkbuster V2 (placed by its own code) | 7:07.74 new Hulkbuster fist flies on and locks |
| `hb_ratchet` | Hulkbuster bolts drive in | Hulkbuster V2 (placed by its own code) | 7:08.37 Hulkbuster fist's bolts |
| `hb_lock` | Hulkbuster plate locks | Hulkbuster V2 (placed by its own code) | 7:00.48 Hulkbuster arm hit; 7:00.92 Hulkbuster arm comes away; 7:01.47 Hulkbuster shoulder; 7:08.10 Hulkbuster fist seats |
| `hb_slam` | Hulkbuster slams down | Hulkbuster V2 (placed by its own code) | 7:13.38 Hulkbuster punch; 6:21.58 armor crash, Iron Man 3 |
| `hb_step` | Hulkbuster steps | Hulkbuster V2 (placed by its own code) | 7:55.99 armor lands, Civil War, lowered; 7:56.13 armor lands, Civil War, lowered |
| `hb_fly` | Hulkbuster part flies in | Hulkbuster V2 (placed by its own code) | 7:03.10 Hulkbuster parts fly from the pod; 3:26.65 boot jets, Avengers, lowered |
| `hb_helmet` | Hulkbuster helmet shuts | Hulkbuster V2 (placed by its own code) | 7:44.38 helmet folds shut, Civil War, lowered |
| `hb_charge` | Hulkbuster powers up | Hulkbuster V2 (placed by its own code) | 7:06.63 Hulkbuster repulsor charges |

## The two films (v0.18.11, 2026-12-31)

The Stark Gantry and the suitcase play their sounds on **film seconds**, not on fixed ticks: `StarkGantryFloorBlockEntity.tickSounds` /
`plateSounds` ask `Plan.at(tick, second)`, `EraOneAttache.step` / `foldFx` ask `AttacheFilm.tick(up, second)`. Change the pace and the sounds
follow. The seconds are the ones the pieces are drawn with (`GantryFilm.PARTS`, `AttacheFilm.PIECES`). v0.18.12: at the Gantry every row of plates that runs down him adds a soft slide as it sets off and a click as it locks; rows that
lock together are heard once (`Part.quiet`).
