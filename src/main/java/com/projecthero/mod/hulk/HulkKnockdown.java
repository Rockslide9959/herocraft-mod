package com.projecthero.mod.hulk;

import com.projecthero.mod.hulk.data.HulkState;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffects;

/**
 * v0.18.11 (user: "Add a revival/incapacitated state, 60 second cooldown on revival; can only be defeated through anti-gamma
 * mechanics"): the Hulk's health ran out. He drops to one knee, can't move, act, heal or be hurt
 * ({@link HulkState#down} is part of {@link Hulk#changing}), and gets back up with half his health. Knocked down again before the
 * revival is ready, {@link HulkConfig.Defeat#secondKnockdown} decides (user: he turns back into Banner). {@link AntiGamma} beats him at the
 * first one: at its top level a knockdown, or a dose while he is already down, goes into {@link Hulk#startDeathFall} instead.
 */
public final class HulkKnockdown {
	/** The last part of a knockdown, in which he is seen getting up. */
	public static final int RISE_TICKS = 24;

	private HulkKnockdown() {
	}

	/** How long a knockdown that starts at {@code now} lasts; 0 = this one beats him. */
	static long duration(HulkState s, long now) {
		HulkConfig.Defeat cfg = HulkConfig.defeat();
		long normal = Math.max(RISE_TICKS, cfg.downTicks);
		if (now >= s.rules.reviveReadyAt || "rise".equals(cfg.secondKnockdown)) {
			return normal;
		}
		return "defeat".equals(cfg.secondKnockdown) ? 0L : Math.max(normal, s.rules.reviveReadyAt - now);
	}

	/** His health ran out: down he goes. */
	static void start(ServerPlayer player) {
		long now = player.level().getGameTime();
		long time = duration(Hulk.state(player), now);
		if (time <= 0L) {
			Hulk.startDeathFall(player);
			return;
		}
		WorldBreaker.stop(player);
		HulkGrab.release(player);
		HulkAbilities.endCharge(player);
		com.projecthero.mod.hulk.gladiator.GladiatorAbilities.clear(player);
		HulkControl.clear(player.getUUID());
		Hulk.ejectRider(player);
		HulkState n = Hulk.state(player).copy();
		n.rules.downAt = now;
		n.rules.downUntil = now + time;
		n.rules.warnLen = 0;
		n.rules.warnPos = 0;
		HulkControl.clearRampage(n);
		n.wild.pending = 0;
		n.rules.nextRampageAt = n.rules.downUntil + HulkConfig.control().rampageEveryTicks;
		n.combat.holding = false;
		n.combat.chargeUntil = 0L;
		n.combat.smashChargeStart = 0L;
		n.leapChargeStart = 0L;
		n.leaping = false;
		n.animId = HulkState.ANIM_NONE;
		Hulk.save(player, n);
		player.setHealth(1.0f);
		player.clearFire();
		player.removeEffect(MobEffects.WITHER);
		player.removeEffect(MobEffects.POISON);
		player.setSprinting(false);
		ServerLevel level = (ServerLevel) player.level();
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.RAVAGER_STUNNED, SoundSource.PLAYERS, 2.0f, 0.6f);
		player.displayClientMessage(Component.translatable("message.projecthero.hulk.knocked_down").withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
				true);
	}

	/** Every tick while he is down. */
	static void tick(ServerLevel level, ServerPlayer player, HulkState s, long now) {
		if (player.getHealth() < 1.0f) {
			player.setHealth(1.0f);
		}
		long t = now - s.rules.downAt;
		if (t == 7L) { // his knee hits the ground
			level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.GENERIC_BIG_FALL, SoundSource.PLAYERS, 1.6f, 0.5f);
			level.sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY() + 0.1, player.getZ(), 24, player.getBbWidth() * 0.7, 0.05,
					player.getBbWidth() * 0.7, 0.03);
			HulkCombat.shake(level, player.position(), 0.4f, 10, 16.0);
		}
		if (t % 30L == 20L) {
			level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_BREATH, SoundSource.PLAYERS, 1.4f, 0.4f);
		}
		// a clock from another world would hold him for good
		if (now >= s.rules.downUntil || s.rules.downUntil - now > Math.max(HulkConfig.defeat().reviveCooldownTicks, HulkConfig.defeat().downTicks) + 20L) {
			rise(player);
		}
	}

	/** Back on his feet with half his health; the revival's cooldown starts. */
	static void rise(ServerPlayer player) {
		long now = player.level().getGameTime();
		HulkState n = Hulk.state(player).copy();
		clear(n);
		n.rules.reviveReadyAt = now + Math.max(0, HulkConfig.defeat().reviveCooldownTicks);
		Hulk.save(player, n);
		player.setHealth(Math.max(1.0f, player.getMaxHealth() * HulkConfig.defeat().reviveHealth));
		player.clearFire();
		ServerLevel level = (ServerLevel) player.level();
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 1.8f, 0.6f);
		HulkCombat.shake(level, player.position(), 0.5f, 14, 24.0);
		player.displayClientMessage(Component.translatable("message.projecthero.hulk.revived").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
				true);
	}

	/** Takes him out of the knockdown (the revival's cooldown stays). */
	static void clear(HulkState n) {
		n.rules.downAt = 0L;
		n.rules.downUntil = 0L;
	}

	/** Join: game time is per world, so a cooldown can't be longer than the cooldown itself. */
	static void clampCooldown(HulkState n, long now) {
		n.rules.reviveReadyAt = Math.min(n.rules.reviveReadyAt, now + Math.max(0, HulkConfig.defeat().reviveCooldownTicks));
	}
}
