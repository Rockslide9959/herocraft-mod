package com.projecthero.mod.command;

import com.projecthero.mod.hero.ExperimentalPowers;
import com.projecthero.mod.hero.Power;
import com.projecthero.mod.hero.Powers;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.maxsteel.MaxSteel;
import com.projecthero.mod.spider.SpiderMan;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;


import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Admin/testing commands for experimental powers:
 * {@code /heropower grant|stack|revoke|active|list|clear|serum|research|status}. Op-only. The real
 * acquisition route is the mutation/serum system (batch 2); this is for testing and for server
 * operators.
 *
 * <p>{@code grant <power>} replaces whatever the player has with just that power (see {@link #grant});
 * {@code stack <power>} is the additive form. {@code revoke <power>} removes one power;
 * {@code revoke all} removes every power (and all cooldown/resource state).
 *
 * <p>v0.6.19: {@code grant} / {@code revoke} also take an explicit category. {@code grant experimental
 * <key>} is the bare form above; {@code grant hero <thor|iron_man|spider_man|max_steel>} grants a
 * Hero-Tier power the same way that hero's own command does, and {@code revoke hero <…>} tears it down.
 *
 * <p>v0.6.20: the {@code hero} sub-literal is now optional -- the bare {@code /heropower grant <key>}
 * (and {@code revoke}) recognises the four Hero-Tier keys directly and routes them to the same path,
 * and they show up in tab-completion alongside the experimental keys.
 */
public final class HeroCommand {
	/** The four Hero-Tier powers, addressable by {@code /heropower grant|revoke hero <key>}. */
	private static final java.util.List<String> HERO_TIER_KEYS = com.projecthero.mod.hero.PowerGrants.HERO_TIER_KEYS;

	/**
	 * The bare {@code /heropower grant <key>} form (v0.6.20): experimental keys <em>and</em> the four
	 * Hero-Tier keys, so {@code /heropower grant spider_man} just works without having to remember the
	 * {@code hero} sub-literal.
	 */
	/** v0.16.7 (user): the power is "One For All" -- typed and suggested as one_for_all (all_might still accepted). */
	private static final java.util.List<String> SHOWN_HERO_KEYS = HERO_TIER_KEYS.stream().map(k -> "all_might".equals(k) ? "one_for_all" : k).toList();

	/** v0.16.7: one_for_all is typed for the power; the code keeps its internal all_might key. */
	private static String canonical(String key) {
		return "one_for_all".equals(key) ? "all_might" : key;
	}

	private static final SuggestionProvider<CommandSourceStack> POWER_KEYS = (ctx, builder) ->
			SharedSuggestionProvider.suggest(java.util.stream.Stream.concat(
					shownHeroKeys(), Powers.enabled().stream().map(Power::key)), builder);

	/** v0.18.7: the options a power's grant choice offers (the Titans for titan_shifter), from {@code GrantChoices}. */
	private static final SuggestionProvider<CommandSourceStack> GRANT_VARIANTS = (ctx, builder) ->
			SharedSuggestionProvider.suggest(com.projecthero.mod.hero.GrantChoices.commandNames(
					canonical(StringArgumentType.getString(ctx, "power"))), builder);

	private static final SuggestionProvider<CommandSourceStack> POWER_KEYS_OR_ALL = (ctx, builder) ->
			SharedSuggestionProvider.suggest(java.util.stream.Stream.concat(
					java.util.stream.Stream.of("all"),
					java.util.stream.Stream.concat(shownHeroKeys(), Powers.enabled().stream().map(Power::key))),
					builder);

	private static final SuggestionProvider<CommandSourceStack> HERO_TIER =
			(ctx, builder) -> SharedSuggestionProvider.suggest(shownHeroKeys(), builder);

	/** v0.18.2: the suggested hero keys, minus the ones held back from this release ({@code ReleaseGate}). */
	private static java.util.stream.Stream<String> shownHeroKeys() {
		return SHOWN_HERO_KEYS.stream().filter(k -> !com.projecthero.mod.hero.ReleaseGate.hidesHero(k));
	}

	private HeroCommand() {
	}


	/**
	 * v0.12.16: the only power admin tree -- {@code /projecthero power grant|remove|stack <power> [player]},
	 * over every power in the mod (the 27 mutations and every Hero-Tier power). {@code grant} replaces
	 * whatever the player has, {@code stack} adds alongside it, {@code remove} takes one power (or {@code all}).
	 */
	public static LiteralArgumentBuilder<CommandSourceStack> buildAdmin() {
		return Commands.literal("power")
				.requires(source -> source.hasPermission(2))
				.then(Commands.literal("grant")
						.then(Commands.argument("power", StringArgumentType.word()).suggests(POWER_KEYS)
								.executes(c -> grant(c, self(c)))
								.then(Commands.argument("player", EntityArgument.player())
										.executes(c -> grant(c, EntityArgument.getPlayer(c, "player")))
										// v0.18.7: name the grant choice instead of opening the menu (titan_shifter <player> female)
										.then(Commands.argument("variant", StringArgumentType.word()).suggests(GRANT_VARIANTS)
												.executes(c -> grant(c, EntityArgument.getPlayer(c, "player"), false,
														StringArgumentType.getString(c, "variant"))))
										// v0.16.1: "force" ignores the projectheroUniquePowers gamerule
										.then(Commands.literal("force")
												.executes(c -> grant(c, EntityArgument.getPlayer(c, "player"), true))
												.then(Commands.argument("variant", StringArgumentType.word()).suggests(GRANT_VARIANTS)
														.executes(c -> grant(c, EntityArgument.getPlayer(c, "player"), true,
																StringArgumentType.getString(c, "variant"))))))))
				// v0.18.7: reopen a grant choice the player closed without picking (it also reopens on join)
				.then(Commands.literal("choose")
						.executes(c -> reopenChoice(c, self(c)))
						.then(Commands.argument("player", EntityArgument.player())
								.executes(c -> reopenChoice(c, EntityArgument.getPlayer(c, "player")))))
				.then(Commands.literal("remove")
						.then(Commands.argument("power", StringArgumentType.word()).suggests(POWER_KEYS_OR_ALL)
								.executes(c -> revoke(c, self(c)))
								.then(Commands.argument("player", EntityArgument.player())
										.executes(c -> revoke(c, EntityArgument.getPlayer(c, "player"))))))
				.then(Commands.literal("stack")
						.then(Commands.argument("power", StringArgumentType.word()).suggests(POWER_KEYS)
								.executes(c -> stack(c, self(c)))
								.then(Commands.argument("player", EntityArgument.player())
										.executes(c -> stack(c, EntityArgument.getPlayer(c, "player")))
										.then(Commands.literal("force")
												.executes(c -> stack(c, EntityArgument.getPlayer(c, "player"), true))))))
				// v0.13.22: the mutation test commands were only ever on the unregistered legacy tree -- expose them
				.then(Commands.literal("active")
						.then(Commands.argument("power", StringArgumentType.word()).suggests(POWER_KEYS)
								.executes(c -> active(c, self(c)))
								.then(Commands.argument("player", EntityArgument.player())
										.executes(c -> active(c, EntityArgument.getPlayer(c, "player"))))))
				.then(Commands.literal("list")
						.executes(c -> list(c, self(c)))
						.then(Commands.argument("player", EntityArgument.player())
								.executes(c -> list(c, EntityArgument.getPlayer(c, "player")))))
				.then(Commands.literal("serum")
						.then(Commands.argument("power", StringArgumentType.word()).suggests(POWER_KEYS)
								.executes(c -> serum(c, self(c)))
								.then(Commands.argument("player", EntityArgument.player())
										.executes(c -> serum(c, EntityArgument.getPlayer(c, "player"))))))
				.then(Commands.literal("research")
						.then(Commands.argument("power", StringArgumentType.word()).suggests(POWER_KEYS)
								.executes(c -> research(c, self(c)))
								.then(Commands.argument("player", EntityArgument.player())
										.executes(c -> research(c, EntityArgument.getPlayer(c, "player"))))))
				.then(Commands.literal("status")
						.executes(c -> status(c, self(c)))
						.then(Commands.argument("player", EntityArgument.player())
								.executes(c -> status(c, EntityArgument.getPlayer(c, "player")))));
	}

	public static LiteralArgumentBuilder<CommandSourceStack> build() {
		return Commands.literal("power")
				.requires(source -> source.hasPermission(2))
				.then(Commands.literal("grant")
						// New (v0.6.19): an explicit category. "/heropower grant experimental <key>" is the
						// old bare form; "/heropower grant hero <thor|iron_man|spider_man|max_steel>" grants a
						// Hero-Tier power the same way its own /<hero> command would.
						.then(Commands.literal("experimental")
								.then(Commands.argument("power", StringArgumentType.word()).suggests(POWER_KEYS)
										.executes(c -> grant(c, self(c)))
										.then(Commands.argument("player", EntityArgument.player())
												.executes(c -> grant(c, EntityArgument.getPlayer(c, "player"))))))
						.then(Commands.literal("hero")
								.then(Commands.argument("hero", StringArgumentType.word()).suggests(HERO_TIER)
										.executes(c -> grantHero(c, self(c)))
										.then(Commands.argument("player", EntityArgument.player())
												.executes(c -> grantHero(c, EntityArgument.getPlayer(c, "player"))))))
						// Backwards-compatible bare form: "/heropower grant <experimental key>".
						.then(Commands.argument("power", StringArgumentType.word()).suggests(POWER_KEYS)
								.executes(c -> grant(c, self(c)))
								.then(Commands.argument("player", EntityArgument.player())
										.executes(c -> grant(c, EntityArgument.getPlayer(c, "player"))))))
				.then(Commands.literal("stack")
						.then(Commands.argument("power", StringArgumentType.word()).suggests(POWER_KEYS)
								.executes(c -> stack(c, self(c)))
								.then(Commands.argument("player", EntityArgument.player())
										.executes(c -> stack(c, EntityArgument.getPlayer(c, "player"))))))
				.then(Commands.literal("revoke")
						.then(Commands.literal("experimental")
								.then(Commands.argument("power", StringArgumentType.word()).suggests(POWER_KEYS_OR_ALL)
										.executes(c -> revoke(c, self(c)))
										.then(Commands.argument("player", EntityArgument.player())
												.executes(c -> revoke(c, EntityArgument.getPlayer(c, "player"))))))
						.then(Commands.literal("hero")
								.then(Commands.argument("hero", StringArgumentType.word()).suggests(HERO_TIER)
										.executes(c -> revokeHero(c, self(c)))
										.then(Commands.argument("player", EntityArgument.player())
												.executes(c -> revokeHero(c, EntityArgument.getPlayer(c, "player"))))))
						.then(Commands.argument("power", StringArgumentType.word()).suggests(POWER_KEYS_OR_ALL)
								.executes(c -> revoke(c, self(c)))
								.then(Commands.argument("player", EntityArgument.player())
										.executes(c -> revoke(c, EntityArgument.getPlayer(c, "player"))))))
				.then(Commands.literal("active")
						.then(Commands.argument("power", StringArgumentType.word()).suggests(POWER_KEYS)
								.executes(c -> active(c, self(c)))
								.then(Commands.argument("player", EntityArgument.player())
										.executes(c -> active(c, EntityArgument.getPlayer(c, "player"))))))
				.then(Commands.literal("list")
						.executes(c -> list(c, self(c)))
						.then(Commands.argument("player", EntityArgument.player())
								.executes(c -> list(c, EntityArgument.getPlayer(c, "player")))))
				.then(Commands.literal("clear")
						.executes(c -> clear(c, self(c)))
						.then(Commands.argument("player", EntityArgument.player())
								.executes(c -> clear(c, EntityArgument.getPlayer(c, "player")))))
				.then(Commands.literal("serum")
						.then(Commands.argument("power", StringArgumentType.word()).suggests(POWER_KEYS)
								.executes(c -> serum(c, self(c)))
								.then(Commands.argument("player", EntityArgument.player())
										.executes(c -> serum(c, EntityArgument.getPlayer(c, "player"))))))
				.then(Commands.literal("research")
						.then(Commands.argument("power", StringArgumentType.word()).suggests(POWER_KEYS)
								.executes(c -> research(c, self(c)))
								.then(Commands.argument("player", EntityArgument.player())
										.executes(c -> research(c, EntityArgument.getPlayer(c, "player"))))))
				.then(Commands.literal("status")
						.executes(c -> status(c, self(c)))
						.then(Commands.argument("player", EntityArgument.player())
								.executes(c -> status(c, EntityArgument.getPlayer(c, "player")))));
	}

	private static ServerPlayer self(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		return c.getSource().getPlayerOrException();
	}

	/** v0.14.8: a disabled power ({@code Powers.ENABLED}) resolves to null -- it cannot be granted, served or studied. */
	private static Power resolve(CommandContext<CommandSourceStack> c) {
		Power power = resolveAny(c);
		return power != null && power.enabled() ? power : null;
	}

	/** Any registered power, enabled or not (revoking a disabled power must still work). */
	private static Power resolveAny(CommandContext<CommandSourceStack> c) {
		String key = canonical(StringArgumentType.getString(c, "power"));
		Power power = Powers.byKey(key);
		return power != null ? power : Powers.get(com.projecthero.mod.ProjectHeroMod.id(key));
	}

	/**
	 * Grants a power as the player's <em>sole</em> experimental power: any powers they already own are
	 * cleanly removed first (toggles off, passives/flight torn down, cooldowns and resources wiped),
	 * then this one is granted and made active. This is the "give me that power now" testing verb --
	 * repeated grants just swap, they never pile up or leave the previous power half-active. Use
	 * {@code /heropower stack} to add a power without removing the others.
	 */
	private static int grant(CommandContext<CommandSourceStack> c, ServerPlayer target) {
		return grant(c, target, false);
	}

	private static int grant(CommandContext<CommandSourceStack> c, ServerPlayer target, boolean force) {
		return grant(c, target, force, null);
	}

	/** v0.18.7: the open grant choice reopens for {@code target}. */
	private static int reopenChoice(CommandContext<CommandSourceStack> c, ServerPlayer target) {
		if (!com.projecthero.mod.hero.GrantChoices.openAny(target)) {
			c.getSource().sendFailure(Component.literal(target.getGameProfile().getName() + " has no choice waiting"));
			return 0;
		}
		c.getSource().sendSuccess(() -> Component.literal("Reopened the choice for " + target.getGameProfile().getName()), false);
		return 1;
	}

	/**
	 * @param variant v0.18.7: the grant choice named on the command (e.g. a Titan), or null -- a power with a choice
	 *                ({@code GrantChoices}) then opens its menu for the target
	 */
	private static int grant(CommandContext<CommandSourceStack> c, ServerPlayer target, boolean force, String variant) {
		// v0.6.20: the bare form also accepts a Hero-Tier key, so "/heropower grant spider_man" routes
		// to the same path as "/heropower grant hero spider_man".
		String rawKey = canonical(StringArgumentType.getString(c, "power"));
		// v0.18.7: a named variant is checked before anything is wiped
		String option = null;
		if (variant != null) {
			option = com.projecthero.mod.hero.GrantChoices.resolve(rawKey, variant);
			if (option == null) {
				java.util.List<String> names = com.projecthero.mod.hero.GrantChoices.commandNames(rawKey);
				c.getSource().sendFailure(Component.literal(names.isEmpty() ? rawKey + " has no choice to name"
						: "Unknown choice '" + variant + "' for " + rawKey + " (" + String.join(", ", names) + ")"));
				return 0;
			}
		}
		final String chosen = option;
		boolean heroKey = HERO_TIER_KEYS.contains(rawKey) && !com.projecthero.mod.hero.ReleaseGate.hidesHero(rawKey); // v0.18.2: held back
		Power power = heroKey ? null : resolve(c);
		if (power == null && !heroKey) {
			c.getSource().sendFailure(Component.literal("Unknown or disabled power (experimental key or "
					+ String.join("/", shownHeroKeys().toList()) + ")"));
			return 0;
		}
		// v0.17.1: the Omnitrix lock -- refused before anything is wiped; "force" overrides (and takes the watch off)
		if (!force && omnitrixRefused(c, target, rawKey)) {
			return 0;
		}
		if (force && !heroKey) {
			return com.projecthero.mod.hero.UniquePowers.forced(() -> grant(c, target, false, variant));
		}
		// v0.16.1: projectheroUniquePowers -- refused before anything is wiped; "force" overrides
		if (heroKey && !force && uniqueRefused(c, target, rawKey)) {
			return 0;
		}
		if (heroKey && force) {
			return com.projecthero.mod.hero.UniquePowers.forced(() -> grant(c, target, false, variant));
		}
		// v0.17.5: a Secondary power (the Falcon gear) is added on top of what they hold -- nothing is wiped
		if (heroKey && com.projecthero.mod.hero.PowerGrants.SECONDARY_KEYS.contains(rawKey)) {
			return grantHeroByKey(c, target, rawKey);
		}
		boolean hadAny = com.projecthero.mod.hero.HeroTiers.hasExperimental(target)
				|| com.projecthero.mod.hero.HeroTiers.hasHeroTier(target);

		// A command grant always REPLACES the Primary: tear down every Primary power of every tier first (experimental
		// toggles/passives/flight, all Hero-Tier powers), then grant this one as the sole Primary. Use /projecthero power stack
		// to add one alongside instead. v0.17.5: Secondary powers stay -- the Falcon gear, and now the Symbiote too (it stacks
		// on any Primary; revoke it with "revoke symbiote").
		com.projecthero.mod.hero.HeroTiers.wipeAll(target);
		if (heroKey) {
			return grantHeroByKey(c, target, rawKey, chosen);
		}
		ExperimentalPowers.grant(target, power);
		com.projecthero.mod.hero.PowerPassives.reconcileActive(target);

		final boolean replaced = hadAny;
		c.getSource().sendSuccess(() -> Component.literal((replaced ? "Replaced previous power with " : "Granted ")
				+ power.key() + " -> " + target.getGameProfile().getName()), true);
		return 1;
	}

	/** Additive grant: unlock a power without disturbing the others, up to the mutation capacity. */
	/**
	 * v0.16.1: the projectheroUniquePowers gamerule. True (and the operator told who holds it, and how to override) if
	 * {@code target} may not gain {@code key}.
	 */
	private static boolean uniqueRefused(CommandContext<CommandSourceStack> c, ServerPlayer target, String key) {
		String holder = com.projecthero.mod.hero.UniquePowers.blockingHolder(target, key);
		if (holder == null) {
			return false;
		}
		c.getSource().sendFailure(com.projecthero.mod.hero.UniquePowers.takenMessage(key, holder)
				.append(Component.literal(" (add 'force' after the player to override)")));
		return true;
	}

	private static int stack(CommandContext<CommandSourceStack> c, ServerPlayer target) {
		return stack(c, target, false);
	}

	/** v0.17.1: the Omnitrix lock for the admin grant / stack without {@code force}. */
	private static boolean omnitrixRefused(CommandContext<CommandSourceStack> c, ServerPlayer target, String key) {
		if (!com.projecthero.mod.omnitrix.Omnitrix.hasPower(target) || "omnitrix".equals(key) || com.projecthero.mod.hero.UniquePowers.isForced()) {
			return false;
		}
		c.getSource().sendFailure(com.projecthero.mod.omnitrix.Omnitrix.rejectMessage()
				.append(Component.literal(" (add 'force' after the player to override)")));
		return true;
	}

	private static int stack(CommandContext<CommandSourceStack> c, ServerPlayer target, boolean force) {
		String rawKey = canonical(StringArgumentType.getString(c, "power"));
		if (!force && omnitrixRefused(c, target, rawKey)) {
			return 0;
		}
		if (HERO_TIER_KEYS.contains(rawKey) && !com.projecthero.mod.hero.ReleaseGate.hidesHero(rawKey)) { // v0.18.2: held back
			if (force) {
				return com.projecthero.mod.hero.UniquePowers.forced(() -> grantHeroByKey(c, target, rawKey));
			}
			if (uniqueRefused(c, target, rawKey)) {
				return 0;
			}
			return grantHeroByKey(c, target, rawKey); // claims a Primary slot, alongside what they already hold
		}
		Power power = resolve(c);
		if (power == null) {
			c.getSource().sendFailure(Component.literal("Unknown power"));
			return 0;
		}
		boolean ok = ExperimentalPowers.grant(target, power);
		c.getSource().sendSuccess(() -> Component.literal((ok ? "Granted " : "Could not grant (owned or at capacity): ")
				+ power.key() + " -> " + target.getGameProfile().getName()), true);
		return ok ? 1 : 0;
	}

	private static int revoke(CommandContext<CommandSourceStack> c, ServerPlayer target) {
		String rawKey = canonical(StringArgumentType.getString(c, "power"));
		if (HERO_TIER_KEYS.contains(rawKey)) {
			return revokeHeroByKey(c, target, rawKey);
		}
		if (rawKey.equalsIgnoreCase("all")) {
			// v0.13.21: "all" used to clear only the mutations, leaving every Hero-Tier power (Thor, Hulk, Moon
			// Knight, the Symbiote...) in place -- which is why "remove all" looked like it did nothing. Tear each
			// held Hero-Tier power down through its own revoke first, then the mutations.
			int heroes = 0;
			for (String hero : HERO_TIER_KEYS) {
				if (com.projecthero.mod.hero.PowerGrants.holdsHeroTier(target, hero)) {
					revokeHeroTier(target, hero);
					heroes++;
				}
			}
			int owned = ExperimentalPowers.state(target).ownedPowers.size() + heroes;
			// stands the active mutation down, stops hero flight, clears every mutation and re-saves the
			// Primary-slot order the revokes above just emptied
			com.projecthero.mod.hero.HeroTiers.wipeAll(target);
			final int removed = owned;
			c.getSource().sendSuccess(() -> Component.literal("Revoked all " + removed + " power(s) from "
					+ target.getGameProfile().getName()), true);
			return removed;
		}
		Power power = resolveAny(c);
		if (power == null) {
			c.getSource().sendFailure(Component.literal("Unknown power (or use 'all')"));
			return 0;
		}
		// forget() runs the full teardown (its toggled modes off, its power-wide passives off, its
		// resources / cooldowns cleared) and re-points the selected power if this was it.
		boolean removed = ExperimentalPowers.forget(target, power);
		if (removed) {
			var state = ExperimentalPowers.state(target).copy();
			state.researchStage.remove(power.key());
			target.setAttached(com.projecthero.mod.attachment.ModAttachments.EXPERIMENTAL_STATE, state);
			com.projecthero.mod.hero.PowerPassives.reconcileActive(target);
		}
		c.getSource().sendSuccess(() -> Component.literal((removed ? "Revoked " : "Not owned: ") + power.key()), true);
		return removed ? 1 : 0;
	}

	// ---------------- Hero-Tier powers (v0.6.19) ----------------

	/**
	 * Grant one of the four Hero-Tier powers, taking the same route its own {@code /<hero>} command
	 * does: Thor becomes worthy, Tony Stark is granted directly, Spider-Man evolves from Spider
	 * Adhesion (granting that first if it is missing), Max Steel bonds.
	 */
	private static int grantHero(CommandContext<CommandSourceStack> c, ServerPlayer target) {
		return grantHeroByKey(c, target, canonical(StringArgumentType.getString(c, "hero")));
	}

	private static int grantHeroByKey(CommandContext<CommandSourceStack> c, ServerPlayer target, String hero) {
		return grantHeroByKey(c, target, hero, null);
	}

	private static int grantHeroByKey(CommandContext<CommandSourceStack> c, ServerPlayer target, String hero, String option) {
		// v0.13.18: the grant itself lives in PowerGrants (shared with the random-power serums).
		// v0.18.7: a power with a grant choice (Titan Shifting) opens its menu, or takes the option the command named
		com.projecthero.mod.hero.PowerGrants.Result result = com.projecthero.mod.hero.GrantChoices.has(hero)
				? com.projecthero.mod.hero.GrantChoices.grantWithChoice(target, hero, option)
				: com.projecthero.mod.hero.PowerGrants.grantHero(target, hero);
		if (result.ok()) {
			c.getSource().sendSuccess(result::message, true);
			return 1;
		}
		c.getSource().sendFailure(result.message());
		return 0;
	}

	/** Remove a Hero-Tier power, tearing every power's state down cleanly (v0.13.5: Thor included --
	 * see {@code ThorPowers#revokePower} for why a bare worthiness reset used to leave it half-removed). */
	private static int revokeHero(CommandContext<CommandSourceStack> c, ServerPlayer target) {
		return revokeHeroByKey(c, target, canonical(StringArgumentType.getString(c, "hero")));
	}

	private static int revokeHeroByKey(CommandContext<CommandSourceStack> c, ServerPlayer target, String hero) {
		String name = target.getGameProfile().getName();
		if (!revokeHeroTier(target, hero)) {
			c.getSource().sendFailure(Component.literal(
					"Unknown Hero-Tier power (undead, black_panther, doctor_doom, saiyan, spin, raven, thor, iron_man, spider_man, max_steel, punisher, green_lantern, wolverine, titan_shifter, all_might, hulk, moon_knight, super_soldier, kryptonian, nova, ghost_rider, stand, cyborg, blue_beetle, falcon, ladybug, cat_noir, rena_rouge, hawk_moth, carapace, pegasus, viperion, multimouse, queen_bee, quirk_<id>, symbiote)"));
			return 0;
		}
		c.getSource().sendSuccess(() -> Component.literal("Revoked " + hero + " from " + name), true);
		return 1;
	}

	/** Tear one Hero-Tier power down; false for an unknown key. */
	private static boolean revokeHeroTier(ServerPlayer target, String hero) {
		if (com.projecthero.mod.hero.ReleaseGate.hidesHero(hero)) {
			return false; // v0.18.11: a held-back power is unknown here too
		}
		switch (hero) {
			case "thor" -> com.projecthero.mod.power.ThorPowers.revokePower(target);
			case "iron_man" -> TonyStark.revoke(target);
			case "spider_man" -> SpiderMan.revoke(target);
			case "max_steel" -> MaxSteel.revoke(target);
			case "punisher" -> com.projecthero.mod.punisher.Punisher.revoke(target);
			case "green_lantern" -> com.projecthero.mod.greenlantern.GreenLantern.revoke(target);
			case "wolverine" -> com.projecthero.mod.wolverine.Wolverine.revoke(target);
			case "titan_shifter" -> com.projecthero.mod.titanshifter.TitanShifter.revoke(target);
			case "all_might" -> com.projecthero.mod.allmight.AllMight.revoke(target);
			case "hulk" -> com.projecthero.mod.hulk.Hulk.revoke(target);
			case "moon_knight" -> com.projecthero.mod.moonknight.MoonKnight.revoke(target);
			case "super_soldier" -> com.projecthero.mod.supersoldier.SuperSoldier.revoke(target);
			case "kryptonian" -> com.projecthero.mod.kryptonian.Kryptonian.revoke(target);
			case "nova" -> com.projecthero.mod.nova.Nova.revoke(target);
			case "ghost_rider" -> com.projecthero.mod.ghostrider.GhostRider.revoke(target);
			case "stand_star_platinum", "stand_the_world", "stand_tusk", "stand_mandom" -> com.projecthero.mod.stand.Stands.revoke(target); // v0.17.2
			case "silver_surfer" -> com.projecthero.mod.silversurfer.SilverSurfer.revoke(target);
			case "speed_force_speedster" -> com.projecthero.mod.speedforce.SpeedForceSpeedster.revoke(target);
			case "cyborg" -> com.projecthero.mod.cyborg.Cyborg.revoke(target);
			case "falcon" -> com.projecthero.mod.falcon.Falcon.revoke(target);
			case "blue_beetle" -> com.projecthero.mod.bluebeetle.BlueBeetle.revoke(target);
			case "black_panther" -> com.projecthero.mod.blackpanther.BlackPanther.revoke(target); // v0.17.3
			case "doctor_doom" -> com.projecthero.mod.doomarmour.DoomArmour.revoke(target); // v0.18.11
			case "undead" -> com.projecthero.mod.undead.Undead.revoke(target); // v0.17.3
			case "saiyan" -> com.projecthero.mod.saiyan.Saiyan.revoke(target); // v0.17.3
			case "spin" -> com.projecthero.mod.spin.Spin.revoke(target); // v0.17.3
			case "starfire" -> com.projecthero.mod.starfire.Starfire.revoke(target); // v0.17.3
			case "raven" -> com.projecthero.mod.raven.Raven.revoke(target); // v0.17.3
			case "beast_boy" -> com.projecthero.mod.beastboy.BeastBoy.revoke(target); // v0.17.3
			case "shazam" -> com.projecthero.mod.shazam.Shazam.revoke(target); // v0.17.3
			case "doctor_fate" -> com.projecthero.mod.doctorfate.DoctorFate.revoke(target); // v0.17.3
			case "vision" -> com.projecthero.mod.vision.Vision.revoke(target); // v0.17.3
			case "rogue" -> com.projecthero.mod.rogue.Rogue.revoke(target); // v0.18.2: Rogue
			case "adam_warlock" -> com.projecthero.mod.adamwarlock.AdamWarlock.revoke(target); // v0.18.2
			case "gambit" -> com.projecthero.mod.gambit.Gambit.revoke(target); // v0.18.2
			case "shang_chi" -> com.projecthero.mod.shangchi.ShangChi.revoke(target); // v0.18.11
			case "viltrumite" -> com.projecthero.mod.viltrumitepower.ViltrumitePower.revoke(target); // v0.18.11
			case "arthur" -> com.projecthero.mod.arthur.Arthur.revoke(target); // v0.18.2
			case "luffy" -> com.projecthero.mod.luffy.Luffy.revoke(target); // v0.18.7
			case "asta" -> com.projecthero.mod.asta.Asta.revoke(target); // v0.18.7
			case "sentry" -> com.projecthero.mod.sentry.Sentry.revoke(target); // v0.17.5
			case "red_ranger", "black_ranger", "blue_ranger", "green_ranger", "pink_ranger" -> {
				if (com.projecthero.mod.hero.HeroTiers.holdsHero(target, hero)) {
					com.projecthero.mod.dinocharge.Rangers.revoke(target); // v0.18.7
				}
			}
			case "ladybug", "cat_noir", "rena_rouge", "hawk_moth", "carapace", "pegasus", "viperion", "multimouse", "queen_bee", "ryuko" -> {
				// v0.16.6: only if they hold THAT Kwami (no jewel comes back)
				if (com.projecthero.mod.hero.HeroTiers.holdsHero(target, hero)) {
					com.projecthero.mod.miraculous.Miraculous.revoke(target);
				}
			}
			case "quirk_hellflame", "quirk_overhaul", "quirk_engine", "quirk_dark_shadow", "quirk_erasure", "quirk_explosion", "quirk_zero_gravity" -> {
				// v0.16.7: only if they hold THAT Quirk
				if (com.projecthero.mod.hero.HeroTiers.holdsHero(target, hero)) {
					com.projecthero.mod.quirk.Quirks.revoke(target);
				}
			}
			case "symbiote" -> com.projecthero.mod.symbiote.Symbiote.remove(target);
			default -> {
				return false;
			}
		}
		return true;
	}

	private static int active(CommandContext<CommandSourceStack> c, ServerPlayer target) {
		String key = canonical(StringArgumentType.getString(c, "power"));
		if (key.equalsIgnoreCase("none")) {
			ExperimentalPowers.setActive(target, null);
			c.getSource().sendSuccess(() -> Component.literal("Active experimental power cleared"), true);
			return 1;
		}
		Power power = resolve(c);
		if (power == null || !ExperimentalPowers.owns(target, power)) {
			c.getSource().sendFailure(Component.literal("Player does not own that power"));
			return 0;
		}
		ExperimentalPowers.setActive(target, power);
		c.getSource().sendSuccess(() -> Component.literal("Active: " + power.key()), true);
		return 1;
	}

	private static int list(CommandContext<CommandSourceStack> c, ServerPlayer target) {
		var state = ExperimentalPowers.state(target);
		c.getSource().sendSuccess(() -> Component.literal("Owned (" + state.ownedPowers.size() + "/"
				+ ExperimentalPowers.capacity() + "): " + String.join(", ", state.ownedPowers)
				+ " | active: " + (state.activePower.isEmpty() ? "<none>" : state.activePower)), false);
		return state.ownedPowers.size();
	}

	private static int clear(CommandContext<CommandSourceStack> c, ServerPlayer target) {
		ExperimentalPowers.clearAll(target);
		com.projecthero.mod.hero.PowerPassives.reconcileActive(target);
		c.getSource().sendSuccess(() -> Component.literal("Cleared all experimental state for "
				+ target.getGameProfile().getName()), true);
		return 1;
	}

	private static int serum(CommandContext<CommandSourceStack> c, ServerPlayer target) {
		Power power = resolve(c);
		if (power == null) {
			c.getSource().sendFailure(Component.literal("Unknown power"));
			return 0;
		}
		net.minecraft.world.item.ItemStack stack = net.minecraft.world.item.alchemy.PotionContents.createItemStack(
				net.minecraft.world.item.Items.POTION, com.projecthero.mod.hero.mutation.ModSerums.serum(power));
		target.getInventory().add(stack);
		c.getSource().sendSuccess(() -> Component.literal("Gave " + power.key() + " serum"), true);
		return 1;
	}

	private static int research(CommandContext<CommandSourceStack> c, ServerPlayer target) {
		Power power = resolve(c);
		if (power == null) {
			c.getSource().sendFailure(Component.literal("Unknown power"));
			return 0;
		}
		com.projecthero.mod.hero.mutation.MutationManager.studyResearchNote(target, power);
		return 1;
	}

	private static int status(CommandContext<CommandSourceStack> c, ServerPlayer target) {
		c.getSource().sendSuccess(() -> Component.literal(com.projecthero.mod.hero.mutation.MutationManager.describe(target)), false);
		return 1;
	}
}
