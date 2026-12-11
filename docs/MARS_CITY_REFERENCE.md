# Martian cities (v0.18.2)

Package `space/mars/city`, client `client/space/mars/city`. Players read about them in the Guidebook's Space chapter.

## Where
- Mars is 576 high: Y -256 to 320. The planet's terrain and caves stay above Y -64 (`MarsDeep.TOP`); below it is rock with the cities in it.
- One city per 1400 x 1400 cell, its centre moved up to 300 each way (`MarsCities.centre`). Neighbouring cells never share a style.
- Everything is pure maths of the terrain seed. `MarsCities.plan` makes a `CityPlan` once (about 0.15 to 0.3 s) and keeps the last 16; each chunk then draws its own piece (`CityPainter`, under 1 ms on average).
- Chunks saved before v0.18.2 get their deep when first loaded (`MarsDeep.upgrade`), but not the wells and tunnels above Y -64.

## A city
- Cavern about 470 across, roof near Y -76, floor near Y -226. Three cliff tiers with ledge streets round it.
- Styles: `BOWL` (terraces to a great arena), `RIFT` (lava river, bridges), `SPIRE` (lake and tower).
- `CityLayout` places landmarks (`CityLandmarks`, `CityStatues`), farms, cliff homes, houses (`CityHomes`), lamps, the roof's towers and the people.
- Ways in (`CityWays`): tomb on the surface, well, hall, Great Seal; the Underway tunnels and vaults at Y -45. Three gates, two in a `RIFT` city.
- v0.18.5: every city chest (`Canvas.loot`: `chests/mars_city_home`, `_smithy`, `_temple`, `chests/mars_vault`) and the surface finds' chests
  (`MarsFinds.LOOT`, `chests/space/mars_*`) roll once per squad (`space/loot/SquadLoot`, see `SPACE_REFERENCE.md`).
- Under each of the surface's plateaus (`MarsMap.city`) lies a city (`MarsCities.plateau`). Its wells start inside the rock, and a passage runs out to the
  plateau's gate, over the caved-in hall `MarsFinds` draws. A plateau gate with no city gate below keeps the cave-in. Tombs keep off `MarsMap.noShaft`;
  about 97% of cities have a way in from the surface.

## Zones
- Forbidden: the cavern and 3 blocks of its rock, the gate passage behind the Seal, the Underway and its vaults, and (v0.18.2) every well
  below Y -40 (`CityWays.TAKEN_BELOW`). Nothing above Y -36.
- Warning: the wells above that, and the halls.
- v0.18.2: the grand way's tomb door (and, under a plateau, its gate in the plateau's side) stands open, with no seal.
- While the kidnapping is off (`MarsTrialsMod.kidnapping`: switch, gamerule, Peaceful), guards throw strangers out after 12 s instead. `CityLife.throwOutStrangers = false` turns that off.

## People
- The arenas' crowds (about 2,600 in a BOWL city) are drawn by `CityCrowdRenderer` from buffers on the graphics card; only the watchers beside the stairs are entities.
- `MartianEntity` is never saved. `CityLife` brings out up to 140 residents (the nearest 100 of the streets first) within 72 blocks of a player and puts them away past 100.
- Free players (`MarsFreedom`) and creative players are welcome. Trades: `MartianTrades`, Ares Crystals, 10 min restock, 10% off per extra win up to 30%.
- Hitting a Martian: wanted for 1 min, a killing adds 4, at most 10. Guards never kill; the loser wakes on the surface.

## Assets
`scratchpad/v0182/mars_city_assets.js`, `mars_city_skins.js`, `mars_city_lang.js`. Headless preview: `scratchpad/MarsCityPreviewHarness.v0182.java.txt` (a gametest; set `CITY_OUT`).
