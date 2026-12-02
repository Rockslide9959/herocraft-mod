package com.projecthero.mod.cyborg.item;

import java.util.List;

import com.projecthero.mod.cyborg.CyborgOrigin;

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
 * v0.17.7 Cyborg revamp (user): the <b>Crude Mother Box</b> -- a crude, unstable copy, easy to make mid-game (4 iron blocks, 4
 * redstone blocks, a diamond block). Used at any health it blows up in your hands and rebuilds you as Cyborg
 * ({@link CyborgOrigin}). The rare raid Mother Box keeps its own way (on 4 hearts or less).
 */
public class CrudeMotherBoxItem extends Item {
	public CrudeMotherBoxItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack held = player.getItemInHand(hand);
		if (level.isClientSide || !(player instanceof ServerPlayer sp)) {
			return InteractionResultHolder.success(held);
		}
		if (!CyborgOrigin.begin(sp)) {
			return InteractionResultHolder.fail(held);
		}
		if (!sp.getAbilities().instabuild) {
			held.shrink(1);
		}
		return InteractionResultHolder.consume(held);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("item.projecthero.crude_mother_box.hint").withStyle(ChatFormatting.GRAY));
		tooltip.add(Component.translatable("item.projecthero.crude_mother_box.warning").withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC));
	}
}
