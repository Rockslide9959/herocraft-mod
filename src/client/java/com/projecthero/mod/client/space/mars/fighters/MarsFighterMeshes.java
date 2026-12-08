package com.projecthero.mod.client.space.mars.fighters;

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
 * v0.18.2 Mars: the gladiators' 3D parts (weapons included), hung on the player model's limbs. Generated with the skins by
 * {@code scratchpad/mars_fighters/people.js}: change them there.
 */
final class MarsFighterMeshes {
	private MarsFighterMeshes() {
	}

	static ModelLayerLocation layer(String name) {
		return new ModelLayerLocation(ProjectHeroMod.id(name), "main");
	}

	static void initialize() {
		register("mars_recruit", MarsFighterMeshes::recruit);
		register("mars_guard", MarsFighterMeshes::guard);
		register("prisoner_brute", MarsFighterMeshes::brute);
		register("prisoner_archer", MarsFighterMeshes::archer);
		register("prisoner_healer", MarsFighterMeshes::healer);
		register("prisoner_blade", MarsFighterMeshes::blade);
		register("dust_wraith", MarsFighterMeshes::wraith);
		register("cinderguard", MarsFighterMeshes::cinder);
		register("phobos", MarsFighterMeshes::phobos);
		register("deimos", MarsFighterMeshes::deimos);
	}

	private static void register(String name, Consumer<PartDefinition> parts) {
		EntityModelLayerRegistry.registerModelLayer(layer(name), () -> {
			MeshDefinition mesh = PlayerModel.createMesh(CubeDeformation.NONE, false);
			parts.accept(mesh.getRoot());
			return LayerDefinition.create(mesh, 64, 128);
		});
	}

	/** Recruit: combed cap, cheek guards, spear and round shield. */
	private static void recruit(PartDefinition root) {
		PartDefinition head = root.getChild("head");
		PartDefinition armR = root.getChild("right_arm");
		PartDefinition armL = root.getChild("left_arm");
		PartDefinition comb = head.addOrReplaceChild("comb", CubeListBuilder.create()
				.texOffs(0, 90).addBox(-0.5f, -1f, -4.5f, 1f, 1f, 9f)
				.texOffs(27, 64).addBox(-0.5f, -4f, -5f, 1f, 3f, 10f),
				PartPose.offset(0f, -8.5f, 0f));
		comb.addOrReplaceChild("hair_tail", CubeListBuilder.create()
				.texOffs(20, 90).addBox(-0.5f, 0f, -0.5f, 1f, 8f, 2f),
				PartPose.offsetAndRotation(0f, -3f, 4.5f, 0.35f, 0f, 0f));
		head.addOrReplaceChild("cheeks", CubeListBuilder.create()
				.texOffs(47, 90).addBox(-4.75f, -4.5f, -5f, 0.5f, 4f, 3f)
				.texOffs(47, 90).addBox(4.25f, -4.5f, -5f, 0.5f, 4f, 3f)
				.texOffs(19, 100).addBox(-4.5f, -6.5f, -5f, 9f, 1f, 0.5f)
				.texOffs(5, 100).addBox(-0.5f, -5.5f, -5f, 1f, 2.5f, 0.5f),
				PartPose.offset(0f, 0f, 0f));
		armL.addOrReplaceChild("pauld_l", CubeListBuilder.create()
				.texOffs(26, 90).addBox(-2f, -2.75f, -2.75f, 5f, 3.5f, 5.5f),
				PartPose.offsetAndRotation(1f, 0f, 0f, 0f, 0f, 0.12f));
		armL.addOrReplaceChild("shield", CubeListBuilder.create()
				.texOffs(4, 64).addBox(0f, -5.5f, -5.5f, 0.5f, 11f, 11f)
				.texOffs(54, 90).addBox(0.5f, -1.5f, -1.5f, 1f, 3f, 3f),
				PartPose.offset(3.25f, 6f, 0f));
		armR.addOrReplaceChild("weapon", CubeListBuilder.create()
				.texOffs(0, 64).addBox(-0.5f, -17f, -0.5f, 1f, 25f, 1f)
				.texOffs(8, 100).addBox(-0.75f, -18f, -0.75f, 1.5f, 1.5f, 1.5f)
				.texOffs(0, 100).addBox(-1f, -22f, -0.25f, 2f, 4f, 0.5f)
				.texOffs(14, 100).addBox(-1f, -24f, -0.25f, 2f, 2f, 0.5f),
				PartPose.offsetAndRotation(-1f, 9f, 0f, 1.57f, 0f, 0f));
	}

	/** Guard: a closed helm with horns and a fan, layered pauldrons, a cloak, a halberd. */
	private static void guard(PartDefinition root) {
		PartDefinition head = root.getChild("head");
		PartDefinition body = root.getChild("body");
		PartDefinition armR = root.getChild("right_arm");
		PartDefinition armL = root.getChild("left_arm");
		head.addOrReplaceChild("helm", CubeListBuilder.create()
				.texOffs(16, 92).addBox(-1f, -6f, -5.5f, 2f, 5.5f, 1.5f)
				.texOffs(0, 100).addBox(-4.75f, -7f, -5.25f, 9.5f, 1.5f, 1f)
				.texOffs(36, 92).addBox(-4.5f, -2f, 3.5f, 9f, 2.5f, 1.5f),
				PartPose.offset(0f, 0f, 0f));
		head.addOrReplaceChild("fan0", CubeListBuilder.create()
				.texOffs(23, 92).addBox(-0.75f, -5f, 0f, 1.5f, 5f, 0.5f),
				PartPose.offsetAndRotation(-1.288f, -8.765f, 1f, 0.2f, 0f, -0.7f));
		head.addOrReplaceChild("fan1", CubeListBuilder.create()
				.texOffs(23, 92).addBox(-0.75f, -5f, 0f, 1.5f, 5f, 0.5f),
				PartPose.offsetAndRotation(-0.686f, -8.939f, 1f, 0.2f, 0f, -0.35f));
		head.addOrReplaceChild("fan2", CubeListBuilder.create()
				.texOffs(23, 92).addBox(-0.75f, -5f, 0f, 1.5f, 5f, 0.5f),
				PartPose.offsetAndRotation(0f, -9f, 1f, 0.2f, 0f, 0f));
		head.addOrReplaceChild("fan3", CubeListBuilder.create()
				.texOffs(23, 92).addBox(-0.75f, -5f, 0f, 1.5f, 5f, 0.5f),
				PartPose.offsetAndRotation(0.686f, -8.939f, 1f, 0.2f, 0f, 0.35f));
		head.addOrReplaceChild("fan4", CubeListBuilder.create()
				.texOffs(23, 92).addBox(-0.75f, -5f, 0f, 1.5f, 5f, 0.5f),
				PartPose.offsetAndRotation(1.288f, -8.765f, 1f, 0.2f, 0f, 0.7f));
		armR.addOrReplaceChild("pauld_r", CubeListBuilder.create()
				.texOffs(35, 64).addBox(-3f, -2.75f, -2.75f, 5f, 3.5f, 5.5f)
				.texOffs(0, 92).addBox(-3.25f, 0.5f, -2.5f, 3f, 2.5f, 5f),
				PartPose.offsetAndRotation(-1f, 0f, 0f, 0f, 0f, -0.12f));
		armL.addOrReplaceChild("pauld_l", CubeListBuilder.create()
				.texOffs(35, 64).addBox(-2f, -2.75f, -2.75f, 5f, 3.5f, 5.5f)
				.texOffs(0, 92).addBox(0.25f, 0.5f, -2.5f, 3f, 2.5f, 5f),
				PartPose.offsetAndRotation(1f, 0f, 0f, 0f, 0f, 0.12f));
		body.addOrReplaceChild("cloak", CubeListBuilder.create()
				.texOffs(4, 64).addBox(-5f, 0f, 0f, 10f, 18f, 0.5f),
				PartPose.offsetAndRotation(0f, 0.5f, 2.5f, 0.1f, 0f, 0f));
		armR.addOrReplaceChild("weapon", CubeListBuilder.create()
				.texOffs(0, 64).addBox(-0.5f, -18f, -0.5f, 1f, 27f, 1f)
				.texOffs(25, 64).addBox(-0.25f, -18f, -5f, 0.5f, 6f, 4.5f)
				.texOffs(27, 92).addBox(-0.25f, -16.5f, 0.5f, 0.5f, 2.5f, 2.5f)
				.texOffs(33, 92).addBox(-0.5f, -22f, -0.25f, 1f, 4f, 0.5f),
				PartPose.offsetAndRotation(-1f, 9f, 0f, 1.57f, 0f, 0f));
	}

	/** Prisoner, the brute: stone brow and shoulder slabs, a broken horn, a ball and chain. */
	private static void brute(PartDefinition root) {
		PartDefinition head = root.getChild("head");
		PartDefinition body = root.getChild("body");
		PartDefinition armR = root.getChild("right_arm");
		PartDefinition armL = root.getChild("left_arm");
		head.addOrReplaceChild("brow", CubeListBuilder.create()
				.texOffs(40, 74).addBox(-4.5f, -7f, -5.5f, 9f, 2f, 2f)
				.texOffs(0, 74).addBox(-4.5f, -2.5f, -5.5f, 9f, 3f, 5f)
				.texOffs(3, 82).addBox(-3.5f, -4f, -5.25f, 1f, 2f, 1f)
				.texOffs(3, 82).addBox(2.5f, -4f, -5.25f, 1f, 2f, 1f),
				PartPose.offset(0f, 0f, 0f));
		head.addOrReplaceChild("horn_r", CubeListBuilder.create()
				.texOffs(28, 74).addBox(-1f, -3f, -1f, 2f, 3f, 2f),
				PartPose.offsetAndRotation(-3.5f, -7.5f, -1f, -0.3f, 0f, -0.5f));
		PartDefinition hornL = head.addOrReplaceChild("horn_l", CubeListBuilder.create()
				.texOffs(28, 74).addBox(-1f, -3f, -1f, 2f, 3f, 2f),
				PartPose.offsetAndRotation(3.5f, -7.5f, -1f, -0.3f, 0f, 0.5f));
		hornL.addOrReplaceChild("horn_tip", CubeListBuilder.create()
				.texOffs(36, 74).addBox(-0.5f, -4f, -0.5f, 1f, 4f, 1f),
				PartPose.offsetAndRotation(0f, -2.75f, 0f, -0.4f, 0f, -0.5f));
		armR.addOrReplaceChild("slab_r", CubeListBuilder.create()
				.texOffs(0, 64).addBox(-3.25f, -3.5f, -3f, 5f, 4f, 6f),
				PartPose.offsetAndRotation(-1f, 0f, 0f, 0f, 0f, -0.2f));
		armL.addOrReplaceChild("slab_l", CubeListBuilder.create()
				.texOffs(0, 64).addBox(-1.75f, -3.5f, -3f, 5f, 4f, 6f),
				PartPose.offsetAndRotation(1f, 0f, 0f, 0f, 0f, 0.2f));
		body.addOrReplaceChild("hump", CubeListBuilder.create()
				.texOffs(42, 64).addBox(-4f, -0.5f, -0.5f, 8f, 6f, 2.5f),
				PartPose.offsetAndRotation(0f, 0f, 2f, 0.15f, 0f, 0f));
		PartDefinition weapon = armR.addOrReplaceChild("weapon", CubeListBuilder.create()
				.texOffs(7, 82).addBox(-0.5f, -2.5f, -0.25f, 1f, 2.5f, 0.5f),
				PartPose.offsetAndRotation(-1f, 9f, 0f, 1.8f, 0f, 0f));
		PartDefinition chain2 = weapon.addOrReplaceChild("chain2", CubeListBuilder.create()
				.texOffs(0, 82).addBox(-0.25f, -2.5f, -0.5f, 0.5f, 2.5f, 1f),
				PartPose.offsetAndRotation(0f, -2.25f, 0f, 0.5f, 0f, 0f));
		chain2.addOrReplaceChild("chain3", CubeListBuilder.create()
				.texOffs(7, 82).addBox(-0.5f, -2.5f, -0.25f, 1f, 2.5f, 0.5f)
				.texOffs(22, 64).addBox(-2.5f, -7f, -2.5f, 5f, 5f, 5f)
				.texOffs(10, 82).addBox(-3.25f, -5f, -0.5f, 0.75f, 1f, 1f)
				.texOffs(10, 82).addBox(2.5f, -5f, -0.5f, 0.75f, 1f, 1f)
				.texOffs(10, 82).addBox(-0.5f, -5f, -3.25f, 0.75f, 1f, 1f),
				PartPose.offsetAndRotation(0f, -2.25f, 0f, 0.4f, 0f, 0f));
	}

	/** Prisoner, the archer: antennae, back wings cut short, elbow blades, a crystal bow and quiver. */
	private static void archer(PartDefinition root) {
		PartDefinition head = root.getChild("head");
		PartDefinition body = root.getChild("body");
		PartDefinition armR = root.getChild("right_arm");
		PartDefinition armL = root.getChild("left_arm");
		PartDefinition antR = head.addOrReplaceChild("ant_r", CubeListBuilder.create()
				.texOffs(42, 64).addBox(-0.25f, -5f, -0.25f, 0.5f, 5f, 0.5f),
				PartPose.offsetAndRotation(-2f, -8f, -3f, -0.5f, 0f, -0.45f));
		PartDefinition antL = head.addOrReplaceChild("ant_l", CubeListBuilder.create()
				.texOffs(42, 64).addBox(-0.25f, -5f, -0.25f, 0.5f, 5f, 0.5f),
				PartPose.offsetAndRotation(2f, -8f, -3f, -0.5f, 0f, 0.45f));
		antR.addOrReplaceChild("antb_r", CubeListBuilder.create()
				.texOffs(55, 64).addBox(-0.75f, -4f, 0f, 1.5f, 4f, 0.5f),
				PartPose.offsetAndRotation(0f, -4.75f, 0f, 1.1f, 0f, 0f));
		antL.addOrReplaceChild("antb_l", CubeListBuilder.create()
				.texOffs(55, 64).addBox(-0.75f, -4f, 0f, 1.5f, 4f, 0.5f),
				PartPose.offsetAndRotation(0f, -4.75f, 0f, 1.1f, 0f, 0f));
		head.addOrReplaceChild("crestA", CubeListBuilder.create()
				.texOffs(16, 64).addBox(-3f, -1.5f, 0f, 6f, 3f, 5f),
				PartPose.offsetAndRotation(0f, -7f, 3f, -0.5f, 0f, 0f));
		head.addOrReplaceChild("mand", CubeListBuilder.create()
				.texOffs(9, 74).addBox(-2.5f, -1f, -1.5f, 1f, 2.5f, 1.5f)
				.texOffs(9, 74).addBox(1.5f, -1f, -1.5f, 1f, 2.5f, 1.5f),
				PartPose.offset(0f, -1f, -4f));
		body.addOrReplaceChild("wing_r", CubeListBuilder.create()
				.texOffs(9, 64).addBox(-1.5f, 0f, 0f, 3f, 9f, 0.5f),
				PartPose.offsetAndRotation(-2f, 1.5f, 2f, 0.35f, 0f, 0.35f));
		body.addOrReplaceChild("wing_l", CubeListBuilder.create()
				.texOffs(9, 64).addBox(-1.5f, 0f, 0f, 3f, 9f, 0.5f),
				PartPose.offsetAndRotation(2f, 1.5f, 2f, 0.35f, 0f, -0.35f));
		armR.addOrReplaceChild("spur_r", CubeListBuilder.create()
				.texOffs(44, 64).addBox(-0.25f, -1f, 0f, 0.5f, 2f, 3f),
				PartPose.offsetAndRotation(-1f, 4f, 2f, 0.5f, 0f, 0f));
		armL.addOrReplaceChild("spur_l", CubeListBuilder.create()
				.texOffs(44, 64).addBox(-0.25f, -1f, 0f, 0.5f, 2f, 3f),
				PartPose.offsetAndRotation(1f, 4f, 2f, 0.5f, 0f, 0f));
		body.addOrReplaceChild("quiver", CubeListBuilder.create()
				.texOffs(0, 64).addBox(-1.25f, -5f, -1f, 2.5f, 8f, 2f)
				.texOffs(0, 74).addBox(-1f, -8f, -0.75f, 2f, 3f, 1.5f),
				PartPose.offsetAndRotation(-2f, 8f, 3.5f, 0f, 0f, 0.5f));
		PartDefinition weaponL = armL.addOrReplaceChild("weapon_l", CubeListBuilder.create()
				.texOffs(51, 64).addBox(-0.5f, -2f, -0.5f, 1f, 4f, 1f),
				PartPose.offsetAndRotation(1f, 9f, 0f, 1.57f, 0f, 0f));
		PartDefinition bowUp = weaponL.addOrReplaceChild("bow_up", CubeListBuilder.create()
				.texOffs(38, 64).addBox(-0.5f, -5f, -0.5f, 1f, 5f, 1f),
				PartPose.offsetAndRotation(0f, -1.75f, 0f, -0.35f, 0f, 0f));
		bowUp.addOrReplaceChild("bowt_up", CubeListBuilder.create()
				.texOffs(7, 74).addBox(-0.25f, -4f, -0.25f, 0.5f, 4f, 0.5f),
				PartPose.offsetAndRotation(0f, -4.75f, 0f, -0.35f, 0f, 0f));
		PartDefinition bowDn = weaponL.addOrReplaceChild("bow_dn", CubeListBuilder.create()
				.texOffs(38, 64).addBox(-0.5f, 0f, -0.5f, 1f, 5f, 1f),
				PartPose.offsetAndRotation(0f, 1.75f, 0f, 0.35f, 0f, 0f));
		bowDn.addOrReplaceChild("bowt_dn", CubeListBuilder.create()
				.texOffs(7, 74).addBox(-0.25f, 0f, -0.25f, 0.5f, 4f, 0.5f),
				PartPose.offsetAndRotation(0f, 4.75f, 0f, 0.35f, 0f, 0f));
	}

	/** Prisoner, the healer: a swollen brow, hanging tendrils, a robe tail and floating shards. */
	private static void healer(PartDefinition root) {
		PartDefinition head = root.getChild("head");
		PartDefinition body = root.getChild("body");
		head.addOrReplaceChild("dome", CubeListBuilder.create()
				.texOffs(0, 80).addBox(-4.75f, -5f, -4.25f, 9.5f, 5f, 9f)
				.texOffs(37, 80).addBox(-3.5f, -6f, -3f, 7f, 1f, 6.5f),
				PartPose.offset(0f, -6f, 0.5f));
		head.addOrReplaceChild("tend0", CubeListBuilder.create()
				.texOffs(9, 94).addBox(-0.5f, 0f, -0.5f, 1f, 3.5f, 1f),
				PartPose.offsetAndRotation(-3f, -1.5f, -4f, -0.12f, 0f, 0.09f));
		head.addOrReplaceChild("tend1", CubeListBuilder.create()
				.texOffs(0, 94).addBox(-0.5f, 0f, -0.5f, 1f, 5f, 1f),
				PartPose.offsetAndRotation(-1f, -1.5f, -4f, -0.12f, 0f, 0.03f));
		head.addOrReplaceChild("tend2", CubeListBuilder.create()
				.texOffs(0, 94).addBox(-0.5f, 0f, -0.5f, 1f, 5f, 1f),
				PartPose.offsetAndRotation(1f, -1.5f, -4f, -0.12f, 0f, -0.03f));
		head.addOrReplaceChild("tend3", CubeListBuilder.create()
				.texOffs(9, 94).addBox(-0.5f, 0f, -0.5f, 1f, 3.5f, 1f),
				PartPose.offsetAndRotation(3f, -1.5f, -4f, -0.12f, 0f, -0.09f));
		body.addOrReplaceChild("collar", CubeListBuilder.create()
				.texOffs(13, 94).addBox(-4.75f, -1.5f, 1.5f, 9.5f, 3f, 1.5f),
				PartPose.offset(0f, 0f, 0f));
		body.addOrReplaceChild("tail", CubeListBuilder.create()
				.texOffs(0, 64).addBox(-4.5f, 0f, -2.75f, 9f, 10f, 5.5f),
				PartPose.offset(0f, 11f, 0f));
		PartDefinition halo = body.addOrReplaceChild("halo", CubeListBuilder.create(),
				PartPose.offset(0f, -2f, 6f));
		halo.addOrReplaceChild("shard0", CubeListBuilder.create()
				.texOffs(4, 94).addBox(-0.75f, -2f, -0.5f, 1.5f, 4f, 1f),
				PartPose.offsetAndRotation(-8.512f, 0.077f, 0f, 0f, 0f, -1.24f));
		halo.addOrReplaceChild("shard1", CubeListBuilder.create()
				.texOffs(4, 94).addBox(-0.75f, -2f, -0.5f, 1.5f, 4f, 1f),
				PartPose.offsetAndRotation(-5.229f, -4.325f, 0f, 0f, 0f, -0.62f));
		halo.addOrReplaceChild("shard2", CubeListBuilder.create()
				.texOffs(4, 94).addBox(-0.75f, -2f, -0.5f, 1.5f, 4f, 1f),
				PartPose.offset(0f, -6f, 0f));
		halo.addOrReplaceChild("shard3", CubeListBuilder.create()
				.texOffs(4, 94).addBox(-0.75f, -2f, -0.5f, 1.5f, 4f, 1f),
				PartPose.offsetAndRotation(5.229f, -4.325f, 0f, 0f, 0f, 0.62f));
		halo.addOrReplaceChild("shard4", CubeListBuilder.create()
				.texOffs(4, 94).addBox(-0.75f, -2f, -0.5f, 1.5f, 4f, 1f),
				PartPose.offsetAndRotation(8.512f, 0.077f, 0f, 0f, 0f, 1.24f));
	}

	/** Prisoner, the blade: a snout under a ragged hood, a tail, two curved knives. */
	private static void blade(PartDefinition root) {
		PartDefinition head = root.getChild("head");
		PartDefinition body = root.getChild("body");
		PartDefinition armR = root.getChild("right_arm");
		PartDefinition armL = root.getChild("left_arm");
		head.addOrReplaceChild("snout", CubeListBuilder.create()
				.texOffs(47, 64).addBox(-2f, -1.5f, -4f, 4f, 2f, 4f)
				.texOffs(13, 76).addBox(-1.75f, 0.75f, -3.75f, 3.5f, 1f, 4f),
				PartPose.offsetAndRotation(0f, -3f, -4f, 0.08f, 0f, 0f));
		head.addOrReplaceChild("hoodtip", CubeListBuilder.create()
				.texOffs(7, 64).addBox(-2.5f, -1f, -1f, 5f, 4f, 5f),
				PartPose.offsetAndRotation(0f, -8f, 3f, -0.5f, 0f, 0f));
		body.addOrReplaceChild("scarf", CubeListBuilder.create()
				.texOffs(0, 64).addBox(-1.5f, 0f, 0f, 3f, 11f, 0.5f),
				PartPose.offsetAndRotation(2f, 1f, 2.5f, 0.5f, 0f, -0.2f));
		PartDefinition tail1 = body.addOrReplaceChild("tail1", CubeListBuilder.create()
				.texOffs(27, 64).addBox(-1.5f, 0f, -1.5f, 3f, 6f, 3f),
				PartPose.offsetAndRotation(0f, 10.5f, 1.5f, 0.95f, 0f, 0f));
		PartDefinition tail2 = tail1.addOrReplaceChild("tail2", CubeListBuilder.create()
				.texOffs(39, 64).addBox(-1f, 0f, -1f, 2f, 6f, 2f),
				PartPose.offsetAndRotation(0f, 5.5f, 0f, 0.35f, 0f, 0f));
		tail2.addOrReplaceChild("tail3", CubeListBuilder.create()
				.texOffs(0, 76).addBox(-0.5f, 0f, -0.5f, 1f, 5f, 1f),
				PartPose.offsetAndRotation(0f, 5.5f, 0f, 0.3f, 0f, 0f));
		PartDefinition weapon = armR.addOrReplaceChild("weapon", CubeListBuilder.create()
				.texOffs(28, 76).addBox(-0.5f, -1f, -0.5f, 1f, 3f, 1f)
				.texOffs(4, 76).addBox(-0.25f, -5f, -1f, 0.5f, 4f, 2f),
				PartPose.offsetAndRotation(-1f, 9f, 0f, 1.4f, 0f, 0f));
		weapon.addOrReplaceChild("kn_r", CubeListBuilder.create()
				.texOffs(9, 76).addBox(-0.25f, -4f, -0.75f, 0.5f, 4f, 1.5f),
				PartPose.offsetAndRotation(0f, -4.75f, 0f, 0.45f, 0f, 0f));
		PartDefinition weaponL = armL.addOrReplaceChild("weapon_l", CubeListBuilder.create()
				.texOffs(28, 76).addBox(-0.5f, -1f, -0.5f, 1f, 3f, 1f)
				.texOffs(4, 76).addBox(-0.25f, -5f, -1f, 0.5f, 4f, 2f),
				PartPose.offsetAndRotation(1f, 9f, 0f, 1.4f, 0f, 0f));
		weaponL.addOrReplaceChild("kn_l", CubeListBuilder.create()
				.texOffs(9, 76).addBox(-0.25f, -4f, -0.75f, 0.5f, 4f, 1.5f),
				PartPose.offsetAndRotation(0f, -4.75f, 0f, 0.45f, 0f, 0f));
	}

	/** Dust Wraith: a cracked helm with embers inside, ragged shroud, long sand talons, no legs to speak of. */
	private static void wraith(PartDefinition root) {
		PartDefinition head = root.getChild("head");
		PartDefinition body = root.getChild("body");
		PartDefinition armR = root.getChild("right_arm");
		PartDefinition armL = root.getChild("left_arm");
		head.addOrReplaceChild("helmw", CubeListBuilder.create()
				.texOffs(3, 90).addBox(-4.75f, -6.75f, -5f, 9.5f, 1f, 0.5f)
				.texOffs(0, 90).addBox(-0.5f, -5.75f, -5f, 1f, 4f, 0.5f)
				.texOffs(0, 80).addBox(-0.5f, -10.5f, -4f, 1f, 2f, 8f),
				PartPose.offset(0f, 0f, 0f));
		PartDefinition shroud = body.addOrReplaceChild("shroud", CubeListBuilder.create()
				.texOffs(0, 64).addBox(-5f, 0f, -3f, 10f, 10f, 6f),
				PartPose.offset(0f, 10f, 0f));
		shroud.addOrReplaceChild("shroud2", CubeListBuilder.create()
				.texOffs(18, 80).addBox(-3f, 0f, -2f, 6f, 5f, 4f),
				PartPose.offsetAndRotation(0f, 9f, 0f, 0.25f, 0f, 0f));
		body.addOrReplaceChild("cape", CubeListBuilder.create()
				.texOffs(32, 64).addBox(-5f, 0f, 0f, 10f, 15f, 0.5f),
				PartPose.offsetAndRotation(0f, 0f, 2.5f, 0.35f, 0f, 0f));
		PartDefinition clawsR = armR.addOrReplaceChild("claws_r", CubeListBuilder.create(),
				PartPose.offset(-1f, 9.5f, 0f));
		PartDefinition clawsL = armL.addOrReplaceChild("claws_l", CubeListBuilder.create(),
				PartPose.offset(1f, 9.5f, 0f));
		clawsR.addOrReplaceChild("talon0_r", CubeListBuilder.create()
				.texOffs(59, 80).addBox(-0.5f, 0f, -0.5f, 1f, 6f, 1f),
				PartPose.offsetAndRotation(0f, 0f, -1.5f, -0.2f, 0f, 0.12f));
		clawsR.addOrReplaceChild("talon1_r", CubeListBuilder.create()
				.texOffs(59, 80).addBox(-0.5f, 0f, -0.5f, 1f, 6f, 1f),
				PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, 0.12f));
		clawsR.addOrReplaceChild("talon2_r", CubeListBuilder.create()
				.texOffs(59, 80).addBox(-0.5f, 0f, -0.5f, 1f, 6f, 1f),
				PartPose.offsetAndRotation(0f, 0f, 1.5f, 0.2f, 0f, 0.12f));
		clawsL.addOrReplaceChild("talon0_l", CubeListBuilder.create()
				.texOffs(59, 80).addBox(-0.5f, 0f, -0.5f, 1f, 6f, 1f),
				PartPose.offsetAndRotation(0f, 0f, -1.5f, -0.2f, 0f, -0.12f));
		clawsL.addOrReplaceChild("talon1_l", CubeListBuilder.create()
				.texOffs(59, 80).addBox(-0.5f, 0f, -0.5f, 1f, 6f, 1f),
				PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0f, -0.12f));
		clawsL.addOrReplaceChild("talon2_l", CubeListBuilder.create()
				.texOffs(59, 80).addBox(-0.5f, 0f, -0.5f, 1f, 6f, 1f),
				PartPose.offsetAndRotation(0f, 0f, 1.5f, 0.2f, 0f, -0.12f));
		armL.addOrReplaceChild("pauld_l", CubeListBuilder.create()
				.texOffs(38, 80).addBox(-2f, -2.75f, -2.75f, 5f, 3.5f, 5.5f),
				PartPose.offsetAndRotation(1f, 0f, 0f, 0f, 0f, 0.15f));
	}

	/** Cinderguard: a furnace grille for a face, chimney stacks on the back, slab pauldrons, a catch-pole. */
	private static void cinder(PartDefinition root) {
		PartDefinition head = root.getChild("head");
		PartDefinition body = root.getChild("body");
		PartDefinition armR = root.getChild("right_arm");
		PartDefinition armL = root.getChild("left_arm");
		head.addOrReplaceChild("helmc", CubeListBuilder.create()
				.texOffs(16, 89).addBox(-3.5f, -5.5f, -5.5f, 7f, 5.5f, 1.5f)
				.texOffs(37, 89).addBox(-4.75f, -7.5f, -5.25f, 9.5f, 2f, 1.5f)
				.texOffs(25, 64).addBox(-1f, -10f, -3f, 2f, 2f, 7f),
				PartPose.offset(0f, 0f, 0f));
		armR.addOrReplaceChild("pauld_r", CubeListBuilder.create()
				.texOffs(43, 64).addBox(-3f, -2.75f, -2.75f, 5f, 3.5f, 5.5f)
				.texOffs(0, 89).addBox(-3.25f, 0.5f, -2.5f, 3f, 2.5f, 5f),
				PartPose.offsetAndRotation(-1f, 0f, 0f, 0f, 0f, -0.12f));
		armL.addOrReplaceChild("pauld_l", CubeListBuilder.create()
				.texOffs(43, 64).addBox(-2f, -2.75f, -2.75f, 5f, 3.5f, 5.5f)
				.texOffs(0, 89).addBox(0.25f, 0.5f, -2.5f, 3f, 2.5f, 5f),
				PartPose.offsetAndRotation(1f, 0f, 0f, 0f, 0f, 0.12f));
		body.addOrReplaceChild("stack_r", CubeListBuilder.create()
				.texOffs(4, 64).addBox(-1.25f, -7.5f, -1f, 2.5f, 11f, 2.5f),
				PartPose.offsetAndRotation(-2.25f, 4f, 3f, -0.15f, 0f, -0.12f));
		body.addOrReplaceChild("stack_l", CubeListBuilder.create()
				.texOffs(4, 64).addBox(-1.25f, -7.5f, -1f, 2.5f, 11f, 2.5f),
				PartPose.offsetAndRotation(2.25f, 4f, 3f, -0.15f, 0f, 0.12f));
		body.addOrReplaceChild("apron", CubeListBuilder.create()
				.texOffs(14, 64).addBox(-2.5f, 0f, 0f, 5f, 9f, 0.5f),
				PartPose.offsetAndRotation(0f, 11f, -2.5f, -0.06f, 0f, 0f));
		armR.addOrReplaceChild("weapon", CubeListBuilder.create()
				.texOffs(0, 64).addBox(-0.5f, -15f, -0.5f, 1f, 24f, 1f)
				.texOffs(0, 97).addBox(-3.5f, -16f, -0.75f, 7f, 1.5f, 1.5f)
				.texOffs(33, 89).addBox(-3.5f, -21f, -0.5f, 1f, 5f, 1f)
				.texOffs(33, 89).addBox(2.5f, -21f, -0.5f, 1f, 5f, 1f),
				PartPose.offsetAndRotation(-1f, 9f, 0f, 1.57f, 0f, 0f));
	}

	/** Phobos: the left-hand horn, half a mask, two axes. */
	private static void phobos(PartDefinition root) {
		PartDefinition head = root.getChild("head");
		PartDefinition body = root.getChild("body");
		PartDefinition armR = root.getChild("right_arm");
		PartDefinition armL = root.getChild("left_arm");
		head.addOrReplaceChild("mask", CubeListBuilder.create()
				.texOffs(0, 81).addBox(-4.75f, -8.5f, -5.25f, 4.75f, 8.5f, 1f)
				.texOffs(24, 64).addBox(-5f, -8.5f, -4.25f, 1f, 6f, 5f),
				PartPose.offset(0f, 0f, 0f));
		PartDefinition horn1 = head.addOrReplaceChild("horn1", CubeListBuilder.create()
				.texOffs(33, 81).addBox(-1f, -3.5f, -1f, 2f, 3.5f, 2f),
				PartPose.offsetAndRotation(-4.5f, -6.5f, -1f, 0f, 0f, -1.1f));
		PartDefinition horn2 = horn1.addOrReplaceChild("horn2", CubeListBuilder.create()
				.texOffs(41, 81).addBox(-0.75f, -4f, -0.75f, 1.5f, 4f, 1.5f),
				PartPose.offsetAndRotation(0f, -3.25f, 0f, 0f, 0f, 0.75f));
		horn2.addOrReplaceChild("horn3", CubeListBuilder.create()
				.texOffs(47, 81).addBox(-0.5f, -3.5f, -0.5f, 1f, 3.5f, 1f),
				PartPose.offsetAndRotation(0f, -3.75f, 0f, 0f, 0f, 0.4f));
		head.addOrReplaceChild("braid", CubeListBuilder.create()
				.texOffs(17, 64).addBox(-1f, 0f, -0.5f, 2f, 12f, 1.5f),
				PartPose.offsetAndRotation(2f, -6f, 4f, 0.25f, 0f, -0.1f));
		PartDefinition pauldR = armR.addOrReplaceChild("pauld_r", CubeListBuilder.create()
				.texOffs(12, 81).addBox(-3f, -2.75f, -2.75f, 5f, 3.5f, 5.5f),
				PartPose.offsetAndRotation(-1f, 0f, 0f, 0f, 0f, -0.12f));
		pauldR.addOrReplaceChild("pspike", CubeListBuilder.create()
				.texOffs(47, 81).addBox(-0.5f, -3.5f, -2f, 1f, 3.5f, 1f)
				.texOffs(47, 81).addBox(-0.5f, -3.5f, 1f, 1f, 3.5f, 1f),
				PartPose.offsetAndRotation(-1.5f, -2.5f, 0f, 0f, 0f, -0.5f));
		body.addOrReplaceChild("sash", CubeListBuilder.create()
				.texOffs(36, 64).addBox(-1.5f, 0f, 0f, 3f, 10f, 0.5f),
				PartPose.offsetAndRotation(-2f, 10.5f, -2.5f, -0.08f, 0f, 0.05f));
		body.addOrReplaceChild("halfcape", CubeListBuilder.create()
				.texOffs(0, 64).addBox(-3f, 0f, 0f, 6f, 16f, 0.5f),
				PartPose.offsetAndRotation(-2f, 0.5f, 2.5f, 0.15f, 0f, 0.06f));
		armR.addOrReplaceChild("weapon", CubeListBuilder.create()
				.texOffs(13, 64).addBox(-0.5f, -9f, -0.5f, 1f, 13f, 1f)
				.texOffs(43, 64).addBox(-0.25f, -9.5f, -5f, 0.5f, 6f, 4.5f)
				.texOffs(51, 81).addBox(-0.5f, -8f, 0.5f, 1f, 2f, 2f),
				PartPose.offsetAndRotation(-1f, 9f, 0f, 1.57f, 0f, 0f));
		armL.addOrReplaceChild("weapon_l", CubeListBuilder.create()
				.texOffs(13, 64).addBox(-0.5f, -9f, -0.5f, 1f, 13f, 1f)
				.texOffs(43, 64).addBox(-0.25f, -9.5f, -5f, 0.5f, 6f, 4.5f)
				.texOffs(51, 81).addBox(-0.5f, -8f, 0.5f, 1f, 2f, 2f),
				PartPose.offsetAndRotation(1f, 9f, 0f, 1.57f, 0f, 0f));
	}

	/** Deimos: the right-hand horn, the other half, a glaive. */
	private static void deimos(PartDefinition root) {
		PartDefinition head = root.getChild("head");
		PartDefinition body = root.getChild("body");
		PartDefinition armR = root.getChild("right_arm");
		PartDefinition armL = root.getChild("left_arm");
		head.addOrReplaceChild("mask", CubeListBuilder.create()
				.texOffs(43, 64).addBox(0f, -8.5f, -5.25f, 4.75f, 8.5f, 1f)
				.texOffs(24, 64).addBox(4f, -8.5f, -4.25f, 1f, 6f, 5f),
				PartPose.offset(0f, 0f, 0f));
		PartDefinition horn1 = head.addOrReplaceChild("horn1", CubeListBuilder.create()
				.texOffs(34, 91).addBox(-1f, -3.5f, -1f, 2f, 3.5f, 2f),
				PartPose.offsetAndRotation(4.5f, -6.5f, -1f, 0f, 0f, 1.1f));
		PartDefinition horn2 = horn1.addOrReplaceChild("horn2", CubeListBuilder.create()
				.texOffs(42, 91).addBox(-0.75f, -4f, -0.75f, 1.5f, 4f, 1.5f),
				PartPose.offsetAndRotation(0f, -3.25f, 0f, 0f, 0f, -0.75f));
		horn2.addOrReplaceChild("horn3", CubeListBuilder.create()
				.texOffs(48, 91).addBox(-0.5f, -3.5f, -0.5f, 1f, 3.5f, 1f),
				PartPose.offsetAndRotation(0f, -3.75f, 0f, 0f, 0f, -0.4f));
		head.addOrReplaceChild("braid", CubeListBuilder.create()
				.texOffs(17, 64).addBox(-1f, 0f, -0.5f, 2f, 12f, 1.5f),
				PartPose.offsetAndRotation(-2f, -6f, 4f, 0.25f, 0f, 0.1f));
		PartDefinition pauldL = armL.addOrReplaceChild("pauld_l", CubeListBuilder.create()
				.texOffs(0, 91).addBox(-2f, -2.75f, -2.75f, 5f, 3.5f, 5.5f),
				PartPose.offsetAndRotation(1f, 0f, 0f, 0f, 0f, 0.12f));
		pauldL.addOrReplaceChild("pspike", CubeListBuilder.create()
				.texOffs(48, 91).addBox(-0.5f, -3.5f, -2f, 1f, 3.5f, 1f)
				.texOffs(48, 91).addBox(-0.5f, -3.5f, 1f, 1f, 3.5f, 1f),
				PartPose.offsetAndRotation(1.5f, -2.5f, 0f, 0f, 0f, 0.5f));
		body.addOrReplaceChild("sash", CubeListBuilder.create()
				.texOffs(36, 64).addBox(-1.5f, 0f, 0f, 3f, 10f, 0.5f),
				PartPose.offsetAndRotation(2f, 10.5f, -2.5f, -0.08f, 0f, -0.05f));
		body.addOrReplaceChild("halfcape", CubeListBuilder.create()
				.texOffs(4, 64).addBox(-3f, 0f, 0f, 6f, 16f, 0.5f),
				PartPose.offsetAndRotation(2f, 0.5f, 2.5f, 0.15f, 0f, -0.06f));
		PartDefinition weapon = armR.addOrReplaceChild("weapon", CubeListBuilder.create()
				.texOffs(0, 64).addBox(-0.5f, -13f, -0.5f, 1f, 26f, 1f)
				.texOffs(21, 91).addBox(-0.25f, -19f, -1.5f, 0.5f, 6f, 3f)
				.texOffs(58, 91).addBox(-0.75f, -13.5f, -0.75f, 1.5f, 1.5f, 1.5f)
				.texOffs(52, 91).addBox(-0.75f, 12.5f, -0.75f, 1.5f, 2f, 1.5f),
				PartPose.offsetAndRotation(-1f, 9f, 0f, 1.57f, 0f, 0f));
		weapon.addOrReplaceChild("glB", CubeListBuilder.create()
				.texOffs(28, 91).addBox(-0.25f, -6f, -1.25f, 0.5f, 6f, 2.5f),
				PartPose.offsetAndRotation(0f, -18.75f, 0.25f, 0.35f, 0f, 0f));
	}
}
