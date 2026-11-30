package com.projecthero.mod.ironman.item;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.item.ModDataComponents;

import net.minecraft.ChatFormatting;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * v0.17.7 (user: "remove every instance of it") -- the <b>retired</b> portable-form items: the Mk VI briefcase
 * ({@code mark_v_suitcase}), the Mk VII backpack ({@code centurion_backpack}), the Mk VIII thruster pack
 * ({@code space_thruster_pack}) and the Mk IX heat case ({@code mark_9_heat_case}). The forms, their deploy / fold, packing,
 * platform store, recipes, HUD and pages are gone; the ids stay registered only so a stack saved in an old world still loads
 * (the Black Panther legacy-suit pattern, {@code PantherLegacySuitItem}): no recipe, not in the creative tab, hidden from JEI.
 *
 * <p>The moment one is in a player's inventory (armour / offhand slots too) -- picked up, taken out of a chest, or already
 * there when the world loads -- it turns into the suit's four armour pieces ({@link #convert}): the real stacks it held, each
 * stamped with the integrity and energy the pack carried (a never-used crafted pack gives a fresh suit). The first piece takes
 * the pack's own slot, the rest go into the inventory, else drop at the player's feet. Nothing is lost or duplicated: the pack
 * stack is cleared in the same tick its pieces are handed over.
 */
public class RetiredSuitFormItem extends Item {
	private final String suitId;

	public RetiredSuitFormItem(Properties properties, String suitId) {
		super(properties);
		this.suitId = suitId;
	}

	/** The suit this retired pack held. */
	public String suitId() {
		return suitId;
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
		tooltip.add(Component.translatable("item.projecthero.retired_suit_form.hint").withStyle(ChatFormatting.GRAY));
	}

	/**
	 * The four armour pieces {@code stack} stands for: its held stacks (or a fresh suit for a never-used one), each stamped
	 * with the integrity / energy the pack carried. Empty for anything that is not a retired pack.
	 */
	public static List<ItemStack> pieces(ItemStack stack) {
		List<ItemStack> out = new ArrayList<>();
		if (!(stack.getItem() instanceof RetiredSuitFormItem form)) {
			return out;
		}
		String suit = form.suitId;
		if (SuitcaseContents.isLegacyEmpty(stack)) {
			for (ArmorItem.Type t : new ArmorItem.Type[] { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS,
					ArmorItem.Type.BOOTS }) {
				Item piece = IronManItems.armor(suit, t);
				if (piece != null) {
					out.add(new ItemStack(piece));
				}
			}
		} else {
			for (ItemStack s : SuitcaseContents.nonEmpty(stack)) {
				out.add(s.copy());
			}
		}
		Float integrity = stack.get(ModDataComponents.SUIT_INTEGRITY);
		Float energy = stack.get(ModDataComponents.SUIT_ENERGY);
		if (integrity != null || energy != null) {
			for (ItemStack piece : out) {
				if (piece.getItem() instanceof IronManArmorItem) {
					IronManEnergy.stampStack(piece, energy != null ? energy : IronManEnergy.stackEnergy(piece, suit),
							integrity != null ? integrity : IronManEnergy.stackIntegrity(piece, suit));
				}
			}
		}
		return out;
	}

	/** Convert every retired pack {@code player} carries (main inventory, armour, offhand). Returns how many were converted. */
	public static int convertAll(ServerPlayer player) {
		Inventory inv = player.getInventory();
		int n = 0;
		for (NonNullList<ItemStack> list : List.of(inv.items, inv.armor, inv.offhand)) {
			for (int i = 0; i < list.size(); i++) {
				if (list.get(i).getItem() instanceof RetiredSuitFormItem) {
					convert(player, list, i);
					n++;
				}
			}
		}
		if (n > 0) {
			inv.setChanged();
			player.displayClientMessage(Component.translatable("message.projecthero.ironman.retired_form_unpacked")
					.withStyle(ChatFormatting.AQUA), true);
		}
		return n;
	}

	/** Swap the retired pack in {@code list[index]} for its pieces (the first in its place, the rest into the inventory / dropped). */
	private static void convert(ServerPlayer player, NonNullList<ItemStack> list, int index) {
		ItemStack pack = list.get(index);
		List<ItemStack> pieces = new ArrayList<>();
		for (int k = 0; k < pack.getCount(); k++) {
			pieces.addAll(pieces(pack));
		}
		list.set(index, ItemStack.EMPTY);
		boolean mainInventory = list == player.getInventory().items;
		for (ItemStack piece : pieces) {
			if (mainInventory && list.get(index).isEmpty()) {
				list.set(index, piece);
			} else if (!player.getInventory().add(piece)) {
				player.drop(piece, false);
			}
		}
	}
}
