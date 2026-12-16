package com.projecthero.mod.hellgate.block;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * v0.18.7 Hell Gate: <b>Brittle Basalt</b> -- the Bridge of Ruin's floor over the lava. A survival player standing on it makes it
 * glow and crack ({@code stage} 1) and {@link #SHAKE_TICKS} later it drops into the lava ({@code stage} 2: no shape, not drawn);
 * {@link #REFORM_TICKS} later it cools back into place (only when nothing stands in its space). Unbreakable. The solid
 * blackstone path through it zig-zags; the cracked tiles look slightly different (glowing seams).
 */
public class BrittleBasaltBlock extends Block {
	public static final MapCodec<BrittleBasaltBlock> CODEC = simpleCodec(BrittleBasaltBlock::new);
	public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 2);
	public static final int SHAKE_TICKS = 12;
	public static final int REFORM_TICKS = 300;

	public BrittleBasaltBlock(BlockBehaviour.Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(STAGE, 0));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(STAGE);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return state.getValue(STAGE) == 2 ? Shapes.empty() : Shapes.block();
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return state.getValue(STAGE) == 2 ? RenderShape.INVISIBLE : RenderShape.MODEL;
	}

	@Override
	public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
		if (level instanceof ServerLevel server && state.getValue(STAGE) == 0 && entity instanceof Player p && !p.isCreative() && !p.isSpectator()) {
			shake(server, pos, state);
		}
		super.stepOn(level, pos, state, entity);
	}

	public static void shake(ServerLevel level, BlockPos pos, BlockState state) {
		level.setBlock(pos, state.setValue(STAGE, 1), 3);
		level.scheduleTick(pos, state.getBlock(), SHAKE_TICKS);
		level.playSound(null, pos, SoundEvents.BASALT_BREAK, SoundSource.BLOCKS, 1.0f, 0.6f);
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BASALT.defaultBlockState()), pos.getX() + 0.5, pos.getY() + 1.0,
				pos.getZ() + 0.5, 12, 0.35, 0.05, 0.35, 0.05);
		level.sendParticles(ParticleTypes.SMALL_FLAME, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 4, 0.3, 0.02, 0.3, 0.01);
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		int stage = state.getValue(STAGE);
		if (stage == 1) {
			level.setBlock(pos, state.setValue(STAGE, 2), 3);
			level.scheduleTick(pos, this, REFORM_TICKS);
			level.playSound(null, pos, SoundEvents.BASALT_BREAK, SoundSource.BLOCKS, 1.3f, 0.4f);
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BASALT.defaultBlockState()), pos.getX() + 0.5, pos.getY() + 0.5,
					pos.getZ() + 0.5, 30, 0.3, 0.3, 0.3, 0.1);
			level.sendParticles(ParticleTypes.LAVA, pos.getX() + 0.5, pos.getY() - 0.5, pos.getZ() + 0.5, 3, 0.2, 0.2, 0.2, 0.0);
		} else if (stage == 2) {
			if (!level.getEntitiesOfClass(Entity.class, new AABB(pos)).isEmpty()) {
				level.scheduleTick(pos, this, 40);
				return;
			}
			level.setBlock(pos, state.setValue(STAGE, 0), 3);
			level.playSound(null, pos, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.6f, 0.8f);
		}
	}
}
