# Mandom (Ringo Roadagain) -- design (v0.18.2)

User: "Mandom rewinds everything in the world similar to how viperions ability works, make him able to rewind 6 seconds with a 6
second cooldown." Only the Mandom user remembers: their own cooldowns stay.

Sources: jojowiki.com/Mandom, jojowiki.com/Ringo_Roadagain, fan Roblox movesets (no official game moveset exists).

## Canon
- Stats: Power None, Speed A, Range None, Persistence E, Precision None, Potential C. It never fights.
- Turning a hand of Ringo's watch rewinds everything exactly 6 seconds; Ringo (and people near him) keep their memories.
- Look: a small humanoid head and shoulders set in an oversized metal bracelet on the wrist, long tendrils trailing off it,
  pink head, salmon shoulder pads, gold-and-black eyes.
- Ringo fights with an 1874 Colt Single Action Army revolver.

## The rewind (shared with Viperion)
Viperion's Second Chance engine moved out of `miraculous/viperion/SecondChance` into `rewind/WorldRewind` (the snapshots, the
world-wide hooks for block changes, new entities and deaths, the restore, the leftovers for unloaded chunks). `SecondChance` is
now Viperion's layer on top (checkpoint UI, countdown, three rewinds, the lethal-hit save) and behaves as before.

Mandom keeps a **rolling history**: while you hold Mandom, `WorldRewind` takes a checkpoint every 10 ticks and keeps those up to
6.5 s old (each one records only what changed after it, so the oldest covers everything). V rewinds to the checkpoint 6 s back
(or the oldest one, if you have held Mandom for less than that), then the history starts over.

Rewound, as Viperion's: blocks (and block-entity contents), creatures in your dimension (position, health, effects, fire, air;
the dead come back, new hostiles / drops / orbs / arrows go), you, your squadmates and (v0.18.2, user: "mandom doesnt seem to affect
other players") **every other player within 48 blocks of you when the checkpoint was taken** (position, health, hunger, effects, fire, air,
power timers; their client is sent a proper teleport). Viperion's Second Chance still moves only the squad. **You keep your memory**: your Stand state (Stamina, every cooldown) is not
turned back, and the rewind's own 6 s cooldown starts at once. Squadmates' power timers are turned back like Viperion's.

**The sound** is the user's clip (`docs/reference/mandom/rewind_source.mp3`, shipped as `stand/mandom/rewind.ogg`: only the silence at
both ends cut, 2 dB down to match the time-stop clips; 3.3 s, loud from about 0.15 s in, so it starts on the rewind itself). It plays
once per rewind that works, tied to each listener so the teleport can't leave it behind: full volume for you and the players
moved with you, fading with distance (8 to 48 blocks from either end) for everyone else. It replaced the beacon sound.

## Keys
| Key | Move | Notes |
|---|---|---|
| H | Summon / Dismiss | the bracelet appears round your right wrist |
| V | **Rewind** | 6 s back, 6 s cooldown, no Stamina |
| R | **Revolver Shot** | Ringo's Colt: a hitscan shot (48 blocks), 9 damage. 6 rounds; empty, it reloads by itself in 2 s |
| Shift+R | **Fan the Hammer** | every round left, 3 ticks apart, 6 damage each, a little spread |
| X | **Sidestep** | a quick 5-block dash the way you are moving (or back) |
| Shift+V | **Reload** | load all six now (1 s) |

No N pose of its own (Jotaro's point is shared). The HUD shows the rounds and the history (how far back V would go). The
Stand Menu card shows the canon stats.

## Look
No fighting body: a gold bracelet round the right wrist with the small pink head and shoulders on it and two pink tendrils, drawn
from boxes (`client/stand/MandomRender`). A rewind throws a pale clock-face ripple (`StandFx` CLOCK) where you were and where
you land.
