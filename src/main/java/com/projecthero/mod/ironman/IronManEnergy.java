package com.projecthero.mod.ironman;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.data.TonyStarkState;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;

import net.minecraft.server.level.ServerPlayer;

/**
 * Iron Man suit integrity -- and, until v0.16.1, suit energy.
 *
 * <p><b>v0.16.1 comic rework (explicit user design): suit ENERGY IS GONE.</b> Abilities run on cooldowns only, flight is
 * unlimited, nothing charges or drains. The energy API below is kept as an inert shim so the many call sites (and old
 * saves) keep working without a code path for "out of energy": {@link #energy} / {@link #stackEnergy} always read a full
 * suit, {@link #spend} / {@link #has} always succeed and never deduct, and {@link #setEnergy} / {@link #addEnergy} do
 * nothing. Old saves' {@code suit_energy} map and the stacks' {@code SUIT_ENERGY} component are still read by the codecs
 * and simply ignored. New code must not use any of it.
 *
 * <p><b>v0.16.7 (user): energy is back for the five ERA I suits</b> (Mk I .. Mk V, the Gantry Age) -- see the section
 * comment below and {@link com.projecthero.mod.ironman.ability.era1.IronManEraOne}. Every later suit keeps the shim.
 *
 * <p><b>Integrity is the resource.</b> v0.17.7 (user): the worn suit absorbs nothing -- its integrity drops by exactly the
 * damage the wearer took ({@link IronManDamage#wearHull}; the Hulkbuster's shield soaks whole hits instead); at 0 the suit
 * is disabled (no flight, no abilities, heavy Slowness, dark visor) until a Suit Platform / Stark Gantry repairs it. The Mark 6 and Mark 7 also
 * repair themselves out of combat ({@link IronManIntegrity}); the Hulkbuster only through its Replacement Pod.
 */
public final class IronManEnergy {
	/** Fallback max integrity for contexts with no suit id (codec defaults, unknown ids). */
	public static final float MAX_INTEGRITY = 500f;

	/** v0.16.1: the inert "always full" value the energy shim reports for every suit. */
	public static final float FULL = 1000f;

	/** The full-condition integrity pool for a specific suit. */
	public static float maxIntegrity(String suitId) {
		IronManSuit suit = suitId == null ? null : IronManSuits.byId(suitId);
		return suit == null ? MAX_INTEGRITY : suit.maxIntegrity();
	}

	private IronManEnergy() {
	}

	// ---------------- v0.16.1: the energy shim -- v0.16.7 (user): real again for the Era I suits ----------------
	//
	// v0.16.7 (user) ERA I: the five Gantry Age suits (IronManEraOne.SUITS) have a reactor again -- per-suit capacity and
	// regen (IronManSuits: Mk I 600 / 1.0 per s .. Mk V 1000 / 2.5), stored per suit in the synced TonyStarkState.suitEnergy
	// map while worn and on the armour stacks (SUIT_ENERGY) when racked / crated, exactly as before v0.16.1. Every move pays
	// its kit cost (IronManEraOne.pay), held / toggled moves drain per second (IronManEraOne.drainTick), the Mk III's flight
	// drains 6 (sprint 12) per second; at 0 the suit BROWNS OUT until it is back to 10% (TonyStarkState.brownout). Inside a
	// Stark Gantry (racked in range of one, or worn standing on its floor) it charges +50/s. Every LATER suit keeps the
	// v0.16.1 always-full shim: energy() / stackEnergy() read full, setEnergy() / addEnergy() do nothing for them.
	//
	// spend() / has() stay the always-true legacy shim on purpose, for EVERY suit: they are the pre-v0.16.1 helpers' own
	// costs (IronManDash, IronManGroundPound, the flamethrower...) which Era I moves may reuse -- the kit table is the one
	// price list, so those reused helpers must never charge a second time. Era I energy goes through drain().

	/** v0.16.7: an Era I suit that browned out comes back online at this fraction of its capacity. */
	public static final float BROWNOUT_RECOVER = 0.10f;
	/** v0.16.7: below this fraction the HUD warns LOW POWER. */
	public static final float LOW_POWER = 0.20f;
	/**
	 * v0.18.11 (user): how many seconds a reactor takes from 0 to 100%, the same for every Mark whatever its capacity: on a Suit Platform or a
	 * Stark Gantry, and standing powered down (1% every 3 seconds). Worn, or standing in Stay or Defense, each suit has its own slower rate
	 * ({@link IronManSuit#energyRegenPerSecond}).
	 */
	public static final int PLATFORM_CHARGE_SECONDS = 240, POWERED_DOWN_CHARGE_SECONDS = 300;
	/** v0.16.7 (user): the Mk III's flight drain per second (sprint flight: double). */
	public static final float ERA_ONE_FLIGHT_PER_SECOND = 2f; // v0.16.7 (user): was 6 -- reactors must last long missions
	public static final float ERA_ONE_SPRINT_FLIGHT_PER_SECOND = 4f; // v0.16.7 (user): was 12

	/** v0.16.7: does {@code suitId} have a real reactor (an Era I suit)? */
	public static boolean real(String suitId) {
		// v0.16.7 (user): Era II too ("all the armours should have energy levels")
		return com.projecthero.mod.ironman.ability.era1.IronManEraOne.hasReactor(suitId) && IronManSuits.byId(suitId) != null;
	}

	/** The suit's current energy: Era I -- the stored value (full until first used); every later suit -- always full. */
	public static float energy(ServerPlayer player, String suitId) {
		if (!real(suitId)) {
			return capacity(suitId);
		}
		Float v = TonyStark.state(player).suitEnergy.get(suitId);
		return v == null ? capacity(player, suitId) : Math.max(0f, Math.min(capacity(player, suitId), v));
	}

	/** A stack's carried energy: Era I -- its {@code SUIT_ENERGY} component (absent = full); later suits -- full. */
	public static float stackEnergy(net.minecraft.world.item.ItemStack stack, String suitId) {
		if (!real(suitId)) {
			return capacity(suitId);
		}
		Float v = stack.get(com.projecthero.mod.item.ModDataComponents.SUIT_ENERGY);
		return v == null ? capacity(suitId) : Math.max(0f, Math.min(capacity(suitId), v));
	}

	/** The suit's capacity ({@link IronManSuit#energyCapacity()}: Era I its own, later suits {@link #FULL}); 0 if unknown. */
	public static float capacity(String suitId) {
		IronManSuit suit = suitId == null ? null : IronManSuits.byId(suitId);
		return suit == null ? 0f : suit.energyCapacity();
	}

	/**
	 * v0.17.7 space: the suit's capacity for this player -- its own plus the player's Helium-3 Reactor Cells in it
	 * ({@link com.projecthero.mod.space.gear.Helium3Boost}, +100 each, at most 3 per suit; real reactors only).
	 */
	public static float capacity(net.minecraft.world.entity.player.Player player, String suitId) {
		float base = capacity(suitId);
		return base <= 0f || !real(suitId) ? base : base + com.projecthero.mod.space.gear.Helium3Boost.bonus(player, suitId);
	}

	public static float energyFraction(ServerPlayer player, String suitId) {
		float cap = capacity(player, suitId);
		return cap <= 0f ? 0f : Math.max(0f, Math.min(1f, energy(player, suitId) / cap));
	}

	/** Set an Era I suit's energy (clamped); hitting 0 browns it out, 10% brings it back. No-op for the later suits. */
	public static void setEnergy(ServerPlayer player, String suitId, float value) {
		if (!real(suitId)) {
			return;
		}
		float cap = capacity(player, suitId);
		float v = Math.max(0f, Math.min(cap, value));
		TonyStarkState s = TonyStark.state(player).copy();
		Float old = s.suitEnergy.get(suitId);
		boolean wasOut = s.brownout.contains(suitId);
		boolean out = v <= 0f || wasOut && v < cap * BROWNOUT_RECOVER;
		if (old != null && old == v && out == wasOut) {
			return; // nothing changed -- no attachment churn / resync
		}
		s.suitEnergy.put(suitId, v);
		if (out) {
			s.brownout.add(suitId);
		} else {
			s.brownout.remove(suitId);
		}
		player.setAttached(ModAttachments.TONY_STARK_STATE, s);
		if (out && !wasOut) {
			onBrownout(player, suitId);
		}
	}

	public static void addEnergy(ServerPlayer player, String suitId, float delta) {
		if (real(suitId) && delta != 0f) {
			setEnergy(player, suitId, energy(player, suitId) + delta);
		}
	}

	/**
	 * v0.16.7: take {@code amount} from an Era I suit's reactor. False (and nothing taken) when it is browned out or holds
	 * less than that. Always true for the later suits (no energy there).
	 */
	public static boolean drain(ServerPlayer player, String suitId, float amount) {
		if (!real(suitId)) {
			return true;
		}
		if (brownedOut(player, suitId)) {
			return false;
		}
		float e = energy(player, suitId);
		if (e < amount - 1.0e-4f) {
			return false;
		}
		setEnergy(player, suitId, e - amount);
		return true;
	}

	/**
	 * v0.16.7: a running drain (held / toggled move, flight, hover) -- takes what is asked, or whatever is left; false
	 * once the reactor is empty (the suit browns out then, so the caller should stop).
	 */
	public static boolean drainRunning(ServerPlayer player, String suitId, float amount) {
		if (!real(suitId)) {
			return true;
		}
		if (brownedOut(player, suitId)) {
			return false;
		}
		float e = energy(player, suitId);
		setEnergy(player, suitId, e - amount);
		return e - amount > 0f;
	}

	/** v0.16.7: has this Era I suit browned out (0 energy, not yet back to 10%)? Always false for the later suits. */
	public static boolean brownedOut(net.minecraft.world.entity.player.Player player, String suitId) {
		if (!real(suitId)) {
			return false;
		}
		if (com.projecthero.mod.ironman.ability.era1.EraThreeWraith.jammed(player) || com.projecthero.mod.ironman.ability.era1.EndoSymMoves.shorted(player)) {
			return true; // v0.18.11: hit by a Wraith's Blackout
		}
		TonyStarkState s = player.getAttachedOrElse(ModAttachments.TONY_STARK_STATE, null);
		return s != null && s.brownout.contains(suitId);
	}

	/** v0.18.11: a Wraith's Blackout -- the same stop as a brownout, without touching the charge (it works again by itself). */
	public static void jammed(ServerPlayer player, String suitId) {
		jammed(player, suitId, "message.projecthero.ironman.e3mk12.jammed");
	}

	/** The same with its own words. */
	public static void jammed(ServerPlayer player, String suitId, String message) {
		IronManSuitTicker.shutDownAllSystems(player, TonyStark.state(player), IronManSuits.byId(suitId));
		com.projecthero.mod.ironman.IronManFlight.setFlying(player, false);
		player.displayClientMessage(net.minecraft.network.chat.Component.translatable(message)
				.withStyle(net.minecraft.ChatFormatting.RED), true);
		IronManSounds.play(player, IronManSounds.POWER_FAIL, 0.8f, 0.9f);
	}

	/** v0.16.7: the suit just browned out -- everything it runs stops (flight / hover / held moves); armour still works. */
	private static void onBrownout(ServerPlayer player, String suitId) {
		if (suitId.equals(IronManArmor.wornSuitId(player))) {
			IronManSuitTicker.shutDownAllSystems(player, TonyStark.state(player), IronManSuits.byId(suitId));
			player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.projecthero.ironman.era1.brownout")
					.withStyle(net.minecraft.ChatFormatting.RED), true);
			IronManSounds.play(player, IronManSounds.POWER_FAIL, 0.8f, 0.8f);
		}
	}

	/** Legacy (pre-v0.16.1 helpers' own costs): always succeeds and deducts nothing -- see the note above. */
	public static boolean spend(ServerPlayer player, String suitId, float amount) {
		return true;
	}

	/** Legacy: always true -- see the note above. */
	public static boolean has(ServerPlayer player, String suitId, float amount) {
		return true;
	}

	/** Energy per second on a Suit Platform or a Stark Gantry (an Era I suit's platform needs a Gantry in range; the platform checks). */
	public static float platformEnergyPerSecond(IronManSuit suit) {
		return suit == null || !suit.hasReactor() ? 0f : suit.energyCapacity() / PLATFORM_CHARGE_SECONDS;
	}

	/**
	 * v0.18.11 (user): energy per second of a suit standing by itself: in Stay or Defense as when it is worn, powered down faster. Before
	 * whatever the suit spends.
	 */
	public static float standingEnergyPerSecond(String suitId, boolean poweredDown) {
		return !real(suitId) ? 0f : poweredDown ? capacity(suitId) / POWERED_DOWN_CHARGE_SECONDS : IronManSuits.byId(suitId).energyRegenPerSecond();
	}

	/**
	 * Energy per second of the worn suit: its own rate (user, 2026-12-31: the old numbers again). The Mk VIII's Solar Cells double it in
	 * sunlight and halve it at night, the Starbound's panels double it in sunlight and halve it under a roof.
	 */
	public static float wornEnergyPerSecond(ServerPlayer player, String suitId) {
		return !real(suitId) ? 0f : IronManSuits.byId(suitId).energyRegenPerSecond()
				* (com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves.SUIT.equals(suitId) ? com.projecthero.mod.ironman.ability.era1.EraTwoMk8Moves.solarMultiplier(player) : 1f)
				* com.projecthero.mod.ironman.ability.era1.EraThreeCommon.regenFactor(player, suitId)
				* (suitId.equals(IronManArmor.wornSuitId(player)) ? PartDamage.factor(player, PartDamage.CHEST) : 1f); // v0.18.12 (user): a damaged chest charges slower
	}

	/**
	 * v0.16.7 (user): one tick of a worn Era I suit's reactor -- once a second its own regen (a platform's charge and repair instead
	 * while the wearer stands on a complete Stark Gantry floor), and the flying suits' (Mk III / IV / V) flight drain every tick. No-op for the
	 * later suits.
	 */
	public static void tickRecharge(ServerPlayer player, IronManSuit suit) {
		if (suit == null || !suit.hasReactor() || !IronManArmor.hasChestplate(player, suit.id())) {
			return;
		}
		flightDrainTick(player, suit);
		if (player.level().getGameTime() % 20L == 0L) {
			rechargeStep(player, suit);
		}
	}

	/** v0.16.7: one tick of an Era I flier's (Mk III / IV / V) flight drain (2/s, sprint 4/s, boost 8/s); running dry lands it. Public for the gametests. */
	public static void flightDrainTick(ServerPlayer player, IronManSuit suit) {
		if (suit != null && suit.hasReactor() && suit.manualFlight() && com.projecthero.mod.ironman.IronManFlight.isFlying(player)) {
			float perSecond = player.isSprinting() ? ERA_ONE_SPRINT_FLIGHT_PER_SECOND : ERA_ONE_FLIGHT_PER_SECOND;
			if (com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.SUIT.equals(suit.id())) {
				perSecond *= com.projecthero.mod.ironman.ability.era1.EraOneMk7Moves.FLIGHT_DRAIN_MULTIPLIER; // v0.17.7 (user): the Silver Centurion drains x1.5
			}
			perSecond *= com.projecthero.mod.flight.FlightBoost.cost(player);
			if (!drainRunning(player, suit.id(), perSecond / 20f)) {
				com.projecthero.mod.ironman.IronManFlight.setFlying(player, false);
			}
		}
	}

	/**
	 * v0.16.7: one second of a worn Era I suit's reactor -- its own regen, or (standing on a complete Stark Gantry floor)
	 * a platform's charge and a {@link #platformIntegrityPerSecond} repair. Public for the gametests.
	 */
	public static void rechargeStep(ServerPlayer player, IronManSuit suit) {
		if (suit == null || !suit.hasReactor()) {
			return;
		}
		boolean gantry = com.projecthero.mod.ironman.ability.era1.EraOneGantry.onGantryFloor(player);
		float worn = wornEnergyPerSecond(player, suit.id());
		addEnergy(player, suit.id(), gantry ? Math.max(worn, capacity(player, suit.id()) / PLATFORM_CHARGE_SECONDS) : worn);
		if (gantry) {
			float max = suit.maxIntegrity();
			float cur = integrity(player, suit.id());
			if (cur < max) {
				setIntegrity(player, suit.id(), Math.min(max, cur + platformIntegrityPerSecond(suit, player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST))));
			} else {
				com.projecthero.mod.ironman.suit.PartyWear.clear(player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST)); // v0.18.11
			}
		}
	}

	// ---------------- integrity ----------------

	/**
	 * v0.17.7: every suit's max integrity in the last release (0.17.6). Integrity saved with no record of the max it was
	 * written against (a stack without {@code SUIT_INTEGRITY_MAX}, a worn-pool entry without a {@link TonyStarkState#hullMax})
	 * was written against these, and is rescaled proportionally to today's pool.
	 */
	public static final java.util.Map<String, Float> LEGACY_MAX_INTEGRITY = java.util.Map.of(
			"mark_1", 700f, "mark_1_v2", 850f, "mark_iii", 1400f, "mark_4", 1600f, "mark_v", 500f,
			"mark_2", 1000f, "mark_6", 2200f, "mark_vii", 2600f, "mark_9", 3200f, "mark_8", 4500f);

	/**
	 * v0.17.7: the Mk I / Mk II / Mk III pools during 0.17.7 testing (4000 / 4500 / 5000) -- a worn-pool entry marked in
	 * {@link TonyStarkState#hullScaled} was written against these (stacks from then carry their own stamped max).
	 */
	public static final java.util.Map<String, Float> TESTING_MAX_INTEGRITY = java.util.Map.of(
			"mark_1", 4000f, "mark_1_v2", 4500f, "mark_iii", 5000f);

	/**
	 * v0.17.7 (user, one armour system): {@code value} written against {@code writtenMax} (null = unknown: the 0.17.6 pool,
	 * {@link #LEGACY_MAX_INTEGRITY}), brought onto today's max proportionally and clamped to [0, max] -- a Mk I saved at
	 * 4000 / 4000 reads 600 / 600, a suit at 50% stays at 50%. Shared by stacks, the worn pool and the sentry / drone
	 * entities' saved integrity.
	 */
	public static float rescale(String suitId, float value, Float writtenMax) {
		float max = maxIntegrity(suitId);
		Float from = writtenMax != null ? writtenMax : suitId == null ? null : LEGACY_MAX_INTEGRITY.get(suitId);
		float v = from != null && from > 0f && Math.abs(from - max) > 1e-3f ? value * (max / from) : value;
		return Math.max(0f, Math.min(max, v));
	}

	public static float stackIntegrity(net.minecraft.world.item.ItemStack stack, String suitId) {
		Float v = stack.get(com.projecthero.mod.item.ModDataComponents.SUIT_INTEGRITY);
		if (v == null) {
			return maxIntegrity(suitId);
		}
		// v0.17.7: rescale a value stamped against a different max (absent = stamped before v0.17.7, i.e. the 0.17.6 pool)
		return rescale(suitId, v, stack.get(com.projecthero.mod.item.ModDataComponents.SUIT_INTEGRITY_MAX));
	}

	/**
	 * v0.17.7 (user, one armour system): bring every worn-pool integrity entry onto its suit's current max, proportionally,
	 * once -- an entry is written against {@link TonyStarkState#hullMax} (recorded by {@link #setIntegrity}); one with no
	 * record was written against the 0.17.6 pool, or (marked in {@link TonyStarkState#hullScaled}) the 0.17.7 testing pool.
	 * Called every server tick from {@code IronManSuitTicker}; a few map reads once everything is current.
	 */
	public static void migrateHull(ServerPlayer player) {
		TonyStarkState cur = TonyStark.state(player);
		boolean pending = false;
		for (java.util.Map.Entry<String, Float> e : cur.suitIntegrity.entrySet()) {
			Float written = cur.hullMax.get(e.getKey());
			pending |= written == null || Math.abs(written - maxIntegrity(e.getKey())) > 1e-3f;
		}
		if (!pending) {
			return;
		}
		TonyStarkState s = cur.copy();
		for (java.util.Map.Entry<String, Float> e : s.suitIntegrity.entrySet()) {
			String id = e.getKey();
			float max = maxIntegrity(id);
			Float written = s.hullMax.get(id);
			if (written == null && s.hullScaled.contains(id)) {
				written = TESTING_MAX_INTEGRITY.get(id);
			}
			if (written == null || Math.abs(written - max) > 1e-3f) {
				e.setValue(rescale(id, e.getValue(), written));
			}
			s.hullMax.put(id, max);
		}
		s.hullScaled.clear();
		player.setAttached(ModAttachments.TONY_STARK_STATE, s);
	}

	/**
	 * Write the suit's integrity onto an armour stack that is leaving a suit (unequip / store). The {@code energy}
	 * argument is ignored since v0.16.1 (kept so existing callers compile); the old energy component is cleared.
	 * v0.16.7 (user): an Era I piece carries its energy again (racks / the Suit Crate keep it).
	 */
	public static void stampStack(net.minecraft.world.item.ItemStack stack, float energy, float integrity) {
		String suitId = stack.getItem() instanceof com.projecthero.mod.ironman.item.IronManArmorItem a ? a.suitId() : null;
		if (suitId == null) {
			// v0.16.7 (user) Era II: a packed form (v0.17.7: only the Hulkbuster Uplink is left) carries its suit's charge
			com.projecthero.mod.ironman.suit.PortableForm form = com.projecthero.mod.ironman.suit.PortableForms.byItem(stack.getItem());
			suitId = form == null ? null : form.suitId();
		}
		if (real(suitId)) {
			stack.set(com.projecthero.mod.item.ModDataComponents.SUIT_ENERGY, Math.max(0f, Math.min(capacity(suitId), energy)));
		} else {
			stack.remove(com.projecthero.mod.item.ModDataComponents.SUIT_ENERGY);
		}
		stack.set(com.projecthero.mod.item.ModDataComponents.SUIT_INTEGRITY, Math.max(0f, integrity));
		if (suitId != null) {
			stack.set(com.projecthero.mod.item.ModDataComponents.SUIT_INTEGRITY_MAX, maxIntegrity(suitId)); // v0.17.7
		}
		HulkbusterHealth.follow(stack, integrity); // a Hulkbuster repaired in full has all its parts back
		PartDamage.follow(stack, integrity); // v0.18.12
	}

	/** Load an armour stack's carried integrity (v0.16.7: and an Era I suit's energy) into the player's suit pool. */
	public static void loadFromStack(ServerPlayer player, String suitId, net.minecraft.world.item.ItemStack stack) {
		setIntegrity(player, suitId, stackIntegrity(stack, suitId));
		if (real(suitId)) {
			setEnergy(player, suitId, stackEnergy(stack, suitId));
		}
	}

	public static float integrity(ServerPlayer player, String suitId) {
		// v0.17.7: never above today's max, even for the tick before migrateHull rescales an old entry
		return Math.min(maxIntegrity(suitId), TonyStark.state(player).suitIntegrity.getOrDefault(suitId, maxIntegrity(suitId)));
	}

	public static float integrityFraction(ServerPlayer player, String suitId) {
		return Math.max(0f, Math.min(1f, integrity(player, suitId) / Math.max(1f, maxIntegrity(suitId))));
	}

	public static void setIntegrity(ServerPlayer player, String suitId, float value) {
		TonyStarkState s = TonyStark.state(player).copy();
		s.suitIntegrity.put(suitId, Math.max(0f, Math.min(maxIntegrity(suitId), value)));
		s.hullMax.put(suitId, maxIntegrity(suitId)); // v0.17.7: written on today's scale (migrateHull rescales it if the max changes)
		s.hullScaled.remove(suitId);
		player.setAttached(ModAttachments.TONY_STARK_STATE, s);
		net.minecraft.world.item.ItemStack chest = player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST);
		if (suitId != null && suitId.equals(PartDamage.suitOf(chest))) {
			PartDamage.follow(chest, s.suitIntegrity.get(suitId)); // v0.18.12: a part took the hit, or the worst was repaired
		}
	}

	/** v0.18.12: the suit spends this much of itself (nanites). No hit, so it is taken from all its parts alike. */
	public static void useUp(ServerPlayer player, String suitId, float amount) {
		float now = integrity(player, suitId), max = Math.max(1f, maxIntegrity(suitId)), next = Math.max(0f, now - amount);
		net.minecraft.world.item.ItemStack chest = player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST);
		if (suitId != null && suitId.equals(PartDamage.suitOf(chest))) {
			PartDamage.used(chest, now / max, next / max);
		}
		setIntegrity(player, suitId, next);
	}

	public static void damageIntegrity(ServerPlayer player, String suitId, float amount) {
		if (suitId != null && suitId.equals(HulkbusterHealth.worn(player)) && HulkbusterShield.takeRaw(player, null, amount)) {
			return; // v0.18.11: off the suit they are sealed in, with all that follows
		}
		setIntegrity(player, suitId, integrity(player, suitId) - amount);
	}

	/**
	 * v0.18.11 (user: "should take a full 10 minutes to fully repair an armour from 0-100% integrity"): how long a Suit Platform, or the
	 * Gantry floor, takes over a wreck. Every Mark, the Hulkbusters and suits back from a House Party ({@code PartyWear}) included.
	 */
	public static final int REPAIR_SECONDS = 600;

	/** How long a full repair of {@code suitId} takes; {@code chest}: its chestplate (may be empty). One time for all of them today. */
	public static int repairSeconds(String suitId, net.minecraft.world.item.ItemStack chest) {
		return REPAIR_SECONDS;
	}

	/** Integrity per second a docked suit repairs. The one place that says so. */
	public static float platformIntegrityPerSecond(IronManSuit suit, net.minecraft.world.item.ItemStack chest) {
		return suit == null ? 0f : maxIntegrity(suit.id()) / repairSeconds(suit.id(), chest);
	}

	/** The same, for one that was at no party. */
	public static float platformIntegrityPerSecond(IronManSuit suit) {
		return platformIntegrityPerSecond(suit, net.minecraft.world.item.ItemStack.EMPTY);
	}

	/** Seconds until a docked suit is whole again, from what it has left (0..1) of a repair that takes {@code whole} seconds. */
	public static int repairSecondsLeft(float fraction, int whole) {
		return net.minecraft.util.Mth.ceil((1f - net.minecraft.util.Mth.clamp(fraction, 0f, 1f)) * whole - 0.01f);
	}

	/**
	 * Integrity lost per point of damage the wearer takes (v0.17.7: 1:1). Kept as a named constant because Ultron's
	 * hull-damage bonus scales from it.
	 */
	public static final float INTEGRITY_PER_DAMAGE = 1.0f;
}
