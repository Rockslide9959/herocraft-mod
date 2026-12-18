# Doctor Doom revamp (v0.18.8)

The v0.18.7 build (`docs/DOCTOR_DOOM_REFERENCE.md`) works but plays flat: one generic cutscene, the same look for four phases,
moves that repeat across phases, a countdown that is just a boss bar, and numbers that make the fight a slog. This revamp keeps
the bones (BigBossKills trigger, the clock, anchors, Embassy, Time Platform, the Throne World, five phases at 75/55/35/15%) and
rebuilds what the player sees and does. **Still held back** (`ReleaseGate.DOCTOR_DOOM`): test modpack only.

User brief (all four ticked): more cinematic, new moves, fair balance, a tense and readable lead-up.

Sources: comic Doom (Doombots, the time platform, force fields, kinetic blasts, mystic bolts and the Crimson Bands, Doom 2099,
the Sorcerer Supreme Doom of *Doctor Strange & Doctor Doom: Triumph and Torment*, incursions and God Emperor Doom of *Secret
Wars* 2015). *Avengers: Doomsday* is used for its premise only (a multiverse collapsing).

## 1. The lead-up: the Doomsday Clock

The clock is the same 6 in-game days at full speed, but it is now something you can see, hear and act on.

### 1.1 The Clock HUD (new, `DoomClockHud`, client)
Top-right, under the boss bars' column, small and always on while the clock runs (hidden in cinematics and with F1):
- A **clock face** (drawn, 26 px): twelve ticks, the hand at *minutes to midnight* (`clockFraction` -> 0..60 minutes; midnight
  is zero). It turns red in the last 10%.
- One line: `11:47 PM - 2d 4h left` (time at the current rate) and the speed (`x0.75`) when anchors have slowed it.
- An **objective list** (max 4 lines, wrapped to 150 px with `TooltipWrap`'s width rule): each objective with its state and,
  for the open ones, a **compass arrow + distance** from the player:
  1. `Destroy the Rift Anchors 1/3` -> the nearest standing anchor.
  2. `Seal the Incursion` (only while one is open) -> its rift, with its seconds left.
  3. `Find the Latverian Embassy` -> unknown / "roughly NE, ~350 blocks" / exact arrow once found or hinted.
  4. `Break the Vault Lock` -> `Use the Time Platform (Doom at 52% strength)` -> `cooling: 12 min`.
  5. Last hour: `The Great Rift: be there at midnight` -> the rift.
- Synced by `DoomClockPayload` (every 2 s and on any change): fraction, rate, stage, objective positions/states, the early
  Doom strength, incursion timer.

### 1.2 Strikes of the clock (new set pieces)
At **75%, 50%, 25% and 10%** the clock **strikes**: a deep bell toll for everyone in the Overworld (three tolls), a title
`THE CLOCK STRIKES - IX` (the hour, 9/10/11 and "the final hour"), a camera shake, the sky cracks jump a size, and an
**Incursion** begins.

**The other Earth.** From the first strike a second Earth hangs in the Overworld sky (client, `DoomSkyClient`): a blue-green
disc with a violet rim and its own cracks, growing each strike (at 10% it fills a fifth of the sky). It is the incursion the
event is named for: when the clock hits zero the worlds touch.

**Incursions (objective).** At each strike an **Incursion Rift** opens 40-70 blocks from the player who earned the clock (or a
random fighter): a big violet rift with an **Incursion Core** (`DoomCoreEntity.INCURSION`, 300 + 120/fighter HP) inside it.
It sends a wave every 20 s (Doombots by role, a variant boss on the 25% and 10% strikes). It stays **3 minutes**:
- **Sealed** (core destroyed): the clock is turned **back 6 in-game hours** (capped at the strike's fraction + 10%), a chime,
  "INCURSION SEALED".
- **Not sealed**: it collapses on its own and the clock jumps **forward 3 in-game hours**.
It's a short, loud fight with a clear win or lose, four times per clock. Anchors still slow the clock; incursions move it.

### 1.3 Sound of time
- Every in-game hour of clock time: a single soft toll (low pitch bell) to Overworld players.
- The last 60 real seconds before zero: a clock tick every second, louder at the end, and the HUD flashes.

### 1.4 Doombot strike teams (roles)
Doombots stay player-model mobs in the Doombot skin. A synced **role** changes their kit and glow colour:

| Role | Glow | Kit |
|---|---|---|
| **Blaster** (default) | red | hovers at range, wrist blasts after a 0.7 s red glow (as before) |
| **Bruiser** | orange | 60 HP, armour 12. Lands, charges a 1 s orange line, then a straight shoulder dash (8, knockback). |
| **Sentinel** (elite) | green | 50 HP. Projects a green link to up to 3 bots within 10: linked bots take 50% damage. Kill it first. |

Teams: 2 + day, max 6, with one Bruiser from day 2 and a Sentinel from day 4. Rifts keep their 3 s warning.

### 1.5 Rift Anchors, Embassy, Time Platform
- **Anchor beacons**: every standing anchor core draws a tall green beam into the sky (seen from its tracking range); the
  Embassy draws a gold one once its location is known.
- **The early fight scales with the clock**: the earlier you strike, the weaker he is. Early Doom's health is
  `0.45 + 0.30 x (1 - clock)` of full (45% at a fresh clock, 75% near zero). The HUD shows that number. Still beaten at 15%.
- Everything else as v0.18.7 (anchor hints, vault lock, 5 s spool, a day's cooldown after a loss).

## 2. The arena

- **Earth finale**: when Doom arrives the event marks the arena: a ring of 12 temporary **Latverian obelisks** (TempBlocks:
  polished blackstone + a soul lantern, only on air/natural ground, put back at the end) at radius 44, and a green particle
  boundary every 2 s. Outside 48 you are not a fighter (as before), and the HUD says "Outside the arena".
- **Throne World**: the disc stays; the God Emperor rewrite keeps its islands, gravity columns and null zones but now marks
  them: null zones show a grey rune ring, gravity columns a violet one, the safe circles a bright green ring with a pillar of
  particles so they read from across the arena.

## 3. The fight

### 3.1 Numbers (balance pass)
| | v0.18.7 | v0.18.8 |
|---|---|---|
| Health, one fighter | 12000 | **9000** |
| Per extra fighter | +50% | **+55%** |
| Early Doom | 60% | **45-75% by clock** |
| Armour / toughness | 18 / 12 | **14 / 8** (light fast hits were nearly useless) |
| Per-hit cap (players) | 80% max HP | **45%** for every ordinary hit, **65%** for a set piece / ultimate |
| Breather between moves | 1 s | 1 s (0.8 s in phase 4+) |
| Finale timeout | 25 min | 25 min |

- **No cheap one-shots**: nothing does more than 65% of a full-health player's max health in one hit, and every hit over 45%
  is a named, telegraphed set piece (at least 1.5 s of warning, a title naming the counter).
- **Exposed**: after every set piece he is **Exposed** for 3 s (+30% damage taken, gold sparks, "DOOM IS EXPOSED"). Learning a
  set piece pays.
- **Set-piece rhythm**: each phase has one set piece; it comes 8 s after the phase cutscene and then every 22 s, so it can be
  read and planned for. Ordinary moves fill the gaps.
- **Threat**: the shared `BossThreat` table (range 72, held while a move plays). When it switches target, a green ring flashes
  over the new target and they get "Doom turns his gaze to you".
- Adds scale with fighters (Doombot squads: 2 + fighters, max 5 near him).

### 3.2 Looks per phase (player rig, the user's skin; new textures from `scratchpad/doctor_doom/make_doom_textures_v0188.js`)
| Phase | Name | Look |
|---|---|---|
| 1 | **War Armour** | the skin; green circuit lines glow on the gauntlets and chest; jet flames under the boots |
| 2 | **Sorcery** | the hood and cloak hems burn with green runes (glow texture); a slowly turning rune halo behind his head; green fire on his hands; the cape darkens |
| 3 | **Multiverse** | violet eyes and rift static over the armour; two faint after-images trail him a few ticks behind; the cape turns violet-black |
| 4 | **Fury** | the cracked mask (as before) with a red-glowing crack, ember sparks from it |
| 5 | **God Emperor** | a new white-and-gold texture (gold mask, white robes), a gold crown of light, the cape white-gold, the gold aura |

### 3.3 Cutscenes (`DoomCinematics`, one script per change, letterboxed, title card on the HUD)
Doom is untouchable and still through each; players are held and safe (the shared cinematic system).
| Scene | Length | Camera | On screen |
|---|---|---|---|
| `doom_arrive` (he steps out of the Great Rift / the Throne) | 4 s | low angle looking up -> close on the mask -> wide | `DOCTOR DOOM` / `Sovereign of Latveria` |
| `doom_phase2` | 4 s | slow orbit as rune circles rise round him | `II - SORCERY` and his line |
| `doom_phase3` | 4 s | pull back wide as rifts tear open left and right and the Council arrives | `III - THE COUNCIL OF DOOMS` |
| `doom_phase4` | 3.5 s | close on the mask, it cracks (hard shake), cut wide | `IV - FURY` |
| `doom_phase5` | 6 s | crane up through a pillar of gold light, cut to a low angle on the God Emperor | `V - GOD EMPEROR DOOM` |
| `doom_fall` (beaten / slain) | 4.5 s | close on him sinking, the mask's glow dying | `DOOM IS BEATEN` (or the early line) |
Each has its sky tint (green, violet, red, gold) and the subtitle line from his dialogue.

### 3.4 Moves
Ordinary moves cap at 45%; **set pieces** (bold) cap at 65% and are followed by Exposed.

**Phase 1 - War Armour**
- Force Field (as before), Gauntlet Beam (as before: a red aim line, a fixed sweep speed), Missile Barrage (red rings),
  Electric Grab (break it with 3% of his health), Doombot Squad (2 + fighters).
- *new* **Kinetic Repulse**: he crosses his arms (0.9 s), a red ring shows the 7-block reach, then a force wave throws everyone
  inside out (12). Leave the ring.
- *set piece* **Orbital Strike**: he rises and calls Latveria's satellite. Three 5-wide red **lanes** sweep across the arena
  for 2 s, then a column beam strikes down each lane in turn (0.4 s apart), 22. Stand between the lanes.

**Phase 2 - Sorcery**
- Mystic Bolts, Binding Glyph, Time Clones (as before), Mystic Imps (rarer).
- *new* **Crimson Bands**: a red rune line runs from his hand to the target for 1 s, then crimson bands snap shut on everyone
  along it: rooted 2 s (no damage over 10). Side-step the line.
- *new* **Hex Rings**: three rune bands around him (0-4, 4-8, 8-12 blocks) glow in turn and detonate inside -> out, 0.6 s apart,
  12 each. Step into a band that has already gone.
- *set piece* **Gate of the Dark Dimension**: a great rune gate opens above the arena; he channels for 4 s while marked
  circles rain mystic fire (14 each, marked 1 s ahead). While channelling he takes +25%, and 3% of his max health in damage
  **interrupts** it (stagger, then Exposed). Hit him or dodge the rain.

**Phase 3 - Multiverse (the Council of Dooms)**
- On entry: **one variant boss** (as before, from the boss pool) and **two Doom variants** step out of rifts: **Doom 2099**
  (red-black tech armour: beam and missiles) and **Sorcerer Supreme Doom** (violet robes: bolts and binding). Each variant has
  6% of Doom's max health, fights with its own small kit, dies normally (no loot, no credit). Each of the three allies is fed
  by a **Rift Tether** over Doom (as before: while any stands Doom takes half damage; break one to strip its ally's buffs,
  take 25% of its health and stagger Doom).
- Doom: Mystic Bolts, Gauntlet Beam, Binding, *new* **Rift Lance** (a violet rift opens under the target, 1.2 s, then erupts:
  14 and thrown up).
- *set piece* **Incursion**: two great rifts tear open on either side of the arena and pull everything toward the centre
  (shown by a violet ring and inward particles) for 3 s; then the worlds collide in the middle: an 8-block blast, 24. Run
  out against the pull (flying or dashing helps).

**Phase 4 - Fury**
- Teleport Strike (twice), Tech-Magic Combo, Power Steal (as before), Missile Barrage, Kinetic Repulse.
- *set piece* **Doom's Wrath**: he slams down, six red lines spoke out from him (1.5 s), then the six beams fire and **rotate**
  120 degrees over 4 s (8 a tick-hit, every 5 ticks). Move with the gaps. The beams report to `BeamClash` (a clash freezes
  them) and his renderer hides them during a clash.

**Phase 5 - God Emperor** (finale only)
- Kneel, Starfall, Unmaking (as before, 2.5 s titles), Teleport Strike, Gauntlet Beam, Mystic Bolts.
- *set piece* **Judgement**: "DOOM WILLS IT: JUDGEMENT". Three gold **Aegis shards** (cores, 60 HP, untargeted by him)
  rise on islands; a sun of gold light charges above him for 4 s; then everyone not standing in an Aegis's shadow (behind
  it from Doom, within 4 blocks) is struck, 34. Doom destroys the shards afterwards. Breaking a shard yourself is a mistake.

### 3.5 Ending
- Beaten (early Doom) or slain (God Emperor): the `doom_fall` scene, then as before (shard, XP, credit, cooldown).
- Losing as before (he leaves; nothing is touched; 12-day cooldown).

## 4. Code map (changes)
- `DoomTuning`: the new numbers. `DoomCombat.hit(..., big)`: the two caps.
- `DoctorDoomEntity`: phase looks are synced by the phase (no new data); new actions `REPULSE, ORBITAL, BANDS, HEX, GATE,
  LANCE, INCURSION, WRATH, JUDGEMENT`; `EXPOSED` flag; `variant` byte (0 Doom, 1 Doom 2099, 2 Sorcerer Supreme) for the
  Council; set-piece timer.
- `DoomCinematics`: six scripts; `client/doctordoom/DoomSceneFx` draws the title cards and sky tints.
- `DoomClockEvent`: strikes, incursions, hourly tolls, the last-minute tick, the arena obelisks, `DoomClockPayload`.
- `DoombotEntity`: roles. `DoomCoreEntity`: `INCURSION`, `AEGIS` kinds; anchor beacons in its renderer.
- Client: `DoomClockHud`, `DoomSkyClient` (the other Earth), renderer layers per phase.
- Lang: `assets/projecthero_doom/lang/en_us.json` (own file). Guidebook: the Doom chapter's sections rewritten.
- Gametests: `DoctorDoomGameTests` (updated) + `DoctorDoomRevampGameTests` (new: caps, strikes and incursion clock maths, early
  scaling, exposed multiplier, variant credit, roles).
