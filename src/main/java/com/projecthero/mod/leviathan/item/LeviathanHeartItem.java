package com.projecthero.mod.leviathan.item;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 relic (Leviathan's Graveyard): <b>the Leviathan's Heart</b> -- the boss's reawakened heart, still beating,
 * wrapped in coral and bone. Legendary.
 * <ul>
 * <li>Carried anywhere in the inventory, in water: Conduit Power and Dolphin's Grace (refreshed every second).</li>
 * <li>Use it: <b>Abyssal Surge</b> -- a maelstrom bursts round you, dragging every hostile within {@link #SURGE_RADIUS}
 * in toward you and hitting them for {@link #SURGE_DAMAGE} with Slowness II; then it rests {@link #COOLDOWN} ticks.</li>
 * </ul>
 * Not a power: no keys, no meter.
 */
public class LeviathanHeartItem extends Item {
	public static final double SURGE_RADIUS = 9.0;
	public static final float SURGE_DAMAGE = 8.0f;
	public static final int COOLDOWN = 600;

	public LeviathanHeartItem(Properties props) {
		super(props);
	}

	/** Once a second from the server tick: a carrier in water gets the deep's blessings. */
	public static void blessCarrier(ServerPlayer player) {
		if (!player.isInWater() || !carries(player)) {
			return;
		}
		player.addEffect(new MobEffectInstance(MobEffects.CONDUIT_POWER, 60, 0, true, true, true));
		player.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 60, 0, true, true, true));
	}

	public static boolean carries(Player player) {
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			if (player.getInventory().getItem(i).getItem() instanceof LeviathanHeartItem) {
				return true;
			}
		}
		return false;
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level instanceof ServerLevel server) {
			surge(server, player);
			player.getCooldowns().addCooldown(this, COOLDOWN);
		}
		return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
	}

	/** Abyssal Surge round {@code player}. Returns how many hostiles it caught. */
	public static int surge(ServerLevel level, Player player) {
		Vec3 c = player.position();
		level.playSound(null, c.x, c.y, c.z, SoundEvents.CONDUIT_ACTIVATE, SoundSource.PLAYERS, 1.6f, 0.7f);
		level.playSound(null, c.x, c.y, c.z, SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 1.6f, 0.8f);
		for (int arm = 0; arm < 4; arm++) {
			for (int i = 0; i < 18; i++) {
				double r = 1 + i * SURGE_RADIUS / 18, a = arm * Math.PI / 2 - r * 0.35;
				level.sendParticles(i % 2 == 0 ? ParticleTypes.GLOW : ParticleTypes.SPLASH, c.x + Math.cos(a) * r, c.y + 0.4, c.z + Math.sin(a) * r, 2,
						0.1, 0.1, 0.1, 0.02);
			}
		}
		int n = 0;
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(SURGE_RADIUS),
				e -> e != player && e.isAlive() && e instanceof Enemy && e.distanceToSqr(player) <= SURGE_RADIUS * SURGE_RADIUS)) {
			e.hurt(level.damageSources().playerAttack(player), SURGE_DAMAGE);
			e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1), player);
			Vec3 in = c.subtract(e.position()).multiply(1, 0, 1);
			if (in.lengthSqr() > 1.0e-4) {
				in = in.normalize().scale(Math.min(1.2, Math.sqrt(e.distanceToSqr(player)) * 0.18));
				e.push(in.x, 0.15, in.z);
				e.hurtMarked = true;
			}
			n++;
		}
		return n;
	}

	@Override
	public boolean isFoil(ItemStack stack) {
		return true;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
		lines.add(Component.translatable("item.projecthero.leviathan_heart.hint").withStyle(ChatFormatting.GRAY));
		lines.add(Component.translatable("item.projecthero.leviathan_heart.use").withStyle(ChatFormatting.GRAY));
		lines.add(Component.translatable("item.projecthero.leviathan_heart.note").withStyle(ChatFormatting.DARK_GRAY));
	}
}
