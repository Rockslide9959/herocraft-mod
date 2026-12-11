package com.projecthero.mod.saiyan.item;

import java.util.List;

import com.projecthero.mod.saiyan.Saiyan;
import com.projecthero.mod.saiyan.SaiyanForms;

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

/** v0.18.2: right-click to unlock Super Saiyan God without the helpers (v0.18.5: through the ritual's cutscene). Kept if it would do nothing. */
public class DivineKiCoreItem extends Item {
	public DivineKiCoreItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!(player instanceof ServerPlayer p)) {
			return InteractionResultHolder.sidedSuccess(stack, true);
		}
		boolean saiyan = Saiyan.hasPower(p);
		if (!saiyan || SaiyanForms.has(p, SaiyanForms.SSG)) {
			p.displayClientMessage(Component.translatable(saiyan ? "message.projecthero.saiyan.core_known" : "message.projecthero.saiyan.core_not_saiyan")
					.withStyle(ChatFormatting.GRAY), true);
			return InteractionResultHolder.fail(stack);
		}
		// v0.18.5: the Core plays the God ritual's cutscene (no helpers needed); it comes back if the scene is cut short
		ItemStack one = stack.copyWithCount(1);
		if (!com.projecthero.mod.saiyan.scene.GodRitual.playFromCore(p, one)) {
			return InteractionResultHolder.fail(stack);
		}
		stack.consume(1, p);
		return InteractionResultHolder.consume(stack);
	}

	@Override
	public boolean isFoil(ItemStack stack) {
		return true;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("item.projecthero.divine_ki_core.desc1").withStyle(ChatFormatting.GOLD));
		tooltip.add(Component.translatable("item.projecthero.divine_ki_core.desc2").withStyle(ChatFormatting.GRAY));
	}
}
