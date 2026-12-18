# Doctor Doom and the Doomsday Clock (v0.18.7)

> **v0.18.8 revamp:** the numbers, moves, HUD, strikes/Incursions, Doombot roles, per-phase looks and cutscenes changed. `docs/DOCTOR_DOOM_DESIGN.md` is the current spec; where this file disagrees (80% hit cap, 12000 HP, 60% early Doom, the move lists), the design doc wins.

User: "I want to add doctor doom to my mod... He should be the hardest boss in the mod. I want it to be inspired by his comic
powers and the mcu doomsday movie". Picks: a world event, started after **any 3 big bosses**, a fight that uses "tech, magic,
variants and allies and then the god... in phases", reward decided later (a trophy shard for now).

Sources: the comics (Victor von Doom: Latveria, armour plus sorcery, Doombots, time platform, time duplicates, stealing
power, God Emperor Doom of Battleworld after taking the Beyonders' power in *Secret Wars* 2015) and only the *premise* of
*Avengers: Doomsday* (a multiverse collapsing). Nothing from the film itself is presented as canon.

Skin: PlanetMinecraft "Doctor Doom | Avengers Doomsday" by **M_X**
(https://www.planetminecraft.com/skin/doctor-doom-avengers-doomsday-7075602/), 64x64 wide arms. The cape painted down the
back is removed and drawn as a real cloth cape instead. Local copy: `scratchpad/doctor_doom/pmc_doctor_doom_skin.png`.

The event is called **the Doomsday Clock** in the game, so it never mixes up with the Doomsday boss (`doomsday` package).

## 1. The trigger: big-boss victories (`event/boss/BigBossKills`)

- SavedData `projecthero_big_boss_kills` (overworld). Per player: the set of big-boss ids they helped beat, a total count
  and the game time of each id's last credit.
- `BigBossKills.record(ServerPlayer, String bossId)`: public, so other packages (Thragg) can call it. The same id for the
  same player within 60 s is ignored, so an entity death plus an event win never count twice.
- **Squad share**: `squadDistinct(player)` is the union of every squad member's ids.
- Credit comes from two places:
  - **Entity deaths** (`BigBossKills.HOOKED`, by entity id). Every non-spectator player within 128 blocks of the body is
    credited. Doom's multiverse **variants** never count.
  - **Event wins** that do not kill an entity: `GalactusEvent` (driven off), `DoomsdayEvent` (banished) and `DarkseidRaid`
    call `record` for their winners.

Counted big bosses (11 + Thragg, + Doom himself for replays):

| id | boss | credited by |
|---|---|---|
| `galactus` | Galactus | Galactus event win |
| `darkseid` | Darkseid | Apokolips Invasion win + his entity death |
| `doomsday` | Doomsday | Doomsday banished |
| `titan` | the Titan world boss | death |
| `oathbreaker` | the Oathbreaker | death |
| `ultron_prime` | Ultron Prime (the Uprising) | death |
| `ultron_omega` | Ultron Omega (the Contagion finale) | death |
| `ares_colossus` | the Ares Colossus | death |
| `rulk` | Rulk (the belt worm, `voidmaw`) | death |
| `king_laufey` | King Laufey (Frost Giant finale) | death |
| `abyssal_behemoth` | the Abyssal Behemoth | death |
| `thragg` | Thragg | the viltrumite session calls `record` |
| `doctor_doom` | Doctor Doom | death (finale) |

Not counted (mid-tier): Carnage, Kingpin, Black Flash, the Destroyer, hideout and vault bosses, the Frost Giant Warlord,
Galactus' herald, horde bosses, Eclipse Toad, sandworm.

**Starting**: when a player (or their squad) reaches **3 distinct** big bosses, the world schedules the event 1-2 Minecraft
days later (`DoomWorldState.pendingAt`). One event per world. **Replays**: after an event ends there is a cooldown (7 days
after a win, 12 after a loss); the next big-boss victory after the cooldown (still with 3+ counted) schedules another.

## 2. The Doomsday Clock event (`doctordoom/DoomClockEvent`, an `EventInstance`)

A world event: it runs wherever its players are, not in one arena. It keeps running while any eligible player is online
in the Overworld or the Throne World (`offsitePresent`).

| Stage | What happens |
|---|---|
| `OPENING` (60 s) | The sky cracks (`DoomSkyPayload` -> `DoomSkyClient`: jagged green-white rift lines across the sky, growing as the clock runs down). Doom speaks to every player (title + chat lines). |
| `CLOCK` | The **Doomsday Clock** boss bar counts down 6 Minecraft days (`DoomTuning.CLOCK_TICKS`). Rifts, anchors, the Embassy. |
| `FINALE` | At zero Doom comes through the **Great Rift** at full power. Arena radius 48 around it. |
| `THRONE` | The early fight in the Throne World (through the Time Platform). |

### Rifts and waves
- Every 4 minutes each eligible Overworld player (not in another event) may get a **rift** 18-30 blocks away. 3 s later it
  spits out a **Doombot strike team** (2 + day, max 6). From day 3 (clock under 50%) a rift may bring a **variant** instead.
  At most 30 event mobs at once.
- **Doombots** (`DoombotEntity`): player-model mobs in a painted Doombot skin (made from Doom's skin: no hood, steel plating,
  red eyes). They hover, fly to keep range and fire wrist blasters (5, telegraphed by a red glow). 40 HP, 8 armour.
- **Variants** (`DoomVariants`): warped copies of the mod's own bosses, using their real entity classes: Oathbreaker,
  Carnage, Abyssal Behemoth, Ares Colossus, King Laufey, Ultron Prime, the Destroyer. 35% health, a purple glow outline
  (scoreboard team colour; works on GeckoLib bodies too), "Variant ..." name, rift static. They **never die normally**: at 0
  HP they collapse back into their reality (discarded), so they drop nothing and never count as a big-boss kill.

### Rift Anchors (slow the clock)
- 3 anchors, opening at clock 85%, 65% and 45%, 120-220 blocks from a random fighter. Each is a crystal **core**
  (`DoomCoreEntity`, kind ANCHOR, 400 HP + 150 per fighter) on a small blackstone pylon built with `TempBlocks`, guarded by
  4 Doombots (topped up every 2 minutes).
- Destroying one slows the clock: the clock's step is `interval x rate`, `rate = max(0.25, 1 - 0.25 x destroyed)`.
  All three: the clock runs at a quarter speed.
- The first anchor tells the direction and rough distance of the Embassy; the second gives its exact coordinates.

### The Latverian Embassy and the Time Platform
- Appears at clock 70%, 300-500 blocks from the event centre: a small Latverian keep (TempBlocks), Doombot guards and a
  **Vault Lock** core. Break the lock and the vault's bars vanish.
- In the vault: Doom's **Time Platform** (a temp-block disc plus a vanilla `Interaction` entity). Right-click: a 5 s spool,
  then the user, their online squad and anyone within 12 blocks go to the **Throne World** (`projecthero:doom_throne`).
- There the **early Doom** waits: 60% health, and he **can't reach phase 5**: at 15% he is beaten ("a lesser Doom, torn
  from his hour") and the event is **won**. All fighters down there: everyone returns home, the clock keeps running and
  the platform is cold for a Minecraft day.

### Losing
At zero with nobody at the Great Rift for a Minecraft day, every finale fighter down at once, or 25 minutes of finale:
Doom leaves triumphant (taunt, title). **Consequence**: nothing in the world is touched; the event ends, every player hears
his decree, and the next Doomsday is 12 days away instead of 7. Doom never breaks a block on Earth.

## 3. The fight (`entity/DoctorDoomEntity`)

- **Health** `12000 x (1 + 0.5 per extra fighter)`. The mod's others: Doomsday 3000 a life (x3), Galactus 4000 (+1000
  behind pylons), Darkseid 3000, Thragg 3200 x (1 + 0.65 per extra). Early Doom: x0.6.
- **Per-hit cap**: every hit Doom (or his moves) lands on a player goes through `DoomCombat.hit`, capped at **80% of the
  victim's max health** before armour.
- **Target switching**: the shared `BossThreat` table (held during an attack).
- He **hovers** (noGravity) at 1.5 blocks over the ground, keeps 7-14 blocks from his target and teleports out of corners.
- One move at a time, each with a **telegraph** (pose + particles + sound), a breather of 1 s, cooldowns x0.8 in phase 4+.

| # | Phase | Health | Moves (telegraph -> effect) |
|---|---|---|---|
| 1 | Armour | 100-75% | **Force Field** (arms up 1 s -> green hex dome, 4% max HP, absorbs everything until broken; broken = 3 s stagger, +25% damage taken). **Gauntlet Beam** (gauntlet glows 1.5 s, aim line -> 2 s tracking beam, 7 / 4 ticks, `BeamClash.report`). **Missile Barrage** (red rings at 8 spots 1.5 s -> missiles, 14 each in 3). **Doombot Squad** (rift behind him 1 s -> 3 Doombots). **Electric Grab** (crackle + lunge 0.8 s -> holds and shocks 4x6; broken by 3% of his health in damage) |
| 2 | Sorcery | 75-55% | **Mystic Bolts** (runes 1 s -> 3 slow homing bolts, 10). **Binding** (rune circle under the target 1.5 s -> rooted until 8 swings or 4 s). **Summon Demons** (circle 1.2 s -> 3 Mystic Imps, vexes that fade in 30 s). **Time Clones** (time ripple 1.5 s -> 2 clones, he swaps places; clones die to one hit and flicker every 2 s, the real one never does) |
| 3 | Multiverse | 55-35% | On entry: 2 variant bosses through rifts as allies, each on a **rift tether** (a core over Doom, 250 HP). While a tether stands its variant has Resistance II, Strength II and Regeneration, and Doom takes half damage. Break a tether: the buffs end, the variant loses 25% of its health and Doom staggers. His moves: bolts, beam, missiles, binding |
| 4 | Fury | 35-15% | His **mask cracks** (texture). **Teleport Strike** (green ring at the target 1 s -> appears behind them, 18, twice). **Tech-Magic Combo** (beam + 4 bolts). **Power Steal** (chains glyph over the target 2 s -> their power is suppressed for 15 s (`PowerSuppression`) and he uses a themed version: strength = shockwave, lightning = strikes, speed = dashes, fire = flame cone, other = energy nova) |
| 5 | God Emperor | 15-0% | Finale only. Cutscene, then he pulls the fighters into the Throne World and **rewrites the arena**: the floor drops away to void islands, two **flipped-gravity** columns (Levitation) and two **null zones** (powers suppressed while inside). **"DOOM WILLS IT"** ultimates, each with a 2.5 s title + marker telegraph: **Kneel** (outside the 3 green safe circles: 30), **Starfall** (12 marked meteors, 16), **Unmake** (a marked cone, 26) |

- **Transitions**: a short cutscene per phase (`DoomCinematics`, 70 ticks, held body, camera on Doom) with a line in
  chat and as a subtitle. Doom is invulnerable and still through it.
- Falling off the islands: caught 30 blocks down, put back on an island, 6 damage. Nothing kills you for falling.
- **Arena rewrite safety** (`ThroneArena`): the arena is a fixed plan. The rewrite only removes plan blocks that are still
  exactly the plan's state; restoring only fills plan positions that are air or still the plan's state. A block a player
  placed is never broken. The arena is restored when the event ends and when the fight starts.

## 4. The Throne World (`projecthero:doom_throne`)

A void dimension (dark green-black sky, night). One arena at (0, 100, 0): a floating disc, radius 30, made of six wedges
from the mod's worlds (Overworld grass and stone bricks, the Moon, Mars, Viltrum, Apokolips blackstone and magma, the
Galactus orbit's obsidian and purpur; blocks looked up by id, vanilla fallbacks), Doom's throne dais in the middle-north,
green-lantern pillars on the rim. Players keep their return position (saved in the event) and go home when it ends.

## 5. Reward (for now)

**Shard of Doom's Mask**: a trophy item for every winner. Its tooltip says Doom's true reward is still being forged.
Reward ideas for later are in the v0.18.7 report.

## 6. Code map

- Server `com.projecthero.mod.doctordoom`: `DoctorDoom` (init, tick, command), `DoomTuning`, `DoomWorldState`,
  `DoomClockEvent`, `DoomCombat`, `DoomVariants`, `DoomStructures`, `TempBlocks`, `ThroneArena`, `ThroneWorld`,
  `DoomCinematics`, `DoomSkyPayload`, `DoomItems`, `DoomFx`; `entity.DoctorDoomEntity`, `DoombotEntity`, `DoomCoreEntity`,
  `DoomRiftEntity`, `DoomProjectileEntity`, `DoomEntityTypes`.
- `event/boss/BigBossKills`.
- Client `com.projecthero.mod.client.doctordoom`: `DoctorDoomClient`, `DoctorDoomRenderer`, `DoomCapeLayer`,
  `DoombotRenderer`, `DoomCoreRenderer`, `DoomRiftRenderer`, `DoomSkyClient`.
- Lang: `assets/projecthero_doom/lang/en_us.json` (own namespace file, so the big en_us.json never conflicts).
- Textures: `scratchpad/doctor_doom/make_doom_textures.js` -> `textures/entity/doctor_doom/`.
- Commands: `/projecthero raid start|end|advance|removetimer doom`.
- Gametests: `DoctorDoomGameTests`.
