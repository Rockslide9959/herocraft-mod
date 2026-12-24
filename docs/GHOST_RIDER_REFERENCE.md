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
| Human | H back (out of combat, no monster in 20 blocks) | the player | 60% | none | Yes, normally |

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
| Shift+C | Rider's Wrath: Strength II, 45 s | Judgement Mark (also still on Z until part 2) |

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
