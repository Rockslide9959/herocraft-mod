# Master Mold (v0.18.11 body)

The Sentinel Purge's last boss. Health, damage and attack choice are older than this body and were not changed by it.

## Where it comes from
- `scratchpad/master_mold_v01811/rig.js`: every box and bone. `gen.js`: geo, texture, glowmask (drops faces nobody can see, bakes soft shade). `clips.js`: animations. `core.js`: the core item's picture.
- Run `node scratchpad/master_mold_v01811/gen.js` after any change. Never edit the JSON by hand.
- `preview.js` draws the shipped files without starting the game: `node .../preview.js out.png 400 500 2 "stomp@20/1" "beam@40/3/30"` (clip@tick/phase/yaw).
- `gen_sentinel_v0151.js` still makes the Drone and item pictures; it leaves Master Mold's files alone.

## The body
- 11 blocks tall (2 blocks x `SCALE` 5.5). 17 heads: `head` (the main one) and `h1`-`h16`, each with an eye bone `e0`-`e16`.
- Chest: `jaw` swings down along the glowing grin (`grin0-2`), behind it the furnace `maw` and the half-built Sentinel `unit`.
- Right side: claw arm `r_arm` and smaller claw arms `c1`, `c2`, `a3_arm`. Left: `l_arm` with the torn cables.
- `a2_*`/`a3_*` bones are gone from phase 2/3, `b2_*`/`b3_*` (torn metal, sparks) show from phase 2/3.

## Clips and the fight code
Lengths and hit moments live in `MasterMoldEntity`; the clips must match them (a gametest checks the lengths).

| Clip | Ticks | Moment |
|---|---|---|
| walk | 48, loop | right foot lands at 0, left at 24 |
| stomp | 34 | foot lands at 20 |
| sweep | 30 | claws pass the front at 16 |
| beam | 80 | eyes gather to 30, fires 30-70 |
| deploy | 44 | launch at 24 |
| deploy_two (phase 3) | 56 | launches at 24 and 36 |
| roar (phase change) | 40 | parts break off at 16 |
| fall / land | loop / 30 | the arrival |
| death | 100 | heads go dark one by one (`headDarkAt`), the grin at 84 |

GeckoLib blends 4 ticks (`CLIP_BLEND`) into a move before the clip's clock starts, so the files of the moves begin 4 ticks in and are 4 ticks shorter than the table. Keys must stand in time order in the file (`"1.00"`, never `"1"`): GeckoLib plays them in file order.

## Drawn by code, not clips
`MasterMoldModel` turns the heads one by one, points them at the target for the beam, flickers eyes and grin, and hides phase parts. GeckoLib shares bones between entities, so each of these is **set** every frame, never added to.
`MasterMoldRenderer` draws the glow (only bones that have any), the light threads from the eyes, and the Purge Beam from `beamOrigin()`.
