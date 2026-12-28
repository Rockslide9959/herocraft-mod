package com.projecthero.mod.client.incursion;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.client.cinematic.CinematicClient;
import com.projecthero.mod.incursion.latveria.LatveriaScenes;
import com.projecthero.mod.incursion.machines.MachineEntity;
import com.projecthero.mod.incursion.machines.MachineItems;
import com.projecthero.mod.incursion.machines.MachinePayload;
import com.projecthero.mod.incursion.machines.MachineScenes;
import com.projecthero.mod.incursion.machines.Machines;
import com.projecthero.mod.incursion.other.OtherEarth;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** v0.18.11: Doom's two machines as one sees them outside the scenes: where they stand, on somebody's back, their beam, and the half hour on the screen. */
final class MachineClient {
	static final Hex.Ink BLUE = new Hex.Ink(new float[] { .16f, .55f, 1 }, new float[] { .55f, .85f, 1.1f });
	/** Which way our own Earth hangs over his City. */
	static final Vec3 OURS = new Vec3(.045, .74, -.67).normalize();
	private static final MachinePayload NONE = new MachinePayload(0, -1, 0, 0, 0, 0);
	private static MachinePayload now = NONE;
	private static long since;
	private static int doomSide = -1;

	private MachineClient() {
	}

	static void initialize() {
		MachineFx fx = new MachineFx();
		for (LatveriaScenes.Cut c : MachineScenes.all()) {
			CinematicClient.register(c.id, fx);
		}
		EntityRendererRegistry.register(MachineItems.MACHINE, Renderer::new);
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, ctx) -> {
			if (renderer instanceof PlayerRenderer p) {
				helper.register(new OnBack(p));
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(MachinePayload.TYPE, (m, ctx) -> ctx.client().execute(() -> {
			now = m;
			doomSide = (m.beaten() >> 2 & 3) > 0 ? (m.beaten() >> 2 & 3) - 1 : doomSide;
			since = net.minecraft.Util.getMillis();
		}));
		ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> c.execute(() -> now = NONE));
		HudRenderCallback.EVENT.register(MachineClient::hud);
		net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.AFTER_ENTITIES.register(ctx -> EarthBeam.world(ctx)); // after our own Earth over his City
	}

	/** Which Earth Doom came to, also just after it is all over. */
	static int doomSide() {
		return doomSide;
	}

	/** Both machines are running: their time takes the place of the countdown's. */
	static boolean running() {
		return now.left() > 0;
	}

	// ================================================================ the half hour

	private static void hud(GuiGraphics g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.options.hideGui || CinematicClient.active() || !running()) {
			return;
		}
		if (now.fallen() > 0) {
			middle(g, mc, Component.translatable("hud.projecthero.machines.fallen", now.fallen()), 0xFFFF6A5A);
		}
		// under the boss bars when the window is narrow
		int w = 146, h = 66, x = g.guiWidth() - w - 6, bars = com.projecthero.mod.client.gui.IronManVisorHud.bossBars(mc),
				y = x - 4 < g.guiWidth() / 2 + 92 ? Math.max(50, 14 + bars * 19) : 50, secs = Math.max(0, now.left() / 20 - (int) Math.min(1, (net.minecraft.Util.getMillis() - since) / 1000));
		int doom = (now.beaten() >> 2 & 3) - 1, bots = now.beaten() >> 5 & 31;
		boolean visit = (now.beaten() & 16) != 0, danger = now.breakHome() > 0 || now.breakThere() > 0;
		long millis = net.minecraft.Util.getMillis();
		int edge = danger ? millis / 250 % 2 == 0 ? 0xFFFF5A4A : 0xFF7A2420 : 0xFF3E8FE0;
		g.fillGradient(x, y, x + w, y + h, 0xC80D1622, 0xC8080C12);
		g.fill(x, y, x + w, y + 1, edge);
		g.fill(x, y + h - 1, x + w, y + h, edge & 0x60FFFFFF);
		// the half hour, as one long bar with a mark every ten minutes
		String time = String.format("%d:%02d", secs / 60, secs % 60);
		g.pose().pushPose();
		g.pose().translate(x + 6, y + 5, 0);
		g.pose().scale(1.5f, 1.5f, 1);
		g.drawString(mc.font, time, 0, 0, secs <= 60 ? 0xFF9CF0B0 : 0xFFFFFFFF, true);
		g.pose().popPose();
		int tw = (int) (mc.font.width(time) * 1.5f) + 12;
		small(g, mc, Component.translatable("hud.projecthero.machines"), x + tw, y + 7, w - tw - 6, 0xFFA8C8E8);
		int bx = x + 6, bw = w - 12, by = y + 19, done = Math.round(bw * (1 - now.left() / (float) com.projecthero.mod.incursion.machines.Defence.LENGTH));
		g.fill(bx, by, bx + bw, by + 3, 0xFF1C2A3A);
		g.fill(bx, by, bx + done, by + 3, 0xFF4FA8FF);
		g.fill(bx + Math.max(0, done - 1), by - 1, bx + done + 1, by + 4, 0xFFD8F0FF);
		for (int i = 1; i < 3; i++) {
			g.fill(bx + bw * i / 3, by, bx + bw * i / 3 + 1, by + 3, 0x90000000);
		}
		for (int s = 0; s < 2; s++) {
			int breaks = s == 0 ? now.breakHome() : now.breakThere(), top = y + 27 + s * 18, whole = 100 - Math.min(100, breaks);
			boolean beaten = (now.beaten() >> s & 1) != 0, mine = now.side() == s;
			Component who = Component.translatable(doom == s ? "hud.projecthero.machines.doom" : "hud.projecthero.machines.witches");
			who = beaten ? Component.translatable("hud.projecthero.machines.beaten") : mine && bots > 0 && !(doom >= 0 && visit) ? Component.translatable("hud.projecthero.machines.bots", bots)
					: doom < 0 ? Component.translatable("hud.projecthero.machines.calm") : visit ? who : Component.translatable("hud.projecthero.machines.soon", who);
			Component row = Component.translatable(s == 0 ? "hud.projecthero.machines.home" : "hud.projecthero.machines.there", who);
			if (mine) {
				g.fill(x + 1, top - 2, x + w - 1, top + 15, 0x283E8FE0);
				g.fill(x + 1, top - 2, x + 3, top + 15, 0xFF4FA8FF);
			}
			small(g, mc, row, bx, top, bw - 26, breaks > 0 ? millis / 250 % 2 == 0 ? 0xFFFFFFFF : 0xFFFF6A5A : beaten ? 0xFF7CE890 : mine ? 0xFFFFFFFF : 0xFFB4BEC8);
			String much = whole + "%";
			g.drawString(mc.font, much, bx + bw - mc.font.width(much), top, whole < 40 ? 0xFFFF6A5A : whole < 75 ? 0xFFFFC95A : 0xFF8FD0FF, true);
			g.fill(bx, top + 10, bx + bw, top + 13, 0xFF1C2A3A);
			g.fill(bx, top + 10, bx + bw * whole / 100, top + 13, whole < 40 ? 0xFFFF5A4A : whole < 75 ? 0xFFFFB03A : 0xFF4FA8FF);
		}
	}

	private static void small(GuiGraphics g, Minecraft mc, Component text, int x, int y, int room, int rgb) {
		float fit = Math.min(1, room / (float) Math.max(1, mc.font.width(text)));
		g.pose().pushPose();
		g.pose().translate(x, y + (1 - fit) * 4, 0);
		g.pose().scale(fit, fit, 1);
		g.drawString(mc.font, text, 0, 0, rgb, true);
		g.pose().popPose();
	}

	private static void middle(GuiGraphics g, Minecraft mc, Component text, int rgb) {
		int tw = mc.font.width(text);
		float fit = Math.min(1.5f, (g.guiWidth() - 20f) / tw);
		g.pose().pushPose();
		g.pose().translate(g.guiWidth() / 2f, g.guiHeight() * .36f, 0);
		g.pose().scale(fit, fit, 1);
		g.drawString(mc.font, text, -tw / 2, 0, rgb, true);
		g.pose().popPose();
	}

	// ================================================================ its light

	/** Its beam from {@code a} towards {@code b}: {@code k} how strong, {@code g} 0..1 how far it has come, {@code w} half its width. */
	static void beam(Hex h, Vec3 a, Vec3 b, float k, float g, float w, float pow, float t) {
		if (k <= .01f || g <= 0) {
			return;
		}
		int n = 40;
		Hex.Along far = u -> (float) h.away(a.lerp(b, Math.pow(u, pow) * g)); // never thinner than one sees
		Vec3[] p = new Vec3[n + 1];
		for (int i = 0; i <= n; i++) {
			p[i] = a.lerp(b, Math.pow(i / (double) n, pow) * g);
		}
		float f = k * (.9f + .1f * Mth.sin(t * 53));
		h.ribbon(p, n + 1, u -> Math.max(w * 3, far.at(u) * .012f), BLUE.mid(), .32f, u -> f);
		h.ribbon(p, n + 1, u -> Math.max(w, far.at(u) * .0045f), BLUE.mid(), .9f, u -> f);
		h.ribbon(p, n + 1, u -> Math.max(w * .32f, far.at(u) * .0018f), BLUE.hot(), 1.8f, u -> f);
		Vec3 d = b.subtract(a).normalize(), x = d.cross(Math.abs(d.y) > .95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize(), z = d.cross(x);
		for (int s = 0; s < 3; s++) {
			Vec3[] q = new Vec3[n + 1];
			for (int i = 0; i <= n; i++) {
				double an = i * .55 - t * 9 + s * 2.09, e = Math.min(1, i / 5.0) * w * .8;
				q[i] = p[i].add(x.scale(Math.cos(an) * e)).add(z.scale(Math.sin(an) * e));
			}
			h.ribbon(q, n + 1, u -> w * .1f, BLUE.hot(), 1.1f, u -> k * .5f);
		}
	}

	/** The top of the machine whose foot is {@code o}, where its beam begins. */
	static Vec3 top(Vec3 o) {
		return o.add(0, 1.86, 0);
	}

	/** The light on and round the machine itself. */
	static void glows(Hex h, Vec3 o, float on, float k) {
		h.glow(o.add(0, .74, 0), 1.1f * on, BLUE.mid(), .7f * k, on);
		h.glow(top(o), .5f * on, BLUE.hot(), k, on);
	}

	/** What a running machine does to the place it stands on. */
	private static void works(Hex h, Vec3 o, float on, float bad, float t) {
		Vec3 up = new Vec3(0, 1, 0);
		for (int i = 0; i < 2; i++) { // it pushes against the ground
			float u = (t * .6f + i * .5f) % 1;
			h.shock(o.add(0, .06, 0), up, .6f + 5.5f * u, .12f + .3f * u, BLUE.mid(), (1 - u) * (1 - u) * .7f * on);
		}
		for (int i = 0; i < 3; i++) { // rings of light climb its frame
			float u = (t * .9f + i / 3f) % 1;
			h.shock(o.add(0, .2 + 1.75 * u, 0), up, .62f - .3f * u, .035f, BLUE.hot(), Mth.sin(Mth.PI * u) * on);
		}
		h.drawIn(top(o), 1.6f, 14, on * .8f, BLUE);
		int beat = (int) (t * 3);
		for (int i = 0; i < 2; i++) {
			double a = Hex.hash(beat, i, 31) * Math.PI * 2, r = 1 + 1.6 * Hex.hash(beat, i, 32);
			if (Hex.hash(beat, i, 33) < .45f + bad) {
				h.bolt(o.add(0, .9, 0), o.add(Math.cos(a) * r, .05, Math.sin(a) * r), .02f + .02f * bad, .22f, bad > .05f ? Hex.SCARLET : BLUE, .8f * on, beat + i, 7);
			}
		}
		if (bad > 0) {
			h.glow(o.add(0, 1, 0), 1.8f, Hex.SCARLET.mid(), .5f + .5f * Mth.sin(t * 9), bad);
		}
	}

	static Matrix4f stands(float yaw) {
		return new Matrix4f().rotateY(yaw).scale(1.15f);
	}

	private static final class Renderer extends EntityRenderer<MachineEntity> {
		private final Hex hex = new Hex();

		Renderer(EntityRendererProvider.Context c) {
			super(c);
			shadowRadius = .5f;
		}

		@Override
		public ResourceLocation getTextureLocation(MachineEntity e) {
			return SuperiorFigure.SKIN;
		}

		@Override
		public boolean shouldRender(MachineEntity e, Frustum f, double x, double y, double z) {
			return !MachineFx.shows(e) && (e.work() == MachineEntity.RUNS || super.shouldRender(e, f, x, y, z));
		}

		@Override
		public void render(MachineEntity e, float yaw, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
			float t = (e.tickCount + partial) / 20, on = Mth.lerp(partial, e.onO, e.on), bad = e.breaks() / 100f;
			if (bad > 0 && Hex.hash((int) (t * 24), 4, 4) < bad * .6f) {
				on *= .35f;
			}
			MachineModel.draw(buffers.getBuffer(Strands.TYPE), stack.last(), stands(.3f + e.index() * .5f), on, t * (.6f + 3 * on), 1, light, null);
			Camera cam = entityRenderDispatcher.camera;
			Vec3 at = e.getPosition(partial);
			hex.begin(at, cam.getPosition(), cam.getLeftVector(), cam.getUpVector(), t);
			glows(hex, at, on, 1);
			if (e.work() == MachineEntity.RUNS) { // its beam: EarthBeam
				works(hex, at, on, bad, t);
			}
			hex.flush(stack, buffers);
			super.render(e, yaw, partial, stack, buffers, light);
		}
	}

	/** On whoever carries one. */
	private static final class OnBack extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
		OnBack(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> p) {
			super(p);
		}

		@Override
		public void render(PoseStack stack, MultiBufferSource buffers, int light, AbstractClientPlayer p, float limb, float limbSpeed, float partial, float age, float yaw, float pitch) {
			if (p.getAttachedOrElse(Machines.CARRIES, 0) == 0 && !MachineFx.loads(p) || MachineFx.bare(p)) {
				return;
			}
			ModelPart b = getParentModel().body;
			Matrix4f m = new Matrix4f().translation(b.x / 16, b.y / 16, b.z / 16).rotateZYX(b.zRot, b.yRot, b.xRot).scale(1 / 16f);
			MachineModel.onBack(buffers.getBuffer(Strands.TYPE), stack.last(), m, .25f, (p.tickCount + partial) * .03f, light);
		}
	}
}
