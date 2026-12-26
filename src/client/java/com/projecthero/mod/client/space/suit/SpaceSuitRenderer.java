package com.projecthero.mod.client.space.suit;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.armor.TransformArmourLock;
import com.projecthero.mod.space.suit.SpaceSuit;
import com.projecthero.mod.undead.Undead;
import com.projecthero.mod.undead.data.UndeadState;

import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * v0.18.2: draws the Space Suit and Space Helmet. Each part of the mesh hangs on the wearer's own posed model part, so crouching,
 * crawling, riding and every pose carry over. Slim players get slim sleeves. Lamps are drawn at full brightness, the visor glass last.
 */
public final class SpaceSuitRenderer implements ArmorRenderer {
	private static final ResourceLocation TEXTURE = ProjectHeroMod.id("textures/entity/space_suit.png");
	private static SpaceGearMesh mesh;

	static SpaceGearMesh mesh() {
		if (mesh == null) {
			mesh = new SpaceGearMesh("space_suit");
		}
		return mesh;
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, ItemStack stack, LivingEntity entity, EquipmentSlot slot, int light,
			HumanoidModel<LivingEntity> m) {
		if (entity instanceof Player p && covered(p)) {
			return; // v0.18.11: the form's own costume or body shows instead
		}
		boolean foil = stack.hasFoil();
		switch (slot) {
			case HEAD -> {
				if (!lost(entity, UndeadState.HEAD)) {
					if (entity instanceof AbstractClientPlayer p) {
						com.projecthero.mod.client.vision.VisionSuitLayer.renderHeadInHelmet(pose, buffers, light, m, p);
					}
					part(pose, buffers, m.head, "head", light, foil, false);
				}
			}
			case CHEST -> {
				String slim = slim(entity) ? "_slim" : "";
				part(pose, buffers, m.body, "body", light, foil, entity instanceof Player p && (SpaceSuit.thrust(p) & (SpaceSuit.UP | SpaceSuit.MOVE)) != 0);
				if (!lost(entity, UndeadState.RIGHT_ARM)) {
					part(pose, buffers, m.rightArm, "right_arm" + slim, light, foil, false);
				}
				if (!lost(entity, UndeadState.LEFT_ARM)) {
					part(pose, buffers, m.leftArm, "left_arm" + slim, light, foil, false);
				}
			}
			case LEGS -> {
				part(pose, buffers, m.rightLeg, "right_leg", light, foil, false);
				part(pose, buffers, m.leftLeg, "left_leg", light, foil, false);
			}
			case FEET -> {
				part(pose, buffers, m.rightLeg, "right_boot", light, foil, false);
				part(pose, buffers, m.leftLeg, "left_boot", light, foil, false);
			}
			default -> {
			}
		}
	}

	/** v0.18.11: the Undead's head or arm is off, so nothing hangs in the air there (a lost torso, leg or foot drops its piece). */
	private static boolean lost(LivingEntity e, int part) {
		UndeadState s = e instanceof Player p ? Undead.peek(p) : null;
		return s != null && s.hasPower && s.broken(part);
	}

	/** The suit works but isn't drawn: a changed form, or a look worn armour never shows over (the Sentry's suit of light, Cyborg's body). */
	private static boolean covered(Player p) {
		return TransformArmourLock.coversSpaceSuit(p) || com.projecthero.mod.client.sentry.SentrySuitLayer.hidesArmour(p)
				|| com.projecthero.mod.sentry.Sentry.inTakeover(p) || com.projecthero.mod.client.cyborg.CyborgRender.hidesSkinOverlay(p);
	}

	/** The chestpiece is on and drawn (its air pack is on the back, its sleeves on the arms). */
	public static boolean chestShows(Player p) {
		return SpaceSuit.chest(p) && !covered(p);
	}

	/** The leggings are on and drawn. */
	public static boolean legsShow(Player p) {
		return p.getItemBySlot(EquipmentSlot.LEGS).is(SpaceSuit.LEGGINGS) && !covered(p);
	}

	private static boolean slim(LivingEntity e) {
		return e instanceof AbstractClientPlayer p && p.getSkin().model() == PlayerSkin.Model.SLIM;
	}

	private static void part(PoseStack pose, MultiBufferSource buffers, ModelPart bone, String name, int light, boolean foil, boolean jets) {
		pose.pushPose();
		bone.translateAndRotate(pose);
		SpaceGearMesh m = mesh();
		m.render(name + "/solid", pose, ItemRenderer.getArmorFoilBuffer(buffers, RenderType.armorCutoutNoCull(TEXTURE), foil), light);
		m.render(name + "/glow", pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), LightTexture.FULL_BRIGHT);
		if (com.projecthero.mod.client.shangchi.RingFit.wants() && name.contains("_arm")) { // v0.18.11
			com.projecthero.mod.client.shangchi.RingFit.note(TEXTURE, m.faces(name + "/solid"), SpaceGearMesh.STRIDE, name.startsWith("right"));
		}
		if (jets) {
			m.render(name + "/jet", pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), LightTexture.FULL_BRIGHT);
		}
		if (name.equals("head")) {
			m.render("head/glass", pose, buffers.getBuffer(RenderType.entityTranslucent(TEXTURE)), light);
		}
		pose.popPose();
	}

	/** The wearer's second skin layer goes under the pieces that cover it. The hat layer stays: it is inside the helmet. */
	public static void hideOverlays(Player p, PlayerModel<?> m) {
		if (chestShows(p)) {
			m.jacket.visible = false;
			m.leftSleeve.visible = false;
			m.rightSleeve.visible = false;
		}
		if (legsShow(p)) {
			m.leftPants.visible = false;
			m.rightPants.visible = false;
		}
	}

	/** Your own sleeve and glove in first person. */
	public static void renderHand(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer p, ModelPart arm, boolean right) {
		if (chestShows(p)) {
			part(pose, buffers, arm, (right ? "right_arm" : "left_arm") + (slim(p) ? "_slim" : ""), light, false, false);
		}
	}
}
