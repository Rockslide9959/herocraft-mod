package com.projecthero.mod.saiyan.beacon;

import org.joml.Vector3f;

import com.mojang.serialization.MapCodec;
import com.projecthero.mod.saiyan.scene.GodRitual;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * v0.18.5: the Ritual Beacon. A dark block with gold trim and a red crystal core; right-clicked by a Saiyan with five helpers round
 * it, it starts the Super Saiyan God ritual ({@link GodRitual#tryStart}). It is never used up: another Saiyan can use it after.
 */
public class RitualBeaconBlock extends Block {
	public static final MapCodec<RitualBeaconBlock> CODEC = simpleCodec(RitualBeaconBlock::new);
	private static final VoxelShape SHAPE = Shapes.or(box(0, 0, 0, 16, 4, 16), box(2, 4, 2, 14, 12, 14), box(4, 12, 4, 12, 16, 12));
	private static final DustParticleOptions EMBER = new DustParticleOptions(new Vector3f(1f, 0.25f, 0.2f), 0.8f);
	private static final DustParticleOptions GOLD = new DustParticleOptions(new Vector3f(1f, 0.8f, 0.25f), 0.7f);

	public RitualBeaconBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected boolean isPathfindable(BlockState state, PathComputationType type) {
		return false;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player instanceof ServerPlayer p) {
			GodRitual.tryStart(p, pos);
		}
		return InteractionResult.sidedSuccess(level.isClientSide());
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (random.nextInt(3) == 0) {
			level.addParticle(random.nextBoolean() ? EMBER : GOLD, pos.getX() + 0.3 + random.nextDouble() * 0.4, pos.getY() + 1.05,
					pos.getZ() + 0.3 + random.nextDouble() * 0.4, 0.0, 0.02, 0.0);
		}
	}
}
