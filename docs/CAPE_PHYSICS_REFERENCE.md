# Cape physics (v0.18.11)

Capes are simulated cloth. They hang, fold and breathe when the wearer stands still, but almost everything they do comes from
how the wearer moves: speed, turning, jumping, stopping, being hit. It is client only. Nothing is sent over the network, and no
gameplay reads it.

## Where things are

| File | What it does |
|---|---|
| `cloth/ClothSim` (main) | The solver. Plain Java, no game classes, so gametests and the offline viewer can run it |
| `cloth/ClothBody` (main) | The body the cloth slides over, for one frame: torso, legs, arms, and where the cape is pinned |
| `cloth/ClothSolid`, `cloth/ClothContact` (main) | The boxes cloth may never be inside of, and how a point gets out of one |
| `cloth/ClothFabric` (main) | One cloth's cut and behaviour (what each number does is in its javadoc) |
| `client/render/CapeFabrics` | **Every hero's fabric, in one place** |
| `client/render/CapeCloth` | One per render layer: reads the pose, blocks, water and wind, steps the solver once a frame, draws it |
| `client/render/FlowingCapeLayer` | The shared cape layer: who wears it, texture, `fabric`, `unfurl`, `billow`, backpack |
| `gametest/ClothCapeGameTests` | Teleports, spins, flips, size changes and any frame rate: finite, no rubber stretch, settles again; and never inside him, a block or somebody near |
| `scratchpad/capes/` | Offline viewer (`view.sh`), film harness (`harness.js`, `films.js`) |

## How it works

- **A grid of points** (11 across, 14 down), pinned along the collar with small pleats. Each step applies forces, moves the points,
  then restores the lengths between neighbours, limits each point's distance from its pin (so it cannot stretch like rubber) and
  pushes points out of the body and blocks. Velocity is whatever movement is left. This cannot blow up, however long the step.
- **The space** is turned like the world, moves with the collar and is measured in the wearer's own model blocks. Travel therefore
  never stretches the cloth. It reaches it only as **wind** (speed, levelling off at 30 blocks a second) and as a **push** when the
  speed changes (limited, so stopping from a boost throws the cape forward without flipping it over his head).
- **Turning** reaches it through the pins: they swing round and the hem follows late. Part of a very fast turn carries the whole cloth.
- **It reads the drawn pose**, not game state: the posed torso, legs and arms, and the model's place out of the pose stack. Flight
  leans, flips, move clips, crouching and size changes need no code of their own.
- **It runs on frames, not ticks**, so it is smooth at any frame rate. Its clock is the wearer's age plus the partial tick, so it
  stops when paused and slows with Time Slow.
- **Idle**: wandering noise, never a loop, plus a little weather wind (more in rain and thunder, less under a roof).
- **Water** makes it slow and nearly weightless.
- **On screens** (inventory, Guidebook) the wearer has a second, calm cloth in still air.

## It never goes through anything

The user's rule: a cape folds, wraps or gets squashed, but is never inside a body, a block or anything else.

**What is solid** (`ClothSolid`: turned boxes): his torso, head, arms and legs as posed for this frame and as thick as what he wears;
a backpack; a bar for whatever is in each hand; blocks, from their real collision shapes (so stairs, slabs, fences and open doors
count as they are); and the nearest five players, mobs, boats, carts or mounts, as one simple box each.

**How it is kept out**, in order:

1. Each step, a point that crossed a box since the step before goes back to the face it came in by, with the box's own movement counted.
   So fast flight and quick arm swings cannot tunnel, and nothing hops to the wrong side of an arm.
2. A point that is inside for another reason (teleport, closing door, unfurling) takes the nearest way out that is free. On his own
   body it prefers "behind him"; on a wall it prefers the side the collar is on.
3. The middles and sides of the squares are tested too. Points that ended up on two sides of something are brought back together.
4. The **drawn** sheet is a second, twice as fine one, made from the cloth every frame and tested against the pose being drawn. It keeps
   half a square's width away from everything, so no edge or corner fits between two of its points.
5. He wins over a wall and both win over the cloth's length. With no room at all, the cloth lies flat on him.
6. Points that are not neighbours keep a little apart, so folds do not pass through each other.

**What cannot be promised**

- Where he is inside something himself (an arm swings into a wall he stands against, two players overlap) there is no free place. The
  cloth stays flat on him there. A square that still finds no room is not drawn for that frame (`hidden`). The gametests cap this at 4%
  of rough random frames in the open and 2% in tight spots; in the open it is a few small squares under his chin when he looks steeply up.
- Folds touching each other are kept apart point by point, not face by face. A hard enough crumple can still cross itself.
- A zombie's hands right against his back leave no room between them: the cloth lies flat on him and the fingertips go into it.
- Others are simple boxes: a horse's neck, wings, tails and odd mobs' limbs can still touch a cape.
- The strip that ties the cape round his neck sits under his chin, against the head on purpose.
- Moon Knight's open glide wing is his exact wing between wrists and ankles, not cloth: it is not pushed out of blocks.
- Beyond 44 blocks, blocks and others are not tested.

## Cost and detail

Only wearers being drawn are simulated. The grid is 11x14 up to 20 blocks away, 7x9 up to 44 and 5x7 beyond that (distances scale
with the wearer). Blocks, others, water and shelter count on the nearest two. Arrays are reused; nothing
is allocated per frame. A cloth not drawn for 5 seconds is dropped, and all are dropped on disconnect. They hold numbers only, never
a world or an entity.

| Render thread, per frame | Per cape | In all |
|---|---|---|
| One cape close up (in game, dev client) | 0.6 ms | 0.6 ms |
| 38 capes in view (in game) | 0.2 ms on average | 7.7 ms |
| The same crowd before the detail limit and the cheaper checks | 0.7 ms | 26 ms |
| Solver alone at 60 fps, 11x14 / 7x9 / 5x7 (plain Java) | 0.33 / 0.12 / 0.07 ms | |
| Solver alone with 30 blocks round it | 0.45 / 0.18 / 0.11 ms | |
| Solver alone before "never through anything" | 0.11 / 0.045 ms | |

However near they are, only the 4 nearest capes get the finest grid and the next 10 the middle one (`CapeCloth.MOST`).

## Adding a cape

1. Paint the texture: left half the outside, right half the lining, top edge the collar. See-through pixels are cut out (Gyro's tails).
2. Add a fabric to `CapeFabrics`, starting from `MEDIUM`: `cut` (length, width, flare), `weight` (gravity, drag, skin, lift), `life`
   (flutter at speed, breeze standing) and `hand` (bend, viscosity, damping, inertia).
3. For a player, extend `FlowingCapeLayer`: `wearsCape`, `texture`, `fabric`, and `unfurl` / `billow` if needed. Register it with
   `FlowingCapeLayer.register`.
4. For a mob, keep a `CapeCloth` in its render layer: `cloth.look.reset()`, set what you need, then `cloth.render(...)` with the pose
   stack exactly as the layer got it.

`CapeCloth.Look` options: `shown` (unrolling), `back` / `pinY` / `pinZ` (where it hangs), `bag`, `collar`, `billow` (a wind from
nowhere), `uv` (faces inside an atlas), `shape` + `shaped` (pull it into another shape), `here` (giant copies), `colour`, `overlay`.
`cloth.again(...)` draws the same cape once more, for a glow.

Heavier cloth: more gravity, less drag, more bend, less damping (it swings longer). Lighter: the reverse, with more breeze.

## Who uses it

| Cape | Notes |
|---|---|
| Superman, Thor, Sentry, the Void, Vision, Doctor Fate, Raven, Black Panther, Adam Warlock | `FlowingCapeLayer`, one fabric each |
| Shazam | The same, cut short to the belt. It used to need `followBody` for his move clips; the cloth reads the posed torso itself |
| Moon Knight | Cloth while it hangs. Cape Block gathers it behind him, then swings the sides round him under his raised arms. The glide keeps the exact wing between wrists and ankles; opening and closing are moulded from and to the cloth |
| Doctor Doom | Cloth, billowing during his big moves. Still held back by `ReleaseGate` |
| Gyro (player and NPC) | Cloth with the two tails cut out of `gyro_cape_cloth.png`, made by `scratchpad/capes/gyro_cloth.js` |
| Mephisto | The cloak is cloth; mantle, collar and wings are still boxes |
| Doctor Fate's giant Avatar | The caster's cloth again at giant size |

Left as they are:

| Cape | Why |
|---|---|
| Mk V cloak | A stealth shimmer over the armour, not a cape |
| Arthur's waist cloth, Gambit's coat skirt | They have their own cloth, fitted to the hips and legs |
| Viltrumite bosses | The cape is a bone of a GeckoLib model with its own art and poses |
| Mars fighters | Short stiff cloaks and half capes painted into the fighters' model boxes, worn by crowds of mobs |

## Filming it

`node scratchpad/capes/harness.js install`, write `run/capefilm.flag` (output folder, then a regex of clips), run
`node scratchpad/low_graphics_options.js run/options.txt` and `./gradlew runClient`, then `harness.js remove` and
`node scratchpad/capes/films.js <output folder> <destination>`. **Never commit with the harness installed.**
