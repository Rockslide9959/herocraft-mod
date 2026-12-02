package com.projecthero.mod.ironman.gear;

import java.util.List;

import com.projecthero.mod.ironman.item.IronManItems;

import net.minecraft.ChatFormatting;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * v0.17.7 (user: "for now only have the micro repeater implant please"): the retired Stark Glasses and Colantotte Bracelets. Their
 * ids stay registered so old saves load; no recipe, not in the creative tab, hidden from JEI. Any one of them turns into a pair of
 * Subdermal Micro-Repeaters -- the gear that now does their job (suit calling, Protocol Phoenix) -- the moment it is in a player's
 * inventory (main, armour or offhand), worn in the Stark Gear slot ({@link StarkGear#tick}), or picked up out of a container.
 * One for one, so nobody who could call a suit loses that. (The RetiredSuitFormItem pattern.)
 */
public class RetiredGearItem extends Item {
	public RetiredGearItem(Properties properties) {
		super(properties);
	}

	/** What a retired item becomes. */
	public static ItemStack refund() {
		return new ItemStack(IronManItems.MICRO_REPEATERS);
	}

	@Override
	public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
		if (!level.isClientSide() && entity instanceof ServerPlayer player) {
			convertAll(player);
		}
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		if (!level.isClientSide() && player instanceof ServerPlayer sp) {
			convertAll(sp);
		}
		return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide());
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("item.projecthero.retired_gear.hint").withStyle(ChatFormatting.GRAY));
	}

	/** Convert every retired gear item {@code player} carries into Micro-Repeaters (one each). Returns how many. */
	public static int convertAll(ServerPlayer player) {
		Inventory inv = player.getInventory();
		int n = 0;
		for (NonNullList<ItemStack> list : List.of(inv.items, inv.armor, inv.offhand)) {
			for (int i = 0; i < list.size(); i++) {
				ItemStack s = list.get(i);
				if (s.getItem() instanceof RetiredGearItem) {
					list.set(i, refund());
					n += s.getCount();
				}
			}
		}
		if (n > 0) {
			inv.setChanged();
			tellRefunded(player);
		}
		return n;
	}

	static void tellRefunded(ServerPlayer player) {
		player.displayClientMessage(Component.translatable("message.projecthero.ironman.retired_gear_refunded")
				.withStyle(ChatFormatting.AQUA), true);
	}
}
