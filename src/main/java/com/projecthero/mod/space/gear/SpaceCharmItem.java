package com.projecthero.mod.space.gear;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** v0.17.7 space phase 3: a charm whose effect is its off-hand attribute modifiers, with a grey description line. */
public class SpaceCharmItem extends Item {
	private final String id;

	public SpaceCharmItem(Properties properties, String id) {
		super(properties);
		this.id = id;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable("item.projecthero." + id + ".desc").withStyle(ChatFormatting.GRAY));
	}
}
