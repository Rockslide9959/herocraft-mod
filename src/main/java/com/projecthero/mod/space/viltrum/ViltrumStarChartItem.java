package com.projecthero.mod.space.viltrum;

import java.util.List;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * v0.18.7 the Viltrum Star Chart. Use: a holographic star map opens over the player (client, {@link ViltrumNet.ChartPayload}), Viltrum
 * unlocks in the rocket for them and their squad ({@link ViltrumUnlock#unlock}), and the chart names where the Imperial Arena stands.
 * On Viltrum it points the way to the arena instead. Never used up; 3 s between uses.
 */
public class ViltrumStarChartItem extends Item {
	public static final int COOLDOWN = 60;

	public ViltrumStarChartItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!(player instanceof ServerPlayer p) || !(level instanceof ServerLevel sl)) {
			return InteractionResultHolder.success(stack);
		}
		player.getCooldowns().addCooldown(this, COOLDOWN);
		int fresh = ViltrumUnlock.unlock(p);
		BlockPos arena = ViltrumArena.CENTRE;
		ServerPlayNetworking.send(p, new ViltrumNet.ChartPayload(fresh > 0, arena.getX(), arena.getZ()));
		sl.playSound(null, p.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8f, 1.6f);
		sl.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1f, 0.7f);
		sl.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getEyeY() + 0.6, p.getZ(), 40, 0.9, 0.4, 0.9, 0.02);
		if (level.dimension() == com.projecthero.mod.space.SpaceDimensions.VILTRUM) {
			double dx = arena.getX() + 0.5 - p.getX(), dz = arena.getZ() + 0.5 - p.getZ();
			int dist = (int) Math.round(Math.hypot(dx, dz));
			p.displayClientMessage(Component.translatable("message.projecthero.viltrum.chart_here", dist,
					Component.translatable("message.projecthero.viltrum.dir." + direction(dx, dz))).withStyle(ChatFormatting.GOLD), true);
		} else if (fresh > 0) {
			p.displayClientMessage(Component.translatable("message.projecthero.viltrum.chart_unlocked").withStyle(ChatFormatting.GOLD), false);
			p.displayClientMessage(Component.translatable("message.projecthero.viltrum.chart_arena", arena.getX(), arena.getZ())
					.withStyle(ChatFormatting.GRAY), false);
		} else {
			p.displayClientMessage(Component.translatable("message.projecthero.viltrum.chart_known", arena.getX(), arena.getZ())
					.withStyle(ChatFormatting.GOLD), true);
		}
		return InteractionResultHolder.consume(stack);
	}

	/** One of eight compass words for a flat direction (Minecraft: -Z is north). */
	public static String direction(double dx, double dz) {
		double a = Math.toDegrees(Math.atan2(dx, -dz)); // 0 = north, 90 = east
		String[] names = { "n", "ne", "e", "se", "s", "sw", "w", "nw" };
		return names[(int) Math.floorMod(Math.round(a / 45.0), 8)];
	}

	@Override
	public boolean isFoil(ItemStack stack) {
		return true;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable("item.projecthero.viltrum_star_chart.desc").withStyle(ChatFormatting.GRAY));
		lines.add(Component.translatable("item.projecthero.viltrum_star_chart.squad").withStyle(ChatFormatting.DARK_AQUA));
		lines.add(Component.translatable("item.projecthero.viltrum_star_chart.kept").withStyle(ChatFormatting.GREEN));
	}
}
