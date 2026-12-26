package com.projecthero.mod.client.ironman;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.mixin.LevelRendererEntityInvoker;
import com.projecthero.mod.ironman.ability.era1.EraThreeWraith;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.loader.api.FabricLoader;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.OutlineBufferSource;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;

import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

/**
 * v0.18.11 (user: "you can stand behind the suit when its cloaked and it wont show you standing behind it"): whoever stands behind a
 * cloaked, standing Mk XII is not seen through it -- you see the land behind them, and only what sticks out past the suit's outline.
 *
 * <p>How: living things near a cloaked suit and further away than it are held back from the normal entity pass and drawn right after it
 * ({@link WorldRenderEvents#AFTER_ENTITIES}, before chests, water and particles) with the suit's outline put into the depth buffer first,
 * colour untouched. Afterwards the outline is taken out of the depth buffer again ({@code suit_shade.fsh}), so everything drawn later is
 * as if it had never been there. Name tag and shadow go once head and chest are covered.
 *
 * <p>With an Iris shader pack on, or a graphics driver that won't copy the depth buffer, somebody whose head and chest are covered is not
 * drawn at all instead. No cloaked suit within {@link #RANGE}: nothing runs but one look at an empty list.
 */
public final class SuitShade {
	private static final double RANGE = 64.0;
	private static final ResourceLocation FIRST = ProjectHeroMod.id("suit_shade");
	private static final float PX = 0.9375f / 16f;
	/** The outline: head, shoulders to hips with both arms, legs (px, a little proud of the plates and without the gaps between limbs). */
	private static final float[][] HULL = { { -4.8f, 23.5f, -4.8f, 4.8f, 33f, 4.8f }, { -8.8f, 11f, -2.9f, 8.8f, 24.8f, 2.9f }, { -5f, 0f, -2.9f, 5f, 12f, 2.9f } };

	private record Held(LivingEntity who, MultiBufferSource buffers) {
	}

	/** Every sentry on this client; the client's entity events keep it, a disconnect clears it. */
	private static final List<IronManSentryEntity> SENTRIES = new ArrayList<>();
	/** The cloaked ones in range, this frame. */
	private static final List<IronManSentryEntity> SHADES = new ArrayList<>();
	private static final List<Held> HELD = new ArrayList<>();
	private static Vec3 eye = Vec3.ZERO;
	private static boolean simple, drawing, noName, broken;
	private static ShaderInstance shader;
	private static RenderTarget before, outline, after;

	private SuitShade() {
	}

	public static void initialize() {
		CoreShaderRegistrationCallback.EVENT.register(ctx -> ctx.register(ProjectHeroMod.id("suit_shade"), DefaultVertexFormat.POSITION, s -> shader = s));
		ClientEntityEvents.ENTITY_LOAD.register((e, level) -> {
			if (e instanceof IronManSentryEntity s) {
				SENTRIES.add(s);
			}
		});
		ClientEntityEvents.ENTITY_UNLOAD.register((e, level) -> SENTRIES.remove(e));
		ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> {
			SENTRIES.clear();
			SHADES.clear();
			HELD.clear();
		});
		WorldRenderEvents.START.register(SuitShade::start);
		WorldRenderEvents.AFTER_ENTITIES.addPhaseOrdering(FIRST, net.fabricmc.fabric.api.event.Event.DEFAULT_PHASE);
		WorldRenderEvents.AFTER_ENTITIES.register(FIRST, SuitShade::drawHeld);
	}

	private static void start(WorldRenderContext ctx) {
		SHADES.clear();
		HELD.clear();
		if (SENTRIES.isEmpty()) {
			return;
		}
		eye = ctx.camera().getPosition();
		for (IronManSentryEntity s : SENTRIES) {
			if (s.isInvisible() && s.canCloak() && !s.isRemoved() && !s.away() && s.position().distanceToSqr(eye) < RANGE * RANGE
					&& !s.getBoundingBox().inflate(0.4).contains(eye)) {
				SHADES.add(s);
			}
		}
		if (!SHADES.isEmpty()) {
			simple = broken || shader == null || Iris.packOn();
		}
	}

	/** Is there a cloaked suit between the camera and {@code who}'s head and chest? */
	public static boolean covers(LivingEntity who) {
		for (IronManSentryEntity s : SHADES) {
			if (EraThreeWraith.shades(s, eye, who)) {
				return true;
			}
		}
		return false;
	}

	/** {@code LevelRenderer.renderEntity}: true = not now ({@link #drawHeld} draws them, or nobody does). */
	public static boolean hold(Entity e, MultiBufferSource buffers) {
		if (SHADES.isEmpty() || drawing || !(e instanceof LivingEntity who) || e instanceof ArmorStand) {
			return false;
		}
		Minecraft mc = Minecraft.getInstance();
		Camera cam = mc.gameRenderer.getMainCamera();
		if (e == cam.getEntity() && !cam.isDetached()) {
			return false;
		}
		if (simple) {
			return covers(who);
		}
		for (IronManSentryEntity s : SHADES) {
			if (near(s, who)) {
				HELD.add(new Held(who, buffers));
				return true;
			}
		}
		return false;
	}

	/** Behind the suit, near it, and the two overlap on the screen (round shapes, so never too few). */
	private static boolean near(IronManSentryEntity s, LivingEntity who) {
		double reach = EraThreeWraith.SHADE_BEHIND + who.getBbWidth() * 0.5;
		if (who.distanceToSqr(s) > reach * reach) {
			return false;
		}
		Vec3 a = s.position().add(0, s.getBbHeight() * 0.5, 0).subtract(eye), b = who.position().add(0, who.getBbHeight() * 0.5, 0).subtract(eye);
		double la = a.length(), lb = b.length(), rb = 0.5 * Math.hypot(who.getBbHeight(), who.getBbWidth()) + 0.6;
		if (lb + 0.4 < la) {
			return false;
		}
		if (la < 1.4 || lb < rb) {
			return true;
		}
		double angle = Math.acos(Math.max(-1, Math.min(1, a.dot(b) / (la * lb))));
		return angle < Math.asin(Math.min(1, 1.3 / la)) + Math.asin(Math.min(1, rb / lb));
	}

	/** {@code EntityRenderer.renderNameTag}: this one's name is hidden with them. */
	public static boolean noName() {
		return noName;
	}

	private static void drawHeld(WorldRenderContext ctx) {
		if (HELD.isEmpty()) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		MultiBufferSource.BufferSource main = mc.renderBuffers().bufferSource();
		RenderTarget screen = mc.getMainRenderTarget();
		float partial = ctx.tickCounter().getGameTimeDeltaPartialTick(false);
		main.endBatch();
		before = copy(before, screen);
		drawOutline(ctx, partial);
		outline = copy(outline, screen);
		var dispatcher = mc.getEntityRenderDispatcher();
		drawing = true;
		try {
			for (Held h : HELD) {
				float pt = ctx.tickCounter().getGameTimeDeltaPartialTick(!mc.level.tickRateManager().isEntityFrozen(h.who));
				boolean covered = covers(h.who);
				MultiBufferSource to = h.buffers;
				if (to instanceof OutlineBufferSource glow) {
					if (covered && !ownersSide()) {
						to = main; // no glowing outline either -- but the suit's owner and squad keep their marks
					} else {
						int c = h.who.getTeamColor();
						glow.setColor(c >> 16 & 255, c >> 8 & 255, c & 255, 255);
					}
				}
				noName = covered;
				dispatcher.setRenderShadow(!covered);
				((LevelRendererEntityInvoker) ctx.worldRenderer()).projecthero$renderEntity(h.who, eye.x, eye.y, eye.z, pt, ctx.matrixStack(), to);
			}
			main.endBatch();
		} finally {
			drawing = false;
			noName = false;
			dispatcher.setRenderShadow(true);
			HELD.clear();
		}
		after = copy(after, screen);
		takeOutlineOut();
	}

	/** Is every cloaked suit in range the viewer's own or a squad mate's? */
	private static boolean ownersSide() {
		return SHADES.stream().allMatch(IronManSentryRenderer::seesGhost);
	}

	/** The screen's depth into {@code to} (made or resized as needed), the screen bound again after. */
	private static RenderTarget copy(RenderTarget to, RenderTarget screen) {
		boolean fresh = to == null || to.width != screen.width || to.height != screen.height;
		if (fresh) {
			if (to != null) {
				to.destroyBuffers();
			}
			to = new TextureTarget(screen.width, screen.height, true, Minecraft.ON_OSX);
			for (int i = 0; i < 16 && GL11.glGetError() != GL11.GL_NO_ERROR; i++) {
				// somebody else's old error is not ours
			}
		}
		to.copyDepthFrom(screen);
		if (fresh && GL11.glGetError() != GL11.GL_NO_ERROR) {
			broken = true; // another mod's depth format: the simple way from the next frame on
			ProjectHeroMod.LOGGER.warn("Cloaked suits: the depth buffer can't be copied here, using the simple way");
		}
		screen.bindWrite(false);
		return to;
	}

	private static void drawOutline(WorldRenderContext ctx, float partial) {
		BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
		PoseStack pose = new PoseStack();
		for (IronManSentryEntity s : SHADES) {
			Vec3 at = s.getPosition(partial).subtract(eye);
			pose.pushPose();
			pose.translate(at.x, at.y + s.pose(IronManSentryEntity.P_BOB, partial), at.z);
			pose.mulPose(Axis.YP.rotationDegrees(-s.getViewYRot(partial)));
			float lean = s.pose(IronManSentryEntity.P_LEAN, partial);
			if (Math.abs(lean) > 0.05f) {
				pose.translate(0.0, 0.94, 0.0);
				pose.mulPose(Axis.XP.rotationDegrees(lean));
				pose.translate(0.0, -0.94, 0.0);
			}
			pose.scale(PX, PX, PX);
			for (float[] h : HULL) {
				box(b, pose.last().pose(), h);
			}
			pose.popPose();
		}
		RenderSystem.setShader(GameRenderer::getPositionShader);
		RenderSystem.enableDepthTest();
		RenderSystem.depthFunc(GL11.GL_LEQUAL);
		RenderSystem.depthMask(true);
		RenderSystem.colorMask(false, false, false, false);
		RenderSystem.disableCull();
		BufferUploader.drawWithShader(b.buildOrThrow());
		RenderSystem.enableCull();
		RenderSystem.colorMask(true, true, true, true);
	}

	private static void box(BufferBuilder b, Matrix4f m, float[] h) {
		float x0 = h[0], y0 = h[1], z0 = h[2], x1 = h[3], y1 = h[4], z1 = h[5];
		quad(b, m, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0);
		quad(b, m, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
		quad(b, m, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
		quad(b, m, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0);
		quad(b, m, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
		quad(b, m, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1);
	}

	private static void quad(BufferBuilder b, Matrix4f m, float... p) {
		for (int i = 0; i < 12; i += 3) {
			b.addVertex(m, p[i], p[i + 1], p[i + 2]);
		}
	}

	private static void takeOutlineOut() {
		RenderSystem.setShader(() -> shader);
		RenderSystem.setShaderTexture(0, before.getDepthTextureId());
		RenderSystem.setShaderTexture(1, outline.getDepthTextureId());
		RenderSystem.setShaderTexture(2, after.getDepthTextureId());
		RenderSystem.disableBlend();
		RenderSystem.disableCull();
		RenderSystem.enableDepthTest();
		RenderSystem.depthFunc(GL11.GL_ALWAYS);
		RenderSystem.depthMask(true);
		RenderSystem.colorMask(false, false, false, false);
		BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
		b.addVertex(-1f, -1f, 0f);
		b.addVertex(1f, -1f, 0f);
		b.addVertex(1f, 1f, 0f);
		b.addVertex(-1f, 1f, 0f);
		BufferUploader.drawWithShader(b.buildOrThrow());
		RenderSystem.colorMask(true, true, true, true);
		RenderSystem.depthFunc(GL11.GL_LEQUAL);
		RenderSystem.enableCull();
	}

	/** Iris, asked without needing it: is a shader pack running? */
	private static final class Iris {
		private static java.lang.reflect.Method inUse;
		private static Object api;

		static {
			if (FabricLoader.getInstance().isModLoaded("iris")) {
				try {
					Class<?> c = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
					api = c.getMethod("getInstance").invoke(null);
					inUse = c.getMethod("isShaderPackInUse");
				} catch (ReflectiveOperationException | LinkageError e) {
					broken = true;
				}
			}
		}

		static boolean packOn() {
			try {
				return inUse != null && (boolean) inUse.invoke(api);
			} catch (ReflectiveOperationException e) {
				return true;
			}
		}
	}
}
