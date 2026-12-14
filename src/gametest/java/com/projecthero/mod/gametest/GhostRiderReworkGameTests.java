package com.projecthero.mod.gametest;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ghostrider.GhostRider;
import com.projecthero.mod.ghostrider.GhostRiderAbilities;
import com.projecthero.mod.ghostrider.GhostRiderConfig;
import com.projecthero.mod.ghostrider.data.GhostRiderState;
import com.projecthero.mod.ghostrider.entity.HellCycleEntity;
import com.projecthero.mod.ghostrider.entity.HellfireBlastEntity;
import com.projecthero.mod.kryptonian.KryptonianConfig;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.16.5 Ghost Rider rework (the user's list): +11 melee, Regeneration III paid in Hellfire, Superman's sun rate for
 * Hellfire, double hunger, no turning back in combat or near monsters, v0.18.7 day and night (the hellfire pillar at night, the
 * mortal Half Spirit by day, sunrise), the
 * Hellfire Blast as a projectile, and the bike's new keys and numbers. Mock players are not ticked by the server, so
 * time-based checks drive {@link GhostRider#tick} themselves. The revert test sits in its own batch: it looks 20 blocks
 * out for monsters, and other tests' zombies would be that close in the shared grid.
 */
public class GhostRiderReworkGameTests implements FabricGameTest {
	private static ServerPlayer mock(GameTestHelper helper, double x, double y, double z) {
		GhostRider.testDayTime = 18000L; // v0.16.5: the Spirit only rises at night -- the tests run at midnight
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = helper.absoluteVec(new Vec3(x, y, z));
		p.moveTo(at.x, at.y, at.z, 0.0f, 0.0f);
		p.setYHeadRot(0f);
		try {
			java.lang.reflect.Field f = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
			f.setAccessible(true);
			f.setInt(p, 0);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		return p;
	}

	private static ServerPlayer rider(GameTestHelper helper, double x, double y, double z) {
		ServerPlayer p = mock(helper, x, y, z);
		GhostRider.grant(p);
		GhostRider.transform(p);
		GhostRiderState n = GhostRider.state(p).copy();
		n.formChangeAt = helper.getLevel().getGameTime() - 200L;
		n.animId = GhostRiderState.ANIM_NONE;
		p.setAttached(ModAttachments.GHOST_RIDER_STATE, n);
		return p;
	}

	private static void floor(GameTestHelper helper) {
		for (int x = 0; x <= 7; x++) {
			for (int z = 0; z <= 7; z++) {
				helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, 1, z)), Blocks.STONE.defaultBlockState(), 3);
			}
		}
	}

	private static Zombie zombie(GameTestHelper helper, double x, double y, double z) {
		helper.getLevel().getServer().setDifficulty(Difficulty.HARD, true);
		Zombie m = EntityType.ZOMBIE.create(helper.getLevel());
		Vec3 at = helper.absoluteVec(new Vec3(x, y, z));
		m.moveTo(at.x, at.y, at.z, 180.0f, 0.0f);
		m.setNoAi(true);
		m.setPersistenceRequired();
		m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100.0);
		m.setHealth(100f);
		m.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
		m.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD,
				new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.CARVED_PUMPKIN));
		helper.getLevel().addFreshEntity(m);
		return m;
	}

	// ---------------------------------------------------------------- numbers

	@GameTest(template = EMPTY_STRUCTURE)
	public void theReworkNumbers(GameTestHelper helper) {
		helper.assertTrue(GhostRiderConfig.WAVE_DAMAGE == 30f, "Hellfire Wave 30");
		helper.assertTrue(GhostRiderConfig.WHIP_DAMAGE == 18f, "Chain Whip 18");
		helper.assertTrue(GhostRiderConfig.SPIN_DAMAGE == 13f, "Chain Spin 13 a hit");
		helper.assertTrue(GhostRiderConfig.HELLFIRE_REGEN == KryptonianConfig.SOLAR_SUN_PER_SECOND, "Hellfire refills at Superman's sun rate");
		// the bike's speed value settles at 15 / 30 blocks a second on ordinary ground (0.6 friction)
		for (double bps : new double[] { GhostRiderConfig.CYCLE_CRUISE_BPS, GhostRiderConfig.CYCLE_SPRINT_BPS }) {
			double speed = GhostRiderConfig.cycleSpeedFor(bps);
			double v = 0;
			for (int i = 0; i < 200; i++) {
				v = (v + speed * 0.98) * 0.6f * 0.91f;
			}
			double perSecond = v / (0.6f * 0.91f) * 20.0; // the move happens before the friction
			helper.assertTrue(Math.abs(perSecond - bps) < 0.1, bps + " b/s wanted, the physics settles at " + perSecond);
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void meleeBonusWhileTransformed(GameTestHelper helper) {
		ServerPlayer p = mock(helper, 2.5, 2.0, 2.5);
		double base = p.getAttributeValue(Attributes.ATTACK_DAMAGE);
		GhostRider.grant(p);
		helper.assertTrue(p.getAttributeValue(Attributes.ATTACK_DAMAGE) == base, "human: no bonus");
		GhostRider.transform(p);
		helper.assertTrue(Math.abs(p.getAttributeValue(Attributes.ATTACK_DAMAGE) - (base + 11.0)) < 1.0e-6,
				"+11 melee transformed, got " + p.getAttributeValue(Attributes.ATTACK_DAMAGE));
		GhostRider.revert(p);
		helper.assertTrue(p.getAttributeValue(Attributes.ATTACK_DAMAGE) == base, "gone when he turns back");
		helper.succeed();
	}

	// ---------------------------------------------------------------- Regeneration III and its Hellfire

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void regenerationCostsTwoHellfireASecond(GameTestHelper helper) {
		ServerPlayer gr = rider(helper, 2.5, 2.0, 2.5);
		ServerPlayer human = mock(helper, 5.5, 2.0, 2.5);
		GhostRider.grant(human);
		GhostRider.setHellfire(gr, 20f);
		GhostRider.setHellfire(human, 20f);
		helper.onEachTick(() -> {
			gr.tickCount++;
			human.tickCount++;
			GhostRider.tick(gr);
			GhostRider.tick(human);
		});
		helper.runAfterDelay(41, () -> {
			MobEffectInstance regen = gr.getEffect(MobEffects.REGENERATION);
			helper.assertTrue(regen != null && regen.getAmplifier() == GhostRiderConfig.REGEN_AMPLIFIER, "Regeneration III transformed: " + regen);
			helper.assertTrue(human.getEffect(MobEffects.REGENERATION) == null, "none while human");
			float gainGr = GhostRider.hellfire(gr) - 20f;
			float gainHuman = GhostRider.hellfire(human) - 20f;
			helper.assertTrue(gainHuman > 5f, "human: the full sun rate, gained " + gainHuman);
			float expected = gainHuman * (GhostRiderConfig.HELLFIRE_REGEN - GhostRiderConfig.REGEN_HELLFIRE_PER_SECOND) / GhostRiderConfig.HELLFIRE_REGEN;
			helper.assertTrue(Math.abs(gainGr - expected) < 0.01f, "transformed: 2 a second less (" + expected + "), gained " + gainGr);
			GhostRider.revert(gr);
			helper.assertTrue(gr.getEffect(MobEffects.REGENERATION) == null, "the regeneration ends with the change");
			helper.succeed();
		});
	}

	// ---------------------------------------------------------------- food

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 20)
	public void foodGoesTwiceAsFastTransformed(GameTestHelper helper) {
		ServerPlayer gr = rider(helper, 2.5, 2.0, 2.5);
		ServerPlayer human = mock(helper, 5.5, 2.0, 2.5);
		GhostRider.grant(human);
		gr.getFoodData().setExhaustion(0f);
		human.getFoodData().setExhaustion(0f);
		GhostRider.tick(gr);
		GhostRider.tick(human);
		helper.runAfterDelay(1, () -> {
			gr.causeFoodExhaustion(1f);
			human.causeFoodExhaustion(1f);
			GhostRider.tick(gr);
			GhostRider.tick(human);
			float g = gr.getFoodData().getExhaustionLevel();
			float h = human.getFoodData().getExhaustionLevel();
			helper.assertTrue(Math.abs(g - 2f) < 1.0e-3f, "transformed: 1 exhaustion counts double, got " + g);
			helper.assertTrue(Math.abs(h - 1f) < 1.0e-3f, "human: unchanged, got " + h);
			helper.succeed();
		});
	}

	// ---------------------------------------------------------------- turning back

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60, batch = "ghost_rider_revert")
	public void noTurningBackNearMonstersOrInAFight(GameTestHelper helper) {
		floor(helper);
		ServerPlayer p = rider(helper, 1.5, 2.0, 1.5);
		Zombie z = zombie(helper, 1.5, 2.0, 11.5); // 10 blocks off
		GhostRider.toggleForm(p);
		helper.assertTrue(GhostRider.transformed(p), "H refused: a zombie within 20 blocks");
		helper.assertTrue("message.projecthero.ghost_rider.revert_hostile".equals(GhostRider.revertRefusal(p)), "the reason: the monster");
		ServerPlayer q = rider(helper, 5.5, 2.0, 1.5);
		q.invulnerableTime = 0;
		q.hurt(q.damageSources().mobAttack(z), 1f);
		z.discard();
		helper.assertTrue(GhostRider.inCombat(q), "a blow taken puts him in combat");
		helper.assertTrue("message.projecthero.ghost_rider.revert_combat".equals(GhostRider.revertRefusal(q)), "the reason: the fight");
		helper.assertTrue(GhostRider.revertRefusal(p) == null, "the zombie is gone: nothing holds p");
		helper.runAfterDelay(21, () -> { // past H's debounce
			GhostRider.toggleForm(p);
			helper.assertFalse(GhostRider.transformed(p), "out of combat, nothing near: H turns him back");
			GhostRider.toggleForm(q);
			helper.assertTrue(GhostRider.transformed(q), "still within 5 s of the blow: refused");
			helper.succeed();
		});
	}

	// ---------------------------------------------------------------- death (v0.18.7 day and night)

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = GhostRiderConfig.PILLAR_TICKS + 40)
	public void atNightAKillingBlowIsAPillarThenHeReforms(GameTestHelper helper) {
		ServerPlayer p = rider(helper, 2.5, 2.0, 2.5);
		helper.assertTrue(GhostRider.fullSpirit(p) && GhostRider.immortalNow(p), "midnight, the full Spirit: immortal");
		Zombie z = zombie(helper, 2.5, 2.0, 5.5);
		z.setTarget(p);
		p.invulnerableTime = 0;
		p.hurt(p.damageSources().generic(), 500f);
		helper.assertTrue(p.isAlive() && !p.isDeadOrDying(), "a killing blow at night doesn't kill");
		helper.assertTrue(GhostRider.inPillar(p), "he is a pillar of hellfire");
		helper.assertTrue(GhostRider.pillarTicksLeft(p) == GhostRiderConfig.PILLAR_TICKS, "for 3 s: " + GhostRider.pillarTicksLeft(p));
		helper.assertTrue(z.getTarget() == null, "the monster drops him");
		helper.assertFalse(com.projecthero.mod.event.boss.BossTargets.isVictim(z, p), "and no boss can pick him");
		float held = p.getHealth();
		p.invulnerableTime = 0;
		p.hurt(p.damageSources().mobAttack(z), 50f);
		helper.assertTrue(p.getHealth() == held, "the pillar can't be hit");
		GhostRider.toggleForm(p);
		helper.assertTrue(GhostRider.inPillar(p) && GhostRider.fullSpirit(p), "nothing to change while reforming");
		helper.runAfterDelay(GhostRiderConfig.PILLAR_TICKS + 2, () -> {
			GhostRider.tick(p);
			helper.assertFalse(GhostRider.inPillar(p), "the pillar burns out");
			float want = p.getMaxHealth() * GhostRiderConfig.REFORM_HEALTH_FRACTION;
			helper.assertTrue(Math.abs(p.getHealth() - want) < 0.01f, "reformed on half his max health: " + want + ", got " + p.getHealth());
			helper.assertTrue(GhostRider.fullSpirit(p), "still the full Spirit");
			// no limit at night: the next killing blow is a pillar again
			p.invulnerableTime = 0;
			p.hurt(p.damageSources().generic(), 500f);
			helper.assertTrue(p.isAlive() && GhostRider.inPillar(p), "and again");
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theVoidAndKillStillKillAtNight(GameTestHelper helper) {
		ServerPlayer p = rider(helper, 2.5, 2.0, 2.5);
		p.hurt(p.damageSources().fellOutOfWorld(), Float.MAX_VALUE);
		helper.assertTrue(p.isDeadOrDying() && !GhostRider.inPillar(p), "the void kills the full Spirit at night");
		ServerPlayer q = rider(helper, 5.5, 2.0, 2.5);
		q.hurt(q.damageSources().genericKill(), Float.MAX_VALUE);
		helper.assertTrue(q.isDeadOrDying(), "/kill too");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void byDayTheHalfSpiritDies(GameTestHelper helper) {
		ServerPlayer p = mock(helper, 2.5, 2.0, 2.5);
		GhostRider.grant(p);
		GhostRider.testDayTime = 6000L; // all in this one tick, so the borrowed noon never reaches another test
		try {
			GhostRider.toggleForm(p);
			helper.assertTrue(GhostRider.halfSpirit(p), "H by day: the Half Spirit");
			helper.assertFalse(GhostRider.immortalNow(p), "mortal by day");
			p.invulnerableTime = 0;
			p.hurt(p.damageSources().generic(), 500f);
			helper.assertTrue(p.isDeadOrDying() && !GhostRider.inPillar(p), "a killing blow by day kills");
		} finally {
			GhostRider.testDayTime = 18000L;
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theHalfSpiritHitsAtSeventyAndTakesForty(GameTestHelper helper) {
		ServerPlayer p = mock(helper, 2.5, 2.0, 2.5);
		GhostRider.grant(p);
		double base = p.getAttributeValue(Attributes.ATTACK_DAMAGE);
		Zombie z = zombie(helper, 2.5, 2.0, 5.5);
		GhostRider.testDayTime = 6000L;
		try {
			float hp = z.getHealth();
			com.projecthero.mod.ghostrider.GhostRiderCombat.strike(p, z, p.position(), 10f, 0.0, 0.0, 0);
			helper.assertTrue(Math.abs((hp - z.getHealth()) - 6f) < 0.6f, "a human's move hits at 60%: took " + (hp - z.getHealth()));
			GhostRider.transform(p);
			helper.assertTrue(GhostRider.halfSpirit(p), "by day the change is the Half Spirit");
			z.setHealth(100f);
			z.invulnerableTime = 0;
			com.projecthero.mod.ghostrider.GhostRiderCombat.strike(p, z, p.position(), 10f, 0.0, 0.0, 0);
			helper.assertTrue(Math.abs((100f - z.getHealth()) - 7f) < 0.6f, "the Half Spirit's move hits at 70%: took " + (100f - z.getHealth()));
			helper.assertTrue(Math.abs(p.getAttributeValue(Attributes.ATTACK_DAMAGE) - (base + 11.0 * GhostRiderConfig.HALF_POWER)) < 1.0e-4,
					"+7.7 melee in the Half Spirit, got " + (p.getAttributeValue(Attributes.ATTACK_DAMAGE) - base));
			helper.assertTrue(Math.abs(com.projecthero.mod.ghostrider.GhostRiderDamage.takenFactor(p) - com.projecthero.mod.combat.HeroToughness.A_TIER_FACTOR) < 1.0e-4f,
					"the A-tier 60% cut: takes " + com.projecthero.mod.ghostrider.GhostRiderDamage.takenFactor(p));
			helper.assertTrue(Math.abs(com.projecthero.mod.combat.HeroToughness.takenFactor(p) - 0.4f) < 1.0e-4f, "registered with HeroToughness");
			// a real hit: 10 generic (no difficulty scaling), 40% of it, then his built-in armour
			p.setHealth(p.getMaxHealth());
			p.invulnerableTime = 0;
			float before = p.getHealth();
			p.hurt(p.damageSources().generic(), 10f);
			float expected = p.damageSources().generic().is(net.minecraft.tags.DamageTypeTags.BYPASSES_ARMOR) ? 4f
					: net.minecraft.world.damagesource.CombatRules.getDamageAfterAbsorb(p, 4f, p.damageSources().generic(),
							(float) p.getAttributeValue(Attributes.ARMOR), (float) p.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
			helper.assertTrue(Math.abs((before - p.getHealth()) - expected) < 0.2f, "a hit lands at 40% (" + expected + " after armour), took "
					+ (before - p.getHealth()));
			// the bike: no top-speed boost in the Half Spirit
			helper.assertTrue(GhostRider.powerFactor(p) == GhostRiderConfig.HALF_POWER, "70%");
		} finally {
			GhostRider.testDayTime = 18000L;
		}
		// at night the full Spirit: 100% and the 80% cut
		GhostRider.toggleForm(p);
		helper.assertTrue(GhostRider.fullSpirit(p), "H at night in the Half Spirit: the full Spirit rises");
		helper.assertTrue(Math.abs(com.projecthero.mod.ghostrider.GhostRiderDamage.takenFactor(p) - 0.2f) < 1.0e-4f, "80% cut");
		helper.assertTrue(com.projecthero.mod.combat.HeroToughness.takenFactor(p) == 1f, "(its own cut, not the A tier twice)");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void sunriseDropsTheSpiritToTheHalfSpirit(GameTestHelper helper) {
		ServerPlayer p = rider(helper, 2.5, 2.0, 2.5);
		helper.assertTrue(GhostRider.fullSpirit(p), "the full Spirit at midnight");
		GhostRider.testDayTime = 6000L;
		try {
			GhostRider.tick(p);
			helper.assertTrue(GhostRider.halfSpirit(p), "sunrise: down to the Half Spirit, not human");
			helper.assertFalse(GhostRider.immortalNow(p), "from now on he can die");
			helper.assertTrue(GhostRider.state(p).halfShift, "the body unfolds, the skull stays");
		} finally {
			GhostRider.testDayTime = 18000L;
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void oldSavesWithTheDawnLockLoadCleanly(GameTestHelper helper) {
		com.google.gson.JsonObject json = new com.google.gson.JsonObject();
		json.addProperty("has_power", true);
		json.addProperty("transformed", true);
		json.addProperty("day_lock_until", 48000L);
		GhostRiderState s = GhostRiderState.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, json).getOrThrow();
		helper.assertTrue(s.hasPower && s.transformed && !s.half && s.pillarUntil == 0L, "the v0.16.5 lock is ignored");
		GhostRiderState n = s.copy();
		n.half = true;
		n.pillarUntil = 1234L;
		var out = GhostRiderState.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, n).getOrThrow();
		GhostRiderState back = GhostRiderState.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, out).getOrThrow();
		helper.assertTrue(back.half && back.pillarUntil == 1234L, "the new fields round-trip");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aHumanRidesAColdBike(GameTestHelper helper) {
		floor(helper);
		ServerPlayer p = mock(helper, 3.5, 2.0, 3.5);
		GhostRider.grant(p);
		GhostRider.setHellfire(p, GhostRiderConfig.HELLFIRE_MAX);
		GhostRiderAbilities.cycleKey(p);
		helper.assertTrue(p.getVehicle() instanceof HellCycleEntity, "a human can summon the bike");
		HellCycleEntity bike = (HellCycleEntity) p.getVehicle();
		bike.tick();
		helper.assertFalse(bike.burning(), "it does not burn under a human");
		GhostRider.transform(p);
		bike.tick();
		helper.assertTrue(bike.burning(), "under the Spirit it does");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aHumanDiesAtNight(GameTestHelper helper) {
		ServerPlayer p = mock(helper, 2.5, 2.0, 2.5);
		GhostRider.grant(p);
		helper.assertFalse(GhostRider.transformed(p), "human");
		helper.assertFalse(GhostRider.immortalNow(p), "the human is mortal, night or day");
		p.hurt(p.damageSources().generic(), 500f);
		helper.assertTrue(p.isDeadOrDying() && !GhostRider.transformed(p), "v0.18.7: a killing blow kills the human (no more cheated deaths)");
		helper.succeed();
	}

	// ---------------------------------------------------------------- armour

	@GameTest(template = EMPTY_STRUCTURE)
	public void diamondArmourBuiltInButNoneWorn(GameTestHelper helper) {
		ServerPlayer p = mock(helper, 2.5, 2.0, 2.5);
		GhostRider.grant(p);
		p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_HELMET));
		p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ELYTRA));
		double armour = p.getAttributeValue(Attributes.ARMOR);
		GhostRider.transform(p);
		helper.assertTrue(p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).isEmpty()
				&& p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).isEmpty(), "the change strips the helmet and the elytra");
		helper.assertTrue(p.getInventory().countItem(net.minecraft.world.item.Items.IRON_HELMET) == 1
				&& p.getInventory().countItem(net.minecraft.world.item.Items.ELYTRA) == 1, "both are in his bag"); // by item: v0.18.2 marks them for re-equip
		helper.assertTrue(Math.abs(p.getAttributeValue(Attributes.ARMOR) - 20.0) < 1.0e-6,
				"a diamond set's 20 armour (the helmet's own is gone), got " + p.getAttributeValue(Attributes.ARMOR) + " (was " + armour + ")");
		helper.assertTrue(Math.abs(p.getAttributeValue(Attributes.ARMOR_TOUGHNESS) - 8.0) < 1.0e-6, "and 8 toughness");
		p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_BOOTS));
		GhostRider.tick(p);
		helper.assertTrue(p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.FEET).isEmpty(), "armour put on while changed comes straight off");
		GhostRider.revert(p);
		helper.assertTrue(p.getAttributeValue(Attributes.ARMOR) == 0.0 && p.getAttributeValue(Attributes.ARMOR_TOUGHNESS) == 0.0,
				"human: the built-in armour is gone");
		helper.succeed();
	}

	// ---------------------------------------------------------------- the living fear him (own batch: the scan looks 16 blocks out)

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 40, batch = "ghost_rider_fear")
	public void golemsHuntHim(GameTestHelper helper) {
		floor(helper);
		helper.getLevel().getServer().setDifficulty(Difficulty.HARD, true); // (on Peaceful nothing may attack a player)
		ServerPlayer p = rider(helper, 1.5, 2.0, 1.5);
		net.minecraft.world.entity.animal.IronGolem golem = EntityType.IRON_GOLEM.create(helper.getLevel());
		Vec3 at = helper.absoluteVec(new Vec3(5.5, 2.0, 5.5));
		golem.moveTo(at.x, at.y, at.z, 0f, 0f);
		golem.setNoAi(true);
		helper.getLevel().addFreshEntity(golem);
		helper.onEachTick(() -> GhostRider.tick(p));
		helper.runAfterDelay(GhostRiderConfig.FEAR_INTERVAL + 2, () -> {
			helper.assertTrue(golem.getTarget() == p, "the iron golem targets the demon, target=" + golem.getTarget());
			GhostRider.revert(p);
			helper.assertTrue(golem.getTarget() == null, "turning back calms it");
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = "ghost_rider_fear_animals") // alone: another fear test's Ghost Rider would scare the cow too
	public void animalsBolt(GameTestHelper helper) {
		for (int x = -12; x <= 22; x++) {
			for (int z = -12; z <= 22; z++) {
				helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, 1, z)), Blocks.STONE.defaultBlockState(), 3);
			}
		}
		ServerPlayer p = rider(helper, 3.5, 2.0, 3.5);
		net.minecraft.world.entity.animal.Cow cow = EntityType.COW.create(helper.getLevel());
		Vec3 at = helper.absoluteVec(new Vec3(5.5, 2.0, 3.5));
		cow.moveTo(at.x, at.y, at.z, 0f, 0f);
		cow.setPersistenceRequired();
		helper.getLevel().addFreshEntity(cow);
		double start = cow.distanceTo(p);
		helper.onEachTick(() -> GhostRider.tick(p));
		helper.runAfterDelay(80, () -> {
			double now = cow.distanceTo(p);
			helper.assertTrue(now > start + 2.0, "the cow ran from him: " + start + " -> " + now); // a panicking cow wanders, so 2 blocks clear is enough
			helper.succeed();
		});
	}

	// ---------------------------------------------------------------- the projectile and the bike

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 40)
	public void hellfireBlastIsAProjectile(GameTestHelper helper) {
		floor(helper);
		ServerPlayer p = rider(helper, 3.5, 2.0, 1.5);
		Zombie z = zombie(helper, 3.5, 2.0, 7.5);
		GhostRiderAbilities.startBlast(p);
		GhostRiderAbilities.stopBlast(p);
		AABB box = new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(12);
		helper.assertTrue(helper.getLevel().getEntitiesOfClass(HellfireBlastEntity.class, box).size() == 1, "R threw one bolt entity");
		helper.runAfterDelay(8, () -> {
			helper.assertTrue(helper.getLevel().getEntitiesOfClass(HellfireBlastEntity.class, box).isEmpty(), "it burst on the zombie");
			float taken = 100f - z.getHealth();
			helper.assertTrue(taken >= GhostRiderConfig.BLAST_DAMAGE - 0.6f, "20 damage, took " + taken);
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void bikeKeysLeapAndSendBack(GameTestHelper helper) {
		floor(helper);
		ServerPlayer p = rider(helper, 3.5, 2.0, 3.5);
		GhostRider.setHellfire(p, GhostRiderConfig.HELLFIRE_MAX);
		GhostRiderAbilities.cycleKey(p);
		helper.assertTrue(p.getVehicle() instanceof HellCycleEntity, "X: the bike under him");
		HellCycleEntity bike = (HellCycleEntity) p.getVehicle();
		helper.assertTrue(bike.getAttributeValue(Attributes.STEP_HEIGHT) == GhostRiderConfig.CYCLE_STEP, "a 4-block step");
		GhostRiderAbilities.cycleKey(p);
		helper.assertTrue(GhostRider.cooldownRemaining(p, GhostRiderAbilities.CYCLE_JUMP) > 0, "X while riding: the Cycle Jump");
		// v0.16.5 fix: the leap goes to the rider's client alone (the server bike's velocity is never touched, or the
		// tracker would send its zero straight back and cancel the jump)
		helper.assertTrue(bike.leaping() && bike.getDeltaMovement().lengthSqr() < 1.0e-6, "the bike leaps (client-side)");
		helper.assertTrue(!bike.isRemoved() && p.getVehicle() == bike, "and he stays on it");
		GhostRiderAbilities.sendCycleBack(p);
		helper.assertTrue(bike.isRemoved() && !p.isPassenger(), "Shift+X sends it back");
		helper.succeed();
	}
}
