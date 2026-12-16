# Guards, roles and keycards (v0.18.7) — reference

**The v0.17.7 alarm & stealth system was removed in v0.18.7** (the user: it went off instantly and players
could do nothing about it). No zones, no Calm/Suspicious/Alert, no waves, no sirens, no vision meters,
no Runner, no Ghost bonus. Guards are ordinary hostile mobs that are placed by the builders.

Code: `com.projecthero.mod.alarm` (package name kept) + `.block`, `.network`; client `client.alarm`.
Tests: `GuardRoleGameTests` (+ checks in `VillainHideoutGameTests`, `VaultSitesGameTests`, `VaultDungeonGameTests`,
`SkyFortressGameTests`, `AncientTempleGameTests`).

## What is left

| Piece | Notes |
|---|---|
| `GuardRole` | CAPTAIN, MEDIC, SHIELD, SNIPER (RUNNER removed; old `projecthero.alarm.role.runner` lang kept so old name tags render) |
| `AlarmRoles` | ticked from END_WORLD_TICK for guards within 48 blocks of a player: Medic heals every 40 t, Sniper aims (red laser via `SniperLaserPayload`) then fires; Shield blocks 70% frontal; Captain +20% damage aura (8 blocks). Static `AIM`/`LASERED` hold UUIDs only and are cleared by `ServerStateReset` |
| `GuardedPlaces` | registry of places (`id`, colour, name) + the structures that belong to them. Replaces AlarmProfile(s) |
| `AlarmKeycards` | the Captain's death drops a card for the place he stood in. The card stores the place id + the structure's bounding box (`structureManager().getStructureAt`); fallback ±64 horizontal / ±48 vertical around his death spot. Legacy v0.17.7 cards (ZoneId + X/Z) open doors within 64 blocks of X/Z. A blank card opens any door |
| `BlastDoorBlock` | unlocked doors open with a right-click; locked ones need the place's card (`openAll` slides the whole door) |

## Old worlds

All old block ids stay registered so worlds load:

- Alarm Panel → dead console (smoke/sparks, no use), Security Camera → static prop, Laser Tripwire → off emitter,
  Alarm Lamp → a plain lamp lit by redstone, Reinforcement Spawn Point → random-ticks itself to air.
- The zone file `data/projecthero_alarm_zones.dat` is deleted on world load (`AlarmMod.deleteOldZones`).
- These items are hidden from JEI and the creative tab.

## Hazards that replaced alarm sensors

- The Vault: `VaultAlarmBlock` is now a laser **trap** (tripwire → 6 lightning damage + Slowness II along a 4-block beam).
  Maximum Security's beam corridor and laser grid are magma floor with one safe tile per row.
- Ancient Temple: Ward Plates burn (4 magic + Slowness II, sneaking is safe); Ward Gongs are decoration.
- Old-world Site Ward Stones only chime. Hideout alarm blocks only make noise (the Gravebound headstone still curses).
- Oathbreaker ballistae fire while a living guard stands within 8 blocks.

Builders placed a guard at every other old spawn point so wave-dependent places still have bodies.
