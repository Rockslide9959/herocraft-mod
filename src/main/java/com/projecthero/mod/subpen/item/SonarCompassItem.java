package com.projecthero.mod.subpen.item;

import java.util.List;


import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * v0.18.7: the <b>Sonar Compass</b> -- Commander Varga's wrist sonar (his guaranteed drop). Right-click pings: every
 * hostile within {@link #RANGE} glows for {@link #GLOW_TICKS} (through walls), the action bar counts the contacts, and
 * underwater the ping also gives Conduit Power for {@link #CONDUIT_TICKS}. Recharges in {@link #COOLDOWN}.
 */
public class SonarCompassItem extends Item {
	public static final double RANGE = 48.0;
	public static final int GLOW_TICKS = 200;
	public static final int CONDUIT_TICKS = 400;
	public static final int COOLDOWN = 600;

	public SonarCompassItem(Properties props) {
		super(props);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level instanceof ServerLevel server) {
			int n = ping(server, player);
			player.displayClientMessage(Component.translatable("item.projecthero.sonar_compass.ping", n).withStyle(ChatFormatting.AQUA), true);
			player.getCooldowns().addCooldown(this, COOLDOWN);
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
	}

	/** One ping from {@code player}. Returns how many hostiles it lit up. */
	public static int ping(ServerLevel level, Player player) {
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 1.2f, 0.5f);
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.CONDUIT_AMBIENT_SHORT, SoundSource.PLAYERS, 1.4f, 1.4f);
		List<LivingEntity> found = level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(RANGE),
				e -> e instanceof Enemy && e.isAlive() && e.distanceToSqr(player) <= RANGE * RANGE);
		for (LivingEntity e : found) {
			e.addEffect(new MobEffectInstance(MobEffects.GLOWING, GLOW_TICKS, 0), player);
		}
		if (player.isInWater()) {
			player.addEffect(new MobEffectInstance(MobEffects.CONDUIT_POWER, CONDUIT_TICKS, 0, true, true));
		}
		for (int k = 0; k < 32; k++) {
			double a = k * Math.PI * 2 / 32;
			level.sendParticles(net.minecraft.core.particles.ParticleTypes.NAUTILUS, player.getX() + Math.cos(a) * 2.5, player.getY() + 1.0,
					player.getZ() + Math.sin(a) * 2.5, 1, 0, 0, 0, 0.0);
		}
		return found.size();
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.translatable("item.projecthero.sonar_compass.desc").withStyle(ChatFormatting.GRAY)); // the global TooltipWrap guard wraps it
	}
}
