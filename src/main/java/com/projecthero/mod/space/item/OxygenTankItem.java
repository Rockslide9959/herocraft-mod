package com.projecthero.mod.space.item;

import java.util.List;

import com.projecthero.mod.space.SpaceItems;
import com.projecthero.mod.space.oxygen.SpaceOxygen;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * v0.17.7 space travel: the Oxygen Tank, {@link #CAPACITY} ticks of air (4 minutes). Worn with a Space Helmet it feeds the
 * wearer automatically from anywhere in the inventory; without one, right-click for an emergency breath (refills your own air
 * from the tank). A new tank, or one crafted with Cryo Ice, Frozen Methane or a Helium-3 Canister, is full.
 */
public class OxygenTankItem extends Item {
	public static final int CAPACITY = 20 * 240;

	public OxygenTankItem(Properties properties) {
		super(properties);
	}

	public static int charge(ItemStack stack) {
		Integer v = stack.get(SpaceItems.OXYGEN);
		return v == null ? 0 : Mth.clamp(v, 0, CAPACITY);
	}

	public static void setCharge(ItemStack stack, int ticks) {
		stack.set(SpaceItems.OXYGEN, Mth.clamp(ticks, 0, CAPACITY));
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (charge(stack) <= 0) {
			return InteractionResultHolder.fail(stack);
		}
		if (player instanceof ServerPlayer sp) {
			int took = SpaceOxygen.breatheFromTank(sp, stack);
			if (took <= 0) {
				return InteractionResultHolder.fail(stack);
			}
			level.playSound(null, sp.blockPosition(), SoundEvents.BREWING_STAND_BREW, SoundSource.PLAYERS, 0.5f, 1.8f);
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	@Override
	public boolean isBarVisible(ItemStack stack) {
		return charge(stack) < CAPACITY;
	}

	@Override
	public int getBarWidth(ItemStack stack) {
		return Math.round(13f * charge(stack) / CAPACITY);
	}

	@Override
	public int getBarColor(ItemStack stack) {
		return 0x55C8FF;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
		int s = charge(stack) / 20;
		lines.add(Component.translatable("item.projecthero.oxygen_tank.charge", String.format("%d:%02d", s / 60, s % 60))
				.withStyle(ChatFormatting.AQUA));
		lines.add(Component.translatable("item.projecthero.oxygen_tank.desc").withStyle(ChatFormatting.GRAY));
	}
}
