# Doom's Armour: the player power (v0.18.11)

Doctor Doom's real reward. The user picked "Doom's armour": become Doom, with his armour, hood and real cape.
Status: **stage 1, waiting for the user's answers** (section 12). Boss: `DOCTOR_DOOM_DESIGN.md`.
Pictures: `scratchpad/doom_armour/all.sh <out dir>` draws them from the real textures.

Hero-Tier, Primary slot (one Primary at a time), power key `doctor_doom`, package `doomarmour/` + `client/doomarmour/`.
Not behind `ReleaseGate`. Numbers are ticks or seconds as marked; damage is health points (2 = one heart).

## 1. Getting it

1. **Shard of Doom's Mask**: one per win, as now (early Doom at the Time Platform counts too). Old shards work as they are.
2. **Mask of Doom (cold)**, crafting table: 1 shard in the middle, 4 Hero Alloy Ingots in the corners, 1 Netherite Ingot on top,
   1 Nether Star below, 2 Blocks of Emerald at the sides. **One win is enough for the whole power.**
3. **Heat it**: right-click a cauldron of lava with it (the lava is used up). It glows: **Mask of Doom (burning)**.
4. **Put it on**: right-click. The first time it burns: you drop to one heart (it can never kill), then the full suit-up plays
   and the power is yours. In the comics Doom put his mask on before it had cooled.

The mask is used up; from then on you call the armour yourself. The world remembers that you forged it: if you change to another
Primary power, a new mask costs the same recipe **without** the shard's rank being lost (rank is kept per player).

## 2. Ranks: what winning again unlocks

Right-click a spare shard while you have the power: it is used up and you go up one rank. Shards somebody already has count.

| Rank | Shards in all | Unlocks |
|---|---|---|
| I War Armour | 1 | Both modes, every plain move, flight, teleport, the ultimate |
| II Doom 2099 | 2 | **Shift+R Orbital Strike** and **Shift+C Kinetic Repulse** (Tech); the black and red Doom 2099 look for Tech |
| III Sorcerer Supreme | 3 | **Shift+R Crimson Bands** and **Shift+C Hex Rings** (Sorcery); the violet look for Sorcery |
| IV God Emperor | 4 | White and gold armour, crown of light, +20% damage, 6 Doombots and a golden Judgement in the ultimate |

Looks are a choice, never forced: **Shift+V** goes through the ones you own (War Armour, 2099, Sorcerer Supreme, God Emperor).

## 3. Keys

H and N do nothing here (H stays the power selector).

| Key | Tech | Sorcery |
|---|---|---|
| R | Gauntlet Beam (hold) | Mystic Bolts |
| G | Force Field | Binding Circle |
| Z | Missile Barrage | Time Clones |
| C | Electric Grab | Summon Demons |
| X | Hover flight on / off | Teleport |
| Shift+R | Orbital Strike (rank II) | Crimson Bands (rank III) |
| Shift+C | Kinetic Repulse (rank II) | Hex Rings (rank III) |
| **Shift+Z** | **Doom's Legion** (ultimate) | **Doom's Legion** |
| V | switch to Sorcery | switch to Tech |
| Shift+V | next look | next look |
| Hold V | armour on / off (with the armour off, a tap calls it) | same |

Switching while flying keeps you in the air: in Sorcery you float on the cape. Double-tap Space also starts and stops flight, like every flier.

## 4. The two bars

Two Meters, 100 each: **Reactor** (green) pays for Tech, **Sorcery** (violet) pays for magic. The bar in use refills 4 a second,
the resting one **8 a second**. So switching modes is how you keep fighting.

**Burnout**: spend a bar to 0 and that half shuts down for 6 s (no moves in that mode, its bar grey, sparks or smoke from the hands).
The other mode still works.

## 5. Moves and numbers

Set against the mod's S tier: Superman's combo 66 then 3 s, Heat Vision 16 a second, Solar Flare 120 then powerless for 30 s; Doctor Fate's Order Blast 14,
Avatar slam 40. Doom hits about as hard as Superman at range, but pays from two bars and has less punch up close.

| Move | Damage | Cost | Cooldown | How it works |
|---|---|---|---|---|
| Gauntlet Beam | 4 every 4 ticks (20/s) | 8 Reactor/s | 2 s after | 40 blocks, 0.4 s wind-up. `BeamClash.report` every live tick, hidden in a clash |
| Force Field | - | 25 Reactor | 16 s from its end | Green dome, soaks 40 damage, up to 8 s. Breaking it throws attackers back 4 blocks. Press again to drop it |
| Missile Barrage | 10 each, 8 missiles | 30 Reactor | 10 s | Marks up to 4 enemies in 32 blocks (red rings), at most 4 missiles on one = 40. No block damage |
| Electric Grab | 4 x 7, then 10 | 20 Reactor | 9 s | Lunge 8 blocks, lift, shock 2 s, throw. Bosses are shocked for the same 28 but never lifted |
| Orbital Strike (II) | 45 | 45 Reactor | 25 s | Aimed: one 5-wide, 24-long lane, 1.2 s of red warning, then the beam from orbit |
| Kinetic Repulse (II) | 20 | 15 Reactor | 8 s | 7 blocks round you, thrown back; pushes arrows and other projectiles away |
| Mystic Bolts | 3 x 8 | 9 Sorcery | 1.5 s | Homing, 32 blocks |
| Binding Circle | 12 | 20 Sorcery | 12 s | 3.5 blocks round where you aim, 24 blocks away. Mobs rooted 4 s, players 1.5 s, bosses slowed 2 s |
| Time Clones | bolts of 5 | 35 Sorcery | 30 s | 2 clones for 12 s: they copy your bolts, mobs aim at them, one hit pops them (8 damage round them) |
| Summon Demons | 6 a hit | 30 Sorcery | 30 s | 3 Mystic Imps for 20 s, attack what you attack |
| Teleport | - | 10 Sorcery | 2 s | 16 blocks to where you look, never into a wall |
| Crimson Bands (III) | 14 | 20 Sorcery | 10 s | A 24-block line, 0.5 s warning, everyone on it rooted 2 s (players 1 s, bosses slowed) |
| Hex Rings (III) | 16 a ring | 30 Sorcery | 14 s | 0-4, 4-8, 8-12 blocks, going off inside out; each enemy is hit by one ring |
| **Doom's Legion** | 30, then the squad | 60 of **both** | 150 s | Three rifts tear open behind you, their burst does 30 in 8 blocks, and **4 Doombots** (2 Blasters, Bruiser, Sentinel) fight for you for 30 s |
| Legion at rank IV | 30, 45 at the end | same | same | 6 Doombots; when they leave, a golden Judgement strikes every enemy within 12 blocks for 45 |

Every hit goes through one helper (`DoomArmourDamage`): squad mates, pets and lent suits are never hit, bosses keep their own caps.

**Passive, armour on**: +20 health (40 in all), full diamond armour worth 20/8 (`HeroNaturalArmour`), +8 melee, no fall damage, breathes under water.
Flight 17 / 45 / 65 blocks a second (the Iron Man Mk IX row of `FlightSpeeds`).

## 6. Weaknesses

- **Each mode has a soft side.** Tech stops 80% of normal hits but only 50% of magic. Sorcery stops 80% of magic but only 60% of normal hits.
- Burnout (section 4), and the ultimate empties most of both bars.
- Asta's anti-magic breaks the Force Field and pops clones in one hit. Eraser stares and null zones stop the Sorcery half; Tech still works.
- Armour off: no moves and no protection at all, only V.

## 7. Looks

- The worn body is the boss's own skin over the player, both layers, wide and slim arms (slim: `scratchpad/doom_armour/slim.js`). The whole
  player body and second skin layer are hidden, so nothing of the wearer shows through.
- **Hood**: a real model round the mask, tapering, hanging a little at the back, with a mantle on the shoulders. It turns with the head.
- **Cape**: the shared `CapeCloth`, fabric `DOCTOR_DOOM`, hung under the mantle. Billows during big moves.
- **Tech**: green eyes, circuit lines, jets under the boots in flight. **Sorcery**: green runes, a slow rune halo, green fire on the hands.
  Mode changes fade over 10 ticks. **God Emperor**: white and gold, crown of light, both modes.
- **First person**: the iron gauntlets with their sleeve (runes lit in Sorcery), hands raised for each move, the beam from the right gauntlet.
- Halo, eyes and beams are hidden while invisible. Backpacks, elytra and other capes follow the shared cape rules.

## 8. The suit-up (4 s)

Not Iron Man's: nothing flies in from outside and no machine helps. It is a ritual.

| Ticks | What happens | Sound |
|---|---|---|
| 0-14 | The mask rises from your open hand, turning to face you. A rune circle burns into the ground | low bell, a breath |
| 14-34 | Green fire climbs from your feet; behind it stand iron boots and the green robe | fire, cloth |
| 34-54 | Iron plates come out of the smoke and lock on: arms, then gauntlets, one heavy clang each | anvil clangs, falling pitch |
| 54-64 | The cape cracks open behind you, the hood falls into place | cloth snap |
| 64-70 | The mask slams onto your face. Camera close, one frame white-green | deep iron slam |
| 70-80 | The eyes light. Low camera, thunder, "DOOM" on screen | thunder, bell |

The shared cinematic camera, held and safe while it plays. **Quick version** (1.2 s, no camera, no hold) when you were hit in the last 5 s,
are in the air, or sneak while calling it. **Off** (1.5 s): the mask comes off first, the rest burns away in green fire from the top down.

## 9. Sounds

Own sound events, made from the game's sounds with subtitles: `mask_rise`, `plate_lock`, `mask_slam`, `field_up/hit/break`, `beam_loop`, `missile_launch`, `grab`,
`bolt`, `bind`, `clone_pop`, `teleport`, `legion`, `mode_tech`, `mode_sorcery`. No Doom voice clips.

## 10. Death, logout, Doom himself

- **Death**: the armour burns off, clones, demons and Doombots go, both bars come back at 50. Power, rank and look stay.
- **Logout or another world**: moves and summons end, the armour stays on. Doombots are never saved into the world.
- **Against Doom**: allowed. His fight, threat table and numbers do not change. He has a line for it ("There is only one Doom."), and Power Steal
  works on you. Your Doombots carry the owner's side, never `DOOM_SIDE`, so the two squads fight each other and yours do not count for his event.
- **Name**: Doctor Doom while the armour is on, from the first tick of the suit-up to the last of the suit-off (`HeroNames`).

## 11. Sharing the boss's code

Moved out so both use them, with the boss's behaviour unchanged and covered by its existing tests:
`DoomShapes` (band, lane and spoke tests), `DoomLook` (halo, dome, beam styles, glow choice), `DoombotEntity` gains an owner (none = Doom's).
`DoomProjectileEntity` already takes any shooter. The move logic for players is its own (aimed by a crosshair, not a threat table).

Also touched: `HeroTiers`, `PowerGrants`, `AbilityRouter`, `HeroNames`, `HeroIdentity`, `TransformArmourLockSources`, `HeroToughness`, Rogue's list, creative tab, JEI,
Guidebook, advancements (Forged in Fire / Two Dooms / Sorcerer Supreme / God Emperor), `ServerStateReset`, `/projecthero power`.

## 12. Questions for the user

1. **How many wins to God Emperor?** Pick: 4 wins, an upgrade each time. Other: 3 wins (ranks II and III come together).
2. **What is God Emperor?** Pick: a look you keep on as long as you like, with +20% damage always. Other: a 30-second super form on a long cooldown.
3. **The first time you put the mask on, should it burn you?** Pick: yes, heat it in lava, it burns you to one heart, then the suit-up. Other: just craft it and wear it.
