package com.projecthero.mod.gametest;

import com.projecthero.mod.hero.ExperimentalPowers;
import com.projecthero.mod.hero.Powers;
import com.projecthero.mod.spider.SpiderFlyerTether;
import com.projecthero.mod.spider.SpiderMan;
import com.projecthero.mod.spider.SpiderMoves;
import com.projecthero.mod.spider.SpiderStruggle;
import com.projecthero.mod.spider.SpiderSwing;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: Spider-Man webs a flyer and swings from it ({@link SpiderFlyerTether}). Aiming at a flying mob tethers, a grounded
 * one does not (the block swing still happens), the flyer covers 20% less ground per step, a player's A / D mashing tears the
 * line, a mob snaps it on its timer, and landing ends it. Speed is asserted on per-step ratios, never on elapsed totals.
 */
public class SpiderFlyerTetherGameTests implements FabricGameTest {

	private static ServerPlayer spider(GameTestHelper helper) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		ExperimentalPowers.grant(p, Powers.byKey(SpiderMan.SPIDER_ADHESION_KEY));
		SpiderMan.evolveFromAdhesion(p);
		p.removeAllEffects();
		SpiderMan.setWebReserve(p, 200.0f);
		p.moveTo(helper.absoluteVec(new Vec3(4.5, 1.0, 1.5)));
		return p;
	}

	/** A still, floating, unhurtable mob of {@code type} at relative {@code at}. */
	private static <T extends Mob> T floater(GameTestHelper helper, EntityType<T> type, Vec3 at) {
		T m = helper.spawnWithNoFreeWill(type, at);
		m.setNoGravity(true);
		m.setInvulnerable(true);
		m.setDeltaMovement(Vec3.ZERO);
		m.setOnGround(false);
		return m;
	}

	private static ServerPlayer flyingPlayer(GameTestHelper helper, Vec3 at) {
		ServerPlayer f = helper.makeMockServerPlayerInLevel();
		f.setGameMode(GameType.SURVIVAL);
		f.moveTo(helper.absoluteVec(at));
		f.getAbilities().mayfly = true;
		f.getAbilities().flying = true;
		f.setOnGround(false);
		return f;
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aimingAtAFlyingMobTethers(GameTestHelper helper) {
		ServerPlayer p = spider(helper);
		Phantom phantom = floater(helper, EntityType.PHANTOM, new Vec3(4.5, 3.5, 5.5));
		p.lookAt(EntityAnchorArgument.Anchor.EYES, SpiderFlyerTether.bodyPoint(phantom, 1.0f));
		helper.assertTrue(SpiderFlyerTether.isFlying(phantom), "a phantom in the air is flying");
		helper.assertTrue(SpiderMoves.swingStart(p), "right-click held at the phantom fires a line");
		helper.assertTrue(SpiderFlyerTether.isTethering(p), "the line is stuck to the phantom, not a block");
		helper.assertTrue(SpiderFlyerTether.targetOf(p) == phantom, "and it is this phantom");
		helper.assertTrue(SpiderSwing.isSwinging(p), "Spider-Man swings from it");
		helper.assertTrue(SpiderFlyerTether.anchor(p, SpiderMan.state(p), 1.0f).distanceTo(SpiderFlyerTether.bodyPoint(phantom, 1.0f)) < 0.01,
				"the swing anchor is the phantom's body");
		SpiderSwing.detach(p, false);
		helper.assertFalse(SpiderFlyerTether.isTethering(p), "letting go takes the line off the phantom");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aGroundedMobIsNotTethered(GameTestHelper helper) {
		ServerPlayer p = spider(helper);
		Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(4.5, 1.0, 4.5));
		zombie.setOnGround(true);
		p.lookAt(EntityAnchorArgument.Anchor.EYES, zombie.getEyePosition());
		helper.assertFalse(SpiderFlyerTether.isFlying(zombie), "a zombie on the floor is not flying");
		helper.assertFalse(SpiderFlyerTether.tryFire(p), "so no line sticks to it");
		helper.assertTrue(SpiderMoves.swingStart(p), "the ordinary block swing still fires");
		helper.assertTrue(SpiderSwing.isSwinging(p), "Spider-Man is swinging");
		helper.assertFalse(SpiderFlyerTether.isTethering(p), "from a block, not the zombie");
		SpiderSwing.detach(p, false);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void aTetheredFlyerCoversTwentyPercentLessGround(GameTestHelper helper) {
		ServerPlayer p = spider(helper);
		Allay allay = floater(helper, EntityType.ALLAY, new Vec3(2.5, 3.5, 4.5));
		helper.assertTrue(SpiderFlyerTether.start(p, allay), "the line goes on");
		SpiderFlyerTether.Tether t = SpiderFlyerTether.tetherOf(p);
		helper.assertTrue(t != null, "a tether is tracked");
		for (int step = 0; step < 3; step++) {
			Vec3 before = allay.position();
			// the allay's own flight this tick: half a block east
			allay.setPos(before.add(0.5, 0.0, 0.0));
			SpiderFlyerTether.tickOne(t);
			double moved = allay.getX() - before.x;
			double ratio = moved / 0.5;
			helper.assertTrue(Math.abs(ratio - (1.0 - SpiderFlyerTether.SLOW)) < 0.03,
					"step " + step + ": the flyer keeps 80% of each step (kept " + ratio + ")");
			helper.assertTrue(Math.abs(allay.getZ() - before.z) < 1.0E-6 && Math.abs(allay.getY() - before.y) < 1.0E-6,
					"only horizontal ground along its own heading is taken back");
		}
		SpiderSwing.detach(p, false);
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
	public void mashingAAndDTearsTheLine(GameTestHelper helper) {
		ServerPlayer p = spider(helper);
		ServerPlayer flyer = flyingPlayer(helper, new Vec3(4.5, 4.0, 5.5));
		helper.assertTrue(SpiderFlyerTether.isFlying(flyer), "a player in flight is flying");
		helper.assertTrue(SpiderFlyerTether.start(p, flyer), "the line sticks to the flying player");
		helper.assertTrue(SpiderStruggle.held(flyer), "the flyer is held by something the struggle breaks");
		boolean[] broke = { false };
		for (int i = 1; i <= 80; i++) {
			int key = i % 2 == 0 ? SpiderStruggle.LEFT : SpiderStruggle.RIGHT;
			helper.runAtTickTime(i, () -> {
				flyer.setOnGround(false);
				if (!broke[0] && SpiderStruggle.press(flyer, key)) {
					broke[0] = true;
				}
			});
		}
		helper.runAtTickTime(90, () -> {
			helper.assertTrue(broke[0], "steady alternate mashing tears the web line");
			helper.assertFalse(SpiderFlyerTether.isTethering(p), "the line is gone");
			helper.assertFalse(SpiderFlyerTether.isTethered(flyer), "and the flyer is free");
			helper.assertFalse(SpiderSwing.isSwinging(p), "Spider-Man drops off");
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 160)
	public void aMobSnapsTheLineOnItsTimer(GameTestHelper helper) {
		ServerPlayer p = spider(helper);
		Allay allay = floater(helper, EntityType.ALLAY, new Vec3(4.5, 3.5, 5.5));
		helper.assertTrue(SpiderFlyerTether.start(p, allay), "the line goes on");
		SpiderFlyerTether.Tether t = SpiderFlyerTether.tetherOf(p);
		long now = p.level().getGameTime();
		long snap = SpiderFlyerTether.snapAt(t) - now;
		helper.assertTrue(snap >= SpiderFlyerTether.MOB_SNAP_MIN && snap <= SpiderFlyerTether.MOB_SNAP_MAX,
				"a mob's line snaps after 4-6 s (" + snap + " ticks)");
		helper.runAtTickTime(SpiderFlyerTether.MOB_SNAP_MIN - 20, () -> helper.assertTrue(SpiderFlyerTether.isTethering(p),
				"it still holds before its timer"));
		helper.runAtTickTime(SpiderFlyerTether.MOB_SNAP_MAX + 10, () -> {
			helper.assertFalse(SpiderFlyerTether.isTethering(p), "the mob has snapped the line");
			helper.assertFalse(SpiderFlyerTether.isTethered(allay), "it is free");
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 40)
	public void landingEndsTheLine(GameTestHelper helper) {
		ServerPlayer p = spider(helper);
		ServerPlayer flyer = flyingPlayer(helper, new Vec3(4.5, 4.0, 5.5));
		helper.assertTrue(SpiderFlyerTether.start(p, flyer), "the line sticks to the flying player");
		helper.runAtTickTime(5, () -> {
			helper.assertTrue(SpiderFlyerTether.isTethering(p), "it holds while they fly");
			flyer.getAbilities().flying = false;
			flyer.setOnGround(true);
		});
		helper.runAtTickTime(10, () -> {
			helper.assertFalse(SpiderFlyerTether.isTethering(p), "landing ends the line");
			helper.assertFalse(SpiderSwing.isSwinging(p), "and Spider-Man's swing with it");
			helper.succeed();
		});
	}
}
