package com.projecthero.mod.symbiote;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.spider.SpiderMan;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

/**
 * The one server-side API for the Symbiote -- a full standalone power (v0.9.14) any player can bond
 * with, not only Spider-Man.
 *
 * <p>A player must have bonded ({@link SymbioteState#hasSymbiote}) before H does anything -- see
 * {@link SymbioteBonding} for how a bond is formed and {@link SymbioteCompatibility} for what
 * happens to a player's other powers when it does. Which of the two host variants a bonded player
 * gets ({@link SymbioteHostType}) is derived live from whether they currently hold Spider-Man: a
 * Spider-Man keeps that power and becomes Black Suit Spider-Man; anyone else becomes a Normal
 * Symbiote Host with the plain black armour and its own six abilities
 * ({@link SymbioteAbilityManager}). When the suit retracts, and on death / relog / dimension change,
 * the suit and every suit-only buff are removed and the player's real armour is handed back exactly
 * as it was. The doubled web capacity (Spider-Man variant only) is the one exception: it is a
 * permanent perk of having bonded at all
 * ({@link com.projecthero.mod.spider.SpiderWebReserve#maxFor}), not of the suit being worn, so it
 * survives a retract and is only lost by fully unbonding ({@link #remove}).
 *
 * <h2>The suit-up / suit-down animation</h2>
 * Directly mirrors {@code MaxSteelTransform}: pressing H does not instantly swap the suit on or off,
 * it starts a {@link SymbioteState#transformDir} clock ({@link #TRANSFORM_TICKS} /
 * {@link #RETRACT_TICKS} long) that {@link #tick} settles. {@link SymbioteState#active} is true for
 * the whole "on or coming on" span, exactly like {@code MaxSteelState#transformed}. The suit is
 * equipped in full the instant the clock starts (so the model exists to reveal) -- the client-side
 * {@code SymbioteReveal} is what hides bones progressively, keyed off the same clock via
 * {@link SymbioteTransform}, and {@code SymbioteFxClient} times its particle sweep off it too.
 *
 * <h2>Division of responsibility</h2>
 * <ul>
 *   <li>{@link Symbiote} -- ownership, the toggle, the animation clock, lifecycle, the H-key entry.</li>
 *   <li>{@link SymbioteSuit} -- the four synthesised, curse-locked black-suit armour pieces.</li>
 *   <li>{@link SymbioteTransform} -- the clock maths, shared with the client.</li>
 *   <li>{@link SymbioteModifiers} -- the stat changes while active (web capacity clamp; armour is the
 *       suit material itself).</li>
 *   <li>{@code SymbioteReveal} / {@code SymbioteFxClient} (client) -- the bone reveal and the particle
 *       sweep, both driven off {@link SymbioteTransform}.</li>
 * </ul>
 *
 * <h2>Adding real Symbiote abilities later</h2>
 * Give the ability its own class, register its key in {@code SpiderManAbilityManager} (or a dedicated
 * manager once the Symbiote becomes its own power), gate it on {@link #isActive}, and -- if it needs a
 * persistent stat -- add a field to {@link SymbioteState} and a reconcile line to
 * {@link SymbioteModifiers}. Nothing about tendrils, rage, regeneration, a health bar, Venom or
 * sonic/fire weakness exists yet, on purpose.
 */
public final class Symbiote {
	/** ~0.75 s anti-spam gate on the H toggle -- independent of the animation length. */
	public static final int TOGGLE_COOLDOWN_TICKS = 15;
	/**
	 * Ticks the suit-up animation runs: the particles sweep chest, then arms + legs, then head, and
	 * each part's armour only appears once its particles have fully covered it -- three clearly
	 * readable stages need more than an instant, hence longer than {@link #RETRACT_TICKS}.
	 */
	public static final int TRANSFORM_TICKS = 60; // v0.17.5 round 2: 3 s (was 2) for the emerge-from-the-chest suit-up
	/** Ticks the shorter retraction runs when deactivating -- peels off in the reverse order. */
	public static final int RETRACT_TICKS = 36; // v0.17.5 round 2: 1.8 s (was 1.2)

	/**
	 * How long (in ticks) a bonded, suited-up player must stay in continuous contact with one of the
	 * Symbiote's hazards -- fire, lava, or a sonic/sound attack -- before the organism can't take it
	 * any more and <em>retreats</em>: the suit retracts (animated, like a normal H press) and cannot be
	 * called back for {@link #HAZARD_RETRACT_COOLDOWN_TICKS}. The bond itself is always kept -- there is
	 * no "natural" way to lose a bond entirely any more. {@link SymbioteDamageRules}'s +50% fire / lava
	 * / sound damage and the Weakness applied while exposed are the rest of the weakness. Resets the
	 * instant the contact stops, so it is sustained exposure, not a stacking counter.
	 */
	private static final int HAZARD_RETRACT_TICKS = 40;              // ~2s of continuous fire / lava
	private static final int HAZARD_RETRACT_COOLDOWN_TICKS = 200;    // ~10s before the suit can come back
	/** Sound attacks knock the suit off and lock the Symbiote out for this long (5 s). */
	public static final int SONIC_LOCKOUT_TICKS = 100;
	/** Players whose sonic disruption has already been reacted to -- edge-detects a fresh hit. */
	private static final java.util.Set<Integer> SONIC_HANDLED = java.util.concurrent.ConcurrentHashMap.newKeySet();
	/** Game time before which the health-triggered auto-equip stands down (after the host retracts the suit by hand). */
	private static final java.util.Map<Integer, Long> AUTO_EQUIP_SUPPRESS = new java.util.concurrent.ConcurrentHashMap<>();
	/** Host health (in half-hearts) below which the Symbiote wraps its host on its own: 5 hearts. */
	private static final float AUTO_EQUIP_HEALTH = 10.0f;
	private static final java.util.Map<Integer, Integer> HAZARD_EXPOSURE = new java.util.concurrent.ConcurrentHashMap<>();

	private Symbiote() {
	}

	// ---------------- state ----------------

	public static SymbioteState state(ServerPlayer player) {
		return player.getAttachedOrCreate(ModAttachments.SYMBIOTE_STATE);
	}

	private static void save(ServerPlayer player, SymbioteState state) {
		player.setAttached(ModAttachments.SYMBIOTE_STATE, state);
	}

	/**
	 * Whether the player has bonded with a Symbiote. Safe on the client (the attachment is synced) --
	 * used there only to decide whether H toggles the Symbiote or the costume mask; every gameplay
	 * check runs server-side.
	 */
	public static boolean hasSymbiote(Player player) {
		SymbioteState s = player.getAttachedOrElse(ModAttachments.SYMBIOTE_STATE, null);
		return s != null && s.hasSymbiote;
	}

	/**
	 * Whether the black suit is on, or in the middle of coming on / going off. Synced, so client-safe
	 * for rendering/HUD decisions.
	 */
	/**
	 * v0.12.14: bonded AND not Spider-Man. The Symbiote's generic passives (Biomass bar, damage rules,
	 * Resistance, tool-hands, raw-food stomach, Predator Vision) belong to the base host only -- Symbiote
	 * Spider-Man gets just the black suit, his extra abilities and the bigger web reserve.
	 */
	public static boolean isNormalHost(Player player) {
		return hasSymbiote(player) && SymbioteHostType.of(player) == SymbioteHostType.NORMAL;
	}

	public static boolean isActive(Player player) {
		SymbioteState s = player.getAttachedOrElse(ModAttachments.SYMBIOTE_STATE, null);
		return s != null && s.active;
	}

	/**
	 * Client + server: may this player's H key toggle the Symbiote right now? (Has bonded -- any
	 * bonded player may toggle, Spider-Man or Normal host alike.) The cooldown and the mid-animation
	 * guard are checked server-side in {@link #toggle}.
	 */
	public static boolean canToggle(Player player) {
		return hasSymbiote(player);
	}

	// ---------------- v0.17.5: a Secondary power on top of any Primary ----------------
	// User: "since symbiote is a secondary power for now can we make it able to be used with any other power, you only get symbiote
	// moveset if player transforms into symbiote armour while having a primary power, if H does something for the primary power
	// already while having symbiote then make it shift+H to transform into symbiote". See docs/SYMBIOTE_SECONDARY_REFERENCE.md.

	/** Server: does the player hold a Primary power (any Hero-Tier power or a mutation)? Worked out now. */
	public static boolean hasPrimaryPower(ServerPlayer player) {
		return com.projecthero.mod.hero.HeroTiers.hasHeroTier(player) || com.projecthero.mod.hero.HeroTiers.hasExperimental(player);
	}

	/** Client + server: the synced flag {@link #refreshPrimary} keeps (every 10 ticks): this host also holds a Primary power. */
	public static boolean withPrimary(Player player) {
		Boolean b = player.getAttachedOrElse(ModAttachments.SYMBIOTE_WITH_PRIMARY, Boolean.FALSE);
		return b != null && b;
	}

	/** Client + server (synced flag): a Normal host stacked on a Primary power. */
	public static boolean stacked(Player player) {
		return isNormalHost(player) && withPrimary(player);
	}

	/** Server, worked out now (key routing, tests): a Normal host stacked on a Primary power. */
	public static boolean stackedNow(ServerPlayer player) {
		return isNormalHost(player) && hasPrimaryPower(player);
	}

	/** Client + server: stacked and the suit is on (or flowing on / off) -- the Symbiote kit owns the keys and the HUD corner. */
	public static boolean ownsKeysOverPrimary(Player player) {
		return stacked(player) && isActive(player);
	}

	/**
	 * Client + server: stacked with the suit off -- the Symbiote stays quiet: no passives, no damage rules, no tool hands, no
	 * protective auto-wrap, no resurrection, no HUD. The Primary is the player's power until they suit up.
	 */
	public static boolean dormant(Player player) {
		return stacked(player) && !isActive(player);
	}

	/** Keeps {@link ModAttachments#SYMBIOTE_WITH_PRIMARY} in step (only written when it changes). */
	public static void refreshPrimary(ServerPlayer player) {
		boolean want = hasSymbiote(player) && hasPrimaryPower(player);
		if (want != withPrimary(player)) {
			player.setAttached(ModAttachments.SYMBIOTE_WITH_PRIMARY, want);
		}
	}

	/**
	 * Another power's form or suit is on, which the Symbiote suit will not cover: Iron Man pieces, the Hulk out, inside a Titan, an
	 * Omnitrix alien, Moon Knight / Black Panther suited, Max Steel transformed, Shazam, a Miraculous transformed, Thor's Armour, a
	 * Power Armour suit, or any other power's bound suit pieces in the armour slots (Nova, Blue Beetle, Green Lantern, ...).
	 */
	public static boolean otherFormActive(ServerPlayer player) {
		return otherBodyForm(player)
				|| com.projecthero.mod.ironman.IronManArmor.wearingAnyIronMan(player)
				|| com.projecthero.mod.moonknight.ability.MoonKnightAbilityManager.hasContext(player)
				|| com.projecthero.mod.blackpanther.BlackPanther.suited(player)
				|| com.projecthero.mod.doomarmour.DoomArmour.worn(player) // v0.18.11
				|| com.projecthero.mod.maxsteel.MaxSteel.isTransformed(player)
				|| com.projecthero.mod.miraculous.Miraculous.transformed(player)
				|| com.projecthero.mod.dinocharge.Rangers.transformed(player) // v0.18.7
				|| com.projecthero.mod.thorarmor.ThorArmor.isWearing(player)
				|| otherPowerSuitWorn(player);
	}

	/**
	 * The forms that change the body itself (no armour slots involved): the Hulk out, inside a Titan, an Omnitrix alien, Shazam, a Power
	 * Armour suit. If one starts while the Symbiote suit is on (not by H -- that is the suit's while it is on), the suit lets go at once.
	 */
	public static boolean otherBodyForm(ServerPlayer player) {
		return com.projecthero.mod.hulk.Hulk.isHulk(player)
				|| com.projecthero.mod.titanshifter.TitanShifter.phase(player).insideForm()
				|| com.projecthero.mod.omnitrix.Omnitrix.transformed(player)
				|| com.projecthero.mod.shazam.Shazam.transformed(player)
				|| com.projecthero.mod.powerarmour.PowerArmour.ownsKeys(player);
	}

	/** Another power's bound (Curse of Binding, {@code PowerEquipmentLock}) mod armour piece in an armour slot. */
	private static boolean otherPowerSuitWorn(ServerPlayer player) {
		for (net.minecraft.world.entity.EquipmentSlot slot : new net.minecraft.world.entity.EquipmentSlot[] {
				net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST,
				net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET }) {
			ItemStack st = player.getItemBySlot(slot);
			if (st.isEmpty() || SymbioteSuit.isPiece(st.getItem())) {
				continue;
			}
			boolean ours = com.projecthero.mod.ProjectHeroMod.MOD_ID.equals(
					net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(st.getItem()).getNamespace());
			if (ours && net.minecraft.world.item.enchantment.EnchantmentHelper.has(st,
					net.minecraft.world.item.enchantment.EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE)) {
				return true;
			}
		}
		return false;
	}

	// ---------------- unlock ----------------

	/** Bond the player with a Symbiote (admin/command path -- instant, no settling phase). */
	public static boolean grant(ServerPlayer player) {
		return grant(player, true);
	}

	/**
	 * Bond the player with a Symbiote. {@code announce} controls the "you are bonded" chat line --
	 * {@link SymbioteBonding} passes {@code false} because it prints its own "the bond is spreading"
	 * line and runs the settling phase instead.
	 */
	public static boolean grant(ServerPlayer player, boolean announce) {
		SymbioteState s = state(player);
		if (s.hasSymbiote) {
			return false;
		}
		// v0.16.1 gate; v0.18.7: the Symbiote is UniquePowers.EXEMPT (any number of hosts), so this only enforces the Omnitrix lock
		if (com.projecthero.mod.hero.UniquePowers.refuse(player, "symbiote")) {
			return false;
		}
		SymbioteState c = s.copy();
		c.hasSymbiote = true;
		save(player, c);
		// v0.17.5 (user): a fresh bond gets a random colour scheme (re-bonding rolls again; relog / death never come through here)
		SymbioteSuitColours.rollOnGrant(player);
		refreshPrimary(player); // v0.17.5: a Secondary power -- whatever Primary they hold stays
		com.projecthero.mod.hero.UniquePowers.onClaimed(player, "symbiote");
		if (announce) {
			player.displayClientMessage(Component.translatable("message.projecthero.symbiote.bonded")
					.withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.BOLD), false);
		}
		return true;
	}

	/** Remove the bond entirely -- retracts the suit first (immediately, not animated) if it is on. */
	public static boolean remove(ServerPlayer player) {
		SymbioteState s = state(player);
		if (!s.hasSymbiote) {
			return false;
		}
		if (s.active || SymbioteSuit.wearing(player)) {
			hardDeactivate(player);
		}
		SymbioteState c = state(player).copy();
		c.hasSymbiote = false;
		save(player, c);
		SymbioteModifiers.onUnbond(player);
		player.displayClientMessage(Component.translatable("message.projecthero.symbiote.rejected"), false);
		return true;
	}

	// ---------------- the toggle ----------------

	/**
	 * The H key (server side). Re-validates everything -- bond, cooldown, mid-animation -- so a
	 * hacked client that sends the packet without the prerequisites gains nothing. Works identically
	 * for a Normal host or a Spider-Man; {@link SymbioteSuit} is what decides which armour variant to
	 * synthesise.
	 */
	public static void toggle(ServerPlayer player) {
		SymbioteState s = state(player);
		if (!s.hasSymbiote) {
			player.displayClientMessage(
					Component.translatable("message.projecthero.symbiote.not_bonded"), true);
			return;
		}
		if (SymbioteVitalsManager.bonding(player)) {
			player.displayClientMessage(
					Component.translatable("message.projecthero.symbiote.still_bonding"), true);
			return;
		}
		long now = player.level().getGameTime();
		if (now < s.toggleReadyAt || SymbioteTransform.isAnimating(s)) {
			return;
		}
		if (s.active && SymbioteHunger.locksSuit(player)) {
			// v0.16.2: in Overdrive / the Take Over form the black suit will not let go
			player.displayClientMessage(Component.translatable("message.projecthero.symbiote.hunger.wont_let_go")
					.withStyle(ChatFormatting.DARK_RED), true);
		} else if (s.active) {
			AUTO_EQUIP_SUPPRESS.put(player.getId(), now + 200L);
			beginSuitDown(player);
		} else if (SymbioteVitalsManager.suitLocked(player)) {
			// v0.13.21: no Biomass, no suit -- not until the bar has climbed back to RECOVER_FRACTION
			player.displayClientMessage(Component.translatable("message.projecthero.symbiote.suit_locked",
					Math.round(SymbioteVitalsManager.RECOVER_FRACTION * 100.0f)).withStyle(ChatFormatting.DARK_RED), true);
		} else if (isNormalHost(player) && otherFormActive(player)) {
			// v0.17.5 (Secondary power): the suit waits until the Primary's form / suit is off again
			player.displayClientMessage(Component.translatable("message.projecthero.symbiote.other_form")
					.withStyle(ChatFormatting.GRAY), true);
		} else {
			beginSuitUp(player);
		}
	}

	/**
	 * v0.13.21: the Normal host's Biomass has hit zero -- the Symbiote has nothing left to hold the suit together
	 * with and it melts off (the ordinary animated retract). {@link SymbioteVitalsManager#suitLocked} then keeps it
	 * off -- no H, no protective wrap -- until the Biomass recovers. Called from {@link SymbioteVitalsManager#tick}.
	 */
	public static void collapseSuit(ServerPlayer player) {
		SymbioteState s = state(player);
		if (!s.active || s.transformDir == SymbioteState.DIR_DOWN) {
			return;
		}
		beginSuitDown(player);
		ServerLevel level = player.serverLevel();
		SymbioteVfx.bodyBurst(player, 1.2f); // v0.17.5 tendril-vfx (was ink)
		level.playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.WARDEN_DEATH, SoundSource.PLAYERS, 0.5f, 1.8f);
		player.displayClientMessage(Component.translatable("message.projecthero.symbiote.suit_collapsed")
				.withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD), true);
	}

	private static void beginSuitUp(ServerPlayer player) {
		// v0.18.3 (Discord: "it voided my mending prot 4 unbreaking 3 boots"): remember the armour FIRST, swap it out SECOND. The save
		// used to come after the swap, and when it threw (the sync codec could not write an enchanted stack) the armour was already
		// gone and the next tick's enforce() deleted the orphaned suit. Now a failed save leaves the player exactly as they were.
		ItemStack[] displaced = SymbioteSuit.peekDisplaced(player);
		SymbioteState c = state(player).copy();
		c.active = true;
		c.transformDir = SymbioteState.DIR_UP;
		c.transformStartTick = player.level().getGameTime();
		c.transformDurationTicks = TRANSFORM_TICKS;
		c.toggleReadyAt = c.transformStartTick + TOGGLE_COOLDOWN_TICKS;
		c.stowedArmor = SymbioteSuit.mergeStowed(c.stowedArmor, displaced);
		try {
			save(player, c);
		} catch (RuntimeException e) {
			com.projecthero.mod.ProjectHeroMod.LOGGER.error("Symbiote suit-up refused for {}: could not save the stowed armour", player.getGameProfile().getName(), e);
			player.displayClientMessage(Component.translatable("message.projecthero.symbiote.cannot_stow")
					.withStyle(ChatFormatting.RED), true);
			return;
		}
		SymbioteSuit.equipAndCapture(player); // returns the same stacks peekDisplaced already stowed

		SymbioteModifiers.onActivate(player);
		fx(player, true);
		player.displayClientMessage(Component.translatable("message.projecthero.symbiote.activated")
				.withStyle(ChatFormatting.DARK_GRAY), true);
		if (SymbioteHostType.of(player) == SymbioteHostType.AGENT_VENOM) {
			// v0.13.11: the Symbiote has opinions about working with a soldier
			SymbioteDialogue.say(player, "agent_venom_suit_" + (1 + player.getRandom().nextInt(3)));
		}
	}

	private static void beginSuitDown(ServerPlayer player) {
		SymbioteState c = state(player).copy();
		c.transformDir = SymbioteState.DIR_DOWN;
		c.transformStartTick = player.level().getGameTime();
		c.transformDurationTicks = RETRACT_TICKS;
		c.toggleReadyAt = c.transformStartTick + TOGGLE_COOLDOWN_TICKS;
		save(player, c);

		fx(player, false);
		player.displayClientMessage(Component.translatable("message.projecthero.symbiote.deactivated")
				.withStyle(ChatFormatting.GRAY), true);
	}

	/** Settle a finished suit-up / suit-down. Called from {@link #tick} once the clock runs out. */
	private static void settle(ServerPlayer player) {
		SymbioteState s = state(player);
		if (s.transformDir == SymbioteState.DIR_UP) {
			SymbioteState c = s.copy();
			c.transformDir = SymbioteState.DIR_IDLE;
			save(player, c);
		} else if (s.transformDir == SymbioteState.DIR_DOWN) {
			restoreArmorAndFinish(player);
		}
	}

	/**
	 * Retract the suit right now, with no animation: strip it, hand back the real armour it displaced,
	 * clear every buff. Used for anything that is not the player pressing H -- death, relog, dimension
	 * change, losing the Spider-Man power, {@code /spiderman symbiote remove}.
	 */
	private static void hardDeactivate(ServerPlayer player) {
		restoreArmorAndFinish(player);
	}

	/** The one place that strips the suit, hands back stowed armour, clears buffs, and settles idle. */
	private static void restoreArmorAndFinish(ServerPlayer player) {
		SymbioteState s = state(player);
		// every stowed stack, slots 0-3 in SLOTS order plus any extras merged in after them
		ItemStack[] stowed = s.stowedArmor.stream().toArray(ItemStack[]::new);

		// v0.18.3: clear the record first, then hand the armour back -- a save that throws leaves the armour stowed (and the suit on),
		// never handed back twice or lost
		SymbioteState c = s.copy();
		c.active = false;
		c.transformDir = SymbioteState.DIR_IDLE;
		c.stowedArmor = ItemContainerContents.EMPTY;
		save(player, c);

		SymbioteSuit.strip(player);
		SymbioteSuit.restoreCaptured(player, stowed);

		// v0.9.13: web capacity is a bond perk now, not a suit-on perk (SpiderWebReserve.maxFor keys off
		// hasSymbiote), so retracting the suit no longer lowers the cap -- nothing to clamp here.
	}

	// ---------------- per-tick + lifecycle ----------------

	/**
	 * Per-player server tick, called unconditionally for every player from
	 * {@code AbilityRouter.serverTick} (v0.9.14 -- previously piggybacked on
	 * {@code SpiderManAbilityManager}'s own tick, which silently never ran it for a non-Spider-Man
	 * host). Advances/settles the transform clock and keeps an active Symbiote's suit honest (re-equip
	 * a slot that came up empty, delete any loose copy, swap variant if the host type changed -- all
	 * should be unreachable in ordinary play now that the pieces are curse-locked, but they cost
	 * nothing to keep as a backstop). A no-op for a player with no Symbiote bond.
	 */
	public static void tick(ServerPlayer player) {
		SymbioteState s = state(player);
		if (SymbioteTransform.isAnimating(s)
				&& player.level().getGameTime() - s.transformStartTick >= s.transformDurationTicks) {
			settle(player);
			s = state(player);
		}

		tickGrowth(player, s);
		// v0.15.15: Resistance I while the suit is on (and off again the moment it is not)
		SymbioteSuitResistance.tick(player);

		if (!s.hasSymbiote) {
			if (withPrimary(player)) {
				player.setAttached(ModAttachments.SYMBIOTE_WITH_PRIMARY, false);
			}
			return;
		}
		if (player.tickCount % 10 == 0) {
			refreshPrimary(player); // v0.17.5: stacked on a Primary? (synced for the client's H routing and HUD)
		}
		if (player.tickCount % 20 == 0) {
			SymbioteModifiers.reconcileBlackSuit(player);
		}
		// v0.17.5: a body-changing form of the Primary (Hulk, Titan, Omnitrix alien, Shazam, Power Armour) started under the suit --
		// the suit lets go at once (the H that would do it is the suit's own while it is on, so this is the odd non-key path)
		if (s.active && !SymbioteTransform.isAnimating(s) && isNormalHost(player) && otherBodyForm(player)) {
			hardDeactivate(player);
			player.displayClientMessage(Component.translatable("message.projecthero.symbiote.other_form_retract")
					.withStyle(ChatFormatting.GRAY), true);
			s = state(player);
		}
		tickSonic(player, s);
		tickHazardExposure(player, s);
		tickAutoEquip(player);
		// tickHazardExposure may have just forced a retract (#forceRetract -> #beginSuitDown), which
		// flips the transform clock -- re-read rather than trust the pre-retract copy so the
		// reconciliation below acts on the current animation direction.
		s = state(player);
		if (!s.hasSymbiote) {
			return;
		}
		if (s.active) {
			// Edge case: a bonded Spider-Man who loses the Spider-Man power some other way (e.g. an
			// admin `/heropower revoke hero spider_man`) demotes to a Normal host rather than losing the
			// suit outright -- the bond persists, only the variant changes. Swap immediately (no
			// animation) if the worn pieces no longer match the current host type.
			if (SymbioteSuit.wearing(player) && !SymbioteSuit.wearingCorrectVariant(player)) {
				SymbioteSuit.strip(player);
				stowExtra(player, SymbioteSuit.equipAndCapture(player));
			}
			SymbioteSuit.reequipMissing(player);
			SymbioteSuit.deleteLoose(player);
		}
	}

	/** The suit makes its host this much bigger (+50% = 1.8 -> 2.7 blocks tall, an Iron Golem), growing in over the suit-up and shrinking back out over the retract. */
	private static final double SUIT_GROWTH = 0.5;
	private static final net.minecraft.resources.ResourceLocation SUIT_SCALE = com.projecthero.mod.ProjectHeroMod.id("symbiote_suit_scale");

	/**
	 * v0.17.5 round 2: the suit no longer grows the host while it spreads (user: "as it is the player grows as the suit covers them").
	 * The goo covers a normal-sized body first; only once the head is covered and the eyes have opened does the host bulk up to full
	 * size, in the last {@code 1 - SURGE_FROM} of the clock. On the way off it deflates first, then the suit recedes.
	 */
	public static final float SURGE_FROM = 0.86f;

	/** How much of {@link #SUIT_GROWTH} the host has at transform {@code progress} (0..1): 0 until {@link #SURGE_FROM}, then eased to 1. */
	public static float surge(float progress) {
		float t = Math.max(0f, Math.min(1f, (progress - SURGE_FROM) / (1f - SURGE_FROM)));
		return t * t * (3f - 2f * t);
	}

	/** v0.11.17: scale follows the transform clock (v0.17.5 round 2: through {@link #surge}) -- 150%, 2.7 blocks, Iron Golem height (and back). */
	private static void tickGrowth(ServerPlayer player, SymbioteState s) {
		// only the base Symbiote host swells -- Symbiote Spider-Man keeps his own size
		float progress = s.hasSymbiote && SymbioteHostType.of(player) == SymbioteHostType.NORMAL ? SymbioteTransform.effectiveProgress(s, player.level().getGameTime()) : 0.0f;
		if (surge(progress) <= 0.0f) {
			com.projecthero.mod.hero.power.PowerToggles.clearModifier(player, net.minecraft.world.entity.ai.attributes.Attributes.SCALE, SUIT_SCALE);
		} else {
			double amount = Math.round(SUIT_GROWTH * surge(progress) * 200.0) / 200.0;
			com.projecthero.mod.hero.power.PowerToggles.modifier(player, net.minecraft.world.entity.ai.attributes.Attributes.SCALE, SUIT_SCALE,
					amount, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
		}
	}

	/**
	 * The "you cannot keep this" gate, called for <em>every</em> player from
	 * {@code AbilityRouter.serverTick} (like {@code PunisherArmorGate}). Anyone who is not an active
	 * Symbiote Spider-Man has every Symbiote piece removed from them -- so a piece cannot be traded to
	 * another player, stored in a chest and taken back out, or picked up off the ground. Curse of
	 * Binding should make this unreachable for a live wearer now; it remains the backstop for anything
	 * that got a piece some other way.
	 */
	public static void enforce(ServerPlayer player) {
		if (player.isSpectator()) {
			return;
		}
		boolean eligible = isActive(player) && hasSymbiote(player);
		if (eligible) {
			return;
		}
		boolean wearing = SymbioteSuit.wearing(player);
		// The common case is a player who has never touched a Symbiote: a cheap 4-slot check and out.
		// Only sweep the whole inventory if a piece is worn, the player has ever bonded, or on a slow
		// 2-second cadence (catches a piece that was traded to an outsider).
		if (!wearing && !hasSymbiote(player) && player.tickCount % 40 != 0) {
			return;
		}
		if (wearing || SymbioteSuit.deleteLoose(player)) {
			SymbioteSuit.stripEverywhere(player);
		}
		// v0.18.3 backstop: armour stowed under a suit that is no longer on (any path that dropped "active" without the retract) goes
		// back to its owner instead of sitting in the record forever
		SymbioteState s = player.getAttachedOrElse(ModAttachments.SYMBIOTE_STATE, null);
		if (s != null && !s.active && s.stowedArmor.nonEmptyStream().findAny().isPresent()) {
			restoreArmorAndFinish(player);
		}
	}

	/** v0.18.3: anything a re-equip displaced while suited joins the stowed armour (it used to be thrown away). */
	private static void stowExtra(ServerPlayer player, ItemStack[] displaced) {
		boolean any = false;
		for (ItemStack st : displaced) {
			any |= st != null && !st.isEmpty();
		}
		if (!any) {
			return;
		}
		SymbioteState c = state(player).copy();
		c.stowedArmor = SymbioteSuit.mergeStowed(c.stowedArmor, displaced);
		save(player, c);
	}

	/**
	 * Death / relog / dimension change / power revoke: retract the suit immediately (no animation),
	 * hand back real armour, and drop every buff (the bond itself is kept). Wired into
	 * {@link SpiderMan#clearTransient}.
	 */
	public static void clearTransient(ServerPlayer player) {
		SymbioteBlackSuitAbilities.clearFor(player);
		SymbioteAgentVenomAbilities.clearFor(player);
		SymbioteAbilityManager.clearFor(player);
		com.projecthero.mod.symbiote.monster.SymbioteMonster.clearTransient(player); // v0.17.5 Monster form ends at once
		SymbioteVitalsManager.clearTransient(player);
		SymbioteDialogue.clearFor(player);
		SymbioteState s = player.getAttachedOrElse(ModAttachments.SYMBIOTE_STATE, null);
		if (s != null && (s.active || SymbioteTransform.isAnimating(s) || SymbioteSuit.wearing(player)
				|| s.stowedArmor.nonEmptyStream().findAny().isPresent())) { // v0.18.3: stowed armour is handed back, never wiped below
			hardDeactivate(player);
			return;
		}
		SymbioteSuit.stripEverywhere(player);
		// Belt and braces: a fresh entity that inherited active=true / a stale animation via
		// copyOnDeath must not survive into the new life/session.
		if (s != null && (s.active || s.transformDir != SymbioteState.DIR_IDLE || s.onslaughtChargeStart >= 0)) {
			SymbioteState c = s.copy();
			c.active = false;
			c.transformDir = SymbioteState.DIR_IDLE;
			c.stowedArmor = ItemContainerContents.EMPTY;
			c.onslaughtChargeStart = -1L;
			save(player, c);
		}
	}

	/**
	 * Sustained contact with a Symbiote hazard -- fire, lava, or a sonic/sound attack -- while suited.
	 * While exposed the host is {@link net.minecraft.world.effect.MobEffects#WEAKNESS weakened}; after
	 * {@link #HAZARD_RETRACT_TICKS} of continuous contact the suit is forced to retract with a
	 * {@link #HAZARD_RETRACT_COOLDOWN_TICKS} lockout ({@link #forceRetract}). Skips creative/invulnerable
	 * players and resets the moment the contact stops.
	 */
	private static void tickHazardExposure(ServerPlayer player, SymbioteState s) {
		if (!s.active || player.getAbilities().invulnerable) {
			HAZARD_EXPOSURE.remove(player.getId());
			return;
		}
		long now = player.level().getGameTime();
		boolean exposed = player.isOnFire() || player.isInLava();
		if (!exposed) {
			HAZARD_EXPOSURE.remove(player.getId());
			return;
		}

		// Weakened for as long as it is being hurt by the hazard, plus a short tail.
		player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
				net.minecraft.world.effect.MobEffects.WEAKNESS, 40, 0, false, true, true));

		int ticks = HAZARD_EXPOSURE.merge(player.getId(), 1, Integer::sum);
		if (ticks == 1) {
			player.displayClientMessage(Component.translatable("message.projecthero.symbiote.fire_recoil")
					.withStyle(ChatFormatting.RED), true);
		}
		if (player.tickCount % 10 == 0) {
			SymbioteVfx.bodyBurst(player, 0.6f); // v0.17.5 tendril-vfx: the suit writhes off the hazard (was ink every other tick)
		}
		if (ticks < HAZARD_RETRACT_TICKS) {
			return;
		}
		HAZARD_EXPOSURE.remove(player.getId());
		forceRetract(player, now);
	}

	/**
	 * Pull the suit back in right now (using the ordinary animated suit-down) and lock the H toggle for
	 * {@link #HAZARD_RETRACT_COOLDOWN_TICKS}. The bond is untouched -- the player can suit back up once
	 * the cooldown is up and they are clear of the hazard.
	 */
	private static void forceRetract(ServerPlayer player, long now) {
		SymbioteState s = state(player);
		if (s.active && s.transformDir != SymbioteState.DIR_DOWN) {
			beginSuitDown(player);
		}
		SymbioteState c = state(player).copy();
		c.toggleReadyAt = now + HAZARD_RETRACT_COOLDOWN_TICKS;
		save(player, c);

		ServerLevel level = player.serverLevel();
		SymbioteVfx.bodyBurst(player, 1.3f); // v0.17.5 tendril-vfx (was ink)
		level.playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 1.0f, 0.5f);
		player.displayClientMessage(Component.translatable("message.projecthero.symbiote.hazard_retreat")
				.withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
	}

	// ---------------- sonic shock ----------------

	/**
	 * A sound attack (Warden boom, bell, goat horn -- anything that marks the host
	 * {@link com.projecthero.mod.combat.SonicVulnerability sonically disrupted}) rips the suit off and locks
	 * the Symbiote out for {@link #SONIC_LOCKOUT_TICKS}. Reacted to once per hit, on the rising edge.
	 */
	private static void tickSonic(ServerPlayer player, SymbioteState s) {
		long now = player.level().getGameTime();
		if (!com.projecthero.mod.combat.SonicVulnerability.isDisrupted(player, now)) {
			if (SONIC_HANDLED.remove(player.getId())) {
				SymbioteDialogue.say(player, "sonic_recovered");
			}
			return;
		}
		if (!SONIC_HANDLED.add(player.getId())) {
			return;
		}
		// Make sure the lockout covers a full 5 s from the hit, whatever length the source set.
		com.projecthero.mod.combat.SonicVulnerability.expose(player, now, SONIC_LOCKOUT_TICKS);
		boolean wasSuited = s.active || SymbioteSuit.wearing(player);
		if (wasSuited) {
			hardDeactivate(player);
		}
		SymbioteState c = state(player).copy();
		c.toggleReadyAt = Math.max(c.toggleReadyAt, now + SONIC_LOCKOUT_TICKS);
		save(player, c);
		SymbioteAbilityManager.disrupt(player);
		SymbioteVitalsManager.disruptToggles(player);

		ServerLevel level = player.serverLevel();
		SymbioteVfx.bodyBurst(player, 1.4f); // v0.17.5 tendril-vfx: the sound tears the tendrils loose (was ink)
		level.playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.WARDEN_HURT, SoundSource.PLAYERS, 1.0f, 1.6f);
		SymbioteDialogue.say(player, wasSuited ? "sonic_stunned" : "sonic_stunned_bare");
	}

	/** True while a sound attack has the Symbiote locked out. */
	public static boolean sonicLocked(ServerPlayer player) {
		return com.projecthero.mod.combat.SonicVulnerability.isDisrupted(player, player.level().getGameTime());
	}

	// ---------------- protecting the host: auto-equip + resurrection ----------------

	/** Health-triggered wrap: below 5 hearts the Symbiote suits up by itself. */
	private static void tickAutoEquip(ServerPlayer player) {
		if (player.tickCount % 5 != 0 || player.getHealth() >= AUTO_EQUIP_HEALTH) {
			return;
		}
		if (autoEquip(player, false)) {
			SymbioteDialogue.say(player, "equip_low");
		}
	}

	/**
	 * The Symbiote wraps its host without being asked. Refuses (returns false) while the host is not bonded,
	 * is already suited / mid-animation, is still bonding, is locked out (sonic shock, fire / lava retreat,
	 * the toggle cooldown), is on fire, or is creative/spectator -- and (v0.13.21) while a Normal host's Biomass is
	 * spent ({@link SymbioteVitalsManager#suitLocked}). {@code force} ignores the short stand-down that follows the
	 * host retracting the suit by hand -- a hard hit or a fatal one overrides it -- but never the Biomass lock.
	 *
	 * @return true if the suit went on
	 */
	public static boolean autoEquip(ServerPlayer player, boolean force) {
		SymbioteState s = state(player);
		if (!s.hasSymbiote || s.active || SymbioteTransform.isAnimating(s)
				|| player.isSpectator() || player.getAbilities().invulnerable
				|| SymbioteVitalsManager.suitLocked(player)) {
			return false;
		}
		long now = player.level().getGameTime();
		if (now < s.toggleReadyAt || SymbioteVitalsManager.bonding(player) || sonicLocked(player)
				|| player.isOnFire() || player.isInLava()) {
			return false;
		}
		if (!force && now < AUTO_EQUIP_SUPPRESS.getOrDefault(player.getId(), 0L)) {
			return false;
		}
		// v0.17.5: stacked on a Primary, the Symbiote never wraps the host by itself (it would take the Primary's keys mid-fight)
		if (stackedNow(player) || (isNormalHost(player) && otherFormActive(player))) {
			return false;
		}
		beginSuitUp(player);
		return true;
	}

	/**
	 * A hit is about to land on a bonded host: wrap them if it is heavy (over 3), would leave them under
	 * 5 hearts, or would kill them. Called from {@link SymbioteDamageRules}.
	 */
	static void onIncomingHit(ServerPlayer player, float damage) {
		if (damage <= 0.0f || player.getAbilities().invulnerable) {
			return;
		}
		float after = player.getHealth() - damage;
		String line = after <= 0.0f ? "equip_fatal" : (damage > 3.0f ? "equip_impact" : (after < AUTO_EQUIP_HEALTH ? "equip_low" : null));
		if (line != null && autoEquip(player, true)) {
			SymbioteDialogue.say(player, line);
		}
	}

	/**
	 * The Symbiote refuses to let its host die. Called from {@code ALLOW_DEATH}: unless it is locked out by a
	 * sound attack or still recovering from its last resurrection, the host is brought back, the Symbiote throws
	 * massive tendrils that hurl everything within 20 blocks away, and the host gets Resistance for 20 seconds.
	 * v0.13.19: it no longer costs Biomass -- it is on a flat ten-minute cooldown instead
	 * ({@link SymbioteVitalsManager#RESURRECT_COOLDOWN_TICKS}), saved with the player so a relog or restart
	 * cannot reset it.
	 *
	 * @return true if the death was averted (the caller must then cancel it)
	 */
	public static boolean tryResurrect(ServerPlayer player) {
		if (!hasSymbiote(player) || player.getAbilities().invulnerable || sonicLocked(player) || dormant(player)) {
			return false;
		}
		long now = player.level().getGameTime();
		if (now < SymbioteVitalsManager.resurrectReadyAt(player)) {
			return false;
		}
		// v0.16.2: Black Suit Spider-Man is only brought back with the suit on and at least half a Hunger meter
		// (which the revive eats); unsuited or starved, the suit lets him fall
		if (SymbioteHostType.of(player) == SymbioteHostType.SPIDER_MAN
				&& (!SymbioteHunger.blackSuit(player) || !SymbioteHunger.consumeForResurrect(player))) {
			return false;
		}
		SymbioteVitalsManager.markResurrected(player);
		SymbioteVitalsManager.markCombat(player);

		player.setHealth(Math.max(4.0f, player.getMaxHealth() * 0.5f));
		player.clearFire();
		player.removeEffect(net.minecraft.world.effect.MobEffects.POISON);
		player.removeEffect(net.minecraft.world.effect.MobEffects.WITHER);
		player.setAirSupply(player.getMaxAirSupply());
		player.fallDistance = 0.0f;
		player.invulnerableTime = 40;
		player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
				net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 400, 0, false, true, true));

		SymbioteAbilityManager.resurrectionBlast(player);
		// The suit wraps its host too (no lockout can stop a resurrection wrap -- except, v0.13.21, a spent Biomass
		// bar: with nothing left to form it from, the host is brought back bare).
		SymbioteState s = state(player);
		if (!s.active && !SymbioteTransform.isAnimating(s) && !SymbioteVitalsManager.suitLocked(player)) {
			SymbioteState c = s.copy();
			c.toggleReadyAt = 0L;
			save(player, c);
			beginSuitUp(player);
		}
		SymbioteDialogue.say(player, "resurrect");
		return true;
	}

	/** Server-stop cleanup for {@link #HAZARD_EXPOSURE} -- same discipline as every other static session map. */
	public static void clearSessionState() {
		HAZARD_EXPOSURE.clear();
		SONIC_HANDLED.clear();
		AUTO_EQUIP_SUPPRESS.clear();
		SymbioteSuitResistance.clearSessionState(); // v0.15.15
		SymbioteCarnageCall.clearSessionState(); // v0.15.15
	}

	private static void fx(ServerPlayer player, boolean on) {
		ServerLevel level = player.serverLevel();
		SymbioteSounds.organic(level, player.getX(), player.getY(), player.getZ(), 0.8f, on ? 0.5f : 0.8f);
		level.playSound(null, player.getX(), player.getY(), player.getZ(),
				SoundEvents.PHANTOM_FLAP, SoundSource.PLAYERS, 0.4f, on ? 0.6f : 1.4f);
	}
}
