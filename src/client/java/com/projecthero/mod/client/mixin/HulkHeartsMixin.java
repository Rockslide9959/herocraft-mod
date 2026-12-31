package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.projecthero.mod.hulk.Hulk;

import net.minecraft.client.gui.Gui;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.11: the Hulk's 500 health would be 25 rows of hearts. His hearts show the same share of two rows instead; the number is in
 * his own HUD.
 */
@Mixin(Gui.class)
public abstract class HulkHeartsMixin {
	private static final float PROJECTHERO$SHOWN = 40.0f;
	/** Not only while he is the Hulk: his health bonus leaves a moment after the change back has begun. */
	private static final float PROJECTHERO$HULK_SIZED = 400.0f;

	@WrapOperation(method = "renderPlayerHealth", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;getHealth()F"))
	private float projecthero$hulkHealth(Player player, Operation<Float> original) {
		float own = original.call(player);
		float max = player.getMaxHealth();
		return Hulk.hasPower(player) && max >= PROJECTHERO$HULK_SIZED ? own / max * PROJECTHERO$SHOWN : own;
	}

	@WrapOperation(method = "renderPlayerHealth",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;getAttributeValue(Lnet/minecraft/core/Holder;)D"))
	private double projecthero$hulkMaxHealth(Player player, Holder<Attribute> attribute, Operation<Double> original) {
		double own = original.call(player, attribute);
		return attribute == Attributes.MAX_HEALTH && own >= PROJECTHERO$HULK_SIZED && Hulk.hasPower(player) ? PROJECTHERO$SHOWN : own;
	}
}
