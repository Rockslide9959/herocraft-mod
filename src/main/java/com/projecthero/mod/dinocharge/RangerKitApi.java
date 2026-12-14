package com.projecthero.mod.dinocharge;

import com.projecthero.mod.hero.AbilitySlot;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;

/**
 * v0.18.7: one Ranger's keys (server side), registered in {@link RangerKits}. {@link RangerAbilityManager} routes R / G / X / Z
 * / V / C and their Shift versions here, debounced, only while the player holds this Energem and is morphed. While the Ranger
 * rides a Zord the keys go to the Zord instead ({@code Zords.handleKey}).
 */
public interface RangerKitApi {
	void handle(ServerPlayer player, AbilitySlot slot, boolean pressed, boolean shift);

	/** Every server tick while the player holds this Energem (morphed or not). */
	default void tick(ServerPlayer player) {
	}

	/** Power-down / death / logout / dimension change / revoke: end every running move. Called before the core saves. */
	default void onDetransform(ServerPlayer player) {
	}

	default float modifyIncomingDamage(ServerPlayer player, DamageSource source, float amount) {
		return amount;
	}

	/** An ordinary fall while morphed: half. */
	default float modifyFallDamage(ServerPlayer player, float amount) {
		return amount * 0.5f;
	}

	default void clearSessionState() {
	}

	default void forget(java.util.UUID id) {
	}

	/** CLIENT-SAFE: a move on this key is running (the HUD lights its box). */
	default boolean active(net.minecraft.world.entity.player.Player player, AbilitySlot slot) {
		return false;
	}

	/** The two moves on one key: [plain, shift] ability ids. */
	String[] idsOf(AbilitySlot slot);

	/** Full cooldown of a move, ticks. */
	int maxCooldown(String abilityId);
}
