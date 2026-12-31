package com.projecthero.mod.client.viltrumite;

import java.util.List;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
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
 * v0.18.7, revamped v0.18.8: the client half of the Viltrumite invasion. The renderers (soldiers on the player model, the named ones on
 * their GeckoLib rigs), the cutscenes' subtitles (the scout, Thragg's arrival with its red sky, his defeat), the small dark figure
 * that trails an informed crew's homeward rocket (drawn for its riders only), and the territory: red border particles plus (v0.18.8)
 * a glowing red wall at the border when close, a red beam over every core seen from far off, a shield dome round a core whose
 * Shield Pylons still stand, a red vignette inside, the radar and the outpost panel (top right). Everything here is per session and
 * dropped on disconnect.
 */
public final class ViltrumClient {
	private static boolean shadow;
	private static long shadowSeenAt;
	private static List<ViltrumNet.Zone> zones = List.of();
	private static int stage;
	private static float day, pressure;
	private static PlayerModel<LivingEntity> shadowModel;
	/** Radar range, blocks from the centre to the rim; the radar shows when an outpost is within {@link #RADAR_SHOW}. */
	static final double RADAR_RANGE = 256, RADAR_SHOW = 400;
	/** The border wall is drawn within this many blocks of it; the core beams out to this far. */
	static final double WALL_NEAR = 48, BEAM_FAR = 320;

	private static long radarAt;

	private ViltrumClient() {
	}

	/** v0.18.11: is the outposts' radar in its corner right now? (The soft waypoints' radar goes under it.) */
	public static boolean radarShown() {
		return System.currentTimeMillis() - radarAt < 200;
	}

	public static void initialize() {
		EntityRendererRegistry.register(ViltrumiteMod.VILTRUMITE, ViltrumiteRenderer::new);
		// v0.18.8: the seven named bosses with PlanetMinecraft skins on the player model, the Scout on his GeckoLib rig
		ViltrumiteMod.bosses().forEach((k, t) -> {
			if (ViltrumiteRenderer.PLAYER_MODEL_BOSSES.contains(k)) {
				EntityRendererRegistry.register(t, ViltrumiteRenderer::new);
			} else {
				EntityRendererRegistry.register(t, ViltrumiteBossRenderer::new);
			}
		});
		CinematicClient.register(ViltrumScenes.SCOUT.id, new SceneSubs(SCOUT_LINES, false));
		CinematicClient.register(ViltrumScenes.THRAGG.id, new SceneSubs(THRAGG_LINES, true));
		CinematicClient.register(ViltrumScenes.DOWN.id, new SceneSubs(DOWN_LINES, false));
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
		WorldRenderEvents.AFTER_TRANSLUCENT.register(ViltrumClient::renderTerritory);
		HudRenderCallback.EVENT.register(ViltrumClient::hud);
	}

	// ---------------------------------------------------------------- the territory border (particles, the shield dome)

	private static void tick(Minecraft mc) {
		if (mc.player == null || mc.level == null || mc.isPaused() || mc.level.dimension() != Level.OVERWORLD || zones.isEmpty()) {
			return;
		}
		DustParticleOptions red = new DustParticleOptions(new Vector3f(0.9f, 0.06f, 0.06f), 1.3f);
		DustParticleOptions shield = new DustParticleOptions(new Vector3f(1f, 0.45f, 0.5f), 0.9f);
		Vec3 me = mc.player.position();
		for (ViltrumNet.Zone z : zones) {
			double d = Math.sqrt(Mth.square(me.x - z.x() - 0.5) + Mth.square(me.z - z.z() - 0.5));
			if (z.pylons() > 0 && d < 64) {
				// the shield dome round the core while a pylon stands
				double r = z.pylonsMax() > 4 ? 6.5 : 4.5;
				for (int i = 0; i < 5; i++) {
					double a = mc.level.random.nextDouble() * Math.PI * 2, b = mc.level.random.nextDouble() * Math.PI * 0.5;
					mc.level.addParticle(shield, z.x() + 0.5 + Math.cos(a) * Math.cos(b) * r, z.y() + 1 + Math.sin(b) * r, z.z() + 0.5 + Math.sin(a) * Math.cos(b) * r,
							0, 0, 0);
				}
			}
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

	// ---------------------------------------------------------------- v0.18.8: the core beams and the border wall

	private static void renderTerritory(WorldRenderContext ctx) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null || zones.isEmpty() || mc.level.dimension() != Level.OVERWORLD || ctx.matrixStack() == null
				|| ctx.consumers() == null) {
			return;
		}
		PoseStack pose = ctx.matrixStack();
		MultiBufferSource buffers = ctx.consumers();
		Vec3 cam = ctx.camera().getPosition();
		float partial = ctx.tickCounter().getGameTimeDeltaPartialTick(false);
		long gameTime = mc.level.getGameTime();
		Vec3 me = mc.player.position();
		for (ViltrumNet.Zone z : zones) {
			double d = Math.sqrt(Mth.square(me.x - z.x() - 0.5) + Mth.square(me.z - z.z() - 0.5));
			if (d < BEAM_FAR) {
				// a red beam from the spire into the sky (a boss outpost's is thicker and darker); the core, once exposed, beams gold
				int colour = z.exposed() ? 0xFFFFC040 : z.boss() ? 0xFFB00818 : 0xFFE02020;
				// thicker the farther off, so a beam on the horizon still reads (about 4x at 240 blocks)
				float w = (z.boss() ? 0.36f : 0.26f) * (float) Math.max(1.0, d / 60.0);
				pose.pushPose();
				pose.translate(z.x() - cam.x, z.y() + 12 - cam.y, z.z() - cam.z);
				BeaconRenderer.renderBeaconBeam(pose, buffers, BeaconRenderer.BEAM_LOCATION, partial, 1.0f, gameTime, 0, 320 - Math.max(0, z.y() + 12 - 64),
						colour, w, w * 1.6f);
				pose.popPose();
			}
		}
		VertexConsumer vc = buffers.getBuffer(RenderType.lightning());
		Matrix4f m = pose.last().pose();
		for (ViltrumNet.Zone z : zones) {
			double d = Math.sqrt(Mth.square(me.x - z.x() - 0.5) + Mth.square(me.z - z.z() - 0.5));
			double off = Math.abs(d - z.radius());
			if (off > WALL_NEAR) {
				continue;
			}
			// the wall: a band of red light along the border, 6 high from the ground, near the player only, fading out with distance
			double base = Math.atan2(me.z - z.z() - 0.5, me.x - z.x() - 0.5);
			double span = Math.min(Math.PI, 60.0 / z.radius());
			int steps = Mth.clamp((int) (span * z.radius() / 1.5), 8, 120);
			double cx = z.x() + 0.5, cz = z.z() + 0.5;
			Vec3 prevBot = null, prevTop = null;
			float prevA = 0;
			for (int i = 0; i <= steps; i++) {
				double a = base - span + 2 * span * i / steps;
				double x = cx + Math.cos(a) * z.radius(), zz = cz + Math.sin(a) * z.radius();
				int g = mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(zz));
				Vec3 bot = new Vec3(x - cam.x, g - 0.3 - cam.y, zz - cam.z), top = bot.add(0, 6.0, 0);
				double dp = Math.sqrt(Mth.square(me.x - x) + Mth.square(me.z - zz));
				float al = (float) Mth.clamp(0.42 * (1 - dp / WALL_NEAR), 0, 0.42);
				if (prevBot != null && (al > 0.01f || prevA > 0.01f)) {
					quad(m, vc, prevBot, bot, top, prevTop, prevA, al);
					quad(m, vc, prevTop, top, bot, prevBot, prevA, al);
				}
				prevBot = bot;
				prevTop = top;
				prevA = al;
			}
		}
	}

	/** A wall quad: alpha {@code a1} at the first edge, {@code a2} at the second, full at the bottom, nothing at the top. */
	private static void quad(Matrix4f m, VertexConsumer vc, Vec3 p1, Vec3 p2, Vec3 p3, Vec3 p4, float a1, float a2) {
		boolean upFirst = p1.y > p4.y; // the second winding starts at the top
		vc.addVertex(m, (float) p1.x, (float) p1.y, (float) p1.z).setColor(0.95f, 0.08f, 0.08f, upFirst ? 0f : a1);
		vc.addVertex(m, (float) p2.x, (float) p2.y, (float) p2.z).setColor(0.95f, 0.08f, 0.08f, upFirst ? 0f : a2);
		vc.addVertex(m, (float) p3.x, (float) p3.y, (float) p3.z).setColor(0.95f, 0.08f, 0.08f, upFirst ? a2 : 0f);
		vc.addVertex(m, (float) p4.x, (float) p4.y, (float) p4.z).setColor(0.95f, 0.08f, 0.08f, upFirst ? a1 : 0f);
	}

	// ---------------------------------------------------------------- the HUD: the vignette, the radar, the outpost panel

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
		int w = g.guiWidth(), h = g.guiHeight();
		if (in != null) {
			vignette(g, w, h, in.boss() ? 0x70 : 0x50);
		}
		int y = 6;
		if (best < RADAR_SHOW) {
			int r = 30;
			radarAt = System.currentTimeMillis();
			radar(g, mc, w - r - 8, 8 + r, r, me, mc.player.getYRot());
			y = 8 + 2 * r + 6;
		}
		int wrap = Math.min(170, Math.max(100, w / 3));
		if (in != null) {
			Component c = Component.translatable(in.boss() ? "hud.projecthero.viltrum.boss_territory" : "hud.projecthero.viltrum.territory")
					.withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
			y = right(g, mc, c, w, y, wrap);
			ViltrumKind k = in.bossKind().isEmpty() ? null : ViltrumKind.byId(in.bossKind());
			Component name = k == null ? Component.translatable("hud.projecthero.viltrum.outpost")
					: Component.translatable("hud.projecthero.viltrum.outpost_of", Component.translatable(k == ViltrumKind.LUCAN ? "entity.projecthero.lucan_and_vidor" : k.langKey()));
			y = right(g, mc, name.copy().withStyle(ChatFormatting.WHITE), w, y, wrap);
			y = right(g, mc, Component.translatable("hud.projecthero.viltrum.outpost_stats", in.radius(), in.pylons(), in.pylonsMax(), in.crew())
					.withStyle(ChatFormatting.GRAY), w, y, wrap);
			Component core = in.pylons() > 0 ? Component.translatable("hud.projecthero.viltrum.core_shielded").withStyle(ChatFormatting.LIGHT_PURPLE)
					: in.guarded() && k != null ? Component.translatable("hud.projecthero.viltrum.core_guarded", Component.translatable(k.langKey())).withStyle(ChatFormatting.RED)
					: Component.translatable("hud.projecthero.viltrum.core_exposed").withStyle(ChatFormatting.GOLD);
			y = right(g, mc, core, w, y, wrap);
		}
		if (near != null) {
			double dx = near.x() - me.x, dz = near.z() - me.z;
			String dir = compass(Math.toDegrees(Math.atan2(-dx, dz)));
			right(g, mc, Component.translatable("hud.projecthero.viltrum.nearest", (int) best, dir).withStyle(ChatFormatting.GRAY), w, y, wrap);
		}
	}

	/** Right-aligned, wrapped to {@code wrap}; returns the next row's y. */
	private static int right(GuiGraphics g, Minecraft mc, Component c, int w, int y, int wrap) {
		for (FormattedCharSequence r : mc.font.split(c, wrap)) {
			g.drawString(mc.font, r, w - mc.font.width(r) - 6, y, 0xFFFFFF, true);
			y += 10;
		}
		return y;
	}

	/** A red glow on the screen's edges (inside a territory). */
	private static void vignette(GuiGraphics g, int w, int h, int alpha) {
		int band = Math.max(12, h / 9);
		for (int i = 0; i < band; i++) {
			int a = (int) (alpha * Mth.square(1 - i / (float) band));
			int c = a << 24 | 0x900000;
			g.fill(0, i, w, i + 1, c);
			g.fill(0, h - i - 1, w, h - i, c);
			g.fill(i, band, i + 1, h - band, c);
			g.fill(w - i - 1, band, w - i, h - band, c);
		}
	}

	/** The radar: north up, the player in the middle, territories as red rings, cores as dots (boss cores bigger), rim = {@link #RADAR_RANGE}. */
	private static void radar(GuiGraphics g, Minecraft mc, int cx, int cy, int r, Vec3 me, float yaw) {
		for (int dy = -r; dy <= r; dy++) {
			int half = (int) Math.sqrt(r * r - dy * dy);
			g.fill(cx - half, cy + dy, cx + half + 1, cy + dy + 1, 0x90100608);
		}
		ring(g, cx, cy, r, 0xFF5A1A1A);
		double k = r / RADAR_RANGE;
		for (ViltrumNet.Zone z : zones) {
			double dx = (z.x() + 0.5 - me.x) * k, dz = (z.z() + 0.5 - me.z) * k;
			double rr = Math.max(1.5, z.radius() * k);
			int n = Mth.clamp((int) (rr * 6), 12, 90);
			for (int i = 0; i < n; i++) {
				double a = i * Math.PI * 2 / n;
				double px = dx + Math.cos(a) * rr, pz = dz + Math.sin(a) * rr;
				if (px * px + pz * pz <= (r - 1) * (r - 1)) {
					g.fill(cx + (int) Math.round(px), cy + (int) Math.round(pz), cx + (int) Math.round(px) + 1, cy + (int) Math.round(pz) + 1, 0xFFE02828);
				}
			}
			double dd = Math.sqrt(dx * dx + dz * dz);
			int colour = z.exposed() ? 0xFFFFC040 : z.boss() ? 0xFFFF5050 : 0xFFFF9090;
			int s = z.boss() ? 2 : 1;
			if (dd > r - 2) {
				dx = dx / dd * (r - 2);
				dz = dz / dd * (r - 2); // off the radar: on the rim, pointing the way
				s = 1;
			}
			int px = cx + (int) Math.round(dx), pz = cy + (int) Math.round(dz);
			g.fill(px - s, pz - s, px + s + 1, pz + s + 1, colour);
		}
		// the player: a white dot and a tick the way they face
		g.fill(cx - 1, cy - 1, cx + 2, cy + 2, 0xFFFFFFFF);
		double fa = Math.toRadians(yaw);
		for (int i = 2; i <= 5; i++) {
			int px = cx + (int) Math.round(-Math.sin(fa) * i), pz = cy + (int) Math.round(Math.cos(fa) * i);
			g.fill(px, pz, px + 1, pz + 1, 0xFFFFFFFF);
		}
		g.drawString(mc.font, "N", cx - mc.font.width("N") / 2, cy - r + 2, 0xFFB0B0B0, true);
	}

	private static void ring(GuiGraphics g, int cx, int cy, int r, int colour) {
		int n = r * 7;
		for (int i = 0; i < n; i++) {
			double a = i * Math.PI * 2 / n;
			int x = cx + (int) Math.round(Math.cos(a) * r), y = cy + (int) Math.round(Math.sin(a) * r);
			g.fill(x, y, x + 1, y + 1, colour);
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

	// ---------------------------------------------------------------- the cutscenes' subtitles

	/** One subtitle: from, to, who says it, the line's key. */
	private record Line(int from, int to, ViltrumKind who, String key) {
	}

	private static final List<Line> SCOUT_LINES = List.of(
			new Line(ViltrumScenes.LINE1, ViltrumScenes.LINE1_END, ViltrumKind.SCOUT, "subtitle.projecthero.viltrumite_scout.line1"),
			new Line(ViltrumScenes.LINE2, ViltrumScenes.LINE2_END, ViltrumKind.SCOUT, "subtitle.projecthero.viltrumite_scout.line2"),
			new Line(ViltrumScenes.LINE3, ViltrumScenes.LINE3_END, ViltrumKind.SCOUT, "subtitle.projecthero.viltrumite_scout.line3"),
			new Line(ViltrumScenes.LINE4, ViltrumScenes.LINE4_END, ViltrumKind.SCOUT, "subtitle.projecthero.viltrumite_scout.line4"),
			new Line(ViltrumScenes.LINE5, ViltrumScenes.LINE5_END, ViltrumKind.SCOUT, "subtitle.projecthero.viltrumite_scout.line5"));

	private static final List<Line> THRAGG_LINES = List.of(
			new Line(ViltrumScenes.T_LINE1, ViltrumScenes.T_LINE1_END, ViltrumKind.THRAGG, "subtitle.projecthero.thragg.arrive1"),
			new Line(ViltrumScenes.T_LINE2, ViltrumScenes.T_LINE2_END, ViltrumKind.THRAGG, "subtitle.projecthero.thragg.arrive2"),
			new Line(ViltrumScenes.T_LINE3, ViltrumScenes.T_LINE3_END, ViltrumKind.THRAGG, "subtitle.projecthero.thragg.arrive3"),
			new Line(ViltrumScenes.T_LINE4, ViltrumScenes.T_LINE4_END, ViltrumKind.THRAGG, "subtitle.projecthero.thragg.arrive4"));

	private static final List<Line> DOWN_LINES = List.of(
			new Line(ViltrumScenes.DOWN_LINE, ViltrumScenes.DOWN_LINE_END, ViltrumKind.THRAGG, "subtitle.projecthero.thragg.down"));

	/** The subtitles of one scene, and (Thragg's arrival) the sky going red-black. */
	private static final class SceneSubs implements CinematicFx {
		private final List<Line> lines;
		private final boolean redSky;

		SceneSubs(List<Line> lines, boolean redSky) {
			this.lines = lines;
			this.redSky = redSky;
		}

		@Override
		public void hud(GuiGraphics g, CinematicClient.Playing s, float t) {
			Minecraft mc = Minecraft.getInstance();
			int w = g.guiWidth(), h = g.guiHeight();
			int bar = Math.round(h * 0.12f);
			for (Line l : lines) {
				if (t < l.from || t > l.to) {
					continue;
				}
				float a = Mth.clamp((t - l.from) / 5f, 0f, 1f) * Mth.clamp((l.to - t) / 5f, 0f, 1f);
				int alpha = Math.max(5, Math.round(a * 255));
				Component who = Component.translatable(l.who.langKey()).withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD);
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
		public float[] sky(CinematicClient.Playing s, float t) {
			if (!redSky) {
				return null;
			}
			float k = Mth.clamp(t / 60f, 0f, 1f) * Mth.clamp((ViltrumScenes.ARRIVE_END - t) / 20f, 0f, 1f);
			return new float[] { 0.32f, 0.02f, 0.03f, 0.75f * k };
		}

		@Override
		public float headPitch(CinematicClient.Playing s, float t) {
			return -25f; // looking up at him
		}
	}
}
