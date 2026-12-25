package com.projecthero.mod.greenlantern;

import com.projecthero.mod.greenlantern.data.GreenLanternState;
import com.projecthero.mod.greenlantern.item.GreenLanternSuitArmor;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import org.joml.Vector3f;

/**
 * <b>v0.18.11 (user: "make the ring glow first and then the suit spreads out onto the player starting from the ring"): the whole
 * change now runs on {@link GreenLanternSuitClock} -- the ring charges alone, then the suit pours out of it along the body, the mask
 * last. This class keeps the state and plays the sounds; the client draws it. The notes below are its history.</b>
 *
 * <p>Suit Up / Suit Down (H since v0.15.15, V before; tap). 0.8s animation, 10 charge on activation (v0.11.5, was 100), plus 1
 * charge every 5 seconds while worn (ticked in {@code GreenLanternAbilityManager#serverTick}) -- the
 * suit is no longer free to keep on. A 0.25s debounce stops a double-tap from immediately reversing the
 * animation, and suit-down is refused while battery-recharging (Phase 4).
 *
 * <p>v0.11.4: a ring of green hard-light particles travels along the body while suiting up/down, read each
 * tick straight off {@link GreenLanternState#suitAnimStartTick} rather than a separate counter, so it can't
 * drift out of sync with the animation it's decorating.
 *
 * <p>v0.13.21: the suit now sweeps on from the shoulders down to the feet one pixel row at a time (and off again
 * from the feet back up), drawn client-side by {@code GreenLanternSuitReveal} off the same synced clock. For that to
 * be visible the armour pieces are put on at the START of a suit-up (the renderer hides the rows the sweep has not
 * reached yet) instead of popping on at the end; suit-down still takes them off at the end. The particle ring rides
 * the sweep's leading edge. The transition is 1.5s ({@link GreenLanternConfig#SUIT_UP_TICKS}, was 0.8s).
 *
 * <p>v0.15.15: the suit no longer sweeps down the body -- it spreads outward from the ring on the right hand (up the
 * ring arm, then over the body) while the ring blazes, and recedes back into the ring on suit-down. Four suit styles
 * ({@link GreenLanternSuitStyle}), picked on N ({@link #selectStyle}).
 */
public final class GreenLanternSuit {
	/** v0.18.11: the few sparks thrown off the ring as the light bursts out of it (the client draws everything else). */
	private static final ParticleOptions SUIT_DUST = new DustParticleOptions(new Vector3f(0.45f, 1.0f, 0.6f), 0.55f);

	private GreenLanternSuit() {
	}

	public static void toggle(ServerPlayer player) {
		GreenLanternState s = GreenLantern.state(player);
		long now = player.level().getGameTime();

		if (s.suitAnimDir != GreenLanternState.SUIT_IDLE) {
			return; // mid-animation -- debounce
		}
		if (now - s.suitAnimStartTick < GreenLanternConfig.SUIT_DOWN_DEBOUNCE_TICKS && s.suitAnimStartTick != 0L) {
			return;
		}

		if (s.suited) {
			if (GreenLanternBattery.isRecitingOath(player)) {
				GreenLanternEnergy.feedback(player, "message.projecthero.green_lantern.cannot_suit_down_recharging");
				return;
			}
			beginTransition(player, GreenLanternState.SUIT_SUITING_DOWN);
			return;
		}

		if (!GreenLanternEnergy.spend(player, GreenLanternConfig.SUIT_UP_COST)) {
			GreenLanternEnergy.feedback(player, "message.projecthero.ability.low_charge");
			return;
		}
		GreenLanternBattery.onAbilityUsed(player);
		beginTransition(player, GreenLanternState.SUIT_SUITING_UP);
		// v0.13.21: on now, revealed row by row by the client over the transition (see the class javadoc)
		GreenLanternSuitArmor.equip(player);
	}

	/**
	 * v0.15.15: N suit screen pick. Stored at once (the next suit-up forms it); if the suit is already on and settled, the
	 * ring re-forms it in the new style straight away -- the suit-up sweep plays again out of the ring hand, free of charge
	 * (the armour stays on, so nothing about the suit's protection blinks). Returns whether the style changed.
	 */
	/** v0.15.20: the suit screen's Body Glow switch -- flips the synced {@link GreenLanternState#bodyGlow}. */
	public static boolean toggleBodyGlow(ServerPlayer player) {
		if (!GreenLanternAbilityManager.hasContext(player)) {
			return false;
		}
		GreenLanternState c = GreenLantern.state(player).copy();
		c.bodyGlow = !c.bodyGlow;
		GreenLantern.save(player, c);
		return true;
	}

	/** v0.15.20: the suit screen's Flight Trail switch -- flips the synced {@link GreenLanternState#flightTrail}. */
	public static boolean toggleFlightTrail(ServerPlayer player) {
		if (!GreenLanternAbilityManager.hasContext(player)) {
			return false;
		}
		GreenLanternState c = GreenLantern.state(player).copy();
		c.flightTrail = !c.flightTrail;
		GreenLantern.save(player, c);
		return true;
	}

	public static boolean selectStyle(ServerPlayer player, int ordinal) {
		if (!GreenLanternAbilityManager.hasContext(player) || ordinal < 0 || ordinal >= GreenLanternSuitStyle.values().length) {
			return false;
		}
		GreenLanternState s = GreenLantern.state(player);
		GreenLanternSuitStyle style = GreenLanternSuitStyle.byOrdinal(ordinal);
		if (s.suitStyle == ordinal) {
			player.displayClientMessage(Component.translatable("message.projecthero.green_lantern.suit_style_same",
					Component.translatable(style.nameKey())), true);
			return false;
		}
		// v0.18.11: the suit alone changes; the mask and the greens stay as they are
		return applyLook(player, s.look().withSuit(ordinal));
	}

	/**
	 * v0.18.11, the Customize tab's Apply: stores the whole look (brought back to real choices first) and, if the suit is on and
	 * settled, pours the new one over the old out of the ring -- once, free of charge, the armour staying on throughout. Returns
	 * whether anything changed.
	 */
	public static boolean applyLook(ServerPlayer player, GreenLanternLook wanted) {
		if (!GreenLanternAbilityManager.hasContext(player)) {
			return false;
		}
		GreenLanternState s = GreenLantern.state(player);
		GreenLanternLook before = s.look();
		GreenLanternLook look = wanted.sane();
		if (look.equals(before)) {
			return false;
		}
		GreenLanternState c = s.copy();
		c.suitStyle = look.suit();
		c.custom = look.equals(GreenLanternLook.own(look.suit())) ? null : look;
		boolean reform = c.suited && c.suitAnimDir == GreenLanternState.SUIT_IDLE && look.drawKey() != before.drawKey();
		if (reform) {
			c.suitAnimDir = GreenLanternState.SUIT_SUITING_UP;
			c.suitAnimStartTick = player.level().getGameTime();
			c.lookBefore = before;
		}
		GreenLantern.save(player, c);
		player.displayClientMessage(Component.translatable(reform
				? "message.projecthero.green_lantern.suit_style_reform" : "message.projecthero.green_lantern.suit_style_set",
				Component.translatable(look.suitStyle().nameKey())), true);
		return true;
	}

	/**
	 * Retracts the suit immediately when its 5-second upkeep charge can't be paid (v0.11.5) -- unlike
	 * {@link #toggle}, this bypasses the mid-animation debounce and the oath-recharging refusal, since
	 * an unpayable debt must not be able to keep the suit on indefinitely.
	 */
	public static void forceSuitDown(ServerPlayer player) {
		GreenLanternState s = GreenLantern.state(player);
		if (!s.suited || s.suitAnimDir == GreenLanternState.SUIT_SUITING_DOWN) {
			return;
		}
		beginTransition(player, GreenLanternState.SUIT_SUITING_DOWN);
		GreenLanternEnergy.feedback(player, "message.projecthero.green_lantern.suit_upkeep_depleted");
	}

	private static void beginTransition(ServerPlayer player, int dir) {
		GreenLanternState c = GreenLantern.state(player).copy();
		c.suitAnimDir = dir;
		c.lookBefore = null;
		c.suitAnimStartTick = player.level().getGameTime();
		GreenLantern.save(player, c);
	}

	/** Per-player server tick -- progresses the suit-up/suit-down animation. */
	public static void tick(ServerPlayer player) {
		GreenLanternState s = GreenLantern.state(player);
		if (s.suitAnimDir == GreenLanternState.SUIT_IDLE) {
			return;
		}
		long elapsed = player.level().getGameTime() - s.suitAnimStartTick;
		beat(player, s.suitAnimDir, (int) elapsed);
		if (elapsed < GreenLanternConfig.SUIT_UP_TICKS) {
			return;
		}
		boolean suitingUp = s.suitAnimDir == GreenLanternState.SUIT_SUITING_UP;
		GreenLanternState c = s.copy();
		c.suited = suitingUp;
		c.suitAnimDir = GreenLanternState.SUIT_IDLE;
		c.lookBefore = null;
		GreenLantern.save(player, c);
		if (suitingUp) {
			GreenLanternSuitArmor.reequipMissing(player);
		} else {
			GreenLanternSuitArmor.strip(player);
			// Flight/shield no longer belong to the suit (the ring's powers work unsuited too), so
			// suiting down must not touch either -- forcing flight to stop here used to be safe only
			// because flight required the suit in the first place; now it would end a legitimate
			// unsuited flight with no controlled-descent grace, an instant plummet from whatever height
			// the player suited down at (though GreenLanternDamage's fall-damage immunity still covers
			// the landing itself as long as the ring has any charge left).
		}
		player.displayClientMessage(Component.translatable(suitingUp
				? "message.projecthero.green_lantern.suited_up" : "message.projecthero.green_lantern.suited_down"), true);
	}

	/** What is heard (and the few sparks thrown) {@code tick} ticks into a change; a suit-down hits the same marks backwards. */
	private static void beat(ServerPlayer player, int dir, int tick) {
		boolean up = dir == GreenLanternState.SUIT_SUITING_UP;
		int t = up ? tick : GreenLanternSuitClock.LENGTH - tick;
		int charge = GreenLanternSuitClock.CHARGE, done = GreenLanternSuitClock.BODY_DONE;
		if (t >= GreenLanternSuitClock.GLOW - 1 && t < charge && t % 3 == 0) {
			// the ring's hum, a step higher (going down: lower) every beat
			sound(player, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.35f + 0.35f * t / charge, 0.6f + 0.9f * t / charge);
		}
		if (tick == 0) {
			sound(player, up ? SoundEvents.BEACON_AMBIENT : SoundEvents.AMETHYST_BLOCK_CHIME, 0.9f, up ? 1.7f : 0.8f);
		}
		if (t == charge) {
			sound(player, up ? SoundEvents.BEACON_POWER_SELECT : SoundEvents.BEACON_DEACTIVATE, 0.55f, up ? 1.5f : 1.8f);
			if (up) {
				net.minecraft.world.phys.Vec3 ring = ringHand(player);
				send(player.serverLevel(), player, SUIT_DUST, ring.x, ring.y, ring.z, 5, 0.09);
			}
		}
		if (t > charge && t < done && (t - charge) % 6 == 3) {
			// the pour: running water, bright and quiet
			sound(player, SoundEvents.AMETHYST_CLUSTER_STEP, 0.5f, 0.75f + 0.5f * (t - charge) / (done - charge));
			sound(player, SoundEvents.BUCKET_EMPTY, 0.16f, 1.5f + 0.3f * (t - charge) / (done - charge));
		}
		if (up && t == (int) GreenLanternSuitClock.PULSE) {
			sound(player, SoundEvents.AMETHYST_BLOCK_CHIME, 1.0f, 1.35f);
			sound(player, SoundEvents.NOTE_BLOCK_CHIME.value(), 0.35f, 1.5f);
		}
	}

	private static void sound(ServerPlayer player, net.minecraft.sounds.SoundEvent event, float volume, float pitch) {
		player.serverLevel().playSound(null, player.getX(), player.getY(), player.getZ(), event, SoundSource.PLAYERS, volume, pitch);
	}

	private static void send(ServerLevel level, ServerPlayer owner, ParticleOptions particle, double x, double y, double z, int count,
			double spread) {
		for (ServerPlayer viewer : level.players()) {
			if (viewer != owner) {
				level.sendParticles(viewer, particle, false, x, y, z, count, spread, spread, spread, 0.0);
			}
		}
	}

	/**
	 * Where the ring is while the suit forms: the right fist held up in front of the chest ({@code GreenLanternPose}'s suit-up pose),
	 * worked out from the body's facing.
	 */
	public static net.minecraft.world.phys.Vec3 ringHand(ServerPlayer player) {
		double yaw = Math.toRadians(player.yBodyRot);
		double fx = -Math.sin(yaw);
		double fz = Math.cos(yaw);
		// the player's right is (-fz, fx) rotated: right = (-cos, -sin)
		double rx = -Math.cos(yaw);
		double rz = -Math.sin(yaw);
		double scale = player.getBbHeight() / 1.8;
		return new net.minecraft.world.phys.Vec3(
				player.getX() + (fx * 0.52 + rx * 0.16) * scale,
				player.getY() + 1.24 * scale,
				player.getZ() + (fz * 0.52 + rz * 0.16) * scale);
	}
}
