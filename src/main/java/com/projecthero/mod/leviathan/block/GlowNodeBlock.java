package com.projecthero.mod.leviathan.block;

import java.util.ArrayList;
import java.util.List;

import com.mojang.serialization.MapCodec;
import com.projecthero.mod.leviathan.LeviathanClearing;
import com.projecthero.mod.leviathan.LeviathanMod;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * v0.18.7: a <b>Glow Node</b> of the Litany puzzle in the Skull Chamber -- a bulb of bioluminescent flesh on a coloured
 * pedestal. Five stand in an arc; the <b>Litany Mural</b> on the chamber's back wall shows three of the pedestal
 * colours, left to right. Touch the right nodes in the mural's order and each lights; the third opens the secret chamber
 * in the crown of the skull ({@link LeviathanClearing#openSecret}). A wrong touch puts every node out and stings (3).
 *
 * <p>Each node's place in the order is kept in its {@link GlowNodeBlockEntity} (-1 = a decoy), not in the block state, so
 * F3 gives nothing away.
 */
public class GlowNodeBlock extends BaseEntityBlock {
	public static final MapCodec<GlowNodeBlock> CODEC = simpleCodec(GlowNodeBlock::new);
	public static final BooleanProperty LIT = BooleanProperty.create("lit");
	public static final int SEARCH = 8;
	public static final float STING = 3.0f;
	private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 12, 13);

	public GlowNodeBlock(BlockBehaviour.Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(LIT, false));
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(LIT);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return SHAPE;
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new GlowNodeBlockEntity(pos, state);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level instanceof ServerLevel server) {
			touch(server, pos, player);
		}
		return InteractionResult.sidedSuccess(level.isClientSide());
	}

	/** The result of a touch (tests). */
	public enum Touch {
		LIT, SOLVED, WRONG, ALREADY
	}

	/** {@code player} (may be null in tests) touches the node at {@code pos}. */
	public static Touch touch(ServerLevel level, BlockPos pos, Player player) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof GlowNodeBlock) || !(level.getBlockEntity(pos) instanceof GlowNodeBlockEntity me)) {
			return Touch.ALREADY;
		}
		List<BlockPos> nodes = nodesNear(level, pos);
		int keys = 0;
		int litKeys = 0;
		for (BlockPos n : nodes) {
			if (level.getBlockEntity(n) instanceof GlowNodeBlockEntity be && be.order() >= 0) {
				keys++;
				if (level.getBlockState(n).getValue(LIT)) {
					litKeys++;
				}
			}
		}
		if (keys > 0 && litKeys >= keys) {
			return Touch.ALREADY; // solved already: the chamber stays lit
		}
		if (state.getValue(LIT)) {
			return Touch.ALREADY;
		}
		if (me.order() == litKeys) {
			level.setBlock(pos, state.setValue(LIT, true), 3);
			level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.6f, 0.6f + 0.3f * litKeys);
			level.sendParticles(ParticleTypes.GLOW, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 14, 0.3, 0.3, 0.3, 0.02);
			if (litKeys + 1 >= keys) {
				LeviathanClearing.openSecret(level, pos);
				return Touch.SOLVED;
			}
			if (player != null) {
				player.displayClientMessage(Component.translatable("projecthero.leviathan.litany.progress", litKeys + 1, keys)
						.withStyle(s -> s.withColor(LeviathanMod.COLOUR)), true);
			}
			return Touch.LIT;
		}
		for (BlockPos n : nodes) {
			BlockState s = level.getBlockState(n);
			if (s.getValue(LIT)) {
				level.setBlock(n, s.setValue(LIT, false), 3);
			}
		}
		level.playSound(null, pos, SoundEvents.CONDUIT_DEACTIVATE, SoundSource.BLOCKS, 1.4f, 1.2f);
		level.sendParticles(ParticleTypes.SQUID_INK, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 20, 0.4, 0.4, 0.4, 0.05);
		if (player != null && !player.isCreative()) {
			player.hurt(level.damageSources().magic(), STING);
			Vec3 away = player.position().subtract(Vec3.atCenterOf(pos)).multiply(1, 0, 1);
			if (away.lengthSqr() > 1.0e-4) {
				away = away.normalize();
				player.push(away.x * 0.6, 0.25, away.z * 0.6);
				player.hurtMarked = true;
			}
		}
		if (player != null) {
			player.displayClientMessage(Component.translatable("projecthero.leviathan.litany.wrong").withStyle(s -> s.withColor(0xE05050)), true);
		}
		return Touch.WRONG;
	}

	/** Every glow node within {@link #SEARCH} of {@code pos}. */
	public static List<BlockPos> nodesNear(Level level, BlockPos pos) {
		List<BlockPos> out = new ArrayList<>();
		for (BlockPos p : BlockPos.betweenClosed(pos.offset(-SEARCH, -3, -SEARCH), pos.offset(SEARCH, 3, SEARCH))) {
			if (level.getBlockState(p).getBlock() instanceof GlowNodeBlock) {
				out.add(p.immutable());
			}
		}
		return out;
	}
}
