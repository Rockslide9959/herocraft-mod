package com.projecthero.mod.command;

import com.projecthero.mod.wolverine.Wolverine;
import com.projecthero.mod.wolverine.data.WolverineState;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Admin / testing commands for Wolverine: {@code /wolverine power grant [player] [bone|adamantium] | power revoke [player] |
 * tier bone|adamantium [player] | claws deploy|retract | status}. Op 2. A plain grant gives adamantium. Survival route: a Bone Claw Serum,
 * then the Adamantium Chamber.
 */
public final class WolverineCommand {
	private WolverineCommand() {
	}

	public static LiteralArgumentBuilder<CommandSourceStack> build() {
		return Commands.literal("wolverine")
				.requires(s -> s.hasPermission(2))
				.then(Commands.literal("power")
						.then(Commands.literal("grant")
								.executes(c -> grant(c, self(c), true))
								.then(Commands.literal("bone").executes(c -> grant(c, self(c), false)))
								.then(Commands.literal("adamantium").executes(c -> grant(c, self(c), true)))
								.then(Commands.argument("player", EntityArgument.player())
										.executes(c -> grant(c, EntityArgument.getPlayer(c, "player"), true))
										.then(Commands.literal("bone").executes(c -> grant(c, EntityArgument.getPlayer(c, "player"), false)))
										.then(Commands.literal("adamantium").executes(c -> grant(c, EntityArgument.getPlayer(c, "player"), true)))))
						.then(Commands.literal("revoke")
								.executes(c -> revoke(c, self(c)))
								.then(Commands.argument("player", EntityArgument.player())
										.executes(c -> revoke(c, EntityArgument.getPlayer(c, "player"))))))
				.then(Commands.literal("tier")
						.then(tier("bone", false))
						.then(tier("adamantium", true)))
				.then(Commands.literal("claws")
						.then(Commands.literal("deploy").executes(c -> {
							Wolverine.setClaws(self(c), true);
							return 1;
						}))
						.then(Commands.literal("retract").executes(c -> {
							Wolverine.setClaws(self(c), false);
							return 1;
						})))
				.then(Commands.literal("status").executes(c -> status(c, self(c))));
	}

	private static LiteralArgumentBuilder<CommandSourceStack> tier(String name, boolean adamantium) {
		return Commands.literal(name).executes(c -> setTier(c, self(c), adamantium))
				.then(Commands.argument("player", EntityArgument.player()).executes(c -> setTier(c, EntityArgument.getPlayer(c, "player"), adamantium)));
	}

	private static int setTier(CommandContext<CommandSourceStack> c, ServerPlayer target, boolean adamantium) {
		String name = target.getGameProfile().getName();
		if (!Wolverine.setTier(target, adamantium)) {
			c.getSource().sendFailure(Component.literal(name + (Wolverine.hasPower(target) ? " already has those claws" : " is not Wolverine")));
			return 0;
		}
		c.getSource().sendSuccess(() -> Component.literal("Gave " + name + (adamantium ? " adamantium claws" : " bone claws")), true);
		return 1;
	}

	public static int grant(CommandContext<CommandSourceStack> c, ServerPlayer target, boolean adamantium) {
		String name = target.getGameProfile().getName();
		if (!Wolverine.grant(target, adamantium)) {
			c.getSource().sendFailure(Component.literal(name + (Wolverine.hasPower(target) ? " is already Wolverine" : " could not become Wolverine")));
			return 0;
		}
		c.getSource().sendSuccess(() -> Component.literal("Made " + name + " Wolverine with " + (adamantium ? "adamantium" : "bone") + " claws"), true);
		return 1;
	}

	private static int revoke(CommandContext<CommandSourceStack> c, ServerPlayer target) {
		Wolverine.revoke(target);
		c.getSource().sendSuccess(() -> Component.literal("Revoked Wolverine"), true);
		return 1;
	}

	private static int status(CommandContext<CommandSourceStack> c, ServerPlayer p) {
		WolverineState s = Wolverine.state(p);
		long now = p.level().getGameTime();
		c.getSource().sendSuccess(() -> Component.literal("Wolverine=" + s.hasPower + " tier=" + (s.adamantium() ? "adamantium" : "bone") + " claws=" + s.clawsOut
				+ " rage=" + Math.max(0, (s.rageUntil - now) / 20) + "s healingFactor=" + (int) s.healPool
				+ " nextSurge=" + (int) com.projecthero.mod.wolverine.WolverinePassives.surgeCost(s) + " surgeReady=" + com.projecthero.mod.wolverine.WolverinePassives.surgeAffordable(s)
				+ " skin=" + Math.round(s.skinRecovery * 100) + "%"), false);
		return 1;
	}

	private static ServerPlayer self(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		return c.getSource().getPlayerOrException();
	}
}
