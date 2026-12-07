package com.projecthero.mod.spin;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.event.player.UseItemCallback;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * v0.17.3 the Spin: getting the Spin. Since v0.18.2 the <b>Zeppeli Steel Balls</b> ({@code projecthero:zeppeli_steel_balls}) are the prize
 * of the Steel Ball Run quest line ({@code spin.quest}) and nothing else: no chest, dig or trade holds them. A won pair only works for
 * its winner; a pair found before that (unbound) still works for anyone.
 * Right-click it to learn the Spin: the Hero-Tier power {@code spin}, replacing whatever Primary you held (the unique powers
 * gamerule may refuse). The balls become yours, so the item is spent. Random serums never give it ({@code PowerGrants}).
 *
 * <p>The hook looks the item up by id, so this works whichever class registers it.
 */
public final class SpinLearning {
	public static final ResourceLocation ITEM_ID = ProjectHeroMod.id("zeppeli_steel_balls");

	private SpinLearning() {
	}

	/** The registered item, or air if nothing is registered under the id. */
	public static Item item() {
		return BuiltInRegistries.ITEM.get(ITEM_ID);
	}

	public static boolean isBalls(ItemStack stack) {
		Item item = item();
		return item != Items.AIR && stack.is(item);
	}

	public static void initialize() {
		UseItemCallback.EVENT.register((player, level, hand) -> {
			ItemStack stack = player.getItemInHand(hand);
			if (!isBalls(stack)) {
				return InteractionResultHolder.pass(stack);
			}
			if (level.isClientSide()) {
				return Spin.hasPower(player) ? InteractionResultHolder.fail(stack) : InteractionResultHolder.success(stack);
			}
			return learn((ServerPlayer) player, hand) ? InteractionResultHolder.consume(player.getItemInHand(hand))
					: InteractionResultHolder.fail(stack);
		});
	}

	/** Right-click: learn the Spin. False (with the reason) if he already has it or the unique-powers rule refuses. */
	public static boolean learn(ServerPlayer player, InteractionHand hand) {
		if (Spin.hasPower(player)) {
			player.displayClientMessage(Component.translatable("message.projecthero.spin.already").withStyle(ChatFormatting.GRAY), true);
			return false;
		}
		if (com.projecthero.mod.spin.quest.QuestItems.someoneElses(player.getItemInHand(hand), player)) {
			player.displayClientMessage(Component.translatable("message.projecthero.spin_quest.not_yours").withStyle(ChatFormatting.GRAY), true);
			return false;
		}
		// the loot item turns into his two Steel Balls: it leaves the hand first, so ball 0 lands where it was
		ItemStack loot = player.getItemInHand(hand).copy();
		player.setItemInHand(hand, ItemStack.EMPTY);
		if (!Spin.grant(player)) {
			player.setItemInHand(hand, loot);
			return false;
		}
		if (player.getAbilities().instabuild) {
			loot.setCount(1); // creative keeps the loot item
			if (!player.getInventory().add(loot)) {
				player.drop(loot, false, false);
			}
		} else if (loot.getCount() > 1) {
			loot.shrink(1);
			if (!player.getInventory().add(loot)) {
				player.drop(loot, false, false);
			}
		}
		return true;
	}
}
