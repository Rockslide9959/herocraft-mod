package com.projecthero.mod.client.ironman;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.PetBody;
import com.projecthero.mod.ironman.entity.PetPlates;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "make it so that the iron man armour can be put on all pets not just dogs"): a suit sent to any pet but the dog, whose
 * {@link WolfArmorLayer} this follows. The plates of each body are {@link PetArmorPlates}, hung on the vanilla model's own parts
 * ({@link PetArmorRig}), so they sit, fly, rear, graze and lie down with the animal. While the suit goes on or off each part flies between the
 * standing suit and its place on {@link PetPlates}' clock, shrinking on its way to a small animal and unfolding on its way to a big one.
 */
final class PetArmorLayer<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
	private static final float FOLD_DOWN = 1.15f;
	private static final Map<String, ResourceLocation[]> TEXTURES = new HashMap<>();

	private final PetBody kind;
	private final PetArmorPlates.Table table;
	private final DogClimbRig.Outfit outfit;
	private PetArmorRig rig;
	private M rigged;

	private PetArmorLayer(RenderLayerParent<T, M> parent, PetBody kind) {
		super(parent);
		this.kind = kind;
		this.table = PetArmorPlates.of(kind);
		this.outfit = new DogClimbRig.Outfit((name, limb) -> table.of(PetPlates.PARTS.stream().filter(p -> p.name().equals(name) && (limb < 0 || limb(p) == limb)).findFirst().orElseThrow()), kind.onBack());
	}

	@SuppressWarnings({ "unchecked", "rawtypes" })
	static RenderLayer<LivingEntity, EntityModel<LivingEntity>> of(LivingEntityRenderer<?, ?> renderer, PetBody kind) {
		return new PetArmorLayer(renderer, kind);
	}

	private ResourceLocation[] textures(String suit) {
		return TEXTURES.computeIfAbsent(table.name() + "/" + suit, s -> new ResourceLocation[] { ProjectHeroMod.id("textures/entity/ironman_pets/" + s + ".png"),
				ProjectHeroMod.id("textures/entity/ironman_pets/" + s + "_glow.png") });
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, T pet, float limbSwing, float limbAmount, float partialTick, float age, float headYaw,
			float headPitch) {
		IronManSentryEntity suit = WolfArmorClient.on(pet);
		String parts = suit == null ? LentPartsClient.suitOn(pet) : null;
		if (suit == null && parts == null) {
			return;
		}
		if (rigged != getParentModel()) { // (after a resource reload, or a renderer with two models)
			rigged = getParentModel();
			rig = PetArmorRig.of(kind, rigged);
		}
		ResourceLocation[] tex = textures(suit == null ? parts : suit.suitId() + WolfArmorClient.hurt(suit));
		if (suit != null && DogClimbClient.climbing(suit)) { // v0.18.11: getting up off it by itself
			DogClimbClient.onPet(pose, buffers, pet, suit, outfit, tex, table.tex(), light, partialTick, (at, lead, limb) -> bone(at, lead.bone(), limb, pet, suit, partialTick));
			return;
		}
		if (suit != null && suit.overPet()) { // v0.18.11: folding itself round it from above
			PetAboveClient.onPet(pose, pet, suit, kind, tex, table.tex(), partialTick, (at, lead, limb) -> bone(at, lead.bone(), limb, pet, suit, partialTick));
			return;
		}
		if (pet.isInvisible()) {
			return;
		}
		if (suit == null) { // sent with Micro-Repeaters on: each part that lands folds out into its plates
			inParts(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(tex[0])), pet, light, partialTick);
			return;
		}
		tex = com.projecthero.mod.client.omnitrix.alien.UpgradeSuitClient.plates(pet, tex); // v0.18.11: Ben 10's Upgrade in it
		draw(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(tex[0])), pet, suit, light, partialTick, false);
		if (PetFlightClient.burning(pet)) {
			nozzles(pose, pet);
		}
		if (suit.powered()) {
			draw(pose, buffers.getBuffer(RenderType.eyes(tex[1])), pet, suit, LightTexture.FULL_BRIGHT, partialTick, true);
		}
	}

	private void inParts(PoseStack pose, VertexConsumer vc, T pet, int light, float partialTick) {
		Vec3 feet = pet.getPosition(partialTick).subtract(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition());
		float body = Mth.rotLerp(partialTick, pet.yBodyRotO, pet.yBodyRot);
		for (PetPlates.Part part : PetPlates.PARTS) {
			var from = PetPlates.from(part);
			float on = LentPartsClient.onDog(pet, from, partialTick);
			List<WolfArmorPlates.Plate> plates = table.of(part);
			WolfArmorPlates.Bone bone = plates.get(0).bone();
			int limb = limb(part);
			if (on <= 0f || hidden(bone, limb)) {
				continue;
			}
			pose.pushPose();
			if (on < 1f) {
				move(pose, plates.get(0), limb, pet, null, 1f - on, feet.add(kind.spot(from, body, PetBody.size(pet))), partialTick, 0f, 70f, 0.4f);
			}
			bone(pose, bone, limb, pet, null, partialTick);
			for (WolfArmorPlates.Plate p : plates) {
				IronManBoxes.draw(pose, vc, p.box(), table.tex(), table.tex(), light, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
			}
			pose.popPose();
		}
	}

	private void draw(PoseStack pose, VertexConsumer vc, T pet, IronManSentryEntity suit, int light, float partialTick, boolean glow) {
		int step = suit.stepKind();
		boolean off = step == IronManSentryEntity.STEP_PET_OFF, moving = off || step == IronManSentryEntity.STEP_PET_ON;
		float age = suit.stepAge(partialTick);
		for (PetPlates.Part part : PetPlates.PARTS) {
			float on = moving ? PetPlates.on(part, age, off) : 1f;
			if (on <= 0f || glow && on < 1f) {
				continue; // still on the suit; its lights come on once it is home
			}
			List<WolfArmorPlates.Plate> plates = table.of(part);
			WolfArmorPlates.Bone bone = plates.get(0).bone();
			int limb = limb(part);
			if (hidden(bone, limb)) {
				continue;
			}
			pose.pushPose();
			if (on < 1f) {
				fly(pose, plates.get(0), part, limb, pet, suit, 1f - on, partialTick);
			}
			bone(pose, bone, limb, pet, suit, partialTick);
			for (WolfArmorPlates.Plate p : plates) {
				IronManBoxes.draw(pose, vc, p.box(), table.tex(), table.tex(), light, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
			}
			pose.popPose();
		}
	}

	/** v0.18.11: a mount flying in it: where its hooves and shoulders are now, for the jets. */
	private void nozzles(PoseStack pose, T pet) {
		boolean camel = kind == PetBody.CAMEL;
		float hoof = camel ? 23f : 10.2f;
		WolfArmorPlates.Plate shoulder = table.of(PetPlates.PARTS.stream().filter(p -> p.name().equals("SHOULDER_L")).findFirst().orElseThrow()).get(0);
		for (int i = 0; i < 6; i++) {
			pose.pushPose();
			for (ModelPart p : rig.chain(i < 4 ? WolfArmorPlates.Bone.LEG : WolfArmorPlates.Bone.BODY, i & 3)) {
				p.translateAndRotate(pose);
			}
			IronManBoxes.Box b = shoulder.box(); // out of its outer face, low and towards the back
			float side = (i & 1) == 0 ? -1f : 1f, x = i < 4 ? camel ? 0f : side : side * (b.x1() + 0.1f), y = i < 4 ? hoof : Mth.lerp(0.7f, b.y0(), b.y1()),
					z = i < 4 ? 0f : b.z1() - 2f;
			Matrix4f m = pose.last().pose();
			PetFlightClient.nozzle(pet, i, m.transformPosition(new Vector3f(x / 16f, y / 16f, z / 16f)),
					m.transformPosition(i < 4 ? new Vector3f(x / 16f, (y + 16f) / 16f, 0f) : new Vector3f((x + side * 5f) / 16f, (y + 10f) / 16f, (z + 10f) / 16f)));
			pose.popPose();
		}
	}

	/** Which of a pair: the shoulders say it in their name. */
	static int limb(PetPlates.Part part) {
		return part.name().endsWith("_L") ? 1 : part.limb();
	}

	/** A sleeping fox has no legs to be seen. */
	private boolean hidden(WolfArmorPlates.Bone bone, int limb) {
		for (ModelPart p : rig.chain(bone, limb)) {
			if (!p.visible) {
				return true;
			}
		}
		return false;
	}

	private void bone(PoseStack pose, WolfArmorPlates.Bone bone, int limb, T pet, IronManSentryEntity suit, float partialTick) {
		for (ModelPart p : rig.chain(bone, limb)) {
			p.translateAndRotate(pose);
		}
		if (bone != WolfArmorPlates.Bone.EMITTER) {
			return;
		}
		float[] at = table.emitter();
		float size = at[3], lying = table.turned() ? Mth.HALF_PI : 0f, lean = 0f;
		for (ModelPart p : rig.chain(bone, limb)) {
			lean += p.xRot;
		}
		pose.translate((limb == 0 ? at[0] : -at[0]) / 16f, at[1] / 16f, at[2] / 16f);
		float[] aim = suit == null ? new float[4] : WolfArmorClient.aim(pet, suit, partialTick);
		// folded: flat on the back, lens in towards the spine; first it rises, then it swings round to the target
		float up = Mth.clamp(aim[3] * 2f, 0f, 1f), swing = Mth.clamp(aim[3] * 2f - 1f, 0f, 1f);
		up = up * up * (3f - 2f * up);
		swing = swing * swing * (3f - 2f * swing);
		pose.mulPose(Axis.XP.rotation(-Mth.lerp(up, lying, lean))); // up, it is level whatever the animal does
		pose.translate(0f, (1f - up) * FOLD_DOWN * size / 16f, 0f);
		pose.mulPose(Axis.YP.rotationDegrees(Mth.rotLerp(swing, limb == 0 ? -90f : 90f, aim[0])));
		pose.mulPose(Axis.XP.rotationDegrees(aim[1] * swing));
		pose.translate(0f, 0f, aim[2] * size / 16f); // recoil
		if (suit != null && suit.stepKind() == IronManSentryEntity.STEP_PET) {
			WolfArmorClient.muzzle(suit, limb, pose.last().pose().transformPosition(new Vector3f(0f, -0.5f * size / 16f, -1.8f * size / 16f)));
		}
	}

	/** {@code k} (1..0) of the way from the part's place on the standing suit to its place on the animal: over a small arc, turning, and the size of a suit's part there. */
	private void fly(PoseStack pose, WolfArmorPlates.Plate lead, PetPlates.Part part, int limb, T pet, IronManSentryEntity suit, float k, float partialTick) {
		Vec3 fwd = Vec3.directionFromRotation(0f, suit.getViewYRot(partialTick)), right = new Vec3(-fwd.z, 0, fwd.x);
		Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
		Vec3 from = suit.getPosition(partialTick).add(right.scale(part.right())).add(0, part.up(), 0).add(fwd.scale(part.forward())).subtract(cam);
		move(pose, lead, limb, pet, suit, k, from, partialTick, 0.35f, 200f, table.onSuit());
	}

	/** From {@code from} (world, off the camera), over an arc, turning, {@code big} times its size at that end. */
	private void move(PoseStack pose, WolfArmorPlates.Plate lead, int limb, T pet, IronManSentryEntity suit, float k, Vec3 from, float partialTick, float arc, float turn,
			float big) {
		// out of the world into the model's own space, whatever its renderer did to it (its size, a cat lying on its side)
		Vector3f there = new Matrix4f(pose.last().pose()).invert().transformPosition(new Vector3f((float) from.x, (float) from.y, (float) from.z));
		PoseStack at = new PoseStack();
		bone(at, lead.bone(), limb, pet, suit, partialTick);
		IronManBoxes.Box b = lead.box();
		Vector3f home = at.last().pose().transformPosition(new Vector3f((b.x0() + b.x1()) / 32f, (b.y0() + b.y1()) / 32f, (b.z0() + b.z1()) / 32f));
		k = k * k * (3f - 2f * k);
		pose.translate(Mth.lerp(k, home.x, there.x), Mth.lerp(k, home.y, there.y) - Mth.sin(k * Mth.PI) * arc, Mth.lerp(k, home.z, there.z));
		pose.mulPose(new Quaternionf().rotateY(k * turn * Mth.DEG_TO_RAD).rotateX(k * turn * 0.6f * Mth.DEG_TO_RAD));
		float grow = Mth.lerp(k, 1f, big);
		pose.scale(grow, grow, grow);
		pose.translate(-home.x, -home.y, -home.z);
	}
}
