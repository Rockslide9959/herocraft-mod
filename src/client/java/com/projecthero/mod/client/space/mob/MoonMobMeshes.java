package com.projecthero.mod.client.space.mob;

import java.util.function.Consumer;

import com.projecthero.mod.ProjectHeroMod;

import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * v0.18.2: the Moon mobs' 3D parts, hung on the player model's limbs so they move with them. Generated with the skins by
 * {@code scratchpad/moon_mobs_v2.js}: change them there. The skin is the upper half of a 64x128 texture (painted at 2x), the parts the lower.
 */
public final class MoonMobMeshes {
	private MoonMobMeshes() {
	}

	public static ModelLayerLocation layer(String name) {
		return new ModelLayerLocation(ProjectHeroMod.id(name), "main");
	}

	static void initialize() {
		register("lost_astronaut", MoonMobMeshes::astronaut);
		register("dust_lurker", MoonMobMeshes::lurker);
		register("hollow", MoonMobMeshes::hollow);
		register("lunar_sentinel", MoonMobMeshes::sentinel);
	}

	private static void register(String name, Consumer<PartDefinition> parts) {
		EntityModelLayerRegistry.registerModelLayer(layer(name), () -> {
			MeshDefinition mesh = PlayerModel.createMesh(CubeDeformation.NONE, false);
			parts.accept(mesh.getRoot());
			return LayerDefinition.create(mesh, 64, 128);
		});
	}

	/** Lost Astronaut: helmet lamp and brow, life-support pack with two tanks and hoses, chest box, knee pad. */
	private static void astronaut(PartDefinition root) {
		PartDefinition head = root.getChild("head");
		PartDefinition body = root.getChild("body");
		PartDefinition legL = root.getChild("left_leg");
		head.addOrReplaceChild("helmet", CubeListBuilder.create()
				.texOffs(33, 75).addBox(-4f, -8.5f, -5.5f, 8f, 1f, 1f)
				.texOffs(48, 64).addBox(-6f, -7f, -3.5f, 1.5f, 2f, 3f)
				.texOffs(41, 64).addBox(4.5f, -5.5f, -1.5f, 0.5f, 3f, 3f),
				PartPose.offset(0f, 0f, 0f));
		PartDefinition pack = body.addOrReplaceChild("pack", CubeListBuilder.create()
				.texOffs(24, 64).addBox(-3.5f, 2f, 0f, 7f, 8f, 1.5f)
				.texOffs(0, 64).addBox(-3.5f, 3f, 1.5f, 3f, 7.5f, 3f)
				.texOffs(12, 64).addBox(0.5f, 3.5f, 1.5f, 3f, 7f, 3f)
				.texOffs(51, 75).addBox(-2.5f, 2f, 2.5f, 1f, 1f, 1f)
				.texOffs(25, 75).addBox(-3f, 1.5f, 2f, 2f, 0.5f, 2f)
				.texOffs(55, 75).addBox(1.5f, 2.5f, 2.5f, 1f, 1f, 1f),
				PartPose.offset(0f, 1.25f, 2.25f));
		PartDefinition hoseTorn = pack.addOrReplaceChild("hose_torn", CubeListBuilder.create()
				.texOffs(57, 64).addBox(-0.5f, 0f, -0.5f, 1f, 4f, 1f),
				PartPose.offsetAndRotation(3f, 9f, 1.5f, 0.35f, 0f, -0.15f));
		hoseTorn.addOrReplaceChild("hose_end", CubeListBuilder.create()
				.texOffs(14, 75).addBox(-0.5f, 0f, -0.5f, 1f, 2f, 1f),
				PartPose.offsetAndRotation(0f, 3.75f, 0f, 0.55f, 0f, 0.3f));
		body.addOrReplaceChild("chest", CubeListBuilder.create()
				.texOffs(4, 75).addBox(-2f, 4f, -1f, 4f, 3f, 1f),
				PartPose.offset(0f, 0f, -2.25f));
		body.addOrReplaceChild("chest_hose", CubeListBuilder.create()
				.texOffs(0, 75).addBox(-0.5f, -3.5f, -0.5f, 1f, 3.5f, 1f),
				PartPose.offsetAndRotation(1.5f, 4.5f, -2.75f, 0f, 0f, 0.35f));
		legL.addOrReplaceChild("knee", CubeListBuilder.create()
				.texOffs(18, 75).addBox(-1.5f, 0f, -0.5f, 3f, 2.5f, 0.5f),
				PartPose.offset(0f, 4.5f, -2.25f));
	}

	/** Dust Lurker: a wide jaw, spikes down the back, elbow spurs and long digging claws. */
	private static void lurker(PartDefinition root) {
		PartDefinition head = root.getChild("head");
		PartDefinition body = root.getChild("body");
		PartDefinition armR = root.getChild("right_arm");
		PartDefinition armL = root.getChild("left_arm");
		head.addOrReplaceChild("jaw", CubeListBuilder.create()
				.texOffs(0, 64).addBox(-4.5f, 0f, -5f, 9f, 2.5f, 6f)
				.texOffs(21, 73).addBox(-4.5f, -2f, -4.75f, 9f, 2f, 0.5f),
				PartPose.offsetAndRotation(0f, -2.5f, -1f, 0.1f, 0f, 0f));
		head.addOrReplaceChild("crest", CubeListBuilder.create()
				.texOffs(30, 64).addBox(-1f, -0.25f, -2f, 2f, 0.5f, 5f),
				PartPose.offset(0f, -8.25f, 0f));
		PartDefinition spike1 = body.addOrReplaceChild("spike1", CubeListBuilder.create()
				.texOffs(44, 64).addBox(-1f, -0.75f, -0.5f, 2f, 2f, 2f),
				PartPose.offsetAndRotation(0f, 3.6f, 2f, -0.35f, 0f, 0f));
		PartDefinition spike1Tip = spike1.addOrReplaceChild("spike1_tip", CubeListBuilder.create()
				.texOffs(52, 64).addBox(-0.5f, -0.5f, 0f, 1f, 1f, 3f),
				PartPose.offsetAndRotation(0f, 0f, 1.25f, -0.3f, 0f, 0f));
		spike1Tip.addOrReplaceChild("spike1_point", CubeListBuilder.create()
				.texOffs(40, 73).addBox(-0.25f, -0.25f, 0f, 0.5f, 0.5f, 2f),
				PartPose.offsetAndRotation(0f, 0f, 2.75f, -0.25f, 0f, 0f));
		PartDefinition spike2 = body.addOrReplaceChild("spike2", CubeListBuilder.create()
				.texOffs(44, 64).addBox(-1f, -0.75f, -0.5f, 2f, 2f, 2f),
				PartPose.offsetAndRotation(0f, 6.6f, 2f, -0.5f, 0f, 0f));
		PartDefinition spike2Tip = spike2.addOrReplaceChild("spike2_tip", CubeListBuilder.create()
				.texOffs(52, 64).addBox(-0.5f, -0.5f, 0f, 1f, 1f, 3f),
				PartPose.offsetAndRotation(0f, 0f, 1.25f, -0.3f, 0f, 0f));
		spike2Tip.addOrReplaceChild("spike2_point", CubeListBuilder.create()
				.texOffs(40, 73).addBox(-0.25f, -0.25f, 0f, 0.5f, 0.5f, 2f),
				PartPose.offsetAndRotation(0f, 0f, 2.75f, -0.25f, 0f, 0f));
		PartDefinition spike3 = body.addOrReplaceChild("spike3", CubeListBuilder.create()
				.texOffs(7, 73).addBox(-0.75f, -0.75f, -0.5f, 1.5f, 1.5f, 1.5f),
				PartPose.offsetAndRotation(0f, 9.4f, 2f, -0.6f, 0f, 0f));
		spike3.addOrReplaceChild("spike3_tip", CubeListBuilder.create()
				.texOffs(13, 73).addBox(-0.5f, -0.5f, 0f, 1f, 1f, 2f),
				PartPose.offsetAndRotation(0f, 0f, 0.75f, -0.3f, 0f, 0f));
		PartDefinition spike4 = body.addOrReplaceChild("spike4", CubeListBuilder.create()
				.texOffs(7, 73).addBox(-0.75f, -0.75f, -0.5f, 1.5f, 1.5f, 1.5f),
				PartPose.offsetAndRotation(-2.6f, 4.8f, 2f, -0.4f, 0f, 0f));
		spike4.addOrReplaceChild("spike4_tip", CubeListBuilder.create()
				.texOffs(13, 73).addBox(-0.5f, -0.5f, 0f, 1f, 1f, 2f),
				PartPose.offsetAndRotation(0f, 0f, 0.75f, -0.3f, 0f, 0f));
		PartDefinition spike5 = body.addOrReplaceChild("spike5", CubeListBuilder.create()
				.texOffs(7, 73).addBox(-0.75f, -0.75f, -0.5f, 1.5f, 1.5f, 1.5f),
				PartPose.offsetAndRotation(2.6f, 4.8f, 2f, -0.4f, 0f, 0f));
		spike5.addOrReplaceChild("spike5_tip", CubeListBuilder.create()
				.texOffs(13, 73).addBox(-0.5f, -0.5f, 0f, 1f, 1f, 2f),
				PartPose.offsetAndRotation(0f, 0f, 0.75f, -0.3f, 0f, 0f));
		PartDefinition spike6 = body.addOrReplaceChild("spike6", CubeListBuilder.create()
				.texOffs(7, 73).addBox(-0.75f, -0.75f, -0.5f, 1.5f, 1.5f, 1.5f),
				PartPose.offsetAndRotation(-2.4f, 7.9f, 2f, -0.5f, 0f, 0f));
		spike6.addOrReplaceChild("spike6_tip", CubeListBuilder.create()
				.texOffs(13, 73).addBox(-0.5f, -0.5f, 0f, 1f, 1f, 2f),
				PartPose.offsetAndRotation(0f, 0f, 0.75f, -0.3f, 0f, 0f));
		PartDefinition spike7 = body.addOrReplaceChild("spike7", CubeListBuilder.create()
				.texOffs(7, 73).addBox(-0.75f, -0.75f, -0.5f, 1.5f, 1.5f, 1.5f),
				PartPose.offsetAndRotation(2.4f, 7.9f, 2f, -0.5f, 0f, 0f));
		spike7.addOrReplaceChild("spike7_tip", CubeListBuilder.create()
				.texOffs(13, 73).addBox(-0.5f, -0.5f, 0f, 1f, 1f, 2f),
				PartPose.offsetAndRotation(0f, 0f, 0.75f, -0.3f, 0f, 0f));
		armR.addOrReplaceChild("spur_r", CubeListBuilder.create()
				.texOffs(0, 73).addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 2.5f),
				PartPose.offsetAndRotation(-1f, 3.5f, 2f, 0.5f, 0f, 0f));
		armL.addOrReplaceChild("spur_l", CubeListBuilder.create()
				.texOffs(0, 73).addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 2.5f),
				PartPose.offsetAndRotation(1f, 3.5f, 2f, 0.5f, 0f, 0f));
		PartDefinition claw0R = armR.addOrReplaceChild("claw0_r", CubeListBuilder.create()
				.texOffs(60, 64).addBox(-0.5f, 0f, -0.5f, 1f, 3f, 1f),
				PartPose.offsetAndRotation(-1f, 9.5f, -1.4f, -0.14f, 0f, 0.12f));
		claw0R.addOrReplaceChild("claw0_r_tip", CubeListBuilder.create()
				.texOffs(19, 73).addBox(-0.25f, 0f, -0.25f, 0.5f, 2.5f, 0.5f),
				PartPose.offsetAndRotation(0f, 2.75f, 0f, 0f, 0f, -0.35f));
		PartDefinition claw1R = armR.addOrReplaceChild("claw1_r", CubeListBuilder.create()
				.texOffs(60, 64).addBox(-0.5f, 0f, -0.5f, 1f, 3f, 1f),
				PartPose.offsetAndRotation(-1f, 9.5f, 0f, 0f, 0f, 0.12f));
		claw1R.addOrReplaceChild("claw1_r_tip", CubeListBuilder.create()
				.texOffs(19, 73).addBox(-0.25f, 0f, -0.25f, 0.5f, 2.5f, 0.5f),
				PartPose.offsetAndRotation(0f, 2.75f, 0f, 0f, 0f, -0.35f));
		PartDefinition claw2R = armR.addOrReplaceChild("claw2_r", CubeListBuilder.create()
				.texOffs(60, 64).addBox(-0.5f, 0f, -0.5f, 1f, 3f, 1f),
				PartPose.offsetAndRotation(-1f, 9.5f, 1.4f, 0.14f, 0f, 0.12f));
		claw2R.addOrReplaceChild("claw2_r_tip", CubeListBuilder.create()
				.texOffs(19, 73).addBox(-0.25f, 0f, -0.25f, 0.5f, 2.5f, 0.5f),
				PartPose.offsetAndRotation(0f, 2.75f, 0f, 0f, 0f, -0.35f));
		PartDefinition claw0L = armL.addOrReplaceChild("claw0_l", CubeListBuilder.create()
				.texOffs(60, 64).addBox(-0.5f, 0f, -0.5f, 1f, 3f, 1f),
				PartPose.offsetAndRotation(1f, 9.5f, -1.4f, -0.14f, 0f, -0.12f));
		claw0L.addOrReplaceChild("claw0_l_tip", CubeListBuilder.create()
				.texOffs(19, 73).addBox(-0.25f, 0f, -0.25f, 0.5f, 2.5f, 0.5f),
				PartPose.offsetAndRotation(0f, 2.75f, 0f, 0f, 0f, 0.35f));
		PartDefinition claw1L = armL.addOrReplaceChild("claw1_l", CubeListBuilder.create()
				.texOffs(60, 64).addBox(-0.5f, 0f, -0.5f, 1f, 3f, 1f),
				PartPose.offsetAndRotation(1f, 9.5f, 0f, 0f, 0f, -0.12f));
		claw1L.addOrReplaceChild("claw1_l_tip", CubeListBuilder.create()
				.texOffs(19, 73).addBox(-0.25f, 0f, -0.25f, 0.5f, 2.5f, 0.5f),
				PartPose.offsetAndRotation(0f, 2.75f, 0f, 0f, 0f, 0.35f));
		PartDefinition claw2L = armL.addOrReplaceChild("claw2_l", CubeListBuilder.create()
				.texOffs(60, 64).addBox(-0.5f, 0f, -0.5f, 1f, 3f, 1f),
				PartPose.offsetAndRotation(1f, 9.5f, 1.4f, 0.14f, 0f, -0.12f));
		claw2L.addOrReplaceChild("claw2_l_tip", CubeListBuilder.create()
				.texOffs(19, 73).addBox(-0.25f, 0f, -0.25f, 0.5f, 2.5f, 0.5f),
				PartPose.offsetAndRotation(0f, 2.75f, 0f, 0f, 0f, 0.35f));
	}

	/** Hollow: the bone mask and its hanging jaw, a bare spine and long fingers. */
	private static void hollow(PartDefinition root) {
		PartDefinition head = root.getChild("head");
		PartDefinition body = root.getChild("body");
		PartDefinition armR = root.getChild("right_arm");
		PartDefinition armL = root.getChild("left_arm");
		head.addOrReplaceChild("mask", CubeListBuilder.create()
				.texOffs(0, 64).addBox(-4.5f, -8.5f, -5.25f, 9f, 7f, 1f),
				PartPose.offset(0f, 0f, 0f));
		head.addOrReplaceChild("jaw", CubeListBuilder.create()
				.texOffs(20, 64).addBox(-3.5f, 0.25f, -1.5f, 7f, 2.5f, 1.5f),
				PartPose.offsetAndRotation(0f, -1.75f, -3.75f, 0.1f, 0f, 0.09f));
		body.addOrReplaceChild("spine0", CubeListBuilder.create()
				.texOffs(47, 64).addBox(-0.75f, -0.5f, -0.25f, 1.5f, 1f, 1.5f),
				PartPose.offsetAndRotation(0f, 2f, 2f, -0.35f, 0f, 0f));
		body.addOrReplaceChild("spine1", CubeListBuilder.create()
				.texOffs(47, 64).addBox(-0.75f, -0.5f, -0.25f, 1.5f, 1f, 1.5f),
				PartPose.offsetAndRotation(0f, 4f, 2f, -0.35f, 0f, 0f));
		body.addOrReplaceChild("spine2", CubeListBuilder.create()
				.texOffs(47, 64).addBox(-0.75f, -0.5f, -0.25f, 1.5f, 1f, 1.5f),
				PartPose.offsetAndRotation(0f, 6f, 2f, -0.35f, 0f, 0f));
		body.addOrReplaceChild("spine3", CubeListBuilder.create()
				.texOffs(47, 64).addBox(-0.75f, -0.5f, -0.25f, 1.5f, 1f, 1.5f),
				PartPose.offsetAndRotation(0f, 8f, 2f, -0.35f, 0f, 0f));
		body.addOrReplaceChild("spine4", CubeListBuilder.create()
				.texOffs(47, 64).addBox(-0.75f, -0.5f, -0.25f, 1.5f, 1f, 1.5f),
				PartPose.offsetAndRotation(0f, 10f, 2f, -0.35f, 0f, 0f));
		PartDefinition finger0R = armR.addOrReplaceChild("finger0_r", CubeListBuilder.create()
				.texOffs(42, 64).addBox(-0.5f, 0f, -0.25f, 1f, 2.5f, 0.5f),
				PartPose.offsetAndRotation(-1.25f, 9.75f, -1.5f, -0.15f, 0f, 0.1f));
		finger0R.addOrReplaceChild("finger0_r_tip", CubeListBuilder.create()
				.texOffs(45, 64).addBox(-0.25f, 0f, -0.25f, 0.5f, 2.5f, 0.5f),
				PartPose.offsetAndRotation(0f, 2.25f, 0f, 0f, 0f, -0.3f));
		PartDefinition finger1R = armR.addOrReplaceChild("finger1_r", CubeListBuilder.create()
				.texOffs(37, 64).addBox(-0.5f, 0f, -0.25f, 1f, 3.5f, 0.5f),
				PartPose.offsetAndRotation(-1.25f, 9.75f, -0.5f, -0.05f, 0f, 0.1f));
		finger1R.addOrReplaceChild("finger1_r_tip", CubeListBuilder.create()
				.texOffs(40, 64).addBox(-0.25f, 0f, -0.25f, 0.5f, 3.5f, 0.5f),
				PartPose.offsetAndRotation(0f, 3.25f, 0f, 0f, 0f, -0.3f));
		PartDefinition finger2R = armR.addOrReplaceChild("finger2_r", CubeListBuilder.create()
				.texOffs(37, 64).addBox(-0.5f, 0f, -0.25f, 1f, 3.5f, 0.5f),
				PartPose.offsetAndRotation(-1.25f, 9.75f, 0.5f, 0.05f, 0f, 0.1f));
		finger2R.addOrReplaceChild("finger2_r_tip", CubeListBuilder.create()
				.texOffs(40, 64).addBox(-0.25f, 0f, -0.25f, 0.5f, 3.5f, 0.5f),
				PartPose.offsetAndRotation(0f, 3.25f, 0f, 0f, 0f, -0.3f));
		PartDefinition finger3R = armR.addOrReplaceChild("finger3_r", CubeListBuilder.create()
				.texOffs(42, 64).addBox(-0.5f, 0f, -0.25f, 1f, 2.5f, 0.5f),
				PartPose.offsetAndRotation(-1.25f, 9.75f, 1.5f, 0.15f, 0f, 0.1f));
		finger3R.addOrReplaceChild("finger3_r_tip", CubeListBuilder.create()
				.texOffs(45, 64).addBox(-0.25f, 0f, -0.25f, 0.5f, 2.5f, 0.5f),
				PartPose.offsetAndRotation(0f, 2.25f, 0f, 0f, 0f, -0.3f));
		armR.addOrReplaceChild("thumb_r", CubeListBuilder.create()
				.texOffs(40, 64).addBox(-0.25f, 0f, -0.25f, 0.5f, 3.5f, 0.5f),
				PartPose.offsetAndRotation(0.5f, 9f, -1.75f, -0.35f, 0f, -0.1f));
		PartDefinition finger0L = armL.addOrReplaceChild("finger0_l", CubeListBuilder.create()
				.texOffs(42, 64).addBox(-0.5f, 0f, -0.25f, 1f, 2.5f, 0.5f),
				PartPose.offsetAndRotation(1.25f, 9.75f, -1.5f, -0.15f, 0f, -0.1f));
		finger0L.addOrReplaceChild("finger0_l_tip", CubeListBuilder.create()
				.texOffs(45, 64).addBox(-0.25f, 0f, -0.25f, 0.5f, 2.5f, 0.5f),
				PartPose.offsetAndRotation(0f, 2.25f, 0f, 0f, 0f, 0.3f));
		PartDefinition finger1L = armL.addOrReplaceChild("finger1_l", CubeListBuilder.create()
				.texOffs(37, 64).addBox(-0.5f, 0f, -0.25f, 1f, 3.5f, 0.5f),
				PartPose.offsetAndRotation(1.25f, 9.75f, -0.5f, -0.05f, 0f, -0.1f));
		finger1L.addOrReplaceChild("finger1_l_tip", CubeListBuilder.create()
				.texOffs(40, 64).addBox(-0.25f, 0f, -0.25f, 0.5f, 3.5f, 0.5f),
				PartPose.offsetAndRotation(0f, 3.25f, 0f, 0f, 0f, 0.3f));
		PartDefinition finger2L = armL.addOrReplaceChild("finger2_l", CubeListBuilder.create()
				.texOffs(37, 64).addBox(-0.5f, 0f, -0.25f, 1f, 3.5f, 0.5f),
				PartPose.offsetAndRotation(1.25f, 9.75f, 0.5f, 0.05f, 0f, -0.1f));
		finger2L.addOrReplaceChild("finger2_l_tip", CubeListBuilder.create()
				.texOffs(40, 64).addBox(-0.25f, 0f, -0.25f, 0.5f, 3.5f, 0.5f),
				PartPose.offsetAndRotation(0f, 3.25f, 0f, 0f, 0f, 0.3f));
		PartDefinition finger3L = armL.addOrReplaceChild("finger3_l", CubeListBuilder.create()
				.texOffs(42, 64).addBox(-0.5f, 0f, -0.25f, 1f, 2.5f, 0.5f),
				PartPose.offsetAndRotation(1.25f, 9.75f, 1.5f, 0.15f, 0f, -0.1f));
		finger3L.addOrReplaceChild("finger3_l_tip", CubeListBuilder.create()
				.texOffs(45, 64).addBox(-0.25f, 0f, -0.25f, 0.5f, 2.5f, 0.5f),
				PartPose.offsetAndRotation(0f, 2.25f, 0f, 0f, 0f, 0.3f));
		armL.addOrReplaceChild("thumb_l", CubeListBuilder.create()
				.texOffs(40, 64).addBox(-0.25f, 0f, -0.25f, 0.5f, 3.5f, 0.5f),
				PartPose.offsetAndRotation(-0.5f, 9f, -1.75f, -0.35f, 0f, 0.1f));
	}

	/** Lunar Drone Sentinel: visor hood, ear pods and antenna, shoulder plates, thruster pack, calf jets, knee plates. */
	private static void sentinel(PartDefinition root) {
		PartDefinition head = root.getChild("head");
		PartDefinition body = root.getChild("body");
		PartDefinition armR = root.getChild("right_arm");
		PartDefinition armL = root.getChild("left_arm");
		PartDefinition legR = root.getChild("right_leg");
		PartDefinition legL = root.getChild("left_leg");
		head.addOrReplaceChild("helm", CubeListBuilder.create()
				.texOffs(0, 78).addBox(-4f, -6.5f, -4.5f, 8f, 0.5f, 1f)
				.texOffs(25, 73).addBox(-2f, -3f, -4.5f, 4f, 2f, 1f)
				.texOffs(48, 64).addBox(-5f, -5.5f, -1.5f, 1f, 3f, 3f)
				.texOffs(48, 64).addBox(4f, -5.5f, -1.5f, 1f, 3f, 3f)
				.texOffs(46, 64).addBox(4.25f, -11.5f, -0.25f, 0.5f, 6f, 0.5f)
				.texOffs(45, 73).addBox(4f, -12.5f, -0.5f, 1f, 1f, 1f)
				.texOffs(35, 73).addBox(-4.75f, -8f, -0.25f, 0.5f, 2.5f, 0.5f),
				PartPose.offset(0f, 0f, 0f));
		armR.addOrReplaceChild("plate_r", CubeListBuilder.create()
				.texOffs(0, 64).addBox(-3.25f, -2.5f, -2.75f, 4.5f, 3f, 5.5f)
				.texOffs(36, 64).addBox(-3.75f, -1f, -2f, 1f, 3f, 4f),
				PartPose.offsetAndRotation(-1f, 0f, 0f, 0f, 0f, -0.1f));
		armL.addOrReplaceChild("plate_l", CubeListBuilder.create()
				.texOffs(0, 64).addBox(-1.25f, -2.5f, -2.75f, 4.5f, 3f, 5.5f)
				.texOffs(36, 64).addBox(2.75f, -1f, -2f, 1f, 3f, 4f),
				PartPose.offsetAndRotation(1f, 0f, 0f, 0f, 0f, 0.1f));
		body.addOrReplaceChild("core", CubeListBuilder.create()
				.texOffs(0, 73).addBox(-2f, 2f, -0.5f, 4f, 4f, 1f),
				PartPose.offset(0f, 0f, -2f));
		PartDefinition jetpack = body.addOrReplaceChild("jetpack", CubeListBuilder.create()
				.texOffs(20, 64).addBox(-3f, 1f, 0f, 6f, 6f, 2f),
				PartPose.offset(0f, 0f, 2f));
		jetpack.addOrReplaceChild("nozzle_r", CubeListBuilder.create()
				.texOffs(17, 73).addBox(-1f, 0f, -1f, 2f, 2.5f, 2f),
				PartPose.offsetAndRotation(-1.75f, 6.75f, 1.25f, 0.3f, 0f, 0.1f));
		jetpack.addOrReplaceChild("nozzle_l", CubeListBuilder.create()
				.texOffs(17, 73).addBox(-1f, 0f, -1f, 2f, 2.5f, 2f),
				PartPose.offsetAndRotation(1.75f, 6.75f, 1.25f, 0.3f, 0f, -0.1f));
		legR.addOrReplaceChild("calf_r", CubeListBuilder.create()
				.texOffs(10, 73).addBox(-1f, 0f, -0.25f, 2f, 3.5f, 1.5f),
				PartPose.offset(0f, 6.5f, 2f));
		legL.addOrReplaceChild("calf_l", CubeListBuilder.create()
				.texOffs(10, 73).addBox(-1f, 0f, -0.25f, 2f, 3.5f, 1.5f),
				PartPose.offset(0f, 6.5f, 2f));
		legR.addOrReplaceChild("knee_r", CubeListBuilder.create()
				.texOffs(37, 73).addBox(-1.5f, 0f, -0.5f, 3f, 2f, 1f),
				PartPose.offset(0f, 4.5f, -2f));
		legL.addOrReplaceChild("knee_l", CubeListBuilder.create()
				.texOffs(37, 73).addBox(-1.5f, 0f, -0.5f, 3f, 2f, 1f),
				PartPose.offset(0f, 4.5f, -2f));
	}
}
