package com.projecthero.mod.space.gear;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import org.joml.Vector3f;

/**
 * v0.17.7 space phase 3: the <b>Ares Crystal Core</b>, the Ares Colossus's heart. Right-click: <b>Ares' Fury</b> --
 * {@link #FURY_TICKS} of Strength II, Speed I and Resistance I, then a {@link #COOLDOWN_TICKS} cooldown (it is not used up). It is
 * also the centre piece of the Star Alloy Chestplate's recipe.
 */
public class AresCrystalCoreItem extends Item {
	public static final int FURY_TICKS = 15 * 20;
	public static final int COOLDOWN_TICKS = 120 * 20;

	public AresCrystalCoreItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level instanceof ServerLevel server) {
			fury(server, player);
			player.getCooldowns().addCooldown(this, COOLDOWN_TICKS);
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	/** Ares' Fury on {@code player} (public for tests). */
	public static void fury(ServerLevel server, Player player) {
		player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, FURY_TICKS, 1));
		player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, FURY_TICKS, 0));
		player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, FURY_TICKS, 0));
		server.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.0f, 0.7f);
		server.sendParticles(new DustParticleOptions(new Vector3f(1f, 0.2f, 0.15f), 1.6f), player.getX(), player.getY() + 1, player.getZ(), 30, 0.5, 0.8, 0.5,
				0.0);
		player.displayClientMessage(Component.translatable("item.projecthero.ares_crystal_core.used").withStyle(ChatFormatting.RED), true);
	}

	@Override
	public boolean isFoil(ItemStack stack) {
		return true;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable("item.projecthero.ares_crystal_core.desc").withStyle(ChatFormatting.GRAY));
	}
}
