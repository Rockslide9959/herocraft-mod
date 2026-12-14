package com.projecthero.mod.saiyan;

import com.projecthero.mod.saiyan.data.SaiyanState;
import com.projecthero.mod.saiyan.kit.SaiyanKit;
import com.projecthero.mod.saiyan.network.SaiyanPathPayload;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * v0.18.7 (user-approved): the Saiyan's path, picked once after Vegeta's trial (or the grant command) on {@code SaiyanPathScreen}.
 * <ul>
 *   <li><b>Kakarot's path</b> (0, the default, so every older save stays Goku): the kit as it was.</li>
 *   <li><b>The Prince's path</b> (1): the Galick Gun on hold G, Final Flash on hold Z in Base, Dirty Fireworks on tap Z in Base, Big Bang
 *   Attack where the Dragon Fists were; no Kaioken (any step), no Blue Kaioken, no Ultra Instinct; Blue Evolved (where Blue Kaioken
 *   opens) and Ultra Ego (where Ultra Instinct opens); a Great Ape he controls from the start (no Chain Break); Vegeta's hair by default.
 *   Instant Transmission stays. Numbers: {@code kit/VegetaKit}, {@code SaiyanUltraEgo}, {@code docs/SAIYAN_VEGETA_PATH_DESIGN.md}.</li>
 * </ul>
 * Kept in {@link SaiyanState#progress} ({@link #KEY}; {@link #PENDING} while the question is open), so it saves, survives death and is
 * synced to every client like the rest of the Saiyan state. Every unlock is shared: a form either path earns counts for its counterpart
 * ({@link #counterpart}). {@link #offer} is the one entry point that asks; a shared grant chooser can call it in place of its own screen.
 */
public final class SaiyanPath {
	/** Progress keys: the path (1 = Vegeta; absent or 0 = Goku) and "the question is still open". */
	public static final String KEY = "path", PENDING = "pathq";
	public static final int GOKU = 0, VEGETA = 1;

	private SaiyanPath() {
	}

	/** On the Prince's path. Client-safe. */
	public static boolean vegeta(Player p) {
		SaiyanState s = p == null ? null : Saiyan.peek(p);
		return s != null && s.get(KEY) == VEGETA;
	}

	/** The picker is waiting for an answer. Client-safe. */
	public static boolean pending(Player p) {
		SaiyanState s = Saiyan.peek(p);
		return s != null && s.has(PENDING);
	}

	/** Whether a form belongs to this path: Kaioken, Blue Kaioken and both Ultra Instincts are Kakarot's; Blue Evolved and Ultra Ego the Prince's. */
	public static boolean allows(boolean vegeta, SaiyanForm f) {
		return switch (f) {
			case KAIOKEN_1, KAIOKEN_2, KAIOKEN_3, KAIOKEN_10, KAIOKEN_20, SSB_KAIOKEN, UI_SIGN, MASTERED_UI -> !vegeta;
			case SSB_EVOLVED, ULTRA_EGO -> vegeta;
			default -> true;
		};
	}

	public static boolean allows(Player p, SaiyanForm f) {
		return allows(vegeta(p), f);
	}

	/**
	 * The form {@code f} stands for on this path: on the Prince's, Blue Kaioken is Blue Evolved and either Ultra Instinct is Ultra Ego (the
	 * same unlock); Kaioken has none (null). On Kakarot's the other way round. Every other form is itself.
	 */
	public static SaiyanForm counterpart(boolean vegeta, SaiyanForm f) {
		if (!vegeta) {
			return f == SaiyanForm.SSB_EVOLVED ? SaiyanForm.SSB_KAIOKEN : f == SaiyanForm.ULTRA_EGO ? SaiyanForm.UI_SIGN : f;
		}
		return switch (f) {
			case SSB_KAIOKEN -> SaiyanForm.SSB_EVOLVED;
			case UI_SIGN, MASTERED_UI -> SaiyanForm.ULTRA_EGO;
			case KAIOKEN_1, KAIOKEN_2, KAIOKEN_3, KAIOKEN_10, KAIOKEN_20 -> null;
			default -> f;
		};
	}

	/**
	 * Sets the path (the picker, the test command). Choosing the Prince's for the first time puts on Vegeta's hair (the N menu can change
	 * it back); going back to Kakarot's takes it off again. A form the new path doesn't have ends (Base), and the running move stops.
	 */
	public static void set(ServerPlayer p, boolean vegeta) {
		SaiyanState n = Saiyan.state(p).copy();
		boolean was = n.get(KEY) == VEGETA;
		if (vegeta) {
			n.progress.put(KEY, (long) VEGETA);
		} else {
			n.progress.remove(KEY);
		}
		n.progress.remove(PENDING);
		if (vegeta != was) {
			if (vegeta) {
				n.progress.put(SaiyanState.HAIR_VEGETA, 1L);
			} else {
				n.progress.remove(SaiyanState.HAIR_VEGETA);
			}
		}
		Saiyan.save(p, n);
		if (vegeta != was) {
			SaiyanKit.cancel(p);
		}
		if (!allows(vegeta, Saiyan.form(p))) {
			SaiyanForms.set(p, SaiyanForm.BASE);
		}
		SaiyanUltraEgo.clear(p);
	}

	/** Asks the question: marks it open (a relog asks again) and opens the picker on the client. */
	public static void offer(ServerPlayer p) {
		if (!Saiyan.hasPower(p)) {
			return;
		}
		SaiyanState n = Saiyan.state(p).copy();
		n.progress.put(PENDING, 1L);
		Saiyan.save(p, n);
		send(p);
	}

	/** On joining: an open question opens the picker again. */
	static void onJoin(ServerPlayer p) {
		if (Saiyan.hasPower(p) && pending(p)) {
			send(p);
		}
	}

	private static void send(ServerPlayer p) {
		if (p.connection != null && ServerPlayNetworking.canSend(p, SaiyanPathPayload.TYPE)) {
			ServerPlayNetworking.send(p, new SaiyanPathPayload(vegeta(p) ? VEGETA : GOKU));
		}
	}

	/** The picker's answer ({@code SaiyanActionPayload.Action.SET_PATH}); only taken while the question is open. */
	public static void choose(ServerPlayer p, int arg) {
		if (!pending(p)) {
			return;
		}
		boolean vegeta = arg == VEGETA;
		set(p, vegeta);
		p.displayClientMessage(Component.translatable(vegeta ? "message.projecthero.saiyan.path.vegeta" : "message.projecthero.saiyan.path.goku")
				.withStyle(vegeta ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.GOLD, ChatFormatting.BOLD), false);
		p.displayClientMessage(Component.translatable(vegeta ? "message.projecthero.saiyan.path.vegeta.hint" : "message.projecthero.saiyan.path.goku.hint")
				.withStyle(ChatFormatting.GRAY), false);
	}
}
