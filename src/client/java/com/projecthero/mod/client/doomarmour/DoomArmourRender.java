package com.projecthero.mod.client.doomarmour;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.joml.Vector3f;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.doctordoom.DoomLook;
import com.projecthero.mod.client.render.OverlayStrips;
import com.projecthero.mod.doomarmour.DoomArmour;
import com.projecthero.mod.doomarmour.DoomSuitUp;
import com.projecthero.mod.doomarmour.data.DoomArmourState;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.11: Doom's Armour on a player: the boss's own skins (wide and slim arms) over the whole body, a hood and mantle of the cape's cloth
 * ({@link #hood}), the glow of the mode, the halo and the Force Field. While it comes on ({@link DoomArmour#progress}) the skin is drawn
 * texel by texel in the order of the ritual ({@link #order}): boots and robe behind the fire, arms in four clangs, hood, and the mask last,
 * which until then floats before his face ({@link #mask}). Taking it off is the same backwards.
 */
public final class DoomArmourRender extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	private static final String DIR = "textures/entity/doctor_doom/";
	private static final String[] SKINS = { "doctor_doom", "doom_2099", "doom_sorcerer", "doctor_doom_god" };
	private static final String[] CAPES = { "cape", "cape_2099", "cape_sorcerer", "cape_god" };
	private static final int[] HALO = { 0x40FF70, 0xFF4030, 0xB070FF, 0xFFD040 };
	/** The hood stands up at this point of the suit-up. */
	private static final float HOOD_UP = 61f / 80f;
	private static final int STEPS = 40;

	private static PlayerModel<LivingEntity> wide, slim;
	private static ModelPart maskPart, eyesPart;
	private static final Map<String, ResourceLocation> FRAMES = new HashMap<>();
	private static List<float[]> hoodUp, hoodDown, mantle;

	public DoomArmourRender(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	// ---------------------------------------------------------------- looks

	static ResourceLocation skin(int look, boolean slimArms) {
		return ProjectHeroMod.id(DIR + SKINS[look & 3] + (slimArms ? "_slim.png" : ".png"));
	}

	static ResourceLocation glow(int look, boolean sorcery, boolean slimArms) {
		String base = look == DoomArmourState.LOOK_WAR && sorcery ? "doctor_doom_sorcery" : SKINS[look & 3];
		return ProjectHeroMod.id(DIR + base + "_glow" + (slimArms ? "_slim.png" : ".png"));
	}

	static ResourceLocation cape(int look) {
		return ProjectHeroMod.id(DIR + CAPES[look & 3] + ".png");
	}

	static int haloColour(int look) {
		return HALO[look & 3];
	}

	static float progress(Player player, float partial) {
		return DoomArmour.progress(player, partial);
	}

	/** The wearer's second skin layer, hidden while any of the armour is on ({@code OverlayStrips} draws what isn't covered yet). */
	public static boolean hidesSkinOverlay(Player player) {
		return progress(player, 0f) > 0f;
	}

	static PlayerModel<LivingEntity> model(boolean slimArms) {
		if (wide == null) {
			wide = new PlayerModel<>(LayerDefinition.create(PlayerModel.createMesh(new CubeDeformation(0.06f), false), 64, 64).bakeRoot(), false);
			MeshDefinition eyes = new MeshDefinition();
			eyes.getRoot().addOrReplaceChild("eyes", CubeListBuilder.create().texOffs(0, 0).addBox(-4f, -8f, -4f, 8f, 8f, 8f, new CubeDeformation(0.6f)), PartPose.ZERO);
			eyesPart = LayerDefinition.create(eyes, 64, 64).bakeRoot();
			slim = new PlayerModel<>(LayerDefinition.create(PlayerModel.createMesh(new CubeDeformation(0.06f), true), 64, 64).bakeRoot(), true);
		}
		return slimArms ? slim : wide;
	}

	@SuppressWarnings({ "unchecked", "rawtypes" })
	static PlayerModel<LivingEntity> posed(HumanoidModel<?> parent, boolean slimArms) {
		PlayerModel<LivingEntity> m = model(slimArms);
		((HumanoidModel) parent).copyPropertiesTo(m);
		m.jacket.copyFrom(m.body);
		m.leftSleeve.copyFrom(m.leftArm);
		m.rightSleeve.copyFrom(m.rightArm);
		m.leftPants.copyFrom(m.leftLeg);
		m.rightPants.copyFrom(m.rightLeg);
		m.hat.copyFrom(m.head);
		m.setAllVisible(true);
		return m;
	}

	// ---------------------------------------------------------------- the layer

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
			float partial, float age, float netHeadYaw, float headPitch) {
		float k = progress(player, partial);
		DoomArmourState s = DoomArmour.peek(player);
		if (player.isInvisible() || s == null || k <= 0f) {
			return;
		}
		boolean slimArms = player.getSkin().model() == PlayerSkin.Model.SLIM;
		draw(pose, buffers, light, getParentModel(), slimArms, s.look, s.sorcery, k, 0xFFFFFFFF);
		if (k < 1f) {
			OverlayStrips.render(pose, buffers, light, player, getParentModel(), (u, v) -> order(u, v) > k);
			if (s.worn && k < DoomSuitUp.SLAM) {
				mask(pose, buffers, getParentModel(), s.look, k, age);
			}
			return;
		}
		// the lights round him: from the feet up, like the boss's
		boolean god = s.look == DoomArmourState.LOOK_GOD;
		float mode = Mth.clamp((player.level().getGameTime() - s.modeAt + partial) / 10f, 0f, 1f);
		float ring = god ? 1f : s.sorcery ? mode : 1f - mode;
		boolean field = DoomArmour.fieldUp(player);
		if (ring > 0.01f || field) {
			pose.pushPose();
			pose.translate(0, 1.501, 0);
			pose.scale(-1f, -1f, 1f);
			if (ring > 0.01f) {
				DoomLook.halo(pose, buffers, age, 1f, 0.47f, haloColour(s.look), god, ring);
			}
			if (field) {
				DoomLook.dome(pose, buffers, age, 1f);
			}
			pose.popPose();
		}
	}

	/** The whole armour on {@code parent}'s pose, {@code k} of it (1 = all). Also the time clones'. */
	static void draw(PoseStack pose, MultiBufferSource buffers, int light, HumanoidModel<?> parent, boolean slimArms, int look, boolean sorcery, float k,
			int colour) {
		PlayerModel<LivingEntity> m = posed(parent, slimArms);
		ResourceLocation tex = k >= 1f ? skin(look, slimArms) : frame(look, slimArms, k);
		m.renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucent(tex)), light, OverlayTexture.NO_OVERLAY, colour);
		if (k >= DoomSuitUp.EYES) {
			m.renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(glow(look, sorcery, slimArms))), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
			eyesPart.copyFrom(m.head); // the plates of the mask stand in front of the skin's own eyes
			eyesPart.render(pose, buffers.getBuffer(RenderType.eyes(glow(look, sorcery, slimArms))), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
		}
		if (k >= DoomSuitUp.CAPE) {
			hood(pose, buffers, light, parent, look, k >= HOOD_UP, colour);
		}
	}

	/** The gauntlet and sleeve on the first-person arm ({@code SuitFirstPersonArmMixin}). */
	public static void renderArm(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, ModelPart arm, boolean right, float partial) {
		float k = progress(player, partial);
		DoomArmourState s = DoomArmour.peek(player);
		if (s == null || k <= 0f || player.isInvisible()) {
			return;
		}
		boolean slimArms = player.getSkin().model() == PlayerSkin.Model.SLIM;
		PlayerModel<LivingEntity> m = model(slimArms);
		ResourceLocation tex = k >= 1f ? skin(s.look, slimArms) : frame(s.look, slimArms, k);
		for (ModelPart part : new ModelPart[] { right ? m.rightArm : m.leftArm, right ? m.rightSleeve : m.leftSleeve }) {
			part.copyFrom(arm);
			part.visible = true;
			part.render(pose, buffers.getBuffer(RenderType.entityTranslucent(tex)), light, OverlayTexture.NO_OVERLAY);
			if (k >= DoomSuitUp.EYES) {
				part.render(pose, buffers.getBuffer(RenderType.eyes(glow(s.look, s.sorcery, slimArms))), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
			}
		}
	}

	// ---------------------------------------------------------------- the mask before it is on

	/** It rises from his open hand, turns its face outward, waits before his eyes and slams on. */
	private static void mask(PoseStack pose, MultiBufferSource buffers, HumanoidModel<?> parent, int look, float k, float age) {
		if (maskPart == null) {
			MeshDefinition mesh = new MeshDefinition();
			// the iron of the face only (skin px 9-14, rows 9-15), not the hood painted round it
			java.util.Set<net.minecraft.core.Direction> face = java.util.EnumSet.of(net.minecraft.core.Direction.NORTH);
			mesh.getRoot().addOrReplaceChild("mask", CubeListBuilder.create().texOffs(9, 10).addBox(-3f, -2f, -0.5f, 6f, 6f, 0f, face).texOffs(10, 9).addBox(-2f, -3f, -0.5f, 4f, 1f, 0f, face)
					.texOffs(9, 10).addBox(-3f, -2f, 0.5f, 6f, 6f, 0f, face).texOffs(10, 9).addBox(-2f, -3f, 0.5f, 4f, 1f, 0f, face)
					.texOffs(9, 9).addBox(-3f, -2f, -0.5f, 0f, 6f, 1f).texOffs(13, 9).addBox(3f, -2f, -0.5f, 0f, 6f, 1f), PartPose.ZERO);
			maskPart = LayerDefinition.create(mesh, 64, 64).bakeRoot();
		}
		float rise = smooth(k / DoomSuitUp.FIRE);
		float slam = Mth.clamp((k - 0.79f) / (DoomSuitUp.SLAM - 0.79f), 0f, 1f);
		slam *= slam;
		float x = Mth.lerp(rise, -4f, 0f), y = Mth.lerp(rise, 8f, -4f), z = Mth.lerp(slam, Mth.lerp(rise, -9f, -8f), -4.6f);
		pose.pushPose();
		pose.translate(parent.head.x / 16f, parent.head.y / 16f, parent.head.z / 16f);
		pose.mulPose(new org.joml.Quaternionf().rotationZYX(parent.head.zRot * rise, parent.head.yRot * rise, parent.head.xRot * rise));
		pose.translate(x / 16f, (y + (1f - slam) * 0.4f * Mth.sin(age * 0.15f)) / 16f, z / 16f);
		pose.mulPose(Axis.YP.rotationDegrees(180f * (1f - rise)));
		pose.scale(1.03f, 1.03f, 1.03f);
		maskPart.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(skin(look, false))), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
		pose.popPose();
	}

	private static float smooth(float t) {
		t = Mth.clamp(t, 0f, 1f);
		return t * t * (3f - 2f * t);
	}

	// ---------------------------------------------------------------- the hood and the mantle

	/** The hood on the head ({@code up}) or lying down his back, and the mantle over the shoulders: the cape's own cloth. */
	private static void hood(PoseStack pose, MultiBufferSource buffers, int light, HumanoidModel<?> parent, int look, boolean up, int colour) {
		if (hoodUp == null) {
			buildHood();
		}
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(cape(look)));
		pose.pushPose();
		parent.body.translateAndRotate(pose);
		emit(vc, pose.last(), light, mantle, colour);
		if (!up) {
			emit(vc, pose.last(), light, hoodDown, colour);
		}
		pose.popPose();
		if (up) {
			pose.pushPose();
			parent.head.translateAndRotate(pose);
			emit(vc, pose.last(), light, hoodUp, colour);
			pose.popPose();
		}
	}

	private static void emit(VertexConsumer vc, PoseStack.Pose p, int light, List<float[]> quads, int colour) {
		int a = colour >>> 24;
		for (float[] q : quads) {
			int c = Math.round(255 * q[17]);
			for (int i = 0; i < 4; i++) {
				vc.addVertex(p, q[i * 3], q[i * 3 + 1], q[i * 3 + 2]).setColor(c, c, c, a).setUv(q[12], q[13]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
						.setNormal(p, q[14], q[15], q[16]);
			}
		}
	}

	private static void buildHood() {
		mantle = new ArrayList<>();
		cloth(mantle, -5.6f, 22.6f, -2.9f, 5.6f, 24.5f, -2.35f, 1f);
		cloth(mantle, -5.4f, 23.98f, -2.6f, -2.8f, 24.6f, 2.9f, 1f);
		cloth(mantle, 2.8f, 23.98f, -2.6f, 5.4f, 24.6f, 2.9f, 1f);
		// the drape behind the neck: from the shoulder blades out to the hood's hem, so the hood never stands off his back
		int before = mantle.size();
		cloth(mantle, -4.9f, 21f, -3.4f, 4.9f, 25f, -2.3f, 1f);
		for (float[] q : mantle.subList(before, mantle.size())) {
			for (int n = 0; n < 4; n++) {
				float up = Mth.clamp((3f / 16f - q[n * 3 + 1]) / 0.25f, 0f, 1f); // 0 at y 21, 1 at y 25
				if (q[n * 3 + 2] > 0.16f) {
					q[n * 3 + 2] += up * up * 0.9f / 16f;
				}
				q[n * 3] *= 1f - 0.04f * up;
			}
		}
		hoodDown = new ArrayList<>();
		cloth(hoodDown, -4.4f, 23.6f, -6f, 4.4f, 26.4f, -2.8f, 1f);
		cloth(mantle, -5.5f, 23.4f, -3.2f, -3f, 24.8f, 3.2f, 0.95f); // the cowl over the shoulders that the hood stands in
		cloth(mantle, 3f, 23.4f, -3.2f, 5.5f, 24.8f, 3.2f, 0.95f);
		hoodUp = shell();
	}

	/** {z, half width, top, hem} of the hood's arches, back to front (px, sheet space). */
	private static final float[][] ARCHES = { { -6.1f, 2.6f, 30.4f, 25.2f }, { -5.7f, 3.8f, 31.6f, 24.4f }, { -5f, 4.6f, 32.5f, 23.9f }, { -3.6f, 5f, 33.1f, 23.8f },
			{ -1.5f, 5.15f, 33.4f, 23.8f }, { 1f, 5.2f, 33.5f, 23.9f }, { 3f, 5.15f, 33.4f, 24.1f }, { 4.9f, 5f, 33.2f, 24.5f } };
	private static final int ARCH_POINTS = 27;

	/** The hood: one cloth shell over the arches, closed at the back, its rim turned in round the face. */
	private static List<float[]> shell() {
		List<float[]> out = new ArrayList<>();
		List<Vector3f[]> rows = new ArrayList<>();
		for (int i = 0; i + 1 < ARCHES.length; i++) {
			int cuts = Math.max(1, Math.round(ARCHES[i + 1][0] - ARCHES[i][0]));
			for (int c = 0; c < cuts; c++) {
				float t = c / (float) cuts;
				float[] q = new float[4];
				for (int n = 0; n < 4; n++) {
					q[n] = Mth.lerp(t, ARCHES[i][n], ARCHES[i + 1][n]);
				}
				rows.add(arch(q, 0f));
			}
		}
		float[] rim = ARCHES[ARCHES.length - 1];
		rows.add(arch(rim, 0f));
		for (int r = 0; r + 1 < rows.size(); r++) {
			strip(out, rows.get(r), rows.get(r + 1), r, 1f);
		}
		strip(out, arch(rim, 0f), arch(rim, 0.75f), 3, 0.8f);
		strip(out, arch(rim, 0.75f), arch(new float[] { 2.4f, rim[1], rim[2], rim[3] }, 0.55f), 6, 0.5f);
		Vector3f[] back = rows.get(0);
		for (int k = 0; k < ARCH_POINTS / 2; k++) { // the back's cap, side to side
			quad(out, back[k], back[k + 1], back[ARCH_POINTS - 2 - k], back[ARCH_POINTS - 1 - k], k, 1, 1f);
		}
		return out;
	}

	/** One arch from hem over the head to hem; {@code in}: pulled in by this much (the lining). */
	private static Vector3f[] arch(float[] a, float in) {
		float w = a[1] - in, h = a[2] - in, hem = a[3], round = Math.min(2.5f, w - 0.3f);
		Vector3f[] p = new Vector3f[ARCH_POINTS];
		for (int k = 0; k <= ARCH_POINTS / 2; k++) { // 0..13: 7 up the side, 4 round the corner, 2 to the middle
			float x, y;
			if (k <= 7) {
				x = w * (0.94f + 0.06f * Mth.sin(k / 7f * Mth.HALF_PI));
				y = Mth.lerp(k / 7f, hem, h - round);
			} else if (k <= 11) {
				float c = (k - 7) / 4f * Mth.HALF_PI;
				x = w - round + round * Mth.cos(c);
				y = h - round + round * Mth.sin(c);
			} else {
				x = (w - round) * (13 - k) / 2f;
				y = h + 0.12f * (k - 11);
			}
			float up = Mth.clamp((y - hem) / (h - hem), 0f, 1f), low = (1f - up) * (1f - up);
			float z = a[0] + (a[0] > 0f ? (0.45f * up * up - 0.7f * low) * a[0] / 4.9f : 0.9f * low * -a[0] / 6f);
			p[k] = new Vector3f(-x, y, z);
			p[ARCH_POINTS - 1 - k] = new Vector3f(x, y, z);
		}
		return p;
	}

	private static void strip(List<float[]> out, Vector3f[] a, Vector3f[] b, int row, float shade) {
		for (int k = 0; k + 1 < ARCH_POINTS; k++) {
			quad(out, a[k], a[k + 1], b[k + 1], b[k], row, Math.min(k, ARCH_POINTS - 2 - k), shade);
		}
	}

	/** One texel of cloth: {@code i} picks the fold, {@code j} the height on the cape's sheet. */
	private static void quad(List<float[]> out, Vector3f a, Vector3f b, Vector3f c, Vector3f d, int i, int j, float shade) {
		Vector3f[] q = { new Vector3f(a), new Vector3f(b), new Vector3f(c), new Vector3f(d) };
		Vector3f mid = new Vector3f(a).add(b).add(c).add(d).mul(0.25f);
		Vector3f away = new Vector3f(mid.x, -(mid.y - 28f), -mid.z);
		float[] r = new float[18];
		for (int n = 0; n < 4; n++) {
			q[n].set(q[n].x / 16f, (24f - q[n].y) / 16f, -q[n].z / 16f);
			r[n * 3] = q[n].x;
			r[n * 3 + 1] = q[n].y;
			r[n * 3 + 2] = q[n].z;
		}
		Vector3f normal = new Vector3f(q[2]).sub(q[0]).cross(new Vector3f(q[1]).sub(q[3]));
		normal = normal.lengthSquared() < 1.0e-12f ? new Vector3f(0, -1, 0) : normal.normalize();
		if (normal.dot(away) < 0f) {
			normal.negate();
		}
		r[12] = ((int) ((0.02f + 0.46f * ((i * 3 + 2) % 11) / 11f) * 64) + 0.5f) / 64f;
		r[13] = ((int) ((0.1f + 0.4f * (13 - j) / 13f) * 48) + 0.5f) / 48f;
		r[14] = normal.x;
		r[15] = normal.y;
		r[16] = normal.z;
		r[17] = Mth.clamp(0.95f * shade * (1f + 0.07f * Mth.sin(i * 2.1f)), 0f, 1f);
		out.add(r);
	}

	/** One slab of cloth in sheet space (px: y up from the feet with the neck at 24, his back toward -z), a quad per texel, coloured from the cape. */
	private static void cloth(List<float[]> out, float x0, float y0, float z0, float x1, float y1, float z1, float shade) {
		face(out, 1, shade, v(x0, y1, z1), v(x1, y1, z1), v(x1, y0, z1), v(x0, y0, z1));
		face(out, 4, shade, v(x1, y1, z0), v(x0, y1, z0), v(x0, y0, z0), v(x1, y0, z0));
		face(out, 7, shade, v(x0, y1, z0), v(x0, y1, z1), v(x0, y0, z1), v(x0, y0, z0));
		face(out, 2, shade, v(x1, y1, z1), v(x1, y1, z0), v(x1, y0, z0), v(x1, y0, z1));
		face(out, 9, shade, v(x0, y1, z0), v(x1, y1, z0), v(x1, y1, z1), v(x0, y1, z1));
		face(out, 5, shade * 0.7f, v(x0, y0, z1), v(x1, y0, z1), v(x1, y0, z0), v(x0, y0, z0));
	}

	private static Vector3f v(float x, float y, float z) {
		return new Vector3f(x, y, z);
	}

	private static void face(List<float[]> out, int m, float shade, Vector3f a, Vector3f b, Vector3f c, Vector3f d) {
		int nu = Math.max(1, Math.round(a.distance(b))), nv = Math.max(1, Math.round(a.distance(d)));
		for (int i = 0; i < nu; i++) {
			for (int j = 0; j < nv; j++) {
				Vector3f[] q = { at(a, b, d, i, j, nu, nv), at(a, b, d, i + 1, j, nu, nv), at(a, b, d, i + 1, j + 1, nu, nv), at(a, b, d, i, j + 1, nu, nv) };
				float[] r = new float[18];
				for (int n = 0; n < 4; n++) {
					q[n].set(q[n].x / 16f, (24f - q[n].y) / 16f, -q[n].z / 16f);
					r[n * 3] = q[n].x;
					r[n * 3 + 1] = q[n].y;
					r[n * 3 + 2] = q[n].z;
				}
				Vector3f normal = new Vector3f(q[2]).sub(q[0]).cross(new Vector3f(q[1]).sub(q[3]));
				normal = normal.lengthSquared() < 1.0e-12f ? new Vector3f(0, -1, 0) : normal.normalize();
				// the middle of a texel of the cape's outside (its left half)
				r[12] = ((int) ((0.02f + 0.46f * ((i + m) % 11) / 11f) * 64) + 0.5f) / 64f;
				r[13] = ((int) ((0.08f + 0.45f * j / nv) * 48) + 0.5f) / 48f;
				r[14] = normal.x;
				r[15] = normal.y;
				r[16] = normal.z;
				r[17] = Mth.clamp(0.9f * shade * (1f + 0.06f * Mth.sin(i * 2.1f + m)), 0f, 1f);
				out.add(r);
			}
		}
	}

	private static Vector3f at(Vector3f a, Vector3f b, Vector3f d, int i, int j, int nu, int nv) {
		return new Vector3f(b).sub(a).mul((float) i / nu).add(new Vector3f(d).sub(a).mul((float) j / nv)).add(a);
	}

	// ---------------------------------------------------------------- the order it comes on in

	/** When skin texel (u, v) is there, as a fraction of the suit-up (2 = no body part has it). */
	static float order(int u, int v) {
		if (u < 0 || v < 0 || u >= 64 || v >= 64) {
			return 2f;
		}
		if (v < 16) { // head and hat: the hood's half first, the face is the mask
			int hu = u % 32;
			boolean face = v >= 8 && hu >= 8 && hu < 16;
			return face ? DoomSuitUp.SLAM : HOOD_UP;
		}
		int row = v % 16;
		float down = row < 4 ? (isBottomCap(u, v) ? 11 : 0) : row - 4; // px from the top of its part
		boolean lower = v >= 48;
		boolean arm = lower ? u >= 32 : u >= 40 && u < 56, body = !lower && u >= 16 && u < 40;
		if (!lower && u >= 56) {
			return 2f;
		}
		if (arm) {
			return DoomSuitUp.PLATES + (DoomSuitUp.CAPE - DoomSuitUp.PLATES) * (float) Math.floor(down / 3f) / 4f + 0.002f;
		}
		float height = body ? 24 - down : 12 - down;
		return DoomSuitUp.FIRE + (DoomSuitUp.PLATES - DoomSuitUp.FIRE) * height / 24f;
	}

	/** On the four rows of caps: the top of a part comes first, its bottom after it. */
	private static boolean isBottomCap(int u, int v) {
		if (v >= 48) {
			return u % 16 >= 8 || u >= 32 && u % 16 == 7;
		}
		return u < 16 ? u >= 8 : u < 40 ? u >= 28 : u >= 47;
	}

	private static ResourceLocation frame(int look, boolean slimArms, float k) {
		int step = Mth.clamp((int) Math.floor(k * STEPS), 0, STEPS);
		String key = SKINS[look & 3] + (slimArms ? "_slim_" : "_") + step;
		return FRAMES.computeIfAbsent(key, n -> build(skin(look, slimArms), "projecthero_doom_armour_" + n, step / (float) STEPS));
	}

	/** The skin as far as it has come, its newest texels still green-hot. */
	private static ResourceLocation build(ResourceLocation skin, String name, float line) {
		Minecraft mc = Minecraft.getInstance();
		var res = mc.getResourceManager().getResource(skin);
		if (res.isEmpty()) {
			return skin;
		}
		try (InputStream in = res.get().open(); NativeImage src = NativeImage.read(in)) {
			NativeImage img = new NativeImage(64, 64, true);
			for (int y = 0; y < 64; y++) {
				for (int x = 0; x < 64; x++) {
					float o = order(x, y);
					int px = src.getPixelRGBA(x, y);
					if (o > line) {
						px = 0;
					} else if (o < DoomSuitUp.SLAM && line - o < 0.05f && (px >>> 24) > 0) { // the mask is cold iron already
						float t = 1f - (line - o) / 0.05f; // abgr
						px = px & 0xFF000000 | (int) Mth.lerp(t, px >> 16 & 255, 120) << 16 | (int) Mth.lerp(t, px >> 8 & 255, 255) << 8 | (int) Mth.lerp(t, px & 255, 110);
					}
					img.setPixelRGBA(x, y, px);
				}
			}
			return mc.getTextureManager().register(name, new DynamicTexture(img));
		} catch (Exception e) {
			ProjectHeroMod.LOGGER.warn("[doom_armour] could not read {}", skin, e);
			return skin;
		}
	}
}
