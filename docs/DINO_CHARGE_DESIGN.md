# Power Rangers Dino Charge -- design (v0.18.2, DESIGN ONLY, user picks in)

> **v0.18.7 rework:** Dino Charge is its own power now (no Miraculous core), has no timer, and each Ranger rides a Zord that can
> combine into the Megazord. Section 13 is current; sections 2-4 still describe the v0.18.2 countdown and recharge, which are gone.

Status: **design, no code.** The user answered the first round of questions (2026-12-05); their picks are marked
**(user)**. What's still open is at the bottom, each with a recommended answer.

Built on the Miraculous core (`docs/MIRACULOUS_REFERENCE.md`, `com.projecthero.mod.miraculous`): a found object
that picks its holder, one holder per object, a spoken transformation, a shared base plus each holder's own kit, and a
big special that starts a countdown.

## 1. The team: five Rangers (user)

Only the original five, the team the show started with. No Gold / Graphite / Aqua / Purple / Silver, **no Dark
Energem** (user: not yet).

| Ranger | Energem / Zord | Colour (approx.) | Personal weapon | Kit theme | Suit skin (user) |
|---|---|---|---|---|---|
| Red (Tyler) | T-Rex | `0xD8202A` | T-Rex Smasher (gauntlet) | leader, charging brawler | [PlanetMinecraft: Tyler Navarro](https://www.planetminecraft.com/skin/power-rangers-dino-charge-tyler-navarro-red-tyrannosaurus-ranger/) |
| Black (Chase) | Para | `0x26262A` | Para Chopper (axe) | sound, stealth, skate | [PlanetMinecraft: Chase Randall](https://www.planetminecraft.com/skin/power-rangers-dino-charge-chase-randall-black-parasaur-ranger/) |
| Blue (Koda) | Stego | `0x2A62D8` | Stego Shield | tank, caveman strength | [PlanetMinecraft: Koda](https://www.planetminecraft.com/skin/power-rangers-dino-charge-koda-blue-stegosaurus-ranger/) |
| Green (Riley) | Raptor | `0x2FAE3A` | Raptor Claw | speed, fencing, pack hunter | [PlanetMinecraft: Riley Griffin](https://www.planetminecraft.com/skin/power-rangers-dino-charge-riley-griffin-green-raptor-ranger/) |
| Pink (Shelby) | Tricera | `0xE860A8` | Tricera Drill | drill, armour-piercing, digging | [PlanetMinecraft: Shelby Watkins](https://www.planetminecraft.com/skin/power-rangers-dino-charge-shelby-watkins-pink-triceratops-ranger/) |

The skins ship publicly like every other borrowed skin (CLAUDE.md); note the PlanetMinecraft source in a code comment.

## 2. How it mirrors Miraculous

| Miraculous | Dino Charge |
|---|---|
| Jewel (`ladybug_earrings` ...) | **Energem** (`red_energem`, `black_energem`, `blue_energem`, `green_energem`, `pink_energem`) |
| Miraculous Box (temple / mansion loot) | **Dino Charge Temple** (section 7): the Energem sits on the temple's altar |
| Right-click the jewel to bond | **The Energem Trial**: a hard minigame, then a protection quest (section 8) (user) |
| Kwami (companion, gets hungry) | **Dino Com** on the left wrist with three **Dino Chargers** (Transform, Super Charge, Zord). No pet |
| Chat phrase (user: same here) | **"Dino Charger, ready! Energize!"** to morph, **"Power down!"** to power down. Lenient match like `MiraculousPhrases`; broadcast as `<Red Ranger> Dino Charger, ready! Energize!` in the Energem colour. H does not morph |
| Ribbon spiral + flash (40 ticks) | Charger clicks into the Morpher, a glowing dino-head of the Energem colour lunges through the player, flash at tick 30, landing pose to 40 (`MiraculousSequence` timing) |
| Shift+Z special starts the 3-minute countdown | Shift+Z **Zord Strike** or Shift+V **Super Charge** starts it (whichever first); same chimes, forced power-down at 0 |
| Hungry Kwami after every detransform | **Spent Charger** after every power-down: morphing is refused for **90 s** while it recharges (user). HUD shows the refill; a chime when it's ready |
| One Hero-Tier key per hero, one Primary slot | One Hero-Tier key per Ranger (`dino_red`, `dino_black`, `dino_blue`, `dino_green`, `dino_pink`), one Primary slot, `projectheroUniquePowers` respected |
| Six-key kit per hero (`KwamiKit`) | Shared base moves + each Ranger's own moves (`RangerKit`) |

## 3. Keys

Rules: **H = power selector only** (no H/N moves, no H/N HUD boxes), **X = movement, V = utility / mode**, R / G / Z / C
and their Shift versions = attacks.

### Shared base (every Ranger)

| Key | Move | Numbers (City tier) |
|---|---|---|
| R | **Dino Saber Combo** | 3 slashes on ticks 3 / 8 / 13, 12 / 12 / 14 in a 4-block cone; 1.5 s cd |
| Shift+R | **Morpher Blast** | 3 quick energy shots, 11 each, 40 blocks; 2.5 s cd |
| Shift+V | **DINO SUPER CHARGE** (shared mode, user) | 45 s: Super Charge trim on the suit, all damage +25%, cooldowns -30%, Shift+Z becomes its Super version. Once per morph; **starts the countdown** |
| Shift+Z | **Zord Strike** (each Ranger's own) | a glowing energy Zord attacks (user: glowing strikes only, no Zord mobs or Megazord yet). Once per morph unless it fizzles; **starts the countdown** if Super Charge hasn't |

### Red -- T-Rex

| Key | Move | Shift version |
|---|---|---|
| G | **Smasher Punch**: gauntlet dash-punch 3 blocks, 14, knockback 2.0 | **Smasher Chomp**: the gauntlet's jaws grab one target (not bosses), 3 bites of 11, then a throw |
| X | **T-Rex Charge**: 10-block sprint, rams everything in the path for 12 | **Roar Leap**: high jump (~8 up), ground pound on landing, 12 within 3 |
| Z | **T-Rex Roar**: 8-block cone, 11, Weakness + Slowness 4 s | **T-REX ZORD STAMPEDE**: a glowing T-Rex charges 24 blocks along the look, 28 to each (Super: 36, and it bites the last target) |
| V | **Leader's Call**: squadmates within 24 get Strength I + Speed I 10 s; 30 s cd | Dino Super Charge |
| C | **Dino Spike Throw**: the team javelin, pierces up to 3, 14 each, comes back | **Flame Fist**: 6 s, punches / Smasher hits set fire and add 3 |

### Black -- Para

| Key | Move | Shift version |
|---|---|---|
| G | **Chopper Cleave**: wide axe arc, 14 | **Chopper Boomerang**: thrown, 12 out and 12 back |
| X | **Skate Dash**: slide-dash 8 blocks, two charges | **Board Glide**: hover just over the ground for 4 s at sprint speed |
| Z | **Sonic Call**: crest honk, 12-block cone, 11 + strong knockback | **PARA ZORD ECHO**: a glowing Para fires a sonic beam 28 blocks, 28 (Super 36), Slowness + Nausea 3 s. Calls `BeamClash.report`; renderer checks `BeamClashClient.hides` |
| V | **Stealth Charger**: invisible 6 s, first hit out of stealth +50%; 20 s cd | Dino Super Charge |
| C | **Echo Hit**: a strike that echoes 1 s later (11 + 5) | **Decoy Horn**: a horn note at the looked-at block pulls mobs there for 6 s |

### Blue -- Stego

| Key | Move | Shift version |
|---|---|---|
| G | **Shield Bash**: 13, stuns 1 s | **Shield Throw**: ricochets between up to 3 targets, 11 each |
| X | **Stego Roll**: curl up and roll 10 blocks, 11 to what you hit | **Cave Climb** (toggle): climb walls like a ladder (Cat Noir's climb mixin) |
| Z | **Stego Guard** (hold, 6 s): shield in front, arrows break, projectiles reflect, front melee 25% | **STEGO ZORD SPIKE STORM**: a glowing Stego slams down, plate spikes burst within 8, 28 (Super 36) |
| V | **Plate Wall**: 5-wide translucent plate wall for 10 s, blocks mobs and projectiles; 25 s cd | Dino Super Charge |
| C | **Primal Stomp**: 12 within 4, knock-up | **Boulder Hurl**: a boulder (visual, no block damage), 14 + splash 6 |

### Green -- Raptor

| Key | Move | Shift version |
|---|---|---|
| G | **Claw Flurry**: 4 fast slashes, 11 each | **Claw Lunge**: leap at the looked-at target (16 blocks), 13 |
| X | **Raptor Sprint** (toggle): +50% speed, auto step-up | **Raptor Pounce**: long, low leap 14 blocks |
| Z | **Afterimage Slash**: dash through a 10-block line, 12 to everything crossed | **RAPTOR ZORD PACK HUNT**: three glowing raptors hunt the three nearest threats for 8 s, 28 split across bites (Super: five) |
| V | **Hunter's Mark**: marks a target 30 s (outline for you and the squad, +20% damage to it) | Dino Super Charge |
| C | **Fencer's Parry**: 0.5 s window; a blocked hit triggers a 15 riposte | **Sidestep**: blink 5 blocks, 1 s untouchable |

### Pink -- Tricera

| Key | Move | Shift version |
|---|---|---|
| G | **Drill Thrust**: 14, ignores half the target's armour | **Drill Uppercut**: 12, launches it 6 up |
| X | **Horn Charge**: horns-first ram 10 blocks, 12 | **Drill Dive**: burrow 4 s (steer with movement), burst out for 12 within 3; no block damage |
| Z | **Drill Whirl**: 3 s spin, 5 every 0.5 s within 3 | **TRICERA ZORD RAMPAGE**: a glowing Triceratops charges 24 blocks, 28 + huge knockback (Super 36; bosses not moved) |
| V | **Tunnel Bore**: drills a 2x1 tunnel 8 blocks ahead (normal drops, never unbreakables); 8 s cd | Dino Super Charge |
| C | **Frill Guard**: absorbs the next 20 damage within 6 s | **Tremor**: ring of 11 + Slowness II within 6 |

## 4. Shared passives (while morphed)

Same as `MiraculousStats` City tier: +14 armour, +8 toughness, +12 max health, +11 melee, Regeneration I, +25% speed,
+35% jump, half fall damage. **Team Bond (user: keep):** each other morphed Ranger in your squad within 24 adds +5%
damage (max +20% with all five), shown as Energem dots on the HUD.

## 5. Damage tier

| | Melee | Abilities | Ultimate | Per-hit cap |
|---|---|---|---|---|
| Miraculous (City) | 11-14 | 11-15 | 25-30 | 30 |
| **Dino Charge** (v0.18.7 balance, section 14) | 13-15 | 12-15 (riposte 18) | Zord Strike 40 | 45 |
| Dino Charge in Super Charge | 16-19 | 15-19 | 50 | 56 |
| Thor (Cosmic) | 21-28 | 22-30 | 45-60 | 60 |

Bosses: the Miraculous rule (at most 8% max health a hit, 15% from an ultimate, never knocked about). Every hit
squad-safe (`HeroTargets.canHarm`).

## 6. Look

- **Suits**: the user's five PlanetMinecraft skins, cut into suit overlays like the Ladybug suit (`make_suit_skins.js`:
  slim and wide versions, jacket layers hidden, the full helmet kept). Per-texel reveal from the Morpher outward over
  the 40 ticks. Player model, no custom bodies.
- **Super Charge**: a second overlay adds a silver chest plate / trim; the visor edge glows.
- **Weapons**: item-style models in the hand during moves (Saber at the hip while idle, personal weapon on the back).
- **Zord Strikes**: translucent glowing energy dinosaurs in the Energem colour with an end-rod trail. A visual, not a
  mob (custom bodies stay for bosses only).
- **HUD** (bottom-right, like `MiraculousHud`): Ranger name in colour, a **Meter** bar (Super Charge time / countdown /
  the 90 s recharge), three Charger lights (Transform, Super, Zord), Team Bond dots, key boxes R G Z X C V. Left-Alt
  shows move names. All text wrapped (`TooltipWrap`).

## 7. The Dino Charge Temple (user)

A buried ancient temple in **desert and badlands (mesa) biomes**, built in the style of the vanilla desert structures.

- **Variants**: sandstone / cut sandstone / chiselled sandstone in deserts; red sandstone, terracotta and orange /
  red glazed terracotta in badlands. Half-buried, so a stepped roof and a dino-skull doorway (bone blocks, a T-Rex
  skull relief) stick out of the sand.
- **Layout** (~31 x 31, three levels down):
  1. **Entrance hall**: carved pillars, five coloured banners, a lectern with a hint page ("The Energems choose the
     worthy").
  2. **Fossil gallery**: bone-block skeletons of the five dinosaurs half set into the walls, suspicious sand in the
     floor (archaeology loot: bones, gold, pottery sherds), two loot chests (desert-pyramid tier). A trap corridor
     (dispenser arrows) like the vanilla pyramid, but fair: the tripwire is visible.
  3. **Energem Chamber**: a round room, five pedestals in a ring (coloured glazed terracotta, a lit candle each), the
     **Energem Altar** in the middle with one Energem floating and glowing above it.
- **Which Energem**: each temple rolls one of the five when it generates; with `projectheroUniquePowers` on, the altar
  skips Energems someone already holds. A taken Energem leaves the altar empty (its pedestal light goes out).
- **Spawning**: own structure set, spacing ~40 chunks / separation 12 (desert pyramids are 32 / 8), only in desert,
  badlands, eroded badlands and wooded badlands. `/locate structure projecthero:dino_temple` works.
- **Build**: an NBT template per variant (Structure Block, or generated by a scratchpad script), placed as a
  single-piece structure with terrain adaptation `bury`.

## 8. The Energem Trial: minigame, then quest (user)

You can't just pick an Energem up. Right-click the altar to start the trial; the Energem bonds only if you finish both
parts.

**Part 1 -- Energem Resonance (hard minigame, a screen).** The Energem pulses on screen inside a ring. A needle sweeps
round the ring; an arc in the Energem's colour appears somewhere on it. Press Space while the needle is inside the arc.
Eight hits in a row win. Each hit makes the arc narrower (40 degrees down to 10) and the needle faster, and from hit 5
the needle reverses at random. One miss resets the run. Three failed runs: the Energem goes dark for 5 minutes ("The
Energem doesn't answer yet").

**Part 2 -- Protect the Keeper's Messenger (quest).** A robed villager, the **Messenger**, appears at the altar and walks
out of the temple into the desert. Keep them alive for **3 minutes** while **Vivix** (Sledge's foot soldiers: player
model with a detailed grey/black skin, per the mob rule) climb out of the sand: 3 waves of 4 / 6 / 8, the last with a
Vivix Brute. Vivix go for the Messenger first, so you have to stay close. A boss bar (`EventBossBar`) shows the timer
and the Messenger's health.
- The Messenger survives: they hand you the Energem, it bonds, the Dino Com snaps onto your wrist, and three intro
  lines in chat name the phrases (like the Kwami welcome). The Messenger leaves in a flash.
- The Messenger dies, or you die or go more than 48 blocks away: the trial fails, the Energem returns to the altar,
  and you can retry after 2 minutes (minigame included).
- One trial per temple at a time; squadmates can help fight, but only the player who started it bonds.

`/projecthero power grant <player> dino_red ...` and the random serums still grant directly (no trial), like every
Hero-Tier.

## 9. Guidebook

One "Dino Charge" chapter: tier line, the temple (where and how to find it), the Energem Trial (minigame + quest),
morphing phrases, the countdown and the 90 s Charger recharge, Super Charge, Team Bond, then one page per Ranger with
the controls table from the kit's `idsOf`. A `GuidebookHint` the first time you enter a temple's Energem Chamber.

## 10. Later (not in this build)

- More Rangers (Gold, Graphite, Aqua, Purple, Silver) and the Dark Energem.
- Zord mobs and the Dino Charge Megazord.
- Sledge's Ship raid (event framework), with Sledge as a boss (GeckoLib, threat table).
- Team finisher: three Rangers pressing C together combine Dino Spikes into one 40-damage javelin.

## 11. Settled (recommended answers used)

1. Minigame input: Space in the Resonance screen (8 hits, arc 40 to 10 degrees, the needle speeds up and reverses
   after 4 hits, 3 runs).
2. Quest: 3 minutes, 3 Vivix waves (4 / 6 / 8, a Vivix Brute in the last).
3. Temple rarity: spacing 40, separation 12 (deserts, badlands and desert-like biomes).
4. Loot: vanilla desert-pyramid chests plus suspicious sand (desert-pyramid archaeology table).
5. A temple stays empty once its Energem is taken.

## 12. Build choices (v0.18.2)

- Code: `dinocharge/` (kits, Zord Strike, Vivix, temple, trial) on top of the Miraculous core. The five Energems are
  Kwami entries with `ranger()`, so the morph phrases, the 3-minute countdown and the power-down reuse that system.
- Morph phrases: "Dino Charger, ready! Energize!" (or just "Energize!"), and "Power down!".
- The Charger is spent after every power-down and recharges by itself in 90 s (the HUD shows the seconds left).
- The Para Zord is a travelling sonic wave, not a beam, so it takes no part in beam clashes.
- Pink's Drill Dive is simplified to 2 s underground: invulnerable and invisible.
- The Messenger appears at the temple doorway and stands still (no AI) instead of walking out. Vivix hunt the
  Messenger first and leave 10 s after the quest ends.
- Hunter's Mark (+20%), Stealth (+50% on the first hit) and Flame Fist (+3, sets on fire) are applied in `RangerCombat`.
- Recharge, Super Charge time and Team Bond are text lines on the Miraculous HUD.
- No first-person suit sleeve yet: the first-person arm shows the player's own skin.
- No lectern hint book in the temple. The pedestal candle stays lit after the Energem is taken.

## 13. v0.18.7 rework (user)

User: "make power rangers their own power please instead of copying the miraculous please also make the megazords last longer
please, also add a way for the power rangers to summon and ride their megazords ... also make the megazords and vfx and
animations better". Answers: Rangers never power down on their own, only the Zords have cooldowns; each Ranger rides their own
Zord and the team rides the Megazord; Zords last until dismissed.

### Its own power
- `dinocharge/`: `Rangers` (core), `RangerState` (attachment `projecthero:ranger_state`), `RangerKits`, `RangerStats`,
  `RangerAbilityManager`, `RangerPhrases`, `RangerDamage`, `Energem`. The Energem entries are gone from `Kwami`.
- Migration: `Rangers.migrate` on join moves an old Miraculous-state Ranger (same Energem, morphed flag, cooldowns, `dc_*` vals
  such as Team Bond) and clears the Miraculous state. The old once-a-morph flags are dropped.
- **No countdown, no recharge.** Morphed until "Power down!", downed or revoked. The 90 s Charger recharge only existed because
  of the forced power-down, so it is gone; the 1 s toggle debounce stays.
- Super Charge: 45 s, then a 3-minute cooldown counted from its end. Zord Strike: 60 s cooldown (x0.7 in Super Charge).
- Own HUD (Meter style): Ranger name, Zord status tag, Super tag/meter, the Zord's health while riding, R G Z X C V boxes
  (the Z box fills during Shift + hold Z, the V box during hold V). No H/N boxes.

### Zord Strike (Shift+Z tap)
- Lives doubled (T-Rex/Tricera 44 t at 0.75 b/t, Para 32 t at 1.0, Stego 88, Raptor 320); damage per target unchanged (28).
- Trails, ground dust, rings and an end burst; the renderer adds afterimages and a pulsing glow shell.

### Rideable Zords (`dinocharge/zord`)
- Shift + hold Z (1 s): summon (bursts out of the ground 5 blocks ahead, the Ranger climbs on at 2.2 s), dismiss, or split
  the Megazord. One `ZordEntity` type; the kind sets the model, size and stats. GeckoLib rigs by
  `scratchpad/gen_dino_zords_v0187.js`.
- Health: T-Rex 400, Para 360, Stego 640, Raptor 360, Tricera 480 (slow self-repair; v0.18.7 balance, was 340/260/400/240/360). The rider takes no damage; hits land on
  the Zord. Owner and squadmates cannot hurt it.
- Cooldowns: 2 min after a dismiss or power-down, 5 min when destroyed. Logout/dimension change: home, no cooldown.
- Keys while riding (lang `projecthero.dinocharge.zord_move.<id>`): R quick hit, G signature, C charge, X jump (Para: fly
  on/off), Shift+Z tap finisher, Shift+V climb off (right-click to climb on), hold V "Megazord Formation!".

| Zord | R | G | C | X | Shift+Z |
|---|---|---|---|---|---|
| T-Rex | Chomp 20 | Dino Roar 18 cone 14 + slow | Stampede 18 | Stomp Leap 18 ring 6 | Super Stomp 40 r10 |
| Para | Tail Sweep 18 | Sonic Screech beam 9/4 t, 2 s | Dive 18 | Flight | Sonic Thunder Dive 38 r8 |
| Stego | Tail Spikes 20 | Plate Burst 19 r9 | Armoured Roll 18 | Quake Hop 16 r6 | Plate Storm Slam 40 r10 |
| Raptor | Claws 19 | Pounce 20 + stun | Dash 16 | Raptor Leap | Cyclone Slash 4x10 + 38 |
| Tricera | Gore 20 | Horn Drill 10 x5 | Charge 20 | Hop | Drill Rampage 40 |

(v0.18.7 A tier, section 15. Before: T-Rex 24/22/26/22/55, Para 22/9/26/-/50, Stego 24/26/24/18/55, Raptor 22/28/22/-/4x12+50,
Tricera 24/7/28/-/55.)

### The Megazord
- Formation: 3+ Zords (yours + squad allies', one per kind) within 30 blocks; hold V while riding or say it. 6 s scene; the
  caller pilots, the others ride on the shoulders/back. 1200 HP (v0.18.7 balance, was 900) (scaled by the Zords' health on the way in).
- Pilot: R Sword Combo 3x22, G T-Rex Roar Beam (10 every 4 t for 2 s, BeamClash), X Stomp 24 r12, hold C Guard (front x0.3,
  4 s max), Shift+Z Dino Charge Megazord Final Strike 48 (60 in Super Charge) along 25 blocks, Shift + hold Z split (no cooldown).
- Riders' assists (R, 6 s): Red Fire Bolt, Black Sonic Slow, Blue Stego Shield (-25% for 8 s), Green Hunter's Mark, Pink Drill Strike.
- Destroyed: every Zord in it on the 5-minute cooldown.

### Rules kept
- A tier since v0.18.7 (section 15): Zord hits capped at 50, the Final Strike at 60 (were Thor's 60 / 85). Bosses: 8% of max
  health a hit, 10% finishers, 12% the Final Strike (were 10 / 15 / 20), never knocked back. Squadmates never hit (`HeroTargets`).
- No griefing: nothing in the Zords or the Megazord changes a block (particles only).
- No static collections: Zord state lives in `RangerState` vals (`core_zord_ready_at`, `core_zord_out`, `core_zord_mz`) and on
  the entities.
- `/dinozord summon|demo|form|split|ready` (op): testing and filming (demo spawns your other four Zords).

## 14. v0.18.7 balance (user)

User: "The power rangers damage should be on par with miraculous and super soldier. [Zords] and Megazord should probably be on par
with the titan shifter ability. Power Rangers should have resistance 1 and diamond level Armour when transformed and be unable to
equip other armour."

### What the comparison found (code, not docs)
| Role | Miraculous (10 kits) | Super Soldier | Rangers before | Rangers now |
|---|---|---|---|---|
| Light / combo hit | ~12 (12-13) | ~7 (5-10) | 11-12 | 12-13 (Saber 13/13/15) |
| Strong single | ~13.4 (11-15) | ~12.3 (10-15) | 13-14 | 14-15 |
| AoE | ~11 (5-15) | ~10.5 | 11-12 | 12-13 |
| Dash hit | ~12 | 12 | 8-12 | 10-13 |
| Ranged | ~12 | 6 | 11-14 | 12-15 |
| Ultimate | ~28 (TNT 30, Venom 28) | 45 a hit (Shield Storm), 65 a combo | Zord Strike 28 | Zord Strike 40 (Super 50) |
| Per-hit cap | 30 | 65 | 30 / 36 | 45 / 56 |

The Rangers were already level with Miraculous; Super Soldier is lower on light and ranged hits but far higher on its ultimate.
"About the average of the two" would have cut most moves, so every role went to the top of the two ranges instead (no move got
weaker), and the Zord Strike went to Super Soldier's ultimate level. Flame Fist (+3), Hunter's Mark (+20%), Stealth (+50%), Super
Charge (+25%) and Team Bond (+5% each) are unchanged. Boss caps unchanged (8% a hit, 15% the Zord Strike).

Per move (old -> new): Saber 12/12/14 -> 13/13/15; Morpher Blast 11x3 -> 12x3. Red: Smasher Punch 14->15, Chomp 11x3->12x3,
T-Rex Charge 12->13, Roar Leap 12->13, Roar 11->12, Spike Throw 14->15. Black: Cleave 14->15, Boomerang 12+12->13+13, Skate
Dash 8->10, Sonic Call 11->12, Echo Hit 11+5->13+6. Blue: Shield Bash 13->14, Shield Throw 11x3->12x3, Stego Roll 11->13,
Primal Stomp 12->13, Boulder 14+6->15+7. Green: Flurry 11x4->12x4, Lunge 13->15, Pounce 12->13, Afterimage 12->13, Parry
riposte 15->18. Pink: Drill Thrust 14->15 (+armour pierce), Uppercut 12->14, Horn Charge 12->13, Drill Dive 12->13, Drill Whirl
5->6 per half second, Tremor 11->12. Zord Strike 28 -> 40 for every Ranger.

### Zords and the Megazord vs the Titan Shifter
The Titan's regular attacks are 13-15 (no cap, x0.6 vs players), its signatures 28, x1.5 in Rage / Crystal Fists; bodies 360-640
health, 14-18 armour. The Zords already hit harder (moves 18-28, finishers 50-55; the Megazord 30 / 36 / Final 85), so their
damage stays: a Zord is a summon on a 2-5 minute cooldown with no Rage or Hardening, and the Megazord needs three Rangers. What
was below the Titan was the bodies, so those went up: Zord health = the Titan bodies (T-Rex = Attack 400, Stego = Armoured 640,
Tricera = Beast 480, Para / Raptor = Female 360), Zord armour 16 / 6 (Attack Titan, was 10 / 6); the Megazord 1200 health (about
two Armoured Titans, was 900) and 20 / 10 armour (was 16 / 10). Cooldowns unchanged.

### Morphed defence
- The shared `combat/HeroNaturalArmour` (registered as `dino_charge`, applied at once by `RangerStats.reconcile`): +20 armour (was 14)
  and +8 toughness = a full diamond set, one modifier pair that never stacks with another power's. `RangerStats`: Resistance I (ambient, no particles, topped up
  every second, removed on power-down only if it is ours -- a potion's Resistance stays).
- Armour lock: `TransformArmourLock` source `dino_charge` = `Rangers::transformed` (the Rangers left the Miraculous core in the
  rework, so they had silently lost the rule). Riding a Zord and the Megazord need the morph, so they count. Worn armour goes to
  the inventory on the morph (drops if full) and back on after "Power down!". The suit is a render layer, not armour items, so
  nothing stacks on top.
- Tests: `DinoChargeBalanceGameTests`.

## 15. v0.18.7 Zords at A tier (user)

User: "put zords up to A tier like shazam and cyborg instead" (replaces the Titan Shifter comparison for damage; the Titan-sized
bodies from section 14 stay). Each Zord move is matched by role to the average of Shazam's and Cyborg's kits:

| Role | Shazam | Cyborg | Zords now (was) | Megazord now (was) |
|---|---|---|---|---|
| Quick hit (R) | combo 17 / 17 / 19 | Sonic Cannon 15, Punch 24 | 18-20 (22-24) | Sword 3x22 (3x30) |
| Signature / heavy | Haymaker 16-20, Grip 20 | Charged Cannon 20 | Pounce 20 (28) | - |
| Area | Slam 18, Quake 19, Clap 16 | Slam 18, Burst 24 | 16-19 (18-26) | Stomp 24 (36) |
| Charge / dash | Blitz 16, Rush 16 | - | 16-20 (22-28) | - |
| Beam / drill, a pulse | Wrath 16 / 5 t | Arm Laser 6 / 5 t | Sonic 9 / 4 t, Drill 10 / 5 t (9, 7) | Roar Beam 10 / 4 t (8) |
| Ultimate / finisher | 40 | Nova 30 (45 in Full Arsenal) | 38-40 (50-55) | Final Strike 48, 60 Super (85) |
| Assists (rider R) | - | - | - | Fire Bolt 20, Drill Strike 25 (24, 30) |
| Cap a hit | 40 | none | 50 (60) | Final Strike 60 (85) |
| Boss share a hit | 6% | 8% | 8%, finishers 10% (10%, 15%) | Final Strike 12% (20%) |

- Choice: the Megazord is a whole team combined, so it sits a little above A tier: its hits (22-24) beat any single A-tier move
  and the Final Strike is 48, which Super Charge (x1.25) takes to exactly the 60 cap (Thor's cap). A Zord finisher is 38-40 like the
  two ultimates and Super Charge takes the 40s to the 50 cap.
- Cyclone Slash's four cuts 12 -> 10. Cooldowns unchanged (R 1 s, G 6 s, C 5 s, X 2 s, finisher 30 s; Megazord Final 45 s), as
  they were in line with Shazam's 2.5-7 s moves and 90 s ultimate.
- Tests: `DinoZordGameTests.zordHitsFollowThorsBands` (caps 50 / 60, every Zord move within 40),
  `DinoChargeBalanceGameTests.zordsAreTitanSized` (Super Stomp 40, Final Strike 48, both hitting the caps in Super Charge).
