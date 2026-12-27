package com.projecthero.mod.command;

import com.projecthero.mod.event.EventInstance;
import com.projecthero.mod.event.EventManager;
import com.projecthero.mod.event.EventSavedData;
import com.projecthero.mod.event.raid.SupervillainRaid;
import com.projecthero.mod.event.raid.SupervillainRaidStarter;
import com.projecthero.mod.event.raid.ZombieRaid;
import com.projecthero.mod.event.raid.ZombieRaidStarter;
import com.projecthero.mod.grave.GraveboundCurse;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

/**
 * v0.12.16: {@code /projecthero raid <start|end|removetimer|advancetimer> <supervillain|gravebound>}, op-only.
 *
 * <ul>
 *   <li>{@code start} begins the chosen raid where you stand, skipping its countdown.</li>
 *   <li>{@code end} force-ends every running raid of that kind (the Gravebound one also clears every curse).</li>
 *   <li>{@code removetimer} cancels the pending timer: a Supervillain raid still in its countdown is dropped,
 *       or every Gravebound Curse countdown is cleared. A raid already running is left alone.</li>
 *   <li>{@code advancetimer} finishes the pending timer now: the Supervillain countdown is skipped, or every
 *       Gravebound Curse countdown expires immediately and the raid begins.</li>
 * </ul>
 * v0.13.18: {@code darkseid} is a third raid -- see {@link DarkseidRaidCommand} for what each verb does to it, plus
 * its own {@code /projecthero raid darkseid ...} test tools.
 */
public final class RaidAdminCommand {
	private static final List<String> RAIDS = List.of("supervillain", "gravebound", "darkseid",
			"zombie_horde", "skeleton_horde", "spider_horde", // v0.14.12: the Horde blocks
			"syndicate", "carnage", // v0.14.25: the Syndicate Bust, Carnage
			"sentinel_purge", // v0.15.1: the Sentinel Purge
			"ultron", // v0.15.12: the Ultron Uprising
			"frost_giants", // v0.16.1: the Frost Giant Assault
			"galactus", // v0.16.1: Galactus: The Devourer
			"doomsday", // v0.17.2: Doomsday
			"doom", // v0.18.7: Doctor Doom's Doomsday Clock
			"incursion"); // v0.18.11: The Incursion
	private static final SuggestionProvider<CommandSourceStack> RAID_KEYS =
			(ctx, builder) -> SharedSuggestionProvider.suggest(com.projecthero.mod.doctordoom.DoctorDoom.RETIRED || com.projecthero.mod.doctordoom.DoctorDoom.held()
					? RAIDS.stream().filter(r -> !r.equals("doom")).toList() : RAIDS, builder); // v0.18.7: Doom held back (ReleaseGate)

	private RaidAdminCommand() {
	}

	public static LiteralArgumentBuilder<CommandSourceStack> build() {
		return Commands.literal("raid")
				.requires(source -> source.hasPermission(2))
				.then(verb("start", RaidAdminCommand::start))
				.then(verb("end", RaidAdminCommand::end))
				.then(verb("removetimer", RaidAdminCommand::removeTimer))
				.then(verb("advancetimer", RaidAdminCommand::advanceTimer))
				.then(verb("advance", RaidAdminCommand::advanceTimer)) // v0.16.1: a short alias for advancetimer
				.then(DarkseidRaidCommand.build());
	}

	private interface Action {
		int run(CommandContext<CommandSourceStack> c, boolean supervillain) throws CommandSyntaxException;
	}

	private static LiteralArgumentBuilder<CommandSourceStack> verb(String literal, Action action) {
		String name = literal.equals("advance") ? "advancetimer" : literal;
		return Commands.literal(literal)
				.then(Commands.argument("raid", StringArgumentType.word()).suggests(RAID_KEYS)
						// v0.17.5: operator commands are never refused by a cleared hideout's raid calm
						.executes(c -> com.projecthero.mod.hideout.HideoutCalm.bypass(() -> run(c, action, name))));
	}

	private static int run(CommandContext<CommandSourceStack> c, Action action, String name) throws CommandSyntaxException {
							String raid = StringArgumentType.getString(c, "raid");
							if (!RAIDS.contains(raid)) {
								c.getSource().sendFailure(Component.literal("Unknown raid (supervillain, gravebound, darkseid, zombie_horde, skeleton_horde, spider_horde, syndicate, carnage, sentinel_purge, ultron, frost_giants, galactus, doomsday, doom, incursion)"));
								return 0;
							}
							if (raid.equals("incursion")) {
								return com.projecthero.mod.incursion.Incursion.command(c, name);
							}
							if (raid.equals("doom")) {
								return com.projecthero.mod.doctordoom.DoctorDoom.command(c, name);
							}
							if (raid.equals("doomsday")) {
								return com.projecthero.mod.doomsday.Doomsday.command(c, name);
							}
							if (raid.equals("galactus")) {
								return com.projecthero.mod.galactus.Galactus.command(c, name);
							}
							if (raid.equals("darkseid")) {
								return DarkseidRaidCommand.verb(c, name);
							}
							if (raid.equals("frost_giants")) {
								return com.projecthero.mod.frostgiant.FrostGiants.command(c, name);
							}
							if (raid.equals("ultron")) {
								return com.projecthero.mod.ultron.Ultron.command(c, name);
							}
							if (raid.equals("sentinel_purge")) {
								return com.projecthero.mod.sentinel.SentinelPurge.command(c, name);
							}
							if (raid.equals("carnage")) {
								return com.projecthero.mod.carnage.Carnage.command(c, name);
							}
							if (raid.equals("syndicate")) {
								return com.projecthero.mod.syndicate.SyndicateCommand.verb(c, name);
							}
							if (com.projecthero.mod.horde.HordeKind.byTypeId(raid) != null) {
								return com.projecthero.mod.horde.HordeCommand.verb(c, name, com.projecthero.mod.horde.HordeKind.byTypeId(raid));
							}
							return action.run(c, raid.equals("supervillain"));
	}

	private static int start(CommandContext<CommandSourceStack> c, boolean supervillain) throws CommandSyntaxException {
		ServerPlayer player = c.getSource().getPlayerOrException();
		ServerLevel level = player.serverLevel();
		if (supervillain) {
			if (!SupervillainRaidStarter.startAt(level, player.blockPosition())) {
				c.getSource().sendFailure(Component.literal("Could not start a Supervillain Raid here (one active nearby?)."));
				return 0;
			}
			if (EventManager.at(level, player.blockPosition()) instanceof SupervillainRaid raid) {
				raid.debugSkipCountdown(level);
			}
			c.getSource().sendSuccess(() -> Component.literal("Supervillain Raid started here (countdown skipped)."), true);
			return 1;
		}
		if (!ZombieRaidStarter.start(level, player.blockPosition())) {
			c.getSource().sendFailure(Component.literal("A Gravebound Raid is already running nearby."));
			return 0;
		}
		c.getSource().sendSuccess(() -> Component.literal("Gravebound Raid started here."), true);
		return 1;
	}

	private static boolean matches(EventInstance e, boolean supervillain) {
		return supervillain ? e instanceof SupervillainRaid : e instanceof ZombieRaid;
	}

	private static int end(CommandContext<CommandSourceStack> c, boolean supervillain) {
		MinecraftServer server = c.getSource().getServer();
		int events = 0;
		for (EventInstance e : EventManager.active(server)) {
			ServerLevel level = e.dimension() == null ? null : server.getLevel(e.dimension());
			if (level == null || !matches(e, supervillain)) {
				continue;
			}
			e.abort(level);
			EventSavedData.get(level).remove(e.id());
			events++;
		}
		int curses = 0;
		if (!supervillain) {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				if (GraveboundCurse.clear(player, false)) {
					curses++;
				}
			}
		}
		final int ev = events;
		final int cu = curses;
		c.getSource().sendSuccess(() -> Component.literal("Ended " + ev + " raid(s)"
				+ (supervillain ? "." : " and cleared " + cu + " curse(s).")), true);
		return events + curses;
	}

	private static int removeTimer(CommandContext<CommandSourceStack> c, boolean supervillain) {
		MinecraftServer server = c.getSource().getServer();
		int n = 0;
		if (supervillain) {
			for (EventInstance e : EventManager.active(server)) {
				ServerLevel level = e.dimension() == null ? null : server.getLevel(e.dimension());
				if (level != null && e instanceof SupervillainRaid raid && raid.inCountdown()) {
					raid.abort(level);
					EventSavedData.get(level).remove(e.id());
					n++;
				}
			}
		} else {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				if (GraveboundCurse.clear(player, false)) {
					n++;
				}
			}
		}
		final int count = n;
		c.getSource().sendSuccess(() -> Component.literal("Removed " + count + " pending "
				+ (supervillain ? "Supervillain countdown(s)." : "Gravebound curse timer(s).")), true);
		return n;
	}

	private static int advanceTimer(CommandContext<CommandSourceStack> c, boolean supervillain) {
		MinecraftServer server = c.getSource().getServer();
		int n = 0;
		if (supervillain) {
			for (EventInstance e : EventManager.active(server)) {
				ServerLevel level = e.dimension() == null ? null : server.getLevel(e.dimension());
				if (level != null && e instanceof SupervillainRaid raid && raid.inCountdown()) {
					raid.debugSkipCountdown(level);
					n++;
				}
			}
		} else {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				if (GraveboundCurse.isCursed(player)) {
					GraveboundCurse.expireNow(player);
					n++;
				}
			}
		}
		final int count = n;
		c.getSource().sendSuccess(() -> Component.literal("Advanced " + count + " pending "
				+ (supervillain ? "Supervillain countdown(s)." : "Gravebound curse timer(s).")), true);
		return n;
	}
}
