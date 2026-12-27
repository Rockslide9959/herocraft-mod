package com.projecthero.mod.incursion;

import java.util.List;

import com.projecthero.mod.doctordoom.DoomFx;
import com.projecthero.mod.incursion.latveria.LatveriaDefence;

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
 * v0.18.11: the <b>Latverian Shard</b> Heliodor drops: opens a green portal to the road into Latveria for everybody near, and in Latveria one back to
 * where each of them came from. While the other Earth is on its way, sneaking opens the way there. It is never used up.
 */
public final class LatverianShardItem extends Item {
	public LatverianShardItem(Properties p) {
		super(p);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player instanceof ServerPlayer p) {
			boolean open = player.isShiftKeyDown() || com.projecthero.mod.incursion.other.OtherEarth.here(p) ? com.projecthero.mod.incursion.other.OtherEarth.openWay(p) : LatveriaDefence.openWay(p);
			p.getCooldowns().addCooldown(this, open ? 420 : 40);
			if (!open) {
				p.displayClientMessage(Component.translatable("message.projecthero.latverian_shard.no_way").withStyle(ChatFormatting.GRAY), true);
			}
			DoomFx.forced(p.serverLevel(), DoomFx.GREEN, p.position().add(p.getLookAngle().scale(0.8)).add(0, 1.3, 0), 14, 0.25, 0.02);
			DoomFx.sound(p.serverLevel(), p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1f, 0.6f);
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("item.projecthero.latverian_shard.hint").withStyle(ChatFormatting.GREEN));
		tooltip.add(Component.translatable("item.projecthero.latverian_shard.hint2").withStyle(ChatFormatting.GRAY));
		tooltip.add(Component.translatable("item.projecthero.latverian_shard.hint3").withStyle(ChatFormatting.RED));
	}

	@Override
	public boolean isFoil(ItemStack stack) {
		return true;
	}
}
