package com.projecthero.mod.city.lair;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.projecthero.mod.city.big.BigCities;
import com.projecthero.mod.city.big.CityPlan;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

/** {@code /projecthero city base ...} (ops): a base now, where they are, one beaten, one closed. */
public final class LairCommands {
	private LairCommands() {
	}

	public static LiteralArgumentBuilder<CommandSourceStack> build() {
		return Commands.literal("base")
				.then(Commands.literal("list").executes(LairCommands::list))
				.then(Commands.literal("create").executes(c -> create(c, null))
						.then(Commands.argument("kind", StringArgumentType.word()).suggests((c, b) -> SharedSuggestionProvider.suggest(java.util.Arrays.stream(LairKind.values()).map(LairKind::key), b))
								.executes(c -> create(c, LairKind.of(StringArgumentType.getString(c, "kind"))))))
				.then(Commands.literal("reveal").executes(c -> {
					Lair l = nearest(c);
					if (l == null) {
						return 0;
					}
					Lairs.reveal(c.getSource().getLevel(), l, c.getSource().getPlayerOrException());
					return 1;
				}))
				.then(Commands.literal("beat").executes(c -> end(c, false)))
				.then(Commands.literal("close").executes(c -> end(c, true)));
	}

	private static Lair nearest(CommandContext<CommandSourceStack> c) {
		BlockPos at = BlockPos.containing(c.getSource().getPosition());
		Lair l = Lairs.get(c.getSource().getLevel()).all().stream().min(java.util.Comparator.comparingDouble(o -> o.site.near().distSqr(at))).orElse(null);
		if (l == null) {
			c.getSource().sendFailure(Component.literal("There is no hidden base."));
		}
		return l;
	}

	private static int list(CommandContext<CommandSourceStack> c) {
		var all = Lairs.get(c.getSource().getLevel()).all();
		c.getSource().sendSuccess(() -> Component.literal(all.size() + " hidden base(s)."), false);
		for (Lair l : all) {
			BlockPos p = l.doorstep();
			c.getSource().sendSuccess(() -> Component.literal(" - " + l.id + " " + l.kind().key() + " " + l.state() + " at " + p.toShortString() + ", clues " + l.clues + ", guards down " + l.guardsDown + "/" + l.guards
					+ ", prisoners " + l.prisoners.size()), false);
		}
		return all.size();
	}

	private static int create(CommandContext<CommandSourceStack> c, LairKind kind) {
		ServerLevel level = c.getSource().getLevel();
		CityPlan p = BigCities.at(level, BlockPos.containing(c.getSource().getPosition()));
		if (p == null) {
			c.getSource().sendFailure(Component.literal("You are not in a big City."));
			return 0;
		}
		Lair l = Lairs.get(level).create(level, p, kind, 20);
		if (l == null) {
			c.getSource().sendFailure(Component.literal("No place for one near here (its building has to be loaded, whole, and 20 blocks away)."));
			return 0;
		}
		c.getSource().sendSuccess(() -> Component.literal("Hidden base " + l.id + ": " + l.kind().key() + " at " + l.doorstep().toShortString()), true);
		return 1;
	}

	private static int end(CommandContext<CommandSourceStack> c, boolean close) {
		Lair l = nearest(c);
		if (l == null) {
			return 0;
		}
		Lairs.get(c.getSource().getLevel()).end(c.getSource().getLevel(), l, close);
		return 1;
	}
}
