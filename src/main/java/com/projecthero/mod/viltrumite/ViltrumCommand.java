package com.projecthero.mod.viltrumite;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: {@code /projecthero viltrum ...} (op only), for testing:
 * <ul>
 * <li>{@code status}; {@code start} (the invasion now); {@code skip <days>}; {@code end} (everything collapses and goes back to nothing);</li>
 * <li>{@code inform} (you count as having beaten two planets); {@code scout} (the scout cutscene and fight for you, now);</li>
 * <li>{@code outpost [fortified]} (a squad lands on clear ground near you, or right here if that fails); {@code boss <kind>} (that
 * Viltrumite in front of you); {@code finale} (Thragg comes now); {@code pressure <0-100>}.</li>
 * </ul>
 */
public final class ViltrumCommand {
	private ViltrumCommand() {
	}

	public static void register(CommandDispatcher<CommandSourceStack> d) {
		d.register(Commands.literal("projecthero").requires(s -> s.hasPermission(2)).then(Commands.literal("viltrum")
				.then(Commands.literal("status").executes(ViltrumCommand::status))
				.then(Commands.literal("start").executes(c -> ok(c, ViltrumInvasion.start(level(c)) ? "The Viltrumite invasion begins." : "It is already running.")))
				.then(Commands.literal("end").executes(c -> {
					ViltrumInvasion.end(level(c));
					return ok(c, "The Viltrumite invasion was ended; every outpost is coming down.");
				}))
				.then(Commands.literal("skip").then(Commands.argument("days", IntegerArgumentType.integer(1, 60)).executes(c -> {
					ViltrumState st = ViltrumState.get(level(c));
					st.day += IntegerArgumentType.getInteger(c, "days");
					st.setDirty();
					return ok(c, "Invasion day is now " + String.format("%.1f", st.day) + ".");
				})))
				.then(Commands.literal("pressure").then(Commands.argument("percent", IntegerArgumentType.integer(0, 100)).executes(c -> {
					ViltrumState st = ViltrumState.get(level(c));
					st.pressure = IntegerArgumentType.getInteger(c, "percent");
					st.setDirty();
					return ok(c, "Pressure set to " + (int) st.pressure + "%.");
				})))
				.then(Commands.literal("inform").executes(c -> {
					ServerPlayer p = c.getSource().getPlayerOrException();
					ViltrumClears.record(p, ViltrumClears.Planet.MOON);
					ViltrumClears.record(p, ViltrumClears.Planet.MARS);
					return ok(c, "Viltrum has been informed about you (2 planets). Fly a rocket home.");
				}))
				.then(Commands.literal("scout").executes(c -> {
					ViltrumScout.sendNow(c.getSource().getPlayerOrException());
					return ok(c, "The scout is coming.");
				}))
				.then(Commands.literal("outpost").executes(c -> outpost(c, false)).then(Commands.literal("fortified").executes(c -> outpost(c, true))))
				.then(Commands.literal("finale").executes(c -> {
					ServerLevel level = level(c);
					ViltrumState st = ViltrumState.get(level);
					if (!st.stage.running()) {
						ViltrumInvasion.start(level);
					}
					ViltrumInvasion.startFinale(level, st);
					st.finaleAt = level.getGameTime() + 100;
					return ok(c, "Thragg is coming.");
				}))
				.then(Commands.literal("boss").then(Commands.argument("kind", StringArgumentType.word())
						.suggests((c, b) -> SharedSuggestionProvider.suggest(ViltrumiteMod.bosses().keySet().stream().map(k -> k.id), b)).executes(c -> {
							ViltrumKind k = ViltrumKind.byId(StringArgumentType.getString(c, "kind"));
							if (k == null || k == ViltrumKind.REGULAR) {
								c.getSource().sendFailure(Component.literal("Unknown Viltrumite."));
								return 0;
							}
							ServerPlayer p = c.getSource().getPlayerOrException();
							Vec3 at = p.position().add(Vec3.directionFromRotation(0, p.getYRot()).scale(8)).add(0, 3, 0);
							ViltrumiteBossEntity b = ViltrumInvasion.spawnNamed(p.serverLevel(), k, at);
							if (b != null && k == ViltrumKind.THRAGG) {
								b.scaleForFighters(b.countFighters(64));
							}
							return ok(c, "Summoned " + k.id + ".");
						})))));
	}

	private static int outpost(CommandContext<CommandSourceStack> c, boolean fortified) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
		ServerPlayer p = c.getSource().getPlayerOrException();
		ServerLevel level = p.serverLevel();
		ViltrumState st = ViltrumState.get(level);
		if (!st.stage.running()) {
			ViltrumInvasion.start(level);
		}
		BlockPos site = ViltrumOutposts.findSite(level, p.blockPosition(), fortified, level.random, st.outposts);
		if (site == null) {
			Vec3 ahead = p.position().add(Vec3.directionFromRotation(0, p.getYRot()).scale(16));
			site = ViltrumOutposts.siteAt(level, (int) ahead.x, (int) ahead.z, fortified, st.outposts);
		}
		if (site == null) {
			c.getSource().sendFailure(Component.literal("No clear natural ground near you for an outpost."));
			return 0;
		}
		ViltrumInvasion.landAt(level, st, site, null, fortified);
		return ok(c, "A squad lands at " + site.getX() + ", " + site.getY() + ", " + site.getZ() + ".");
	}

	private static int status(CommandContext<CommandSourceStack> c) {
		ViltrumState st = ViltrumState.get(level(c));
		StringBuilder b = new StringBuilder();
		b.append("Viltrum: ").append(st.stage).append(", day ").append(String.format("%.2f", st.day)).append(", pressure ").append(String.format("%.1f", st.pressure))
				.append("%, next squad day ").append(String.format("%.1f", st.nextSquadDay)).append(", outposts ").append(st.outposts.size())
				.append(", bosses landed ").append(Integer.toBinaryString(st.bossesLanded)).append(" beaten ").append(Integer.toBinaryString(st.bossesBeaten))
				.append("\nScout: ").append(st.scout).append(", beaten ").append(st.scoutsBeaten).append(", informed ").append(st.informed.size());
		if (c.getSource().getEntity() instanceof ServerPlayer p) {
			b.append(", you: ").append(ViltrumClears.count(p.server, p.getUUID())).append(" planet(s)");
		}
		for (ViltrumState.Outpost o : st.outposts) {
			b.append("\n  outpost ").append(o.core.toShortString()).append(" r").append(ViltrumOutposts.radius(o, st.day)).append(o.hasBoss() ? " boss " + o.boss : "")
					.append(o.collapsing ? " (collapsing)" : "");
		}
		c.getSource().sendSuccess(() -> Component.literal(b.toString()), false);
		return 1;
	}

	private static ServerLevel level(CommandContext<CommandSourceStack> c) {
		return c.getSource().getServer().overworld();
	}

	private static int ok(CommandContext<CommandSourceStack> c, String msg) {
		c.getSource().sendSuccess(() -> Component.literal(msg), true);
		return 1;
	}
}
