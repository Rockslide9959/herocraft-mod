package com.projecthero.mod.item;

import java.util.UUID;

import com.projecthero.mod.ProjectHeroMod;

import com.mojang.serialization.Codec;

import net.minecraft.core.Registry;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;

/**
 * Custom item data components.
 *
 * <p>{@link #BOUND_OWNER} persists which player's summon key an individual Mjolnir stack answers
 * to (set via shift-right-click -- see {@link com.projecthero.mod.item.MjolnirItem}), independent of
 * {@code Projectile}'s transient per-entity owner field, which only exists while a specific
 * throw/drop is actually in flight.
 *
 * <p>{@link #HAMMER_ID} and {@link #HAMMER_GENERATION} together are the hammer's <em>identity</em>,
 * and they are what makes recall-from-an-unloaded-chunk safe. See
 * {@link com.projecthero.mod.hammer.MjolnirRegistry} for the full scheme; in short, the id names one
 * specific hammer across item stacks, entities, dimensions and server restarts, and the generation
 * counter lets a reconstructed hammer invalidate every older physical copy of itself on sight, so
 * "original + reconstructed" can never coexist.
 */
public final class ModDataComponents {
	public static final DataComponentType<UUID> BOUND_OWNER = register("bound_owner",
			DataComponentType.<UUID>builder()
					.persistent(UUIDUtil.CODEC)
					.networkSynchronized(UUIDUtil.STREAM_CODEC)
					.build());

	/**
	 * The display name of {@link #BOUND_OWNER}, captured at bind time. A UUID is the identity that
	 * matters, but it's meaningless to read -- and a client rendering the tooltip has no way to look
	 * a UUID back up to a name, so the name has to travel with the stack for "Bound to: Thor" to be
	 * renderable at all. Purely cosmetic: nothing ever compares against it.
	 */
	public static final DataComponentType<String> BOUND_OWNER_NAME = register("bound_owner_name",
			DataComponentType.<String>builder()
					.persistent(Codec.STRING)
					.networkSynchronized(ByteBufCodecs.STRING_UTF8)
					.build());

	/**
	 * Stable per-hammer identity. Assigned the first time the server sees a Mjolnir stack anywhere
	 * (inventory tick, entity tick, or bind) and never changed afterward, so the same hammer can be
	 * followed from hand to chest to thrown entity to an unloaded chunk and back.
	 */
	public static final DataComponentType<UUID> HAMMER_ID = register("hammer_id",
			DataComponentType.<UUID>builder()
					.persistent(UUIDUtil.CODEC)
					.networkSynchronized(UUIDUtil.STREAM_CODEC)
					.build());

	/**
	 * Duplication guard. Every physical copy of a hammer carries the generation it was created at;
	 * the authoritative current generation lives in the registry. A recall that has to
	 * <em>reconstruct</em> a hammer (because the real one is in an unloaded chunk or another
	 * dimension) bumps the generation, which instantly turns every older copy into a stale ghost --
	 * they delete themselves the moment they are ticked again. See
	 * {@link com.projecthero.mod.hammer.MjolnirRegistry#isStale}.
	 */
	public static final DataComponentType<Integer> HAMMER_GENERATION = register("hammer_generation",
			DataComponentType.<Integer>builder()
					.persistent(Codec.INT)
					.networkSynchronized(ByteBufCodecs.VAR_INT)
					.build());

	/**
	 * Suit charge carried on an Iron Man armour {@link net.minecraft.world.item.ItemStack} while it is
	 * out of a suit -- in an inventory or on a Suit Platform. Stamped when a suit is taken off / stored,
	 * read back when it is put on / deployed, so a suit's energy travels with the armour instead of
	 * resetting to zero (spec "changes 9"). Absent means "assume a full charge" (a freshly fabricated
	 * suit ships charged).
	 */
	public static final DataComponentType<Float> SUIT_ENERGY = register("suit_energy",
			DataComponentType.<Float>builder()
					.persistent(Codec.FLOAT)
					.networkSynchronized(ByteBufCodecs.FLOAT)
					.build());

	/** Companion to {@link #SUIT_ENERGY}: suit integrity (0..100). Absent means 100. */
	public static final DataComponentType<Float> SUIT_INTEGRITY = register("suit_integrity",
			DataComponentType.<Float>builder()
					.persistent(Codec.FLOAT)
					.networkSynchronized(ByteBufCodecs.FLOAT)
					.build());

	/**
	 * v0.17.7: the suit's max integrity when {@link #SUIT_INTEGRITY} was stamped, so a stack is rescaled proportionally if
	 * that max changes later (the Mk I / Mk II / Mk III went 700 / 850 / 1400 -> 4000 / 4500 / 5000). Absent = stamped
	 * before v0.17.7 ({@code IronManEnergy#stackIntegrity}).
	 */
	public static final DataComponentType<Float> SUIT_INTEGRITY_MAX = register("suit_integrity_max",
			DataComponentType.<Float>builder()
					.persistent(Codec.FLOAT)
					.networkSynchronized(ByteBufCodecs.FLOAT)
					.build());

	/**
	 * Firearm magazine: rounds currently loaded (0..the weapon's magazine size). Absent means "full"
	 * so a freshly crafted or {@code /give}n gun is ready to fire. Persistent + network-synced so the
	 * HUD reads it with no round trip and the count survives drop / relog / inventory transfer.
	 */
	public static final DataComponentType<Integer> FIREARM_MAGAZINE = register("firearm_magazine",
			DataComponentType.<Integer>builder()
					.persistent(Codec.INT)
					.networkSynchronized(ByteBufCodecs.VAR_INT)
					.build());

	/**
	 * Absolute game time at which the in-progress reload (or, for the shotgun, the current shell)
	 * finishes. {@code 0} / absent means "not reloading". Server-authoritative; synced so the client
	 * can draw the reload bar.
	 */
	public static final DataComponentType<Long> FIREARM_RELOAD_END = register("firearm_reload_end",
			DataComponentType.<Long>builder()
					.persistent(Codec.LONG)
					.networkSynchronized(ByteBufCodecs.VAR_LONG)
					.build());

	/**
	 * Absolute game time of this weapon's last shot -- gates fire rate and the pump / bolt cycle.
	 * Server-authoritative; synced only so the client can grey the HUD during a cycle.
	 */
	public static final DataComponentType<Long> FIREARM_LAST_FIRED = register("firearm_last_fired",
			DataComponentType.<Long>builder()
					.persistent(Codec.LONG)
					.networkSynchronized(ByteBufCodecs.VAR_LONG)
					.build());

	/**
	 * v0.18.12: what each of the six parts of an Iron Man suit (not the Hulkbusters) has left, 0..1, on its CHESTPLATE: helmet, chest, left /
	 * right arm, left / right leg ({@code ironman.PartDamage}). Absent = all whole.
	 */
	public static final DataComponentType<java.util.List<Float>> SUIT_PARTS = register("suit_parts",
			DataComponentType.<java.util.List<Float>>builder()
					.persistent(Codec.FLOAT.listOf())
					.networkSynchronized(ByteBufCodecs.FLOAT.apply(ByteBufCodecs.list(8)))
					.build());

	/**
	 * Retired: what each of a Hulkbuster's six parts had lost and the mask of the broken ones, from the time the parts had health of their
	 * own (v0.18.11 test builds, and the V2 before). Only read, to bring such a suit over ({@code ironman.HulkbusterHealth#fromPartHealth});
	 * it must stay registered, or those chestplates don't load.
	 */
	public static final DataComponentType<java.util.List<Float>> HULKBUSTER_PARTS = register("hulkbuster_parts",
			DataComponentType.<java.util.List<Float>>builder()
					.persistent(Codec.FLOAT.listOf())
					.networkSynchronized(ByteBufCodecs.FLOAT.apply(ByteBufCodecs.list(8)))
					.build());

	/**
	 * v0.17.7 (user-approved Hulkbuster moveset): the Veronica Replacement Pod charges of a Hulkbuster I, on its CHESTPLATE --
	 * {@code [charges, since]}: the charges stored and the game time the next one started regenerating
	 * ({@code ironman.HulkbusterParts#podCharges}). Absent = full.
	 */
	/**
	 * v0.17.7 (user): a Hulkbuster's (I; v0.18.11: and V2) broken parts, on its CHESTPLATE -- the low bits broken, bits 12 up already ejected
	 * (a replacement on its way). Absent = all whole. {@code ironman.HulkbusterParts}.
	 */
	public static final DataComponentType<Integer> HULKBUSTER_PIECES = register("hulkbuster_pieces",
			DataComponentType.<Integer>builder()
					.persistent(com.mojang.serialization.Codec.INT)
					.networkSynchronized(ByteBufCodecs.VAR_INT)
					.build());

	/**
	 * Retired: the countdown of a Hulkbuster with a broken chest (v0.18.11 test builds). Never read; registered so those chestplates load.
	 */
	public static final DataComponentType<Long> HULKBUSTER_CORE = register("hulkbuster_core",
			DataComponentType.<Long>builder()
					.persistent(Codec.LONG)
					.networkSynchronized(ByteBufCodecs.VAR_LONG)
					.build());

	public static final DataComponentType<java.util.List<Long>> HULKBUSTER_PODS = register("hulkbuster_pods",
			DataComponentType.<java.util.List<Long>>builder()
					.persistent(Codec.LONG.listOf())
					.networkSynchronized(ByteBufCodecs.VAR_LONG.apply(ByteBufCodecs.list(4)))
					.build());

	/**
	 * v0.17.1 (user: "add all these flash suits"): which look a Flash Suit piece wears -- a
	 * {@link com.projecthero.mod.flash.FlashSuitStyle} id, kept on each piece so it travels with the armour, into and out
	 * of the Flash Ring (whose CONTAINER holds the pieces). Absent (or unknown) = the original suit. Synced, so every viewer
	 * draws the same look.
	 */
	public static final DataComponentType<String> FLASH_SUIT_STYLE = register("flash_suit_style",
			DataComponentType.<String>builder()
					.persistent(Codec.STRING)
					.networkSynchronized(ByteBufCodecs.STRING_UTF8)
					.build());

	private ModDataComponents() {
	}

	public static void initialize() {
		// Classes are loaded (and their component types registered) simply by referencing this
		// class; this method exists so ProjectHeroMod has an explicit, readable init call.
	}

	private static <T> DataComponentType<T> register(String path, DataComponentType<T> type) {
		ResourceKey<DataComponentType<?>> key = ResourceKey.create(Registries.DATA_COMPONENT_TYPE, ProjectHeroMod.id(path));
		return Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, key, type);
	}
}
