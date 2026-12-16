package com.projecthero.mod.prison.block;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * v0.18.7 Supervillain Prison: a <b>Rusted Catwalk Grate</b> -- what is left of the cell block's catwalks after the
 * breakout. A player stepping on it makes it groan ({@link #CRACKING}); {@link #COLLAPSE_TICKS} later it gives way and
 * falls (gone for good), so whoever hesitates drops to the floor below -- usually onto live wires. Scheduled ticks only.
 */
public class RustedGrateBlock extends Block {
	public static final MapCodec<RustedGrateBlock> CODEC = simpleCodec(RustedGrateBlock::new);
	public static final BooleanProperty CRACKING = BooleanProperty.create("cracking");
	public static final int COLLAPSE_TICKS = 10;

	public RustedGrateBlock(BlockBehaviour.Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(CRACKING, false));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(CRACKING);
	}

	@Override
	public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
		if (level instanceof ServerLevel server && !state.getValue(CRACKING) && entity instanceof Player p && !p.isCreative() && !p.isSpectator()) {
			crack(server, pos, state);
		}
		super.stepOn(level, pos, state, entity);
	}

	/** Starts the collapse (test hook too). */
	public static void crack(ServerLevel level, BlockPos pos, BlockState state) {
		level.setBlock(pos, state.setValue(CRACKING, true), 3);
		level.scheduleTick(pos, state.getBlock(), COLLAPSE_TICKS);
		level.playSound(null, pos, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 1.0f, 0.5f);
		level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.8f, 0.5f);
		level.sendParticles(ParticleTypes.ASH, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 12, 0.4, 0.1, 0.4, 0.02);
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (state.getValue(CRACKING)) {
			level.levelEvent(2001, pos, Block.getId(state)); // break particles + sound
			level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
			level.playSound(null, pos, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.7f, 0.6f);
		}
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (state.getValue(CRACKING) || random.nextInt(30) == 0) {
			level.addParticle(ParticleTypes.ASH, pos.getX() + random.nextDouble(), pos.getY(), pos.getZ() + random.nextDouble(), 0, -0.05, 0);
		}
	}
}
