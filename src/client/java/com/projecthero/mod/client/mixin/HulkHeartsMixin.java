package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.projecthero.mod.client.hulk.HulkScreen;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.12 (user: "replace his hearts with a meter style hp bar"): the Hulk's rows of hearts are not drawn, {@link HulkScreen}'s bar is,
 * in the same place. Vanilla is told he has one row, so the armour points sit right above the bar. Vanilla itself decides when health
 * shows at all (not in creative, as a spectator or with the HUD hidden). Also the green edge and the veins, under the whole HUD.
 */
@Mixin(value = Gui.class, priority = 900)
public abstract class HulkHeartsMixin {
	private static final float PROJECTHERO$ONE_ROW = 20.0f;

	@Inject(method = "renderHearts", at = @At("HEAD"), cancellable = true)
	private void projecthero$hulkHealthBar(GuiGraphics g, Player player, int x, int y, int height, int offsetHeartIndex, float maxHealth,
			int currentHealth, int displayHealth, int absorptionAmount, boolean renderHighlight, CallbackInfo ci) {
		if (HulkScreen.ownsHearts(player)) {
			HulkScreen.renderHealth(g, player, x, y, renderHighlight);
			ci.cancel();
		}
	}

	@Inject(method = "renderCameraOverlays", at = @At("TAIL"))
	private void projecthero$hulkVeins(GuiGraphics g, DeltaTracker delta, CallbackInfo ci) {
		HulkScreen.renderEdges(g);
	}

	@WrapOperation(method = "renderPlayerHealth", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;getHealth()F"))
	private float projecthero$hulkHealth(Player player, Operation<Float> original) {
		float own = original.call(player);
		return HulkScreen.ownsHearts(player) ? own / Math.max(1.0f, player.getMaxHealth()) * PROJECTHERO$ONE_ROW : own;
	}

	@WrapOperation(method = "renderPlayerHealth",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;getAttributeValue(Lnet/minecraft/core/Holder;)D"))
	private double projecthero$hulkMaxHealth(Player player, Holder<Attribute> attribute, Operation<Double> original) {
		double own = original.call(player, attribute);
		return attribute == Attributes.MAX_HEALTH && HulkScreen.ownsHearts(player) ? PROJECTHERO$ONE_ROW : own;
	}

	@WrapOperation(method = "renderPlayerHealth",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;getAbsorptionAmount()F"))
	private float projecthero$hulkAbsorption(Player player, Operation<Float> original) {
		return HulkScreen.ownsHearts(player) ? 0.0f : original.call(player);
	}
}
