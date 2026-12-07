package com.projecthero.mod.space.moonfolk;

import java.util.List;

import com.projecthero.mod.space.village.MoonVillageSounds;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/** v0.18.2: the Bone Horn. It sounds anywhere; blown at the bottom of a Maw it reaches {@link MoonMaw#onHorn}. Never used up. */
public class BoneHornItem extends Item {
	public static final int COOLDOWN = 20 * 8;

	public BoneHornItem(Properties props) {
		super(props);
	}

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity user) {
		return 50;
	}

	@Override
	public UseAnim getUseAnimation(ItemStack stack) {
		return UseAnim.TOOT_HORN;
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		player.startUsingItem(hand);
		player.getCooldowns().addCooldown(this, COOLDOWN);
		level.playSound(player, player, MoonVillageSounds.HORN, SoundSource.RECORDS, 4f, 1f);
		if (player instanceof ServerPlayer sp) {
			BlockPos maw = MoonMaw.bottom(sp.serverLevel(), sp.blockPosition());
			if (maw != null) {
				MoonMaw.onHorn(sp.serverLevel(), maw, sp);
			}
		}
		return InteractionResultHolder.consume(stack);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable("item.projecthero.bone_horn.desc").withStyle(ChatFormatting.GRAY));
	}
}
