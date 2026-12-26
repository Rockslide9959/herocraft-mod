package com.projecthero.mod.client.doomarmour;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.client.beamclash.BeamClashClient;
import com.projecthero.mod.client.doctordoom.DoctorDoomRenderer;
import com.projecthero.mod.client.doctordoom.DoombotRenderer;
import com.projecthero.mod.client.eyebeam.EyeBeamFx;
import com.projecthero.mod.client.render.FlowingCapeLayer;
import com.projecthero.mod.doctordoom.DoomFx;
import com.projecthero.mod.doomarmour.DoomArmour;
import com.projecthero.mod.doomarmour.DoomArmourConfig;
import com.projecthero.mod.doomarmour.DoomArmourMoves;
import com.projecthero.mod.doomarmour.data.DoomArmourState;
import com.projecthero.mod.doomarmour.entity.DoomArmourEntities;
import com.projecthero.mod.doomarmour.network.DoomFlightPayload;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.VexRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;

/** v0.18.11: Doom's Armour, client side: the worn armour, its cape, the summons, the gauntlet beam, boot jets, burnout smoke and the HUD. */
public final class DoomArmourClient {
	/** Where each player's Orbital Strike comes down: aimed on every client from his look, the way the server does it. */
	private record Strike(long start, Vec3 at, Vec3 dir) {
	}

	private static final Map<UUID, Strike> STRIKES = new HashMap<>();
	private static final int STRIKE_SHOWS = 12;

	private DoomArmourClient() {
	}

	public static void initialize() {
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((entityType, entityRenderer, helper, context) -> {
			if (entityRenderer instanceof PlayerRenderer playerRenderer) {
				helper.register(new DoomArmourRender(playerRenderer));
			}
		});
		FlowingCapeLayer.register(DoomArmourCape::new);
		EntityRendererRegistry.register(DoomArmourEntities.LEGION_BOT, DoombotRenderer::new);
		EntityRendererRegistry.register(DoomArmourEntities.MYSTIC_IMP, VexRenderer::new);
		EntityRendererRegistry.register(DoomArmourEntities.TIME_CLONE, DoomTimeCloneRenderer::new);
		HudRenderCallback.EVENT.register(DoomArmourHud::render);
		WorldRenderEvents.AFTER_ENTITIES.register(DoomArmourClient::beams);
		ClientTickEvents.END_WORLD_TICK.register(DoomArmourClient::sparks);
	}

	/** Double-tap Space (the server checks again). */
	public static boolean wantsFlightToggle(LocalPlayer player) {
		return player != null && !player.onGround() && DoomArmour.ready(player);
	}

	public static void toggleFlight() {
		ClientPlayNetworking.send(DoomFlightPayload.INSTANCE);
	}

	private static void aimStrike(ClientLevel level, AbstractClientPlayer p) {
		DoomArmourState s = DoomArmour.peek(p);
		if (s == null || !s.worn || s.animId != DoomArmourState.ANIM_ORBITAL) {
			return;
		}
		Strike old = STRIKES.get(p.getUUID());
		if (level.getGameTime() - s.animStart > 10 || old != null && old.start() == s.animStart) {
			return;
		}
		Vec3 at = EyeBeamFx.ray(level, p, p.getEyePosition(), p.getLookAngle(), DoomArmourConfig.ORBITAL_RANGE, true).pos();
		at = EyeBeamFx.ray(level, p, at.add(0, 0.3, 0), new Vec3(0, -1, 0), 24.3, false).pos();
		STRIKES.put(p.getUUID(), new Strike(s.animStart, at, Vec3.directionFromRotation(0f, p.getYRot())));
	}

	/** Five pillars of light from the sky, all along the lane. */
	private static void strikes(ClientLevel level, float partial, Vec3 camera) {
		STRIKES.values().removeIf(k -> {
			float t = level.getGameTime() - k.start() - DoomArmourConfig.ORBITAL_WARN + partial;
			if (t > STRIKE_SHOWS || t < -DoomArmourConfig.ORBITAL_WARN - 5) {
				return true;
			}
			if (t >= 0f) {
				float a = Math.min(1f, (STRIKE_SHOWS - t) / 6f);
				Vec3 perp = new Vec3(-k.dir().z, 0, k.dir().x).scale(0.45);
				for (int i = -2; i <= 2; i++) {
					Vec3 foot = k.at().add(k.dir().scale(i * DoomArmourConfig.ORBITAL_HALF_LENGTH * 0.45)), sky = foot.add(0, 60, 0);
					float near = (float) Math.min(1.0, camera.subtract(foot).horizontalDistance() / 14.0); // thinner up close, or it whites out the view
					EyeBeamFx.twinFrom(foot, sky.add(perp), sky.subtract(perp), new EyeBeamFx.Hit(foot, Direction.UP, false), DoctorDoomRenderer.BEAM, 9f * a * near, a * (0.35f + 0.65f * near));
				}
			}
			return false;
		});
	}

	private static void beams(WorldRenderContext ctx) {
		ClientLevel level = ctx.world();
		float partial = ctx.tickCounter().getGameTimeDeltaPartialTick(false);
		strikes(level, partial, ctx.camera().getPosition());
		for (AbstractClientPlayer p : level.players()) {
			DoomArmourState s = DoomArmour.peek(p);
			if (s == null || !s.worn || s.animId != DoomArmourState.ANIM_BEAM || level.getGameTime() - s.animStart < DoomArmourConfig.BEAM_CHARGE
					|| BeamClashClient.hides(p)) {
				continue;
			}
			Vec3 dir = p.getViewVector(partial), eye = p.getEyePosition(partial);
			Vec3 hand = DoomArmourMoves.hand(p, true).add(eye.subtract(p.getEyePosition()));
			EyeBeamFx.Hit hit = EyeBeamFx.ray(level, p, eye, dir, DoomArmourConfig.BEAM_RANGE, false);
			Vec3 side = dir.cross(new Vec3(0, 1, 0));
			side = side.lengthSqr() < 1.0e-4 ? new Vec3(0.05, 0, 0) : side.normalize().scale(0.05);
			EyeBeamFx.twinFrom(p.position(), hand.add(side), hand.subtract(side), hit, DoctorDoomRenderer.BEAM, 2.2f, 1f);
		}
	}

	/** Green jets under the boots in Tech flight, and smoke or sparks from the hands of a burnt-out half. */
	private static void sparks(ClientLevel level) {
		for (AbstractClientPlayer p : level.players()) {
			aimStrike(level, p);
			if (!DoomArmour.worn(p) || p.isInvisible()) {
				continue;
			}
			if (DoomArmour.flying(p) && !DoomArmour.sorcery(p)) {
				Vec3 v = p.getDeltaMovement();
				for (int i = 0; i < 2; i++) {
					level.addParticle(DoomFx.GREEN, p.getX() + (level.random.nextDouble() - 0.5) * 0.3, p.getY() - 0.05, p.getZ() + (level.random.nextDouble() - 0.5) * 0.3,
							v.x * 0.3, -0.12, v.z * 0.3);
				}
			}
			boolean tech = DoomArmour.burnout(p, false) > 0;
			if ((tech || DoomArmour.burnout(p, true) > 0) && p.tickCount % 3 == 0) {
				Vec3 h = DoomArmourMoves.hand(p, level.random.nextBoolean());
				level.addParticle(tech ? ParticleTypes.SMOKE : ParticleTypes.WITCH, h.x, h.y - 0.3, h.z, 0, 0.03, 0);
			}
		}
	}
}
