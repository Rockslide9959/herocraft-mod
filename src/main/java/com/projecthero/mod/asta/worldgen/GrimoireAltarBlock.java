package com.projecthero.mod.asta.worldgen;

import com.mojang.serialization.MapCodec;
import com.projecthero.mod.asta.AstaGrimoire;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * v0.18.7 Asta: the altar under the Lost Grimoire Tower's broken dome. While {@link #HAS_GRIMOIRE} the dusty black five-leaf grimoire lies
 * on it; using it asks {@link AstaGrimoire#offer} (powerless only). Taking it wakes the Grimoire's Devil and empties the altar; an
 * abandoned fight puts the grimoire back. Unbreakable, like the other holy places' pedestals.
 */
public class GrimoireAltarBlock extends Block {
	public static final MapCodec<GrimoireAltarBlock> CODEC = simpleCodec(GrimoireAltarBlock::new);
	public static final BooleanProperty HAS_GRIMOIRE = BooleanProperty.create("has_grimoire");
	private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 14, 15);

	public GrimoireAltarBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(HAS_GRIMOIRE, false));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(HAS_GRIMOIRE);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!state.getValue(HAS_GRIMOIRE)) {
			return InteractionResult.PASS;
		}
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (AstaGrimoire.offer((ServerPlayer) player, pos)) {
			level.setBlock(pos, state.setValue(HAS_GRIMOIRE, false), 3);
		}
		return InteractionResult.CONSUME;
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (!state.getValue(HAS_GRIMOIRE)) {
			return;
		}
		if (random.nextInt(3) == 0) {
			level.addParticle(ParticleTypes.SMOKE, pos.getX() + 0.3 + random.nextDouble() * 0.4, pos.getY() + 1.0, pos.getZ() + 0.3 + random.nextDouble() * 0.4,
					0, 0.01, 0);
		}
		if (random.nextInt(5) == 0) {
			level.addParticle(ParticleTypes.ENCHANT, pos.getX() + 0.5, pos.getY() + 1.6, pos.getZ() + 0.5, random.nextGaussian() * 0.6, -0.4,
					random.nextGaussian() * 0.6);
		}
	}
}
