package com.projecthero.mod.saiyan;

import java.util.Arrays;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.projecthero.mod.hero.PowerSuppression;
import com.projecthero.mod.saiyan.item.SaiyanItems;
import com.projecthero.mod.saiyan.network.SaiyanActionPayload;

import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * One entry point for the whole Saiyan power, called once from {@code ProjectHeroMod.onInitialize}: the items, the damage rules,
 * the payload, the lifecycle hooks and the op commands ({@link #command}). The per-player tick runs from
 * {@code AbilityRouter.serverTick}; static state is dropped by {@code ServerStateReset} through {@link #clearSessionState}.
 */
public final class SaiyanMod {
	private SaiyanMod() {
	}

	public static void initialize() {
		SaiyanItems.initialize();
		com.projecthero.mod.saiyan.potara.Potara.initialize(); // v0.18.2: Potara Earrings, two-player fusion
		SaiyanDamage.initialize();
		com.projecthero.mod.saiyan.ape.SaiyanApe.onTailCut = SaiyanDamage::loseTail;
		com.projecthero.mod.saiyan.beacon.KiTransmission.initialize();
		// v0.18.5: the God ritual and the Blue awakening cutscenes
		com.projecthero.mod.saiyan.scene.SaiyanScenes.init();
		PayloadTypeRegistry.playS2C().register(com.projecthero.mod.saiyan.scene.RitualRingPayload.TYPE, com.projecthero.mod.saiyan.scene.RitualRingPayload.CODEC);
		com.projecthero.mod.saiyan.scene.BlueAwakening.initialize();
		com.projecthero.mod.saiyan.scene.SceneSounds.initialize(); // v0.18.5: the cutscenes' clips
		SaiyanApeControl.initialize(); // v0.18.5: the ape's fight for control
		com.projecthero.mod.squad.SquadKnockdown.KNOCKED_DOWN.register(SaiyanApeControl::knockedDown); // v0.18.7: downed = back to Base
		com.projecthero.mod.saiyan.trial.VegetaTrial.initialize(); // v0.18.7: Saiyan Blood -> Vegeta's trial
		com.projecthero.mod.saiyan.ape.PowerBallEntity.initialize(); // v0.18.5: the thrown Power Ball, which can be shot down
		PayloadTypeRegistry.playC2S().register(SaiyanActionPayload.TYPE, SaiyanActionPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(com.projecthero.mod.saiyan.network.SaiyanPathPayload.TYPE, com.projecthero.mod.saiyan.network.SaiyanPathPayload.CODEC); // v0.18.7 path picker
		ServerPlayNetworking.registerGlobalReceiver(SaiyanActionPayload.TYPE, (payload, context) -> action(context.player(), payload));
		ServerPlayerEvents.JOIN.register(Saiyan::onPlayerJoin);
		ServerPlayerEvents.JOIN.register(SaiyanPath::onJoin); // v0.18.7: an unanswered path question asks again
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
			if (!alive) { // not the way back from the End
				Saiyan.onPlayerRespawn(newPlayer);
			} else {
				Saiyan.clearTransient(newPlayer);
			}
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof ServerPlayer p) {
				Saiyan.clearTransient(p);
			}
			Saiyan.onDeath(entity, source);
			if (source.getEntity() instanceof ServerPlayer killer && killer != entity && Saiyan.hasPower(killer)) {
				SaiyanForms.onKill(killer, entity); // v0.18.5: Full Power's 100 kills
			}
		});
		ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> Saiyan.clearTransient(player));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			Saiyan.clearTransient(handler.getPlayer());
			Saiyan.forget(handler.getPlayer().getUUID());
		});
	}

	private static void action(ServerPlayer p, SaiyanActionPayload payload) {
		if (!Saiyan.hasPower(p) || !p.isAlive()) {
			return;
		}
		if (payload.action() == SaiyanActionPayload.Action.POWER_DOWN) { // allowed even while Erased
			if (!SaiyanMoon.resist(p)) {
				SaiyanForms.powerDownByHand(p);
			}
			return;
		}
		if (payload.action() == SaiyanActionPayload.Action.TOGGLE_HAIR) {
			Saiyan.toggleHair(p);
			return;
		}
		if (payload.action() == SaiyanActionPayload.Action.SET_PATH) { // v0.18.7: the path picker (only while its question is open)
			SaiyanPath.choose(p, payload.arg());
			return;
		}
		if (payload.action() == SaiyanActionPayload.Action.SET_LOOK) { // v0.18.3: looks only, so allowed while suppressed too
			Saiyan.setLook(p, payload.arg()); // v0.18.5: every look bit (hair, tail, SSJ4 fur / sash / wristbands)
			return;
		}
		if (PowerSuppression.refuse(p, payload.action())) {
			return;
		}
		switch (payload.action()) {
			case NEXT_FORM -> SaiyanForms.pressNext(p);
			case PICK_FORM -> {
				if (payload.arg() >= 0 && payload.arg() < SaiyanForm.values().length) {
					SaiyanForms.pick(p, SaiyanForm.values()[payload.arg()]);
				}
			}
			case TOGGLE_FLIGHT -> SaiyanFlight.toggle(p);
			case APE_PULL -> SaiyanApeControl.pull(p, payload.arg() == 1 ? 1 : 0);
			case POWER_BALL -> {
				if (payload.arg() == 2) {
					com.projecthero.mod.saiyan.kit.SaiyanSpiritBomb.endForChange(p); // v0.18.5: the minigame opened while holding the Spirit Bomb
				} else {
					SaiyanApeControl.powerBall(p, payload.arg() == 1);
				}
			}
			default -> {
			}
		}
	}

	public static void clearSessionState() {
		Saiyan.clearSessionState();
	}

	/** Runs on the Saiyan who typed it; the result is the line shown back. */
	private static Command<CommandSourceStack> run(java.util.function.BiFunction<CommandContext<CommandSourceStack>, ServerPlayer, String> what) {
		return c -> {
			ServerPlayer player = c.getSource().getPlayerOrException();
			if (!Saiyan.hasPower(player)) {
				c.getSource().sendFailure(Component.literal("You are not a Saiyan"));
				return 0;
			}
			String said = what.apply(c, player);
			if (said == null) {
				return 0;
			}
			c.getSource().sendSuccess(() -> Component.literal(said), false);
			return 1;
		};
	}

	/**
	 * {@code /projecthero power tune saiyan (unlock_all | reset | form <key> | ki <n> | zenkai <0-100> | tail on|off | cutscene god|blue|stop | rest)} (op
	 * only). {@code form} enters any form at once, free; {@code rest} ends Exhausted and every cooldown.
	 */
	public static LiteralArgumentBuilder<CommandSourceStack> command() {
		return Commands.literal("saiyan")
				.requires(source -> source.hasPermission(2))
				.then(Commands.literal("unlock_all").executes(run((c, p) -> {
					SaiyanForms.unlockAll(p, true);
					return "Every Saiyan form unlocked";
				})))
				.then(Commands.literal("reset").executes(run((c, p) -> {
					SaiyanForms.unlockAll(p, false);
					Saiyan.setZenkai(p, 0);
					SaiyanMoon.setTail(p, true);
					return "Saiyan progress reset";
				})))
				.then(Commands.literal("form").then(Commands.argument("form", StringArgumentType.word())
						.suggests((c, b) -> SharedSuggestionProvider.suggest(Arrays.stream(SaiyanForm.values()).map(f -> f.key), b))
						.executes(run((c, p) -> form(p, StringArgumentType.getString(c, "form"))))))
				.then(Commands.literal("ki").then(Commands.argument("amount", FloatArgumentType.floatArg(0f, SaiyanConfig.KI_MAX + SaiyanConfig.ZENKAI_MAX))
						.executes(run((c, p) -> {
							Saiyan.setKi(p, FloatArgumentType.getFloat(c, "amount"));
							return "Ki: " + Math.round(Saiyan.ki(p)) + " / " + Math.round(Saiyan.kiMax(p));
						}))))
				.then(Commands.literal("zenkai").then(Commands.argument("bonus", IntegerArgumentType.integer(0, SaiyanConfig.ZENKAI_MAX))
						.executes(run((c, p) -> {
							Saiyan.setZenkai(p, IntegerArgumentType.getInteger(c, "bonus"));
							return "Max Ki: " + Math.round(Saiyan.kiMax(p));
						}))))
				.then(Commands.literal("tail")
						.then(Commands.literal("on").executes(run((c, p) -> {
							SaiyanMoon.setTail(p, true);
							return "Tail on";
						})))
						.then(Commands.literal("off").executes(run((c, p) -> {
							SaiyanMoon.setTail(p, false);
							return "Tail off (it grows back in a day)";
						}))))
				// v0.18.5: watch the two cutscenes (op test tools, not in the Guidebook). god: the ritual with no helpers needed; blue: the
				// awakening without a boss. Each unlocks its form at the end, as the real thing does.
				.then(Commands.literal("cutscene")
						.then(Commands.literal("god").executes(run((c, p) -> {
							if (!SaiyanForms.has(p, SaiyanForms.SSJ)) {
								SaiyanForms.unlock(p, SaiyanForms.SSJ, null);
							}
							return com.projecthero.mod.saiyan.scene.GodRitual.play(p, p.position().add(p.getLookAngle().multiply(4, 0, 4)), java.util.List.of(), null)
									? "Playing the Super Saiyan God ritual" : "Already in a cutscene";
						})))
						.then(Commands.literal("blue").executes(run((c, p) -> {
							SaiyanForms.unlock(p, SaiyanForms.SSG, null);
							return com.projecthero.mod.saiyan.scene.BlueAwakening.play(p, p.position().add(p.getLookAngle().multiply(8, 0, 8)))
									? "Playing the Super Saiyan Blue awakening" : "Already in a cutscene";
						})))
						.then(Commands.literal("stop").executes(run((c, p) -> {
							boolean was = com.projecthero.mod.cinematic.Cinematics.playing(p);
							com.projecthero.mod.cinematic.Cinematics.stop(p);
							return was ? "Cutscene stopped" : "No cutscene playing";
						}))))
				// v0.18.5: unlock any form and play its unlock -- the cutscene every time for God and Blue, the burst and message otherwise;
				// lock takes one unlock away again (op test tools, not in the Guidebook)
				.then(Commands.literal("unlock").then(Commands.argument("form", StringArgumentType.word())
						.suggests((c, b) -> SharedSuggestionProvider.suggest(Arrays.stream(SaiyanForm.values()).filter(f -> SaiyanForms.keyOf(f) != null).map(f -> f.key), b))
						.executes(run((c, p) -> unlockForm(p, StringArgumentType.getString(c, "form"))))))
				.then(Commands.literal("lock").then(Commands.argument("form", StringArgumentType.word())
						.suggests((c, b) -> SharedSuggestionProvider.suggest(Arrays.stream(SaiyanForm.values()).filter(f -> SaiyanForms.keyOf(f) != null).map(f -> f.key), b))
						.executes(run((c, p) -> {
							SaiyanForm f = SaiyanForm.byKey(StringArgumentType.getString(c, "form"));
							return SaiyanForms.lock(p, f) ? "Locked " + f.key : f.key + " wasn't unlocked (or can't be locked)";
						}))))
				// v0.18.7 Vegeta path (op test tools): switch path at once, or open the picker again
				.then(Commands.literal("path")
						.then(Commands.literal("goku").executes(run((c, p) -> {
							SaiyanPath.set(p, false);
							return "Path: Kakarot's (Goku)";
						})))
						.then(Commands.literal("vegeta").executes(run((c, p) -> {
							SaiyanPath.set(p, true);
							return "Path: the Prince's (Vegeta)";
						})))
						.then(Commands.literal("ask").executes(run((c, p) -> {
							SaiyanPath.offer(p);
							return "Opened the path picker";
						}))))
				.then(Commands.literal("rest").executes(run((c, p) -> {
					SaiyanForms.clearExhaustion(p);
					com.projecthero.mod.saiyan.kit.SaiyanKit.resetCooldowns(p);
					Saiyan.setKi(p, Saiyan.kiMax(p));
					return "Rested: full Ki, no cooldowns";
				})));
	}

	private static String unlockForm(ServerPlayer p, String key) {
		SaiyanForm f = SaiyanForm.byKey(key);
		String k = SaiyanForms.keyOf(f);
		if (k == null) {
			return "No unlock for " + key;
		}
		if (f == SaiyanForm.SSG) {
			SaiyanForms.lock(p, SaiyanForm.SSG);
			SaiyanForms.unlock(p, SaiyanForms.SSJ, null);
			return com.projecthero.mod.saiyan.scene.GodRitual.play(p, p.position().add(p.getLookAngle().multiply(4, 0, 4)), java.util.List.of(), null)
					? "Playing the Super Saiyan God ritual (God is unlocked at its end)" : "Already in a cutscene";
		}
		if (f == SaiyanForm.SSB) {
			SaiyanForms.lock(p, SaiyanForm.SSB);
			SaiyanForms.unlock(p, SaiyanForms.SSG, null);
			return com.projecthero.mod.saiyan.scene.BlueAwakening.play(p, p.position().add(p.getLookAngle().multiply(8, 0, 8)))
					? "Playing the Super Saiyan Blue awakening (Blue is unlocked at its end)" : "Already in a cutscene";
		}
		SaiyanForms.lock(p, f); // so the burst and message play every time
		if (f == SaiyanForm.SSB_KAIOKEN || f.ultra() || f == SaiyanForm.SSB_EVOLVED || f == SaiyanForm.ULTRA_EGO) {
			SaiyanForms.unlock(p, SaiyanForms.SSB, null);
		}
		if (f == SaiyanForm.MASTERED_UI) {
			SaiyanForms.unlock(p, SaiyanForms.UI, null);
		}
		SaiyanForms.unlock(p, k, f);
		return "Unlocked " + f.key;
	}

	private static String form(ServerPlayer p, String key) {
		SaiyanForm f = SaiyanForm.byKey(key);
		if (f == SaiyanForm.BASE && !SaiyanForm.BASE.key.equalsIgnoreCase(key)) {
			return "No form called " + key;
		}
		SaiyanMoon.end(p, true, false);
		if (f.ape()) {
			return SaiyanMoon.transform(p, f) ? "Form: " + f.key : "The Great Ape is switched off, or there is no room here";
		}
		SaiyanForms.clearExhaustion(p);
		Saiyan.setKi(p, Math.max(Saiyan.ki(p), 10f)); // v0.18.5: 10 of the 100 bar
		SaiyanForms.set(p, f);
		if (f != SaiyanForm.BASE) {
			SaiyanForms.burst(p, f);
		}
		return "Form: " + f.key;
	}
}
