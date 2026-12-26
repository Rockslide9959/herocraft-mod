// v0.18.11 Vision moves: lang (key by key), Guidebook rows, tests. Every anchor must match exactly once.
const fs = require('fs');
const L = 'src/main/resources/assets/projecthero/lang/en_us.json';
let s = fs.readFileSync(L, 'utf8'); const crlf = s.includes('\r\n'); s = s.replace(/\r\n/g, '\n');
const line = k => { const m = s.match(new RegExp('^  "' + k.replace(/\./g, '\\.') + '": .*$', 'm')); if (!m) throw new Error('no key ' + k); return m[0]; };
const set = (k, v) => { const l = line(k); s = s.replace(l, () => '  ' + JSON.stringify(k) + ': ' + JSON.stringify(v) + (l.endsWith(',') ? ',' : '')); };
const after = (k, rows) => { const l = line(k); if (!l.endsWith(',')) throw new Error('last key ' + k); s = s.replace(l, () => l + '\n' + rows.map(([a, b]) => '  ' + JSON.stringify(a) + ': ' + JSON.stringify(b) + ',').join('\n')); };
const drop = k => { s = s.replace(line(k) + '\n', ''); };
const A = 'projecthero.vision.ability.', M = 'message.projecthero.vision.';
set(M + 'acquired_hint', 'Double-tap Space to fly. H projects a hologram of your own face and body, Shift+V makes you intangible. Hold Left-Alt for your moves.');
after(M + 'no_target', [[M + 'mind_resisted', "You can't control that mind"], [M + 'entomb_refused', "You can't sink that into the ground"]]);
drop(M + 'grip_none');
after('hud.projecthero.vision.dense', [['hud.projecthero.vision.veiled', 'Veiled']]);
set(A + 'mind_beam.desc', 'Tap for a quick shot from your brow: 9 damage, 32 blocks, 4 energy. Hold for the beam: 7 damage every quarter second and a small push, up to 8 s. 6 energy to start, then 12 a second; 1.5 s cooldown.');
set(A + 'solar_lance.desc', 'Hold to charge, let go to fire: a piercing bolt that hits every creature on a 48-block line. 20 damage after a tap, up to 40 after 2 s. 30 energy, 6 s cooldown.');
set(A + 'density_punch', 'Density Combo');
set(A + 'density_punch.desc', 'Three hits, 5 blocks: a light blow (10), a phased one that ignores armour (11), then a diamond-hard slam (18, 8 to everything within 3 blocks, and a launch; 6 more if it hits a wall). 4, 6 and 10 energy, 1.5 s cooldown after the slam.');
set(A + 'phase_strike.desc', 'Your hand phases into a creature (5 blocks) and turns solid: 14 damage that ignores armour and a 2 s stun. Up to 120 health, you also lift it for 3 s: G throws it (10 on impact), R blasts it point-blank (22, 10 energy). No lifting bosses or players. 15 energy, 4 s cooldown.');
after(A + 'phase_strike.desc', [[A + 'mind_control', 'Mind Control'], [A + 'mind_control.desc', 'Look at a creature (24 blocks): for 20 s it fights your enemies and never harms you, your squad or your pets. Then it is itself again. Not on bosses, players or pets, and one at a time. 35 energy, 45 s cooldown.']]);
drop(A + 'mind_pulse'); drop(A + 'mind_pulse.desc');
set(A + 'unleashed.desc', 'Your ultimate. You hover in place and pour out the Mind Stone for 3 s: a huge golden beam (48 blocks) that hits everything along it for 7 every 4 ticks. It ends in an explosion where you aim: up to 30 damage in 5 blocks, no block damage. Look around to sweep it. 80 energy, 2 min cooldown.');
after(A + 'density_dive.desc', [[A + 'entomb', 'Entomb'], [A + 'entomb.desc', 'Sink a creature on the ground (16 blocks) halfway into it: 10 damage and it is stuck for 5 s. It can\'t suffocate and no block changes. A player is only rooted, for 1.5 s. Not on bosses. 20 energy, 10 s cooldown.'],
  [A + 'phase_veil', 'Phase Veil'], [A + 'phase_veil.desc', 'You, your squad mates and your pets within 8 blocks can\'t be hurt for 3 s, and you can all still attack. 40 energy, 60 s cooldown.']]);
drop(A + 'grip'); drop(A + 'grip.desc');
set(A + 'diamond_density.desc', 'Toggle. Turn as dense as diamond: another 50% off every hit (90% in all), no knockback, +6 melee damage, but 35% slower and you can\'t fly. Landing from 2.5 blocks or more shakes the ground: 6 damage plus 0.5 a block (up to 16) in 4.5 blocks. 3 energy a second.');
const inta = JSON.parse('{' + line(A + 'intangibility.desc').replace(/,$/, '') + '}')[A + 'intangibility.desc'];
set(A + 'intangibility.desc', inta + ' Whoever strikes you by hand is dazed for 1 s.');
for (const k of ['hologram_text', 'phasing_text', 'body']) { const key = 'projecthero.guide.vision.' + k; const v = JSON.parse('{' + line(key).replace(/,$/, '') + '}')[key]; set(key, v.replace(/\bPress V\b/g, 'Press H').replace(/\bV again\b/g, 'H again').replace(/nothing turns it off but V\b/g, 'nothing turns it off but H')); console.log(k + ': ' + JSON.parse('{' + line(key).replace(/,$/, '') + '}')[key]); }
JSON.parse(s);
fs.writeFileSync(L, crlf ? s.replace(/\n/g, '\r\n') : s);

function edit(file, pairs) {
  let t = fs.readFileSync(file, 'utf8'); const c = t.includes('\r\n'); t = t.replace(/\r\n/g, '\n');
  for (const [a, b] of pairs) { const n = t.split(a).length - 1; if (n !== 1) throw new Error(file + ': ' + n + ' matches for: ' + a.slice(0, 80)); t = t.replace(a, () => b); }
  fs.writeFileSync(file, c ? t.replace(/\n/g, '\r\n') : t);
}
edit('src/main/java/com/projecthero/mod/hero/guide/HeroPackGuide.java', [
  ['{ { "2x Space", "flight" }, { "Hold R", "mind_beam" }, { "Shift+R", "solar_lance" },\n			{ "G", "density_punch" }, { "Shift+G", "phase_strike" }, { "Z", "mind_pulse" }, { "Shift+Z", "unleashed" }, { "X", "phase_dash" },\n			{ "Shift+X", "density_dive" }, { "C", "grip" }, { "Shift+C", "diamond_density" }, { "V", "hologram" }, { "Shift+V", "intangibility" } };',
   '{ { "2x Space", "flight" }, { "H", "hologram" }, { "R", "mind_beam" },\n			{ "Hold Shift+R", "solar_lance" }, { "G", "density_punch" }, { "Shift+G", "phase_strike" }, { "Z", "mind_control" }, { "Shift+Z", "unleashed" },\n			{ "X", "phase_dash" }, { "Shift+X", "density_dive" }, { "C", "entomb" }, { "Shift+C", "diamond_density" }, { "V", "phase_veil" },\n			{ "Shift+V", "intangibility" } };'],
]);
const T = 'src/gametest/java/com/projecthero/mod/gametest/VisionGameTests.java';
let t = fs.readFileSync(T, 'utf8').replace(/\r\n/g, '\n');
const from = t.indexOf('	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)\n	public void gripHoldsAndThrows'), to = t.indexOf('	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)\n	public void keysFollowTheHouseRules');
if (from < 0 || to < 0) throw new Error('grip test');
const grip = t.slice(from, to);
edit(T, [
  [grip, `	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void phaseStrikeLiftsThenThrowsOrBlasts(GameTestHelper helper) {
		ServerPlayer p = vision(helper, 1.5, 1.5);
		Zombie zb = zombie(helper, 3.5, 1.5, 100);
		look(p, zb);
		helper.assertTrue(VisionMoves.use(p, VisionAbilityManager.STRIKE) && VisionMoves.gripped(p) == zb, "Shift+G lifts it");
		helper.assertTrue(VisionMoves.use(p, VisionAbilityManager.PUNCH) && VisionMoves.gripped(p) == null, "G throws it");
		helper.assertTrue(zb.getDeltaMovement().length() > 1.5, "hurled");
		Vision.clearCooldowns(p);
		zb.setHealth(100f);
		zb.invulnerableTime = 0;
		look(p, zb);
		helper.assertTrue(VisionMoves.use(p, VisionAbilityManager.STRIKE) && VisionMoves.gripped(p) == zb, "lifted again");
		float before = zb.getHealth();
		VisionMoves.startHold(p, VisionAbilityManager.BEAM);
		helper.assertTrue(VisionMoves.gripped(p) == null && near(ratio(before, zb, VisionConfig.HOLD_BLAST_DAMAGE)), "R: 22 point-blank");
		Zombie big = zombie(helper, 3.5, 3.5, 300);
		helper.assertTrue(!VisionMoves.grippable(p, big), "a boss-sized creature is never lifted");
		zb.discard();
		big.discard();
		p.discard();
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void comboRunsLightPhasedSlam(GameTestHelper helper) {
		ServerPlayer p = vision(helper, 1.5, 1.5);
		Zombie zb = zombie(helper, 3.5, 1.5, 140);
		float[] want = { VisionConfig.COMBO_LIGHT_DAMAGE, VisionConfig.COMBO_PHASED_DAMAGE, VisionConfig.PUNCH_DAMAGE };
		for (int i = 0; i < 3; i++) {
			look(p, zb);
			helper.assertTrue(VisionMoves.comboStep(p) == i, "hit " + (i + 1) + " is next");
			float before = zb.getHealth();
			helper.assertTrue(VisionMoves.use(p, VisionAbilityManager.PUNCH) && near(ratio(before, zb, want[i])), "hit " + (i + 1) + ": " + (before - zb.getHealth()));
			helper.assertTrue(Vision.cooldownRemaining(p, VisionAbilityManager.PUNCH) == (i == 2 ? VisionConfig.PUNCH_COOLDOWN : VisionConfig.COMBO_GAP), "its cooldown");
			Vision.clearCooldowns(p);
		}
		helper.assertTrue(VisionMoves.comboStep(p) == 0, "then it starts over");
		zb.discard();
		p.discard();
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void mindControlTurnsAMobAndLetsItGo(GameTestHelper helper) {
		ServerPlayer p = vision(helper, 1.5, 1.5);
		Zombie zb = zombie(helper, 3.5, 1.5, 40);
		Zombie boss = zombie(helper, 5.5, 5.5, 300);
		ServerPlayer other = mock(helper, 5.5, 1.5);
		helper.assertTrue(!VisionMind.controllable(p, boss) && !VisionMind.controllable(p, other), "never a boss or a player");
		look(p, zb);
		helper.assertTrue(VisionMoves.use(p, VisionAbilityManager.MIND) && VisionMoves.controlled(p) == zb, "Z controls it");
		helper.assertTrue(p.getUUID().equals(VisionMind.controller(zb)) && !HeroTargets.canHarm(p, zb), "his own attacks leave it alone");
		helper.assertTrue(!VisionDamage.allowDamage(p, p.damageSources().mobAttack(zb), 6f), "it can't hurt him");
		net.minecraft.nbt.CompoundTag saved = zb.saveWithoutId(new net.minecraft.nbt.CompoundTag());
		helper.assertTrue(!saved.toString().contains("vision_controller"), "never saved: a restart frees it");
		Vision.clearTransient(p); // death, log-out, another world
		helper.assertTrue(VisionMind.controller(zb) == null && zb.getTarget() == null && HeroTargets.canHarm(p, zb), "its own mind again");
		zb.discard();
		boss.discard();
		other.discard();
		p.discard();
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void entombSinksAndGivesBack(GameTestHelper helper) {
		ServerPlayer p = vision(helper, 1.5, 1.5);
		Zombie zb = zombie(helper, 4.5, 1.5, 100);
		zb.setOnGround(true);
		double y = zb.getY();
		BlockPos under = zb.getOnPos();
		var block = helper.getLevel().getBlockState(under);
		look(p, zb);
		helper.assertTrue(VisionMoves.use(p, VisionAbilityManager.ENTOMB) && VisionEntomb.entombed(zb), "C entombs it");
		helper.assertTrue(!zb.hurt(zb.damageSources().inWall(), 5f), "the ground never suffocates it");
		helper.assertTrue(zb.saveWithoutId(new net.minecraft.nbt.CompoundTag()).toString().contains("vision_entombed_y"), "its height is saved");
		zb.setPos(zb.getX(), y - 1.0, zb.getZ());
		Vision.clearTransient(p);
		helper.assertTrue(!VisionEntomb.entombed(zb) && close(zb.getY(), y), "back on top when he lets go");
		helper.assertTrue(helper.getLevel().getBlockState(under) == block, "no block changed");
		helper.assertTrue(VisionConfig.ENTOMB_PLAYER_TICKS <= 40, "a player is held only for a moment");
		zb.discard();
		p.discard();
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void phaseVeilProtectsHimAndHisPets(GameTestHelper helper) {
		ServerPlayer p = vision(helper, 1.5, 1.5);
		var wolf = helper.spawnWithNoFreeWill(EntityType.WOLF, new Vec3(3.5, 2.0, 1.5));
		wolf.tame(p);
		Zombie zb = zombie(helper, 5.5, 1.5, 100);
		helper.assertTrue(VisionMoves.use(p, VisionAbilityManager.VEIL), "V: the veil");
		helper.assertTrue(VisionVeil.veiled(p) && VisionVeil.veiled(wolf) && !VisionVeil.veiled(zb), "him and his wolf, not the zombie");
		helper.assertTrue(!wolf.hurt(wolf.damageSources().mobAttack(zb), 4f), "the wolf can't be hurt");
		float before = zb.getHealth();
		VisionMoves.punchHit(p, zb);
		helper.assertTrue(zb.getHealth() < before, "he can still attack");
		wolf.discard();
		zb.discard();
		p.discard();
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void lanceQuakeAndPhaseStun(GameTestHelper helper) {
		ServerPlayer p = vision(helper, 1.5, 1.5);
		Zombie zb = zombie(helper, 3.5, 1.5, 100);
		helper.assertTrue(close(VisionMoves.lanceDamage(0), 20) && close(VisionMoves.lanceDamage(VisionConfig.LANCE_FULL_TICKS), 40)
				&& VisionMoves.lanceDamage(26) > 20 && VisionMoves.lanceDamage(26) < 40, "20 to 40 with the charge");
		helper.assertTrue(close(VisionMoves.quakeDamage(4), 8) && close(VisionMoves.quakeDamage(500), VisionConfig.QUAKE_MAX_DAMAGE), "6 + 0.5 a block, up to 16");
		helper.assertTrue(VisionMoves.use(p, VisionAbilityManager.PHASE), "intangible");
		helper.assertTrue(!VisionDamage.allowDamage(p, p.damageSources().mobAttack(zb), 6f) && zb.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "whoever strikes him is dazed");
		zb.discard();
		p.discard();
		helper.succeed();
	}

	/** A save from before v0.18.11 (no marks, cooldowns of moves that are gone) loads and is cleaned on joining. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void oldSavesLoad(GameTestHelper helper) {
		ServerPlayer p = vision(helper, 1.5, 1.5);
		try {
			var tag = net.minecraft.nbt.TagParser.parseTag("{has_power:1b,energy:55f,hologram:1b,ability_ready_at:{mind_pulse:999999L,grip:999999L,phase_dash:5L}}");
			p.setAttached(VisionAttachments.STATE, VisionState.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, tag).getOrThrow());
		} catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
			throw new IllegalStateException(e);
		}
		Vision.onPlayerJoin(p);
		VisionState s = Vision.state(p);
		helper.assertTrue(s.hasPower && close(s.energy, 55) && s.hologram, "power, energy and hologram kept");
		helper.assertTrue(!s.abilityReadyAt.containsKey("mind_pulse") && !s.abilityReadyAt.containsKey("grip") && s.abilityReadyAt.containsKey("phase_dash"),
				"only the gone moves' cooldowns are dropped");
		p.discard();
		helper.succeed();
	}

`],
  ['// ---------------------------------------------------------------- V: the hologram', '// ---------------------------------------------------------------- H: the hologram'],
  ['"V projects the hologram"', '"H projects the hologram"'], ['"V again drops it"', '"H again drops it"'],
  ['		helper.assertTrue(VisionAbilityManager.HOLOGRAM.equals(VisionAbilityManager.moveFor(com.projecthero.mod.hero.AbilitySlot.SLOT_5, false)),\n				"V = the hologram");',
   `		helper.assertTrue(VisionAbilityManager.VEIL.equals(VisionAbilityManager.moveFor(com.projecthero.mod.hero.AbilitySlot.SLOT_5, false)), "V = Phase Veil");
		VisionAbilityManager.pressHologram(p);
		helper.assertTrue(Vision.hologram(p), "H = the hologram when Vision has the keys");
		Vision.clearCooldowns(p);
		var exp = p.getAttachedOrCreate(com.projecthero.mod.attachment.ModAttachments.EXPERIMENTAL_STATE);
		String was = exp.activePower;
		exp.activePower = "power_02_laser_vision";
		VisionAbilityManager.pressHologram(p);
		helper.assertTrue(Vision.hologram(p), "with another power selected H is not his");
		exp.activePower = was;`],
  ['"H and N do nothing"', '"H and N are not ability slots of his"'],
  ['		helper.assertTrue(VisionMoves.startHold(p, VisionAbilityManager.BEAM) && Vision.beaming(p), "R held: the beam burns");\n		helper.assertTrue(close(Vision.energy(p), VisionConfig.ENERGY_MAX - VisionConfig.BEAM_START_COST), "6 to start");',
   `		float shot = zb.getHealth();
		helper.assertTrue(VisionMoves.startHold(p, VisionAbilityManager.BEAM) && !Vision.beaming(p), "R down: not a beam yet");
		VisionMoves.release(p, VisionAbilityManager.BEAM);
		helper.assertTrue(near(ratio(shot, zb, VisionConfig.SHOT_DAMAGE)) && close(Vision.energy(p), VisionConfig.ENERGY_MAX - VisionConfig.SHOT_COST), "let go at once: the quick shot, 9 for 4 energy");
		zb.invulnerableTime = 0;
		edit(p, s -> s.beam = true);`],
  ['		// Z: Mind Stone Pulse\n		float ba = a.getHealth();\n		helper.assertTrue(VisionMoves.use(p, VisionAbilityManager.PULSE), "Z: the pulse");\n		helper.assertTrue(close(Vision.energy(p), VisionConfig.ENERGY_MAX - VisionConfig.PULSE_COST), "25 energy");\n		helper.assertTrue(near(ratio(ba, a, VisionConfig.PULSE_DAMAGE)) && a.hasEffect(MobEffects.GLOWING), "12 and Glowing");\n', ''],
  ['VisionMoves.use(p, VisionAbilityManager.LANCE) && Vision.chargingLance(p)', 'VisionMoves.startHold(p, VisionAbilityManager.LANCE) && Vision.chargingLance(p)'],
  ['VisionMoves.use(p, VisionAbilityManager.PULSE), "nothing else', 'VisionMoves.use(p, VisionAbilityManager.VEIL), "nothing else'],
  ['import com.projecthero.mod.vision.VisionDamage;\n', 'import com.projecthero.mod.vision.VisionDamage;\nimport com.projecthero.mod.vision.VisionEntomb;\n'],
  ['import com.projecthero.mod.vision.VisionFlight;\n', 'import com.projecthero.mod.vision.VisionFlight;\nimport com.projecthero.mod.vision.VisionMind;\n'],
  ['import com.projecthero.mod.vision.VisionMoves;\n', 'import com.projecthero.mod.vision.VisionMoves;\nimport com.projecthero.mod.vision.VisionVeil;\n'],
  ['import com.projecthero.mod.hero.HeroTiers;\n', 'import com.projecthero.mod.combat.HeroTargets;\nimport com.projecthero.mod.hero.HeroTiers;\n'],
]);
console.log('ok');
