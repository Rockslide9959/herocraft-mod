package com.projecthero.mod.space.viltrum;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.space.SpaceDimensions;
import com.projecthero.mod.squad.Squad;
import com.projecthero.mod.squad.SquadManager;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * v0.18.7 Thragg's Imperial Arena on Viltrum (docs/VILTRUM_PLANET_REFERENCE.md). One arena per world, at {@link #CENTRE}
 * ({@code /locate structure projecthero:imperial_arena}, and the Star Chart names it). The Challenge Dais in the middle starts the fight.
 *
 * <p><b>The contract with the Viltrumite invasion</b> (that branch owns Thragg):
 * <ul>
 *   <li>{@link #setDuelStarter} registers who starts the duel. The dais calls {@link ThraggDuelStarter#start} with the arena centre and
 *       every fighter. With nothing registered the dais says "The throne is empty... for now."</li>
 *   <li>{@link #onDuelEnded} must be called when the fight is over (won or lost): the arena is rebuilt and the dais takes the next
 *       challenge.</li>
 * </ul>
 * Fighters: whoever uses the dais and every squadmate of theirs within {@link #FIGHTER_RADIUS} of the centre (alive, not spectating).
 * One duel at a time; any team can challenge once it's over (SPACE_REFERENCE "Replayable for every team"). Safety: a duel with no
 * fighter left within {@link #ABANDON_RADIUS} of the arena for {@link #ABANDON_TICKS} ends itself as lost.
 */
public final class ViltrumArena {
	/** Who starts Thragg's duel (the invasion branch). */
	@FunctionalInterface
	public interface ThraggDuelStarter {
		void start(ServerLevel level, BlockPos arenaCentre, List<ServerPlayer> fighters);
	}

	/** The air above the middle of the raised floor (the dais stands on it). */
	public static final BlockPos CENTRE = new BlockPos(ViltrumPlan.ARENA_X, ViltrumPlan.FLOOR_Y + 1, ViltrumPlan.ARENA_Z);
	/** The Challenge Dais block. */
	public static final BlockPos DAIS = CENTRE.above(2);
	public static final int FIGHTER_RADIUS = 60, ABANDON_RADIUS = 120, ABANDON_TICKS = 1200;

	public enum Result {
		STARTED, NO_STARTER, BUSY
	}

	private static volatile ThraggDuelStarter starter;

	// the duel in progress (cleared on server stop: ServerStateReset -> clearSessionState). UUIDs and numbers only.
	private static boolean active;
	private static final Set<UUID> FIGHTERS = new HashSet<>();
	private static long lastSeen;

	private ViltrumArena() {
	}

	public static void setDuelStarter(ThraggDuelStarter s) {
		starter = s;
	}

	public static ThraggDuelStarter duelStarter() {
		return starter;
	}

	public static boolean active() {
		return active;
	}

	public static Set<UUID> fighters() {
		return Set.copyOf(FIGHTERS);
	}

	public static void clearSessionState() {
		active = false;
		FIGHTERS.clear();
		lastSeen = 0;
	}

	/** The dais was used on Viltrum. */
	public static void challenge(ServerLevel level, ServerPlayer p) {
		if (level.dimension() != SpaceDimensions.VILTRUM) {
			return;
		}
		Result r = answer(level, CENTRE, p);
		switch (r) {
			case NO_STARTER -> {
				p.displayClientMessage(Component.translatable("message.projecthero.viltrum.throne_empty").withStyle(ChatFormatting.DARK_RED, ChatFormatting.ITALIC), true);
				level.playSound(null, DAIS, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1f, 0.5f);
			}
			case BUSY -> p.displayClientMessage(Component.translatable("message.projecthero.viltrum.duel_busy").withStyle(ChatFormatting.RED), true);
			case STARTED -> {
			}
		}
	}

	/**
	 * Answers a challenge at {@code centre}: the fighters are gathered and the starter called. The arena is rebuilt first when this is
	 * Viltrum (the last fight may have broken it).
	 */
	public static Result answer(ServerLevel level, BlockPos centre, ServerPlayer challenger) {
		if (active) {
			return Result.BUSY;
		}
		ThraggDuelStarter s = starter;
		if (s == null) {
			return Result.NO_STARTER;
		}
		List<ServerPlayer> fighters = gather(level, centre, challenger);
		if (level.dimension() == SpaceDimensions.VILTRUM) {
			ViltrumArenaBuilder.rebuild(level);
		}
		active = true;
		FIGHTERS.clear();
		fighters.forEach(f -> FIGHTERS.add(f.getUUID()));
		lastSeen = level.getGameTime();
		level.playSound(null, centre, SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 4f, 0.7f);
		for (ServerPlayer f : fighters) {
			f.displayClientMessage(Component.translatable("message.projecthero.viltrum.challenge_answered", fighters.size())
					.withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD), false);
		}
		try {
			s.start(level, centre, fighters);
		} catch (RuntimeException e) {
			ProjectHeroMod.LOGGER.error("[viltrum] the duel starter failed", e);
			clearSessionState();
		}
		return Result.STARTED;
	}

	/** The challenger and every squadmate within {@link #FIGHTER_RADIUS} of {@code centre} (alive, not spectating). */
	public static List<ServerPlayer> gather(ServerLevel level, BlockPos centre, ServerPlayer challenger) {
		List<ServerPlayer> out = new ArrayList<>();
		out.add(challenger);
		Squad squad = SquadManager.get(level.getServer()).squadOf(challenger.getUUID());
		if (squad == null) {
			return out;
		}
		for (ServerPlayer p : level.players()) {
			if (p != challenger && squad.has(p.getUUID()) && p.isAlive() && !p.isSpectator() && near(p, centre, FIGHTER_RADIUS)) {
				out.add(p);
			}
		}
		return out;
	}

	private static boolean near(ServerPlayer p, BlockPos c, double r) {
		double dx = p.getX() - (c.getX() + 0.5), dz = p.getZ() - (c.getZ() + 0.5);
		return dx * dx + dz * dz <= r * r && Math.abs(p.getY() - c.getY()) <= r;
	}

	/** The fight is over: the arena is rebuilt and the dais is free again. */
	public static void onDuelEnded(ServerLevel level, BlockPos centre, boolean playersWon) {
		boolean was = active;
		clearSessionState();
		if (level.dimension() == SpaceDimensions.VILTRUM) {
			ViltrumArenaBuilder.rebuild(level);
		}
		if (was) {
			level.playSound(null, centre, playersWon ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE : SoundEvents.BELL_RESONATE, SoundSource.BLOCKS, 2f, 1f);
		}
	}

	/** Once a second: a duel nobody is fighting any more ends itself (a crash, everyone left, nobody called onDuelEnded). */
	static void tick(MinecraftServer server) {
		if (!active) {
			return;
		}
		ServerLevel level = server.getLevel(SpaceDimensions.VILTRUM);
		if (level == null) {
			clearSessionState();
			return;
		}
		for (ServerPlayer p : level.players()) {
			if (FIGHTERS.contains(p.getUUID()) && p.isAlive() && near(p, CENTRE, ABANDON_RADIUS)) {
				lastSeen = level.getGameTime();
				return;
			}
		}
		if (level.getGameTime() - lastSeen > ABANDON_TICKS) {
			ProjectHeroMod.LOGGER.info("[viltrum] the arena duel was abandoned; resetting the arena");
			onDuelEnded(level, CENTRE, false);
		}
	}
}
