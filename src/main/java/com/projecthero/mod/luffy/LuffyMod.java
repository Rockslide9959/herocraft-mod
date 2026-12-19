package com.projecthero.mod.luffy;

import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.projecthero.mod.luffy.network.LuffyActionPayload;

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
 * v0.18.7 Luffy, the Gum-Gum Fruit: the one entry point, called from {@code ProjectHeroMod.onInitialize}. The per-player tick runs
 * from {@code AbilityRouter.serverTick}; static state is dropped by {@code ServerStateReset} through {@link #clearSessionState}.
 * {@code /projecthero power tune luffy (unlock <gear> | lock | stamina <n> | uses <g2> <g3> | awaken | cooldowns | gear <gear>)}.
 */
public final class LuffyMod {
	private LuffyMod() {
	}

	public static void initialize() {
		com.projecthero.mod.luffy.data.LuffyAttachments.initialize();
		LuffyItems.initialize();
		LuffyDamage.initialize();
		LuffyScenes.initialize();
		PayloadTypeRegistry.playC2S().register(LuffyActionPayload.TYPE, LuffyActionPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(LuffyActionPayload.TYPE, (payload, context) -> context.server().execute(() -> {
			ServerPlayer p = context.player();
			if (!Luffy.hasPower(p) || com.projecthero.mod.hero.PowerSuppression.refuse(p, payload.action())) {
				return;
			}
			switch (payload.action()) {
				case NEXT_GEAR -> Luffy.setGear(p, Luffy.next(p));
				case PICK_GEAR -> Luffy.setGear(p, LuffyGear.byOrdinal(payload.arg()));
				case BASE -> Luffy.setGear(p, LuffyGear.BASE);
			}
		}));
		ServerPlayerEvents.JOIN.register(Luffy::onJoin);
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> Luffy.onRespawn(newPlayer));
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof ServerPlayer p && Luffy.hasPower(p)) {
				LuffyKit.endAll(p);
			}
		});
		ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> LuffyKit.endAll(player));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			LuffyKit.endAll(handler.getPlayer());
			Luffy.forget(handler.getPlayer().getUUID());
			LuffyLook.forget(handler.getPlayer().getUUID());
		});
	}

	public static void clearSessionState() {
		Luffy.clearSessionState();
		LuffyLook.clearSessionState(); // v0.18.7 rework: the stretched-limb channel
	}

	/** {@code /projecthero power tune luffy ...} (op only). */
	public static LiteralArgumentBuilder<CommandSourceStack> command() {
		LiteralArgumentBuilder<CommandSourceStack> unlock = Commands.literal("unlock");
		LiteralArgumentBuilder<CommandSourceStack> gear = Commands.literal("gear");
		for (LuffyGear g : LuffyGear.values()) {
			if (g != LuffyGear.BASE && g != LuffyGear.GEAR2) {
				unlock.then(Commands.literal(g.key).executes(c -> {
					ServerPlayer p = luffy(c.getSource());
					if (p == null) {
						return 0;
					}
					Luffy.unlock(p, g);
					c.getSource().sendSuccess(() -> Component.literal("Unlocked " + g.key), false);
					return 1;
				}));
			}
			gear.then(Commands.literal(g.key).executes(c -> {
				ServerPlayer p = luffy(c.getSource());
				if (p == null) {
					return 0;
				}
				Luffy.setGear(p, g);
				return 1;
			}));
		}
		unlock.then(Commands.literal("all").executes(c -> {
			ServerPlayer p = luffy(c.getSource());
			if (p == null) {
				return 0;
			}
			Luffy.unlock(p, LuffyGear.GEAR5);
			c.getSource().sendSuccess(() -> Component.literal("Every Gear unlocked"), false);
			return 1;
		}));
		return Commands.literal("luffy")
				.requires(source -> source.hasPermission(2) && !com.projecthero.mod.hero.ReleaseGate.hidesHero(Luffy.KEY)) // v0.18.8: ReleaseGate
				.then(unlock)
				.then(gear)
				.then(Commands.literal("lock").executes(c -> {
					ServerPlayer p = luffy(c.getSource());
					if (p == null) {
						return 0;
					}
					Luffy.lockAll(p);
					c.getSource().sendSuccess(() -> Component.literal("Gear 3, 4 and 5 locked again"), false);
					return 1;
				}))
				.then(Commands.literal("stamina").then(Commands.argument("amount", FloatArgumentType.floatArg(0f, LuffyConfig.STAMINA_MAX)).executes(c -> {
					ServerPlayer p = luffy(c.getSource());
					if (p == null) {
						return 0;
					}
					float v = FloatArgumentType.getFloat(c, "amount");
					Luffy.setStamina(p, v);
					c.getSource().sendSuccess(() -> Component.literal("Stamina set to " + Math.round(v)), false);
					return 1;
				})))
				.then(Commands.literal("uses").then(Commands.argument("gear2", IntegerArgumentType.integer(0))
						.then(Commands.argument("gear3", IntegerArgumentType.integer(0)).executes(c -> {
							ServerPlayer p = luffy(c.getSource());
							if (p == null) {
								return 0;
							}
							Luffy.setUses(p, IntegerArgumentType.getInteger(c, "gear2"), IntegerArgumentType.getInteger(c, "gear3"));
							c.getSource().sendSuccess(() -> Component.literal("Unlock counts set"), false);
							return 1;
						}))))
				.then(Commands.literal("awaken").executes(c -> {
					ServerPlayer p = luffy(c.getSource());
					if (p == null) {
						return 0;
					}
					Luffy.edit(p, n -> n.gear5 = false);
					boolean ok = LuffyScenes.awaken(p);
					c.getSource().sendSuccess(() -> Component.literal(ok ? "The drums begin" : "Couldn't start the awakening"), false);
					return ok ? 1 : 0;
				}))
				.then(Commands.literal("cooldowns").executes(c -> {
					ServerPlayer p = luffy(c.getSource());
					if (p == null) {
						return 0;
					}
					Luffy.clearCooldowns(p);
					Luffy.edit(p, n -> n.lockoutUntil = 0L);
					Luffy.reconcile(p);
					c.getSource().sendSuccess(() -> Component.literal("Luffy's cooldowns and lockout cleared"), false);
					return 1;
				}));
	}

	private static ServerPlayer luffy(CommandSourceStack source) throws CommandSyntaxException {
		ServerPlayer p = source.getPlayerOrException();
		if (!Luffy.hasPower(p)) {
			source.sendFailure(Component.literal("You aren't Luffy (eat a Gum-Gum Fruit or /projecthero power grant luffy)"));
			return null;
		}
		return p;
	}
}
