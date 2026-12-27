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
 * v0.17.7 (user, one armour system): a worn suit's integrity takes exactly the damage the wearer took. The return
 * of {@code getDamageAfterMagicAbsorb} inside {@code actuallyHurt} (LivingEntity's and Player's) is the final damage --
 * after armour, toughness, Resistance and Protection -- so the suit is worn by that amount ({@link IronManDamage#wearHull}).
 * Server players only; the hit itself is untouched, except (v0.18.11, user) in a suit a squad mate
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
				lent.wornHit(player, source, landed);
				return;
			}
			if (Nanites.worn(player) != null) { // v0.18.11 Era IV: at least 80% of it never lands, and that costs nanites
				float taken = Nanites.shrug(player, source, projecthero$beforeArmour, cir.getReturnValueF());
				if (taken != cir.getReturnValueF()) {
					cir.setReturnValue(taken);
				}
				return;
			}
			IronManDamage.wearHull(player, source, cir.getReturnValueF());
		}
	}
}
