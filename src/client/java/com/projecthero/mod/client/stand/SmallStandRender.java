package com.projecthero.mod.client.stand;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.stand.StandConfig;
import com.projecthero.mod.stand.StandType;
import com.projecthero.mod.stand.data.StandState;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2: the two Stands that are not punchers -- drawn (Stand users only, like every Stand) as small figures on the player model:
 * <ul>
 *   <li><b>Tusk</b>: a little figure floating at Johnny's shoulder (over his back while he crawls), turning slowly, its finger out
 *       when it fires; it grows with each Act (Act 1 tiny, Act 4 nearly a person, standing behind-right of the horse rider).</li>
 *   <li><b>Mandom</b>: a tiny figure riding Ringo's right wrist (his watch), spinning while it turns the world back.</li>
 * </ul>
 * Not entities: each frame placed from the user's interpolated position and the synced state, like {@code StandRender}.
 */
public final class SmallStandRender {
	private static PlayerModel<Player> model;
	private static final ResourceLocation[] TUSK = { ProjectHeroMod.id("textures/entity/stand/tusk_act1.png"),
			ProjectHeroMod.id("textures/entity/stand/tusk_act2.png"), ProjectHeroMod.id("textures/entity/stand/tusk_act3.png"),
			ProjectHeroMod.id("textures/entity/stand/tusk_act4.png") };
	private static final float[] TUSK_SCALE = { 0.32f, 0.42f, 0.52f, 0.85f };
	private static final float MANDOM_SCALE = 0.22f;

	private SmallStandRender() {
	}

	static void render(PoseStack pose, MultiBufferSource buffers, Player p, StandState s, StandType type, float partial, Vec3 cam) {
		Minecraft mc = Minecraft.getInstance();
		if (model == null) {
			model = new PlayerModel<>(mc.getEntityModels().bakeLayer(ModelLayers.PLAYER), false);
		}
		float age = p.level().getGameTime() - s.animStart + partial;
		float appear = 1f;
		if (s.animId == StandState.ANIM_SUMMON && age >= 0f && age < StandConfig.SUMMON_ANIM_TICKS) {
			appear = Mth.clamp(age / StandConfig.SUMMON_ANIM_TICKS, 0.05f, 1f);
		} else if (!s.summoned) {
			if (s.animId != StandState.ANIM_DISMISS || age < 0f || age >= StandConfig.SUMMON_ANIM_TICKS) {
				return;
			}
			appear = 1f - Mth.clamp(age / StandConfig.SUMMON_ANIM_TICKS, 0f, 0.95f);
		}
		boolean firstPerson = p == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
		float t = p.level().getGameTime() + partial;
		Vec3 at = p.getPosition(partial);
		float bodyYaw = Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot);
		float headYaw = p.getViewYRot(partial);
		Vec3 fwd = dir(bodyYaw);
		Vec3 right = new Vec3(-fwd.z, 0, fwd.x);
		boolean firing = s.animId == StandState.ANIM_FLICK && age >= 0f && age < 8f;

		Vec3 pos;
		float scale;
		float yaw;
		ResourceLocation tex;
		if (type == StandType.TUSK) {
			int act = Mth.clamp(s.tuskAct, 1, 4);
			scale = TUSK_SCALE[act - 1];
			tex = TUSK[act - 1];
			boolean crawling = p.getPose() == Pose.SWIMMING && !p.isInWater();
			if (act == 4) {
				pos = at.add(right.scale(0.9)).subtract(fwd.scale(0.6)).add(0, p.isPassenger() ? 1.0 : 0.1, 0);
			} else {
				double up = crawling ? 0.75 : p.isPassenger() ? 1.9 : 1.55;
				pos = at.add(right.scale(crawling ? 0.15 : 0.45)).add(0, up + Mth.sin(t * 0.12f) * 0.05, 0).subtract(fwd.scale(crawling ? 0.2 : 0.05));
			}
			if (firstPerson && act < 4) {
				// in first person it hangs off to the side, in view, a little ahead
				pos = at.add(0, p.getEyeHeight() - 0.35, 0).add(dir(headYaw).scale(0.8)).add(new Vec3(-dir(headYaw).z, 0, dir(headYaw).x).scale(0.5));
			}
			yaw = firing ? headYaw : headYaw + Mth.sin(t * 0.05f) * 25f;
		} else {
			scale = MANDOM_SCALE;
			tex = type.texture();
			boolean crawling = p.getPose() == Pose.SWIMMING;
			pos = at.add(right.scale(0.42)).add(0, crawling ? 0.35 : p.isCrouching() ? 0.6 : 0.72, 0).add(fwd.scale(0.08));
			if (firstPerson) {
				pos = at.add(0, p.getEyeHeight() - 0.55, 0).add(dir(headYaw).scale(0.75)).add(new Vec3(-dir(headYaw).z, 0, dir(headYaw).x).scale(0.35));
			}
			boolean rewinding = s.animId == StandState.ANIM_THE_WORLD && age >= 0f && age < 20f;
			yaw = rewinding ? bodyYaw - age * 36f : bodyYaw;
		}
		scale *= appear;
		if (scale < 0.01f) {
			return;
		}

		model.young = false;
		model.crouching = false;
		model.riding = false;
		model.setAllVisible(true);
		model.head.resetPose();
		model.body.resetPose();
		model.rightArm.resetPose();
		model.leftArm.resetPose();
		model.rightLeg.resetPose();
		model.leftLeg.resetPose();
		model.hat.resetPose();
		model.jacket.resetPose();
		model.rightSleeve.resetPose();
		model.leftSleeve.resetPose();
		model.rightPants.resetPose();
		model.leftPants.resetPose();
		// floating: legs trail, arms a little out; the finger points when it fires
		float sway = Mth.sin(t * 0.15f);
		model.rightLeg.xRot = 0.35f + sway * 0.08f;
		model.leftLeg.xRot = 0.2f - sway * 0.08f;
		model.rightArm.zRot = 0.25f;
		model.leftArm.zRot = -0.25f;
		if (firing) {
			model.rightArm.xRot = -Mth.HALF_PI;
			model.rightArm.zRot = 0f;
		}
		model.rightSleeve.copyFrom(model.rightArm);
		model.leftSleeve.copyFrom(model.leftArm);
		model.rightPants.copyFrom(model.rightLeg);
		model.leftPants.copyFrom(model.leftLeg);

		int packed = LevelRenderer.getLightColor(p.level(), BlockPos.containing(pos.add(0, 0.3, 0)));
		int light = LightTexture.pack(Math.max(LightTexture.block(packed), 8), LightTexture.sky(packed));
		pose.pushPose();
		pose.translate(pos.x - cam.x, pos.y - cam.y, pos.z - cam.z);
		pose.mulPose(Axis.YP.rotationDegrees(180f - yaw));
		pose.scale(-scale * 0.9375f, -scale * 0.9375f, scale * 0.9375f);
		pose.translate(0f, -1.501f, 0f);
		model.renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(tex)), light, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
		pose.popPose();
	}

	private static Vec3 dir(float yawDeg) {
		float r = yawDeg * Mth.DEG_TO_RAD;
		return new Vec3(-Mth.sin(r), 0, Mth.cos(r));
	}
}
