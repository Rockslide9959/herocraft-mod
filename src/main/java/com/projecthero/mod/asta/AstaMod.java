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
 * {@code /projecthero power tune asta (stamina <n> | mastery <n> | form <base|partial|full|union> | sword <0-3> | katana | devil |
 * cooldowns | heart)}. The per-player tick runs from {@code AbilityRouter.serverTick}; static state is dropped by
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
				|| com.projecthero.mod.adamwarlock.AdamWarlock.hasPower(p)));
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
				.then(Commands.literal("mastery")
						.then(Commands.argument("amount", IntegerArgumentType.integer(0, AstaConfig.MASTERY_MAX)).executes(c -> {
							ServerPlayer p = asta(c.getSource());
							if (p == null) {
								return 0;
							}
							int v = IntegerArgumentType.getInteger(c, "amount");
							Asta.setMastery(p, v);
							c.getSource().sendSuccess(() -> Component.literal("Training set to " + v + " / " + AstaConfig.MASTERY_MAX
									+ " (Black partial " + AstaConfig.PARTIAL_MASTERY + ", katana " + AstaConfig.KATANA_MASTERY + ", Black full "
									+ AstaConfig.FULL_MASTERY + ", inner Devil " + AstaConfig.DEVIL_MASTERY + ")"), false);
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
				.then(Commands.literal("katana").executes(c -> {
					ServerPlayer p = asta(c.getSource());
					if (p == null) {
						return 0;
					}
					Asta.unlockKatana(p);
					c.getSource().sendSuccess(() -> Component.literal("Demon-Slayer Katana unlocked"), false);
					return 1;
				}))
				.then(Commands.literal("devil").executes(c -> {
					ServerPlayer p = asta(c.getSource());
					if (p == null) {
						return 0;
					}
					Asta.unlockDevilUnion(p);
					c.getSource().sendSuccess(() -> Component.literal("Devil Union unlocked (inner fight skipped)"), false);
					return 1;
				}))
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

	private static LiteralArgumentBuilder<CommandSourceStack> form(String name, AstaForm f) {
		return Commands.literal(name).executes(c -> {
			ServerPlayer p = asta(c.getSource());
			if (p == null) {
				return 0;
			}
			Asta.setForm(p, f);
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
