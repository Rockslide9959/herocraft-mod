# Titan Shifter — reference (v0.12.32)

> **v0.18.11 (user: old strengths back):** health, armour, plates (35%), the Armoured Titan's x1.1 and every move are back at their
> numbers from before v0.17.7 wherever those were higher; Titan Arm 16, Crystal Blade 14, Steam 14 and Fastball 12 keep today's.
> Config v9 moves only numbers still at a v0.17.7 / v0.18.7 value. See [OLD_STRENGTHS_V01811.md](OLD_STRENGTHS_V01811.md).
> The two tables below are history.

> **v0.18.7 -- low end of A tier (user: "buff titans damage to be on the lower spectrum of A tier like cyborgs powers"):** every
> move damage default matched by role to Cyborg's kit (below Shazam's 17-20 / 40). Config v8 resets the damage keys only; health,
> armour, cooldowns, charges and shifting are untouched. The Emergency Titan is still 0.6 of everything, players still take x0.6,
> bosses still at most 6% a hit, Rage / Crystal Fists still +50% (so a signature in Rage is 45, Cyborg's Full Arsenal Nova).
>
> | Hit | Cyborg (same role) | Before | After |
> |---|---|---|---|
> | R punch / jab (x0.85) / Heavy Punch | Sonic Cannon 15, Punch 24 | 13 / 11 / 14 | 16 / 13.6 / 18 |
> | Shift+R Kick / Elbow / Roundhouse | Punch 24, Slam 18 | 14 / 14 / 14 | 17 / 17 / 17 |
> | Shift+R Fastball (a stone, x3 max) | Missile 5, Quick Cannon 8 | 11 | 12 |
> | G Heavy Smash / Uppercut / Ground Pound / Axe Kick | Slam 18, Charged Cannon 20 | 15 / 15 / 15 / 15 | 18 / 18 / 18 / 18 |
> | G Sweep Kick / Rock Scatter | Slam 18 | 12 / 12 | 15 / 15 |
> | X Leap landing | Slam 18 | 12 | 15 |
> | Z Stomp / Dropkick / Boulder Volley | Slam 18, Burst 24 | 13 / 15 / 13 | 16 / 18 / 15 (shrapnel half) |
> | Shift+X Shoulder Charge / Boulder Throw (signatures) | Nova 30 (45 in Full Arsenal) | 28 / 28 | 30 / 30 (shrapnel 15) |
> | N bite | Punch 24 | 15 | 18 |
> | Human: Titan Arm / Crystal Blade / Steam Burst | Cannon 15, Quick Cannon 8 | 13 / 12 / 11 | 16 / 14 / 14 |
> | Emergency Titan (x0.6) | - | punch 7.8, signature 16.8 | punch 9.6, signature 18 |
>
> Tests: `ConfigMigrationGameTests` (a v7 file's damage keys move to v8's, its other tuning stays).

> **v0.17.7 -- City tier:** every Titan hit into the City ranges (melee 11-14, abilities 11-15, signatures 25-30) and
> `TitanShifterConfig.MAX_HIT` 30 applied in `TitanCombat.scaled` after the type scale, Emergency factor and Rage / Crystal Fists,
> before the 0.6 player factor and the 6% boss cap (the N bite is capped too). Config v7 resets the changed keys.
>
> **v0.18.2:** the 30 cap is gone (user: "I want those gone aswell"), the bite included. The player factor and the 6% boss cap
> still apply. It was a static constant, never a config key, so no config migration was needed.
>
> | Hit | Before | After |
> |---|---|---|
> | R punch / jab / heavy punch | 20 / 17 / 35 | 13 / 11 / 14 |
> | Shift+R Kick / Elbow / Roundhouse / Fastball stone | 30 / 30 / 34 / 9 (x3 max) | 14 / 14 / 14 / 11 (x3 max) |
> | G Heavy Smash / Uppercut / Ground Pound / Axe Kick / Sweep Kick / Rock Scatter | 50 / 38 / 55 / 42 / 24 / 18 | 15 / 15 / 15 / 15 / 12 / 12 |
> | X Leap landing | 20 | 12 |
> | Z Stomp / Dropkick / Boulder Volley | 25 / 32 / 20 | 13 / 15 / 13 (shrapnel half) |
> | Shift+X Shoulder Charge / Boulder Throw (signatures) | 40 / 45 | 28 / 28 (shrapnel 14) |
> | N bite | 26 | 15 |
> | Human: Titan Arm / Crystal Blade / Steam Burst | 16 / 12 / 4 | 13 / 12 / 11 |
>
> Damage scale is 1.0 for every type now (Armoured was 1.1, Female 0.95). Toughness: health x0.8 (Attack 400, Armoured 640,
> Female 360, Beast 480); armour / toughness 16/6, 18/8, 14/4, 15/4 (was 25/8, 35/14, 20/6, 22/6), Armoured plates 35% -> 25%.
> A 14-damage player hit now loses roughly 40-50% to the armour (Armoured about 68% with its plates) instead of the old flat 80%;
> ordinary mobs still ignore the armour. Rage / Crystal Fists +50% still apply, capped at 30. The Emergency Titan stays at 0.6 of all of it.

> **v0.17.5 -- Titan charges (user):** `TitanCharges` (pure helpers) + `TitanShifterState.charges` / `chargeProgress` (codec keys
> `charges`, default -1 = "never set, read as full", and `charge_progress`; they share an inline `Extras` MapCodec with `emergency_until`
> and `flags` because the record codec was at its 16-field limit -- the NBT stays flat, old saves load unchanged).
>
> | Titan | Charges | Why |
> |---|---|---|
> | Female | 4 | lightest (450 HP, 12 blocks), hit-and-run shifting is her game |
> | Attack | 3 | the baseline brawler (500 HP) |
> | Beast | 2 | 600 HP + long-range boulders |
> | Armoured | 2 | 800 HP behind 35% crystal plates |
>
> Config section `charges` (`attackTitan`, `armoredTitan`, `femaleTitan`, `beastTitan`, `regenTicks` 1200, `regenInTitan` false).
> - **Gate:** a normal shift (H, Shift+G Bite Shift) needs >= 1 charge and spends one (`TitanCharges.spend` in `transform`, only once the
>   form is placed, so "no room" costs nothing). Steam no longer gates a normal shift (`energyNeeded()` removed; `energy.transformMinFraction`
>   is still in the file but not read). Steam stays the Titan's healing / limb-regrowth fuel, the Partial Shifting fuel and the Emergency gate.
> - **Regen:** one timer, 1200 ticks per charge, strictly sequential (`advance` pays at most one charge per 1200 ticks; spending from
>   full restarts it at 0). Stepped 20 ticks once a second in `tickCharges` (guarded by `LAST_CHARGE_STEP` against double ticks; cleared in
>   `clearSessionState`, which `ServerStateReset` calls). Runs in HUMAN and RECOVERING only; inside the form it pauses (keeps progress).
>   A tick counter, not a game time: survives relog / world switch, never runs offline. A charge coming back plays a chime + gold action-bar line.
> - **Emergency Titan:** H with 0 charges -> the hold (still 30% Steam and no exhaustion). Costs no charge but resets `chargeProgress` to 0.
>   The exhaustion penalty now only blocks another Emergency Titan (a charge still shifts normally) and keeps its Steam / healing effects.
> - **Death / respawn:** charges and progress are kept (copyOnDeath; `onPlayerRespawn` does not touch them). `grant` fills them, `revoke`
>   resets to -1. A serum re-forge clamps to the new Titan's maximum (never refills).
> - **HUD:** a pip row (`Charges [#][#][ ] 2/3`, the regenerating pip fills from the bottom) above Steam, and with one missing a
>   Hairline `Next charge [===--] 42s` under it (human form only; in the Titan the pip row stays, the partial pip dims). Human status
>   line: "Titan Shift Ready [H]" with a charge, "Hold [H]: Emergency Shift" / "Titan Form Exhausted" / "No Titan charges" without.
>   The picker's size line gives each Titan's charges.
> - **Command:** `/projecthero power tune titan charges <n> | chargetime <seconds> | status` (op 2), `TitanShifterCommand`.
> - **Tests:** `TitanShifterGameTests` `transformNeedsAndSpendsATitanCharge`, `chargesLetTheShifterTransformTwiceInARow`,
>   `chargesRegenerateOneAtATimeInSequence`, `chargeTimerRunsInHumanFormAndPausesInTheTitan`, `eachTitanHasItsOwnChargeCount`,
>   `chargesPersistAcrossSavesAndDeath`, `theEmergencyTitanCostsNoChargeButRestartsTheTimer`.

> **v0.13.10 -- aimed Punch / Heavy Smash:** `TitanCombat.aim` casts the rider's own look ray (they sit at the Titan's eyes and share the camera's rotation) against blocks and valid targets. Punch: `aimedFistTip` = shoulder (75% height) toward the aim point, capped at bodyHalf + reach + 3; `hitAimedFist` hits the union of the old `fistBox` and a capsule (`targetsAlong`, radius max(1.5, spread*0.8)) along shoulder->tip, each target once; FX at the tip. Heavy Smash: `TitanAbilities.smashPoint` -- the aimed mob/block within bodyHalf + 12 (+30% height); nothing under the crosshair = 6 blocks down the look ray when pitched up more than 10 degrees, else the old ground spot 3.5 ahead. Titan Kick and Stomp are unchanged (self-centred by design). GameTests: `punchHitsWhereTheShifterAims`, `heavySmashLandsWhereTheShifterAims`.
>
> **v0.12.43:** `TitanShifter.toggleRegen` (Shift+N, or plain N when no other power claims it, in HUMAN phase via `TitanShiftPayload.TOGGLE_REGEN`) flips `TitanShifterState.regenOff` (packed with the penalty into the `flags` codec int); `baseRegenActive` respects it. The Roar sends `TitanRoarSensePayload` (everything within `roarHighlightRadius` 50, `roarHighlightTicks` 200) to the roaring player only; `client.titanshifter.TitanRoarSenseClient` + `EntityGlowMixin` draw the blue (0x3C9BFF) outline.
>
> **v0.12.41:** the post-emergency HUD status is "Titan Form Exhausted" (lang key `hud.projecthero.titan_shifter.drained`), shown until the penalty clears at 100%.
>
> **v0.12.39 -- Emergency Titan:** `TitanShifterConfig.Emergency` (minFraction 0.30, holdTicks 100, durationTicks 2400, heightBlocks 7, strengthFactor 0.6, regenSlowdown 3, passiveRegenMinFraction 0.5). H with 30%..<100% energy and no penalty calls `TitanShifter.beginEmergencyHold`; `tickEmergencyHold` (HUMAN phase) spawns the electricity and, after 5 s, `transform(player, true)`; releasing H sends `TitanShiftPayload.EMERGENCY_RELEASE`. The form is a normal `TitanFormEntity` with the synced `DATA_EMERGENCY` flag: 7-block hit-box (the renderer scales by bbHeight), health/armour/toughness/speed x0.6, every hit x0.6 (`TitanCombat.scaled`, bite), pale texture built at runtime by `client.titanshifter.PaleTextures`. `TitanShifterState` gained `emergencyUntil` (0 = not in one) and `emergencyPenalty`; `tickTitan` reverts the form at `emergencyUntil`; every path back to HUMAN calls `state.endEmergency()`, which sets the penalty: `tickEnergy` refills 1/3 as fast and `baseFormRegenAmplifier` passive regen is off below 50%, until the bar is full (which clears it). HUD: a pale hairline bar above the title while in the form; status lines "Hold [H]: Emergency Shift" / "Drained". The corpse of an Emergency Titan is smaller and pale too. Corpse pieces now shrink to ~0 before they vanish.
>
> **v0.12.38:** the "Titan Shift Ready [H]" HUD text is yellow (same as "Revert Form [H]").
>
> **v0.12.36 changes (supersede below):** the Titan Serum uses a **golden apple** instead of the nether star. Changing back is instant: `TitanShifter.finishRevert` spawns a `TitanCorpseEntity` (sliced `titan_form_corpse` geo + atlas from `scratchpad/gen_titan_corpse.js`, plays `animation.titan.death`), ejects the shifter at the nape of the neck (up 0.42, back 0.28, Slow Falling 14 s) and the corpse steams every `corpseSteamTicks` (60) and dissolves over `corpseTicks` (1200): `TitanCorpseRenderer` hides one `piece_*` bone after another (order/timing in `TitanCorpseEntity`), shrinking and sinking each for 90 ticks first. The Titan takes no fall damage. Bite (N) also eats: food +8, saturation full, and `biteRegenPerSecond` 5 HP/s for `biteRegenTicks` 100. HUD shows Titan HP x / max.
>
> **v0.12.35 changes (supersede below):** new player skin (same rig; the Hardening recolour is derived from it). Base-form regeneration is **Regeneration II** and drains **1.5 Titan Energy/s** while it heals (recharge paused meanwhile, stops at 0). Leap while sprinting/running: horizontal 3.0 -> 6.5, vertical 1.26 -> 1.5 (`leapSprint*`). Roar: radius 12 -> 32 in a cylinder (12 below the feet to 12 above the head, so ground mobs are always inside), effects Weakness II 12 s, Slowness III 12 s, Nausea 3 s, Blindness 2 s, Mining Fatigue 3 s (bosses x0.25). Low-energy transform attempt shows red action-bar text "Titan Form exhausted, Recharge energy". HUD: borderless bars, yellow energy bar. Config version 4 migrates `baseFormRegenAmplifier` and `roarRadius`.
>
> **v0.12.34 changes (supersede above where they differ):** passive regeneration is base-form (human) only (Regeneration III, free); Titan has none. Ordinary mobs ignore Titan armour and hurt it (mobs targeting the shifter are re-aimed at the Titan). Hold Sprint 3 s while walking = run (x1.8). Squad-mates right-click to ride a shoulder (2 seats). N grab / N bite (26 dmg, 10 s) / Shift+N lower. Transform needs a full (100%) bar. HUD redesigned. Command: `/projecthero power grant titan_shifter` only.


> **v0.12.32 changes** (everything below is current): the body is now a regular player model (the supplied
> `aot/titanshifter.bbmodel` skin) scaled to 11 blocks — hit-box 3.67 × 11; **H** transforms / detransforms (the J key
> is gone); new key layout (X Leap, Z Stomp, Shift+X Roar, Shift+C Hardening); the **Titan Energy** bar (100 max, 90% to
> transform, emptied on reverting, +1%/s as a human, spent by a 3 HP/s base regeneration); the 60 s shift cooldown is now
> 0 (the bar is the limit). Assets come from `scratchpad/gen_titan_v2.js` (the old `gen_titan.js` generator is obsolete
> for the model/animations/textures but still owns the serum icon).

A Hero-Tier **Primary** power. Package `com.projecthero.mod.titanshifter`; client half in
`com.projecthero.mod.client.titanshifter`. Config: `config/projecthero_titan_shifter.json` (rewritten with any new
keys on every start).


> **v0.13.11:** the transformation bolt is its own entity type, `TitanShifterEntities.TITAN_LIGHTNING` (`TitanLightningBolt`, a visual-only vanilla bolt), drawn by `client/titanshifter/TitanLightningRenderer` -- vanilla's bolt geometry in golden yellow with ordinary translucency (vanilla's additive blend washes any tint to white against the sky). The Emergency Shift hold and the transform burst use yellow dust (`TitanShifter.YELLOW_SPARK` / `YELLOW_GLOW`) instead of electric sparks / end rods.

## Getting it

- **Titan Serum** (`projecthero:titan_serum`, recipe `PNP / MSM / PNP`: titanium-gold plate, netherite ingot, magma
  block, nether star). Using it calls `TitanShifter.grant`: `HeroTiers.claimPrimary(player, "titan_shifter")` (so the
  usual two-slot replace-the-oldest rule applies), sets `unlocked`, prints the hint. It does **not** transform the
  player (config `transformation.serumTransformsImmediately` can change that).
- Commands (op 2): `/projecthero titanshifter grant|remove|transform|revert [player]`, `spawn` (an ownerless test
  Titan), `status`; also `/projecthero power grant|remove titan_shifter`.

## Architecture

| Piece | Role |
|---|---|
| `TitanPhase` | `HUMAN, TRANSFORMING, TITAN, REVERTING, DEFEATED, RECOVERING` + `canGoTo` transition table |
| `TitanType` | `GENERIC_TITAN` — model/texture/animation names, size, stats, damage scale. **Add a constant to add a Titan.** |
| `data.TitanShifterState` | persistent + copyOnDeath attachment `projecthero:titan_shifter_state`, synced to the owner only |
| `TitanShifter` | the whole server API: grant/revoke, transform, revert, defeat, `forceEnd`, per-tick phase machine, join/respawn/logout hooks |
| `entity.TitanFormEntity` | the Titan: a `LivingEntity` (`noSave`, `noSummon`), GeckoLib `GeoEntity`, rider = owner |
| `TitanAbilities` / `TitanShifterAbilityManager` | the seven abilities and the slot bridge (router branch before Thor) |
| `TitanCombat` | targeting (no self / rider / squad / pets), damage scaling, AoE, foliage breaking, impact FX, camera shake |
| `TitanShifterDamage` | `ALLOW_DAMAGE`: the rider takes no damage while inside (void / `/kill` still work) |
| `TitanShifterConfig` | GSON balance config |

### Why the Titan is ridden

The shifter is the Titan's controlling passenger (hidden client-side by `PlayerRendererTitanMixin`, first-person hands
by `ItemInHandRendererTitanMixin`, sneaking cannot dismount — `PlayerMixin#wantsToStopRiding`). `isControlledByLocalInstance`
is `false` on the client, so **the server reads the rider's input** (`xxa/zza/jumping`, sent by vanilla for any passenger)
and drives the Titan through the stock ridden-mob path; clients only interpolate. Jump uses `LivingEntityAccessor`.
The seat height follows `visualScale()` (swelling during the transformation, shrinking on revert/defeat) so the camera
never floats over a small body. `TitanCameraMixin` pulls the third-person camera back and applies shake.

### Never persistent

The Titan is `noSave`; a logout / server stop runs `forceEnd` (rider put on the ground where the Titan stood, form
discarded); a join finding a non-HUMAN phase snaps the player to the ground; a Titan whose owner is gone or no longer
riding it removes itself after 30 ticks. So a reconnect can never duplicate a Titan.

## Controls

| Key | Action |
|---|---|
| **H** (`key.projecthero.power_select`) | Titan Shift: transform (human, needs 90% Titan Energy) / revert (Titan) — only sends a request. Shift+H (human) still opens the power wheel |
| **R** Ability 1 | Titan Punch — 20 dmg, 0.8 s. 3rd swing of a combo = Heavy Punch (35). **Shift+R** = Titan Kick (30, low wide sweep) |
| **G** Ability 2 | Heavy Smash — 1 s charge (slowed), 50 dmg in a 3.5-block area, huge knockback, 8 s |
| **X** Ability 3 | Titan Leap — ~3× jump (measured ~8 blocks up, ~20 forward), landing 20 dmg in 5 blocks, 5 s. **Shift+X** = Titan Roar |
| **Z** Ability 4 | Titan Stomp — 25 dmg, 6 blocks, 6 s |
| **V** Ability 5 | Titan Roar — 12 blocks, Slowness III + Weakness II 10 s, mobs thrown back and flee; bosses take 25% duration and no knockback; 15 s (shared cooldown with Shift+X) |
| **C** Ability 6 | Titan Regeneration — 10 HP/s for 10 s, 45 s. **Shift+C** = Titan Hardening — 60% less damage 8 s, crystal texture, 30 s |

## Titan Energy (v0.12.32)

`TitanShifterState.energy` (float, synced to the owner, codec default 100 so v0.12.31 saves start full). Config `energy`:
`max` 100, `regenPerSecond` 1 (human / recovering only, applied in whole steps every 20 ticks), `transformMinFraction` 0.9,
`baseRegenHpPerSecond` 3, `baseRegenEnergyPerSecond` 2 (a 10-tick step in `TitanShifter#tickBaseRegen`, only while the Titan is below
full health and energy > 0). `grant` fills the bar; `finishToHuman`, `forceEnd`, `revoke` and a join with a stale phase all zero it. The
HUD (`TitanShifterHud`) draws it under the status line with a white tick at 90%.

## Stats (`stats`, `resistances`)

500 HP · armour 25 · toughness 8 · knockback resistance 1.0 · speed attribute 0.45 (ridden ×0.55 ≈ 9 blocks/s measured) · step height 2.5 ·
11 × 3.67 blocks (a player's 0.6 × 1.8 hit-box scaled by 6.11; eye height 0.9 × height) · fall damage ×0.1 · fire ×0.2 · explosions ×0.5 · hits under 4 damage ×0.25. Damage vs players ×0.6; bosses
(max health ≥ 300, Wither, Ender Dragon) lose at most 6% of their max health per hit. The hit-box size is baked at
registration (restart to change).

## Effects

Transformation: a visual-only lightning bolt (no fire/damage), explosion-emitter + flash particles, bystanders shoved back
(no damage), foliage in the footprint cleared, camera shake. Footsteps are event-driven (every 5.5 blocks moved): sound, dust
in the block underfoot's texture, a small tremor for players within 40 blocks. Steam off the shoulders when transforming,
regenerating, hardened, low on health or recently hurt. Weak-block breaking by abilities is **off** by default
(`world.abilityBlockDestruction`); trampling foliage is on.

## Assets

`geo/titan_form.geo.json`, `animations/titan_form.animation.json` (idle, walk, run, punch, kick, heavy_punch, smash, stomp,
leap, landing, roar, hurt, regeneration, hardening, transformation, reversion, death), `textures/entity/titan_form.png` +
`titan_form_hardened.png`, `textures/item/titan_serum.png`. Model, animations and both textures are generated by
`scratchpad/gen_titan_v2.js`: a vanilla-layout player rig (`root > body > head / right_arm / left_arm`, `root > right_leg / left_leg`,
box UVs on the 64×64 skin, second-layer cubes inflated 0.25 / 0.5) drawn at `5.5x` (`TitanType#modelHeight` = 2 blocks); the skin is
copied byte-for-byte out of the `.bbmodel` and the hardened texture is a crystal-blue recolour of it. Animation convention: negative
X swings a hanging limb forward; position keyframes are in model px (×5.5 in game).

## Tests

`TitanShifterGameTests` (server): unlock once, the phase table, transform → real form entity → revert, ability routing +
cooldowns + punch damage, defeat → recovery lockout, forced end / revoke cleanup, refusal with no room / no unlock.
