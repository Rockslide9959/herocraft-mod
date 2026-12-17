# Ghost Galleon Wreck (v0.18.7)

A rare **Tier 3 underwater dungeon**: a sunken war galleon on deep ocean floors with a smaller sloop rammed into its port bow.
One of the v0.18.7 underwater set (Atlantis, 2 epic, 3 rare). Its vault rolls the underwater bonus (`#projecthero:underwater_dungeons`,
`loot/UnderwaterVaults`).

Package `com.projecthero.mod.ghostgalleon` (client: `client/ghostgalleon`). No static state, nothing for `ServerStateReset`.

## Where

- Structure `projecthero:ghost_galleon` (`worldgen/structure/ghost_galleon.json`), type `projecthero:ghost_galleon`.
- Biomes `#projecthero:has_structure/ghost_galleon` (all oceans), placement `random_spread` spacing 80, separation 30, frequency 0.8,
  salt `1907461338`.
- `GhostGalleonStructure` puts the keel on the ocean floor at the chunk centre (`OCEAN_FLOOR_WG`) and only where there are at least
  21 blocks of water, so the hull and cabin are always underwater. The broken masts may break the surface (a landmark).
- In `locator/tier3.json` and `underwater_dungeons.json`.

## Layout (`GhostGalleonPiece`, local coords, bow to -z, keel at y 0)

The hull is a smooth shape (`halfWidth(y, z)`): every cell inside it is set explicitly (water, air or wood), so it looks the same on any
sea floor. Hull dark oak, decks spruce, a sloop in oak.

| Part | Where | Notes |
|---|---|---|
| Main deck | y 12 | Open to the sea. Two hatches down. A 3x3 Rotted Deck patch with a Loose Cannon on it. Capstan, sea pickles. |
| Forecastle | z <= -17 | Raised deck at y 15 with a flooded locker under it (barrel). |
| Masts | | Broken foremast with a yard and tattered grey sails. Snapped mainmast fallen over the port rail onto the sea floor. Mizzen with a crow's nest. |
| Gun deck | y 9-11, flooded | Cannons at every port, pillars, soul lanterns, Ghost Pirates. Page chest #1 in the bow. A 3x3 Rotted Deck patch over the brig with two cannons hung under the beams. Hatch down to the brig, hatch up into the cabin. |
| Brig | hold bow, z -20..-10, flooded | Barred cells (some bars bent open), drowned sailors, page chest #2. |
| Hold | z -8..13 | Only openings: the brig door and a starboard breach, both y 2-4. So y 5-7 is a stable **air pocket** (water never rises above an opening). Crate stacks to stand on with your head in the air. |
| Secret cargo room | hold port wall, x -6..-5, y 6..7, z -3..2 | Up a crate step, behind a 2x2 patch of False Hull (break in a moment, look a little paler). Dry. Two `cargo` chests, gold. |
| Treasure room | hold stern, z 15..21 | Behind the 3x3 Barnacled Portcullis. Captain's Lock beside it. Dry dais with the **Tier 3 Hero Vault** and two `treasure` chests. |
| Captain's cabin | stern castle, y 13-16 | Reached only from below (the gun-deck hatch), so it stays dry. Bookshelves, chart table, carpet, a `cabin` chest. Captain Vane waits here. |
| Sloop | port bow | Tilted, broken amidships, stern buried. A `sloop` chest, two drowned sailors. |

## The puzzle

Three Captain's Log Pages lift the portcullis. Page 1 is in the gun deck chest (`gun_deck` table, guaranteed). Page 2 is in the brig
chest (`brig`, guaranteed). The captain carries page 3 (`entities/ghost_captain`). Each page used on the `CaptainsLockBlock` raises
`PAGES` (0-3, the front texture fills in). The third removes every `BarnacledGateBlock` within 6 blocks (waterlogged bars leave water).

## Traps

- `RottedDeckBlock`: a survival player standing on it hears it creak. Half a second later the whole connected patch (up to 16) gives way,
  and every hung `LooseCannonBlock` within 5 blocks drops.
- `LooseCannonBlock` is a `FallingBlock`: an unsupported cannon falls and hurts what it lands on (2 per block, max 30). A `hung=true`
  one ignores support until a collapse releases it. Waterlogs.

## Mobs

- **Ghost Pirate** (`GhostPirate`): player model, two opaque skins (striped shirt + bandana; vest + eyepatch + peg leg), glowing eyes,
  iron cutlass. 26 HP. Drifts through water and air alike (`GhostFlight`: flying nav, no gravity, same drag in water). Never drowns
  (`can_breathe_under_water` tag). Undead.
- **Drowned Sailor**: vanilla Drowned, named, some with tridents and chainmail helmets, tag `projecthero_drowned_sailor`.
- Crew never hurt each other (`GhostFlight.isCrew`).

## Boss: Captain Mordecai Vane (`GhostCaptainBoss`)

Player model at 1.2x, tricorne, navy coat with gold trim, glowing green eyes, gilded cutlass. 300 HP, armour 8. Shared `BossThreat`
table (no HurtByTargetGoal), boss bar within 40 blocks, leashed 18 blocks round his cabin.

| Move | What it does |
|---|---|
| Cutlass Combo | 3 slashes in a 110° cone (4 in phase 2), 0.75x attack damage each. |
| Cannon Call | Smoke rings under up to 3 foes for 1.5 s, then each bursts for 10 + knockback. Move off the ring. |
| Curse of Drowning | 6 s: breath drains 6 a tick (on top of underwater loss; the air gives 4 back). Deadly underwater, winding in air. Halved by Water Breathing / Conduit Power. Slowness I. Phase 2 hits every foe within 12. |
| All Hands | 2 Ghost Pirates (3 in phase 2), never more than 5 near him. |
| Roar | At half health: 1.5 s untouchable, then phase 2 (shorter cooldowns, 4-slash combo). |

Drops the last log page, the **Cursed Doubloon**, gold and a nautilus shell or two.

## Reward item: Cursed Doubloon

Epic. Right-click to pay 4 HP (never below half a heart) for 5 min of Conduit Power + Dolphin's Grace. 2 min cooldown. Made for the
other underwater dungeons.

## Loot tables

`chests/ghost_galleon/{gun_deck, brig, cabin, hold, sloop, cargo, treasure}`. Vault-tier pools (tier 1-3) plus pirate valuables. The
cargo and treasure chests can roll a Heart of the Sea, a Deep Pearl or a trident.

## Hooks

Guidebook: Villain Hideouts chapter, "Ghost Galleon Wreck" sub-section (`projecthero.guide.galleon.*`). JEI info on the doubloon, the
page, the lock and portcullis, the traps and the False Hull. Gametests: `GhostGalleonGameTests`.

## Assets

`scratchpad/gen_ghost_galleon_assets_v0187.js` paints the skins, glow layers, block textures and item icons (block textures are edits of
vanilla dark oak / stripped dark oak). Films: `scratchpad/GalleonFilmHarness.v0187.java.txt` + `galleon_film_v0187.js`.

## Skins (v0.18.7 retexture)

The player-model mobs wear hand-made skins borrowed from The Skindex (they ship publicly, like every borrowed skin).
Slim-armed skins on a wide model had their arms widened; `_glow` layers are built from each skin's bright head pixels
(`scratchpad/v0187/install_skins_v0187.js`). Review stills: `docs/screenshots/v0.18.7/dungeon_mob_skins/`.

| Texture | Source |
|---|---|
| `textures/entity/ghost_galleon/ghost_pirate_a.png` | https://www.minecraftskins.com/skin/20619874/demon-pirate-ghost/ |
| `textures/entity/ghost_galleon/ghost_pirate_b.png` | https://www.minecraftskins.com/skin/24285407/ghost-pirate--zqxp2-0-follower-palette-contest-/ |
| `textures/entity/ghost_galleon/ghost_captain.png` | https://www.minecraftskins.com/skin/18829108/captain-dark-prismarine/ |
