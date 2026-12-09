package com.projecthero.mod.mixin;

import com.projecthero.mod.spin.quest.QuestHorses;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * v0.18.2: the Steel Ball Run horse of a Spin user dies without dropping its saddle and armour: it comes back wearing them. And
 * (user: "when slow dancer dies dont drop the saddle, do the same for Valkyrie and spin") the whistled horses -- Slow Dancer and
 * Valkyrie -- drop nothing at all: a new one comes saddled with every whistle, so their saddle (or leather) would be free loot.
 */
@Mixin(LivingEntity.class)
public abstract class QuestHorseDeathMixin {
	@Inject(method = "dropAllDeathLoot", at = @At("HEAD"), cancellable = true)
	private void projecthero$questHorseKeepsGear(ServerLevel level, DamageSource source, CallbackInfo ci) {
		LivingEntity self = (LivingEntity) (Object) this;
		if (QuestHorses.keepsGear(self) || com.projecthero.mod.stand.Tusk.isSlowDancer(self) || com.projecthero.mod.spin.SpinValkyrie.isWhistled(self)) {
			ci.cancel();
		}
	}
}
