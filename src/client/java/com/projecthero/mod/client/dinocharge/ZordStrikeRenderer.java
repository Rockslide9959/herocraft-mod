package com.projecthero.mod.client.dinocharge;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.dinocharge.entity.ZordStrikeEntity;
import com.projecthero.mod.dinocharge.Energem;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * v0.18.2: a Zord Strike -- a glowing, see-through energy dinosaur in the Ranger's colour, built from boxes (user: "just do
 * glowing zord strike attacks for now"). Legs swing while it runs; it fades in and out at the ends of its life. Black's
 * Para Zord is a sonic wave: the Parasaurolophus head and crest inside spreading rings.
 */
public class ZordStrikeRenderer extends EntityRenderer<ZordStrikeEntity> {
	private static final Energem[] RANGER = { Energem.RED_ENERGEM, Energem.BLACK_ENERGEM, Energem.BLUE_ENERGEM, Energem.GREEN_ENERGEM, Energem.PINK_ENERGEM };

	public ZordStrikeRenderer(EntityRendererProvider.Context ctx) {
		super(ctx);
	}

	@Override
	public ResourceLocation getTextureLocation(ZordStrikeEntity entity) {
		return com.projecthero.mod.client.maxsteel.TurboDraw.WHITE;
	}

	@Override
	public boolean shouldRender(ZordStrikeEntity e, net.minecraft.client.renderer.culling.Frustum f, double x, double y, double z) {
		return true;
	}

	@Override
	public void render(ZordStrikeEntity e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
		ZordStrikeEntity.Kind kind = e.kind();
		float age = e.tickCount + partial;
		int life = kind.life();
		float fade = Mth.clamp(Math.min(age / 4f, (life - age) / 5f), 0f, 1f);
		if (fade <= 0f) {
			return;
		}
		int rgb = colour(kind) & 0xFFFFFF;
		if (kind == ZordStrikeEntity.Kind.PARA && rgb < 0x404040) {
			rgb = 0x9AA0B0; // the black Ranger's Zord glows silver-grey so it can be seen
		}
		if (e.superCharged()) {
			rgb = mix(rgb, 0xFFD040, 0.25f);
		}
		VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucentEmissive(getTextureLocation(e)));
		int a = (int) (150 * fade);
		pose.pushPose();
		pose.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(partial, e.yRotO, e.getYRot())));
		float run = age * 0.7f;
		// v0.18.7: a pulsing glow shell round the body, and afterimages behind the charging Zords
		float pulse = 0.5f + 0.5f * Mth.sin(age * 0.6f);
		boolean charger = kind == ZordStrikeEntity.Kind.TREX || kind == ZordStrikeEntity.Kind.TRICERA || kind == ZordStrikeEntity.Kind.RAPTOR;
		if (charger) {
			for (int g = 2; g >= 1; g--) {
				pose.pushPose();
				pose.translate(0, 0, -1.3f * g);
				drawKind(e, kind, vc, pose, rgb, (int) (a * (0.32f - 0.12f * g)), run - g * 0.9f, age);
				pose.popPose();
			}
		}
		drawKind(e, kind, vc, pose, rgb, a, run, age);
		pose.pushPose();
		float sh = 1.08f + 0.04f * pulse;
		pose.scale(sh, sh, sh);
		drawKind(e, kind, vc, pose, mix(rgb, 0xFFFFFF, 0.35f), (int) (a * (0.22f + 0.12f * pulse)), run, age);
		pose.popPose();
		pose.popPose();
		super.render(e, yaw, partial, pose, buffers, light);
	}

	private static void drawKind(ZordStrikeEntity e, ZordStrikeEntity.Kind kind, VertexConsumer vc, PoseStack pose, int rgb, int a, float run, float age) {
		switch (kind) {
			case TREX -> trex(vc, pose, rgb, a, run, 1.15f);
			case TRICERA -> tricera(vc, pose, rgb, a, run);
			case STEGO -> stego(vc, pose, rgb, a, age);
			case PARA -> para(vc, pose, rgb, a, age);
			case RAPTOR -> {
				int n = e.raptors();
				float[][] at = { { 0, 0 }, { -1.3f, -1.1f }, { 1.3f, -1.1f }, { -2.4f, -2.2f }, { 2.4f, -2.2f } };
				for (int i = 0; i < n; i++) {
					pose.pushPose();
					pose.translate(at[i][0], 0, at[i][1]);
					raptor(vc, pose, rgb, a, run + i * 1.3f);
					pose.popPose();
				}
			}
		}
	}

	private static int colour(ZordStrikeEntity.Kind kind) {
		return switch (kind) {
			case TREX -> RANGER[0].color;
			case PARA -> RANGER[1].color;
			case STEGO -> RANGER[2].color;
			case RAPTOR -> RANGER[3].color;
			case TRICERA -> RANGER[4].color;
		};
	}

	private static int mix(int a, int b, float t) {
		int r = (int) Mth.lerp(t, (a >> 16) & 0xFF, (b >> 16) & 0xFF);
		int g = (int) Mth.lerp(t, (a >> 8) & 0xFF, (b >> 8) & 0xFF);
		int bl = (int) Mth.lerp(t, a & 0xFF, b & 0xFF);
		return (r << 16) | (g << 8) | bl;
	}

	// ---------------------------------------------------------------- the dinosaurs (blocks; +z is forward, y up from the feet)

	private static void leg(VertexConsumer vc, PoseStack pose, float x, float hipY, float z, float hx, float len, float hz, float swing, int rgb, int a) {
		pose.pushPose();
		pose.translate(x, hipY, z);
		pose.mulPose(Axis.XP.rotation(swing));
		box(vc, pose, 0, -len / 2f, 0, hx, len / 2f, hz, rgb, a);
		pose.popPose();
	}

	private static void trex(VertexConsumer vc, PoseStack pose, int rgb, int a, float run, float s) {
		pose.pushPose();
		pose.scale(s, s, s);
		float sw = Mth.sin(run) * 0.7f;
		float bob = Math.abs(Mth.sin(run)) * 0.12f;
		pose.translate(0, bob, 0);
		box(vc, pose, 0, 2.2f, 0, 0.7f, 0.7f, 1.4f, rgb, a);
		box(vc, pose, 0, 2.35f, -1.9f, 0.42f, 0.42f, 0.8f, rgb, a);
		box(vc, pose, 0, 2.15f, -3.1f, 0.25f, 0.25f, 0.7f, rgb, a);
		box(vc, pose, 0, 3.0f, 1.35f, 0.45f, 0.5f, 0.4f, rgb, a);
		box(vc, pose, 0, 3.45f, 2.05f, 0.55f, 0.45f, 0.85f, rgb, a);
		box(vc, pose, 0, 2.85f, 2.1f, 0.45f, 0.14f, 0.75f, rgb, a);
		box(vc, pose, 0.25f, 3.75f, 2.4f, 0.08f, 0.08f, 0.08f, 0xFFFFFF, Math.min(255, a + 80));
		box(vc, pose, -0.25f, 3.75f, 2.4f, 0.08f, 0.08f, 0.08f, 0xFFFFFF, Math.min(255, a + 80));
		box(vc, pose, 0.5f, 2.35f, 1.2f, 0.1f, 0.1f, 0.3f, rgb, a);
		box(vc, pose, -0.5f, 2.35f, 1.2f, 0.1f, 0.1f, 0.3f, rgb, a);
		leg(vc, pose, 0.45f, 2.0f, 0f, 0.3f, 2.0f, 0.35f, sw, rgb, a);
		leg(vc, pose, -0.45f, 2.0f, 0f, 0.3f, 2.0f, 0.35f, -sw, rgb, a);
		pose.popPose();
	}

	private static void tricera(VertexConsumer vc, PoseStack pose, int rgb, int a, float run) {
		float sw = Mth.sin(run) * 0.6f;
		box(vc, pose, 0, 1.6f, 0, 0.9f, 0.75f, 1.6f, rgb, a);
		box(vc, pose, 0, 1.55f, 2.0f, 0.6f, 0.55f, 0.6f, rgb, a);
		box(vc, pose, 0, 2.25f, 1.55f, 1.05f, 0.85f, 0.14f, rgb, a);
		box(vc, pose, 0.35f, 2.15f, 2.75f, 0.08f, 0.08f, 0.6f, 0xFFFFFF, Math.min(255, a + 60));
		box(vc, pose, -0.35f, 2.15f, 2.75f, 0.08f, 0.08f, 0.6f, 0xFFFFFF, Math.min(255, a + 60));
		box(vc, pose, 0, 1.55f, 2.8f, 0.07f, 0.07f, 0.3f, 0xFFFFFF, Math.min(255, a + 60));
		box(vc, pose, 0, 1.6f, -2.1f, 0.3f, 0.3f, 0.6f, rgb, a);
		leg(vc, pose, 0.6f, 1.0f, 1.0f, 0.25f, 1.0f, 0.25f, sw, rgb, a);
		leg(vc, pose, -0.6f, 1.0f, 1.0f, 0.25f, 1.0f, 0.25f, -sw, rgb, a);
		leg(vc, pose, 0.6f, 1.0f, -1.0f, 0.25f, 1.0f, 0.25f, -sw, rgb, a);
		leg(vc, pose, -0.6f, 1.0f, -1.0f, 0.25f, 1.0f, 0.25f, sw, rgb, a);
	}

	private static void stego(VertexConsumer vc, PoseStack pose, int rgb, int a, float age) {
		// rears up on its hind legs for the first 8 ticks, then slams down
		float rear = age < 8f ? Mth.sin(age / 8f * Mth.PI) * 0.6f : 0f;
		pose.pushPose();
		pose.translate(0, 0, -1.4f);
		pose.mulPose(Axis.XP.rotation(-rear));
		pose.translate(0, 0, 1.4f);
		box(vc, pose, 0, 1.8f, 0, 0.8f, 0.8f, 1.6f, rgb, a);
		for (int i = 0; i < 5; i++) {
			float z = -1.3f + i * 0.65f;
			float h = 0.35f + 0.15f * (2 - Math.abs(i - 2));
			box(vc, pose, 0, 2.6f + h, z, 0.08f, h, 0.26f, mix(rgb, 0xFFFFFF, 0.3f), Math.min(255, a + 40));
		}
		box(vc, pose, 0, 1.25f, 2.05f, 0.3f, 0.3f, 0.45f, rgb, a);
		box(vc, pose, 0, 1.6f, -2.3f, 0.25f, 0.25f, 0.7f, rgb, a);
		box(vc, pose, 0.3f, 1.9f, -2.8f, 0.3f, 0.06f, 0.06f, 0xFFFFFF, a);
		box(vc, pose, -0.3f, 1.9f, -2.8f, 0.3f, 0.06f, 0.06f, 0xFFFFFF, a);
		for (int sx = -1; sx <= 1; sx += 2) {
			box(vc, pose, 0.55f * sx, 0.5f, 1.0f, 0.22f, 0.5f, 0.22f, rgb, a);
			box(vc, pose, 0.55f * sx, 0.55f, -1.0f, 0.25f, 0.55f, 0.25f, rgb, a);
		}
		pose.popPose();
	}

	private static void para(VertexConsumer vc, PoseStack pose, int rgb, int a, float age) {
		// the head and crest
		box(vc, pose, 0, 0.8f, 0.4f, 0.35f, 0.3f, 0.55f, rgb, a);
		box(vc, pose, 0, 1.25f, -0.35f, 0.1f, 0.12f, 0.75f, rgb, a);
		box(vc, pose, 0, 0.55f, -0.35f, 0.25f, 0.4f, 0.25f, rgb, a);
		// spreading rings of sound round it
		for (int i = 0; i < 3; i++) {
			float r = 0.6f + ((age * 0.25f + i * 0.7f) % 2.1f);
			int ra = (int) (a * (1f - r / 2.8f));
			if (ra <= 4) {
				continue;
			}
			float zz = 1.0f - i * 0.4f;
			box(vc, pose, 0, 0.8f + r, zz, r, 0.06f, 0.05f, rgb, ra);
			box(vc, pose, 0, 0.8f - r, zz, r, 0.06f, 0.05f, rgb, ra);
			box(vc, pose, r, 0.8f, zz, 0.06f, r, 0.05f, rgb, ra);
			box(vc, pose, -r, 0.8f, zz, 0.06f, r, 0.05f, rgb, ra);
		}
	}

	private static void raptor(VertexConsumer vc, PoseStack pose, int rgb, int a, float run) {
		float sw = Mth.sin(run * 1.4f) * 0.8f;
		box(vc, pose, 0, 1.0f, 0, 0.25f, 0.3f, 0.6f, rgb, a);
		box(vc, pose, 0, 1.4f, 0.7f, 0.14f, 0.25f, 0.18f, rgb, a);
		box(vc, pose, 0, 1.6f, 0.95f, 0.15f, 0.15f, 0.32f, rgb, a);
		box(vc, pose, 0, 1.1f, -0.95f, 0.09f, 0.09f, 0.6f, rgb, a);
		leg(vc, pose, 0.15f, 0.95f, 0f, 0.09f, 0.95f, 0.12f, sw, rgb, a);
		leg(vc, pose, -0.15f, 0.95f, 0f, 0.09f, 0.95f, 0.12f, -sw, rgb, a);
	}

	// ---------------------------------------------------------------- one see-through box

	private static void box(VertexConsumer vc, PoseStack pose, float x, float y, float z, float hx, float hy, float hz, int rgb, int a) {
		PoseStack.Pose p = pose.last();
		int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
		float x0 = x - hx, x1 = x + hx, y0 = y - hy, y1 = y + hy, z0 = z - hz, z1 = z + hz;
		quad(vc, p, r, g, b, a, 0, -1, 0, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
		quad(vc, p, r, g, b, a, 0, 1, 0, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0);
		quad(vc, p, r, g, b, a, 0, 0, -1, x0, y1, z0, x1, y1, z0, x1, y0, z0, x0, y0, z0);
		quad(vc, p, r, g, b, a, 0, 0, 1, x1, y1, z1, x0, y1, z1, x0, y0, z1, x1, y0, z1);
		quad(vc, p, r, g, b, a, -1, 0, 0, x0, y1, z1, x0, y1, z0, x0, y0, z0, x0, y0, z1);
		quad(vc, p, r, g, b, a, 1, 0, 0, x1, y1, z0, x1, y1, z1, x1, y0, z1, x1, y0, z0);
	}

	private static void quad(VertexConsumer vc, PoseStack.Pose p, int r, int g, int b, int a, float nx, float ny, float nz, float ax, float ay, float az,
			float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz) {
		int light = LightTexture.FULL_BRIGHT;
		vc.addVertex(p, ax, ay, az).setColor(r, g, b, a).setUv(0, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
		vc.addVertex(p, bx, by, bz).setColor(r, g, b, a).setUv(1, 0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
		vc.addVertex(p, cx, cy, cz).setColor(r, g, b, a).setUv(1, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
		vc.addVertex(p, dx, dy, dz).setColor(r, g, b, a).setUv(0, 1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, nx, ny, nz);
	}
}
