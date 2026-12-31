# S-tier toughness and free-flier fall damage (v0.18.7)

User: "i just want some of the other S tier powers to take 80% less damage such as Sentry/Void, Ghost Rider, Vision, Silver Surfer,
Doctor Fate, make all these powers also not take fall damage, powers that can freely fly shouldnt take fall damage. Make Sentry take no
fall damage".

Code: `combat/HeroToughness` (the 20% factor, `bypasses`, and the one `ALLOW_DAMAGE` listener holding the fall rules).
Tests: `HeroToughnessGameTests`, `HeroToughnessDifficultyGameTests` (the cut ratio per difficulty).

## The 80% cut

`HeroToughness.DAMAGE_TAKEN_FACTOR = 0.2f`, the same as `ThorPassives.DAMAGE_TAKEN_FACTOR` and the Kryptonian's. Each power already
cancels and re-issues its own hits (re-entrancy guard, difficulty scaling undone first), so each uses the factor as its **base** cut in
place of the smaller one it had. Never two base cuts on one hit. Armour and Protection still apply on top (the re-issued hit goes
through vanilla). `/kill`, the void and anything tagged `BYPASSES_INVULNERABILITY` are never cut.

| Power | Before | Now | When | Kept on top (the power's own moves) |
|---|---|---|---|---|
| Sentry | 70% | **80%** | whenever he holds the power | A Million Suns charge x0.5, Molecular Shield x0.6, Umbral Shroud x0.6 (merged) |
| Sentry, Void Form / takeover | 75% | **80%** | | same |
| Vision | 30% | **80%** | whenever he holds the power | Diamond Density x0.5 (90% in all); phased = nothing lands |
| Doctor Fate | 60% (helmet) | **80%** | helmet on or possessed (Kent with the helmet off has no powers and takes hits in full, as before) | Ankh Shield blocks the front; Ward of Order x0.7 |
| Ghost Rider | 0% (Chain Guard x0.5) | **80%** | the full Spirit (night). The host keeps only fire and fall immunity | Chain Guard halves what is left (90% in all) |
| Asta (v0.18.8 revamp) | A tier in every form (v0.18.7) | **per form**: Base 30% (a Super Soldier), Black Form 45%, evolved 55%, Devil Union 60% (A tier) | through `HeroToughness.registerTier("asta", ...)` | magic in a Black form lands at 0.2 (one wing) / 0.15 (evolved, Devil Union), one combined re-issued cut |
| Ghost Rider, Half Spirit | (new) | **60%, A tier** | the Half Spirit (by day), through `HeroToughness.registerTier("ghost_rider", ...)` | Chain Guard halves what is left (80% in all) |
| Silver Surfer | 90% | **80%** since v0.18.11 (user; kept at 90% until then) | whenever he holds the power | Cosmic Barrier soaks from the front; phasing = nothing lands |
| Adam Warlock | 75% | **70%** (v0.18.7, user: "Give him 70% damage shrug and S tier damage like superman and Thor"; not one of the 80% seven) | whenever he holds the power; his own `AdamWarlockDamage` cut (one base cut, `preDifficulty`), not `registerTier` | fire / lightning / magic / explosions x0.5 more (his cosmic absorption, kept); natural armour 20 / 8; the cocoon = nothing lands |

Weaknesses that still go through unchanged:
- All five: `/kill`, the void, `BYPASSES_INVULNERABILITY`.
- Doctor Fate: Death's door / possession death holds as before; a squad knockdown still ends the possession.
- Ghost Rider (v0.18.7 day and night, see `docs/GHOST_RIDER_REFERENCE.md`): at night the full Spirit can't die. A killing blow
  (after the cut) makes him a pillar of hellfire for 3 s (`GhostRider.hellfirePillar`: no hits land, no moves, monsters and bosses
  drop him), then he reforms on half his max health, no limit. By day the Half Spirit (60%, A tier) and the human (no cut) die
  normally, and the squad knockdown applies. `/kill` and the void always kill. The old v0.16.5 death save and lock until dawn are gone.
- No other power deals bonus damage to any of the five (Judgement Mark's +25% is his on others; kryptonite is Kryptonian-only).

## Difficulty: scaled once (v0.18.7 fix)

`Player#hurt` scales a mob's hit by the difficulty (Easy `min(a/2+1, a)`, Normal x1, Hard x1.5) **before** `ALLOW_DAMAGE` sees it.
A cancel-and-reissue cut calls `hurt` again, which would scale the cut share a second time. `HeroToughness.preDifficulty(entity,
source, landed)` takes that scaling back off, so the re-issued hit lands as exactly `scaled hit x factor`. Only players and sources
that `scalesWithDifficulty()` (mob hits) are touched. Every cancel-and-reissue cut on a player must send its amount through it (or its
own copy of the same switch). The same goes for any power's own partial cut, not just the tiers.

| Path | Before the fix | Now |
|---|---|---|
| `HeroToughness.cut` (every `registerTier` power: Luffy, Asta, Ghost Rider's Half Spirit; Asta's Black Form magic cut) | not undone | `preDifficulty` |
| `ThorPassives.onAllowDamage` (Thor) | not undone | `preDifficulty` |
| `KryptonianDamage` (the 80% cut) | not undone | `preDifficulty` |
| `SuperSoldierDamage` (the 30% cut and any other factor on the same hit) | not undone | `preDifficulty` |
| `GreenLanternAutoProtect` (Heat Shell / Blind-Side Guard re-issue) | not undone | `preDifficulty` |
| `AdamWarlockDamage` (v0.18.7: 70%) | already undone (own copy) | `preDifficulty` (same result; one switch now), in `HeroToughnessDifficultyGameTests` |
| Sentry, Vision, Doctor Fate, Ghost Rider full Spirit, Raven, Spin, Starfire, Arthur, ... | already undone (own copy) | unchanged |

Measured by `HeroToughnessDifficultyGameTests` (10-damage zombie hit, armour removed; health lost / vanilla's scaled hit): (v0.18.8: the Asta case now checks his Base, 0.70, the Super Soldier column.)

| Difficulty | A tier (Luffy, Asta v0.18.7, Half Spirit) before -> now | Thor / Kryptonian before -> now | Super Soldier (0.70) before -> now | Green Lantern Blind-Side (0.60) before -> now | Sentry, Vision (control) |
|---|---|---|---|---|---|
| Easy | 0.367 -> **0.400** | 0.200 -> 0.200 | 0.517 -> **0.700** | 0.467 -> **0.600** | 0.200 |
| Normal | 0.400 -> 0.400 | 0.200 -> 0.200 | 0.700 -> 0.700 | 0.600 -> 0.600 | 0.200 |
| Hard | 0.600 -> **0.400** | 0.300 -> **0.200** | 1.050 -> **0.700** | 0.900 -> **0.600** | 0.200 |

(Super Soldier on Hard took *more* than a plain player, 1.05 of the hit. Thor/Kryptonian on Easy happened to come out right for a 10 hit: the second Easy scaling of a share under 2 is a no-op.)

## No fall damage

The five: Sentry (any time now, was only flying/diving/takeover), Ghost Rider (host or Rider), Doctor Fate (helmet on or off now),
Vision and the Silver Surfer (already).

Free fliers audit (flying at will counts; gliding, leaping or timed moves don't):

| Power | Flies | Fall damage | Change |
|---|---|---|---|
| Thor, Kryptonian | always | none | left alone (their own code) |
| Saiyan, Adam Warlock, Cyborg, Starfire, Raven, Shazam (transformed), Vision, Silver Surfer | always | none | already, left alone |
| Iron Man (any suit), Nova (suited), Blue Beetle (suited), Falcon (in the gear) | the suit | none in the suit | already, left alone |
| Rogue (awakened) | awakened | none awakened (FALL_RESIST 100%) | already, left alone |
| Beast Boy flying / tiny forms | the form | none in the form | already, left alone |
| Green Lantern | with charge | none while charged, unless the player switched Fall Cushion off | left alone (the user's own switch) |
| Jetray, Stinkfly, Big Chill, Ghostfreak, Goop, Way Big | the alien | none | already, left alone |
| **Undead** | double-tap, any time | was only after a launch | **none whenever held** (falls no longer break his legs) |
| **Max Steel** | Flight mode | was a 2 s grace after Turbo Flight | **none while in Flight mode**; Base and the other modes still take falls |
| **Super Soldier (Worthy)** | lent Mjolnir / Stormbreaker in hand | was only while flying | **none while a lent weapon is in hand** |
| **Chromastone** | the alien (X) | was taken | **none as Chromastone** |
| **Buzzshock** | the alien (hold Shift+X) | only while flying / zipping | **none as Buzzshock** |
| **Hellflame (Endeavor)** | hold X, free | was taken | **none with the Quirk** (not while Erased) |
| Feedback | hold Shift+X, burns Charge | none while flying and until he lands | left alone: resource-gated, already covered |
| Explosion (Bakugo) | hold X, burns Sweat | a blast breaks the fall while he has the Sweat | left alone: the user's sweat rule |
| Zero Gravity | Float Self drifts, meter-gated | Light Feet below the meter threshold | left alone |
| Miraculous (Hawk Moth swarm flight, Queen Bee copter, Ryuko's special) | timed moves on cooldowns | reset during the move; safe landing after movement moves | left alone (not free flight) |
| Symbiote wings, Geokinesis / Pyrokinesis timed flights | timed (6 s and the like) | none / timed | left alone |
| Spider-Man, Moon Knight cape, Elytra | glide | taken | not included |

## Natural diamond armour (shared helper, v0.18.7)

`combat/HeroNaturalArmour`: any power can give its holder a full diamond set's worth of armour with no items worn.

```java
HeroNaturalArmour.register("thor", Thor::hasPower);   // key + predicate, once at init (re-registering replaces)
HeroNaturalArmour.has(player) / rule(player)           // on now? / which key gave it (tests)
HeroNaturalArmour.ARMOUR = 20, TOUGHNESS = 8           // the amounts (a full diamond set)
HeroNaturalArmour.ARMOUR_ID / TOUGHNESS_ID             // projecthero:hero_natural_armour / hero_natural_toughness
```

Every server tick a player for whom any registered predicate is true gets one transient +20 armour / +8 toughness pair; when none
is true it comes off. One modifier id, so two powers never stack. The list holds functions, not players: nothing to clear in
`ServerStateReset`. A power that already adds its own 20/8 modifiers should move to this (drop its own) so it isn't doubled.

## S tier: natural diamond armour, cosmetic suits (v0.18.7)

User: "S tier powers like Thor and superman should have 80% damage shrug and diamond level armour naturally and their Armours are
purely cosmetic besides the energy regen buff and not give any armour bonuses." Picks: S tier = Thor, Kryptonian, Sentry (and Void),
Vision, Doctor Fate, Ghost Rider's full Spirit, Silver Surfer (not Saiyan: it keeps its per-form toughness); the suits refill the
power's own meter 30% faster (`HeroNaturalArmour.SUIT_REGEN_MULTIPLIER = 1.3`). Registered in `HeroToughness.registerNaturalArmour`
(`HeroToughness.S_TIER` lists them). This reverses the v0.16.7 call (Thor / Superman "no built-in armour"): the user asked for it again.

| Power | Shrug before -> now | Natural 20 / 8 armour | Armour item(s) before -> now | Meter the suit boosts |
|---|---|---|---|---|
| Thor | 80% -> 80% | whenever bound and worthy (`ThorPassives.hasPowerOfThor`) | Thor's Armour (chest, greaves, boots; every look): 3/5/7 = 15 -> **0** | Storm Energy x1.3 with the **full set** (was any piece, x1.5) |
| Kryptonian | 80% -> 80% | while empowered (kryptonite takes it, as it takes the cut) | Superman Suit (chest + leggings): 7/8 = 15 -> **0** | Solar Energy x1.3 with the **full suit** (was +25% a piece). Sun mending kept |
| Sentry / Void | 80% -> 80% | whenever he holds the power | Sentry Suit (top + trousers): 8/6, 2.5 toughness -> **0** | Sun x1.3 with both (was x1.5). The suit's slower Void (x0.6) and mending kept: not damage reduction |
| Vision | 80% -> 80% | whenever he holds the power | none (the suit is drawn, no item) | skipped: no item |
| Doctor Fate | 80% -> 80% | helmet on or possessed (Kent with it off: none) | Helmet of Fate is not an armour item (0 points); the suit's 20/8 moved into the shared helper | skipped: Dominion is not an energy that refills (it is Nabu's hold) |
| Ghost Rider | full Spirit 80%, Half Spirit 60% (A tier) unchanged | full Spirit; the Half Spirit keeps the same built-in 20/8 it had (rule `ghost_rider_half`) | none (no jacket item) | skipped: no item |
| Silver Surfer | **80%** since v0.18.11 (user: "Lower his damage shrug to 80%, lower his regen to regen 1 all the time"; `SilverSurferConfig.DAMAGE_TAKEN`). The barrier's 40 points soak after the cut: about 200 raw damage (was 400) | whenever he holds the power (new; he still can't wear armour) | none | skipped: no item |

Kept on top: Diamond Density, Chain Guard, Ankh Shield, Ward of Order, Molecular Shield, Cosmic Barrier and the rest. Non-armour suit
effects kept: Superman Suit sun mending, Sentry Suit mending + slower Void, Fate's Regeneration I / Wither + Poison immunity (the power,
not an item). Old stacks need no migration: the armour values come from the item's default components (code), not saved data.
Tests: `HeroToughnessGameTests` (sTierHasNaturalDiamondArmour, naturalArmourOnlyWhileActive, thorAndKryptonianTakeAFifth,
sTierSuitsAreCosmetic, sTierSuitsRefillTheMeter30PercentFaster).
