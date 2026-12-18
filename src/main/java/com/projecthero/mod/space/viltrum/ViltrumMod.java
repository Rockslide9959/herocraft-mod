package com.projecthero.mod.space.viltrum;

import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.space.rocket.RocketMath;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * v0.18.7 Planet Viltrum (docs/VILTRUM_PLANET_REFERENCE.md): registration, the per-second ticks, and the op command
 * {@code /phviltrum unlock | lock | arena | reset}.
 */
public final class ViltrumMod {
	private ViltrumMod() {
	}

	public static void initialize() {
		ViltrumBlocks.initialize();
		ViltrumItems.initialize();
		ViltrumNet.initialize();
		ImperialArenaStructure.register();
		net.minecraft.core.Registry.register(net.minecraft.core.registries.BuiltInRegistries.CHUNK_GENERATOR, com.projecthero.mod.ProjectHeroMod.id("viltrum"),
				ViltrumChunkGenerator.CODEC);
		ViltrumSpawns.initialize();
		touch(ViltrumUnlock.UNLOCKED);
		ServerTickEvents.END_SERVER_TICK.register(ViltrumMod::tick);
		CommandRegistrationCallback.EVENT.register((d, ctx, env) -> d.register(Commands.literal("phviltrum").requires(s -> s.hasPermission(2) && !com.projecthero.mod.viltrumite.ViltrumiteMod.held()) // v0.18.7 gate
				.then(Commands.literal("unlock").executes(c -> {
					ServerPlayer p = c.getSource().getPlayerOrException();
					int n = ViltrumUnlock.unlock(p);
					c.getSource().sendSuccess(() -> Component.literal("Viltrum unlocked (" + n + " newly)"), false);
					return 1;
				}))
				.then(Commands.literal("lock").executes(c -> {
					ViltrumUnlock.lock(c.getSource().getPlayerOrException());
					c.getSource().sendSuccess(() -> Component.literal("Viltrum locked again for you and your squad"), false);
					return 1;
				}))
				.then(Commands.literal("arena").executes(c -> {
					ServerPlayer p = c.getSource().getPlayerOrException();
					ServerLevel v = p.server.getLevel(SpaceDimensions.VILTRUM);
					if (v == null) {
						return 0;
					}
					p.teleportTo(v, ViltrumArena.CENTRE.getX() + 0.5, ViltrumArena.CENTRE.getY() + 4, ViltrumArena.CENTRE.getZ() + 12.5, 180f, 10f);
					return 1;
				}))
				.then(Commands.literal("reset").executes(c -> {
					ServerLevel v = c.getSource().getServer().getLevel(SpaceDimensions.VILTRUM);
					if (v == null) {
						return 0;
					}
					ViltrumArena.onDuelEnded(v, ViltrumArena.CENTRE, false);
					c.getSource().sendSuccess(() -> Component.literal("Imperial Arena reset").withStyle(ChatFormatting.GRAY), false);
					return 1;
				}))));
	}

	private static void touch(Object... o) {
		// class-loads the attachment during mod init
	}

	/** Whether {@code p} may fly a rocket (or themselves) to {@code to}: Viltrum needs the Star Chart. */
	public static boolean mayFlyTo(ServerPlayer p, RocketMath.Place to) {
		return to != RocketMath.Place.VILTRUM || ViltrumUnlock.isUnlocked(p);
	}

	private static void tick(MinecraftServer server) {
		long t = server.getTickCount();
		if (t % 20 == 0) {
			ViltrumArena.tick(server);
		}
		if (t % 100 == 0) {
			for (ServerPlayer p : server.getPlayerList().getPlayers()) {
				ViltrumUnlock.reconcile(p);
			}
		}
	}
}
