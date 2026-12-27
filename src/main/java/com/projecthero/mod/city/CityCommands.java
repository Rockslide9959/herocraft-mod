package com.projecthero.mod.city;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

/**
 * v0.16.2 City part B: {@code /projecthero city ...} (ops). {@code status} shows the City you stand in;
 * {@code repair} sends a worker now (no delay, any time of day); {@code optout <radius>} / {@code reset <radius>} mark or
 * clear player-renovated cells around you; {@code sweep} diffs your chunk against the blueprint now.
 */
public final class CityCommands {
	private CityCommands() {
	}

	public static LiteralArgumentBuilder<CommandSourceStack> build() {
		return Commands.literal("city")
				.requires(s -> s.hasPermission(2))
				.then(Commands.literal("status").executes(CityCommands::status))
				.then(Commands.literal("repair").executes(CityCommands::repairNow))
				.then(Commands.literal("sweep").executes(CityCommands::sweepHere))
				.then(com.projecthero.mod.city.lair.LairCommands.build())
				.then(com.projecthero.mod.city.attack.CityAttacks.command())
				.then(Commands.literal("optout").then(Commands.argument("radius", IntegerArgumentType.integer(0, 64))
						.executes(c -> mark(c, true))))
				.then(Commands.literal("reset").then(Commands.argument("radius", IntegerArgumentType.integer(0, 64))
						.executes(c -> mark(c, false))));
	}

	private static CityArea here(CommandContext<CommandSourceStack> c) {
		ServerLevel level = c.getSource().getLevel();
		CityArea city = CityLocator.cityAround(level, BlockPos.containing(c.getSource().getPosition()));
		if (city == null) {
			c.getSource().sendFailure(Component.literal("You are not in a City."));
		}
		return city;
	}

	private static int status(CommandContext<CommandSourceStack> c) {
		CityArea city = here(c);
		if (city == null) {
			return 0;
		}
		ServerLevel level = c.getSource().getLevel();
		CitySavedData.CityRecord rec = CitySavedData.get(level).city(city.id());
		CityRepair.Stats s = CityRepair.stats(level, city);
		c.getSource().sendSuccess(() -> Component.literal("City " + city.id() + " " + city.bounds() + ": " + city.pieces().size() + " pieces, "
				+ s.blocksLeft() + " damaged blocks (" + s.groundLeft() + " ground, " + s.roadLeft() + " road, " + s.buildingLeft() + " building) in "
				+ s.areasLeft() + " areas, " + rec.optOut.size() + " renovated cells, builders " + s.buildersAlive() + "/" + s.buildersWanted() + " with "
				+ s.atWork().size() + " at work, " + s.repairsFinished() + " repairs finished, " + s.blocksRebuilt() + " blocks rebuilt"), false);
		for (CityRepair.AtWork w : s.atWork()) {
			c.getSource().sendSuccess(() -> Component.literal("  builder at " + (w.pos() == null ? "?" : w.pos().toShortString()) + ": "
					+ (w.kind() == null ? "walking" : w.kind().name().toLowerCase(java.util.Locale.ROOT)) + ", " + w.placed() + " placed"), false);
		}
		return 1;
	}

	private static int repairNow(CommandContext<CommandSourceStack> c) {
		CityArea city = here(c);
		if (city == null) {
			return 0;
		}
		ServerLevel level = c.getSource().getLevel();
		CityDamageTracker.flush(level);
		int started = CityRepair.startNow(level, city);
		CityRepair.Stats s = CityRepair.stats(level, city);
		if (s.blocksLeft() == 0) {
			c.getSource().sendFailure(Component.literal("Nothing to repair."));
			return 0;
		}
		c.getSource().sendSuccess(() -> Component.literal(s.blocksLeft() + " block(s) to repair: " + started + " more sent out, " + s.atWork().size()
				+ " builder(s) at work."), true);
		return 1;
	}

	private static int sweepHere(CommandContext<CommandSourceStack> c) {
		CityArea city = here(c);
		if (city == null) {
			return 0;
		}
		ServerLevel level = c.getSource().getLevel();
		int n = CityDamageTracker.sweepChunk(level, city, new ChunkPos(BlockPos.containing(c.getSource().getPosition())), CitySavedData.get(level),
				level.getGameTime());
		c.getSource().sendSuccess(() -> Component.literal("Sweep queued " + n + " damaged block(s) in this chunk."), false);
		return n;
	}

	private static int mark(CommandContext<CommandSourceStack> c, boolean optOut) throws CommandSyntaxException {
		CityArea city = here(c);
		if (city == null) {
			return 0;
		}
		int r = IntegerArgumentType.getInteger(c, "radius");
		ServerLevel level = c.getSource().getLevel();
		CitySavedData data = CitySavedData.get(level);
		BlockPos centre = BlockPos.containing(c.getSource().getPosition());
		int n = 0;
		for (BlockPos cell : BlockPos.betweenClosed((centre.getX() - r) >> 2, (centre.getY() - r) >> 2, (centre.getZ() - r) >> 2,
				(centre.getX() + r) >> 2, (centre.getY() + r) >> 2, (centre.getZ() + r) >> 2)) {
			BlockPos p = new BlockPos(cell.getX() << 2, cell.getY() << 2, cell.getZ() << 2);
			if (optOut) {
				data.optOut(city.id(), p);
			} else {
				data.resetCell(city.id(), p);
			}
			n++;
		}
		data.setDirty();
		int cells = n;
		c.getSource().sendSuccess(() -> Component.literal((optOut ? "Marked " : "Cleared ") + cells + " cell(s)."), true);
		return cells;
	}
}
