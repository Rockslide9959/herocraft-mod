package com.projecthero.mod.client.mutation.v0145;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.client.eyebeam.EyeBeamFx;
import com.projecthero.mod.hero.power.p02.LaserVisionHandlers;
import com.projecthero.mod.hero.visual.MutationVisualState;
import com.projecthero.mod.hero.visual.MutationVisuals;
import com.projecthero.mod.network.LaserBeamPayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.14.5 Laser Vision: the eye beams, drawn by the shared eye-beam look ({@link EyeBeamFx#LASER}: v0.18.11, the same solid beam as Heat
 * Vision, in a purer red). Maximum Output adds a third, wider beam between the two.
 *
 * <p>Driven only by the synced {@link MutationVisualState} ({@code p02.*} animation + the {@code p02.max} flag), so every player
 * sees everyone's beams; each client ray-casts the far end itself along the shooter's interpolated look. Shooters this client does
 * not track, the Laser Vision boss and Galactus arrive instead as {@link LaserBeamPayload}s with the server's beam segment
 * ({@link Sent}); a Rogue's stolen eye beams arrive the same way and are put on her own eyes ({@link Stolen}).
 */
public final class LaserBeamRenderer {
	private LaserBeamRenderer() {
	}

	/**
	 * A beam the server sent explicitly ({@link LaserBeamPayload}): from a shooter this client does not track, or a boss. A held one is
	 * refreshed every few ticks; it glides from one refresh to the next instead of jumping.
	 */
	private static final class Sent {
		final int id = ++sentIds;
		final Kind kind;
		Vec3 start, end, startWas, endWas;
		long at;
		int ticks, glide = 1;

		Sent(Kind kind, Vec3 start, Vec3 end, long at, int ticks) {
			this.kind = kind;
			this.start = startWas = start;
			this.end = endWas = end;
			this.at = at;
			this.ticks = ticks;
		}

		void refresh(Vec3 s, Vec3 e, long now, int t) {
			startWas = start;
			endWas = end;
			start = s;
			end = e;
			glide = (int) Mth.clamp(now - at, 1, LaserBeamPayload.REFRESH_TICKS);
			at = now;
			ticks = t;
		}

		/** A held beam waits a little for a late refresh, or it would keep starting over from a thin faint one. */
		int lasts() {
			return held() ? ticks + 3 : ticks;
		}

		boolean held() {
			return ticks <= LaserBeamPayload.REFRESH_TICKS;
		}
	}

	/** An eye beam of a player this client does track that no synced state shows (Rogue's stolen Laser or Heat Vision). */
	private record Stolen(Player player, boolean heat, Kind kind, long at, int ticks) {
	}

	private static int sentIds;
	private static final List<Sent> SENT = new ArrayList<>();
	private static final List<Stolen> STOLEN = new ArrayList<>();
	private static final int MAX_SENT = 256;

	public static void init() {
		WorldRenderEvents.AFTER_ENTITIES.register(LaserBeamRenderer::render);
		ClientPlayNetworking.registerGlobalReceiver(LaserBeamPayload.TYPE, (payload, context) -> {
			ClientLevel level = context.client().level;
			if (level == null || payload.ticks() <= 0) {
				return;
			}
			long now = level.getGameTime();
			int ticks = Math.min(payload.ticks(), 200);
			boolean heat = payload.kind() == LaserBeamPayload.KIND_HEAT_VISION;
			Kind[] kinds = Kind.values();
			Kind kind = payload.kind() >= 0 && payload.kind() < kinds.length && !heat ? kinds[payload.kind()] : Kind.BEAM;
			Player thief = kind == Kind.COSMIC ? null : firing(level, payload.start(), payload.end());
			if (thief != null) {
				STOLEN.removeIf(b -> b.player() == thief);
				STOLEN.add(new Stolen(thief, heat, kind, now, ticks));
				return;
			}
			if (heat) {
				com.projecthero.mod.client.kryptonian.KryptonianBeamRenderer.addSent(payload.start(), payload.end(), now, ticks);
				return;
			}
			if (ticks <= LaserBeamPayload.REFRESH_TICKS) {
				// a held beam's refresh moves that beam on (same eyes, same kind) instead of stacking up to three copies
				double same = kind == Kind.COSMIC ? 400.0 : 2.25;
				for (Sent b : SENT) {
					if (b.held() && b.kind == kind && b.start.distanceToSqr(payload.start()) < same) {
						b.refresh(payload.start(), payload.end(), now, ticks);
						return;
					}
				}
			}
			if (SENT.size() >= MAX_SENT) {
				SENT.remove(0);
			}
			SENT.add(new Sent(kind, payload.start(), payload.end(), now, ticks));
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() -> {
			SENT.clear();
			STOLEN.clear();
			com.projecthero.mod.client.kryptonian.KryptonianBeamRenderer.clearSent();
		}));
	}

	/** The player this client tracks from whose own eyes, along whose own look, a sent beam starts ({@code null}: somebody else's). */
	private static Player firing(ClientLevel level, Vec3 start, Vec3 end) {
		Vec3 dir = end.subtract(start).normalize();
		for (Player p : level.players()) {
			if (p.getEyePosition().distanceToSqr(start) < 0.75 * 0.75 && p.getViewVector(1f).dot(dir) > 0.8) {
				return p;
			}
		}
		return null;
	}

	/**
	 * Kind order matches the {@code LaserBeamPayload.KIND_*} constants; {@code width} scales the shared beam, {@code spread} is how far
	 * a server-sent beam's two eyes sit from the middle.
	 */
	private enum Kind {
		BEAM(1f, EyeBeamFx.LASER), PIERCE(1.45f, EyeBeamFx.LASER_SHOT), SWEEP(1.1f, EyeBeamFx.LASER_SHOT), RECOIL(1.8f, EyeBeamFx.LASER_SHOT),
		IGNITE(0.6f, EyeBeamFx.LASER_SHOT), MAX(1.7f, EyeBeamFx.LASER), HEAT(1f, EyeBeamFx.HEAT), COSMIC(11f, EyeBeamFx.COSMIC);

		final float width;
		final EyeBeamFx.Style style, shot;

		Kind(float width, EyeBeamFx.Style style) {
			this.width = width;
			this.style = style;
			this.shot = style.timed(1f, 3f);
		}

		double spread() {
			return this == COSMIC ? 1.1 : 0.088;
		}
	}

	private static void render(WorldRenderContext context) {
		ClientLevel level = Minecraft.getInstance().level;
		if (level == null) {
			return;
		}
		float partial = context.tickCounter().getGameTimeDeltaPartialTick(false);
		long gameTime = level.getGameTime();
		for (Player player : level.players()) {
			MutationVisualState s = MutationVisuals.state(player);
			String anim = s.anim();
			if ((anim.isEmpty() && !s.has("p02.max")) || com.projecthero.mod.client.beamclash.BeamClashClient.hides(player)) {
				continue;
			}
			float age = (gameTime - s.animStart()) + partial;
			int shot = LaserVisionHandlers.oneShotTicks(anim);
			boolean shotLive = shot > 0 && age >= 0 && age < shot;
			// the p02.max flag keeps Maximum Output's beam up through a Laser one-shot, and through any other power's
			// animation that briefly took the shared slot (it used to blink out until the beam loop was re-asserted)
			boolean foreignAnim = !anim.isEmpty() && !anim.startsWith("p02.");
			if (anim.equals(LaserVisionHandlers.ANIM_MAX) || (s.has("p02.max") && (shotLive || foreignAnim))) {
				beam(level, player, partial, Kind.MAX, player.getViewVector(partial), 1f);
			} else if (anim.equals(LaserVisionHandlers.ANIM_BEAM)) {
				beam(level, player, partial, Kind.BEAM, player.getViewVector(partial), 1f);
			}
			if (!shotLive) {
				continue;
			}
			float fade = hold(age / shot);
			switch (anim) {
				case LaserVisionHandlers.ANIM_PIERCE -> beam(level, player, partial, Kind.PIERCE, player.getViewVector(partial), fade);
				case LaserVisionHandlers.ANIM_RECOIL -> beam(level, player, partial, Kind.RECOIL, player.getViewVector(partial), fade);
				case LaserVisionHandlers.ANIM_IGNITE -> beam(level, player, partial, Kind.IGNITE, player.getViewVector(partial), fade);
				case LaserVisionHandlers.ANIM_SWEEP -> {
					if (age <= LaserVisionHandlers.SWEEP_TICKS) {
						float progress = age / (LaserVisionHandlers.SWEEP_TICKS - 1);
						Vec3 dir = LaserVisionHandlers.sweepDirection(player.getViewYRot(partial), player.getViewXRot(partial), progress);
						beam(level, player, partial, Kind.SWEEP, dir, 1f);
					}
				}
				default -> {
				}
			}
		}
		STOLEN.removeIf(b -> gameTime - b.at() >= b.ticks() || gameTime < b.at() - 40 || b.player().isRemoved());
		for (Stolen b : STOLEN) {
			if (!com.projecthero.mod.client.beamclash.BeamClashClient.hides(b.player())) {
				Vec3 dir = b.player().getViewVector(partial);
				EyeBeamFx.Hit hit = EyeBeamFx.ray(level, b.player(), b.player().getEyePosition(partial), dir, b.heat() ? 24 : 40, true);
				float fade = b.ticks() > LaserBeamPayload.REFRESH_TICKS ? hold((gameTime - b.at() + partial) / b.ticks()) : 1f;
				EyeBeamFx.twin(b.player(), 20, b.heat() ? EyeBeamFx.HEAT : fade < 1f ? b.kind().shot : b.kind().style, dir, hit, b.kind().width, fade);
			}
		}
		// beams the server sent explicitly: shooters this client does not track, Laser Vision bosses, Galactus
		SENT.removeIf(b -> gameTime - b.at >= b.lasts() || gameTime < b.at - 40);
		for (Sent b : SENT) {
			float age = (gameTime - b.at) + partial;
			if (age < 0 || age >= b.lasts() || com.projecthero.mod.client.beamclash.BeamClashClient.hidesFrom(b.start)) {
				continue;
			}
			float fade = b.held() ? 1f : hold(age / b.ticks), k = Mth.clamp(age / b.glide, 0f, 1f);
			if (fade > 0.01f) {
				EyeBeamFx.sent(b.id, b.startWas.lerp(b.start, k), b.endWas.lerp(b.end, k), b.held() ? b.kind.style : b.kind.shot, b.kind.spread(), b.kind.width, fade,
						b.kind == Kind.MAX);
			}
		}
	}

	/** A one-shot's strength over its life (0..1): solid for the first half, then gone quickly -- never a pale see-through beam for long. */
	private static float hold(float t) {
		return Mth.clamp((1f - t) * 2f, 0f, 1f);
	}

	/** One twin beam fired by {@code player} along {@code dir} (Piercing Blast goes through creatures). */
	private static void beam(ClientLevel level, Player player, float partial, Kind kind, Vec3 dir, float fade) {
		if (fade <= 0.01f) {
			return;
		}
		Vec3 eye = player.getEyePosition(partial);
		EyeBeamFx.Hit hit = EyeBeamFx.ray(level, player, eye, dir, LaserVisionHandlers.RANGE, kind != Kind.PIERCE);
		EyeBeamFx.twin(player, kind.ordinal(), kind.style, dir, hit, kind.width, fade, kind == Kind.MAX);
	}
}
