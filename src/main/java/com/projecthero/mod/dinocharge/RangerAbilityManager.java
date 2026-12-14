package com.projecthero.mod.dinocharge;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.data.ExperimentalState;

import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;

/**
 * v0.18.7: routes the universal ability slots to the Ranger's kit ({@link com.projecthero.mod.hero.AbilityRouter} hands them over
 * while {@link #hasContext}: holds an Energem, no mutation selected), or to their Zord / the Megazord while riding one. Key
 * auto-repeat is filtered (a press within {@link #REPEAT_WINDOW} of the last on the same key, with no release between).
 */
public final class RangerAbilityManager {
	static final int REPEAT_WINDOW = 25;

	private static final Map<UUID, long[]> LAST_PRESS = new ConcurrentHashMap<>();

	private RangerAbilityManager() {
	}

	static void clearSessionState() {
		LAST_PRESS.clear();
	}

	static void forget(UUID id) {
		LAST_PRESS.remove(id);
	}

	public static boolean hasContext(ServerPlayer player) {
		if (!Rangers.hasPower(player)) {
			return false;
		}
		ExperimentalState st = player.getAttachedOrElse(ModAttachments.EXPERIMENTAL_STATE, null);
		return st == null || st.activePower.isEmpty();
	}

	private static boolean freshPress(ServerPlayer player, AbilitySlot slot, boolean pressed) {
		long[] last = LAST_PRESS.computeIfAbsent(player.getUUID(), k -> {
			long[] a = new long[AbilitySlot.values().length];
			java.util.Arrays.fill(a, -1L);
			return a;
		});
		int i = slot.ordinal();
		if (!pressed) {
			last[i] = -1L;
			return true;
		}
		long now = player.level().getGameTime();
		boolean repeat = last[i] >= 0L && now - last[i] <= REPEAT_WINDOW && now >= last[i];
		last[i] = now;
		return !repeat;
	}

	public static void handle(ServerPlayer player, AbilitySlot slot, boolean pressed) {
		if (!freshPress(player, slot, pressed)) {
			return;
		}
		Energem e = Rangers.energem(player);
		if (e == null) {
			return;
		}
		if (!Rangers.canAct(player)) {
			if (pressed && !Rangers.transformed(player)) {
				Rangers.say(player, "message.projecthero.dinocharge.not_morphed", ChatFormatting.GOLD);
			}
			return;
		}
		boolean shift = player.isShiftKeyDown();
		if (com.projecthero.mod.dinocharge.zord.Zords.handleKey(player, slot, pressed, shift)) {
			return;
		}
		RangerKits.of(e).handle(player, slot, pressed, shift);
	}

	public static String[] idsOf(Energem e, AbilitySlot slot) {
		return RangerKits.of(e).idsOf(slot);
	}

	public static int maxCooldown(Energem e, String id) {
		return RangerKits.of(e).maxCooldown(id);
	}
}
