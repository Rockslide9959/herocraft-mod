# Viltrumite Invasion revamp (v0.18.8)

> **v0.18.11:** no Viltrumite has armour any more, soldiers have 150 health and punch for 16, and they all fight at your height.
> Where this older design says otherwise, `VILTRUMITE_INVASION_REFERENCE.md` is right.

The v0.18.7 build is described in `VILTRUMITE_INVASION_REFERENCE.md`. This is the v0.18.8 revamp on top of it: better fights,
outposts worth attacking with visible territory, and new boss models and cutscenes. **Pacing is unchanged**: the scout, the
multi-day campaign, boss days 5 / 10 / 15 / 18 / 22, the finale around day 30, the occupied ending. Still held back by
`ReleaseGate` (test modpack only).

## 1. Fights

Rules that hold for every move: **effects and knockback only**. No block is ever broken, placed or moved by a fight. "Through the
terrain" is block-crack particles of the block that was hit, a dust burst, a camera shake (`TitanShakePayload`) and extra damage.

### Shared kit (every Viltrumite, soldiers too)

| Move | When | What |
|---|---|---|
| Punch combo (v0.18.7) | in reach | 4 hits, last one knocks back |
| ~~**Punch Rush**~~ (removed in v0.18.11) | in reach, 1 in 4 of the combos | the *Invincible* flurry: 10 hits 2 ticks apart, each one carries the target a little further along (it is pushed through the air with the Viltrumite following), ends in an uppercut |
| Grab and throw (v0.18.7) | in reach | the throw now hits walls *and* the ground: a crash = second blow + block-crack burst + shake |
| **Grab and Drag** | in reach, soldiers 1 in 3 of the grabs | grabs, dives to 1 block above the ground and flies 14 blocks with the target held in front, scraping the ground: a trail of the ground's block particles, a hit every 5 ticks, then a throw. It never drags through solid blocks: blocked = throws at once |
| **Hammer Fist** | target airborne 3+ above the ground, in reach | both fists down: the target is spiked into the ground at speed (impact = shockwave on landing) |
| Dive slam, sonic clap, Dash Strike, Flyby, Sidestep (v0.18.7) | as before | unchanged |
| **Clash** | a Viltrumite's Dash Strike / Flyby / Punch Rush meets a player swinging at it in the last 4 ticks before impact (or a player flying at it faster than 0.8 b/t) | both are thrown apart, a white shockwave ring and a boom, no damage to either; the Viltrumite is **staggered** for 30 ticks (it hovers, takes +50 % damage). Powered players' counter |

**Powerless players can only run.** A player whose `powerScore` has no power in it (no Hero-Tier, no other power, no mutation) deals
**25 %** damage to a Viltrumite (all of them). With 250 HP, 16 armour and fast regen, a netherite sword is no answer.

### Named bosses: kits and personalities

Each one keeps the shared moves plus its own, talks (chat line in its colour, every time it starts a signature move once per 20 s,
on the first hit and at phase changes), and uses the shared `BossThreat` table.

| Boss | Personality | Signature moves |
|---|---|---|
| **Scout** | cold, curious, testing you | the shared kit; opens with a Dash Strike when the cutscene ends |
| **Anissa** | cruel, quick, toys with her prey | Chain Dive (v0.18.7), ~~Blur Barrage~~ (removed in v0.18.11), **Backbreaker** (grab, up 6, down onto her knee: heavy hit + Weakness II + Slowness 4 s) |
| **Lucan + Vidor** | brothers, finish each other's lines | Pincer (v0.18.7), **Ping-Pong** (one throws the target at the other, who punches it back: 3 passes), **Twin Dive** (both dive at once). The survivor enrages (v0.18.7) |
| **Kregg** | brute, slow, proud | Quake (v0.18.7), ground drive grab (v0.18.7), **Pile Driver** (grab, up 16, down headfirst: shockwave r6), **Shoulder Charge** (a 3-second bull rush along the ground, anything in the way is thrown 3x as far) |
| **Thula** | hunter, keeps to the sky | Hover (v0.18.7), Chain Dive, Scream (v0.18.7), **Talon Rake** (three Flybys back to back), **Sky Drop** (grab, carry up 28 blocks, let go) |
| **Conquest** | old war-dog, loves a real fight | Rampage (v0.18.7), armour off at 50 % (v0.18.7), **Grab and Drag** with a 24-block drag, **Bring It** (a 2 s guard: hits on him do 20 %, then he answers with a single huge punch on whoever hit him most), **Headbutt** (stun: Slowness IV + Blindness 2 s) |
| **Thragg** | Grand Regent, contempt | 3 phases (v0.18.7), Planet Breaker (v0.18.7), summons (v0.18.7), **Regent's Command** (every soldier within 48 switches to his target), **Force Pulse** (a hovering ring blast r8), phase 3 **Bloodlust** (red aura, +15 % speed, big moves more often; no Punch Rush since v0.18.11) |

## 2. Outposts and territory

### Seeing it

- **Sky:** every core shoots a red beam into the sky (client-drawn, seen from 256 blocks), boss outposts a thicker one with a
  pulsing crown. Lone landings and squad drops keep their streaks.
- **Border:** a translucent red wall at the territory edge, 6 blocks high, drawn by the client when within 48 blocks of it (like the
  world border), plus the v0.18.7 particles.
- **Inside:** a red vignette on the screen edges, the HUD line ("Viltrumite territory") and the outpost panel (below).
- **Ground:** the hull platforms keep their lit red trim; the territory floor isn't touched (never change player blocks).
- **Radar (HUD):** a small round radar in the top right while any outpost is within 400 blocks: the player in the middle (north up),
  territory circles in red, cores as dots (boss cores as a skull mark), scaled to fit. Under it the nearest outpost's line.

### Worth attacking

- **Shield Pylons:** each outpost's four pillars carry a `viltrumite_pylon` at mid height (fortified ones get one on each tower top
  too, 8). While any pylon stands the core has a **shield** (can't be broken: a message says how many pylons are left, a dome of
  particles). Pylons break fast (strength 6, a pickaxe) but breaking one alerts the whole crew at the breaker.
- **Boss cores** stay guarded while the boss lives (v0.18.7); pylons must still come down too.
- **Pushing territory back:** every Viltrumite killed inside a territory takes **4 blocks** off that outpost's radius (floored at
  the base radius), a pylon **8**. Shown on the radar and in the outpost panel. The growth of 6 a day keeps going, so a held-back
  outpost still needs the core broken eventually.
- **Outpost panel (HUD, inside a territory):** outpost name ("Outpost" / "Anissa's outpost"), radius, pylons left, crew alive, the
  core: Shielded / Exposed / Guarded by <boss>.
- **Rewards:** breaking a core drops a **Viltrumite Cache** of loot at the core: 3-5 Viltrumite Plating, iron, gold, 1-2 diamonds,
  a netherite scrap at 25 % (fortified: 2x and a sure scrap), and 120 XP. Pressure -8 (v0.18.7). Boss outposts: the boss's drops
  plus the cache when it collapses.

## 3. Looks and cutscenes

### Models

- **Regular soldiers:** unchanged player models (wide men, slim women) in the bucketblob uniform with the 16 painted faces and
  matching hands.
- **v0.18.8 later pass: six named bosses back on the player model** with PlanetMinecraft skins (Thragg, Conquest, Kregg, Lucan,
  Anissa, Vidor, Thula); only the Scout keeps the GeckoLib rig described next.
- **Named bosses: GeckoLib.** One generated geo per boss (`scratchpad/viltrumite_v0188/gen_viltrumite_boss_models.js`): a humanoid
  rig with the player-skin UV layout (so the skins carry over) and per-boss armour pieces on 128x128 textures. Bones: `body`,
  `head`, `right_arm`, `left_arm`, `right_leg`, `left_leg`, `cape` (where there is one), driven in code from the same pose ids as
  the soldiers (`setCustomAnimations`), so the poses match the fight moves exactly. An empty animation file.
  - Scout: plain uniform, a short shoulder cape.
  - Anissa: slim, long dark hair, a half cape.
  - Lucan / Vidor: matching shoulder guards (one left, one right), short beards.
  - Kregg: bigger frame (x1.15), heavy beard, bare forearms.
  - Thula: slim, braid, long cape.
  - **Conquest:** x1.12, scarred face and bald head, a spiked iron collar, armoured pauldrons, chest plate and gauntlets (the
    armour pieces hide at 50 % health when his armour comes off).
  - **Thragg:** **massive (x1.55, ~2.8 blocks tall, hitbox 0.95 x 2.8)**, scar over the eye, white beard, Grand Regent pauldrons
    with a long crimson cape and the Empire's gold sigil.

### Scout cutscene (longer, about 14 s)

He drops out of the sky (a sonic boom 40 blocks up, a cloud trail), brakes to a hover in front of the player, folds his arms and
floats while he talks (five lines), uncrosses his arms on the last line, and the fight starts with him dashing in. The 3:00 timer
starts when the scene ends (v0.18.7).

### Thragg's arrival (finale)

When the third wave falls (instead of Thragg popping in): a ~15 s cinematic for every fighter within 160 blocks. The sky darkens (a
red-black overlay), a ring of soldiers descends in formation and stops in a circle, Thragg comes down slowly from 60 blocks through
the middle, lands with a shockwave (effects only), the camera goes low looking up at him, four lines, then the fight. Thragg is
frozen and can't be hurt for the scene.

### Thragg's defeat (finale win)

A short 6 s scene: he drops to a knee, one line ("This... is not the end of Viltrum."), the fleet rises away into the sky.

## Static state

New client statics (radar, beams, scene sky) reset on disconnect. No new server statics holding worlds or entities.
