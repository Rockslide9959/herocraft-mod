# Viltrumite gear and invasion rewards (v0.18.11)

User: "make the rewards better please [...] Make it so that you can craft armour and weapons from viltrumite plating".
Code: `viltrumite/gear/*` (items, set bonus, trophies), `viltrumite/ViltrumRewards` (who gets what), `client/viltrumite/ViltrumGearClient`
and `ViltrumiteArmorRenderer`. Textures and models are painted by `scratchpad/viltrum_gear_v01811/gen_assets.js`, recipes, loot, tags,
advancements and text by `gen_data.js` next to it. Tests: `ViltrumGearGameTests`.

## Armour

| | Armour | Toughness | Knock-back resist | Durability | Enchant |
|---|---|---|---|---|---|
| Netherite | 3/8/6/3 | 3 | 0.1 a piece | x37 | 15 |
| **Viltrumite Battle Armour** (Epic) | 3/8/6/3 | 3.5 | 0.15 | x42 | 16 |
| **Regent's Cuirass** (Legendary, from Thragg) | 9 | 4 | 0.15 | x55 | 16, +4 max health, cape |
| Celestial | 3/8/6/3 | 4 | 0.15 | x45 | 20 |

- **Set bonus, Smart Atoms** (`ViltrumiteSet`): all four worn and unhurt for 5 s: 1 health a second, 2 with the Regent's Cuirass.
- **Only for players without a power** (user, 2026-12-26: "Only without a power"): the set and the Regent's Cuirass are in `PowerlessArmour`,
  like the other craftable sets. Refused by every route, comes off when a power is gained (inventory, or at the feet when full). The
  Viltrumite power counts. Weapons and trophies are for everyone, and the full-set advancement only needs the pieces in the inventory.
- A chestplate of the mod counts as "powered" (`ViltrumiteEntity.powered`), so in this one a powerless player hits Viltrumites for full damage.
- No armour trims (own renderer). The trophies and items are fire resistant.

## Weapons (2400 uses, repaired with Plating, sword enchantments, right-click special from the main hand, 2 durability each)

| | Hit | Speed | Special | Cooldown |
|---|---|---|---|---|
| War Blade | 9 | 1.6 | **Cleave**: 10 to everything in front, 4.5 blocks | 5.5 s |
| Gauntlet | 7 | 2.2 | **Haymaker** (hold 0.4-1.2 s): 10-18, sends them flying | 6 s |
| Spear | 9 | 1.3, +1 reach | **Run Through**: lunge, 11 to everything in a 7-block line | 5 s |
| Thula's Braid Blade | 8 | 1.8, +1 reach | **Braid Lash**: 9 within 6 blocks in front, drags them to you | 5 s |
| Conquest's Gauntlet | 9 | 2.0 | **War Haymaker**: 13-23, half to everyone within 3.5 | 6 s |

Specials never hurt your pets or squadmates (`Squads.sparesFromHarm`), never break blocks, and need a clear line of sight.

## Against Viltrumites (user, 2026-12-27: "Yes, extra damage")

A blow struck with one of these weapons (swing, sweep or special) ignores the powerless rule (`POWERLESS_DAMAGE` 0.25x) and their armour, then
lands for `ViltrumiteEntity.PLATING_DAMAGE` 1.5x on soldiers and `PLATING_DAMAGE_NAMED` 1.25x on the scout, the bosses and Thragg. The cap on
one blow (`ViltrumKind.hitCap`) still holds. A player with the Viltrumite power takes `ViltrumiteWeaponItem.VERSUS_POWER` 3x what another
weapon does to him: ignoring his toughness altogether would have killed him in three hits. His worn armour and his brace still count.

The blow is recognised by its damage source (`ViltrumiteWeaponItem.struck`), marked in the swing or the special. A power used while holding
the weapon gets nothing.

Full swings to kill, one player, plain weapon (no enchantments, crits or specials), the boss standing still. "Before" is for a player with
a power or a suit; without one it was four to five times as many, and is now the same.

| | Health | Netherite sword, no power | Netherite sword, power | War Blade before | War Blade now | Gauntlet now | Spear now | Braid Blade now | Conquest's now |
|---|---|---|---|---|---|---|---|---|---|
| Soldier | 250 | 329 | 72 | 62 | **19** (12 s) | 24 (11 s) | 19 (14 s) | 21 (12 s) | 19 (9 s) |
| Scout | 600 | 790 | 171 | 149 | **54** (33 s) | 69 (31 s) | 54 (41 s) | 60 (33 s) | 54 (27 s) |
| Anissa | 1200 | 2001 | 417 | 361 | **107** (67 s) | 138 (62 s) | 107 (82 s) | 120 (67 s) | 107 (53 s) |
| Lucan, Vidor (each) | 900 | 1501 | 313 | 271 | **80** (50 s) | 103 (47 s) | 80 (62 s) | 90 (50 s) | 80 (40 s) |
| Kregg | 1800 | 4133 | 830 | 715 | **160** (100 s) | 206 (94 s) | 160 (123 s) | 180 (100 s) | 160 (80 s) |
| Thula | 1300 | 1711 | 370 | 321 | **116** (72 s) | 149 (68 s) | 116 (89 s) | 130 (72 s) | 116 (58 s) |
| Conquest | 2600 | 6502 | 1625 | 1445 | **232** (144 s) | 298 (135 s) | 232 (178 s) | 260 (144 s) | 232 (116 s) |
| Thragg, one fighter | 3200 | 8002 | 2000 | 1778 | **285** (178 s) | 366 (166 s) | 285 (219 s) | 320 (178 s) | 285 (142 s) |

Conquest is a little quicker than this in his second half (his armour drops and he takes 10% more). `viltrumiteWeaponsAreTheBestAgainstViltrumites`
prints the table again (`[viltrum hits]` in the log).

## Recipes (P = Plating, N = netherite ingot, B = blaze rod)

| Helm | Cuirass | Greaves | Boots | War Blade | Gauntlet | Spear |
|---|---|---|---|---|---|---|
| `PPP/PNP` | `PNP/PPP/PPP` | `PPP/PNP/P P` | `PNP/P P` | ` PP/PPP/NP ` | `PPP/PNP/ PP` | ` PP/PNP/B  ` |
| 5P 1N | 8P 1N | 7P 1N | 4P 1N | 6P 1N | 7P 1N | 4P 1N 1B |

The set is 24 Plating and 4 netherite ingots; all three weapons 17 and 3; everything 41 and 7.

**Does an invasion pay for that?** Roughly, per player: 12 soldiers an outpost at 1-2 Plating (~18, split between the players), a cache at 3-5
(big one 7-10), named ones 4-6 up to 9-13, Thragg 18-26. Alone that is about 240 over a whole invasion; in a team of four about 150 each,
because caches and boss shares are per player and only soldier drops are split. Three or four ordinary outposts pay for the set, so
someone who fights from the start has it (and a weapon) around day 8-10, before Kregg. The rest is for repairs (one Plating = a quarter of the
durability) and Star Charts.

## Who gets what (`ViltrumRewards`)

- **Scout and named ones:** every player who dealt at least 2% of its max health gets their own roll of `loot_table/entities/<id>.json`, its
  trophy and its special item, straight into the inventory. If nobody reached 2%, everyone who hurt it does. Nothing drops on the ground.
  Damage is counted by health really lost and saved with the boss.
- **Outposts:** everyone who broke a pylon or the core, or dealt 10% of one of its soldiers' health, gets `chests/viltrumite_cache`
  (`_fortified` for fortified and boss outposts) and 120 / 240 experience.
- **Soldiers** drop on the ground as before (Looting works), but only the first 12 of an outpost: it keeps sending new ones as long as it
  stands, so an endless supply would have been free Plating.
- **Dead or logged out:** the share waits in `ViltrumState.pending` (saved with the world, not cleared when an invasion ends). A full
  inventory drops it at your feet, only for you.
- **Thragg in his arena on Viltrum** pays the same, but his trophy and cuirass only the first time (`ViltrumState.beatThragg`).

| | Plating | Also | Its own |
|---|---|---|---|
| Soldier | 1-2 | 4% netherite scrap | |
| Cache / big cache | 3-5 / 7-10 | iron, gold, diamonds 1-2 / 3-5, scrap 25% / 2-3, golden apples (big) | |
| Scout | 4-6 | diamonds 2-4, golden apples 1-2 | trophy |
| Anissa | 4-6 | fragment, diamonds 3-5, 2 golden apples, 1 scrap | trophy |
| Lucan, Vidor (each) | 4-6 | fragment, diamonds 2-4, 1 scrap | trophy each |
| Kregg | 6-9 | fragment, diamonds 4-6, 3-4 scrap | trophy |
| Thula | 7-10 | fragment, diamonds 5-7, 3-4 scrap, enchanted golden apple | trophy, **Braid Blade** |
| Conquest | 9-13 | fragment, diamonds 6-9, 2 netherite ingots, enchanted golden apple | trophy, **Gauntlet** |
| Thragg | 18-26 | 2 nether stars, 3-4 netherite ingots, 2 enchanted golden apples, 2-3 diamond blocks, Celestial Core | trophy, **Regent's Cuirass**, Viltrumite Blood |

Advancements: `viltrum_scout`, `viltrum_outpost`, `viltrum_named`, `viltrum_thragg` (1000 experience), `viltrum_armour`.

## Lucan and Vidor's skins

The user named `planetminecraft.com/skin/lucan-invincible` and `/vidor-invincible` on 2026-12-26. Both were downloaded and compared pixel by
pixel with the ones installed since v0.18.8: they are the same files (64x64, wide arms, second layer used). Nothing had to change.
