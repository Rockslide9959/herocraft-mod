# Abyssal Research Rig (v0.18.7, Tier 4 underwater dungeon) — reference

Package `com.projecthero.mod.abyssalrig` (client: `client/abyssalrig/AbyssalRigClient`). A collapsed villain sea-lab on
the deep-ocean floor: a fallen oil-rig leg leads down to a pressurised research complex run by **Doctor Benthos**, a
mutated marine biologist in a heavy dive mech. Distinct from Atlantis and the other underwater dungeons: industrial
steel-and-copper hull, a **dry** interior (you swim up through a moon pool into air), valve puzzles instead of keys.

No alarm code (the alarm framework was removed in v0.18.7). No static state, so nothing in `ServerStateReset`: the
puzzle lives in block states, the traps in their block entities, the boss in his own NBT.

## Placement

| | |
|---|---|
| Structure | `projecthero:abyssal_rig` (`RigStructure`, one `RigPiece`), step `top_layer_modification` |
| Biomes | `#projecthero:abyssal_rig_biomes`: deep ocean, deep cold / lukewarm / frozen ocean |
| Set | `structure_set/abyssal_rig.json`: random spread, spacing 200, separation 80, salt **1871803**, 5-chunk exclusion from ocean monuments |
| Depth | seabed at least 22 blocks under sea level at the centre, every footprint corner within +8 / -12 of it |
| Rotation | random |
| Tags | `locator/tier4.json` (Dungeon Locator), `underwater_dungeons.json` (vaults roll the deep-sea bonus) |

## Layout (`RigBuilder`, local coords, airlock faces local north, y 0 = seabed, deck floor y 7)

| Part | x / z | What |
|---|---|---|
| Rig leg + wreck | z -29 north | a lattice leg from the seabed up to a broken deck and crane mast near the surface (length = depth - 6, 8..44), lit every few blocks; a harpoon diver at its foot |
| Airlock deck | -7..7 / -26..-14 | the **moon pool** (swim up), lockers, 2 divers, *Rig Safety Notice* lectern, **pressure door A** (0, 9, -14) with gauge A and valves A1 (-7, 9, -21) / A2 (7, 9, -18) |
| Corridor + junction | z -14..6 | divers, the *Pressure Line B* memo, **pressure door B** (7, 9, 6) to the reactor with gauge B |
| Specimen hall | -24..-6 / 6..26 | 9 stasis tanks (3x3; 3 broken from the seed, their specimens loose), valve B1 (-24, 9, 24), *Specimen Log*, the **loose panel** (secret hatch) in the west wall |
| Secret lab | -34..-24 / 10..20 | Benthos's *Private Journal*, Specimen Zero (dormant eel in a tank), a **Tier 3 Hero Vault** (-33, 8, 15), 2 Tier 3 barrels |
| Glass tube | 10..23 / 1..5 | the imploding corridor, strain sensor at (16, 7, 3), bulkhead rows at both ends |
| Labs | 23..41 / -6..14 | the dive chief and 2 divers, valve B2 (32, 9, -6), barrels, *Lab Memo*, a hatch down (33, 7, 13) |
| Flooded labs | same, y 1..6 | full of water: 4 **shock emitters**, mutants, a diver, valve B3 (36, 3, 14) |
| Reactor room | -6..20 / 6..30 | reactor core, 4 pillars (sonar cover), 4 specimen pods, **Doctor Benthos** at (7, 8, 24), 2 sealed **Specimen Vaults** at (4 / 10, 8, 30) |

## Pressure doors (`RigPressure`)

| Block | States | Behaviour |
|---|---|---|
| `rig_ballast_valve` | `facing`, `channel` 0-1, `level` 0-3 | right-click turns it a notch; reports `n of m valves match`; opens the line's door the moment every valve matches |
| `rig_pressure_gauge` | `facing`, `channel`, `level` 1-3 | the target; set at build from the seed (`RigBuilder.gaugeLevel`); right-click reads the line |
| `rig_pressure_door` | `channel` | unbreakable 3x3 panels; turned to air when equalised (`door_open.<channel>` message) |

A line = every valve / gauge / door of a channel within 40 blocks (10 vertically) of the block used. Line A: 2 valves on
the airlock deck. Line B: specimen hall, labs, flooded lab. Valves start at random wrong-ish levels.

## Traps

| Block | Behaviour |
|---|---|
| `rig_strain_sensor` (+BE `ImplosionCoreBlockEntity`) | Idle -> a survival player in the tube starts it -> **Strain** 45 ticks (groaning, bubbles, "HULL STRESS") -> **Implosion**: bulkheads (`rig_bulkhead`) slam shut, the tube floods, everyone inside takes 7 + Slowness II + Mining Fatigue -> **Flooded** 120 ticks -> pumps drain, bulkheads open -> 300 ticks of rest. Phase saved; a flooded tube drains on load. |
| `rig_shock_emitter` (+ticker BE) | 120-tick cycle offset per block: 60 quiet, 30 sparking (the tell), 30 **live**: every living thing in water within 5 takes 4 (lightning) + Slowness every 10 ticks; rig mobs are insulated. Runs only with a player within 24. Breakable with a pickaxe, drops nothing. |

## The crew (`RigMobs`, tag `projecthero.abyssal_rig`)

Drowned-based player-model mobs (swim AI), breathe underwater through `#minecraft:can_breathe_under_water`, no babies or
jockeys, not sun-sensitive.

| Mob | HP | What |
|---|---|---|
| `rig_diver` knife | 34 | fast melee |
| `rig_diver` harpoon | 34 | trident-style ranged harpoon |
| `rig_diver` chief | 60, armour 10 | the labs' leader |
| `rig_mutant` angler | | slow, its bite slows; dormant in intact tanks (no AI) until hurt or out of water |
| `rig_mutant` eel | | fast, +2 shock on bite |

## Doctor Benthos (`DoctorBenthosBoss`)

GeckoLib (`geo/doctor_benthos.geo.json`, `animations/doctor_benthos.animation.json`, texture + glowmask; generated by
`scratchpad/v0187/gen_benthos.js`). 1.6 x 3.0, 1100 HP, armour 14, toughness 6, full knockback resistance, fire immune.
Shared threat table (`BossThreat`, range 48, held during a move). Leashed 18 blocks from home (tether 30).

| Move | Timing | Effect |
|---|---|---|
| Harpoon | 16-tick aim, locks 6 before firing, range 24 | 6 damage and reels the target in over 12 ticks (break line of sight while he aims) |
| Sonar Pulse | 20-tick charge, 12-tick ring | 7 (sonic boom) + Darkness + Glowing to everyone within 14 with line of sight; the reactor pillars shield. Phase 2: a second ring |
| Torpedo Volley | 16-tick lock, 1 every 4 ticks | 4 homing `rig_torpedo`s (6 in phase 2), faster in water, 2.5-block blast |
| Summon | 30-tick cast | breaks the specimen pods, wakes mutants up to min(6, 4 + extra players) |
| Claw | 12-tick windup | 12 melee |
| Overpressure | at 50% | 40 ticks immune, red bar (`benthos.bar2`), faster, cooldowns x0.7 |

No beams (so no `BeamClash`). Death: 60-tick slump, then `RigClearing.bossDefeated` unseals the vaults.

## Rewards

* 2 x **Tier 4 Hero Vault** (Specimen Vaults, `rig_vault_seal` until Benthos dies; at a touch if no Benthos within 96).
  Inside the structure box, so they get the underwater bonus roll.
* 1 x **Tier 3 Hero Vault** in the secret lab.
* Benthos's drops (`loot_table/entities/doctor_benthos.json`): **Abyssal Harpoon** (guaranteed), 2-3 Celestial Cores,
  3-5 Vibranium Shards, 2 golden apples, nautilus shells, 50% Heart of the Sea, XP.
* **Abyssal Harpoon** (`AbyssalHarpoonItem`, Legendary, no durability): right-click fires a 28-block cable. A mob is hit
  for 7 and reeled in (not mobs with 300+ max health); a block hauls you to it with slow falling. 60-tick cooldown,
  halved in water.

## Text, guide, JEI

* Lang: `structure.projecthero.abyssal_rig`, `entity/block/item.projecthero.*rig*`, `projecthero.abyssal_rig.*`
  (messages, 5 lectern books), `projecthero.jei.abyssal_rig`, `projecthero.guide.{structures,loot,hideouts}.abyssal_rig*`.
* Guidebook: Structures chapter (short entry), Loot chapter, Villain Hideouts sub-section (layout, doors, traps, foes,
  Benthos, clearing, artifact).
* JEI info pages for the puzzle blocks and the harpoon.

## Tests

`AbyssalRigGameTests` (own batches, built 60 blocks up): builds whole; doors need every valve; the tube implodes and
drains and an emitter shocks a swimmer but not the crew; Benthos's threat table turns to the bigger hitter and his
death leaves two Tier 4 vaults.

## Skins (v0.18.7 retexture)

The player-model mobs wear hand-made skins borrowed from The Skindex (they ship publicly, like every borrowed skin).
Slim-armed skins on a wide model had their arms widened; `_glow` layers are built from each skin's bright head pixels
(`scratchpad/v0187/install_skins_v0187.js`). Review stills: `docs/screenshots/v0.18.7/dungeon_mob_skins/`.

| Texture | Source |
|---|---|
| `textures/entity/abyssal_rig/diver_a.png` | https://www.minecraftskins.com/skin/15071566/deap-sea-diver/ |
| `textures/entity/abyssal_rig/diver_b.png` | https://www.minecraftskins.com/skin/22213471/sea-strider/ |
| `textures/entity/abyssal_rig/diver_chief.png` | https://www.minecraftskins.com/skin/23798735/--deep-sea-diver--/ |
| `textures/entity/abyssal_rig/mutant_angler.png` | https://www.minecraftskins.com/skin/21251313/anglerfish--deep-sea-explorers-/ |
| `textures/entity/abyssal_rig/mutant_eel.png` | https://www.minecraftskins.com/skin/22930265/green-eel/ |
