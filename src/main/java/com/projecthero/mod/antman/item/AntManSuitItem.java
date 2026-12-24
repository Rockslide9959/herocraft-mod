package com.projecthero.mod.antman.item;

import java.util.List;

import com.projecthero.mod.antman.AntManItems;
import com.projecthero.mod.antman.data.AntManState;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

/**
 * v0.18.11: one piece of an Ant-Man suit. v0.18.11 round 10 (user: "they should get 4 armour pieces like regular armour"): a suit
 * is a helmet, chestplate, leggings and boots, diamond-level, and the power needs all four of one suit worn
 * ({@link AntManItems#suitWorn}). H packs a worn set into a {@link MiniatureSuitItem}.
 *
 * <p>Before round 10 a suit was a single chestplate (the same item id the chestplate keeps). Such a chestplate carries no
 * {@link #SET_TAG}: the first time it ticks in a player's inventory the other three pieces of its suit are handed over (into
 * the inventory, or dropped at the player's feet if it is full) and it is marked, so an old suit is never stuck as one piece.
 */
public class AntManSuitItem extends ArmorItem {
	/** On every piece made since round 10 (and on old chestplates once converted). */
	public static final String SET_TAG = "projecthero_antman_set";

	private final int suit;

	public AntManSuitItem(Holder<ArmorMaterial> material, int suit, Type type, Properties properties) {
		super(material, type, properties);
		this.suit = suit;
	}

	/** {@link AntManState#SUIT_HANK} or {@link AntManState#SUIT_SCOTT}. */
	public int suit() {
		return suit;
	}

	/** A piece made since round 10 (or converted). */
	public static boolean marked(ItemStack stack) {
		CustomData d = stack.get(DataComponents.CUSTOM_DATA);
		return d != null && d.copyTag().getBoolean(SET_TAG);
	}

	public static ItemStack mark(ItemStack stack) {
		CustomData.update(DataComponents.CUSTOM_DATA, stack, t -> t.putBoolean(SET_TAG, true));
		return stack;
	}

	@Override
	public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
		super.inventoryTick(stack, level, entity, slot, selected);
		// v0.18.11: Hank's suit went from diamond to iron durability: a piece worn past iron's maximum is kept at one hit from breaking
		if (!level.isClientSide && stack.isDamageableItem() && stack.getDamageValue() >= stack.getMaxDamage()) {
			stack.setDamageValue(stack.getMaxDamage() - 1);
		}
		if (level.isClientSide || getType() != Type.CHESTPLATE || marked(stack) || !(entity instanceof Player player)) {
			return;
		}
		// a pre-round-10 suit (one chestplate): hand over the rest of the set once
		mark(stack);
		for (Type t : new Type[] { Type.HELMET, Type.LEGGINGS, Type.BOOTS }) {
			ItemStack piece = mark(new ItemStack(AntManItems.piece(suit, t)));
			if (!player.getInventory().add(piece)) {
				player.drop(piece, false);
			}
		}
		player.displayClientMessage(Component.translatable("message.projecthero.antman.converted").withStyle(ChatFormatting.GOLD), false);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		boolean hank = suit == AntManState.SUIT_HANK;
		tooltip.add(Component.translatable(hank ? "item.projecthero.hank_pym_ant_man_suit.tooltip" : "item.projecthero.scott_lang_ant_man_suit.tooltip")
				.withStyle(ChatFormatting.GRAY));
		tooltip.add(Component.translatable(suit == AntManState.SUIT_HANK ? "item.projecthero.ant_man_suit.set_hank" : "item.projecthero.ant_man_suit.set_scott").withStyle(ChatFormatting.DARK_GRAY));
		tooltip.add(Component.translatable("item.projecthero.ant_man_suit.keys").withStyle(ChatFormatting.RED));
		if (hank) {
			tooltip.add(Component.translatable("item.projecthero.hank_pym_ant_man_suit.upgrade").withStyle(ChatFormatting.DARK_GRAY));
		}
	}
}
