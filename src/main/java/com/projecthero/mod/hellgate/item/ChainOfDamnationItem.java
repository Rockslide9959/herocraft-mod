package com.projecthero.mod.hellgate.item;

import java.util.List;

import com.projecthero.mod.hero.power.AbilityHelpers;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 Hell Gate: the <b>Chain of Damnation</b> (Legendary, Mephisto's guaranteed drop) -- a barbed soul-fire chain with a
 * blackened hilt. A netherite-class blade in melee (9 damage). Right-click throws the chain at whatever you look at within
 * {@link #RANGE}: {@link #DAMAGE} + {@link #BURN_SECONDS} s of fire, and it drags a normal-sized foe to you -- or you to a big one
 * (a boss, or anything wider than {@link #BIG_WIDTH} blocks). {@link #COOLDOWN} ticks.
 */
public class ChainOfDamnationItem extends SwordItem {
	public static final double RANGE = 16.0;
	public static final float DAMAGE = 6f;
	public static final int BURN_SECONDS = 4;
	public static final int COOLDOWN = 80;
	public static final float BIG_WIDTH = 1.5f;

	public ChainOfDamnationItem(Tier tier, Properties props) {
		super(tier, props);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!(player instanceof ServerPlayer sp)) {
			return InteractionResultHolder.success(stack);
		}
		LivingEntity target = AbilityHelpers.raycastEntity(sp, RANGE);
		if (target == null || target == player) {
			sp.displayClientMessage(Component.translatable("item.projecthero.chain_of_damnation.miss").withStyle(ChatFormatting.GRAY), true);
			return InteractionResultHolder.fail(stack);
		}
		hook(sp, target);
		sp.getCooldowns().addCooldown(this, COOLDOWN);
		stack.hurtAndBreak(2, sp, LivingEntity.getSlotForHand(hand));
		return InteractionResultHolder.consume(stack);
	}

	/** Throws the chain from {@code p} into {@code target}. Returns true if it landed. */
	public static boolean hook(ServerPlayer p, LivingEntity target) {
		ServerLevel level = p.serverLevel();
		Vec3 from = p.getEyePosition().subtract(0, 0.3, 0);
		Vec3 to = target.position().add(0, target.getBbHeight() * 0.5, 0);
		Vec3 dir = to.subtract(from);
		double len = dir.length();
		dir = dir.normalize();
		for (double s = 0.6; s < len; s += 0.4) {
			Vec3 at = from.add(dir.scale(s));
			level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y, at.z, 1, 0.02, 0.02, 0.02, 0.0);
		}
		level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 1.4f, 0.6f);
		boolean landed = target.hurt(level.damageSources().playerAttack(p), DAMAGE);
		if (!target.fireImmune()) {
			target.igniteForSeconds(BURN_SECONDS);
		}
		boolean big = target.getBbWidth() > BIG_WIDTH || target.getMaxHealth() >= 300f;
		Vec3 flat = to.subtract(p.position()).multiply(1, 0, 1);
		double dist = flat.length();
		if (dist > 1.0e-3) {
			double pull = Math.min(1.6, 0.3 + dist * 0.1);
			Vec3 v = flat.normalize().scale(pull);
			if (big) {
				p.setDeltaMovement(v.x, 0.45, v.z);
				p.hurtMarked = true;
			} else {
				target.setDeltaMovement(-v.x, 0.35, -v.z);
				target.hurtMarked = true;
			}
		}
		return landed;
	}

	@Override
	public boolean isFoil(ItemStack stack) {
		return false;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("item.projecthero.chain_of_damnation.tooltip").withStyle(ChatFormatting.GOLD));
		tooltip.add(Component.translatable("item.projecthero.chain_of_damnation.tooltip2").withStyle(ChatFormatting.GRAY));
	}
}
