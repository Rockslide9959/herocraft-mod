package com.projecthero.mod.doctordoom;

import java.util.Set;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.projecthero.mod.doctordoom.entity.DoomEntityTypes;
import com.projecthero.mod.event.EventManager;
import com.projecthero.mod.event.boss.BigBossKills;

import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * v0.18.7: <b>Doctor Doom</b> and the <b>Doomsday Clock</b> -- entry point. The trigger: once a squad has beaten
 * {@link BigBossKills#DOOM_THRESHOLD} different big bosses, the clock starts 1-2 days later (one per world, then a cooldown).
 * See {@code docs/DOCTOR_DOOM_REFERENCE.md}.
 */
public final class DoctorDoom {
	private DoctorDoom() {
	}

	public static void initialize() {
		DoomEntityTypes.initialize();
		DoomItems.initialize();
		DoomVariants.initialize();
		DoomCinematics.initialize();
		BigBossKills.initialize();
		DoomClockEvent.register();
		PayloadTypeRegistry.playS2C().register(DoomSkyPayload.TYPE, DoomSkyPayload.CODEC);
		PayloadTypeRegistry.playS2C().register(DoomClockPayload.TYPE, DoomClockPayload.CODEC); // v0.18.8: the Clock HUD
		BigBossKills.RECORDED.register(DoctorDoom::onBigBoss);
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STARTED.register(server -> { // v0.18.11: one that ran in an older version ends, every block back
			if (RETIRED) {
				endAll(server);
			}
		});
		// the Time Platform: right-click its gold block
		UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
			if (world.isClientSide || !(player instanceof ServerPlayer sp)) {
				return InteractionResult.PASS;
			}
			DoomClockEvent e = DoomClockEvent.active(sp.server);
			if (e != null && e.platform() != null && e.usePlatform(sp, hit.getBlockPos())) {
				return InteractionResult.SUCCESS;
			}
			return InteractionResult.PASS;
		});
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			if (DoomClockEvent.active(server) == null) {
				sender.sendPacket(new DoomSkyPayload(false, 0f, 0));
				sender.sendPacket(DoomClockPayload.off());
			}
		});
	}

	/** v0.18.11: The Incursion has taken the Doomsday Clock's place. It never starts by itself or by command any more. */
	public static final boolean RETIRED = true;

	/** v0.18.7: Doctor Doom is held back from this release ({@code ReleaseGate.DOCTOR_DOOM}) and the gate is off. */
	public static boolean held() {
		return com.projecthero.mod.hero.ReleaseGate.hidesFeature(com.projecthero.mod.hero.ReleaseGate.DOCTOR_DOOM);
	}

	/** A squad's big-boss tally reached the threshold: schedule the clock. */
	private static void onBigBoss(ServerPlayer player, String id) {
		if (RETIRED || held()) {
			return; // v0.18.11: Doom comes with The Incursion now; the tally still counts for other things
		}
		MinecraftServer server = player.server;
		if (!BigBossKills.reachedDoom(server, player.getUUID())) {
			return;
		}
		DoomWorldState ws = DoomWorldState.get(server);
		long day = server.overworld().getDayTime() / 24000L;
		if (ws.pendingAt >= 0 || DoomClockEvent.active(server) != null || ws.onCooldown(day)) {
			return;
		}
		long delay = DoomTuning.START_DELAY_MIN + server.overworld().random.nextInt((int) (DoomTuning.START_DELAY_MAX - DoomTuning.START_DELAY_MIN));
		ws.pendingAt = server.overworld().getGameTime() + delay;
		ws.pendingFor = player.getUUID();
		ws.setDirty();
		Set<String> beaten = BigBossKills.squadDistinct(server, player.getUUID());
		player.sendSystemMessage(Component.translatable("message.projecthero.doom_clock.foreshadow", beaten.size()).withStyle(ChatFormatting.DARK_GREEN,
				ChatFormatting.ITALIC));
	}

	public static void serverTick(MinecraftServer server) {
		if (server.getTickCount() % 20 != 0 || held()) {
			return; // v0.18.7: held back from the public release -- a pending start just waits
		}
		DoomWorldState ws = DoomWorldState.get(server);
		ServerLevel ow = server.overworld();
		if (RETIRED) {
			if (ws.pendingAt >= 0) { // scheduled by an older version
				ws.pendingAt = -1;
				ws.pendingFor = null;
				ws.setDirty();
			}
			return;
		}
		if (ws.pendingAt >= 0 && ow.getGameTime() >= ws.pendingAt && ow.getDifficulty() != Difficulty.PEACEFUL) {
			if (DoomClockEvent.active(server) == null && !server.getPlayerList().getPlayers().isEmpty()) {
				if (com.projecthero.mod.incursion.WorldEnding.incursion(server)) {
					return; // v0.18.11: The Incursion has the stage, the clock waits until it is over
				}
				start(ow, ws.pendingFor);
			}
			ws.pendingAt = -1;
			ws.pendingFor = null;
			ws.setDirty();
		}
	}

	/** Starts the clock (centred on {@code earnedBy} if online in the Overworld, else world spawn). */
	public static DoomClockEvent start(ServerLevel overworld, java.util.UUID earnedBy) {
		if (held() || DoomClockEvent.active(overworld.getServer()) != null || com.projecthero.mod.incursion.WorldEnding.incursion(overworld.getServer())) {
			return null;
		}
		BlockPos centre = overworld.getSharedSpawnPos();
		ServerPlayer p = earnedBy == null ? null : overworld.getServer().getPlayerList().getPlayer(earnedBy);
		if (p != null && p.level() == overworld) {
			centre = p.blockPosition();
		}
		centre = new BlockPos(centre.getX(), overworld.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, centre.getX(), centre.getZ()), centre.getZ());
		DoomClockEvent e = new DoomClockEvent(java.util.UUID.randomUUID());
		e.setEarnedBy(earnedBy);
		return EventManager.start(overworld, e, centre) ? e : null;
	}

	public static int endAll(MinecraftServer server) {
		DoomClockEvent e = DoomClockEvent.active(server);
		if (e == null) {
			return 0;
		}
		e.abort(server.overworld());
		return 1;
	}

	/** {@code /projecthero raid <verb> doom}. */
	public static int command(CommandContext<CommandSourceStack> c, String verb) throws CommandSyntaxException {
		MinecraftServer server = c.getSource().getServer();
		if (held()) {
			c.getSource().sendFailure(Component.literal("Unknown raid (Doctor Doom isn't in this release)."));
			return 0; // v0.18.7: held back from the public release (ReleaseGate)
		}
		if (RETIRED && !verb.equals("end")) {
			c.getSource().sendFailure(Component.literal("The Doomsday Clock was replaced by The Incursion: /projecthero raid " + verb + " incursion"));
			return 0;
		}
		switch (verb) {
			case "start" -> {
				ServerPlayer player = c.getSource().getPlayerOrException();
				if (start(server.overworld(), player.getUUID()) == null) {
					c.getSource().sendFailure(Component.literal("The Doomsday Clock is already running, or The Incursion is (one at a time)."));
					return 0;
				}
				c.getSource().sendSuccess(() -> Component.literal("The Doomsday Clock has started."), true);
				return 1;
			}
			case "end" -> {
				int n = endAll(server);
				c.getSource().sendSuccess(() -> Component.literal("Ended " + n + " Doomsday Clock event(s); every block put back."), true);
				return n;
			}
			case "advancetimer" -> {
				ServerPlayer player = c.getSource().getPlayerOrException();
				DoomClockEvent e = DoomClockEvent.active(server);
				if (e == null) {
					c.getSource().sendFailure(Component.literal("No Doomsday Clock running."));
					return 0;
				}
				String s = e.debugAdvance(server.overworld(), player);
				c.getSource().sendSuccess(() -> Component.literal("Doomsday Clock: " + s), true);
				return 1;
			}
			default -> {
				DoomWorldState ws = DoomWorldState.get(server);
				ws.cooldownUntilDay = -1;
				ws.pendingAt = -1;
				ws.setDirty();
				c.getSource().sendSuccess(() -> Component.literal("Doomsday Clock cooldown and pending start cleared."), true);
				return 1;
			}
		}
	}
}
