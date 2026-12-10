package com.projecthero.mod.gametest;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.stand.Mandom;
import com.projecthero.mod.stand.StandMove;
import com.projecthero.mod.stand.StandType;
import com.projecthero.mod.stand.Stands;
import com.projecthero.mod.stand.TheWorld;
import com.projecthero.mod.stand.TimeStop;
import com.projecthero.mod.stand.TimeStop.Mobility;
import com.projecthero.mod.stand.Tusk;
import com.projecthero.mod.stand.TuskAct4;
import com.projecthero.mod.stand.TuskClips;
import com.projecthero.mod.stand.TuskMoves;
import com.projecthero.mod.stand.TuskTravel;
import com.projecthero.mod.stand.data.TuskSpin;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
		p.setAttached(ModAttachments.TUSK_AWAKENING, 2); // no awakening scene in the way
		helper.assertTrue(Stands.grant(p, type), "granted " + type.id());
		return p;
	}

	private static Zombie dummy(GameTestHelper helper, double x, double y, double z, double hp) {
		Zombie zb = EntityType.ZOMBIE.create(helper.getLevel());
		Vec3 at = helper.absoluteVec(new Vec3(x, y, z));
		zb.moveTo(at.x, at.y, at.z, 180.0f, 0.0f);
		zb.setNoAi(true);
		zb.setPersistenceRequired();
		zb.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE, -1)); // it would burn in the sun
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

	/** A lane of stone high above the test (clear of every neighbour), {@code len} long along +x, the user standing at its start. */
	private static BlockPos lane(GameTestHelper helper, ServerPlayer p, int up, int len) {
		BlockPos o = helper.absolutePos(new BlockPos(1, up, 1));
		for (int x = -1; x <= len; x++) {
			for (int z = -1; z <= 1; z++) {
				helper.getLevel().setBlockAndUpdate(o.offset(x, 0, z), Blocks.STONE.defaultBlockState());
			}
		}
		return o;
	}

	private static void clearLane(GameTestHelper helper, BlockPos o, int len) {
		for (int x = -1; x <= len; x++) {
			for (int y = 0; y <= 4; y++) {
				for (int z = -1; z <= 1; z++) {
					helper.getLevel().setBlockAndUpdate(o.offset(x, y, z), Blocks.AIR.defaultBlockState());
				}
			}
		}
	}

	/** Stand at the lane's start, looking down the lane at the floor {@code ahead} blocks away (or level, into the sky). */
	private static void lookDown(ServerPlayer p, BlockPos o, double ahead) {
		Vec3 at = Vec3.atBottomCenterOf(o.above());
		float pitch = ahead <= 0 ? 0f : (float) Math.toDegrees(Math.atan2(p.getEyeHeight(), ahead));
		p.teleportTo(p.serverLevel(), at.x, at.y, at.z, -90f, pitch); // yaw -90 = facing +x
		p.setYHeadRot(-90f);
	}

	private static void readyToSkip(ServerPlayer p) {
		var n = Stands.state(p).copy();
		n.abilityReadyAt.remove(StandMove.TIME_STEP);
		n.stamina = com.projecthero.mod.stand.StandConfig.STAMINA_MAX;
		p.setAttached(ModAttachments.STAND_STATE, n);
	}

	/** v0.18.2 (user): Time Skip with nothing aimed at goes ~70 blocks to where you look, onto the floor, never into a wall or the void; 4 s. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60, batch = "stands_v0182_time_skip")
	public void timeSkipGoesSeventyBlocksWithNoTarget(GameTestHelper helper) {
		ServerPlayer dio = user(helper, StandType.THE_WORLD, 1.5, 2.0, 1.5);
		BlockPos o = lane(helper, dio, 120, 80);
		lookDown(dio, o, 69);
		TheWorld.timeStep(dio);
		double went = dio.getX() - (o.getX() + 0.5);
		helper.assertTrue(went > 64 && went <= TheWorld.STEP_RANGE, "a long skip with no target: " + went + " blocks");
		helper.assertTrue(Math.abs(dio.getY() - (o.getY() + 1)) < 0.01, "on the floor: y " + dio.getY() + " vs " + (o.getY() + 1));
		helper.assertTrue(helper.getLevel().noCollision(dio, dio.getBoundingBox()), "not inside a block");
		int cd = Stands.cooldownRemaining(dio, StandMove.TIME_STEP);
		helper.assertTrue(cd > TheWorld.STEP_COOLDOWN - 3 && cd <= TheWorld.STEP_COOLDOWN && TheWorld.STEP_COOLDOWN == 80, "4 s cooldown: " + cd);
		helper.assertFalse(Stands.ready(dio, StandMove.TIME_STEP), "cooling down");
		clearLane(helper, o, 80);

		// a wall 30 blocks down the lane: you stop short of it, never in it
		o = lane(helper, dio, 130, 80);
		for (int y = 1; y <= 4; y++) {
			for (int z = -1; z <= 1; z++) {
				helper.getLevel().setBlockAndUpdate(o.offset(30, y, z), Blocks.STONE.defaultBlockState());
			}
		}
		lookDown(dio, o, 69);
		Vec3 spot = TheWorld.skipSpot(dio);
		helper.assertTrue(spot != null && spot.x < o.getX() + 30 - 0.29 && spot.x > o.getX() + 25, "short of the wall: " + spot);
		clearLane(helper, o, 80);

		// nothing but a small pad under you and sky ahead: no landing in mid-air or over the void
		o = lane(helper, dio, 140, 1);
		lookDown(dio, o, 0);
		spot = TheWorld.skipSpot(dio);
		helper.assertTrue(spot == null || Math.abs(spot.y - (o.getY() + 1)) < 0.01 && spot.x < o.getX() + 2.01, "only the pad to stand on: " + spot);

		// mounted: the horse comes too
		o = lane(helper, dio, 150, 80);
		lookDown(dio, o, 69);
		var horse = EntityType.HORSE.create(helper.getLevel());
		horse.moveTo(dio.getX(), dio.getY(), dio.getZ(), -90f, 0f);
		horse.setNoAi(true);
		helper.getLevel().addFreshEntity(horse);
		dio.startRiding(horse, true);
		dio.setXRot((float) Math.toDegrees(Math.atan2(dio.getEyeY() - (o.getY() + 1), 69)));
		readyToSkip(dio);
		TheWorld.timeStep(dio);
		helper.assertTrue(horse.getX() - (o.getX() + 0.5) > 50, "the horse skipped too: " + (horse.getX() - o.getX()));
		helper.assertTrue(dio.getVehicle() == horse, "still in the saddle");
		dio.stopRiding();
		horse.discard();
		clearLane(helper, o, 80);
		Stands.revoke(dio);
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

	/** A clip with an album cover in it (a Theora stream first) loads as silence: every .ogg must start with Vorbis. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
	public void everySoundFileIsPlainVorbis(GameTestHelper helper) {
		var root = net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer("projecthero").orElseThrow().findPath("assets/projecthero/sounds").orElseThrow();
		try (var files = java.nio.file.Files.walk(root)) {
			for (java.nio.file.Path f : (Iterable<java.nio.file.Path>) files.filter(p -> p.toString().endsWith(".ogg"))::iterator) {
				try (var in = java.nio.file.Files.newInputStream(f)) {
					String head = new String(in.readNBytes(35), java.nio.charset.StandardCharsets.ISO_8859_1);
					helper.assertTrue(head.endsWith("vorbis"), f + " does not start with a Vorbis stream (it would be silent)");
				}
			}
		} catch (java.io.IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
		helper.succeed();
	}

	/** The evolution scene is over: he can move and act again. */
	private static void sceneOver(ServerPlayer p) {
		var look = p.getAttachedOrElse(com.projecthero.mod.attachment.ModAttachments.TUSK_LOOK, com.projecthero.mod.stand.data.TuskLook.NONE);
		p.setAttached(com.projecthero.mod.attachment.ModAttachments.TUSK_LOOK, look.evolve(0, look.act(), 0L));
	}

	private static void crawlPose(ServerPlayer p) {
		try {
			var m = Player.class.getDeclaredMethod("updatePlayerPose");
			m.setAccessible(true);
			m.invoke(p);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 40)
	public void tuskEveryActHasItsOwnMoveset(GameTestHelper helper) {
		int[] sizes = { 8, 9, 11, 15 };
		for (int a = 1; a <= 4; a++) {
			StandType act = StandType.tuskAct(a);
			helper.assertTrue(act.moves().size() == sizes[a - 1], "Act " + a + " has " + sizes[a - 1] + " moves, was " + act.moves().size());
			helper.assertTrue((act.move(StandMove.WORMHOLE_NAILS) != null) == (a == 2 || a == 3), "Wormhole Nails in Acts 2 and 3");
			helper.assertTrue((act.move(StandMove.WORMHOLE_UPPERCUT) != null) == (a == 3) && (act.move(StandMove.WORMHOLE_TRAVEL) != null) == (a >= 3),
					"Wormhole Uppercut in Act 3, Shift+X from Act 3");
			helper.assertTrue((act.move(StandMove.TUSK_INFINITE_ROTATION) != null) == (a == 4) && (act.move(StandMove.ORA_BARRAGE) != null) == (a == 4),
					"the barrage and Infinite Rotation in Act 4");
			helper.assertTrue(act.holdMove(3) != null && StandMove.NAIL_GLIDE.equals(act.holdMove(3).id()), "hold X glides in Act " + a);
			if (a == 2 || a == 3) {
				for (StandMove old : StandType.tuskAct(a - 1).moves()) {
					StandMove now = act.move(old.id());
					helper.assertTrue(now != null && now.cooldown() <= old.cooldown() && now.cost() <= old.cost(), old.id() + " is no worse in Act " + a);
				}
				helper.assertTrue(TuskMoves.NAIL_DAMAGE[a] == 12 && TuskMoves.VOLLEY_DAMAGE[a] == 10 && TuskMoves.FOCUS_DAMAGE[a] == 18
						&& TuskMoves.RETURN_DAMAGE[a] == 9 && TuskMoves.SLASH_DAMAGE[a] == 12 && TuskMoves.FOCUS_HOLES[a] == 1
						&& Tusk.GLIDE_SPEED[a] == 15, "Act " + a + " keeps Act 2's numbers");
			}
		}
		for (String id : new String[] { StandMove.NAIL_STORM, StandMove.INFINITE_PUNCH, StandMove.GOLDEN_RIPPER, StandMove.WORMHOLE_BARRAGE, StandMove.DIMENSION_TEAR,
				StandMove.SPIN_COUNTER }) {
			helper.assertTrue(StandType.tuskAct(4).move(id) != null && StandType.tuskAct(3).move(id) == null, id + " only in Act 4");
		}
		helper.assertTrue(TuskMoves.NAIL_DAMAGE[4] == 12, "Act 4's nail: 12");
		helper.assertTrue(TuskMoves.NAIL_DAMAGE[1] == 7 && TuskMoves.VOLLEY_DAMAGE[1] == 5, "Act 1: 7 a nail, 5 in a volley");
		helper.assertTrue(TuskMoves.TRAVEL_RANGE[3] == 100 && TuskMoves.TRAVEL_RANGE[4] == 100 && TuskMoves.MISSED_TICKS == 300, "100 blocks; missed nails for 15 s");
		helper.succeed();
	}

	private static void floor(GameTestHelper helper) {
		for (int x = 1; x <= 6; x++) {
			for (int z = 1; z <= 6; z++) {
				helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
			}
		}
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 40)
	public void tuskCantJumpAndSlowDancerIsWhite(GameTestHelper helper) {
		ServerPlayer johnny = user(helper, StandType.TUSK, 3.5, 2.0, 3.5);
		for (int a = 1; a <= 4; a++) {
			Tusk.setAct(johnny, a);
			sceneOver(johnny);
			Stands.tick(johnny);
			johnny.setDeltaMovement(Vec3.ZERO);
			johnny.jumpFromGround();
			helper.assertTrue(a == 4 == johnny.getDeltaMovement().y > 0.3, "only Act 4 jumps, Act " + a + ": " + johnny.getDeltaMovement().y);
			var speed = johnny.getAttribute(Attributes.MOVEMENT_SPEED);
			if (a == 4) { // v0.18.2 (user: "tusk act 4 should move like a normal player and be able to jump and sprint")
				johnny.setSprinting(true);
				helper.assertTrue(johnny.isSprinting(), "Act 4 sprints");
				johnny.setSprinting(false); // (its speed is checked a tick later in tuskAct4MovesLikeANormalPlayer: Stands.tick runs once a tick)
			} else { // (user: "tusk act 1-3 should still be crippled and have its existing movement system")
				helper.assertTrue(speed.getValue() < speed.getBaseValue(), "Act " + a + " still crawls slowly: " + speed.getValue());
			}
		}
		johnny.setDeltaMovement(Vec3.ZERO);
		johnny.setOnGround(false);
		Tusk.leap(johnny);
		helper.assertTrue(johnny.getDeltaMovement().y == 0, "no Leap in mid-air");
		johnny.setOnGround(true);
		Tusk.leap(johnny);
		helper.assertTrue(johnny.getDeltaMovement().y > 0.42, "Leap goes higher than a jump");
		Tusk.slowDancer(johnny);
		var horse = (net.minecraft.world.entity.animal.horse.Horse) helper.getLevel().getEntity(java.util.UUID.fromString(Stands.state(johnny).horse));
		helper.assertTrue(horse.getVariant() == net.minecraft.world.entity.animal.horse.Variant.WHITE
				&& horse.getMarkings() == net.minecraft.world.entity.animal.horse.Markings.NONE, "Slow Dancer is plain white");
		horse.discard();
		Stands.revoke(johnny);
		johnny.setDeltaMovement(Vec3.ZERO);
		johnny.jumpFromGround();
		helper.assertTrue(johnny.getDeltaMovement().y > 0, "without Tusk he jumps again");
		helper.succeed();
	}

	/** v0.18.2 (user: "tusk act 4 should move like a normal player and be able to jump and sprint and stuff"). */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 40)
	public void tuskAct4MovesLikeANormalPlayer(GameTestHelper helper) {
		ServerPlayer johnny = user(helper, StandType.TUSK, 3.5, 2.0, 3.5);
		Tusk.setAct(johnny, 1);
		sceneOver(johnny);
		helper.runAfterDelay(2, () -> {
			Stands.tick(johnny);
			var speed = johnny.getAttribute(Attributes.MOVEMENT_SPEED);
			helper.assertTrue(speed.getValue() < speed.getBaseValue(), "Act 1 crawls slowly: " + speed.getValue());
			Tusk.setAct(johnny, 4);
			sceneOver(johnny);
		});
		helper.runAfterDelay(4, () -> {
			Stands.tick(johnny);
			var speed = johnny.getAttribute(Attributes.MOVEMENT_SPEED);
			helper.assertTrue(Math.abs(speed.getValue() - speed.getBaseValue()) < 1.0e-6, "Act 4 walks at a normal player's speed: " + speed.getValue());
			johnny.setSprinting(true);
			helper.assertTrue(johnny.isSprinting(), "Act 4 sprints");
			johnny.setOnGround(true);
			johnny.setDeltaMovement(Vec3.ZERO);
			johnny.jumpFromGround();
			helper.assertTrue(johnny.getDeltaMovement().y > 0.3, "Act 4 jumps: " + johnny.getDeltaMovement().y);
			Stands.revoke(johnny);
			helper.succeed();
		});
	}

	private static void whistle(ServerPlayer p) {
		var n = Stands.state(p).copy();
		n.abilityReadyAt.remove(StandMove.SLOW_DANCER);
		p.setAttached(ModAttachments.STAND_STATE, n);
		Tusk.slowDancer(p);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 40)
	public void slowDancerWearsDiamondArmourThatCantBeFarmed(GameTestHelper helper) {
		floor(helper);
		ServerPlayer johnny = user(helper, StandType.TUSK, 3.5, 2.0, 3.5);
		whistle(johnny);
		var horse = (net.minecraft.world.entity.animal.horse.Horse) helper.getLevel().getEntity(java.util.UUID.fromString(Stands.state(johnny).horse));
		helper.assertTrue(horse.getBodyArmorItem().is(Items.DIAMOND_HORSE_ARMOR), "a new Slow Dancer is armoured");
		Player hand = helper.makeMockPlayer(GameType.SURVIVAL); // (the server mock counts as Creative, which may take bound armour off)
		var menu = new net.minecraft.world.inventory.HorseInventoryMenu(1, johnny.getInventory(), new net.minecraft.world.SimpleContainer(1), horse, 0);
		helper.assertTrue(menu.getSlot(1).getItem().is(Items.DIAMOND_HORSE_ARMOR) && !menu.getSlot(1).mayPickup(hand), "it can't be taken off");

		horse.setBodyArmorItem(ItemStack.EMPTY);
		whistle(johnny);
		helper.assertTrue(Stands.state(johnny).horse.equals(horse.getStringUUID()) && horse.getBodyArmorItem().is(Items.DIAMOND_HORSE_ARMOR),
				"an old, bare Slow Dancer gets it on the next whistle");
		horse.setBodyArmorItem(new ItemStack(Items.GOLDEN_HORSE_ARMOR));
		whistle(johnny);
		helper.assertTrue(horse.getBodyArmorItem().is(Items.GOLDEN_HORSE_ARMOR) && menu.getSlot(1).mayPickup(hand), "armour the player put on stays, and comes off");

		horse.setBodyArmorItem(ItemStack.EMPTY);
		whistle(johnny);
		horse.setDropChance(net.minecraft.world.entity.EquipmentSlot.BODY, 2f);
		AABB around = horse.getBoundingBox().inflate(3);
		horse.hurt(helper.getLevel().damageSources().genericKill(), Float.MAX_VALUE);
		helper.assertTrue(horse.isDeadOrDying(), "she died");
		helper.assertTrue(helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, around,
				i -> i.getItem().is(Items.DIAMOND_HORSE_ARMOR)).isEmpty(), "her armour never drops");
		// v0.18.2 (user: "when slow dancer dies dont drop the saddle, do the same for Valkyrie"): nothing at all drops
		helper.assertTrue(helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, around).isEmpty(), "Slow Dancer drops nothing, no saddle");
		horse.discard();
		var valkyrie = EntityType.HORSE.create(helper.getLevel());
		valkyrie.moveTo(horse.getX(), horse.getY(), horse.getZ(), 0f, 0f);
		valkyrie.setTamed(true);
		valkyrie.equipSaddle(new ItemStack(Items.SADDLE), null);
		valkyrie.addTag(com.projecthero.mod.spin.SpinConfig.VALKYRIE_TAG);
		helper.getLevel().addFreshEntity(valkyrie);
		valkyrie.hurt(helper.getLevel().damageSources().genericKill(), Float.MAX_VALUE);
		helper.assertTrue(valkyrie.isDeadOrDying(), "Valkyrie died");
		helper.assertTrue(helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, valkyrie.getBoundingBox().inflate(3)).isEmpty(),
				"Valkyrie drops nothing, no saddle");
		valkyrie.discard();
		// an ordinary saddled horse still drops its saddle
		var plain = EntityType.HORSE.create(helper.getLevel());
		plain.moveTo(horse.getX(), horse.getY(), horse.getZ(), 0f, 0f);
		plain.setTamed(true);
		plain.equipSaddle(new ItemStack(Items.SADDLE), null);
		helper.getLevel().addFreshEntity(plain);
		plain.hurt(helper.getLevel().damageSources().genericKill(), Float.MAX_VALUE);
		var dropped = helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, plain.getBoundingBox().inflate(3), i -> i.getItem().is(Items.SADDLE));
		helper.assertFalse(dropped.isEmpty(), "an ordinary horse still drops its saddle");
		dropped.forEach(net.minecraft.world.entity.Entity::discard);
		helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, plain.getBoundingBox().inflate(3)).forEach(net.minecraft.world.entity.Entity::discard);
		plain.discard();
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80)
	public void tuskGroundSlashClimbsAStepAndCutsEachOnce(GameTestHelper helper) {
		floor(helper);
		for (int x = 1; x <= 6; x++) {
			helper.setBlock(new BlockPos(x, 2, 5), Blocks.STONE);
			helper.setBlock(new BlockPos(x, 2, 6), Blocks.STONE);
		}
		ServerPlayer johnny = user(helper, StandType.TUSK, 3.5, 2.0, 1.5);
		Zombie near = dummy(helper, 3.5, 2.0, 3.5, 100), up = dummy(helper, 3.5, 3.0, 5.6, 100);
		near.getAttribute(Attributes.ARMOR).setBaseValue(0);
		up.getAttribute(Attributes.ARMOR).setBaseValue(0);
		int nails = Stands.state(johnny).nails;
		TuskMoves.groundSlash(johnny);
		helper.assertTrue(Stands.state(johnny).nails == nails && near.getHealth() == 100, "no nail spent, nothing cut yet");
		helper.onEachTick(() -> Stands.tick(johnny));
		helper.runAfterDelay(40, () -> {
			helper.assertTrue(Math.abs(near.getHealth() - 85) < 0.1, "15 damage, once: " + near.getHealth());
			helper.assertTrue(Math.abs(up.getHealth() - 85) < 0.1, "and up the step, once: " + up.getHealth());
			near.discard();
			up.discard();
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
	public void tuskWormholeTravelArrivesWhereHeAimed(GameTestHelper helper) {
		floor(helper);
		ServerPlayer johnny = user(helper, StandType.TUSK, 3.5, 2.0, 1.5);
		Tusk.setAct(johnny, 3);
		sceneOver(johnny);
		Stands.tick(johnny);
		crawlPose(johnny);
		Vec3 start = johnny.position(), want = start.add(0, 0, 3.5), d = want.subtract(johnny.getEyePosition());
		johnny.setXRot((float) -Math.toDegrees(Math.atan2(d.y, d.z)));
		TuskMoves.wormholeTravel(johnny);
		helper.assertTrue(Tusk.look(johnny).travelAt() != 0L && Tusk.rooted(johnny) && johnny.position().equals(start), "he goes in where he lies");
		Tusk.clearTransient(johnny);
		helper.assertTrue(Tusk.look(johnny).travelAt() == 0L && !Tusk.rooted(johnny) && johnny.position().equals(start), "cut short (logout, death), he is still there");
		allReady(johnny);
		TuskMoves.wormholeTravel(johnny);
		helper.assertTrue(Tusk.look(johnny).travelAt() != 0L, "off again");
		helper.onEachTick(() -> Stands.tick(johnny));
		helper.runAfterDelay(70, () -> {
			helper.assertTrue(johnny.position().distanceTo(want) < 1.0, "he comes out where he aimed, " + johnny.position().distanceTo(want) + " off");
			helper.assertFalse(Tusk.rooted(johnny), "and is free again");
			helper.succeed();
		});
	}

	/** Every point of the way lies on a surface (a hand's breadth off it is free), and it ends where it should. */
	private static void onSurfaces(GameTestHelper helper, TuskTravel.Way way, Vec3 to) {
		helper.assertTrue(way.along(1).distanceTo(to) < 0.01, "it ends at the spot");
		for (int i = 0; i <= 60; i++) {
			Vec3 q = way.along(i / 60.0).add(way.normal(i / 60.0).scale(0.15));
			helper.assertTrue(helper.getLevel().noCollision(new AABB(q, q).inflate(0.02)), "not through a block at " + i + "/60: " + helper.relativeVec(q));
		}
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
	public void tuskWormholeTravelTakesWallsAndCeilings(GameTestHelper helper) {
		floor(helper);
		for (int x = 1; x <= 6; x++) {
			for (int y = 2; y <= 5; y++) {
				helper.setBlock(new BlockPos(x, y, 6), Blocks.STONE);
			}
			for (int z = 2; z <= 5; z++) {
				helper.setBlock(new BlockPos(x, 5, z), Blocks.STONE);
			}
		}
		ServerPlayer johnny = user(helper, StandType.TUSK, 3.5, 2.0, 2.5);
		Vec3 from = johnny.position(), wall = helper.absoluteVec(new Vec3(4.5, 3.5, 6)), ceiling = helper.absoluteVec(new Vec3(3.5, 5, 4.5)), top = helper.absoluteVec(new Vec3(3.5, 6, 3.5));
		onSurfaces(helper, TuskTravel.path(helper.getLevel(), from, wall, net.minecraft.core.Direction.NORTH), wall);
		TuskTravel.Way over = TuskTravel.path(helper.getLevel(), from, ceiling, net.minecraft.core.Direction.DOWN);
		onSurfaces(helper, over, ceiling);
		helper.assertTrue(over.normal(0).y > 0.9 && over.normal(1).y < -0.9, "up on the floor, down on the ceiling");
		onSurfaces(helper, TuskTravel.path(helper.getLevel(), from, top, net.minecraft.core.Direction.UP), top);
		Tusk.setAct(johnny, 3);
		sceneOver(johnny);
		Stands.tick(johnny);
		crawlPose(johnny);
		Vec3 d = ceiling.subtract(johnny.getEyePosition());
		johnny.setXRot((float) -Math.toDegrees(Math.atan2(d.y, d.z)));
		TuskMoves.wormholeTravel(johnny);
		var look = Tusk.look(johnny);
		helper.assertTrue(look.travelAt() != 0L && look.side() == net.minecraft.core.Direction.DOWN, "off to the ceiling, was " + look.side());
		helper.assertTrue(look.travel() <= 50, "never longer than 2.5 s");
		helper.onEachTick(() -> Stands.tick(johnny));
		helper.succeedWhen(() -> {
			helper.assertTrue(johnny.position().distanceTo(look.exit()) < 0.1 && johnny.position().y > from.y + 2, "he comes out under it");
			johnny.fallDistance = 30f;
			Stands.tick(johnny);
			helper.assertTrue(johnny.fallDistance == 0f, "and the drop doesn't hurt");
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 40)
	public void tuskWormholeNailsCallBackNailsStillFlying(GameTestHelper helper) {
		ServerPlayer johnny = user(helper, StandType.TUSK, 3.5, 2.0, 3.5);
		Tusk.setAct(johnny, 2);
		sceneOver(johnny);
		Stands.tick(johnny);
		Zombie zb = dummy(helper, 3.5, 2.0, 6.0, 100);
		johnny.setXRot(-90f);
		TuskMoves.nailShot(johnny);
		helper.onEachTick(() -> Stands.tick(johnny));
		helper.runAfterDelay(20, () -> {
			helper.assertTrue(TuskMoves.missedNails(johnny) == 1, "one nail off into the sky (or stopped by something): it can be called back");
			johnny.setXRot(0f);
			allReady(johnny);
			TuskMoves.wormholeNails(johnny);
			helper.assertTrue(TuskMoves.missedNails(johnny) == 0, "called back, once");
			zb.discard();
			helper.succeed();
		});
	}

	private static ServerPlayer act4(GameTestHelper helper, double x, double y, double z) {
		ServerPlayer p = user(helper, StandType.TUSK, x, y, z);
		Tusk.setAct(p, 4);
		sceneOver(p);
		Stands.tick(p);
		allReady(p);
		return p;
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 40)
	public void tuskSpinTurnsThemAtTenAndWaitsForThePunch(GameTestHelper helper) {
		floor(helper);
		ServerPlayer johnny = act4(helper, 3.5, 2.0, 1.5);
		Zombie zb = dummy(helper, 3.5, 2.0, 3.5, 200);
		long now = helper.getLevel().getGameTime();
		for (int i = 0; i < 9; i++) {
			TuskAct4.wind(johnny, zb);
		}
		helper.assertTrue(TuskAct4.spin(zb).at(now) == 9 && TuskAct4.spin(zb).spunAt() == 0L, "nine: wound up, not spinning");
		TuskAct4.wind(johnny, zb);
		TuskSpin s = TuskAct4.spin(zb);
		helper.assertTrue(s.spinning(now, 0f) >= 0f && s.whirl() && s.at(now) == 10, "ten: it spins, and keeps its Spin");
		TuskAct4.wind(johnny, zb);
		helper.assertTrue(TuskAct4.spin(zb).spunAt() == s.spunAt() && TuskAct4.spin(zb).at(now) == 10, "no second spin on top of the first, never over ten");
		helper.assertFalse(s.canSpin(now + 119, false), "a mob is safe for 4 s after it");
		helper.assertTrue(s.canSpin(now + 120, false) && !s.canSpin(now + 239, true) && s.canSpin(now + 240, true), "a player for 10 s");
		helper.assertTrue(s.at(now + 119) == 10 && s.at(now + 120) == 9 && s.at(now + 130) == 8 && s.at(now + 400) == 0, "it fades after 6 s without a hit");
		float hp = zb.getHealth();
		TuskAct4.infinitePunch(johnny);
		helper.onEachTick(() -> Stands.tick(johnny));
		helper.runAfterDelay(14, () -> {
			helper.assertTrue(TuskAct4.spin(zb).at(helper.getLevel().getGameTime()) == 0, "the Infinite Punch uses the Spin up");
			helper.assertTrue(hp - zb.getHealth() > 30f, "and hits for it: " + (hp - zb.getHealth()));
			zb.discard();
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 40)
	public void tuskSpinCounterTurnsTheAttacker(GameTestHelper helper) {
		ServerPlayer johnny = act4(helper, 3.5, 2.0, 1.5);
		Zombie zb = dummy(helper, 3.5, 2.0, 3.5, 100);
		long now = helper.getLevel().getGameTime();
		TuskAct4.spinCounter(johnny);
		var allow = net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.ALLOW_DAMAGE.invoker();
		helper.assertTrue(allow.allowDamage(johnny, helper.getLevel().damageSources().genericKill(), 5f), "/kill still works");
		helper.assertTrue(TuskAct4.spin(zb).spunAt() == 0L, "nobody spun by that");
		helper.assertFalse(allow.allowDamage(johnny, helper.getLevel().damageSources().mobAttack(zb), 5f), "the blow does nothing");
		helper.assertTrue(TuskAct4.spin(zb).spinning(now, 0f) >= 0f, "and whoever threw it spins");
		zb.discard();
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void tuskGoldenRipperGoesThroughAWall(GameTestHelper helper) {
		floor(helper);
		ServerPlayer johnny = act4(helper, 3.5, 2.0, 1.5);
		for (int x = 1; x <= 6; x++) {
			for (int y = 2; y <= 4; y++) {
				helper.setBlock(new BlockPos(x, y, 4), Blocks.STONE);
			}
		}
		Zombie zb = dummy(helper, 3.5, 2.0, 5.8, 100);
		TuskAct4.goldenRipper(johnny);
		helper.onEachTick(() -> {
			if (zb.getHealth() >= 100f) { // (30 blocks would run through the neighbouring tests)
				Stands.tick(johnny);
			}
		});
		helper.runAfterDelay(24, () -> {
			helper.assertTrue(zb.getHealth() < 100f, "hit behind the wall");
			helper.assertBlockPresent(Blocks.STONE, new BlockPos(3, 2, 4));
			zb.discard();
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60)
	public void tuskDimensionTearBringsThemOver(GameTestHelper helper) {
		floor(helper);
		ServerPlayer johnny = act4(helper, 3.5, 2.0, 1.2);
		Zombie zb = dummy(helper, 3.5, 2.0, 6.3, 100);
		TuskAct4.dimensionTear(johnny);
		helper.onEachTick(() -> Stands.tick(johnny));
		helper.runAfterDelay(24, () -> {
			helper.assertTrue(zb.getHealth() < 100f && zb.distanceTo(johnny) < 2.6, "dragged over and hurt, now " + zb.distanceTo(johnny) + " away");
			helper.assertTrue(helper.getLevel().noCollision(zb), "not into a block");
			zb.discard();
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 40)
	public void tuskAct4ClipsKeepHisLimbsOutOfHim(GameTestHelper helper) {
		helper.assertTrue(TuskClips.clearanceProblems().isEmpty(), "Act 4 clips: " + TuskClips.clearanceProblems());
		helper.succeed();
	}

	private static void allReady(ServerPlayer p) {
		var n = Stands.state(p).copy();
		n.abilityReadyAt.clear();
		n.stamina = 100f;
		p.setAttached(ModAttachments.STAND_STATE, n);
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 40)
	public void everyStandHasItsOwnGuidebookChapter(GameTestHelper helper) {
		for (StandType t : new StandType[] { StandType.STAR_PLATINUM, StandType.THE_WORLD, StandType.TUSK, StandType.MANDOM }) {
			var ch = com.projecthero.mod.hero.guide.HeroPackGuide.standChapter(t);
			helper.assertTrue(com.projecthero.mod.hero.guide.HeroPackGuide.titleKey(com.projecthero.mod.hero.guide.HeroPackGuide.standChapterIndex(t))
					.equals("projecthero.guide.stand." + t.id()) && ch.lines().size() > 10, "a chapter of its own: " + t.id());
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 40)
	public void tuskAwakeningPlaysOnceTheFirstTime(GameTestHelper helper) {
		ServerPlayer johnny = mock(helper, 3.5, 2.0, 1.5);
		helper.assertTrue(Stands.grant(johnny, StandType.TUSK) && johnny.getAttachedOrElse(ModAttachments.TUSK_AWAKENING, 0) == 1, "the first Tusk: the scene is waiting");
		johnny.setOnGround(true);
		Stands.tick(johnny);
		helper.assertTrue(Tusk.awakenAge(johnny, 0f) >= 0f && Tusk.rooted(johnny) && !Stands.summoned(johnny), "it plays, he is held, Tusk is not out yet");
		johnny.setShiftKeyDown(true);
		for (int i = 0; i < 25; i++) {
			Tusk.tickAwakening(johnny, johnny.level().getGameTime());
		}
		helper.assertTrue(Tusk.awakenAge(johnny, 0f) < 0f && Stands.summoned(johnny), "holding Shift skips it, and Tusk is out");
		Stands.revoke(johnny);
		helper.assertTrue(Stands.grant(johnny, StandType.TUSK) && johnny.getAttachedOrElse(ModAttachments.TUSK_AWAKENING, 0) == 2, "never again");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 40)
	public void tuskEvolvesOnItsOwnAndNeverGoesBack(GameTestHelper helper) {
		ServerPlayer johnny = user(helper, StandType.TUSK, 3.5, 2.0, 1.5);
		helper.assertTrue(Stands.state(johnny).tuskAct == 1 && Stands.state(johnny).nails == Tusk.NAILS, "starts at Act 1 with 10 nails");
		float st = Stands.stamina(johnny);
		TuskMoves.wormholeNails(johnny);
		helper.assertTrue(Stands.stamina(johnny) == st, "Act 1 has no Z move (nothing spent)");
		Tusk.gainXp(johnny, 299);
		helper.assertTrue(Stands.state(johnny).tuskAct == 1, "299 XP is still Act 1");
		Tusk.gainXp(johnny, 1);
		helper.assertTrue(Stands.state(johnny).tuskAct == 2 && Tusk.rooted(johnny), "300 XP evolves to Act 2 by itself, with the scene");
		int nails = Stands.state(johnny).nails;
		Tusk.handle(johnny, com.projecthero.mod.hero.AbilitySlot.SLOT_1, true, false);
		helper.assertTrue(Stands.state(johnny).nails == nails, "no moves during the scene");
		sceneOver(johnny);
		TuskMoves.nailShot(johnny);
		helper.assertTrue(Stands.state(johnny).nails == nails - 1 && Stands.state(johnny).tuskAct == 2, "a Nail Shot stays in Act 2");
		Tusk.gainXp(johnny, 700);
		helper.assertTrue(Stands.state(johnny).tuskAct == 3, "1,000 XP: Act 3");
		sceneOver(johnny);
		Stands.tick(johnny);
		helper.assertTrue(Tusk.crawls(johnny), "Act 3 still crawls");
		Tusk.gainXp(johnny, 1500);
		helper.assertTrue(Stands.state(johnny).tuskAct == 4, "2,500 XP: Act 4");
		sceneOver(johnny);
		Stands.tick(johnny);
		helper.assertFalse(Tusk.crawls(johnny), "Act 4 walks");
		Stands.setStamina(johnny, com.projecthero.mod.stand.StandConfig.STAMINA_MAX);
		st = Stands.stamina(johnny);
		var horse = EntityType.HORSE.create(helper.getLevel()); // (v0.18.3: the ultimate needs a horse)
		horse.moveTo(johnny.getX(), johnny.getY(), johnny.getZ(), 0f, 0f);
		helper.getLevel().addFreshEntity(horse);
		johnny.startRiding(horse, true);
		com.projecthero.mod.stand.TuskFinale.fire(johnny);
		helper.assertTrue(Stands.stamina(johnny) < st, "Infinite Rotation works in the saddle");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 40)
	public void tuskActCommandGoesUpAndDown(GameTestHelper helper) {
		ServerPlayer johnny = user(helper, StandType.TUSK, 3.5, 2.0, 1.5);
		var commands = helper.getLevel().getServer().getCommands();
		var op = johnny.createCommandSourceStack().withPermission(2).withSuppressedOutput();
		commands.performPrefixedCommand(op, "projecthero power tune stand act 4");
		helper.assertTrue(Stands.state(johnny).tuskAct == 4 && Stands.state(johnny).tuskXp == 2500, "up to Act 4, XP to match");
		sceneOver(johnny);
		Stands.tick(johnny);
		helper.assertFalse(Tusk.crawls(johnny), "standing in Act 4");
		commands.performPrefixedCommand(op.withPermission(0), "projecthero power tune stand act 1");
		helper.assertTrue(Stands.state(johnny).tuskAct == 4, "players without permission can't");
		commands.performPrefixedCommand(op, "projecthero power tune stand act 2");
		helper.assertTrue(Stands.state(johnny).tuskAct == 2 && Stands.state(johnny).tuskXp == 300, "down to Act 2, XP to match");
		Stands.tick(johnny);
		helper.assertTrue(Tusk.crawls(johnny), "back in the crawl");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 40)
	public void tuskLyingBodyIsHitAlongItsLengthAndStillFitsAGap(GameTestHelper helper) {
		ServerPlayer johnny = user(helper, StandType.TUSK, 3.5, 2.0, 3.5);
		// a tunnel one block wide and one high, around the whole body (he faces +z)
		for (int z = 2; z <= 4; z++) {
			helper.setBlock(new BlockPos(3, 1, z), Blocks.STONE);
			helper.setBlock(new BlockPos(2, 2, z), Blocks.STONE);
			helper.setBlock(new BlockPos(4, 2, z), Blocks.STONE);
			helper.setBlock(new BlockPos(3, 3, z), Blocks.STONE);
		}
		Stands.tick(johnny);
		crawlPose(johnny);
		johnny.yBodyRot = 0f;
		AABB box = johnny.getBoundingBox();
		helper.assertTrue(box.getXsize() < 0.7 && box.getYsize() < 0.7 && box.getZsize() < 0.7, "the small box still meets the blocks: " + box);
		helper.assertTrue(helper.getLevel().noCollision(johnny, box), "he fits the one-block gap");
		Vec3 feet = johnny.position().add(0, 0.2, -0.8);
		helper.assertFalse(new AABB(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ).contains(feet), "the feet are outside the small box");
		helper.assertTrue(box.contains(feet) && box.clip(feet.add(0, 2, 0), feet.add(0, -0.1, 0)).isPresent(), "an arrow into the legs hits");
		helper.assertTrue(helper.getLevel().getEntitiesOfClass(ServerPlayer.class, AABB.ofSize(feet, 0.1, 0.1, 0.1), e -> e == johnny).size() == 1,
				"an area hit on the legs finds him, once");
		Vec3 past = johnny.position().add(0, 0.2, -1.3);
		helper.assertTrue(!box.contains(past) && box.clip(past.add(0, 2, 0), past.add(0, -0.1, 0)).isEmpty(), "behind the feet misses");
		Vec3 beside = johnny.position().add(0.6, 0.2, -0.8);
		helper.assertFalse(box.contains(beside), "beside the legs misses");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 40)
	public void herbalTeaGivesNothingUntilTheCupIsEmpty(GameTestHelper helper) {
		ServerPlayer johnny = user(helper, StandType.TUSK, 3.5, 2.0, 3.5);
		TuskMoves.volley(johnny);
		int left = Stands.state(johnny).nails;
		helper.assertTrue(left == Tusk.NAILS - TuskMoves.VOLLEY_MAX, "the volley used five nails");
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
			TuskMoves.nailShot(johnny);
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

	/**
	 * v0.18.2 (user: "my brother shot me and it crashed my world"): the block hook ran on a second thread (the client world's packet
	 * updates, beside the integrated server) and peeked a stack the other thread had emptied. Another thread's block change, while a
	 * rewind is recording and the server is mid-change, must neither throw nor take the server's half of the change.
	 */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 60, batch = "stands_v0182_rewind")
	public void rewindBlockHookIsSafeOnAnotherThread(GameTestHelper helper) {
		ServerPlayer ringo = user(helper, StandType.MANDOM, 1.5, 2.0, 1.5);
		Mandom.tickHistory(ringo, helper.getLevel().getGameTime()); // a checkpoint is recording
		var level = helper.getLevel();
		BlockPos chest = helper.absolutePos(new BlockPos(4, 2, 4));
		BlockPos other = helper.absolutePos(new BlockPos(5, 2, 4));
		com.projecthero.mod.rewind.WorldRewind.beforeBlockChange(level, chest); // the server is halfway through a change
		Throwable[] thrown = new Throwable[1];
		Thread t = new Thread(() -> {
			try {
				for (int i = 0; i < 200; i++) {
					com.projecthero.mod.rewind.WorldRewind.onBlockChanged(level, other, Blocks.AIR.defaultBlockState(), Blocks.GLASS.defaultBlockState());
				}
			} catch (Throwable e) {
				thrown[0] = e;
			}
		});
		t.start();
		try {
			t.join(5000);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
		helper.assertTrue(thrown[0] == null, "no crash on the other thread: " + thrown[0]);
		// and the server's own half is still there for it: finishing the change works and records the old block
		com.projecthero.mod.rewind.WorldRewind.onBlockChanged(level, chest, Blocks.STONE.defaultBlockState(), Blocks.AIR.defaultBlockState());
		Stands.revoke(ringo);
		helper.succeed();
	}

	/** v0.18.2 (user: "mandom doesnt seem to affect other players"): a player near Ringo, not in his squad, goes back too. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80, batch = "stands_v0182_rewind")
	public void mandomRewindsOtherPlayersToo(GameTestHelper helper) {
		ServerPlayer ringo = user(helper, StandType.MANDOM, 1.5, 2.0, 1.5);
		ServerPlayer brother = mock(helper, 5.5, 2.0, 5.5);
		brother.setHealth(20f);
		Vec3 was = brother.position();
		Mandom.tickHistory(ringo, helper.getLevel().getGameTime());
		helper.runAfterDelay(Mandom.CHECKPOINT_EVERY + 2, () -> {
			brother.teleportTo(brother.serverLevel(), was.x - 3, was.y, was.z - 2, 0f, 0f);
			brother.setHealth(6f);
			helper.assertTrue(Mandom.rewind(ringo), "V rewinds");
			helper.assertTrue(brother.position().distanceTo(was) < 0.2, "the other player is back where he stood: " + brother.position() + " vs " + was);
			helper.assertTrue(brother.getHealth() > 19f, "and his health is back: " + brother.getHealth());
			Stands.revoke(ringo);
			helper.succeed();
		});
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
			helper.assertTrue(Mandom.rewindVolume(3) == 1f && Mandom.rewindVolume(28) == 0.5f && Mandom.rewindVolume(60) == 0f, "bystanders hear it by distance");
			zb.discard();
			Stands.revoke(ringo); // drops its rolling history (the checkpoints)
			helper.succeed();
		});
	}
}
