package com.projecthero.mod.greenlantern.construct;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.greenlantern.GreenLanternArsenal;
import com.projecthero.mod.greenlantern.GreenLanternConfig;
import com.projecthero.mod.greenlantern.GreenLanternConstructAttacks;
import com.projecthero.mod.greenlantern.GreenLanternSurvival;
import com.projecthero.mod.greenlantern.data.GreenLanternPoints;
import com.projecthero.mod.greenlantern.entity.HardLightConstructEntity;
import com.projecthero.mod.greenlantern.entity.HardLightConstructEntity.Shape;
import com.projecthero.mod.greenlantern.mech.GreenLanternMech;
import com.projecthero.mod.greenlantern.recon.GreenLanternDrone;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * v0.18.11 (user: "Green lantern needs to be balanced"): a Lantern has {@link GreenLanternConfig#CONSTRUCT_POINTS} construct
 * points, and every construct that stays out holds {@link ConstructType#points()} of them until it ends.
 *
 * <p>Nothing is stored: the points in use are counted from what is live right now, so a construct that ends in any way (its
 * timer, N, being broken, death, logout, a dimension change) gives its points back by itself. A construct there is no room for
 * is refused before anything is spent; an older one is never removed to make room. Toggling, recalling or dismissing something
 * that is already out never asks for room.
 *
 * <p>The Hard-Light Mech needs all of them: it is refused while anything that holds points is out, and while it is piloted
 * nothing that costs points can be shaped (its own weapons and combos are not constructs of this kind).
 */
public final class GreenLanternConstructLimit {
	private GreenLanternConstructLimit() {
	}

	/** The construct points {@code player} has in use right now. */
	public static int used(ServerPlayer player) {
		UUID id = player.getUUID();
		int n = 0;
		for (Construct c : GreenLanternConstructs.of(id)) {
			n += c.type.points();
		}
		// one Chain Snare is one cast, however many foes it holds
		Set<Long> snares = new HashSet<>();
		for (HardLightConstructEntity e : GreenLanternConstructAttacks.live(id)) {
			if (e.isRemoved()) {
				continue;
			}
			switch (e.shape()) {
				case WARRIOR -> n += ConstructType.EMERALD_WARRIOR.points();
				case LAUNCH_PAD -> n += ConstructType.LAUNCH_PAD.points();
				case CHAINS -> snares.add(e.castId);
				default -> {
				}
			}
		}
		n += snares.size() * ConstructType.CHAIN_SNARE.points();
		for (HardLightConstructEntity e : GreenLanternArsenal.live(id)) {
			if (e.isRemoved()) {
				continue;
			}
			n += switch (e.shape()) {
				case BEAR_TRAP -> ConstructType.BEAR_TRAP.points();
				case JET -> ConstructType.FIGHTER_JET.points();
				case DRAGON -> ConstructType.EMERALD_DRAGON.points();
				case MACE -> ConstructType.EMERALD_MACE.points();
				case MED_BAY -> ConstructType.MED_BAY.points();
				default -> 0;
			};
		}
		if (GreenLanternSurvival.tower(id) != null) {
			n += ConstructType.SCAFFOLD_TOWER.points();
		}
		if (GreenLanternDrone.droneOf(id) != null) {
			n += ConstructType.HARD_LIGHT_DRONE.points();
		}
		if (GreenLanternMech.mechOf(player) != null) {
			n += ConstructType.HARD_LIGHT_MECH.points();
		}
		return n;
	}

	/** Points free for {@code type}: a second Emerald Warrior replaces the first, so the first one's points count as free. */
	private static int freeFor(ServerPlayer player, ConstructType type) {
		int free = GreenLanternConfig.CONSTRUCT_POINTS - used(player);
		if (type == ConstructType.EMERALD_WARRIOR) {
			free += type.points() * GreenLanternConstructAttacks.liveCount(player.getUUID(), Shape.WARRIOR);
		}
		return Math.max(0, free);
	}

	/** Whether {@code type} fits; if not, tells the player the points it needs and the points they have free. */
	public static boolean hasRoom(ServerPlayer player, ConstructType type) {
		int need = type.points();
		if (need <= 0) {
			return true;
		}
		int free = freeFor(player, type);
		if (need <= free) {
			return true;
		}
		player.displayClientMessage(Component.translatable(need == 1 ? "message.projecthero.green_lantern.no_points_one"
				: "message.projecthero.green_lantern.no_points", Component.translatable(type.translationKey()), need, free)
				.withStyle(ChatFormatting.RED), true);
		return false;
	}

	/** Sends the count to the client whenever it changes (the HUD, the wheel and the menu read it). */
	public static void sync(ServerPlayer player) {
		GreenLanternPoints now = new GreenLanternPoints(used(player), outMask(player));
		if (!now.equals(player.getAttachedOrElse(ModAttachments.GREEN_LANTERN_POINTS, GreenLanternPoints.EMPTY))) {
			player.setAttached(ModAttachments.GREEN_LANTERN_POINTS, now);
		}
	}

	/** The constructs that are out and that another press toggles, recalls or replaces. */
	private static long outMask(ServerPlayer player) {
		UUID id = player.getUUID();
		long mask = 0L;
		for (ConstructType t : List.of(ConstructType.ENERGY_BLADE, ConstructType.CARRY_PLATFORM, ConstructType.SNIPER_RIFLE)) {
			if (GreenLanternConstructs.hasActive(id, t)) {
				mask |= 1L << t.ordinal();
			}
		}
		if (GreenLanternArsenal.maceOn(player)) {
			mask |= 1L << ConstructType.EMERALD_MACE.ordinal();
		}
		if (GreenLanternSurvival.tower(id) != null) {
			mask |= 1L << ConstructType.SCAFFOLD_TOWER.ordinal();
		}
		if (GreenLanternDrone.droneOf(id) != null) {
			mask |= 1L << ConstructType.HARD_LIGHT_DRONE.ordinal();
		}
		if (GreenLanternConstructAttacks.liveCount(id, Shape.WARRIOR) > 0) {
			mask |= 1L << ConstructType.EMERALD_WARRIOR.ordinal();
		}
		if (GreenLanternMech.mechOf(player) != null) {
			mask |= 1L << ConstructType.HARD_LIGHT_MECH.ordinal();
		}
		return mask;
	}
}
