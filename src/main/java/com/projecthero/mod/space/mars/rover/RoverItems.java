package com.projecthero.mod.space.mars.rover;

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

/** v0.18.2: the Mars Rover's parts and its beacon. */
public final class RoverItems {
	private RoverItems() {
	}

	/** An item with a line of help under its name. */
	public static class Described extends Item {
		public Described(Properties p) {
			super(p);
		}

		@Override
		public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
			lines.add(Component.translatable(getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY));
		}
	}

	/** Calls your rover to you. Not used up. */
	public static final class Beacon extends Described {
		Beacon(Properties p) {
			super(p);
		}

		@Override
		public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
			if (player instanceof ServerPlayer p) {
				String no = Rovers.call(p);
				if (no != null) {
					Rovers.say(p, ChatFormatting.RED, "call." + no);
				} else {
					Rovers.say(p, ChatFormatting.GREEN, "call.done");
					p.getCooldowns().addCooldown(this, 200);
				}
			}
			return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
		}
	}
}
