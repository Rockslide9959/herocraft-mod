package com.projecthero.mod.antman.block;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import org.joml.Vector3f;

/**
 * v0.18.11: the Red Shrink Mushroom and the Blue Grow Mushroom. They only sprout near an anthill whose ants were fed
 * ({@code AnthillBlockEntity}); they grow on grass, dirt, podzol, moss and coarse dirt, glow faintly and shed a few motes.
 * Three of either (with a bottle and redstone / lapis) craft Pym Particles.
 */
public class PymMushroomBlock extends BushBlock {
	private static final VoxelShape SHAPE = net.minecraft.world.level.block.Block.box(4, 0, 4, 12, 9, 12);
	public static final MapCodec<PymMushroomBlock> RED_CODEC = simpleCodec(p -> new PymMushroomBlock(true, p));
	public static final MapCodec<PymMushroomBlock> BLUE_CODEC = simpleCodec(p -> new PymMushroomBlock(false, p));

	private final boolean red;

	public PymMushroomBlock(boolean red, Properties properties) {
		super(properties);
		this.red = red;
	}

	public boolean red() {
		return red;
	}

	@Override
	protected MapCodec<? extends BushBlock> codec() {
		return red ? RED_CODEC : BLUE_CODEC;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return SHAPE;
	}

	@Override
	protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
		return grows(state);
	}

	/** The ground a Pym mushroom grows on. */
	public static boolean grows(BlockState ground) {
		return ground.is(BlockTags.DIRT);
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (random.nextInt(4) != 0) {
			return;
		}
		DustParticleOptions mote = new DustParticleOptions(red ? new Vector3f(1f, 0.2f, 0.25f) : new Vector3f(0.25f, 0.55f, 1f), 0.6f);
		level.addParticle(mote, pos.getX() + 0.3 + random.nextDouble() * 0.4, pos.getY() + 0.4 + random.nextDouble() * 0.3,
				pos.getZ() + 0.3 + random.nextDouble() * 0.4, 0, 0.01, 0);
	}
}
