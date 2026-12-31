package com.projecthero.mod.client.ironman;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuitPoses;
import com.projecthero.mod.ironman.suit.IronManSuits;
import com.projecthero.mod.ironman.suit.SuitShed;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.Rotations;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;

/** v0.18.11: draws the plates of armour that has just been taken off on their way into the pack ({@link SuitShed}), on an armour stand standing as he does. */
final class SuitShedLayer {
	private static final EquipmentSlot[] SLOTS = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
	private static final ArmorItem.Type[] TYPES = { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS };
	/** The stand, made anew for each level (nothing else holds on to it). */
	private static ArmorStand stand;

	private SuitShedLayer() {
	}

	/** Leaving a world: lets go of it. */
	static void clear() {
		stand = null;
	}

	static void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, PlayerModel<AbstractClientPlayer> model, float partial) {
		SuitShed shed = player.getAttachedOrElse(ModAttachments.IRON_MAN_SHED, SuitShed.NONE);
		if (shed.mask() == 0) {
			return;
		}
		float age = player.level().getGameTime() - shed.start() + partial;
		IronManSuit suit = IronManSuits.byId(shed.suit());
		if (age < 0f || age >= shed.total() || suit == null) {
			return;
		}
		if (stand == null || stand.level() != player.level()) {
			stand = new ArmorStand(player.level(), 0, 0, 0);
			stand.setInvisible(true); // only the armour shows
			stand.setNoBasePlate(true);
			stand.setShowArms(true);
			stand.setNoGravity(true);
		}
		for (int i = 0; i < 4; i++) {
			// (a slot that is filled again shows what is worn there now)
			var item = (shed.mask() & 1 << i) != 0 && player.getItemBySlot(SLOTS[i]).isEmpty() ? suit.armor(TYPES[i]) : null;
			ItemStack want = item == null ? ItemStack.EMPTY : new ItemStack(item);
			if (!ItemStack.isSameItem(stand.getItemBySlot(SLOTS[i]), want)) {
				stand.setItemSlot(SLOTS[i], want);
			}
		}
		float[] key = new float[IronManSuitPoses.SIZE];
		key[IronManSuitPoses.HX] = model.head.xRot;
		key[IronManSuitPoses.HY] = model.head.yRot;
		key[IronManSuitPoses.RAX] = model.rightArm.xRot;
		key[IronManSuitPoses.RAY] = model.rightArm.yRot;
		key[IronManSuitPoses.RAZ] = model.rightArm.zRot;
		key[IronManSuitPoses.LAX] = model.leftArm.xRot;
		key[IronManSuitPoses.LAY] = model.leftArm.yRot;
		key[IronManSuitPoses.LAZ] = model.leftArm.zRot;
		key[IronManSuitPoses.RLX] = model.rightLeg.xRot;
		key[IronManSuitPoses.RLZ] = model.rightLeg.zRot;
		key[IronManSuitPoses.LLX] = model.leftLeg.xRot;
		key[IronManSuitPoses.LLZ] = model.leftLeg.zRot;
		stand.setHeadPose(turn(model.head));
		stand.setBodyPose(new Rotations(0f, 0f, 0f));
		stand.setRightArmPose(turn(model.rightArm));
		stand.setLeftArmPose(turn(model.leftArm));
		stand.setRightLegPose(turn(model.rightLeg));
		stand.setLeftLegPose(turn(model.leftLeg));

		var dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
		IronManPlates.Choreo was = IronManPlates.stand;
		float integrity = IronManBattleDamage.renderingIntegrity;
		boolean dark = IronManSentryClient.dark;
		pose.pushPose();
		// out of the model's upside-down space into a stand's own: feet at the origin, y up, looking the same way
		pose.translate(0f, 1.501f, 0f);
		pose.scale(-1f, -1f, 1f);
		pose.mulPose(Axis.YP.rotationDegrees(180f));
		dispatcher.setRenderShadow(false);
		IronManPlates.stand = new SuitFilmPlates.Solid(new SuitShed.Moment(shed, age, key), null);
		IronManBattleDamage.renderingIntegrity = shed.integrity();
		IronManSentryClient.dark = true; // its lights are out
		try {
			dispatcher.render(stand, 0.0, 0.0, 0.0, 0.0f, partial, pose, buffers, light);
		} finally {
			IronManPlates.stand = was;
			IronManBattleDamage.renderingIntegrity = integrity;
			IronManSentryClient.dark = dark;
			dispatcher.setRenderShadow(true);
			pose.popPose();
		}
	}

	private static Rotations turn(ModelPart p) {
		return new Rotations(p.xRot * Mth.RAD_TO_DEG, p.yRot * Mth.RAD_TO_DEG, p.zRot * Mth.RAD_TO_DEG);
	}
}
