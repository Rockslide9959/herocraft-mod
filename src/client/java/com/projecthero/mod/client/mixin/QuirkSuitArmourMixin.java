package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projecthero.mod.quirk.item.QuirkSuitItem;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;

/**
 * v0.16.7: a Quirk hero suit piece has no vanilla armour model -- it is drawn as the costume skin on the parts it
 * covers ({@code QuirkCostumeLayer}) -- so the armour layer skips it, slot by slot (other armour still draws).
 */
@Mixin(HumanoidArmorLayer.class)
public abstract class QuirkSuitArmourMixin {
	@Inject(method = "renderArmorPiece(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/EquipmentSlot;ILnet/minecraft/client/model/HumanoidModel;)V",
			at = @At("HEAD"), cancellable = true)
	private void projecthero$skipQuirkSuit(PoseStack pose, MultiBufferSource buffers, LivingEntity entity, EquipmentSlot slot, int light,
			HumanoidModel<?> model, CallbackInfo ci) {
		if (entity.getItemBySlot(slot).getItem() instanceof QuirkSuitItem
				|| entity.getItemBySlot(slot).getItem() instanceof com.projecthero.mod.undead.item.UndeadSuitItem // v0.17.3: Undead's Suit too
				|| entity.getItemBySlot(slot).getItem() instanceof com.projecthero.mod.spin.GyroSuitItem // v0.17.4: Gyro's suit
				|| entity.getItemBySlot(slot).getItem() instanceof com.projecthero.mod.gambit.item.GambitSuitItem // v0.18.2: Gambit's suit
				|| entity.getItemBySlot(slot).getItem() instanceof com.projecthero.mod.shangchi.item.ShangOutfitItem // v0.18.11: Shang-Chi's outfit
				|| com.projecthero.mod.rogue.RogueItems.wornIn(entity, slot) // v0.18.7: Rogue's suit is a costume skin now
				|| entity.getItemBySlot(slot).getItem() instanceof com.projecthero.mod.adamwarlock.item.AdamWarlockSuitItem // v0.18.7: Adam Warlock's suit
				|| entity.getItemBySlot(slot).getItem() instanceof com.projecthero.mod.antman.item.AntManSuitItem // v0.18.11 round 10: each Ant-Man piece draws its part of the suit
				|| entity.getItemBySlot(slot).getItem() instanceof com.projecthero.mod.sentry.item.SentrySuitItem // v0.17.5: the Sentry Suit
				|| entity.getItemBySlot(slot).getItem() instanceof com.projecthero.mod.supersoldier.item.CapBattleSuitItem // v0.17.5: Cap's Battle Suit
				|| entity.getItemBySlot(slot).getItem() instanceof com.projecthero.mod.saiyan.item.SaiyanOutfitItem // v0.18.2: Goku and Vegeta outfits
				|| entity.getItemBySlot(slot).getItem() instanceof com.projecthero.mod.saiyan.potara.PotaraSuitItem // v0.18.5: the Potara fusion suit
				|| entity.getItemBySlot(slot).getItem() instanceof com.projecthero.mod.supersoldier.item.SuperSoldierArmorItem // v0.17.7: the Captain America suit
				|| com.projecthero.mod.sentry.Sentry.inTakeover(entity)) { // v0.17.5: the Void's body is all black, armour included
			ci.cancel();
		}
	}
}
