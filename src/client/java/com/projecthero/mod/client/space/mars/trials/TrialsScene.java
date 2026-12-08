package com.projecthero.mod.client.space.mars.trials;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.space.mars.trials.Abduction.Stage;
import com.projecthero.mod.space.mars.trials.TrialsGuard;
import com.projecthero.mod.space.mars.trials.TrialsNet;
import com.projecthero.mod.space.mars.trials.place.TrialsPlan;
import com.projecthero.mod.space.mob.SpaceMobs;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 Trials of Ares: the kidnapping as a player sees it. The server's clock says which stage it is
 * ({@link com.projecthero.mod.space.mars.trials.Abduction}); this draws it: the dark and the eyes, the black, being dragged through
 * the tunnel, the eyes opening in the cell. Also the plain black fade between rooms.
 */
public final class TrialsScene {
	/** Who drags you. mars-fighters' soldier once it exists. */
	public static Supplier<EntityType<? extends Mob>> dragger = () -> SpaceMobs.MARTIAN_RAIDER;

	private static Stage stage;
	private static int ticks;
	private static TrialsNet.Scene last;
	private static boolean sentReady, sentSkip;
	private static int drawn;

	private static int fadeIn, fadeHold, fadeOut, fadeTicks = -1;

	/** Pairs of eyes in the dark. */
	private record Eyes(Vec3 at, int from, int blink) {
	}

	private static final List<Eyes> EYES = new ArrayList<>();
	private static final Mob[] GUARDS = new Mob[2];

	private TrialsScene() {
	}

	static void reset() {
		stage = null;
		last = null;
		fadeTicks = -1;
		EYES.clear();
		GUARDS[0] = GUARDS[1] = null;
	}

	static void receive(TrialsNet.Scene p) {
		if (p.stage() < 0) {
			stage = null;
			last = null;
			EYES.clear();
			GUARDS[0] = GUARDS[1] = null;
			return;
		}
		Stage s = Stage.values()[p.stage()];
		if (s != stage) {
			stage = s;
			ticks = p.elapsed();
			sentSkip = false;
			if (s == Stage.LOAD) {
				sentReady = false;
				drawn = 0;
			}
		} else if (Math.abs(ticks - p.elapsed()) > 4) {
			ticks = p.elapsed(); // lag: back in step with the group
		}
		last = p;
	}

	static void fade(TrialsNet.Fade p) {
		fadeIn = Math.max(1, p.in());
		fadeHold = p.hold();
		fadeOut = Math.max(1, p.out());
		fadeTicks = p.in() == 0 ? 1 : 0;
	}

	static void tick(Minecraft mc) {
		if (fadeTicks >= 0 && ++fadeTicks > fadeIn + fadeHold + fadeOut) {
			fadeTicks = -1;
		}
		if (stage == null || mc.player == null) {
			return;
		}
		ticks++;
		switch (stage) {
			case OMEN, ATTACK -> eyes(mc.player);
			case LOAD -> ready(mc);
			case DRAG -> {
				if (ticks % 11 == 0) {
					mc.level.playLocalSound(mc.player, SoundEvents.CHAIN_STEP, SoundSource.HOSTILE, 0.5f, 0.6f);
				}
				if (ticks % 9 == 0) {
					mc.level.playLocalSound(mc.player, SoundEvents.SAND_STEP, SoundSource.HOSTILE, 0.5f, 0.5f);
				}
				if (!sentSkip && ticks > 10 && mc.options.keyJump.isDown()) {
					sentSkip = true;
					ClientPlayNetworking.send(new TrialsNet.Act(TrialsNet.Action.SKIP_SCENE, 0));
				}
				for (Mob g : GUARDS) {
					if (g != null) {
						g.tickCount++;
						g.walkAnimation.update(0.55f, 0.4f);
					}
				}
			}
			default -> {
			}
		}
	}

	/** Behind the black: tell the server once the new place is really drawn. */
	private static void ready(Minecraft mc) {
		if (sentReady || mc.level.dimension() != TrialsPlan.TRIALS) {
			drawn = 0;
			return;
		}
		boolean all = mc.level.hasChunkAt(mc.player.blockPosition()) && mc.levelRenderer.hasRenderedAllSections();
		drawn = all ? drawn + 1 : 0;
		if (drawn >= 8) {
			sentReady = true;
			ClientPlayNetworking.send(new TrialsNet.Act(TrialsNet.Action.READY, 0));
		}
	}

	private static void eyes(Player p) {
		EYES.removeIf(e -> e.at.distanceToSqr(p.getEyePosition()) < 5 * 5 || e.at.distanceToSqr(p.getEyePosition()) > 30 * 30);
		if (stage != Stage.OMEN || ticks < 12 || EYES.size() >= 14 || ticks % 3 != 0) {
			return;
		}
		RandomSource r = p.getRandom();
		Vec3 eye = p.getEyePosition();
		double a = Math.toRadians(p.getYRot() + (r.nextFloat() - 0.5) * (EYES.size() % 3 == 0 ? 340 : 110));
		Vec3 dir = new Vec3(-Math.sin(a), r.nextFloat() * 0.25 - 0.12, Math.cos(a));
		HitResult hit = p.level().clip(new ClipContext(eye, eye.add(dir.scale(17)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		double d = hit.getType() == HitResult.Type.MISS ? 11 + r.nextFloat() * 5 : Math.sqrt(hit.getLocation().distanceToSqr(eye)) - 0.4;
		if (d > 6) {
			EYES.add(new Eyes(eye.add(dir.scale(d)), ticks, 30 + r.nextInt(50)));
		}
	}

	// ---------------------------------------------------------------- questions from outside

	/** The scene has the camera: no hands, no HUD, no turning. */
	public static boolean holdsCamera() {
		return stage != null && stage.ordinal() >= Stage.LOAD.ordinal();
	}

	/** In the tunnel: hardly any light. */
	static boolean dragged() {
		return stage == Stage.LOAD || stage == Stage.DRAG;
	}

	/** 0..1: how far the light has died (fog and the screen's edges). */
	static float dark(float partial) {
		if (stage == Stage.OMEN) {
			return Mth.clamp((ticks + partial) / 50f, 0, 1);
		}
		return stage == Stage.ATTACK || stage == Stage.PULSE ? 1 : 0;
	}

	/** {x, y, z, yaw, pitch} or null. Always first person. */
	public static double @Nullable [] camera(Player p, float partial) {
		if (!holdsCamera() || p.level().dimension() != TrialsPlan.TRIALS) {
			return null;
		}
		float t = ticks + partial;
		if (stage == Stage.DRAG) {
			double k = Mth.clamp(t / Stage.DRAG.length, 0, 1);
			Vec3 at = TrialsPlan.drag(k), ahead = TrialsPlan.drag(Math.min(1, k + 0.02)), back = TrialsPlan.drag(Math.max(0, k - 0.02));
			double forward = Math.toDegrees(Math.atan2(-(ahead.x - back.x), ahead.z - back.z));
			// on your back: first your own way back, then the wall going by, then up at whoever has you
			double yaw = forward + 180 + Math.sin(t * 0.07) * 7, pitch = -9 + Math.sin(t * 0.11) * 3;
			if (k > 0.4) {
				double u = smooth((k - 0.4) / 0.08);
				yaw += 62 * u * (1 - smooth((k - 0.66) / 0.06));
				pitch -= 6 * u;
			}
			if (k > 0.68) {
				double u = smooth((k - 0.68) / 0.07);
				yaw += 180 * u;
				pitch = Mth.lerp(u, pitch, -24 + Math.sin(t * 0.1) * 3);
			}
			double jolt = Math.abs(Math.sin(t * Math.PI / 11));
			Vec3 w = TrialsPlan.world(last.slot(), at.x, at.y + 0.42 + jolt * 0.06, at.z);
			return new double[] {w.x, w.y, w.z, yaw, pitch};
		}
		// the cell: on the floor, up on an elbow, up
		double u = stage == Stage.WAKE ? smooth((t - 34) / (Stage.WAKE.length - 38.0)) : 0;
		Vec3 feet = p.getPosition(partial);
		double wobble = Math.sin(t * 0.16) * (1 - u);
		return new double[] {feet.x, feet.y + Mth.lerp(u, 0.35, 1.62), feet.z, p.getViewYRot(partial) + wobble * 5, Mth.lerp(u, -62, 0) + wobble * 3};
	}

	private static double smooth(double k) {
		k = Mth.clamp(k, 0, 1);
		return k * k * (3 - 2 * k);
	}

	/** How far the eyes are closed, 0..1. */
	private static float lids(float t) {
		return switch (stage) {
			case PULSE -> (float) smooth((t - 12) / 26);
			case LOAD -> 1;
			case DRAG -> {
				float k = t / Stage.DRAG.length;
				float open = (float) (smooth((t - 6) / 26) * 0.86 * (1 - smooth((k - 0.93) / 0.07)));
				for (float at : new float[] {0.16f, 0.41f, 0.69f}) {
					open *= Mth.clamp(Math.abs(k - at) / 0.045f, 0, 1); // the long blinks hide the head turning
				}
				yield 1 - open;
			}
			case WAKE -> {
				float first = (float) (smooth((t - 8) / 14) * 0.4 * (1 - smooth((t - 24) / 8)));
				yield 1 - Math.max(first, (float) smooth((t - 36) / 26));
			}
			default -> 0;
		};
	}

	// ---------------------------------------------------------------- over the screen

	static void renderOverlay(GuiGraphics g, float partial) {
		int w = g.guiWidth(), h = g.guiHeight();
		Minecraft mc = Minecraft.getInstance();
		if (stage != null) {
			float t = ticks + partial;
			float dark = dark(partial);
			if (dark > 0) {
				float beat = (float) Math.pow(Math.max(0, Math.sin(t * (stage == Stage.ATTACK ? 0.24 : 0.175))), 6);
				edges(g, w, h, dark * 0.75f + beat * 0.2f, 0x100000);
			}
			if (stage == Stage.PULSE && t < 10) {
				g.fill(0, 0, w, h, (int) ((1 - t / 10) * 200) << 24 | 0xFF6A4A);
			}
			float lids = lids(t);
			if (lids > 0) {
				int half = Mth.ceil(h / 2f * lids);
				int soft = h / 7;
				g.fill(0, 0, w, half, 0xFF000000);
				g.fill(0, h - half, w, h, 0xFF000000);
				g.fillGradient(0, half, w, half + soft, 0xFF000000, 0);
				g.fillGradient(0, h - half - soft, w, h - half, 0, 0xFF000000);
			}
			if (stage == Stage.DRAG && t > 20) {
				Component line = last.needed() > 1 ? Component.translatable("projecthero.trials.skip_scene.group", mc.options.keyJump.getTranslatedKeyMessage(), last.skips(), last.needed())
						: Component.translatable("projecthero.trials.skip_scene", mc.options.keyJump.getTranslatedKeyMessage());
				g.drawCenteredString(mc.font, line, w / 2, h - 22, sentSkip ? 0xFF8C8C8C : 0xFFCFCFCF);
			}
		}
		if (fadeTicks >= 0) {
			float t = fadeTicks + partial;
			float a = t < fadeIn ? t / fadeIn : t < fadeIn + fadeHold ? 1 : 1 - (t - fadeIn - fadeHold) / fadeOut;
			g.fill(0, 0, w, h, (int) (Mth.clamp(a, 0, 1) * 255) << 24);
		}
	}

	private static void edges(GuiGraphics g, int w, int h, float strength, int rgb) {
		int a = (int) (Mth.clamp(strength, 0, 1) * 235) << 24 | rgb;
		int clear = rgb;
		g.fillGradient(0, 0, w, h / 2, a, clear);
		g.fillGradient(0, h / 2, w, h, clear, a);
		// the sides: slices, as vanilla has no sideways gradient
		int n = 16;
		for (int i = 0; i < n; i++) {
			int c = (int) (Mth.clamp(strength, 0, 1) * 150 * (1 - i / (float) n) * (1 - i / (float) n)) << 24 | rgb;
			int x0 = w * i / (n * 3), x1 = w * (i + 1) / (n * 3);
			g.fill(x0, 0, x1, h, c);
			g.fill(w - x1, 0, w - x0, h, c);
		}
	}

	/** The net over your own eyes. */
	static void renderNet(GuiGraphics g) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || !TrialsGuard.netted(mc.player) || !mc.options.getCameraType().isFirstPerson() || holdsCamera()) {
			return;
		}
		int w = g.guiWidth(), h = g.guiHeight();
		PoseStack ps = g.pose();
		ps.pushPose();
		ps.translate(w / 2f, h / 2f, 0);
		float sway = Mth.sin((mc.player.tickCount) * 0.3f) * 1.5f;
		for (int dir = 0; dir < 2; dir++) {
			ps.pushPose();
			ps.mulPose(Axis.ZP.rotationDegrees((dir == 0 ? 42 : -46) + sway));
			for (int i = -14; i <= 14; i++) {
				int x = i * 34;
				g.fill(x - 1, -w, x + 2, w, 0x99201510);
				g.fill(x, -w, x + 1, w, 0xCC7A6248);
			}
			ps.popPose();
		}
		ps.popPose();
	}

	// ---------------------------------------------------------------- in the world

	static void renderWorld(WorldRenderContext ctx) {
		Minecraft mc = Minecraft.getInstance();
		MultiBufferSource buffers = ctx.consumers();
		PoseStack ps = ctx.matrixStack();
		if (mc.level == null || buffers == null || ps == null) {
			return;
		}
		float partial = ctx.tickCounter().getGameTimeDeltaPartialTick(true);
		Camera cam = ctx.camera();
		Vec3 c = cam.getPosition();
		for (AbstractClientPlayer p : mc.level.players()) {
			if (TrialsGuard.netted(p) && (p != mc.player || cam.isDetached()) && p.distanceToSqr(c) < 64 * 64) {
				net(ps, buffers, p, partial, c);
			}
		}
		if (stage == null) {
			return;
		}
		if (stage == Stage.OMEN || stage == Stage.ATTACK && ticks < 60) {
			VertexConsumer vc = buffers.getBuffer(RenderType.lightning());
			for (Eyes e : EYES) {
				float age = ticks + partial - e.from;
				boolean shut = age % e.blink < 3;
				float a = Mth.clamp(age / 12, 0, 1) * (stage == Stage.ATTACK ? Mth.clamp((60 - ticks) / 20f, 0, 1) : 1);
				if (shut || a <= 0) {
					continue;
				}
				ps.pushPose();
				ps.translate(e.at.x - c.x, e.at.y - c.y, e.at.z - c.z);
				ps.mulPose(cam.rotation());
				Matrix4f m = ps.last().pose();
				for (int s = -1; s <= 1; s += 2) {
					quad(vc, m, s * 0.15f, 0.085f, 0.045f, 1f, 0.16f, 0.05f, a * 0.35f);
					quad(vc, m, s * 0.15f, 0.05f, 0.022f, 1f, 0.5f, 0.2f, a);
				}
				ps.popPose();
			}
		}
		if (stage == Stage.DRAG && mc.level.dimension() == TrialsPlan.TRIALS) {
			procession(mc, ps, buffers, partial, c);
		}
	}

	private static void quad(VertexConsumer vc, Matrix4f m, float x, float w, float h, float r, float g, float b, float a) {
		vc.addVertex(m, x - w, -h, 0).setColor(r, g, b, a);
		vc.addVertex(m, x + w, -h, 0).setColor(r, g, b, a);
		vc.addVertex(m, x + w, h, 0).setColor(r, g, b, a);
		vc.addVertex(m, x - w, h, 0).setColor(r, g, b, a);
	}

	/** Your captor ahead of you; behind you the others of the group, each on their back with a Martian of their own. */
	private static void procession(Minecraft mc, PoseStack ps, MultiBufferSource buffers, float partial, Vec3 cam) {
		double k = Mth.clamp((ticks + partial) / Stage.DRAG.length, 0, 1);
		double gap = 1 / 34.0; // about 2.7 blocks of tunnel
		guard(mc, 0, ps, buffers, partial, cam, k + gap * 0.62);
		int i = 0;
		for (UUID id : last.bodies()) {
			Player body = id.equals(mc.player.getUUID()) ? null : mc.level.getPlayerByUUID(id);
			if (body != null && i < 6) {
				i++;
				guard(mc, 1, ps, buffers, partial, cam, k - gap * (i * 2 - 0.75));
				body(mc, body, ps, buffers, partial, cam, k - gap * (i * 2 - 0.1));
			}
		}
		guard(mc, 1, ps, buffers, partial, cam, k - gap * (i * 2 + 1.6)); // the last one sees that nobody runs
	}

	private static double heading(double k) {
		Vec3 a = TrialsPlan.drag(k - 0.01), b = TrialsPlan.drag(k + 0.01);
		return Math.toDegrees(Math.atan2(-(b.x - a.x), b.z - a.z));
	}

	private static void guard(Minecraft mc, int n, PoseStack ps, MultiBufferSource buffers, float partial, Vec3 cam, double k) {
		if (GUARDS[n] == null || GUARDS[n].level() != mc.level) {
			GUARDS[n] = dragger.get().create(mc.level);
			if (GUARDS[n] == null) {
				return;
			}
		}
		Mob m = GUARDS[n];
		Vec3 l = TrialsPlan.drag(k), w = TrialsPlan.world(last.slot(), l.x, l.y, l.z);
		float yaw = (float) heading(k);
		m.setPos(w.x, w.y, w.z);
		m.yBodyRot = m.yBodyRotO = m.yHeadRot = m.yHeadRotO = yaw;
		m.setYRot(yaw);
		m.yRotO = yaw;
		mc.getEntityRenderDispatcher().render(m, w.x - cam.x, w.y - cam.y, w.z - cam.z, yaw, partial, ps, buffers, LevelRenderer.getLightColor(mc.level, BlockPos.containing(w).above()));
	}

	private static void body(Minecraft mc, Player p, PoseStack ps, MultiBufferSource buffers, float partial, Vec3 cam, double k) {
		Vec3 l = TrialsPlan.drag(k), w = TrialsPlan.world(last.slot(), l.x, l.y, l.z);
		ps.pushPose();
		ps.translate(w.x - cam.x, w.y - cam.y + 0.16 + Math.abs(Math.sin((ticks + partial) * Math.PI / 11)) * 0.04, w.z - cam.z);
		ps.mulPose(Axis.YP.rotationDegrees((float) -heading(k)));
		ps.mulPose(Axis.XP.rotationDegrees(84)); // on the back, head towards the captor
		ps.translate(0, -0.9, 0);
		net.minecraft.world.entity.Pose was = p.getPose();
		float body = p.yBodyRot, bodyO = p.yBodyRotO, head = p.yHeadRot, headO = p.yHeadRotO;
		p.setPose(net.minecraft.world.entity.Pose.STANDING);
		p.yBodyRot = p.yBodyRotO = p.yHeadRot = p.yHeadRotO = 180;
		mc.getEntityRenderDispatcher().render(p, 0, 0, 0, 0, partial, ps, buffers, LevelRenderer.getLightColor(mc.level, BlockPos.containing(w).above()));
		p.setPose(was);
		p.yBodyRot = body;
		p.yBodyRotO = bodyO;
		p.yHeadRot = head;
		p.yHeadRotO = headO;
		ps.popPose();
	}

	/** A rope net thrown over somebody. */
	private static void net(PoseStack ps, MultiBufferSource buffers, Player p, float partial, Vec3 cam) {
		Vec3 at = p.getPosition(partial).subtract(cam);
		VertexConsumer vc = buffers.getBuffer(RenderType.debugQuads());
		float r = p.getBbWidth() * 0.85f + 0.1f, h = p.getBbHeight() + 0.12f;
		ps.pushPose();
		ps.translate(at.x, at.y, at.z);
		Matrix4f m = ps.last().pose();
		int n = 10;
		for (int i = 0; i < n; i++) {
			double a0 = i * Math.PI * 2 / n, a1 = (i + 1) * Math.PI * 2 / n;
			for (int j = 0; j < 5; j++) {
				for (int s = 0; s < 2; s++) {
					double from = s == 0 ? a0 : a1, to = s == 0 ? a1 : a0;
					float k0 = j / 5f, k1 = (j + 1) / 5f;
					strand(vc, m, from, to, h * k0, h * k1, wide(r, k0), wide(r, k1));
				}
			}
		}
		ps.popPose();
	}

	private static float wide(float r, float k) {
		return k >= 1 ? 0.02f : r * (1.25f - 0.45f * k);
	}

	private static void strand(VertexConsumer vc, Matrix4f m, double a0, double a1, float y0, float y1, float r0, float r1) {
		float x0 = (float) Math.cos(a0) * r0, z0 = (float) Math.sin(a0) * r0, x1 = (float) Math.cos(a1) * r1, z1 = (float) Math.sin(a1) * r1, t = 0.02f;
		for (int side = 0; side < 2; side++) {
			float s = side == 0 ? t : -t;
			vc.addVertex(m, x0, y0 - s, z0).setColor(0.36f, 0.28f, 0.2f, 1f);
			vc.addVertex(m, x1, y1 - s, z1).setColor(0.3f, 0.22f, 0.15f, 1f);
			vc.addVertex(m, x1, y1 + s, z1).setColor(0.3f, 0.22f, 0.15f, 1f);
			vc.addVertex(m, x0, y0 + s, z0).setColor(0.36f, 0.28f, 0.2f, 1f);
		}
	}
}
