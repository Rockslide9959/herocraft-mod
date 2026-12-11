package com.projecthero.mod.rogue;

import java.util.function.Function;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.PowerSuppression;
import com.projecthero.mod.hero.data.ExperimentalState;
import com.projecthero.mod.mutant.MutantAwakening;
import com.projecthero.mod.mutant.Mutants;

import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** v0.18.2 Rogue: the entry point, her keys and {@code /projecthero power tune rogue (awaken | steal <id> | cooldowns)}. */
public final class RogueMod {
	/** Double-tap Space. */
	public record FlightPayload() implements CustomPacketPayload {
		public static final Type<FlightPayload> TYPE = new Type<>(ProjectHeroMod.id("rogue_flight"));
		public static final StreamCodec<RegistryFriendlyByteBuf, FlightPayload> CODEC = StreamCodec.unit(new FlightPayload());

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	private RogueMod() {
	}

	public static void initialize() {
		RogueState.initialize();
		RogueItems.initialize();
		RogueDamage.initialize();
		RogueStolenList.fill();
		RogueNet.initialize();
		RogueMemories.initialize();
		com.projecthero.mod.gambit.GambitDuo.rogue = Rogue::hasPower; // the two of them in one squad: 10% more damage each
		PayloadTypeRegistry.playC2S().register(FlightPayload.TYPE, FlightPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(FlightPayload.TYPE, (payload, c) -> {
			if (Rogue.hasPower(c.player()) && !PowerSuppression.refuse(c.player())) {
				RogueFlight.toggle(c.player());
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> RogueStolenMoves.tickChannels());
		ServerPlayerEvents.JOIN.register(p -> {
			Rogue.stopAll(p);
			if (Rogue.hasPower(p)) {
				Rogue.reconcile(p);
			}
		});
		ServerPlayerEvents.AFTER_RESPAWN.register((old, p, alive) -> {
			Rogue.stopAll(p);
			if (Rogue.hasPower(p)) {
				Rogue.reconcile(p);
				if (!alive) {
					p.setHealth(p.getMaxHealth());
				}
			}
		});
		ServerLivingEntityEvents.AFTER_DEATH.register((e, source) -> {
			if (e instanceof ServerPlayer p) {
				Rogue.stopAll(p);
				Rogue.dropStolen(p);
			}
		});
		ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((p, from, to) -> Rogue.stopAll(p));
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			Rogue.stopAll(handler.getPlayer());
			RogueMoves.forget(handler.getPlayer().getUUID());
			RogueAbsorb.forget(handler.getPlayer().getUUID());
			RogueMemories.forget(handler.getPlayer().getUUID());
		});
		Mutants.register(new Mutants.Mutant(Rogue.KEY, Rogue::hasPower, Rogue::grant, RogueMod::burst, Rogue.DRAIN));
	}

	public static void clearSessionState() {
		Rogue.clearSessionState();
		RogueStolenMoves.clearSessionState();
	}

	/** Her awakening: the life runs out of the grass around her into her hands. Nothing is really changed. */
	private static void burst(ServerLevel level, ServerPlayer p) {
		Vec3 to = p.position().add(0, 1.1, 0);
		for (int i = 0; i < 160; i++) {
			double a = p.getRandom().nextDouble() * Math.PI * 2, r = 1 + p.getRandom().nextDouble() * 6;
			Vec3 at = p.position().add(Math.cos(a) * r, 0.1, Math.sin(a) * r), v = to.subtract(at);
			level.sendParticles(MutantAwakening.dust(i % 3 == 0 ? 0xF4FFE0 : 0x6FD050, 1f), at.x, at.y, at.z, 1, 0.05, 0.1, 0.05, 0);
			level.sendParticles(ParticleTypes.HAPPY_VILLAGER, at.x, at.y, at.z, 0, v.x, v.y, v.z, 0.08);
			if (i % 4 == 0) {
				level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.DEAD_BUSH.defaultBlockState()), at.x, at.y + 0.1, at.z, 2, 0.2, 0.1, 0.2, 0.02);
			}
		}
		Rogue.sound(p, SoundEvents.SOUL_ESCAPE.value(), 2f, 0.6f);
		Rogue.sound(p, SoundEvents.WARDEN_HEARTBEAT, 1.5f, 0.8f);
		Rogue.sound(p, SoundEvents.AZALEA_LEAVES_BREAK, 1.2f, 0.5f);
	}

	// ---------------------------------------------------------------- keys

	public static boolean hasContext(ServerPlayer p) {
		ExperimentalState st = p.getAttachedOrElse(ModAttachments.EXPERIMENTAL_STATE, null);
		return Rogue.hasPower(p) && (st == null || st.activePower.isEmpty());
	}

	public static void handle(ServerPlayer p, AbilitySlot slot, boolean pressed) {
		if (!pressed) {
			RogueMoves.release(p, RogueMoves.moveFor(slot, false));
			return;
		}
		String id = RogueMoves.moveFor(slot, p.isShiftKeyDown());
		if (id != null) {
			RogueMoves.use(p, id);
		}
	}

	/** R G X Z V C without Shift; null for H and N. */
	public static String moveFor(AbilitySlot slot) {
		return RogueMoves.moveFor(slot, false);
	}

	/** For the HUD's cooldown sweep. */
	public static int maxCooldown(net.minecraft.world.entity.player.Player p, String id, String held) {
		int step = Rogue.awakened(p) ? 1 : 0;
		return switch (id) {
			case RogueMoves.HAYMAKER -> RogueConfig.PUNCH_COOLDOWN;
			case RogueMoves.DRAIN -> RogueConfig.DRAIN_COOLDOWN;
			case RogueMoves.DASH -> RogueConfig.DASH_COOLDOWN[step];
			case RogueMoves.EVADE -> step == 1 ? RogueConfig.LIFTOFF_COOLDOWN : RogueConfig.ROLL_COOLDOWN;
			case RogueMoves.SLAM -> RogueConfig.SLAM_COOLDOWN;
			case RogueMoves.ULTIMATE -> step == 1 ? RogueConfig.SURGE_COOLDOWN : RogueConfig.NOVA_COOLDOWN;
			case RogueMoves.WRECK -> RogueConfig.WRECK_COOLDOWN;
			case RogueMoves.STOLEN -> RogueSteal.cooldown(p, held);
			default -> RogueConfig.GLOVES_COOLDOWN;
		};
	}

	/** The cooldown entry of a key's move (the stolen move's is per move). */
	public static String cooldownId(net.minecraft.world.entity.player.Player p, String id) {
		return RogueMoves.STOLEN.equals(id) ? RogueSteal.cooldownKey(Rogue.held(p)) : id;
	}

	public static LiteralArgumentBuilder<CommandSourceStack> command() {
		return Commands.literal("rogue").requires(s -> s.hasPermission(2) && !com.projecthero.mod.hero.ReleaseGate.hidesHero(Rogue.KEY))
				.then(Commands.literal("awaken").executes(c -> tell(c.getSource(), p -> {
					Rogue.awaken(p);
					return "Awakened";
				})))
				.then(Commands.literal("cooldowns").executes(c -> tell(c.getSource(), p -> {
					Rogue.clearCooldowns(p);
					return "Rogue cooldowns cleared";
				})))
				.then(Commands.literal("steal").then(Commands.argument("what", StringArgumentType.greedyString())
						.suggests((c, b) -> SharedSuggestionProvider.suggest(RogueSteal.all().stream().map(RogueSteal.Stolen::id), b))
						.executes(c -> {
							String what = StringArgumentType.getString(c, "what");
							return tell(c.getSource(), p -> RogueSteal.give(p, what, "") ? "Stole " + what : "Nothing called " + what);
						})));
	}

	private static int tell(CommandSourceStack source, Function<ServerPlayer, String> f) throws CommandSyntaxException {
		ServerPlayer p = source.getPlayerOrException();
		if (!Rogue.hasPower(p)) {
			source.sendFailure(Component.literal("You aren't Rogue"));
			return 0;
		}
		String said = f.apply(p);
		source.sendSuccess(() -> Component.literal(said), false);
		return 1;
	}
}
