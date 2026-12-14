package com.projecthero.mod.asta.worldgen;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * v0.18.7 the Lost Grimoire Tower's floating burnt pages: an invisible, untouchable marker the tower leaves on every floor. Its client
 * tick lets drift a few charred, glowing scraps (ash, white ash, a spark) around it, like burnt pages turning in the air.
 */
public class GrimoireAshBlock extends Block {
	public static final MapCodec<GrimoireAshBlock> CODEC = simpleCodec(GrimoireAshBlock::new);

	public GrimoireAshBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.INVISIBLE;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return Shapes.empty();
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		for (int i = 0; i < 2; i++) {
			double x = pos.getX() + 0.5 + random.nextGaussian() * 2.5;
			double y = pos.getY() + random.nextDouble() * 4.0;
			double z = pos.getZ() + 0.5 + random.nextGaussian() * 2.5;
			level.addParticle(random.nextBoolean() ? ParticleTypes.WHITE_ASH : ParticleTypes.ASH, x, y, z, 0, 0, 0);
		}
		if (random.nextInt(4) == 0) {
			level.addParticle(ParticleTypes.SMALL_FLAME, pos.getX() + 0.5 + random.nextGaussian() * 2.0, pos.getY() + random.nextDouble() * 3.0,
					pos.getZ() + 0.5 + random.nextGaussian() * 2.0, 0, 0.01, 0);
		}
	}
}
