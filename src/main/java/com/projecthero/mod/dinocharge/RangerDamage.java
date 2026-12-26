package com.projecthero.mod.dinocharge;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;

/**
 * v0.18.7: the Ranger suit's damage rules (as on the Miraculous core): half fall damage while morphed, none for the landing after
 * a movement move; the kit's {@link RangerKitApi#modifyIncomingDamage} for every other hit; a Ranger riding a Zord (or inside
 * the Megazord) is never hurt -- the hit goes onto the Zord ({@code Zords.onRiderHurt}).
 */
public final class RangerDamage {
	private static final ThreadLocal<Boolean> REENTRANT = ThreadLocal.withInitial(() -> false);

	private RangerDamage() {
	}

	public static void initialize() {
		com.projecthero.mod.dampener.PowerHooks.DAMAGE.register(RangerDamage::allowDamage);
	}

	public static boolean allowDamage(LivingEntity entity, DamageSource source, float amount) {
		if (REENTRANT.get() || amount <= 0f || !(entity instanceof ServerPlayer player) || !Rangers.transformed(player)) {
			return true;
		}
		if (source.is(DamageTypes.GENERIC_KILL) || source.is(DamageTypes.FELL_OUT_OF_WORLD) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return true;
		}
		if (com.projecthero.mod.dinocharge.zord.Zords.onRiderHurt(player, source, amount)) {
			return false;
		}
		if (source.is(DamageTypeTags.IS_FALL)) {
			if (Rangers.hasSafeLanding(player)) {
				Rangers.clearSafeLanding(player);
				player.resetFallDistance();
				return false;
			}
			float half = RangerKits.of(Rangers.energem(player)).modifyFallDamage(player, amount);
			if (half > 0.01f) {
				reissue(player, source, half);
			}
			return false;
		}
		float changed = RangerKits.of(Rangers.energem(player)).modifyIncomingDamage(player, source, amount);
		if (changed == amount) {
			return true;
		}
		if (changed > 0.01f) {
			reissue(player, source, changed);
		}
		return false;
	}

	private static void reissue(ServerPlayer player, DamageSource source, float amount) {
		if (source.scalesWithDifficulty()) {
			amount = switch (player.level().getDifficulty()) {
				case HARD -> amount / 1.5f;
				case EASY -> amount >= 2f ? 2f * (amount - 1f) : amount;
				default -> amount;
			};
		}
		REENTRANT.set(true);
		try {
			player.hurt(source, amount);
		} finally {
			REENTRANT.set(false);
		}
	}
}
