package com.projecthero.mod.ghostgalleon.item;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * v0.18.7 Ghost Galleon: the <b>Cursed Doubloon</b>, the ghost captain's own coin (his drop, with the last log page). Right-click to
 * pay the drowned man's toll -- {@link #TOLL} health, never below {@link #MIN_HEALTH_AFTER} -- for {@link #DURATION_TICKS} of
 * Conduit Power (breathe, see and mine underwater) and Dolphin's Grace. {@link #COOLDOWN_TICKS} cooldown. Made for the underwater
 * dungeons.
 */
public class CursedDoubloonItem extends Item {
	public static final float TOLL = 4.0f;
	public static final float MIN_HEALTH_AFTER = 1.0f;
	public static final int DURATION_TICKS = 20 * 60 * 5;
	public static final int COOLDOWN_TICKS = 20 * 60 * 2;

	public CursedDoubloonItem(Properties props) {
		super(props);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!level.isClientSide()) {
			if (!pay(player)) {
				player.displayClientMessage(Component.translatable("item.projecthero.cursed_doubloon.too_weak").withStyle(ChatFormatting.DARK_AQUA), true);
				return InteractionResultHolder.fail(stack);
			}
			player.getCooldowns().addCooldown(this, COOLDOWN_TICKS);
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
	}

	/** Pays the toll and grants the blessing (server). False when the player is too weak to pay. */
	public static boolean pay(Player player) {
		if (!player.getAbilities().instabuild) {
			if (player.getHealth() - TOLL < MIN_HEALTH_AFTER) {
				return false;
			}
			player.setHealth(player.getHealth() - TOLL);
		}
		player.addEffect(new MobEffectInstance(MobEffects.CONDUIT_POWER, DURATION_TICKS, 0, false, true));
		player.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, DURATION_TICKS, 0, false, true));
		if (player.level() instanceof ServerLevel server) {
			server.playSound(null, player.blockPosition(), SoundEvents.ELDER_GUARDIAN_CURSE, SoundSource.PLAYERS, 0.35f, 1.4f);
			server.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 0.6f);
			server.sendParticles(ParticleTypes.SOUL, player.getX(), player.getY() + 1.0, player.getZ(), 16, 0.4, 0.6, 0.4, 0.02);
			server.sendParticles(ParticleTypes.NAUTILUS, player.getX(), player.getY() + 1.4, player.getZ(), 30, 0.6, 0.6, 0.6, 0.6);
		}
		player.displayClientMessage(Component.translatable("item.projecthero.cursed_doubloon.paid").withStyle(ChatFormatting.DARK_AQUA), true);
		return true;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("item.projecthero.cursed_doubloon.tooltip").withStyle(ChatFormatting.GRAY));
		tooltip.add(Component.translatable("projecthero.hideout.artifact.from", Component.translatable("structure.projecthero.ghost_galleon"))
				.withStyle(ChatFormatting.DARK_GRAY));
	}
}
