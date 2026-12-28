# Config files

Every `config/projecthero*.json` file is loaded through one helper, `com.projecthero.mod.config.VersionedConfig`
(v0.14.21). It exists because of the "unbeatable Behemoth" bug: config loaders used to read whatever was on disk, so
a file written by an old release kept its old balance numbers forever, however often the default in the code was
changed.

## The rule

**When you change a balance default, bump that config's version.** Add a step to its `SPEC` naming the keys you
changed:

```java
public static final VersionedConfig<TitanConfig> SPEC = VersionedConfig.builder(TitanConfig.class, "projecthero_titan.json", TitanConfig::new)
		.balance("stats", "attacks", "cooldowns", "aggro")
		.reset(1, "v0.10.11 Titan damage cut", "attacks.punchDamage", /* ... */ "attacks.chargeDamage")
		.reset(2, "v0.14.30 Titan health 1800 -> 1500", "stats.health")   // <- the new step
		.build();
```

- `reset(v, note, keys...)` puts exactly those keys back to the new defaults. Every other key keeps what the server
  set. Use this one in most cases.
- `resetBalance(v, note)` resets every **balance-owned** key (the `balance(...)` list). Use it for a big rebalance
  where you don't want to list every key.
- `custom(v, note, (file, defaults) -> ...)` is for a conditional move, like Hulk v3: "a range of 12, the old default,
  becomes 25, but a range the server chose stays".
- `introduce(v, note)` only stamps the version and resets nothing.

You don't need a step to **add** a key or a section, because missing keys always get their defaults. Removed keys
also need no step: they are dropped from the file. Renaming a key does need one (the old name is dropped and the new
one gets its default), so add a `custom` step if the old value should carry over.

Keys are dotted paths (`"stats.health"`), whole sections (`"abilities"`) or `"*"` (the whole file). A key that names
nothing throws at class load, so a typo fails the first gametest run.

## What a load does

1. **No file:** today's defaults are written, stamped with the current version.
2. **Not valid JSON / not an object:** the file is copied to `<name>.corrupt-<yyyyMMdd-HHmmss>.bak` next to it, and a
   fresh file is written from the defaults. A broken file never crashes the game.
3. **Every step newer than the file's `configVersion` runs, in order.** A file with no `configVersion` counts as
   version 0, so every step runs.
4. **Repair:**
   - missing or `null` keys get their defaults;
   - a value of the wrong kind (`"health": "lots"`, `12.5` for an int, an object where a number belongs) gets its
     default;
   - numbers written as text (`"8"`) are accepted;
   - unknown keys are dropped.
5. The result is stamped with the current version and written back.

A file from a **newer** release (its version is above ours, e.g. after a downgrade) runs no steps and keeps its
values and version.

## The files (v0.14.21 audit)

| File | Class | Version | Steps | Stale-prone before v0.14.21? |
|---|---|---|---|---|
| `projecthero.json` | `hero/HeroConfig` | 1 | 1 stamp | No. It had no version, but no default has changed since v0.9.19. Now versioned. v0.18.11 added `heroNames` (on). |
| `projecthero_events.json` | `event/EventConfig` | 1 | 1 Grave Essence drops (v0.14.4) | Fixed in v0.14.4 (v0.13.6 drops). No later default changes. |
| `projecthero_titan.json` | `titan/TitanConfig` | **1 (new)** | 1 v0.10.11 damage cut | **Yes.** It had no version, so a file written by v0.9.22-v0.10.10 kept punch 26 / melee 22 / stomp 40 / slam 34 / grab 8 / hold 5 / throw 14 / boulder 36 / charge 44 instead of 20 / 16 / 30 / 26 / 6 / 4 / 10 / 28 / 34. Older changes don't matter, because v0.9.22 renamed the file. |
| `projecthero_titan_shifter.json` | `titanshifter/TitanShifterConfig` | 9 | 9 custom (v0.18.11: health, armour and move damage still at a tier number go back to the ones from before v0.17.7), 8 the v0.18.7 low A tier (every move damage key, Cyborg-matched; health / armour / cooldowns kept), 7 the v0.17.7 City tier (every move damage key, `stats.maxHealth` / `armor` / `armorToughness`), 2 body + energy bar, 3 full-bar transform, 4 regen II + roar 32, 5 the 15-block Attack Titan (v0.16.7 revamp; `nape` / `limbs` / `human` fill in), 6 the move numbers in the config (v0.16.7 Titan fixes): new balance sections `sharedMoves` (Kick / Nape Guard), `attackTitan` (Uppercut, Rage, Dropkick), `armoredTitan` (Elbow, Ground Pound, Shoulder Charge, Brace), `femaleTitan` (Roundhouse, Axe Kick, Sweep Kick, Crystal Fists, Scream), `beastTitan` (Pitcher's Fastball, Rock Scatter, Boulder Throw / Volley, the rocks-in-flight cap) -- cooldowns, damage, radii, ranges, durations; plus `emergency.transformTicks` (the Emergency Titan's 2 s build), `limbs.chunkTicks` / `limbs.maxChunks` (severed-limb chunks) and `human.wallTicks` (Crystal Wall), all reset to today's defaults. The moves' impact ticks stay in code (each is its clip's contact frame) | No. Already migrated. |
| `projecthero_hulk.json` | `hulk/HulkConfig` | 12 | 2 kit rebuilt, 3 Thunderclap 12 -> 25 if unchanged, 4 introduce the `gladiator` section (v0.15.3), 5 reset `control` (v0.16.4 rampage warning + ring minigame; the `calm` section is dropped), 6 reset `control.ringHitsNeeded` 3 -> 5 (v0.16.4; the takeover / Banner-clock keys fill in from the defaults), 7 reset abilities.superLeapChargeTicks (v0.16.4 Super Leap charge 0.5 s -> 2 s), 8 reset abilities.throwFarBlocks 300 -> 200 (v0.16.4 hold-V charged throw; the new throwTapBlocks / throwChargeTicks keys and the `worldBreaker` section (balance) fill in from the defaults), 9 reset every move damage key x0.75 (v0.16.4 Hulk damage nerf: punch 15 at 0 rage / 25 at 100; the air-clap `airClapPush` / `airClapScale` and the `longThrow*` crater keys fill in from the defaults; so do the death mind-screen keys `control.mindScreen` / `mindRampageTicks` / `mindMinTicks`), 10 reset abilities.airClapPush 1.4 -> 2.2 (v0.16.4 the air clap's recoil now shoots him opposite his aim), 11 reset abilities.throwFarBlocks 200 -> 300 and abilities.longThrowRampBlocks 100 -> 200 (v0.16.4 full-charge V throw reaches 300 blocks), 12 reset control.warningTicks 200 -> 120 (v0.16.4 rampage warning 10 s -> 6 s) | No. Already migrated. |
| `projecthero_behemoth.json` | `behemoth/BehemothConfig` | 3 | 1 full reset (v0.13.7), 2 health 1000 -> 3000, 3 detection range 90 -> 40 (v0.17.2 sight-based aggro) | No. Already migrated (this is the original bug). |
| `projecthero_horde.json` | `horde/HordeConfig` | 1 | 1 boss health | No. New in v0.14.20 and versioned from the start. |
| `projecthero_darkseid.json` | `darkseid/DarkseidConfig` | 4 | 1 full reset, 2 v0.13.19 balance, 3 Parademons restored, 4 introduce rewards.valuablesMultiplier | No. Already migrated. |
| `projecthero_sentinel.json` | `sentinel/SentinelConfig` | 1 | 1 introduce (v0.15.1 Sentinel Purge) | No. New in v0.15.1 and versioned from the start. |
| `projecthero_ultron.json` | `ultron/UltronConfig` | 1 | 1 introduce (v0.15.12 Ultron Uprising) | No. New in v0.15.12 and versioned from the start. |
| `projecthero_frost_giants.json` | `frostgiant/FrostGiantConfig` | 3 | 1 introduce (v0.16.1 Frost Giant Assault), 2 eight waves (v0.16.1), 3 back to five waves (v0.16.4) | No. Already migrated. |
| `projecthero_contagion.json` | `ultron/contagion/ContagionConfig` | 3 | 1 introduce (v0.16.1 Ultron Contagion), 2 reset nexus.revertPerTick 300 -> 48 (v0.16.7 perf), 3 introduce the `minions` section (v0.18.4 Nexus Grunts + Enforcer; balance; fills in from the defaults) | No. New in v0.16.1 and versioned from the start. |
| `projecthero_galactus.json` | `galactus/GalactusConfig` | 3 | 1 introduce (v0.16.1 Galactus: The Devourer; every section balance except `trigger` -- only `trigger.chancePerDay` is), 2 reset galactus body damage / health (v0.16.4), 3 reset converters.revertPerTick 160 -> 64 (v0.16.7 perf) | No. New in v0.16.1 and versioned from the start. |
| `projecthero_incursion.json` | `incursion/IncursionConfig` | 5 | 5 reset `godHealth` 24000 -> 6000, `godHealthPerExtraFighter` 5000 -> 1500, `godDamage` 1 -> 0.35, `doomDamage` 1 -> 0.75; 4 (3 was used while it was being built) reset `superiorHealth` 900 -> 2400 and `superiorHealthPerExtraFighter` 400 -> 1100 (his new fight); 2 the witches as strong as Thragg, Doom for two, God Emperor Doom for four; 1 introduce (v0.18.11 The Incursion; balance: `countdownDays`, `restDays`, `heliodorHealth`, `heliodorHealthPerExtraFighter`, and the health of the Captain, Doom, the two witches, Doom in his castle, the god and the Superior Spider-Man (`superiorHealth`, `superiorHealthPerExtraFighter`, `superiorAllyHealth`), and `superiorHelpsChance`, `godDamage` and `doomDamage` (how hard they hit, as a share of the numbers in `Might`); `enabled`, `tremors`, `latveriaDefends`, `otherEarth`, `machines`, `battleworld` and `oldWorldReturns` belong to the server) | No. New in v0.18.11 and versioned from the start. |
| `projecthero_spider_man.json` | `spider/SpiderManConfig` | 14 | 14 custom (v0.18.11: a Web Blossom still at 28 goes back to 40), 13 the v0.17.7 damage pass, 12 slower web swinging (v0.17.1), 1 introduce (v0.16.1 Spider-Man revamp; `moves` is balance, `webs` is the server's), 2-9 v0.16.1/v0.16.2 move and web resets, 10 introduce the `struggle` section (v0.16.4 cocoon struggle minigame; balance), 11 introduce the air-momentum keys `moves.airMomentum`, `airTurnDegPerTick`, `airAccel`, `airAccelCap`, `airBrake` (v0.16.4) | No. New in v0.16.1 and versioned from the start. |
| `projecthero_thor.json` | `power/ThorConfig` | 2 | 1 introduce (v0.16.1 storm buff, dual-wield combo, Twin Thunder Strike, Thunder Field; every section is balance), 2 reset twinThunder.cooldownTicks / damage / ringDamage and thunderField.pulseTicks / pulseDamage / cooldownTicks (v0.17.7 Cosmic revamp; the field's cooldown is now ThorKit's) | No. New in v0.16.1 and versioned from the start. |
| `projecthero_crime.json` | `crime/CrimeConfig` | 4 | 1 introduce (v0.16.2 street crime; `trigger` is the server's, every other section is balance), 2 introduce rewards iron/food keys (v0.16.4), 3 introduce the City crimes' weights and the sections `city` and `bases` (v0.18.11 City v2 part 6), 4 introduce `trigger.cityAttacks...` and the section `attacks` (v0.18.11 City v2 part 7) | No. New keys only, defaults fill in. |
| `projecthero_city.json` | `city/CityConfig` | 3 | 1 introduce (v0.16.2 City part B: repair, cops, doctor, firefighter, bank, Daily Bulletin; `repair` and `bank` are the server's, `cops` / `doctor` / `firefighter` / `bulletin` are balance; `repairDelayTicks` is clamped to 100-72000 on load); 2 custom (v0.18.11 City v2: the old default wait of 12000 becomes 600, a `workersPerCity` the server changed moves to `builders`); 3 custom (v0.18.11: `bigCity.villagers` still at 250 becomes 500); `jobs` (players' shifts and prices by reputation) came in v0.18.11 with new keys only, so no step | No. New in v0.16.2 and versioned from the start. |
| `projecthero_quirk_dark_shadow.json` | `quirk/darkshadow/DarkShadowConfig` | 4 | 4 custom (v0.18.11: grab slam, nova, toss and rampage finisher still at a tier number go back), 3 the v0.17.7 hits, 2 the v0.17.1 revamp, 1 introduce (v0.16.7 Dark Shadow revamp: the old numbers were code constants with no file; `light`, `meter`, `berserk` and `moves` are all balance; loaded by `DarkShadowMod.initialize`) | No. New in v0.16.7 and versioned from the start. |
| `projecthero_black_flash.json` | `speedforce/BlackFlashConfig` | 1 | 1 introduce (v0.17.1 the Black Flash: `boss` -- 600 health, armour, speed, regeneration, the 5-minute no-target despawn, the 80% player damage cap, XP -- and `moves`, every move's damage plus the Time Remnant and Flash Time; both balance; loaded by `SpeedForceMod.initialize`) | No. New in v0.17.1 and versioned from the start. |
| `projecthero_ares_colossus.json` | `space/ares/AresConfig` | 1 | 1 introduce (v0.17.7 space phase 3: the Ares Colossus -- `stats` (2000 health, armour 14 / 4 with the core open, arena radius, reset time), `attacks` (slam, shockwave, beam, stomp, Raider waves) and `phases` (66% / 33% thresholds, core multiplier, frenzy) are all balance; loaded by `AresPhase3.initialize`) | No. New in v0.17.7 and versioned from the start. |
| `projecthero_eclipse_toad.json` | `space/eclipsetoad/EclipseToadConfig` | 1 | 1 introduce (v0.18.2 the Eclipse Toad: `stats` (2500 health, +35% per extra fighter, 66% / 33% phases, arena, reset time), `attacks` and `swallow` are all balance; loaded by `EclipseToads.initialize`) | No. New in v0.18.2 and versioned from the start. |
| `projecthero_sandworm.json` | `space/mars/worm/SandwormConfig` | 1 | 1 introduce (v0.18.2 the Sandworm: `stats` (1800 health, +35% per extra fighter, 60% / 25% phases, arena), `attacks` and `noise` are all balance; loaded by `MarsWorm.initialize`) | No. New in v0.18.2 and versioned from the start. |
| `projecthero_dampener.json` | `dampener/DampenerConfig` | 1 | 1 introduce (v0.18.11 Power Dampener and Power Cuffs: `machine`, `cuffs`, `arrests`, all balance; the server settings are game rules) | No. New in v0.18.11 and versioned from the start. |

The audit compared the `public ... = <default>` lines in `git log -p` of each config class against its migration
steps. The Oathbreaker has no config file: its numbers are code constants, so they can't go stale.

Every existing migration keeps its behaviour; the steps above are the same changes, now in one place. The
gametests are in `ConfigMigrationGameTests`, plus `DarkseidRaidGameTests`, `RaidRepeatGameTests` and
`HordeGameTests`. They write old files under `projecthero_gametest_*` names, so the live configs (and anything
left in `build/run/gameTest/config`) can't affect them.

## Adding a new config file

1. Add a `public Integer configVersion;` field. Keep it boxed and uninitialised, so a file that predates it reads as
   null and counts as version 0.
2. Give the class a no-arg constructor that builds today's defaults.
3. Add a `SPEC` with `balance(...)` and `introduce(1, ...)`, and make `load()` just `instance = SPEC.load();`.
4. Add the spec to `everyConfigIsVersionedAndStamped` in `ConfigMigrationGameTests`.
