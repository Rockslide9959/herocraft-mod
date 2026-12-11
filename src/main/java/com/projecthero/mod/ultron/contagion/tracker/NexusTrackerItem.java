package com.projecthero.mod.ultron.contagion.tracker;

import java.util.List;
import java.util.function.BiConsumer;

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
 * v0.18.4 Nexus Tracker: a handheld scanner. Held in either hand it shows one Nexus (marker, edge arrow, distance line --
 * drawn by the client's {@code NexusTrackerHud}). Right-click = the next Nexus, Sneak + right-click = back to the nearest.
 * The targeting itself is client-side ({@link NexusTargetLock}) from the positions the server syncs ({@link NexusTracker}).
 */
public class NexusTrackerItem extends Item {
	/** Set by the client: (player, sneaking) on right-click. The server side does nothing. */
	public static BiConsumer<Player, Boolean> clientUse = (p, s) -> {
	};

	public NexusTrackerItem(Properties props) {
		super(props);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level.isClientSide) {
			clientUse.accept(player, player.isShiftKeyDown());
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("item.projecthero.nexus_tracker.hint").withStyle(ChatFormatting.GRAY));
		tooltip.add(Component.translatable("item.projecthero.nexus_tracker.use").withStyle(ChatFormatting.DARK_AQUA));
		tooltip.add(Component.translatable("item.projecthero.nexus_tracker.sneak").withStyle(ChatFormatting.DARK_AQUA));
	}
}
