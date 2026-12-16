package com.projecthero.mod.hellgate.block;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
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
import net.minecraft.world.phys.BlockHitResult;

/**
 * v0.18.7 Hell Gate: an <b>Infernal Gate</b> block -- unbreakable. {@code THRONE}: the throne door (rune-carved blackstone,
 * opens when the contract puzzle is solved); {@code VAULT}: the hoard's bars (open when Mephisto falls); {@code SECRET}: looks
 * like the hall's own polished blackstone bricks (the hidden latch opens it). {@link #open} turns every gate of a group near a
 * spot into air with a burst of soul fire. Using a gate says what it waits for.
 */
public class InfernalGateBlock extends Block {
	public enum Group implements StringRepresentable {
		THRONE("throne"), VAULT("vault"), SECRET("secret");

		private final String name;

		Group(String name) {
			this.name = name;
		}

		@Override
		public String getSerializedName() {
			return name;
		}
	}

	public static final MapCodec<InfernalGateBlock> CODEC = simpleCodec(InfernalGateBlock::new);
	public static final EnumProperty<Group> GROUP = EnumProperty.create("group", Group.class);

	public InfernalGateBlock(BlockBehaviour.Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(GROUP, Group.THRONE));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(GROUP);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (!level.isClientSide() && state.getValue(GROUP) != Group.SECRET) {
			player.displayClientMessage(Component.translatable("block.projecthero.infernal_gate." + state.getValue(GROUP).getSerializedName())
					.withStyle(s -> s.withColor(0xFF6A2A)), true);
		}
		return state.getValue(GROUP) == Group.SECRET ? InteractionResult.PASS : InteractionResult.SUCCESS;
	}

	/** Opens every {@code group} gate within {@code radius} of {@code center}. Returns how many blocks opened. */
	public static int open(ServerLevel level, BlockPos center, Group group, int radius) {
		int n = 0;
		for (BlockPos p : BlockPos.betweenClosed(center.offset(-radius, -8, -radius), center.offset(radius, 8, radius))) {
			BlockState s = level.getBlockState(p);
			if (s.is(HellGateBlocks.GATE) && s.getValue(GROUP) == group) {
				level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
				level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.02);
				level.sendParticles(ParticleTypes.LARGE_SMOKE, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 2, 0.3, 0.3, 0.3, 0.01);
				n++;
			}
		}
		if (n > 0) {
			level.playSound(null, center, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1.5f, 0.5f);
			level.playSound(null, center, SoundEvents.BLAZE_SHOOT, SoundSource.BLOCKS, 1.0f, 0.4f);
		}
		return n;
	}
}
