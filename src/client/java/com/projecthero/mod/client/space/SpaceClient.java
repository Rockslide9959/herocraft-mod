package com.projecthero.mod.client.space;

import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.space.SpaceMath;
import com.projecthero.mod.space.SpaceSeamlessPayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.DimensionRenderingRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * v0.17.7 space travel, client side: the skies of space and the three planets, the overworld's high-altitude sky (called from
 * {@code SpaceOverworldSkyMixin}), the seamless-hand-off flag ({@code SpaceSeamlessScreenMixin}) and the HUD ({@link SpaceHud}).
 *
 * <pre>
 *   overworld Y 320..3900  vanilla sky + the space layers fading in (navy, black, stars, the Earth curve, the planets)
 *   overworld Y 3900+      the space sky only -- identical to space's at the hand-off line
 *   space                  black, stars, Milky Way, a hard white sun, the Earth below, the planets at their coordinates
 *   Moon                   black sky, the Earth cube hanging overhead (lit and night faces = its phases), a hard sun
 *   Mars                   butterscotch day sky / brown-black night, a small sun with a blue halo, two tiny moons, dusty haze
 *   icy moon               black sky, the ringed giant filling a big piece of it, a far small sun
 * </pre>
 */
public final class SpaceClient {
	/** The Earth's direction in the Moon's sky (tidally locked, so it never moves) and its angular radius. */
	static final Vector3f EARTH_FROM_MOON = new Vector3f(0.25f, 0.72f, -0.65f).normalize();
	static final float EARTH_FROM_MOON_ANGLE = (float) Math.toRadians(8.5);
	/** The ringed giant in the icy moon's sky. */
	static final Vector3f GIANT_FROM_ICY = new Vector3f(-0.45f, 0.52f, 0.74f).normalize();
	static final float GIANT_FROM_ICY_ANGLE = (float) Math.toRadians(15);

	private static long seamlessUntil;

	private SpaceClient() {
	}

	public static void initialize() {
		DimensionRenderingRegistry.registerDimensionEffects(SpaceDimensions.SPACE_EFFECTS, new Effects(0, 0, 0, false));
		DimensionRenderingRegistry.registerDimensionEffects(SpaceDimensions.MOON_EFFECTS, new Effects(0, 0, 0, false));
		DimensionRenderingRegistry.registerDimensionEffects(SpaceDimensions.MARS_EFFECTS, new Effects(0.78f, 0.6f, 0.42f, true));
		DimensionRenderingRegistry.registerDimensionEffects(SpaceDimensions.ICY_MOON_EFFECTS, new Effects(0.01f, 0.015f, 0.03f, false));
		DimensionRenderingRegistry.registerSkyRenderer(SpaceDimensions.SPACE, SpaceClient::renderSpace);
		DimensionRenderingRegistry.registerSkyRenderer(SpaceDimensions.MOON, SpaceClient::renderMoon);
		DimensionRenderingRegistry.registerSkyRenderer(SpaceDimensions.MARS, SpaceClient::renderMars);
		DimensionRenderingRegistry.registerSkyRenderer(SpaceDimensions.ICY_MOON, SpaceClient::renderIcy);
		DimensionRenderingRegistry.registerDimensionEffects(SpaceDimensions.VILTRUM_EFFECTS, new Effects(0.86f, 0.44f, 0.24f, true)); // v0.18.7
		DimensionRenderingRegistry.registerSkyRenderer(SpaceDimensions.VILTRUM, SpaceClient::renderViltrum);
		for (var dim : new net.minecraft.resources.ResourceKey[] { SpaceDimensions.SPACE, SpaceDimensions.MOON, SpaceDimensions.MARS,
				SpaceDimensions.ICY_MOON, SpaceDimensions.VILTRUM }) {
			@SuppressWarnings("unchecked")
			net.minecraft.resources.ResourceKey<Level> k = (net.minecraft.resources.ResourceKey<Level>) dim;
			DimensionRenderingRegistry.registerCloudRenderer(k, ctx -> {
			});
			DimensionRenderingRegistry.registerWeatherRenderer(k, ctx -> {
			});
		}
		ClientPlayNetworking.registerGlobalReceiver(SpaceSeamlessPayload.TYPE, (payload, ctx) -> seamlessUntil = System.currentTimeMillis() + 2500);
		HudRenderCallback.EVENT.register(SpaceHud::render);
		com.projecthero.mod.client.space.village.MoonVillageClient.initialize(); // v0.18.2: the Moonfolk and their villages
		com.projecthero.mod.client.space.mars.MarsClient.initialize(); // v0.18.2: Mars and the Trials of Ares
		com.projecthero.mod.client.space.belt.VoidmawClient.initialize(); // v0.18.2: the Voidmaw
		MarsWeatherClient.initialize(); // phase 2: Mars dust storms + dust devils, the crystal cluster render layer
		MoonClient.initialize(); // v0.18.2
		MarsRegionClient.initialize(); // v0.18.2: Mars's regions
		com.projecthero.mod.client.space.suit.SpaceSuitClient.initialize(); // v0.18.2: the Space Suit and the Oxygen Filler
		com.projecthero.mod.client.space.viltrum.ViltrumClient.initialize(); // v0.18.7: Planet Viltrum
	}

	/** True for a moment after the server announced a seamless dimension change: the loading screen is skipped. */
	public static boolean seamlessPending() {
		return System.currentTimeMillis() < seamlessUntil;
	}

	/** No clouds, no ground, no sunrise, a fixed fog colour (Mars' fog dims at night). */
	static final class Effects extends DimensionSpecialEffects {
		private final float r, g, b;
		private final boolean dims;

		Effects(float r, float g, float b, boolean dims) {
			super(Float.NaN, false, SkyType.NONE, false, false);
			this.r = r;
			this.g = g;
			this.b = b;
			this.dims = dims;
		}

		@Override
		public Vec3 getBrightnessDependentFogColor(Vec3 color, float brightness) {
			float k = dims ? 0.12f + 0.88f * brightness : 1f;
			return new Vec3(r * k, g * k, b * k);
		}

		@Override
		public boolean isFoggyAt(int x, int y) {
			return false;
		}

		@Override
		public float[] getSunriseColor(float timeOfDay, float partialTick) {
			return null;
		}
	}

	// ---------------------------------------------------------------- the skies

	private static float time(WorldRenderContext ctx) {
		ClientLevel l = Minecraft.getInstance().level;
		return (l == null ? 0 : l.getGameTime()) + ctx.tickCounter().getGameTimeDeltaPartialTick(false);
	}

	private static float timeOfDay(float pt) {
		ClientLevel l = Minecraft.getInstance().level;
		return l == null ? 0 : l.getTimeOfDay(pt);
	}

	static void renderSpace(WorldRenderContext ctx) {
		float pt = ctx.tickCounter().getGameTimeDeltaPartialTick(false);
		SpaceSky.drawSpaceView(new Matrix4f(ctx.positionMatrix()), new Matrix4f(ctx.projectionMatrix()), ctx.camera().getPosition(), time(ctx),
				SpaceSky.sunDir(timeOfDay(pt)), SpaceSky.Layers.SPACE);
	}

	static void renderMoon(WorldRenderContext ctx) {
		Matrix4f view = new Matrix4f(ctx.positionMatrix()), proj = new Matrix4f(ctx.projectionMatrix());
		float pt = ctx.tickCounter().getGameTimeDeltaPartialTick(false);
		Vector3f sun = SpaceSky.sunDir(timeOfDay(pt));
		float t = time(ctx);
		SpaceSky.begin();
		SpaceSky.dome(view, 0, 0, 0.004f, 1, 0.01f, 0.01f, 0.012f, 1);
		SpaceSky.backdrop(view, proj, t, 0.9f, 0.8f);
		SpaceSky.sun(view, sun, 4f, 18f, 1, 1, 1, MoonClient.sun(pt));
		SpaceSky.fixedBody(view, EARTH_FROM_MOON, EARTH_FROM_MOON_ANGLE, SpaceTextures.EARTH, t * 0.00004f, sun, 1f, true, false);
		SpaceSky.end();
	}

	static void renderMars(WorldRenderContext ctx) {
		Matrix4f view = new Matrix4f(ctx.positionMatrix()), proj = new Matrix4f(ctx.projectionMatrix());
		if (com.projecthero.mod.client.space.mars.city.MarsCitiesClient.deep() >= 1) { // v0.18.2: no sky in the deep, only its haze
			float r = com.projecthero.mod.client.space.mars.city.MarsCitiesClient.R, g = com.projecthero.mod.client.space.mars.city.MarsCitiesClient.G,
					b = com.projecthero.mod.client.space.mars.city.MarsCitiesClient.B;
			SpaceSky.begin();
			SpaceSky.dome(view, r, g, b, 1, r, g, b, 1);
			SpaceSky.end();
			return;
		}
		float pt = ctx.tickCounter().getGameTimeDeltaPartialTick(false);
		Vector3f sun = SpaceSky.sunDir(timeOfDay(pt));
		float t = time(ctx);
		float day = Mth.clamp(sun.y * 2.5f + 0.35f, 0f, 1f);
		SpaceSky.begin();
		// the butterscotch sky by day (paler at the horizon), a dark brown-black by night
		// v0.18.2: each region tints it its own way
		float[] up = { Mth.lerp(day, 0.02f, 0.72f), Mth.lerp(day, 0.015f, 0.52f), Mth.lerp(day, 0.02f, 0.34f) };
		float[] low = { Mth.lerp(day, 0.05f, 0.86f), Mth.lerp(day, 0.035f, 0.68f), Mth.lerp(day, 0.03f, 0.5f) };
		MarsRegionClient.sky(up, 0, day);
		MarsRegionClient.sky(low, 3, day);
		SpaceSky.dome(view, up[0], up[1], up[2], 1, low[0], low[1], low[2], 1);
		SpaceSky.backdrop(view, proj, t, (1 - day) * 0.85f, (1 - day) * 0.6f);
		// a smaller, paler sun with the blue Martian glow round it
		SpaceSky.sun(view, sun, 3f, 14f, 0.75f, 0.9f, 1.25f, 1f);
		// Phobos and Deimos: two small grey moons drifting across
		Vector3f phobos = new Vector3f(Mth.cos(t * 0.0009f), 0.35f + 0.25f * Mth.sin(t * 0.0009f), Mth.sin(t * 0.0009f)).normalize();
		Vector3f deimos = new Vector3f(-Mth.cos(t * 0.0003f + 2f), 0.5f, Mth.sin(t * 0.0003f + 2f)).normalize();
		SpaceSky.fixedBody(view, phobos, (float) Math.toRadians(0.9), SpaceTextures.MOON, t * 0.0002f, sun, 1f, false, false);
		SpaceSky.fixedBody(view, deimos, (float) Math.toRadians(0.45), SpaceTextures.MOON, t * 0.0001f, sun, 1f, false, false);
		MarsWeatherClient.skyOverlay(view, day); // phase 2: the dust storm veil
		SpaceSky.end();
	}

	/**
	 * v0.18.7 Viltrum: a hazy orange sky, paler and thicker at the horizon, deep red-black at night; a big dull sun in the haze; a pale
	 * crimson moon; stars only at night.
	 */
	static void renderViltrum(WorldRenderContext ctx) {
		Matrix4f view = new Matrix4f(ctx.positionMatrix()), proj = new Matrix4f(ctx.projectionMatrix());
		float pt = ctx.tickCounter().getGameTimeDeltaPartialTick(false);
		Vector3f sun = SpaceSky.sunDir(timeOfDay(pt));
		float t = time(ctx);
		float day = Mth.clamp(sun.y * 2.5f + 0.35f, 0f, 1f);
		SpaceSky.begin();
		SpaceSky.dome(view, Mth.lerp(day, 0.05f, 0.80f), Mth.lerp(day, 0.012f, 0.36f), Mth.lerp(day, 0.012f, 0.16f), 1,
				Mth.lerp(day, 0.12f, 0.96f), Mth.lerp(day, 0.03f, 0.62f), Mth.lerp(day, 0.02f, 0.32f), 1);
		SpaceSky.backdrop(view, proj, t, (1 - day) * 0.7f, (1 - day) * 0.35f);
		SpaceSky.sun(view, sun, 6f, 22f, 1.25f, 0.82f, 0.5f, 0.9f);
		Vector3f moon = new Vector3f(-sun.x, -sun.y * 0.8f + 0.25f, -sun.z + 0.3f).normalize();
		SpaceSky.fixedBody(view, moon, (float) Math.toRadians(2.2), SpaceTextures.MARS, t * 0.00008f, sun, 1f, false, false);
		SpaceSky.end();
	}

	static void renderIcy(WorldRenderContext ctx) {
		Matrix4f view = new Matrix4f(ctx.positionMatrix()), proj = new Matrix4f(ctx.projectionMatrix());
		float pt = ctx.tickCounter().getGameTimeDeltaPartialTick(false);
		Vector3f sun = SpaceSky.sunDir(timeOfDay(pt));
		float t = time(ctx);
		SpaceSky.begin();
		SpaceSky.dome(view, 0, 0, 0.006f, 1, 0.01f, 0.014f, 0.025f, 1);
		SpaceSky.backdrop(view, proj, t, 1f, 0.9f);
		SpaceSky.sun(view, sun, 2f, 9f, 1, 1, 1, 1);
		SpaceSky.fixedBody(view, GIANT_FROM_ICY, GIANT_FROM_ICY_ANGLE, SpaceTextures.GIANT, t * 0.00005f, sun, 1f, false, true);
		SpaceSky.end();
	}

	// ---------------------------------------------------------------- the overworld above the build limit

	/**
	 * The overworld sky above Y 320: {@code full} = vanilla's sky is skipped (Y 3900+) and the space sky drawn whole; otherwise the
	 * space layers go over vanilla's at their fades. Below Y 320 this is never called, so the game looks exactly vanilla.
	 */
	public static void renderOverworld(Matrix4f view, Matrix4f proj, float pt, Camera camera, boolean full) {
		Vec3 p = camera.getPosition();
		double y = p.y;
		float navy = SpaceMath.navyFade(y), black = SpaceMath.blackFade(y);
		SpaceSky.Layers l;
		if (full) {
			l = SpaceSky.Layers.SPACE;
		} else {
			float r = Mth.lerp(black, 0.03f, 0f), g = Mth.lerp(black, 0.06f, 0f), b = Mth.lerp(black, 0.19f, 0.004f);
			float dome = Mth.clamp(navy * 0.75f + black * 0.25f, 0f, 1f);
			float stars = SpaceMath.starFade(y);
			l = new SpaceSky.Layers(dome, r, g, b, stars, stars, stars, SpaceMath.earthFade(y), SpaceMath.planetFade(y));
		}
		ClientLevel level = Minecraft.getInstance().level;
		float t = (level == null ? 0 : level.getGameTime()) + pt;
		SpaceSky.drawSpaceView(view, proj, SpaceMath.overworldToSpaceFrame(p.x, p.y, p.z), t, SpaceSky.sunDir(timeOfDay(pt)), l);
	}
}
