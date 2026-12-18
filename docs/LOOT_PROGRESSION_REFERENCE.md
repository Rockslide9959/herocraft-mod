# Loot & Progression framework (v0.17.5) — reference

> **v0.18.7:** the alarm system (zones, panels, cameras, lasers, waves, runners, Ghost bonus) was removed. Alarm text below is history; see `docs/ALARM_REFERENCE.md` for what replaced it.


The foundation the structures / gear / artifacts work builds on. Design: `docs/STRUCTURES_PROGRESSION_DESIGN.md`.
Code: `com.projecthero.mod.loot` (server/common), `com.projecthero.mod.client.loot.LootClient` (client).
Tests: `src/gametest/.../LootProgressionGameTests`. Asset generator: `scratchpad/gen_loot_foundation_v0175.js`,
lang: `scratchpad/lang_loot_foundation_v0175.js` (adds keys one by one; never rewrites `en_us.json`).

## Rarity

`HeroRarity { COMMON (white), UNCOMMON (green), RARE (aqua), EPIC (light purple), LEGENDARY (gold) }`.

- Component `projecthero:hero_rarity` = `HeroRarity.COMPONENT` (persistent + synced; JSON value is the lower-case name).
- `HeroRarity.of(stack)` -> rarity or `null`; `HeroRarity.orCommon(stack)`.
- An item class declares its default rarity in its properties:
  ```java
  new MyItem(HeroRarity.props(HeroRarity.RARE).stacksTo(1))
  // or: HeroRarity.with(existingProps, HeroRarity.EPIC)
  ```
- A loot table can stamp any stack (vanilla too):
  `{"function": "minecraft:set_components", "components": {"projecthero:hero_rarity": "legendary"}}`
- Effects: the name is coloured everywhere (`mixin/ItemStackHeroRarityMixin` on `ItemStack.getHoverName`), and the
  client adds a coloured "Rare" line right under the name (`LootClient`, registered before `TooltipWrap` so all lines wrap).
- Keys: `projecthero.rarity.<name>`.

## Hero Vault

Block `projecthero:hero_vault`, block states `facing` (horizontal) + `tier` 1-4:
1 Hero Cache (iron trim), 2 Site Vault (gold), 3 Hideout Vault (purple), 4 Dungeon Vault (aqua).
Per-player loot like the vanilla trial vault: each player right-clicks once and gets their own roll, popped out of the door
with sound + particles; the block entity remembers looted UUIDs (NBT `looted`, capped at 512, synced to clients so a
looted vault stops shimmering for that reader). Strength 50 / resistance 1200, drops nothing.

```java
HeroVault.place(level, pos, tier, facing);   // LevelAccessor: works from StructurePiece.postProcess (WorldGenLevel) too
HeroVault.state(tier, facing);               // the BlockState, if you place it yourself / in a template
HeroVault.open(serverLevel, pos, player);    // what right-click does -> Opened(result, loot)
HeroVault.lootTable(tier);                   // ResourceKey projecthero:chests/vault_tier<N>
HeroVault.tierAt(level, pos), HeroVault.trimColour(tier), HeroVault.tierName(tier)
LootItems.vaultStack(tier)                   // creative/operator item that places that tier (block_state component)
```
`facing` = the side the door looks out of (towards the room the player enters from).
`HeroVaultBlockEntity.reset()` forgets all looters (operator refill / tests).

### Loot tables (`data/projecthero/loot_table/chests/`)

| Table | Guaranteed | Supplies | Valuables | Extras | Locator |
|---|---|---|---|---|---|
| `vault_tier1` | 3-7 Salvaged Tech | 1 roll (med kit, energy cell, repair kit) | iron, gold nuggets, copper, bread, arrows, torches, redstone | | tier 2, 35% |
| `vault_tier2` | 4-9 Salvaged Tech; Hero Alloy Scrap 3-8 or 1-2 Ingots | 1-2 rolls | iron, gold, emerald, lapis, diamond (rare), XP bottles | enchanted book 35% | tier 3, 45% |
| `vault_tier3` | 2-4 Hero Alloy Ingots, 1-3 Vibranium Shards | 2-3 rolls | diamonds, gold, emeralds, XP, obsidian | golden apples 50%, level 20-30 book 60%, random serum 8% (rare) | tier 4, 55% |
| `vault_tier4` | 3-6 Vibranium Shards, 3-6 Alloy Ingots, Celestial Core 60% | 3-4 rolls | diamonds, netherite scrap, ancient debris, emeralds, XP | 2-3 golden apples, notched apple 8%, 2 level-30 books, random serum 30% (uncommon) | none (repeatable) |

Serums are the existing `mutagenic_serum` (6) / `heroic_serum` (3) / `prismatic_serum` (2) by weight.

**Hook points for later features.** Every vault table has two pools that pull a sub-table:
`chests/vault_tier<N>_artifacts` and `chests/vault_tier<N>_gear`. They ship as empty tables (`"pools": []`).
Add artifacts / gear by giving those files pools (one roll each per vault open) — don't edit the main tables for that.
In code you can also use Fabric `LootTableEvents.MODIFY` on those keys.

v0.17.5: the **Omnitrix Data Fragment** (`projecthero:omnitrix_data_fragment`, Rare) is added in code (`OmnitrixItems`,
`LootTableEvents.MODIFY` on the four main `vault_tier<N>` tables): one extra pool per open at 4% / 8% / 14% / 22% by tier
(`OmnitrixConfig.FRAGMENT_VAULT_CHANCE`). See `docs/OMNITRIX_FRAMEWORK_0171.md` "Master Control: function mode and the code".

### Underwater dungeons: richer vaults (v0.18.7)

A Hero Vault opened inside a structure in **`#projecthero:underwater_dungeons`**
(`data/projecthero/tags/worldgen/structure/underwater_dungeons.json`) rolls a bonus table on top of its normal tier table:
`chests/vault_underwater_tier<N>` (code: `loot/UnderwaterVaults`, hooked in `HeroVault.open`; `HeroVault.roll(level, pos, player, tier, rich)`
rolls without opening). Per open the bonus adds:

- one extra Valuables roll and one extra Extras roll (golden apples / enchanted book), copied from `vault_tier<N>`;
- extra independent chances: random serum 4% / 12% / 25% (tier 2 / 3 / 4), Celestial Core 15% / 40% (tier 3 / 4),
  notched apple 2% / 6% / 15% (tier 2 / 3 / 4);
- a guaranteed ocean pool (1 / 1-2 / 2 / 2-3 rolls): Heart of the Sea, trident, nautilus shells, prismarine shards and crystals, sponges;
- **Deep Pearls** (`projecthero:deep_pearl`, Tier III material, Epic): 1 / 1-2 / 2-3 / 3-5. Recipes: 3 Deep Pearls + Vibranium Shard +
  Hero Alloy Ingot -> Celestial Core; 8 Deep Pearls around a Nautilus Shell -> Heart of the Sea.

The open shows bubbles + nautilus particles, a conduit sound and "%s opened! The deep gives up more." The vault item tooltip,
the vaults' JEI page and the Guidebook (Loot chapter, "Underwater Dungeons") say "Underwater dungeons hold richer vaults".
Generator: `scratchpad/gen_underwater_vaults_v0187.js` (re-run after editing `vault_tier<N>.json`). Tests: `UnderwaterVaultGameTests`.

**How a structure joins:** add its id to the tag. Nothing else, no code:
```json
{"replace": false, "values": [{"id": "projecthero:atlantis", "required": false}]}
```
Use `"required": false` so a missing id can't break loading. The lookup is the alarm zones' start-box check
(`StructureManager.getStructureAt` for each tag member), so the vault must be inside the structure's bounding box. Tests fake it per
position with `UnderwaterVaults.TEST_RICH` (packed positions, cleared in `LootMod.clearSessionState`).

## Materials (gear tiers)

| Id | Tier | Rarity | Notes |
|---|---|---|---|
| `salvaged_tech` | I | Common | 4 + iron ingot -> 1 Hero Alloy Ingot (shapeless) |
| `hero_alloy_scrap` | II | Uncommon | 9 <-> 1 Hero Alloy Ingot |
| `hero_alloy_ingot` | II | Uncommon | |
| `vibranium_shard` | III | Rare | 4 -> 1 existing `vibranium_ingot` (`recipe/vibranium_ingot_from_shards`) |
| `celestial_core` | IV | Epic | enchantment glint, stacks to 16, fire resistant |
| `deep_pearl` | III | Epic | v0.18.7, underwater dungeon vaults only; stacks to 32; -> Celestial Core / Heart of the Sea |

Class `LootMaterialItem(gearTier, props)`; tooltip = "Tier N material" + `item.projecthero.<id>.hint`.
The existing Vibranium Ingot's recipes/uses are unchanged (it had no recipe producing it before; Ultron Contagion still drops it).

## Hero supplies

`SupplyItem(Kind, props)`, stack 16, hold right-click (short use), sound, item cooldown after a success.
A supply that would do nothing is refused with a message and **not** consumed.

| Item | Use | Cooldown | Effect |
|---|---|---|---|
| `energy_cell` (Uncommon) | 1 s | 20 s | +40% of the current power's main meter (`EnergyCellTargets`) |
| `cooldown_stim` (Rare) | 0.8 s | 30 s | every remaining cooldown x0.5 (`CooldownTargets`) |
| `suit_repair_kit` (Uncommon) | 1.6 s | 5 s | worn armour +50% max durability each, + `SuitRepairTargets` (Iron Man integrity +50%) |
| `med_kit` (Common) | 1.2 s | 10 s | 16 HP over 80 ticks on our own tick (`MedKitHealing`, no effect icon), cures Poison + Wither |

### Registering targets

```java
// Energy Cell: first applicable target that isn't full wins (registration order; Hero-Tier meters come first)
EnergyCellTargets.register("my_power", MyPower::hasPower,
        EnergyCellTargets.meter(MyPower::meter, MyPower::setMeter, p -> MyConfig.METER_MAX));
EnergyCellTargets.register("my_power", pred, EnergyCellTargets.adder(get, add, max)); // when only "add" exists
EnergyCellTargets.register("my_power", pred, (player, fraction) -> { ...; return changed; });
EnergyCellTargets.registerExperimental("my_resource", 500f); // a HeroPack mutation reserve <active>/<name>

// Cooldown Stim: every shortener runs; returns how many cooldowns it shortened
CooldownTargets.register("my_power",
        CooldownTargets.readyAtMap(ModAttachments.MY_STATE, MyState::copy, s -> s.abilityReadyAt));
CooldownTargets.register("custom", (player, factor) -> { ...; return n; });
// helpers: CooldownTargets.scaled(now, readyAt, factor), isLive(now, readyAt), scaleMap(map, now, factor)

// Suit Repair Kit: worn armour is built in; add suit-health systems
SuitRepairTargets.register("my_suit", (player, fraction) -> { ...; return repaired; });
```
Re-registering an id replaces it in place.

**Built in** (`SupplyTargetDefaults`):
- Energy Cell: Black Panther (Kinetic), Kryptonian (Solar), Nova (Force), Saiyan (Ki), Ghost Rider (Hellfire), Cyborg (Core),
  Blue Beetle, Star Platinum (Stamina), Hulk (Rage, Hulk form only), Moon Knight (Vengeance), Raven, Vision, Starfire,
  Shazam, the Spin, Beast Boy, Falcon (Thrust), Silver Surfer (Cosmic), Speed Force, All Might (OFA timer), Green Lantern
  (ring charge), Spider-Man (web reserve), Thor (Storm Energy), Max Steel (Turbo), Titan Shifter (Steam), Symbiote
  (Biomass), Omnitrix (transform time, while transformed), HeroPack reserves psi / ecell / flight / phase / sparkle, Quirks
  (a "builds" meter is eased, a "spends" meter refilled).
- Cooldown Stim: the `abilityReadyAt` map of 33 power states (Experimental, All Might, Beast Boy, Black Panther, Blue Beetle,
  Cyborg, Doctor Fate, Falcon, Ghost Rider, Green Lantern, Hulk, Iron Man, Kryptonian, Max Steel, Miraculous, Moon Knight,
  Nova, Punisher, Quirk, Raven, Saiyan, Shazam, Silver Surfer, Speed Force, Spider-Man, Spin, Stand, Starfire, Super Soldier,
  Titan Shifter, Undead, Vision, Wolverine), Thor's `CooldownState`, Symbiote slot cooldowns, Omnitrix alien moves + recharge.
  Sentinels (values far from now, `Long.MAX_VALUE`, small ints) and effect keys (`~*`, `*pending*`, `*_until`) are skipped.
- Not covered: vanilla `ItemCooldowns` (no public read of remaining time), the private static cooldown maps
  (`SaiyanKit.READY`, a few Green Lantern / Iron Man / Symbiote maps).
- Suit Repair Kit: Iron Man worn-suit integrity.

## Locator

Item `projecthero:locator`, stacks to 1, component `projecthero:locator_target` = `LootItems.LOCATOR_TARGET`
(`LocatorTarget(tier 2-4, Optional<GlobalPos> pos, Optional<ResourceLocation> structure)`; JSON `{"tier": 3}`).
Name "Locator: Site / Hideout / Dungeon"; rarity by tier (Uncommon / Rare / Epic).

- Right-click: searches `#projecthero:locator/tier<N>` 100 chunks out (vanilla nearest-map-structure search) and binds
  like a lodestone compass (needle = vanilla compass angle predicate, glint when bound). Bound: right-click shows name +
  distance; sneak + right-click re-searches from here. Empty tag / nothing in range: message, stays unbound, nothing used.
- Tooltip: tracked place's name (`structure.<ns>.<path>`, falls back to the path) + distance (client), its X/Z and
  dimension, and "Claimed".
- HUD: while held, a line above the hotbar "<name>  <distance> m".
- **Claims (v0.18.8, user: "each dungeon gets 1 locator"):** `LocatorClaims` (SavedData `projecthero_locator_claims`,
  on the Overworld) holds dimension + start chunk -> structure id. A find is claimed; every Locator search skips claimed
  starts (`LocatorSearch.search(level, origin, tier, skip)` sets a thread-local filter that `LocatorClaimSkipMixin`
  applies inside vanilla `ChunkGenerator.getStructureGeneratingAt`, so the ring search keeps going outward; a
  generator's own fixed answer -- Moon Maw, Imperial Arena -- is checked after). A bound Locator keeps its place on
  right-click (pre-0.18.8 bound Locators claim theirs on first use). Sneak re-aim skips its own place too, frees it on a
  new find, and keeps it if nothing is free. Nothing unclaimed in range: chat message, nothing used.
  `/projecthero locatorclaims [clear]` counts / frees all claims. `/locate` and maps ignore claims.

```java
LocatorItem.forTier(3)                         // a fresh stack (tier + rarity components)
LocatorItem.bind(stack, GlobalPos, structureId) // pre-aim one (e.g. a quest reward)
LocatorItem.locate(serverPlayer, stack)        // what right-click does -> BOUND / NOT_FOUND / NONE_EXIST
LocatorSearch.tag(tier), LocatorSearch.members(registryAccess, tier), LocatorSearch.search(level, origin, tier, skip)
LocatorClaims.get(server).isClaimed(globalPos) / claim / release / clear
```
Loot-table entry (as the vault tables do):
`{"function": "minecraft:set_components", "components": {"projecthero:locator_target": {"tier": 3}, "projecthero:hero_rarity": "rare"}}`

**Add a structure to a tier:** list its id in `data/projecthero/tags/worldgen/structure/locator/tier<N>.json`
(and add `structure.projecthero.<id>` to `en_us.json` for its display name). Tier 2 holds the 19 old sites (all but `city`);
tier 3 and tier 4 are empty until the hideouts / the Vault exist (a tier-3/4 Locator says "No Hideout can be tracked yet").

## Powers that left the loot pool
- **The Spin (v0.18.2):** the Zeppeli Steel Balls no longer drop anywhere (they were in desert pyramid chests and trail ruins). They are the
  prize of the Steel Ball Run quest line, started with a ticket from a desert village leatherworker. See `SPIN_DESIGN.md`.

## Guidebook / JEI

- Guide chapter `projecthero.guide.loot` ("Loot & Progression", `HeroPackGuide.CH_LOOT` = 77, in the Items, Places &
  Crafting category, icon `hero_vault`). Framing chapters are now 78 (`HeroPackGameTests`, `MiraculousTurtleHorseGameTests`).
  New guide chapters go before `CHAPTER_POWER_BASE` and bump both counts.
- JEI info pages for every material, supply, the four vaults and the three Locators (`ProjectHeroJeiPlugin.lootInfo`).

## Static state

`MedKitHealing` keeps `UUID -> ticks left` (no world refs); cleared via `LootMod.clearSessionState()` from
`ServerStateReset.clearAll`. The target registries hold registration-time lambdas only. `LocatorSearch.finder` is a test
seam (gametests swap it, then restore `DEFAULT_FINDER`).

## Tier 1 Finds

Code: `com.projecthero.mod.loot.finds` (`FindsMod` registers its own structure types, piece types, the crate entity, the
game rules and the command; hooked from `LootMod.initialize`), client `client.loot.finds` (from `LootClient`).
Tests: `TierOneFindsGameTests`. Lang: `scratchpad/lang_finds_v0175.js`.

v0.17.7: each find has 2-3 **layouts** now (plus a decoration pass, and the Supply Drop is dressed on landing), and five
more small places use the same machinery (plus the Rooftop Stash in Cities): see `docs/WORLD_PLACES_REFERENCE.md`.

| Id | Look | Biomes (tag) | Placement |
|---|---|---|---|
| `crashed_drone` | scorched crater (r ~5, 2 deep) + wrecked copper/iron quad-rotor; vault in the open cargo bay; campfire "engine" smokes; variants: both rotors / right or left rotor thrown onto the rim | `finds_land_biomes` | spacing 12, separation 4, not within 2 chunks of a village |
| `hidden_cache` | cairn / red flag / "X" sign on coarse dirt; 3 blocks down a 3x3 stone-brick (sandstone in sand) room with the vault | `hidden_cache_biomes` | spacing 10, separation 3 |
| `hero_outpost` | ruined overgrown room (stone hut / timber cabin / brick bunker, 4 facings): cot, map table, workbench, lectern with the field notes (`HeroOutpostPiece.journal`), vault, 2-4 persistent helmeted zombies/skeletons | `hero_outpost_biomes` | spacing 16, separation 5, not within 3 chunks of a village |

All three: one code-built piece (`FindPiece` base: local coords with the front at local south, rotation + variant from
the position seed, writes clipped to the chunk box), never on water, never on a slope steeper than 6 (drone) / 2 (cache) / 4 (outpost)
blocks across the footprint, generated in the `top_layer_modification` step (after trees, so none grow through them;
snow still settles on top). Measured on seed 5175 (25 probes 256 apart): mean distance to the nearest drone 266,
cache 170, outpost 239 blocks. Each holds a tier 1 `HeroVault` (loot `chests/vault_tier1`). For comparison the old sites use spacing
60-120. Not in any Locator tag (Locators start at tier 2).

**Supply Drop** (event, `SupplyDrops`): every `projectheroSupplyDropDays` (default 2) to that +1 in-game days per overworld
player (`SupplyDropSchedule`, overworld saved data), a `SupplyDropEntity` spawns 60 above a dry, loaded spot 40-80 blocks
away (the ring shrinks inside the server view distance when that is under 6 chunks), falls 0.32 blocks/tick under a parachute with a signal-smoke trail (client particles, always visible), lands as a
vault (15% tier 2) with its door facing the player, and chat gives the compass direction + rough distance. The entity
stays (invisible) as the timer: the vault is removed 20 min after landing if unopened, 5 min after the first open.
Off: `/gamerule projectheroSupplyDrops false`. Operators: `/projecthero supplydrop [players] [tier]` (ignores the rule).
The crate is `GiantTracking.AlwaysTracked` (sent to players within 160 blocks whatever their view distance) and
keeps its chunk ticking while it falls. No static state.

## Tier 2 Sites

Code: `com.projecthero.mod.loot.sites` (`SiteUpgrade`, `SiteAnnexPiece`, `SiteTheme`, `SiteGuards`), registered from
`LootMod.initialize`. Tests: `SiteUpgradeGameTests`. Lang: `scratchpad/lang_sites_v0175.js`; guard skins:
`scratchpad/gen_sites_v0175.js`; wiring script: `scratchpad/wire_sites_v0175.js`; harness copy: `scratchpad/SiteUpgradeHarness.v0175.java.txt`.

The 19 old sites keep their own piece untouched (powers / items / events / existing gametests unchanged). Each
structure's `generatePieces` adds one extra piece after its own:
```java
SiteUpgrade.addAnnex(builder, context, sitePiece.getBoundingBox(), SiteTheme.GAMMA_LAB);
```
`SiteUpgrade.plan` puts a `SiteAnnexPiece` 3 blocks outside the site's bounding box on the flattest dry side (4 sides
scored on noise heights: height range + 3 x water depth; seed-ordered for ties), its door + porch facing the site,
floor = median generator height of 5 samples. Spacing of the structure sets is unchanged.

Annex (local x -6..6, z -5..5 + porch to z 8, door at local south): foundation to 14 down, 4-high walls, flat roof,
windows (never next to the vault corner), furniture by `Style`, lights. Vault room (`Entry`):
- `IRON_DOOR`: reinforced 4x4 back-right room, iron door, stone button outside + inside, Tier 2 vault at local (4, f, -4).
- `HATCH`: carpet rug over a top trapdoor, 3-rung ladder to a 4x4 basement 4 below, vault at local (2, f-4, -4).

Guards (`SiteGuards`, tag `projecthero.site_guard`, persistent, `restrictTo` post 14, spawned by the chunk holding
their feet): first `guardCount()` (theme min..max from the seed) of the theme roster at 6 posts (2 porch, 4 inside).
All are existing mobs that never burn: Syndicate thugs/gunmen, plus three new `SyndicateSkin`s on the same
player-model bodies (`SITE_AGENT` from thug_c, `SITE_SOLDIER` from masked, `SITE_CULTIST` from hood; named via
`entity.projecthero.site_*`), Ultron drones / sentinel drones, Parademons, Symbiote-host husks / spiders /
vindicators, Zombie Raid zombies + sword skeletons, Tomb Guardians, Jotun Raiders + Rime Hounds.

| Site | Style | Entry | Guards |
|---|---|---|---|
| dig_site | camp | hatch | 4-5 Syndicate looters |
| fallen_lantern_site | station (lime glass) | iron door | 3-4 Parademons |
| gamma_lab | military (lime glass) | iron door | 4-6 soldiers (shotgun / rifle / sword) |
| geological_site | camp | hatch | 3-4 Syndicate smugglers |
| government_site | military | iron door | 4-6 agents + a soldier rifleman |
| graveyard | crypt | hatch | 4-6 raid zombies (one armoured) + sword skeletons |
| hydrostatic_facility | bunker (light blue glass) | iron door | 3-5 Syndicate scavengers |
| kryptonite_crater | station (green glass) | iron door | 3-5 agents |
| meteor_impact | station (purple glass) | iron door | 3-4 Parademons |
| mjolnir_crater | ice hut | hatch | 4-5 Jotun Raiders + Rime Hounds |
| nova_pod_site | station (blue glass) | iron door | 3-4 Ultron drones |
| power_station | bunker (yellow glass) | iron door | 4-5 Ultron drones |
| research_facility | lab | iron door | 3-5 Ultron drones |
| steel_crash_site | station (light blue glass) | iron door | 3-4 Ultron drones |
| symbiote_lab | infested lab | iron door | 4-5 Symbiote hosts |
| symbiote_meteor | infested lab | hatch | 3-5 Symbiote hosts |
| temple_of_khonshu | temple | hatch | 4-5 cultists + Tomb Guardians |
| tomb_of_nabu | temple (purple glass) | hatch | 3-5 cultists (plus the tomb's own 4 guardians) |
| vigilante_safehouse | camp shack | iron door | 4-5 Syndicate gunmen |

Loot: `chests/vault_tier2` unchanged (Hideout Locator 45%, gear sub-table from the gear branch, artifacts empty).
No static state. Old worlds: already generated sites have no annex (the extra piece is only planned for new starts).

### v0.17.7: the annexes become 5-8 minute raids (layout 2)

Tests: `VaultSitesGameTests` (every site: zone, panel, Captain + keycard opening the locked door, runner, sensors, Ghost;
the ward stone; old pieces keep layout 1) + `SiteUpgradeGameTests` (updated). Harness: `scratchpad/VaultSitesHarness.v0177.java.txt`.

- **Layouts.** `SiteAnnexPiece` saves `Layout` (2). An annex saved before the tag loads as layout 1 and draws the v0.17.5
  plan (iron door / hatch). The planner samples the back corners at local z -13 now (the box reaches z -13..8).
  `SiteTheme` has 19 entries (the design and brief said 20; the City has no annex).
- **Building (local, door at +z):** the same hall + furniture; a **back wing** z -13..-5 split by a wall at x 0: the
  **back room** (x -5..-1, doorway at (-3, -5)) dressed by style -- specimen room (lab), armoury (military), generator room
  (bunker), stash room (camp), instrument room (station), ossuary (crypt), inner shrine (temple), breached cell (infested),
  cold store (ice) -- with a Tier 1 barrel; and the **vault room** (x 1..5, reinforced walls/floor) with the Site Vault at
  (3, f, -11) on a gold block, behind a **locked 2x3 Blast Door** at x 2..3, z -5 (`blastDoorPos()`).
- **Alarm.** Every site structure is a zone (`SiteUpgrade.profileId(theme)` = `site/<id>`, tier 2, `SiteTheme.colour()`;
  waves draw from the site's own roster; siren: bit for tech, bell for the old-world styles). `SiteUpgrade.buildAll`
  registers the zone by hand. One Alarm Panel in the hall at (5, f, -2) (`panelPos()`), 3 lamps in the roof, spawn points
  on the porch (2) and in the back room. Tech styles: 2 cameras (front wall outside over the porch, inside the front wall
  looking at the vault door). Old-world styles (crypt / temple / ice, `SiteTheme.oldWorld()`, `ancient` alarm style): a
  **ward stone** (`site_ward`, `SiteWardBlock`) in the back-room doorway's wall with a tripwire across the doorway -- a
  sensor (`AlarmDirector.raise(..., SENSOR, ...)` on its rising signal; dead while its wired panel is sabotaged).
- **Guards** (all alarm guards, `SiteGuards.spawn(..., alarmGuard, role)`): the theme squad (`guardCount()`) at the old
  posts, the first (porch left) the **Alarm Runner**; the **Captain** (`SiteTheme.captainKind()`: shotgunner, agent,
  sword soldier, Parademon, Sentinel, infested vindicator, armoured zombie, Tomb Guardian, cultist or Jotun Raider) at his
  desk (3, f, -2), carrying the keycard; a back-room guard (`backRoomKind()` = the roster's last). `totalGuards()` =
  squad + 2 (5-8).
- **Ghost bonus:** automatic on the Site Vault. `AlarmGhost.claim` now also needs the zone to have at least one Alarm Panel
  (after a scan), so an old, unguarded site (a registered structure with no alarm blocks) gives no Ghost bonus.

## Dungeon resets (v0.18.7)

Cleared dungeons, hideouts and sites come back after `projectheroDungeonResetDays` (default 3) in-game days, and every Project Hero structure chest (except `chests/finds/`) now rolls per player / squad. See `docs/DUNGEON_RESET_REFERENCE.md`.
