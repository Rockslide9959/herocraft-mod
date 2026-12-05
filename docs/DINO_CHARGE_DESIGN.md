# Power Rangers Dino Charge -- design proposal (v0.18.2, DESIGN ONLY)

Status: **proposal, no code.** Written for the user to pick from; every open question is at the bottom with a
recommended answer. Built on the Miraculous core (`docs/MIRACULOUS_REFERENCE.md`, `com.projecthero.mod.miraculous`),
because the two fit the same shape: a found object that picks its holder, one holder per object, a spoken
transformation, a shared base and each holder's own kit, and a big special that starts a countdown.

## 1. How it mirrors Miraculous

| Miraculous | Dino Charge | Notes |
|---|---|---|
| Jewel (`ladybug_earrings`, ...) | **Energem** (`red_energem`, ... ten items) | Right-click to bond. Used up on success, refused if you already hold it or by `UniquePowers.refuse` (asked before it is used). |
| Miraculous Box (temple / mansion loot) | **Amber Fossil** (archaeology: brushing suspicious sand / gravel) | Crack it open: one random Energem, preferring one nobody holds when `projectheroUniquePowers` is on. |
| Kwami (companion, waves, gets hungry) | **Dino Com** on the wrist + the Energem in it | No pet. The Dino Com holds the three **Dino Chargers** (transform, Super Charge, Zord). See Q3 for the "hungry" step. |
| Spoken phrase in chat | **"Dino Charger, ready! Energize!"** / **"Power down!"** | Same `MiraculousPhrases`-style lenient match, broadcast as the Ranger name in the Energem colour (`<Red Ranger> Dino Charger, ready! Energize!`). H does not transform. |
| Ribbon spiral + flash (40 ticks) | Charger slots into the Morpher, a **dino-head silhouette** of the Energem colour lunges through the player, flash | Reuses `MiraculousSequence` timing: ticks 0-30 build-up, flash at 30, landing pose to 40. |
| Shift+Z special starts the 3-minute countdown | Shift+Z **Zord Strike** (or Shift+V Super Charge) starts it | Same chimes, same forced power-down at 0. |
| Hungry Kwami after every detransform | **Spent Charger** after every power-down | Recharges (Q3). Transforming is refused until it is ready. |
| One Hero-Tier key per hero, one Primary slot | One Hero-Tier key per Ranger (`dino_red` ... `dino_silver`), one Primary slot | All share one synced `DinoChargeState` (or reuse `MiraculousState` if the core can be generalised -- implementation choice). |
| Six-key kit per hero (`KwamiKit`) | Shared base moves **+** each Ranger's own moves (`RangerKit`) | See section 3. |

**The worthy rule.** In the show the Energem picks someone after a selfless act. Recommended (Q1): holding an unbonded
Energem, you must **protect someone** -- kill a hostile that is targeting a villager, a squadmate or a tamed pet (or
heal a squadmate below 30% health) within 2 minutes. The Energem then lights up, a chime plays, and it bonds. Players who
killed a villager or iron golem in the last 10 minutes are "unworthy" and the Energem stays dark (a hint line says why).

## 2. The ten Rangers

| Ranger | Energem / Zord | Colour (approx.) | Personal weapon | Theme for the kit |
|---|---|---|---|---|
| Red | T-Rex | `0xD8202A` | T-Rex Smasher (gauntlet) | leader, charging brawler |
| Black | Para (Parasaurolophus) | `0x26262A` | Para Chopper (axe) | sound, stealth, skate mobility |
| Blue | Stego | `0x2A62D8` | Stego Shield | tank, caveman strength |
| Green | Raptor | `0x2FAE3A` | Raptor Claw | speed, fencing, pack hunter |
| Pink | Tricera | `0xE860A8` | Tricera Drill | drill, armour-piercing, digging |
| Gold | Ptera | `0xE0B030` | Ptera Grips (twin blades) | knight, lightning, gliding |
| Graphite | Pachy | `0x5A5E66` | Pachy wrecking ball | headbutts, wrecking ball swing |
| Aqua | Ankylo | `0x2EC4C4` | Ankylo Hammer | heavy hammer, armour shell, explorer |
| Purple | Plesio | `0x8A4ACF` | Plesio Blade + gadgets | water, scientist, support |
| Silver | Titano | `0xB8BEC8` | Titano Blade | giant, stomps, Energem sense |

Not in the base set: the **Dark Energem** (the show's corrupting gem) -- recommended as a later Sledge-event reward
(section 8). A "Talon Ranger" was named in the brief but I couldn't confirm it in the show; recommended to skip (Q6).
Weapon names for Graphite, Purple and Silver are my own where I wasn't sure of the show's; easy to rename.

## 3. Keys

Rules: **H = power selector only** (no H/N moves, no H/N HUD boxes), **X = movement, V = utility / mode**, R / G / Z / C
and their Shift versions = attacks.

### Shared base (every Ranger)

| Key | Move | Numbers (City tier) |
|---|---|---|
| R | **Dino Saber Combo** | 3 slashes on ticks 3 / 8 / 13, 12 / 12 / 14 in a 4-block cone; 1.5 s cd |
| Shift+R | **Morpher Blast** | the Dino Charge Morpher fires 3 quick energy shots, 11 each, 40 blocks; 2.5 s cd |
| Shift+V | **DINO SUPER CHARGE** (mode) | 45 s: suit gains its Super Charge trim, all damage +25%, cooldowns -30%, the Shift+Z becomes its Super version. Once per transformation; **starts the countdown** |
| Shift+Z | **Zord Strike** (each Ranger's own, below) | the ultimate; once per transformation unless it fizzles; **starts the countdown** if Super Charge hasn't |

Every other key is the Ranger's own. That is 4 shared + 8 own moves per Ranger, the same 12 a Miraculous kit has.

### Red -- T-Rex

| Key | Move | Shift version |
|---|---|---|
| R | Dino Saber Combo (shared) | Morpher Blast (shared) |
| G | **Smasher Punch**: gauntlet dash-punch 3 blocks, 14, knockback 2.0 | **Smasher Chomp**: the gauntlet's jaws grab one target (not bosses), 3 bites of 11, then a throw |
| X | **T-Rex Charge**: 10-block sprint, rams everything in the path for 12 | **Roar Leap**: high jump (~8 up), ground pound on landing, 12 within 3 |
| Z | **T-Rex Roar**: 8-block cone, 11, Weakness + Slowness 4 s | **T-REX ZORD STAMPEDE**: an energy T-Rex charges 24 blocks along the look, 28 to each (Super: 36, and it bites the last target) |
| V | **Leader's Call**: squadmates within 24 get Strength I + Speed I for 10 s; 30 s cd | Dino Super Charge (shared) |
| C | **Dino Spike Throw**: the team javelin, pierces up to 3 targets, 14 each, comes back | **Flame Fist**: 6 s, every punch / Smasher hit sets the target on fire and adds 3 |

### Black -- Para

| Key | Move | Shift version |
|---|---|---|
| G | **Chopper Cleave**: wide axe arc, 14 | **Chopper Boomerang**: thrown, 12 out and 12 back |
| X | **Skate Dash**: slide-dash 8 blocks, two charges | **Board Glide**: hover just over the ground for 4 s at sprint speed |
| Z | **Sonic Call**: crest honk, 12-block cone, 11 + strong knockback | **PARA ZORD ECHO**: a sonic beam 28 blocks, 28 (Super 36), deafens (Slowness + Nausea 3 s). Calls `BeamClash.report` |
| V | **Stealth Charger**: invisible 6 s, the first hit out of stealth +50%; 20 s cd | Dino Super Charge |
| C | **Echo Hit**: a strike that echoes 1 s later for half again (11 + 5) | **Decoy Horn**: a horn note at the block you look at pulls mobs there for 6 s |

### Blue -- Stego

| Key | Move | Shift version |
|---|---|---|
| G | **Shield Bash**: 13 and stuns 1 s | **Shield Throw**: ricochets between up to 3 targets, 11 each |
| X | **Stego Roll**: curl up and roll 10 blocks, 11 to what you hit | **Cave Climb** (toggle): climb walls like a ladder (Cat Noir's climb mixin) |
| Z | **Stego Guard** (hold, 6 s): shield in front, arrows break, projectiles reflect, front melee 25% | **STEGO ZORD SPIKE STORM**: an energy Stego slams down, plate spikes burst out within 8, 28 (Super 36) |
| V | **Plate Wall**: a 5-wide translucent stego-plate wall for 10 s that blocks mobs and projectiles; 25 s cd | Dino Super Charge |
| C | **Primal Stomp**: 12 within 4, knock-up | **Boulder Hurl**: tears up a boulder (visual only, no block damage), 14 + splash 6 |

### Green -- Raptor

| Key | Move | Shift version |
|---|---|---|
| G | **Claw Flurry**: 4 fast slashes, 11 each | **Claw Lunge**: leap at the target you look at (16 blocks), 13 |
| X | **Raptor Sprint** (toggle): +50% speed, auto step-up | **Raptor Pounce**: long, low leap 14 blocks |
| Z | **Afterimage Slash**: dash through a 10-block line, 12 to everything crossed | **RAPTOR ZORD PACK HUNT**: three energy raptors hunt the three nearest threats for 8 s, 28 split across bites (Super: five raptors) |
| V | **Hunter's Mark**: marks a target for 30 s (outline for you and the squad, +20% damage to it) | Dino Super Charge |
| C | **Fencer's Parry**: 0.5 s window; a blocked hit triggers a 15 riposte | **Sidestep**: short blink 5 blocks, 1 s of untouchable |

### Pink -- Tricera

| Key | Move | Shift version |
|---|---|---|
| G | **Drill Thrust**: 14, ignores half the target's armour | **Drill Uppercut**: 12, launches it 6 up |
| X | **Horn Charge**: horns-first ram 10 blocks, 12 | **Drill Dive**: burrow 4 s under the ground (steer with movement), burst out for 12 within 3; no block damage |
| Z | **Drill Whirl**: 3 s spin, 5 every 0.5 s within 3 | **TRICERA ZORD RAMPAGE**: an energy Triceratops charges 24 blocks, 28 and huge knockback (Super 36, bosses still not moved) |
| V | **Tunnel Bore**: drills a 2x1 tunnel 8 blocks ahead (normal mining drops, not obsidian / unbreakables); 8 s cd | Dino Super Charge |
| C | **Frill Guard**: absorbs the next 20 damage within 6 s | **Tremor**: a ground tremor ring, 11 and Slowness II within 6 |

### Gold -- Ptera

| Key | Move | Shift version |
|---|---|---|
| G | **Twin Grip Slash**: two crossing slashes, 12 each, charged with lightning | **Thunder Grip**: a lightning bolt on the target you look at (30 blocks), 14, no fire |
| X | **Ptera Wings** (hold): energy wings, elytra-style glide from a jump | **Sky Dive**: from the air, a diving strike, 14 within 3 on landing |
| Z | **Knight's Lunge**: lightning lance dash 8 blocks, 13 | **PTERA ZORD THUNDERSTORM**: an energy Ptera circles above; lightning hits up to 5 threats within 20, 25 each (Super: 7 threats, 30) |
| V | **Knight's Vow**: bind to a squadmate for 15 s, half their incoming damage goes to you instead | Dino Super Charge |
| C | **Static Field**: 4 s, things that hit you take 6 back and Slowness | **Challenge**: taunt; every mob within 16 targets you (boss threat table: big threat bump), Resistance I 6 s |

### Graphite -- Pachy

| Key | Move | Shift version |
|---|---|---|
| G | **Wrecking Swing**: the ball on its chain in a 5-block arc, 14, knockback | **Wrecking Throw**: hurled 18 blocks, 13, reeled back |
| X | **Ball Swing**: hook the ball to a block within 24, swing on the chain (Ladybug's swing physics) | **Headlong Charge**: head-first dash 10 blocks, 12 |
| Z | **Headbutt Quake**: 12 within 4, Slowness 3 s | **PACHY ZORD DEMOLITION**: a giant energy wrecking ball drops from the sky on the spot you look at, 30 within 5 (Super 36); no block damage |
| V | **Royal Plating**: Resistance II + knockback immunity 6 s; 25 s cd | Dino Super Charge |
| C | **Iron Skull**: block the next hit within 3 s and stun the attacker 1.5 s | **Ball Spin**: 3 s chain spin around you, 5 every 0.5 s within 5 |

### Aqua -- Ankylo

| Key | Move | Shift version |
|---|---|---|
| G | **Hammer Smash**: overhead, 15, slow (1 s wind-up) | **Tail Sweep**: 360-degree sweep, 12 within 4 |
| X | **Water Surge**: dash 10 blocks on a water jet (twice as far in water) | **Shell Roll**: armoured roll, knockback immune, 11 to what you hit |
| Z | **Shockwave Line**: hammer into the ground, a 12-block crack line, 12 | **ANKYLO ZORD TIDAL CRASH**: an energy wave rolls 20 blocks forward, 28 and pushes everything with it (Super 36) |
| V | **Explorer's Compass**: points to the nearest unbonded Energem / Amber Fossil site, or the nearest structure for 30 s; 60 s cd | Dino Super Charge |
| C | **Armour Shell**: hunker down 4 s, take 80% less, can't move | **Hammer Throw**: 14, returns |

### Purple -- Plesio

| Key | Move | Shift version |
|---|---|---|
| G | **Plesio Slash**: 13 | **Aqua Jet**: pressurised water beam 20 blocks, 12 (and puts out fire). `BeamClash.report` |
| X | **Plesio Swim**: toggle; Dolphin's Grace + water breathing in water, on land a short water dash | **Geyser**: launches you 10 up, 11 to what is under you |
| Z | **Sentry Drone**: a small turret drone for 10 s, 6 a shot | **PLESIO ZORD WHIRLPOOL**: a whirlpool pulls threats within 8 in for 5 s, then a slam, 28 (Super 36) |
| V | **Energem Scanner**: scan the target: health, armour, and +15% squad damage to it for 20 s | Dino Super Charge |
| C | **Repair Field**: squadmates within 6 heal 2 a second for 5 s | **Shock Net**: net shot, roots 3 s (bosses 1 s), 11 |

### Silver -- Titano

| Key | Move | Shift version |
|---|---|---|
| G | **Titano Strike**: 14 | **Neck Whip**: long reach (7 blocks) sweep, 12 |
| X | **Long Stride**: high jump with slow fall | **Titan Landing**: from the air, a stomp, 13 within 4 |
| Z | **Titan Stomp**: 13 within 5, knock-up | **TITANO ZORD COLOSSUS**: grow to 2x size for 15 s (1.21 `scale` attribute): +reach, every melee 20, stomps as you walk (Super: 2.5x, 20 s) |
| V | **Energem Sense**: every Ranger and unbonded Energem within 128 shows through walls in its colour for 15 s | Dino Super Charge |
| C | **Ancient Ward**: 6 s, a silver dome; projectiles from outside stop at it | **Tail Lash**: 360-degree tail sweep, 12 within 5 |

## 4. Shared passives (while morphed)

Same as `MiraculousStats` City tier: +14 armour, +8 toughness, +12 max health, +11 melee, Regeneration I, +25% speed,
+35% jump, half fall damage. Plus **Team Bond**: each other morphed Ranger in your squad within 24 adds +5% damage
(max +20%), shown as small Energem dots on the HUD.

## 5. Damage tier

| | Melee | Abilities | Ultimate | Per-hit cap |
|---|---|---|---|---|
| Miraculous (City) | 11-14 | 11-15 | 25-30 | 30 |
| **Dino Charge (proposed)** | 12-14 | 11-15 | 25-30 | 30 |
| Dino Charge in Super Charge | 15-18 | 14-19 | 36 | 36 |
| Thor (Cosmic) | 21-28 | 22-30 | 45-60 | 60 |

Same tier as Miraculous, with the Super Charge 45 s window as the only step above it, still far under Thor. Bosses:
the Miraculous boss rule (at most 8% max health a hit, 15% from an ultimate, never knocked about). Every hit
squad-safe (`HeroTargets.canHarm`).

## 6. Look

- **Suit**: player model with a detailed skin overlay per Ranger (like the Ladybug suit: drawn over the wearer's skin,
  slim / wide versions, jacket layers hidden). White chest stripes, the dino-head helmet with the black visor in the
  Zord's shape, the Dino Com on the left wrist. Per-texel reveal from the Morpher outward over the 40 ticks.
- **Super Charge**: a second overlay adds the silver chest plate / trim; the visor edge glows.
- **Weapons**: item-style models drawn in the hand during moves (Saber at the hip while idle, the personal weapon on
  the back). No new mob models.
- **Zord Strikes**: translucent glowing energy silhouettes of each dinosaur (a visual, not a mob -- custom bodies stay
  for bosses only). Simple voxel shapes in the Energem colour with an end-rod trail.
- **HUD** (bottom-right, like `MiraculousHud`): Ranger name in colour, a **Meter** bar for Super Charge time / the
  countdown, three Dino Charger pips (Transform, Super, Zord -- lit when ready, the Zord pip goes out once used), and
  the six key boxes R G Z X C V. Left-Alt shows move names. All text wrapped (`TooltipWrap`).

## 7. Getting it and the Guidebook

- **Amber Fossil**: brushing suspicious sand / gravel (desert pyramid, desert well, trail ruins, ocean ruins): 1 in 12.
  Right-click: it cracks, one random Energem pops out.
- **Energem**: carry it, pass the worthy test (Q1), it bonds, the Dino Com appears on the wrist and three intro lines
  in chat name the phrases (like the Kwami welcome).
- Also: `/projecthero power grant <player> dino_red ...` and the random serums, like every Hero-Tier.
- **Guidebook**: one "Dino Charge" chapter: tier line, the fossil, the Energem and the worthy test, morphing, the
  countdown and spent Charger, Super Charge, Team Bond, then one page per Ranger with its controls table built from the
  kit's `idsOf`. A `GuidebookHint` the first time you pick up an Amber Fossil.

## 8. Later (optional)

- **Zords / Megazord**: rideable Zords are a big build (GeckoLib, flying/driving). Later idea: five morphed Rangers in a
  squad hold Shift+Z together to form the **Dino Charge Megazord** for 30 s (one pilot steers, the others' keys fire
  its arms), as a boss-fight tool.
- **Sledge's Ship event** (shared `event/` framework, like the Darkseid raid): a bounty-hunter ship appears over a
  village; waves of Vivix foot soldiers (player models, detailed skins), lieutenants Fury / Poisandra / Wrench, then
  **Sledge** (boss: GeckoLib body, shared threat table, target switching). Reward: an Amber Fossil and the chance at
  the **Dark Energem** -- an 11th Ranger kit with lifesteal and a slow health drain while morphed.
- **Team finisher**: three or more Rangers pressing C within 2 s of each other combine Dino Spike throws into one
  40-damage javelin.

## 9. Open questions (recommended answer first)

1. **How does an Energem bond?** *Recommended: the worthy test (protect a villager / squadmate / pet within 2 min).*
   Alternative: plain right-click like a Miraculous jewel.
2. **How do you morph?** *Recommended: the chat phrase "Dino Charger, ready! Energize!" like Miraculous.* Alternative:
   right-click the Dino Com / an H-free key.
3. **What happens after a power-down?** *Recommended: the Charger is spent and recharges on its own in 90 s (no food
   chore).* Alternatives: feed it an Amber Shard; or no cost at all.
4. **How many Rangers in the first build?** *Recommended: two waves -- the core five (Red, Black, Blue, Green, Pink)
   first, then Gold, Graphite, Aqua, Purple, Silver.* Alternative: all ten at once.
5. **Super Charge as the shared Shift+V mode?** *Recommended: yes, 45 s, once per morph.* Alternative: leave it out
   and keep only the Zord Strike.
6. **Dark Energem / Talon Ranger?** *Recommended: Dark Energem later as the Sledge event reward; skip Talon.*
7. **Zords?** *Recommended: energy-spirit Zord Strikes only for now; Megazord later.*
8. **Energem source?** *Recommended: archaeology (Amber Fossil from suspicious sand / gravel).* Alternative: structure
   chests like the Miraculous Box.
9. **Team Bond bonus?** *Recommended: yes, +5% per other morphed Ranger nearby, max +20%.*
