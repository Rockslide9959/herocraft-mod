package com.projecthero.mod.client.viltrumite;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.viltrumite.ViltrumKind;
import com.projecthero.mod.viltrumite.ViltrumiteBossEntity;
import com.projecthero.mod.viltrumite.ViltrumiteEntity;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: every Viltrumite. A regular mob (and the named ones) so the plain player model -- WIDE for men, SLIM for women -- in the
 * skins painted by {@code scratchpad/viltrumite_v0187/gen_viltrumite_skins.js} on the PlanetMinecraft uniform "Viltrumite BucketBlob"
 * by Hozaai (https://www.planetminecraft.com/skin/viltrumite-bucketblob/, credited there to velvet on NameMC), one skin per named one.
 * v0.18.8: the soldiers ({@code viltrumite_0..}{@link ViltrumiteEntity#VARIANTS}{@code -1}, men first, see {@link ViltrumiteEntity#MEN})
 * and the Scout wear faces and hands of real-looking skins from The Skindex, composited by
 * {@code scratchpad/viltrumite_faces/gen_viltrumite_faces.js} (every source page is listed there); squads get distinct faces
 * ({@link ViltrumiteEntity#mixFace}). Poses come from the entity ({@link ViltrumiteEntity#pose}) and ease
 * across; flying fast tips the body along its motion (the Superman line), hovering lets the legs hang.
 * <p>
 * v0.18.8: also the six named bosses with PlanetMinecraft skins ({@link #PLAYER_MODEL_BOSSES}), drawn at their boss size
 * ({@link ViltrumKind#scale}: Thragg 1.55x, Kregg 1.15x, Conquest 1.12x). Skins, in {@code textures/entity/viltrumite/<id>.png}:
 * Thragg https://www.planetminecraft.com/skin/thragg-invincible-6975719/,
 * Conquest https://www.planetminecraft.com/skin/conquest-invincible-6560497/,
 * Kregg https://www.planetminecraft.com/skin/general-kregg-invincible/ (slim arms),
 * Lucan https://www.planetminecraft.com/skin/lucan-invincible/,
 * Anissa https://www.planetminecraft.com/skin/anissa-invincible-6250097/ (slim arms),
 * Vidor https://www.planetminecraft.com/skin/vidor-invincible/,
 * Thula https://www.planetminecraft.com/skin/thula-6564184/ (slim arms; her braid painted out of both layers, so the back of her
 * head is clean for a 3D braid).
 * Only the Scout stays on his GeckoLib rig ({@link ViltrumiteBossRenderer}).
 */
public class ViltrumiteRenderer extends HumanoidMobRenderer<ViltrumiteEntity, ViltrumiteRenderer.Model> {
	private static final ResourceLocation[] SKINS = new ResourceLocation[ViltrumiteEntity.VARIANTS];
	static {
		for (int i = 0; i < SKINS.length; i++) {
			SKINS[i] = ProjectHeroMod.id("textures/entity/viltrumite/viltrumite_" + i + ".png");
		}
	}
	/** v0.18.8: the bosses drawn on the player model with a PlanetMinecraft skin (the rest are on {@link ViltrumiteBossRenderer}). */
	public static final java.util.Set<ViltrumKind> PLAYER_MODEL_BOSSES = java.util.EnumSet.of(ViltrumKind.ANISSA, ViltrumKind.LUCAN, ViltrumKind.VIDOR,
			ViltrumKind.KREGG, ViltrumKind.THULA, ViltrumKind.CONQUEST, ViltrumKind.THRAGG);
	private final Model wide, slim;

	public ViltrumiteRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new Model(ctx.bakeLayer(ModelLayers.PLAYER), false), 0.5f);
		wide = getModel();
		slim = new Model(ctx.bakeLayer(ModelLayers.PLAYER_SLIM), true);
		addLayer(new ThulaBraidLayer(this)); // v0.18.8: her 3D braid (draws only on Thula)
	}

	public static ResourceLocation skin(ViltrumiteEntity v) {
		ViltrumKind k = v.kind();
		return k == ViltrumKind.REGULAR ? SKINS[v.variant()] : ProjectHeroMod.id("textures/entity/viltrumite/" + (k == ViltrumKind.SCOUT ? "scout" : k.id) + ".png");
	}

	@Override
	public ResourceLocation getTextureLocation(ViltrumiteEntity entity) {
		return skin(entity);
	}

	@Override
	public void render(ViltrumiteEntity v, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
		model = v.slim() ? slim : wide;
		shadowRadius = 0.5f * (boss(v) ? v.kind().scale() : 1f);
		super.render(v, yaw, partial, pose, buffers, light);
	}

	@Override
	protected void scale(ViltrumiteEntity v, PoseStack pose, float partial) {
		// the bosses at their boss size (the hit box grows with it), everyone else a touch under a player
		float s = boss(v) ? v.kind().scale() * 0.9375f : 0.9375f;
		pose.scale(s, s, s);
	}

	@Override
	protected void setupRotations(ViltrumiteEntity v, PoseStack pose, float bob, float bodyYaw, float partial, float scale) {
		super.setupRotations(v, pose, bob, bodyYaw, partial, scale);
		int p = v.pose();
		Vec3 motion = new Vec3(v.getX() - v.xo, v.getY() - v.yo, v.getZ() - v.zo);
		float lean = ViltrumitePoses.lean(p, motion.length()); // v0.18.8: shared with the bosses' rigs
		if (p == ViltrumiteEntity.POSE_KNEEL) {
			pose.translate(0, -0.45, 0);
		}
		if (lean != 0f) {
			pose.translate(0, 0.9, 0);
			pose.mulPose(Axis.XP.rotationDegrees(lean));
			pose.translate(0, -0.9, 0);
		}
		if (p != ViltrumiteEntity.POSE_DIVE && !(boss(v) && p == ViltrumiteEntity.POSE_KNEEL) && v.tickCount > 0) {
			pose.translate(0, Mth.sin((v.tickCount + partial) * 0.08f) * 0.04f, 0); // the hover bob
		}
	}

	/** A named boss on the player model (the Scout is drawn by {@link ViltrumiteBossRenderer}). */
	static boolean boss(ViltrumiteEntity v) {
		return v instanceof ViltrumiteBossEntity;
	}

	/** The player model with the Viltrumite poses laid over it. */
	public static final class Model extends PlayerModel<ViltrumiteEntity> {
		Model(ModelPart root, boolean slim) {
			super(root, slim);
		}

		@Override
		public void setupAnim(ViltrumiteEntity v, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
			int p = v.pose();
			if (boss(v)) {
				// as on the bosses' old rigs: the head looks where he dives, bows when he kneels
				headYaw = Mth.clamp(headYaw, -60f, 60f);
				headPitch = p == ViltrumiteEntity.POSE_DIVE ? -50f : p == ViltrumiteEntity.POSE_KNEEL ? 30f : Mth.clamp(headPitch, -45f, 45f);
			}
			super.setupAnim(v, 0f, 0f, age, headYaw, headPitch);
			float[] a = ViltrumitePoses.arms(p, age); // v0.18.8: the table moved to ViltrumitePoses (the bosses' rigs use it too)
			rightArm.xRot = a[0];
			rightArm.yRot = a[1];
			rightArm.zRot = a[2];
			leftArm.xRot = a[3];
			leftArm.yRot = a[4];
			leftArm.zRot = a[5];
			// legs: together and pointed when flying, hanging loose when hovering
			float[] l = ViltrumitePoses.legs(p, age);
			rightLeg.xRot = l[0];
			leftLeg.xRot = l[1];
			rightLeg.zRot = l[2];
			leftLeg.zRot = l[3];
			rightLeg.yRot = 0f;
			leftLeg.yRot = 0f;
			rightSleeve.copyFrom(rightArm);
			leftSleeve.copyFrom(leftArm);
			rightPants.copyFrom(rightLeg);
			leftPants.copyFrom(leftLeg);
		}
	}
}
