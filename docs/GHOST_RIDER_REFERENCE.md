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
