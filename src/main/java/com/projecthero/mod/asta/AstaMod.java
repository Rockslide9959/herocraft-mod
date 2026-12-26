package com.projecthero.mod.asta;

import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.projecthero.mod.asta.entity.ArchivistBoss;
import com.projecthero.mod.asta.entity.AstaSpellProjectile;
import com.projecthero.mod.asta.entity.CursedGrimoire;
import com.projecthero.mod.asta.entity.FallenMage;
import com.projecthero.mod.asta.entity.GrimoireDevil;
import com.projecthero.mod.asta.network.AstaActionPayload;
import com.projecthero.mod.asta.worldgen.GrimoireTowerStructure;
import com.projecthero.mod.combat.AntiMagic;

import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.7 Asta (Black Clover): one entry point, called once from {@code ProjectHeroMod.onInitialize}: the attachments, the swords and the
 * grimoire, the Lost Grimoire Tower, the damage rules, the Inner Devil arena, H's payload, the lifecycle hooks and the {@link AntiMagic}
 * registrations (which powers count as casters and which projectiles as spells). Plus
 * {@code /projecthero power tune asta (stamina <n> | form <base|partial|full|union> | sword <0-3> | unlock <what> | lock <what> |
 * progress <counter> <n> | cutscene awaken|union|stop | cooldowns | heart)}; v0.18.8 the unlock ladder ({@link AstaUnlocks}). The per-player tick runs from {@code AbilityRouter.serverTick}; static state is dropped by
 * {@code ServerStateReset} through {@link #clearSessionState}.
 */
public final class AstaMod {
	private AstaMod() {
	}

	public static void initialize() {
		com.projecthero.mod.asta.data.AstaAttachments.initialize();
		AstaItems.initialize();
		GrimoireTowerStructure.initialize();
		AstaDamage.initialize();
		AstaHeart.initialize();
		AstaScenes.initialize();
		registerAntiMagic();
		ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
			if (entity instanceof ItemEntity item && AstaItems.isSword(item.getItem())) {
				item.discard(); // his swords live in the grimoire
			}
		});
		PayloadTypeRegistry.playC2S().register(AstaActionPayload.TYPE, AstaActionPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(AstaActionPayload.TYPE, (payload, context) -> context.server().execute(() -> {
			ServerPlayer p = context.player();
			if (!Asta.hasPower(p) || com.projecthero.mod.hero.PowerSuppression.refuse(p, payload.action())) {
				return;
			}
			switch (payload.action()) {
				case NEXT_FORM -> Asta.nextForm(p);
				case PICK_FORM -> Asta.pickForm(p, AstaForm.of(payload.arg()));
			}
		}));
		ServerPlayerEvents.JOIN.register(p -> {
			AstaHeart.onJoin(p);
			Asta.onPlayerJoin(p);
		});
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> Asta.onPlayerRespawn(newPlayer));
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof ServerPlayer p && Asta.hasPower(p)) {
				Asta.clearTransient(p);
			}
		});
		ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> {
			if (Asta.hasPower(player)) {
				Asta.stopFlight(player);
			}
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			AstaHeart.onDisconnect(handler.getPlayer());
			if (Asta.hasPower(handler.getPlayer())) {
				Asta.clearTransient(handler.getPlayer());
			}
			Asta.forget(handler.getPlayer().getUUID());
		});
	}

	/** Who counts as a caster and what counts as a spell, for Asta's parry, Demon-Dweller and the Black forms' magic resistance. */
	private static void registerAntiMagic() {
		AntiMagic.registerCaster(e -> e instanceof Player p && (com.projecthero.mod.doctorfate.DoctorFate.hasPower(p)
				|| com.projecthero.mod.raven.Raven.hasPower(p) || com.projecthero.mod.shazam.Shazam.hasPower(p)
				|| com.projecthero.mod.adamwarlock.AdamWarlock.hasPower(p)
				|| com.projecthero.mod.doomarmour.DoomArmour.worn(p) && com.projecthero.mod.doomarmour.DoomArmour.sorcery(p)));
		AntiMagic.registerCaster(e -> e instanceof FallenMage || e instanceof ArchivistBoss || e instanceof CursedGrimoire
				|| e instanceof GrimoireDevil || e instanceof com.projecthero.mod.doctordoom.entity.DoctorDoomEntity);
		AntiMagic.registerMagicProjectile(e -> e instanceof AstaSpellProjectile
				|| e instanceof com.projecthero.mod.doctordoom.entity.DoomProjectileEntity
				|| e instanceof com.projecthero.mod.raven.entity.DarkBoltEntity
				|| e instanceof com.projecthero.mod.darkseid.entity.EnergyProjectile
				|| e instanceof com.projecthero.mod.darkseid.entity.OmegaBeamEntity);
	}

	public static void clearSessionState() {
		Asta.clearSessionState();
		AstaHeart.clearSessionState();
	}

	/** {@code /projecthero power tune asta ...} (op only). */
	public static LiteralArgumentBuilder<CommandSourceStack> command() {
		return Commands.literal("asta")
				.requires(source -> source.hasPermission(2) && !com.projecthero.mod.hero.ReleaseGate.hidesHero(Asta.KEY))
				.then(Commands.literal("stamina")
						.then(Commands.argument("amount", FloatArgumentType.floatArg(0f, AstaConfig.STAMINA_MAX)).executes(c -> {
							ServerPlayer p = asta(c.getSource());
							if (p == null) {
								return 0;
							}
							float v = FloatArgumentType.getFloat(c, "amount");
							Asta.setStamina(p, v);
							c.getSource().sendSuccess(() -> Component.literal("Stamina set to " + Math.round(v)), false);
							return 1;
						})))
				.then(Commands.literal("form")
						.then(form("base", AstaForm.BASE))
						.then(form("partial", AstaForm.BLACK_PARTIAL))
						.then(form("full", AstaForm.BLACK_FULL))
						.then(form("union", AstaForm.DEVIL_UNION)))
				.then(Commands.literal("sword")
						.then(Commands.argument("index", IntegerArgumentType.integer(0, AstaSword.values().length - 1)).executes(c -> {
							ServerPlayer p = asta(c.getSource());
							if (p == null) {
								return 0;
							}
							AstaSword w = AstaSword.of(IntegerArgumentType.getInteger(c, "index"));
							Asta.setSword(p, w);
							c.getSource().sendSuccess(() -> Component.translatable(w.nameKey()), false);
							return 1;
						})))
				.then(unlockCommand("unlock", true))
				.then(unlockCommand("lock", false))
				.then(Commands.literal("progress")
						.then(progress("kills"))
						.then(progress("cancels"))
						.then(progress("anti_magic"))
						.then(progress("parries"))
						.then(progress("black_seconds"))
						.then(progress("evolved_seconds")))
				.then(Commands.literal("cutscene")
						.then(Commands.literal("awaken").executes(c -> {
							ServerPlayer p = asta(c.getSource());
							return p != null && AstaScenes.awaken(p) ? 1 : 0;
						}))
						.then(Commands.literal("union").executes(c -> {
							ServerPlayer p = asta(c.getSource());
							return p != null && AstaScenes.union(p) ? 1 : 0;
						}))
						.then(Commands.literal("stop").executes(c -> {
							ServerPlayer p = asta(c.getSource());
							if (p != null) {
								com.projecthero.mod.cinematic.Cinematics.stop(p);
							}
							return 1;
						})))
				.then(Commands.literal("heart").executes(c -> {
					ServerPlayer p = asta(c.getSource());
					if (p == null) {
						return 0;
					}
					boolean ok = AstaHeart.begin(p);
					c.getSource().sendSuccess(() -> Component.literal(ok ? "Into the Inner Devil fight" : "Can't start the Inner Devil fight here"), false);
					return ok ? 1 : 0;
				}))
				.then(Commands.literal("cooldowns").executes(c -> {
					ServerPlayer p = asta(c.getSource());
					if (p == null) {
						return 0;
					}
					Asta.clearCooldowns(p);
					c.getSource().sendSuccess(() -> Component.literal("Asta's cooldowns cleared"), false);
					return 1;
				}));
	}

	private static final String[] UNLOCK_NAMES = { "black", "evolved", "union", "dweller", "destroyer", "katana", "all" };

	/**
	 * v0.18.8 {@code unlock <what>} / {@code lock <what>}: a form (black, evolved, union) or a sword (dweller, destroyer, katana), or all.
	 * Unlocking the Black Form or Devil Union plays its cutscene every time (the Saiyan's God / Blue pattern); the rest are given at once
	 * with their short moment.
	 */
	private static LiteralArgumentBuilder<CommandSourceStack> unlockCommand(String name, boolean give) {
		LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal(name);
		for (String what : UNLOCK_NAMES) {
			root.then(Commands.literal(what).executes(c -> {
				ServerPlayer p = asta(c.getSource());
				if (p == null) {
					return 0;
				}
				if (what.equals("all")) {
					for (AstaUnlocks.Unlock u : AstaUnlocks.Unlock.values()) {
						if (give) {
							AstaUnlocks.grant(p, u, false);
						} else {
							AstaUnlocks.lock(p, u);
						}
					}
				} else {
					AstaUnlocks.Unlock u = AstaUnlocks.Unlock.byId(what);
					if (give) {
						if (u == AstaUnlocks.Unlock.BLACK) {
							AstaScenes.awaken(p);
						} else if (u == AstaUnlocks.Unlock.UNION) {
							AstaUnlocks.grant(p, AstaUnlocks.Unlock.EVOLVED, false);
							AstaScenes.union(p);
						} else {
							AstaUnlocks.grant(p, u, true);
						}
					} else {
						AstaUnlocks.lock(p, u);
					}
				}
				c.getSource().sendSuccess(() -> Component.literal("Asta: " + name + "ed " + what), false);
				return 1;
			}));
		}
		return root;
	}

	/** v0.18.8 {@code progress <counter> <n>}: sets one unlock counter (times in seconds), for testing a step without grinding it. */
	private static LiteralArgumentBuilder<CommandSourceStack> progress(String counter) {
		return Commands.literal(counter).then(Commands.argument("value", IntegerArgumentType.integer(0, 100000)).executes(c -> {
			ServerPlayer p = asta(c.getSource());
			if (p == null) {
				return 0;
			}
			int v = IntegerArgumentType.getInteger(c, "value");
			com.projecthero.mod.asta.data.AstaState n = Asta.state(p).copy();
			switch (counter) {
				case "kills" -> n.kills = v;
				case "cancels" -> n.cancels = v;
				case "anti_magic" -> n.antiMagic = v;
				case "parries" -> n.parries = v;
				case "black_seconds" -> n.blackTicks = v * 20;
				default -> n.evolvedTicks = v * 20;
			}
			Asta.save(p, n);
			c.getSource().sendSuccess(() -> Component.literal("Asta " + counter + " set to " + v), false);
			return 1;
		}));
	}

	private static LiteralArgumentBuilder<CommandSourceStack> form(String name, AstaForm f) {
		return Commands.literal(name).executes(c -> {
			ServerPlayer p = asta(c.getSource());
			if (p == null) {
				return 0;
			}
			Asta.transform(p, f); // v0.18.10: through the transformation orb, like the wheel
			c.getSource().sendSuccess(() -> Component.literal("Asta's form set to " + name), false);
			return 1;
		});
	}

	private static ServerPlayer asta(CommandSourceStack source) throws CommandSyntaxException {
		ServerPlayer player = source.getPlayerOrException();
		if (!Asta.hasPower(player)) {
			source.sendFailure(Component.literal("You aren't Asta"));
			return null;
		}
		return player;
	}
}
