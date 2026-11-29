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

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level.isClientSide()) {
			return InteractionResultHolder.success(stack);
		}
		if (player instanceof ServerPlayer sp && EraOneAttache.beginUnfold(sp, hand)) {
			return InteractionResultHolder.success(stack);
		}
		return InteractionResultHolder.fail(stack);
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
		} else {
			tooltip.add(Component.translatable("item.projecthero.stark_attache.empty").withStyle(ChatFormatting.GRAY));
		}
		tooltip.add(Component.translatable("item.projecthero.stark_attache.hint").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
	}
}
