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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * v0.18.7: <b>Breath Coral</b> -- a glowing knot of pale coral growing in the Sunken City's air pockets. Breathing in at it
 * (right-click) fills your lungs: {@link #SECONDS} s of Water Breathing and full air. Unbreakable; there is one in every air
 * dome and both of the palace's air bells, so the city can be crossed dome to dome.
 */
public class BreathCoralBlock extends Block {
	public static final MapCodec<BreathCoralBlock> CODEC = simpleCodec(BreathCoralBlock::new);
	public static final int SECONDS = 45;

	public BreathCoralBlock(BlockBehaviour.Properties props) {
		super(props);
	}

	@Override
	protected MapCodec<? extends Block> codec() {
		return CODEC;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level instanceof ServerLevel server) {
			breathe(server, pos, player);
		}
		return InteractionResult.sidedSuccess(level.isClientSide());
	}

	public static void breathe(ServerLevel level, BlockPos pos, Player player) {
		player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, SECONDS * 20, 0, false, true, true));
		player.setAirSupply(player.getMaxAirSupply());
		level.sendParticles(ParticleTypes.BUBBLE_POP, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 12, 0.4, 0.3, 0.4, 0.02);
		level.playSound(null, pos, SoundEvents.CONDUIT_AMBIENT_SHORT, SoundSource.BLOCKS, 1.0f, 1.4f);
		player.displayClientMessage(Component.translatable("block.projecthero.breath_coral.used", SECONDS).withStyle(c -> c.withColor(AtlantisMod.COLOUR)), true);
	}
}
