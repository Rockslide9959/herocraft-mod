package com.projecthero.mod.antman.worldgen;

import com.projecthero.mod.antman.AntManItems;
import com.projecthero.mod.hero.ReleaseGate;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * v0.18.11: an anthill -- a low 5x5 mound of coarse dirt, dirt and gravel on grass with the Anthill on its crown and a few
 * crumbs about. Placed by {@code projecthero:anthill} (plains, forests, meadows, savannas, taigas). Nothing generates while the
 * release gate holds Ant-Man back.
 */
public class AnthillFeature extends Feature<NoneFeatureConfiguration> {
	public AnthillFeature() {
		super(NoneFeatureConfiguration.CODEC);
	}

	@Override
	public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
		if (ReleaseGate.hidesFeature(ReleaseGate.ANT_MAN)) {
			return false;
		}
		WorldGenLevel level = ctx.level();
		RandomSource r = ctx.random();
		BlockPos origin = ctx.origin();
		BlockState ground = level.getBlockState(origin.below());
		if (!ground.is(BlockTags.DIRT) || !level.getBlockState(origin).canBeReplaced()) {
			return false;
		}
		// flat enough: every corner of the 5x5 within a block of the centre
		for (int dx = -2; dx <= 2; dx += 4) {
			for (int dz = -2; dz <= 2; dz += 4) {
				int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG, origin.getX() + dx, origin.getZ() + dz);
				if (Math.abs(y - origin.getY()) > 1) {
					return false;
				}
			}
		}
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				int d = Math.max(Math.abs(dx), Math.abs(dz));
				if (d == 2 && r.nextInt(3) == 0) {
					continue; // a ragged edge
				}
				BlockPos surface = origin.offset(dx, -1, dz);
				if (level.getBlockState(surface).is(BlockTags.DIRT)) {
					level.setBlock(surface, pick(r), 2);
				}
				int height = d == 0 ? 1 : d == 1 ? (r.nextInt(4) == 0 ? 0 : 1) : 0;
				for (int h = 0; h < height; h++) {
					BlockPos p = origin.offset(dx, h, dz);
					if (level.getBlockState(p).canBeReplaced()) {
						level.setBlock(p, pick(r), 2);
					}
				}
				// clear plants off the mound
				BlockPos above = origin.offset(dx, height, dz);
				if (!level.getBlockState(above).isAir() && level.getBlockState(above).canBeReplaced()) {
					level.setBlock(above, Blocks.AIR.defaultBlockState(), 2);
				}
			}
		}
		level.setBlock(origin.above(), AntManItems.ANTHILL.defaultBlockState(), 2);
		return true;
	}

	private static BlockState pick(RandomSource r) {
		int n = r.nextInt(10);
		return n < 6 ? Blocks.COARSE_DIRT.defaultBlockState() : n < 9 ? Blocks.DIRT.defaultBlockState() : Blocks.GRAVEL.defaultBlockState();
	}
}
