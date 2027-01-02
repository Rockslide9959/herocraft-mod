# Mk XV Hulkbuster V2 (`hulkbuster_2`, v0.18.11, new body v0.18.12)

The last and biggest Sentry Age suit. It has its own id; `mark_8` (Hulkbuster I) is untouched. Held back by `ReleaseGate.SENTRY_AGE`.

**Approved by the user (2027-01-01): the new body (their own design: hard plates, a dome head, a slightly shorter torso), both suit-ups, and repairs by the
drone as before. Don't change the look, order or timing without asking.**

- The body is its own mesh, not a skin: 81 plates on 18 joints (wide shoulders, real knees, elbows and ankles). It is made in `scratchpad/v01812/hb2`.
- A player's model at scale 2 drives it: every pose made for a player moves it, each joint turning about the suit's own joint (`HulkbusterBody.joints`).
- About 3.55 blocks tall. The pilot keeps their own size and sits in the chest. No black under-suit.
- The old skin texture (`hulkbuster_2.png`) is only left for what asks for an armour texture by name; the suit itself never draws it.
- Unlocks after the whole Mk XIV. An AI Core in every piece, a Nether Star in the chest.

## Where things are

| File | What |
|---|---|
| `ironman/hulkbuster2/HulkbusterMesh` | The body: `assets/projecthero/hulkbuster_2/mesh.json`, its sheets `textures/armor/hulkbuster_2_body*.png` (clean, three stages of damage, wrecked; each with its lights). Made by `scratchpad/v01812/hb2/export.js` |
| `HulkbusterClip` | The two suit-ups, `ground.json` and `air.json`, from the same `export.js` |
| `client/ironman/hulkbuster2/HulkbusterBody` | Draws it on a wearer, a standing suit, the Workbench, a figure in a menu, in first person; the folding helmet; how a standing suit opens |
| `HulkbusterBuild`, `HulkbusterAssembly` | The synced running suit-up / suit-down; the server's side: room, facing, danger, hovering |
| `HulkbusterPlates`, `HulkbusterSwap` | Integrity per part, what a lost part costs, Veronica's spares |
| `HulkbusterCall` | What happens when a called suit arrives |
| `HulkbusterUplink` | Its Uplink: down from orbit, back up |
| `HulkbusterWall` | The parked suit's job |
| `ability/era1/EraThreeHulkbuster` | Its moves and its three own wheel weapons, numbers at the top |
| `client/ironman/hulkbuster2/*` | Drawing, sounds, camera, cracks, footsteps, move poses, first-person arms |

## Next to the other suits

| | Hulkbuster I | Mk XI Sentinel | Mk XIV Legion | **Mk XV Hulkbuster V2** |
|---|---|---|---|---|
| Integrity | 1500 | 2000 | 1800 | **2600**, but in six parts |
| Energy, regen a second | 1200, 2.5 | 2200, 3 | 2400, 3.5 | 2800, 3 |
| Armour, toughness | see `mark_8` | 26, 5 | 27, 5 | 30, 6 |
| Repulsor | 24 | 18 | 20 | 24 |
| Melee | 24 | 9 | 9 | 26 |
| Flight / sprint, blocks a second | 15 / 25 | 22 / 36 | 28 / 46 | 15 / 27 |

What it pays for that: the slowest flight of its age, too tall for doors and caves, ten seconds to put on, no way through a Gantry, and parts that
can be shot off.

## The wearer is never seen

Inside this suit the player's own body is not drawn at all (`HulkbusterPose.hideWearer`, user's rule 2026-12-25), only the head when the helmet is
folded open.

## A part is changed (quick Shift+V)

A repair pod with jointed arms does it; it hooks on to the suit and moves with it. Everything is baked by `scratchpad/v01812/hb2/repair.js`
(`node repair.js bake`; it plays the first body's pod, arms and beats from `v01811/hb2/repair.js` and `limb.js`, 1.2 times the size, with the new plates) into `assets/projecthero/hulkbuster_2/repair_*.json`,
read by `HulkbusterRepairClip` and drawn by `HulkbusterRepairView` (`HulkbusterRepairLayer` for everybody else, `HulkbusterSwapView.render` from inside).

| Part | What happens | Time |
|---|---|---|
| Chest | Stays on. Four wrecked plates unbolted, lifted off and dropped, machinery behind them, four new ones pressed home and welded, the reactor lights | 5.6 s |
| Helmet | Stays on. The same from behind and above, five plates, a dark inner helmet with two dim lights under them; the head is held straight | 5.6 s |
| Arm | Drops off a closed shoulder joint; the pod plugs in a whole new one, turns it home, bolts it, the fist turns once | 3.8 s |
| Leg | The same at the hip; the suit leans on the other leg until the new one stamps down | 3.8 s |

Nothing of the wearer is ever drawn. Dropped pieces lie where they fell until the change is over. First person: the pod at the bottom of the view,
a new arm coming in beside it, or the visor blinking for the helmet. A spare is used up only once the new part is on.

## Suit-up

**Two films (v0.18.12).** On firm ground the boots land behind the pilot, the legs and back follow, an arm out of the back lifts them in, the rest closes, and it
steps forward and stamps (`ground.json`). Everywhere else every part circles in round the pilot, back and rockets first, then legs, chest, arms and helmet
(`air.json`); they hover meanwhile. `HulkbusterBuild.air` says which; `build.clip()` plays it. The last moments ease into the worn suit's live joints.

10 seconds (200 ticks), 2.5 times as fast from the moment something attacks the wearer. The suit-down is the same film backwards, 1.5 times
as fast. All four pieces are worn from the first tick and stay worn until the last one of the suit-down, so a log-out, a death or a portal
half-way always leaves the armour in one place. It needs 1.2 x 3.65 blocks; where that isn't there, H says so. On a ledge or stairs it is
built hovering. Hold H 0.5 s is Sentry Mode; the suit-down film plays for its Uplink.

## Moves

| Key | Move | Damage | Energy | Cooldown |
|---|---|---|---|---|
| R / hold R / Shift+R | Repulsor / Charged / Barrage | 24 / 26 + 26 / 14 x10 | 14 / 9 a second / 30 | 0.7 / 4 / - |
| Z / Shift+Z | Arm Rocket / vented Unibeam | 28 / 22 every 0.5 s | 22 / 22 a second | 6 / vent |
| G | Piledriver, reach 6: pins and hammers | 12 x4, then 26 | 45 | 10 s |
| Shift+G | Wrecking Ball, reach 6: slammed twice, then thrown | 16, 16, 28 (9 splash) | 60 | 14 s |
| X | Freight Train, 20 blocks, carries whoever it hits | 24, a wall adds 20 | 50 | 9 s |
| Shift+X | Fault Line: stomp, then the ground splits 14 blocks | 20, then 30 | 55 | 12 s |
| C | **Broadside** (signature): feet bolted down, everything fires for 4 s | beam 11, palms 9, rockets 14 | 260 | 60 s |
| Shift+C | Grab and Hurl, reach 6 (`sneakc/Mk15HulkbusterHurl`); something too big to lift is squeezed three times instead | 12, then 40, a wall adds 14, 26 to whoever they hit; squeeze 22 x3 | 55 | 12 s |
| V | Jackhammer Arm, reach 5.5 | 7 every 0.2 s for 2 s | 26 | 8 s |
| V | Containment Cage, 26 blocks | 14, held | 40 | 20 s |
| V | Veronica Drop, 48 blocks, radius 5, 1.2 s warning | 42 in the middle, 25 round it | 60 | 26 s |

The rest of the ten on the wheel: Wrist Lasers, Shoulder Rockets, Shoulder Miniguns, Pressure Burst, Tractor Beam, Power Tap, Energy Shield 200.
Looking out level, the Cage and the Drop take the enemy nearest the crosshair: from eyes 3.2 blocks up a level look goes over everybody's head.

## Six parts

One integrity, 2600. For every 15% lost one of the six parts breaks, at random:

| Part | Broken |
|---|---|
| Head | No targeting, broken-up HUD, 15% less damage |
| Chest | Reactor leaks 2.5 a second, no Broadside |
| Each arm | 25% less damage; no Wrecking Ball with one, no Piledriver with none |
| Each leg | 30% slower walk, 40% slower flight, 10% less damage; no Freight Train or Fault Line with none |

The rules and the sealed pilot are shared with the Hulkbuster I: `IRONMAN_REFERENCE.md`, "one integrity, random parts, a sealed pilot" (also why
the health bar per part is gone again).
The suit never mends itself (as Hulkbuster I). A broken part stays on, wrecked, until the suit is repaired in full. **Quick Shift+V**: Veronica
flies in a new one (chest first, then arms, legs, head), and the suit has 10% integrity back, up to 55%. Three spares, a minute each.

The broken parts are kept on the chestplate (`HULKBUSTER_PIECES`), like the Hulkbuster I's.

## Sentry Mode: the wall

Same keys and three modes as the other Sentry Age suits. It stands at its real size. Enemies within 12 blocks (up to 12, not bosses) take nobody else as a
target and go for it. It takes half damage, stamps (14, radius 4.5) when three crowd it, every 6 s, and fires a Repulsor (24 every 2 s) within 20.
The pilot jumps down out of its chest, and hops back up into it.

## Calling it

A tap of H with no suit on, as for every Sentry Age suit, but it never flies itself: it fits through no door. After the usual travel time
`HulkbusterCall.arrive` takes the four pieces off the parked suit and puts them on the caller within one tick, and it is built round them where they
are, hovering if they fall or fly. No room: it is set down whole at the nearest firm, dry, open place within 24 blocks (or on the surface) with a column of
light only its owner sees and a line saying how far and which way. No such place: it stays where it was. Until it arrives it is an
ordinary parked suit, so a log-out, death or portal on the way just calls the trip off. Micro-Repeaters worn or not, Veronica brings it.

It is too big for the Gantry, which says so.

## Over another suit (user, 2026-12-26: "it should work the same as the hb 1 where u can wear another suit underneath")

The same `HulkbusterInnerSuit` as the Hulkbuster I (`outer(suitId)` = either of them). Whatever is worn, any Iron Man suit (Era I too, cloaked or
with its helmet back) or any other armour, is stashed whole with its integrity and energy before the four pieces go on: Uplink, H
(`HulkbusterCall`), stepping into the parked suit (`canWrap` / `equipOnto`), from the pack (`quickEquip`). It is back on in the tick the last V2 piece
comes off, by any route: Sentry Mode, orbit, wreck, a platform, a hand, a revoke (then into the pack). Death drops it or keeps it with
keepInventory; it is saved with the player. Defense never rescues somebody who has a suit on. Never one Hulkbuster inside the other.
The stash is synced, so the suit-up and suit-down show the pilot in what they wear (`HulkbusterBuildRenderer.innerSuit`).
The slots are sent only after the build has started (`stashUnseen`), or the wearer shows bare for a moment. An open helmet is shut on the way in,
also when the pieces are swapped by hand (`IronManHandEquip`): the open flag used to carry over and hide the V2 helmet.
Gametests: `IronManHulkbusterV2InnerSuitGameTests`. Films: `docs/screenshots/v0.18.11/hulkbuster_v2/over_*`.

## Its Uplink (user, 2026-12-25: "the hulkbuster 2 doesnt get a uplink button")

As the first Hulkbuster's (`HULKBUSTER_V0167.md`), with an Uplink of its own: `hulkbuster_2_uplink`, "Mk XV Hulkbuster V2 Uplink", icon from
`scratchpad/v01811/hb2/uplink_icon.js` (Veronica the satellite). A whole V2 on a Suit Platform shows the **Uplink** button, a lost one **Re-link**.

- `HulkbusterOrbit.Slot.suit` says which suit a slot is for (saved as `Suit`; missing = `mark_8`, so old worlds keep theirs). A key only opens a
  slot of its own kind. Someone may own both, or several: `keyless` / Re-link go through them one at a time and name the suit.
- **Right-click, suit in orbit**: the four pieces go from the slot onto the caller within one tick, then the approved suit-up runs
  (`HulkbusterAssembly.startUp`): on the ground, falling, flying, in any dimension. No energy cost.
- It stays in orbit, with a line saying why: no space 4 blocks high; the first
  Hulkbuster on; 0 integrity; another called suit on its way.
- **Right-click in the suit** (standing on the ground): the suit-down, and on its last tick the pieces go up as they are. Cut short by a log-out, a death or
  a teleport, the suit is simply still worn. Only the Uplink of the worn suit does it.
- **Right-click, suit parked in a loaded place or whole in the pack**: straight back up. Lent out, far away or scattered: a line says so.
- **In a platform** (right-click the pad, or shift-click): racked again, the Uplink used up, the slot closed.
- H never calls it from orbit, as for the first one; H still calls it out of Sentry Mode. Sneak + right-click does nothing special (the first one is set down
  standing where you look).
- Neither Hulkbuster goes on over the other.

## Testing

Run Gradle with `bash scratchpad/v01812/hb2/turn.sh <args>`: it waits for other sessions' builds and clients. Icons: `scratchpad/v01812/hb2/icons.js`.

`node scratchpad/v01811/hb2/harness.js install`, `run/hb2film.flag` (see the head of `scratchpad/Hb2FilmHarness.v01811.java.txt`), `runClient`, `... remove`.
Scenes: ground, air, water, low, tiny, stairs, rush, nether, kill, `moves/...`, `swap/<part>`, `parked`, `call/<blocks>[/fall|roof|again|die|nether]`.
`uplink/screen|ground|fall|nether|low|die|dieup|leave|leaveup`: the Uplink.
Gametests: `IronManHulkbusterV2GameTests`, `IronManHulkbusterV2UplinkGameTests`.
