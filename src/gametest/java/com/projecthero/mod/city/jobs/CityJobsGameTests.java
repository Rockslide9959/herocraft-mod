package com.projecthero.mod.city.jobs;

import java.util.List;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** v0.18.11 City v2 part 5: jobs for players, and the City's own trades. */
public class CityJobsGameTests implements FabricGameTest {
	/** A task that is done as soon as it is looked at. */
	private static final class Quick extends Task {
		boolean cleared;

		Quick(Shift s, BlockPos at) {
			super(s);
			place = at;
		}

		@Override
		boolean start(ServerLevel level, ServerPlayer player) {
			return true;
		}

		@Override
		State tick(ServerLevel level, ServerPlayer player) {
			return State.DONE;
		}

		@Override
		void clear(ServerLevel level) {
			cleared = true;
		}

		@Override
		Component text() {
			return Component.empty();
		}

		@Override
		void marks(ServerLevel level, List<JobPayloads.Mark> out) {
		}

		@Override
		int pay() {
			return 4;
		}

		@Override
		int reputation() {
			return 3;
		}
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void ranksComeWithFinishedTasks(GameTestHelper helper) {
		int[] at = {0, 4, 5, 14, 15, 34, 35, 69, 70, 5000};
		int[] want = {0, 0, 1, 1, 2, 2, 3, 3, 4, 4};
		for (int i = 0; i < at.length; i++) {
			helper.assertTrue(CityJob.rank(at[i]) == want[i], at[i] + " tasks give rank " + CityJob.rank(at[i]));
		}
		for (CityJob j : CityJob.values()) {
			List<JobItems.Gear> gear = JobItems.gear(helper.getLevel().registryAccess(), j);
			helper.assertTrue(gear.size() == 4, j + " has " + gear.size() + " pieces of gear");
			for (int i = 0; i < 4; i++) {
				helper.assertTrue(gear.get(i).rank() == i + 1 && !gear.get(i).stack().isEmpty() && !gear.get(i).stack().is(Items.AIR), j + " gear " + i + " is " + gear.get(i));
			}
		}
		helper.succeed();
	}

	/** The pay, the promotion with its present, and the task's things cleared away. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void aFinishedTaskIsPaidAndPromotes(GameTestHelper helper) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.getInventory().clearContent();
		p.setInvulnerable(true); // (the tests next door throw things about)
		CityJobs.setTasks(p, CityJob.BUILDER, 4);
		helper.assertTrue(CityJobs.begin(p, CityJob.BUILDER, 987654321L), "no shift");
		helper.assertTrue(p.getInventory().countItem(JobItems.BUILDERS_TROWEL) == 1, "no trowel on the first day");
		helper.assertFalse(CityJobs.begin(p, CityJob.COURIER, 987654321L), "two shifts at once");
		Shift s = CityJobs.shift(p);
		Quick q = new Quick(s, p.blockPosition());
		s.task = q;
		helper.succeedWhen(() -> {
			helper.assertTrue(q.cleared, "not done yet");
			helper.assertTrue(CityJobs.tasks(p, CityJob.BUILDER) == 5 && CityJobs.rank(p, CityJob.BUILDER) == 1, "tasks " + CityJobs.tasks(p, CityJob.BUILDER));
			helper.assertTrue(p.getInventory().countItem(Items.EMERALD) >= 4, "paid " + p.getInventory().countItem(Items.EMERALD));
			helper.assertTrue(p.getInventory().countItem(Items.LEATHER_HELMET) == 1, "no hard hat for the new rank");
			CityJobs.end(p, "stopped");
			helper.assertTrue(CityJobs.shift(p) == null, "still at work");
			p.discard();
		});
	}

	/** Somebody hurt lies still and can't be harmed until they are let go. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void patientsLieStillAndSafe(GameTestHelper helper) {
		Villager v = helper.spawn(EntityType.VILLAGER, new BlockPos(3, 2, 3));
		CityJobs.hold(v);
		helper.assertTrue(v.getPose() == Pose.SLEEPING && CityJobs.held(v), "not lying down");
		float before = v.getHealth();
		v.hurt(helper.getLevel().damageSources().generic(), 5);
		helper.assertTrue(v.getHealth() == before, "hurt while waiting for help");
		CityJobs.letGo(v);
		helper.assertTrue(v.getPose() == Pose.STANDING && !CityJobs.held(v), "still down");
		v.hurt(helper.getLevel().damageSources().generic(), 5);
		helper.assertTrue(v.getHealth() < before, "safe for ever");
		helper.succeed();
	}

	/** The extinguisher's own work. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theExtinguisherDousesFire(GameTestHelper helper) {
		BlockPos at = helper.absolutePos(new BlockPos(3, 2, 3));
		helper.getLevel().setBlock(at.below(), Blocks.NETHERRACK.defaultBlockState(), 3);
		helper.getLevel().setBlock(at, Blocks.FIRE.defaultBlockState(), 3);
		JobToolItem.douse(helper.getLevel(), at);
		helper.assertTrue(helper.getLevel().getBlockState(at).isAir(), "still burning");
		helper.succeed();
	}

	/** Every one of the City's trades has something to offer at all five levels, a name, and goods for friends. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void cityTradesAreComplete(GameTestHelper helper) {
		helper.assertTrue(CityProfessions.all().size() == 14, "trades: " + CityProfessions.all().size());
		for (VillagerProfession p : CityProfessions.all()) {
			Villager v = helper.spawn(EntityType.VILLAGER, new BlockPos(3, 2, 3));
			for (int level = 1; level <= 5; level++) {
				var all = net.minecraft.world.entity.npc.VillagerTrades.TRADES.get(p).get(level);
				helper.assertTrue(all.length > 0, p + " has nothing at level " + level);
				for (var t : all) {
					var o = t.getOffer(v, v.getRandom());
					helper.assertTrue(o != null && !o.getResult().isEmpty() && o.getResult().getCount() <= o.getResult().getMaxStackSize(), p + " level " + level + ": " + o);
				}
			}
			v.setVillagerData(v.getVillagerData().setProfession(p));
			int own = v.getOffers().size();
			CityProfessions.stock(helper.getLevel(), v, 0);
			helper.assertTrue(v.getOffers().size() == own, p + " sells to strangers what is for friends");
			CityProfessions.stock(helper.getLevel(), v, 4);
			int friends = v.getOffers().size() - own;
			helper.assertTrue(friends >= 2, p + " has only " + friends + " things for friends");
			v.getOffers().get(own).increaseUses();
			CityProfessions.closed(v);
			helper.assertTrue(v.getOffers().size() == own, p + " still shows them");
			CityProfessions.stock(helper.getLevel(), v, 4);
			helper.assertTrue(v.getOffers().get(own).getUses() == 1, p + " forgot what was sold today");
			CityProfessions.closed(v);
			v.discard();
		}
		helper.succeed();
	}

	/** Dropped into a world without a City, the board says so and nothing starts. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void noCityNoShift(GameTestHelper helper) {
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		BlockState s = com.projecthero.mod.city.CityBlocks.JOB_BOARD.defaultBlockState();
		helper.assertTrue(s != null, "no board");
		CityJobs.open(p, helper.absolutePos(new BlockPos(3, 2, 3)));
		helper.assertTrue(CityJobs.shift(p) == null, "a shift without a City");
		p.discard();
		helper.succeed();
	}
}
