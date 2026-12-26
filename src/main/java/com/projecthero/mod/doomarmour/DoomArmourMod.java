package com.projecthero.mod.doomarmour;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.projecthero.mod.doomarmour.entity.DoomArmourEntities;
import com.projecthero.mod.doomarmour.item.DoomArmourItems;
import com.projecthero.mod.doomarmour.network.DoomFlightPayload;
import com.projecthero.mod.hero.PowerSuppression;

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
 * v0.18.11: Doom's Armour, one entry point (from {@code ProjectHeroMod}): the masks, the summons, the damage rules, the payload and the
 * lifecycle hooks, plus {@code /projecthero power tune doctor_doom (rank <1-4> | bars <0-100> | cooldowns)}. The per-player tick runs from
 * {@code AbilityRouter.serverTick}; {@code ServerStateReset} calls {@link #clearSessionState}.
 */
public final class DoomArmourMod {
	private DoomArmourMod() {
	}

	public static void initialize() {
		DoomArmourItems.initialize();
		DoomArmourEntities.initialize();
		DoomArmourDamage.initialize();
		PayloadTypeRegistry.playC2S().register(DoomFlightPayload.TYPE, DoomFlightPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(DoomFlightPayload.TYPE, (payload, context) -> {
			ServerPlayer p = context.player();
			if (DoomArmour.hasPower(p) && (DoomArmour.flying(p) || !PowerSuppression.refuse(p))) {
				DoomArmourFlight.toggle(p);
			}
		});
		ServerPlayerEvents.JOIN.register(DoomArmour::reconcile);
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> DoomArmour.reconcile(newPlayer));
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof ServerPlayer p && DoomArmour.hasPower(p)) {
				DoomArmour.onDeath(p);
			}
		});
		ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> DoomArmour.clearTransient(player));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> DoomArmour.clearTransient(handler.getPlayer()));
	}

	public static void clearSessionState() {
		DoomArmour.clearSessionState();
	}

	public static LiteralArgumentBuilder<CommandSourceStack> command() {
		return Commands.literal("doctor_doom").requires(s -> s.hasPermission(2))
				.then(Commands.literal("rank").then(Commands.argument("rank", IntegerArgumentType.integer(1, DoomArmourConfig.MAX_RANK)).executes(c -> {
					ServerPlayer p = c.getSource().getPlayerOrException();
					int rank = IntegerArgumentType.getInteger(c, "rank");
					return done(c.getSource(), p, "Rank " + rank, () -> DoomArmour.setRank(p, rank));
				})))
				.then(Commands.literal("bars").then(Commands.argument("amount", IntegerArgumentType.integer(0, 100)).executes(c -> {
					ServerPlayer p = c.getSource().getPlayerOrException();
					int v = IntegerArgumentType.getInteger(c, "amount");
					return done(c.getSource(), p, "Both bars at " + v, () -> {
						DoomArmour.setBar(p, false, v);
						DoomArmour.setBar(p, true, v);
					});
				})))
				.then(Commands.literal("cooldowns").executes(c -> {
					ServerPlayer p = c.getSource().getPlayerOrException();
					return done(c.getSource(), p, "Cooldowns cleared", () -> DoomArmour.clearCooldowns(p));
				}));
	}

	private static int done(CommandSourceStack source, ServerPlayer p, String text, Runnable what) {
		if (!DoomArmour.hasPower(p)) {
			source.sendFailure(Component.literal("You don't have Doom's Armour"));
			return 0;
		}
		what.run();
		source.sendSuccess(() -> Component.literal(text), false);
		return 1;
	}
}
