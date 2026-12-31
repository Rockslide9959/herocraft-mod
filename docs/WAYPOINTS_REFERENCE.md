# Waypoints, markers and the City Map (v0.18.11)

Package `waypoint/` (server) and `client/waypoint/WaypointHud`. The Comma Menu's pages are `client/gui/WaypointsPage` and `CityMapPage`.

## The player's own waypoints
`WaypointMod` keeps `Waypoints` as an attachment on the player (saved, kept through death, synced to that player only).

| Kind | How it comes | How it goes |
|---|---|---|
| Own (at most 10) | "Drop here" or typed coordinates | Delete (click twice) |
| Spawn (`SpawnWaypoint`) | asked half a second after getting up from a bed that is the spawn point, or after setting an anchor; or "Add" on the page. Never by itself, never at the world spawn | Delete, or when that bed / anchor / spawn point is gone |
| Death | by itself; from the void or lava at the nearest sensible spot; only the newest | within 5 blocks, Delete, or 20 minutes of play |

The spawn question comes once per bed: not if there is a waypoint at it, or they said Not now or deleted it. With a waypoint at another bed it
asks to move it. No question within 5 s of being hit. In Battleworld (`ClosedWorld.HOME`) nothing changes. Players from before get the
automatic one removed when they join; if they had named it and it isn't at a set spawn point it becomes one of their own.

Each belongs to one dimension. The icon fades near the crosshair and close by.

## Markers the game shows (`SoftMarks`)
`SoftMarks.show(players, level, source, marks, step, ticks)` and `SoftMarks.done(source)`. Showing the same source again replaces it, and
nothing is sent if nothing changed. `SoftMark.at` is a spot, `on` follows an entity, `secret` sends only a circle that has the spot
somewhere in it (radar in the corner; the exact place never reaches the client). `beyond(n)` hides it nearer than n blocks,
`glow(n)` makes the entity glow for that player within n blocks.
Out of view: an arrow at the edge, for the four nearest at most. `step` is the small line on the left.

**Rule: whatever sends players somewhere marks it.** An `EventInstance` overrides `guide` (what), `guided` (who), `guideLevel` (where).

| What | Marked | Step line |
|---|---|---|
| City attack | safe, hostages, captors, bombs, always the villain | each step |
| Crimes (all eleven) | crooks; also victim, runner, fires, bombs, car, both gangs | each |
| Hidden base | address known: within 160 blocks; two clues: radar within 220; inside: boss and prisoners | yes |
| City jobs | the task's place or people; Paramedic: yellow glow within 30 blocks | (the job's own box) |
| Zombie Raid, Supervillain Raid, Horde, Syndicate Bust, Frost Giants, Ultron, Darkseid | the place from 48 blocks, the last four enemies, the boss; braziers, pylons, Mother Boxes | yes |
| Galactus | in orbit: converters; before: the Surfer | yes |
| Doomsday | Doomsday, the casket | against him |
| Sentinel Purge and any new event | the place, the last four enemies | - |
| Doom's clock, the Incursion, the Viltrumite invasion | their own arrow / radar, unchanged | their own |

Hostages in an attack can also be cut loose: hold use on each for 1.5 s (`CityAttack.untie`).

## City Map
`city/CityMapFeed` tells the client which City it is in, its names once, and what is going on while the page is open.
`CityMapFeed.stations(...)` is the hook for the train stations. A click sets one marker (gone within 5 blocks). Cities from before v0.18.11
have no plan, so there is no map of them and the page says so.

## Trying it
`scratchpad/v01811/bigcity/client.sh install`, then `run <log> 1 ways` (every screen), `spawnway` (the spawn question), `attack:<villain>:film`, `work:paramedic:2:film`.
