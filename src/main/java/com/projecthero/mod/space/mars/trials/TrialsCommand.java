package com.projecthero.mod.space.mars.trials;

import java.util.Collection;
import java.util.List;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.projecthero.mod.space.mars.api.MarsFreedom;
import com.projecthero.mod.space.mars.api.TrialMatches;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * v0.18.2 Trials of Ares. For everybody: {@code /trials} (the warden's menu from anywhere), {@code /trials join}. For operators:
 * {@code /marstrials capture|free|match|start|win|lose|champion|reset|info}.
 */
final class TrialsCommand {
	private TrialsCommand() {
	}

	static void initialize() {
		CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) -> register(dispatcher));
	}

	private interface PerPlayer {
		String run(ServerPlayer p) throws CommandSyntaxException;
	}

	private static int each(CommandContext<CommandSourceStack> c, PerPlayer what) throws CommandSyntaxException {
		Collection<ServerPlayer> players = EntityArgument.getPlayers(c, "players");
		for (ServerPlayer p : List.copyOf(players)) {
			String said = what.run(p);
			c.getSource().sendSuccess(() -> Component.literal(p.getGameProfile().getName() + ": " + said), true);
		}
		return players.size();
	}

	private static void register(CommandDispatcher<CommandSourceStack> d) {
		d.register(Commands.literal("trials").executes(c -> {
			ServerPlayer p = c.getSource().getPlayerOrException();
			TrialTeam t = Trials.teamOf(p);
			if (t == null) {
				c.getSource().sendFailure(Component.translatable("projecthero.trials.not_in"));
				return 0;
			}
			TrialsShop.open(p, t, false);
			return 1;
		}).then(Commands.literal("join").executes(c -> {
			if (Trials.joinSquad(c.getSource().getPlayerOrException())) {
				return 1;
			}
			c.getSource().sendFailure(Component.translatable("projecthero.trials.no_join"));
			return 0;
		})));

		d.register(Commands.literal("marstrials").requires(s -> s.hasPermission(2))
				.then(Commands.literal("capture").then(Commands.argument("players", EntityArgument.players()).executes(c -> each(c, p -> {
					TrialTeam t = Trials.teamOf(p) == null ? Trials.capture(p) : null;
					return t == null ? "can't be taken now" : "taken (team " + t.id + ", " + t.members.size() + " in it)";
				}))))
				.then(Commands.literal("free").then(Commands.argument("players", EntityArgument.players()).executes(c -> each(c, p -> {
					if (Trials.teamOf(p) == null) {
						return "wasn't in the Trials";
					}
					Trials.leave(p, "projecthero.trials.free.left");
					return "free";
				}))))
				.then(Commands.literal("match").then(Commands.argument("players", EntityArgument.players())
						.then(Commands.argument("match", IntegerArgumentType.integer(1, TrialMatches.COUNT)).executes(c -> each(c, p -> {
							TrialTeam t = Trials.teamOf(p);
							if (t == null || t.phase != TrialTeam.Phase.PRISON) {
								return "isn't in the prison";
							}
							t.match = IntegerArgumentType.getInteger(c, "match");
							t.losses = 0;
							Trials.changed(p.server);
							return "next match is " + t.match;
						})))))
				.then(Commands.literal("start").then(Commands.argument("players", EntityArgument.players()).executes(c -> each(c, p -> {
					TrialTeam t = Trials.teamOf(p);
					if (t == null || t.phase != TrialTeam.Phase.PRISON) {
						return "isn't in the prison";
					}
					Trials.startNow(p.server, t);
					return "match " + t.match + " starts";
				}))))
				.then(Commands.literal("win").then(Commands.argument("players", EntityArgument.players()).executes(c -> each(c, p -> end(p, true)))))
				.then(Commands.literal("lose").then(Commands.argument("players", EntityArgument.players()).executes(c -> each(c, p -> end(p, false)))))
				.then(Commands.literal("champion").then(Commands.argument("players", EntityArgument.players()).executes(c -> each(c, p -> {
					if (!MarsFreedom.isFree(p)) {
						p.setAttached(MarsFreedom.WINS, 1);
					}
					return Trials.enterAsChampion(p) ? "entered the harder Trials" : "can't enter now (but is a champion)";
				}))))
				.then(Commands.literal("reset").then(Commands.argument("players", EntityArgument.players()).executes(c -> each(c, p -> {
					p.removeAttached(MarsFreedom.WINS);
					return "has never won the Trials";
				}))))
				.then(Commands.literal("info").executes(c -> {
					Collection<TrialTeam> teams = TrialsData.get(c.getSource().getServer()).teams();
					for (TrialTeam t : teams) {
						c.getSource().sendSuccess(() -> Component.literal("team " + t.id + " slot " + t.slot + " " + t.phase + (t.abduction == null ? "" : "/" + t.abduction.stage)
								+ " match " + t.match + " losses " + t.losses + " crowd " + (int) t.crowd + ": " + t.members.values().stream().map(m -> m.name).toList()), false);
					}
					return teams.size();
				})));
	}

	private static String end(ServerPlayer p, boolean won) {
		TrialTeam t = Trials.teamOf(p);
		if (t == null || t.run == null || t.phase != TrialTeam.Phase.FIGHT) {
			return "isn't in a match";
		}
		t.run.decide(won);
		return won ? "match won" : "match lost";
	}
}
