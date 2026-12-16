package com.projecthero.mod.atlantis.block;

import com.mojang.serialization.MapCodec;
import com.projecthero.mod.atlantis.AtlantisMod;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * v0.18.7: the <b>Sounding Conch</b> -- a spiral shell grown into a block of brain coral, hidden among the West Hall's coral
 * beds. Blowing it (right-click) opens every {@link AtlanteanGateBlock.Group#SECRET} floodgate within {@link #SEARCH}: the
 * hatch to the secret treasury under the hall. {@code sounded} after that (it stays blown). Unbreakable.
 */
public class ConchSwitchBlock extends Block {
	public static final MapCodec<ConchSwitchBlock> CODEC = simpleCodec(ConchSwitchBlock::new);
	public static final BooleanProperty SOUNDED = BooleanProperty.create("sounded");
	public static final int SEARCH = 16;

	public ConchSwitchBlock(BlockBehaviour.Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(SOUNDED, false));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(SOUNDED);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level instanceof ServerLevel server) {
			sound(server, pos, player);
		}
		return InteractionResult.sidedSuccess(level.isClientSide());
	}

	/** Blows the conch: opens the secret hatch near it. Returns how many gate blocks opened. */
	public static int sound(ServerLevel level, BlockPos pos, Player player) {
		BlockState s = level.getBlockState(pos);
		level.playSound(null, pos, SoundEvents.GOAT_HORN_SOUND_VARIANTS.get(4).value(), SoundSource.BLOCKS, 2.0f, 0.7f);
		level.sendParticles(ParticleTypes.NAUTILUS, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 20, 0.6, 0.6, 0.6, 0.6);
		int n = AtlanteanGateBlock.open(level, pos, AtlanteanGateBlock.Group.SECRET, SEARCH);
		if (s.is(AtlantisBlocks.CONCH_SWITCH) && !s.getValue(SOUNDED)) {
			level.setBlock(pos, s.setValue(SOUNDED, true), 3);
		}
		if (player != null) {
			player.displayClientMessage(Component.translatable(n > 0 ? "block.projecthero.conch_switch.opened" : "block.projecthero.conch_switch.echo")
					.withStyle(c -> c.withColor(AtlantisMod.COLOUR)), true);
		}
		return n;
	}
}
