// v0.18.2 (user: "a lot of sounds in the mod ... sound ai generated ... replace them with minecraft sounds"): what every sound our own scripts
// used to synthesise plays now. event -> layers, the first one is the event's own entry, the rest play with it (assets/<ns>/sound_layers.json).
// A layer: [vanilla event, volume, pitch, delay in ticks, opts]. Volumes are relative: apply.js matches the mix to the old sound's loudness.
// opts: n = ignore the volumes vanilla gives the files (frogs are 0.1-0.3), one = the first file only.  Event opts: att, loop (looped by code), gain (dB).
const G = module.exports = {};
G.guns = {
	gun_pistol_fire: [['entity.firework_rocket.blast', 1, 1.5], ['entity.generic.explode', 0.8, 2], ['block.iron_trapdoor.close', 0.5, 1.6]],
	gun_rifle_fire: [['entity.generic.explode', 1, 2], ['entity.firework_rocket.blast', 1, 1.2]],
	gun_shotgun_fire: [['entity.generic.explode', 1, 1.45], ['entity.firework_rocket.large_blast', 0.75, 1.15]],
	gun_sniper_fire: [['entity.firework_rocket.large_blast', 1, 0.95], ['entity.generic.explode', 0.75, 1.1], ['item.crossbow.shoot', 0.5, 0.7]],
	gun_pistol_far: [['entity.firework_rocket.large_blast_far', 1, 1.6]],
	gun_rifle_far: [['entity.firework_rocket.large_blast_far', 1, 1.35]],
	gun_shotgun_far: [['entity.firework_rocket.large_blast_far', 1, 1.1], ['entity.generic.explode', 0.2, 0.9]],
	gun_sniper_far: [['entity.firework_rocket.large_blast_far', 1, 0.85], ['entity.generic.explode', 0.3, 0.7]],
	gun_dry: [['block.dispenser.fail', 1, 1.8]],
	gun_mag_out: [['block.iron_door.open', 1, 1.6]],
	gun_mag_in: [['block.iron_trapdoor.close', 1, 1.1]],
	gun_rack: [['block.iron_door.open', 1, 1.7], ['block.iron_trapdoor.close', 1, 1.5, 3]],
	gun_pump: [['block.iron_door.open', 1, 1.4], ['block.iron_door.close', 1, 1.4, 4]],
	gun_bolt: [['block.iron_trapdoor.open', 1, 1.5], ['block.iron_door.close', 1, 1.6, 6]],
	gun_shell_in: [['block.iron_trapdoor.close', 1, 1.9]],
	gun_impact: [['block.stone.break', 1, 1.6]],
	gun_ricochet: [['entity.arrow.shoot', 1, 2], ['block.stone.break', 0.6, 1.8]],
	gun_flesh: [['entity.player.attack.strong', 1, 0.9], ['entity.slime.squish_small', 0.5, 1.2]],
};
G.spiderman = {
	spider_thwip: [['entity.fishing_bobber.throw', 1, 1.9], ['block.cobweb.place', 0.6, 1.7]],
	spider_zip: [['entity.player.attack.sweep', 1, 1.3], ['item.crossbow.quick_charge_3', 0.7, 1.6]],
	spider_splat: [['entity.slime.squish_small', 1, 1], ['block.cobweb.break', 1, 0.9]],
	spider_sense: [['block.sculk_sensor.clicking', 1, 1.6], ['entity.warden.heartbeat', 0.5, 1.6]],
};
G.wolverine = {
	wolverine_sniff: [['entity.warden.sniff', 1, 1.9, 0, { n: 1 }], ['entity.fox.sniff', 1, 0.75, 0, { n: 1 }]],
	wolverine_heal_crackle: [['entity.turtle.egg_crack', 1, 0.9], ['entity.slime.squish_small', 0.3, 0.7]],
	wolverine_heal_sizzle: [['block.fire.extinguish', 1, 1.1]],
	wolverine_heal_surge: [['entity.slime.squish', 0.7, 0.6], ['block.fire.extinguish', 0.5, 0.75], ['block.bone_block.break', 1, 0.7, 9], ['entity.turtle.egg_crack', 0.8, 0.7, 20]],
};
G.hero_landing = {
	hero_landing_impact: [['entity.warden.attack_impact', 1, 0.9], ['item.mace.smash_ground', 0.6, 1.1], ['block.deepslate.break', 0.9, 0.6], ['entity.player.big_fall', 0.9, 0.6]],
	hero_landing_hardlight: [['entity.breeze.shoot', 1, 0.8], ['block.respawn_anchor.set_spawn', 0.5, 1.7]],
	hero_landing_cosmic: [['item.trident.riptide_1', 1, 1.2], ['entity.ender_dragon.flap', 0.6, 0.8]],
};
G.green_lantern_mech = {
	gl_mech_drill_spin: [['ui.stonecutter.take_result', 1, 0.9]], // (every 4 ticks or so: short)
	gl_mech_drill_grind: [['block.grindstone.use', 1, 1], ['block.stone.break', 0.7, 0.7]],
	gl_mech_drill_charge: [['block.grindstone.use', 1, 0.6], ['entity.breeze.shoot', 0.8, 0.6]],
	gl_mech_giga_break: [['item.mace.smash_ground_heavy', 1, 1], ['entity.generic.explode', 0.9, 0.7], ['block.grindstone.use', 0.8, 0.5, 2], ['block.deepslate.break', 0.8, 0.5, 6]],
	gl_mech_katana_draw: [['item.trident.throw', 0.8, 1.2], ['item.axe.scrape', 1, 1.2], ['item.armor.equip_netherite', 0.7, 1.4]],
	gl_mech_katana_sheath: [['item.axe.scrape', 0.7, 1.7], ['block.iron_trapdoor.close', 1, 1.1, 8]],
	gl_mech_katana_swish: [['entity.ender_dragon.flap', 1, 1.6], ['entity.player.attack.sweep', 0.9, 0.9]],
	gl_mech_katana_hit: [['item.trident.hit', 1, 0.8], ['entity.player.attack.crit', 0.9, 0.7]],
	gl_mech_katana_iaido: [['item.trident.riptide_1', 1, 1.5], ['entity.player.attack.sweep', 1, 0.6]],
};
G.quirks = {
	quirk_whoosh: [['entity.player.attack.sweep', 1, 0.7], ['entity.ender_dragon.flap', 0.4, 1.9]],
	quirk_impact: [['entity.player.attack.strong', 1, 0.8], ['entity.player.attack.knockback', 0.8, 0.9]],
	quirk_impact_heavy: [['entity.warden.attack_impact', 1, 0.8], ['entity.player.attack.knockback', 0.9, 0.6], ['entity.generic.explode', 0.6, 1.4]],
	quirk_charge_up: [['entity.breeze.inhale', 1, 1], ['entity.warden.sonic_charge', 0.4, 1.4]],
	quirk_charge_loop: [['block.beacon.ambient', 1, 1.1]],
	quirk_ultimate_sting: [['block.beacon.activate', 1, 0.9], ['entity.generic.explode', 0.6, 0.9], ['item.trident.riptide_2', 0.6, 1]],
	quirk_meter_warning: [['block.dispenser.fail', 1, 0.8], ['block.dispenser.fail', 1, 0.65, 3]],
	quirk_combo: [['entity.player.attack.crit', 1, 1.1], ['entity.firework_rocket.blast', 0.3, 1.6]],
	quirk_ultra_ready: [['entity.player.levelup', 1, 1.3]],
	quirk_erasure_scarf_whip: [['entity.player.attack.sweep', 1, 0.8], ['item.armor.equip_leather', 0.9, 0.8]],
	quirk_erasure_scarf_snap: [['entity.player.attack.strong', 0.9, 1.4], ['entity.leash_knot.place', 1, 1.2]],
	quirk_erasure_glare: [['entity.illusioner.prepare_blindness', 1, 1.5]],
	quirk_erasure_bind: [['item.armor.equip_leather', 1, 0.7], ['entity.leash_knot.break', 0.9, 0.8, 3]],
	quirk_erasure_goggles: [['item.spyglass.use', 1, 0.9, 0, { n: 1 }], ['block.iron_trapdoor.close', 0.25, 2]],
	quirk_zerogravity_touch: [['entity.item.pickup', 0.6, 0.6], ['entity.puffer_fish.blow_up', 1, 1.4]],
	quirk_zerogravity_float: [['entity.breeze.idle_air', 1, 1.2]],
	quirk_zerogravity_release: [['entity.breeze.wind_burst', 0.7, 1.4], ['entity.puffer_fish.blow_out', 1, 0.9]],
	quirk_zerogravity_push: [['entity.breeze.shoot', 1, 1.2], ['entity.player.attack.knockback', 0.4, 1.2]],
	quirk_zerogravity_meteor: [['block.deepslate.break', 1, 0.6], ['block.pointed_dripstone.land', 0.8, 0.7, 2], ['block.gravel.break', 1, 0.6, 5], ['entity.generic.explode', 0.3, 0.8]],
	quirk_overhaul_disassemble: [['block.nether_bricks.break', 1, 0.7], ['entity.turtle.egg_break', 0.9, 1]],
	quirk_overhaul_spike: [['block.deepslate.break', 1, 0.8], ['entity.evoker_fangs.attack', 0.7, 0.9]],
	quirk_overhaul_reassemble: [['block.stone.place', 1, 0.7], ['block.piston.extend', 0.8, 0.6], ['block.stone.place', 1, 0.85, 3], ['block.deepslate.place', 1, 0.6, 7]],
	quirk_dark_shadow_growl: [['entity.polar_bear.warning', 1, 0.8], ['entity.phantom.ambient', 0.35, 0.7]],
	quirk_dark_shadow_whoosh: [['entity.phantom.flap', 1, 1.7], ['entity.player.attack.sweep', 0.7, 0.6]],
	quirk_dark_shadow_roar: [['entity.ravager.roar', 1, 1.5], ['entity.ender_dragon.growl', 0.5, 1.4]],
	quirk_engine_rev: [['entity.minecart.riding', 1, 1.5], ['item.firecharge.use', 0.4, 0.7]],
	quirk_engine_burst: [['entity.firework_rocket.launch', 1, 0.8], ['item.firecharge.use', 0.9, 0.6], ['entity.generic.explode', 0.4, 1.3]],
	quirk_explosion_crackle: [['entity.firework_rocket.twinkle', 1, 1.7]],
	quirk_explosion_blast_small: [['entity.generic.explode', 1, 1.9], ['item.firecharge.use', 0.8, 1.5]],
	quirk_explosion_blast: [['entity.generic.explode', 1, 1.25], ['entity.firework_rocket.large_blast', 0.5, 0.8]],
	quirk_explosion_howitzer: [['entity.generic.explode', 1, 0.7], ['item.mace.smash_ground_heavy', 0.7, 1], ['entity.firework_rocket.large_blast', 0.7, 0.6, 2]],
	quirk_explosion_stun: [['entity.firework_rocket.large_blast', 1, 1.5], ['entity.generic.explode', 0.7, 1.8], ['entity.firework_rocket.twinkle', 0.7, 1, 3]],
	quirk_explosion_pierce: [['entity.firework_rocket.blast', 1, 0.9], ['entity.generic.explode', 0.7, 1.7], ['item.trident.riptide_1', 0.4, 1.8], ['item.crossbow.shoot', 0.6, 0.7]],
	quirk_hellflame_roar: [['entity.blaze.shoot', 1, 0.9], ['block.fire.ambient', 0.8, 1.3]],
	quirk_hellflame_jet: [['item.firecharge.use', 1, 0.7], ['entity.breeze.shoot', 0.5, 0.8]],
	quirk_hellflame_vent: [['block.fire.extinguish', 1, 0.8], ['entity.breeze.shoot', 0.6, 0.6]],
	quirk_hellflame_beam: [['entity.blaze.shoot', 1, 0.5], ['item.firecharge.use', 0.9, 0.6, 4], ['block.fire.ambient', 0.9, 1]],
	quirk_hellflame_comet: [['entity.wither.shoot', 0.6, 0.5], ['entity.blaze.shoot', 1, 0.5], ['entity.generic.explode', 0.6, 0.7], ['item.firecharge.use', 0.9, 0.5, 14]],
	quirk_hellflame_whip: [['entity.player.attack.sweep', 1, 0.8], ['item.firecharge.use', 0.6, 1.4]],
};
G.omnitrix = {
	omnitrix_core_up: [['block.piston.extend', 1, 1.6]],
	omnitrix_transform: [['entity.breeze.shoot', 1, 1], ['item.trident.riptide_1', 0.5, 1.9]],
	omnitrix_revert: [['block.piston.contract', 1, 0.8], ['block.fire.extinguish', 0.3, 1.7]],
	omnitrix_timeout: [['block.beacon.deactivate', 1, 1.8], ['block.piston.contract', 0.8, 0.7]],
	omnitrix_warning: [['block.comparator.click', 1, 1.2]],
	omnitrix_denied: [['block.dispenser.fail', 1, 0.65]],
	omnitrix_stinkfly_wings: { loop: 1, l: [['entity.bee.loop', 1, 0.75]] },
	omnitrix_stinkfly_wings_up: [['entity.bat.takeoff', 1, 0.8], ['entity.bee.hurt', 0.4, 0.8]],
};
G.stands = {
	'stand.star_platinum.clock_tick': [['block.comparator.click', 1, 1.3], ['block.wooden_button.click_on', 0.8, 1.9, 0, { n: 1 }]],
	'stand.the_world.clock_tick': [['block.comparator.click', 1, 1.3], ['block.wooden_button.click_on', 0.8, 1.9, 0, { n: 1 }]],
	'stand.tusk.hole': [['block.grindstone.use', 1, 2]],
	'stand.tusk.wormhole': [['entity.enderman.teleport', 1, 1.2]],
	'stand.tusk.hop': [['block.wool.step', 1, 1.2, 0, { n: 1 }]],
	'stand.tusk.bounce': [['entity.slime.jump_small', 1, 1.4]],
};
G.undead = {
	'undead.part.break': [['block.bone_block.break', 1, 0.7], ['entity.slime.squish', 0.7, 0.7], ['entity.turtle.egg_break', 0.5, 0.8]],
	'undead.blood.burst': [['entity.slime.death', 1, 0.6], ['entity.generic.splash', 0.3, 1.5]],
	'undead.blood.spray': [['entity.slime.squish_small', 1, 0.9], ['entity.llama.spit', 0.6, 1]],
	'undead.blood.drip': [['block.pointed_dripstone.drip_water_into_cauldron', 1, 0.8, 0, { n: 1 }]],
	'undead.blood.splat': [['block.honey_block.break', 1, 1.3]],
	'undead.blood.jet_loop': { loop: 1, l: [['entity.minecart.inside.underwater', 1, 1.2], ['item.elytra.flying', 0.6, 1.5]] },
	'undead.blood.jet_start': [['entity.squid.squirt', 1, 1.6], ['entity.breeze.shoot', 0.5, 0.8]],
	'undead.blood.jet_stop': [['entity.slime.squish', 0.7, 0.7], ['block.honey_block.slide', 1, 0.7, 2, { n: 1 }]],
	'undead.boost.burn_loop': { loop: 1, l: [['block.campfire.crackle', 1, 1, 0, { n: 1 }], ['item.elytra.flying', 0.5, 2]] },
	'undead.head.roll': [['entity.armadillo.roll', 1, 0.8]],
	'undead.launch.whoosh': [['entity.player.attack.sweep', 1, 0.7], ['entity.ender_dragon.flap', 0.5, 1.5]],
	'undead.bullet.parts': [['entity.slime.squish_small', 1, 1.4], ['entity.snowball.throw', 0.7, 1.2]],
	'undead.bullet.crimson': [['entity.slime.squish', 1, 0.8], ['item.crossbow.shoot', 0.8, 0.7], ['entity.generic.explode', 0.25, 1.8]],
	'undead.punch.stretch': { loop: 1, l: [['item.crossbow.loading_middle', 1, 0.8]] },
	'undead.punch.fire': [['entity.player.attack.knockback', 1, 0.8], ['item.crossbow.shoot', 0.8, 0.8]],
};
// the whirr in these is the user's own clip and stays (scratchpad/spin/build_sounds.js, its synthesised parts taken out); keep = that file
G.spin = {
	spin_ball_throw: { keep: 1, l: [['entity.snowball.throw', 0.5, 0.8]] },
	spin_ball_hit: { keep: 1, l: [['block.metal.place', 0.7, 0.7], ['entity.player.attack.strong', 0.8, 0.8]] },
	spin_ball_catch: { keep: 1, l: [['item.armor.equip_leather', 0.8, 1.2]] },
	spin_golden_release: { keep: 1, l: [['item.trident.riptide_1', 0.4, 1.2], ['entity.generic.explode', 0.25, 1.3]] },
	spin_ball_breaker: { keep: 1, l: [['entity.warden.attack_impact', 0.9, 0.7, 12], ['item.mace.smash_ground', 0.6, 0.9, 12]] },
	spin_quake: { keep: 1, l: [['item.mace.smash_ground', 0.7, 0.75], ['block.deepslate.break', 0.8, 0.6, 2]] },
	spin_leap: { keep: 1, l: [['entity.goat.long_jump', 0.8, 0.9, 3]] },
	spin_whistle: [['block.note_block.flute', 1, 1.5], ['block.note_block.flute', 1, 2, 8]],
};
G.moon = {
	moonfolk_ambient: [['entity.wandering_trader.ambient', 1, 0.8]],
	moonfolk_yes: [['entity.wandering_trader.yes', 1, 0.8]],
	moonfolk_no: [['entity.wandering_trader.no', 1, 0.8]],
	moonfolk_hurt: [['entity.wandering_trader.hurt', 1, 0.85]],
	moonfolk_death: [['entity.wandering_trader.death', 1, 0.7]],
	moonfolk_cheer: [['entity.wandering_trader.yes', 1, 1], ['entity.villager.celebrate', 1, 0.9, 5]],
	air_veil: [['entity.breeze.idle_air', 1, 1.4]],
	bone_horn: [['item.goat_horn.sound.3', 1, 0.75]],
	maw_rumble: [['entity.warden.dig', 1, 0.85], ['entity.warden.nearby_closer', 0.8, 0.8]],
};
G.space_gear = {
	space_suit_jet: { loop: 1, l: [['item.elytra.flying', 1, 1.5, 0, { n: 1 }]] },
	space_suit_breath: [['entity.player.breath', 1, 0.8]],
	space_suit_clamp: [['block.iron_trapdoor.close', 1, 0.7], ['block.netherite_block.place', 0.7, 0.9]],
	oxygen_filler_pump: [['block.piston.extend', 1, 0.6], ['block.piston.contract', 1, 0.6, 20]],
	oxygen_filler_hiss: [['block.fire.extinguish', 1, 1.5]],
};
G.rocket = {
	'projecthero_rocket:beep': [['block.note_block.bit', 1, 1], ['block.note_block.pling', 0.8, 1]],
	'projecthero_rocket:ignite': [['entity.firework_rocket.launch', 1, 0.5], ['entity.generic.explode', 0.9, 0.6], ['item.firecharge.use', 0.8, 0.5, 8]],
	'projecthero_rocket:engine': { loop: 1, l: [['item.elytra.flying', 1, 0.7], ['entity.minecart.riding', 1, 0.7]] },
	'projecthero_rocket:land': [['item.mace.smash_ground', 1, 0.8], ['block.iron_door.close', 0.8, 0.5], ['block.fire.extinguish', 0.6, 0.6, 6]],
	'projecthero_rocket:clamp': [['block.iron_door.close', 1, 0.6], ['block.netherite_block.place', 1, 0.6]],
	'projecthero_rocket:hatch': [['block.iron_door.open', 1, 0.7], ['block.fire.extinguish', 0.3, 1.5]],
};
const T = 'projecthero_eclipse_toad:';
G.eclipse_toad = {
	[T + 'croak']: [['entity.frog.ambient', 1, 0.6, 0, { n: 1 }], ['entity.ravager.ambient', 0.5, 0.7]],
	[T + 'roar']: [['entity.ravager.roar', 1, 0.65], ['entity.frog.ambient', 1, 0.5, 2, { n: 1 }], ['entity.ender_dragon.growl', 0.6, 0.7]],
	[T + 'wake']: [['entity.warden.dig', 1, 0.95], ['entity.warden.emerge', 0.6, 1.1]],
	[T + 'slam']: [['item.mace.smash_ground_heavy', 1, 0.9], ['entity.generic.explode', 0.7, 0.6], ['block.deepslate.break', 1, 0.5, 2]],
	[T + 'bite']: [['entity.ravager.attack', 1, 0.6], ['block.bone_block.break', 1, 0.5], ['entity.evoker_fangs.attack', 0.8, 0.6]],
	[T + 'step']: [['item.mace.smash_ground', 0.5, 0.7], ['entity.warden.step', 1, 0.6, 0, { n: 1 }]],
	[T + 'inhale']: [['entity.breeze.whirl', 1, 0.6], ['entity.phantom.swoop', 1, 1.4, 0, { n: 1 }], ['entity.breeze.inhale', 1, 0.5], ['entity.breeze.inhale', 1, 0.5, 40]],
	[T + 'gulp']: [['entity.slime.squish', 1, 0.5], ['entity.generic.drink', 1, 0.5], ['entity.slime.squish', 0.9, 0.5, 8]],
	[T + 'tongue']: [['entity.frog.tongue', 1, 0.7, 0, { n: 1 }], ['entity.player.attack.sweep', 0.6, 0.6]],
	[T + 'spit']: [['entity.llama.spit', 1, 0.5], ['entity.ghast.shoot', 0.6, 0.6], ['entity.slime.squish', 0.9, 0.5]],
	[T + 'heart']: [['entity.warden.heartbeat', 1, 1]],
	[T + 'death']: [['entity.ravager.death', 1, 0.55], ['entity.warden.death', 0.6, 0.8, 24], ['entity.frog.death', 1, 0.5, 70, { n: 1 }]],
	// no 'music' here: the user heard "Creator" in its place and asked for the old track back. Don't replace it.
};
// one entry each, no layers: the always-on Dragon Ball pack replaces these events with the user's clips (only saiyan_exhausted is heard)
const dash = (v, p) => [['entity.breeze.shoot', v, p]];
G.saiyan = {
	saiyan_exhausted: [['block.fire.extinguish', 1, 0.6], ['entity.breeze.land', 0.8, 0.7]],
	saiyan_aura_loop_gold: { loop: 1, l: [['item.elytra.flying', 1, 1.2]] }, saiyan_aura_loop_red: { loop: 1, l: [['item.elytra.flying', 1, 0.9]] },
	saiyan_transform_burst: [['entity.generic.explode', 1, 1]], saiyan_power_down: [['block.fire.extinguish', 1, 0.8]],
	saiyan_ki_dash: dash(1, 1), saiyan_take_off: dash(0.82, 0.8), saiyan_land: dash(0.67, 0.7), saiyan_land_heavy: [['item.mace.smash_ground', 1, 0.9]],
	saiyan_ui_dodge: dash(0.7, 1.9), saiyan_swing: [['entity.player.attack.sweep', 1, 1.1]], saiyan_ki_blast: dash(0.63, 1.9), saiyan_rain_shot: dash(0.7, 1.7),
	saiyan_spirit_bomb_throw: dash(0.45, 0.5), saiyan_spirit_bomb_explode: [['entity.generic.explode', 1, 0.5]],
};
