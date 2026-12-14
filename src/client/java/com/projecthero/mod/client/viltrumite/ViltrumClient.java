package com.projecthero.mod.client.viltrumite;

import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.client.cinematic.CinematicClient;
import com.projecthero.mod.client.cinematic.CinematicFx;
import com.projecthero.mod.space.rocket.RocketEntity;
import com.projecthero.mod.space.rocket.RocketMath;
import com.projecthero.mod.viltrumite.ViltrumKind;
import com.projecthero.mod.viltrumite.ViltrumNet;
import com.projecthero.mod.viltrumite.ViltrumScenes;
import com.projecthero.mod.viltrumite.ViltrumiteEntity;
import com.projecthero.mod.viltrumite.ViltrumiteMod;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * v0.18.7: the client half of the Viltrumite invasion: the renderers, the scout cutscene's subtitles, the small dark figure that trails
 * an informed crew's homeward rocket (drawn for its riders only), the red territory borders, and the HUD line ("Viltrumite territory",
 * the nearest outpost). Everything here is per session and dropped on disconnect.
 */
public final class ViltrumClient {
	private static boolean shadow;
	private static long shadowSeenAt;
	private static List<ViltrumNet.Zone> zones = List.of();
	private static int stage;
	private static float day, pressure;
	private static PlayerModel<LivingEntity> shadowModel;

	private ViltrumClient() {
	}

	public static void initialize() {
		EntityRendererRegistry.register(ViltrumiteMod.VILTRUMITE, ViltrumiteRenderer::new);
		ViltrumiteMod.bosses().values().forEach(t -> EntityRendererRegistry.register(t, ctx -> new ViltrumiteRenderer(ctx)));
		CinematicClient.register(ViltrumScenes.SCOUT.id, new ScoutScene());
		CinematicClient.actor(e -> e instanceof ViltrumiteEntity);
		ClientPlayNetworking.registerGlobalReceiver(ViltrumNet.Shadow.TYPE, (p, ctx) -> {
			shadow = p.on();
			shadowSeenAt = System.currentTimeMillis();
		});
		ClientPlayNetworking.registerGlobalReceiver(ViltrumNet.Territory.TYPE, (p, ctx) -> {
			zones = List.copyOf(p.zones());
			stage = p.stage();
			day = p.day();
			pressure = p.pressure();
		});
		ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> {
			shadow = false;
			zones = List.of();
			shadowModel = null;
		});
		ClientTickEvents.END_CLIENT_TICK.register(ViltrumClient::tick);
		WorldRenderEvents.AFTER_ENTITIES.register(ViltrumClient::renderShadow);
		HudRenderCallback.EVENT.register(ViltrumClient::hud);
	}

	// ---------------------------------------------------------------- the territory border

	private static void tick(Minecraft mc) {
		if (mc.player == null || mc.level == null || mc.isPaused() || mc.level.dimension() != Level.OVERWORLD || zones.isEmpty()) {
			return;
		}
		DustParticleOptions red = new DustParticleOptions(new Vector3f(0.9f, 0.06f, 0.06f), 1.3f);
		Vec3 me = mc.player.position();
		for (ViltrumNet.Zone z : zones) {
			double d = Math.sqrt(Mth.square(me.x - z.x() - 0.5) + Mth.square(me.z - z.z() - 0.5));
			if (Math.abs(d - z.radius()) > 32) {
				continue;
			}
			double base = Math.atan2(me.z - z.z() - 0.5, me.x - z.x() - 0.5);
			for (int i = 0; i < 4; i++) {
				double a = base + (mc.level.random.nextDouble() - 0.5) * 50.0 / z.radius();
				double x = z.x() + 0.5 + Math.cos(a) * z.radius(), zz = z.z() + 0.5 + Math.sin(a) * z.radius();
				int y = mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(zz));
				mc.level.addParticle(red, x, y + 0.2 + mc.level.random.nextDouble() * 2.2, zz, 0, 0.01, 0);
			}
		}
	}

	/** The zone {@code at} stands in, or null. */
	static ViltrumNet.Zone zoneAt(Vec3 at) {
		for (ViltrumNet.Zone z : zones) {
			if (Mth.square(at.x - z.x() - 0.5) + Mth.square(at.z - z.z() - 0.5) <= (double) z.radius() * z.radius()) {
				return z;
			}
		}
		return null;
	}

	private static void hud(GuiGraphics g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.options.hideGui || zones.isEmpty() || mc.level.dimension() != Level.OVERWORLD || CinematicClient.active()) {
			return;
		}
		Vec3 me = mc.player.position();
		ViltrumNet.Zone in = zoneAt(me);
		ViltrumNet.Zone near = null;
		double best = Double.MAX_VALUE;
		for (ViltrumNet.Zone z : zones) {
			double d = Math.sqrt(Mth.square(me.x - z.x()) + Mth.square(me.z - z.z()));
			if (d < best) {
				best = d;
				near = z;
			}
		}
		int w = g.guiWidth();
		int y = 6;
		if (in != null) {
			Component c = Component.translatable(in.boss() ? "hud.projecthero.viltrum.boss_territory" : "hud.projecthero.viltrum.territory")
					.withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
			g.drawString(mc.font, c, w - mc.font.width(c) - 6, y, 0xFFFFFF, true);
			y += 11;
		}
		if (near != null) {
			double dx = near.x() - me.x, dz = near.z() - me.z;
			String dir = compass(Math.toDegrees(Math.atan2(-dx, dz)));
			Component c = Component.translatable("hud.projecthero.viltrum.nearest", (int) best, dir).withStyle(ChatFormatting.GRAY);
			List<FormattedCharSequence> rows = mc.font.split(c, Math.min(200, w / 3));
			for (FormattedCharSequence r : rows) {
				g.drawString(mc.font, r, w - mc.font.width(r) - 6, y, 0xFFFFFF, true);
				y += 10;
			}
		}
	}

	private static String compass(double yaw) {
		String[] n = { "S", "SW", "W", "NW", "N", "NE", "E", "SE" };
		return n[Math.floorMod((int) Math.round(yaw / 45.0), 8)];
	}

	// ---------------------------------------------------------------- the rocket's shadow

	private static void renderShadow(WorldRenderContext ctx) {
		Minecraft mc = Minecraft.getInstance();
		if (!shadow || mc.player == null) {
			return;
		}
		RocketEntity r = mc.player.getVehicle() instanceof RocketEntity v ? v : com.projecthero.mod.client.space.rocket.RocketCamera.mine();
		if (r == null) {
			if (System.currentTimeMillis() - shadowSeenAt > 180_000) {
				shadow = false; // stale
			}
			return;
		}
		if (r.phase() == RocketMath.Phase.PARKED || r.phase() == RocketMath.Phase.COUNTDOWN) {
			return;
		}
		if (shadowModel == null) {
			shadowModel = new PlayerModel<>(mc.getEntityModels().bakeLayer(ModelLayers.PLAYER), false);
		}
		float partial = ctx.tickCounter().getGameTimeDeltaPartialTick(false);
		Vec3 rocket = r.getPosition(partial);
		float t = (mc.level.getGameTime() + partial);
		Vec3 heading = r.phase() == RocketMath.Phase.CRUISE ? r.heading() : new Vec3(0, r.phase() == RocketMath.Phase.DESCENT ? -1 : 1, 0);
		Vec3 side = heading.cross(new Vec3(0, 1, 0));
		if (side.lengthSqr() < 1.0e-4) {
			side = new Vec3(1, 0, 0);
		}
		side = side.normalize();
		// it hangs back, drifting from side to side, never quite keeping still
		Vec3 behind = rocket.subtract(heading.scale(14)).add(side.scale(Math.sin(t * 0.03) * 5)).add(0, 3 + Math.sin(t * 0.05) * 1.5, 0);
		Vec3 cam = ctx.camera().getPosition();
		// the rocket camera looks at the rocket from all sorts of angles: keep the follower inside a 22-degree cone around that line
		// (drawn in towards the rocket, never closer than 40% of the way), so the crew always gets to see it
		Vec3 sight = rocket.subtract(cam).normalize();
		Vec3 at = behind;
		for (int i = 0; i < 12 && at.subtract(cam).normalize().dot(sight) < 0.927; i++) {
			at = rocket.add(at.subtract(rocket).scale(0.88));
			if (at.distanceTo(rocket) < behind.distanceTo(rocket) * 0.4) {
				break;
			}
		}
		PoseStack pose = ctx.matrixStack();
		MultiBufferSource buffers = ctx.consumers();
		if (pose == null || buffers == null) {
			return;
		}
		pose.pushPose();
		pose.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
		float yaw = (float) Math.toDegrees(Math.atan2(-heading.x, heading.z));
		pose.mulPose(Axis.YP.rotationDegrees(180f - yaw));
		pose.mulPose(Axis.XP.rotationDegrees(-70f)); // flying, head first
		pose.scale(-1.0f, -1.0f, 1.0f);
		pose.translate(0, -1.501f, 0);
		shadowModel.rightArm.xRot = -3.0f;
		shadowModel.leftArm.xRot = 0.15f;
		shadowModel.rightLeg.xRot = 0.05f;
		shadowModel.leftLeg.xRot = 0f;
		ResourceLocation tex = com.projecthero.mod.ProjectHeroMod.id("textures/entity/viltrumite/scout.png");
		shadowModel.renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(tex)), net.minecraft.client.renderer.LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0xFF3A3446); // solid dark: translucent washed out behind the atmosphere glass. v0.18.7: a dim grey-violet, not black, so it still reads against the black of the long cruise
		pose.popPose();
	}

	// ---------------------------------------------------------------- the scout's cutscene

	private record Line(int from, int to, String key) {
	}

	private static final List<Line> LINES = List.of(new Line(ViltrumScenes.LINE1, ViltrumScenes.LINE1_END, "subtitle.projecthero.viltrumite_scout.line1"),
			new Line(ViltrumScenes.LINE2, ViltrumScenes.LINE2_END, "subtitle.projecthero.viltrumite_scout.line2"),
			new Line(ViltrumScenes.LINE3, ViltrumScenes.LINE3_END, "subtitle.projecthero.viltrumite_scout.line3"));

	private static final class ScoutScene implements CinematicFx {
		@Override
		public void hud(GuiGraphics g, CinematicClient.Playing s, float t) {
			Minecraft mc = Minecraft.getInstance();
			int w = g.guiWidth(), h = g.guiHeight();
			int bar = Math.round(h * 0.12f);
			for (Line l : LINES) {
				if (t < l.from || t > l.to) {
					continue;
				}
				float a = Mth.clamp((t - l.from) / 5f, 0f, 1f) * Mth.clamp((l.to - t) / 5f, 0f, 1f);
				int alpha = Math.max(5, Math.round(a * 255));
				Component who = Component.translatable(ViltrumKind.SCOUT.langKey()).withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD);
				Component said = Component.translatable(l.key).withStyle(ChatFormatting.WHITE, ChatFormatting.ITALIC);
				List<FormattedCharSequence> rows = mc.font.split(Component.empty().append(who).append(": ").append(said), Math.max(120, (int) (w * 0.72f)));
				int y0 = h - bar + Math.max(2, (bar - rows.size() * 11) / 2);
				y0 = Math.min(y0, h - rows.size() * 11 - 2);
				for (int i = 0; i < rows.size(); i++) {
					FormattedCharSequence row = rows.get(i);
					g.drawString(mc.font, row, (w - mc.font.width(row)) / 2, y0 + i * 11, alpha << 24 | 0xFFFFFF, true);
				}
			}
		}

		@Override
		public float headPitch(CinematicClient.Playing s, float t) {
			return -25f; // looking up at him
		}
	}
}
