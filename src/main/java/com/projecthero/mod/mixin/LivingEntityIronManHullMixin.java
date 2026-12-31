package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.ironman.IronManDamage;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.SentryLend;
import com.projecthero.mod.ironman.nanite.Nanites;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/**
 * v0.18.11 (user: "make the player take the reduced damage ... and then have the armour take the full amount of damage"): the wearer takes
 * what armour, toughness, Resistance and Protection leave of a hit; the suit's integrity loses the hit as it was BEFORE all of them
 * ({@link IronManDamage#wearHull}). Both methods run once per hit inside {@code actuallyHurt}, after invulnerability frames, blocking and
 * everything that cancels a hit. Server players only; the hit itself is untouched, except (v0.18.11, user) in a suit a squad mate
 * sent: its Resistance and Protection count here, exactly where the wearer's own do.
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityIronManHullMixin {
	/** v0.18.11 Era IV: the size of the hit now being worked out, before armour. */
	@Unique
	private float projecthero$beforeArmour;

	@Inject(method = "getDamageAfterArmorAbsorb", at = @At("HEAD"))
	private void projecthero$rawHit(DamageSource source, float amount, CallbackInfoReturnable<Float> cir) {
		projecthero$beforeArmour = amount;
	}

	@Inject(method = "getDamageAfterMagicAbsorb", at = @At("RETURN"), cancellable = true)
	private void projecthero$ironManHull(DamageSource source, float amount, CallbackInfoReturnable<Float> cir) {
		if ((Object) this instanceof ServerPlayer player) {
			IronManSentryEntity lent = SentryLend.sentTo(player);
			if (lent != null) {
				float landed = lent.afterArmour(player, source, cir.getReturnValueF());
				if (landed != cir.getReturnValueF()) {
					cir.setReturnValue(landed);
				}
				lent.wornHit(player, source, projecthero$beforeArmour);
				return;
			}
			com.projecthero.mod.ironman.suit.SuitAfterDeath.hit(player); // v0.18.11: if this one kills them, the suit pays its own price
			if (Nanites.worn(player) != null) { // v0.18.11 Era IV: the whole hit costs nanites
				Nanites.pay(player, source, projecthero$beforeArmour);
				return;
			}
			IronManDamage.wearHull(player, source, projecthero$beforeArmour);
		}
	}
}
