package com.projecthero.mod.atlantis.block;

import java.util.Locale;

import com.mojang.serialization.MapCodec;
import com.projecthero.mod.atlantis.AtlantisMod;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;

/**
 * v0.18.7: an <b>Atlantean Floodgate</b> -- a bronze-and-prismarine slab filling a doorway of the Sunken City. Unbreakable;
 * it slides away when what it waits for happens ({@code gate}): {@link Group#TIDES} when the three tide valves match their
 * towers, {@link Group#VAULT} when Charybdis dies, {@link Group#SECRET} (disguised as plain dark prismarine) when the hidden
 * conch is sounded. An opened cell fills with the sea if the sea touches it, otherwise with air. Using it says what it waits
 * for (the secret one says nothing: it is a wall).
 */
public class AtlanteanGateBlock extends Block {
	public static final MapCodec<AtlanteanGateBlock> CODEC = simpleCodec(AtlanteanGateBlock::new);
	public static final EnumProperty<Group> GATE = EnumProperty.create("gate", Group.class);

	public enum Group implements StringRepresentable {
		TIDES, VAULT, SECRET;

		@Override
		public String getSerializedName() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	public AtlanteanGateBlock(BlockBehaviour.Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(GATE, Group.TIDES));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(GATE);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (state.getValue(GATE) == Group.SECRET) {
			return InteractionResult.PASS;
		}
		if (level instanceof ServerLevel) {
			player.displayClientMessage(Component.translatable("block.projecthero.atlantean_floodgate." + state.getValue(GATE).getSerializedName())
					.withStyle(s -> s.withColor(AtlantisMod.COLOUR)), true);
		}
		return InteractionResult.sidedSuccess(level.isClientSide());
	}

	/** Opens every {@code group} gate block within {@code r} (horizontal, +-8 vertical) of {@code centre}. Returns how many. */
	public static int open(ServerLevel level, BlockPos centre, Group group, int r) {
		java.util.List<BlockPos> cells = new java.util.ArrayList<>();
		for (BlockPos p : BlockPos.betweenClosed(centre.offset(-r, -8, -r), centre.offset(r, 8, r))) {
			BlockState s = level.getBlockState(p);
			if (s.is(AtlantisBlocks.FLOODGATE) && s.getValue(GATE) == group) {
				cells.add(p.immutable());
			}
		}
		// a cell floods if the sea touches it (directly, or through a cell of the same gate that floods): repeat until stable
		java.util.Set<BlockPos> wet = new java.util.HashSet<>();
		boolean grew = true;
		while (grew) {
			grew = false;
			for (BlockPos p : cells) {
				if (wet.contains(p)) {
					continue;
				}
				for (Direction d : Direction.values()) {
					BlockPos n = p.relative(d);
					if (wet.contains(n) || (!cells.contains(n) && level.getFluidState(n).is(Fluids.WATER))) {
						wet.add(p);
						grew = true;
						break;
					}
				}
			}
		}
		int n = 0;
		for (BlockPos p : cells) {
			level.setBlock(p, wet.contains(p) ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
			level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 6, 0.3, 0.4, 0.3, 0.05);
			if (n++ == 0) {
				level.playSound(null, p, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 2.0f, 0.5f);
				level.playSound(null, p, SoundEvents.CONDUIT_ACTIVATE, SoundSource.BLOCKS, 1.6f, 0.8f);
			}
		}
		return n;
	}
}
