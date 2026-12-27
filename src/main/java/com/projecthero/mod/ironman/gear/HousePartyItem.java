package com.projecthero.mod.ironman.gear;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * v0.18.11 (user: "I think the house party protocol needs to be a stark gear that gets equipped"): the <b>House Party Protocol</b>, worn in the
 * Stark Gear slot instead of the Micro-Repeaters. With it on, the Armour menu has the button ({@code ironman.suit.HouseParty}). Not used up.
 */
public class HousePartyItem extends Item {
	public HousePartyItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		return MicroRepeatersItem.wear(level, player, hand, "message.projecthero.house_party_protocol.on");
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("item.projecthero.house_party_protocol.tooltip").withStyle(ChatFormatting.GRAY));
		for (int i = 2; i <= 4; i++) {
			tooltip.add(Component.translatable("item.projecthero.house_party_protocol.tooltip" + i).withStyle(ChatFormatting.AQUA));
		}
	}
}
