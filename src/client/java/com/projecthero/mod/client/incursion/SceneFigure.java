package com.projecthero.mod.client.incursion;

import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.client.render.CapeCloth;
import com.projecthero.mod.client.render.CapeFabrics;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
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

	/** {@code dark} 0..1 = only a shape; {@code billow} 0..1 = how much the wind has the cape. */
	void render(PoseStack stack, MultiBufferSource buffers, Vec3 cam, Vec3 at, float yaw, ScenePose pose, float dark, float billow, int bright, float partial) {
		now = at;
		pose.apply(model, false);
		int c = Math.round(255 * (1 - dark)), rgb = 0xFF000000 | c << 16 | c << 8 | c;
		BlockPos p = BlockPos.containing(at.add(0, 1.2, 0));
		int l = LevelRenderer.getLightColor(body.level(), p), light = LightTexture.pack(Math.max(LightTexture.block(l), bright), LightTexture.sky(l));
		stack.pushPose();
		stack.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
		turn(stack, yaw);
		model.renderToBuffer(stack, buffers.getBuffer(RenderType.entityCutoutNoCull(skin)), light, OverlayTexture.NO_OVERLAY, rgb);
		cloth.look.reset().billow = billow;
		cloth.look.colour = rgb;
		cloth.render(body, model, stack, buffers.getBuffer(RenderType.entityCutoutNoCull(cape)), light, partial, CapeFabrics.DOCTOR_DOOM);
		stack.popPose();
		place.setIdentity();
		turn(place, yaw);
		origin = at;
	}

	private void turn(PoseStack s, float yaw) {
		s.mulPose(Axis.YP.rotationDegrees(180 - yaw));
		s.scale(scale * 0.9375f, scale * 0.9375f, scale * 0.9375f);
		s.scale(-1, -1, 1);
		s.translate(0, -1.501f, 0);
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
