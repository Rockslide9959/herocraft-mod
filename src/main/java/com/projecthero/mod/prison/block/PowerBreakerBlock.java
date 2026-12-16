package com.projecthero.mod.prison.block;

import com.mojang.serialization.MapCodec;
import com.projecthero.mod.prison.PrisonBlocks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * v0.18.7 Supervillain Prison: a <b>Breaker Panel</b>, one in each wing (the Cell Block's top tier, the Security Wing's
 * generator hall, behind the Warden's desk). Right-click throws it back on ({@link #ON}, one way); its block entity
 * remembers the prison's {@link ContainmentRelayBlock} and tells it, which counts the panels and unseals Special
 * Containment when all three are on. A panel with no relay (creative-placed) just clicks.
 */
public class PowerBreakerBlock extends BaseEntityBlock {
	public static final MapCodec<PowerBreakerBlock> CODEC = simpleCodec(PowerBreakerBlock::new);
	public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
	public static final BooleanProperty ON = BooleanProperty.create("on");

	public PowerBreakerBlock(BlockBehaviour.Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(ON, false));
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, ON);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rot) {
		return state.setValue(FACING, rot.rotate(state.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		return state.rotate(mirror.getRotation(state.getValue(FACING)));
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new Entity(pos, state);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level instanceof ServerLevel server) {
			if (state.getValue(ON)) {
				player.displayClientMessage(Component.translatable("block.projecthero.power_breaker.already"), true);
			} else {
				flip(server, pos, player);
			}
		}
		return InteractionResult.sidedSuccess(level.isClientSide());
	}

	/** Throws the breaker on and tells the relay. Returns the relay's new count, or -1 with no relay. Test hook too. */
	public static int flip(ServerLevel level, BlockPos pos, Player who) {
		BlockState state = level.getBlockState(pos);
		if (!(state.getBlock() instanceof PowerBreakerBlock) || state.getValue(ON)) {
			return -1;
		}
		level.setBlock(pos, state.setValue(ON, true), 3);
		level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 1.0f, 0.6f);
		level.playSound(null, pos, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 0.8f, 1.4f);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 20, 0.4, 0.4, 0.4, 0.2);
		BlockPos relay = level.getBlockEntity(pos) instanceof Entity e ? e.relay : null;
		if (relay == null) {
			return -1;
		}
		int on = ContainmentRelayBlock.refresh(level, relay);
		if (who != null && on >= 0) {
			who.displayClientMessage(Component.translatable("block.projecthero.power_breaker.flipped", on, ContainmentRelayBlock.BREAKERS)
					.withStyle(s -> s.withColor(0xFFD84A)), true);
		}
		return on;
	}

	/** The breaker's block entity: where the prison's relay is. */
	public static class Entity extends BlockEntity {
		BlockPos relay;

		public Entity(BlockPos pos, BlockState state) {
			super(PrisonBlocks.BREAKER_ENTITY, pos, state);
		}

		public void setRelay(BlockPos relay) {
			this.relay = relay == null ? null : relay.immutable();
			setChanged();
		}

		public BlockPos relay() {
			return relay;
		}

		@Override
		protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
			super.saveAdditional(tag, registries);
			if (relay != null) {
				tag.put("Relay", NbtUtils.writeBlockPos(relay));
			}
		}

		@Override
		protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
			super.loadAdditional(tag, registries);
			relay = NbtUtils.readBlockPos(tag, "Relay").orElse(null);
		}
	}
}
