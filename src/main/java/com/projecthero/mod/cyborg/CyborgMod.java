package com.projecthero.mod.cyborg;

import com.projecthero.mod.cyborg.network.CyborgActionPayload;
import com.projecthero.mod.cyborg.network.CyborgScanPayload;

import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.server.level.ServerPlayer;

/**
 * v0.16.5: one entry point for the whole Cyborg power, called once from {@code ProjectHeroMod.onInitialize}: the damage
 * rules, the payloads (H in, the Scan out) and the lifecycle hooks. The Mother Box itself (the Darkseid raid's item) calls
 * {@link Cyborg#grant} when used on 4 hearts or less. The per-player tick runs from {@code AbilityRouter.serverTick};
 * static state is dropped by {@code ServerStateReset} through {@link #clearSessionState}.
 */
public final class CyborgMod {
	private CyborgMod() {
	}

	public static void initialize() {
		com.projecthero.mod.cyborg.block.CyborgBlocks.initialize();
		// v0.17.7 revamp: the crude Mother Box (item, entity) and the Tool Wheel
		com.projecthero.mod.cyborg.item.CyborgItems.initialize();
		com.projecthero.mod.cyborg.entity.CyborgEntities.initialize();
		CyborgDamage.initialize();
		PayloadTypeRegistry.playC2S().register(com.projecthero.mod.cyborg.network.CyborgToolPayload.TYPE,
				com.projecthero.mod.cyborg.network.CyborgToolPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(com.projecthero.mod.cyborg.network.CyborgToolPayload.TYPE,
				(payload, context) -> context.server().execute(() -> {
					ServerPlayer p = context.player();
					if (!Cyborg.hasPower(p)) {
						return;
					}
					if (payload.tool() == com.projecthero.mod.cyborg.network.CyborgToolPayload.WHEEL_OPENED) {
						CyborgTools.wheelOpened(p);
					} else if (!com.projecthero.mod.hero.PowerSuppression.refuse(p)) {
						CyborgTools.select(p, payload.tool());
					}
				}));
		// the Welding Torch lights fires; maimed by the crude Mother Box, he can't fight or use anything
		net.fabricmc.fabric.api.event.player.UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
			if (CyborgOrigin.helpless(player)) {
				return net.minecraft.world.InteractionResult.FAIL;
			}
			return CyborgTools.useOnBlock(player, hand, hit);
		});
		net.fabricmc.fabric.api.event.player.UseItemCallback.EVENT.register((player, world, hand) -> CyborgOrigin.helpless(player)
				? net.minecraft.world.InteractionResultHolder.fail(player.getItemInHand(hand))
				: net.minecraft.world.InteractionResultHolder.pass(player.getItemInHand(hand)));
		net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> CyborgOrigin.helpless(player)
				? net.minecraft.world.InteractionResult.FAIL : net.minecraft.world.InteractionResult.PASS);
		net.fabricmc.fabric.api.event.player.AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> CyborgOrigin.helpless(player)
				? net.minecraft.world.InteractionResult.FAIL : net.minecraft.world.InteractionResult.PASS);
		net.fabricmc.fabric.api.event.player.AttackBlockCallback.EVENT.register((player, world, hand, pos, dir) -> CyborgOrigin.helpless(player)
				? net.minecraft.world.InteractionResult.FAIL : net.minecraft.world.InteractionResult.PASS);
		PayloadTypeRegistry.playC2S().register(CyborgActionPayload.TYPE, CyborgActionPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(CyborgScanPayload.TYPE, CyborgScanPayload.CODEC);
		// v0.16.5: the Boom Tube menu (Shift+V), worked like the Bifrost's
		PayloadTypeRegistry.playS2C().register(com.projecthero.mod.cyborg.network.CyborgBoomScreenPayload.TYPE,
				com.projecthero.mod.cyborg.network.CyborgBoomScreenPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(com.projecthero.mod.cyborg.network.CyborgBoomActionPayload.TYPE,
				com.projecthero.mod.cyborg.network.CyborgBoomActionPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(com.projecthero.mod.cyborg.network.CyborgBoomActionPayload.TYPE,
				(payload, context) -> context.server().execute(() -> {
					if (!com.projecthero.mod.hero.PowerSuppression.refuse(context.player())) { // v0.16.7: Erased
						CyborgBoomTube.handleAction(context.player(), payload);
					}
				}));
		ServerPlayNetworking.registerGlobalReceiver(CyborgActionPayload.TYPE, (payload, context) -> {
			ServerPlayer p = context.player();
			if (!Cyborg.hasPower(p) || com.projecthero.mod.hero.PowerSuppression.refuse(p, payload.action())) { // v0.16.7: Erased
				return;
			}
			if (payload.action() == CyborgActionPayload.Action.TOGGLE_FORM) {
				Cyborg.toggleForm(p);
			} else if (payload.action() == CyborgActionPayload.Action.SPRINT_BOOST) {
				CyborgAbilities.requestBoost(p); // v0.17.7: double-tap Left Ctrl while sprint-flying
			} else if (payload.action() == CyborgActionPayload.Action.TOGGLE_FLIGHT) {
				// v0.16.5 (user): double-tap jump in the air takes off on the jetpack / drops out of flight
				if (Cyborg.state(p).hovering || !p.onGround()) {
					CyborgAbilities.toggleHover(p);
				}
			}
		});
		ServerPlayerEvents.JOIN.register(Cyborg::onPlayerJoin);
		ServerPlayerEvents.JOIN.register(CyborgOrigin::onJoin); // v0.17.7: the crude Mother Box sequence carries on
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> Cyborg.onPlayerRespawn(newPlayer));
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> CyborgOrigin.onRespawn(newPlayer));
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof ServerPlayer p && Cyborg.hasPower(p)) {
				Cyborg.clearTransient(p);
			}
			if (entity instanceof ServerPlayer p) {
				CyborgOrigin.onDeath(p);
			}
		});
		ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> {
			Cyborg.clearTransient(player);
			CyborgOrigin.dropBox(player); // a new box turns up beside him in the new dimension
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			Cyborg.clearTransient(handler.getPlayer());
			CyborgOrigin.dropBox(handler.getPlayer());
		});
	}

	public static void clearSessionState() {
		Cyborg.clearSessionState();
	}
}
