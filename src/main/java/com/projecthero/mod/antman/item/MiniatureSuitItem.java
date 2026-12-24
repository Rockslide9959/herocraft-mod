package com.projecthero.mod.antman.item;

import java.util.List;

import com.projecthero.mod.antman.AntManSuitUp;
import com.projecthero.mod.antman.data.AntManState;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;

/**
 * v0.18.11 round 10 (user: "H shrinks the suit into a miniature version of the suit model that the player can right click and it
 * gets equipped onto the players body with the suitup animation"): a whole Ant-Man suit shrunk down. It holds the four pieces it
 * was made from in {@link DataComponents#CONTAINER} (enchantments, wear and names kept); one with nothing inside (the creative tab)
 * is a fresh set. Drawn as a little 3D suit everywhere ({@code MiniatureSuitRenderer}). Right-click: {@link AntManSuitUp#unpack}.
 */
public class MiniatureSuitItem extends Item {
	private final int suit;

	public MiniatureSuitItem(int suit, Properties properties) {
		super(properties);
		this.suit = suit;
	}

	public int suit() {
		return suit;
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!level.isClientSide && player instanceof ServerPlayer sp) {
			AntManSuitUp.unpack(sp, hand);
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	/** The pieces inside (empty for a fresh one). */
	public static List<ItemStack> contents(ItemStack stack) {
		ItemContainerContents c = stack.get(DataComponents.CONTAINER);
		if (c == null) {
			return List.of();
		}
		java.util.List<ItemStack> out = new java.util.ArrayList<>();
		for (ItemStack st : c.nonEmptyItems()) {
			out.add(st.copy());
		}
		return out;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable(suit == AntManState.SUIT_SCOTT ? "item.projecthero.scott_lang_ant_man_miniature.tooltip"
				: "item.projecthero.hank_pym_ant_man_miniature.tooltip").withStyle(ChatFormatting.GRAY));
		tooltip.add(Component.translatable("item.projecthero.ant_man_miniature.use").withStyle(ChatFormatting.RED));
		List<ItemStack> in = contents(stack);
		if (!in.isEmpty()) {
			for (ItemStack piece : in) {
				Component name = piece.getHoverName();
				int left = piece.getMaxDamage() - piece.getDamageValue();
				tooltip.add(Component.literal(" - ").append(name).append(piece.isDamageableItem()
						? Component.literal(" (" + left + "/" + piece.getMaxDamage() + ")") : Component.empty()).withStyle(ChatFormatting.DARK_GRAY));
			}
		}
	}

	@Override
	public boolean isFoil(ItemStack stack) {
		for (ItemStack piece : contents(stack)) {
			if (piece.isEnchanted()) {
				return true;
			}
		}
		return super.isFoil(stack);
	}
}
