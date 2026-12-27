package com.projecthero.mod.incursion.other;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** v0.18.11: a piece of the Superior Spider-Man's suit. Somebody with the Spider-Man power has three Spider-Bots while they wear all four ({@code SuperiorGear}). */
public class SuperiorSuitItem extends ArmorItem {
	public SuperiorSuitItem(Holder<ArmorMaterial> material, Type type, Properties p) {
		super(material, type, p);
	}

	public static boolean whole(Player p) {
		for (EquipmentSlot s : new EquipmentSlot[] { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET }) {
			if (!(p.getItemBySlot(s).getItem() instanceof SuperiorSuitItem)) {
				return false;
			}
		}
		return true;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("item.projecthero.superior_suit.hint").withStyle(ChatFormatting.GRAY));
		tooltip.add(Component.translatable("item.projecthero.superior_suit.hint2").withStyle(ChatFormatting.RED));
	}
}
