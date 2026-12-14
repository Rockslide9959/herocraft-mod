package com.projecthero.mod.dinocharge.zord;

import com.projecthero.mod.dinocharge.Rangers;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * v0.18.7: the Zords' server hooks. Everything the client needs is synced on the entities and the Ranger state, so there are no
 * packets; this registers the operator-only test command {@code /dinozord} (summon, demo, form, split) used for filming and
 * trying the Megazord alone.
 */
public final class ZordNet {
	private ZordNet() {
	}

	public static void initialize() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registry, env) -> dispatcher.register(Commands.literal("dinozord")
				.requires(src -> src.hasPermission(2))
				.then(Commands.literal("summon").executes(ctx -> {
					ServerPlayer p = ctx.getSource().getPlayerOrException();
					Rangers.edit(p, s -> s.vals.remove(Zords.V_READY));
					return Zords.summon(p) != null ? 1 : 0;
				}))
				.then(Commands.literal("demo").executes(ctx -> {
					ServerPlayer p = ctx.getSource().getPlayerOrException();
					int n = Zords.spawnDemoZords(p);
					ctx.getSource().sendSuccess(() -> Component.literal("Spawned " + n + " demo Zords"), false);
					return n;
				}))
				.then(Commands.literal("form").executes(ctx -> {
					Zords.callFormation(ctx.getSource().getPlayerOrException());
					return 1;
				}))
				.then(Commands.literal("split").executes(ctx -> {
					MegazordEntity mz = Zords.megazordOf(ctx.getSource().getPlayerOrException());
					if (mz != null) {
						Zords.split(mz, true);
					}
					return mz != null ? 1 : 0;
				}))
				.then(Commands.literal("ready").executes(ctx -> {
					ServerPlayer p = ctx.getSource().getPlayerOrException();
					Rangers.edit(p, s -> s.vals.remove(Zords.V_READY));
					return 1;
				}))));
	}
}
