package com.projecthero.mod.stand;

import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.projecthero.mod.stand.data.StandState;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * v0.17.2 admin / test commands (op only), hung off {@code /projecthero power tune}:
 * <ul>
 *   <li>{@code stand stamina <0-100>} -- sets your Stamina;</li>
 *   <li>{@code stand cooldowns} -- clears every move's cooldown;</li>
 *   <li>v0.18.2: {@code stand act <1-4> [player]} -- sets a Tusk user's Act, up (with the scene) or down, and the XP to match.</li>
 * </ul>
 * The power itself is granted like every other hero's: {@code /projecthero power grant <player> stand}.
 */
public final class StandCommand {
	private StandCommand() {
	}

	public static LiteralArgumentBuilder<CommandSourceStack> build() {
		return Commands.literal("stand")
				.requires(source -> source.hasPermission(2))
				.then(Commands.literal("stamina")
						.then(Commands.argument("amount", FloatArgumentType.floatArg(0f, StandConfig.STAMINA_MAX))
								.executes(StandCommand::stamina)))
				.then(Commands.literal("cooldowns").executes(StandCommand::cooldowns))
				.then(Commands.literal("awakening").executes(c -> {
					ServerPlayer p = c.getSource().getPlayerOrException();
					if (!Stands.holds(p, StandType.TUSK) || Stands.state(p).tuskAct != 1) {
						c.getSource().sendFailure(Component.translatable("commands.projecthero.tusk.awakening.act1"));
						return 0;
					}
					Tusk.replayAwakening(p);
					return 1;
				}))
				.then(Commands.literal("act")
						.then(Commands.argument("act", IntegerArgumentType.integer(1, 4))
								.executes(c -> act(c, c.getSource().getPlayerOrException()))
								.then(Commands.argument("player", EntityArgument.player())
										.executes(c -> act(c, EntityArgument.getPlayer(c, "player"))))));
	}

	private static int act(CommandContext<CommandSourceStack> c, ServerPlayer target) {
		if (!Stands.holds(target, StandType.TUSK)) {
			c.getSource().sendFailure(Component.translatable("commands.projecthero.tusk.act.no_tusk", target.getDisplayName()));
			return 0;
		}
		int act = IntegerArgumentType.getInteger(c, "act");
		Tusk.setAct(target, act);
		c.getSource().sendSuccess(() -> Component.translatable("commands.projecthero.tusk.act.set", target.getDisplayName(), act, Tusk.xpFor(act)), true);
		return act;
	}

	private static ServerPlayer user(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		ServerPlayer player = c.getSource().getPlayerOrException();
		if (!Stands.hasPower(player)) {
			c.getSource().sendFailure(Component.literal("You have no Stand"));
			return null;
		}
		return player;
	}

	private static int stamina(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		ServerPlayer player = user(c);
		if (player == null) {
			return 0;
		}
		float v = FloatArgumentType.getFloat(c, "amount");
		Stands.setStamina(player, v);
		c.getSource().sendSuccess(() -> Component.literal("Stamina set to " + Math.round(v)), false);
		return 1;
	}

	private static int cooldowns(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		ServerPlayer player = user(c);
		if (player == null) {
			return 0;
		}
		StandState n = Stands.state(player).copy();
		n.abilityReadyAt.clear();
		Stands.save(player, n);
		c.getSource().sendSuccess(() -> Component.literal("Stand cooldowns cleared"), false);
		return 1;
	}
}
