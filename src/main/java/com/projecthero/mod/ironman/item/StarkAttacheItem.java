package com.projecthero.mod.ironman.item;

import java.util.List;

import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.ability.era1.EraOneAttache;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;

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
 * v0.17.7 (user) the Stark attache case: what the Mk III Classic folds into on Shift+C ({@link EraOneAttache}). It holds the
 * four real armour pieces (stamped with the suit's integrity and energy) and its owner; right-click (owner, Tony Stark, no Iron
 * Man armour on) puts the suit back on over 3 s. A red-and-gold 3D case (json item model {@code item/stark_attache}, split down
 * the middle; the fold / unfold animations are {@code client.ironman.Mk3AttacheProp}).
 */
public class StarkAttacheItem extends Item {
	public StarkAttacheItem(Properties properties) {
		super(properties);
	}

	/**
	 * v0.17.7 (user: "match the colours of the mark 5 suitcase to the mark 5 itself"): is this the Mk V's case? Same item and
	 * mechanics -- the suit id in its custom data picks the look (item property {@code projecthero:attache_mk5} -> the
	 * {@code item/stark_attache_mk5} model in the Mk V's stealth gunmetal / red; the fold / unfold prop follows it too).
	 */
	public static boolean isMk5(ItemStack stack) {
		return stack.getItem() instanceof StarkAttacheItem && isMk5Suit(EraOneAttache.suitId(stack));
	}

	/** v0.17.7 (user): does {@code suitId} fold into the Mk V-coloured case? */
	public static boolean isMk5Suit(String suitId) {
		return com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.SUIT.equals(suitId);
	}

	private static ItemStack displayMk3, displayMk5;

	/** v0.17.7 (user): an (empty) display case in {@code suitId}'s colours, for icons and props (never handed to anyone). */
	public static ItemStack display(String suitId) {
		if (isMk5Suit(suitId)) {
			if (displayMk5 == null) {
				displayMk5 = EraOneAttache.makeCase(net.minecraft.core.NonNullList.withSize(SuitcaseContents.SLOTS, ItemStack.EMPTY), null,
						com.projecthero.mod.ironman.ability.era1.EraOneMk5Moves.SUIT);
			}
			return displayMk5;
		}
		if (displayMk3 == null) {
			displayMk3 = new ItemStack(IronManItems.STARK_ATTACHE);
		}
		return displayMk3;
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level.isClientSide()) {
			return InteractionResultHolder.success(stack);
		}
		if (player instanceof ServerPlayer sp && AttacheRepair.use(sp, stack)) { // v0.18.11: broken: iron first
			return InteractionResultHolder.success(stack);
		}
		if (player instanceof ServerPlayer sp && EraOneAttache.beginUnfold(sp, hand)) {
			return InteractionResultHolder.success(stack);
		}
		return InteractionResultHolder.fail(stack);
	}

	/** v0.18.11 (user): Iron Ingots on the cursor, clicked on the case, mend the suit in it. */
	@Override
	public boolean overrideOtherStackedOnMe(ItemStack stack, ItemStack other, net.minecraft.world.inventory.Slot slot, net.minecraft.world.inventory.ClickAction action,
			Player player, net.minecraft.world.entity.SlotAccess access) {
		if (!slot.allowModification(player) || !AttacheRepair.click(player, stack, other, action == net.minecraft.world.inventory.ClickAction.SECONDARY)) {
			return false;
		}
		slot.setChanged();
		return true;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		String suitId = EraOneAttache.suitId(stack);
		IronManSuit suit = suitId == null ? null : IronManSuits.byId(suitId);
		ItemStack ref = EraOneAttache.reference(stack);
		if (suit != null && !ref.isEmpty()) {
			tooltip.add(Component.translatable("item.projecthero.stark_attache.holds", Component.translatable(suit.nameKey()),
					SuitcaseContents.nonEmpty(stack).size()).withStyle(ChatFormatting.GRAY));
			int integ = Math.round(100f * IronManEnergy.stackIntegrity(ref, suitId) / Math.max(1f, suit.maxIntegrity()));
			int en = Math.round(100f * IronManEnergy.stackEnergy(ref, suitId) / Math.max(1f, suit.energyCapacity()));
			tooltip.add(Component.translatable("item.projecthero.suit_crate.status", integ, en).withStyle(ChatFormatting.DARK_AQUA));
			if (AttacheRepair.room(stack) > 0) {
				boolean broken = AttacheRepair.broken(stack);
				tooltip.add(Component.translatable("item.projecthero.stark_attache." + (broken ? "broken" : "iron")).withStyle(broken ? ChatFormatting.RED : ChatFormatting.GRAY));
			}
		} else {
			tooltip.add(Component.translatable("item.projecthero.stark_attache.empty").withStyle(ChatFormatting.GRAY));
		}
		tooltip.add(Component.translatable("item.projecthero.stark_attache.hint").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
	}
}
