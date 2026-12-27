package com.projecthero.mod.incursion;

import java.util.List;

import com.projecthero.mod.doctordoom.DoomFx;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * v0.18.11: the <b>Latverian Shard</b> Heliodor drops. It will open the way to Latveria and to the other Earth; neither is in the game yet,
 * so for now it says so and leads nowhere. It is never used up.
 */
public final class LatverianShardItem extends Item {
	public LatverianShardItem(Properties p) {
		super(p);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player instanceof ServerPlayer p) {
			p.getCooldowns().addCooldown(this, 60);
			p.sendSystemMessage(Component.translatable("message.projecthero.latverian_shard.vision").withStyle(ChatFormatting.GREEN, ChatFormatting.ITALIC));
			p.sendSystemMessage(Component.translatable("message.projecthero.latverian_shard.not_yet").withStyle(ChatFormatting.GRAY));
			DoomFx.forced(p.serverLevel(), DoomFx.GREEN, p.position().add(p.getLookAngle().scale(0.8)).add(0, 1.3, 0), 14, 0.25, 0.02);
			DoomFx.sound(p.serverLevel(), p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1f, 0.6f);
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("item.projecthero.latverian_shard.hint").withStyle(ChatFormatting.GREEN));
		tooltip.add(Component.translatable("item.projecthero.latverian_shard.hint2").withStyle(ChatFormatting.GRAY));
	}

	@Override
	public boolean isFoil(ItemStack stack) {
		return true;
	}
}
