package com.projecthero.mod.server;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Map;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.DimensionArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/**
 * v0.18.2 (user) server tools, permission level 2:
 *
 * <pre>
 * /heroborder set &lt;dimension&gt; &lt;size&gt; [centerX centerZ]
 * /heroborder center &lt;dimension&gt; &lt;x&gt; &lt;z&gt;
 * /heroborder off &lt;dimension&gt;
 * /heroborder list
 *
 * /herolock lock &lt;dimension&gt; [for &lt;2d / 6h / 30m&gt; | until &lt;2026-12-25T18:00&gt;]
 * /herolock unlock &lt;dimension&gt;
 * /herolock list
 * /herolock bypass (toggle: this operator walks through locks)
 * </pre>
 */
public final class ServerRulesCommands {
	private ServerRulesCommands() {
	}

	public static void initialize() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> register(dispatcher));
	}

	static void register(CommandDispatcher<CommandSourceStack> d) {
		d.register(Commands.literal("heroborder").requires(s -> s.hasPermission(2))
				.then(Commands.literal("set").then(Commands.argument("dimension", DimensionArgument.dimension())
						.then(Commands.argument("size", DoubleArgumentType.doubleArg(1, HeroBorders.MAX_SIZE))
								.executes(c -> setBorder(c, false))
								.then(Commands.argument("centerX", DoubleArgumentType.doubleArg(-2.9999984E7, 2.9999984E7))
										.then(Commands.argument("centerZ", DoubleArgumentType.doubleArg(-2.9999984E7, 2.9999984E7))
												.executes(c -> setBorder(c, true)))))))
				.then(Commands.literal("center").then(Commands.argument("dimension", DimensionArgument.dimension())
						.then(Commands.argument("x", DoubleArgumentType.doubleArg(-2.9999984E7, 2.9999984E7))
								.then(Commands.argument("z", DoubleArgumentType.doubleArg(-2.9999984E7, 2.9999984E7))
										.executes(ServerRulesCommands::centerBorder)))))
				.then(Commands.literal("off").then(Commands.argument("dimension", DimensionArgument.dimension())
						.executes(ServerRulesCommands::borderOff)))
				.then(Commands.literal("list").executes(ServerRulesCommands::listBorders)));

		d.register(Commands.literal("herolock").requires(s -> s.hasPermission(2))
				.then(Commands.literal("lock").then(Commands.argument("dimension", DimensionArgument.dimension())
						.executes(c -> lock(c, ServerRulesData.FOREVER))
						.then(Commands.literal("for").then(Commands.argument("duration", StringArgumentType.word())
								.executes(ServerRulesCommands::lockFor)))
						.then(Commands.literal("until").then(Commands.argument("time", StringArgumentType.greedyString())
								.executes(ServerRulesCommands::lockUntil)))))
				.then(Commands.literal("unlock").then(Commands.argument("dimension", DimensionArgument.dimension())
						.executes(ServerRulesCommands::unlock)))
				.then(Commands.literal("list").executes(ServerRulesCommands::listLocks))
				.then(Commands.literal("bypass").executes(ServerRulesCommands::bypass)));
	}

	/** v0.18.2 fix: locks apply to operators too; this lets one admin through (per player, off by default, off after a restart). */
	private static int bypass(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		net.minecraft.server.level.ServerPlayer p = c.getSource().getPlayerOrException();
		boolean on = DimensionLocks.toggleBypass(p);
		c.getSource().sendSuccess(() -> Component.translatable(on ? "projecthero.server.lock.bypass_on" : "projecthero.server.lock.bypass_off")
				.withStyle(on ? ChatFormatting.GOLD : ChatFormatting.GREEN), true);
		return on ? 1 : 0;
	}

	// ---------------------------------------------------------------- borders

	private static int setBorder(CommandContext<CommandSourceStack> c, boolean withCentre) throws CommandSyntaxException {
		ServerLevel level = DimensionArgument.getDimension(c, "dimension");
		if (!HeroBorders.allowed(level.dimension())) {
			c.getSource().sendFailure(Component.translatable("projecthero.server.border.no_space"));
			return 0;
		}
		double size = DoubleArgumentType.getDouble(c, "size");
		ServerRulesData.Border old = HeroBorders.current(level);
		double x = withCentre ? DoubleArgumentType.getDouble(c, "centerX") : old != null ? old.centerX() : 0;
		double z = withCentre ? DoubleArgumentType.getDouble(c, "centerZ") : old != null ? old.centerZ() : 0;
		HeroBorders.set(level, new ServerRulesData.Border(x, z, size));
		c.getSource().sendSuccess(() -> Component.translatable("projecthero.server.border.set", ServerRulesText.dim(level.dimension()), fmt(size), fmt(x), fmt(z)), true);
		return 1;
	}

	private static int centerBorder(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		ServerLevel level = DimensionArgument.getDimension(c, "dimension");
		if (!HeroBorders.allowed(level.dimension())) {
			c.getSource().sendFailure(Component.translatable("projecthero.server.border.no_space"));
			return 0;
		}
		ServerRulesData.Border old = HeroBorders.current(level);
		if (old == null) {
			c.getSource().sendFailure(Component.translatable("projecthero.server.border.none", ServerRulesText.dim(level.dimension())));
			return 0;
		}
		double x = DoubleArgumentType.getDouble(c, "x"), z = DoubleArgumentType.getDouble(c, "z");
		HeroBorders.set(level, new ServerRulesData.Border(x, z, old.size()));
		c.getSource().sendSuccess(() -> Component.translatable("projecthero.server.border.set", ServerRulesText.dim(level.dimension()), fmt(old.size()), fmt(x), fmt(z)), true);
		return 1;
	}

	private static int borderOff(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		ServerLevel level = DimensionArgument.getDimension(c, "dimension");
		if (HeroBorders.current(level) == null) {
			c.getSource().sendFailure(Component.translatable("projecthero.server.border.none", ServerRulesText.dim(level.dimension())));
			return 0;
		}
		HeroBorders.set(level, null);
		c.getSource().sendSuccess(() -> Component.translatable("projecthero.server.border.off", ServerRulesText.dim(level.dimension())), true);
		return 1;
	}

	private static int listBorders(CommandContext<CommandSourceStack> c) {
		MinecraftServer server = c.getSource().getServer();
		int n = 0;
		c.getSource().sendSuccess(() -> Component.translatable("projecthero.server.border.list").withStyle(ChatFormatting.GOLD), false);
		for (ServerLevel level : server.getAllLevels()) {
			ServerRulesData.Border b = HeroBorders.current(level);
			if (b != null) {
				n++;
				c.getSource().sendSuccess(() -> Component.translatable("projecthero.server.border.entry", ServerRulesText.dim(level.dimension()), fmt(b.size()), fmt(b.centerX()), fmt(b.centerZ())), false);
			}
		}
		if (n == 0) {
			c.getSource().sendSuccess(() -> Component.translatable("projecthero.server.border.list_none").withStyle(ChatFormatting.GRAY), false);
		}
		c.getSource().sendSuccess(() -> Component.translatable("projecthero.server.border.space_note").withStyle(ChatFormatting.GRAY), false);
		return n;
	}

	private static String fmt(double v) {
		return v == Math.rint(v) ? String.valueOf((long) v) : String.format(java.util.Locale.ROOT, "%.1f", v);
	}

	// ---------------------------------------------------------------- locks

	private static int lockFor(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		long ms = ServerRulesText.parseDuration(StringArgumentType.getString(c, "duration"));
		if (ms <= 0) {
			c.getSource().sendFailure(Component.translatable("projecthero.server.lock.bad_duration"));
			return 0;
		}
		return lock(c, DimensionLocks.clock.getAsLong() + ms);
	}

	private static int lockUntil(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		long at = parseTime(StringArgumentType.getString(c, "time").trim());
		if (at < 0) {
			c.getSource().sendFailure(Component.translatable("projecthero.server.lock.bad_time"));
			return 0;
		}
		if (at <= DimensionLocks.clock.getAsLong()) {
			c.getSource().sendFailure(Component.translatable("projecthero.server.lock.past_time"));
			return 0;
		}
		return lock(c, at);
	}

	/** ISO date-time with or without a zone ("2026-12-25T18:00", "2026-12-25 18:00", "2026-12-25T18:00+02:00"), or a date (midnight). Server's time zone when none is given. */
	static long parseTime(String s) {
		String t = s.replace(' ', 'T');
		try {
			return OffsetDateTime.parse(t).toInstant().toEpochMilli();
		} catch (DateTimeParseException ignored) {
		}
		try {
			return ZonedDateTime.parse(t).toInstant().toEpochMilli();
		} catch (DateTimeParseException ignored) {
		}
		try {
			return Instant.parse(t).toEpochMilli();
		} catch (DateTimeParseException ignored) {
		}
		try {
			return LocalDateTime.parse(t).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
		} catch (DateTimeParseException ignored) {
		}
		try {
			return LocalDate.parse(s).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
		} catch (DateTimeParseException ignored) {
		}
		return -1;
	}

	private static int lock(CommandContext<CommandSourceStack> c, long until) throws CommandSyntaxException {
		ServerLevel level = DimensionArgument.getDimension(c, "dimension");
		if (!DimensionLocks.lockable(level.dimension())) {
			c.getSource().sendFailure(Component.translatable("projecthero.server.lock.no_overworld"));
			return 0;
		}
		DimensionLocks.lock(c.getSource().getServer(), level.dimension(), until);
		Component name = ServerRulesText.dim(level.dimension());
		if (until == ServerRulesData.FOREVER) {
			c.getSource().sendSuccess(() -> Component.translatable("projecthero.server.lock.done", name), true);
		} else {
			String when = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").format(Instant.ofEpochMilli(until).atZone(ZoneId.systemDefault()));
			c.getSource().sendSuccess(() -> Component.translatable("projecthero.server.lock.done_until", name, when,
					ServerRulesText.duration(until - DimensionLocks.clock.getAsLong())), true);
		}
		return 1;
	}

	private static int unlock(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		ServerLevel level = DimensionArgument.getDimension(c, "dimension");
		if (!DimensionLocks.unlock(c.getSource().getServer(), level.dimension())) {
			c.getSource().sendFailure(Component.translatable("projecthero.server.lock.not_locked", ServerRulesText.dim(level.dimension())));
			return 0;
		}
		c.getSource().sendSuccess(() -> Component.translatable("projecthero.server.lock.undone", ServerRulesText.dim(level.dimension())), true);
		return 1;
	}

	private static int listLocks(CommandContext<CommandSourceStack> c) {
		Map<ResourceLocation, Long> locks = ServerRulesData.get(c.getSource().getServer()).locks();
		long now = DimensionLocks.clock.getAsLong();
		c.getSource().sendSuccess(() -> Component.translatable("projecthero.server.lock.list").withStyle(ChatFormatting.GOLD), false);
		int n = 0;
		for (Map.Entry<ResourceLocation, Long> e : locks.entrySet()) {
			if (e.getValue() <= now) {
				continue; // opens on the next tick
			}
			n++;
			Component name = ServerRulesText.dim(e.getKey());
			Component line = e.getValue() == ServerRulesData.FOREVER ? Component.translatable("projecthero.server.lock.entry", name)
					: Component.translatable("projecthero.server.lock.entry_timed", name, ServerRulesText.duration(e.getValue() - now));
			c.getSource().sendSuccess(() -> line, false);
		}
		if (n == 0) {
			c.getSource().sendSuccess(() -> Component.translatable("projecthero.server.lock.list_none").withStyle(ChatFormatting.GRAY), false);
		}
		return n;
	}
}
