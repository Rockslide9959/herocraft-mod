# Iron Man Era I -- The Gantry Age (v0.16.7, user-approved 2026-10-20)

The user's 20-suit Iron Man plan has four eras. **This build is Era I + the Stark Workbench only**; Eras II-IV come later.
Concept art (approved): `scratchpad/concepts_ironman_v2/` (generator `scratchpad/gen_ironman_era1_concepts.js`, built by
`scratchpad/make_era1_concepts.js` from `scratchpad/ironman_era1_main.js.txt`), workbench `10_stark_workbench.png`
(`scratchpad/gen_stark_workbench_concept.js`). Rules from the user that apply everywhere: H is the power selector only (no
invented H / N moves; the existing H faceplate / gantry uses stay), every key R / G / X / Z / V / C has a tap move AND a
Shift move, tooltips / UI text must wrap, armour must look THIN (no bulk), keep everything in 0.16.7 (do not bump the
version), never release.

## The suits (existing item ids are kept, so worlds keep their suits)

| Era I | id | Display name | Integrity | Absorb | Energy cap | Regen /s | Movement | Melee |
|---|---|---|---|---|---|---|---|---|
| Mk I | `mark_1` | Mk I Cave-Forged | 600 (v0.17.7, was 700) | none -- takes the damage you take (v0.17.7, was 30%) | 600 | 1.0 | no flight: rocket jumps; walk -10%; scale 1.0 (was 1.25) | +8 |
| Mk II | `mark_1_v2` | Mk II Golden Avenger | 700 (v0.17.7, was 850) | none -- takes the damage you take (v0.17.7, was 32%) | 800 | 1.5 | no sustained flight; v0.17.7 (user): X Jet Skates (toggle) + Shift+X Boot Jets; normal walking speed | +7 |
| Mk III | `mark_iii` | Mk III Classic | 900 (v0.17.7, was 1400) | none -- takes the damage you take (v0.17.7, was 38%) | 1200 | 2.0 | full flight (drains 2 energy/s, sprint-flight 4/s; v0.16.7 (user): was 6 / 12) | +8 |
| Mk IV | `mark_4` | Mk IV Hydro | 1000 (v0.17.7, was 1600) | none -- takes the damage you take (v0.17.7, was 40%) | 1200 | 2.0 | v0.17.7 (user): in water walks the seabed like land, sprint-swims fast, flies x1.6; perfect vision + unlimited air; on land 25% slower walk + lower jumps (flight unchanged); faceplate sealed | +6 |
| Mk V | `mark_v` | Mk V Stealth | 800 (v0.17.7, was 500) | none -- takes the damage you take (v0.17.7, was 15%) | 1000 | 2.5 | v0.16.7 (user): full flight like the Mk III (2/s, sprint 4/s) on near-silent clear air jets; Shift+X Active Camo; silent (no steps / vibrations, kept); v0.17.7 moveset: Ambush x2 on unaware mobs, half detection range | +6 |

Progression (Workbench order): Mk I -> Mk II (upgrade: a full Mk I + gold, as the current Mark 1 V2 upgrade) -> Mk III ->
Mk IV -> Mk V. The later suits keep working exactly as they are for now and are renamed to their future-era names:
`mark_2` -> "Mk VI Suitcase" (moves after `mark_v` in the order), `mark_6` -> "Mk VII Silver Centurion", `mark_vii` ->
"Mk VIII Space", `mark_8` -> "Hulkbuster I Bruiser". Era II+ suits keep the no-energy behaviour (the shim) for now.

**Arc Reactor Mk1**: every Era I suit needs one (the existing Arc Reactor item becomes "Arc Reactor Mk1": iron, redstone,
copper). Keep it simple: if the recipe already uses those, just rename.

## The Gantry rules (Era I only)

* Suit up and take off ONLY at a Stark Gantry (the existing 5 x 5 floor multiblock + its robotic arms + Suit Platforms
  within 20 blocks). Era I suits refuse every other way on / off (manual C build, calls, crafting-grid wear, dispensers,
  shift-click into the armour slots -- whatever paths exist), with a clear wrapped message ("Era I suits suit up in a
  Stark Gantry").
* Repairs ONLY at the Gantry: racked on a Suit Platform within range of a complete Gantry (or worn while standing on the
  Gantry floor). A Suit Platform with no Gantry nearby does not repair an Era I suit (its screen says why).
* Energy refills fast in the Gantry (+50/s racked or standing on the floor), slowly anywhere else (the Regen column).
* **Emergency eject**: hold Shift+C for 3 s (a bar fills, like the Miraculous take-off bar): the worn suit comes off into a
  **Suit Crate** item (carries the four pieces with their integrity / energy, heavy: Slowness I while it is in your
  inventory). Use the Crate while standing on a Stark Gantry floor -> the arms put the suit on you; or right-click a Suit
  Platform in a Gantry's range to rack it. The Crate can't be worn or opened anywhere else.

## Integrity + energy (Era I)

* Integrity: `IronManIntegrity`; 0 = wrecked (no moves, no flight, heavy) until repaired at the Gantry.
* v0.17.7 (user): ONE armour system for every suit (`IronManSuit.mirrorsDamage`, true for all but the Hulkbuster): no suit
  absorbs a share; you take every hit after the suit's armour + Resistance and integrity drops by exactly the final damage you
  took (`IronManDamage.wearHull`, via `LivingEntityIronManHullMixin`). The Hulkbuster keeps its shield (the suit soaks every
  hit, the pilot none). Platform / Gantry repair 10/s for every suit; standing-suit iron +100 / +900. The user's table:

  (2026-12-28: armour, toughness and Resistance now come from `SuitDefence`; the table below is the older one.)

  | Suit (id) | Armour h/c/l/b | Toughness | Resistance | Integrity |
  |---|---|---|---|---|
  | Mk I (`mark_1`) | 3/8/6/3 | 2 | I | 600 |
  | Mk II (`mark_1_v2`) | 3/8/6/3 | 2 | I | 700 |
  | Mk III (`mark_iii`) | 3/8/6/3 | 2 | I | 900 |
  | Mk IV Hydro (`mark_4`) | 4/9/7/3 | 3 | I | 1000 |
  | Mk V Stealth (`mark_v`) | 3/8/6/3 | 2.5 | I | 800 |
  | Mk VI (`mark_2`) | 4/9/7/4 | 3 | I | 1100 |
  | Mk VII Centurion (`mark_6`) | 4/9/7/4 | 3.5 | I | 1300 (Energy Absorption still halves energy hits first) |
  | Mk VIII Space (`mark_vii`) | 4/9/7/4 | 4 | I | 1400 |
  | Mk IX Inferno (`mark_9`) | 4/9/7/4 | 4.5 | II | 1500 (keeps its fire immunity) |
  | Hulkbuster (`mark_8`) | 5/10/8/5 | 5 | none | 2500 (its shield takes every hit) |

  See IRONMAN_REFERENCE "v0.17.7 -- one armour system for every suit".
* Energy is back for Era I: per-suit capacity / regen above; every move costs the energy in its row below (paid when it
  goes off; not enough = "LOW POWER", the move does not fire); flight / hover drain per second; at 0 the suit **browns
  out** (no moves, no flight / hover, armour + Resistance still work) until it has 10% again. Stored on the pieces like the old
  energy (the stack component) so racking / the Crate keep it.
* HUD: two thin bars above the move boxes -- INTEGRITY (red-gold) and REACTOR (cyan), in the existing Iron Man HUD style.
  The spec sheet / Workbench / platform screens show Energy + Regen again for Era I suits.

## The kits (60 moves). Damage per hit; cd = cooldown s; en = energy cost

C is a kit key now for Era I (slot 6, `comic_c`); **Shift+C is always the emergency eject (hold 3 s)** -- it is not in the
tables. H stays the faceplate / gantry key.

### Mk I Cave-Forged (`mark_1`, ids `e1mk1_*`)
v0.17.7 (user-approved moveset; every number is a named constant in `EraOneMk1Moves`; en = the v0.17.7 low-energy scale):
| Key | Tap | Shift |
|---|---|---|
| R | `iron_fist` 12, big knockback; cd 1.5, en 10 | `gauntlet_smash` hold ~1 s (early release scales to half), both fists hammer the target into the ground: 15 to it + stagger, 10 to everything else within 3 blocks, cracked-ground rings (no block breaking); cd 8, en 20 |
| G | `flamethrower` hold: 6-block cone, 8/s + burning, 5 en/s; melts snow blocks / ice to water and snow layers away, burns cobwebs (never fire blocks, never packed / blue ice) | `arm_rocket` straight-flying forearm rocket: 14 direct, 8 to everything within 3 blocks of the blast (exact blast, no block breaking); cd 6, en 15 |
| X | `rocket_jump` ~8 blocks up (fall-safe); cd 3, en 5 | `rocket_leap` ~14-block arc where you look, pitch included (from the ground never downward); cd 6, en 10 |
| Z | `scrap_shotgun` 5 pellets x 4 out to 8 blocks, knocks small mobs back; cd 5, en 10 | `fire_nova` 10 + 5 s burning within 5 blocks, a ring of fire rolls out (no blocks lit); cd 14, en 25 |
| V | `iron_shell` 4 s: -60% damage, no knockback, rooted, projectiles bounce off; cd 16, en 25 | `scrap_mine` (round 2, replaced `scrap_repair`) a scrap mine set 1 block ahead: arms after 1 s, the first hostile within 1.6 sets it off for 12 within 3 blocks (no blocks broken); 2 out max (a third retires the oldest), fizzles after 30 s; cd 10, en 20 |
| C | tap: `smoke_screen` 6 s cloud, mobs inside lose you; cd 14, en 15. Hold 1 s: `reactor_overload` next hit within 10 s / 3 s of flame x2; cd 20, en 50 (each keeps its own cooldown + energy; the hold fires at the 1 s mark, the release after it does nothing) | (eject) |

Heat (round 2): flamethrower +10/s, fire +8/s, lava +20/s, cools 12/s after 1 s idle; at 100% the flamethrower locks until 50% (HUD "Heat (x%)" row only while > 0). Shift+C on the Mk I / Mk II leaves the suit STANDING (`StandingSuitEntity`: iron repairs, right-click = 10 s climb in, sneak + right-click = Suit Crate) -- see IRONMAN_REFERENCE "Mark 1 round 2".

Passives: walks 10% slower, knockback resistance 0.6, fire / lava immune with the full suit, melee +8. Removed in v0.17.7: Fire
Wall and Magnetic Repel (the Haymaker / Scrap Burst / Brace became Gauntlet Smash / Scrap Shotgun / Iron Shell).

### Mk II Golden Avenger (`mark_1_v2`, ids `e1mk2_*`)
v0.17.7 (user-approved moveset; every number is a named constant in `EraOneMk2Moves`; en = the v0.17.7 low-energy scale):
| Key | Tap | Shift |
|---|---|---|
| R | `repulsor` 12; cd 1, en 8 | `charged_repulsor` hold 1 s (early = x0.5..1, 3 s fires itself), 24, pierces one enemy (the first two on the line are hit); cd 6, en 20 |
| G | `gold_uppercut` 14 + launches the mob up; cd 5, en 12 | `skate_charge` a level charge ~10 blocks along the look (~14 with the skates out) at 1.6 b/t: 15 to everything within 1 block of the path, each once, knocked aside; stops at walls; fall-safe; cd 7, en 15 |
| X | `jet_skates` toggle: +60% ground speed, +35% jump, +0.5 step; 1 en/s; auto-folds dry / in water / flying / eject; no cooldown (folding away is free) | `boot_jets` ~6 blocks up (1.02 b/t) then a 2.5 s glide (fall held to -0.12, drift 0.28 where you look); fall-safe until landing; cd 4, en 10 |
| Z | `searchlight` toggle: light blocks along a 24-block beam (end + every 8 blocks, max 3), mobs in the 20-degree cone glow 2 s, one after you loses you once per 5 s; 1 en/s; no cooldown | `image_reproducer` 2 gold holograms (player-model decoy entities) either side for 6 s; hostiles after you / idle within 10 go for them; never attack, can't be hurt; cd 15, en 20 |
| V | `magnetic_pull` items + mobs in 14 blocks; cd 6, en 8 | `reverse_magnetism` 10 to everything within 5, thrown back (1.8), items pushed; projectiles turned back / no projectile damage for 3 s; cd 10, en 20 |
| C | tap: `ground_pound` from the air (1.2+ blocks up) a dive and 16 within 4, on the ground 10 within 3; own cd 8, en 15. Hold 1 s: `reactor_overload` the Mk I's (next hit within 10 s x2); own cd 20, en 50 (each keeps its own cooldown + energy; the hold fires at the 1 s mark, the release after it does nothing) | (eject) |

Passives: normal walking speed (no slowdown), melee +7, absorbs nothing (v0.17.7, was 32%). Removed in v0.17.7: the 5 s boot hover, Jet Dash, Golden Glare, the
timed Jet Skates (Shift+Z) and Magnetic Shield (the old cooldown keys just expire; `e1mk2_reactor_overload` stays a registered handler).

### Mk III Classic (`mark_iii`, ids `e1mk3_*`)
v0.17.7 Mark 2/3 round (user, see IRONMAN_REFERENCE "Mark 2/3 round + tractor struggle"): V is now the Mk IV's Tractor Beam (was Magnetic Pull); Barrage 10 x 7; Servo Punch 15; Dive Strike 20; Hover Strike 16; Unibeam 20 a tick; flight 15 / 30 b/s + a 45 b/s double-tap sprint boost; the oil hits its own wearer. Mk II: Charged Repulsor 12 + 12, Ground Pound 20. The table below is the original approved set.

v0.17.7 (user-approved moveset, the comics' Model 02 era: red and gold, light, true flight, repulsors, magnetic tricks, the
briefcase fold, recharging from electricity; every number is a named constant in `EraOneMk3Moves`; en = the v0.17.7 low scale):
| Key | Tap | Shift |
|---|---|---|
| R | `repulsor` (Repulsor Ray) 12; cd 1, en 8 | `repulsor_barrage` hold: 5 shots x 5 from alternating palms, one every 4 ticks (all in 1 s), stops on release; cd 6, en 4 a shot |
| G | `servo_punch` 14 (reach 4); in the air a flying punch that carries you into a target within 7; cd 2, en 10 | `dive_strike` from the air: rocket down (2.2 b/t) to where you aim, 16 within 4; on the ground a hop, then 16 within 3; fall-safe; cd 8, en 20 |
| X | `jet_boost` ~8-block burst along the aim (pitch too; from the ground never down); flying: 1.5 s at x1.8 + a kick; fall-safe; cd 3, en 8 | `hover_lock` toggle, air only: frozen in place, repulsors +20%, ends on toggle / a hit of 8+ / empty reactor; 1 en/s; cd 1 |
| Z | `oil_slick` a 4 x 4 oil patch 3 blocks ahead for 6 s (particles, never blocks): Slowness III + slipping; a repulsor or any fire lights it: 8 a second + burning for the rest of its 6 s; cd 12, en 15 | `radar_pulse` mobs within 32 outlined for you only (6 s); the closest hostile marked: +25% damage from you for 6 s; cd 15, en 15 |
| V | `magnetic_grapple` a magnetic line: a block within 24 pulls you to it (stops next to it, fall-safe); a small mob (<= 1.2 wide, 2.4 tall, no bosses) is yanked to you; cd 6, en 8 | `power_tap` channel 3 s standing still: +40% reactor next to redstone (redstone block, lit redstone torch, lightning rod, a powered block within 2), +10% elsewhere; moving cancels; works browned out; cd 20 (from the end), free |
| C | tap: `turbo_ram` 15 to everything along a shoulder-first jet charge (10 blocks in the air, 6 on the ground), knocked aside; cd 7, en 15. Hold 1 s: `reactor_overload` (the Mk I's shared x2); cd 20, en 50 | Attache Fold (hold 3 s): the suit folds into a Stark attache case item (`EraOneAttache`) |

Passives: full flight (2 / sprint 4 en/s), absorbs nothing (v0.17.7, was 38%), melee +8; rain tops the reactor up +1% every 2 s, a lightning strike
within 8 blocks +15%. Removed in v0.17.7: Twin Volley, Unibeam, Unibeam Sweep, Flight Boost, Barrel Roll, Mini-Missiles,
Missile Barrage, Tractor Beam / Throw, Targeting HUD.

### Mk IV Hydro (`mark_4`, ids `e1mk4_*`) -- v0.17.7 user-approved moveset (the old torpedo kit is gone; no x1.5 in water)
| Key | Tap | Shift |
|---|---|---|
| R | `air_blast` Repulsor Blast (compressed air) 12 + knockback, random hand; cd 1, en 8 | `pressure_cannon` HOLD: charge 1 s, release = 22 to everything on a 20-block line, strong knockback (early release x0.5..1); cd 6, en 20 |
| G | `underwater_missile` (round 2, replaced Eel Lash) torpedo along the aim, fast + straight in water, slower lob in air; 23 direct / 12 within 3 (round 3, was 16 / 8), breaks blocks (power 2.5, mobGriefing + terrain config); cd 5, en 15 | `whirlpool` (round 2, replaced Eel Discharge) vortex at the aim (16 blocks) for 5 s: drags + spins everything within 5 (7 underwater), 3 every 0.5 s; cd 14, en 20 |
| X | `hydro_jets` ~6 blocks on land, a 16-block dash underwater, fall-safe; cd 3, en 8 | `depth_dive` rocket along the aim, slam 15 within 3 on impact (round 3, was 12) (up out of water = a breach launch); cd 8, en 15 |
| Z | `harpoon` (round 2) fired along the aim, hit or miss (24 blocks at 2 b/t); sticks into a creature (20) or block and holds; Z again reels (mob in / you to a boss, big mob or block); lets go after 6 s or past 32 blocks; cd 6 from when it is back, en 10 | `abyssal_crush` ULTIMATE: charge 1 s, 60 at the centre to 20 at 8 blocks + Slowness III 4 s; underwater / rain 12 + drag in; cd 90, en 60 |
| V | `ink_screen` 6 s ink cloud r 5 (7 underwater): Mk I smoke targeting rules + blindness, round 3: much more ink + the Smoke Bomb effect; cd 14, en 15 | `tractor_beam` TOGGLE: latch on within 30 (items, players incl. squadmates, mobs, bosses slowed), held along the look, scroll 2-30; 4 en/s, no time limit; cd 10 from release |
| C | `sonar_ping` tap: mobs within 32 outlined 6 s (private) + ores within 16; cd 12, en 10 / hold 1 s `reactor_overload` x2 next hit; cd 20, en 50 | (eject) |

### Mk V Stealth (`mark_v`, ids `e1mk5_*`)
v0.17.7 (user-approved) moveset -- an infiltrator: weak repulsors, ambush power. Every number is a named constant in
`EraOneMk5Moves`. Passives: silent (no steps / vibrations), quiet clear-air flight, **Ambush** (the first hit on a mob that is
not targeting you x2, once per mob per 10 s; not on the Takedown / Phantom Strike), mobs notice you from **half** their normal range.

| Key | Move | Numbers | Energy |
|---|---|---|---|
| R | `air_repulsor` Air Repulsor | 6, range 16, push back; quiet, no glow; keeps camo; random hand; cd 0.5 s | 4 |
| Shift+R | `repulsor_blast` Repulsor Blast | 8, range 32, RED beam (v0.17.7 user), the user's repulsor blast sound; BREAKS camo; cd 1 s | 8 |
| G | `silent_takedown` Silent Takedown | 15 at reach 3.5; 30 from behind or on an unaware mob (+2 s stun from behind); keeps camo; cd 6 s | 10 |
| Shift+G | `silenced_darts` Silenced Darts | 3 darts x 8 (2.5 b/t, 32 blocks, 2-degree fan) + Slowness II 3 s + Weakness 3 s; keeps camo; cd 8 s | 10 |
| Z | `decoy` Holo Decoy | 1 Mk V hologram, 8 s, walks along your look at 1 block/s; hostiles target it; cd 15 s | 15 |
| Shift+Z | `phantom_strike` Phantom Strike (ULTIMATE) | invisible, a blink every 7 ticks to up to 5 Scan-marked targets (within 40; none = the 5 nearest hostiles within 16), 20 each (no ambush), then home; ~2 s; safe spots only (unreachable = skipped); breaks camo at the end; cd 60 s | 50 |
| X | `shadow_dash` Shadow Dash | ~8 blocks along the aim over 4 ticks, through mobs (no hit / push); keeps camo; no fall damage; cd 3 s | 8 |
| Shift+X | `active_camo` Active Camo (toggle) | invisible; mobs drop you and only notice you within 2 blocks; broken 5 s by the Repulsor Blast, the Phantom Strike's end, Reactor Overload or a hit of 6+; cd 1 s | 2/s |
| V | `surveillance_scan` Surveillance Scan | private outlines on every mob within 40 for 8 s; the 5 nearest hostiles marked 15 s (private chevrons, HUD count); cd 12 s | 10 |
| Shift+V | `signal_jammer` Signal Jammer | 6 s field, radius 8: hostiles inside lose their target and cannot take one, mob projectiles inside fizzle; bosses only lose their target once; cd 18 s | 20 |
| C | `smoke_pellet` Smoke Pellet (tap) | a 5 s smoke cloud, radius 3 (the Mk I cloud + hide rule); own cd 12 s | 10 |
| hold C | `reactor_overload` Reactor Overload | held 1 s: the next hit x2 (shared); breaks camo; own cd 20 s | 50 |
| Shift+hold C | Suitcase / Cloak picker (v0.17.7 user) | hold 0.5 s, pick: the Mk III's attache fold, or Cloak (no suit drawn, you look like yourself; 20 damage reveals it, 10 s before it can go up again); cloaked: the hold decloaks. Replaces the Mk V's eject. See IRONMAN_REFERENCE "Mark 5 cloak/suitcase" | -- |

Removed (v0.17.7): `silenced_dart`, `sleeper_dart`, `shadow_strike`, `light_bend_blink`, `emp`, `radar`, `thermal_vision`,
`silent_running` (old cooldown keys expire; a binding resolves by slot).

Reuse the existing comic move code wherever a move is the same idea (flamethrower, smoke, repel, brace, repulsor,
charged repulsor, ground pound, dash, magnet pull, rocket skates, unibeam + sweep, missiles, tractor, torpedoes, depth
charge, whirlpool, sonar, EMP, decoy, blink, takedown, private marks, cloak / jammer logic...). Private highlights only
ever go to the wearer (`IronManComicMarkPayload`), never glow flags on entities.

## Stark Workbench (replaces the Stark Fabricator)

The `stark_fabricator` block id is kept (worlds convert automatically); display name "Stark Workbench". A TWO-BLOCK-wide
desk (a head + a side half, like a bed: placing it claims the block to the player's right; breaking either drops one;
the half blocks share one block entity on the main half). Dark metal top, cyan edge light, red/gold Stark stripe, a
keyboard strip, a small arc reactor on a stand.

* **In-world holograms** (block entity renderer, client-only, only within ~12 blocks): a cyan scan-lined hologram of
  the suit being worked on stands on a projector disc in the middle, slowly rotating -- the pieces already built drawn
  bright, the rest as a dim wireframe; a ring rotates round it at chest height; two floating screens beside it (stats
  bars on the left, recipe slots + a progress bar on the right). Idle (nothing selected): a slowly turning arc reactor.
* **Screen** (opened with right-click), styled like the concept mockup: era tabs at the top (Era I live; II-IV shown
  locked "coming soon"); suit list on the left (owned / buildable / locked -- unlocked by owning the previous suit's
  blueprint as now); a rotating hologram preview of the suit in the middle (drag to spin) with the four pieces as
  toggles (built / not built); stats bars on the right (Armour, Integrity, Reactor energy, Flight/Mobility), the selected
  piece's recipe slots (missing items red, have / need counts) and a Build button with a progress bar. It drives the
  existing Fabricator crafting logic (`FabricatorRecipes`, machine energy etc.) -- a new front end, same recipes.
* Everything wraps / fits (`TooltipWrap` rule).

## Ownership (parallel worktree agents)

| Agent | Owns | Lang anchor (add keys right after it) |
|---|---|---|
| CORE | `IronManEnergy`, `IronManIntegrity`, `IronManDamage` (v0.17.7: wearHull, no absorb shares), `IronManSuits` (stats, names, order), `IronManItems` (order, Suit Crate, Arc Reactor Mk1), gantry / platform / suit-up / removal / call refusal paths, the eject + Suit Crate, the router energy spend + brownout + flight drain, `IronManHud` bars, spec sheet / platform screen energy rows, the cost test | `__anchor_ironman_era1_core` |
| MK12 | the Mk I + Mk II moves (`ability/era1/EraOneMk1Moves`, `EraOneMk2Moves`) + their poses / FX / tests / lang | `__anchor_ironman_era1_mk12` |
| MK34 | the Mk III + Mk IV moves (`EraOneMk3Moves`, `EraOneMk4Moves`) | `__anchor_ironman_era1_mk34` |
| MK5 | the Mk V moves (`EraOneMk5Moves`) | `__anchor_ironman_era1_mk5` |
| ART | the five suits' textures + glowmasks + THIN geo (from the concept skins), Hydro dome, item icons | `__anchor_ironman_era1_art` |
| BENCH | the Stark Workbench block (two halves), renderer holograms, screen, model, item icon | `__anchor_ironman_era1_bench` |

The kit DATA (`IronManComicKit`, all ids / cooldowns / damage / energy) and the move registry
(`ability/era1/IronManEraOne`) are written first by the lead and are shared read-only: a moves agent registers its
handlers with `IronManEraOne.register("e1mk1_iron_fist", handler)` from its own class and must not edit the table (tell
the lead if a number has to change). Each agent writes its own gametest class.
