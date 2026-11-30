package com.projecthero.mod.space.gear;

import java.util.List;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * v0.17.7 space phase 3: the <b>Helium-3 Reactor Cell</b>. Right-click while wearing an Iron Man suit with a real reactor: that
 * suit's energy capacity rises by {@link Helium3Boost#PER_CELL}, permanently (and the new headroom is filled), up to
 * {@link Helium3Boost#MAX_CELLS} cells per suit. One cell is used.
 */
public class Helium3ReactorCellItem extends Item {
	public Helium3ReactorCellItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		String suit = IronManArmor.wornSuitId(player);
		if (suit == null || !IronManEnergy.real(suit)) {
			if (!level.isClientSide) {
				player.displayClientMessage(Component.translatable("item.projecthero.helium3_reactor_cell.no_suit").withStyle(ChatFormatting.GRAY), true);
			}
			return InteractionResultHolder.fail(stack);
		}
		if (player instanceof ServerPlayer sp) {
			if (!install(sp, suit)) {
				sp.displayClientMessage(Component.translatable("item.projecthero.helium3_reactor_cell.max", Helium3Boost.MAX_CELLS)
						.withStyle(ChatFormatting.GRAY), true);
				return InteractionResultHolder.fail(stack);
			}
			level.playSound(null, sp.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.8f, 1.4f);
			sp.displayClientMessage(Component.translatable("item.projecthero.helium3_reactor_cell.used", Math.round(IronManEnergy.capacity(sp, suit)),
					Helium3Boost.cells(sp, suit), Helium3Boost.MAX_CELLS).withStyle(ChatFormatting.AQUA), true);
			stack.consume(1, sp);
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	/** One cell into {@code suit}: the cap rises and the new headroom is filled. False at the per-suit limit. */
	public static boolean install(ServerPlayer sp, String suit) {
		if (!Helium3Boost.add(sp, suit)) {
			return false;
		}
		IronManEnergy.addEnergy(sp, suit, Helium3Boost.PER_CELL);
		return true;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable("item.projecthero.helium3_reactor_cell.desc", Math.round(Helium3Boost.PER_CELL), Helium3Boost.MAX_CELLS)
				.withStyle(ChatFormatting.GRAY));
	}
}
