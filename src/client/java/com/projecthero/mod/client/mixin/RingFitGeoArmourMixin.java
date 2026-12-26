package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projecthero.mod.client.shangchi.RingFit;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;

import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.renderer.GeoArmorRenderer;

/** v0.18.11 Shang-Chi: the same for a GeckoLib suit's arms ({@link RingFit}). */
@Mixin(GeoArmorRenderer.class)
public abstract class RingFitGeoArmourMixin<T extends Item & GeoItem> {
	@Inject(method = "renderToBuffer", at = @At("HEAD"))
	private void projecthero$ringFit(PoseStack pose, VertexConsumer buffer, int light, int overlay, int colour, CallbackInfo ci) {
		if (!RingFit.wants()) {
			return;
		}
		@SuppressWarnings("unchecked")
		GeoArmorRenderer<T> r = (GeoArmorRenderer<T>) (Object) this;
		if (r.getCurrentEntity() != RingFit.who() || r.getCurrentSlot() != EquipmentSlot.CHEST || r.getAnimatable() == null) {
			return;
		}
		ResourceLocation texture = r.getTextureLocation(r.getAnimatable());
		RingFit.note(texture, r.getRightArmBone(r.getGeoModel()), true);
		RingFit.note(texture, r.getLeftArmBone(r.getGeoModel()), false);
	}
}
