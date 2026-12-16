package com.projecthero.mod.coraltemple.item;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * v0.18.7: the <b>Tide Charm</b> -- the Tide Priestess's pendant (she always drops it). Carried anywhere in the inventory:
 * Water Breathing (refreshed every second, so it never runs out) and, while you are in water, Dolphin's Grace (fast
 * swimming). Several charms don't stack.
 */
public class TideCharmItem extends Item {
	public static final int REFRESH = 20;

	public TideCharmItem(Properties props) {
		super(props);
	}

	@Override
	public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
		if (level.isClientSide() || !(entity instanceof Player player) || player.tickCount % REFRESH != 0) {
			return;
		}
		apply(player);
	}

	/** What one refresh gives (test hook too). */
	public static void apply(Player player) {
		player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 320, 0, true, false, true));
		if (player.isInWater()) {
			player.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 60, 0, true, false, true));
		}
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("item.projecthero.tide_charm.tip1").withStyle(ChatFormatting.AQUA));
		tooltip.add(Component.translatable("item.projecthero.tide_charm.tip2").withStyle(ChatFormatting.GRAY));
	}
}
