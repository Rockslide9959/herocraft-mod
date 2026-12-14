package com.projecthero.mod.luffy;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.data.ExperimentalState;

import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;

/**
 * v0.18.7 Luffy: the ability slots to his moves ({@link com.projecthero.mod.hero.AbilityRouter} hands them over when
 * {@link #hasContext}). Shift is read server-side. G, Z and V know a tap from a hold ({@link #HOLD_TICKS}):
 *
 * <pre>
 *   R  Pistol             Shift+R  Gatling
 *   G  Rifle (tap)        hold G   Bazooka        Shift+G  Whip
 *   X  Rocket             Shift+X  Rubber Swing
 *   C  Balloon            Shift+C  Stamp
 *   Z  tap: single-target super   hold: area super   Shift+Z: teleport strike
 *   V  Armament Haki (toggle)     Shift+V  Observation Haki (toggle)    hold V in Gear 5: Conqueror's Haki
 * </pre>
 * Each Gear changes every move ({@link LuffyMoves}). H is the Gear wheel ({@code LuffyActionPayload}), never a move; N is unused.
 */
public final class LuffyAbilityManager {
	/** A key down this long is a hold. */
	public static final int HOLD_TICKS = 6;

	/** Player -> slot ordinal -> game time the key went down (G, Z, V only), while undecided. */
	private static final Map<UUID, long[]> DOWN = new ConcurrentHashMap<>();
	/** Shift was down when the key went down. */
	private static final Map<UUID, boolean[]> SHIFT = new ConcurrentHashMap<>();

	private LuffyAbilityManager() {
	}

	static void clearSessionState() {
		DOWN.clear();
		SHIFT.clear();
	}

	static void forget(UUID id) {
		DOWN.remove(id);
		SHIFT.remove(id);
	}

	public static boolean hasContext(ServerPlayer player) {
		if (!Luffy.hasPower(player)) {
			return false;
		}
		ExperimentalState st = player.getAttachedOrElse(ModAttachments.EXPERIMENTAL_STATE, null);
		return st == null || st.activePower.isEmpty();
	}

	/** G, Z and V tell a tap from a hold. */
	private static boolean twoWay(AbilitySlot slot) {
		return slot == AbilitySlot.SLOT_2 || slot == AbilitySlot.SLOT_4 || slot == AbilitySlot.SLOT_5;
	}

	public static void handle(ServerPlayer p, AbilitySlot slot, boolean pressed) {
		int i = slot.ordinal();
		if (i >= AbilitySlot.CORE_COUNT || !p.isAlive() || p.isSpectator()) {
			return; // H and N are never moves
		}
		long[] down = DOWN.computeIfAbsent(p.getUUID(), k -> new long[AbilitySlot.CORE_COUNT]);
		boolean[] shift = SHIFT.computeIfAbsent(p.getUUID(), k -> new boolean[AbilitySlot.CORE_COUNT]);
		if (!pressed) {
			if (down[i] != 0L) {
				// let go before it counted as a hold: the tap
				down[i] = 0L;
				fire(p, slot, shift[i], false);
			}
			return;
		}
		boolean sh = p.isShiftKeyDown();
		if (twoWay(slot) && !sh) {
			down[i] = Math.max(1L, p.level().getGameTime());
			shift[i] = false;
			return;
		}
		fire(p, slot, sh, false);
	}

	/** Every tick: a key held long enough is the hold. */
	public static void tick(ServerPlayer p) {
		long[] down = DOWN.get(p.getUUID());
		if (down == null) {
			return;
		}
		long now = p.level().getGameTime();
		for (int i = 0; i < down.length; i++) {
			if (down[i] != 0L && now - down[i] >= HOLD_TICKS) {
				down[i] = 0L;
				fire(p, AbilitySlot.values()[i], false, true);
			}
		}
	}

	static void fire(ServerPlayer p, AbilitySlot slot, boolean shift, boolean hold) {
		if (com.projecthero.mod.hero.PowerSuppression.refuse(p)) {
			return;
		}
		LuffyGear gear = Luffy.gear(p);
		if (slot == AbilitySlot.SLOT_5) {
			if (hold && gear == LuffyGear.GEAR5) {
				if (Luffy.submerged(p)) {
					Luffy.say(p, "message.projecthero.luffy.water", ChatFormatting.AQUA);
					return;
				}
				LuffyKit.conqueror(p);
			} else if (!hold) {
				haki(p, shift);
			} else {
				haki(p, false); // a hold outside Gear 5 is just the toggle
			}
			return;
		}
		String s = slotFor(slot, shift, hold);
		if (s != null) {
			LuffyKit.use(p, LuffyMoves.of(gear, s));
		}
	}

	/** The table's slot for a key: r, sr, g, hg, sg, x, sx, c, sc, z, hz, sz. */
	public static String slotFor(AbilitySlot slot, boolean shift, boolean hold) {
		return switch (slot) {
			case SLOT_1 -> shift ? "sr" : "r";
			case SLOT_2 -> shift ? "sg" : hold ? "hg" : "g";
			case SLOT_3 -> shift ? "sx" : "x";
			case SLOT_4 -> shift ? "sz" : hold ? "hz" : "z";
			case SLOT_6 -> shift ? "sc" : "c";
			default -> null;
		};
	}

	/** V: Armament Haki; Shift+V: Observation Haki. */
	static void haki(ServerPlayer p, boolean observation) {
		if (Luffy.submerged(p)) {
			Luffy.say(p, "message.projecthero.luffy.water", ChatFormatting.AQUA);
			return;
		}
		if (Luffy.shrunk(p)) {
			Luffy.say(p, "message.projecthero.luffy.shrunk", ChatFormatting.RED);
			return;
		}
		boolean[] on = new boolean[1];
		Luffy.edit(p, n -> {
			if (observation) {
				n.observation = !n.observation;
				on[0] = n.observation;
			} else {
				n.armament = !n.armament;
				on[0] = n.armament;
			}
		});
		String which = observation ? "observation" : "armament";
		p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.projecthero.luffy." + which + (on[0] ? "_on" : "_off"))
				.withStyle(observation ? ChatFormatting.AQUA : ChatFormatting.DARK_GRAY), true);
		p.serverLevel().playSound(null, p.getX(), p.getY(), p.getZ(), on[0] ? net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_NETHERITE.value()
				: net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_LEATHER.value(), net.minecraft.sounds.SoundSource.PLAYERS, 0.8f, observation ? 1.6f : 0.8f);
	}
}
