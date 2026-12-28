package com.projecthero.mod.client.ironman;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.cinematic.CinematicScript;
import com.projecthero.mod.client.cinematic.CinematicClient;
import com.projecthero.mod.client.cinematic.CinematicFx;
import com.projecthero.mod.ironman.extremis.ExtremisScene;

import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** v0.18.11 the Extremis injection as it is seen ({@link ExtremisScene}): his pose, the crust, its cracks and the veins. */
public final class ExtremisSceneFx implements CinematicFx {
	private static final int ROWS = 8, SIDES = 11;
	private static final double HALF = 1.0, MIDDLE = 0.86, WIDTH = 0.86;
	/** One slab of crust: its four outer corners (from the egg's middle), its way out, when it grows, how it flies. Built once. */
	private static final Vec3[][] SLAB = new Vec3[ROWS * SIDES][];
	private static final Vec3[] OUT = new Vec3[ROWS * SIDES];
	private static final float[] GROWS = new float[ROWS * SIDES];

	static {
		for (int r = 0; r < ROWS; r++) {
			for (int s = 0; s < SIDES; s++) {
				int i = r * SIDES + s;
				double shift = (r % 2) * 0.5, thick = 1.0 + 0.09 * SentryAgeDraw.rnd(5, i);
				double p0 = (s + shift + 0.035) / SIDES * Math.PI * 2, p1 = (s + shift + 0.965) / SIDES * Math.PI * 2;
				double t0 = (r + 0.035) / ROWS * Math.PI, t1 = (r + 0.965) / ROWS * Math.PI;
				double lean = 0.05 * (SentryAgeDraw.rnd(6, i) - 0.5);
				SLAB[i] = new Vec3[] { on(t0 + lean, p0, thick), on(t0 - lean, p1, thick), on(t1 + lean, p1, thick), on(t1 - lean, p0, thick) };
				OUT[i] = on((t0 + t1) / 2, (p0 + p1) / 2, 1.0).normalize();
				GROWS[i] = ExtremisScene.CRUST + (1f - (r + SentryAgeDraw.rnd(7, i)) / ROWS) * (ExtremisScene.SHUT - ExtremisScene.CRUST - 10);
			}
		}
	}

	private static Vec3 on(double theta, double phi, double k) {
		double w = WIDTH * Math.pow(Math.max(0, Math.sin(theta)), 0.8) * (1 - 0.14 * Math.cos(theta)) * k;
		return new Vec3(Math.cos(phi) * w, Math.cos(theta) * HALF * k, Math.sin(phi) * w);
	}

	public static void initialize() {
		CinematicClient.register(ExtremisScene.SCENE.id, new ExtremisSceneFx());
		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof PlayerRenderer players) {
				helper.register(new Veins(players));
			}
		});
	}

	// ---- the crust

	@Override
	public void solid(WorldRenderContext ctx, CinematicClient.Playing s, float t) {
		if (t < ExtremisScene.CRUST || t > ExtremisScene.LENGTH || ctx.consumers() == null || ctx.matrixStack() == null) {
			return;
		}
		Vec3 mid = s.anchor.add(0, MIDDLE, 0), cam = ctx.camera().getPosition();
		int light = LevelRenderer.getLightColor(ctx.world(), BlockPos.containing(mid));
		PoseStack pose = ctx.matrixStack();
		pose.pushPose();
		pose.translate(mid.x - cam.x, mid.y - cam.y, mid.z - cam.z);
		VertexConsumer vc = ctx.consumers().getBuffer(RenderType.entityCutoutNoCull(SentryAgeDraw.WHITE));
		PoseStack.Pose last = pose.last();
		float gone = t - ExtremisScene.BURST;
		float swell = t < ExtremisScene.CRACK || gone > 0 ? 1f : 1f + 0.05f * (t - ExtremisScene.CRACK) / (ExtremisScene.BURST - ExtremisScene.CRACK);
		for (int i = 0; i < SLAB.length; i++) {
			float k = Mth.clamp((t - GROWS[i]) / 9f, 0f, 1f);
			if (k <= 0f || gone > 26) {
				continue;
			}
			k = k * (2 - k);
			Vec3 fly = Vec3.ZERO;
			float size = k, spin = 0f;
			if (gone > 0) {
				double speed = 0.16 + 0.12 * SentryAgeDraw.rnd(8, i);
				fly = OUT[i].scale(speed * gone).add(0, 0.05 * gone - 0.016 * gone * gone, 0);
				double floor = -MIDDLE + 0.03 - OUT[i].y;
				if (fly.y < floor) {
					fly = new Vec3(fly.x, floor, fly.z);
				}
				size = Math.min(1f, (26 - gone) / 8f) * 0.85f;
				spin = gone * (0.25f + 0.2f * SentryAgeDraw.rnd(9, i));
			}
			slab(vc, last, i, OUT[i].scale(0.02).add(fly), size, swell, spin, light);
		}
		pose.popPose();
	}

	private static void slab(VertexConsumer vc, PoseStack.Pose p, int i, Vec3 off, float size, float swell, float spin, int light) {
		Vec3 mid = SLAB[i][0].add(SLAB[i][1]).add(SLAB[i][2]).add(SLAB[i][3]).scale(0.25);
		Vec3 n = OUT[i], at = mid.scale(swell).add(off);
		Vec3[] top = new Vec3[4], low = new Vec3[4];
		double c = Math.cos(spin), sn = Math.sin(spin);
		for (int k = 0; k < 4; k++) {
			Vec3 d = SLAB[i][k].subtract(mid).scale(size);
			d = new Vec3(d.x, d.y * c - d.z * sn, d.y * sn + d.z * c);
			top[k] = at.add(d);
			low[k] = at.add(d.scale(0.94)).subtract(n.scale(0.09));
		}
		int rgb = SentryAgeDraw.mix(0x5A3A24, 0x8A5A34, SentryAgeDraw.rnd(10, i));
		face(vc, p, top[0], top[1], top[2], top[3], n, rgb, light);
		int side = SentryAgeDraw.mix(rgb, 0x1C0F08, 0.5f);
		for (int k = 0; k < 4; k++) {
			int j = (k + 1) % 4;
			face(vc, p, top[k], top[j], low[j], low[k], n, side, light);
		}
	}

	private static void face(VertexConsumer vc, PoseStack.Pose p, Vec3 a, Vec3 b, Vec3 c, Vec3 d, Vec3 n, int rgb, int light) {
		for (Vec3 v : new Vec3[] { a, b, c, d }) {
			vc.addVertex(p, (float) v.x, (float) v.y, (float) v.z).setColor(0xFF000000 | rgb).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
					.setNormal(p, (float) n.x, (float) n.y, (float) n.z);
		}
	}

	/** The light behind the cracks: a glowing body just inside the crust, beating faster at the end. */
	@Override
	public void world(WorldRenderContext ctx, CinematicClient.Playing s, float t) {
		float k = CinematicScript.window(t, ExtremisScene.CRUST + 30, ExtremisScene.BURST, 14f);
		if (k <= 0f || t > ExtremisScene.BURST + 10 || ctx.consumers() == null || ctx.matrixStack() == null) {
			return;
		}
		float beat = 0.5f + 0.5f * Mth.sin(t * (t < ExtremisScene.CRACK ? 0.39f : 1.05f));
		float heat = CinematicScript.ramp(t, ExtremisScene.CRACK, ExtremisScene.BURST);
		Vec3 mid = s.anchor.add(0, MIDDLE, 0), cam = ctx.camera().getPosition();
		PoseStack pose = ctx.matrixStack();
		pose.pushPose();
		pose.translate(mid.x - cam.x, mid.y - cam.y, mid.z - cam.z);
		MultiBufferSource buffers = ctx.consumers();
		VertexConsumer g = buffers.getBuffer(RenderType.lightning());
		Matrix4f m = pose.last().pose();
		int rgb = SentryAgeDraw.mix(0xFF6A14, 0xFFD890, heat);
		float alpha = k * (0.35f + 0.3f * beat + 0.35f * heat);
		for (int r = 0; r < ROWS; r++) {
			for (int q = 0; q < SIDES; q++) {
				double p0 = q * Math.PI * 2 / SIDES, p1 = (q + 1) * Math.PI * 2 / SIDES, t0 = r * Math.PI / ROWS, t1 = (r + 1) * Math.PI / ROWS;
				SentryAgeDraw.quad(g, m, on(t0, p0, 0.985), on(t0, p1, 0.985), on(t1, p1, 0.985), on(t1, p0, 0.985), rgb, alpha);
			}
		}
		pose.popPose();
	}

	// ---- his body

	@Override
	public void pose(PlayerModel<?> m, CinematicClient.Playing s, float t) {
		float hurt = CinematicScript.window(t, 6f, 14f, 8f), down = CinematicScript.window(t, ExtremisScene.KNEEL, ExtremisScene.BURST - 2, 12f);
		float open = CinematicScript.window(t, ExtremisScene.BURST + 5, ExtremisScene.LENGTH - 26, 10f);
		float shake = (hurt + down * CinematicScript.window(t, ExtremisScene.KNEEL, ExtremisScene.CRUST + 20, 10f)) * 0.05f * Mth.sin(t * 2.7f);
		float sink = 10f * down;
		for (ModelPart p : new ModelPart[] { m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg }) {
			p.y += sink;
		}
		// on his knees, folded over his arms; then upright, arms spread, head back
		m.body.xRot = Mth.lerp(down, m.body.xRot, 0.55f) + 0.2f * hurt;
		m.rightLeg.xRot = Mth.lerp(down, m.rightLeg.xRot, 1.45f);
		m.leftLeg.xRot = Mth.lerp(down, m.leftLeg.xRot, 1.45f);
		float tuck = 5f - 8f * CinematicScript.ramp(t, ExtremisScene.CRUST - 4, ExtremisScene.CRUST + 10); // under him before the crust shuts
		m.rightLeg.z += tuck * down;
		m.leftLeg.z += tuck * down;
		if (t >= ExtremisScene.SHUT && t < ExtremisScene.BURST) { // nobody sees them in there, and nothing may stick out (shown again every frame)
			m.rightLeg.visible = m.leftLeg.visible = m.rightPants.visible = m.leftPants.visible = false;
		}
		m.head.xRot = 0.35f * hurt + 0.75f * down - 0.45f * open + shake;
		m.head.yRot = shake;
		m.head.zRot = 0f;
		float hold = Math.max(hurt, down);
		m.rightArm.xRot = Mth.lerp(hold, m.rightArm.xRot, -1.0f) - 0.25f * open;
		m.leftArm.xRot = Mth.lerp(hold, m.leftArm.xRot, -1.0f) - 0.25f * open;
		m.rightArm.yRot = -0.75f * hold;
		m.leftArm.yRot = 0.75f * hold;
		m.rightArm.zRot = Mth.lerp(hold, m.rightArm.zRot, 0f) + 0.75f * open;
		m.leftArm.zRot = Mth.lerp(hold, m.leftArm.zRot, 0f) - 0.75f * open;
		m.hat.copyFrom(m.head);
		m.jacket.copyFrom(m.body);
		m.rightSleeve.copyFrom(m.rightArm);
		m.leftSleeve.copyFrom(m.leftArm);
		m.rightPants.copyFrom(m.rightLeg);
		m.leftPants.copyFrom(m.leftLeg);
	}

	@Override
	public float headPitch(CinematicClient.Playing s, float t) {
		return Float.NaN;
	}

	@Override
	public float dim(CinematicClient.Playing s, float t) {
		return 0.45f * CinematicScript.window(t, 30, ExtremisScene.LENGTH - 24, 20f);
	}

	/** How bright his veins are, 0..1. */
	static float veins(float t) {
		float in = CinematicScript.ramp(t, 4f, ExtremisScene.CRUST + 20), out = CinematicScript.ramp(t, ExtremisScene.LENGTH - 22, ExtremisScene.LENGTH);
		return in * (1 - out) * (0.8f + 0.2f * Mth.sin(t * 0.35f));
	}

	/** Orange lines under his skin, lit by themselves. */
	public static final class Veins extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
		private static final ResourceLocation TEXTURE = ProjectHeroMod.id("textures/entity/iron_man/extremis_veins.png");

		public Veins(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
			super(parent);
		}

		@Override
		public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float swing, float amount, float partial, float age, float yaw,
				float pitch) {
			CinematicClient.Playing s = CinematicClient.of(player.getId());
			if (s == null || s.script != ExtremisScene.SCENE || player.isInvisible()) {
				return;
			}
			float k = veins(s.time(partial));
			if (k <= 0.02f) {
				return;
			}
			PlayerModel<AbstractClientPlayer> m = getParentModel();
			VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(TEXTURE));
			int argb = (int) (255 * Mth.clamp(k, 0f, 1f)) << 24 | 0xFFFFFF;
			// on the clothes layer, which lies over the skin
			for (ModelPart p : new ModelPart[] { m.hat, m.jacket, m.rightSleeve, m.leftSleeve, m.rightPants, m.leftPants }) {
				boolean was = p.visible;
				p.visible = true;
				p.render(pose, vc, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, argb);
				p.visible = was;
			}
		}
	}
}
