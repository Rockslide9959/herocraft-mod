package com.projecthero.mod.incursion.other;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

/**
 * v0.18.11: the four-arm backpack. Right-click puts it on or takes it off; it stays in the inventory and works from there ({@code SuperiorGear}), so
 * it goes over any armour, suit or power.
 */
public class SuperiorArmsItem extends Item {
	private static final String WORN = "SuperiorArmsWorn";

	public SuperiorArmsItem(Properties p) {
		super(p);
	}

	public static boolean worn(ItemStack s) {
		return s.getItem() instanceof SuperiorArmsItem && s.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getBoolean(WORN);
	}

	static void wear(ItemStack s, boolean on) {
		CustomData.update(DataComponents.CUSTOM_DATA, s, (CompoundTag t) -> {
			if (on) {
				t.putBoolean(WORN, true);
			} else {
				t.remove(WORN);
			}
		});
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!level.isClientSide) {
			boolean on = !worn(stack);
			for (int i = 0; i < player.getInventory().getContainerSize(); i++) { // only one at a time
				if (worn(player.getInventory().getItem(i))) {
					wear(player.getInventory().getItem(i), false);
				}
			}
			wear(stack, on);
			player.getCooldowns().addCooldown(this, 20);
			level.playSound(null, player.blockPosition(), on ? SoundEvents.ARMOR_EQUIP_NETHERITE.value() : SoundEvents.PISTON_CONTRACT, SoundSource.PLAYERS, 1, on ? 1.2f : 1.5f);
			player.displayClientMessage(Component.translatable(on ? "message.projecthero.superior_arms.on" : "message.projecthero.superior_arms.off").withStyle(ChatFormatting.RED), true);
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable(worn(stack) ? "item.projecthero.superior_arms.worn" : "item.projecthero.superior_arms.put_on").withStyle(ChatFormatting.RED));
		tooltip.add(Component.translatable("item.projecthero.superior_arms.hint").withStyle(ChatFormatting.GRAY));
	}

	@Override
	public boolean isFoil(ItemStack stack) {
		return worn(stack);
	}
}
