package com.projecthero.mod.client.incursion;

import org.joml.Vector3f;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.cinematic.CinematicClient;
import com.projecthero.mod.client.shangchi.SkyRings;
import com.projecthero.mod.incursion.GateTimes;
import com.projecthero.mod.incursion.IncursionItems;
import com.projecthero.mod.incursion.latveria.LatveriaScenes;
import com.projecthero.mod.incursion.network.BrokenMindPayload;
import com.projecthero.mod.incursion.network.IncursionPayload;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 The Incursion on the player's side: the opening scene, Heliodor, the other Earth in the sky, the countdown and Broken Mind. */
public final class IncursionClient {
	private static final ResourceLocation EARTH = ProjectHeroMod.id("textures/environment/other_earth.png");
	/** How far away the sky is drawn, and how big the other Earth is there at first and before the last day (blocks from its middle to its edge). */
	private static final float DOME = 80, FIRST = 7, LAST = 40;
	/** How many ticks of the last day the orb takes to become the ground overhead, and to become an orb again when it is over. */
	private static final int TURN = 900, BACK = 170;
	/** The other Earth over us at the beginning and at the end of the last day, in blocks of its own. */
	private static final float HIGH = 130, LOW = 42, REACHED = 21;
	/** Where it hangs, and which way it leaves: seconds it takes to drift past. */
	private static final double YAW = Math.toRadians(150), HEIGHT = Math.toRadians(38);
	private static final int LEAVING = 240;
	private static final float BAR = 110;

	private static int remaining, total;
	/** Ticks of the client since the other Earth began to leave, or -1. */
	private static int leaving = -1;
	private static float size, leftAt;
	/** How fast the days pass and how far it is pushed back up ({@code IncursionPayload}); {@code part}: what of a tick has passed. */
	private static float pace = 1, lift, liftWas, liftTo, part;
	/** 0 an orb, 1 the ground overhead; {@code turnedAt}: what it was when it began to leave. */
	private static float turned, turnedWas, turnedAt;
	private static float shake;
	private static int mind, mindAge;

	private IncursionClient() {
	}

	public static void initialize() {
		GateScene scene = new GateScene();
		CinematicClient.register(GateTimes.FULL.id, scene);
		CinematicClient.register(GateTimes.SHORT.id, scene);
		net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap.INSTANCE.putBlock(IncursionItems.TROPHY, net.minecraft.client.renderer.RenderType.cutout());
		LatveriaFx latveria = new LatveriaFx();
		for (LatveriaScenes.Cut c : new LatveriaScenes.Cut[] { LatveriaScenes.SKY, LatveriaScenes.FIRST, LatveriaScenes.COMES, LatveriaScenes.THROW, LatveriaScenes.LAND, LatveriaScenes.FALLS, LatveriaScenes.THRONE, LatveriaScenes.THRONE_SHORT }) {
			CinematicClient.register(c.id, latveria);
		}
		EntityRendererRegistry.register(IncursionItems.HEX, HexEntityRenderer::new);
		net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(IncursionItems.THRONE_ENTITY, ThroneRenderer::new);
		EntityRendererRegistry.register(IncursionItems.EMERALD, c -> new HaazarethRenderer<>(c, "emerald", Hex.GREEN));
		EntityRendererRegistry.register(IncursionItems.AMETHYST, c -> new HaazarethRenderer<>(c, "amethyst", Hex.BLUE));
		EntityRendererRegistry.register(IncursionItems.WITCH_HEX, WitchHexRenderer::new);
		EntityRendererRegistry.register(IncursionItems.DOOM, IncursionDoomRenderer::new);
		EntityRendererRegistry.register(IncursionItems.SOUL, DamnedSoulRenderer::new);
		BattleworldFx battleworld = new BattleworldFx();
		for (LatveriaScenes.Cut c : com.projecthero.mod.incursion.battleworld.BattleworldScenes.all()) {
			CinematicClient.register(c.id, battleworld);
		}
		BattleworldClient.initialize();
		OtherClient.initialize();
		MachineClient.initialize();
		registerCaptain();
		EntityRendererRegistry.register(IncursionItems.HELIODOR, HeliodorRenderer::new);
		EntityRendererRegistry.register(IncursionItems.BOLT, HeliodorBoltRenderer::new);
		ClientPlayNetworking.registerGlobalReceiver(IncursionPayload.TYPE, (p, ctx) -> ctx.client().execute(() -> accept(p)));
		ClientPlayNetworking.registerGlobalReceiver(BrokenMindPayload.TYPE, (p, ctx) -> ctx.client().execute(() -> {
			mind = p.ticks();
			mindAge = 0;
		}));
		ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> c.execute(IncursionClient::reset));
		ClientTickEvents.END_CLIENT_TICK.register(IncursionClient::tick);
		ClientTickEvents.END_CLIENT_TICK.register(LatveriaAir::tick);
		WorldRenderEvents.AFTER_ENTITIES.register(LatveriaAir::render);
		HoldClient.initialize();
		WorldRenderEvents.AFTER_SETUP.register(IncursionClient::sky); // after the sky, before the first block
		HudRenderCallback.EVENT.register(IncursionClient::hud);
	}

	@SuppressWarnings({ "unchecked", "rawtypes" })
	private static void registerCaptain() {
		EntityRendererRegistry.register((net.minecraft.world.entity.EntityType) IncursionItems.CAPTAIN, DoombotCaptainRenderer::new);
	}

	/** Which way the other Earth hangs: straight up on the last day. */
	static Vec3 earthAt() {
		double up = Mth.lerp(turned, HEIGHT, Math.PI / 2);
		return new Vec3(Math.cos(YAW) * Math.cos(up), Math.sin(up), Math.sin(YAW) * Math.cos(up));
	}

	/** The other Earth is on its way. */
	static boolean coming() {
		return total > 0;
	}

	/** How many days the countdown has. */
	static int days() {
		return total <= 0 ? 4 : Math.max(1, Math.round(total / 24000f));
	}

	private static void accept(IncursionPayload p) {
		if (p.total() <= 0 && total > 0) {
			leaving = 0;
			leftAt = size;
			turnedAt = turned;
		} else if (p.total() > 0) {
			leaving = -1;
		}
		remaining = p.remaining();
		total = p.total();
		pace = p.pace();
		liftTo = p.lift();
	}

	/** How long the ground hangs overhead: the last day, or half of the time if there is only one. */
	private static int lastDay() {
		return com.projecthero.mod.incursion.hold.HoldRules.lastDay(total);
	}

	public static int remaining() {
		return remaining;
	}

	public static int total() {
		return MachineClient.running() ? 0 : total;
	}

	/** The ground above shakes for a moment, for whoever pushes against it. */
	static void shakeSky(float much) {
		shake = Math.max(shake, much);
	}

	private static void reset() {
		remaining = total = mind = 0;
		leaving = -1;
		size = turned = turnedWas = turnedAt = lift = liftWas = liftTo = shake = part = 0;
		pace = 1;
		OverheadEarth.drop();
		EarthBeam.forget();
	}

	private static void tick(Minecraft mc) {
		if (mc.level == null || mc.isPaused()) {
			return;
		}
		if (mind > 0) {
			mind--;
			mindAge++;
		}
		turnedWas = turned;
		liftWas = lift;
		lift += (liftTo - lift) * .08f;
		shake *= .92f;
		if (total > 0 && remaining > 0) {
			if (!MachineClient.running() && (part += pace) >= .9999f) { // the server says it again every ten seconds
				part = Math.max(0, part - 1);
				remaining--;
			}
			float want = grown(), to = turning();
			size = size == 0 ? want * .98f : size + (want - size) * .02f;
			turned = turnedWas == 0 && to > .05f ? to : turned + Mth.clamp(to - turned, -.004f, .004f);
		} else if (leaving >= 0) {
			turned = turnedAt * (1 - Hex.smooth(0, BACK, ++leaving));
			if (leaving > LEAVING + (turnedAt > 0 ? BACK : 0)) {
				leaving = -1;
				size = turned = 0;
				OverheadEarth.drop();
			}
		}
	}

	/** Slowly at first, more and more every day. */
	private static float grown() {
		float u = Mth.clamp((total - remaining) / (float) Math.max(1, total - lastDay()), 0, 1);
		return FIRST + (LAST - FIRST) * (float) Math.pow(u, 1.7);
	}

	/** The orb comes over us and opens into ground when the last day begins. */
	private static float turning() {
		return Mth.clamp((lastDay() - remaining) / (float) TURN, 0, 1);
	}

	/** Seen from the other one: how big ours is there, as the tangent of half its width. */
	static float wide() {
		return Math.max(.21f, size / DOME);
	}

	static float turned(float partial) {
		return Mth.lerp(partial, turnedWas, turned);
	}

	/** Whether it is the orb that hangs there, not yet the ground. */
	static boolean orb() {
		return turned < .06f || !OverheadEarth.of(false).ready();
	}

	/**
	 * The other Earth as ground overhead, or on its way there. {@code g} 0: exactly where and how big the orb was.
	 */
	private static OverheadEarth.Look over(float g, double yaw, double up, float wide, float partial, Vec3 eye) {
		OverheadEarth.Look l = new OverheadEarth.Look();
		float e = g * g * (3 - 2 * g), a = (float) Math.atan(wide), from = OverheadEarth.BALL * (1 / Mth.sin(a) - 1);
		l.ball = OverheadEarth.BALL * (float) Math.pow(60, Hex.smooth(0, 1, g));
		float u = 1 - Mth.clamp((remaining - partial * pace) / (float) Math.max(1, lastDay()), 0, 1), near = Mth.lerp((float) Math.pow(u, 1.2), HIGH, LOW) + 70 * Mth.lerp(partial, liftWas, lift);
		near *= (float) Math.max(.14, 1 - com.projecthero.mod.incursion.hold.HoldRules.climbed(eye.y, remaining, total)); // it comes nearer as we climb
		near = Mth.lerp(HoldClient.under(partial), near, REACHED + 9 * Mth.lerp(partial, liftWas, lift)); // or somebody has it in their hands
		l.away = (float) Math.exp(Mth.lerp(e, Math.log(from), Math.log(near)));
		l.up = Mth.lerp(Hex.smooth(0, .75f, g), up, Math.PI / 2);
		l.yaw = yaw;
		l.ground = Hex.smooth(.72f, 1, g);
		double x = Math.tanh(eye.x * .02 / 60) * 60 * e, z = Math.tanh(eye.z * .02 / 60) * 60 * e, c = Math.cos(yaw), s = Math.sin(yaw);
		l.shiftX = (float) (-x * s + z * c);
		l.shiftZ = (float) (-x * c - z * s);
		if (shake > .01f) {
			float t = Minecraft.getInstance().level.getGameTime() + partial;
			l.shiftX += Mth.sin(t * 2.3f) * shake;
			l.shiftZ += Mth.sin(t * 2.9f + 1) * shake;
			l.away += Mth.sin(t * 3.7f) * shake;
		}
		return l;
	}

	/** The Earth over us, as the sky shows it just now; {@code foot}: where the machine stands. Null: none to be seen. */
	static EarthBeam.Ball ball(float partial, Vec3 eye, Vec3 foot) {
		Minecraft mc = Minecraft.getInstance();
		boolean there = mc.level.dimension() == com.projecthero.mod.incursion.other.OtherEarth.DIMENSION;
		float g = turned(partial), far = Math.max(48, mc.gameRenderer.getRenderDistance()) * 1.5f;
		if (size <= 0) {
			return null;
		}
		if (g > .06f && OverheadEarth.of(!there).ready()) {
			OverheadEarth.Look l = there ? over(g, OtherClient.YAW, OtherClient.HEIGHT, wide(), partial, eye) : over(g, YAW, HEIGHT, size / DOME, partial, eye);
			if (l.ground > .5f) {
				return new EarthBeam.Ball(new Vec3(foot.x, eye.y + l.away - 3, foot.z), 0, true);
			}
			double sin = l.ball / (l.ball + l.away);
			Vec3 n = new Vec3(Math.cos(l.yaw) * Math.cos(l.up), Math.sin(l.up), Math.sin(l.yaw) * Math.cos(l.up));
			return new EarthBeam.Ball(eye.add(n.scale(far)), far * sin, false);
		}
		double yaw = there ? OtherClient.YAW : YAW, up = there ? OtherClient.HEIGHT : HEIGHT;
		Vec3 n = new Vec3(Math.cos(yaw) * Math.cos(up), Math.sin(up), Math.sin(yaw) * Math.cos(up));
		return new EarthBeam.Ball(eye.add(n.scale(far)), there ? far * wide() : far * Math.sin(Math.atan(size / DOME)), false);
	}

	/** What the crash begins with: they come together. {@code t}: seconds of the scene. False: not made yet. */
	static boolean meets(WorldRenderContext ctx, float t, float partial) {
		Minecraft mc = Minecraft.getInstance();
		Vec3 eye = ctx.camera().getPosition();
		OverheadEarth.Look l = over(1, YAW, Math.PI / 2, 1, partial, eye);
		float k = Hex.smooth(0, 5.4f, t);
		l.away = Mth.lerp(k * k, LOW, 19);
		l.shiftX += Mth.sin(t * 31) * .25f * k;
		l.shiftZ += Mth.sin(t * 37) * .25f * k;
		l.burn = Hex.smooth(0, 4, t);
		return OverheadEarth.of(mc.level.dimension() != com.projecthero.mod.incursion.other.OtherEarth.DIMENSION).draw(ctx, l, mc.level.getSkyDarken(partial), fog(), 0, mc.level.getGameTime() + partial);
	}

	private static float[] fog() {
		return RenderSystem.getShaderFogColor().clone();
	}

	public static boolean mindBroken() {
		return mind > 0;
	}

	// ================================================================ the other Earth

	private static void sky(WorldRenderContext ctx) {
		Minecraft mc = Minecraft.getInstance();
		CinematicClient.Playing scene = CinematicClient.mine();
		float partial = ctx.tickCounter().getGameTimeDeltaPartialTick(false), look = scene != null && scene.script == LatveriaScenes.SKY ? LatveriaScenes.SKY.at(scene.time(partial)) : -1;
		if (mc.level == null || ctx.camera().getFluidInCamera() != net.minecraft.world.level.material.FogType.NONE) {
			return;
		}
		if (scene != null && scene.script == com.projecthero.mod.incursion.battleworld.BattleworldScenes.CRASH) {
			BattleworldFx.overhead(ctx, scene, partial);
			return;
		}
		boolean there = mc.level.dimension() == com.projecthero.mod.incursion.other.OtherEarth.DIMENSION;
		float g = turned(partial), day = mc.level.getSkyDarken(partial);
		if (scene == null && g > 0 && (there || mc.level.dimension() == Level.OVERWORLD)) { // ours over his, or his over ours
			OverheadEarth.Look l = there ? over(g, OtherClient.YAW, OtherClient.HEIGHT, wide(), partial, ctx.camera().getPosition())
					: over(g, YAW, HEIGHT, (leaving >= 0 ? leftAt : size) / DOME, partial, ctx.camera().getPosition());
			l.alpha = Hex.smooth(0, .05f, g);
			if (g > .06f && OverheadEarth.of(!there).ready()) {
				l.alpha = 1;
				OverheadEarth.of(!there).draw(ctx, l, day, fog(), mc.level.getRainLevel(partial), mc.level.getGameTime() + partial);
				SkyRings.draw(ctx, l.away, day, mc.level.getRainLevel(partial), partial); // Shang-Chi's, against it
				return;
			}
			pending = l;
		}
		if (!there && total > 0 && remaining < lastDay() + 2400) {
			OverheadEarth.of(true).ready();
		}
		orb(ctx, mc, scene, look, partial);
		if (pending != null) {
			OverheadEarth.of(!there).draw(ctx, pending, day, fog(), mc.level.getRainLevel(partial), mc.level.getGameTime() + partial);
			pending = null;
		}
		if (scene == null) {
			SkyRings.draw(ctx, 150, day, mc.level.getRainLevel(partial), partial); // the last of them, when it has gone meanwhile
		}
	}

	private static OverheadEarth.Look pending;

	private static void orb(WorldRenderContext ctx, Minecraft mc, CinematicClient.Playing scene, float look, float partial) {
		if (mc.level.dimension() != Level.OVERWORLD || look < 0 && (size <= 0 || scene != null) || look >= 0 && (look < .9f || look > 5.7f)) {
			return;
		}
		float time = mc.level.getGameTime() + partial, r = size, away = 0;
		double yaw = YAW, up = HEIGHT;
		if (leaving >= 0) { // it slides over and shrinks away behind the horizon
			away = Mth.clamp((leaving + partial - (turnedAt > 0 ? BACK : 0)) / LEAVING, 0, 1);
			float e = away * away;
			yaw += e * 1.9;
			up += Math.sin(away * Math.PI) * .25 - e * .55;
			r = leftAt * (1 - e * .8f);
		}
		// what the weather and the sun leave of it
		float seen = (1 - mc.level.getRainLevel(partial) * .75f) * (1 - Mth.clamp((away - .8f) * 5, 0, 1)), night = mc.level.getStarBrightness(partial) * 2;
		if (look >= 0) { // scene 2: the clouds tear open and there it is
			yaw = YAW;
			up = HEIGHT;
			r = 9 + .12f * look;
			seen = Hex.smooth(1, 2.6f, look);
			night = 1;
		}
		Vector3f n = new Vector3f((float) (Math.cos(yaw) * Math.cos(up)), (float) Math.sin(up), (float) (Math.sin(yaw) * Math.cos(up))), c = new Vector3f(n).mul(DOME);
		Vector3f x = new Vector3f(n).cross(0, 1, 0).normalize(), y = new Vector3f(x).cross(n).normalize();
		float fogStart = RenderSystem.getShaderFogStart(), fogEnd = RenderSystem.getShaderFogEnd();
		RenderSystem.setShaderFogStart(1e6f);
		RenderSystem.setShaderFogEnd(2e6f);
		var view = RenderSystem.getModelViewStack();
		view.pushMatrix();
		view.set(ctx.positionMatrix());
		RenderSystem.applyModelViewMatrix();
		RenderSystem.depthMask(false);
		RenderSystem.disableDepthTest(); // nothing but the sky is there yet
		RenderSystem.enableBlend();
		RenderSystem.disableCull();
		RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
		RenderSystem.setShader(GameRenderer::getPositionColorShader);
		BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
		float pulse = .85f + .15f * Mth.sin(time * .03f);
		int seg = 40;
		for (int i = 0; i < seg; i++) { // his green round its edge
			for (int k = 0; k < 2; k++) {
				float w = k == 0 ? 1.55f : 1.16f, a0 = i * Mth.TWO_PI / seg, a1 = (i + 1) * Mth.TWO_PI / seg, al = (k == 0 ? .16f : .3f) * seen * pulse;
				ring(b, c, x, y, r * .96f, a0, al);
				ring(b, c, x, y, r * w, a0, 0);
				ring(b, c, x, y, r * w, a1, 0);
				ring(b, c, x, y, r * .96f, a1, al);
			}
		}
		draw(b);
		RenderSystem.defaultBlendFunc();
		RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
		RenderSystem.setShaderTexture(0, EARTH);
		b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
		int al = (int) (255 * seen * Mth.clamp(.86f + night * .14f, 0, 1));
		float turn = .2f + time * 6e-6f, cs = Mth.cos(turn) * r, sn = Mth.sin(turn) * r;
		for (int i = 0; i < 4; i++) {
			float u = i == 0 || i == 1 ? -1 : 1, v = i == 0 || i == 3 ? 1 : -1, p = u * cs - v * sn, q = u * sn + v * cs;
			b.addVertex(c.x + x.x * p + y.x * q, c.y + x.y * p + y.y * q, c.z + x.z * p + y.z * q).setUv((u + 1) / 2, (1 - v) / 2).setColor(248, 255, 250, al);
		}
		draw(b);
		air(n, c, x, y, r, seen, mc.level.getSunAngle(partial), night);
		RenderSystem.enableCull();
		RenderSystem.disableBlend();
		RenderSystem.enableDepthTest();
		RenderSystem.depthMask(true);
		view.popMatrix();
		RenderSystem.applyModelViewMatrix();
		RenderSystem.setShaderFogStart(fogStart);
		RenderSystem.setShaderFogEnd(fogEnd);
	}

	/** What makes a ball of the picture: its dark side away from the sun, and the air round its edge. */
	private static void air(Vector3f n, Vector3f c, Vector3f x, Vector3f y, float r, float seen, float sunAt, float night) {
		Vector3f sun = new Vector3f(-Mth.sin(sunAt), Mth.cos(sunAt), .25f).normalize(), one = new Vector3f();
		if (night > .5f) { // the sun is behind the ground: it lights the lower edge
			sun.set(-Mth.sin(sunAt), Math.max(-.35f, Mth.cos(sunAt)), .25f).normalize();
		}
		RenderSystem.setShader(GameRenderer::getPositionColorShader);
		int seg = 40, out = 12;
		for (int pass = 0; pass < 2; pass++) {
			if (pass == 1) {
				RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
			}
			BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
			for (int j = 0; j < out; j++) {
				for (int i = 0; i < seg; i++) {
					for (int k = 0; k < 4; k++) {
						float q = (j + (k == 1 || k == 2 ? 1 : 0)) / (float) out, f = (float) Math.sqrt(q), a = (i + (k > 1 ? 1 : 0)) * Mth.TWO_PI / seg, p = Mth.cos(a) * f, s = Mth.sin(a) * f, z = (float) Math.sqrt(Math.max(0, 1 - f * f));
						one.set(x).mul(p).add(y.x * s, y.y * s, y.z * s).sub(n.x * z, n.y * z, n.z * z);
						float lit = one.dot(sun), day = Hex.smooth(-.35f, .45f, lit), rim = (1 - z) * (1 - z) * (1 - z);
						b.addVertex(c.x + (x.x * p + y.x * s) * r, c.y + (x.y * p + y.y * s) * r, c.z + (x.z * p + y.z * s) * r);
						if (pass == 0) {
							b.setColor(4, 10, 26, (int) (255 * seen * (1 - day) * .62f));
						} else {
							b.setColor(96, 190, 255, (int) (255 * seen * rim * (.22f + .6f * day)));
						}
					}
				}
			}
			draw(b);
		}
		RenderSystem.defaultBlendFunc();
	}

	private static void ring(BufferBuilder b, Vector3f c, Vector3f x, Vector3f y, float r, float a, float alpha) {
		float p = Mth.cos(a) * r, q = Mth.sin(a) * r;
		b.addVertex(c.x + x.x * p + y.x * q, c.y + x.y * p + y.y * q, c.z + x.z * p + y.z * q).setColor(70, 255, 120, (int) (alpha * 255));
	}

	private static void draw(BufferBuilder b) {
		MeshData d = b.build();
		if (d != null) {
			BufferUploader.drawWithShader(d);
		}
	}

	// ================================================================ the screen

	private static void hud(GuiGraphics g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.options.hideGui || CinematicClient.active()) {
			return;
		}
		int w = g.guiWidth(), h = g.guiHeight();
		if (mind > 0) {
			float k = Math.min(1, Math.min(mindAge / 4f, mind / 12f)) * (.75f + .25f * Mth.sin(mindAge * .7f));
			int n = Math.max(1, h / 5); // one ring a pixel, so no steps show
			for (int i = 0; i < n; i++) {
				float q = 1 - i / (float) n;
				int c = (int) (k * 120 * q * q) << 24 | 0xD0101C;
				g.fill(i, i, w - i, i + 1, c);
				g.fill(i, h - i - 1, w - i, h - i, c);
				g.fill(i, i + 1, i + 1, h - i - 1, c);
				g.fill(w - i - 1, i + 1, w - i, h - i - 1, c);
			}
		}
		if (total <= 0 || MachineClient.running()) {
			return;
		}
		int days = Math.max(1, Math.round(total / 24000f)), day = Math.min(days, days - (remaining - 1) / 24000), secs = remaining / 20;
		boolean last = remaining <= 24000;
		Component text = Component.translatable("hud.projecthero.incursion", day, days, String.format("%d:%02d", secs / 60, secs % 60));
		int x = w - (int) BAR - 6, y = 54, green = last ? 0xFFFF5A4A : 0xFF4CE37A, tw = mc.font.width(text);
		float fit = Math.min(1, BAR / tw);
		g.pose().pushPose();
		g.pose().translate(x, y, 0);
		g.pose().scale(fit, fit, 1);
		g.drawString(mc.font, text, 0, 0, last ? 0xFFFFC9C2 : 0xFFE6F5EA, true);
		g.pose().popPose();
		int full = (int) (BAR * remaining / total);
		g.fill(x, y + 11, x + (int) BAR, y + 12, 0x80000000);
		g.fill(x, y + 11, x + full, y + 12, green);
		if (pace < .99f && pace > 0) {
			int line = y + 15;
			for (var part : mc.font.split(Component.translatable(pace > .4f ? "hud.projecthero.incursion.half" : "hud.projecthero.incursion.quarter"), (int) BAR)) {
				g.drawString(mc.font, part, x, line, 0xFF7FE8FF, true);
				line += 9;
			}
		}
	}
}
