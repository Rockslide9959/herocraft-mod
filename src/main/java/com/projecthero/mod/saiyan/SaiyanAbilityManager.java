package com.projecthero.mod.saiyan;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.hero.AbilitySlot;
import com.projecthero.mod.hero.data.ExperimentalState;
import com.projecthero.mod.saiyan.beacon.KiTransmission;
import com.projecthero.mod.saiyan.kit.SaiyanKit;
import com.projecthero.mod.saiyan.kit.SaiyanKitConfig;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * Bridges the universal ability slots to the Saiyan. {@link com.projecthero.mod.hero.AbilityRouter} hands over the slots when
 * {@link #hasContext} is true. Shift is read server-side; a key's release goes to the same move its press did.
 *
 * <pre>
 *   v0.18.5 Goku-style kit:
 *   R  Saiyan Rush            Shift+R  Dragon Throw
 *   G  Ki Blast Volley (hold: Kamehameha; X while charging: Instant Kamehameha)   Shift+G  Ki Explosion
 *   X  Instant Transmission (hold: its menu)   Shift+X  Afterimage
 *   C  Kiai Burst             Shift+C  Earth Breaker
 *   Z tap  the form's single-target super   hold Z  its area super (Base: Spirit Bomb)   Shift+Z  its teleport super (v0.18.7, SaiyanKitSupers)
 *   hold G the form's beam (SaiyanKitSignature.beamFor: the Kamehameha in Base, SSJ3 and Mastered UI)
 *   V  Charge Ki (hold)       Shift+V  Solar Flare
 *   H  next form / wheel (hold) / Shift: power down; N the hair -- {@code SaiyanActionPayload}, not a slot
 *   As a Great Ape: R stomp, C ground pound, Z mouth blast (hold), Shift+Z Ape Stomp, X leap, V chest beat (Shift+V: Golden charge).
 * </pre>
 */
public final class SaiyanAbilityManager {
	public static final String CHARGE = "charge";
	public static final String APE_STOMP = "ape_stomp", APE_POUND = "ape_pound", APE_BLAST = "ape_blast", APE_LEAP = "ape_leap", APE_BEAT = "ape_beat",
			APE_QUAKE = "ape_quake";

	/** The move each held slot's press went to. */
	private static final Map<UUID, String[]> HELD = new ConcurrentHashMap<>();

	/** X went down at this game time and is still down: a tap teleports on release, a hold opens the menu. */
	private static final Map<UUID, Long> X_DOWN = new ConcurrentHashMap<>();

	/** v0.18.3: G went down at this game time and is still down: a tap fires the volley on release, a hold starts the Kamehameha. */
	private static final Map<UUID, Long> G_DOWN = new ConcurrentHashMap<>();

	/** v0.18.7: Z went down at this game time and is still down: a tap fires the form's single-target super, a hold its area super. */
	private static final Map<UUID, Long> Z_DOWN = new ConcurrentHashMap<>();
	/** v0.18.7: Z is down and has not yet been decided (tap or hold). */
	private static final String Z_PENDING = "z_pending";
	/** v0.18.7: Z held this long (ticks) is the hold: the area super (Base: the Spirit Bomb starts gathering). */
	public static final int Z_HOLD_TICKS = 6;

	private SaiyanAbilityManager() {
	}

	static void clearSessionState() {
		HELD.clear();
		X_DOWN.clear();
		G_DOWN.clear();
		Z_DOWN.clear();
	}

	static void forget(UUID id) {
		HELD.remove(id);
		X_DOWN.remove(id);
		G_DOWN.remove(id);
		Z_DOWN.remove(id);
	}

	public static boolean hasContext(ServerPlayer player) {
		if (!Saiyan.hasPower(player)) {
			return false;
		}
		ExperimentalState st = player.getAttachedOrElse(ModAttachments.EXPERIMENTAL_STATE, null);
		return st == null || st.activePower.isEmpty();
	}

	/** Alive and not held by a move. */
	public static boolean canAct(ServerPlayer player) {
		return Saiyan.hasPower(player) && player.isAlive() && !player.isSpectator() && !SaiyanKit.busy(player);
	}

	public static void handle(ServerPlayer player, AbilitySlot slot, boolean pressed) {
		int i = slot.ordinal();
		if (i >= AbilitySlot.CORE_COUNT) {
			return; // H and N are never moves
		}
		String[] held = HELD.computeIfAbsent(player.getUUID(), k -> new String[AbilitySlot.values().length]);
		if (!pressed) {
			String id = held[i];
			held[i] = null;
			if (CHARGE.equals(id)) {
				Saiyan.setCharging(player, false);
			} else if (SaiyanApeControl.GOLD_CHARGE.equals(id)) {
				SaiyanApeControl.goldCharge(player, false);
			} else if (APE_BLAST.equals(id)) {
				if (SaiyanApeBridge.get() != null && Saiyan.form(player).ape()) {
					SaiyanApeBridge.get().mouthBlastRelease(player);
				}
			} else if (SaiyanKit.KI_BLAST.equals(id)) {
				// let go before the hold counted: the volley (the Kamehameha never started, so its cooldown is untouched)
				if (G_DOWN.remove(player.getUUID()) != null && canAct(player) && !Saiyan.form(player).ape() && !Saiyan.charging(player)) {
					SaiyanKit.press(player, id, true);
				}
			} else if (Z_PENDING.equals(id)) {
				// v0.18.7: let go before the hold counted: the form's Z tap (Kaioken: raise a step and the Kaioken Attack)
				if (Z_DOWN.remove(player.getUUID()) != null && canAct(player) && !Saiyan.form(player).ape() && !Saiyan.charging(player)) {
					zTap(player);
				}
			} else if (SaiyanKit.BLINK.equals(id)) {
				if (X_DOWN.remove(player.getUUID()) != null && canAct(player) && !Saiyan.form(player).ape() && !Saiyan.charging(player)) {
					SaiyanKit.press(player, id, true);
				}
			} else if (id != null) {
				SaiyanKit.press(player, id, false);
			}
			return;
		}
		held[i] = null;
		if (slot == AbilitySlot.SLOT_3 && SaiyanKit.chargingBeam(player) && player.isAlive()) {
			SaiyanKit.instantKame(player); // v0.18.5: X while charging the Kamehameha
			return;
		}
		if (!canAct(player)) {
			return;
		}
		boolean shift = player.isShiftKeyDown();
		if (Saiyan.form(player).ape()) {
			if (slot == AbilitySlot.SLOT_5 && shift && SaiyanApeControl.canGoldCharge(player)) {
				// v0.18.5: once Golden has been reached, a Great Ape holding Shift+V turns Golden
				SaiyanApeControl.goldCharge(player, true);
				held[i] = SaiyanApeControl.GOLD_CHARGE;
				return;
			}
			if (SaiyanApeControl.lost(player)) {
				return; // the beast has the body
			}
			String id = apeMove(slot, shift);
			if (id != null && ape(player, id)) {
				held[i] = id;
			}
			return;
		}
		if (Saiyan.charging(player)) {
			return; // charging roots everything but H
		}
		String id = idsOf(Saiyan.form(player), slot, SaiyanPath.vegeta(player))[shift ? 1 : 0];
		held[i] = id;
		if (CHARGE.equals(id)) {
			Saiyan.setCharging(player, true);
		} else if (SaiyanKit.BLINK.equals(id)) {
			X_DOWN.put(player.getUUID(), player.level().getGameTime());
		} else if (SaiyanKit.KI_BLAST.equals(id)) {
			G_DOWN.put(player.getUUID(), player.level().getGameTime());
		} else if (slot == AbilitySlot.SLOT_4 && !shift) {
			Z_DOWN.put(player.getUUID(), player.level().getGameTime()); // v0.18.7: tap or hold, decided on release or in tick
			held[i] = Z_PENDING;
		} else {
			SaiyanKit.press(player, id, true);
		}
	}

	public static void tick(ServerPlayer player) {
		Long g = G_DOWN.get(player.getUUID());
		if (g != null && Math.abs(player.level().getGameTime() - g) >= SaiyanKitConfig.KAME_HOLD_TICKS) {
			G_DOWN.remove(player.getUUID());
			String[] held = HELD.get(player.getUUID());
			int i = AbilitySlot.SLOT_2.ordinal();
			if (held != null && SaiyanKit.KI_BLAST.equals(held[i])) {
				// held: the Kamehameha (on cooldown it says so, and letting go then fires nothing)
				boolean ok = canAct(player) && !Saiyan.form(player).ape() && !Saiyan.charging(player) && SaiyanKit.holdBeam(player);
				held[i] = ok ? SaiyanKit.running(player) : null; // v0.18.7: the beam beamFor picked, so letting go of G reaches it
			}
		}
		Long z = Z_DOWN.get(player.getUUID());
		if (z != null && Math.abs(player.level().getGameTime() - z) >= Z_HOLD_TICKS) {
			Z_DOWN.remove(player.getUUID());
			String[] held = HELD.get(player.getUUID());
			int i = AbilitySlot.SLOT_4.ordinal();
			if (held != null && Z_PENDING.equals(held[i])) {
				// v0.18.7 held: the form's area super (on cooldown it says so); the Spirit Bomb gathers until Z is let go
				String id = com.projecthero.mod.saiyan.kit.SaiyanKitSignature.aoeFor(Saiyan.form(player), SaiyanPath.vegeta(player));
				boolean ok = canAct(player) && !Saiyan.form(player).ape() && !Saiyan.charging(player);
				if (ok) {
					SaiyanKit.press(player, id, true);
				}
				held[i] = ok ? id : null;
			}
		}
		Long down = X_DOWN.get(player.getUUID());
		if (down != null && Math.abs(player.level().getGameTime() - down) >= SaiyanKitConfig.TRANSMIT_HOLD) {
			X_DOWN.remove(player.getUUID());
			if (canAct(player) && !Saiyan.form(player).ape() && !Saiyan.charging(player)) {
				KiTransmission.open(player);
			}
		}
	}

	/** Left click on a creature: the kit's combo, or the ape's stomp. */
	public static void attack(ServerPlayer player) {
		if (Saiyan.form(player).ape()) {
			if (canAct(player) && !SaiyanApeControl.lost(player)) {
				ape(player, APE_STOMP);
			}
			return;
		}
		if (hasContext(player) && player.isAlive() && !Saiyan.charging(player)) {
			SaiyanKit.attack(player);
		}
	}

	/** v0.18.7: the moves on a key in this form: Z tapped is the form's single-target super, Shift+Z its teleport (Z held: {@link #heldOf}). */
	public static String[] idsOf(SaiyanForm form, AbilitySlot slot) {
		return idsOf(form, slot, false);
	}

	/** v0.18.7: the same on a path (the Prince's swaps Kakarot's own moves, {@code VegetaKit}). */
	public static String[] idsOf(SaiyanForm form, AbilitySlot slot, boolean vegeta) {
		String[] ids = idsOf(slot);
		if (slot == AbilitySlot.SLOT_4) {
			ids[0] = com.projecthero.mod.saiyan.kit.SaiyanKitSignature.tapFor(form, vegeta);
			ids[1] = com.projecthero.mod.saiyan.kit.SaiyanKitSignature.teleportFor(form, vegeta);
		}
		return ids;
	}

	/** v0.18.7: this player's moves on a key in their form and path (the HUD). */
	public static String[] idsOf(Player player, SaiyanForm form, AbilitySlot slot) {
		return idsOf(form, slot, SaiyanPath.vegeta(player));
	}

	/** v0.18.7: the move a key gives when held in this form (G: the form's beam, Z: its area super, X: the travel menu), or null. */
	public static String heldOf(SaiyanForm form, AbilitySlot slot) {
		return heldOf(form, slot, false);
	}

	/** v0.18.7: this player's held move on a key in their form and path (the HUD). */
	public static String heldOf(Player player, SaiyanForm form, AbilitySlot slot) {
		return heldOf(form, slot, SaiyanPath.vegeta(player));
	}

	public static String heldOf(SaiyanForm form, AbilitySlot slot, boolean vegeta) {
		return switch (slot) {
			case SLOT_2 -> com.projecthero.mod.saiyan.kit.SaiyanKitSignature.beamFor(form, vegeta);
			case SLOT_4 -> com.projecthero.mod.saiyan.kit.SaiyanKitSignature.aoeFor(form, vegeta);
			case SLOT_3 -> SaiyanKit.TRANSMIT;
			default -> null;
		};
	}

	/** v0.18.7: Z tapped: Kaioken raises a step and fires the Kaioken Attack; every other form fires its single-target super. */
	private static void zTap(ServerPlayer player) {
		SaiyanForm f = Saiyan.form(player);
		if (f.line == SaiyanForm.Line.KAIOKEN) {
			com.projecthero.mod.saiyan.kit.SaiyanKaioken.raise(player);
		} else {
			SaiyanKit.press(player, com.projecthero.mod.saiyan.kit.SaiyanKitSignature.tapFor(f, SaiyanPath.vegeta(player)), true);
		}
	}

	/** The moves on a key in Base: plain, then Shift. */
	public static String[] idsOf(AbilitySlot slot) {
		return switch (slot) {
			case SLOT_1 -> new String[] { SaiyanKit.RUSH, SaiyanKit.DRAGON_THROW };
			case SLOT_2 -> new String[] { SaiyanKit.KI_BLAST, SaiyanKit.EXPLOSION }; // v0.18.3: hold G = Kamehameha
			case SLOT_3 -> new String[] { SaiyanKit.BLINK, SaiyanKit.AFTERIMAGE };
			case SLOT_4 -> new String[] { com.projecthero.mod.saiyan.kit.SaiyanKitSignature.POWER_POLE, com.projecthero.mod.saiyan.kit.SaiyanKitSupers.AFTERIMAGE_STRIKE }; // v0.18.7: hold Z = Spirit Bomb
			case SLOT_5 -> new String[] { CHARGE, SaiyanKit.FLARE };
			case SLOT_6 -> new String[] { SaiyanKit.KIAI, SaiyanKit.BREAKER };
			default -> new String[0];
		};
	}

	// ---------------------------------------------------------------- the Great Ape's keys

	/** The ape's move on a key, or null. */
	public static String apeMove(AbilitySlot slot, boolean shift) {
		return switch (slot) {
			case SLOT_1 -> shift ? null : APE_STOMP;
			case SLOT_4 -> shift ? APE_QUAKE : APE_BLAST; // v0.18.5: Z Mouth Blast, Shift+Z Ape Stomp (the blast was Shift+G)
			case SLOT_3 -> shift ? null : APE_LEAP;
			case SLOT_5 -> shift ? null : APE_BEAT;
			case SLOT_6 -> shift ? null : APE_POUND;
			default -> null;
		};
	}

	/** The cooldown starts only once the ape says the move did. */
	private static boolean ape(ServerPlayer player, String id) {
		SaiyanApeBridge.Impl ape = SaiyanApeBridge.get();
		if (ape == null || ape.busy(player) || Saiyan.cooldownRemaining(player, id) > 0) {
			return false;
		}
		boolean started = switch (id) {
			case APE_STOMP -> ape.stomp(player);
			case APE_POUND -> ape.groundPound(player);
			case APE_BLAST -> ape.mouthBlastStart(player);
			case APE_LEAP -> ape.leap(player);
			case APE_QUAKE -> ape.apeStomp(player);
			default -> ape.chestBeat(player);
		};
		if (started) {
			Saiyan.startCooldown(player, id, maxCooldown(id));
		}
		return started;
	}

	// ---------------------------------------------------------------- the HUD

	/** Ticks left on {@code id}'s cooldown. Client-safe. */
	public static int cooldownRemaining(Player player, String id) {
		return SaiyanKit.cooldownRemaining(player, id); // the Spirit Bomb keeps its own clock; every other move (the Prince's too) is in the state
	}

	public static int maxCooldown(String id) {
		return switch (id) {
			case APE_STOMP -> 0; // the stomp itself sets the pace; pressed again it chains into three
			case APE_POUND -> 160;
			case APE_BLAST -> 240;
			case APE_LEAP -> 100;
			case APE_QUAKE -> 200;
			case APE_BEAT -> 300;
			case CHARGE -> 1;
			default -> Math.max(1, SaiyanKit.maxCooldown(id));
		};
	}
}
