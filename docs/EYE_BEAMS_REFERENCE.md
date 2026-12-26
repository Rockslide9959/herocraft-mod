# Eye beams

User (v0.17.5): "change how heat vision in the mod looks, like laser vision in general, i want it to look better in third person and in
first person". User (v0.18.11): "make every laser vision look as good as the kryptonian laser vision please". Every beam that leaves
somebody's **eyes** (heroes, aliens, bosses, mobs) is drawn by `client/eyebeam/EyeBeamFx` as the **solid beam** first made for the
Kryptonian's Heat Vision, each in its own colour. Client only: no ray, damage, range or clash numbers. Clashing (start rule, lock, no
drain, Escape forfeit) is in `BEAM_CLASH_REFERENCE.md`.

## Who uses it

| Beam | Renderer (decides when it is live and where it ends) | Style |
|---|---|---|
| Kryptonian Heat Vision (+ server-sent `KIND_HEAT_VISION`) | `kryptonian/KryptonianBeamRenderer` | `HEAT`, the pattern: don't change its numbers |
| Laser Vision, all kinds (Maximum Output adds a third, wider beam between the two), the Laser Vision boss, untracked shooters, a Rogue's stolen eye beams (put on her own eyes) | `mutation/v0145/LaserBeamRenderer` | `LASER`, one-shots `LASER_SHOT` |
| Sentry Solar Gaze (keeps his golden ring at the hit). The Void has no eye beam | `sentry/SentryFxClient.gaze` | `SOLAR`, `SOLAR_HOT` once hot |
| Starfire Eye Beams | `starfire/StarfireBeamRenderer` | `STARFIRE` green |
| Vision Mind Stone Beam / Unleashed (one beam from the brow) | `vision/VisionBeamRenderer` | `MIND` gold |
| Adam Warlock Soul Gem Beam (brow) | `adamwarlock/AdamWarlockBeamRenderer` | `SOUL` green |
| Eye Guy: Eye Laser, Sweeping Laser, Laser Volley (six body eyes), Freeze / Fire Beam, Thermal Shock, Chest Eye Beam | `omnitrix/alien/eyeguy/EyeGuyFx` | `coloured(...)`, `ICE` (frost, no burn), `SOLAR_HOT` |
| Upgrade: Optic Beam, Charged Beam (keeps its rings and helix) | `omnitrix/alien/UpgradeFx` | `coloured(GREEN)` |
| Jetray Neuroshock Eyes | `omnitrix/alien/JetrayClient` | `coloured(GLOW)` |
| Doomsday heat vision | `doomsday/DoomsdayRenderer.heatBeam` | `DOOMSDAY` deep red |
| Darkseid Omega Beam Sweep, homing Omega Beams (a bent beam, `path`) | `darkseid/DarkseidRenderer`, `EnergyTrailRenderer` | `OMEGA` |
| Master Mold Purge Beam (the aiming line before it is unchanged) | `sentinel/SentinelRenderers` | `PURGE` magenta |
| Ares Colossus Crystal Beam | `space/mob/AresColossusRenderer` | `ARES` |
| Galactus's eye beams, Earth and orbit (`GalactusFx.eyeBeam` -> `LaserBeamPayload.KIND_COSMIC`; they were lines of dust) | `LaserBeamRenderer` | `COSMIC` violet |

**Not eye beams, left alone:** Doctor Doom (gauntlet, body), Doom's Armour (hand, sky), the Kree (chest, hammer), which use the older
layered look through `twinFrom`; Sentinel palm and chest shots, the Destroyer's furnace fire, Cyborg's arm, Upgrade's ally beam (chest), Ultron,
the Behemoth, zords, Iron Man, Atlantis's Sentry Eye trap block.

## How it works

- Renderers hand their beam in every frame, after their usual `BeamClashClient.hides(...)` / `hidesFrom(...)` check: `twin` (a player's two
  eyes), `brow`, `from` (any world points: a boss's eyes, a crystal, Eye Guy's body eyes; `screen` = where it enters the owner's own
  first-person view), `path` (a bent beam), `sent` (server-sent, by id). `EyeBeamFx.init()` is called **last** in
  `ProjectHeroModClient.onInitializeClient` so its `AFTER_ENTITIES` listener runs after all of them and draws everything in one pass.
- `EyeBeamFx.ray(...)` is the shared ray (block collider, then the first living non-armour-stand creature unless piercing) and
  returns the block face for the scorch; `faceAt` finds the face when only the end is known.
- A new eye beam: `Style.solid(colour, Look.light(colour, drip))` or `Look.of(...)` for its own scorch and sparks. `timed(ramp, fade)` for
  one-shots (1 / 3 ticks; a 5-tick swell would eat them).
- **Eyes**: `mixin/EyeBeamHeadCaptureMixin` stores each player model's head matrix just before `renderToBuffer`, so beams leave
  the drawn eyes (head pixels x +-1.5, y -3.5, z -4.4; brow y -6.2) in every pose. If the model was not drawn this frame a head-pivot
  estimate from the eye position and look is used. Glowing eyes on the face while it fires.
- **Across the beam**: a solid white centre, a thin bright edge (`Look.stops`), then a big soft glow (`GLOW_STOPS`). All alpha
  blended, so the centre stays white on snow, sky and at night. Every glow (`HALO_Q`) is drawn before every centre (`CORE_Q`),
  both after the water (`renderSolid`), which would wash a beam out; a beam reaching into water is drawn before it as well.
- **First person** (`fpSolid`): pinned to the screen through the projection (no wobble), in from past each side edge just below the
  crosshair (`SCREEN_SIDES`), or over the top edge for a brow beam (`SCREEN_TOP`), narrowing in a straight line to it. Never drawn wider than
  `FP_MAX_SIZE`.
- **Third person** (`tpSolid`): straight beams from the drawn eyes. Never thinner than about a pixel far away. Close to the
  camera a beam slims down and is eased off the camera's axis (`NEAR_CLEAR`), so from the front the beams flare out past both sides of the
  screen; a boss's wide beam is held to a share of the distance so it can't flood the view of whoever it hits.
  From straight behind, your head hides them and a halo of their colour shows round it.
- **Timing**: appears at full length, thin and faint, swells up over 5 ticks, holds dead steady (no flicker, no pulses), and
  fades in place over 5 ticks, glow first (gone at once if the shooter enters a clash). Server-sent beams glide between refreshes.
- **Hit**: a soft glow with a white-hot point, flames, white sparks, embers, bits of the block, and a glowing scorch that
  cools to black (decals: max 96, 4 s; bigger for giants' beams). At most one spray per spot per tick, 18 particles per tick across all beams.
- **Hands and head**: the resting first-person hand (or held item) lowers out of the way while a held beam fires
  (`ItemInHandRendererEyeBeamMixin`; Heat Vision's own is in `ItemInHandRendererKryptonianMixin`), and the head leans into it a touch
  (`EyeBeamFx.pose`).
- **Sound**: a start and a burning loop on every held one (Laser Vision and its boss had neither; Starfire's were barely audible).
- Static maps are client-only and cleared on disconnect.

Films: `docs/screenshots/v0.18.11/laser_visions/`. Harness: `scratchpad/LaserVisionsFilmHarness.v01811.java.txt` (how to run it is in its
header; `perf` measures frame time), film by `scratchpad/laser_visions_film_v01811.js`. Older shots: `docs/screenshots/v0175/eye_beams/`.

## v0.17.7 fixes

- **First person no longer wobbles** (user: "in first person when player is using laser vision the laser vision wobbles
  around, please fix that for all the laser visions"). The first-person start points used to be placed in the world 0.12
  blocks ahead of the camera, so view bobbing (a translation in the projection), the hurt tilt and FOV changes (sprinting,
  Speed, slowness, flying) dragged them across the screen. `Frame.onScreen` now unprojects a fixed screen position
  through this frame's projection x `positionMatrix`, so the beams stay put. The
  width flicker is off in first person (at ~24 Hz right in front of the eyes it read as shaking). Entity hits move with the
  target's drawn (interpolated) body. Before / after: `docs/screenshots/v0177/eye_beams_fp/`.
- **Damage is instant** (user: "you need to hold the laser vision on the enemy for like a second for it to deal damage ...
  it should do damage instantly"). Held eye beams hit on per-target clocks (`hero/power/EyeBeamHits`): the first tick a beam
  touches a creature it is hit, then every interval while it stays on it (same damage per second). Applies to Laser Vision's
  held beam (was the player's own `tickCount % 10`), Kryptonian Heat Vision, Sentry Solar Gaze, Starfire Eye Beams, Vision's
  Mind Stone Beam and Unleashed. Maximum Output and Sweeping Arc already hit every tick. Tests: `EyeBeamInstantV0177GameTests`.
