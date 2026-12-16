package com.projecthero.mod.prison.block;

import java.util.ArrayList;
import java.util.List;

import com.mojang.serialization.MapCodec;
import com.projecthero.mod.prison.PrisonBlocks;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * v0.18.7 Supervillain Prison: the <b>Containment Relay</b> beside Special Containment's gate -- the power puzzle. Its
 * block entity lists the prison's three {@link PowerBreakerBlock} panels and its gate; {@link #POWER} lights one lamp per
 * breaker that is on. When all {@link #BREAKERS} are on it opens the Containment gate (once) and tells everyone near.
 * Right-click it to read how many are on.
 */
public class ContainmentRelayBlock extends BaseEntityBlock {
	public static final MapCodec<ContainmentRelayBlock> CODEC = simpleCodec(ContainmentRelayBlock::new);
	public static final int BREAKERS = 3;
	public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
	public static final IntegerProperty POWER = IntegerProperty.create("power", 0, BREAKERS);

	public ContainmentRelayBlock(BlockBehaviour.Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(POWER, 0));
	}

	@Override
	protected MapCodec<? extends BaseEntityBlock> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, POWER);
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
			int on = refresh(server, pos);
			if (on >= BREAKERS) {
				player.displayClientMessage(Component.translatable("block.projecthero.containment_relay.powered").withStyle(ChatFormatting.GREEN), true);
			} else {
				player.displayClientMessage(Component.translatable("block.projecthero.containment_relay.status", Math.max(0, on), BREAKERS)
						.withStyle(s -> s.withColor(0xFFD84A)), true);
			}
		}
		return InteractionResult.sidedSuccess(level.isClientSide());
	}

	/**
	 * Counts the breakers that are on, lights the lamps, and opens the gate the first time all are on. Returns the count,
	 * or -1 if {@code relay} isn't a relay.
	 */
	public static int refresh(ServerLevel level, BlockPos relay) {
		BlockState state = level.getBlockState(relay);
		if (!(state.getBlock() instanceof ContainmentRelayBlock) || !(level.getBlockEntity(relay) instanceof Entity e)) {
			return -1;
		}
		int on = 0;
		for (BlockPos b : e.breakers) {
			BlockState s = level.getBlockState(b);
			if (s.getBlock() instanceof PowerBreakerBlock && s.getValue(PowerBreakerBlock.ON)) {
				on++;
			}
		}
		int lamps = Math.min(BREAKERS, on);
		if (state.getValue(POWER) != lamps) {
			level.setBlock(relay, state.setValue(POWER, lamps), 3);
		}
		if (on >= BREAKERS && !e.opened) {
			e.opened = true;
			e.setChanged();
			if (e.gate != null) {
				SecurityGateBlock.open(level, e.gate);
			}
			level.playSound(null, relay, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.5f, 0.8f);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, relay.getX() + 0.5, relay.getY() + 0.5, relay.getZ() + 0.5, 40, 0.6, 0.6, 0.6, 0.3);
			for (ServerPlayer p : level.getPlayers(p -> p.distanceToSqr(relay.getX(), relay.getY(), relay.getZ()) < 96 * 96)) {
				p.displayClientMessage(Component.translatable("block.projecthero.containment_relay.unsealed").withStyle(s -> s.withColor(0xFF5A3C).withBold(true)), false);
			}
		}
		return on;
	}

	/** The relay's block entity: the breakers it counts and the gate it opens. */
	public static class Entity extends BlockEntity {
		final List<BlockPos> breakers = new ArrayList<>();
		BlockPos gate;
		boolean opened;

		public Entity(BlockPos pos, BlockState state) {
			super(PrisonBlocks.RELAY_ENTITY, pos, state);
		}

		public void wire(List<BlockPos> breakers, BlockPos gate) {
			this.breakers.clear();
			for (BlockPos b : breakers) {
				this.breakers.add(b.immutable());
			}
			this.gate = gate == null ? null : gate.immutable();
			setChanged();
		}

		public List<BlockPos> breakers() {
			return breakers;
		}

		public BlockPos gate() {
			return gate;
		}

		public boolean opened() {
			return opened;
		}

		@Override
		protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
			super.saveAdditional(tag, registries);
			ListTag list = new ListTag();
			for (BlockPos b : breakers) {
				list.add(LongTag.valueOf(b.asLong()));
			}
			tag.put("Breakers", list);
			if (gate != null) {
				tag.put("Gate", NbtUtils.writeBlockPos(gate));
			}
			tag.putBoolean("Opened", opened);
		}

		@Override
		protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
			super.loadAdditional(tag, registries);
			breakers.clear();
			for (Tag t : tag.getList("Breakers", Tag.TAG_LONG)) {
				breakers.add(BlockPos.of(((LongTag) t).getAsLong()));
			}
			gate = NbtUtils.readBlockPos(tag, "Gate").orElse(null);
			opened = tag.getBoolean("Opened");
		}
	}
}
