# Beam clash reference (v0.17.3, reworked v0.17.5, push retuned v0.18.3)

Code: `beamclash/BeamClash` (server), `beamclash/network/BeamClash{,Mash,Forfeit}Payload`, `client/beamclash/BeamClashClient`,
mixins `mixin/BeamClashFireMixin` (main), `client/mixin/BeamClashInputMixin`, `BeamClashKeyMixin`, `BeamClashParticleMixin`.
Tests: `BeamClashGameTests` (+ `SaiyanKitGameTests.kamehamehaJoinsABeamClash`).

## The convention for every beam

- Call `BeamClash.report(owner, from, dir, range, power, rgb)` **every live tick** (not just damage ticks). `range` is how far the
  beam can reach, not where it stops on a creature.
- While `BeamClash.locked(owner)` the beam's own tick keeps reporting but **skips its drain, damage, fire, knockback, effects,
  block ignition and its duration count** (an age counter isn't advanced; a game-time start is moved forward a tick). Usually an
  early `return` right after the report. Release handlers may still end the beam; the clash doesn't care.
- The renderer hides the beam while `BeamClashClient.hides(owner)` (or `hidesFrom(start)` for an ownerless beam): the clash draws both.
- Mob / boss beams only need the report: a locked mob is stood still and anything it deals is blocked.

## Start rule (v0.17.5, forgiving)

All of:
- at least one side is a player, the two may harm each other (`HeroTargets.canHarm` for player sides), same level, neither already
  clashing, the pair isn't on its 3 s cooldown;
- the beams point **at least 120 degrees apart** (`FACING`, dot <= -0.5);
- the shooters are **1.5 .. (rangeA + rangeB + 3) blocks** apart (`REACH_MARGIN`), so short beams count;
- **either** the two beam segments pass within **2 blocks** (`TOUCH`) of each other, **or** each beam is aimed within **25 degrees**
  (`AIM_CONE_DEG`) of the other shooter's body centre;
- clear line (blocks) from each start to the struggle point.

The point forms on the line between the two starts, halfway (even terms however sloppy the aim), or where the shorter beam
ends, clamped to 10..90 %. (v0.17.3 needed 1.6 blocks and 110 degrees, measured between the beams only, and dropped
the clash the moment a beam stopped reporting or turned 45 degrees off the point, which is why short beams and eye beams rarely held.)

## Locked in

- The clash has its own lifetime: reports only refresh where each beam starts, its power and colour. A beam that stops (short
  Kamehameha, key released, drained) is held where it was; the clash keeps drawing it.
- Ends only by: the point reaching a side (balance +-1), a **forfeit**, a side dying / leaving / being dragged 8+ blocks further
  apart than at the start (no outcome), or **20 s** (`MAX_TICKS` 400): whoever is ahead wins; a dead heat throws both back, no damage.
- Server, each tick: players get Slowness X (rooted) and are snapped back to their hotbar slot; mobs have navigation stopped and no
  horizontal motion; both are extinguished.
- Client (`BeamClashKeyMixin`): every key reads up and its presses are dropped except attack, chat, command, player list, screenshot,
  fullscreen, perspective and smooth camera. Right click does nothing. The local player hangs in place (no gravity, zero motion),
  look stays free.
- **No damage meanwhile** (`blocksDamage`, Fabric ALLOW_DAMAGE): anything whose attacker or direct entity is a locked shooter is
  blocked (both beams, any leftover hits, other attacks), and a locked shooter takes no burning. `BeamClashFireMixin` stops a locked
  shooter being set alight at all. Third parties can still hit a locked shooter.

## Push and outcome

- Players mash **left click** (`BeamClashMashPayload`): each click moves the point `clickPush` = 0.028 x sqrt(power) x comeback,
  at most 20 a second (token bucket, burst of 5).
- **Comeback**: once the point is more than 40 % of the way toward a side (`COMEBACK_FROM`), that side's clicks scale up linearly to
  +40 % at its end (`COMEBACK_MAX`). Clicks only, so in PvP both players get it the same way; mobs never do.
- Mobs push `mobPush` = 0.028 x sqrt(power) x cps / 20 a tick, where cps is **6** for an ordinary mob (`MOB_CPS`) and **8.5** for a
  boss (`BOSS_CPS`; max health 300+ or `TitanCombat.isBoss`). The push ramps up linearly over the first 20 ticks (`MOB_RAMP`).
- The stronger beam leans 0.0005 x (power difference) a tick (`LEAN`, symmetric, small).
- So the clicks a second that hold even = mob cps x sqrt(mob power / your power). `BeamClash.simulate` runs the same maths for tests.

### v0.18.3: why mobs always won (before)

- Mob push was a flat 0.012 x power **a tick** (0.24 x power a second) against 0.03 x power **a click**, plus a 0.0015 x
  power-difference lean. Clicks to hold even = 9 x mobPower / playerPower - 1: 8 for even beams, 10.1 for Kryptonian Heat Vision
  (1.3) vs Doomsday (1.6), 13.4 for Heat Vision (1.0) vs a charged Laser Vision boss (1.6), 19.3 for Freeze Beam (0.8) vs the Ares
  Colossus (1.8). Ordinary mobs and bosses pushed the same, and power counted linearly twice (push and lean).
- The mob pushed at full strength from the first tick, so an idle player was blown back in 2.3-4 s, often before they had started.
- Clicks went through vanilla `startAttack`, which `handleKeybinds` never calls while an item is in use (it drains the attack
  clicks instead), so some beams could lose every click. Now the client drains `keyAttack` clicks itself each tick while locked
  and sends one mash each; the `startAttack` hook stays as a fallback.

### Hold-even and result table (`simulate`, 20 s, no comeback in "hold")

| Matchup | Hold even | 5 cps | 9 cps | 12 cps |
|---|---|---|---|---|
| Even beam vs ordinary mob | 6 | loses on time | wins (~11 s) | wins (~5.5 s) |
| Even beam vs boss | 8.5 | blown back (~14 s) | ahead at time, wins | wins (~9 s) |
| 1.0 vs 1.6 boss beam | 10.8 | blown back | behind, loses | ahead at time, wins |
| Kryptonian 1.3 vs Doomsday 1.6 | 9.4 | blown back | close, loses | wins (~11 s) |
| Freeze 0.8 vs Ares 1.8 | 12.8 | blown back | blown back | loses on time (14 wins) |
| Idle | - | ordinary mob ~6.4 s, boss ~4.7 s | | |
- Win: the loser takes **14 + 10 x winner power** (bosses capped at 8 % max health) and is thrown back 1.4 blocks/tick + 0.5 up.
  The outcome is dealt after the clash is marked over, so it gets past `blocksDamage`.

## Escape = forfeit

- `Minecraft.pauseGame` during a clash (Escape, or anything else that would open the pause menu, focus loss included) sends
  `BeamClashForfeitPayload` and **does not open the menu**. One send per clash; the next Escape after the clash pauses normally.
- Server `forfeit`: the other side wins, the quitter is shoved 0.7 + 0.3 up, **no damage**, both released, pair cooldown.

## HUD

Top middle (`max(40, height/7)`): "BEAM CLASH" + seconds left, "You" vs the other's name in their beam colours (lifted toward white),
a 182 x 7 tug bar (your colour from the left, white marker), "Mash <attack key> to push!" (pulsing) and "Esc to forfeit", both
wrapped to 220 px. v0.18.3: the marker flares wider in your colour for 2 ticks on each click; 1-3 chevrons beside it point the way
it is moving (smoothed drift, > in your colour when gaining, < in theirs when losing); a line under the mash text reads
"Gaining! / Holding: / Losing ground: N clicks a second" in green / white / red (clicks counted over the last second); and
"Comeback! Your clicks hit harder this close." shows once the point is past the comeback line on your side. The result goes on the action bar (won / lost / you forfeited / they gave up / draw).
`BeamClashPayload` (every tick, to players within 128 blocks and always to both shooters) carries ticks left, the winner id and the
forfeit flag on the last packet.

## Numbers in one place

| Constant | Value |
|---|---|
| FACING | dot <= -0.5 (120 deg) |
| TOUCH | 2.0 blocks |
| AIM_CONE_DEG | 25 |
| REACH_MARGIN | 3 blocks |
| MAX_TICKS | 400 (20 s) |
| PAIR_COOLDOWN | 60 ticks |
| BREAK_DISTANCE | 8 blocks past the start gap |
| MASH_GAIN / LEAN | 0.028 x sqrt(power) / 0.0005 (v0.18.3; was 0.03 x power / 0.0015) |
| MOB_CPS / BOSS_CPS / MOB_RAMP | 6 / 8.5 / 20 ticks (v0.18.3; was a flat MOB_PUSH 0.012 x power a tick) |
| COMEBACK_FROM / COMEBACK_MAX | 0.4 / +40 % |
| Click limit | 20 a second, burst 5 (was 3) |
| BACKLASH | 14 + 10 x power, bosses <= 8 % |
