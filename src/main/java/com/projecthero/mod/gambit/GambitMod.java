package com.projecthero.mod.gambit;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.projecthero.mod.gambit.data.GambitAttachments;
import com.projecthero.mod.gambit.entity.GambitEntities;
import com.projecthero.mod.gambit.item.GambitSuitItem;

import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** v0.18.2 Gambit: the one entry point, called from {@code ProjectHeroMod}, and {@code /projecthero power tune gambit ...}. */
public final class GambitMod {
	private GambitMod() {
	}

	public static void initialize() {
		GambitAttachments.initialize();
		GambitEntities.initialize();
		GambitSuitItem.register();
		GambitDamage.initialize();
		com.projecthero.mod.mutant.Mutants.register(new com.projecthero.mod.mutant.Mutants.Mutant(Gambit.KEY, Gambit::hasPower, Gambit::grant, Gambit::awakeningBurst, Gambit.PINK));
		ServerPlayerEvents.JOIN.register(p -> {
			Gambit.clearTransient(p);
			GambitRoyalFlush.onJoin(p);
		});
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> Gambit.onRespawn(newPlayer));
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof ServerPlayer p) {
				Gambit.clearTransient(p);
			}
		});
		ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((p, from, to) -> Gambit.clearTransient(p));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			Gambit.clearTransient(handler.getPlayer());
			Gambit.forget(handler.getPlayer().getUUID());
		});
	}

	public static LiteralArgumentBuilder<CommandSourceStack> command() {
		return Commands.literal("gambit").requires(s -> s.hasPermission(2) && !com.projecthero.mod.hero.ReleaseGate.hidesHero(Gambit.KEY))
				.then(Commands.literal("charge").then(Commands.argument("amount", FloatArgumentType.floatArg(0f, GambitConfig.CHARGE_MAX)).executes(c -> {
					ServerPlayer p = c.getSource().getPlayerOrException();
					if (!Gambit.hasPower(p)) {
						c.getSource().sendFailure(Component.literal("You aren't Gambit"));
						return 0;
					}
					float v = FloatArgumentType.getFloat(c, "amount");
					Gambit.setCharge(p, v);
					c.getSource().sendSuccess(() -> Component.literal("Kinetic Charge set to " + Math.round(v)), false);
					return 1;
				})))
				.then(Commands.literal("royal_flush").then(Commands.argument("unlocked", BoolArgumentType.bool()).executes(c -> {
					ServerPlayer p = c.getSource().getPlayerOrException();
					boolean on = BoolArgumentType.getBool(c, "unlocked");
					if (on) {
						GambitRoyalFlush.unlock(p);
					} else {
						p.setAttached(GambitAttachments.ROYAL_FLUSH, false);
					}
					c.getSource().sendSuccess(() -> Component.literal("Royal Flush " + (on ? "unlocked" : "locked")), false);
					return 1;
				})))
				.then(Commands.literal("cooldowns").executes(c -> {
					ServerPlayer p = c.getSource().getPlayerOrException();
					Gambit.clearCooldowns(p);
					c.getSource().sendSuccess(() -> Component.literal("Gambit's cooldowns cleared"), false);
					return 1;
				}));
	}
}
