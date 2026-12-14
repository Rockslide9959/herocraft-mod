package com.projecthero.mod.arthur;

import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;

/**
 * v0.18.2 Arthur Pendragon: one entry point for the whole power, called once from {@code ProjectHeroMod.onInitialize}: Excalibur and
 * the Sword in the Stone, the damage rules, the lifecycle hooks, and a dropped Excalibur never becoming an item in the world (it comes
 * back to its king, {@link Arthur#auditExcalibur}); plus {@code /projecthero power tune arthur (mana <0-100> | seals <0-13> |
 * cooldowns | stage (caliburn | broken | excalibur | avalon))} (v0.18.7: the stage). The per-player tick runs from {@code AbilityRouter.serverTick}. Static state is dropped by {@code ServerStateReset}
 * through {@link #clearSessionState}.
 */
public final class ArthurMod {
	private ArthurMod() {
	}

	public static void initialize() {
		com.projecthero.mod.arthur.data.ArthurAttachments.initialize();
		ArthurItems.initialize();
		ArthurDamage.initialize();
		StoneTrial.initialize(); // v0.18.7: the Trial of the Stone
		ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
			if (entity instanceof ItemEntity item && ArthurItems.isSword(item.getItem())) { // v0.18.7: Caliburn too (the fragments stay: they go in a lake)
				item.discard();
			}
		});
		// v0.18.5: H -- into the Arthur Pendragon form and back
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playC2S().register(
				com.projecthero.mod.arthur.network.ArthurActionPayload.TYPE, com.projecthero.mod.arthur.network.ArthurActionPayload.CODEC);
		net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.registerGlobalReceiver(com.projecthero.mod.arthur.network.ArthurActionPayload.TYPE,
				(payload, context) -> context.server().execute(() -> {
					ServerPlayer p = context.player();
					// v0.18.7: the skin choice is looks only (never suppressed)
					if (payload.action() == com.projecthero.mod.arthur.network.ArthurActionPayload.Action.SKIN_HIDE || payload.action() == com.projecthero.mod.arthur.network.ArthurActionPayload.Action.SKIN_SHOW) {
						Arthur.setSkinHidden(p, payload.action() == com.projecthero.mod.arthur.network.ArthurActionPayload.Action.SKIN_HIDE);
						return;
					}
					if (Arthur.hasPower(p) && !com.projecthero.mod.hero.PowerSuppression.refuse(p, payload.action())) {
						switch (payload.action()) {
							case TOGGLE_FORM -> Arthur.toggleForm(p);
							case COMBO -> ArthurMoves.combo(p);
							default -> {
							}
						}
					}
				}));
		ServerPlayerEvents.JOIN.register(Arthur::onPlayerJoin);
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> Arthur.onPlayerRespawn(newPlayer));
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof ServerPlayer p && Arthur.hasPower(p)) {
				Arthur.clearTransient(p);
			}
		});
		ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> Arthur.clearTransient(player));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			Arthur.clearTransient(handler.getPlayer());
			Arthur.forget(handler.getPlayer().getUUID());
		});
	}

	public static void clearSessionState() {
		Arthur.clearSessionState();
		StoneTrial.clear(); // v0.18.7: attempts and wait clocks
	}

	/** {@code /projecthero power tune arthur ...} (op only). */
	public static LiteralArgumentBuilder<CommandSourceStack> command() {
		return Commands.literal("arthur")
				.requires(source -> source.hasPermission(2) && !com.projecthero.mod.hero.ReleaseGate.hidesHero(Arthur.KEY)) // v0.18.2: ReleaseGate
				.then(Commands.literal("mana")
						.then(Commands.argument("amount", FloatArgumentType.floatArg(0f, ArthurConfig.MANA_MAX))
								.executes(c -> {
									ServerPlayer player = arthur(c.getSource());
									if (player == null) {
										return 0;
									}
									float v = FloatArgumentType.getFloat(c, "amount");
									Arthur.setMana(player, v);
									c.getSource().sendSuccess(() -> Component.literal("Mana set to " + Math.round(v)), false);
									return 1;
								})))
				.then(Commands.literal("seals")
						.then(Commands.argument("count", IntegerArgumentType.integer(0, ArthurConfig.SEALS))
								.executes(c -> {
									ServerPlayer player = arthur(c.getSource());
									if (player == null) {
										return 0;
									}
									int v = IntegerArgumentType.getInteger(c, "count");
									Arthur.setSeals(player, v);
									c.getSource().sendSuccess(() -> Component.literal(v + " Seals open (they close again 30 s after the last big fight)"), false);
									return 1;
								})))
				// v0.18.7 testing: straight to a sword stage
				.then(Commands.literal("stage")
						.then(stage("caliburn", com.projecthero.mod.arthur.data.ArthurState.CALIBURN))
						.then(stage("broken", com.projecthero.mod.arthur.data.ArthurState.BROKEN))
						.then(stage("excalibur", com.projecthero.mod.arthur.data.ArthurState.EXCALIBUR))
						.then(stage("avalon", com.projecthero.mod.arthur.data.ArthurState.AVALON)))
				.then(Commands.literal("cooldowns").executes(c -> {
					ServerPlayer player = arthur(c.getSource());
					if (player == null) {
						return 0;
					}
					Arthur.clearCooldowns(player);
					c.getSource().sendSuccess(() -> Component.literal("Arthur's cooldowns cleared"), false);
					return 1;
				}));
	}

	private static LiteralArgumentBuilder<CommandSourceStack> stage(String name, int stage) {
		return Commands.literal(name).executes(c -> {
			ServerPlayer player = arthur(c.getSource());
			if (player == null) {
				return 0;
			}
			Arthur.setStage(player, stage);
			c.getSource().sendSuccess(() -> Component.literal("Arthur's sword stage set to " + name), false);
			return 1;
		});
	}

	private static ServerPlayer arthur(CommandSourceStack source) throws CommandSyntaxException {
		ServerPlayer player = source.getPlayerOrException();
		if (!Arthur.hasPower(player)) {
			source.sendFailure(Component.literal("You aren't Arthur Pendragon"));
			return null;
		}
		return player;
	}
}
