package com.projecthero.mod.gametest;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.stand.StandConfig;
import com.projecthero.mod.stand.StandMove;
import com.projecthero.mod.stand.StandType;
import com.projecthero.mod.stand.Stands;
import com.projecthero.mod.stand.Tusk;
import com.projecthero.mod.stand.TuskFinale;
import com.projecthero.mod.stand.data.SpinCharge;
import com.projecthero.mod.stand.data.TuskFinaleLook;
import com.projecthero.mod.stand.entity.StandEntities;
import com.projecthero.mod.stand.entity.TuskNailEntity;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.3 Tusk Act 4's ultimate, Infinite Rotation, and its Spin Charge. Mock players aren't ticked by the server, so the tests drive
 * {@link TuskFinale#tick} themselves with the scene's own clock, and assert on steps (one beat, one curse tick), never on totals over time.
 */
public class TuskFinaleV0183GameTests implements FabricGameTest {
	private static ServerPlayer johnny(GameTestHelper helper, double x, double z) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = helper.absoluteVec(new Vec3(x, 2.0, z));
		p.moveTo(at.x, at.y, at.z, 0.0f, 0.0f);
		p.setYHeadRot(0f);
		p.setAttached(ModAttachments.TUSK_AWAKENING, 2); // no awakening scene in the way
		helper.assertTrue(Stands.grant(p, StandType.TUSK), "granted Tusk");
		Tusk.setAct(p, 4);
		var look = p.getAttachedOrElse(ModAttachments.TUSK_LOOK, com.projecthero.mod.stand.data.TuskLook.NONE);
		p.setAttached(ModAttachments.TUSK_LOOK, look.evolve(0, look.act(), 0L)); // the Act 4 scene is over
		return p;
	}

	private static Zombie dummy(GameTestHelper helper, double x, double z, double hp) {
		Zombie zb = EntityType.ZOMBIE.create(helper.getLevel());
		Vec3 at = helper.absoluteVec(new Vec3(x, 2.0, z));
		zb.moveTo(at.x, at.y, at.z, 180.0f, 0.0f);
		zb.setNoAi(true);
		zb.setPersistenceRequired();
		zb.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE, -1));
		zb.getAttribute(Attributes.MAX_HEALTH).setBaseValue(hp);
		zb.setHealth((float) hp);
		helper.getLevel().addFreshEntity(zb);
		return zb;
	}

	/** Runs the scene from where it is to scene tick {@code to}. */
	private static void runTo(ServerPlayer p, int to) {
		TuskFinaleLook l = TuskFinale.look(p);
		TuskFinale.tick(p, l.start() + to);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void infiniteRotationDeals120(GameTestHelper helper) {
		ServerPlayer p = johnny(helper, 1.5, 1.5);
		Zombie zb = dummy(helper, 1.5, 4.5, 400);
		TuskFinale.start(p, zb);
		helper.assertTrue(TuskFinale.casting(p) && TuskFinale.held(zb), "the scene holds the zombie");
		helper.assertTrue(Math.abs(TuskFinale.TOTAL - 120f) < 0.01f, "the move totals 120, was " + TuskFinale.TOTAL);
		runTo(p, TuskFinaleLook.AIR);
		float before = zb.getHealth();
		runTo(p, TuskFinaleLook.AIR + 1);
		float step = before - zb.getHealth();
		helper.assertTrue(Math.abs(step - TuskFinale.AIR_HIT * 2) < 0.01f, "one tick of the air barrage is two punches through hurt immunity: " + step);
		runTo(p, TuskFinaleLook.END);
		float lost = 400f - zb.getHealth();
		helper.assertTrue(Math.abs(lost - 120f) < 0.5f, "120 damage in all, was " + lost);
		helper.assertTrue(!TuskFinale.casting(p) && !TuskFinale.held(zb), "the scene is over");
		SpinCharge c = TuskFinale.charge(zb);
		helper.assertTrue(c != null && c.caster().equals(p.getUUID()) && zb.hasEffect(TuskFinale.SPIN_CHARGED), "the survivor is Spin Charged by Johnny");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void heldTargetCannotDieUntilTheEnd(GameTestHelper helper) {
		ServerPlayer p = johnny(helper, 1.5, 1.5);
		Zombie zb = dummy(helper, 1.5, 4.5, 10);
		TuskFinale.start(p, zb);
		runTo(p, TuskFinaleLook.AIR_END);
		helper.assertTrue(zb.isAlive() && zb.getHealth() >= 1f, "72 damage on 10 HP: still alive at " + zb.getHealth());
		zb.hurt(helper.getLevel().damageSources().generic(), 1000f);
		helper.assertTrue(zb.isAlive(), "nothing else kills it mid-move either");
		runTo(p, TuskFinaleLook.FINAL - 1);
		helper.assertTrue(zb.isAlive(), "still alive before the last punch");
		float hp = p.getHealth();
		p.invulnerableTime = 0;
		p.hurt(helper.getLevel().damageSources().generic(), 5f);
		helper.assertTrue(p.getHealth() == hp, "the caster can't be hurt mid-move");
		runTo(p, TuskFinaleLook.FINAL);
		helper.assertTrue(!zb.isAlive(), "the last punch kills what the punches overflowed");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void spinChargeTicks8Every5sWithEffects(GameTestHelper helper) {
		ServerPlayer p = johnny(helper, 1.5, 1.5);
		Zombie zb = dummy(helper, 1.5, 4.5, 200);
		long now = helper.getLevel().getGameTime();
		zb.setAttached(ModAttachments.SPIN_CHARGE, new SpinCharge(p.getUUID(), now));
		float before = zb.getHealth();
		TuskFinale.tickCharge(zb);
		float step = before - zb.getHealth();
		helper.assertTrue(Math.abs(step - 8f) < 0.01f, "a due tick deals 8, dealt " + step);
		var slow = zb.getEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN);
		helper.assertTrue(slow != null && slow.getAmplifier() == 1 && slow.getDuration() <= 40 && zb.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS)
				&& zb.hasEffect(net.minecraft.world.effect.MobEffects.CONFUSION), "each tick: 2 s of Slowness II, Weakness and Nausea");
		SpinCharge next = TuskFinale.charge(zb);
		helper.assertTrue(next != null && next.due() == now + TuskFinale.CURSE_EVERY && TuskFinale.CURSE_EVERY == 100, "the next is 5 s later");
		before = zb.getHealth();
		TuskFinale.tickCharge(zb);
		helper.assertTrue(zb.getHealth() == before, "nothing before it is due");
		helper.assertTrue(zb.hasEffect(TuskFinale.SPIN_CHARGED), "it shows as an effect");
		zb.removeAllEffects();
		TuskFinale.tickCharge(zb);
		helper.assertTrue(zb.hasEffect(TuskFinale.SPIN_CHARGED) && TuskFinale.charge(zb) != null, "milk-style clearing doesn't end it");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void onlyTheCastersRectangleEndsIt(GameTestHelper helper) {
		ServerPlayer p = johnny(helper, 1.5, 1.5);
		ServerPlayer other = johnny(helper, 5.5, 1.5);
		Zombie zb = dummy(helper, 1.5, 4.5, 200);
		zb.setAttached(ModAttachments.SPIN_CHARGE, new SpinCharge(p.getUUID(), helper.getLevel().getGameTime() + 100));
		TuskNailEntity nail = new TuskNailEntity(StandEntities.TUSK_NAIL, helper.getLevel());
		TuskFinale.rectangleHit(other, nail, zb);
		helper.assertTrue(TuskFinale.charge(zb) != null, "another Tusk user's rectangle doesn't end it");
		TuskFinale.rectangleHit(p, nail, zb);
		helper.assertTrue(TuskFinale.charge(zb) == null && !zb.hasEffect(TuskFinale.SPIN_CHARGED), "the caster's rectangle does");
		helper.succeed();
	}

	private static void mount(GameTestHelper helper, ServerPlayer p) {
		var horse = EntityType.HORSE.create(helper.getLevel());
		horse.moveTo(p.getX(), p.getY(), p.getZ(), 0f, 0f);
		horse.setTamed(true);
		helper.getLevel().addFreshEntity(horse);
		helper.assertTrue(p.startRiding(horse, true) && TuskFinale.mounted(p), "in the saddle");
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void onFootItRefusesAndSpendsNothing(GameTestHelper helper) {
		ServerPlayer p = johnny(helper, 1.5, 1.5);
		Stands.setStamina(p, StandConfig.STAMINA_MAX);
		TuskFinale.fire(p);
		helper.assertTrue(Stands.stamina(p) >= StandConfig.STAMINA_MAX - 0.01f, "on foot: no Stamina spent, " + Stands.stamina(p));
		helper.assertTrue(Stands.cooldownRemaining(p, StandMove.TUSK_INFINITE_ROTATION) == 0, "and no cooldown");
		var llama = EntityType.LLAMA.create(helper.getLevel());
		llama.moveTo(p.getX(), p.getY(), p.getZ(), 0f, 0f);
		helper.getLevel().addFreshEntity(llama);
		p.startRiding(llama, true);
		helper.assertTrue(!TuskFinale.mounted(p), "a llama is not a horse");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void aMissStillSpendsTheBar(GameTestHelper helper) {
		ServerPlayer p = johnny(helper, 1.5, 1.5);
		mount(helper, p);
		p.moveTo(p.getX(), p.getY(), p.getZ(), 0f, -80f); // straight up: nothing to hit
		Stands.setStamina(p, StandConfig.STAMINA_MAX);
		TuskFinale.fire(p);
		helper.assertTrue(Stands.stamina(p) < 1f, "the whole bar is spent, " + Stands.stamina(p) + " left");
		helper.assertTrue(Stands.cooldownRemaining(p, StandMove.TUSK_INFINITE_ROTATION) > 3 * 60 * 20 - 5, "and the 3 min cooldown");
		helper.assertTrue(!TuskFinale.casting(p), "no scene without a hit");
		helper.succeed();
	}

	/**
	 * v0.18.4: the crater never takes the floor out from under a block with a block entity (a "Yet Another Gravestone" grave fell into the
	 * crater and got lost when its floor went). A chest two blocks from the victim keeps its block and the dirt under it; the rest still digs.
	 */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void craterLeavesBlockEntitiesTheirFloor(GameTestHelper helper) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				helper.setBlock(x, 0, z, Blocks.DIRT);
				helper.setBlock(x, 1, z, Blocks.DIRT);
			}
		}
		helper.setBlock(3, 2, 5, Blocks.CHEST);
		ServerPlayer p = johnny(helper, 1.5, 1.5);
		Zombie zb = dummy(helper, 1.5, 4.5, 400);
		TuskFinale.start(p, zb);
		helper.assertTrue(TuskFinale.casting(p), "the scene started");
		boolean grief = TuskFinale.look(p).depth() > 0f;
		runTo(p, TuskFinaleLook.END);
		helper.assertBlockPresent(Blocks.CHEST, 3, 2, 5);
		helper.assertBlockPresent(Blocks.DIRT, 3, 1, 5);
		if (grief) {
			int dug = 0;
			for (int x = 0; x < 8; x++) {
				for (int z = 0; z < 8; z++) {
					if (helper.getBlockState(new BlockPos(x, 1, z)).isAir()) {
						dug++;
					}
				}
			}
			helper.assertTrue(dug > 0, "the crater still dug the rest");
		}
		helper.succeed();
	}
}
