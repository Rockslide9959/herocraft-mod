package com.projecthero.mod.hero;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.network.GrantChooserPayload;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * v0.18.7 (user: "if i use projecthero power grant to give myself saiyan or titan shifting then the menu to choose which
 * saiyan or titan should pop up instead of just giving me a random one"): the shared "grant chooser". A power whose
 * command grant has a choice to make registers a {@link Chooser} here under its power key; the operator's
 * {@code /projecthero power grant <power> [player]} then grants the power and opens a card menu for the target
 * ({@link GrantChooserPayload}, drawn by the client's {@code GrantChooserScreen}). The pick comes back as a
 * {@code GrantChoicePayload} and goes through {@link #choose}.
 *
 * <p>Nobody is ever left without a choice: the power is granted straight away with the chooser's default, and the choice
 * stays pending (saved on the player, {@link ModAttachments#GRANT_CHOICE_PENDING}) until it is made. A pending choice
 * reopens when the player joins, with {@code /projecthero power choose [player]}, or when they sneak and use the
 * Guidebook. {@code /projecthero power grant <power> <player> <option>} names the option instead (admins, gametests).
 *
 * <p>Adding another power's choice (the planned Saiyan Goku / Vegeta path, for one) is one more {@link #register} call
 * with its option list and an {@code apply}: the payload, the screen, the pending state and the command are shared.
 * Titan Shifting and the Saiyan (v0.18.7: Kakarot's path or the Prince's, also asked after Vegeta's trial) register one.
 */
public final class GrantChoices {
	/** One card: {@code id} is what the command and the payload use; the rest is shown. */
	public record Option(String id, Component name, Component detail, Component description) {
	}

	/** One power's choice. */
	public interface Chooser {
		/** The menu's title. */
		Component title(ServerPlayer player);

		/** The options in menu order (at most 9: the keys 1-9 pick them too). */
		List<Option> options(ServerPlayer player);

		/** The option the player has now (outlined in the menu), or null. */
		String current(ServerPlayer player);

		/** Extra command spellings, lower case: alias -> option id. */
		default Map<String, String> aliases() {
			return Map.of();
		}

		/** True while the player still holds the power (a pending choice for a power they lost is dropped). */
		boolean holds(ServerPlayer player);

		/** Make the choice (the id is already checked). False keeps it pending (e.g. inside a Titan right now). */
		boolean apply(ServerPlayer player, String optionId);
	}

	/** Power key -> its chooser. Static configuration, filled once at class load: holds no players or worlds. */
	private static final Map<String, Chooser> CHOOSERS = new LinkedHashMap<>();

	static {
		register(com.projecthero.mod.titanshifter.TitanShifter.KEY, new com.projecthero.mod.titanshifter.TitanGrantChooser());
		register(com.projecthero.mod.saiyan.Saiyan.KEY, new com.projecthero.mod.saiyan.SaiyanGrantChooser()); // v0.18.7: Kakarot's path or the Prince's
	}

	private GrantChoices() {
	}

	public static void register(String powerKey, Chooser chooser) {
		CHOOSERS.put(powerKey, chooser);
	}

	/** True if the command grant of {@code powerKey} comes with a choice. */
	public static boolean has(String powerKey) {
		return CHOOSERS.containsKey(powerKey);
	}

	/** The option ids and aliases a command may name for {@code powerKey} (empty if it has no choice). */
	public static List<String> commandNames(String powerKey) {
		Chooser c = CHOOSERS.get(powerKey);
		List<String> out = new ArrayList<>();
		if (c == null) {
			return out;
		}
		for (Option o : c.options(null)) {
			out.add(o.id());
		}
		for (String alias : c.aliases().keySet()) {
			if (!out.contains(alias)) {
				out.add(alias);
			}
		}
		return out;
	}

	/** The option id a command's {@code raw} names for {@code powerKey}, or null if it names none. */
	public static String resolve(String powerKey, String raw) {
		Chooser c = CHOOSERS.get(powerKey);
		if (c == null || raw == null) {
			return null;
		}
		String k = raw.toLowerCase(Locale.ROOT);
		for (Option o : c.options(null)) {
			if (o.id().equals(k)) {
				return o.id();
			}
		}
		return c.aliases().get(k);
	}

	// ---------------- pending choices (saved on the player) ----------------

	private static List<String> pendingKeys(ServerPlayer player) {
		String raw = player.getAttachedOrElse(ModAttachments.GRANT_CHOICE_PENDING, "");
		List<String> out = new ArrayList<>();
		for (String k : raw.split(",")) {
			if (!k.isBlank()) {
				out.add(k);
			}
		}
		return out;
	}

	private static void savePending(ServerPlayer player, List<String> keys) {
		player.setAttached(ModAttachments.GRANT_CHOICE_PENDING, String.join(",", keys));
	}

	public static boolean pending(ServerPlayer player, String powerKey) {
		return pendingKeys(player).contains(powerKey);
	}

	public static void markPending(ServerPlayer player, String powerKey) {
		List<String> keys = pendingKeys(player);
		if (!keys.contains(powerKey)) {
			keys.add(powerKey);
			savePending(player, keys);
		}
	}

	public static void clearPending(ServerPlayer player, String powerKey) {
		List<String> keys = pendingKeys(player);
		if (keys.remove(powerKey)) {
			savePending(player, keys);
		}
	}

	/** Drops pending choices for powers the player no longer holds; returns what is left. */
	private static List<String> prune(ServerPlayer player) {
		List<String> keys = pendingKeys(player);
		List<String> kept = new ArrayList<>();
		for (String k : keys) {
			Chooser c = CHOOSERS.get(k);
			if (c != null && c.holds(player)) {
				kept.add(k);
			}
		}
		if (kept.size() != keys.size()) {
			savePending(player, kept);
		}
		return kept;
	}

	// ---------------- the menu ----------------

	/** Sends the menu for {@code powerKey} if that choice is pending. */
	public static boolean open(ServerPlayer player, String powerKey) {
		Chooser c = CHOOSERS.get(powerKey);
		if (c == null || !prune(player).contains(powerKey)) {
			return false;
		}
		String current = c.current(player);
		GrantChooserPayload payload = new GrantChooserPayload(powerKey, c.title(player), current == null ? "" : current,
				c.options(player));
		if (ServerPlayNetworking.canSend(player, GrantChooserPayload.TYPE)) {
			ServerPlayNetworking.send(player, payload);
		}
		return true;
	}

	/** Opens the first pending choice, if there is one. */
	public static boolean openAny(ServerPlayer player) {
		List<String> keys = prune(player);
		return !keys.isEmpty() && open(player, keys.get(0));
	}

	/** The menu's answer (or a command's named option). Only a pending choice can be made. */
	public static boolean choose(ServerPlayer player, String powerKey, String rawOption) {
		Chooser c = CHOOSERS.get(powerKey);
		String id = resolve(powerKey, rawOption);
		if (c == null || id == null || !prune(player).contains(powerKey)) {
			return false;
		}
		if (!c.apply(player, id)) {
			return false;
		}
		clearPending(player, powerKey);
		return true;
	}

	/** Join: a choice left open reopens. */
	public static void onPlayerJoin(ServerPlayer player) {
		if (openAny(player)) {
			player.displayClientMessage(Component.translatable("message.projecthero.grant_chooser.reminder")
					.withStyle(ChatFormatting.GOLD), false);
		}
	}

	// ---------------- the command grant ----------------

	/**
	 * The command's grant of a power with a choice: {@code option} null opens the menu (the power is held with the
	 * chooser's default meanwhile), otherwise that option is applied at once. {@code option} must already be resolved.
	 */
	public static PowerGrants.Result grantWithChoice(ServerPlayer target, String powerKey, String option) {
		boolean wasPending = pending(target, powerKey);
		markPending(target, powerKey); // set first, so the power's own grant stays quiet about the default
		PowerGrants.Result result = PowerGrants.grantHero(target, powerKey);
		if (!result.ok()) {
			if (!wasPending) {
				clearPending(target, powerKey);
			}
			return result;
		}
		String name = target.getGameProfile().getName();
		if (option != null) {
			boolean ok = choose(target, powerKey, option);
			String shown = option;
			for (Option o : CHOOSERS.get(powerKey).options(target)) {
				if (o.id().equals(option)) {
					shown = o.name().getString();
				}
			}
			final String label = shown;
			return ok ? new PowerGrants.Result(true, result.message().copy().append(Component.literal(" (" + label + ")")))
					: new PowerGrants.Result(true, result.message().copy()
							.append(Component.literal(" -- could not apply " + label + " yet, the menu is waiting")));
		}
		open(target, powerKey);
		return new PowerGrants.Result(true, result.message().copy()
				.append(Component.literal(" -- " + name + " picks from the menu")));
	}
}
