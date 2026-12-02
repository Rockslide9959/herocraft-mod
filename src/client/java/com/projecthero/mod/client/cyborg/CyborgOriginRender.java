package com.projecthero.mod.client.cyborg;

import java.util.Map;
import java.util.WeakHashMap;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.cyborg.CyborgConfig;
import com.projecthero.mod.cyborg.CyborgOrigin;
import com.projecthero.mod.cyborg.data.CyborgOriginState;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

import org.joml.Matrix4f;

/**
 * v0.17.7 Cyborg revamp: how the crude Mother Box sequence looks on the player (every viewer reads the synced
 * {@code cyborg_origin} attachment).
 * <ul>
 *   <li><b>Maimed</b> ({@link #parts}, from {@code PlayerModel.setupAnim} TAIL, first person too): the legs (and trousers) are not
 *       drawn and the arms are drawn at half length -- blocky and stylised; {@link #renderStumps} caps the cuts with a few dark-red
 *       voxels (no gore textures). He crawls (vanilla's crawl pose, {@code CyborgOriginPoseMixin}).</li>
 *   <li><b>The build</b>: the legs grow back from the hips over the first stage, the arms to full length over the second (the Cyborg
 *       parts spread over them texel by texel in {@link CyborgSkins} -- {@link CyborgRender#rebuildOrder}).</li>
 *   <li><b>His sight</b> ({@link #renderVision}, local player): dark and blurred, a red-black vignette pulsing with his heartbeat
 *       (quickening as the box's wait runs out), clearing over the build.</li>
 * </ul>
 */
public final class CyborgOriginRender {
	public static final ResourceLocation PALETTE = ProjectHeroMod.id("textures/entity/cyborg/crude_mother_box.png");
	private static final ResourceLocation VIGNETTE = ResourceLocation.withDefaultNamespace("textures/misc/vignette.png");
	/** Palette slots in {@link #PALETTE}. */
	static final int IRON_DARK = 0, IRON = 1, IRON_LIGHT = 2, REDSTONE = 3, GLOW = 4, BLACK = 5, BLOOD = 6, BLOOD_DARK = 7;

	/** Models whose part scales we changed (so they are put back for the next player drawn with them). */
	private static final Map<PlayerModel<?>, Boolean> SCALED = new WeakHashMap<>();

	private CyborgOriginRender() {
	}

	// ---------------------------------------------------------------- the body

	/** How long the legs are drawn, 0..1 (1 = whole). */
	public static float legs(Player p, float partial) {
		CyborgOriginState s = CyborgOrigin.state(p);
		if (s.maimed()) {
			return 0f;
		}
		if (s.phase() != CyborgOriginState.BUILD) {
			return 1f;
		}
		return Mth.clamp(CyborgOrigin.buildProgress(p, partial) / CyborgConfig.BUILD_LEGS_END, 0f, 1f);
	}

	/** How long the arms are drawn, 0.5..1. */
	public static float arms(Player p, float partial) {
		CyborgOriginState s = CyborgOrigin.state(p);
		if (s.maimed()) {
			return 0.5f;
		}
		if (s.phase() != CyborgOriginState.BUILD) {
			return 1f;
		}
		float t = (CyborgOrigin.buildProgress(p, partial) - CyborgConfig.BUILD_LEGS_END) / (CyborgConfig.BUILD_ARMS_END - CyborgConfig.BUILD_LEGS_END);
		return 0.5f + 0.5f * Mth.clamp(t, 0f, 1f);
	}

	/** Hides / shortens the parts on the shared model. From {@code PlayerModel.setupAnim} TAIL. */
	public static void parts(Player player, PlayerModel<?> model) {
		boolean active = CyborgOrigin.active(player);
		if (!active) {
			if (SCALED.remove(model) != null) {
				reset(model);
			}
			return;
		}
		float partial = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
		float legs = legs(player, partial), arms = arms(player, partial);
		SCALED.put(model, Boolean.TRUE);
		for (ModelPart leg : new ModelPart[] { model.rightLeg, model.leftLeg, model.rightPants, model.leftPants }) {
			if (legs <= 0.02f) {
				leg.visible = false;
			}
			leg.yScale = Math.max(0.02f, legs);
		}
		for (ModelPart arm : new ModelPart[] { model.rightArm, model.leftArm, model.rightSleeve, model.leftSleeve }) {
			arm.yScale = arms;
		}
	}

	private static void reset(PlayerModel<?> model) {
		for (ModelPart part : new ModelPart[] { model.rightLeg, model.leftLeg, model.rightPants, model.leftPants, model.rightArm, model.leftArm,
				model.rightSleeve, model.leftSleeve }) {
			part.yScale = 1f;
		}
	}

	/** Dark-red voxel caps on the cuts (hips, half-arms) while he is maimed: blocky, not graphic. From the Cyborg layer. */
	static void renderStumps(PoseStack pose, MultiBufferSource buffers, int light, Player player, PlayerModel<?> model, float age) {
		if (!CyborgOrigin.maimed(player) || legs(player, 0f) > 0.02f) {
			return;
		}
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(PALETTE));
		// the hips: the bottom of the body cube (body space y 12), two caps where the legs were
		pose.pushPose();
		model.body.translateAndRotate(pose);
		for (int i = 0; i < 2; i++) {
			float x = i == 0 ? -4f : 0f;
			cube(vc, pose.last(), light, x, 11.6f, -2f, 4f, 0.6f, 4f, BLOOD_DARK);
			cube(vc, pose.last(), light, x + 1f, 12.1f, -1f, 2f, 0.4f, 2f, BLOOD);
			// a drip that swings slowly
			float drip = (age * 0.07f + i * 0.5f) % 1f;
			cube(vc, pose.last(), light, x + 1.5f, 12.4f + drip * 1.6f, -0.5f, 0.6f, 0.6f, 0.6f, BLOOD);
		}
		pose.popPose();
		// the arm ends (arm space y 10, already half length)
		for (ModelPart arm : new ModelPart[] { model.rightArm, model.leftArm }) {
			if (!arm.visible) {
				continue;
			}
			pose.pushPose();
			arm.translateAndRotate(pose);
			float x0 = arm == model.rightArm ? -3f : -1f;
			cube(vc, pose.last(), light, x0, 9.6f, -2f, 4f, 0.8f, 4f, BLOOD_DARK);
			cube(vc, pose.last(), light, x0 + 1f, 10.2f, -1f, 2f, 0.6f, 2f, BLOOD);
			pose.popPose();
		}
	}

	/** A box on the palette, part space in model pixels. */
	static void cube(VertexConsumer vc, PoseStack.Pose pose, int light, float px, float py, float pz, float sx, float sy, float sz, int colour) {
		float x0 = px / 16f, x1 = (px + sx) / 16f, y0 = py / 16f, y1 = (py + sy) / 16f, z0 = pz / 16f, z1 = (pz + sz) / 16f;
		float u = (colour * 2 + 1) / 16f, v = 0.5f;
		Matrix4f m = pose.pose();
		face(vc, m, pose, light, u, v, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0, 0f, 0f, -1f);
		face(vc, m, pose, light, u, v, x0, y0, z1, x0, y1, z1, x1, y1, z1, x1, y0, z1, 0f, 0f, 1f);
		face(vc, m, pose, light, u, v, x0, y0, z0, x0, y1, z0, x0, y1, z1, x0, y0, z1, -1f, 0f, 0f);
		face(vc, m, pose, light, u, v, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0, 1f, 0f, 0f);
		face(vc, m, pose, light, u, v, x0, y0, z0, x0, y0, z1, x1, y0, z1, x1, y0, z0, 0f, -1f, 0f);
		face(vc, m, pose, light, u, v, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, 0f, 1f, 0f);
	}

	private static void face(VertexConsumer vc, Matrix4f m, PoseStack.Pose pose, int light, float u, float v, float ax, float ay, float az,
			float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz, float nx, float ny, float nz) {
		vc.addVertex(m, ax, ay, az).setColor(255, 255, 255, 255).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
		vc.addVertex(m, bx, by, bz).setColor(255, 255, 255, 255).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
		vc.addVertex(m, cx, cy, cz).setColor(255, 255, 255, 255).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
		vc.addVertex(m, dx, dy, dz).setColor(255, 255, 255, 255).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
	}

	// ---------------------------------------------------------------- his sight

	/** How strong the dark, blurred sight is, 0..1: full while maimed, clearing over the build. */
	public static float visionStrength(Player p, float partial) {
		CyborgOriginState s = CyborgOrigin.state(p);
		if (!s.active()) {
			return 0f;
		}
		if (s.phase() == CyborgOriginState.BUILD) {
			return Mth.clamp(1f - CyborgOrigin.buildProgress(p, partial) * 1.15f, 0f, 1f);
		}
		return 1f;
	}

	/** The heartbeat, 0..1: a sharp double thump, quickening over the wait for the tendrils. */
	public static float heartbeat(Player p, float partial) {
		CyborgOriginState s = CyborgOrigin.state(p);
		float urgency = CyborgOrigin.urgency(p, partial);
		float period = Mth.lerp(urgency, 24f, 10f);
		float t = ((p.level().getGameTime() - s.blastAt() + partial) % period) / period;
		float a = (float) Math.exp(-t * 18f);
		float b = (float) Math.exp(-Math.abs(t - 0.22f) * 22f) * 0.7f;
		return Mth.clamp(a + b, 0f, 1f);
	}

	/** HUD (first thing drawn by us): the blur and the pulsing red-black vignette. */
	public static void renderVision(GuiGraphics g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null || mc.level == null) {
			return;
		}
		float partial = delta.getGameTimeDeltaPartialTick(false);
		float k = visionStrength(p, partial);
		if (k <= 0.01f) {
			return;
		}
		float beat = CyborgOrigin.state(p).phase() == CyborgOriginState.BUILD ? 0.2f : heartbeat(p, partial);
		g.flush();
		net.minecraft.client.renderer.PostChain blur = ((com.projecthero.mod.client.mixin.SpinBlurAccessor) mc.gameRenderer).projecthero$spinBlur();
		float radius = (5f + 6f * beat) * k;
		if (blur != null && radius >= 1f) {
			blur.setUniform("Radius", radius);
			blur.process(partial);
			mc.getMainRenderTarget().bindWrite(false);
		}
		int w = g.guiWidth(), h = g.guiHeight();
		// a dark wash over everything, then the vignette (twice: deep at the edges), tinted blood-red, thumping with the heartbeat
		g.fill(0, 0, w, h, ((int) (110 * k + 40 * beat * k) << 24) | 0x0A0000);
		RenderSystem.enableBlend();
		// vanilla vignette blending (it darkens the screen by the texture), red kept a little more than green and blue
		RenderSystem.blendFunc(com.mojang.blaze3d.platform.GlStateManager.SourceFactor.ZERO,
				com.mojang.blaze3d.platform.GlStateManager.DestFactor.ONE_MINUS_SRC_COLOR);
		float a = Mth.clamp((0.8f + 0.2f * beat) * k, 0f, 1f);
		g.setColor(a * (0.55f - 0.25f * beat), a, a, 1f);
		g.blit(VIGNETTE, 0, 0, -90, 0.0f, 0.0f, w, h, w, h);
		g.blit(VIGNETTE, 0, 0, -90, 0.0f, 0.0f, w, h, w, h);
		g.setColor(1f, 1f, 1f, 1f);
		RenderSystem.defaultBlendFunc();
		RenderSystem.disableBlend();
	}
}
