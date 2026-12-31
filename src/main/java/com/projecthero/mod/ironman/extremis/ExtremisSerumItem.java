package com.projecthero.mod.ironman.extremis;

import java.util.List;

import com.projecthero.mod.dampener.PowersOff;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.TonyStark;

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

/** v0.18.11 the Extremis Serum: one right-click, for a Tony Stark without a suit on ({@link ExtremisScene}). */
public class ExtremisSerumItem extends Item {
	public ExtremisSerumItem(Properties properties) {
		super(properties);
	}

	/** Why he can't take it now (a {@code message.projecthero.extremis.*} suffix), or null. */
	public static String refusal(ServerPlayer p) {
		return !TonyStark.hasPower(p) ? "not_stark" : Extremis.has(p) ? "already" : PowersOff.off(p) ? "dampened"
				: com.projecthero.mod.ironman.endosym.EndoSymSuit.touches(p) || com.projecthero.mod.ironman.endosym.EndoSymSuit.coming(p) ? "endo_sym" : IronManArmor.wornSuitId(p) != null ? "suit_on" : !p.onGround() ? "ground" : null;
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!(player instanceof ServerPlayer p)) {
			return InteractionResultHolder.consume(stack);
		}
		String why = refusal(p);
		if (why != null) {
			Extremis.say(p, why);
			return InteractionResultHolder.fail(stack);
		}
		if (!ExtremisScene.inject(p)) {
			return InteractionResultHolder.fail(stack);
		}
		stack.consume(1, p);
		return InteractionResultHolder.consume(stack);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("item.projecthero.extremis_serum.hint").withStyle(ChatFormatting.GRAY));
	}
}
