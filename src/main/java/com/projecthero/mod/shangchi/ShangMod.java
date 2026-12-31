package com.projecthero.mod.shangchi;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.combat.HeroToughness;
import com.projecthero.mod.hero.PowerSuppression;
import com.projecthero.mod.shangchi.data.ShangAttachments;
import com.projecthero.mod.shangchi.network.ShangActionPayload;

import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.server.level.ServerPlayer;

/** v0.18.11 Shang-Chi: the one entry point of the power (from {@code ProjectHeroMod}). His tick runs from {@code AbilityRouter}. */
public final class ShangMod {
	private ShangMod() {
	}

	public static void initialize() {
		ShangAttachments.initialize();
		com.projecthero.mod.shangchi.item.TenRingsItem.initialize();
		com.projecthero.mod.shangchi.item.ShangOutfitItem.initialize();
		com.projecthero.mod.shangchi.temple.RingTempleWorldgen.initialize();
		com.projecthero.mod.shangchi.dojo.Dojo.initialize();
		HeroToughness.registerTier("shang_chi", ShangChi::damageTaken);
		com.projecthero.mod.dampener.PowerHooks.DAMAGE.register(ShangMoves::allowDamage);
		PayloadTypeRegistry.playS2C().register(com.projecthero.mod.shangchi.network.ShangFlashPayload.TYPE, com.projecthero.mod.shangchi.network.ShangFlashPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(com.projecthero.mod.shangchi.network.MasterScenePayload.TYPE, com.projecthero.mod.shangchi.network.MasterScenePayload.CODEC);
		PayloadTypeRegistry.playC2S().register(com.projecthero.mod.shangchi.network.MasterSkipPayload.TYPE, com.projecthero.mod.shangchi.network.MasterSkipPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(ShangActionPayload.TYPE, ShangActionPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(ShangActionPayload.TYPE, (payload, context) -> context.server().execute(() -> {
			ServerPlayer p = context.player();
			if (payload.action() >= ShangActionPayload.COLOUR) { // (only looks: it works whatever holds his powers back)
				RingColour.pick(p, payload.action() & 0xFFFFFF);
				com.projecthero.mod.shangchi.rings.RingHeaps.put(p);
				return;
			}
			if (!ShangAbilityManager.hasContext(p) || !p.isAlive() || p.isSpectator() || RingSky.up(p)) {
				return;
			}
			if (payload.action() == ShangActionPayload.WHEEL_OPENED) {
				ShangMoves.wheelOpened(p);
			} else if (payload.action() >= ShangActionPayload.HEIGHT) {
				RingConstructs.height(p, (payload.action() - ShangActionPayload.HEIGHT) / 100.0);
			} else if (payload.action() < RingConstructs.COUNT) {
				RingConstructs.choose(p, payload.action());
			} else if (!PowerSuppression.refuse(p) && !com.projecthero.mod.hero.AbilityRouter.keysLocked(p)) {
				switch (payload.action()) {
					case ShangActionPayload.TOGGLE -> ShangChi.toggle(p);
					case ShangActionPayload.DROP -> ShangChi.drop(p);
					case ShangActionPayload.FETCH -> ShangMoves.fetch(p);
					default -> {
					}
				}
			}
		}));
		ServerPlayNetworking.registerGlobalReceiver(com.projecthero.mod.shangchi.network.MasterSkipPayload.TYPE,
				(q, c) -> c.server().execute(() -> com.projecthero.mod.shangchi.temple.MasterScenes.skip(c.player(), q)));
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, dealt, blocked) -> {
			if (entity instanceof ServerPlayer p && ShangChi.hasPower(p)) {
				ShangMoves.fought(p);
			}
			if (source.getEntity() instanceof ServerPlayer p && p != entity && ShangChi.hasPower(p)) {
				ShangMoves.fought(p);
			}
		});
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server -> server.getPlayerList().getPlayers()
				.forEach(com.projecthero.mod.shangchi.item.ShangOutfitItem::enforce));
		ServerPlayerEvents.JOIN.register(ShangChi::onPlayerJoin);
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> ShangChi.onPlayerJoin(newPlayer));
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof ServerPlayer p && ShangChi.hasPower(p)) {
				ShangChi.clearTransient(p);
			}
		});
		ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((p, from, to) -> {
			if (ShangChi.hasPower(p)) {
				ShangChi.clearTransient(p);
			}
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			ShangChi.clearTransient(handler.getPlayer());
			com.projecthero.mod.shangchi.rings.RingHeaps.remove(handler.getPlayer());
			ShangChi.forget(handler.getPlayer().getUUID());
		});
	}

	static net.minecraft.resources.ResourceLocation id(String path) {
		return ProjectHeroMod.id(path);
	}
}
