package com.projecthero.mod.client.ironman;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.client.mixin.WolfModelAccessor;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.PetPlates;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.WolfModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "make it so that you can give your dog and armour aswell please"): a suit sent to a dog, drawn as plates on the vanilla
 * wolf's own bones -- so it walks, sits, begs, shakes and wags with it. The table is {@link WolfArmorPlates}; while the suit goes on or off
 * each part flies between the standing suit and its place on {@link PetPlates}' clock. Ears, nose and most of the tail stay the dog's.
 */
public class WolfArmorLayer extends RenderLayer<Wolf, WolfModel<Wolf>> {
	/** Where the emitters sit on the mane (its own space, pixels). */
	private static final float[][] EMITTERS = { { -2.7f, 0.4f, 5.5f }, { 4.7f, 0.4f, 5.5f } };
	private static final float FOLD_DOWN = 1.15f;
	private static final Map<String, ResourceLocation[]> TEXTURES = new HashMap<>();
	private static final Map<String, List<WolfArmorPlates.Plate>> BY_PART = new HashMap<>();

	static {
		for (WolfArmorPlates.Plate p : WolfArmorPlates.ALL) {
			BY_PART.computeIfAbsent(p.part(), k -> new java.util.ArrayList<>()).add(p);
		}
	}

	public WolfArmorLayer(RenderLayerParent<Wolf, WolfModel<Wolf>> parent) {
		super(parent);
	}

	private static ResourceLocation[] textures(String suit) {
		return TEXTURES.computeIfAbsent(suit, s -> new ResourceLocation[] { ProjectHeroMod.id("textures/entity/ironman_wolf/" + s + ".png"),
				ProjectHeroMod.id("textures/entity/ironman_wolf/" + s + "_glow.png") });
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, Wolf wolf, float limbSwing, float limbAmount, float partialTick,
			float age, float headYaw, float headPitch) {
		IronManSentryEntity suit = WolfArmorClient.on(wolf);
		if (suit != null && DogClimbClient.climbing(suit)) {
			WolfModelAccessor m = (WolfModelAccessor) getParentModel();
			DogClimbClient.onPet(pose, buffers, wolf, suit, DogClimbRig.Outfit.DOG, textures(suit.suitId() + WolfArmorClient.hurt(suit)), WolfArmorPlates.TEX, light, partialTick,
					(at, lead, limb) -> bone(at, m, lead.bone(), limb, wolf, suit, partialTick));
			return;
		}
		if (suit != null && suit.overPet()) { // v0.18.11: folding itself round it from above
			WolfModelAccessor m = (WolfModelAccessor) getParentModel();
			PetAboveClient.onPet(pose, wolf, suit, com.projecthero.mod.ironman.entity.PetBody.WOLF, textures(suit.suitId() + WolfArmorClient.hurt(suit)), WolfArmorPlates.TEX, partialTick,
					(at, lead, limb) -> bone(at, m, lead.bone(), limb, wolf, suit, partialTick));
			return;
		}
		if (wolf.isInvisible()) {
			return;
		}
		if (suit == null) { // v0.18.11: sent with Micro-Repeaters on: each part that lands folds out into its plates
			String id = LentPartsClient.suitOn(wolf);
			if (id != null) {
				inParts(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(textures(id)[0])), wolf, light, partialTick);
			}
			return;
		}
		ResourceLocation[] tex = textures(suit.suitId() + WolfArmorClient.hurt(suit));
		tex = com.projecthero.mod.client.omnitrix.alien.UpgradeSuitClient.plates(wolf, tex); // v0.18.11: Ben 10's Upgrade in it
		draw(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(tex[0])), wolf, suit, light, partialTick, false);
		if (suit.powered()) {
			draw(pose, buffers.getBuffer(RenderType.eyes(tex[1])), wolf, suit, LightTexture.FULL_BRIGHT, partialTick, true);
		}
	}

	private void inParts(PoseStack pose, VertexConsumer vc, Wolf wolf, int light, float partialTick) {
		WolfModelAccessor m = (WolfModelAccessor) getParentModel();
		for (PetPlates.Part part : PetPlates.PARTS) {
			var from = PetPlates.from(part);
			float on = LentPartsClient.onDog(wolf, from, partialTick);
			if (on <= 0f) {
				continue;
			}
			pose.pushPose();
			if (on < 1f) {
				float body = Mth.rotLerp(partialTick, wolf.yBodyRotO, wolf.yBodyRot);
				move(pose, m, part, wolf, null, 1f - on, PetPlates.spot(from, body, 1f), partialTick, 0f, 70f, 0.4f - 1f);
			}
			bone(pose, m, part, wolf, null, partialTick);
			for (WolfArmorPlates.Plate p : BY_PART.get(part.name())) {
				IronManBoxes.draw(pose, vc, p.box(), WolfArmorPlates.TEX, WolfArmorPlates.TEX, light, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
			}
			pose.popPose();
		}
	}

	private void draw(PoseStack pose, VertexConsumer vc, Wolf wolf, IronManSentryEntity suit, int light, float partialTick, boolean glow) {
		WolfModelAccessor m = (WolfModelAccessor) getParentModel();
		int kind = suit.stepKind();
		boolean off = kind == IronManSentryEntity.STEP_PET_OFF, moving = off || kind == IronManSentryEntity.STEP_PET_ON;
		float age = suit.stepAge(partialTick);
		for (PetPlates.Part part : PetPlates.PARTS) {
			float on = moving ? PetPlates.on(part, age, off) : 1f;
			if (on <= 0f || glow && on < 1f) {
				continue; // still on the suit; its lights come on once it is home
			}
			pose.pushPose();
			if (on < 1f) {
				fly(pose, m, part, wolf, suit, on, partialTick);
			}
			bone(pose, m, part, wolf, suit, partialTick);
			for (WolfArmorPlates.Plate p : BY_PART.get(part.name())) {
				IronManBoxes.draw(pose, vc, p.box(), WolfArmorPlates.TEX, WolfArmorPlates.TEX, light, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
			}
			pose.popPose();
		}
	}

	private static void bone(PoseStack pose, WolfModelAccessor m, PetPlates.Part part, Wolf wolf, IronManSentryEntity suit, float partialTick) {
		bone(pose, m, BY_PART.get(part.name()).get(0).bone(), part.limb(), wolf, suit, partialTick);
	}

	private static void bone(PoseStack pose, WolfModelAccessor m, WolfArmorPlates.Bone bone, int limb, Wolf wolf, IronManSentryEntity suit, float partialTick) {
		switch (bone) {
			case HEAD -> {
				m.projecthero$head().translateAndRotate(pose);
				m.projecthero$realHead().translateAndRotate(pose);
			}
			case MANE -> m.projecthero$mane().translateAndRotate(pose);
			case BODY -> m.projecthero$body().translateAndRotate(pose);
			case TAIL -> {
				m.projecthero$tail().translateAndRotate(pose);
				m.projecthero$realTail().translateAndRotate(pose);
			}
			case LEG -> leg(m, limb).translateAndRotate(pose);
			case EMITTER -> {
				ModelPart mane = m.projecthero$mane();
				float[] at = EMITTERS[limb];
				mane.translateAndRotate(pose);
				pose.translate(at[0] / 16f, at[1] / 16f, at[2] / 16f);
				float[] aim = suit == null ? new float[4] : WolfArmorClient.aim(wolf, suit, partialTick);
				// folded: flat on the back, lens in towards the spine; first it rises, then it swings round to the target
				float up = Mth.clamp(aim[3] * 2f, 0f, 1f), swing = Mth.clamp(aim[3] * 2f - 1f, 0f, 1f);
				up = up * up * (3f - 2f * up);
				swing = swing * swing * (3f - 2f * swing);
				pose.mulPose(Axis.XP.rotation(-Mth.lerp(up, Mth.HALF_PI, mane.xRot))); // up, it is level whatever the dog does
				pose.translate(0f, (1f - up) * FOLD_DOWN / 16f, 0f);
				pose.mulPose(Axis.YP.rotationDegrees(Mth.lerp(swing, limb == 0 ? -90f : 90f, aim[0])));
				pose.mulPose(Axis.XP.rotationDegrees(aim[1] * swing));
				pose.translate(0f, 0f, aim[2] / 16f); // recoil
				if (suit != null && suit.stepKind() == IronManSentryEntity.STEP_PET) {
					WolfArmorClient.muzzle(suit, limb, pose.last().pose().transformPosition(new Vector3f(0f, -0.5f / 16f, -1.8f / 16f)));
				}
			}
		}
	}

	private static ModelPart leg(WolfModelAccessor m, int i) {
		return switch (i) {
			case 0 -> m.projecthero$rightFrontLeg();
			case 1 -> m.projecthero$leftFrontLeg();
			case 2 -> m.projecthero$rightHindLeg();
			default -> m.projecthero$leftHindLeg();
		};
	}

	/** In the wolf model's space: from the part's place on the standing suit to its place on the dog, over a small arc, turning as it goes. */
	private static void fly(PoseStack pose, WolfModelAccessor m, PetPlates.Part part, Wolf wolf, IronManSentryEntity suit, float on, float partialTick) {
		float yaw = suit.getViewYRot(partialTick);
		Vec3 fwd = Vec3.directionFromRotation(0f, yaw), right = new Vec3(-fwd.z, 0, fwd.x);
		Vec3 from = suit.getPosition(partialTick).add(right.scale(part.right())).add(0, part.up(), 0).add(fwd.scale(part.forward())).subtract(wolf.getPosition(partialTick));
		move(pose, m, part, wolf, suit, 1f - on, from, partialTick, 0.35f, 200f, 0.25f);
	}

	/** {@code k} (1..0) of the way from {@code from} (off the dog's feet) to its place: over an arc, turning, and {@code grow} bigger there. */
	private static void move(PoseStack pose, WolfModelAccessor m, PetPlates.Part part, Wolf wolf, IronManSentryEntity suit, float k, Vec3 from, float partialTick,
			float arc, float turn, float more) {
		PoseStack at = new PoseStack();
		bone(at, m, part, wolf, suit, partialTick);
		IronManBoxes.Box b = BY_PART.get(part.name()).get(0).box();
		Vector3f home = new Matrix4f(at.last().pose()).transformPosition(new Vector3f((b.x0() + b.x1()) / 32f, (b.y0() + b.y1()) / 32f, (b.z0() + b.z1()) / 32f));
		float body = Mth.rotLerp(partialTick, wolf.yBodyRotO, wolf.yBodyRot);
		Vec3 local = from.yRot((180f - body) * -Mth.DEG_TO_RAD);
		k = k * k * (3f - 2f * k);
		float x = (float) -local.x - home.x(), y = 1.501f - (float) local.y - home.y(), z = (float) local.z - home.z();
		pose.translate(x * k, y * k - Mth.sin(k * Mth.PI) * arc, z * k);
		pose.translate(home.x(), home.y(), home.z());
		pose.mulPose(Axis.YP.rotationDegrees(k * turn));
		pose.mulPose(Axis.XP.rotationDegrees(k * turn * 0.6f));
		float grow = 1f + more * k;
		pose.scale(grow, grow, grow);
		pose.translate(-home.x(), -home.y(), -home.z());
	}
}
