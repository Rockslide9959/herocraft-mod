# Iron Man Era III: the Sentry Age (v0.18.11)

Mk XI to Mk XV. Every one has Sentry Mode with its own job, and comes when you press C with no Stark Gear on.
Looks (user, 2026-12-25), all on the Mk VI's skin rig (`geo/mark_2`), one texture set each (`EraThree.Def.look`):

| Suit | Skin |
|---|---|
| Sentinel | PlanetMinecraft "Giant Man (Armored Avengers)", slim arms widened |
| Wraith | PlanetMinecraft "Iron Man - Stealth" |
| Starbound | the Mk VIII's skin: red to white / silver, bronze to orange, amber lights |
| Legion Command | PlanetMinecraft "Iron Man, Model 37" |

Remake after a change: `node scratchpad/v0177/make_im_suits.js --only <ids>`, then `make_im_battle_damage.js --only <ids>` and
`node scratchpad/v01811/era3_icons.js` (blueprints).

| Shown | Suit | Id |
|---|---|---|
| Mk XI | Sentinel | `mark_11` |
| Mk XII | Wraith | `mark_12` |
| Mk XIII | Starbound | `mark_14` |
| Mk XIV | Legion Command | `mark_15` |
| Mk XV | Hulkbuster V2 (`docs/HULKBUSTER_V2.md`) | `hulkbuster_2` |

Ids never change and are never reused. The Leviathan (`mark_13`) was removed before release (user, 2026-12-25). In an old test world its
pieces turn into what they were built from and its blueprint into a Blank Blueprint, in an inventory, on a Suit Platform or parked
(`RetiredLeviathanItem`).

Status: see "Build stages" at the end.

## What every Era III suit has

| Key | Move |
|---|---|
| R | Repulsor Blast, 0.5 s cooldown |
| Hold R | Charged Repulsor, both palms, 3 s cooldown |
| Shift+R | Barrage, 10 shots, 8 s cooldown |
| Z | Arm Rocket, 6 s cooldown |
| Shift+Z | Unibeam (held, heat vent) |
| V / Shift+hold V | Use weapon / weapon wheel |
| G, Shift+G, X, Shift+X, C | The suit's own moves (below) |
| Hold C | Reactor Overload: next hit x2, 60 energy, 20 s |
| Shift+hold C | Sentry Mode |

H stays the power selector. N is not used.

Shared numbers (damage; the Unibeam is per half second, the charged shot per arm):

| Suit | R | Hold R | Shift+R | Z | Unibeam | Shield |
|---|---|---|---|---|---|---|
| Mk VII (best now) | 17 | 19 x2 | 12 x10 | 20 | 17 | 120 |
| XI Sentinel | 18 | 20 x2 | 12 x10 | 22 | 18 | 180 |
| XII Wraith | 16 | 19 x2 | 10 x10 | 19 | 16 | 90 |
| XIII Starbound | 18 | 21 x2 | 12 x10 | 21 | 20 | 110 |
| XIV Legion Command | 20 | 22 x2 | 13 x10 | 23 | 20 | 150 |

Compared with: Mk VI to IX (R 13-17, rocket 17-20, Unibeam 13-17) and the Hulkbuster (palm 24, cannon 60, slam 34).
Era III sits about 10-15% above the Mk VII and stays under the Hulkbuster's single hits, which leaves room for Nanotech.

| Suit | Armour (H/C/L/B) | Tough | Resist | Integrity | Energy | Regen | Flight / sprint |
|---|---|---|---|---|---|---|---|
| Mk IX (now) | 4/9/7/4 | 4.5 | II | 1500 | 1700 | 2.5/s | 25 / 40 |
| XI | 5/9/8/4 | 5 | II | 2000 | 2200 | 3/s | 22 / 36 |
| XII | 4/9/7/4 | 4 | I | 1300 | 1900 | 3/s | 28 / 46 |
| XIII | 4/9/7/4 | 4.5 | I | 1600 | 2100 | 3/s | 30 / 52 |
| XIV | 5/9/8/5 | 5 | II | 1800 | 2400 | 3.5/s | 28 / 46 |

## Mk XI Sentinel

| Key | Move | Does | Dmg | Energy | CD |
|---|---|---|---|---|---|
| G | Bulwark Bash | Shield arm smash, reach 6, big shove, Slowness II 2 s | 26 | 30 | 3 s |
| Shift+G | Guardian's Challenge | Pulse, radius 10. Every enemy hit attacks YOU for 8 s and you take 30% less damage meanwhile | 16 | 25 | 16 s |
| X | Shield Charge | Ram 12 blocks behind the shield. Carries enemies along; a wall adds 12 | 22 | 45 | 6 s |
| Shift+X | Guardian Leap | Jet to the friend you look at (30 blocks), or where you look. Lands with a shockwave (radius 4). You and friends there get 4 bonus hearts for 8 s | 18 | 22 | 10 s |
| C | **Aegis Dome** (signature) | Dome, radius 7, 12 s, 400 HP. Stops enemy shots, pushes enemies out. Friends walk and shoot through | - | 220 | 45 s |
| Shift+C | Fortress Fall | A shield of light forms in the sky and slams down on the spot aimed at (32), radius 5. Slowness II 2 s. Breaks no blocks | 36 under it, 27 at the edge | 110 | 16 s |

| Wheel weapon | Does | Dmg | Energy | CD |
|---|---|---|---|---|
| Energy Shield | 180 HP bubble | - | 20 + 10/s + 0.5 per damage stopped | 12 s if broken |
| Barrier Wall | 7 x 4, 3 blocks ahead, 12 s, 260 HP. Stops enemy shots and enemies; friends shoot and walk through. Pushing wears it: 3/s an enemy, 20/s a boss | - | 120 | 18 s |
| Barrier Disc | Thrown, up to 6 enemies, bounces within 10, comes back | 14 | 60 | 8 s |
| Barrier Cage | One enemy (24 blocks), 5 s, 1.25 s for a boss. Its own blows hit the cage (150 HP) | - | 110 | 20 s |
| Guardian Link | Barrier on the friend you look at (30) or yourself, 100 HP, 10 s, one at a time | - | 90 | 20 s |

- Also on the wheel (10 in all): Wrist Lasers 8, Shoulder Rockets 10 x4, Shoulder Miniguns 3, Pressure Burst 16, Power Tap.
- Every barrier used without a break empties the 2,200 reactor in about a minute (a test holds that between 45 and 75 s).
- Passive, Guard Plating: hits from in front do 20% less.
- Weakness: thin back. Hits from behind do 20% more. Slowest flyer of the five.
- **Sentry job, guards the base:** Stay radius 24 (others 20). Repulsor 18 every 1.5 s, rockets 10 x4 every 5 s. Raises a dome
  (radius 6, 8 s, 250 HP, every 40 s, 8% charge) when you are within 10 blocks and under half health, or 3 enemies are within 10.

## Mk XII Wraith

| Key | Move | Does | Dmg | Energy | CD |
|---|---|---|---|---|---|
| G | Backstab Blink | Appear behind the target (12 blocks) and stab. x1.5 if it had not noticed you | 24 | 16 | 4 s |
| Shift+G | **Blackout** (signature) | EMP, radius 14. Mobs freeze 4 s (bosses slow 3 s), enemy Iron Man suits lose flight and moves 3 s | 20 | 50 | 40 s |
| X | Ghost Step | Dash 12 blocks through mobs. Leaves an image enemies attack for 3 s | - | 14 | 4 s |
| Shift+X | Full Cloak | Toggle. Suit and wearer vanish, silent flight, mobs forget you. Attacking breaks it for 3 s | - | 4/s | 3 s |
| C | Ghost Net | Marks up to 8 enemies within 40 through walls, 15 s. Marked take 15% more from you and your squad | - | 20 | 14 s |
| Shift+C | Thousand Cuts | Vanish, five cuts round up to 5 enemies within 10, end behind the last. Bosses too | 26 first cut, 6 each repeat | 40 | 13 s |

| Wheel weapon | Does | Dmg | Energy | CD |
|---|---|---|---|---|
| Smoke Veil | Radius 5, 8 s, aimed (16). Blinds and slows enemies in it; mobs lose you and friends inside unless within 2.5 | - | 20 | 16 s |
| Shock Darts | 5 seeking darts (28), each then shocks 3 times over 3 s and holds | 4 + 3 x 1.5 | 16 | 6 s |
| Decoy Drone | Projects a walking image 8 s, then blows, radius 4 | 22 | 22 | 16 s |

- Also on the wheel (10 in all): Blades, Wrist Lasers 7, Shoulder Rockets 9 x4, Pressure Burst 14, Tractor Beam, Power Tap, Energy Shield 90.
- Passive: first hit out of cloak x1.6 (Mk V is x2 of much smaller hits). No sculk, no footsteps, no jet sound.
- Weakness: lowest integrity; water or rain shows its outline while cloaked.
- **Sentry job, scouts:** invisible. Marks enemies within 48 through walls, only you and your squad see it. X cloaks / uncloaks it (user). Shoots (15, silent) only
  in Defense or when something hits you.

## Mk XIII Starbound

| Key | Move | Does | Dmg | Energy | CD |
|---|---|---|---|---|---|
| G | Star Cutter | Wide laser sweep, 14 blocks | 24 | 15 | 4 s |
| Shift+G | **Orbital Lance** (signature) | Beam from the sky where you aim, 6 s, follows your aim slowly, radius 3. Needs open sky. Breaks no blocks | 12 per 0.5 s | 70 | 60 s |
| X | Blink | Teleport up to 16 blocks where you look. 2 charges | - | 14 | 6 s each |
| Shift+X | Slingshot Point | Press to leave a point, press again within 30 s (100 blocks) to snap back | - | 20 | 15 s |
| C | Star Mark | Marks a target (64 blocks) 12 s. It takes 15% more from you, and your Starbound sentry fires at it | - | 12 | 6 s |
| Shift+C | Warp Punch | Portal at the fist, portal behind the enemy (40, in sight). Knocks them toward you, not bosses | 38 | 30 | 9 s |

| Wheel weapon | Does | Dmg | Energy | CD |
|---|---|---|---|---|
| Gravity Well | Aimed (28), pulls within 8 for 4 s, then collapses. Bosses are hurt, not pulled | 3 per 0.5 s, then 16 | 35 | 16 s |
| Solar Flare | Radius 9, fire 4 s, blind 3 s. x1.5 in daylight under open sky | 22 | 30 | 12 s |
| Meteor Shot | Grows over 30 blocks, radius 2.5 to 4.5, sets fire, breaks no blocks | 20 to 40 | 28 | 9 s |

- Also on the wheel (10 in all): Wrist Lasers 9, Shoulder Rockets 10 x4, Shoulder Miniguns 3.5, Pressure Burst 16, Tractor Beam, Power Tap, Energy Shield 110.
- Passive: safe in space, no height limit, energy regen x2 under open daylight sky.
- Weakness: under a roof no Orbital Lance, and its regen drops to half.
- **Sentry job, high watch:** hovers 16 blocks above its post (lower under a roof). Laser 22 every 2 s, range 48, at what you marked
  first, then what attacks you or comes near the post.

## Mk XIV Legion Command

| Key | Move | Does | Dmg | Energy | CD |
|---|---|---|---|---|---|
| G | Commander's Blow | Heavy punch, reach 6. Your suits out attack that target | 28 | 14 | 3 s |
| Shift+G | **Focus Fire** (signature; called House Party until 2026-12-27) | You and up to 3 suits fire at one spot, radius 5 | 30 + 15 per suit | 80 | 60 s |
| X | Vanguard Dash | 14-block dash that trails repulsor fire | 20 | 14 | 4 s |
| Shift+X | Trade Places | Swap with the suit you look at (or the nearest) within 64 | - | 20 | 8 s |
| C | Order | On an enemy: attack it. On the ground: go there and hold. On yourself (look up): regroup | - | 5 | 1 s |
| Shift+C | Twin Beam | A hologram steps out beside you, both fire for 2 s (40). Your beam can clash | 8 a beam per 0.5 s, 64 in all | 55 | 18 s |

| Wheel weapon | Does | Dmg | Energy | CD |
|---|---|---|---|---|
| Drone Swarm | 6 drones, 12 s, nearest enemy within 16, 4 shots a second | 3 a shot | 40 | 26 s |
| Airstrike | 14-block line (48 away), 8 blasts, at most 2 on one enemy. The nearest parked suit flies it (2% of its charge) and goes back to its spot; with none out, two drones | 16 a blast | 45 | 24 s |

- Also on the wheel (10 in all): Blades, Wrist Lasers 10, Shoulder Rockets 12 x4, Shoulder Miniguns 4, Pressure Burst 17, Tractor Beam, Power Tap, Energy Shield 150.
- Passive, Command Link: your commanded suits do 25% more damage and use half the energy within 48 blocks.
- Weakness: costs 2 energy/s per commanded suit. Weakest armour bonus of its class when alone (no passive).
- **Sentry job, field commander:** fights beside you (repulsor 20 every 1.5 s) and commands up to 3 parked suits within 48.
- **Which suits can join:** any Mk VI, VII, VIII, IX, XI, XII, XIII standing in Sentry Mode, powered, in a loaded chunk, yours.
  Nearest three. Never a second Legion. It never commands other players' suits. v0.18.11 (user): it also calls racked suits off your Suit Platforms, see "Mk XIV: suits off their Suit Platforms" in IRONMAN_REFERENCE.md.

## Sentry Mode rules (all five)

- Three modes as now (Sneak + right-click): Stay, Defense, Follow. Right-click walks you in.
- **Runs on its real reactor charge** (Era II sentries never run out). A second of Stay costs nothing, Follow 0.1%, Defense 0.15%.
  A shot costs 0.3%, a job move 5-8%. Quiet in Stay it refills 0.25% a second.
- **Empty:** goes dark and stops. It refills slowly and wakes at 10%.
- **Integrity 0:** shuts down where it stands. Never lost. Repair it on a Suit Platform.
- Never targets you, your squad, pets, villagers, golems or anyone who is not hostile. Breaks no blocks.

## The C call (no Stark Gear)

1. Iron Man selected, no suit on. **Tap C:** the Era III suit you last parked flies to you, lands in front, opens, and you step in.
2. **Hold C (0.5 s)** with two or more out: a list with distance and charge. Pick one.
3. Same dimension only. Within 48 blocks it flies straight over. Further, it takes off, travels, and drops in from the sky:
   2 s + 1 s per 80 blocks, at most 20 s.
4. Trip costs 3% charge + 1% per 40 blocks, at most 30%.
5. Refused, with a reason on screen: integrity 0, not enough charge, other dimension, you are in a suit, already on its way.
6. **Micro-Repeaters on:** C works as it does now, and Era III suits count too. Still worth owning: the suit builds on in twelve parts
   while you run, fall or fly, and it can come off a Suit Platform. The free call only works from Sentry Mode and you stand still to step in.
7. C belongs to the power you have selected, so other powers' C moves are untouched.
8. Mk VI to IX: **not changed**. With no Era III suit out, C still switches their mode when they are near. Open question for the user.

## Recipes and unlock order

- Unlock: after the Hulkbuster I, in order XI, XII, XIII, XIV (then XV, the Hulkbuster V2). Each needs the whole suit before it, like today.
- **Arc Reactor Mk3** (Fabricator): 1 Advanced Arc Reactor, 1 Netherite Ingot, 2 Titanium-Gold Plate, 1 Stark Circuit.
- **AI Core** (Fabricator): 1 Suit Computer, 1 Targeting Module, 1 Echo Shard, 2 Amethyst Shard.
- Every suit: helmet takes an AI Core, chest an Arc Reactor Mk3, plus a signature part in all four pieces:
  XI Hydraulic Frame, XII Stealth Coating, XIII Thermal Shielding.
- XIV: an AI Core in every piece, a Nether Star in the chest.

## Build stages

1. Shared base, C call, Sentry rules, Mk XI Sentinel.
2. Mk XII Wraith. 3. Mk XIII Starbound. 4. Mk XIV Legion Command. 5. Mk XV Hulkbuster V2 (its own session).
6. Real looks, one suit at a time.

Held back from public builds by `ReleaseGate.SENTRY_AGE`; on in any install with `projecthero-preview.txt`.

## Build notes

**Shared base + Mk XI (done).** Every suit's look, stats, sentry job and the Sentry Mode / C call numbers are in `ironman/suit/EraThree.java`; the shared kit's
numbers are its row in `ArmourySpec`; the Mk XI's own moves are in `EraThreeSentinel`. To give a suit its real design, change its `look` in `EraThree`: item ids, saved
suits and moves don't change.

- Melee 9. The dome takes hits aimed at friends inside it when the attacker is outside, and stops enemy projectiles at the shell. An enemy who is already inside
  can still hit until it is pushed out. Bosses are not pushed.
- Sentry rockets never touch blocks. The wearer's own Arm Rocket still does (like every other suit's).
- The Mk VI blueprint order continues: the Mk XI unlocks after the whole Hulkbuster.
- Held back with `ReleaseGate.SENTRY_AGE` (visible in dev and where `config/projecthero-preview.txt` exists).
- Film: `node scratchpad/v01811/era3_harness.js install`, then `run/era3.flag` = out dir + suit id. Encode with `scratchpad/v01811/era3_film.js`.
- Adding the next suit: a `Def` in `EraThree.SUITS`, an `ArmourySpec` row, a moves class with `EraThreeCommon.registerC`, its kit in `IronManComicKit`, its recipes, the
  mark in `scratchpad/im_era3/assets.js` and its text in `scratchpad/im_era3/lang.js`.

## Build notes: Mk XII to XIV (v0.18.11)

All four are in, with their own numbers, held back by `ReleaseGate.SENTRY_AGE`. Numbers are the constants at the top of each class.

- **C call without Stark Gear is Era III only** (user, 2026-12-25: "New suits only"). Mk VI to IX keep needing Micro-Repeaters.
- **Mk XII Wraith** (`EraThreeWraith`): a parked one is invisible; its owner and squad see a ghost of it. In Stay and Follow it only shoots what hit its owner.
- **Mk XII cloaks (user)**:
  - Hold H = Sentry Mode / Cloak (`IronManMk5CPicker`, lists of options; a third goes on top). Cloak is the Mk V's armour-only cloak
    (`EraOneMk5Cloak.SUITS`): same 20 damage, same 10 s, own cooldown per suit. It and Full Cloak end each other.
  - X with no suit on switches the standing one's cloak (`EraThreeWraith.sentryKey`, `IronManSentryEntity.toggleCloak`): within 128 blocks, or
    looked at within 16 when Power Armour, Symbiote, Falcon or Ant-Man has X. Sneak + X stays theirs. Uncloaked it still scouts.
  - Who stands behind it is hidden (`client/ironman/SuitShade`): living things up to 8 blocks behind are drawn after the entity pass with the
    suit's outline in the depth buffer, which is then taken out again (`shaders/core/suit_shade`). Name and shadow go once head and chest are covered.
    With an Iris shader pack, or no depth copy, a covered one is simply not drawn. A mob does not newly target a covered player
    (`EraThreeWraith.shaded`); bosses and mobs already on them do.
  - Hidden in either cloak: plates, glow, gauntlet, jets, boost rings, trails, arm blades. Tony's own chest reactor DOES show
    in the armour-only cloak, Mk V and Mk XII (user: "Yes, show it"; `EraOneMk5Cloak.ownReactorShows`); nothing shows in Full Cloak.
- **Mk XIII Starbound** (`EraThreeStarbound`, `OrbitalLanceEntity`): the only Mark that comes when called from another dimension (see IRONMAN_REFERENCE.md).
  It has no height limit and is hazard immune, like the Mk VIII. The lance stops at a roof's edge.
  The parked suit comes down while its owner stands within 4 blocks of its post, so it can be used. Unmarked enemies are shot within 24 blocks of the post.
- **Mk XIV Legion Command** (`EraThreeLegion`): the order lives on each suit (`IronManSentryEntity.command`), is never saved, and overrides its own mode.
  - Look up + C gathers the suits; a second time sends them back to their posts. Changing a suit's mode by hand also ends its order.
  - An ordered attack ends in a regroup. The ones Commander's Blow or a parked Legion start last 10 s at most, then the suit goes back to what it did.
  - A suit over 72 blocks from its commander drops out. A regrouping one catches up instead.
  - Focus Fire is one hit of 30 + 15 a suit, only for suits with a clear line. It gives no order.
  - Recipe: one AI Core a piece, one Nether Star in the chest.
- Recipes rise strictly in cost: cost tiers 8, 9, 10, 11, 12.

## Build notes: Sneak + C (v0.18.11)

One class each in `ironman/ability/era3/sneakc/` (numbers are the constants at the top), run by `EraThreeSneakC`, hooked up through `IronManSneakC`. Drawn by
`client/ironman/sneakc/EraThreeSneakVisuals` and `EraThreeSneakPose` (poses 460 to 466) from `EraThreeSneakFxPayload`.

- **Mk XV Hulkbuster V2, Grab and Hurl:** reach 6, grip 12, landing 40 (+14 on a wall), 26 to whoever they hit, 55 energy, 12 s. Bosses and anything wider than 2.6 or
  taller than 4.2 blocks are squeezed 3 x 22 instead. The wall cracks only with terrain damage and mobGriefing on.
- A move ends when the suit comes off or is disabled, on death, a change of world or a log-out.
- The hologram is light only: clients draw it, nothing can hit it.
