package com.projecthero.mod.viltrumitepower;

import com.projecthero.mod.combat.HeroNaturalArmour;
import com.projecthero.mod.combat.HeroToughness;
import com.projecthero.mod.hero.PowerSuppression;
import com.projecthero.mod.viltrumitepower.data.VpAttachments;
import com.projecthero.mod.viltrumitepower.network.VpFlightPayload;

import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.server.level.ServerPlayer;

/** v0.18.11 the Viltrumite power: its one entry point (from {@code ProjectHeroMod}). The tick runs from {@code AbilityRouter}. */
public final class VpMod {
	private VpMod() {
	}

	public static void initialize() {
		VpAttachments.initialize();
		HeroToughness.registerTier(ViltrumitePower.KEY, ViltrumitePower::takenFactor);
		HeroNaturalArmour.register(ViltrumitePower.KEY, ViltrumitePower::hasPower);
		com.projecthero.mod.dampener.PowerHooks.DAMAGE.register(VpMoves::allowDamage);
		PayloadTypeRegistry.playC2S().register(VpFlightPayload.TYPE, VpFlightPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(VpFlightPayload.TYPE, (payload, context) -> context.server().execute(() -> {
			ServerPlayer p = context.player();
			if (ViltrumitePower.hasPower(p) && p.isAlive() && !p.isSpectator() && !PowerSuppression.refuse(p)) {
				VpFlight.toggle(p);
			}
		}));
		ServerPlayerEvents.JOIN.register(ViltrumitePower::onPlayerJoin);
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> ViltrumitePower.onPlayerJoin(newPlayer));
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof ServerPlayer p && ViltrumitePower.hasPower(p)) {
				ViltrumitePower.clearTransient(p);
			}
		});
		ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((p, from, to) -> {
			if (ViltrumitePower.hasPower(p)) {
				ViltrumitePower.clearTransient(p);
			}
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			ViltrumitePower.clearTransient(handler.getPlayer());
			ViltrumitePower.forget(handler.getPlayer().getUUID());
		});
	}
}
