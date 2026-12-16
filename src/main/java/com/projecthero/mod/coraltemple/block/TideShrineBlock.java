package com.projecthero.mod.coraltemple.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * v0.18.7: a <b>Tide Shrine</b> -- the glowing pearl-lanterns round the Priestess's sanctum. While any stand within
 * {@code TidePriestess.SHRINE_RANGE} of her she can kneel and draw on them to heal; breaking them (by hand is fine) is how
 * you stop it. No drops.
 */
public class TideShrineBlock extends Block {
	public TideShrineBlock(Properties props) {
		super(props);
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (random.nextInt(3) == 0) {
			level.addParticle(ParticleTypes.GLOW, pos.getX() + random.nextDouble(), pos.getY() + 1.05, pos.getZ() + random.nextDouble(), 0, 0.03, 0);
		}
	}
}
