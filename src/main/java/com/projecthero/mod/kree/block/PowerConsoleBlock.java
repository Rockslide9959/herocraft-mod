package com.projecthero.mod.kree.block;

import com.mojang.serialization.MapCodec;
import com.projecthero.mod.kree.KreeShip;
import com.projecthero.mod.kree.KreeWarshipMod;
import com.projecthero.mod.kree.item.KreeItems;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * v0.18.7: a Kree <b>power console</b>, dead since the crash. Slot a Kree Power Cell into it (use the console holding one)
 * and it wakes, powering down its group's energy-shield doors ({@link KreeShip#consolePowered}). Used empty-handed it says
 * what it needs. Unbreakable.
 */
public class PowerConsoleBlock extends Block {
	public static final MapCodec<PowerConsoleBlock> CODEC = simpleCodec(PowerConsoleBlock::new);
	public static final EnumProperty<ShieldGroup> GROUP = EnergyShieldBlock.GROUP;
	public static final BooleanProperty POWERED = BooleanProperty.create("powered");

	public PowerConsoleBlock(BlockBehaviour.Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(GROUP, ShieldGroup.ENGINE).setValue(POWERED, false));
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(GROUP, POWERED);
	}

	@Override
	protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
			BlockHitResult hit) {
		if (!stack.is(KreeItems.POWER_CELL) || state.getValue(POWERED)) {
			return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
		}
		if (level instanceof ServerLevel server) {
			if (!player.getAbilities().instabuild) {
				stack.shrink(1);
			}
			power(server, pos, state);
		}
		return ItemInteractionResult.sidedSuccess(level.isClientSide());
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level instanceof ServerLevel) {
			String key = state.getValue(POWERED) ? "block.projecthero.kree_power_console.online" : "block.projecthero.kree_power_console.dead";
			player.displayClientMessage(Component.translatable(key).withStyle(s -> s.withColor(KreeWarshipMod.COLOUR)), true);
		}
		return InteractionResult.sidedSuccess(level.isClientSide());
	}

	/** Wakes the console and drops its doors (the cell went in; tests). */
	public static void power(ServerLevel level, BlockPos pos, BlockState state) {
		level.setBlock(pos, state.setValue(POWERED, true), 3);
		level.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.5f, 1.3f);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 20, 0.4, 0.3, 0.4, 0.2);
		KreeShip.consolePowered(level, pos, state.getValue(GROUP));
	}
}
