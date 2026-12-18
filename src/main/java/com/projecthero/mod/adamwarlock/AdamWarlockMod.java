package com.projecthero.mod.adamwarlock;

import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.projecthero.mod.adamwarlock.network.AdamWarlockActionPayload;

import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * v0.18.2 Adam Warlock: one entry point for the whole power, called once from {@code ProjectHeroMod.onInitialize}: the Birthing Pod,
 * the damage rules (and the cocoon death save), the flight payload and the lifecycle hooks; plus {@code /projecthero power tune
 * adam_warlock (energy <0-100> | strain <0-100> | cooldowns)}. The per-player tick runs from {@code AbilityRouter.serverTick}. Static
 * state is dropped by {@code ServerStateReset} through {@link #clearSessionState}.
 */
public final class AdamWarlockMod {
	private AdamWarlockMod() {
	}

	public static void initialize() {
		com.projecthero.mod.adamwarlock.data.AdamWarlockAttachments.initialize();
		AdamWarlockPod.initialize();
		AdamWarlockDamage.initialize();
		// v0.18.7 (user: "diamond level Armour naturally"): 20 armour / 8 toughness while he holds the power
		com.projecthero.mod.combat.HeroNaturalArmour.register(AdamWarlock.KEY, AdamWarlock::hasPower);
		PayloadTypeRegistry.playC2S().register(AdamWarlockActionPayload.TYPE, AdamWarlockActionPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(com.projecthero.mod.adamwarlock.network.AdamWarlockFxPayload.TYPE,
				com.projecthero.mod.adamwarlock.network.AdamWarlockFxPayload.CODEC); // v0.18.7: the bolt / portal effects
		ServerPlayNetworking.registerGlobalReceiver(AdamWarlockActionPayload.TYPE, (payload, context) -> {
			ServerPlayer p = context.player();
			context.server().execute(() -> {
				if (payload.action() == AdamWarlockActionPayload.TOGGLE_FLIGHT && AdamWarlock.hasPower(p)) {
					AdamWarlockFlight.toggle(p);
				}
			});
		});
		ServerPlayerEvents.JOIN.register(AdamWarlock::onPlayerJoin);
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> AdamWarlock.onPlayerRespawn(newPlayer));
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof ServerPlayer p && AdamWarlock.hasPower(p)) {
				AdamWarlock.clearTransient(p);
			}
		});
		ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> AdamWarlock.clearTransient(player));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			AdamWarlock.clearTransient(handler.getPlayer());
			AdamWarlock.forget(handler.getPlayer().getUUID());
		});
	}

	public static void clearSessionState() {
		AdamWarlock.clearSessionState();
	}

	/** {@code /projecthero power tune adam_warlock ...} (op only). */
	public static LiteralArgumentBuilder<CommandSourceStack> command() {
		return Commands.literal("adam_warlock")
				.requires(source -> source.hasPermission(2) && !com.projecthero.mod.hero.ReleaseGate.hidesHero(AdamWarlock.KEY)) // v0.18.2: ReleaseGate
				.then(Commands.literal("energy")
						.then(Commands.argument("amount", FloatArgumentType.floatArg(0f, AdamWarlockConfig.ENERGY_MAX))
								.executes(c -> {
									ServerPlayer player = warlock(c.getSource());
									if (player == null) {
										return 0;
									}
									float v = FloatArgumentType.getFloat(c, "amount");
									AdamWarlock.setEnergy(player, v);
									c.getSource().sendSuccess(() -> Component.literal("Cosmic Energy set to " + Math.round(v)), false);
									return 1;
								})))
				.then(Commands.literal("strain")
						.then(Commands.argument("amount", FloatArgumentType.floatArg(0f, AdamWarlockConfig.STRAIN_MAX))
								.executes(c -> {
									ServerPlayer player = warlock(c.getSource());
									if (player == null) {
										return 0;
									}
									float v = FloatArgumentType.getFloat(c, "amount");
									AdamWarlock.setStrain(player, v);
									c.getSource().sendSuccess(() -> Component.literal("Soul Strain set to " + Math.round(v)), false);
									return 1;
								})))
				.then(Commands.literal("cooldowns").executes(c -> {
					ServerPlayer player = warlock(c.getSource());
					if (player == null) {
						return 0;
					}
					AdamWarlock.clearCooldowns(player);
					c.getSource().sendSuccess(() -> Component.literal("Adam Warlock cooldowns cleared (the cocoon too)"), false);
					return 1;
				}));
	}

	private static ServerPlayer warlock(CommandSourceStack source) throws CommandSyntaxException {
		ServerPlayer player = source.getPlayerOrException();
		if (!AdamWarlock.hasPower(player)) {
			source.sendFailure(Component.literal("You aren't Adam Warlock"));
			return null;
		}
		return player;
	}
}
