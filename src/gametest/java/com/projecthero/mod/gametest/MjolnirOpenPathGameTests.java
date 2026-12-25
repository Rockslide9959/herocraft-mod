package com.projecthero.mod.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.entity.MjolnirEntity;
import com.projecthero.mod.hammer.FarReturn;
import com.projecthero.mod.hammer.MjolnirRecall;
import com.projecthero.mod.hammer.MjolnirRegistry;
import com.projecthero.mod.hammer.ThorWeapon;
import com.projecthero.mod.ironman.suit.flight.SoloFlight;
import com.projecthero.mod.item.ModDataComponents;
import com.projecthero.mod.item.ModItems;
import com.projecthero.mod.power.ThorPowers;
import com.projecthero.mod.stormbreaker.StormbreakerEntity;
import com.projecthero.mod.worthiness.Worthiness;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.Vec3;

/** v0.18.11: Mjolnir and Stormbreaker come home along an open way, never through a block; with no way in they wait and are never lost. */
public class MjolnirOpenPathGameTests implements FabricGameTest {
	private static ServerPlayer thor(GameTestHelper h, Vec3 at) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 a = h.absoluteVec(at);
		p.moveTo(a.x, a.y, a.z, 0f, 0f);
		Worthiness.setScore(p, Worthiness.TEST_WORTHY_SCORE);
		ItemStack m = new ItemStack(ModItems.MJOLNIR);
		p.setItemInHand(InteractionHand.MAIN_HAND, m);
		ThorPowers.toggleBinding(p, m);
		return p;
	}

	private static UUID id(ServerPlayer p) {
		return p.getAttachedOrElse(ModAttachments.BOUND_HAMMER_ID, null);
	}

	/** His hammer lies at {@code at}, out of his hand. */
	private static MjolnirEntity lay(GameTestHelper h, ServerPlayer p, Vec3 at) {
		MjolnirEntity e = MjolnirEntity.createResting(h.getLevel(), null, p.getMainHandItem().copy(), h.absoluteVec(at), Vec3.ZERO);
		p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		h.getLevel().addFreshEntity(e);
		return e;
	}

	/** Every copy of it: in the world, in the air far off, and in {@code players}' packs. */
	private static int copies(GameTestHelper h, UUID id, ServerPlayer... players) {
		List<Entity> out = new ArrayList<>();
		h.getLevel().getEntities(EntityTypeTest.forClass(Entity.class), e -> !e.isRemoved()
				&& (e instanceof MjolnirEntity m && id.equals(m.getItem().get(ModDataComponents.HAMMER_ID))
						|| e instanceof StormbreakerEntity s && id.equals(s.getItem().get(ModDataComponents.HAMMER_ID))), out);
		int n = out.size() + (FarReturn.of(id) != null ? 1 : 0);
		for (ServerPlayer p : players) {
			for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
				if (id.equals(p.getInventory().getItem(i).get(ModDataComponents.HAMMER_ID))) {
					n++;
				}
			}
		}
		return n;
	}

	private static void wall(GameTestHelper h) { // across the middle, floor to top, open at one end
		for (int y = 1; y <= 7; y++) {
			for (int z = 0; z <= 6; z++) {
				h.setBlock(new BlockPos(4, y, z), Blocks.STONE);
			}
		}
	}

	/** A closed stone room with 1 x 2 x 1 of air at (2, 2..3, 2). */
	private static void room(GameTestHelper h) {
		for (int x = 1; x <= 3; x++) {
			for (int y = 1; y <= 4; y++) {
				for (int z = 1; z <= 3; z++) {
					if (!(x == 2 && z == 2 && (y == 2 || y == 3))) {
						h.setBlock(new BlockPos(x, y, z), Blocks.STONE);
					}
				}
			}
		}
	}

	/** The test server doesn't wait between ticks, but land and searches come from other threads in real time: give them some. */
	private static void realTime(GameTestHelper h) {
		h.onEachTick(() -> {
			try {
				Thread.sleep(10);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		});
	}

	/** While it flies, its body is never in a block. */
	private static void neverInside(GameTestHelper h, MjolnirEntity e) {
		h.onEachTick(() -> {
			if (!e.isRemoved() && e.getState() == MjolnirEntity.State.RETURNING && e.homeFlight().flight() != null) {
				h.assertTrue(SoloFlight.fits(h.getLevel(), e.position()), "the hammer is inside a block at " + h.relativeVec(e.position()));
			}
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "open_path_clear", timeoutTicks = 60)
	public void aClearLineIsStraightWithoutASearch(GameTestHelper h) {
		ServerPlayer p = thor(h, new Vec3(1.5, 2, 1.5));
		MjolnirEntity e = lay(h, p, new Vec3(6.5, 2, 6.5));
		neverInside(h, e);
		h.runAfterDelay(3, () -> {
			h.assertTrue(MjolnirRecall.call(p), "it answers");
			h.runAfterDelay(1, () -> h.assertTrue(e.isRemoved() || e.homeFlight().direct(), "straight at him from the first tick"));
			h.runAfterDelay(12, () -> {
				h.assertTrue(p.getMainHandItem().is(ModItems.MJOLNIR), "7 blocks take no more than 12 ticks");
				h.assertTrue(copies(h, id(p), p) == 1, "one hammer");
				h.succeed();
			});
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "open_path_corner", timeoutTicks = 200)
	public void itGoesRoundAWall(GameTestHelper h) {
		wall(h);
		realTime(h);
		ServerPlayer p = thor(h, new Vec3(1.5, 2, 1.5));
		MjolnirEntity e = lay(h, p, new Vec3(6.5, 2, 1.5));
		neverInside(h, e);
		h.runAfterDelay(3, () -> MjolnirRecall.call(p));
		h.succeedWhen(() -> {
			h.assertTrue(p.getMainHandItem().is(ModItems.MJOLNIR), "back in his hand: " + e.homeFlight().flight());
			h.assertTrue(copies(h, id(p), p) == 1, "one hammer");
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "open_path_axe", timeoutTicks = 200)
	public void stormbreakerGoesRoundAWallToo(GameTestHelper h) {
		wall(h);
		realTime(h);
		ServerPlayer p = thor(h, new Vec3(1.5, 2, 1.5));
		p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		StormbreakerEntity e = StormbreakerEntity.createReturning(h.getLevel(), p, new ItemStack(ModItems.STORMBREAKER), h.absoluteVec(new Vec3(6.5, 2.5, 1.5)));
		h.getLevel().addFreshEntity(e);
		h.onEachTick(() -> h.assertTrue(e.isRemoved() || e.homeFlight().flight() == null || SoloFlight.fits(h.getLevel(), e.position()),
				"the axe is inside a block at " + h.relativeVec(e.position())));
		h.succeedWhen(() -> h.assertTrue(p.getMainHandItem().is(ModItems.STORMBREAKER), "back in his hand"));
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "open_path_closed", timeoutTicks = 300)
	public void aClosedRoomKeepsItOutAndCallingAgainLeavesItThere(GameTestHelper h) {
		room(h);
		realTime(h);
		ServerPlayer p = thor(h, new Vec3(2.5, 2, 2.5));
		MjolnirEntity e = lay(h, p, new Vec3(6.5, 2, 6.5));
		neverInside(h, e);
		h.runAfterDelay(3, () -> MjolnirRecall.call(p));
		boolean[] left = new boolean[1];
		h.onEachTick(() -> {
			if (!left[0] && e.waitingOutside()) {
				left[0] = true;
				h.assertTrue(copies(h, id(p), p) == 1, "one hammer, outside");
				h.assertTrue(MjolnirRecall.call(p) && e.getState() == MjolnirEntity.State.RESTING, "called again it lies where it is");
				var r = MjolnirRegistry.get(h.getLevel()).record(id(p)).orElseThrow();
				h.assertTrue(r.isOwnedBy(p.getUUID()) && r.entityId().filter(e.getUUID()::equals).isPresent(), "still his, and known");
				h.assertTrue(MjolnirRecall.call(p) && e.getState() == MjolnirEntity.State.RETURNING, "and answers the next call");
				h.succeed();
			}
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "open_path_opens", timeoutTicks = 400)
	public void itComesInAsSoonAsAWayOpens(GameTestHelper h) {
		room(h);
		realTime(h);
		ServerPlayer p = thor(h, new Vec3(2.5, 2, 2.5));
		MjolnirEntity e = lay(h, p, new Vec3(6.5, 2, 6.5));
		neverInside(h, e);
		h.runAfterDelay(3, () -> MjolnirRecall.call(p));
		boolean[] open = new boolean[1];
		h.onEachTick(() -> {
			if (!open[0] && e.waitingOutside()) {
				open[0] = true;
				h.setBlock(new BlockPos(2, 3, 3), Blocks.AIR);
			}
		});
		h.succeedWhen(() -> h.assertTrue(open[0] && p.getMainHandItem().is(ModItems.MJOLNIR) && copies(h, id(p), p) == 1, "in through the hole"));
	}

	/** No open way, but one pane of the wall is glass: that one block goes and nothing else. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "open_path_soft", timeoutTicks = 400)
	public void shutInItBreaksTheOneSoftBlock(GameTestHelper h) {
		room(h);
		h.setBlock(new BlockPos(2, 3, 3), Blocks.GLASS);
		realTime(h);
		ServerPlayer p = thor(h, new Vec3(2.5, 2, 2.5));
		MjolnirEntity e = lay(h, p, new Vec3(6.5, 2, 6.5));
		neverInside(h, e);
		h.runAfterDelay(3, () -> MjolnirRecall.call(p));
		h.succeedWhen(() -> {
			h.assertTrue(p.getMainHandItem().is(ModItems.MJOLNIR) && copies(h, id(p), p) == 1, "in through the glass");
			h.assertBlockPresent(Blocks.AIR, new BlockPos(2, 3, 3));
			h.assertBlockPresent(Blocks.STONE, new BlockPos(2, 2, 3));
			h.assertBlockPresent(Blocks.STONE, new BlockPos(3, 3, 2));
		});
	}

	/** An open way always wins: a wall of leaves stays whole. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "open_path_leaves", timeoutTicks = 200)
	public void withAnOpenWayNothingIsBroken(GameTestHelper h) {
		for (int y = 1; y <= 7; y++) {
			for (int z = 0; z <= 6; z++) {
				h.setBlock(new BlockPos(4, y, z), Blocks.OAK_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true));
			}
		}
		realTime(h);
		ServerPlayer p = thor(h, new Vec3(1.5, 2, 1.5));
		MjolnirEntity e = lay(h, p, new Vec3(6.5, 2, 1.5));
		neverInside(h, e);
		h.runAfterDelay(3, () -> MjolnirRecall.call(p));
		h.succeedWhen(() -> {
			h.assertTrue(p.getMainHandItem().is(ModItems.MJOLNIR), "back in his hand");
			for (int y = 1; y <= 7; y++) {
				for (int z = 0; z <= 6; z++) {
					h.assertBlockPresent(Blocks.OAK_LEAVES, new BlockPos(4, y, z));
				}
			}
		});
	}

	/** Mob griefing off: glass counts as stone, it waits. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "open_path_no_griefing", timeoutTicks = 400)
	public void whereNothingMayBreakItWaits(GameTestHelper h) {
		room(h);
		h.setBlock(new BlockPos(2, 3, 3), Blocks.GLASS);
		realTime(h);
		var rule = h.getLevel().getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_MOBGRIEFING);
		boolean was = rule.get();
		ServerPlayer p = thor(h, new Vec3(2.5, 2, 2.5));
		MjolnirEntity e = lay(h, p, new Vec3(6.5, 2, 6.5));
		h.runAfterDelay(3, () -> {
			rule.set(false, h.getLevel().getServer());
			MjolnirRecall.call(p);
		});
		int[] waited = new int[1];
		h.onEachTick(() -> {
			if (e.waitingOutside() && ++waited[0] == 40) {
				rule.set(was, h.getLevel().getServer());
				h.assertBlockPresent(Blocks.GLASS, new BlockPos(2, 3, 3));
				h.succeed();
			}
		});
	}

	/** A shut wooden door is opened, and shut again behind it. */
	@GameTest(template = EMPTY_STRUCTURE, batch = "open_path_door", timeoutTicks = 500)
	public void aDoorIsOpenedAndShutAgain(GameTestHelper h) {
		room(h);
		var door = Blocks.OAK_DOOR.defaultBlockState().setValue(net.minecraft.world.level.block.DoorBlock.FACING, net.minecraft.core.Direction.SOUTH);
		h.setBlock(new BlockPos(2, 2, 3), door);
		h.setBlock(new BlockPos(2, 3, 3), door.setValue(net.minecraft.world.level.block.DoorBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
		realTime(h);
		ServerPlayer p = thor(h, new Vec3(2.5, 2, 2.5));
		MjolnirEntity e = lay(h, p, new Vec3(6.5, 2, 6.5));
		h.runAfterDelay(3, () -> MjolnirRecall.call(p));
		h.succeedWhen(() -> {
			h.assertTrue(p.getMainHandItem().is(ModItems.MJOLNIR) && copies(h, id(p), p) == 1, "in through the door");
			h.assertBlockProperty(new BlockPos(2, 2, 3), net.minecraft.world.level.block.DoorBlock.OPEN, false);
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "open_path_death", timeoutTicks = 300)
	public void deathOnTheWayLeavesItLying(GameTestHelper h) {
		room(h);
		realTime(h);
		ServerPlayer p = thor(h, new Vec3(2.5, 2, 2.5));
		UUID id = id(p);
		MjolnirEntity e = lay(h, p, new Vec3(6.5, 2, 6.5));
		h.runAfterDelay(3, () -> MjolnirRecall.call(p));
		h.runAfterDelay(30, () -> p.setHealth(0f));
		h.runAfterDelay(35, () -> {
			h.assertTrue(!e.isRemoved() && e.getState() == MjolnirEntity.State.RESTING, "it lies down");
			h.assertTrue(copies(h, id, p) == 1, "one hammer");
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "open_path_logout", timeoutTicks = 300)
	public void logOutOnTheWayLeavesItLying(GameTestHelper h) {
		room(h);
		realTime(h);
		ServerPlayer p = thor(h, new Vec3(2.5, 2, 2.5));
		UUID id = id(p);
		MjolnirEntity e = lay(h, p, new Vec3(6.5, 2, 6.5));
		h.runAfterDelay(3, () -> MjolnirRecall.call(p));
		h.runAfterDelay(30, () -> h.getLevel().getServer().getPlayerList().remove(p));
		h.runAfterDelay(35, () -> {
			h.assertTrue(!e.isRemoved() && e.getState() == MjolnirEntity.State.RESTING, "it lies down");
			h.assertTrue(copies(h, id) == 1 && MjolnirRegistry.get(h.getLevel()).record(id).isPresent(), "one hammer, on record");
			h.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "open_path_full", timeoutTicks = 200)
	public void aFullPackAfterAThrowLeavesItAtHisFeet(GameTestHelper h) {
		wall(h);
		realTime(h);
		ServerPlayer p = thor(h, new Vec3(1.5, 2, 1.5));
		UUID id = id(p);
		MjolnirEntity e = lay(h, p, new Vec3(6.5, 2, 1.5));
		for (int i = 0; i < 36; i++) {
			p.getInventory().setItem(i, new ItemStack(Items.COBBLESTONE, 64));
		}
		p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
		e.setOwner(p);
		e.beginReturn(); // as after a throw, not a call
		h.succeedWhen(() -> {
			h.assertTrue(e.getState() == MjolnirEntity.State.RESTING && e.distanceTo(p) < 2, "it came round the wall and lies at his feet");
			h.assertTrue(copies(h, id, p) == 1, "one hammer");
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "open_path_lent", timeoutTicks = 200)
	public void aLentHammerComesRoundTheWallToItsBorrower(GameTestHelper h) {
		wall(h);
		realTime(h);
		ServerPlayer p = thor(h, new Vec3(6.5, 2, 5.5));
		UUID id = id(p);
		MjolnirEntity e = lay(h, p, new Vec3(6.5, 2, 1.5));
		ServerPlayer cap = h.makeMockServerPlayerInLevel();
		cap.setGameMode(GameType.SURVIVAL);
		Vec3 a = h.absoluteVec(new Vec3(1.5, 2, 1.5));
		cap.moveTo(a.x, a.y, a.z, 0f, 0f);
		neverInside(h, e);
		h.runAfterDelay(3, () -> h.assertTrue(MjolnirRecall.summonLent(cap, ThorWeapon.MJOLNIR, id), "it answers him"));
		h.succeedWhen(() -> h.assertTrue(e.isRemoved() && copies(h, id, p) == 0 && copies(h, id, p, cap) == 1, "with the borrower, and only there"));
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "open_path_far", timeoutTicks = 900, skyAccess = true)
	public void fromUnloadedLandItReallyFliesHome(GameTestHelper h) {
		ServerPlayer p = thor(h, new Vec3(4.5, 2, 4.5));
		UUID id = id(p);
		ItemStack stack = p.getMainHandItem().copy();
		p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		BlockPos far = h.absolutePos(new BlockPos(0, 40, 0)).north(400);
		MjolnirRegistry.get(h.getLevel()).noteContainer(stack, h.getLevel(), far);
		h.assertTrue(MjolnirRecall.call(p), "it answers");
		h.assertTrue(FarReturn.of(id) != null && copies(h, id, p) == 1, "on its way from where it was, one of it");
		realTime(h);
		h.succeedWhen(() -> h.assertTrue(p.getMainHandItem().is(ModItems.MJOLNIR) && copies(h, id, p) == 1, "home; " + where(h, id)));
	}

	/** Where it is and what it is doing, for a failure's message. */
	private static String where(GameTestHelper h, UUID id) {
		if (FarReturn.of(id) != null) {
			return FarReturn.of(id).report();
		}
		List<MjolnirEntity> out = new ArrayList<>();
		h.getLevel().getEntities(EntityTypeTest.forClass(MjolnirEntity.class), e -> id.equals(e.getItem().get(ModDataComponents.HAMMER_ID)), out);
		return out.isEmpty() ? "nowhere" : out.get(0).getState() + " at " + out.get(0).position() + " "
				+ (out.get(0).homeFlight().flight() == null ? "no flight" : out.get(0).homeFlight().flight().report());
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "open_path_far_logout", timeoutTicks = 900, skyAccess = true)
	public void logOutDuringAFarFlightSetsItDown(GameTestHelper h) {
		ServerPlayer p = thor(h, new Vec3(4.5, 2, 4.5));
		UUID id = id(p);
		ItemStack stack = p.getMainHandItem().copy();
		p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		MjolnirRegistry.get(h.getLevel()).noteContainer(stack, h.getLevel(), h.absolutePos(new BlockPos(0, 40, 0)).north(600));
		MjolnirRecall.call(p);
		realTime(h);
		h.runAfterDelay(20, () -> h.getLevel().getServer().getPlayerList().remove(p));
		h.onEachTick(() -> h.assertTrue(copies(h, id) <= 1, "never two"));
		h.runAfterDelay(25, () -> h.succeedWhen(() -> h.assertTrue(FarReturn.of(id) == null
				&& MjolnirRegistry.get(h.getLevel()).record(id).orElseThrow().entityId().isPresent(), "it lies in the world, on record; " + where(h, id))));
	}
}
