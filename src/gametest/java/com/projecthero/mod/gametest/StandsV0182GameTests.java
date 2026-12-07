package com.projecthero.mod.gametest;

import com.projecthero.mod.stand.Mandom;
import com.projecthero.mod.stand.StandMove;
import com.projecthero.mod.stand.StandType;
import com.projecthero.mod.stand.Stands;
import com.projecthero.mod.stand.TheWorld;
import com.projecthero.mod.stand.TimeStop;
import com.projecthero.mod.stand.TimeStop.Mobility;
import com.projecthero.mod.stand.Tusk;
import com.projecthero.mod.stand.entity.ThrowingKnifeEntity;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2: The World, Tusk and Mandom. Mock players are not ticked by the server, so the tests call the moves and the ticks
 * themselves, and every assertion is on one step (a cost, a count, a switch), never on totals over time.
 */
public class StandsV0182GameTests implements FabricGameTest {
	private static ServerPlayer mock(GameTestHelper helper, double x, double y, double z) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = helper.absoluteVec(new Vec3(x, y, z));
		p.moveTo(at.x, at.y, at.z, 0.0f, 0.0f);
		p.setYHeadRot(0f);
		return p;
	}

	private static ServerPlayer user(GameTestHelper helper, StandType type, double x, double y, double z) {
		ServerPlayer p = mock(helper, x, y, z);
		helper.assertTrue(Stands.grant(p, type), "granted " + type.id());
		return p;
	}

	private static Zombie dummy(GameTestHelper helper, double x, double y, double z, double hp) {
		Zombie zb = EntityType.ZOMBIE.create(helper.getLevel());
		Vec3 at = helper.absoluteVec(new Vec3(x, y, z));
		zb.moveTo(at.x, at.y, at.z, 180.0f, 0.0f);
		zb.setNoAi(true);
		zb.setPersistenceRequired();
		zb.getAttribute(Attributes.MAX_HEALTH).setBaseValue(hp);
		zb.setHealth((float) hp);
		helper.getLevel().addFreshEntity(zb);
		return zb;
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 40)
	public void arrowPoolHoldsAllFourStands(GameTestHelper helper) {
		helper.assertTrue(StandType.pool().size() == 4, "pool size " + StandType.pool().size());
		helper.assertTrue(StandType.pool().contains(StandType.THE_WORLD) && StandType.pool().contains(StandType.TUSK)
				&& StandType.pool().contains(StandType.MANDOM), "the three new Stands are in the Arrow's pool");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60, batch = "stands_v0182_time_stop")
	public void theWorldStopsTimeOnItsOwnTerms(GameTestHelper helper) {
		TimeStop.clear();
		TimeStop.testRadius = 8.0;
		ServerPlayer dio = user(helper, StandType.THE_WORLD, 1.5, 2.0, 1.5);
		ServerPlayer jotaro = user(helper, StandType.STAR_PLATINUM, 4.5, 2.0, 1.5);
		helper.assertTrue(TimeStop.classify(dio) == Mobility.FREE && TimeStop.classify(jotaro) == Mobility.FREE,
				"The World and Star Platinum users move in stopped time");
		float before = Stands.stamina(dio);
		helper.assertTrue(TimeStop.begin(dio), "ZA WARUDO");
		float paid = before - Stands.stamina(dio);
		helper.assertTrue(Math.abs(paid - TheWorld.TIME_STOP_COST) < 0.01f, "paid up front: " + paid);
		TimeStop.testRadius = 0.0;
		TimeStop.skipWindup(helper.getLevel().getServer());
		helper.assertTrue(TimeStop.active() && TimeStop.isCaster(dio), "time stopped");
		helper.assertFalse(dio.getAbilities().mayfly, "The World walks in its stop");
		helper.assertFalse(TimeStop.frozen(jotaro) || TimeStop.actionsLocked(jotaro), "a Star Platinum user moves in DIO's stop");
		helper.assertTrue(Stands.cooldownRemaining(dio, StandMove.ZA_WARUDO) > TheWorld.TIME_STOP_COOLDOWN - 40, "its own cooldown key");
		TimeStop.clear();
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 40)
	public void knifeThrowFansFiveKnives(GameTestHelper helper) {
		ServerPlayer dio = user(helper, StandType.THE_WORLD, 3.5, 2.0, 1.5);
		AABB around = new AABB(dio.blockPosition()).inflate(8);
		int before = helper.getLevel().getEntitiesOfClass(ThrowingKnifeEntity.class, around).size();
		float st = Stands.stamina(dio);
		TheWorld.knifeThrow(dio);
		int knives = helper.getLevel().getEntitiesOfClass(ThrowingKnifeEntity.class, around).size() - before;
		helper.assertTrue(knives == TheWorld.KNIFE_COUNT, "knives thrown: " + knives);
		helper.assertTrue(Math.abs(st - Stands.stamina(dio) - TheWorld.KNIFE_COST) < 0.01f, "Knife Throw costs its Stamina");
		helper.assertFalse(Stands.ready(dio, StandMove.KNIFE_THROW), "Knife Throw cools down");
		helper.getLevel().getEntitiesOfClass(ThrowingKnifeEntity.class, around).forEach(k -> k.discard());
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 40)
	public void roadRollerCrushesTheTarget(GameTestHelper helper) {
		ServerPlayer dio = user(helper, StandType.THE_WORLD, 3.5, 2.0, 1.5);
		Zombie zb = dummy(helper, 3.5, 2.0, 5.5, 100.0);
		TheWorld.roadRoller(dio);
		helper.assertFalse(Stands.ready(dio, StandMove.ROAD_ROLLER), "the roller is on its way");
		float hp = zb.getHealth();
		TheWorld.landRoller(dio);
		float dealt = hp - zb.getHealth();
		helper.assertTrue(dealt >= TheWorld.ROLLER_DAMAGE * 0.8f, "the roller landed for " + dealt);
		zb.discard();
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 40)
	public void tuskActsUnlockAndSwitchByUse(GameTestHelper helper) {
		ServerPlayer johnny = user(helper, StandType.TUSK, 3.5, 2.0, 1.5);
		helper.assertTrue(Stands.state(johnny).tuskAct == 1 && Stands.state(johnny).nails == Tusk.NAILS, "starts at Act 1 with 10 nails");
		helper.assertFalse(Tusk.start(johnny, StandMove.GOLDEN_RECTANGLE, Tusk.GOLDEN_COST, 1), "Act 2 is locked at 0 XP");
		Tusk.gainXp(johnny, Tusk.ACT2_XP);
		helper.assertTrue(Tusk.unlocked(Stands.state(johnny).tuskXp) == 2, "150 XP opens Act 2");
		int nails = Stands.state(johnny).nails;
		Tusk.goldenRectangle(johnny);
		helper.assertTrue(Stands.state(johnny).tuskAct == 2, "using Golden Rectangle switches Tusk to Act 2");
		helper.assertTrue(nails - Stands.state(johnny).nails == 1, "one nail spent");
		Tusk.nailShot(johnny);
		helper.assertTrue(Stands.state(johnny).tuskAct == 1, "a Nail Shot switches back to Act 1");
		Tusk.gainXp(johnny, Tusk.ACT4_XP);
		float st = Stands.stamina(johnny);
		Tusk.infiniteRotation(johnny);
		helper.assertTrue(Stands.state(johnny).tuskAct == 1 && Stands.stamina(johnny) == st, "Act 4 refuses on foot (nothing spent)");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 40)
	public void herbalTeaGivesNothingUntilTheCupIsEmpty(GameTestHelper helper) {
		ServerPlayer johnny = user(helper, StandType.TUSK, 3.5, 2.0, 3.5);
		Tusk.volley(johnny);
		int left = Stands.state(johnny).nails;
		helper.assertTrue(left == Tusk.NAILS - Tusk.VOLLEY_MAX, "the volley used five nails");
		float st = Stands.stamina(johnny);
		Tusk.herbalTea(johnny);
		helper.assertTrue(Math.abs(st - Stands.stamina(johnny) - Tusk.TEA_COST) < 0.01f, "the tea costs its Stamina");
		helper.assertFalse(Stands.ready(johnny, StandMove.HERBAL_TEA), "the tea cools down");
		long drink = Tusk.teaUntil(johnny) - helper.getLevel().getGameTime();
		helper.assertTrue(drink == 40, "two seconds to drink it, was " + drink);
		Stands.tick(johnny);
		var regen = johnny.getEffect(net.minecraft.world.effect.MobEffects.REGENERATION);
		helper.assertTrue(Stands.state(johnny).nails <= left + 1 && Stands.state(johnny).freeNailsUntil == 0L
				&& (regen == null || regen.getAmplifier() < 2), "nothing is given while he drinks");
		helper.runAfterDelay(2, () -> {
			// the cup runs empty now
			johnny.setAttached(com.projecthero.mod.attachment.ModAttachments.TUSK_TEA_UNTIL, helper.getLevel().getGameTime());
			Stands.tick(johnny);
			helper.assertTrue(Tusk.teaUntil(johnny) == 0L && Stands.state(johnny).nails == Tusk.NAILS, "all ten nails are back");
			long free = Stands.state(johnny).freeNailsUntil - helper.getLevel().getGameTime();
			helper.assertTrue(free == 40, "two seconds of free nails, was " + free);
			var after = johnny.getEffect(net.minecraft.world.effect.MobEffects.REGENERATION);
			helper.assertTrue(after != null && after.getAmplifier() == 2 && after.getDuration() >= 130 && after.getDuration() <= 140,
					"Regeneration III for seven seconds, was " + after);
			Tusk.nailShot(johnny);
			helper.assertTrue(Stands.state(johnny).nails == Tusk.NAILS, "a shot in the window uses no nail");
			helper.getLevel().getEntitiesOfClass(com.projecthero.mod.stand.entity.TuskNailEntity.class, johnny.getBoundingBox().inflate(20))
					.forEach(n -> n.discard());
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 40)
	public void tuskUserCrawlsLowAndSlow(GameTestHelper helper) {
		ServerPlayer johnny = user(helper, StandType.TUSK, 3.5, 2.0, 3.5);
		double base = johnny.getAttributeValue(Attributes.MOVEMENT_SPEED);
		Stands.tick(johnny);
		helper.assertTrue(Tusk.crippled(johnny) && Tusk.crawls(johnny), "a Tusk user on foot crawls");
		try {
			var m = Player.class.getDeclaredMethod("updatePlayerPose");
			m.setAccessible(true);
			m.invoke(johnny);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		helper.assertTrue(johnny.getPose() == Pose.SWIMMING && johnny.getBbHeight() < 1.0f, "the crawl pose, under a block tall: " + johnny.getBbHeight());
		double crawl = johnny.getAttributeValue(Attributes.MOVEMENT_SPEED);
		helper.assertTrue(crawl / base < 0.5, "crawling is slow: x" + crawl / base);
		johnny.setSprinting(true);
		Stands.tick(johnny);
		double run = johnny.getAttributeValue(Attributes.MOVEMENT_SPEED);
		helper.assertTrue(run > crawl && run / base < 1.0, "running is faster than crawling but slower than walking: x" + run / base);
		Stands.revoke(johnny);
		helper.assertFalse(Tusk.crippled(johnny), "revoking Tusk gives the legs back");
		helper.assertTrue(Math.abs(johnny.getAttributeValue(Attributes.MOVEMENT_SPEED) - base * 1.3) < base * 0.31, "the speed modifiers are gone");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80, batch = "stands_v0182_rewind")
	public void mandomRewindsTheWorldButRingoRemembers(GameTestHelper helper) {
		ServerPlayer ringo = user(helper, StandType.MANDOM, 1.5, 2.0, 1.5);
		BlockPos stone = new BlockPos(5, 2, 5);
		helper.setBlock(stone, Blocks.STONE);
		Zombie zb = dummy(helper, 3.5, 2.0, 5.5, 40.0);
		Mandom.tickHistory(ringo, helper.getLevel().getGameTime());
		helper.runAfterDelay(Mandom.CHECKPOINT_EVERY + 2, () -> {
			helper.setBlock(stone, Blocks.AIR);
			zb.hurt(helper.getLevel().damageSources().generic(), 20f);
			var n = Stands.state(ringo).copy();
			n.rounds = 3;
			ringo.setAttached(com.projecthero.mod.attachment.ModAttachments.STAND_STATE, n);
			helper.assertTrue(Mandom.rewind(ringo), "V rewinds");
			helper.assertBlockPresent(Blocks.STONE, stone);
			helper.assertTrue(zb.getHealth() > 35f, "the zombie's wound is undone: " + zb.getHealth());
			helper.assertTrue(Stands.state(ringo).rounds == 3, "Ringo keeps his own state (rounds)");
			int cd = Stands.cooldownRemaining(ringo, StandMove.MANDOM_REWIND);
			helper.assertTrue(cd > Mandom.REWIND_COOLDOWN - 5 && cd <= Mandom.REWIND_COOLDOWN, "the 6 s cooldown: " + cd);
			helper.assertFalse(Mandom.rewind(ringo), "no second rewind while it cools down");
			zb.discard();
			Stands.revoke(ringo); // drops its rolling history (the checkpoints)
			helper.succeed();
		});
	}
}
