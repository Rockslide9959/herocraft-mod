package com.projecthero.mod.space.item;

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
 * v0.17.7 space travel: the Helium-3 Canister. Right-click while wearing an Iron Man suit and its reactor takes
 * {@link #REFILL_FRACTION} of the suit's capacity (one canister used). It also refills an Oxygen Tank in the crafting grid.
 */
public class Helium3CanisterItem extends Item {
	/** Share of the worn suit's energy capacity one canister restores. */
	public static final float REFILL_FRACTION = 0.25f;

	public Helium3CanisterItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		String suit = IronManArmor.wornSuitId(player);
		if (suit == null || !IronManEnergy.real(suit)) {
			if (!level.isClientSide) {
				player.displayClientMessage(Component.translatable("item.projecthero.helium3_canister.no_suit").withStyle(ChatFormatting.GRAY), true);
			}
			return InteractionResultHolder.fail(stack);
		}
		if (player instanceof ServerPlayer sp) {
			float cap = IronManEnergy.capacity(suit);
			if (IronManEnergy.energy(sp, suit) >= cap - 0.5f) {
				sp.displayClientMessage(Component.translatable("item.projecthero.helium3_canister.full").withStyle(ChatFormatting.GRAY), true);
				return InteractionResultHolder.fail(stack);
			}
			IronManEnergy.addEnergy(sp, suit, cap * REFILL_FRACTION);
			level.playSound(null, sp.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.6f, 1.6f);
			sp.displayClientMessage(Component.translatable("item.projecthero.helium3_canister.used",
					Math.round(IronManEnergy.energyFraction(sp, suit) * 100)).withStyle(ChatFormatting.AQUA), true);
			stack.consume(1, sp);
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable("item.projecthero.helium3_canister.desc").withStyle(ChatFormatting.GRAY));
	}
}
