# The Mars Rover and the Sandworm (v0.18.2)

Text for both is in `assets/projecthero_dunes/lang/en_us.json`. Icons, the Thumper, recipes, loot and advancements: `scratchpad/mars_v0182/items.js`.
Meshes: `rover.js` and `worm.js` next to it (drawn by `SpaceGearMesh`). All sounds are vanilla ones, pitched.

## The Rover (`space/mars/rover`)

- `RoverVehicle` is the drivable base (the Trials' war rovers extend it). Seat 0 steers: a player's own client drives it like a boat, a mob is
  steered on the server with `drive` / `driveTo`. It climbs 1.6 blocks, sticks to slopes going down, and the drawn body glides over the steps.
- `RoverData` (saved with the Overworld) is the truth, storage included; `MarsRoverEntity` is only its body. Every new body raises the record's
  epoch. A body with an old epoch removes itself, and a missing one comes back after 3 seconds, so a rover can't be lost or doubled.
- Falling out of the world puts it back on its last firm ground, crew and all. Logging out in a seat puts you back in it.
- `Rovers.release(player)` takes someone out for good (the kidnapping). The rover stays where it is.
- Wrecks: `RoverWrecks`, one per 640-block cell, placed when somebody first comes near (chunks from before the update too).
  v0.18.5: the wreck's record keeps its site (`Site`, `SitePos`). Once it is repaired and driven more than 64 blocks away, leaves Mars or is
  destroyed, the site waits one Minecraft day (`RoverData.rearm`, 24000 ticks) and then gets a new wreck, placed while its chunks are up but
  nobody is within 64 blocks of the spot. Rovers people have are never touched. Sites claimed before 0.18.5 are matched once
  (`SitesLinked`) to the unrepaired wreck within 64 blocks; a site with none starts its day then.
- Numbers: 15 blocks a second, 22 with boost; 27 slots; 2 seats; ramming does 3 + 9 x speed to mobs, nothing to players.

## The Sandworm (`space/mars/worm`)

- Every attack is a path for the head; the body follows that exact path (`SandwormSpine`, on both sides). A late viewer gets the path in a packet.
- `SandwormSpine` also says what is armour and what is a gap, for the model, the 24 hit-boxes and the hits. A swing or beam goes where the
  attacker looks, a projectile where it flies, and that line against the real tube decides: armour 0, gap x1, open mouth x1.5. Blasts and other
  area hits get through at x0.6, once per attack. Hits from outside the fight do a tenth.
- `WormHunt`: noise per player on deep dune sand (`MarsSurface.deepDunes` with sand on top). 35 and 70 warn, 100 brings the worm. About a
  minute of sprinting or 45 seconds of driving does it. Sneaking or standing still loses 4 a second. 8 quiet seconds while it approaches and it
  leaves. 10 minutes of peace after one, per player (v0.18.5: its fighters and anyone within 200 blocks when it ends; it was one server-wide
  clock before), and never a new worm while one is within 200 blocks; a Thumper ignores the peace.
- Attacks: Burst, Breach (leaps over you, jumpable shockwave), Lunge (then stuck 5.5 seconds), Spit, Sky (up to 45 blocks), Circle, and from phase 2
  the Whirlpool. It dives after losing 15% of its health in one surfacing.
- It never changes a block, except that it eats the Thumper. The ridge is the real ground drawn higher (`SandwormRenderer.ridge`).
- It is never saved. Rewards owed to dead or offline fighters, and who already has their blade: `WormData`.
- Ops: `/phsandworm summon | attack <name> | reset`. A summoned worm works on any ground.

Tests: `MarsRoverGameTests`, `SandwormGameTests`.
