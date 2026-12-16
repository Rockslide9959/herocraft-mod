package com.projecthero.mod.gametest;

import com.projecthero.mod.hideout.puzzle.CrumblingFloorBlock;
import com.projecthero.mod.hideout.puzzle.CrusherTrapBlock;
import com.projecthero.mod.hideout.puzzle.PuzzleBlocks;
import com.projecthero.mod.hideout.puzzle.PuzzleLockBlock;
import com.projecthero.mod.hideout.puzzle.PuzzleWing;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;

/**
 * v0.18.7 hideout puzzles and traps: each puzzle kind stays shut until solved, then clears its gate; the secret room
 * holds the bonus chest; plates reset on a wrong step; the crumbling floor gives way under a player; a crusher hurts
 * what stands under it. Each wing is built 30 blocks above its test (in its own batch) and cleared afterwards.
 */
public class HideoutPuzzleGameTests implements FabricGameTest {
	/** A plain world sink: caller-local = offset from {@code origin}. */
	private static PuzzleWing.Sink sink(ServerLevel level, BlockPos origin) {
		return new PuzzleWing.Sink() {
			@Override
			public void set(int x, int y, int z, BlockState state) {
				level.setBlock(origin.offset(x, y, z), state, 2);
			}

			@Override
			public BlockPos world(int x, int y, int z) {
				return origin.offset(x, y, z);
			}

			@Override
			public BlockEntity blockEntity(int x, int y, int z) {
				return level.getBlockEntity(origin.offset(x, y, z));
			}

			@Override
			public void container(int x, int y, int z, BlockState state, ResourceKey<LootTable> table) {
				set(x, y, z, state);
				if (blockEntity(x, y, z) instanceof RandomizableContainerBlockEntity c) {
					c.setLootTable(table, 1L);
				}
			}
		};
	}

	private static BlockPos origin(GameTestHelper helper) {
		return helper.absolutePos(new BlockPos(4, 30, 4));
	}

	private static void clear(ServerLevel level, BlockPos o) {
		for (BlockPos p : BlockPos.betweenClosed(o.offset(-20, -4, -20), o.offset(20, 8, 20))) {
			if (!level.getBlockState(p).isAir()) {
				level.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16);
			}
		}
		level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new AABB(o).inflate(24),
				e -> !(e instanceof net.minecraft.world.entity.player.Player)).forEach(net.minecraft.world.entity.Entity::discard);
	}

	private static PuzzleWing.Built wing(GameTestHelper helper, PuzzleWing.Puzzle puzzle, Rotation rot) {
		ServerLevel level = helper.getLevel();
		BlockPos o = origin(helper);
		clear(level, o);
		PuzzleWing.Palette p = new PuzzleWing.Palette(Blocks.STONE_BRICKS.defaultBlockState(), Blocks.POLISHED_ANDESITE.defaultBlockState(),
				Blocks.CHISELED_STONE_BRICKS.defaultBlockState(), Blocks.POLISHED_DEEPSLATE.defaultBlockState(), Blocks.SEA_LANTERN.defaultBlockState(),
				Blocks.DARK_OAK_WALL_SIGN);
		return PuzzleWing.build(sink(level, o), 0, 0, 0, rot, p, puzzle, 12345L);
	}

	private static PuzzleLockBlock.Entity lock(GameTestHelper helper, PuzzleWing.Built b) {
		BlockEntity be = helper.getLevel().getBlockEntity(b.lock());
		helper.assertTrue(be instanceof PuzzleLockBlock.Entity, "a puzzle lock with its block entity at " + b.lock());
		return (PuzzleLockBlock.Entity) be;
	}

	private static boolean gateShut(ServerLevel level, PuzzleWing.Built b) {
		for (BlockPos p : BlockPos.betweenClosed(b.gateMin(), b.gateMax())) {
			if (level.getBlockState(p).isAir()) {
				return false;
			}
		}
		return true;
	}

	private static boolean gateOpen(ServerLevel level, PuzzleWing.Built b) {
		for (BlockPos p : BlockPos.betweenClosed(b.gateMin(), b.gateMax())) {
			if (!level.getBlockState(p).isAir()) {
				return false;
			}
		}
		return true;
	}

	/** Shared: the wing has a shut gate and the bonus chest; solving clears the gate for good. */
	private static void solveAndCheck(GameTestHelper helper, PuzzleWing.Built b, PuzzleLockBlock.Entity e) {
		ServerLevel level = helper.getLevel();
		helper.assertTrue(e.check(level, b.lock()), "the puzzle reads as solved");
		e.solve(level, b.lock(), level.getBlockState(b.lock()));
		helper.assertTrue(gateOpen(level, b), "solving clears the gate");
		helper.assertTrue(level.getBlockState(b.lock()).getValue(PuzzleLockBlock.SOLVED), "the lock remembers it is solved");
	}

	private static void basics(GameTestHelper helper, PuzzleWing.Built b) {
		ServerLevel level = helper.getLevel();
		helper.assertTrue(gateShut(level, b), "the gate starts shut");
		helper.assertTrue(level.getBlockEntity(b.chest()) instanceof RandomizableContainerBlockEntity c
				&& c.getLootTable() != null && c.getLootTable().location().getPath().equals("chests/hideout_secret"), "the secret room's bonus chest");
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "puzzle_levers", timeoutTicks = 100)
	public void leverPuzzleOpensWithTheCandleCode(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		PuzzleWing.Built b = wing(helper, PuzzleWing.Puzzle.LEVERS, Rotation.CLOCKWISE_90);
		try {
			basics(helper, b);
			PuzzleLockBlock.Entity e = lock(helper, b);
			helper.assertTrue(e.kind == PuzzleLockBlock.Kind.LEVERS && e.inputs.size() == 4, "four levers");
			helper.assertFalse(e.check(level, b.lock()), "all levers down is not the code");
			for (int i = 0; i < 4; i++) {
				BlockPos lp = e.inputs.get(i);
				BlockState s = level.getBlockState(lp);
				helper.assertTrue(s.is(Blocks.LEVER), "a lever at " + lp);
				boolean lit = level.getBlockState(lp.below()).getValue(BlockStateProperties.LIT);
				helper.assertTrue(lit == (e.values[i] == 1), "the candle under lever " + i + " gives its position");
				level.setBlock(lp, s.setValue(LeverBlock.POWERED, e.values[i] == 1), 2);
			}
			solveAndCheck(helper, b, e);
		} finally {
			clear(level, origin(helper));
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "puzzle_lights", timeoutTicks = 100)
	public void lampPuzzleOpensWhenAllFourAreLit(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		PuzzleWing.Built b = wing(helper, PuzzleWing.Puzzle.LIGHTS, Rotation.NONE);
		try {
			basics(helper, b);
			PuzzleLockBlock.Entity e = lock(helper, b);
			helper.assertTrue(e.lamps.size() == 4 && e.inputs.size() == 4, "four lamps and four levers");
			helper.assertFalse(e.check(level, b.lock()), "it does not start solved");
			int found = -1;
			for (int combo = 0; combo < 16 && found < 0; combo++) {
				for (int i = 0; i < 4; i++) {
					BlockPos lp = e.inputs.get(i);
					level.setBlock(lp, level.getBlockState(lp).setValue(LeverBlock.POWERED, ((combo >> i) & 1) == 1), 2);
				}
				if (e.lights(level) == 0b1111) {
					found = combo;
				}
			}
			helper.assertTrue(found >= 0, "some lever setting lights every lamp");
			solveAndCheck(helper, b, e);
			for (BlockPos lamp : e.lamps) {
				helper.assertTrue(level.getBlockState(lamp).getValue(BlockStateProperties.LIT), "the lamp at " + lamp + " shows lit");
			}
		} finally {
			clear(level, origin(helper));
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "puzzle_plates", timeoutTicks = 100)
	public void platePuzzleNeedsTheCandleOrder(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		PuzzleWing.Built b = wing(helper, PuzzleWing.Puzzle.PLATES, Rotation.CLOCKWISE_180);
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		try {
			basics(helper, b);
			PuzzleLockBlock.Entity e = lock(helper, b);
			helper.assertTrue(e.inputs.size() == 4 && e.arrowSlits.size() == 2, "four plates and two arrow slits");
			int[] byStep = new int[4];
			for (int i = 0; i < 4; i++) {
				byStep[e.values[i]] = i;
			}
			// a wrong first step resets the sequence
			step(level, p, e.inputs.get(byStep[1]));
			e.check(level, b.lock());
			helper.assertTrue(e.progress == 0, "a wrong step resets the sequence");
			step(level, p, b.lock().above(8)); // off every plate
			e.check(level, b.lock());
			for (int k = 0; k < 4; k++) {
				step(level, p, e.inputs.get(byStep[k]));
				boolean done = e.check(level, b.lock());
				helper.assertTrue(e.progress == k + 1, "step " + (k + 1) + " counts (progress " + e.progress + ")");
				helper.assertTrue(done == (k == 3), "solved only after the fourth plate");
				step(level, p, b.lock().above(8));
				e.check(level, b.lock());
			}
			e.solve(level, b.lock(), level.getBlockState(b.lock()));
			helper.assertTrue(gateOpen(level, b), "the gate opens");
		} finally {
			p.discard();
			clear(level, origin(helper));
		}
		helper.succeed();
	}

	private static void step(ServerLevel level, ServerPlayer p, BlockPos plate) {
		p.moveTo(plate.getX() + 0.5, plate.getY() + 0.05, plate.getZ() + 0.5);
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "puzzle_target", timeoutTicks = 100)
	public void targetPuzzleOpensWhenTheMarkIsHit(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		PuzzleWing.Built b = wing(helper, PuzzleWing.Puzzle.TARGET, Rotation.COUNTERCLOCKWISE_90);
		try {
			basics(helper, b);
			PuzzleLockBlock.Entity e = lock(helper, b);
			helper.assertFalse(e.check(level, b.lock()), "shut while the target is quiet");
			BlockPos target = b.inputs().get(0);
			helper.assertTrue(level.getBlockState(target).is(Blocks.TARGET), "a target block beside the lock");
			level.setBlock(target, level.getBlockState(target).setValue(BlockStateProperties.POWER, 15), 3);
			solveAndCheck(helper, b, e);
		} finally {
			clear(level, origin(helper));
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "puzzle_hidden", timeoutTicks = 100)
	public void hiddenSwitchOpensTheBookcase(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		PuzzleWing.Built b = wing(helper, PuzzleWing.Puzzle.HIDDEN, Rotation.NONE);
		try {
			basics(helper, b);
			helper.assertTrue(level.getBlockState(b.gateMin()).is(Blocks.BOOKSHELF), "the gate is a bookcase");
			PuzzleLockBlock.Entity e = lock(helper, b);
			helper.assertFalse(e.check(level, b.lock()), "shut until the button is pressed");
			BlockPos button = b.inputs().get(0);
			helper.assertTrue(level.getBlockState(button).getBlock() instanceof ButtonBlock, "a button on the lock");
			level.setBlock(button, level.getBlockState(button).setValue(ButtonBlock.POWERED, true), 3);
			solveAndCheck(helper, b, e);
		} finally {
			clear(level, origin(helper));
		}
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "puzzle_traps", timeoutTicks = 100)
	public void crumblingFloorGivesWayUnderAPlayer(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos o = origin(helper);
		clear(level, o);
		ServerPlayer p = helper.makeMockServerPlayerInLevel();
		p.setGameMode(GameType.SURVIVAL);
		level.setBlock(o, PuzzleBlocks.CRUMBLING_FLOOR.defaultBlockState(), 2);
		level.setBlock(o.east(), PuzzleBlocks.CRUMBLING_FLOOR.defaultBlockState(), 2);
		p.moveTo(o.getX() + 0.5, o.getY() + 1, o.getZ() + 0.5);
		p.setShiftKeyDown(true);
		PuzzleBlocks.CRUMBLING_FLOOR.stepOn(level, o, level.getBlockState(o), p);
		helper.assertTrue(CrumblingFloorBlock.intact(level.getBlockState(o)), "sneaking over it is safe");
		p.setShiftKeyDown(false);
		PuzzleBlocks.CRUMBLING_FLOOR.stepOn(level, o, level.getBlockState(o), p);
		helper.assertFalse(CrumblingFloorBlock.intact(level.getBlockState(o)), "walking onto it sets it crumbling");
		helper.runAfterDelay(CrumblingFloorBlock.DELAY + 8, () -> {
			helper.assertTrue(level.getBlockState(o).isAir(), "the tile has fallen");
			helper.assertTrue(level.getBlockState(o.east()).isAir(), "and took the tile beside it");
			p.discard();
			clear(level, o);
			helper.succeed();
		});
	}

	@GameTest(template = EMPTY_STRUCTURE, batch = "puzzle_traps", timeoutTicks = 100)
	public void crusherHurtsWhatStandsUnderIt(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos o = origin(helper).offset(0, 0, 10);
		clear(level, o);
		level.setBlock(o.below(), Blocks.STONE.defaultBlockState(), 2);
		BlockPos ram = o.above(2);
		level.setBlock(ram, PuzzleBlocks.CRUSHER.defaultBlockState(), 2);
		Zombie z = EntityType.ZOMBIE.create(level);
		z.moveTo(o.getX() + 0.5, o.getY(), o.getZ() + 0.5);
		z.setNoAi(true);
		level.addFreshEntity(z);
		float before = z.getHealth();
		int hit = CrusherTrapBlock.slam(level, ram);
		helper.assertTrue(hit == 1 && z.getHealth() < before, "the ram hits the zombie under it (" + hit + ", " + z.getHealth() + ")");
		helper.assertTrue(z.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN), "and slows it");
		helper.assertTrue(level.getBlockEntity(ram) instanceof CrusherTrapBlock.Entity, "the crusher has its block entity");
		z.discard();
		clear(level, o);
		helper.succeed();
	}
}
