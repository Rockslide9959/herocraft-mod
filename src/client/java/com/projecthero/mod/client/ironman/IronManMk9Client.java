package com.projecthero.mod.client.ironman;

import com.projecthero.mod.ironman.ability.era1.EraTwoMk9Moves;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The Mk IX Inferno's client side. v0.17.7 (user-approved) <b>Lava Diving</b>:
 * <ul>
 *   <li><b>Lava swimming</b>: with all four pieces on, the local player swims through lava at the suit's own flight speed
 *       ({@link EraTwoMk9Moves#lavaSwimSpeed}: 15 b/s, 35 sprinting) along the look and the movement keys, Space up and Shift down;
 *       with no keys held it hangs in the lava. Suit flight already works through lava at full speed (the directional flight replaces
 *       vanilla's travel). Movement is client-authoritative, so this runs at the start of the client tick, before vanilla's lava travel
 *       (which adds its own 0.02 and halves the velocity at the end of the tick).</li>
 *   <li><b>Clear vision</b>: {@link #clearLava} -- the lava fog is removed ({@code FogRendererMixin} pushes it out to the render
 *       distance, the same as open air).</li>
 * </ul>
 */
public final class IronManMk9Client {
	private IronManMk9Client() {
	}

	public static void initialize() {
		ClientTickEvents.START_CLIENT_TICK.register(IronManMk9Client::tick);
	}

	/** True when {@code player} wears the whole Mk IX (its lava immunity, and so Lava Diving, needs all four). */
	public static boolean fullInferno(Player player) {
		return EraTwoMk9Moves.fullSuit(player);
	}

	/** Does the camera's player see through lava with no fog (the full Mk IX)? */
	public static boolean clearLava(Player viewer) {
		return EraTwoMk9Moves.clearLavaVision(viewer);
	}

	private static void tick(Minecraft mc) {
		LocalPlayer pl = mc.player;
		if (pl == null || mc.isPaused() || pl.isSpectator() || pl.getAbilities().flying || !pl.isInLava() || !fullInferno(pl)
				|| pl.getAttachedOrElse(com.projecthero.mod.attachment.ModAttachments.IRON_MAN_FLYING, false)) {
			return;
		}
		Vec3 v = pl.getDeltaMovement();
		double speed = EraTwoMk9Moves.lavaSwimSpeed(pl.isSprinting());
		if (v.y > 0.9 && !pl.input.jumping) {
			// something is throwing us up faster than any swim (the Eruption Leap's lava drive) -- don't damp it
			pl.fallDistance = 0f;
			return;
		}
		float fwd = pl.input.forwardImpulse;
		float left = pl.input.leftImpulse;
		double up = (pl.input.jumping ? 1.0 : 0.0) - (pl.input.shiftKeyDown ? 1.0 : 0.0);
		float yaw = pl.getYRot() * Mth.DEG_TO_RAD;
		Vec3 look = pl.getLookAngle();
		Vec3 leftDir = new Vec3(Mth.cos(yaw), 0, Mth.sin(yaw));
		Vec3 wish = look.scale(fwd).add(leftDir.scale(left)).add(0, up, 0);
		if (wish.lengthSqr() < 0.0025) {
			// no input: hang in the lava (the vanilla sink is cancelled, motion damped)
			pl.setDeltaMovement(v.x * 0.5, v.y * 0.5 + 0.01, v.z * 0.5);
			return;
		}
		Vec3 target = wish.normalize().scale(speed);
		pl.setDeltaMovement(v.lerp(target, 0.55));
		pl.fallDistance = 0f;
		if (pl.tickCount % 3 == 0 && pl.level() != null) {
			// a wake of embers behind the suit
			Vec3 back = pl.position().add(0, 0.5, 0).subtract(target.normalize().scale(0.6));
			pl.level().addParticle(ParticleTypes.LAVA, back.x, back.y, back.z, 0, 0, 0);
			pl.level().addParticle(ParticleTypes.FLAME, back.x, back.y + 0.3, back.z, 0, 0.02, 0);
		}
	}
}
