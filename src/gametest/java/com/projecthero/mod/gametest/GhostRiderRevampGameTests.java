package com.projecthero.mod.gametest;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ghostrider.GhostRider;
import com.projecthero.mod.ghostrider.GhostRiderAbilities;
import com.projecthero.mod.ghostrider.GhostRiderAbilityManager;
import com.projecthero.mod.ghostrider.GhostRiderChain;
import com.projecthero.mod.ghostrider.GhostRiderConfig;
import com.projecthero.mod.ghostrider.GhostRiderDamage;
import com.projecthero.mod.ghostrider.GhostRiderFire;
import com.projecthero.mod.ghostrider.GhostRiderChainWear;
import com.projecthero.mod.ghostrider.GhostRiderFireWalk;
import com.projecthero.mod.ghostrider.GhostRiderJudgement;
import com.projecthero.mod.ghostrider.GhostRiderRide;
import com.projecthero.mod.ghostrider.HellfireGround;
import com.projecthero.mod.ghostrider.data.GhostRiderState;
import com.projecthero.mod.ghostrider.entity.HellCycleEntity;
import com.projecthero.mod.hero.AbilitySlot;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Ghost Rider revamp, part 1: the Chain Combo, Chain Hook, Chain Cyclone, Chain Guard, Hellfire Breath and Shotgun, that a
 * hooked creature is always let go, and that his ground fire never reaches anything that burns. Mock players are not ticked by the
 * server, so each test pumps {@link GhostRider#tick}.
 */
public class GhostRiderRevampGameTests implements FabricGameTest {
	private static ServerPlayer rider(GameTestHelper helper, double x, double y, double z) {
		GhostRider.testDayTime = 18000L;
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = helper.absoluteVec(new Vec3(x, y, z));
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		p.setYHeadRot(0f);
		try { // (a fresh login can't be hurt for three seconds, and nothing ticks a mock player)
			java.lang.reflect.Field f = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
			f.setAccessible(true);
			f.setInt(p, 0);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		GhostRider.grant(p);
		GhostRider.transform(p);
		GhostRiderState n = GhostRider.state(p).copy();
		n.formChangeAt = helper.getLevel().getGameTime() - 200L;
		n.animId = GhostRiderState.ANIM_NONE;
		p.setAttached(ModAttachments.GHOST_RIDER_STATE, n);
		GhostRider.setHellfire(p, GhostRiderConfig.HELLFIRE_MAX);
		for (int i = 0; i <= 7; i++) {
			for (int k = 0; k <= 7; k++) {
				helper.setBlock(i, 1, k, Blocks.STONE);
			}
		}
		return p;
	}

	private static void pump(GameTestHelper helper, ServerPlayer p) {
		helper.onEachTick(() -> {
			p.tickCount++;
			GhostRider.tick(p);
		});
	}

	/** A creature that stands still by itself but can be moved (the hook refuses NoAI ones, as the film dummies are). */
	private static <T extends Mob> T mob(GameTestHelper helper, EntityType<T> type, double x, double y, double z, double health) {
		T m = type.create(helper.getLevel());
		Vec3 at = helper.absoluteVec(new Vec3(x, y, z));
		m.moveTo(at.x, at.y, at.z, 180f, 0f);
		m.setPersistenceRequired();
		m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
		m.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0);
		m.setHealth((float) health);
		if (m.getAttribute(Attributes.ARMOR) != null) {
			m.getAttribute(Attributes.ARMOR).setBaseValue(0.0);
		}
		m.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.CARVED_PUMPKIN));
		helper.getLevel().addFreshEntity(m);
		return m;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void everyKeyHasTwoMovesWithNames(GameTestHelper helper) {
		for (AbilitySlot slot : new AbilitySlot[] { AbilitySlot.SLOT_1, AbilitySlot.SLOT_2, AbilitySlot.SLOT_3, AbilitySlot.SLOT_4, AbilitySlot.SLOT_5,
				AbilitySlot.SLOT_6 }) {
			String[] ids = GhostRiderAbilityManager.idsOf(slot);
			helper.assertTrue(ids.length == 2, slot + " has a plain and a Shift move");
			for (String id : ids) {
				String key = "projecthero.ghost_rider.ability." + id;
				helper.assertTrue(net.minecraft.locale.Language.getInstance().has(key) && net.minecraft.locale.Language.getInstance().has(key + ".desc"),
						"named and described: " + id);
			}
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80)
	public void tappingRLashesFourWaysThenStartsOver(GameTestHelper helper) {
		ServerPlayer p = rider(helper, 3.5, 2.0, 1.5);
		LivingEntity z = mob(helper, EntityType.HUSK, 3.5, 2.0, 5.5, 200);
		z.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
		pump(helper, p);
		java.util.Set<Integer> seen = new java.util.HashSet<>();
		helper.onEachTick(() -> {
			GhostRiderChain.lash(p);
			seen.add(GhostRiderChain.comboStep(p));
		});
		helper.runAfterDelay(45, () -> {
			helper.assertTrue(seen.size() == 4, "all four lashes came round: " + seen);
			float taken = 200f - z.getHealth();
			helper.assertTrue(taken >= 13f + 13f + 16f + 26f * 0.7f - 1f, "and each one landed, took " + taken);
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void aTapNeverBreathesAHoldDoes(GameTestHelper helper) {
		ServerPlayer p = rider(helper, 3.5, 2.0, 1.5);
		LivingEntity z = mob(helper, EntityType.HUSK, 3.5, 2.0, 5.5, 200);
		pump(helper, p);
		GhostRiderFire.pressR(p);
		helper.assertTrue(GhostRider.state(p).animId == GhostRiderState.ANIM_LASH_1, "the lash starts on the press itself");
		helper.runAfterDelay(4, () -> GhostRiderFire.releaseR(p));
		helper.runAfterDelay(14, () -> {
			helper.assertFalse(GhostRiderFire.breathing(p), "a tap is only a lash");
			GhostRiderFire.pressR(p);
		});
		helper.runAfterDelay(36, () -> {
			helper.assertTrue(GhostRiderFire.breathing(p) && GhostRider.state(p).blasting, "held, it is the Breath");
			helper.assertTrue(com.projecthero.mod.beamclash.BeamClash.reportedWithin(p, 2), "which reports itself for beam clashes");
			helper.assertTrue(z.isOnFire(), "and burns what is in front of him");
			GhostRiderFire.releaseR(p);
			helper.assertFalse(GhostRiderFire.breathing(p) || GhostRider.state(p).blasting, "letting go ends it at once");
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 40)
	public void theShotgunHitsHardestUpClose(GameTestHelper helper) {
		ServerPlayer p = rider(helper, 3.5, 2.0, 0.5);
		LivingEntity near = mob(helper, EntityType.HUSK, 3.5, 2.0, 2.0, 200);
		LivingEntity far = mob(helper, EntityType.HUSK, 4.7, 2.0, 7.0, 200);
		pump(helper, p);
		GhostRiderFire.shotgun(p);
		helper.runAfterDelay(8, () -> {
			float a = 200f - near.getHealth(), b = 200f - far.getHealth();
			helper.assertTrue(a >= GhostRiderConfig.SHOTGUN_DAMAGE_NEAR - 2f, "point blank, took " + a);
			helper.assertTrue(b > 0f && b < a - 5f, "less further off: " + b + " against " + a);
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void theHookSlamsWhatItCaught(GameTestHelper helper) {
		ServerPlayer p = rider(helper, 3.5, 2.0, 1.5);
		LivingEntity z = mob(helper, EntityType.HUSK, 3.5, 2.0, 6.0, 200);
		pump(helper, p);
		GhostRiderChain.pressG(p);
		helper.assertTrue(GhostRiderChain.hookTarget(p) == z && GhostRider.state(p).hookTarget == z.getId(), "G hooks it");
		helper.runAfterDelay(10, () -> {
			GhostRiderChain.pressG(p);
			GhostRiderChain.releaseG(p);
		});
		helper.runAfterDelay(30, () -> {
			float taken = 200f - z.getHealth();
			helper.assertTrue(taken >= GhostRiderConfig.HOOK_DAMAGE + GhostRiderConfig.HOOK_SLAM_DAMAGE - 1f, "hook and slam, took " + taken);
			helper.assertFalse(GhostRiderChain.hooked(p) || GhostRider.state(p).hookTarget != -1, "the chain let go");
			helper.assertTrue(helper.getLevel().noCollision(z), "it is not left inside a block");
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void aHookedCreatureIsAlwaysLetGo(GameTestHelper helper) {
		ServerPlayer p = rider(helper, 3.5, 2.0, 1.5);
		LivingEntity z = mob(helper, EntityType.HUSK, 3.5, 2.0, 5.5, 200);
		pump(helper, p);
		GhostRiderChain.pressG(p);
		helper.assertTrue(GhostRiderChain.hooked(p), "hooked");
		// what death, logging out and changing dimension all call
		GhostRider.clearTransient(p);
		helper.assertFalse(GhostRiderChain.hooked(p) || GhostRider.state(p).hookTarget != -1, "clearing his moves lets it go");
		helper.assertTrue(z.isAlive() && !z.isNoGravity() && !z.isInvulnerable(), "and leaves it as it was");
		helper.runAfterDelay(2, () -> {
			GhostRiderState n = GhostRider.state(p).copy();
			n.abilityReadyAt.clear();
			p.setAttached(ModAttachments.GHOST_RIDER_STATE, n);
			GhostRiderChain.pressG(p);
			helper.assertTrue(GhostRiderChain.hooked(p), "hooked again");
			z.kill();
		});
		helper.runAfterDelay(6, () -> {
			helper.assertFalse(GhostRiderChain.hooked(p) || GhostRider.state(p).hookTarget != -1, "a dead target ends it");
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void aBossIsNeverDragged(GameTestHelper helper) {
		ServerPlayer p = rider(helper, 3.5, 2.0, 1.5);
		LivingEntity boss = mob(helper, EntityType.HUSK, 3.5, 2.0, 6.0, 1000);
		boss.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
		Vec3 stood = boss.position();
		pump(helper, p);
		helper.assertFalse(GhostRiderChain.draggable(p, boss), "300 health and up is a boss");
		GhostRiderChain.pressG(p);
		helper.runAfterDelay(8, () -> {
			helper.assertTrue(boss.position().subtract(stood).horizontalDistance() < 0.3, "the hook doesn't move it");
			GhostRiderChain.pressG(p);
			helper.assertFalse(GhostRiderChain.hooked(p), "G again takes him to it instead");
			float most = 1000f * GhostRiderConfig.BOSS_MAX_FRACTION_PER_HIT;
			helper.assertTrue(1000f - boss.getHealth() <= most * 2, "each hit within the boss cap");
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80)
	public void theCyclonePullsInThenBursts(GameTestHelper helper) {
		ServerPlayer p = rider(helper, 3.5, 2.0, 3.5);
		LivingEntity z = mob(helper, EntityType.HUSK, 6.5, 2.0, 6.0, 200);
		double start = z.distanceTo(p);
		double[] nearest = { start };
		pump(helper, p);
		helper.onEachTick(() -> nearest[0] = Math.min(nearest[0], z.distanceTo(p)));
		GhostRiderChain.cyclone(p);
		helper.runAfterDelay(GhostRiderConfig.CYCLONE_TICKS + 4, () -> {
			helper.assertTrue(nearest[0] < start - 0.8, "dragged in: " + start + " -> " + nearest[0]);
			float taken = 200f - z.getHealth();
			helper.assertTrue(taken >= GhostRiderConfig.CYCLONE_BURST_DAMAGE * 0.7f + GhostRiderConfig.CYCLONE_DAMAGE * 2, "whirl and burst, took " + taken);
			helper.assertTrue(GhostRider.state(p).spinUntil == 0L, "and it is over");
			helper.succeed();
		});
	}

	private static Arrow arrow(GameTestHelper helper, LivingEntity from, Vec3 at, Vec3 velocity) {
		Arrow a = new Arrow(helper.getLevel(), from, new ItemStack(Items.ARROW), null);
		a.setPos(at.x, at.y, at.z);
		a.setDeltaMovement(velocity);
		helper.getLevel().addFreshEntity(a);
		return a;
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void aWellTimedGuardThrowsTheShotBack(GameTestHelper helper) {
		ServerPlayer p = rider(helper, 3.5, 2.0, 1.5);
		LivingEntity z = mob(helper, EntityType.HUSK, 3.5, 2.0, 6.5, 200);
		pump(helper, p);
		float hp = p.getHealth();
		Arrow a = arrow(helper, z, p.getEyePosition().add(0, -0.3, 3.0), new Vec3(0, 0, -1.0));
		GhostRiderChain.guard(p);
		helper.runAfterDelay(6, () -> {
			helper.assertTrue(p.getHealth() >= hp, "it never reached him");
			helper.assertTrue(a.getOwner() == p || z.getHealth() < 200f, "it flew back as his");
			GhostRiderChain.releaseGuard(p);
		});
		helper.runAfterDelay(16, () -> {
			helper.assertFalse(GhostRider.guardUp(p), "let go, the guard drops");
			helper.assertTrue(GhostRider.cooldownRemaining(p, GhostRiderAbilities.GUARD) == 0, "and a perfect one is ready again");
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theGuardOnlyCoversTheFront(GameTestHelper helper) {
		ServerPlayer p = rider(helper, 3.5, 2.0, 3.5);
		LivingEntity z = mob(helper, EntityType.HUSK, 3.5, 2.0, 6.5, 200);
		GhostRiderChain.guard(p);
		Arrow front = arrow(helper, z, p.getEyePosition().add(0, 0, 2), new Vec3(0, 0, -1));
		Arrow behind = arrow(helper, z, p.getEyePosition().add(0, 0, -2), new Vec3(0, 0, 1));
		p.setHealth(p.getMaxHealth());
		float full = p.getHealth();
		p.invulnerableTime = 0;
		p.hurt(p.damageSources().arrow(front, z), 40f);
		helper.assertTrue(p.getHealth() == full, "a shot from the front is stopped dead");
		p.invulnerableTime = 0;
		p.hurt(p.damageSources().arrow(behind, z), 40f);
		helper.assertTrue(p.getHealth() < full, "one from behind is not");
		front.discard();
		behind.discard();
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void hisFireNeverReachesAnythingThatBurns(GameTestHelper helper) {
		ServerPlayer p = rider(helper, 1.5, 2.0, 1.5);
		helper.setBlock(5, 2, 5, Blocks.OAK_PLANKS);
		helper.assertFalse(HellfireGround.light(p, helper.absolutePos(new BlockPos(4, 2, 5))), "not beside planks");
		helper.assertFalse(HellfireGround.light(p, helper.absolutePos(new BlockPos(6, 2, 6))), "nor at their corner");
		BlockPos open = new BlockPos(1, 2, 5);
		helper.assertTrue(HellfireGround.light(p, helper.absolutePos(open)), "on bare stone it lights");
		helper.assertBlockPresent(Blocks.FIRE, open);
		helper.runAfterDelay(GhostRiderConfig.GROUND_FIRE_TICKS + 5, () -> {
			helper.assertBlockNotPresent(Blocks.FIRE, open);
			helper.assertBlockPresent(Blocks.OAK_PLANKS, new BlockPos(5, 2, 5));
			helper.succeed();
		});
	}

	// ---------------------------------------------------------------- part 2: Vengeance, the Penance Stare, Judgement Day

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void vengeanceMakesHimStrongerAndFullItBurnsBlue(GameTestHelper helper) {
		ServerPlayer p = rider(helper, 3.5, 2.0, 1.5);
		LivingEntity z = mob(helper, EntityType.HUSK, 3.5, 2.0, 4.5, 280);
		GhostRider.setVengeance(p, 50f);
		helper.assertTrue(Math.abs(GhostRider.vengeanceFactor(p) - (1f + GhostRiderConfig.VENGEANCE_POWER / 2f)) < 0.001f, "half a bar, half the bonus");
		com.projecthero.mod.ghostrider.GhostRiderCombat.strike(p, z, p.position(), 20f, 0, 0, 0);
		float hit = 20f * GhostRider.powerFactor(p) * (1f + GhostRiderConfig.VENGEANCE_POWER / 2f);
		helper.assertTrue(Math.abs(280f - z.getHealth() - hit) < 0.1f, "in the damage too, took " + (280f - z.getHealth()));
		helper.assertTrue(Math.abs(GhostRider.vengeance(p) - 50f - hit * GhostRiderConfig.VENGEANCE_PER_DAMAGE) < 0.1f, "and a guilty hit feeds the bar");
		helper.assertFalse(GhostRider.blue(p), "not blue yet");
		GhostRider.setVengeance(p, 99f);
		com.projecthero.mod.ghostrider.GhostRiderCombat.strike(p, z, p.position(), 20f, 0, 0, 0);
		helper.assertTrue(GhostRider.blue(p) && GhostRider.vengeanceFactor(p) == 1f + GhostRiderConfig.BLUE_POWER, "full: blue fire");
		pump(helper, p);
		helper.runAfterDelay(20, () -> {
			helper.assertTrue(GhostRider.blue(p) && GhostRider.vengeance(p) < GhostRiderConfig.VENGEANCE_MAX, "the bar runs down as it burns");
			GhostRiderState n = GhostRider.state(p).copy();
			n.blueUntil = helper.getLevel().getGameTime() + 1;
			p.setAttached(ModAttachments.GHOST_RIDER_STATE, n);
		});
		helper.runAfterDelay(32, () -> {
			helper.assertTrue(!GhostRider.blue(p) && GhostRider.vengeance(p) == 0f && GhostRider.state(p).blueUntil == 0L, "then it is out, and empty");
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80)
	public void theStareLiftsJudgesAndLetsGo(GameTestHelper helper) {
		ServerPlayer p = rider(helper, 3.5, 2.0, 1.5);
		LivingEntity v = mob(helper, EntityType.VINDICATOR, 3.5, 2.0, 5.5, 200);
		double floor = v.getY();
		GhostRider.setVengeance(p, 60f);
		pump(helper, p);
		float expected = (GhostRiderConfig.STARE_BASE + 60f * GhostRiderConfig.STARE_PER_VENGEANCE + GhostRiderConfig.STARE_PER_GUILT * GhostRiderDamage.guilt(v))
				* GhostRider.vengeanceFactor(p);
		GhostRiderJudgement.stare(p);
		helper.assertTrue(GhostRiderJudgement.staring(p) && GhostRider.state(p).stareLift, "he has it by the throat");
		helper.assertTrue(p.getAttributeValue(Attributes.MOVEMENT_SPEED) < 1.0e-4, "and stands still for it");
		GhostRiderChain.lash(p);
		helper.assertTrue(GhostRiderChain.comboStep(p) == 0 && GhostRider.state(p).animId == GhostRiderState.ANIM_NONE, "no other move meanwhile");
		helper.runAfterDelay(15, () -> {
			helper.assertTrue(v.getY() > floor + 0.1 && v.distanceTo(p) < 2.0, "lifted, in front of him: " + v.position().subtract(p.position()));
			p.invulnerableTime = 0;
			float hp = p.getHealth();
			p.hurt(p.damageSources().mobAttack(v), 30f);
			helper.assertTrue(p.getHealth() >= hp, "it can't hit back from there");
		});
		helper.runAfterDelay(GhostRiderConfig.STARE_STRIKE_TICK + GhostRiderConfig.STARE_END_TICKS + 6, () -> {
			float taken = 200f - v.getHealth();
			// (up to a second of the bar's fading, and the burning after)
			helper.assertTrue(taken >= expected - 1.5f && taken <= expected + 4f, "penance " + expected + ", took " + taken);
			helper.assertTrue(GhostRider.vengeance(p) < 40f, "fifty Vengeance spent, " + GhostRider.vengeance(p) + " left");
			helper.assertFalse(GhostRiderJudgement.staring(p) || GhostRider.state(p).stareTarget != -1 || GhostRider.state(p).stareLift, "over: the camera and it are free");
			helper.assertTrue(p.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0.05, "he can walk again");
			helper.assertTrue(!v.isNoGravity() && helper.getLevel().noCollision(v), "it is on its own feet");
			helper.assertTrue(GhostRider.cooldownRemaining(p, GhostRiderAbilities.STARE) > GhostRiderConfig.STARE_COOLDOWN / 2, "and the cooldown runs");
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void theStareAlwaysLetsGo(GameTestHelper helper) {
		ServerPlayer p = rider(helper, 3.5, 2.0, 1.5);
		LivingEntity v = mob(helper, EntityType.VINDICATOR, 3.5, 2.0, 5.5, 200);
		pump(helper, p);
		Runnable free = () -> helper.assertFalse(GhostRiderJudgement.staring(p) || GhostRider.state(p).stareTarget != -1 || GhostRider.state(p).stareLift
				|| p.getAttributeValue(Attributes.MOVEMENT_SPEED) < 0.05, "everyone is free again");
		GhostRiderJudgement.stare(p);
		helper.assertTrue(GhostRiderJudgement.staring(p), "held");
		// what death, logging out and changing dimension all call
		GhostRider.clearTransient(p);
		free.run();
		helper.runAfterDelay(3, () -> {
			ready(p);
			v.setPos(helper.absoluteVec(new Vec3(3.5, 2.0, 4.5)));
			GhostRiderJudgement.stare(p);
			helper.assertTrue(GhostRiderJudgement.staring(p), "held again");
			GhostRider.revert(p);
			free.run();
			GhostRider.transform(p);
			ready(p);
			v.setPos(helper.absoluteVec(new Vec3(3.5, 2.0, 4.5)));
			GhostRiderJudgement.stare(p);
			helper.assertTrue(GhostRiderJudgement.staring(p), "and again");
			v.discard();
		});
		helper.runAfterDelay(6, () -> {
			free.run();
			helper.succeed();
		});
	}

	/** Every cooldown over, full Hellfire, the change long done. */
	private static void ready(ServerPlayer p) {
		GhostRiderState n = GhostRider.state(p).copy();
		n.abilityReadyAt.clear();
		n.hellfire = GhostRiderConfig.HELLFIRE_MAX;
		n.formChangeAt = p.level().getGameTime() - 200L;
		p.setAttached(ModAttachments.GHOST_RIDER_STATE, n);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void theStareNeverLiftsABoss(GameTestHelper helper) {
		ServerPlayer p = rider(helper, 3.5, 2.0, 1.5);
		LivingEntity boss = mob(helper, EntityType.VINDICATOR, 3.5, 2.0, 5.5, 1000);
		Vec3 stood = boss.position();
		pump(helper, p);
		helper.assertTrue(GhostRiderJudgement.penanceDamage(p, boss) == GhostRiderConfig.STARE_BOSS, "a boss takes the flat 30");
		GhostRiderJudgement.stare(p);
		helper.assertTrue(GhostRiderJudgement.staring(p) && !GhostRider.state(p).stareLift, "stared down, not picked up");
		p.invulnerableTime = 0;
		p.setHealth(p.getMaxHealth());
		p.hurt(p.damageSources().mobAttack(boss), 20f);
		helper.assertTrue(p.getHealth() < p.getMaxHealth(), "and it can still fight back");
		helper.runAfterDelay(GhostRiderConfig.STARE_STRIKE_TICK + 2, () -> {
			helper.assertTrue(boss.position().subtract(stood).horizontalDistance() < 0.3 && boss.getY() < stood.y + 0.3, "it never moved");
			helper.assertTrue(boss.getHealth() < 1000f && 1000f - boss.getHealth() <= 1000f * GhostRiderConfig.BOSS_MAX_FRACTION_PER_HIT + 4f, "hurt, within the boss cap");
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theStareBurnsTheUndeadHalfAsHard(GameTestHelper helper) {
		ServerPlayer p = rider(helper, 3.5, 2.0, 1.5);
		LivingEntity husk = mob(helper, EntityType.HUSK, 2.5, 2.0, 5.5, 100), living = mob(helper, EntityType.VINDICATOR, 4.5, 2.0, 5.5, 100);
		GhostRider.setVengeance(p, 40f);
		helper.assertTrue(Math.abs(GhostRiderJudgement.penanceDamage(p, husk) - GhostRiderJudgement.penanceDamage(p, living) * GhostRiderConfig.STARE_UNDEAD) < 0.01f,
				"hardly a soul left in them");
		ServerPlayer other = helper.makeMockServerPlayerInLevel();
		helper.assertTrue(GhostRiderJudgement.penanceDamage(p, other) == GhostRiderConfig.STARE_PLAYER_BASE, "a player with no kills takes the least");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
	public void judgementDayTakesOnlyTheGuilty(GameTestHelper helper) {
		ServerPlayer p = rider(helper, 3.5, 2.0, 3.5);
		LivingEntity a = mob(helper, EntityType.VINDICATOR, 1.5, 2.0, 5.5, 280), b = mob(helper, EntityType.HUSK, 5.5, 2.0, 1.5, 280);
		LivingEntity boss = mob(helper, EntityType.VINDICATOR, 6.0, 2.0, 6.0, 1000);
		LivingEntity cow = mob(helper, EntityType.COW, 1.5, 2.0, 1.5, 100);
		pump(helper, p);
		GhostRiderJudgement.judgementDay(p);
		helper.assertFalse(GhostRiderJudgement.judging(p), "not without blue fire");
		helper.assertTrue(GhostRider.hellfire(p) == GhostRiderConfig.HELLFIRE_MAX, "and it costs nothing to try");
		GhostRider.setVengeance(p, GhostRiderConfig.VENGEANCE_MAX);
		GhostRiderJudgement.judgementDay(p);
		helper.assertTrue(GhostRiderJudgement.judging(p), "blue: it comes");
		java.util.List<Integer> bound = GhostRider.state(p).judgeTargets;
		helper.assertTrue(bound.contains(a.getId()) && bound.contains(b.getId()) && bound.contains(boss.getId()) && !bound.contains(cow.getId()),
				"every guilty one, no innocent");
		helper.runAfterDelay(30, () -> {
			p.setHealth(p.getMaxHealth());
			p.invulnerableTime = 0;
			p.hurt(p.damageSources().mobAttack(a), 30f);
			helper.assertTrue(p.getHealth() == p.getMaxHealth(), "bound, they can't strike");
			helper.assertTrue(p.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0.05, "he is free to move while the chains do the work");
		});
		helper.runAfterDelay(GhostRiderConfig.JUDGE_STRIKE_TICK + GhostRiderConfig.JUDGE_END_TICKS + 14, () -> {
			for (LivingEntity e : new LivingEntity[] { a, b }) {
				helper.assertTrue(280f - e.getHealth() >= GhostRiderConfig.JUDGE_DAMAGE - 1f, "dragged into hellfire, took " + (280f - e.getHealth()));
				helper.assertTrue(helper.getLevel().noCollision(e), "and never really under the floor");
			}
			helper.assertTrue(boss.getHealth() < 1000f && 1000f - boss.getHealth() <= 1000f * GhostRiderConfig.BOSS_MAX_FRACTION_PER_HIT + 8f, "a boss within its cap");
			helper.assertTrue(cow.getHealth() == cow.getMaxHealth(), "the cow is fine");
			GhostRiderState s = GhostRider.state(p);
			helper.assertTrue(!GhostRider.blue(p) && s.judgeAt == 0L && s.judgeTargets.isEmpty() && !GhostRiderJudgement.judging(p), "the blue fire is spent and it is over");
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void judgementDayEndsWithHim(GameTestHelper helper) {
		ServerPlayer p = rider(helper, 3.5, 2.0, 1.5);
		LivingEntity v = mob(helper, EntityType.VINDICATOR, 3.5, 2.0, 5.5, 200);
		pump(helper, p);
		GhostRider.setVengeance(p, GhostRiderConfig.VENGEANCE_MAX);
		GhostRiderJudgement.judgementDay(p);
		helper.assertTrue(GhostRiderJudgement.judging(p), "the chains are called");
		helper.runAfterDelay(20, () -> {
			GhostRider.clearTransient(p);
			helper.assertTrue(!GhostRiderJudgement.judging(p) && GhostRider.state(p).judgeTargets.isEmpty(), "dead or gone, his chains go with him");
			p.setHealth(p.getMaxHealth());
			p.invulnerableTime = 0;
			p.hurt(p.damageSources().mobAttack(v), 20f);
			helper.assertTrue(p.getHealth() < p.getMaxHealth(), "and whoever they held can fight again");
		});
		helper.runAfterDelay(50, () -> {
			helper.assertTrue(v.getHealth() == 200f, "nothing was dragged down");
			helper.succeed();
		});
	}

	// ---------------------------------------------------------------- part 3: the Hell Cycle

	/** Straight into the saddle (off the ground there is no whistle). */
	private static HellCycleEntity mounted(GameTestHelper helper, ServerPlayer p) {
		p.setOnGround(false);
		GhostRiderAbilities.cycle(p);
		helper.assertTrue(p.getVehicle() instanceof HellCycleEntity, "in the air the bike is simply under him");
		return (HellCycleEntity) p.getVehicle();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void heWhistlesAndTheBikeClimbsOut(GameTestHelper helper) {
		ServerPlayer p = rider(helper, 3.5, 2.0, 3.5);
		pump(helper, p);
		p.setOnGround(true);
		GhostRiderAbilityManager.handle(p, AbilitySlot.SLOT_3, true);
		helper.assertTrue(!p.isPassenger() && GhostRiderAbilities.cycleOf(p) == null, "first the whistle");
		helper.runAfterDelay(9, () -> {
			HellCycleEntity bike = GhostRiderAbilities.cycleOf(p);
			helper.assertTrue(bike != null && !p.isPassenger() && bike.risen(0f) < 1f, "then it climbs out of the ground");
			helper.assertTrue(helper.getLevel().noCollision(bike), "standing in the open, only drawn below");
		});
		helper.runAfterDelay(GhostRiderConfig.CYCLE_MOUNT_TICK + 6, () -> {
			HellCycleEntity bike = GhostRiderAbilities.cycleOf(p);
			helper.assertTrue(bike != null && p.getVehicle() == bike && bike.risen(0f) == 1f, "and he is on it");
			GhostRiderAbilities.sendCycleBack(p);
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void aWhistleEndsWithHim(GameTestHelper helper) {
		ServerPlayer p = rider(helper, 3.5, 2.0, 3.5);
		pump(helper, p);
		p.setOnGround(true);
		GhostRiderAbilities.cycle(p);
		helper.runAfterDelay(8, () -> {
			HellCycleEntity bike = GhostRiderAbilities.cycleOf(p);
			helper.assertTrue(bike != null, "called");
			GhostRiderAbilities.clear(p);
			GhostRiderAbilities.dismissCycle(p);
			helper.assertTrue(bike.isRemoved(), "sent back");
		});
		helper.runAfterDelay(30, () -> {
			helper.assertTrue(GhostRiderAbilities.cycleOf(p) == null && !p.isPassenger(), "and no other comes");
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void fromTheSaddleHeLashesToTheSides(GameTestHelper helper) {
		ServerPlayer p = rider(helper, 3.5, 2.0, 3.5);
		LivingEntity right = mob(helper, EntityType.HUSK, 1.0, 2.0, 3.5, 200), ahead = mob(helper, EntityType.HUSK, 3.5, 2.0, 7.2, 200);
		pump(helper, p);
		mounted(helper, p);
		GhostRiderChain.lash(p);
		helper.assertTrue(GhostRider.state(p).animId == GhostRiderState.ANIM_RIDE_LASH_RIGHT, "he goes for the side somebody is on");
		helper.runAfterDelay(7, () -> {
			float taken = 200f - right.getHealth();
			helper.assertTrue(taken >= GhostRiderConfig.RIDE_LASH_DAMAGE - 0.1f && taken < GhostRiderConfig.RIDE_LASH_DAMAGE * 1.9f, "one lash, took " + taken);
			helper.assertTrue(ahead.getHealth() == 200f, "the bike's nose is not a side");
			GhostRiderAbilities.sendCycleBack(p);
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80)
	public void theBikeDragsWhatHeHooks(GameTestHelper helper) {
		ServerPlayer p = rider(helper, 3.5, 2.0, 5.0);
		LivingEntity v = mob(helper, EntityType.HUSK, 3.5, 2.0, 7.0, 200);
		pump(helper, p);
		mounted(helper, p);
		GhostRiderChain.pressG(p);
		helper.assertTrue(GhostRiderChain.hookTarget(p) == v, "hooked from the saddle");
		helper.runAfterDelay(20, () -> {
			helper.assertTrue(v.getZ() < p.getZ() - 1.5, "it is behind the bike: " + (v.getZ() - p.getZ()));
			GhostRiderAbilities.sendCycleBack(p);
			GhostRider.clearTransient(p);
			helper.assertFalse(GhostRiderChain.hooked(p), "and let go when he is");
			helper.assertTrue(helper.getLevel().noCollision(v), "standing free");
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void atSpeedTheBikeRunsThemDown(GameTestHelper helper) {
		ServerPlayer p = rider(helper, 3.5, 2.0, 1.0);
		LivingEntity husk = mob(helper, EntityType.HUSK, 3.5, 2.0, 5.0, 200), cow = mob(helper, EntityType.COW, 4.6, 2.0, 4.0, 100);
		pump(helper, p);
		HellCycleEntity bike = mounted(helper, p);
		for (int i = 2; i < 6; i++) {
			helper.runAfterDelay(i, () -> bike.setPos(bike.getX(), bike.getY(), bike.getZ() + 1.1));
		}
		helper.runAfterDelay(9, () -> {
			float taken = 200f - husk.getHealth();
			helper.assertTrue(taken >= GhostRiderConfig.RAM_DAMAGE - 0.1f && taken < GhostRiderConfig.RAM_DAMAGE * 1.9f, "run down once, took " + taken);
			helper.assertTrue(cow.getHealth() == 100f, "a bystander is not");
			GhostRiderAbilities.sendCycleBack(p);
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80)
	public void theDriftLeavesARingOfFire(GameTestHelper helper) {
		ServerPlayer p = rider(helper, 6.5, 2.0, 3.5);
		LivingEntity inside = mob(helper, EntityType.HUSK, 3.0, 2.0, 3.5, 200);
		pump(helper, p);
		HellCycleEntity bike = mounted(helper, p);
		GhostRiderAbilityManager.handle(p, AbilitySlot.SLOT_6, true);
		helper.assertTrue(bike.drifting() == 1 && !GhostRider.guardUp(p), "C in the saddle is the drift, not the guard");
		helper.assertTrue(Math.abs(GhostRider.hellfire(p) - (GhostRiderConfig.HELLFIRE_MAX - GhostRiderConfig.DRIFT_COST)) < 0.5f, "15 Hellfire");
		helper.runAfterDelay(GhostRiderConfig.DRIFT_TICKS + 6, () -> {
			helper.assertTrue(bike.drifting() == 0, "once round and it is over");
			helper.assertTrue(200f - inside.getHealth() >= GhostRiderConfig.DRIFT_DAMAGE - 0.1f, "caught inside the ring, took " + (200f - inside.getHealth()));
			int fires = 0;
			for (BlockPos q : BlockPos.betweenClosed(helper.absolutePos(new BlockPos(0, 2, 0)), helper.absolutePos(new BlockPos(7, 2, 7)))) {
				fires += helper.getLevel().getBlockState(q).is(Blocks.FIRE) ? 1 : 0;
			}
			helper.assertTrue(fires >= 6, "a ring of real fire, " + fires + " patches");
			GhostRiderAbilities.sendCycleBack(p);
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void shiftXIsTheRushOnFootOnly(GameTestHelper helper) {
		ServerPlayer p = rider(helper, 3.5, 2.0, 1.5);
		pump(helper, p);
		p.setShiftKeyDown(true);
		GhostRiderAbilityManager.handle(p, AbilitySlot.SLOT_3, true);
		helper.assertTrue(GhostRiderAbilities.running(p, GhostRiderAbilities.RUSH), "on foot he charges");
		GhostRider.clearTransient(p);
		GhostRiderAbilityManager.handle(p, AbilitySlot.SLOT_3, false);
		HellCycleEntity bike = mounted(helper, p);
		GhostRiderAbilityManager.handle(p, AbilitySlot.SLOT_3, true);
		helper.assertTrue(bike.isRemoved() && !GhostRiderAbilities.running(p, GhostRiderAbilities.RUSH), "in the saddle it sends the bike back");
		p.setShiftKeyDown(false);
		helper.succeed();
	}

	// ---------------------------------------------------------------- his one chain: worn, in his hands, wound back on

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void theChainStaysInHisHandsForThreeSeconds(GameTestHelper helper) {
		ServerPlayer p = rider(helper, 3.5, 2.0, 3.5);
		pump(helper, p);
		helper.assertTrue(chainOut(helper, p) == 0f, "worn");
		GhostRiderAbilityManager.handle(p, AbilitySlot.SLOT_1, true);
		GhostRiderAbilityManager.handle(p, AbilitySlot.SLOT_1, false);
		helper.assertTrue(GhostRider.state(p).animId == GhostRiderState.ANIM_LASH_1, "the lash starts at once");
		helper.assertTrue(GhostRider.state(p).chainHold == GhostRiderChainWear.IN_USE, "and takes the chain off him");
		int moved = GhostRiderChainWear.moveTicks(GhostRiderState.ANIM_LASH_1);
		helper.runAfterDelay(moved + 4, () -> {
			GhostRiderState s = GhostRider.state(p);
			long left = s.chainHold - helper.getLevel().getGameTime();
			helper.assertTrue(left > GhostRiderChainWear.HOLD_TICKS - 8 && left <= GhostRiderChainWear.HOLD_TICKS, "three seconds from the end of the lash, left " + left);
			helper.assertTrue(chainOut(helper, p) == 1f, "all of it in his hand");
		});
		helper.runAfterDelay(moved + GhostRiderChainWear.HOLD_TICKS - 4, () -> helper.assertTrue(chainOut(helper, p) == 1f, "still there just before"));
		helper.runAfterDelay(moved + GhostRiderChainWear.HOLD_TICKS + GhostRiderChainWear.WRAP_TICKS + 5, () -> {
			helper.assertTrue(GhostRider.state(p).chainHold == 0L && chainOut(helper, p) == 0f, "wound back on");
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aNewMoveTakesTheChainBackFromHalfway(GameTestHelper helper) {
		ServerPlayer p = rider(helper, 3.5, 2.0, 3.5);
		long now = helper.getLevel().getGameTime();
		GhostRiderState n = GhostRider.state(p).copy();
		n.chainHold = now - GhostRiderChainWear.WRAP_TICKS / 2;
		if (n.chainHold <= 0L) { // (a very young world)
			helper.succeed();
			return;
		}
		p.setAttached(ModAttachments.GHOST_RIDER_STATE, n);
		float half = chainOut(helper, p);
		helper.assertTrue(half > 0.3f && half < 0.7f, "half wound, " + half);
		GhostRiderAbilityManager.handle(p, AbilitySlot.SLOT_1, true);
		helper.assertTrue(Math.abs(chainOut(helper, p) - half) < 1.0e-4f && GhostRider.state(p).chainHold == GhostRiderChainWear.IN_USE, "out again from there, no jump");
		// logout, a portal or death with it in his hands: worn again, no move left running
		GhostRider.clearTransient(p);
		helper.assertTrue(GhostRider.state(p).chainHold == 0L && !GhostRiderChainWear.inUse(GhostRider.state(p), now), "nothing left over");
		helper.succeed();
	}

	/** User: "players with the ghost rider powers shouldnt have the chains when not transformed". */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void aHumanHasNoChain(GameTestHelper helper) {
		ServerPlayer p = rider(helper, 3.5, 2.0, 3.5);
		helper.assertTrue(chainThere(helper, p, 0) == 1f, "the Spirit wears it");
		GhostRider.revert(p);
		int ticks = GhostRiderConfig.REVERT_TICKS;
		helper.assertTrue(chainThere(helper, p, 0) == 1f, "still all there as he starts to turn back");
		float mid = chainThere(helper, p, ticks / 2);
		helper.assertTrue(mid > 0.1f && mid < 0.9f, "it burns away with the fire, " + mid);
		helper.assertTrue(chainThere(helper, p, ticks) == 0f, "gone with the last flames");
		// user: "Only transformed": no chain move starts, and trying costs nothing
		GhostRiderState n = GhostRider.state(p).copy();
		n.formChangeAt = 0L;
		p.setAttached(ModAttachments.GHOST_RIDER_STATE, n);
		GhostRider.setHellfire(p, GhostRiderConfig.HELLFIRE_MAX);
		noChainMoves(helper, p, "a human");
		helper.assertTrue(GhostRider.state(p).chainHold == 0L && chainOut(helper, p) == 0f && chainThere(helper, p, 0) == 0f, "but there is no chain in his hand");
		GhostRider.clearTransient(p);
		GhostRider.onPlayerJoin(p);
		helper.assertTrue(chainThere(helper, p, 0) == 0f, "nor after another dimension or a relog");
		GhostRider.transform(p);
		helper.assertTrue(chainThere(helper, p, 0) == 0f && chainThere(helper, p, GhostRiderConfig.ACT_TICK) == 1f, "forged by the time he can move");
		noChainMoves(helper, p, "while the chain is still forging");
		GhostRider.onPlayerRespawn(p);
		helper.assertTrue(chainThere(helper, p, 0) == 0f && chainThere(helper, p, 60) == 0f, "nor after a death halfway through the change");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
	public void theChainInHisHandBurnsAwayThere(GameTestHelper helper) {
		ServerPlayer p = rider(helper, 3.5, 2.0, 3.5);
		pump(helper, p);
		GhostRiderAbilityManager.handle(p, AbilitySlot.SLOT_1, true);
		GhostRiderAbilityManager.handle(p, AbilitySlot.SLOT_1, false);
		helper.runAfterDelay(6, () -> {
			GhostRider.revert(p);
			long now = helper.getLevel().getGameTime();
			GhostRiderState s = GhostRider.state(p);
			helper.assertTrue(GhostRiderChainWear.out(s, now + GhostRiderConfig.REVERT_TICKS - 1) == 1f, "it stays in his hand, it does not jump back on him");
		});
		helper.runAfterDelay(6 + GhostRiderConfig.REVERT_TICKS + 4, () -> {
			helper.assertTrue(GhostRider.state(p).chainHold == 0L && chainThere(helper, p, 0) == 0f, "all gone");
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void changingAgainHalfwayKeepsTheChainThatIsThere(GameTestHelper helper) {
		ServerPlayer p = rider(helper, 3.5, 2.0, 3.5);
		long now = helper.getLevel().getGameTime();
		GhostRider.revert(p);
		GhostRiderState n = GhostRider.state(p).copy();
		n.formChangeAt = n.chainAt = now - GhostRiderConfig.REVERT_TICKS / 2;
		if (n.formChangeAt <= 0L) { // (a very young world)
			helper.succeed();
			return;
		}
		p.setAttached(ModAttachments.GHOST_RIDER_STATE, n);
		float half = chainThere(helper, p, 0);
		helper.assertTrue(half > 0.1f && half < 0.9f, "half gone, " + half);
		GhostRider.transform(p);
		helper.assertTrue(Math.abs(chainThere(helper, p, 0) - half) < 1.0e-4f && chainThere(helper, p, GhostRiderConfig.ACT_TICK) == 1f, "it goes on from there, no jump");
		helper.succeed();
	}

	private static void noChainMoves(GameTestHelper helper, ServerPlayer p, String who) {
		int anim = GhostRider.state(p).animId;
		float hellfire = GhostRider.hellfire(p);
		for (AbilitySlot slot : new AbilitySlot[] { AbilitySlot.SLOT_1, AbilitySlot.SLOT_2, AbilitySlot.SLOT_6 }) {
			GhostRiderAbilityManager.handle(p, slot, true);
			GhostRiderAbilityManager.handle(p, slot, false);
		}
		GhostRiderChain.cyclone(p);
		GhostRiderState s = GhostRider.state(p);
		helper.assertTrue(s.animId == anim && s.guardUntil == 0L && s.spinUntil == 0L && s.hookTarget == -1 && s.chainUntil == 0L, who + ": no chain move starts, no arm swings");
		helper.assertTrue(GhostRider.hellfire(p) == hellfire, who + ": no Hellfire spent");
		for (String id : new String[] { GhostRiderAbilities.COMBO, GhostRiderAbilities.HOOK, GhostRiderAbilities.CYCLONE, GhostRiderAbilities.GUARD }) {
			helper.assertTrue(GhostRiderAbilityManager.chainMove(id) && GhostRider.cooldownRemaining(p, id) == 0, who + ": no cooldown on " + id);
		}
	}

	/** The Half Spirit has the chain, so its moves; R held is still a human's breath. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void theHalfSpiritHasTheChainAndAHumanTheBreath(GameTestHelper helper) {
		ServerPlayer p = rider(helper, 3.5, 2.0, 3.5);
		GhostRiderState n = GhostRider.state(p).copy();
		n.half = true;
		p.setAttached(ModAttachments.GHOST_RIDER_STATE, n);
		GhostRiderChain.guard(p);
		helper.assertTrue(GhostRider.guardUp(p), "the Half Spirit guards");
		GhostRider.revert(p);
		helper.assertFalse(GhostRider.guardUp(p), "turning back ends it cleanly");
		pump(helper, p);
		GhostRiderAbilityManager.handle(p, AbilitySlot.SLOT_1, true);
		helper.runAfterDelay(GhostRiderConfig.BREATH_HOLD_TICKS + 4, () -> {
			helper.assertTrue(GhostRiderFire.breathing(p), "R held: a human still breathes hellfire");
			GhostRiderAbilityManager.handle(p, AbilitySlot.SLOT_1, false);
			helper.succeed();
		});
	}

	private static float chainThere(GameTestHelper helper, ServerPlayer p, int later) {
		return GhostRiderChainWear.there(GhostRider.state(p), helper.getLevel().getGameTime() + later);
	}

	private static float chainOut(GameTestHelper helper, ServerPlayer p) {
		return GhostRiderChainWear.out(GhostRider.state(p), helper.getLevel().getGameTime());
	}

	// ---------------------------------------------------------------- part 4: Possess Ride, Fire Walk

	private static <T extends net.minecraft.world.entity.Entity> T put(GameTestHelper helper, EntityType<T> type, double x, double y, double z) {
		T e = type.create(helper.getLevel());
		Vec3 at = helper.absoluteVec(new Vec3(x, y, z));
		e.moveTo(at.x, at.y, at.z, 0f, 0f);
		helper.getLevel().addFreshEntity(e);
		return e;
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void aPossessedHorseComesBackAsItWas(GameTestHelper helper) {
		ServerPlayer p = rider(helper, 3.5, 2.0, 2.5);
		var horse = put(helper, EntityType.HORSE, 3.5, 2.0, 4.5);
		horse.setTamed(true);
		horse.setOwnerUUID(p.getUUID());
		horse.setCustomName(net.minecraft.network.chat.Component.literal("Bess"));
		horse.equipSaddle(new ItemStack(Items.SADDLE), null);
		horse.setBodyArmorItem(new ItemStack(Items.DIAMOND_HORSE_ARMOR));
		double speed = horse.getAttributeValue(Attributes.MOVEMENT_SPEED);
		float health = horse.getHealth();
		pump(helper, p);
		helper.assertTrue(GhostRiderRide.possess(p, horse), "his own horse");
		helper.assertTrue(p.getVehicle() == horse && GhostRiderRide.possessed(horse), "he is on it and it burns");
		helper.assertTrue(horse.getAttributeValue(Attributes.MOVEMENT_SPEED) >= GhostRiderConfig.POSSESS_HORSE_SPEED - 1.0e-6, "and it is fast");
		horse.hurt(horse.damageSources().lava(), 50f);
		helper.assertTrue(horse.getHealth() == health, "nothing hurts it");
		// a save made now holds no trace of it
		net.minecraft.nbt.CompoundTag tag = horse.saveWithoutId(new net.minecraft.nbt.CompoundTag());
		helper.assertTrue(!tag.toString().contains("possessed"), "nothing of it is ever saved");
		helper.runAfterDelay(10, () -> {
			GhostRider.clearTransient(p); // (logout)
			helper.assertTrue(!GhostRiderRide.possessed(horse) && horse.isAlive() && p.getVehicle() == null, "let go");
			helper.assertTrue(Math.abs(horse.getAttributeValue(Attributes.MOVEMENT_SPEED) - speed) < 1.0e-9, "its own speed");
			helper.assertTrue(horse.isSaddled() && horse.getBodyArmorItem().is(Items.DIAMOND_HORSE_ARMOR) && horse.hasCustomName()
					&& p.getUUID().equals(horse.getOwnerUUID()) && horse.isTamed() && horse.getHealth() == health, "saddle, armour, name, owner, health");
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void neverSomebodyElsesRide(GameTestHelper helper) {
		ServerPlayer p = rider(helper, 3.5, 2.0, 2.5);
		var pet = put(helper, EntityType.HORSE, 2.5, 2.0, 4.5);
		pet.setTamed(true);
		pet.setOwnerUUID(java.util.UUID.randomUUID());
		helper.assertTrue(!GhostRiderRide.possess(p, pet) && !p.isPassenger(), "another player's horse");
		var boat = put(helper, EntityType.BOAT, 5.5, 2.0, 4.5);
		Mob other = mob(helper, EntityType.ZOMBIE, 5.5, 2.0, 4.5, 20);
		other.startRiding(boat, true);
		helper.assertTrue(!GhostRiderRide.possess(p, boat) && !GhostRiderRide.possessed(boat), "a boat somebody is in");
		var chest = put(helper, EntityType.CHEST_MINECART, 1.5, 2.0, 2.5);
		helper.assertTrue(!GhostRiderRide.possess(p, chest), "a minecart with no seat");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void aRideIsNeverDroppedInLava(GameTestHelper helper) {
		ServerPlayer p = rider(helper, 1.5, 2.0, 1.5);
		var cart = put(helper, EntityType.MINECART, 1.5, 2.0, 1.5);
		helper.assertTrue(GhostRiderRide.possess(p, cart), "a minecart, no rails");
		cart.setOnGround(true);
		GhostRider.tick(p); // (safe ground, remembered)
		for (int x = 4; x <= 6; x++) {
			for (int z = 4; z <= 6; z++) {
				helper.setBlock(x, 1, z, Blocks.LAVA);
			}
		}
		Vec3 over = helper.absoluteVec(new Vec3(5.5, 1.8, 5.5));
		cart.setPos(over);
		GhostRiderAbilityManager.handle(p, AbilitySlot.SLOT_5, true);
		helper.assertTrue(!GhostRiderRide.riding(p) && cart.isAlive(), "V lets it go");
		helper.assertTrue(cart.position().distanceTo(over) > 3.0, "back on the ground it came from, not in the lava: " + cart.position());
		cart.hurt(cart.damageSources().lava(), 50f);
		helper.assertTrue(cart.isAlive(), "and nothing breaks it for a moment");
		for (int x = 4; x <= 6; x++) {
			for (int z = 4; z <= 6; z++) {
				helper.setBlock(x, 1, z, Blocks.STONE);
			}
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void turningBackLetsTheRideGo(GameTestHelper helper) {
		ServerPlayer p = rider(helper, 3.5, 2.0, 2.5);
		var boat = put(helper, EntityType.BOAT, 3.5, 2.0, 4.5);
		helper.assertTrue(GhostRiderRide.possess(p, boat), "a boat on dry land");
		GhostRiderAbilityManager.handle(p, AbilitySlot.SLOT_1, true);
		helper.assertTrue(GhostRider.state(p).animId == GhostRiderState.ANIM_RIDE_LASH_RIGHT || GhostRider.state(p).animId == GhostRiderState.ANIM_RIDE_LASH_LEFT,
				"R lashes to the side from it");
		GhostRider.revert(p);
		helper.assertTrue(!GhostRiderRide.possessed(boat) && boat.isAlive(), "human again: only a boat");
		helper.succeed();
	}

	private static void fire(GameTestHelper helper, int x, int z) {
		helper.setBlock(x, 1, z, Blocks.NETHERRACK);
		helper.setBlock(x, 2, z, Blocks.FIRE);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void heStepsFromFireToFire(GameTestHelper helper) {
		ServerPlayer p = rider(helper, 1.5, 2.0, 1.5);
		pump(helper, p);
		GhostRiderFireWalk.walk(p);
		helper.assertFalse(GhostRiderFireWalk.walking(p), "no fire to step into");
		fire(helper, 2, 1);
		GhostRiderFireWalk.walk(p);
		helper.assertFalse(GhostRiderFireWalk.walking(p), "and none to step out of");
		fire(helper, 1, 6);
		helper.assertTrue(GhostRiderFireWalk.wayOut(p) != null, "the one he looks at");
		helper.setBlock(1, 2, 4, Blocks.STONE);
		helper.setBlock(1, 3, 4, Blocks.STONE);
		helper.assertTrue(GhostRiderFireWalk.wayOut(p) == null, "never through a wall");
		helper.setBlock(1, 2, 4, Blocks.AIR);
		helper.setBlock(1, 3, 4, Blocks.AIR);
		GhostRiderFireWalk.walk(p);
		helper.assertTrue(GhostRiderFireWalk.walking(p), "in he goes");
		helper.runAfterDelay(GhostRiderConfig.FIRE_WALK_TICKS + 3, () -> {
			Vec3 out = helper.absoluteVec(new Vec3(1.5, 2.0, 6.5));
			helper.assertTrue(p.position().distanceTo(out) < 1.6, "and out over there: " + p.position().distanceTo(out));
			helper.assertTrue(helper.getLevel().noCollision(p), "with room to stand");
			helper.setBlock(2, 2, 1, Blocks.AIR);
			helper.setBlock(1, 2, 6, Blocks.AIR);
			helper.succeed();
		});
	}

	// ---------------------------------------------------------------- the transformation

	private static void changedAgo(GameTestHelper helper, ServerPlayer p, long ticks) {
		GhostRiderState n = GhostRider.state(p).copy();
		long at = helper.getLevel().getGameTime() - ticks;
		n.formChangeAt = ticks < GhostRiderConfig.TRANSFORM_TICKS ? Math.max(1L, at) : at; // (0 and below = settled; a test on its own runs in a very young world)
		p.setAttached(ModAttachments.GHOST_RIDER_STATE, n);
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void theChangeRunsItsCourse(GameTestHelper helper) {
		ServerPlayer p = rider(helper, 3.5, 2.0, 3.5);
		long now = helper.getLevel().getGameTime();
		// his keys wait until the blaze is up
		changedAgo(helper, p, GhostRiderConfig.ACT_TICK - 2);
		GhostRiderAbilityManager.handle(p, AbilitySlot.SLOT_6, true);
		helper.assertTrue(GhostRider.state(p).guardUntil <= now, "no moves while he burns");
		// H does nothing to a change under way, and the sun waits for it too
		GhostRider.toggleForm(p);
		helper.assertTrue(GhostRider.fullSpirit(p), "H can't turn him back halfway");
		GhostRider.testDayTime = 6000L;
		try {
			GhostRider.tick(p);
			helper.assertTrue(GhostRider.fullSpirit(p), "nor can the sunrise");
		} finally {
			GhostRider.testDayTime = 18000L;
		}
		helper.runAfterDelay(2, () -> { // (he ticks once a game tick at most)
			changedAgo(helper, p, GhostRiderConfig.TRANSFORM_TICKS + 2);
			GhostRider.testDayTime = 6000L;
			try {
				GhostRider.tick(p);
				helper.assertTrue(GhostRider.halfSpirit(p), "it takes him once the change is done");
			} finally {
				GhostRider.testDayTime = 18000L;
			}
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void heIsNeverLeftHalfChanged(GameTestHelper helper) {
		ServerPlayer p = rider(helper, 3.5, 2.0, 3.5);
		GhostRiderState n = GhostRider.state(p).copy();
		n.formChangeAt = Math.max(1L, helper.getLevel().getGameTime() - 30L);
		n.animId = GhostRiderState.ANIM_TRANSFORM;
		p.setAttached(ModAttachments.GHOST_RIDER_STATE, n);
		GhostRider.clearTransient(p); // (death, logout, another dimension)
		GhostRiderState s = GhostRider.state(p);
		helper.assertTrue(s.transformed && !GhostRider.changing(s, helper.getLevel().getGameTime()), "logout or a portal halfway: he comes out fully changed");
		helper.assertTrue(s.animId == GhostRiderState.ANIM_NONE, "and stands normally");
		changedAgo(helper, p, 30L);
		p.setHealth(p.getMaxHealth());
		p.invulnerableTime = 0;
		p.hurt(p.damageSources().generic(), 4f);
		helper.assertTrue(GhostRider.fullSpirit(p) && GhostRider.changing(GhostRider.state(p), helper.getLevel().getGameTime()), "a hit does not break the change");
		GhostRider.onPlayerRespawn(p);
		helper.assertTrue(!GhostRider.state(p).transformed && GhostRider.state(p).formChangeAt == 0L, "dead: back as a human, nothing half burnt");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void oldSavesStillLoad(GameTestHelper helper) {
		// a v0.18.10 save: a Soul Shield up, an old move's cooldown running, none of the new fields
		var ops = net.minecraft.nbt.NbtOps.INSTANCE;
		GhostRiderState old = new GhostRiderState();
		old.hasPower = true;
		old.guardUntil = 500L;
		old.abilityReadyAt.put("riders_wrath", 900L);
		net.minecraft.nbt.CompoundTag tag = (net.minecraft.nbt.CompoundTag) GhostRiderState.CODEC.encodeStart(ops, old).getOrThrow();
		for (String key : new String[] { "hook_target", "hook_mode", "hook_at", "guard_at", "blue_until", "stare_lift", "stare_at", "judge_at", "judge_targets" }) {
			tag.remove(key);
		}
		helper.assertTrue(tag.contains("shield_until"), "the guard keeps the shield's save key");
		GhostRiderState back = GhostRiderState.CODEC.parse(ops, tag).getOrThrow();
		helper.assertTrue(back.hasPower && back.guardUntil == 500L && back.hookTarget == -1 && back.hookMode == GhostRiderState.HOOK_NONE,
				"loads with nothing on the hook");
		helper.succeed();
	}
}
