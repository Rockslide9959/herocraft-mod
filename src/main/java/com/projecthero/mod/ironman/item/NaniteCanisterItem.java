package com.projecthero.mod.ironman.item;

import java.util.List;

import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.nanite.Nanites;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** v0.18.11 Era IV: right-click in a nanotech suit and it is whole again, in the middle of a fight too. */
public class NaniteCanisterItem extends Item {
	public static final int COOLDOWN_TICKS = 300;

	public NaniteCanisterItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!(player instanceof ServerPlayer p)) {
			return InteractionResultHolder.consume(stack);
		}
		String suit = Nanites.worn(p);
		if (suit == null) {
			Nanites.say(p, "no_suit");
			return InteractionResultHolder.fail(stack);
		}
		if (Nanites.add(p, IronManEnergy.maxIntegrity(suit)) <= 0f) {
			Nanites.say(p, "already_full");
			return InteractionResultHolder.fail(stack);
		}
		p.serverLevel().sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + 1, p.getZ(), 30, 0.4, 0.7, 0.4, 0.1);
		IronManSounds.play(p, IronManSounds.CASE_UNFOLD, 0.9f, 1.5f);
		Nanites.say(p, "filled");
		p.getCooldowns().addCooldown(this, COOLDOWN_TICKS);
		stack.consume(1, p);
		return InteractionResultHolder.consume(stack);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("item.projecthero.nanite_canister.hint").withStyle(ChatFormatting.GRAY));
	}
}
