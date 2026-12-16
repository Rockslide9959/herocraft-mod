package com.projecthero.mod.ghostgalleon.item;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** v0.18.7 Ghost Galleon: a <b>Captain's Log Page</b>. Three of them, used on the Captain's Lock, lift the treasure-room portcullis. */
public class CaptainsLogPageItem extends Item {
	public CaptainsLogPageItem(Properties props) {
		super(props);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("item.projecthero.captains_log_page.tooltip").withStyle(ChatFormatting.GRAY));
	}
}
