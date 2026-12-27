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
	private ModelPart halves;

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
		model.renderToBuffer(stack, body, light, OverlayTexture.NO_OVERLAY, rgb);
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
		return point(model.rightArm, -1, 10, 0);
	}

	Vec3 leftHand() {
		return point(model.leftArm, 1, 10, 0);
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
