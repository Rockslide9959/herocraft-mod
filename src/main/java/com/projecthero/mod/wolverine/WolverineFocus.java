package com.projecthero.mod.wolverine;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2 (user: "make focus healing holding N"): he stands still and lets the healing factor work -- health, wounds and skin mend three
 * times as fast at twice the Healing Factor. It ends when N is let go, when he moves, swings or uses a move, or when something hits him;
 * N has to be pressed again to start over. The state flag is synced, so everyone sees the pose.
 */
public final class WolverineFocus {
	/** Where each focusing player started. */
	private static final Map<UUID, Vec3> ANCHOR = new ConcurrentHashMap<>();

	private WolverineFocus() {
	}

	public static void clearSessionState() {
		ANCHOR.clear();
	}

	static void forget(ServerPlayer player) {
		ANCHOR.remove(player.getUUID());
	}

	public static boolean start(ServerPlayer player) {
		if (!Wolverine.hasPower(player) || Wolverine.focusing(player) || Wolverine.inChamber(player) || !player.isAlive()) {
			return false;
		}
		if (!player.onGround() || player.isPassenger() || WolverineAbilities.locked(player) || Wolverine.state(player).chargeStartedAt != 0L) {
			player.displayClientMessage(Component.translatable("message.projecthero.wolverine.focus_stand").withStyle(ChatFormatting.GRAY), true);
			return false;
		}
		ANCHOR.put(player.getUUID(), player.position());
		Wolverine.markAction(player, 25); // the pose eases in from here (WolverineClawPose)
		Wolverine.revamp(player, r -> r.focus(true));
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WOLF_PANT, SoundSource.PLAYERS, 0.5f, 0.6f);
		return true;
	}

	public static void stop(ServerPlayer player) {
		ANCHOR.remove(player.getUUID());
		if (Wolverine.focusing(player)) {
			Wolverine.revamp(player, r -> r.focus(false));
		}
	}

	static void tick(ServerPlayer player) {
		if (!Wolverine.focusing(player)) {
			return;
		}
		Vec3 at = ANCHOR.get(player.getUUID());
		double limit = WolverineConfig.FOCUS_MOVE_LIMIT;
		if (at == null || at.distanceToSqr(player.position()) > limit * limit || player.swinging || player.isPassenger()
				|| com.projecthero.mod.hero.PowerSuppression.isSuppressed(player)) {
			stop(player);
			return;
		}
		if (player.tickCount % 20 == 0 && player.getHealth() < player.getMaxHealth()) {
			player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 0.5f, 1.3f);
		}
	}
}
