# Sound cleanup (v0.18.2)

The user: "there are a lot of sounds in the mod that are ai generated and sound ai generated ... replace them with minecraft sounds".
Every sound one of our scripts synthesised is now a mix of vanilla sounds: 161 events, 234 `.ogg` files deleted, 99 kept. Nothing of
Mojang's is copied into the mod; `sounds.json` names the files every player already has.

## How it works

- `scratchpad/sounds_v0182/recipes.js` holds every mix; `node scratchpad/sounds_v0182/apply.js <group>` writes it into `sounds.json`,
  matching the old loudness where vanilla samples allow. `--check` lists missing and unused files; `SoundFilesGameTests` does the same on CI.
- One event can play two to four sounds together: `assets/<namespace>/sound_layers.json` (`client/sound/SoundLayers`).
- Each group is one commit ("v0.18.2 sounds: <group> plays vanilla sounds ..."), so one can be reverted on its own.
- Nobody has judged these by ear: they were matched by measured loudness and length.

## Kept (the user's clips, or cut from them)

- `saiyan/dbz/*` (41; `cut_aura_loop` is unused but the user's), `saiyan/ki_charge_start`, `ki_charge_loop`
- `omnitrix/*_user`, `power_down_master`, `recal_*`, `*_sequence` (the show's audio)
- `hulk/strongest`, `ironman/repulsor_blast`, `shazam/transform`
- `stand/star_platinum/*` (`dismiss` is the summon clip reversed), `stand/the_world/*`, `stand/mandom/rewind`, `stand/tusk/chumimi`, `ora_barrage`
- `stand/tusk/awakening`: made from the user's clip, with some notes re-played by a script. Kept because the scene is timed to it.
- `spin/*` (12): the whirr is the user's clip. The synthesised hits, whooshes, chords and the whistle were taken out; vanilla plays the hits.
- `projecthero_eclipse_toad:music`: made by a script, but the user heard the "Creator" disc in its place and said "Bring old one back". Don't replace it.

## Weak matches (a real recording would be better)

The whistle for a horse (note-block flute), the rocket countdown beep (note block), distant gunshots (quieter than
before), the ricochet, Plus Ultra's sting, Undead's burning-flesh loop (quiet) and Stinkfly's wings (bees).

## Also fixed

12 space mob sounds (Lunar Sentinel, Martian Raider, Cryo Stalker, Space Pirate jetpack, Ares Colossus) named vanilla files that don't
exist in 1.21.1, so they were silent.

## Replaced

### guns

| Event | Where it plays (subtitle) | Old file | Plays now (pitch, delay in ticks) |
|---|---|---|---|
| `gun_pistol_fire` | Pistol fires | `gun/pistol_fire` | entity.firework_rocket.blast 1.5, entity.generic.explode 2, block.iron_trapdoor.close 1.6 |
| `gun_rifle_fire` | Assault rifle fires | `gun/rifle_fire` | entity.generic.explode 2, entity.firework_rocket.blast 1.2 |
| `gun_shotgun_fire` | Shotgun fires | `gun/shotgun_fire` | entity.generic.explode 1.45, entity.firework_rocket.large_blast 1.15 |
| `gun_sniper_fire` | Sniper rifle fires | `gun/sniper_fire` | entity.firework_rocket.large_blast 0.95, entity.generic.explode 1.1, item.crossbow.shoot 0.7 |
| `gun_pistol_far` | Distant gunshot | `gun/pistol_far` | entity.firework_rocket.large_blast_far 1.6 |
| `gun_rifle_far` | Distant gunfire | `gun/rifle_far` | entity.firework_rocket.large_blast_far 1.35 |
| `gun_shotgun_far` | Distant shotgun blast | `gun/shotgun_far` | entity.firework_rocket.large_blast_far 1.1, entity.generic.explode 0.9 |
| `gun_sniper_far` | Distant rifle shot | `gun/sniper_far` | entity.firework_rocket.large_blast_far 0.85, entity.generic.explode 0.7 |
| `gun_dry` | Gun clicks empty | `gun/dry` | block.dispenser.fail 1.8 |
| `gun_mag_out` | Magazine drops out | `gun/mag_out` | block.iron_door.open 1.6 |
| `gun_mag_in` | Magazine slots in | `gun/mag_in` | block.iron_trapdoor.close 1.1 |
| `gun_rack` | Gun is racked | `gun/rack` | block.iron_door.open 1.7, block.iron_trapdoor.close 1.5 +3 |
| `gun_pump` | Shotgun pumps | `gun/pump` | block.iron_door.open 1.4, block.iron_door.close 1.4 +4 |
| `gun_bolt` | Bolt is cycled | `gun/bolt` | block.iron_trapdoor.open 1.5, block.iron_door.close 1.6 +6 |
| `gun_shell_in` | Shell loaded | `gun/shell_in` | block.iron_trapdoor.close 1.9 |
| `gun_impact` | Bullet hits | `gun/impact` | block.stone.break 1.6 |
| `gun_ricochet` | Bullet ricochets | `gun/ricochet` | entity.arrow.shoot 2, block.stone.break 1.8 |
| `gun_flesh` | Bullet hits flesh | `gun/flesh` | entity.player.attack.strong 0.9, entity.slime.squish_small 1.2 |

### spiderman

| Event | Where it plays (subtitle) | Old file | Plays now (pitch, delay in ticks) |
|---|---|---|---|
| `spider_thwip` | Web shooter thwips | `spiderman/thwip` | entity.fishing_bobber.throw 1.9, block.cobweb.place 1.7 |
| `spider_zip` | Web line zips | `spiderman/zip` | entity.player.attack.sweep 1.3, item.crossbow.quick_charge_3 1.6 |
| `spider_splat` | Webbing splats | `spiderman/splat` | entity.slime.squish_small 1, block.cobweb.break 0.9 |
| `spider_sense` | Spider-Sense tingles | `spiderman/sense` | block.sculk_sensor.clicking 1.6, entity.warden.heartbeat 1.6 |

### wolverine

| Event | Where it plays (subtitle) | Old file | Plays now (pitch, delay in ticks) |
|---|---|---|---|
| `wolverine_sniff` | Wolverine sniffs the air | `wolverine/sniff` | entity.warden.sniff 1.9, entity.fox.sniff 0.75 |
| `wolverine_heal_crackle` | Wolverine's wounds knit shut | `wolverine/heal_crackle` | entity.turtle.egg_crack 0.9, entity.slime.squish_small 0.7 |
| `wolverine_heal_sizzle` | Wolverine's burns sizzle closed | `wolverine/heal_sizzle` | block.fire.extinguish 1.1 |
| `wolverine_heal_surge` | Wolverine's body regenerates | `wolverine/heal_surge` | entity.slime.squish 0.6, block.fire.extinguish 0.75, block.bone_block.break 0.7 +9, entity.turtle.egg_crack 0.7 +20 |

### hero_landing

| Event | Where it plays (subtitle) | Old file | Plays now (pitch, delay in ticks) |
|---|---|---|---|
| `hero_landing_impact` | Superhero landing | `hero_landing/impact` | entity.warden.attack_impact 0.9, item.mace.smash_ground 1.1, block.deepslate.break 0.6, entity.player.big_fall 0.6 |
| `hero_landing_hardlight` | Hard light flares | `hero_landing/hardlight` | entity.breeze.shoot 0.8, block.respawn_anchor.set_spawn 1.7 |
| `hero_landing_cosmic` | Cosmic whoosh | `hero_landing/cosmic` | item.trident.riptide_1 1.2, entity.ender_dragon.flap 0.8 |

### green_lantern_mech

| Event | Where it plays (subtitle) | Old file | Plays now (pitch, delay in ticks) |
|---|---|---|---|
| `gl_mech_drill_spin` | Giga Drill whines | `green_lantern/mech_drill_spin` | ui.stonecutter.take_result 0.9 |
| `gl_mech_drill_grind` | Giga Drill grinds rock | `green_lantern/mech_drill_grind` | block.grindstone.use 1, block.stone.break 0.7 |
| `gl_mech_drill_charge` | Giga Drill roars | `green_lantern/mech_drill_charge` | block.grindstone.use 0.6, entity.breeze.shoot 0.6 |
| `gl_mech_giga_break` | GIGA DRILL BREAK | `green_lantern/mech_giga_break` | item.mace.smash_ground_heavy 1, entity.generic.explode 0.7, block.grindstone.use 0.5 +2, block.deepslate.break 0.5 +6 |
| `gl_mech_katana_draw` | Katana drawn | `green_lantern/mech_katana_draw` | item.trident.throw 1.2, item.axe.scrape 1.2, item.armor.equip_netherite 1.4 |
| `gl_mech_katana_sheath` | Katana sheathed | `green_lantern/mech_katana_sheath` | item.axe.scrape 1.7, block.iron_trapdoor.close 1.1 +8 |
| `gl_mech_katana_swish` | Katana swishes | `green_lantern/mech_katana_swish` | entity.ender_dragon.flap 1.6, entity.player.attack.sweep 0.9 |
| `gl_mech_katana_hit` | Katana cuts | `green_lantern/mech_katana_hit` | item.trident.hit 0.8, entity.player.attack.crit 0.7 |
| `gl_mech_katana_iaido` | Iaido crescent flies | `green_lantern/mech_katana_iaido` | item.trident.riptide_1 1.5, entity.player.attack.sweep 0.6 |

### quirks

| Event | Where it plays (subtitle) | Old file | Plays now (pitch, delay in ticks) |
|---|---|---|---|
| `quirk_whoosh` | Quirk move whooshes | `quirk/whoosh` | entity.player.attack.sweep 0.7, entity.ender_dragon.flap 1.9 |
| `quirk_impact` | Quirk hit lands | `quirk/impact` | entity.player.attack.strong 0.8, entity.player.attack.knockback 0.9 |
| `quirk_impact_heavy` | Heavy Quirk impact | `quirk/impact_heavy` | entity.warden.attack_impact 0.8, entity.player.attack.knockback 0.6, entity.generic.explode 1.4 |
| `quirk_charge_up` | Quirk charges up | `quirk/charge_up` | entity.breeze.inhale 1, entity.warden.sonic_charge 1.4 |
| `quirk_charge_loop` | Quirk hums with power | `quirk/charge_loop` | block.beacon.ambient 1.1 |
| `quirk_ultimate_sting` | Plus Ultra! | `quirk/ultimate_sting` | block.beacon.activate 0.9, entity.generic.explode 0.9, item.trident.riptide_2 1 |
| `quirk_meter_warning` | Quirk meter warns | `quirk/meter_warning` | block.dispenser.fail 0.8, block.dispenser.fail 0.65 +3 |
| `quirk_combo` | Combo lands | `quirk/combo` | entity.player.attack.crit 1.1, entity.firework_rocket.blast 1.6 |
| `quirk_ultra_ready` | Plus Ultra is ready | `quirk/ultra_ready` | entity.player.levelup 1.3 |
| `quirk_erasure_scarf_whip` | Capture scarf whips | `quirk/erasure_scarf_whip` | entity.player.attack.sweep 0.8, item.armor.equip_leather 0.8 |
| `quirk_erasure_scarf_snap` | Capture scarf snaps taut | `quirk/erasure_scarf_snap` | entity.player.attack.strong 1.4, entity.leash_knot.place 1.2 |
| `quirk_erasure_glare` | Erasure stare takes hold | `quirk/erasure_glare` | entity.illusioner.prepare_blindness 1.5 |
| `quirk_erasure_bind` | Scarf winds tight | `quirk/erasure_bind` | item.armor.equip_leather 0.7, entity.leash_knot.break 0.8 +3 |
| `quirk_erasure_goggles` | Goggles click | `quirk/erasure_goggles` | item.spyglass.use 0.9, block.iron_trapdoor.close 2 |
| `quirk_zerogravity_touch` | Fingertips touch | `quirk/zerogravity_touch` | entity.item.pickup 0.6, entity.puffer_fish.blow_up 1.4 |
| `quirk_zerogravity_float` | Something floats | `quirk/zerogravity_float` | entity.breeze.idle_air 1.2 |
| `quirk_zerogravity_release` | "Release!" | `quirk/zerogravity_release` | entity.breeze.wind_burst 1.4, entity.puffer_fish.blow_out 0.9 |
| `quirk_zerogravity_push` | Weightless push | `quirk/zerogravity_push` | entity.breeze.shoot 1.2, entity.player.attack.knockback 1.2 |
| `quirk_zerogravity_meteor` | Rubble rumbles | `quirk/zerogravity_meteor` | block.deepslate.break 0.6, block.pointed_dripstone.land 0.7 +2, block.gravel.break 0.6 +5, entity.generic.explode 0.8 |
| `quirk_overhaul_disassemble` | Matter crackles apart | `quirk/overhaul_disassemble` | block.nether_bricks.break 0.7, entity.turtle.egg_break 1 |
| `quirk_overhaul_spike` | Stone spikes erupt | `quirk/overhaul_spike` | block.deepslate.break 0.8, entity.evoker_fangs.attack 0.9 |
| `quirk_overhaul_reassemble` | Matter snaps back together | `quirk/overhaul_reassemble` | block.stone.place 0.7, block.piston.extend 0.6, block.stone.place 0.85 +3, block.deepslate.place 0.6 +7 |
| `quirk_dark_shadow_growl` | Dark Shadow growls | `quirk/dark_shadow_growl` | entity.polar_bear.warning 0.8, entity.phantom.ambient 0.7 |
| `quirk_dark_shadow_whoosh` | Shadow sweeps past | `quirk/dark_shadow_whoosh` | entity.phantom.flap 1.7, entity.player.attack.sweep 0.6 |
| `quirk_dark_shadow_roar` | Dark Shadow roars | `quirk/dark_shadow_roar` | entity.ravager.roar 1.5, entity.ender_dragon.growl 1.4 |
| `quirk_engine_rev` | Calf engines rev | `quirk/engine_rev` | entity.minecart.riding 1.5, item.firecharge.use 0.7 |
| `quirk_engine_burst` | Recipro Burst ignites | `quirk/engine_burst` | entity.firework_rocket.launch 0.8, item.firecharge.use 0.6, entity.generic.explode 1.3 |
| `quirk_explosion_crackle` | Palms crackle | `quirk/explosion_crackle` | entity.firework_rocket.twinkle 1.7 |
| `quirk_explosion_blast_small` | Palm blast pops | `quirk/explosion_blast_small` | entity.generic.explode 1.9, item.firecharge.use 1.5 |
| `quirk_explosion_blast` | Explosion booms | `quirk/explosion_blast` | entity.generic.explode 1.25, entity.firework_rocket.large_blast 0.8 |
| `quirk_explosion_howitzer` | Howitzer Impact roars | `quirk/explosion_howitzer` | entity.generic.explode 0.7, item.mace.smash_ground_heavy 1, entity.firework_rocket.large_blast 0.6 +2 |
| `quirk_explosion_stun` | Stun Grenade flashes | `quirk/explosion_stun` | entity.firework_rocket.large_blast 1.5, entity.generic.explode 1.8, entity.firework_rocket.twinkle 1 +3 |
| `quirk_explosion_pierce` | AP Shot pierces | `quirk/explosion_pierce` | entity.firework_rocket.blast 0.9, entity.generic.explode 1.7, item.trident.riptide_1 1.8, item.crossbow.shoot 0.7 |
| `quirk_hellflame_roar` | Flames roar | `quirk/hellflame_roar` | entity.blaze.shoot 0.9, block.fire.ambient 1.3 |
| `quirk_hellflame_jet` | Fire jet bursts | `quirk/hellflame_jet` | item.firecharge.use 0.7, entity.breeze.shoot 0.8 |
| `quirk_hellflame_vent` | Heat vents | `quirk/hellflame_vent` | block.fire.extinguish 0.8, entity.breeze.shoot 0.6 |
| `quirk_hellflame_beam` | Hellblast fires | `quirk/hellflame_beam` | entity.blaze.shoot 0.5, item.firecharge.use 0.6 +4, block.fire.ambient 1 |
| `quirk_hellflame_comet` | Prominence Burn screams | `quirk/hellflame_comet` | entity.wither.shoot 0.5, entity.blaze.shoot 0.5, entity.generic.explode 0.7, item.firecharge.use 0.5 +14 |
| `quirk_hellflame_whip` | Fire strings whip | `quirk/hellflame_whip` | entity.player.attack.sweep 0.8, item.firecharge.use 1.4 |

### omnitrix

| Event | Where it plays (subtitle) | Old file | Plays now (pitch, delay in ticks) |
|---|---|---|---|
| `omnitrix_core_up` | Omnitrix core pops up | `omnitrix/core_up` | block.piston.extend 1.6 |
| `omnitrix_transform` | Omnitrix transforms | `omnitrix/transform` | entity.breeze.shoot 1, item.trident.riptide_1 1.9 |
| `omnitrix_revert` | Omnitrix reverts | `omnitrix/revert` | block.piston.contract 0.8, block.fire.extinguish 1.7 |
| `omnitrix_timeout` | Omnitrix times out | `omnitrix/timeout` | block.beacon.deactivate 1.8, block.piston.contract 0.7 |
| `omnitrix_warning` | Omnitrix ticks | `omnitrix/warning` | block.comparator.click 1.2 |
| `omnitrix_denied` | Omnitrix clunks | `omnitrix/denied` | block.dispenser.fail 0.65 |
| `omnitrix_stinkfly_wings` | Stinkfly's wings buzz | `omnitrix/stinkfly_wings` | entity.bee.loop 0.75 |
| `omnitrix_stinkfly_wings_up` | Stinkfly takes off | `omnitrix/stinkfly_wings_up` | entity.bat.takeoff 0.8, entity.bee.hurt 0.8 |

### stands

| Event | Where it plays (subtitle) | Old file | Plays now (pitch, delay in ticks) |
|---|---|---|---|
| `stand.star_platinum.clock_tick` | Clock ticks | `stand/star_platinum/clock_tick` | block.comparator.click 1.3, block.wooden_button.click_on 1.9 |
| `stand.the_world.clock_tick` | Clock ticks | `stand/star_platinum/clock_tick` | block.comparator.click 1.3, block.wooden_button.click_on 1.9 |
| `stand.tusk.hole` | Spin hole opens | `stand/tusk/hole` | block.grindstone.use 2 |
| `stand.tusk.wormhole` | Wormhole opens | `stand/tusk/wormhole` | entity.enderman.teleport 1.2 |
| `stand.tusk.hop` | Tusk hopping / bouncing | `stand/tusk/hop` | block.wool.step 1.2 |
| `stand.tusk.bounce` | Tusk hopping / bouncing | `stand/tusk/bounce` | entity.slime.jump_small 1.4 |

### undead

| Event | Where it plays (subtitle) | Old file | Plays now (pitch, delay in ticks) |
|---|---|---|---|
| `undead.part.break` | Body part tears off | `undead/part_break` | block.bone_block.break 0.7, entity.slime.squish 0.7, entity.turtle.egg_break 0.8 |
| `undead.blood.burst` | Blood bursts | `undead/blood_burst` | entity.slime.death 0.6, entity.generic.splash 1.5 |
| `undead.blood.spray` | Blood spurts | `undead/blood_spray` | entity.slime.squish_small 0.9, entity.llama.spit 1 |
| `undead.blood.drip` | Blood drips | `undead/blood_drip` `block/pointed_dripstone/drip_water` | block.pointed_dripstone.drip_water_into_cauldron 0.8 |
| `undead.blood.splat` | Blood splatters | `undead/blood_splat` `block/mud/step` `block/honeyblock/step` | block.honey_block.break 1.3 |
| `undead.blood.jet_loop` | Blood jets roar | `undead/blood_jet_loop` | entity.minecart.inside.underwater 1.2, item.elytra.flying 1.5 |
| `undead.blood.jet_start` | Blood jets burst out | `undead/blood_jet_start` | entity.squid.squirt 1.6, entity.breeze.shoot 0.8 |
| `undead.blood.jet_stop` | Blood jets sputter out | `undead/blood_jet_stop` | entity.slime.squish 0.7, block.honey_block.slide 0.7 +2 |
| `undead.boost.burn_loop` | Flesh sizzles away | `undead/boost_burn_loop` | block.campfire.crackle 1, item.elytra.flying 2 |
| `undead.head.roll` | Head thuds and rolls | `undead/head_roll` | entity.armadillo.roll 0.8 |
| `undead.launch.whoosh` | Body part flies | `undead/launch_whoosh` | entity.player.attack.sweep 0.7, entity.ender_dragon.flap 1.5 |
| `undead.bullet.parts` | Flesh bullet pops | `undead/bullet_parts` | entity.slime.squish_small 1.4, entity.snowball.throw 1.2 |
| `undead.bullet.crimson` | Crimson Bullet fires | `undead/bullet_crimson` | entity.slime.squish 0.8, item.crossbow.shoot 0.7, entity.generic.explode 1.8 |
| `undead.punch.stretch` | Parts Bullet: Arm winds up | `undead/punch_stretch` | item.crossbow.loading_middle 0.8 |
| `undead.punch.fire` | Parts Bullet: Arm fires | `undead/punch_fire` | entity.player.attack.knockback 0.8, item.crossbow.shoot 0.8 |

### spin

| Event | Where it plays (subtitle) | Old file | Plays now (pitch, delay in ticks) |
|---|---|---|---|
| `spin_ball_throw` | Steel Ball thrown | `spin/spin_ball_throw` (kept, clip only) | entity.snowball.throw 0.8 |
| `spin_ball_hit` | Steel Ball strikes | `spin/spin_ball_hit` (kept, clip only) | block.metal.place 0.7, entity.player.attack.strong 0.8 |
| `spin_ball_catch` | Steel Ball caught | `spin/spin_ball_catch` (kept, clip only) | item.armor.equip_leather 1.2 |
| `spin_golden_release` | Golden Spin released | `spin/spin_golden_release` (kept, clip only) | item.trident.riptide_1 1.2, entity.generic.explode 1.3 |
| `spin_ball_breaker` | Ball Breaker strikes | `spin/spin_ball_breaker` (kept, clip only) | entity.warden.attack_impact 0.7 +12, item.mace.smash_ground 0.9 +12 |
| `spin_quake` | Spin Quake slams | `spin/spin_quake` (kept, clip only) | item.mace.smash_ground 0.75, block.deepslate.break 0.6 +2 |
| `spin_leap` | Spin Leap | `spin/spin_leap` (kept, clip only) | entity.goat.long_jump 0.9 +3 |
| `spin_whistle` | Whistle for a horse | `spin/spin_whistle` | block.note_block.flute 1.5, block.note_block.flute 2 +8 |

### moon

| Event | Where it plays (subtitle) | Old file | Plays now (pitch, delay in ticks) |
|---|---|---|---|
| `moonfolk_ambient` | Moonfolk murmurs | `moon/hum` | entity.wandering_trader.ambient 0.8 |
| `moonfolk_yes` | Moonfolk agrees | `moon/yes` | entity.wandering_trader.yes 0.8 |
| `moonfolk_no` | Moonfolk refuses | `moon/no` | entity.wandering_trader.no 0.8 |
| `moonfolk_hurt` | Moonfolk hurts | `moon/hurt` | entity.wandering_trader.hurt 0.85 |
| `moonfolk_death` | Moonfolk dies | `moon/death` | entity.wandering_trader.death 0.7 |
| `moonfolk_cheer` | Moonfolk cheers | `moon/cheer` | entity.wandering_trader.yes 1, entity.villager.celebrate 0.9 +5 |
| `air_veil` | Air Veil shimmers | `moon/veil` | entity.breeze.idle_air 1.4 |
| `bone_horn` | Bone Horn sounds | `moon/horn` | item.goat_horn.sound.3 0.75 |
| `maw_rumble` | Something stirs below | `moon/rumble` | entity.warden.dig 0.85, entity.warden.nearby_closer 0.8 |

### space_gear

| Event | Where it plays (subtitle) | Old file | Plays now (pitch, delay in ticks) |
|---|---|---|---|
| `space_suit_jet` | Suit jets hiss | `space/suit_jet` | item.elytra.flying 1.5 |
| `space_suit_breath` | Suit breathing | `space/suit_breath` | entity.player.breath 0.8 (only in the last minute of air, every 4.5 s; silent before that) |
| `space_suit_clamp` | Boots clamp on | `space/suit_clamp` | block.iron_trapdoor.close 0.7, block.netherite_block.place 0.9 |
| `oxygen_filler_pump` | Oxygen Filler pumps | `space/filler_pump` | block.piston.extend 0.6, block.piston.contract 0.6 +20 |
| `oxygen_filler_hiss` | Air hisses | `space/filler_hiss` | block.fire.extinguish 1.5 |

### rocket

| Event | Where it plays (subtitle) | Old file | Plays now (pitch, delay in ticks) |
|---|---|---|---|
| `projecthero_rocket:beep` | Countdown beeps | `beep` | block.note_block.bit 1, block.note_block.pling 1 |
| `projecthero_rocket:ignite` | Rocket ignites | `ignite` | entity.firework_rocket.launch 0.5, entity.generic.explode 0.6, item.firecharge.use 0.5 +8 |
| `projecthero_rocket:engine` | Rocket roars | `engine` | item.elytra.flying 0.7, entity.minecart.riding 0.7 |
| `projecthero_rocket:land` | Rocket lands | `land` | item.mace.smash_ground 0.8, block.iron_door.close 0.5, block.fire.extinguish 0.6 +6 |
| `projecthero_rocket:clamp` | Rocket part locks in | `clamp` | block.iron_door.close 0.6, block.netherite_block.place 0.6 |
| `projecthero_rocket:hatch` | Hatch closes | `hatch` | block.iron_door.open 0.7, block.fire.extinguish 1.5 |

### eclipse_toad

| Event | Where it plays (subtitle) | Old file | Plays now (pitch, delay in ticks) |
|---|---|---|---|
| `projecthero_eclipse_toad:croak` | Eclipse Toad croaks | `croak` | entity.frog.ambient 0.6, entity.ravager.ambient 0.7 |
| `projecthero_eclipse_toad:roar` | Eclipse Toad roars | `roar` | entity.ravager.roar 0.65, entity.frog.ambient 0.5 +2, entity.ender_dragon.growl 0.7 |
| `projecthero_eclipse_toad:wake` | The ground shakes | `wake` | entity.warden.dig 0.95, entity.warden.emerge 1.1 |
| `projecthero_eclipse_toad:slam` | Eclipse Toad crashes down | `slam` | item.mace.smash_ground_heavy 0.9, entity.generic.explode 0.6, block.deepslate.break 0.5 +2 |
| `projecthero_eclipse_toad:bite` | Huge jaws snap shut | `bite` | entity.ravager.attack 0.6, block.bone_block.break 0.5, entity.evoker_fangs.attack 0.6 |
| `projecthero_eclipse_toad:step` | Eclipse Toad lumbers | `step` | item.mace.smash_ground 0.7, entity.warden.step 0.6 |
| `projecthero_eclipse_toad:inhale` | Eclipse Toad breathes in | `inhale` | entity.breeze.whirl 0.6, entity.phantom.swoop 1.4, entity.breeze.inhale 0.5, entity.breeze.inhale 0.5 +40 |
| `projecthero_eclipse_toad:gulp` | Eclipse Toad swallows | `gulp` | entity.slime.squish 0.5, entity.generic.drink 0.5, entity.slime.squish 0.5 +8 |
| `projecthero_eclipse_toad:tongue` | Tongue lashes out | `tongue` | entity.frog.tongue 0.7, entity.player.attack.sweep 0.6 |
| `projecthero_eclipse_toad:spit` | Eclipse Toad is sick | `spit` | entity.llama.spit 0.5, entity.ghast.shoot 0.6, entity.slime.squish 0.5 |
| `projecthero_eclipse_toad:heart` | Huge heart beats | `heart` | entity.warden.heartbeat 1 |
| `projecthero_eclipse_toad:death` | Eclipse Toad dies | `death` | entity.ravager.death 0.55, entity.warden.death 0.8 +24, entity.frog.death 0.5 +70 |
| `projecthero_eclipse_toad:music` | the fight | `music` | the old file again: the user chose it over music_disc.creator |

### saiyan

| Event | Where it plays (subtitle) | Old file | Plays now (pitch, delay in ticks) |
|---|---|---|---|
| `saiyan_exhausted` | Saiyan runs out of Ki | `saiyan/exhausted` | block.fire.extinguish 0.6, entity.breeze.land 0.7 |
| `saiyan_aura_loop_gold` | Golden aura roars | `saiyan/aura_loop_gold` | item.elytra.flying 1.2 |
| `saiyan_aura_loop_red` | Crimson aura burns | `saiyan/aura_loop_red` | item.elytra.flying 0.9 |
| `saiyan_transform_burst` | Saiyan transforms | `saiyan/transform_burst` | entity.generic.explode 1 |
| `saiyan_power_down` | Aura fades | `saiyan/power_down` | block.fire.extinguish 0.8 |
| `saiyan_ki_dash` | Saiyan takes off | `saiyan/ki_dash` | entity.breeze.shoot 1 |
| `saiyan_take_off` | Saiyan takes off | `saiyan/ki_dash` | entity.breeze.shoot 0.8 |
| `saiyan_land` | Saiyan lands | `saiyan/ki_dash` | entity.breeze.shoot 0.7 |
| `saiyan_land_heavy` | Saiyan crashes down | `saiyan/ki_dash` | item.mace.smash_ground 0.9 |
| `saiyan_ui_dodge` | Saiyan sidesteps | `saiyan/ki_dash` | entity.breeze.shoot 1.9 |
| `saiyan_swing` | Fist cuts the air | `saiyan/ki_dash` | entity.player.attack.sweep 1.1 |
| `saiyan_ki_blast` | Ki blast fires | `saiyan/ki_dash` | entity.breeze.shoot 1.9 |
| `saiyan_rain_shot` | Ki blast fires | `saiyan/ki_dash` | entity.breeze.shoot 1.7 |
| `saiyan_spirit_bomb_throw` | Spirit Bomb thrown | `saiyan/ki_dash` | entity.breeze.shoot 0.5 |
| `saiyan_spirit_bomb_explode` | Spirit Bomb explodes | `saiyan/power_down` | entity.generic.explode 0.5 |
