package com.projecthero.mod.gametest;

import java.util.List;

import com.projecthero.mod.spin.Spin;
import com.projecthero.mod.spin.SpinAbilityManager;
import com.projecthero.mod.spin.SpinConfig;
import com.projecthero.mod.spin.SpinItems;
import com.projecthero.mod.spin.SpinMoves;
import com.projecthero.mod.spin.SpinValkyrie;
import com.projecthero.mod.spin.quest.QuestConfig;
import com.projecthero.mod.spin.quest.QuestHorses;
import com.projecthero.mod.spin.quest.QuestItems;
import com.projecthero.mod.spin.quest.RaceCourse;
import com.projecthero.mod.spin.quest.SpinQuest;
import com.projecthero.mod.spin.quest.SpinRace;
import com.projecthero.mod.spin.quest.TicketTrade;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2, the Steel Ball Run ({@code spin/quest}): the ticket trade, what counts for each quest, the practice ball's timing, the fair race,
 * the prize bound to its winner, and the quest horse in Valkyrie's place.
 */
public class SpinQuestGameTests implements FabricGameTest {
	private static ServerPlayer mock(GameTestHelper helper) {
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				helper.setBlock(x, 1, z, Blocks.SANDSTONE);
			}
		}
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = helper.absoluteVec(new Vec3(1.5, 2.0, 1.5));
		p.moveTo(at.x, at.y, at.z, 0f, 0f);
		return p;
	}

	private static Horse ride(GameTestHelper helper, ServerPlayer p) {
		Horse h = helper.spawn(EntityType.HORSE, new Vec3(1.5, 2.0, 1.5));
		h.setTamed(true);
		h.setOwnerUUID(p.getUUID());
		h.equipSaddle(new ItemStack(Items.SADDLE), null);
		helper.assertTrue(p.startRiding(h, true), "he gets on");
		return h;
	}

	private static void step(GameTestHelper helper, ServerPlayer p, Horse h, double x, double y, double z) {
		Vec3 at = helper.absoluteVec(new Vec3(x, y, z));
		h.setPos(at.x, at.y, at.z);
		SpinQuest.tick(p);
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void desertLeatherworkersSellOneTicket(GameTestHelper helper) {
		Villager v = helper.spawnWithNoFreeWill(EntityType.VILLAGER, new Vec3(3, 2, 3));
		v.setVillagerData(v.getVillagerData().setType(VillagerType.PLAINS).setProfession(VillagerProfession.LEATHERWORKER));
		helper.assertFalse(TicketTrade.ensure(v), "not in a plains village");
		v.setVillagerData(v.getVillagerData().setType(VillagerType.DESERT));
		helper.assertTrue(TicketTrade.ensure(v) && TicketTrade.ensure(v), "a desert leatherworker sells it");
		List<MerchantOffer> tickets = v.getOffers().stream().filter(o -> o.getResult().is(QuestItems.ENTRY_TICKET)).toList();
		helper.assertTrue(tickets.size() == 1, "once, got " + tickets.size());
		helper.assertTrue(tickets.get(0).getCostA().is(Items.EMERALD) && tickets.get(0).getCostA().getCount() == 32, "for 32 emeralds");
		v.setVillagerData(v.getVillagerData().setProfession(VillagerProfession.FARMER));
		helper.assertFalse(TicketTrade.ensure(v), "not a farmer");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void ridesFencesAndSaddleKillsCount(GameTestHelper helper) {
		ServerPlayer p = mock(helper);
		Horse h = ride(helper, p);
		SpinQuest.tick(p);
		helper.assertTrue(SpinQuest.stage(p) == QuestConfig.NOT_STARTED, "nothing counts without a ticket");
		SpinQuest.begin(p);
		h.setOwnerUUID(java.util.UUID.randomUUID());
		SpinQuest.tick(p);
		helper.assertTrue(SpinQuest.stage(p) == QuestConfig.HORSE, "someone else's horse doesn't count");
		h.setOwnerUUID(p.getUUID());
		SpinQuest.tick(p);
		helper.assertTrue(SpinQuest.stage(p) == QuestConfig.RIDE, "his own saddled horse: quest 1 done");
		SpinQuest.begin(p);
		helper.assertTrue(SpinQuest.stage(p) == QuestConfig.RIDE, "a second ticket changes nothing");

		step(helper, p, h, 1.5, 2, 1.5);
		step(helper, p, h, 5.5, 2, 1.5);
		double ridden = SpinQuest.peek(p).distance;
		helper.assertTrue(Math.abs(ridden - 4) < 0.1 && SpinQuest.peek(p).biomes.size() == 1, "4 blocks in one biome, got " + ridden);
		step(helper, p, h, 5.5, 30, 1.5);
		step(helper, p, h, 1.5, 2, 1.5);
		helper.assertTrue(SpinQuest.peek(p).distance == ridden, "a teleport isn't riding");

		SpinQuest.setStage(p, QuestConfig.FENCES);
		helper.setBlock(3, 2, 3, Blocks.OAK_FENCE);
		for (int i = 0; i < 2; i++) {
			step(helper, p, h, 1.2, 2, 3.5);
			step(helper, p, h, 2.5, 3.7, 3.5);
			step(helper, p, h, 3.9, 3.7, 3.5);
			step(helper, p, h, 6.0, 2, 3.5);
			helper.assertTrue(SpinQuest.peek(p).fences == 1, "one fence, the same one again doesn't count: " + SpinQuest.peek(p).fences);
		}

		SpinQuest.setStage(p, QuestConfig.FENCES);
		step(helper, p, h, 1.2, 2, 3.5);
		step(helper, p, h, 2.4, 3.2, 3.5);
		step(helper, p, h, 3.5, 3.5, 3.5);
		step(helper, p, h, 6.0, 2, 3.5);
		helper.assertTrue(SpinQuest.peek(p).fences == 1, "hooves on the top rail still make it one jump");

		SpinQuest.setStage(p, QuestConfig.SADDLE_FIGHT);
		Zombie a = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(5, 2, 5));
		a.hurt(p.damageSources().playerAttack(p), 1000f);
		helper.assertTrue(SpinQuest.peek(p).kills == 1, "a kill from the saddle counts");
		p.stopRiding();
		Zombie b = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(5, 2, 5));
		b.hurt(p.damageSources().playerAttack(p), 1000f);
		helper.assertTrue(SpinQuest.peek(p).kills == 1, "one on foot doesn't");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void practiceBallUsesTheRealTiming(GameTestHelper helper) {
		ServerPlayer p = mock(helper);
		SpinQuest.setStage(p, QuestConfig.RECTANGLE);
		SpinQuest.lendBall(p);
		SpinQuest.lendBall(p);
		helper.assertTrue(p.getInventory().countItem(QuestItems.PRACTICE_BALL) == 1, "one ball on loan");
		int target = Spin.chargeTicksFor(p);
		helper.assertFalse(SpinQuest.practice(p, target - SpinConfig.PERFECT_WINDOW - 2), "too early");
		helper.assertFalse(SpinQuest.practice(p, target + SpinConfig.PERFECT_WINDOW + 2), "too late");
		for (int i = 0; i < QuestConfig.PERFECTS_GOAL; i++) {
			helper.assertTrue(SpinQuest.practice(p, target), "on the frame");
		}
		helper.assertTrue(SpinQuest.stage(p) == QuestConfig.RACE, "five Perfect Spins: on to the race");
		helper.assertTrue(p.getInventory().countItem(QuestItems.PRACTICE_BALL) == 0, "Gyro takes the ball back");
		helper.assertFalse(Spin.hasPower(p), "the lesson gives no power");
		helper.succeed();
	}

	/** The whole race on a tiny course: keys off, no boosts, the bound prize, and the horse answering the whistle. */
	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 400)
	public void winningGivesBoundBallsAndTheHorse(GameTestHelper helper) {
		ServerPlayer p = mock(helper);
		Horse h = ride(helper, p);
		h.setBodyArmorItem(new ItemStack(Items.GOLDEN_HORSE_ARMOR));
		SpinQuest.setStage(p, QuestConfig.RACE);
		Vec3 at = h.position();
		SpinRace.setUp(p, List.of(at, at.add(0, 0, 1), at.add(0, 0, 2)));
		helper.assertFalse(SpinRace.racing(p), "powers work until the countdown");
		boolean[] blocked = new boolean[1];
		helper.onEachTick(() -> blocked[0] |= SpinRace.blocksKeys(p));
		helper.succeedWhen(() -> {
			helper.assertTrue(SpinQuest.stage(p) == QuestConfig.DONE, "he wins");
			helper.assertTrue(blocked[0] && !SpinRace.blocksKeys(p), "keys were off in the race and are back on");
			int slot = p.getInventory().findSlotMatchingItem(p.getInventory().items.stream().filter(s -> s.is(SpinItems.ZEPPELI_STEEL_BALLS))
					.findFirst().orElse(ItemStack.EMPTY));
			helper.assertTrue(slot >= 0, "the Zeppeli Steel Balls are his");
			ItemStack balls = p.getInventory().getItem(slot);
			ServerPlayer other = helper.makeMockServerPlayerInLevel();
			helper.assertTrue(QuestItems.someoneElses(balls, other) && !QuestItems.someoneElses(balls, p), "only he can use them");
			helper.assertFalse(QuestItems.someoneElses(new ItemStack(SpinItems.ZEPPELI_STEEL_BALLS), other), "old balls work for anyone");
			helper.assertTrue(!Spin.hasPower(p) && QuestHorses.isHis(p, h), "no power yet, and the horse is bound to him");
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void boostsAreLevelledOutInTheRace(GameTestHelper helper) {
		Horse h = helper.spawn(EntityType.HORSE, new Vec3(3, 2, 3));
		var speed = h.getAttribute(Attributes.MOVEMENT_SPEED);
		double base = speed.getBaseValue();
		speed.addTransientModifier(new AttributeModifier(com.projecthero.mod.ProjectHeroMod.id("test_boost"), 1.5,
				AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		SpinRace.levelSpeed(h, false);
		helper.assertTrue(Math.abs(speed.getValue() - base) < 1.0e-3, "boosted, it still runs at its own speed");
		SpinRace.levelSpeed(h, true);
		helper.assertTrue(speed.getValue() < 1.0e-6, "held at the line");
		SpinRace.levelSpeed(h, false);
		helper.assertTrue(Math.abs(speed.getValue() - base) < 1.0e-3, "and let go");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 200)
	public void theWhistleBringsTheQuestHorseWithItsGear(GameTestHelper helper) {
		ServerPlayer p = mock(helper);
		Horse h = ride(helper, p);
		p.stopRiding();
		h.setBodyArmorItem(new ItemStack(Items.DIAMOND_HORSE_ARMOR));
		QuestHorses.bind(p, h);
		helper.assertTrue(Spin.grant(p), "the grant works");
		helper.assertTrue(SpinMoves.use(p, SpinAbilityManager.VALKYRIE) && SpinValkyrie.find(p) == h, "Shift+X calls his own horse, not Valkyrie");
		helper.assertTrue(h.getBodyArmorItem().getComponentsPatch().isEmpty(), "its diamond armour is his own: never locked on");
		h.setBodyArmorItem(new ItemStack(Items.GOLDEN_HORSE_ARMOR));
		h.kill();
		helper.runAfterDelay(30, () -> {
			helper.assertTrue(helper.getLevel().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(8),
					i -> i.getItem().is(Items.GOLDEN_HORSE_ARMOR) || i.getItem().is(Items.SADDLE)).isEmpty(), "its gear doesn't drop");
			AbstractHorse again = QuestHorses.restore(p, helper.getLevel(), p.position());
			helper.assertTrue(again != null && again.isSaddled() && again.getBodyArmorItem().is(Items.GOLDEN_HORSE_ARMOR), "it comes back with its gear");
			helper.assertTrue(SpinValkyrie.find(p) == again && again.getHealth() > 1, "alive, and the one he whistles for");
			helper.succeed();
		});
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void theCourseIsFlatDesertAndSixHundredBlocks(GameTestHelper helper) {
		List<Vec3> gates = RaceCourse.plan((x, z) -> x > 40 ? Integer.MIN_VALUE : 70 + Math.floorMod(x / 32, 2), 0, 0);
		helper.assertTrue(gates != null && gates.size() == QuestConfig.RACE_LEGS + 1, "a start and eight gates");
		for (int i = 1; i < gates.size(); i++) {
			double leg = gates.get(i).subtract(gates.get(i - 1)).horizontalDistance();
			helper.assertTrue(Math.abs(leg - 75) < 0.1 && gates.get(i).x < 48, "75 blocks, and never out of the desert");
		}
		List<Vec3> round = RaceCourse.plan(new RaceCourse.Ground() {
			@Override
			public int height(int x, int z) {
				return 70;
			}

			@Override
			public boolean built(int x, int z) {
				return x > 60; // a village all along the east
			}
		}, 0, 0);
		helper.assertTrue(round != null && round.stream().allMatch(g -> g.x < 80), "the course goes round buildings");
		helper.assertTrue(RaceCourse.plan((x, z) -> Integer.MIN_VALUE, 0, 0) == null, "no desert, no course");
		helper.assertTrue(RaceCourse.plan((x, z) -> Math.floorMod(x + z, 16) < 8 ? 60 : 90, 0, 0) == null, "no course over cliffs");
		helper.succeed();
	}

	@GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
	public void steelBallsAreInNoLoot(GameTestHelper helper) {
		Vec3 at = helper.absoluteVec(new Vec3(1, 2, 1));
		for (ResourceKey<LootTable> key : List.of(BuiltInLootTables.DESERT_PYRAMID, BuiltInLootTables.TRAIL_RUINS_ARCHAEOLOGY_RARE)) {
			LootTable table = helper.getLevel().getServer().reloadableRegistries().getLootTable(key);
			LootParams params = new LootParams.Builder(helper.getLevel()).withParameter(LootContextParams.ORIGIN, at).create(LootContextParamSets.CHEST);
			for (int i = 0; i < 300; i++) {
				helper.assertTrue(table.getRandomItems(params).stream().noneMatch(s -> s.is(SpinItems.ZEPPELI_STEEL_BALLS)), "no Steel Balls in " + key.location());
			}
		}
		helper.succeed();
	}
}
