# The World (DIO) -- design (v0.18.2)

Status: built for v0.18.2 on the Stand framework (`docs/STAR_PLATINUM_DESIGN.md`). The user's brief: time stop through
`TimeStop`, tuned differently from Star Platinum (canon timings, knife throws, numbers my pick), ZA WARUDO sound hooks for the
user's clips, The World and Star Platinum users move in each other's stops, a player-model body with a detailed skin.

Sources: jojowiki.com/The_World, jojowiki.com/All-Star_Battle_R/DIO, Eyes of Heaven, YBA / AUT fan guides (Fandom wikis refused
automated reads, so the Roblox details come from third-party guides).

## Canon
- Stats: Power A, Speed A, Range C, Stamina (Persistence) A, Precision B, Potential B.
- Look: tall, muscular, diver theme. A headpiece covers the face down to under the nose (the face an inverted triangle), twin
  tanks on the back joined to the mask by hoses, tread straps over the shoulders, a clock face on the back of each hand, hearts
  on the chin, belly, crotch and both knees, shin plates, pointed clogs. Colour manga: yellow body; ASB: gold armour, lime accents.
- Time stop: about 5 s at first, 9 s by the end of Part 3. Rush: "MUDA MUDA MUDA". Knife throws, "Road Roller da!", the
  time-stop teleport ("He's... gone!").

## As built
The World is a humanoid punching Stand like Star Platinum, so it reuses Star Platinum's move engine (`StarPlatinum`) for the
shared moves (same numbers) and adds its own in `TheWorld`. Each shared move keeps its engine id (its cooldown key) and gets its
own name through `StandMove.label`. Every sound goes through `StandSounds.of(type, event)`, which swaps Star Platinum's slots for
The World's (`projecthero:stand.the_world.<name>`), so no ORA clip plays for DIO.

| Key | Move | Notes |
|---|---|---|
| H | Summon / Dismiss | same as Star Platinum |
| LMB | Stand Punch / Stand Mining | same engine |
| R tap | **Muda Smash** | Platinum Smash's engine |
| R hold | **MUDA Barrage** | the barrage engine; floating text reads MUDA |
| Shift+R | **Knife Throw** | a fan of 5 knives, 7 damage each, 10 Stamina, 4 s |
| G | **Muda Chase** | Ora Chase's engine |
| Shift+G | **Road Roller Da!** | a steamroller drops on the aimed spot (up to 24 blocks) 0.6 s later: 34 damage within 3.5 blocks, flattens and stuns 1 s. 25 Stamina, 30 s |
| X | **Stand Jump** | same engine |
| Shift+X | **Time Skip Step** | v0.18.2: up to **70 blocks**, behind the creature you aim at (facing its back), or with no target to where you look: the block your look hits, dropped onto the floor below (24 blocks at most), else the furthest safe standing spot back along the line. Never a wall, the void, lava/fire/cactus. A mount and its riders go with you. 12 Stamina, **4 s** |
| Z hold | **WRYYY Breaker** | Star Breaker's engine |
| Shift+Z | **ZA WARUDO** | the time stop (below); again to resume early |
| V hold | **Stand Guard** | same engine |
| Shift+V | **Stand Grab** | same engine |
| C | **Muda Kick** | the Uppercut's engine (22, launches) |
| Shift+C | **Knife Ring** | 8 knives in a ring round the aimed creature (20 blocks), all pointing in. In a time stop they hang in the air and close in on resume. 15 Stamina, 14 s |

## ZA WARUDO tuning (vs Star Platinum)
`TimeStop.Profile` per Stand; Star Platinum's is unchanged.

| | Star Platinum | The World |
|---|---|---|
| Cost | 10 Stamina a second while it runs | **40 Stamina up front** (needs 40), nothing while it runs |
| Length | while the bar lasts, max 10 s | **flat 9 s** (DIO's record) |
| Cooldown | 90 s | **100 s** |
| Your damage inside | +30% | +30% |
| Flight inside | 10 b/s | **none** (DIO walks; Stand Jump and Time Skip Step still work) |
| Wind-up | 39 ticks (the voice clip's burst) | 39 ticks while it uses the placeholder clip -- change `TheWorld.TIME_STOP_WINDUP` with your own |

`TimeStop.classify`: a Star Platinum or a The World user is FREE in any stop, so each moves in the other's.

## Sound slots -- `projecthero:stand.the_world.<name>`
Placeholders in `sounds.json` (vanilla events, or the Star Platinum clip where it is the same line). To use your clip, drop
`assets/projecthero/sounds/stand/the_world/<name>.ogg` and point the event at `projecthero:stand/the_world/<name>`.

| name | when | placeholder |
|---|---|---|
| `time_stop` | "ZA WARUDO! Toki wo tomare!" | Star Platinum's time-stop clip |
| `time_resume` | "Toki wa ugoki dasu" | Star Platinum's resume clip |
| `clock_tick` | each second of stopped time | Star Platinum's tick |
| `muda` / `muda_barrage` / `muda_finisher` | single MUDA, the barrage loop, the last punch | vanilla sweep / strong / knockback attacks |
| `punch`, `summon`, `dismiss`, `menacing`, `grab`, `throw`, `leap`, `guard`, `catch`, `breaker_charge`, `wryyy` | as Star Platinum's | vanilla |
| `knife_throw` | Knife Throw / Knife Ring | trident throw |
| `road_roller` | "ROAD ROLLER DA!" | anvil land |
| `time_step` | Time Skip Step | enderman teleport |
| `kick` | Muda Kick | knockback attack |

## Body
Player model, `textures/entity/stand/the_world.png` (64x64, `scratchpad/stands_v0182/gen_the_world_skin.js`): gold body with
shading, lime-green hearts on the knees, belly and chest, the cream face triangle under a gold headpiece, the hose ridges and tank
straps on the back, clock faces on the backs of the hands, shin plates.
