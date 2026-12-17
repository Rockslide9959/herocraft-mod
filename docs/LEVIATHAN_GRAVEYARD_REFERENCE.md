# Leviathan's Graveyard (v0.18.7, underwater Tier 4 dungeon) — reference

Patterns from `docs/ANCIENT_TEMPLE_REFERENCE.md`, `docs/VAULT_DUNGEON_REFERENCE.md` and `docs/SKY_FORTRESS_REFERENCE.md` (one
code-built piece, sealed vaults, SavedData clearing). **No alarm code**: the graveyard has its own canvas (`GraveCanvas`) and its
own guard spawner (`LeviathanGuards`), so it does not depend on `com.projecthero.mod.alarm`.
Code: `com.projecthero.mod.leviathan` (+ `.block`, `.entity`, `.item`, `.worldgen`), client `com.projecthero.mod.client.leviathan`.
Tests: `LeviathanGraveyardGameTests`. Assets: `node scratchpad/v0187/gen_leviathan_v0187.js` (cultist skins, boss model,
textures, glowmasks, clips with timings checked against `BoneLeviathanBoss`, blocks, items, loot, structure JSON, tags).
Lang: `scratchpad/v0187/leviathan_lang.json` merged key by key with `scratchpad/v0187/lang_merge_v0187.js`.

## Placement

Structure `projecthero:leviathan_graveyard` (type `projecthero:leviathan_graveyard`, `GraveyardStructure`), biomes
`#projecthero:leviathan_graveyard_biomes` (deep ocean, deep cold, deep lukewarm, deep frozen), step `top_layer_modification`,
`random_spread` spacing 140 / separation 50, salt 1807401. Sits on the ocean floor (`OCEAN_FLOOR_WG` - 1); skipped where the
water is shallower than 22 blocks or the floor varies more than 9 blocks over 7 probes along its length. Random rotation.
The origin is shifted by `CENTRE_Z` (54) so the skeleton's middle sits on the start chunk (the 130-block body stays inside the
8-chunk reference range). Tags: `#projecthero:locator/tier4` (Dungeon Locator) and `#projecthero:underwater_dungeons`.

## Layout (`GraveyardBuilder`, local coords, the skull faces local north, y 0 = sea floor)

Box x -17..17, y -10..16, z -11..119. Everything public on `GraveyardBuilder`; `GraveyardPiece.world(local)`.

| Part | Floor y | z | What |
|---|---|---|---|
| Clearing | -4..0 | whole box | stone backfill below, silt floor, water above, seagrass and sea pickles; bone posts lead in |
| Skull | 1 | -8..21 | lower jaw with teeth, cranium + snout, glowing sea-lantern eyes, horns. Mouth gap (y 1..3) leads to the **front door** (warped door, z 7). **Skull chamber** (air, x -6..6, y 1..7, z 8..20): five **glow nodes**, the colour **mural** (3 blocks at x 2/0/-2, z 21, y 5..6), a priest, a cultist and a bonemask |
| Secret chamber | 9 | 14..20 | through the bone-sealed **hatch** (5, 8, 20) up the ladder: a Tier 4 Dungeon Vault (0, 9, 15) and a `chests/leviathan_secret` chest (-2, 9, 15) |
| Neck | 2 | 22..34 | vertebra rings, a flooded corridor, three **riptide vents** (-2, 2, 25/28/31) facing east over magma pits (x 2..4) with down-drag bubble columns |
| Rib halls | -3 | 35..62 | a flooded nave under ribs every 4 blocks, pillars, kelp, glow lichen, a skull shrine. **West cult room** (air, door -4,-2,42) with a Tier 3 barrel, **east cult room** (air, door 4,-2,52) with a Tier 3 chest |
| Heart cavern | -7 | 66..88 | an ellipsoid of flesh and bone bands, air inside, weeping vines; the **heart pool** with the **Bone Leviathan** at (0, -8, 77); door (0, -2, 66) + stairs down |
| Reliquary | -6 | 92..97 | two **reliquary seals** (+-2, -6, 95) |
| Spine, tail, flippers | | 62..119 | spine arch, tail fluke, four flippers half sunk in silt |

Air pockets are closed shells; doors hold the water back. Bubble columns are placed directly (worldgen doesn't tick).

## The Litany (bioluminescent puzzle)

Five glow nodes (3 keys + 2 decoys). The mural shows three colours; each node stands on a coloured pedestal. Colours and order
come from the seed (`pedestalColours()` salt 600, `litany()` salt 700). Touching (use) the next node lights it; a wrong or
out-of-order node puts every node out, stings 3 magic damage and pushes the player back. The third lit key opens the hatch
(`LeviathanClearing.openSecret`: bone seals within 14 become air, or a ladder where there is a ladder below).

## Riptide vents

`RiptideVentBlockEntity`: a 90-tick cycle (offset per position), 20 ticks of warning bubbles, then a 24-tick surge that pushes
everything in a 3-wide, 6-long strip in front of the vent 0.16 a tick up to 0.9 along its facing (into the magma pits). Only runs
with a player within 24 blocks.

## Foes

Drowned cultists (`DrownedCultist`, player model + detailed skins, swim AI, breathe underwater via the vanilla
`can_breathe_under_water` entity tag): **Cultist** (34 HP, trident), **Bonemask** (46 HP, armour 10, slowness on hit),
**Tide Priest** (30 HP, heals cultists within 8 by 4 every 5 s). Vanilla guardians patrol the outside and the nave.

## The Bone Leviathan (boss)

GeckoLib model, 1150 HP, armour 14 / toughness 8, knockback immune, rooted in the heart pool. Tier 4 caps: no hit deals more than
60. Shared threat table (`BossThreat`, range 40, holds while a move is in flight) with target switching. Wakes on a hit or a
player within 24 in sight (roar). Boss bar (teal, red `heart_bar` in phase 2).

| Move | Timing | Effect |
|---|---|---|
| Whirlpool | 30 windup + 80 | radius 15 pull (0.036, 0.05 in phase 2), 5 damage + slowness every 10 ticks in the 4-block core |
| Bone-spear volley | 20 windup, 40 total | 5 spears (7 in phase 2) in a 9-degree fan, 7 damage, no gravity, no water drag |
| Crushing jaw lunge | locks at 12, hits at 22, 44 total | 11-block strip, 1.7 wide, 14 damage |
| Summon | 30 windup, 40 total | 2 cultists (3 in phase 2), never more than 4 alive |
| Bite | 10 windup, 20 total | 5.5 range, 10 damage |
| Rage (50%) | 50 ticks, snap at 30 | immune, phase 2: heart wakes (heart texture), shockwave 6 damage within 9 |

Death (70-tick dissolve): summons leave, `LeviathanClearing.bossDefeated` marks `LeviathanState` cleared, both reliquary seals
become Tier 4 Dungeon Vaults (search 28), title + chat, Valor CLEARED.

## Rewards

Two reliquary Tier 4 vaults, the secret-chamber Tier 4 vault, the Tier 3 cult-room chests. The relic **Leviathan's Heart**
(legendary): 40% from the boss, 25% from the secret chest. Carried in water: Conduit Power + Dolphin's Grace. Use: Abyssal Surge
(radius 9, 8 damage, slowness II), 30 s cooldown.

## State

`LeviathanState` (SavedData `projecthero_leviathan_graveyards`). No static collections, so nothing for `ServerStateReset`.

## Skins (v0.18.7 retexture)

The player-model mobs wear hand-made skins borrowed from The Skindex (they ship publicly, like every borrowed skin).
Slim-armed skins on a wide model had their arms widened; `_glow` layers are built from each skin's bright head pixels
(`scratchpad/v0187/install_skins_v0187.js`). Review stills: `docs/screenshots/v0.18.7/dungeon_mob_skins/`.

| Texture | Source |
|---|---|
| `textures/entity/leviathan/cultist_a.png` | https://www.minecraftskins.com/skin/16853235/ocean-cultist-remastered/ |
| `textures/entity/leviathan/bonemask.png` | https://www.minecraftskins.com/skin/24065080/skull-face/ |
| `textures/entity/leviathan/tide_priest.png` | https://www.minecraftskins.com/skin/23438758/drowned-man--with-driftwood-crown-/ |
