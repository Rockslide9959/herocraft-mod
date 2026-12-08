package com.projecthero.mod.wolverine.item;

import java.util.List;

import com.projecthero.mod.wolverine.Wolverine;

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

/** Can't be made any more (the X-Gene replaced it); serums already crafted still work. Anyone can use it; it grants the power with bone claws ({@link Wolverine#grant}). */
public class BoneClawSerumItem extends Item {
	public BoneClawSerumItem(Properties properties) {
		super(properties.stacksTo(1));
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack held = player.getItemInHand(hand);
		if (level.isClientSide() || !(player instanceof ServerPlayer sp)) {
			return InteractionResultHolder.success(held);
		}
		if (Wolverine.hasPower(sp)) {
			sp.displayClientMessage(Component.translatable("message.projecthero.bone_claw_serum.already").withStyle(ChatFormatting.GRAY), true);
			return InteractionResultHolder.fail(held);
		}
		if (!Wolverine.grant(sp, false)) {
			return InteractionResultHolder.fail(held); // unique powers: refused with its own message, the serum is kept
		}
		held.consume(1, sp);
		return InteractionResultHolder.success(held);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("item.projecthero.bone_claw_serum.desc1").withStyle(ChatFormatting.GRAY));
		tooltip.add(Component.translatable("item.projecthero.bone_claw_serum.desc2").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
	}
}
