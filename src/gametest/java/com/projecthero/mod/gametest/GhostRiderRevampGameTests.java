package com.projecthero.mod.gametest;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ghostrider.GhostRider;
import com.projecthero.mod.ghostrider.GhostRiderAbilities;
import com.projecthero.mod.ghostrider.GhostRiderAbilityManager;
import com.projecthero.mod.ghostrider.GhostRiderChain;
import com.projecthero.mod.ghostrider.GhostRiderConfig;
import com.projecthero.mod.ghostrider.GhostRiderFire;
import com.projecthero.mod.ghostrider.HellfireGround;
import com.projecthero.mod.ghostrider.data.GhostRiderState;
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
		LivingEntity z = mob(helper, EntityType.HUSK, 6.5, 2.0, 6.0, 300 - 1);
		double start = z.distanceTo(p);
		double[] nearest = { start };
		pump(helper, p);
		helper.onEachTick(() -> nearest[0] = Math.min(nearest[0], z.distanceTo(p)));
		GhostRiderChain.cyclone(p);
		helper.runAfterDelay(GhostRiderConfig.CYCLONE_TICKS + 4, () -> {
			helper.assertTrue(nearest[0] < start - 0.8, "dragged in: " + start + " -> " + nearest[0]);
			float taken = 299f - z.getHealth();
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

	@GameTest(template = EMPTY_STRUCTURE)
	public void oldSavesStillLoad(GameTestHelper helper) {
		// a v0.18.10 save: a Soul Shield up, an old move's cooldown running, none of the new fields
		var ops = net.minecraft.nbt.NbtOps.INSTANCE;
		GhostRiderState old = new GhostRiderState();
		old.hasPower = true;
		old.guardUntil = 500L;
		old.abilityReadyAt.put("riders_wrath", 900L);
		net.minecraft.nbt.CompoundTag tag = (net.minecraft.nbt.CompoundTag) GhostRiderState.CODEC.encodeStart(ops, old).getOrThrow();
		for (String key : new String[] { "hook_target", "hook_mode", "hook_at", "guard_at" }) {
			tag.remove(key);
		}
		helper.assertTrue(tag.contains("shield_until"), "the guard keeps the shield's save key");
		GhostRiderState back = GhostRiderState.CODEC.parse(ops, tag).getOrThrow();
		helper.assertTrue(back.hasPower && back.guardUntil == 500L && back.hookTarget == -1 && back.hookMode == GhostRiderState.HOOK_NONE,
				"loads with nothing on the hook");
		helper.succeed();
	}
}
