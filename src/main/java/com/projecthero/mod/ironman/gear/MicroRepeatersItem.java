package com.projecthero.mod.ironman.gear;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * v0.17.7 (user): the <b>Subdermal Micro-Repeaters</b> -- tiny implants under the forearm skin that the suit homes on. Worn only
 * in the Stark Gear slot (Shift + N, or right-click them; swaps with whatever is worn there). With them on, a Mk VI or later suit
 * can be called and builds itself on in twelve parts ({@code ironman.suit.MicroRepeaterCall}). Not used up.
 */
public class MicroRepeatersItem extends Item {
	public MicroRepeatersItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		return wear(level, player, hand, "message.projecthero.micro_repeaters.on");
	}

	/** Right-clicked: into the Stark Gear slot, and what was in it into the hand. */
	static InteractionResultHolder<ItemStack> wear(Level level, Player player, InteractionHand hand, String word) {
		ItemStack held = player.getItemInHand(hand);
		if (level.isClientSide || !(player instanceof ServerPlayer sp)) {
			return InteractionResultHolder.sidedSuccess(held, level.isClientSide);
		}
		ItemStack old = StarkGear.equip(sp, held);
		held.shrink(1);
		sp.displayClientMessage(Component.translatable(word).withStyle(ChatFormatting.AQUA), true);
		if (!old.isEmpty()) {
			if (held.isEmpty()) {
				return InteractionResultHolder.success(old); // swap whatever was worn into the hand
			}
			if (!player.getInventory().add(old)) {
				player.drop(old, false);
			}
		}
		return InteractionResultHolder.success(held);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		// short lines only -- tooltips never wrap on their own
		tooltip.add(Component.translatable("item.projecthero.micro_repeaters.tooltip").withStyle(ChatFormatting.GRAY));
		tooltip.add(Component.translatable("item.projecthero.micro_repeaters.tooltip2").withStyle(ChatFormatting.AQUA));
		tooltip.add(Component.translatable("item.projecthero.micro_repeaters.tooltip3").withStyle(ChatFormatting.AQUA));
		tooltip.add(Component.translatable("item.projecthero.micro_repeaters.tooltip4").withStyle(ChatFormatting.AQUA));
		tooltip.add(Component.translatable("item.projecthero.micro_repeaters.tooltip5").withStyle(ChatFormatting.AQUA));
	}
}
