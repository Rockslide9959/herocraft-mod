package com.projecthero.mod.space.weather;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.SpaceDimensions;

import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;

/**
 * v0.17.7 space travel, phase 2: Mars dust storms, a weather-like event run by the server and synced to the players on Mars.
 *
 * <pre>
 *   calm      20-40 min (game time on Mars) between storms
 *   storm     3-6 min at a peak strength of 0.75-1.0, building up and dying down over 30 s each
 * </pre>
 * The clients draw it from the synced {@link #intensity}: the haze closes in (fog down to ~28 blocks at full strength), the fog
 * and sky turn brown-orange, dust streams on the wind, and the wind howls ({@code client/space/MarsWeatherClient}). No damage.
 *
 * <p>Phase 3 hook: {@link #intensity(ServerLevel)} / {@link #active(ServerLevel)} (dust-storm Raider ambushes), and
 * {@link #force} to start or end one (the Ares Colossus's phase 2). Test command: {@code /phspace storm} / {@code /phspace calm}.
 * The state lives in statics (one Mars per server) and is cleared by {@code ServerStateReset} via {@link #reset}.
 */
public final class MarsDustStorm {
	public static final int RAMP_TICKS = 600;
	public static final int CALM_MIN = 24_000, CALM_MAX = 48_000, STORM_MIN = 3_600, STORM_MAX = 7_200;

	private static float intensity, target, lastSent = -1;
	private static int timer = -1;

	private MarsDustStorm() {
	}

	/** The synced strength 0..1. */
	public record Payload(float intensity, float target) implements CustomPacketPayload {
		public static final Type<Payload> TYPE = new Type<>(ProjectHeroMod.id("mars_dust_storm"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Payload> CODEC = StreamCodec.of((buf, p) -> {
			buf.writeFloat(p.intensity);
			buf.writeFloat(p.target);
		}, buf -> new Payload(buf.readFloat(), buf.readFloat()));

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public static void initialize() {
		PayloadTypeRegistry.playS2C().register(Payload.TYPE, Payload.CODEC);
		ServerTickEvents.END_WORLD_TICK.register(level -> {
			if (level.dimension() == SpaceDimensions.MARS) {
				tick(level);
			}
		});
		ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, from, to) -> send(player));
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> send(handler.player));
	}

	/** The next storm strength step (pure: the gametests use it): {@code current} moves toward {@code target} by one ramp step. */
	public static float step(float current, float target) {
		float d = 1f / RAMP_TICKS;
		return current < target ? Math.min(target, current + d) : Math.max(target, current - d);
	}

	private static void tick(ServerLevel level) {
		if (timer < 0) {
			timer = CALM_MIN / 2 + level.random.nextInt(CALM_MAX - CALM_MIN);
		}
		if (--timer <= 0) {
			if (target <= 0) {
				target = 0.75f + level.random.nextFloat() * 0.25f;
				timer = STORM_MIN + level.random.nextInt(STORM_MAX - STORM_MIN);
			} else {
				target = 0;
				timer = CALM_MIN + level.random.nextInt(CALM_MAX - CALM_MIN);
			}
		}
		intensity = step(intensity, target);
		if (level.getGameTime() % 20 == 0 && (Math.abs(intensity - lastSent) > 0.005f || (intensity > 0 && level.getGameTime() % 200 == 0))) {
			lastSent = intensity;
			for (ServerPlayer p : level.players()) {
				ServerPlayNetworking.send(p, new Payload(intensity, target));
			}
		}
	}

	private static void send(ServerPlayer p) {
		boolean mars = p.level().dimension() == SpaceDimensions.MARS;
		ServerPlayNetworking.send(p, new Payload(mars ? intensity : 0, mars ? target : 0));
	}

	public static float intensity(ServerLevel level) {
		return level.dimension() == SpaceDimensions.MARS ? intensity : 0;
	}

	/** True while a storm is thick enough to hide things (phase 3's ambush trigger). */
	public static boolean active(ServerLevel level) {
		return intensity(level) > 0.3f;
	}

	/** Starts ({@code on}) or ends a storm now; it still builds and clears over {@link #RAMP_TICKS}. */
	public static void force(boolean on, int ticks) {
		target = on ? 1f : 0f;
		timer = on ? Math.max(RAMP_TICKS, ticks) : CALM_MIN;
	}

	/** Server stop: forget the storm. */
	public static void reset() {
		intensity = 0;
		target = 0;
		lastSent = -1;
		timer = -1;
	}

	/** For the gametests. */
	public static float currentIntensity() {
		return Mth.clamp(intensity, 0, 1);
	}
}
