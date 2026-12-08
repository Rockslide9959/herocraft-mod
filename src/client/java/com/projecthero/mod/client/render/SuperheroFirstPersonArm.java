package com.projecthero.mod.client.render;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.armor.SuperheroArmorVisuals;

import com.mojang.blaze3d.vertex.PoseStack;

import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/**
 * The first-person forearm for every {@link com.projecthero.mod.armor.SuperheroArmorItem} set. It draws
 * <em>over</em> the bare player hand (the second/sleeve layer is hidden by
 * {@link com.projecthero.mod.client.mixin.PlayerModelMixin}) whenever the local player wears a superhero
 * chestplate -- see {@link com.projecthero.mod.client.mixin.PlayerRendererHandMixin}.
 *
 * <p>The mesh is a direct rebuild of the {@code armorRightArm} / {@code armorLeftArm} bone chain from
 * {@code crimson_vanguard.geo.json} (shoulder pad + upper arm + forearm + gauntlet), with the box
 * UVs transcribed to {@code texOffs} values, so it samples the same per-set texture
 * ({@code textures/armor/<set>.png}) as the in-world GeckoLib model and matches it panel-for-panel.
 * It occupies the same volume as the vanilla arm, so copying the vanilla arm's animated pose onto it
 * ({@link ModelPart#copyFrom}) makes it track every swing / bob / place / eat animation for free --
 * the same proven approach the old Iron-Man-only gauntlet overlay used, just with the new geometry
 * and texture layout.
 */
public final class SuperheroFirstPersonArm {
	private static final ModelLayerLocation LAYER =
			new ModelLayerLocation(ProjectHeroMod.id("superhero_first_person_arm"), "main");

	private static ModelPart rightArm;
	private static ModelPart leftArm;

	private SuperheroFirstPersonArm() {
	}

	public static void initialize() {
		EntityModelLayerRegistry.registerModelLayer(LAYER, SuperheroFirstPersonArm::createLayer);
	}

	private static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		// Right arm -- armorRightArm bone chain, pivot at geo (-5, 22, 0) => vanilla arm PartPose.
		root.addOrReplaceChild("right_arm", CubeListBuilder.create()
				.texOffs(40, 16).addBox(-3.0f, -2.0f, -2.0f, 4.0f, 6.0f, 4.0f)          // right_upper_arm
				.texOffs(40, 22).addBox(-3.0f, 4.0f, -2.0f, 4.0f, 4.0f, 4.0f)           // right_forearm
				.texOffs(40, 26).addBox(-3.0f, 8.0f, -2.0f, 4.0f, 2.0f, 4.0f)           // right_gauntlet
				.texOffs(40, 32).addBox(-3.0f, -2.0f, -2.0f, 4.0f, 4.0f, 4.0f, new CubeDeformation(0.3f)), // right_shoulder pad
				PartPose.offset(-5.0f, 2.0f, 0.0f));

		// Left arm -- armorLeftArm bone chain, pivot at geo (5, 22, 0).
		root.addOrReplaceChild("left_arm", CubeListBuilder.create()
				.texOffs(32, 48).addBox(-1.0f, -2.0f, -2.0f, 4.0f, 6.0f, 4.0f)          // left_upper_arm
				.texOffs(32, 54).addBox(-1.0f, 4.0f, -2.0f, 4.0f, 4.0f, 4.0f)           // left_forearm
				.texOffs(32, 58).addBox(-1.0f, 8.0f, -2.0f, 4.0f, 2.0f, 4.0f)           // left_gauntlet
				.texOffs(48, 48).addBox(-1.0f, -2.0f, -2.0f, 4.0f, 4.0f, 4.0f, new CubeDeformation(0.3f)), // left_shoulder pad
				PartPose.offset(5.0f, 2.0f, 0.0f));

		return LayerDefinition.create(mesh, 64, 64);
	}

	private static boolean ensureBaked() {
		if (rightArm != null) {
			return true;
		}
		try {
			ModelPart root = Minecraft.getInstance().getEntityModels().bakeLayer(LAYER);
			rightArm = root.getChild("right_arm");
			leftArm = root.getChild("left_arm");
			return true;
		} catch (RuntimeException e) {
			return false; // models not ready this frame -- let the bare vanilla hand show
		}
	}

	/**
	 * Draw the worn suit's forearm in place of the first-person hand. {@code vanillaArm} is the
	 * fully-animated arm {@link ModelPart} the caller was about to render; its pose is copied straight
	 * across so swing / bob / place animations carry over exactly.
	 *
	 * @param armorSetId {@link com.projecthero.mod.armor.SuperheroArmorItem#armorSetId()} of the worn chestplate
	 */
	public static void render(PoseStack pose, MultiBufferSource buffers, int light, ModelPart vanillaArm,
			boolean rightSide, String armorSetId) {
		// v0.14.21 round two: every Iron Man mark has its own first-person gauntlet (+ palm repulsor, Mark V blade)
		if (com.projecthero.mod.client.ironman.IronManFirstPersonGauntlets.handles(armorSetId)
				&& net.minecraft.client.Minecraft.getInstance().player != null) {
			com.projecthero.mod.client.ironman.IronManFirstPersonGauntlets.render(pose, buffers, light, vanillaArm, rightSide,
					armorSetId, net.minecraft.client.Minecraft.getInstance().player,
					net.minecraft.client.Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
			return;
		}
		// v0.16.1: the Spider-Man suit is a second skin -- its sleeve is the suit model's own arm, skin-tight
		// v0.16.4: the Black Suit too (it is skin-tight in third person now; the old thick shell sleeve doubled it)
		if ("spider_man".equals(armorSetId) || "spider_man_symbiote".equals(armorSetId)) {
			com.projecthero.mod.client.spider.SpiderSuitRender.renderArm(pose, buffers, light, vanillaArm, rightSide);
			return;
		}
		// v0.17.5: the new Symbiote suit's sleeve is its own arm (base + raised shell, in the wearer's colours, sheen and veins)
		if ("symbiote_host".equals(armorSetId) && net.minecraft.client.Minecraft.getInstance().player != null) {
			com.projecthero.mod.client.symbiote.SymbioteSuitSleeve.render(pose, buffers, light, vanillaArm, rightSide,
					net.minecraft.client.Minecraft.getInstance().player);
			return;
		}
		if (!ensureBaked()) {
			return;
		}
		ModelPart arm = rightSide ? rightArm : leftArm;
		arm.copyFrom(vanillaArm);
		arm.visible = true;
		ResourceLocation texture = SuperheroArmorVisuals.get(armorSetId).texture();
		// v0.18.2: Rogue's suit has its own texture layout, so her sleeve has its own textures (gloves on and off)
		if ("rogue".equals(armorSetId)) {
			texture = ProjectHeroMod.id(com.projecthero.mod.rogue.Rogue.bare(Minecraft.getInstance().player) ? "textures/armor/rogue_arm_bare.png" : "textures/armor/rogue_arm.png");
		}
		// v0.13.21: the first-person sleeve follows the Green Lantern suit's pixel-row sweep too
		if ("green_lantern".equals(armorSetId) && net.minecraft.client.Minecraft.getInstance().player != null) {
			texture = com.projecthero.mod.client.greenlantern.GreenLanternSuitReveal.texture(
					net.minecraft.client.Minecraft.getInstance().player, texture,
					net.minecraft.client.Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
		}
		// v0.17.1 (user: "I changed my suit to the zoom suit and i still have the regular flash arm suit in first person"):
		// the Flash sleeve wears the chestplate's own style, like the third-person suit
		if (com.projecthero.mod.flash.FlashSuit.SET_ID.equals(armorSetId) && net.minecraft.client.Minecraft.getInstance().player != null) {
			net.minecraft.world.item.ItemStack chest = net.minecraft.client.Minecraft.getInstance().player
					.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST);
			if (chest.getItem() instanceof com.projecthero.mod.flash.item.FlashSuitItem) {
				texture = com.projecthero.mod.flash.FlashSuitStyle.of(chest).texture();
			}
		}
		// v0.15.15: the Symbiote sleeve spreads on (and off) with the rest of the suit, pixel by pixel from the chest
		texture = com.projecthero.mod.client.symbiote.SymbioteSpread.firstPerson(armorSetId, texture);
		// v0.17.4: the sleeve forms and changes with the third-person suit (SuperheroArmorRenderer#getRenderType) instead of popping in
		net.minecraft.world.entity.player.Player local = net.minecraft.client.Minecraft.getInstance().player;
		if (local != null) {
			float partial = net.minecraft.client.Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
			net.minecraft.world.item.Item chestItem = local.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).getItem();
			if (chestItem instanceof com.projecthero.mod.moonknight.item.MoonKnightArmorItem) {
				float reveal = com.projecthero.mod.client.moonknight.MoonKnightReveal.progress(local, partial);
				com.projecthero.mod.moonknight.MoonKnightAlter from = com.projecthero.mod.client.moonknight.MoonKnightReveal.swapFrom(local);
				if (reveal < 1.0f) {
					texture = com.projecthero.mod.client.symbiote.SymbioteDissolve.texture(texture, reveal);
				} else if (from != null) {
					texture = com.projecthero.mod.client.moonknight.MoonKnightSuitSwap.texture(ProjectHeroMod.id(from.suitTexture()), texture,
							com.projecthero.mod.client.moonknight.MoonKnightReveal.swapProgress(local, partial));
				}
			} else if (chestItem instanceof com.projecthero.mod.thorarmor.ThorArmorItem) {
				// v0.17.7: the armoured sleeve (shoulder plate, arm strap, bracer) appears with the chestplate on the suit clock; Thor's
				// own hand is cleared out of the texture, so the player's hand shows through under it
				if (com.projecthero.mod.client.thor.ThorSuitReveal.progress(local, com.projecthero.mod.thorarmor.ThorArmor.PART_CHEST,
						partial) <= 0f) {
					return;
				}
				// v0.17.7 polish: and builds on texel by texel with it, like the third-person suit
				texture = com.projecthero.mod.client.thor.ThorSuitReveal.texture(local, net.minecraft.world.entity.EquipmentSlot.CHEST, texture,
						partial);
			} else if (chestItem instanceof com.projecthero.mod.flash.item.FlashSuitItem) {
				texture = com.projecthero.mod.client.flash.FlashSuitReveal.texture(local, texture, partial);
			}
		}
		arm.render(pose, buffers.getBuffer(RenderType.armorCutoutNoCull(texture)), light, OverlayTexture.NO_OVERLAY);
	}
}
