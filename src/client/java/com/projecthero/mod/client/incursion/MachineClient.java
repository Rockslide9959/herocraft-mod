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
		int w = 132, x = g.guiWidth() - w - 6, bars = com.projecthero.mod.client.gui.IronManVisorHud.bossBars(mc),
				y = x - 4 < g.guiWidth() / 2 + 92 ? Math.max(52, 16 + bars * 19) : 52, secs = Math.max(0, now.left() / 20 - (int) Math.min(1, (net.minecraft.Util.getMillis() - since) / 1000));
		g.fill(x - 4, y - 4, x + w + 4, y + 46, 0xA00B1016);
		g.fill(x - 4, y - 4, x - 2, y + 46, 0xFF4FA8FF);
		String time = String.format("%d:%02d", secs / 60, secs % 60);
		g.pose().pushPose();
		g.pose().translate(x + 2, y, 0);
		g.pose().scale(1.5f, 1.5f, 1);
		g.drawString(mc.font, time, 0, 0, 0xFFFFFFFF, true);
		g.pose().popPose();
		small(g, mc, Component.translatable("hud.projecthero.machines"), x + 8 + (int) (mc.font.width(time) * 1.5f), y + 3, w - 8 - (int) (mc.font.width(time) * 1.5f), 0xFFA8C8E8);
		int doom = (now.beaten() >> 2 & 3) - 1;
		for (int s = 0; s < 2; s++) {
			int breaks = s == 0 ? now.breakHome() : now.breakThere(), top = y + 16 + s * 14;
			boolean beaten = (now.beaten() >> s & 1) != 0;
			Component who = Component.translatable(doom < 0 ? "hud.projecthero.machines.calm" : beaten ? "hud.projecthero.machines.beaten" : doom == s ? "hud.projecthero.machines.doom" : "hud.projecthero.machines.witches");
			Component row = Component.translatable(s == 0 ? "hud.projecthero.machines.home" : "hud.projecthero.machines.there", who);
			boolean blink = breaks > 0 && net.minecraft.Util.getMillis() / 250 % 2 == 0;
			small(g, mc, row, x + 2, top, w - 2, breaks > 0 ? blink ? 0xFFFFFFFF : 0xFFFF5A4A : beaten ? 0xFF7CE890 : now.side() == s ? 0xFFFFFFFF : 0xFFB4BEC8);
			g.fill(x + 2, top + 10, x + w, top + 11, 0x80000000);
			g.fill(x + 2, top + 10, x + 2 + (w - 2) * (100 - breaks) / 100, top + 11, breaks > 0 ? 0xFFFF5A4A : 0xFF4FA8FF);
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
		Vec3[] p = new Vec3[n + 1];
		for (int i = 0; i <= n; i++) {
			p[i] = a.lerp(b, Math.pow(i / (double) n, pow) * g);
		}
		float f = k * (.9f + .1f * Mth.sin(t * 53));
		h.ribbon(p, n + 1, u -> w * 3, BLUE.mid(), .32f, u -> f);
		h.ribbon(p, n + 1, u -> w, BLUE.mid(), .9f, u -> f);
		h.ribbon(p, n + 1, u -> w * .32f, BLUE.hot(), 1.8f, u -> f);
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
			if (e.work() == MachineEntity.RUNS) {
				boolean there = e.level().dimension() == OtherEarth.DIMENSION;
				Vec3 a = top(at), b = a.add((there ? OURS.lerp(new Vec3(0, 1, 0), IncursionClient.turned(partial)).normalize() : IncursionClient.earthAt()).scale(Math.max(48, Minecraft.getInstance().gameRenderer.getRenderDistance()) * 1.3));
				beam(hex, a, b, on, 1, .34f, 2.2f, t);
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
