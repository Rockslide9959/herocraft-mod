# Ghost Rider: day and night (v0.18.7)

User: "at night hes immortal but during the day he can still die, during the day let him use his powers and half transform and die
but at night he can fully transform and use his powers at max strength and not die".

The original design is `docs/V0165_POWERS_PROPOSAL.md` section 3. Code: `ghostrider/GhostRider.java` (forms, pillar, sunrise),
`GhostRiderDamage.java` (cuts, the pillar's immunity, `ALLOW_DEATH`), `GhostRiderCombat.strike` (move strength),
`entity/HellCycleEntity.getRiddenSpeed` (sprint boost), client `GhostRiderRender` / `GhostRiderLayer` / `GhostRiderHud`.

## The three forms

| Form | When | Look | Moves | Damage cut | Can he die? |
|---|---|---|---|---|---|
| Full Spirit | H at night (human or Half Spirit) | the whole burning skeleton (the NovaSkin skin) | 100%, +11 melee | 80% (S tier, own code) | **No.** A killing blow = a 3 s hellfire pillar, then he reforms on half his max health. Only `/kill` and the void kill |
| Half Spirit | H by day; sunrise drops the full Spirit to it | flaming skull and burning hands; his own body, clothes and outer skin layer stay | 70%, +7.7 melee, no Hell Cycle sprint boost (cruises at 15 b/s) | 60% (A tier, `HeroToughness.registerTier`) | Yes, normally; the squad knockdown applies |
| Human | H back (out of combat, no monster in 20 blocks) | the player | 60%, and no chain moves | none | Yes, normally |

Both Spirits keep the rest of the passives: Regeneration III paid in Hellfire, the built-in diamond armour (none worn), fire, lava and
drowning immunity, +6 max health, undead fear, the living fear him, double hunger. No fall damage in any form.

## H and the clock

- Human + H: the full Spirit at night, the Half Spirit by day (with a "daylight" message).
- Half Spirit + H at night: rises to the full Spirit (no out-of-combat rule; the body folds on over 32 ticks, the skull stays lit).
- Half Spirit + H by day, or full Spirit + H: back to human (the out-of-combat and no-monster rules, as before).
- Sunrise: a full Spirit drops to the Half Spirit (the body unfolds over `REVERT_TICKS`); from then on he can die. He is not sent
  back to human any more.
- Nightfall: nothing happens on its own. The full Spirit is available again through H, and the HUD shows "H to rise" while a
  Half Spirit is out at night (still mortal until then).
- Day/night is the overworld clock (`GhostRider.dayTime`, fixable in tests with `GhostRider.testDayTime`); 0-11999 is day.

## The hellfire pillar

`GhostRider.hellfirePillar` runs in `ALLOW_DEATH` (default phase, before the LATE squad knockdown) for the full Spirit at night:

- `pillarUntil = now + PILLAR_TICKS` (60), health held at 1, moves stopped, off any mount, hidden Invisibility, speed and jump
  zeroed (attribute modifiers), punches cancelled (`AttackEntityCallback`).
- Every hit except `/kill` and the void is cancelled in `GhostRiderDamage.allowDamage`.
- Every mob aimed at him drops him each tick; `BossTargets.isVictim` refuses him, so threat-table bosses switch targets.
- Particles: a column of flame, hellfire dust and soul fire, smoke at the top.
- `tickPillar` reforms him at the end: health = max x `REFORM_HEALTH_FRACTION` (0.5), the invisibility comes off. No limit a night.
- Logging out mid-pillar reforms him on join; death (`/kill`, void) or respawn clears it.

## Saves

`GhostRiderState` gained `half_spirit`, `half_shift` and `pillar_until`. The v0.16.5 `day_lock_until` field is no longer read or
written: old saves load cleanly and the lock is dropped (gametest `oldSavesWithTheDawnLockLoadCleanly`).

## HUD

Above the title: the form tag (Spirit / Half Spirit / Human), then Night: immortal, Night: mortal, Day: mortal or Reforming Ns, and
"H to rise" for a Half Spirit at night. No H/N boxes.

## Tests

`GhostRiderReworkGameTests`: `atNightAKillingBlowIsAPillarThenHeReforms`, `theVoidAndKillStillKillAtNight`, `byDayTheHalfSpiritDies`,
`theHalfSpiritHitsAtSeventyAndTakesForty`, `sunriseDropsTheSpiritToTheHalfSpirit`, `oldSavesWithTheDawnLockLoadCleanly`,
`aHumanDiesAtNight`.

## v0.18.7 S tier: natural diamond armour

Natural 20 armour / 8 toughness through the shared `combat/HeroNaturalArmour`; any armour item of this power is cosmetic (0 armour) apart from a +30% refill of its own meter. Per-power table: `docs/HERO_TOUGHNESS_REFERENCE.md` ("S tier: natural diamond armour, cosmetic suits").

## v0.18.11 revamp

User: "I want better moves and stuff". Shipped in four parts. Every number is in `GhostRiderConfig`; damage is the full Spirit's (the Half
Spirit does 70%, the human 60%), and a boss never takes more than 8% of its health from one hit.

### Part 1: R, G and C

| Key | Old | New |
|---|---|---|
| R tap | Hellfire Blast (held): 20 a bolt, 2 a second, 10 Hellfire each | **Chain Combo**: 13 / 13 / 16 / 26, about 40 damage a second to everything in the arc, 15 Hellfire a round |
| R hold (8 ticks) | | **Hellfire Breath**: 8 every 5 ticks (32 a second), 9 blocks, 14 Hellfire a second |
| Shift+R | Hellfire Wave: 30, 25 Hellfire, 8 s | **Hellfire Shotgun**: 34 close to 14 at 9 blocks, knockback 2.4, 25 Hellfire, 6 s |
| G | Chain Whip: 18 and a yank, 5 Hellfire, 1.5 s | **Chain Hook**: 10 on the catch, slam 28 (14 round it), swing 14 a body, throw 12; 14 blocks, 10 Hellfire, 5 s (1 s on a miss) |
| Shift+G | Chain Spin: 13 twice a second for 3 s, 25 Hellfire, 10 s | **Chain Cyclone**: 7 every 8 ticks for 2 s, pulls from 6.5 blocks, burst 24; 30 Hellfire, 12 s |
| C hold | Soul Shield: half damage for 4 s, 25 Hellfire, 14 s | **Chain Guard**: stops shots from the front, throws back one caught in the first 8 ticks, half damage from the rest; 5 Hellfire and 6 a second, 1.5 s (none after a throw-back) |
| Shift+C | Rider's Wrath: Strength II, 45 s | Judgement Mark |

For scale: a Kryptonian punch is 32 every 3 s and his ground slam 30 every 8 s; the Silver Surfer's beam is 18 a second.

- **Code**: `GhostRiderChain` (combo, hook, cyclone, guard), `GhostRiderFire` (the R key, breath, shotgun), `HellfireGround` (fire on the
  ground). Client: `GhostRiderMotion` (where the chain points), `GhostRiderMovePose` (third and first person), `GhostRiderChainRenderer` and
  `ChainMesh` (3D links from the real hand), `GhostRiderGun`, `GhostRiderFxClient` (breath, ground cracks, rings).
- **The hook never changes its victim**, only its position or velocity, so death, logout, a dimension change, distance (20 blocks), a second out
  of sight or a restart all simply let go. If it ends inside a block it goes back to the last place it fitted.
- **Not dragged**: bosses (300 health and up), anything over 200 health, wider than 2 blocks, riding or ridden, NoAI. He pulls himself to
  those. **Players** are held 1.2 s at most, by velocity only at 60%, and not at all when `abilityHardCrowdControlOnPlayers` is off.
- **The guard** doesn't stop ender pearls or fishing hooks. Beams and blasts are not shots: they are halved.
- **Ground fire** burns 3 s, only where he may build, never with anything flammable within a block sideways or four above.
- The Hellfire Blast bolt entity is gone (it was never saved). `shield_until` in the save is now the guard.

Tests: `GhostRiderRevampGameTests`.

### Part 2: Vengeance, the Penance Stare and Judgement Day

| | Old | New |
|---|---|---|
| Vengeance gained | 1.5 per damage to the guilty | 0.4 per damage (about 250 damage fills it) |
| What the bar does | only fed the stare | up to +15% on every move as it fills; full, **blue fire** for 20 s: +30%, taller flames, Judgement Day unlocked; the bar runs down over it, then starts from 0 |
| Z | Judgement Mark | **Penance Stare**: 8 blocks, judges at 1.5 s, 20 + 0.4 a point of Vengeance + 4 a point of guilt, at most 80; spends up to 50 Vengeance (none while blue); undead half; bosses 30; 25 Hellfire, 20 s |
| (the old stare) | Shift+Z: 20 blocks, 2 s, 10 + 0.3 Vengeance + 4 guilt, at most 60, all Vengeance; undead and bosses 15; players 10 + 3 a kill, at most 60; 15 Hellfire, 20 s | players 10 + 3 a kill, at most 30 |
| Shift+Z | | **Judgement Day**: every guilty enemy in sight within 16 blocks, the nearest 12, held from 0.5 s to 3 s, then 90; bosses capped and not held; players 24, slowed 1.2 s; 50 Hellfire, 60 s; needs blue fire and ends it |

For scale: a Kryptonian's solar flare is 120 every 90 s. Judgement Day is 117 with its blue fire's 30%, after about 250 damage of building up.

- **Code**: `GhostRiderJudgement` (both moves), `GhostRider.blue / vengeanceFactor / burnBlue`. Client: `GhostRiderVictims` (how whoever he
  holds is drawn), `GhostRiderCamera` and `GhostRiderStareCameraMixin`, `GhostRiderChainRenderer.renderJudgement`, `GhostRiderFxClient.eyes`.
- **Nothing is stored on a victim.** Who he holds is a list in `GhostRiderJudgement` and ids in his own synced state, so his death, logout,
  a dimension change, the pillar, turning back or a restart all let go. The sinking is only drawn: the body never leaves the floor.
- **Lifted**: whatever the Chain Hook can drag. Everything else is stared down where it stands. A lifted or bound creature can't strike back;
  bosses and players can. A player is held for 1.2 s, by velocity only, and not at all when `abilityHardCrowdControlOnPlayers` is off.
- **The camera** is the Rider's alone and is worked out each frame from `stareTarget`. Nothing is written to the options, so it is his own
  view again the frame the stare ends. The victim's camera is never touched.
- **He stands still** through transient speed and jump modifiers that `GhostRider.reconcile` puts on and takes off (checked every second too).
- Mephisto keeps his own rule (40 damage and a stagger) and costs no Vengeance.
- New save fields: `blue_until`, `stare_lift`, `stare_at`, `judge_at`, `judge_targets` (all optional).

### Part 4: Possess Ride and Fire Walk (Hellfire Eruption is gone)

| Key | Was | Now |
|---|---|---|
| V | Hellfire Rush (now Shift+X) | **Possess Ride**: 20 Hellfire, 2 s. Horse, donkey, mule, camel, boat or plain minecart within 6 blocks (or the one he sits on) |
| Shift+V | Hellfire Eruption: 25 in 6 blocks, 50 Hellfire, 20 s | **Fire Walk**: 20 Hellfire, 5 s, 32 blocks; 8 damage within 2.5 where he comes out |

- **Possess Ride** (`GhostRiderRide`, `Possessed*Mixin`): horse speed raised to 0.45, jump to 1.0, 2-block steps (a better horse keeps its own);
  minecart 0.8 a tick, on or off rails, where he looks; a boat pushes 0.06 a tick, on land too. It crosses water and lava, cannot be hurt and
  runs enemies down for 12 at 0.45 a tick. R lashes to the side and G drags, as on the Hell Cycle. V lets go, Shift+X too, X swaps it for the
  bike. Shift does not get him off (nor does vanilla's hint say so).
- **It goes back as it was:** the marks are attachments that are never saved and the horse's bonuses are transient modifiers, so a save made in
  the middle holds a plain horse. Released on V, dismount, changing back, death, logout and server stop. Over lava or a drop it is put back on
  the last safe ground, and nothing hurts it for 5 s (his ground fire lasts 3).
- **Refused:** another player's animal, anything with somebody else on it, llamas, foals, minecarts without a seat.
- **Fire Walk** (`GhostRiderFireWalk`): from in or beside a fire to one he can see within 25 degrees of his crosshair: fire, soul fire, lit
  campfires, burning creatures. Loaded chunks only, never another dimension, never through a wall, never into one of this mod's structures from
  outside it, and only where he has room to stand (`SafeTeleport`). `TrialsGuard` blocks it in the Trials.
- **Looks:** the ride is charred (tint mixins) and burns (`PossessedRideRenderer`), blue with his fire. (His chain: "One chain" below.)
- Animation id 10 (Eruption) stays unused, so old saves cannot play the wrong move.

### Part 3: the Hell Cycle and the Rush

| Key | Old | New |
|---|---|---|
| X | the bike appears under him | he **whistles** (3 ticks), it climbs out of the ground beside him (12) and he is on it at tick 16; in the air or in water it is still simply under him |
| X riding | Cycle Jump: 10 within 4 blocks | 22 within 5 blocks, cracked ground, a ring of fire; 20 Hellfire, 6 s |
| R riding | | **side lash**: 16 to everything on one side within 6.5 blocks, the side with the nearest enemy; 3 Hellfire |
| G riding | | the hooked enemy is **dragged** 4 blocks behind for up to 4 s, 5 twice a second while it moves (players 1.2 s) |
| C riding | | **Hell Drift**: one circle of 3.6 blocks in 1.1 s, 16 to what he hits or rings in; 15 Hellfire, 6 s |
| full speed | | **ram**: above 18 blocks a second, 14 and a hard knock, one hit a second each; enemies only |
| Shift+X on foot | (V: 18, 30 Hellfire, 8 s) | **Hellfire Rush**: 22, 20 Hellfire, 6 s. |

- **Code**: `HellCycleEntity` (`rise`, `drift`, `ram`), `GhostRiderAbilities` (`cycle`, `tickWhistle`, `drift`, `drifted`), `GhostRiderChain`
  (`startRideLash`, `tickRideLash`, `drag`). The rise is drawn by `HellCycleRenderer`; the entity stands on the ground all along.
- **The rider's client steers the bike**, so it also drives the drift's circle (`tickRidden`, from the synced `DRIFT`); the server only burns
  and hits along the way it really went. A wall in the way just stops the bike there.
- The fire trail now goes through `HellfireGround`, so it no longer lights next to anything that can burn. It goes out by itself after 3 s.

### One chain: worn, in his hands, wound back on

User: "add a chain model thats wrapped around his torso and make him grab it when he uses his chains moves and make it stay in his hands for a
bit after using them and after 3 seconds he wraps it back around his body".

- **Worn**: over his off shoulder, across the chest and twice round him, the loose end swinging at his chain hand's hip. Glowing embers and
  small flames, blue in blue fire.
- **Only the Spirits have it** (user: "players with the ghost rider powers shouldnt have the chains when not transformed").
  `GhostRiderChainWear.there` says how much of it exists: it forges itself round him over ticks 40-88 of the change (from the loops to the
  loose end, its end white hot) and burns away the same way over ticks 6-42 of turning back, in his hand if that is where it is. A human has 0:
  nothing is drawn, posed or simulated.
- **Its moves need the Spirit** (user: "Only transformed"): Combo, Hook, Cyclone and Guard (on foot and from the saddle) start only with the
  whole chain on him, `GhostRiderChainWear.ready`: either Spirit, from the end of the change. As a human the keys cost nothing, start no
  cooldown and swing no arm; a grey line says to transform first. R held is still the Hellfire Breath, so for R the line comes when a short
  tap is let go. The HUD greys those keys out and shows R as the breath; the Left-Alt list darkens the names. His other moves stay at 60%.
  Judgement Day's ground chains are not his and stay.
- **Thickness** (user: "make the chains much thinner please, its way to thick right now"): every link is 40% of what it first was,
  1.1 pixels wide, with small flames to match, in `ChainMesh`. Worn links lie flat and edge-on by turns, set down on the surface of his
  leather or jacket (`GhostRiderWornChain.lay`). Past 14 blocks links grow with the distance, so there are fewer and they do not flicker.
- **Grab** 3 ticks (inside the wind-up, no move waits for it), **held** 60 ticks after the last chain move ends, **wound on** 18 ticks. A new
  chain move starts the three seconds again; one that comes halfway through the wind takes the chain from where it is.
- **Counts as a chain move**: the combo, the hook and what follows it, the Cyclone, the Guard, the lash and drag on a ride. Judgement Day's
  chains come out of the ground and are not his.
- **State**: `chainHold`, `chainAt` and `chainFrom` in `GhostRiderState`, run by `GhostRiderChainWear`; only their edges are synced. Death,
  logout, respawn, another dimension, the pillar and changing back put it on him at once.
- **Code**: `GhostRiderWornChain` (the winding, in body space, and `Rope`, the weighted length in his fist, which drags on the ground),
  `GhostRiderChainRenderer.loose` (from his body to his fist and on into the move), `GhostRiderMovePose.carry` and `grab`.
- No damage, cost, cooldown or key changed. His HUD bars are in the **Meter** style (they were Hairline).

### The skin and the transformation

- **Skin**: the user's pick, "Ghost Rider revamped" by Kill3rCreeper (planetminecraft.com/skin/ghost-rider-revamped/). `scratchpad/ghostrider_skin_v01811.js`
  makes the game's textures from it: the flat flames on the hat layer go (the 3D fire replaces them), plus glow, blue and bare-bone versions.
- **Timeline** (`GhostRiderConfig`, ticks): leather wraps on 0-46, face burns and melts 40-86, a held breath, the burst at 94, his moves are back at
  100, the blaze settles 116-138. 6.9 s in all. The **Half Spirit** starts at 34 (no leather): 5.2 s, moves back after 3.3 s.
  **Nightfall** (Half to full): 3.3 s, the flare as the leather closes at 46. **Back to human / sunrise**: 2.2 s and only for show; he is human (or Half) at once.
- He can walk and be hit throughout, with his full toughness from the first tick. A hit doesn't break it, H and the sunrise wait for it
  (`GhostRider.changing`), and death, logout or a portal settles it at once (`clearTransient`).
- **Client**: `GhostRiderChange` (cloth, melt, drips, burst), `GhostRiderFlames` (the skull fire, now 3D tongues that lean with him),
  `GhostRiderChangeView` (first person: heat and flames at the screen's edge, one soft flash), `GhostRiderRender.Anim` (what is on him right now).
  Almost all of it is drawn as geometry, so low particle settings lose nothing. While the blaze is up neither skull nor own head is drawn at full size.
- **Server**: `GhostRiderAbilities.tickTransformFx` / `tickRiseFx` / `backFx` play the sounds and the small camera shake (12 blocks).
- **Footage**: `docs/screenshots/v0.18.11/ghost_rider/change_*`, made by film harness part 5 and `scratchpad/ghostrider_change_film_v01811.js`.
