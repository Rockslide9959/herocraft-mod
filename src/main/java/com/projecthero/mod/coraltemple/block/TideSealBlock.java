package com.projecthero.mod.coraltemple.block;

import com.mojang.serialization.MapCodec;
import com.projecthero.mod.coraltemple.CoralTempleMod;
import com.projecthero.mod.coraltemple.entity.TidePriestess;
import com.projecthero.mod.loot.HeroVault;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;

/**
 * v0.18.7: the <b>sealed Tide Vault</b> -- a Tier 3 Hero Vault locked in coral and prismarine bars. Unbreakable. When the
 * Tide Priestess dies every seal within {@value #UNSEAL_RADIUS} blocks of her becomes an open Tier 3 Hero Vault with the
 * same facing. If she is gone without dying (Peaceful, a /kill), using the seal opens it anyway, so a temple never sticks.
 */
public class TideSealBlock extends HorizontalDirectionalBlock {
	public static final MapCodec<TideSealBlock> CODEC = simpleCodec(TideSealBlock::new);
	public static final int UNSEAL_RADIUS = 28;
	public static final int VAULT_TIER = 3;

	public TideSealBlock(Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
	}

	@Override
	protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level instanceof ServerLevel server) {
			boolean guarded = !server.getEntitiesOfClass(TidePriestess.class, new AABB(pos).inflate(64), TidePriestess::isAlive).isEmpty();
			if (guarded) {
				player.displayClientMessage(Component.translatable("block.projecthero.tide_seal.locked")
						.withStyle(s -> s.withColor(CoralTempleMod.COLOUR)), true);
			} else {
				unsealNear(server, pos, 2);
			}
		}
		return InteractionResult.sidedSuccess(level.isClientSide());
	}

	/** Turns every seal within {@code radius} of {@code centre} into an open Tier 3 Hero Vault. Returns how many. */
	public static int unsealNear(ServerLevel level, BlockPos centre, int radius) {
		int n = 0;
		for (BlockPos p : BlockPos.betweenClosed(centre.offset(-radius, -8, -radius), centre.offset(radius, 8, radius))) {
			BlockState s = level.getBlockState(p);
			if (s.is(CoralTempleBlocks.TIDE_SEAL)) {
				HeroVault.place(level, p.immutable(), VAULT_TIER, s.getValue(FACING));
				level.playSound(null, p, SoundEvents.VAULT_OPEN_SHUTTER, SoundSource.BLOCKS, 1.4f, 0.8f);
				level.playSound(null, p, SoundEvents.CONDUIT_ACTIVATE, SoundSource.BLOCKS, 1.2f, 1.0f);
				level.sendParticles(ParticleTypes.NAUTILUS, p.getX() + 0.5, p.getY() + 0.8, p.getZ() + 0.5, 40, 0.6, 0.8, 0.6, 0.6);
				n++;
			}
		}
		return n;
	}
}
