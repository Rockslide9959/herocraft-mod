package com.projecthero.mod.client.incursion;

import org.joml.Matrix3f;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.client.render.CapeCloth;
import com.projecthero.mod.client.render.CapeFabrics;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;

/** v0.18.11: somebody who only exists in a scene: a player model with a skin, a cloth cape and a pose for every moment. */
final class SceneFigure {
	private final PlayerModel<LivingEntity> model;
	private final ResourceLocation skin, cape;
	private final float scale;
	private final CapeCloth cloth = new CapeCloth();
	/** Never in the world: the cape needs somebody to hang on. */
	private final ArmorStand body;
	private Vec3 now;
	private final PoseStack place = new PoseStack();
	private Vec3 origin = Vec3.ZERO;
	/** Somebody on one knee: the lower legs own directions, and how far they are bent that way. */
	private float[] shinR, shinL;
	private float bent, lean, lift;
	private ModelPart halves, arms;
	private float[] foreR, foreL;
	private Vec3 seat;

	SceneFigure(ClientLevel level, ResourceLocation skin, ResourceLocation cape, boolean slim, float scale, Vec3 at) {
		model = new PlayerModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(slim ? ModelLayers.PLAYER_SLIM : ModelLayers.PLAYER), slim);
		model.young = false;
		this.skin = skin;
		this.cape = cape;
		this.scale = scale;
		body = new ArmorStand(EntityType.ARMOR_STAND, level);
		body.setPos(at);
		body.setOldPosAndRot();
	}

	/** Every tick: where they stand now. */
	void tick(Vec3 at, float yaw) {
		body.setOldPosAndRot();
		body.yBodyRotO = body.yBodyRot;
		body.setPos(at);
		body.yBodyRot = yaw;
		body.setYRot(yaw);
		body.tickCount++;
	}

	void shins(float[] right, float[] left, float k) {
		shinR = right;
		shinL = left;
		bent = right == null ? 0 : k;
	}

	/** The forearms' own directions (null = straight arms). */
	void elbows(float[] right, float[] left) {
		foreR = right;
		foreL = left;
	}

	/** Seated on a throne whose back begins at {@code o} (null = not): the cape lies over the seat and falls between the knees. */
	void seat(Vec3 o) {
		seat = o;
	}

	/** The arms in two halves each. */
	private static ModelPart arms() {
		MeshDefinition mesh = new MeshDefinition();
		int[][] uv = { { 40, 16, 40, 32 }, { 40, 22, 40, 38 }, { 32, 48, 48, 48 }, { 32, 54, 48, 54 } };
		for (int i = 0; i < 4; i++) {
			float x = i > 1 ? -1 : i == 0 ? -3 : -2, y = i % 2 == 0 ? -2 : 0;
			if (i == 3) {
				x = -2;
			}
			mesh.getRoot().addOrReplaceChild("a" + i, CubeListBuilder.create().texOffs(uv[i][0], uv[i][1]).addBox(x, y, -2, 4, 6, 4).texOffs(uv[i][2], uv[i][3]).addBox(x, y, -2, 4, 6, 4, new CubeDeformation(.25f)), PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 64, 64).bakeRoot();
	}

	/** Places the four halves of the arms as the posed model has its arms. */
	private void bend(ScenePose p) {
		if (arms == null) {
			arms = arms();
		}
		Matrix3f t = new Matrix3f().rotationZYX(p.side(), p.twist(), p.bend());
		for (int s = 0; s < 2; s++) {
			ModelPart whole = s == 0 ? model.rightArm : model.leftArm, up = arms.getChild("a" + s * 2), down = arms.getChild("a" + (s * 2 + 1));
			Matrix3f a = new Matrix3f(t).mul(ScenePose.limb(s == 0 ? p.ra() : p.la())), b = new Matrix3f(t).mul(ScenePose.limb(s == 0 ? foreR : foreL));
			Vector3f elbow = a.transform(new Vector3f(s == 0 ? -1 : 1, 4, 0)).add(whole.x, whole.y, whole.z);
			up.setPos(whole.x, whole.y, whole.z);
			ScenePose.turn(up, a);
			down.setPos(elbow.x, elbow.y, elbow.z);
			ScenePose.turn(down, b);
		}
	}

	private static float line(float[][] k, float v, int c) {
		int i = 1;
		while (i < k.length - 1 && v > k[i][0]) {
			i++;
		}
		return net.minecraft.util.Mth.lerp(Hex.clamp((v - k[i - 1][0]) / (k[i][0] - k[i - 1][0])), k[i - 1][c], k[i][c]);
	}

	/** One point of the seated cape: {@code s} -.5 to .5 across, {@code v} 0 at the shoulders to 1. */
	private Vec3 cloth(float s, float v, float secs) {
		float a = Math.abs(s) * 2, half = net.minecraft.util.Mth.lerp(Hex.smooth(.5f, .78f, v), .42f, .27f), x = s * 2 * half, f = .42f;
		Vec3 sh = point(model.body, -s * 15.2f * .5f, -.1f + a * a * a * .6f, 2.85f).subtract(seat);
		float fd = net.minecraft.util.Mth.sin(s * 23 + 1) * .5f + net.minecraft.util.Mth.sin(s * 11 + v * 3) * .5f, fr = Hex.smooth(.66f, .8f, v);
		x = Math.signum(sh.x) == Math.signum(x) || x == 0 ? x : -x;
		float[][] k = { { 0, (float) sh.x, (float) sh.y, (float) sh.z }, { .24f, (float) sh.x + (x * 1.3f - (float) sh.x) * .6f, (float) sh.y + (f + .3f - (float) sh.y) * .5f, .035f }, { .44f, x * 1.3f, f + .29f, .05f }, { .66f, x * 1.08f, f + .285f, .58f },
				{ .71f, x, f + .23f, .615f }, { .95f, x * 1.05f, f + .04f, .63f + .02f * fd }, { 1, x * 1.15f, f + .02f, .69f + .03f * fd } };
		return seat.add(line(k, v, 1), line(k, v, 2), line(k, v, 3) + fr * (.035f * fd + .012f * net.minecraft.util.Mth.sin(secs * 1.3f + s * 5)));
	}

	private void seated(PoseStack stack, VertexConsumer c, int light, int rgb, float secs) {
		int cols = 10, rows = 28;
		var q = stack.last();
		for (int i = 0; i < cols; i++) {
			for (int j = 0; j < rows; j++) {
				float s0 = i / (float) cols - .5f, s1 = (i + 1) / (float) cols - .5f, v0 = j / (float) rows, v1 = (j + 1) / (float) rows;
				Vec3[] p = { cloth(s0, v0, secs), cloth(s0, v1, secs), cloth(s1, v1, secs), cloth(s1, v0, secs) };
				Vec3 n = p[1].subtract(p[0]).cross(p[3].subtract(p[0])).normalize();
				n = n.y < 0 ? n.scale(-1) : n;
				float[] u = { s0 + .5f, s0 + .5f, s1 + .5f, s1 + .5f }, v = { v0, v1, v1, v0 };
				for (int k = 0; k < 4; k++) {
					Vec3 at = p[k].subtract(origin);
					c.addVertex(q, (float) at.x, (float) at.y, (float) at.z).setColor(rgb).setUv(u[k] * .5f, v[k]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(q, (float) n.x, (float) n.y, (float) n.z);
				}
			}
		}
	}

	/** The whole figure tipped forwards (radians). */
	void lean(float forwards) {
		lean = forwards;
	}

	/** The leg in two halves, each with its half of the skin. */
	private static ModelPart halves() {
		MeshDefinition mesh = new MeshDefinition();
		int[][] uv = { { 0, 16, 0, 32 }, { 0, 22, 0, 38 }, { 16, 48, 0, 48 }, { 16, 54, 0, 54 } };
		for (int i = 0; i < 4; i++) {
			mesh.getRoot().addOrReplaceChild("h" + i, CubeListBuilder.create().texOffs(uv[i][0], uv[i][1]).addBox(-2, 0, -2, 4, 6, 4).texOffs(uv[i][2], uv[i][3]).addBox(-2, 0, -2, 4, 6, 4, new CubeDeformation(.25f)), PartPose.ZERO);
		}
		return LayerDefinition.create(mesh, 64, 64).bakeRoot();
	}

	/** Places the four halves; returns how far the figure must come down. */
	private float kneel(ScenePose p) {
		if (halves == null) {
			halves = halves();
		}
		float low = -99;
		for (int s = 0; s < 2; s++) {
			float[] thigh = s == 0 ? p.rl() : p.ll();
			Matrix3f a = ScenePose.limb(thigh), b = ScenePose.limb(Hex.mix(thigh, s == 0 ? shinR : shinL, bent));
			Vector3f knee = a.transform(new Vector3f(0, 6, 0)).add(s == 0 ? -1.9f : 1.9f, 12, 0);
			ModelPart up = halves.getChild("h" + s * 2), down = halves.getChild("h" + (s * 2 + 1));
			up.setPos(s == 0 ? -1.9f : 1.9f, 12, 0);
			ScenePose.turn(up, a);
			down.setPos(knee.x, knee.y, knee.z);
			ScenePose.turn(down, b);
			for (int i = 0; i < 4; i++) {
				low = Math.max(low, knee.y + b.transform(new Vector3f(i % 2 == 0 ? -2 : 2, 6, i < 2 ? -2 : 2)).y);
				low = Math.max(low, knee.y + b.transform(new Vector3f(i % 2 == 0 ? -2 : 2, 0, i < 2 ? -2 : 2)).y);
			}
		}
		return (24 - low) / 16;
	}

	/** {@code dark} 0..1 = only a shape; {@code billow} 0..1 = how much the wind has the cape. */
	void render(PoseStack stack, MultiBufferSource buffers, Vec3 cam, Vec3 at, float yaw, ScenePose pose, float dark, float billow, int bright, float partial) {
		now = at;
		boolean kneels = bent > .01f;
		pose.apply(model, kneels);
		lift = kneels ? kneel(pose) : 0;
		model.rightLeg.visible = model.leftLeg.visible = model.rightPants.visible = model.leftPants.visible = !kneels;
		boolean elbows = foreR != null;
		if (elbows) {
			bend(pose);
		}
		model.rightArm.visible = model.leftArm.visible = model.rightSleeve.visible = model.leftSleeve.visible = !elbows;
		int c = Math.round(255 * (1 - dark)), rgb = 0xFF000000 | c << 16 | c << 8 | c;
		BlockPos p = BlockPos.containing(at.add(0, 1.2, 0));
		int l = LevelRenderer.getLightColor(body.level(), p), light = LightTexture.pack(Math.max(LightTexture.block(l), bright), LightTexture.sky(l));
		VertexConsumer body = buffers.getBuffer(RenderType.entityCutoutNoCull(skin));
		stack.pushPose();
		stack.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
		turn(stack, yaw);
		if (kneels) {
			halves.render(stack, body, light, OverlayTexture.NO_OVERLAY, rgb);
		}
		if (elbows) {
			arms.render(stack, body, light, OverlayTexture.NO_OVERLAY, rgb);
		}
		model.renderToBuffer(stack, body, light, OverlayTexture.NO_OVERLAY, rgb);
		place.setIdentity();
		turn(place, yaw);
		origin = at;
		if (cape == null) {
			stack.popPose();
			return;
		}
		if (seat != null) {
			stack.popPose();
			stack.pushPose();
			stack.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
			seated(stack, buffers.getBuffer(RenderType.entityCutoutNoCull(cape)), light, rgb, (this.body.tickCount + partial) / 20);
			stack.popPose();
			return;
		}
		cloth.look.reset().billow = billow;
		cloth.look.colour = rgb;
		cloth.render(this.body, model, stack, buffers.getBuffer(RenderType.entityCutoutNoCull(cape)), light, partial, CapeFabrics.DOCTOR_DOOM);
		stack.popPose();
		place.setIdentity();
		turn(place, yaw);
		origin = at;
	}

	private void turn(PoseStack s, float yaw) {
		s.mulPose(Axis.YP.rotationDegrees(180 - yaw));
		s.mulPose(Axis.XP.rotation(-lean));
		s.scale(scale * 0.9375f, scale * 0.9375f, scale * 0.9375f);
		s.scale(-1, -1, 1);
		s.translate(0, -1.501f + lift, 0);
	}

	/** Where a point of a body part (sixteenths) is in the world, as last drawn. */
	private Vec3 point(ModelPart part, float x, float y, float z) {
		place.pushPose();
		part.translateAndRotate(place);
		Vector3f v = place.last().pose().transformPosition(new Vector3f(x / 16, y / 16, z / 16));
		place.popPose();
		return origin.add(v.x, v.y, v.z);
	}

	Vec3 rightHand() {
		return foreR != null ? point(arms.getChild("a1"), 0, 6, 0) : point(model.rightArm, -1, 10, 0);
	}

	Vec3 leftHand() {
		return foreL != null ? point(arms.getChild("a3"), 0, 6, 0) : point(model.leftArm, 1, 10, 0);
	}

	/** {@code k} = how much his eyes burn, 0..1. */
	void eyes(Hex h, float k, Hex.Ink ink) {
		if (k <= 0 || now == null) {
			return;
		}
		for (int s = -1; s <= 1; s += 2) {
			float x = s * 1.5f, z = -4.66f;
			h.light(point(model.head, x - .5f, -4, z), point(model.head, x + .5f, -4, z), point(model.head, x + .5f, -3, z), point(model.head, x - .5f, -3, z), ink.hot(), 1.3f, k, k, k, k);
			Vec3 q = point(model.head, x, -3.5f, -4.9f);
			h.glow(q, .1f * scale, ink.hot(), 1, .8f * k);
			h.glow(q, .3f * scale, ink.mid(), .5f, .5f * k);
		}
	}
}
