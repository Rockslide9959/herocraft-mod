package com.projecthero.mod.space.mars.city;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * v0.18.2: a Martian sealed door: a whole wall of these blocks. Touch one and the door sinks into the floor, row by row, then rises
 * again {@link #STAY} ticks later, once nobody stands in it. It opens from either side, so nobody is ever locked in.
 */
public class MartianSealBlock extends Block {
	public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
	private static final int ROW = 5, STAY = 200, MAX = 256;

	public MartianSealBlock(Properties p) {
		super(p);
		registerDefaultState(stateDefinition.any().setValue(OPEN, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
		b.add(OPEN);
	}

	@Override
	protected RenderShape getRenderShape(BlockState s) {
		return s.getValue(OPEN) ? RenderShape.INVISIBLE : RenderShape.MODEL;
	}

	@Override
	protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
		return s.getValue(OPEN) ? Shapes.empty() : Shapes.block();
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState s, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level instanceof ServerLevel sl && !s.getValue(OPEN)) {
			open(sl, pos);
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	/** Opens the whole door {@code pos} is part of. */
	public static void open(ServerLevel level, BlockPos pos) {
		Set<BlockPos> door = new HashSet<>();
		ArrayDeque<BlockPos> next = new ArrayDeque<>();
		next.add(pos.immutable());
		door.add(pos.immutable());
		int top = pos.getY();
		while (!next.isEmpty() && door.size() < MAX) {
			BlockPos p = next.poll();
			top = Math.max(top, p.getY());
			for (Direction d : Direction.values()) {
				BlockPos q = p.relative(d);
				if (level.isLoaded(q) && level.getBlockState(q).is(MarsCityBlocks.MARTIAN_SEAL) && door.add(q)) {
					next.add(q);
				}
			}
		}
		for (BlockPos p : door) {
			if (!level.getBlockState(p).getValue(OPEN)) {
				level.scheduleTick(p, MarsCityBlocks.MARTIAN_SEAL, 4 + (top - p.getY()) * ROW);
			}
		}
		level.playSound(null, pos, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 2f, 0.5f);
		level.playSound(null, pos, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.BLOCKS, 1.5f, 0.5f);
	}

	@Override
	protected void tick(BlockState s, ServerLevel level, BlockPos pos, RandomSource random) {
		if (s.getValue(OPEN) && !level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new AABB(pos).inflate(1)).isEmpty()) {
			level.scheduleTick(pos, this, 40);
			return;
		}
		boolean open = !s.getValue(OPEN);
		level.setBlock(pos, s.setValue(OPEN, open), UPDATE_CLIENTS);
		if (open) {
			level.scheduleTick(pos, this, STAY);
		}
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, defaultBlockState()), pos.getX() + 0.5, pos.getY() + 0.2, pos.getZ() + 0.5, 4, 0.4, 0.2,
				0.4, 0);
		if (random.nextInt(4) == 0) {
			level.playSound(null, pos, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.9f, 0.5f);
		}
	}
}
