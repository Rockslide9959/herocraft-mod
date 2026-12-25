package com.projecthero.mod.gametest;

import java.util.function.Consumer;

import com.projecthero.mod.ironman.suit.flight.SuitFlight;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "the armour can break soft blocks like grass or leaves or sand or glass and stuff or fences or chains or iron bars and
 * doors stuff in order to get to the player please but only if they have to"). A stone wall between the player (north) and the suit.
 */
public class IronManSoftBlockGameTests implements FabricGameTest {
	/** The hole in the wall that a test fills with something. */
	private static final BlockPos LOW = new BlockPos(3, 1, 3), HIGH = LOW.above();

	private static ServerPlayer player(GameTestHelper h) {
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		Vec3 at = h.absoluteVec(new Vec3(2.5, 1, 1.5));
		p.teleportTo(at.x, at.y, at.z);
		p.setOnGround(true);
		return p;
	}

	/** Two closed stone rooms side by side with one wall between them: no open way at all, not even over the top. */
	private static void rooms(GameTestHelper h) {
		for (int x = 0; x < 8; x++) {
			for (int y = 0; y < 7; y++) {
				for (int z = 0; z < 8; z++) {
					boolean shell = x == 0 || x == 7 || y == 0 || y == 6 || z == 0 || z == 7 || z == 3;
					h.setBlock(new BlockPos(x, y, z), shell ? Blocks.STONE : Blocks.AIR);
				}
			}
		}
	}

	private static void door(GameTestHelper h, Block b) {
		h.getLevel().setBlock(h.absolutePos(LOW), b.defaultBlockState(), 18);
		h.getLevel().setBlock(h.absolutePos(HIGH), b.defaultBlockState().setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 18);
	}

	private static int dropped(GameTestHelper h, Item item) {
		return h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(BlockPos.ZERO)).expandTowards(8, 8, 8), e -> e.getItem().is(item))
				.stream().mapToInt(e -> e.getItem().getCount()).sum();
	}

	private static SuitFlight parts(GameTestHelper h, ServerPlayer p) {
		Vec3 feet = h.absoluteVec(new Vec3(4.5, 1, 5.5));
		SuitFlight f = SuitFlight.burst(p, feet, 0f, feet, 7L, Vec3.ZERO, false);
		h.assertTrue(f != null, "it comes apart");
		return f;
	}

	private static final SuitFlight.Host NOBODY = new SuitFlight.Host() {
		@Override
		public com.projecthero.mod.ironman.suit.MicroRepeaterSchedule.Part next(
				java.util.function.Predicate<com.projecthero.mod.ironman.suit.MicroRepeaterSchedule.Part> ready) {
			return null;
		}

		@Override
		public void landed(com.projecthero.mod.ironman.suit.MicroRepeaterSchedule.Part part, boolean fast) {
		}
	};

	/** Fly the parts; {@code done} is asked every tick once all twelve are round the player. */
	private static void fly(GameTestHelper h, ServerPlayer p, SuitFlight f, Runnable done) {
		boolean[] over = { false };
		h.onEachTick(() -> {
			if (!over[0]) {
				f.tick(p, NOBODY);
				for (AABB box : f.boxes()) {
					h.assertTrue(h.getLevel().noBlockCollision(null, box.deflate(1e-4)), "a part is inside a block: " + box);
				}
			}
		});
		h.succeedWhen(() -> {
			for (AABB box : f.boxes()) {
				h.assertTrue(h.relativeVec(box.getCenter()).z < 3, "still outside: " + f.describe());
			}
			done.run();
			over[0] = true;
		});
	}

	/** One soft block in the wall: that one goes, drops itself, and nothing else is touched. */
	private static void through(GameTestHelper h, Block b, Item drop) {
		rooms(h);
		h.setBlock(HIGH, b);
		ServerPlayer p = player(h);
		fly(h, p, parts(h, p), () -> {
			h.assertTrue(h.getBlockState(HIGH).isAir(), "it is broken");
			h.assertBlockPresent(Blocks.STONE, HIGH.above());
			h.assertBlockPresent(Blocks.STONE, LOW);
			h.assertTrue(dropped(h, drop) == 1, "it drops itself: " + dropped(h, drop));
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void throughLeaves(GameTestHelper h) {
		through(h, Blocks.OAK_LEAVES, Blocks.OAK_LEAVES.asItem());
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void throughGlass(GameTestHelper h) {
		through(h, Blocks.GLASS, Blocks.GLASS.asItem());
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void throughAGlassPane(GameTestHelper h) {
		through(h, Blocks.GLASS_PANE, Blocks.GLASS_PANE.asItem());
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void throughGrass(GameTestHelper h) {
		through(h, Blocks.GRASS_BLOCK, Blocks.GRASS_BLOCK.asItem());
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void throughAFence(GameTestHelper h) {
		through(h, Blocks.OAK_FENCE, Blocks.OAK_FENCE.asItem());
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void throughAChain(GameTestHelper h) {
		through(h, Blocks.CHAIN, Blocks.CHAIN.asItem());
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void throughIronBars(GameTestHelper h) {
		through(h, Blocks.IRON_BARS, Blocks.IRON_BARS.asItem());
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void throughWool(GameTestHelper h) {
		through(h, Blocks.RED_WOOL, Blocks.RED_WOOL.asItem());
	}

	/** Three high: all of it goes from the top, so none falls into the hole or onto a part. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void throughSandNothingFallsBackIn(GameTestHelper h) {
		rooms(h);
		for (int y = 1; y < 4; y++) {
			h.setBlock(new BlockPos(3, y, 3), Blocks.SAND);
		}
		ServerPlayer p = player(h);
		fly(h, p, parts(h, p), () -> {
			int left = 0;
			for (int y = 1; y < 4; y++) {
				left += h.getBlockState(new BlockPos(3, y, 3)).is(Blocks.SAND) ? 1 : 0;
			}
			h.assertTrue(left < 3 && left + dropped(h, Blocks.SAND.asItem()) == 3, "what is gone was dropped: " + left);
			h.assertTrue(h.getBlockState(new BlockPos(3, 3, 3)).isAir(), "from the top");
		});
	}

	/** A wooden door is opened, not broken, and shut again behind them. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1200)
	public void aWoodenDoorIsOpenedAndShutAgain(GameTestHelper h) {
		rooms(h);
		door(h, Blocks.OAK_DOOR);
		ServerPlayer p = player(h);
		boolean[] opened = { false };
		h.onEachTick(() -> opened[0] |= h.getBlockState(LOW).is(Blocks.OAK_DOOR) && h.getBlockState(LOW).getValue(DoorBlock.OPEN));
		SuitFlight[] f = { parts(h, p) };
		fly(h, p, f[0], () -> {
			h.assertTrue(opened[0], "it was opened");
			h.assertTrue(f[0].squeezed == 0, "it swung into none of them");
			for (BlockPos at : new BlockPos[] { LOW, HIGH }) {
				BlockState s = h.getBlockState(at);
				h.assertTrue(s.is(Blocks.OAK_DOOR) && !s.getValue(DoorBlock.OPEN), "there, and shut again: " + s + " " + java.util.Arrays.stream(f[0].boxes().toArray(AABB[]::new)).map(b -> h.relativeVec(b.getCenter()).toString()).toList());
			}
			h.assertTrue(dropped(h, Blocks.OAK_DOOR.asItem()) == 0, "not broken");
		});
	}

	/** No hand opens an iron one: it is broken, and drops once. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void anIronDoorIsBroken(GameTestHelper h) {
		rooms(h);
		door(h, Blocks.IRON_DOOR);
		ServerPlayer p = player(h);
		fly(h, p, parts(h, p), () -> {
			h.assertTrue(h.getBlockState(LOW).isAir() && h.getBlockState(HIGH).isAir(), "both halves are gone");
			h.assertTrue(dropped(h, Blocks.IRON_DOOR.asItem()) == 1, "one door: " + dropped(h, Blocks.IRON_DOOR.asItem()));
		});
	}

	/** A trapdoor is opened rather than the glass beside it broken. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1200)
	public void openingIsBetterThanBreaking(GameTestHelper h) {
		rooms(h);
		h.setBlock(new BlockPos(5, 2, 3), Blocks.GLASS);
		h.setBlock(HIGH, Blocks.OAK_TRAPDOOR);
		ServerPlayer p = player(h);
		fly(h, p, parts(h, p), () -> {
			h.assertBlockPresent(Blocks.GLASS, new BlockPos(5, 2, 3));
			BlockState s = h.getBlockState(HIGH);
			h.assertTrue(s.is(Blocks.OAK_TRAPDOOR) && !s.getValue(TrapDoorBlock.OPEN), "the trapdoor is shut again");
		});
	}

	/** One open block in the far corner: they all go round through that, and the wall full of soft blocks stays as it is. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void withAnOpenWayNothingIsBroken(GameTestHelper h) {
		rooms(h);
		Block[] all = { Blocks.OAK_LEAVES, Blocks.GLASS, Blocks.DIRT, Blocks.OAK_FENCE, Blocks.IRON_BARS };
		for (int i = 0; i < all.length; i++) {
			h.setBlock(new BlockPos(1 + i, 2, 3), all[i]);
		}
		door(h, Blocks.OAK_DOOR);
		h.setBlock(new BlockPos(6, 5, 3), Blocks.AIR);
		ServerPlayer p = player(h);
		h.onEachTick(() -> h.assertFalse(h.getBlockState(LOW).getValue(DoorBlock.OPEN), "the door stays shut"));
		fly(h, p, parts(h, p), () -> {
			for (int i = 0; i < all.length; i++) {
				if (1 + i != HIGH.getX()) {
					h.assertBlockPresent(all[i], new BlockPos(1 + i, 2, 3));
				}
			}
		});
	}

	/** They must stay outside for 200 ticks, with {@code b} still there. */
	private static void stays(GameTestHelper h, Consumer<ServerPlayer> with, Block b) {
		ServerPlayer p = player(h);
		with.accept(p);
		SuitFlight f = parts(h, p);
		int[] t = { 0 };
		h.onEachTick(() -> {
			if (t[0]++ < 200) {
				f.tick(p, NOBODY);
				for (AABB box : f.boxes()) {
					h.assertTrue(h.relativeVec(box.getCenter()).z > 3, "nothing gets in");
				}
				h.assertBlockPresent(b, HIGH);
			}
		});
		h.succeedWhen(() -> h.assertTrue(t[0] >= 200, "(waiting)"));
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
	public void planksStoneAndOreAreNeverBroken(GameTestHelper h) {
		rooms(h);
		h.setBlock(HIGH, Blocks.OAK_PLANKS);
		h.setBlock(new BlockPos(5, 2, 3), Blocks.DIAMOND_ORE);
		h.setBlock(new BlockPos(5, 3, 3), Blocks.CHEST);
		stays(h, p -> { }, Blocks.OAK_PLANKS);
	}

	/** A player who may not build here: their suit may not break anything either. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
	public void whoMayNotBuildBreaksNothing(GameTestHelper h) {
		rooms(h);
		h.setBlock(HIGH, Blocks.GLASS);
		stays(h, p -> p.setGameMode(GameType.ADVENTURE), Blocks.GLASS);
	}

	/** Water at the glass would run in on them. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
	public void noWaterIsLetIn(GameTestHelper h) {
		rooms(h);
		h.setBlock(HIGH, Blocks.GLASS);
		h.setBlock(HIGH.south(), Blocks.WATER);
		stays(h, p -> { }, Blocks.GLASS);
	}

	/** A suit shut in by dirt alone digs its way out (user's rule the other way round). */
	@GameTest(template = EMPTY_STRUCTURE)
	public void shutInByDirtItIsNotRefusedShutInByStoneItIs(GameTestHelper h) {
		rooms(h);
		ServerPlayer p = player(h);
		Vec3 feet = h.absoluteVec(new Vec3(4.5, 1, 5.5));
		h.assertTrue(SuitFlight.sealedIn(p, feet, feet), "stone all round: refused");
		h.assertTrue(SuitFlight.sealedInWhole(p, feet), "the whole suit as well");
		h.setBlock(LOW, Blocks.DIRT);
		h.setBlock(HIGH, Blocks.DIRT);
		h.assertFalse(SuitFlight.sealedIn(p, feet, feet), "dirt is a way out");
		h.assertFalse(SuitFlight.sealedInWhole(p, feet), "for the whole suit as well");
		h.succeed();
	}

	/** The whole suit in one piece: both blocks of a two-high hole. */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 900)
	public void aWholeSuitBreaksInTwoHigh(GameTestHelper h) {
		rooms(h);
		h.setBlock(LOW, Blocks.OAK_LEAVES);
		h.setBlock(HIGH, Blocks.IRON_BARS);
		ServerPlayer p = player(h);
		SuitFlight f = SuitFlight.whole(p, h.absoluteVec(new Vec3(4.5, 1, 5.5)), 0f);
		boolean[] there = { false };
		h.onEachTick(() -> {
			there[0] = there[0] || f.tickWhole(p, p.position());
		});
		h.succeedWhen(() -> {
			h.assertTrue(there[0], "it is there: " + f.describe());
			h.assertTrue(h.getBlockState(LOW).isAir() && h.getBlockState(HIGH).isAir(), "through the soft part");
			h.assertTrue(dropped(h, Blocks.IRON_BARS.asItem()) == 1, "nothing is lost");
		});
	}

	/**
	 * The obstacle course: a long stone tunnel (more than two chunks) with a shut door at the player's end. The way in is that door, so they
	 * wait in the tunnel in front of it, not over the player's roof. (A player who may not build, so it isn't simply opened.)
	 */
	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1600)
	public void withALongWayInTheyWaitAtTheDoor(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		BlockPos o = h.absolutePos(BlockPos.ZERO).atY(200);
		int len = 60, door = 4;
		for (int x = -1; x <= len; x++) {
			for (int y = -1; y <= 2; y++) {
				for (int z = -1; z <= 1; z++) {
					boolean open = z == 0 && y >= 0 && y < 2 && x >= 0;
					level.setBlock(o.offset(x, y, z), open ? Blocks.AIR.defaultBlockState() : Blocks.STONE.defaultBlockState(), 2);
				}
			}
		}
		BlockState s = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, net.minecraft.core.Direction.EAST);
		level.setBlock(o.offset(door, 0, 0), s, 18);
		level.setBlock(o.offset(door, 1, 0), s.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 18);
		ServerPlayer p = h.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.ADVENTURE);
		p.teleportTo(o.getX() + 1.5, o.getY(), o.getZ() + 0.5);
		Vec3 feet = Vec3.atBottomCenterOf(o.offset(len + 6, 1, 0));
		level.setBlock(o.offset(len + 6, 0, 0), Blocks.STONE.defaultBlockState(), 2);
		SuitFlight[] f = { null };
		h.onEachTick(() -> {
			if (f[0] == null) {
				f[0] = SuitFlight.landThere(level, feet) ? SuitFlight.burst(p, feet, 0f, feet, 7L, Vec3.ZERO, false) : null;
			} else {
				f[0].tick(p, NOBODY);
			}
		});
		h.succeedWhen(() -> {
			h.assertTrue(f[0] != null && f[0].waiting(), "waiting: " + (f[0] == null ? "" : f[0].describe()));
			for (AABB b : f[0].boxes()) {
				Vec3 c = b.getCenter().subtract(Vec3.atLowerCornerOf(o));
				h.assertTrue(c.y < 2 && c.x > door && c.x < door + 14, "in the tunnel, at the door: " + c);
			}
			for (int x = -1; x <= len + 6; x++) {
				for (int y = -1; y <= 2; y++) {
					for (int z = -1; z <= 1; z++) {
						level.setBlock(o.offset(x, y, z), Blocks.AIR.defaultBlockState(), 18);
					}
				}
			}
			p.discard();
		});
	}
}
