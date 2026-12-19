# Saiyan design (v0.18.2)

> **v0.18.2:** the synthesised sound files described here are gone; their events play vanilla sounds now. See [SOUND_CLEANUP_V0182.md](SOUND_CLEANUP_V0182.md).

> **v0.18.7:** the Vegeta path (Kakarot's path or the Prince's, picked after Vegeta's trial; Galick Gun, Final Flash, Big Bang Attack, Blue Evolved, Ultra Ego, no Kaioken/Ultra Instinct) is in [SAIYAN_VEGETA_PATH_DESIGN.md](SAIYAN_VEGETA_PATH_DESIGN.md). Ultra Ego stacks: +5% Power and +2% toughness each, 10 max (+50% Power; shrugs off 70% bare, 90% at 10).

> **v0.18.7 damage:** matched to Thor (user: "keep it matching thor as much as possible"). Supers and form beams at 100% Power: strikes up to 30, areas and big hitters 45-60, Ultra Instinct / Ultra Ego 70-100; per-hit cap 60 (100 in those forms), `SaiyanKitConfig.MAX_HIT`. Older numbers below are superseded by `SaiyanKitSupers` / `SaiyanKitSignature`. Spirit Bomb and Final Flash unchanged.

Numbers: `SaiyanConfig` (body, Ki, unlocks), `SaiyanForm` (each form), `kit/SaiyanKitConfig` and `kit/SaiyanSpiritBomb` (moves).
Code: `Saiyan` (the API, the tick), `SaiyanForms` (H, the wheel, prices, unlocks), `SaiyanMoon` (tail, full moon), `SaiyanKit` +
`SaiyanKitMelee` / `SaiyanKitKi` (moves), `SaiyanAbilityManager` (keys), `SaiyanDamage` (hits taken).

## Keys (user approved, 2026-12-08)

| Key | Tap / hold | Shift |
|---|---|---|
| R | Saiyan Rush | Meteor Strike |
| G | Ki Blast Volley | Kamehameha (hold) |
| X | Instant Transmission; hold: travel menu | Afterimage |
| C | Kiai Burst | Earth Breaker |
| Z | Spirit Bomb (hold) | Solar Flare |
| V | Charge Ki (hold) | Destructo Disc |
| N | The Saiyan Look menu (v0.18.3): Saiyan hair on / off, tail loose / wrapped round the waist (remembered, everyone sees it) | - |
| H | next form; hold: form wheel | back to Base (in Base: the power wheel) |

No "form move": the user turned that down. Left click is the 5-hit combo; double-tap jump flies; double-tap sprint boosts.

## Power %

**v0.18.7 punch ladder** (user: "make ssb deal 15 damage per punch same as kryptonian"; they picked "shift the whole ladder"):
`PUNCH` and `FINISHER` x 15/12.6, so Super Saiyan Blue (80%) punches exactly 15 (the Kryptonian's 1 + 14) and every form moves the same
way. PUNCH = {25/3, 50/3} (was 7-14), FINISHER = {275/21, 550/21} (was 11-22); the second value is still twice the first (SSJ2's crit).
The I menu / Guidebook Forms tab prints each form's punch and finisher (`HeroPackGuide.saiyanFormLine`).

| Form | Power | Punch (was) | Finisher (was) |
|---|---|---|---|
| Base | 0% | 8.3 (7) | 13.1 (11) |
| Super Saiyan | 30% | 10.8 (9.1) | 17.0 (14.3) |
| Super Saiyan 2 | 45% | 12.1 (10.15) | 19.0 (15.95) |
| Super Saiyan 3 | 60% | 13.3 (11.2) | 21.0 (17.6) |
| Super Saiyan 4 | 65% | 13.8 (11.55) | 21.6 (18.15) |
| Super Saiyan God | 70% | 14.2 (11.9) | 22.3 (18.7) |
| Super Saiyan Blue | 80% | 15.0 (12.6) | 23.6 (19.8) |
| Blue Evolved | 90% | 15.8 (13.3) | 24.9 (20.9) |
| Ultra Instinct -Sign- | 75% | 14.6 (12.25) | 22.9 (19.25) |
| Mastered Ultra Instinct | 100% | 16.7 (14) | 26.2 (22) |
| Ultra Ego (no stacks) | 85% | 15.4 (12.95) | 24.2 (20.35) |
| Ultra Ego (10 stacks, +50%) | 135% | 19.6 (16.45) | 30.8 (25.85) |

Kaioken x1 / x10 / x20 9.6 / 12.1 / 12.9, Blue Kaioken 15.8 (by their Power). The apes have their own ranges (`SaiyanApe`). Nothing comes
near the 60 / 100 caps (a fused Mastered UI finisher is 30.1, a 10-stack Ultra Ego one 30.8).

A move's damage sits in a fixed range: Base is 0%, Mastered Ultra Instinct 100% (`Saiyan.powered`). Nothing multiplies it.
Punch 8.3-16.7 (finisher 13.1-26.2; v0.18.7, was 7-14 / 11-22, see below), Rush 20-40 in all, Meteor 18-36, blast 4-8 each, full Kamehameha 30-60, Kiai 10-20, Earth Breaker
16-32, Destructo Disc 14-28, full Spirit Bomb 500-1000 (v0.18.3, user: was 100-200; half with no life around, bosses take all of it, no cap).
Knockback grows up to 60%. An SSJ2 crit is the punch's 100% value. A Potara fusion's +30% Power isn't clamped, so a fused Mastered
Spirit Bomb goes past 1000 (left as it is). Spirit Bomb cooldown: 3 min (`SaiyanSpiritBomb.COOLDOWN` 3600; v0.18.7, user: "increase the
cooldown on spirit bomb to 3 minutes", was 60 s), a fizzle half (90 s), let go too early 2 s. A compiled-in constant, so existing worlds get it.

## Ki

**Drain only (v0.18.5, user picked "Drain only, moves free too")**: entering a form, skipping on the wheel, moves and Mastered's dodges cost nothing; only a form's drain spends Ki, so Ki is purely how long you can stay transformed. A draining form is refused only on an empty bar (under 1 Ki, `message.projecthero.saiyan.form_empty`), or it would end at once and lock them out. The UI 30% Ki / 38% health entry rule and Mastered's full refill stay. (Before: only forms spent it: entering, skipping, drains, Mastered's dodges, user 2026-12.) Moves, flight and the Great Ape's moves are free and work
at 0. 100, up to 200 with Zenkai (v0.18.5, user: the bar was 200/300; every Ki number below was halved with it, so forms last as long; Zenkai kept at +5 up to +100, and old saves keep their bonus as it was). +2 a second in Base and Full Power only. V charges 8 a second in all (v0.18.8, user: "set it to 8 ki per second please"; was 6.25, so 50 in 6.25 s and the 100 bar in 12.5 s; 10.4 a second with the outfit). At 0 in
a form: Base and Exhausted for 15 s (Slowness I, Weakness I, half regen, the panting pose), and (v0.18.3, user) no transforming at all
for 30 s (`SaiyanConfig.KI_OUT_LOCKOUT`; the HUD title reads No forms with the clock, the wheel shows the time left); after -Sign-,
Mastered or Ultra Ego the staged 5-minute recovery instead (see the Ultra Instinct section). After the 15 s you move and fight normally. **Battle Hunger** +1 a melee hit, +2 a finisher; in a form at most once every 2 s, or constant hits would outrun every
drain. **No fall damage (v0.18.3, user)**: none at all, from any height, in any form, the Great Ape included (`SaiyanDamage.allowDamage`;
it used to be under 20 blocks, or in flight and moves). **Zenkai**: under 10% health in a fight, then 10 s without combat: +5 max Ki, 10 min cooldown.

**Exhausted pose (v0.18.3)** (`SaiyanKitPose.spent`): doubled over, both hands braced on the front of the thighs (each arm aimed at its thigh every frame, so the breathing lifts the shoulders and never moves the hands), heavy panting, head hung, a slight whole-body sway (`rotate`); walking blends into a bent trudge with a shorter stride. Eased per player (in ~0.7 s, out ~0.6 s; jumps and swings ease too). Never in the first-person hand. The arms used to hang detached because `SaiyanKitPoseMixin` ran before `HumanoidModelMixin`'s torso reset, which undid half of `HipBend`; the mixin is now listed after it, and the reset itself now runs at `setupAnim` HEAD, so mixin order no longer matters for any pose (it had the same effect on Gambit's throws and dodges).

## Forms

| Form | Power | Less damage | Entry Ki (v0.18.5: all 0, the old price in brackets) | Ki/s | Extra |
|---|---|---|---|---|---|
| Base | 0% | 25% | - | - | |
| Kaioken x2 / x3 / x4 / x10 / x20 | 15 / 25 / 35 / 45 / 55% | 25% | 0 (3; enter at x2) | 1 / 2 / 3 / 5 / 8 | 0.5 / 1 / 1.5 / 2.5 / 4 HP/s (never under 1 heart), speed +10/20/30/40/50%, 6-hit Rush, -30% Rush cooldown |
| Super Saiyan | 30% | 40% | 0 (6) | 0.5 | 50% knockback resistance, blasts 25% faster |
| Full Power | 35% | 45% | 0 (3) | 0.125 | the same, and Ki regen |
| Super Saiyan 2 | 45% | 50% | 0 (9) | 0.75 | lightning to 3 enemies (40%), 15% crit |
| Super Saiyan 3 | 60% | 60% | 0 (15) | 1.125 | Dragon Fist |
| Super Saiyan 4 | 65% | 65% | 0 (15) | 1.25 | tail needed; claws, 10x Kamehameha, +8 armour, 1 HP per 2 s near an enemy |
| God | 70% | 70% | 0 (12) | 1.25 | Ki attacks ignore 40% armour, 1 HP per 1.25 s, hidden from mobs past 16 blocks |
| Blue | 80% | 80% | 0 (4.5) | 1.5 | piercing volley, wider Kamehameha, cooldowns -15% |
| Blue Kaioken | 90% | 80% | 0 (4.5) | 2 | 1.5 HP/s, cooldowns -40%, speed +30%, no healing |
| UI -Sign- | 75% | 60% | 0 | 2 | 85% dodge; Ki left as it is on entry (v0.18.5) |
| Mastered UI | 100% | 80% | 0 | 2.25 | Ki filled to the full bar on entry (v0.18.5); 100% dodge (free since v0.18.5; was 1.5 Ki each) with a counter punch, 8-hit flurry, Silver Dragon Flash |

- **Less damage** (user: S tier; Base about a Stand or Super Soldier, Blue = Thor, both UIs near unbeatable): everything but the void and
  /kill, before armour, in `PlayerSaiyanToughnessMixin` (`actuallyHurt`, so once a hit even when rules re-issue it). Great Ape 50%,
  Golden 65%. Kaioken's burn isn't a hit and isn't cut. History: the v0.18.2 retune lowered these to 10/20/22/27/35/38/45/50/40/60/60,
  apes 30/38; v0.18.3 puts the Dec 8 values back (user compared Saiyan with Thor and Kryptonian, 80% flat each) for a playtest. Damage may be buffed later.
- **Price** (v0.18.5: always 0; `SKIP_KI` is 0 too) = the entry Ki of every form climbed, +6 for each one skipped that isn't mastered (v0.18.5; was 12) (Kaioken I/II once III was used, Full
  Power, SSJ2 once SSJ3 is unlocked, God once Blue is). Another line is priced from Base. Stepping down a line is free, no burst.
- v0.18.2 (user: "lower the initial transforming ki cost"): every entry cost about 40% lower (was 10/20/30, 20, 10, 30, 50, 50, 40,
  15 x4, Golden Ape 60; skip +20). The drain is unchanged. -Sign- and Mastered set Ki to at least 55% / 60% of the bar on entry (never
  lower it), "so that you can actually use these transformations for a substantial amount of time"; they are never refused for Ki.
- **Entering** (not stepping down): a 4-block shockwave and 1 s without harm, at most once every 10 s.
- H from Base starts the line last picked on the wheel; before any pick Kaioken, then Super once unlocked. -Sign- opens from Base or any
  form under 30% health (v0.18.2: Blue first is no longer needed; the trial still only runs once Blue is unlocked), and H goes for it
  then; Mastered needs -Sign-.
- Logout and a new dimension keep the form; death ends it and fills the bar. Losing the power keeps every unlock.

**Unlocks (v0.18.5 rules; existing unlocks are never taken away).** Each "time" is time in that form (`SaiyanForms.master`), and a flicker counts toward none. SSJ: 15 min as a
Saiyan (`T_SAIYAN`), then under 25% health in a boss fight, or a pet or squadmate dies within 16 blocks while in a boss fight. Full Power: 1 min in SSJ
(user: "1 minute"), then 100 kills (monsters or players) in it (`KILLS`). SSJ2: 15 min in SSJ, then the Wither falls to you in SSJ. SSJ3: 30 min in SSJ2,
then charge (V) a whole minute without a break in SSJ2. God (v0.18.5): needs SSJ3, then the Ritual Beacon cutscene (the Divine Ki Core was removed). Blue (v0.18.5):
30 min in God, then a stronger foe hits you to half health in God (the awakening cutscene, see below). Blue Kaioken: 15 min in Blue (`BK`; a save that had
it under the old Blue + Kaioken III rule keeps it, `M185`). -Sign-: the secret trial below, now 20 s at or under 25% (5 hits kept). Mastered: 500 dodges in -Sign-.
**The apes (v0.18.5 phase 3).** Every ape lasts 3 minutes; neither ape uses Ki (no entry cost, no drain, and the Ki-out lockout never blocks the moon or the Power Ball; changed in v0.18.5 at the user's request). The full moon
only brings the Great Ape from Base (Golden from the moon is gone), and the first one can't be resisted. Its end puts the Great Ape on the form wheel (`apew`).
Picking it opens the Power Ball minigame (client: `PowerBallScreen`, a moon/Power Ball running round a ring, Space on the mark 3 times, faster each hit, one miss
= a 15 s wait) and a win plays the Power Ball cutscene (`SaiyanScenes.APE`: the ball in the hand, thrown up, bursts into a moon, red eyes, the growth, the roar).
Golden: 5 Great Apes (`apen`) + Full Power + SSJ3, then the Great Ape picked while in Full Power: the cutscene goes on (`APE_GOLD`: the moon turns gold, the fur
flares). After the first Golden, a Great Ape can hold Shift+V 20 s to turn Golden. SSJ4: the 6th Golden Power Ball (5 in `goldn`) goes on again (`APE_SSJ4`: the beast
shrinks back into Super Saiyan 4). Surviving a Golden no longer unlocks SSJ4. Counts are kept for good. A scene cut short after the change keeps what it reached.

**The fight for control (`SaiyanApeControl`).** Right after the change (after the cutscene) and every 60 s the beast surges. v0.18.7 Chain Break (user: "having it
be based on audio isnt good, make it something else ape themed"; picked Chain Break, Easy) replaced the v0.18.5 Space-on-the-heartbeat tug-of-war: 3 chains on the
beast's wrists to break in 12 s. The client sends every left/right (A/D) press (`APE_PULL`, arg 0/1); the server judges it: the other arm from the last pull +18
strain (6 pulls a chain), the same arm nothing, presses under 2 ticks apart count once. A padlock on the chain warns for 8 ticks (0.4 s), then is red for 12; calm
spells are 30-55 ticks (the first 30 into the surge, and at least 10 after each break). A pull while red (past a 3-tick lag grace) snaps the chain back 34 and keeps
the lock red 8 more ticks; it never undoes a broken chain. All 3 = held on; time up first = control lost: the server drives the ape (Hulk rampage aim + launchSelf walk,
its own stomp/pound/blast/leap moves) at the nearest living thing within 40 blocks, players and pets included, until its 3 minutes are up, no second try. Players within
64 get a warning. Tuned in a simulation (careful player, 3-3.5 presses/s with human reaction and lag: ~90% wins; ignoring the lock ~20-40%). Client
(`ApeControlClient`): blood-red throbbing edges and the pale moon as before; under them the two furred fists in iron cuffs with the 3 chains strung between them (the live
one sags less as it tightens and shakes; broken ones hang as stubs, shattering into flying links), the padlock sliding along it (dark iron, amber flashing "!" + "Ease
off!", red glow + "STOP!"), the strain bar, the two key caps (the next arm bobs, both crossed red on the lock), "Chains broken: n / 3" and a time bar. Readable with the
sound off: chain rattles, growls, roars and the chest-beat are flavour only. Movement keys are dropped during the surge; lost = "CONTROL LOST" + time left, forced
third person, keys dead.

**Ape moves (v0.18.5).** Z = Mouth Blast (moved from Shift+G): hold to charge, let go to fire; the beam reports to BeamClash every live tick, so it clashes with Kamehamehas and other beams. 30-60 by Power (Great Ape 45, Golden 49.5 in its gold colour, plus the gold explosion 19.8 within 5), 12 s. Shift+Z = Ape Stomp: both feet, 18-36 by Power within 3 blocks (27 / 29.7), then a shockwave ring rolls out to 12 blocks over 0.6 s and hits everyone on the ground once for 75% of that (20.25 / 22.3), knockback 1.6, lift 0.6, Slowness II 2 s; 10 s. R Stomp, C Ground Pound, X Leap and V Chest Beat are unchanged. Shift+G is free.

**Flickers (v0.18.5).** SSJ into SSJ2, SSJ2 into SSJ3 (only until the 30 min in SSJ2 are done, after that the charge is SSJ3's own unlock), God into Blue, each only
while the next form is locked: charge at a full Ki bar for 20 s without a break and the next form takes over for 20 s (its burst and look), then they drop to
Base and wait 60 s (`FLICKER`, `FLICKER_FORM`, `FLICKER_CD`). The HUD shows "<form> (flicker)" and the time left. The form wheel has a "Next forms" panel on the left
with every next unlock, its progress (time left, kills 37 / 100, dodges) and the flicker line. Op test: `/projecthero power tune saiyan unlock <form>` (God and
Blue play their cutscene every time) and `lock <form>`.

**God ritual + Blue awakening (v0.18.5).** Both run on the shared cinematic camera (`cinematic/Cinematics` server, `client/cinematic/CinematicClient`):
a script of eased camera keys (`CameraKey`, `CinematicScript`), letterbox bars, HUD off, the player held, flying and unhurt; it ends cleanly on
death, logout, a dimension change or server stop (`ServerStateReset` clears it). Gates live in `saiyan/scene/SaiyanUnlocks` because the unlock
rules are still being talked over.
- **Ritual Beacon** (Beacon centre, Gold Block corners, Blaze Rod sides): right-click needs 5 helpers within 20 blocks of it (players or tamed
  pets, the Saiyan not counted) and `canStartGodRitual` (for now: Super Saiyan unlocked; TODO SSJ3). Too few: the action bar count, the 20-block
  ring for 5 s and a gold mark over each helper that counts; nothing used up. Already God: says so. 45 s, 10 shots (`SaiyanScenes.GOD`);
  cut short, God is not given.
- **Blue**: `SaiyanConfig.SSB_TICKS` (30 min) on God's clock (`SaiyanForms.T_SSG`), then any hit from a stronger foe (`Saiyan.isStronger`:
  a boss, or 1.5x your max health) that leaves you alive at or under half health while in God starts the scene at once. Shot 1 is that
  hit: thrown 3.5 blocks back onto one knee, facing the foe. Hostile mobs (and the foe) within 20 blocks are frozen (NoAI, their blows
  and projectiles cancelled) until the explosion, which throws them back, then held again until the end. You keep your health. 50 s,
  10 shots; nothing breaks, no player is hurt. Cut short, Blue is still given.
- H and the wheel step as before (no new order). God and Blue keep their numbers.
- **Look and sound (polish, v0.18.5).** Clouds are vanilla-style (`client/saiyan/scene/SceneClouds`): the game's own `clouds.png` pattern,
  12-block cells 4 thick, flat vanilla shading, opaque and depth-writing so the sunbeam and flashes never show through. Gold then red (God), storm
  grey (Blue); they roll in, open round the player and are blown out by moving, never fading. God has two dense decks (32 and 52 above the
  anchor, every cell or any neighbour filled) so the sky is full. The sunbeam is soft: four nested low-alpha cylinders fading to nothing at the
  top plus five thin drifting shafts, dimming further once the aura lights, so the player and aura read. The giant auras are the real in-game
  aura scaled up (`SaiyanSceneFx.auraScale`, applied in `SaiyanAuraRenderer.render`): the God ritual's SSJ aura grows to x8.5, the God aura
  round the orb x4.6, the Blue dome x3.6 from the feet. Colours only ever crossfade (`SaiyanAuraStyle.lerp`): God gold -> red over 16 ticks
  at the orb; in Blue the God-red aura crossfades straight to the strain's green (`STRAIN_GREEN`, colours shot +30..+100 ticks,
  `SaiyanSceneFx.greenMix`) and stays green across the cut to the explosion -- no palette run, no blue flash. From 8 ticks in the hair takes
  the Blue shape in God's crimson (`hairLook/godHair`), turning Blue at the explosion.
  Then the crystal shell (`SceneShell`): the player's own skin (read back from the GPU, `PotaraClient.read`) painted a deep blue (0x1E5A80)
  on every texel of the model, with a fullbright additive eyes pass of 0x5A8CC0 over exactly the covered texels (base and overlay parts) that
  outweighs face shading -- it reads as the reference shards' glowing light blue (~0x78E6FF lit, ~0x6CC2FF shaded); two scaled faint additive
  copies make a soft halo, it pulses gently while whole, the shards glow white -> 0x88E2F5 and fade, and the hair's scalp patch stays off
  while the head is covered, swapped in through `SaiyanShellSkinMixin` -- so it is the exact model silhouette, as if painted, no
  box, no inflation, no z-fighting -- and drawn fullbright while on (`SaiyanShellLightMixin`), the hair flat crystal too. From B_CRACK the
  texels clear from the feet up over B_SWEEP (110) ticks, hair last, each revealing the skin while a shard flies off.
  During your own cutscene any other entity between the camera and you is not drawn (`CinematicClearViewMixin`).
- **Sound (v0.18.5, user: real sources only, no voices, no silence, more aura).** Each scene has ONE mixed stereo track made by
  `scratchpad/saiyan/scene_mix.js` from real audio only: music edited from voice-free instrumental stretches of the three reference videos
  (God: Battle of Gods' ritual cue slipped so its flash hits the God reveal, then its closing bars; Blue: the ritual's building middle under the
  strain, Broly's quiet bars under the shell, Resurrection F's reveal theme), long equal-power crossfades; under it the shipped
  `cut_aura_loop` / `cut_charge_loop` / `cut_beam_loop` as continuous beds of overlapping random grains (no loop points; the aura
  low-passed at 2 kHz to drop its repeating whistle), swelling with the aura; cut_* flares on every growth, whooshes on the camera moves,
  the kame whine into the change / explosion, Broly's boom plus cut booms, and Resurrection F's crystal cracks per chunk at varied pitch.
  Every source window was checked for speech (System.Speech dictation over 2 s windows, calibrated on TTS speech in noise: real speech 0.85-1.0,
  noise/music false hits <= 0.64) and by spectrogram; never use v1 94-96 / 113-117 s, v2 8-36 / 52-74 / 80-82 s, most of v3, or cut_sb_*,
  cut_charge_start, cut_dash_2, cut_flurry_1 (possible yells). Two-pass loudnorm to -15 LUFS / -1.5 dBTP. `client/saiyan/scene/SceneScore` plays
  it (SoundSource.PLAYERS, streamed) from the scene's start for the Saiyan and anyone within 80 blocks (full volume within 24, by hand since
  it's stereo); cut short it fades in 0.5 s. The server cues play nothing (`SaiyanForms.burst(p, form, false)` keeps the ritual's SSJ burst
  silent). Change a timing in SaiyanScenes -> change it in scene_mix.js and re-run it.
- Op test: `/projecthero power tune saiyan cutscene god|blue|stop`. The old charging circle, the 5-minute Blue clock and the Divine Ki
  Core were removed (a Core left in an old world's chest disappears).

**Saving.** `SaiyanState.progress` is a map (unlocks, clocks, Zenkai, tail), so a new one needs no codec field. Keep its keys short: it is
re-sent with the bar.

**Commands (ops):** `/projecthero power tune saiyan unlock_all | reset | form <key> | ki <n> | zenkai <0-100> | tail on|off | rest`.

Films: `sh scratchpad/v0182/saiyan_forms/film.sh`, in `docs/screenshots/v0.18.2/saiyan_forms/`.

## Flight speeds (user, 2026-12-08)

Blocks a second, final: walking bonuses do not stack. Cruise is 15 in every form. The numbers live in `flight/FlightSpeeds` (`FLIGHT_SPEEDS.md`).

| | Base | Kaioken x2 / x3 / x4 (x10, x20 as x4) | SSJ | Full | SSJ2 | SSJ3 | SSJ4 | God | -Sign- | Blue | Blue Kaioken | Mastered |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| Sprint | 45 | 47 / 49 / 51 | 49 | 50 | 53 | 56 | 59 | 62 | 63 | 65 | 68 | 70 |
| Boost | 65 | 68 / 71 / 74 | 71 | 74 | 78 | 84 | 89 | 94 | 96 | 100 | 105 | 110 |

**Boost**: press sprint twice while sprint-flying (toggle-sprint too). It lasts until sprinting or flight stops.

## Instant Transmission and Ki Beacons (`saiyan/beacon`)

- **Tap X** (fires on release; 8 ticks or more is a hold): 100 blocks along the look. A creature: behind it. The side of a block with room on
  top: onto it. Nothing: mid-air, flying. Never into blocks, the void, harm, or chunks that aren't loaded. 8 s cooldown.
- **Hold X**: online squadmates and usable beacons, any distance and dimension. 2 s channel (`KiTransmission.tick`); damage or moving 0.6
  blocks breaks it for free. Then 30 s of its own cooldown. The client sends only an id; the server checks at the pick and at the jump.
- **No place limits (v0.18.3, user: "make it so that i can tp in battle or trials or whatever, dont limit it")**: in or out of raids,
  events, boss arenas, the mod's dimensions, the dragon fight, any distance. Leaving the Trials of Mars this way counts as leaving them
  (`Trials.leaveByPower`: "left" for a champion, a surrender otherwise; the match goes on for the rest); a Shazam journey or the Ancestral
  Plane ends as if woken; the Hulk's mind, Asgard's trial and a Galactus cutscene end on their own when you're gone. The one thing it won't
  do is arrive inside someone's private realm (the Trials prison, a mind, a plane, the Rock of Eternity): those throw strangers out to
  spawn. In the air and not flying, the pick starts flight so you can hold still. Being knocked down or asleep still stops it.
  No air: a second click (a question, not a block).
- **The "can't teleport at all" bug (v0.18.3)**: the menu refused anyone `EventManager.forPlayer` returned, and an event remembers every
  player who was ever near it until it ends, wherever they are in the dimension. Walking past one raid or street crime locked the menu
  until it finished. Gone with the place limits; `SaiyanTravelGameTests.anOldEventFarAwayDoesNotBlockTravel` reproduces it.
  A second cause, found while filming: surrounded by mobs, their shoving moved the Saiyan past `TRANSMIT_STILL` (0.6) without any
  damage, so the channel broke mid-fight. Now under `TRANSMIT_JOSTLE` (0.1 a tick) is being jostled and the anchor moves with them;
  a step (0.2+ a tick) or a jump still breaks it (`jostledByMobsKeepsTheChannelButAStepBreaksIt`).
- **Passengers (v0.18.3, user)**: squadmates (`Squads.areAllies`) within `TRANSMIT_CARRY` (2 blocks) when it fires go along, on the menu
  jump and the X tap alike (`SaiyanKit.transmit` -> `passengers`/`bring`). Alive, not spectating, not riding or ridden. Each gets a free,
  floored, non-overlapping spot within 1.2-2.8 blocks of the Saiyan (left behind with a message if none), the same vanish/appear sound
  and burst at both ends, fall distance reset, and Slow Falling when the Saiyan arrived hovering. Their own `/herolock` refusal (the
  `changeDimension` mixin) keeps just them home; if the Saiyan is refused nobody goes. Squadmates moving doesn't break the channel.
  No pickup ring during the channel (kept the screen clean). Test: `squadmatesWithinTwoBlocksComeAlong`.
- **Ki Beacon**: `KiBeacons` (saved with the Overworld, so unloaded ones are listed). 16 a player, names up to 24 letters. The owner and
  their squad travel to it; only the owner or an op renames or breaks it. Explosion-, wither- and dragon-proof; pistons can't push it.

## Destructo Disc

Raised for 14 ticks, thrown at 2.5 blocks a tick for 40 blocks. Pierces everyone, stops at solid blocks, cuts leaves and plants (not
saplings or young crops; needs mobGriefing). A hit cuts a Great Ape's tail. 10 s cooldown.

## Hero landing (tester note)

`HeroLandingStyle.SAIYAN` (id 40, FIST pose, CRATER element, 18-tick hold), registered on `Saiyan::isFlying`. The shared system
gives the shockwave, crack, dust, thud and shake; `saiyan/SaiyanLanding` adds a Ki flash + fast shockwave + vertical ring,
scorch/crack crater, block chunks, a dust wall and gold Ki motes. Base: white core, gold edge. Super Saiyan: full gold, x1.6
size, a second slow golden wave, a rising aura column, sparks, the transform-burst sound, a gold vignette and a 25% heavier shake.

## Tail

User (round 2): "make it smooth and round like Spider-Monkey's tail and give it the same reaction rules".
`client/saiyan/SaiyanTailRenderer` (drawn from `SaiyanLayer`, so never in first person; ticked for every Saiyan in view from
`SaiyanVisualsClient`). Physics = Spidermonkey's spring chain, now shared as `client/render/SpringTail`: 7 world-space links
(Spidermonkey's lengths x0.9, about 17 px) from the lower back (body bone (0, 10.6, 2.0) px), springing toward the shared
`MONKEY_IDLE` / `MONKEY_WALK` rest shapes (low out behind, curling up into a hook; trailing and swaying with the walk cycle when
moving, slow idle sway standing), lagging and swinging on turns, loose and streaming when falling fast, gliding or flying
(Spidermonkey's web-swing rule), kept 3.1 px behind the back and legs and out of blocks. Crouching leans the root with the body
(Spidermonkey's rule; the old waist wrap is gone). Mesh = `client/render/TubeMesh`: a Catmull-Rom curve through the links,
4 samples per link, 10-sided rings with real normals, rounded tip; radius 1.1 px at the root -> 0.6 px -> a fuller 0.82 px tip,
plus a soft fixed fur mottle in the vertex colours and a lighter tip tuft (no translucent shell: it read as a grey outline). Colour eases over ~1 s:
Base brown `#6B4423`, Super Saiyan gold `#FFCF3A`, Ultra Instinct silver `#CDD6E2`, transformed tails glow. Kaioken leaves the tail its form's colour (v0.18.2; only the aura and body glow go red).

Hair height (v0.18.2 play-test, "theyre bigger than the players head"): `SaiyanHairRenderer.squash` brings Super Saiyan, Blue and SSJ2 down to
about God's 7 px above the scalp and 1.5 px past each side of the head; SSJ3/SSJ4 a little. God and Ultra Instinct untouched.
Footage: `docs/screenshots/v0173/saiyan_tail_v2/`.

**v0.18.7 idle poses + flight** (user: "give the tail multiple idle poses when unwrapped and also when the player is flying the tail does this
awkward pose, please fix that"). `client/saiyan/SaiyanTailPoses` gives the loose tail its rest shapes; the spring chain is unchanged.
- **Idle set** (standing, hovering): **hook** (the old curl), **S-curve** (a lazy S rolling slowly sideways), **droop** (low, with a quick
  tip flick every ~2.6 s), **alert** (raised question mark), **swish** (low, a big slow side-to-side). Each player holds one 4-9 s, then
  blends to another over 1.5 s; the order, holds and sway phase come from a seed off the UUID, so two Saiyans never move in step.
  Riding, only hook and alert (they stay up off the mount).
- **Walking** blends to the old trailing walk shape; **sprinting** swings it wider and adds a quick swish. **Hurt**: a tuck down behind the
  legs and a stiffer spring for the hurt flash.
- **Airborne** (flying, falling, gliding, swimming): a trail along the wind (opposite the travel, smoothed, from the position change so
  other players' tails get it too), out of the back first, waving across faster and wider with the speed. It takes over from the idle set
  as the speed rises: hovering is the idle set, slow flight part-trailing, fast flight fully trailing over the legs.
- **The awkward flight pose** was the old loose rule: any flight made the spring soft and gravity 3x, so a hovering tail hung straight
  down between the legs, and the chain ran in the upright body's frame while the body leaned, so the keep rule guarded the wrong place.
  Now `SpringTail.pitch/offY/offZ` put the chain in the leaned body's frame (`FlightPoseHelper.lean`, vanilla's swim rotation and
  shift); zero for Spidermonkey, so his tail is unchanged. Flying or swimming, the keep margin grows toward the feet (+0.22 px per px below
  y 12) for the flight feel's leg swing. The loose physics is no longer used; the chain rides with the root while flying.
- Wrapped is unchanged; the Great Ape draws its own tail. No new static maps (the cycle lives in the per-player state).
  `SaiyanTailRenderer.filmPose` is a film-harness pin only. Footage: `docs/screenshots/v0.18.7/saiyan_tail_poses/`.

**v0.18.7 even thickness** (user: "the saiyan tail isnt the same level of thickness throughout the tail, close to the end it gets thinner
and then bulkier again"). The tube radius was a curve: 1.1 px at the root down to a 0.6 px neck at 78% of the length, then back up to a 0.82 px
tip (wrapped 0.85 -> 0.68 -> 0.76). Now one radius root to tip: `R_LOOSE` 0.9 px loose, `R_WRAP` 0.8 px wrapped (the blend between them stays
even too). The tube is one mesh, so there are no joints to open; the rounded cap uses the same radius, the tip tuft is colour only.
The Great Ape has its own GeckoLib tail (steady 7 -> 6 -> 5 px blocks), unchanged. Footage: `docs/screenshots/v0.18.7/saiyan_tail_thickness/`.

## Hair (v0.17.3: stashed; v0.18.2 has new hair, see "looks" below)

User: "remove the Super Saiyan hair from the mod for now, keep it stashed". Files and restore steps: `scratchpad/saiyan_hair_stash/README.md`.

## Ultra Instinct (secret)

`SaiyanUltraInstinct`. **The trial** runs only once Blue is unlocked (an older unlock counts from then on): against a stronger foe (a boss,
or 1.5x the Saiyan's max health), spend 10 s in all at or under 25% health and take 5 hits there. Healing above 40%, the fight
lapsing (10 s) or dying starts it over. The Guidebook only hints at it ("Beyond anger").

**No way out by hand (v0.18.2, user)**: in -Sign- or Mastered, Shift+H, the wheel and every other form are refused (`SaiyanForms.powerDownByHand`, the refusal); only -Sign- up to Mastered works. It ends when Ki hits 0, on death, or a forced reset (the moon: plain `powerDown`; the Trials: `SaiyanForms.freshStart`). Running dry in any other form locks out every form for 30 s (`KI_OUT_LOCKOUT`). Until v0.18.7 -Sign- locked 1 min 30 s and Mastered 3 min; now:

**Staged recovery (v0.18.7, user: "a 5 minute cooldown after using them and as the timer goes on you should gain access to more and more forms")**: when -Sign-, Mastered UI or Ultra Ego ends any way (Ki out, Ultra Ego's Exhaustion meter, Shift+H out of Ultra Ego, a forced reset via `powerDown`), `SaiyanForms.recover` puts the Saiyan in Base, Exhausted 15 s, and stores the start (`progress["uistage"]`). Forms open by `SaiyanForms.stageMinute`: SSJ / Full Power 1 min; SSJ2 / SSJ3 and the Great Ape 2; SSJ4 / God and the Golden Great Ape 3; Blue / Blue Evolved / Blue Kaioken / every Kaioken step 4; -Sign- / Mastered / Ultra Ego 5 (`SaiyanConfig.RECOVERY_STAGE` 1200, `RECOVERY` 6000). The apes are placed by strength (my pick); the moon and the Power Ball respect it. Replaces `UI_SIGN_LOCKOUT` / `MASTERED_UI_LOCKOUT` (constants kept, unused). HUD: a Meter "<next stage> in" with the clock, title "Forms: up to <stage>" in Base; the wheel shows each locked slice's time and a "Recovering" line. Death, respawn and losing the power clear it. **Trials of Mars (v0.18.7, user: "No, clear it in Trials")**: `TrialsGuard.toBase` (taken, between matches, on the way out) calls `SaiyanForms.freshStart`: Base with no recovery started, and any Exhausted state, staged recovery or Ki-out lockout cleared, so every match starts fresh (Ultra Ego's meter resets with the form). Other forced resets still start it. Same on both paths.

**Auto-dodge**: -Sign- 85% of melee swings and projectiles, free. Mastered 100% of everything with another creature behind it (beams,
explosions, magic too), 3 Ki each: running it out of Ki is how it is beaten, so a dodge also stops a Ki charge for 1 s.
Never falls, burning, drowning, hunger, poison, thorns, its own damage, the void or /kill. Dodgeable hits in the 6 ticks after a dodge are
part of it (no Ki, step, counter or count). A dodge is a 1.6-block sidestep at most once a second (against a beam or blast only after 3 s
without a dodge), never through a wall, off a ledge or into lava or fire; otherwise the body sways on the spot. Mastered answers with a full
punch within 5 blocks. Dodged arrows vanish; tridents, hammers and the like fly on.

## v0.17.4: 3D flame aura, first-person rework, Dragon Ball sounds

User: "improve the first person animations for the ability please. the aura still looks 2d, can you recreate this style of aura
as a 3d aura that actually shows up around the player please". Look picked: the classic DBZ flame.

**Aura** (`client/saiyan/aura/SaiyanAuraRenderer`), replacing v0.17.3's viewer-facing sheets. A closed, slightly oval surface of
revolution round the body (28 columns x 14 rows; narrow at the feet, widest at the chest, closing over the head into a crown of
flame points: alternate columns rise into tall tips that jump to a new height every ~2.5 ticks). Thin ridges climb every column
out of step, so the outline boils with thorns travelling up. Each vertex is lit by how edge-on the surface is to the viewer
(1 - |N.V|, sharpened): bright and near-white at the silhouette, almost clear where you look through it, so the middle stays
hollow from any angle, top-down included (a bright ring of flame round the player). Layers: an alpha-blended colour wash on the
outer shell (daylight), the additive outer shell, a tighter white-hot core shell, flame tongues (two crossed ribbons each, one
along the shell and one out of it, so they have volume from every side; born low, rising, flaring out at the feet, curling in
over the head; dimmed where you look through the middle), embers all round, and (unchanged) the charge streaks, ground glow and
transformation burst. Colours: Super Saiyan gold, Kaioken red (eased over any form), Ultra Instinct silver, a Base charge white.
**First person**: the layer never runs for the local player then, so `renderFirstPerson` (WorldRenderEvents.AFTER_ENTITIES)
draws the same flame in his model space at 55% strength, faded out within ~0.75 blocks of the eyes (no streaks or burst).

**First-person arms** (`client/saiyan/kit/SaiyanKitPose`, first-person half rewritten): every strike winds up, snaps past its
target, settles and recoils, with the other fist up in a guard that pulls back against it (two-handed clips). Kicks swing the
arms for balance; the Meteor Smash hangs at the top before the hammer and rings on impact; the Explosive Wave's crossed arms
strain before they fling open; the Dragon Rush / Ki Rain volleys snap out fast, draw back slower and land a little off-line each
time. Kamehameha: the hands reach forward, sweep back and lock into the cupped hold (overshoot), tremble harder as it fills; the
fire thrusts out, overshoots, rocks back and fights the push, then sags. New clips: Spirit Bomb (dip, arms rise to the top
corners, sway and shake as it grows, throw with follow-through), power-up V (fists to the chest, then driven down to clench at
the hips, straining, a surge every ~1.5 s, easing out on release) and the transformation (fists clenched in and shaking, thrown
down and out on the burst).

**Sounds**: the user's Dragon Ball clips in local test builds only (git-ignored), the old synthesised / vanilla set in public
builds; see `SaiyanSounds` and `docs/SAIYAN_DBZ_SOUND_MAP.md`. Every move has its own sound event now.
Footage: `docs/screenshots/v0174/saiyan/`.

## v0.18.2: Great Ape and Golden Great Ape (`saiyan/ape`, `client/saiyan/ape`)

The form rules decide when he changes and for how long; `SaiyanApe` (through `SaiyanApeBridge`) is the body and the moves.
Switched on 2026-12-08, once the user had approved the models (`SaiyanApe.ENABLED`). He stays the player at 3x (1.8 x 5.4 hitbox, about 6 blocks drawn), like the Hulk.

- **Change** (72 ticks, rooted, unhurt): four heartbeats with red eyes, three surges of growth, a roar. No room for the full body
  within 1.25 blocks refuses it; a roof built over him stops the growth until it is gone. **Shrinking back** takes 26 ticks.
- **Body**: knockback immune, +25% speed, +50% jump, 2-block steps, +3.5 reach. No items, doors or riding. Leaves and plants in his
  way break when the terrain setting and mobGriefing allow. Death, logout, another dimension or spectator ends it at once.
- **R Stomp Combo** right, left, both (10-20 a hit; radius 3.5, last one 5). **C Ground Pound** (16-32, radius 9, throws them up).
  **Shift+G Mouth Blast**, hold up to 2 s (30-60 over 5 pulses, a tap does 60%; range 48; clashes with other beams). **X Leap**
  (10-20 where he lands, radius 4.5). **V Chest Beat** (Slowness II and Weakness for 3 s, radius 12). Ranges are 0-100% Power.
- **Golden**: the Mouth Blast is gold and explodes where it ends (12-24 more, radius 5, a small crater).
- **Tail**: a sword or axe hit of 10+ while he is an ape cuts it off (`SaiyanApe.onTailCut`) and ends the form.

Model, textures and clips are generated: `node scratchpad/v0182/saiyan_ape/write.js` (`ape.js` the rig, `paint.js` the fur,
`anims.js` the clips). Films: `sh scratchpad/v0182/saiyan_ape/film.sh`, in `docs/screenshots/v0.18.2/saiyan_ape/`.

## v0.18.2: looks (auras, tail colours, hair)

User: "the auras need to be upgraded to look better", "ssg and ssb should have a much more flame like aura that flows like fire", the tail
"by default is brown but changes colour with the form". Visuals only.

- **Look ids**: `saiyan/SaiyanLook` (one per form, ids = `SaiyanForm.key`; holds the tail colour). A form wears `SaiyanForm.look()`.
  Kaioken (x2 to x20) is a level burning red outside whatever look is on; Super Saiyan Blue Kaioken has it built in.
- **Aura numbers**: `client/saiyan/aura/SaiyanAuraStyle`, one per look (colours, tongue shapes, height, speed, sway, bolts, embers).
  Base: white, only when charging. Super Saiyan: sharp gold that closes over the head; Full Power paler and calmer; 2 tighter, faster, with
  lightning; 3 huge, more lightning. 4: heavy crimson. God and Blue: loose real fire. Ultra Instinct: thin slow wisps, silver when mastered.
- **How it burns**: `SaiyanFlame` (replaces v0.17.4's shell). Each tongue is a streakline: every point on it is fire that left the body some
  ticks ago, has climbed since and stayed where the body was then, so running, turning and flying drag it out by themselves. Painted
  16-frame tongues (`aura_flames.png`, from `scratchpad/saiyan_aura_v2/FlameTex.java`) in three layers.
- **Seeing through it**: fire in front of the body is faded; in first person only soft licks at the edges of the view show.
- **Cost**: fewer tongues far away and in a crowd. 12 charging Saiyans ran at 41 fps against 42 for the same 12 players without auras.
- **Tail**: eases to `SaiyanLook.tailColor` (brown, reds, golds, crimson, God red, blue, blue-grey, silver). Shape and physics unchanged.
- **Hair** (the user saw the sheets, then: "Yes, add both"): `client/saiyan/hair/SaiyanHairRenderer`, eight models in
  `assets/projecthero/saiyan_hair/*.bin` made by `scratchpad/saiyan_hair_v2/HairLab.java`. Full Power wears Super Saiyan's, Blue Kaioken
  Blue's; Base, Kaioken and the Great Apes none. It grows out of a close cap in 8 ticks and draws back in before the next form's. The mane
  (3, 4) hangs on its own and stays off the back. Anything worn on the head hides it, and so does another hero's mask.
- **The skin's own hair** is covered by `SaiyanScalp`: per skin, a patch in the wearer's skin tone over whatever runs down unbroken from the
  top of the head; face, ears and beard stay. The hat layer is hidden, except what isn't hair on the lower face (glasses, a mask).

Test harness: `node scratchpad/saiyan_aura_v2/harness.js install`, `bash scratchpad/saiyan_aura_v2/run.sh "stills angles films fp fpall crowd"`,
`node scratchpad/saiyan_aura_v2/films.js`, then `harness.js remove`. Footage: `docs/screenshots/v0.18.2/saiyan_looks/`.

## Outfits (v0.18.2)

Goku's gi and Vegeta's battle suit (`saiyan/item/SaiyanOutfitItem`): diamond protection, toughness and durability, Saiyan-only (right-click
refused, any other way into a slot undone each tick, like the Captain America suit). Recipe: the diamond piece + blaze powder + two dyes
(orange + blue for Goku, blue + white for Vegeta), shapeless. Three pieces only: top, trousers, boots (the headpieces were removed in the
play-test round). Look: costume skins drawn skin-tight by `QuirkCostume`, the two PlanetMinecraft skins
pixel for pixel (Son Goku https://www.planetminecraft.com/skin/son-goku-dragon-ball-z-7038265/, Super Saiyan Vegeta
https://www.planetminecraft.com/skin/super-saiyan-vegeta-dragon-ball-z/): every clothing texel of the base and outer layers, with only the head
(face, hair) and the bare-skin texels cut out, so the wearer's head, Saiyan hair and arms show. The outer layer renders outside the body like a
skin's second layer. `scratchpad/v0182/saiyan_outfits/make_outfits.js` makes them (wide and slim) plus the inventory icons and the vanilla
armour-layer fallback from the same texels. The hand-painted round (paint_outfits.js) is retired.

**Ki bonus:** a full set (all three slots, either outfit, mixed is fine) multiplies Ki regen and the V charge by
`SaiyanConfig.OUTFIT_KI_BONUS` = 1.3 (`SaiyanOutfitItem.kiMultiplier`, read by `Saiyan.kiRegen` / `Saiyan.chargeRate`, so the HUD flow
shows it too). Full set rather than per piece: one rule to read on the tooltip. Gametests: `SaiyanOutfitGameTests`.

## Potara Earrings (v0.18.2)

User pick: "You and a squadmate each wear one earring and stand close. You fuse into one stronger warrior for 60 s: both health bars added
together, about +30% power, and a mix of both players' skins. The player who wore it first is in control, and the other rides along watching.
Afterwards you split and both get a cooldown."

- `saiyan/potara/PotaraEarringItem`: worn in the head slot. It's an ArmorItem with no protection whose layer draws only two earrings, so the
  Saiyan hair still shows. Right-click puts ONE on from a pair. Saiyan-only (use() refused, `enforce` each tick). Recipe: 2 gold + emerald + diamond = 2 earrings.
- `saiyan/potara/Potara` (server): two wearers within 4 blocks in one dimension fuse. Whoever put theirs on first (`FIRST_WORN`) controls and keeps
  their form and Ki. The partner becomes a spectator with the camera locked to the controller (re-locked every tick). Their old game mode is kept in an
  entity tag (`projecthero.potara_mode.<mode>`), so a crash never leaves them a spectator: it's restored when they join. The controller gets the
  partner's max health (a transient modifier) and current health added. `Saiyan.power` adds `PotaraConfig.POWER_BONUS`. The fusion ends after 60 s;
  on death (ALLOW_DEATH: split instead, both on 4 health); when either player disconnects or changes dimension; or when the server stops (split
  before saving). On the split the health left is shared by max health and the partner appears 1.2 blocks to the controller's right. Both earrings are
  used up and both wait 10 minutes. The static maps are UUID-keyed and cleared in `ServerStateReset`.
- Sync: `PotaraSyncPayload` (the whole list, to everyone, on every change and on join) fills `Potara.CLIENT`. The fused name (the first half of one name
  plus the last two thirds of the other, so Goku + Vegeta = Gogeta) goes through `MiraculousIdentityMixin` (getDisplayName). The skin comes from
  `PotaraClient.skin` via `PotaraSkinMixin`: the controller's face, and everything else an even per-pixel blend, with the partner's skin read through
  the tab list. The HUD shows a Fusion Meter under the Ki bar, and the Power % includes the bonus.
- Gametests: `PotaraGameTests`. Films: the `potara` and `fp_potara` scenes (a real stand-in partner on an embedded channel).

## Signature moves on Shift+Z (v0.18.2)

User-approved table: `docs/SAIYAN_MOVESET_PROPOSAL.md`. Every form but Base swaps the Solar Flare on Shift+Z for its own move
(`SaiyanAbilityManager.idsOf(form, slot)` -> `SaiyanKitSignature.idFor`): Kaioken Attack, Meteor Smash (SSJ, Full Power), Lightning Strike
(SSJ2), Dragon Fist (SSJ3, which no longer ends the Rush), 10x Kamehameha (SSJ4, whose Shift+G is the normal Kamehameha again), God Ki Pulse,
Final Flash (Blue), Blue Kaioken Rush, and Auto-Counter / Auto-Counter (Mastered). Each move has its own id and cooldown, and costs no Ki.
The two beams run through `SaiyanKitKi.tickBeam` with their own width, range, colour and damage, so they call `BeamClash.report` every live
tick and the shared beam renderer hides them in a clash. The Auto-Counter stance is checked in `SaiyanDamage.allowDamage` before the UI auto-dodge.
Gametests: `SaiyanSignatureGameTests`.

## v0.18.3: Kamehameha look, first-person Kamehameha and flight

User: "making the animation for charging the kamehama look better please and how it looks in first person aswell as how the flight
looks in first person please". Visuals only; no gameplay numbers changed. Footage: `docs/screenshots/v0.18.3/kamehameha/` (with `before/`).

**Third person** (`SaiyanKitPose.kame`): charging, he turns side-on (torso twisted 0.62 rad, the main shoulder back; `turnTorso` carries the
shoulder pivots round so the arms stay on), wide stance with the off foot forward, hips dropped by however much the spread legs lift the feet
plus a knee bend. The hands gather in front of the chest and sweep back to the main hip (an overshoot as they lock), the off hand crossed over
on top, wrists together, palms in, trembling harder as it fills. Each arm is aimed with `solve` (an exact ModelPart X-Y-Z inverse that
includes the arm's own spin) from wherever the shoulder is this frame, so the hands meet whatever the twist, lean and drop do. Firing, the
torso snaps square with a small overshoot, both arms along the look, palms out, leaning in and rocked back by the push; 5-tick ease out. In
the air the legs hang (one knee up) instead, eased per player (`KAME_GROUND`). Never in the bare first-person hand.
The ball (`SaiyanKitClient.drawBeam`) is drawn where the pose put it between the hands (`SaiyanKitPose.kameBall`, model space -> world in
`chargeOrb`, plus the hover bob): smaller and brighter so it fits between the palms, a glow pulled toward the viewer that spills over the
hands, arcs and short sparks. A charging Kamehameha flares the aura (`kameFlare`) only where an aura already shows (forms, Kaioken).

**First person** (`SaiyanKitHandFx`, from `SaiyanKitFirstPersonMixin` just before the hands' `endBatch`): the ball is drawn in the HAND
pass between the two posed hands, whose ends are worked out by running `QuirkFirstPersonPose.apply` and vanilla's `renderPlayerArm`
transforms. It stays low in the main-hand corner (never over the crosshair). Firing, a beam root runs from the palms to just under the
crosshair, where the world beam now starts (your own beam starts 2.4 blocks further out in first person). With an item in hand the ball
sits where the hands would be.

**Flight, first person** (`SaiyanFlightView`; before: vanilla's one bare hand): hovering, both hands relaxed low at the sides with a slow bob;
cruising, arms swept back out of view and a faint aura-coloured glow at the screen edges; sprinting, the main fist out at the bottom of the
screen, further out on a boost (with a shiver); speed lines and a stronger edge glow growing with the speed (HUD layer, so F1 hides it).
Banking leans the hands, and rolls the view a tenth of the bank (at most 4 degrees) only with View Bobbing on and never on top of the
Physics Flight camera roll (`SaiyanFlightCameraMixin`). FOV untouched. A move's first-person clip blends over the flight pose instead of
snapping (`SaiyanKitPose.blend`). Film harness: `scratchpad/v0183/saiyan_kame/`.

**Round 2 (user: "For the kamehameha make the limbs bend please to make it look good, then also make the first person view look
better", with three Goku reference pictures):** the third-person pose is now a full two-bone rig. Hips drop into a deep stance (4.6 px,
deeper as it fills), off foot forward with the knee bent hard, main leg stretched back, feet planted on the ground (the sole lifted by
however far the tilted box's corner would sink); torso twisted 0.82 rad and leaning over the hands; the ball sits at the main hip in the
torso's frame and each arm reaches it with a bent elbow (main hand under the ball, off hand over it). Every limb is solved with
`SpiderPerch.solve` (made public) and drawn bent through `JointedLimbs` (mitred elbows / knees, skin, overlay, armour and outfits alike);
a left-hander gets the mirror. Firing: the torso squares, both arms reach straight out along the look (wrists together), front knee
still bent. Ball: bigger (0.07 + 0.17 x charge), a white heart, nine light rays streaming out of it (`SaiyanKitClient.kameRays`),
growing with the charge; colours unchanged (`beamRgb`). First person: both forearms fold at the elbow (`SaiyanKitPose.kameFpElbow`,
drawn via `JointedLimbs.beginFirstPerson` around vanilla's arm draw, so `inRender()` stays false for third-person-only poses), the ball
drawn just in front of the cupped hands with the same rays (short, clear of the crosshair), and a small camera roll shake near full
charge and while firing (`kameShake`, View Bobbing only). The fold sign was set from an in-game calibration film (the offline model of
the first-person arm did not match the game for the off arm).

**G / Shift+G kit change (v0.18.3, the user's locked spec).**
- **Tap G**: Ki Blast Volley, unchanged. It now fires when you let go (the press can't know yet whether it's a tap).
- **Hold G** (past `KAME_HOLD_TICKS` = 5 ticks): the Kamehameha. Those 5 ticks count toward the charge, so it's full 2.5 s
  (`BEAM_FULL_CHARGE` 50) after the key went down, for 30 to 60. Keep holding up to 10 s (`BEAM_MAX_TOTAL` 200, from the key going down)
  and `SaiyanKitKi.overMult` raises the damage smoothly from 1x to 3x (`BEAM_OVER_MULT`, so 90 to 180). The beam also gets up to 30%
  wider (`BEAM_OVER_WIDTH`). No extra Ki (kit moves cost none). At 10 s it fires on its own; otherwise it fires on release.
  - While charging and firing you move at 70% (`BEAM_MOVE`; v0.18.7, user: "only make them 30% slower while charging and firing
    instead of basically stuck in place"; was 30% walking while charging and a 15%-a-tick velocity cut while firing). One transient
    MOVEMENT_SPEED modifier (-0.3, ADD_MULTIPLIED_TOTAL, so sprinting is 70% of a sprint), which the client's own walking obeys; Saiyan
    flight (`DirectionalFlight`) is scaled by the same 0.7 while `SaiyanKitKi.beamSlowed` (the modifier, synced). `SaiyanKit.end`
    removes it (beam end, cancel, death / world change via `Saiyan.clearTransient`), and any kit tick with no move running drops a stray one.
  - In the air without flight you hover (`beamMove`: fall held to 0.02 a tick, sideways drift is the client's own reported movement).
  - Aim follows the look every tick; `BeamClash.report` and the clash renderer are untouched. Still rooted on purpose: the Spirit Bomb
    (not a beam: gathering then a throw). The Great Ape's Mouth Blast is 30% slower too (`SaiyanApe.hold`, was 85%).
  - A tap never starts the Kamehameha, so it never burns its cooldown. Holding while the Kamehameha is cooling down shows the cooldown
    message, and letting go then fires nothing. Cooldown (18 s) is unchanged.
  - The client ball keeps swelling past full charge (`SaiyanKitClient.beamOver`: up to +50% third person, +40% first person).
- **Shift+G**: the new **Ki Explosion** (`SaiyanKit.EXPLOSION` = `ki_explosion`, `ANIM_EXPLOSION` 33, fx `KI_EXPLOSION` 20).
  - One hit at once on everyone `HeroTargets.harmable` finds in a box 6 wide × 20 long in front of the feet, along the look's yaw, and
    4 tall centred on the eyes (`SaiyanKitKi.inBox`). Squadmates are spared by the friendly-fire rule; villagers, wandering traders
    and anyone's pet by `SaiyanKitKi.spared`.
  - Damage 15 to 30 across Power %, knockback 1.2 plus a lift away from the Saiyan. No blocks break. Bosses take normal damage and get no
    knockback (as with every kit hit). The hit lands as playerAttack damage, so it reaches each boss's threat table.
  - 8 s cooldown. No Ki: kit moves cost none, so "half the Kamehameha's Ki" is zero.
  - Look: crossed arms, then both palms thrust out. The box flashes in the form's Ki colour, rolling out along it in 3 ticks, with streaks,
    Ki dust and explosion particles through the box, and the Kamehameha's fire sound plus a vanilla explosion.
- **Form moves:** no form has its own G move. The SSB God Kamehameha is the same `beam`, so it gets the hold too. The Shift+Z signature
  beams (10x Kamehameha, Final Flash) keep their own rules.
- **Colour** (`SaiyanKit.kameColor`, Kamehameha and Ki Explosion): blue in Base, Kaioken, SSJ1-3 (light blue), God, Blue, Blue Kaioken
  and both Ultra Instincts; red only in SSJ4. Blasts, the Disc and punches keep the form's own colour (`kiColor` / `hitColor`).
- **Destructo Disc** stays on Shift+V.
- **Also changed:** HUD key strip (G's small bar shows the Kamehameha's cooldown), move list ("Hold: Kamehameha" on G), Guidebook rows
  (Tap G / Hold G / Shift+G), ability descriptions, and the SSJ4 page text.
- **Gametests** (SaiyanKitGameTests):
  - the overcharge step per tick, 3x at 10 s, and the auto-fire
  - a tap is the volley and leaves the Kamehameha's cooldown alone; a hold starts the Kamehameha
  - the explosion box's edges (inside, beside, behind, past the end, over the top, turned)
  - everyone inside is hit at once
## v0.18.3: the Saiyan Look menu (N)

User: "with Saiyan pressing N opens a menu to choose whether you want the saiyan hair to be on or off and also if u want the saiyan tail
to wrap around your waist, please do this well". `client/saiyan/SaiyanLookScreen`: two sliding switches, **Saiyan Hair** On / Off and
**Tail** Loose / Wrapped, with 1 / 2 as keys, a slowly turning 3D preview of the player (drag to turn), every line wrapped to its column.
N, Esc or Done closes it. A choice applies at once: `SaiyanActionPayload.SET_LOOK` (arg bit 0 = hair off, bit 1 = wrapped) ->
`Saiyan.setLook`, kept as `hair_off` / `tail_wrap` in `SaiyanState.progress` (persistent, copyOnDeath, synced to every client). Until the
server echoes it, the local player is drawn with the new choice (`SaiyanLookScreen.hairOff` / `tailWrapped`, 3 s cap), so the preview never
lags. The v0.18.2 `TOGGLE_HAIR` action stays for the server side only.

Wrapped tail (`SaiyanTailRenderer.wrapPoints`): out of the lower back, once round the torso on a belt path `d` clear of its front and
back and 0.25 px clear of its sides (inside the arms, which hide it), its corners quarter ellipses that turn in before the arms so none
bulges out in front of an arm (the first try, a plain rounded box, did), the second pass over the root a tube's width further out and 0.7 px lower, then the tip
tucked in under the first turn. Built on the body bone, so it follows the torso in every pose (crouch, flight, Kamehameha, Exhausted).
Wide and slim torsos are the same box; the arms hide the belt at the sides. Clearance: 0.35 px for the skin's outer layer (outfits), +0.55
with leggings, +1.05 with a chestplate; under a backpack the belt sits at y 11 instead of 10.25. Tube 1.0 px thinning to 0.74, tip tuft 0.8.
Wrapping and unwrapping blend over 8 ticks from the spring chain, which keeps ticking underneath. **A Great Ape is always drawn loose**
(a different body), and it rewraps after. A wrapped tail still counts as a tail for every rule (`Saiyan.hasTail` is unchanged).

**First-person Kamehameha, round 3** (user: "in first person the arms still cross each other and make a weird X ... make it look good").
- **What changed:** both arms are drawn by `client.saiyan.kit.SaiyanKameFpArms` (a cancellable HEAD inject in `SaiyanKitFirstPersonMixin`)
  instead of vanilla's first-person arm transforms. Each forearm is a straight arm part placed in view space, aimed from a point off the
  bottom of the screen (where the elbow would be) to its palm, so the two can't cross.
- **Charging:** the ball is low, right of centre (clear of the HUD and the crosshair). The main forearm rises from the bottom corner under
  it, palm up. The off forearm comes across from the other side, nearly level, over it, palm down. Both rise in from below as the charge
  starts.
- **Firing:** both palms thrust in, side by side, a little under the crosshair, palms forward. The forearms make a V from the bottom
  corners. The beam starts between the palms.
- **Shared points:** `SaiyanKitHandFx` takes the ball and beam start from `SaiyanKameFpArms.palms`, through the hands' pose, so the ball
  bobs and sways with the arms.
- **FOV:** the hand pass uses a fixed field of view, so FOV 70 and 110 look the same (checked on film, wide and slim arms).
- **Removed:** round 2's elbow fold (`kameFpElbow`) and the old cupped hold no longer drive the Kamehameha.
- **Points:** the right-handed constants at the top of `SaiyanKameFpArms`, mirrored for a left-hander.

**First-person beam charge, v0.18.8** (user, SSJ3 screenshot: "Why does charging a kamehameha look like this? ... it looks really weird").
- **Root cause (the grey and black boxes):** `JointedLimbs` turned on at `PlayerRenderer.render` HEAD and off at RETURN. Many of our own
  mixins cancel that render at HEAD (Hulk, Great Ape, Titan, Hulkbuster, Symbiote, Omnitrix aliens, Asta's Union, Beast Boy and more) to
  draw the body with their own renderer, so RETURN never ran. With a transformed player in view, the bend flag and that body's joints and
  drawer stayed on into the first-person hand pass. The Kamehameha arms (drawn with a raw `ModelPart.render`) were then cut at the elbow
  and bent with the other body's angles: forearms folded up into loose boxes beside the ball, flat-coloured from the skin's sleeve.
- **Fix:** `PlayerRendererJointMixin` is now a `@WrapMethod` with `end()` in a `finally`. `renderHandsWithItems` HEAD also calls
  `JointedLimbs.resetForHands()`, so no first-person arm (any power) can inherit a bend.
- **Arms through vanilla:** `SaiyanKameFpArms` now has `PlayerRenderer.renderRightHand / renderLeftHand` draw each arm (skin, slim
  arms, sleeve settings, the SSJ4 fur hand, suit hand layers and other mods' hooks). `SaiyanKameArmPoseMixin` zeroes the arm and sleeve
  part right after `renderHand`'s `setupAnim`, so the view-space placement stays exact.
- **Second cause (the user: "only show the second layer of my skin"):** the old direct draw set the sleeve part's `visible` itself but
  never the base arm's, so when an earlier render left the arm part hidden (a layer that covers the arm hides it) only the sleeve overlay
  was drawn: a flat jacket-coloured box with no hand. `renderHand` runs `setModelProperties`, which resets both, so that is fixed too.
- **Pose:** the user asked for the old one back, so the charge and release are exactly v0.18.7's (round 3 below/above: main forearm
  under the ball from the bottom corner, off forearm across over it; palms together under the crosshair on release). A cupped-at-hip
  pose and an arms-wide Final Flash were tried in this update and dropped.
- Film harness: `scratchpad/v0188/kame_fp` (`film.sh on before|after`; `layered_skin.js` makes a test skin with a jacket on the second layer; scenes for the hidden base arm and the leftover bend reproduce the report).

## Kaioken rework (v0.18.5, user)

- One Kaioken form on the wheel and the H line (`SaiyanForms.wheel`/ladder show only `KAIOKEN_1`); it always starts at x2 for 3 Ki.
- The steps are form constants `KAIOKEN_1/2/3/10/20` (x2/x3/x4/x10/x20, `SaiyanForm.KAIOKEN_STEPS`). The old keys `kaioken_2/3` stay, so a save that was in Kaioken II/III loads at x3/x4.
  10 and 20 sit at the end of the enum so the ordinals used by the wheel payload and the flicker stay put.
- `SaiyanKaioken`: Z tap (released before `KAIOKEN_HOLD` = 8 ticks) = Raise Kaioken (up a step + `kaiokenAttack`, 1 s cooldown, at x20 only the attack);
  hold Z = step down, no attack. A locked step says why (`message.projecthero.saiyan.kaioken.locked`).
- Unlocks: x2/x3/x4 from the start; x10 after 1:30 in x4 (`tk4` clock, `k10`), x20 after 1:30 in x10 (`tk10`, `k20`); v0.18.7 (user) cut both from 10 min to 3 min, then to 1:30 (`90L * S`, compiled-in, so no saved config keeps the old goal; a clock already past 1:30 unlocks on the next tick spent in that step). Only that exact step counts; the clocks are saved progress, so they add up across sessions and survive death and relogs. Progress reads "0:42 / 1:30 in Kaioken x4" on the form wheel panel, the Forms tab and the locked-step message. Blue Kaioken is its own form (15 min in Blue) with no x10/x20 steps: unchanged.
- Shift+Z = Kaioken Kamehameha: +15% damage and +0.2 width per step above x2, edge in the step's aura red, 1 heart a step (4 at most).
- HUD: a red `x2`..`x20` tag right of the Ki meter, pulsing faster at higher steps (`SaiyanHud`). Flight: x10/x20 use the x4 speeds.
- Ultra Instinct takes one Energy Cell per transformation (`SaiyanUltraInstinct.cellRefusal/cellTaken`, reset when the form changes).

## Ultra Instinct entry (v0.18.5, user)

- -Sign- and Mastered need health at or under 38% (`UI_HEALTH`) and Ki at or over 30% of the current max (`UI_KI`, Zenkai included, not spent),
  every way in (H, wheel, the H auto-pick). Entry only: healing afterwards does not end it. `SaiyanForms.uiEntryRefusal`.
- -Sign- leaves Ki as it is (floor 0, entry 0); Mastered fills the bar (floor 1.0).
- One Energy Cell per stretch of UI: -Sign- into Mastered is the same stretch; leaving UI resets it (`SaiyanUltraInstinct.formChanged`).

## v0.18.7: one beam timing, I-menu tabs

User: "Press and hold G to start casting ... if the player lets go it keeps charging until 1.5 s, then fires for 4 s ... keep holding,
up to 10 s ... a full 10 s charge fires for 7 s" and "make all the beam attacks function similarly".

- Every Saiyan beam (Kamehameha, Kaioken, Super, Lightning, 10x, God, Blue Surge, Kaioken x20, Silver) runs one clock in
  `SaiyanKitKi.tickBeam`: at least `BEAM_MIN_CAST` 30 ticks from the key going down (let go sooner and it keeps charging), fires on its
  own at `BEAM_MAX_TOTAL` 200, fire time `beamFireTicks(held)` 80 -> 140 in a straight line (was: Kamehameha 6-10 s by charge, form
  beams fixed 2-6 s, 10x instant, form beams auto-fired 3 s after full). All of them move at 70% while charging and firing (v0.18.7) and hover when airborne without flight.
- Damage. Kamehameha unchanged per pulse (30-60 x share x 1..3 overcharge x 10% a pulse): tap ~18-36 in all (8 pulses), full 10 s
  ~126-252 (14 pulses of 9-18). Form beams: their listed damage is now the total of a tap (8 pulses); held past 1.5 s each pulse climbs
  to `FORM_BEAM_OVER_MULT` 2x and the beam 30% wider, so a full 10 s is 3.5x the listed damage (Kaioken x20: 17.5 a pulse tap, 35 full).
  Every form beam's glow is full by 1.5 s (`charge` 40 -> 30), so a tap is never under-charged.
- `SaiyanKitSignature.beamFor(form)` picks the beam hold G fires (the Kamehameha for now); `formBeam(form)` is each form's own beam.
  Moving the form beams to hold G is one line in `beamFor`.
- I menu (`PowerInfoScreen`): a Saiyan gets Moves / Forms tabs (same buttons as the v0.17.6 Primary / Secondary tabs; beside Done when
  those are showing). Moves = `HeroPackGuide.saiyanMovesTab()`: core sections + every key but Z/Shift+Z. Forms =
  `saiyanFormsTab(player)`: per form unlocked/locked, live requirement, Power / toughness / drain / burn, and its Hold G / Z / Shift+Z
  (moves shared by steps listed once). The Guidebook keeps the whole chapter.

## v0.18.7: three supers per form on Z, form beams on hold G (user-approved)

- **Hold G** fires the form's own beam with the shared timing (1.5 s minimum, 10 s auto-fire, 4-7 s of beam): Kaioken Kamehameha,
  Super (SSJ/Full), Lightning (SSJ2), 10x (SSJ4), God, Blue Surge, Kaioken x20 (Blue Kaioken), Silver (UI Sign, keeps homing).
  Base, SSJ3 and Mastered UI keep the Kamehameha. X while charging is the Instant Kamehameha with any of them.
- **Z tap** = single-target super, **hold Z** (6 ticks) = area super, **Shift+Z** = teleport super. Afterimage stays on Shift+X.
  The full table with numbers is in `SaiyanKitSignature` (kept moves) and `SaiyanKitSupers` (the 19 new ones).
- **Kaioken:** Z tap still raises a step + Kaioken Attack. Hold Z is the Kaioken Burst now, so stepping down moved to the H form wheel
  (all lower steps show there while in Kaioken; the wheel never offers a higher step). Shift+H powers down.
- Teleports land only on a free, harmless spot (no blocks, lava or fire), fall back to `SaiyanKitMelee.besideFor`, else stay put; with
  no target nothing fires and no cooldown starts. Health costs never take the Saiyan below 1 heart. Divine Palm ignores all armour
  via `SaiyanKit.ignoreArmour` (a flag set only around its one hit). `Z_DOWN` (key timing) is cleared with the other key state.
- **Dragon Fist range (user: "make the range 50 blocks").** Dragon Fist (SSJ3 tap Z) and Dragon Fist Explosion (SSJ4 tap Z) reach 50 blocks
  (were 16 / 12). On the press they lock on to the creature under the crosshair, or the nearest one close to the look, within 50 and in
  sight (`SaiyanKitMelee.crosshairTarget`); none = `no_target`, no cooldown. The short dash punch is unchanged (no teleport); after it
  the dragon flies from the fist at the locked target, piercing everyone on the way (Explosion: bursts on the first one), stopped by walls.

## v0.18.7: harder to get (recipe, Vegeta's trial, Vegeta hair)

- **Recipe** (`SaiyanBloodRecipe`, type `projecthero:saiyan_blood`): Golden Apple in the CENTRE, and around it in any of the 8 slots:
  1 Blaze Powder, 2 Gold Ingots, 1 Diamond, 1 Ghast Tear, 1 Glass Bottle (2 slots empty). Extends ShapedRecipe with one example
  layout (IPI / TAB / .D.) so the recipe book and JEI show it; `matches` counts the ring. JEI adds an info note.
- **Drinking starts Vegeta's trial** (`saiyan/trial/VegetaTrial`, scenes in `VegetaScenes`, client `VegetaTrialFx`). 12 ticks of the
  vanilla drink, then the intro cinematic: flash, Vegeta grabs the wrist ("...You're not worthy."), "I am worthy!", blitz with
  afterimages, the bottle leaves the inventory into his hand, "Then prove it. Land 65 damage on me in 25 seconds...".
- **Fight:** two boss bars (damage X/65, time left). Vegeta never attacks; short dashes near home, blitzes back in past 7 blocks;
  40% blink-dodge per landing hit (v0.18.7 user: 75 -> 65 damage, 20 s -> 25 s, 60% -> 40% dodge: "deal 50 damage to vegeta in 25 seconds and vegetas dodge chance is 40%", then "make it 65 damage instead"); 10-tick hit cooldown; only the trial player's hits (by `source.getEntity()`) count; he never loses
  health (`hurt` returns false, dealt damage is tracked in the Trial).
- **Win:** "Hmph. Not bad... for a low-class warrior. Fine. Drink it." He tosses the bottle, a drink scene, then
  `SaiyanBloodItem.drink` (the normal one-Primary grant + glass bottle; a refused grant returns the Saiyan Blood). After the drink he says "...come find me on
  New Vegeta. Don't keep me waiting." (a planet coming later; text only) and leaves with a flash.
- **Fail** (time up): "Pathetic. Come back when you're a real warrior. This blood stays with me." He keeps it and vanishes.
- **Edge cases:** refused (bottle kept) in water/lava, mid-air, riding, gliding or with no open spot 3.5 blocks out in 8 directions;
  one trial per player (drinking again = busy); cut short before the snatch costs nothing; death, logout, dimension change or
  /kill on Vegeta after the snatch = fail, bottle lost, nothing else taken; an interrupted win scene still grants. Already a Saiyan =
  the old refusal, no trial. `ServerStateReset` calls `VegetaTrial.clearSessionState`; Vegeta is noSave and discards himself
  without a trial.
- **Vegeta:** player-model mob (slim, PlanetMinecraft skin, see VegetaRenderer javadoc), base form, black Vegeta hair, no aura.
- **Hair Style** (N menu, bit `LOOK_HAIR_VEGETA` = 128, key `hair_veg`): `veg_*.bin` from `scratchpad/saiyan_hair_v2/HairLab.java`
  (`vegetaShape`): one shape for every form, shown on players only while transformed (Base = their own hair; the trial Vegeta always
  wears it), colour by form (SSJ3 = his own much bigger, spikier fan swept far back; SSJ4 = GT's fuller flame with long back
  spikes down to the neck and a strand at each temple, near-black with a red-brown sheen): Kaioken (and Vegeta himself) black, SSJ/SSJ2/Full Power gold, SSJ3 gold (no long mane),
  SSJ4 the dark red-sheen ramp, God red, Blue blue, UI Sign dark, Mastered silver. Colour crossfades over 6 ticks on a form change.
  Hairline (user: it looked like it grew from above the ears): every Vegeta shape (`vegetaScalp`) starts at Goku's height, the
  scalp shell down to the temples (templeY 4) and the sides to the ear (side 1.5), the back to the nape, with thin sideburns and low
  side/back locks sweeping up into the flame; the forehead and widow's peak stay bare.

## Great Ape and the squad knockdown (v0.18.7)

User: "when a great ape gets downed he keeps rampaging and just becomes immortal". A squad knockdown
(`SquadKnockdown.KNOCKED_DOWN` -> `SaiyanApeControl.knockedDown`) ends the ape the way its time running out does
(`SaiyanMoon.end(p, false, false)`): Chain Break / rampage stop, the body shrinks back over `ApeConfig.SHRINK_TICKS`, form Base,
the ape's normal cooldown. A Power Ball cutscene still playing is cut first. While knocked `SaiyanMoon.transform` refuses and the
moon stops counting. Revived, the player is in Base and can change again under the usual rules.
