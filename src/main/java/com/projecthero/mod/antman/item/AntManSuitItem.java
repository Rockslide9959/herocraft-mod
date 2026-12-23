package com.projecthero.mod.antman.item;

import java.util.List;

import com.projecthero.mod.antman.data.AntManState;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * v0.18.11: an Ant-Man suit, worn in the chestplate slot. While it is on the wearer has the Ant-Man kit on top of any Primary
 * ({@code AntMan.tick}); the client draws the whole suit and helmet over the wearer ({@code AntManLayer}).
 */
public class AntManSuitItem extends ArmorItem {
	private final int suit;

	public AntManSuitItem(Holder<ArmorMaterial> material, int suit, Properties properties) {
		super(material, Type.CHESTPLATE, properties);
		this.suit = suit;
	}

	/** {@link AntManState#SUIT_HANK} or {@link AntManState#SUIT_SCOTT}. */
	public int suit() {
		return suit;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		boolean hank = suit == AntManState.SUIT_HANK;
		tooltip.add(Component.translatable(hank ? "item.projecthero.hank_pym_ant_man_suit.tooltip" : "item.projecthero.scott_lang_ant_man_suit.tooltip")
				.withStyle(ChatFormatting.GRAY));
		tooltip.add(Component.translatable("item.projecthero.ant_man_suit.keys").withStyle(ChatFormatting.RED));
		if (hank) {
			tooltip.add(Component.translatable("item.projecthero.hank_pym_ant_man_suit.upgrade").withStyle(ChatFormatting.DARK_GRAY));
		}
	}
}
