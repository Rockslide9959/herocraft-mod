package com.projecthero.mod.asta;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.data.ExperimentalState;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.7 Asta: bridges the universal ability slots to his moves ({@link com.projecthero.mod.hero.AbilityRouter} hands him the slots
 * when {@link #hasContext} is true). Shift is read server-side at the press. The Saiyan layout: X movement, V utility, the rest attacks,
 * Z the three supers (tap: single, hold: area, Shift: teleport). G is a tap (the slash) or a hold (Magic Return). H is the form wheel
 * ({@code AstaActionPayload}), never a slot; N does nothing.
 *
 * <pre>
 *            Base                     Black Form                Devil Union
 *   R        Sword Combo (3 hits)     Black Combo               Union Combo
 *   Shift+R  Bull Thrust              Black Bull Thrust         Union Thrust
 *   G        Demon Slash              Black Slash               Union Slash Wave
 *   hold G   Magic Return             Black Return              Ultimate Return
 *   Shift+G  Grimoire Toss            Black Sword Rain          Devil Sword Storm
 *   X        Asta Leap                Black Leap / Anti-Magic Flight (full)   Union Flight
 *   Shift+X  Ki Sense Dodge           Black Dash                Devil Step
 *   C        Parry                    Black Parry               Union Parry
 *   Shift+C  Ground Smash             Black Meteorite           Union Meteorite
 *   V        switch sword             switch sword              switch sword
 *   Shift+V  Anti-Magic Cleanse       Anti-Magic Cleanse        Devil Aura
 *   Z tap    Demon Slayer Cleave      Black Hurricane           Black Divider
 *   hold Z   Bull Rush                Black Meteorite Storm     Union Annihilation
 *   Shift+Z  Blink Strike             Black Flash Strike        Devil Flash Strike
 * </pre>
 */
public final class AstaAbilityManager {
	// move ids: one per key, the form picks the variant (AstaMoves reads the tier)
	public static final String COMBO = "combo", THRUST = "thrust", SLASH = "slash", RETURN = "return", TOSS = "toss", LEAP = "leap", DODGE = "dodge",
			PARRY = "parry", SMASH = "smash", SWITCH = "switch", CLEANSE = "cleanse", CLEAVE = "cleave", RUSH = "rush", BLINK = "blink";

	/** G or Z went down at this game time and is still down (tap or hold not decided yet). */
	private static final Map<UUID, Long> G_DOWN = new ConcurrentHashMap<>();
	private static final Map<UUID, Long> Z_DOWN = new ConcurrentHashMap<>();

	private AstaAbilityManager() {
	}

	static void clearSessionState() {
		G_DOWN.clear();
		Z_DOWN.clear();
	}

	static void forget(UUID id) {
		G_DOWN.remove(id);
		Z_DOWN.remove(id);
	}

	public static boolean hasContext(ServerPlayer player) {
		if (!Asta.hasPower(player)) {
			return false;
		}
		ExperimentalState st = player.getAttachedOrElse(ModAttachments.EXPERIMENTAL_STATE, null);
		return st == null || st.activePower.isEmpty();
	}

	public static void handle(ServerPlayer player, AbilitySlot slot, boolean pressed) {
		if (slot.ordinal() >= AbilitySlot.CORE_COUNT || !player.isAlive() || player.isSpectator()) {
			return; // H and N are never moves
		}
		UUID id = player.getUUID();
		if (!pressed) {
			if (slot == AbilitySlot.SLOT_2) {
				Long down = G_DOWN.remove(id);
				if (down != null) {
					AstaMoves.use(player, SLASH); // let go before the hold counted: the slash
				}
			} else if (slot == AbilitySlot.SLOT_4) {
				Long down = Z_DOWN.remove(id);
				if (down != null) {
					AstaMoves.use(player, CLEAVE); // the tap super
				}
			}
			return;
		}
		boolean shift = player.isShiftKeyDown();
		long now = player.level().getGameTime();
		if (slot == AbilitySlot.SLOT_2 && !shift) {
			G_DOWN.put(id, now);
			return;
		}
		if (slot == AbilitySlot.SLOT_4 && !shift) {
			Z_DOWN.put(id, now);
			return;
		}
		String move = moveFor(slot, shift);
		if (move != null) {
			AstaMoves.use(player, move);
		}
	}

	/** Every tick: a G / Z held long enough becomes the hold move. */
	static void tickHolds(ServerPlayer player) {
		UUID id = player.getUUID();
		long now = player.level().getGameTime();
		Long g = G_DOWN.get(id);
		if (g != null && now - g >= AstaConfig.HOLD_TICKS) {
			G_DOWN.remove(id);
			AstaMoves.use(player, RETURN);
		}
		Long z = Z_DOWN.get(id);
		if (z != null && now - z >= AstaConfig.HOLD_TICKS) {
			Z_DOWN.remove(id);
			AstaMoves.use(player, RUSH);
		}
	}

	/** The move on {@code slot} (plain or Shift). G and Z plain are the tap moves here; their holds are {@link #RETURN} and {@link #RUSH}. */
	public static String moveFor(AbilitySlot slot, boolean shift) {
		return switch (slot) {
			case SLOT_1 -> shift ? THRUST : COMBO;
			case SLOT_2 -> shift ? TOSS : SLASH;
			case SLOT_3 -> shift ? DODGE : LEAP;
			case SLOT_4 -> shift ? BLINK : CLEAVE;
			case SLOT_5 -> shift ? CLEANSE : SWITCH;
			case SLOT_6 -> shift ? SMASH : PARRY;
			default -> null;
		};
	}

	public static String[] idsOf(AbilitySlot slot) {
		String a = moveFor(slot, false);
		return a == null ? new String[0] : new String[] { a, moveFor(slot, true) };
	}

	/** The lang key of a move in a form: {@code projecthero.asta.move.<id>.<tier>} (tier 0 base, 1 black, 2 union). */
	public static String nameKey(String id, AstaForm form) {
		return "projecthero.asta.move." + id + "." + form.tier();
	}

	public static float cost(String id) {
		return switch (id) {
			case COMBO -> AstaConfig.COST_COMBO;
			case THRUST -> AstaConfig.COST_THRUST;
			case SLASH -> AstaConfig.COST_SLASH;
			case RETURN -> AstaConfig.COST_RETURN;
			case TOSS -> AstaConfig.COST_TOSS;
			case LEAP -> AstaConfig.COST_LEAP;
			case DODGE -> AstaConfig.COST_DODGE;
			case PARRY -> AstaConfig.COST_PARRY;
			case SMASH -> AstaConfig.COST_SMASH;
			case CLEANSE -> AstaConfig.COST_CLEANSE;
			case CLEAVE -> AstaConfig.COST_CLEAVE;
			case RUSH -> AstaConfig.COST_RUSH;
			case BLINK -> AstaConfig.COST_BLINK;
			default -> 0f;
		};
	}

	public static int maxCooldown(String id) {
		return switch (id) {
			case COMBO -> AstaConfig.CD_COMBO;
			case THRUST -> AstaConfig.CD_THRUST;
			case SLASH -> AstaConfig.CD_SLASH;
			case RETURN -> AstaConfig.CD_RETURN;
			case TOSS -> AstaConfig.CD_TOSS;
			case LEAP -> AstaConfig.CD_LEAP;
			case DODGE -> AstaConfig.CD_DODGE;
			case PARRY -> AstaConfig.CD_PARRY;
			case SMASH -> AstaConfig.CD_SMASH;
			case SWITCH -> AstaConfig.CD_SWITCH;
			case CLEANSE -> AstaConfig.CD_CLEANSE;
			case CLEAVE -> AstaConfig.CD_CLEAVE;
			case RUSH -> AstaConfig.CD_RUSH;
			case BLINK -> AstaConfig.CD_BLINK;
			default -> 1;
		};
	}

	/** Usable as far as the rules go (stamina aside). Magic Return needs stored magic. Client-safe. */
	public static boolean allowed(Player player, String id) {
		if (RETURN.equals(id)) {
			return Asta.stored(player) >= 5f;
		}
		return true;
	}
}
