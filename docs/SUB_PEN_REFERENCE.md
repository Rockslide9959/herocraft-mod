# The Sunken Submarine Pen (v0.18.7, underwater Tier 3 dungeon): reference

An abandoned military sub base cut into a seabed cliff. Rare (Tier 3) Locator, `underwater_dungeons` tag (better loot).
Package `com.projecthero.mod.subpen`, client `client/subpen`. Tests: `SubPenGameTests` (8).
Assets: `node scratchpad/v0187/gen_sub_pen.js` (skins, block textures/models/blockstates, the Sonar Compass, loot tables,
tags, structure + structure set). Lang: `scratchpad/v0187/sub_pen_lang.json` via `scratchpad/v0187/lang_add_keys.js`.

## Placement

| What | Value |
|---|---|
| Structure | `projecthero:sunken_sub_pen` (type `projecthero:sub_pen`, piece `sub_pen`, step `surface_structures`) |
| Structure set | random spread, spacing 72, separation 28, salt **1807431** |
| Biomes | `#projecthero:sub_pen_biomes`: ocean, cold, lukewarm and their deep variants (no frozen, no warm) |
| Height | ocean-floor heightmap; refused unless the water over the floor is 15..34 deep (the pen roof stays under water) |
| Tags | `locator/tier3`, `underwater_dungeons` (the shared better-loot tag), `minecraft:mineable/pickaxe` for the blocks |

`SubPenPiece` saves Origin / Rot / Seed. `SubPenBuilder` draws on a `HideoutCanvas` (clips per chunk, mobs only spawned
by the chunk holding their feet). Local box x -27..27, y -12..16, z -11..72; a rock ridge wraps the whole thing.
`WATERLINE` = local y 0.

## The route (local coordinates)

1. **Entry trench and tunnel** (x 15..17, flooded) -> up through the **moon pool** (x 15..17, z 6..8) into the dry
   **dive room** (12..21, y 0..5, z 3..12).
2. **Upper deck, dry:** corridor A -> corridor B -> **torpedo bay** (2..18, z 14..27; 3 live tubes) -> **pump room**
   (18..24, z 14..21; the barracks pump at (23,1,17)) -> **depth passage** (6..13, z 27..34; 3 depth-charge racks in the
   ceiling) -> **control room** (0..16, z 34..46; the pen pump at (2,1,37); windows and a door onto the dock).
3. **Lower deck:** the **barracks** (2..18, y -8..-1, z 14..29) are flooded until the barracks pump runs; hatch at
   x 13..14 z 22..23. Behind a cracked deepslate wall (z 29, x 9..10) is the dry **secret armoury** (5..14, z 29..35).
4. **The pen** (-23..0, y -6..10, z 2..41): water to the waterline, air above, a dock along the control-room side. The
   **wrecked submarine** (centre x -14, y -2, z 7..35) lies in it: conning tower with an open hatch, a breach on the
   starboard side, three bulkhead rings, a valve aft. The bay doors (z 2) are welded shut.
5. **The bulkhead** (3x3, x -15..-13, y -5..-3, z 41) opens when the pen pump finishes -> **bunker corridor** ->
   **command bunker** (-23..-3, z 46..64, full of air; Commander Varga) -> the **vault room** with the Commander's
   Strongbox at (-13,-5,68).

## The pump puzzle

| Block | What it does |
|---|---|
| `sub_pen_valve` | Unbreakable wheel; use opens it (one way). Line BARRACKS or PEN |
| `sub_pen_pump` | Use starts it if every valve of its line within 48 (dy 16) is open; otherwise says how many are open. PHASE 0 idle, 1 pumping, 2 done |
| `sub_pen_intake` | Marks where its line drinks from |
| `sub_pen_bulkhead` | Unbreakable door; the pen pump opens every bulkhead within 44 when it finishes |

- **Barracks line:** 1 valve (torpedo bay, (16,1,16)) -> barracks pump drains the barracks.
- **Pen line:** all three valves (bay (16,1,16), barracks (15,-7,27), submarine (-12,-3,27)). The barracks valve sits on
  the barracks floor, so the barracks must be drained first, or swum. The sub valve is reached through the hatch or the
  breach.
- A stroke every 6 ticks: the water connected to the line's intakes (flood fill, 34 across, 18 tall, capped at 24000) loses
  its top layer. Empty region = done. The entry tunnel and the open sea are never connected to an intake.
- Nothing is saved but block states; scheduled ticks carry a running pump through a reload.

## Traps

- **Torpedo tube** (`torpedo_tube`, 3 in the torpedo bay): scans its lane (18 long, 1.1 either side, clear line) for a
  survival player; 1 s of bubbles and a clunk, then a torpedo at 0.9 blocks a tick. It bursts on the first body or wall:
  up to 10 within 3, a shove, no block damage. Rests 3.5 s.
- **Depth-charge rack** (`depth_charge_rack`, 3 in the depth passage ceiling): a player within 3.5 across and 7 below gets a
  red ring on the floor and 1.3 s of ticking; the charge drops and bursts: up to 9 within 3.5, a throw, Slowness. Rests 4 s.
- Both are block entities with transient state only (nothing static, nothing for `ServerStateReset`).

## The crew (22) and Commander Varga

Player-model mobs with detailed skins, all persistent, all `projecthero.sub_pen_guard`, all in
`minecraft:can_breathe_under_water`.

| Mob | Body | HP | Weapon | Where |
|---|---|---|---|---|
| Drowned Sailor `drowned_sailor` | Drowned subclass, own player-model renderer, pale skin in a navy uniform | 32 | trident 35%, else iron sword | flooded barracks, pen, sub, tunnel |
| Salvage Mercenary `salvage_merc` | Syndicate thug, black and orange gear with a mask | 36 | iron sword | dry rooms |
| Salvage Gunner `salvage_gunner` | Syndicate gunman (pistol) | 30 | pistol | dry rooms |

Sailors hunt by day, never burn, never spawn babies or reinforcements.

**Commander Varga** (`sub_commander`, cyborg diver, brass helmet, red visor, steel arm): 440 HP, armour 12, scale 1.35,
shared `BossThreat` table (range 40, hurt-by targeting removed, switches targets), blue NOTCHED_10 bar within 44, leashed
15 from his bunker (tether 34).

| Move | What |
|---|---|
| Harpoon Gun | 0.6 s aim, a harpoon at 1.6 a tick (24 range), 8 damage, then reels the victim in |
| Depth-Charge Toss | 0.5 s wind-up, a lobbed charge, a 1.5 s fuse with a red ring, up to 12 within 4. Three a throw in phase 2 |
| Sonar Pulse | 1 s rising whine, then everyone within 9 with a clear line takes 4: Slowness IV, Nausea, Mining Fatigue, Darkness |
| All Hands | at 2/3 and 1/3 health: a klaxon, two mercenaries and a sailor join in |
| Battle Stations | at half health: red bar, faster, cooldowns x0.7 |

His death (`SubPenClearing.bossDefeated`) marks the pen cleared (`SubPenState`, file `projecthero_sub_pens`), turns the
Commander's Strongbox into a **Tier 3 Hero Vault**, shows a title and gives Valor. Using the strongbox while he lives tells
you who holds the key.

## Loot

- Barrels and chests along the route: `chests/vault_tier1/2/3` by depth (the armoury and the sub's chest are Tier 2/3).
- Varga (`entities/sub_commander`): the **Sonar Compass** (guaranteed), 3-5 vibranium shards, 25% an Epic (tier 4)
  Locator, a nautilus shell, 35% a heart of the sea, prismarine crystals, XP.
- The Tier 3 Hero Vault gets the underwater boost through the `underwater_dungeons` tag.

## Sonar Compass (`sonar_compass`, Rare, stack 1)

Use: a sonar ping. Every hostile within 48 glows for 10 s; in water you also get Conduit Power for 20 s. Cooldown 30 s.
Guidebook: the Sub Pen sub-section of the dungeons chapter. JEI: `projecthero.jei.sonar_compass`.

## Choices

- Pumps are the only puzzle; the bay doors stay welded (one clear route, no second way to flood or drain the pen).
- No alarm code (the alarm system is being removed in v0.18.7).
- No static state anywhere.

## Skins (v0.18.7 retexture)

The player-model mobs wear hand-made skins borrowed from The Skindex (they ship publicly, like every borrowed skin).
Slim-armed skins on a wide model had their arms widened; `_glow` layers are built from each skin's bright head pixels
(`scratchpad/v0187/install_skins_v0187.js`). Review stills: `docs/screenshots/v0.18.7/dungeon_mob_skins/`.

| Texture | Source |
|---|---|
| `textures/entity/sub_pen/drowned_sailor.png` | https://www.minecraftskins.com/skin/23435408/watery-grave/ |
| `textures/entity/syndicate/sub_pen/salvage_merc.png` | https://www.minecraftskins.com/skin/22909750/wagner-mercenary/ |
| `textures/entity/syndicate/sub_pen/salvage_gunner.png` | https://www.minecraftskins.com/skin/24456763/aquatic-assasin/ |
| `textures/entity/syndicate/sub_pen/commander_varga.png` | https://www.minecraftskins.com/skin/15792416/anti-commander/ |
