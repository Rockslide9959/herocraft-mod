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
	/** How far away the sky is drawn, and how big the other Earth is there on the first and on the last day (blocks from its middle to its edge). */
	private static final float DOME = 80, FIRST = 7, LAST = 27;
	/** Where it hangs, and which way it leaves: seconds it takes to drift past. */
	private static final double YAW = Math.toRadians(150), HEIGHT = Math.toRadians(38);
	private static final int LEAVING = 240;
	private static final float BAR = 110;

	private static int remaining, total;
	/** Ticks of the client since the other Earth began to leave, or -1. */
	private static int leaving = -1;
	private static float size, leftAt;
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
		WorldRenderEvents.AFTER_ENTITIES.register(IncursionClient::sky);
		HudRenderCallback.EVENT.register(IncursionClient::hud);
	}

	@SuppressWarnings({ "unchecked", "rawtypes" })
	private static void registerCaptain() {
		EntityRendererRegistry.register((net.minecraft.world.entity.EntityType) IncursionItems.CAPTAIN, DoombotCaptainRenderer::new);
	}

	/** Which way the other Earth hangs. */
	static Vec3 earthAt() {
		return new Vec3(Math.cos(YAW) * Math.cos(HEIGHT), Math.sin(HEIGHT), Math.sin(YAW) * Math.cos(HEIGHT));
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
		} else if (p.total() > 0) {
			leaving = -1;
		}
		remaining = p.remaining();
		total = p.total();
	}

	private static void reset() {
		remaining = total = mind = 0;
		leaving = -1;
		size = 0;
	}

	private static void tick(Minecraft mc) {
		if (mc.level == null || mc.isPaused()) {
			return;
		}
		if (mind > 0) {
			mind--;
			mindAge++;
		}
		if (total > 0 && remaining > 0) {
			remaining--; // the server says it again every ten seconds
			float want = grown();
			size = size == 0 ? want * .98f : size + (want - size) * .02f;
		} else if (leaving >= 0 && ++leaving > LEAVING) {
			leaving = -1;
			size = 0;
		}
	}

	/** Slowly at first, more and more every day. */
	private static float grown() {
		float u = 1 - Mth.clamp(remaining / (float) total, 0, 1);
		return FIRST + (LAST - FIRST) * (float) Math.pow(u, 1.5);
	}

	public static boolean mindBroken() {
		return mind > 0;
	}

	// ================================================================ the other Earth

	private static void sky(WorldRenderContext ctx) {
		Minecraft mc = Minecraft.getInstance();
		CinematicClient.Playing scene = CinematicClient.mine();
		float partial = ctx.tickCounter().getGameTimeDeltaPartialTick(false), look = scene != null && scene.script == LatveriaScenes.SKY ? LatveriaScenes.SKY.at(scene.time(partial)) : -1;
		if (mc.level == null || mc.level.dimension() != Level.OVERWORLD || look < 0 && (size <= 0 || scene != null) || look >= 0 && (look < .9f || look > 5.7f)) {
			return;
		}
		float time = mc.level.getGameTime() + partial, r = size, away = 0;
		double yaw = YAW, up = HEIGHT;
		if (leaving >= 0) { // it slides over and shrinks away behind the horizon
			away = Mth.clamp((leaving + partial) / LEAVING, 0, 1);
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
		RenderSystem.depthMask(false);
		RenderSystem.enableDepthTest();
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
			b.addVertex(c.x + x.x * p + y.x * q, c.y + x.y * p + y.y * q, c.z + x.z * p + y.z * q).setUv((u + 1) / 2, (1 - v) / 2).setColor(235, 255, 240, al);
		}
		draw(b);
		RenderSystem.enableCull();
		RenderSystem.disableBlend();
		RenderSystem.depthMask(true);
		RenderSystem.setShaderFogStart(fogStart);
		RenderSystem.setShaderFogEnd(fogEnd);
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
	}
}
