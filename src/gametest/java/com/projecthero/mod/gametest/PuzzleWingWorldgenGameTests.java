package com.projecthero.mod.gametest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.projecthero.mod.hideout.puzzle.PuzzleWing;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * v0.18.10: a puzzle wing (the Symbiote Hive's and every Tier 3 hideout's) drawn the way world generation draws it --
 * into ProtoChunks whose block entities have no level, as a WorldGenRegion hands them out. Writing the hint signs used
 * to push a block update through that missing level and crash the server ("Feature placement", 0.18.9). Every puzzle
 * kind, two turns: no crash, and each sign still carries its four waxed hint lines.
 */
public class PuzzleWingWorldgenGameTests implements FabricGameTest {
	/** A sink over ProtoChunks, block entities made on demand like WorldGenRegion#getBlockEntity does (no level). */
	private static final class ProtoSink implements PuzzleWing.Sink {
		final ServerLevel level;
		final BlockPos origin;
		final Map<Long, ProtoChunk> chunks = new HashMap<>();
		final List<BlockEntity> made = new ArrayList<>();

		ProtoSink(ServerLevel level, BlockPos origin) {
			this.level = level;
			this.origin = origin;
		}

		ProtoChunk chunk(BlockPos p) {
			ChunkPos cp = new ChunkPos(p);
			return chunks.computeIfAbsent(cp.toLong(),
					k -> new ProtoChunk(cp, UpgradeData.EMPTY, level, level.registryAccess().registryOrThrow(Registries.BIOME), null));
		}

		@Override
		public void set(int x, int y, int z, BlockState state) {
			BlockPos p = world(x, y, z);
			chunk(p).setBlockState(p, state, false);
		}

		@Override
		public BlockPos world(int x, int y, int z) {
			return origin.offset(x, y, z);
		}

		@Override
		public BlockEntity blockEntity(int x, int y, int z) {
			BlockPos p = world(x, y, z);
			ProtoChunk c = chunk(p);
			BlockEntity be = c.getBlockEntity(p);
			if (be == null) {
				BlockState state = c.getBlockState(p);
				if (state.getBlock() instanceof EntityBlock eb) {
					be = eb.newBlockEntity(p, state);
					if (be != null) {
						c.setBlockEntity(be);
						made.add(be);
					}
				}
			}
			return be;
		}

		@Override
		public void container(int x, int y, int z, BlockState state, ResourceKey<LootTable> table) {
			set(x, y, z, state);
			if (blockEntity(x, y, z) instanceof RandomizableContainerBlockEntity c) {
				c.setLootTable(table, 1L);
			}
		}
	}

	@GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 40)
	public void hintSignsSurviveWorldgenBlockEntities(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		PuzzleWing.Palette p = new PuzzleWing.Palette(Blocks.STONE_BRICKS.defaultBlockState(), Blocks.POLISHED_ANDESITE.defaultBlockState(),
				Blocks.CHISELED_STONE_BRICKS.defaultBlockState(), Blocks.POLISHED_DEEPSLATE.defaultBlockState(), Blocks.SEA_LANTERN.defaultBlockState(),
				Blocks.DARK_OAK_WALL_SIGN);
		for (PuzzleWing.Puzzle puzzle : PuzzleWing.Puzzle.values()) {
			for (Rotation rot : new Rotation[] { Rotation.NONE, Rotation.CLOCKWISE_90 }) {
				// world coordinates only key the ProtoChunks: nothing is written into the test world
				ProtoSink sink = new ProtoSink(level, new BlockPos(100_000, 64, 100_000));
				try {
					PuzzleWing.build(sink, 0, 0, 0, rot, p, puzzle, 12345L);
				} catch (RuntimeException e) {
					throw new AssertionError(puzzle + "/" + rot + ": building the wing into worldgen chunks threw " + e, e);
				}
				int signs = 0;
				for (BlockEntity be : sink.made) {
					helper.assertTrue(be.getLevel() == null, "the worldgen block entity has no level (like a ProtoChunk's)");
					if (be instanceof SignBlockEntity s) {
						signs++;
						helper.assertTrue(s.isWaxed(), puzzle + "/" + rot + ": the hint sign is waxed");
						for (int i = 0; i < 4; i++) {
							Component line = s.getFrontText().getMessage(i, false);
							String want = "projecthero.puzzle.hint." + puzzle.name().toLowerCase(java.util.Locale.ROOT) + "." + (i + 1);
							helper.assertTrue(line.getContents() instanceof TranslatableContents tc && want.equals(tc.getKey()),
									puzzle + "/" + rot + ": hint line " + (i + 1) + " is " + want + " (got " + line + ")");
						}
					}
				}
				helper.assertTrue(signs == 1, puzzle + "/" + rot + ": one hint sign (found " + signs + ")");
			}
		}
		helper.succeed();
	}
}
