package com.projecthero.mod.attachment;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.grave.GraveboundState;
import com.projecthero.mod.hero.data.ExperimentalState;
import com.projecthero.mod.ironman.data.TonyStarkState;

import java.util.UUID;

import com.mojang.serialization.Codec;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;

import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;

/**
 * Persistent/synced per-player state used by the Thor powers. Kept as plain attachments (rather
 * than a bespoke SavedData object) since none of this needs to be queried outside of the owning
 * player.
 */
public final class ModAttachments {
	/**
	 * Comma-separated keys of the non-experimental Primary powers a player holds, oldest first. Drives the
	 * "hold two Primary powers, the oldest is replaced" rule in {@link com.projecthero.mod.hero.HeroTiers}.
	 */
	public static final AttachmentType<String> PRIMARY_ORDER = AttachmentRegistry.create(
			ProjectHeroMod.id("primary_order"),
			builder -> builder.persistent(Codec.STRING).copyOnDeath().initializer(() -> ""));

	/**
	 * v0.18.7: comma-separated power keys whose grant choice is still open (an operator granted Titan Shifting and the
	 * player has not picked a Titan yet). Saved, so the menu comes back on the next join. See
	 * {@link com.projecthero.mod.hero.GrantChoices}.
	 */
	public static final AttachmentType<String> GRANT_CHOICE_PENDING = AttachmentRegistry.create(
			ProjectHeroMod.id("grant_choice_pending"),
			builder -> builder.persistent(Codec.STRING).copyOnDeath().initializer(() -> ""));

	/**
	 * Hidden worthiness score. See {@link com.projecthero.mod.worthiness.Worthiness}. {@code copyOnDeath()}
	 * is required here -- a player death/respawn creates a new player entity instance, and without it
	 * this (like any Fabric attachment) silently resets to its initializer instead of carrying over.
	 * Worthiness must survive death: the whole cross-dimension summon design hinges on a player who
	 * dies holding Mjolnir still being worthy enough to call it back after respawning.
	 */
	public static final AttachmentType<Integer> WORTHINESS = AttachmentRegistry.create(
			ProjectHeroMod.id("worthiness"),
			builder -> builder.persistent(Codec.INT).copyOnDeath().initializer(() -> 0)
					// Synced to the owning client so it can tell whether the player is Thor (e.g. the
					// "Your Power" info screen). targetOnly: no other player needs a worthiness score.
					.syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()));

	/** Storm Energy resource bar value, synced only to the owning player for HUD rendering. */
	public static final AttachmentType<Float> STORM_ENERGY = AttachmentRegistry.create(
			ProjectHeroMod.id("storm_energy"),
			builder -> builder.persistent(Codec.FLOAT)
					.initializer(() -> 100.0f)
					.syncWith(ByteBufCodecs.FLOAT, AttachmentSyncPredicate.targetOnly()));

	/**
	 * Whether the player currently has Thor flight toggled on. Not persisted across restarts, but
	 * synced to everyone (not just the owning player) so third-person viewers can render the flight
	 * lean/arm pose and so the owning client can drive its own looping flight ambience sound.
	 */
	public static final AttachmentType<Boolean> FLYING = AttachmentRegistry.create(
			ProjectHeroMod.id("thor_flying"),
			builder -> builder.initializer(() -> false)
					.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));

	/** Per-ability cooldowns (Lightning Strike, Thunderclap, Storm Call, Chain Lightning, ...). Not persisted. */
	public static final AttachmentType<CooldownState> COOLDOWNS = AttachmentRegistry.create(
			ProjectHeroMod.id("thor_cooldowns"),
			builder -> builder.initializer(CooldownState::new)
					.syncWith(CooldownState.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

	/** Whether Lightning Laser is currently being fired (held-key, continuous-drain ability). */
	public static final AttachmentType<Boolean> LASER_ACTIVE = AttachmentRegistry.create(
			ProjectHeroMod.id("thor_laser_active"),
			builder -> builder.initializer(() -> false));

	/**
	 * Ticks the player has been charging God of Thunder's Wrath (hold Z). Zero = not charging;
	 * {@code >= 100} fires the ultimate. Not persisted; synced to the owning client so the HUD can
	 * draw the 5-second buildup bar without a round trip.
	 */
	public static final AttachmentType<Integer> THOR_WRATH_CHARGE = AttachmentRegistry.create(
			ProjectHeroMod.id("thor_wrath_charge"),
			builder -> builder.initializer(() -> 0)
					.syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()));

	/** Active Storm Call state, if any. Not persisted. */
	public static final AttachmentType<StormCallState> STORM_CALL_STATE = AttachmentRegistry.create(
			ProjectHeroMod.id("thor_storm_call_state"),
			builder -> builder.initializer(StormCallState::new));

	/**
	 * Ticks remaining of "hammerless flight" grace -- see {@link com.projecthero.mod.power.ThorPowers}'s
	 * throw/flight handling. Zero means no grace is active. Counts down in whole ticks rather than
	 * storing an expiry game-time so it never depends on anything client-side, per the explicit
	 * "ticks, not client FPS" requirement.
	 *
	 * <p>Deliberately not persisted and not {@code copyOnDeath()}: a fresh player instance (death,
	 * respawn, or relogin) starts at the initializer value of 0, which is exactly the "clear it"
	 * behavior a temporary flight grace needs on both of those -- see {@link ThorPowers}'
	 * "lifecycle safety nets" section. Synced to the owning client only, so the HUD can show a
	 * countdown without a round trip.
	 */
	public static final AttachmentType<Integer> HAMMERLESS_FLIGHT_TICKS = AttachmentRegistry.create(
			ProjectHeroMod.id("thor_hammerless_flight_ticks"),
			builder -> builder.initializer(() -> 0)
					.syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()));

	/**
	 * v0.18.5: whether this Thor is in his limited "storm flight" (flying without Mjolnir / Stormbreaker in hand, see
	 * {@link com.projecthero.mod.power.ThorStormFlight}). Synced to everyone so every viewer draws the lightning trail. Not persisted.
	 */
	public static final AttachmentType<Boolean> THOR_STORM_FLIGHT = AttachmentRegistry.create(
			ProjectHeroMod.id("thor_storm_flight"),
			builder -> builder.initializer(() -> false)
					.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));

	/** v0.18.5: ticks flown in the current storm flight (server only, never synced: no client timer, no HUD). */
	public static final AttachmentType<Integer> THOR_STORM_FLIGHT_TICKS = AttachmentRegistry.create(
			ProjectHeroMod.id("thor_storm_flight_ticks"),
			builder -> builder.initializer(() -> 0));

	/** v0.18.5: the game time storm flight can start again (server only). 0 = ready. */
	public static final AttachmentType<Long> THOR_STORM_FLIGHT_READY = AttachmentRegistry.create(
			ProjectHeroMod.id("thor_storm_flight_ready"),
			builder -> builder.initializer(() -> 0L));

	/**
	 * The {@link com.projecthero.mod.item.ModDataComponents#HAMMER_ID} of the Mjolnir this player has
	 * bound, or absent. This -- not what is in their hands -- is the single source of truth for
	 * whether they have the Power of Thor (see {@link com.projecthero.mod.power.ThorPassives}) and for
	 * which hammer their call key summons.
	 *
	 * <p>Persistent <em>and</em> {@code copyOnDeath()}: dying must not cost you your hammer, since
	 * the headline scenario for the whole persistence system is "lose it, die, respawn elsewhere,
	 * call it back". Synced to the owning client so the tooltip and HUD can tell whether this is
	 * <em>your</em> hammer without a round trip.
	 */
	public static final AttachmentType<UUID> BOUND_HAMMER_ID = AttachmentRegistry.create(
			ProjectHeroMod.id("thor_bound_hammer"),
			builder -> builder.persistent(UUIDUtil.CODEC)
					.copyOnDeath()
					.syncWith(UUIDUtil.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

	/**
	 * v0.15.1: the {@link com.projecthero.mod.item.ModDataComponents#HAMMER_ID} of the Stormbreaker bound to this
	 * player (it binds to the first worthy player who carries it -- see
	 * {@link com.projecthero.mod.stormbreaker.StormbreakerItem#inventoryTick}), or absent. Lets the call key bring
	 * Stormbreaker back from anywhere, interchangeably with Mjolnir. Grants no powers of its own. Persistent and
	 * {@code copyOnDeath()} for the same reason as {@link #BOUND_HAMMER_ID}.
	 */
	public static final AttachmentType<UUID> BOUND_STORMBREAKER_ID = AttachmentRegistry.create(
			ProjectHeroMod.id("thor_bound_stormbreaker"),
			builder -> builder.persistent(UUIDUtil.CODEC)
					.copyOnDeath()
					.syncWith(UUIDUtil.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

	/**
	 * v0.15.3: Thor's N weapon selector -- a bit per {@link com.projecthero.mod.hammer.ThorWeapon} (bit = ordinal) that
	 * is set while that weapon is INACTIVE, i.e. never called by R. 0 (the default) = both active, the pre-v0.15.3
	 * behaviour. Persistent, kept through death, synced to the owner (the N screen reads it). Only
	 * {@link com.projecthero.mod.hammer.ThorWeaponSelection} writes it.
	 */
	public static final AttachmentType<Integer> THOR_WEAPONS_INACTIVE = AttachmentRegistry.create(
			ProjectHeroMod.id("thor_weapons_inactive"),
			builder -> builder.persistent(Codec.INT)
					.copyOnDeath()
					.initializer(() -> 0)
					.syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()));

	/**
	 * v0.18.3: the look of Thor's Armour picked on the N screen -- a {@link com.projecthero.mod.thorarmor.ThorSuit} ordinal (absent =
	 * Classic). Cosmetic only. Kept through death and synced to every player, since everyone has to draw the chosen suit and cape.
	 */
	public static final AttachmentType<Integer> THOR_SUIT = AttachmentRegistry.create(
			ProjectHeroMod.id("thor_suit"),
			builder -> builder.persistent(Codec.INT)
					.copyOnDeath()
					.syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all()));

	/**
	 * v0.12.16: true once a Thor has deliberately released their hold on the hammer (unbound it) and has
	 * not bound one since. If they then gain another power they lose their worthiness
	 * ({@code HeroTiers.unworthyIfHammerReleased}) so they cannot lift Mjolnir back up and stack it on top.
	 */
	public static final AttachmentType<Boolean> HAMMER_RELEASED = AttachmentRegistry.create(
			ProjectHeroMod.id("thor_hammer_released"),
			builder -> builder.persistent(com.mojang.serialization.Codec.BOOL)
					.copyOnDeath()
					.initializer(() -> false));

	/**
	 * Game time of the last damage that got through, used only to gate the very mild Power of Thor
	 * regeneration. Not persisted -- a fresh login is as good as being out of combat.
	 */
	public static final AttachmentType<Long> LAST_HURT_TICK = AttachmentRegistry.create(
			ProjectHeroMod.id("thor_last_hurt_tick"),
			builder -> builder.initializer(() -> 0L));

	/**
	 * Whether the player currently has <em>experimental</em> flight engaged (Flight power, Wind Flight,
	 * Psychic Flight, Magnetic Flight, ...). Completely independent of Thor's {@link #FLYING}: separate
	 * key, separate lifecycle, and hero flight refuses to engage while Thor flight is active. Not
	 * persisted (a relog drops you safely); synced to everyone so third-person pose/HUD can react.
	 */
	public static final AttachmentType<Boolean> HERO_FLYING = AttachmentRegistry.create(
			ProjectHeroMod.id("hero_flying"),
			builder -> builder.initializer(() -> false)
					.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));

	/**
	 * All experimental-mutation state (owned powers, active power, ability cooldowns, toggle/cycle
	 * states, power resources, research progression) in one isolated namespaced key. Persistent and
	 * {@code copyOnDeath()} -- permanently-unlocked powers and long cooldowns must survive death and
	 * relog (spec section 20). Synced to the owning client only, for the six-slot HUD and the
	 * power-selection wheel. Completely separate from every Thor attachment above.
	 */
	public static final AttachmentType<ExperimentalState> EXPERIMENTAL_STATE = AttachmentRegistry.create(
			ProjectHeroMod.id("experimental_state"),
			builder -> builder.persistent(ExperimentalState.CODEC)
					.copyOnDeath()
					.initializer(ExperimentalState::new)
					.syncWith(ByteBufCodecs.fromCodecWithRegistries(ExperimentalState.CODEC), AttachmentSyncPredicate.targetOnly()));

	/**
	 * Whether the player currently has Iron Man suit flight engaged (repulsor flight). Independent of
	 * Thor's {@link #FLYING} and experimental {@link #HERO_FLYING}: separate key, separate lifecycle.
	 * Not persisted (a relog drops you safely); synced to everyone so third-person pose/HUD can react.
	 */
	public static final AttachmentType<Boolean> IRON_MAN_FLYING = AttachmentRegistry.create(
			ProjectHeroMod.id("iron_man_flying"),
			builder -> builder.initializer(() -> false)
					.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));

	/**
	 * v0.18.11: the id of the Iron Man suit a squad mate has lent this player and that is shut round them ({@code SentryLend}); absent = none.
	 * Saved, so that whoever logs back in after a crash with the suit gone is set right again; synced to everyone for the flight's look.
	 */
	public static final AttachmentType<String> LENT_SUIT = AttachmentRegistry.create(
			ProjectHeroMod.id("iron_man_lent_suit"),
			builder -> builder.persistent(com.mojang.serialization.Codec.STRING)
					.syncWith(ByteBufCodecs.STRING_UTF8, AttachmentSyncPredicate.all()));

	/** v0.18.11: in a lent suit, the game time its Repulsor Blast is ready again (their own HUD): {@code ironman.entity.LentRepulsor}. */
	public static final AttachmentType<Long> LENT_BLAST = AttachmentRegistry.create(
			ProjectHeroMod.id("iron_man_lent_blast"), builder -> builder.syncWith(ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.targetOnly()));

	/** v0.18.11: a lent suit coming to this entity in twelve parts (a squad mate, a dog, or the suit's own place): {@code ironman.entity.LentParts}. */
	public static final AttachmentType<com.projecthero.mod.ironman.suit.MicroRepeaterCall.State> LENT_PARTS = AttachmentRegistry.create(
			ProjectHeroMod.id("iron_man_lent_parts"),
			builder -> builder.syncWith(com.projecthero.mod.ironman.suit.MicroRepeaterCall.State.STREAM_CODEC, AttachmentSyncPredicate.all()));

	/** v0.18.11: the suits a Mk XIV wearer leads, for their own HUD (absent = none): {@code ironman.ability.era1.LegionCalls}. */
	public static final AttachmentType<com.projecthero.mod.ironman.ability.era1.LegionCalls.Roster> LEGION_ROSTER = AttachmentRegistry.create(
			ProjectHeroMod.id("iron_man_legion_roster"),
			builder -> builder.syncWith(com.projecthero.mod.ironman.ability.era1.LegionCalls.Roster.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

	/** v0.18.12: where the nearest other suit of somebody in a suit is, for their own HUD (absent = nowhere). */
	public static final AttachmentType<com.projecthero.mod.ironman.suit.NearestSuit> NEAREST_SUIT = AttachmentRegistry.create(ProjectHeroMod.id("iron_man_nearest_suit"),
			builder -> builder.syncWith(com.projecthero.mod.ironman.suit.NearestSuit.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

	/** v0.18.11 (user): what a player has told their Iron Man suits to do by themselves ({@code ironman.data.SuitOrders}). */
	public static final AttachmentType<com.projecthero.mod.ironman.data.SuitOrders> SUIT_ORDERS = AttachmentRegistry.create(ProjectHeroMod.id("iron_man_suit_orders"),
			builder -> builder.persistent(com.projecthero.mod.ironman.data.SuitOrders.CODEC).copyOnDeath()
					.syncWith(com.projecthero.mod.ironman.data.SuitOrders.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

	/** v0.18.11: who Shift + H, held right now, is about to send a suit to (synced to the sender only; absent = nobody). */
	public static final AttachmentType<com.projecthero.mod.ironman.entity.SentrySend.To> IRON_MAN_SEND_TO = AttachmentRegistry.create(
			ProjectHeroMod.id("iron_man_send_to"),
			builder -> builder.syncWith(com.projecthero.mod.ironman.entity.SentrySend.To.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

	/** v0.18.11: who looks after an animal that can't be tamed (last rode or fed it), so a suit can go to it ({@code PetBody}). */
	public static final AttachmentType<java.util.UUID> PET_KEEPER = AttachmentRegistry.create(
			ProjectHeroMod.id("pet_keeper"), builder -> builder.persistent(UUIDUtil.CODEC));

	/** v0.18.11: a mount flying in a suit: since when (game time), times 4, plus what it is doing ({@code ironman.entity.PetFlight}); none = on the ground. */
	public static final AttachmentType<Long> PET_FLIGHT = AttachmentRegistry.create(
			ProjectHeroMod.id("pet_flight"), builder -> builder.persistent(com.mojang.serialization.Codec.LONG)
					.syncWith(ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.all()));

	/** v0.18.11: a lent suit coming off this entity in twelve parts, and whom those fly to. */
	public static final AttachmentType<com.projecthero.mod.ironman.entity.LentParts.Leaving> LENT_LEAVING = AttachmentRegistry.create(
			ProjectHeroMod.id("iron_man_lent_leaving"),
			builder -> builder.syncWith(com.projecthero.mod.ironman.entity.LentParts.Leaving.STREAM_CODEC, AttachmentSyncPredicate.all()));

	/**
	 * "changes 22": whether the player is flying on a bare {@link com.projecthero.mod.ironman.item.RepulsorItem}
	 * worn in the boots slot. Deliberately a <em>separate</em> flag from {@link #IRON_MAN_FLYING}:
	 * repulsor boots are not a suit, have none of a suit's energy / integrity / altitude rules, and
	 * must not make {@code IronManFlight}'s per-tick suit checks fire. Not persisted; synced to
	 * everyone so the thruster pose and particles read the same as suit flight.
	 */
	public static final AttachmentType<Boolean> REPULSOR_BOOTS_FLYING = AttachmentRegistry.create(
			ProjectHeroMod.id("repulsor_boots_flying"),
			builder -> builder.initializer(() -> false)
					.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));

	/**
	 * "changes 19": whether the worn Iron Man helmet's faceplate is currently open (revealing the
	 * pilot's face). Toggled with the H key while wearing any Iron Man armour. Not persisted (a relog
	 * closes it); synced to everyone so every viewer sees the open visor.
	 */
	public static final AttachmentType<Boolean> IRON_MAN_FACEPLATE_OPEN = AttachmentRegistry.create(
			ProjectHeroMod.id("iron_man_faceplate_open"),
			builder -> builder.initializer(() -> false)
					.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));

	/** v0.18.11 (user): Tony Stark out of his suit has something H would call or put on ({@code IronManHKey}); only its owner's client reads it. */
	public static final AttachmentType<Boolean> IRON_MAN_H_READY = AttachmentRegistry.create(
			ProjectHeroMod.id("iron_man_h_ready"),
			builder -> builder.initializer(() -> false)
					.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.targetOnly()));

	/** v0.18.11: a tap of H would bring one of this player's suits in right now (the key in the HUD's suit panel); only their own client reads it. */
	public static final AttachmentType<Boolean> IRON_MAN_H_CALLS = AttachmentRegistry.create(
			ProjectHeroMod.id("iron_man_h_calls"),
			builder -> builder.initializer(() -> false)
					.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.targetOnly()));

	/** v0.18.11: and which suit that would be ("" = more than one, or not known); only their own client reads it. */
	public static final AttachmentType<String> IRON_MAN_H_SUIT = AttachmentRegistry.create(
			ProjectHeroMod.id("iron_man_h_suit"),
			builder -> builder.initializer(() -> "")
					.syncWith(ByteBufCodecs.STRING_UTF8, AttachmentSyncPredicate.targetOnly()));

	/** v0.18.11 (user): a squad mate or their dog has one of this player's suits, so Shift + H sends it back to Sentry Mode; only their own client reads it. */
	public static final AttachmentType<Boolean> IRON_MAN_LENT_OUT = AttachmentRegistry.create(
			ProjectHeroMod.id("iron_man_lent_out"),
			builder -> builder.initializer(() -> false)
					.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.targetOnly()));

	/** v0.18.11 Hulkbuster V2: its running suit-up / suit-down, synced to every viewer, never persisted (a log-out just leaves the suit worn). */
	public static final AttachmentType<com.projecthero.mod.ironman.hulkbuster2.HulkbusterBuild> HULKBUSTER_2_BUILD =
			AttachmentRegistry.create(ProjectHeroMod.id("hulkbuster_2_build"),
					builder -> builder.syncWith(com.projecthero.mod.ironman.hulkbuster2.HulkbusterBuild.STREAM_CODEC, AttachmentSyncPredicate.all()));

	/** v0.18.11 Mk XII nanotech: the four pieces folded into the chest unit. Saved, and kept through death ({@code NanoUnit.onDeath} empties it). */
	public static final AttachmentType<java.util.List<net.minecraft.world.item.ItemStack>> NANO_UNIT =
			AttachmentRegistry.create(ProjectHeroMod.id("nano_unit"),
					builder -> builder.persistent(net.minecraft.world.item.ItemStack.CODEC.listOf()).copyOnDeath());

	/** v0.18.11 Mk XII nanotech: is the unit on, and its running suit-up / suit-down. Synced to every viewer, never persisted. */
	public static final AttachmentType<com.projecthero.mod.ironman.nano.NanoClip> NANO_CLIP =
			AttachmentRegistry.create(ProjectHeroMod.id("nano_clip"),
					builder -> builder.syncWith(com.projecthero.mod.ironman.nano.NanoClip.STREAM_CODEC, AttachmentSyncPredicate.all()));

	/** v0.18.11 Era IV: the nanotech suit folded into the chest unit. Saved, and kept through death ({@code EraFourUnit.onDeath} empties it). */
	public static final AttachmentType<java.util.List<net.minecraft.world.item.ItemStack>> ERA_FOUR_UNIT =
			AttachmentRegistry.create(ProjectHeroMod.id("era_four_unit"),
					builder -> builder.persistent(net.minecraft.world.item.ItemStack.CODEC.listOf()).copyOnDeath());

	/** v0.18.11 Era IV: which suit is in the unit and its running suit-up / suit-down. Synced to every viewer, never persisted. */
	public static final AttachmentType<com.projecthero.mod.ironman.nanite.EraFourUnit.Clip> ERA_FOUR_CLIP =
			AttachmentRegistry.create(ProjectHeroMod.id("era_four_clip"),
					builder -> builder.syncWith(com.projecthero.mod.ironman.nanite.EraFourUnit.Clip.STREAM_CODEC, AttachmentSyncPredicate.all()));

	/** v0.18.11 Mk XVIII: the living suit while it isn't worn, and where it stands. Saved, and kept through death. */
	public static final AttachmentType<com.projecthero.mod.ironman.endosym.EndoSymSuit.Home> ENDO_SYM_HOME =
			AttachmentRegistry.create(ProjectHeroMod.id("endo_sym_home"),
					builder -> builder.persistent(com.projecthero.mod.ironman.endosym.EndoSymSuit.Home.CODEC).copyOnDeath());

	/** v0.18.11 Mk XVIII: the living suit flowing on or off. Synced to every viewer, never persisted. */
	public static final AttachmentType<com.projecthero.mod.ironman.endosym.EndoSymClip> ENDO_SYM_CLIP =
			AttachmentRegistry.create(ProjectHeroMod.id("endo_sym_clip"),
					builder -> builder.syncWith(com.projecthero.mod.ironman.endosym.EndoSymClip.STREAM_CODEC, AttachmentSyncPredicate.all()));

	/** v0.18.11 Mk XVIII: a worn living suit's lights, spare metal, tuned energy and Hulkbuster Form. Synced to every viewer, never persisted. */
	public static final AttachmentType<com.projecthero.mod.ironman.endosym.EndoSymState> ENDO_SYM_STATE =
			AttachmentRegistry.create(ProjectHeroMod.id("endo_sym_state"),
					builder -> builder.syncWith(com.projecthero.mod.ironman.endosym.EndoSymState.STREAM_CODEC, AttachmentSyncPredicate.all()));

	/** v0.18.11 Mk XVIII: its spare metal, 0..100. Saved, and kept through death. */
	public static final AttachmentType<Float> ENDO_SYM_METAL =
			AttachmentRegistry.create(ProjectHeroMod.id("endo_sym_metal"),
					builder -> builder.persistent(com.mojang.serialization.Codec.FLOAT).copyOnDeath());

	/** v0.18.11 Era IV: the weapon a nanotech suit has formed. Synced to every viewer, never persisted. */
	public static final AttachmentType<com.projecthero.mod.ironman.nanite.NaniteForm> NANITE_FORM =
			AttachmentRegistry.create(ProjectHeroMod.id("nanite_form"),
					builder -> builder.syncWith(com.projecthero.mod.ironman.nanite.NaniteForm.STREAM_CODEC, AttachmentSyncPredicate.all()));

	/** v0.18.11 Mk XVI Extremis: who has hacked this machine ({@code MachineHack}). Synced, never persisted. */
	public static final AttachmentType<java.util.UUID> MACHINE_HACKER = AttachmentRegistry.create(ProjectHeroMod.id("machine_hacker"),
			builder -> builder.syncWith(net.minecraft.core.UUIDUtil.STREAM_CODEC.cast(), AttachmentSyncPredicate.all()));

	/** v0.18.11 Hulkbuster V2: a destroyed part being replaced on the worn suit, synced to every viewer, never persisted. */
	public static final AttachmentType<com.projecthero.mod.ironman.hulkbuster2.HulkbusterSwap> HULKBUSTER_2_SWAP =
			AttachmentRegistry.create(ProjectHeroMod.id("hulkbuster_2_swap"),
					builder -> builder.syncWith(com.projecthero.mod.ironman.hulkbuster2.HulkbusterSwap.STREAM_CODEC, AttachmentSyncPredicate.all()));

	/** v0.14.21: the Iron Man suit-up / suit-down animation clocks, synced to every viewer, never persisted. */
	public static final AttachmentType<com.projecthero.mod.ironman.suit.IronManSuitFx> IRON_MAN_SUIT_FX =
			AttachmentRegistry.create(ProjectHeroMod.id("iron_man_suit_fx"),
					builder -> builder.initializer(() -> com.projecthero.mod.ironman.suit.IronManSuitFx.EMPTY)
							.syncWith(com.projecthero.mod.ironman.suit.IronManSuitFx.STREAM_CODEC, AttachmentSyncPredicate.all()));

	/** v0.18.11: Iron Man armour just taken off into the pack: its plates fold away behind the wearer ({@code SuitShed}). Not saved; synced to everyone. */
	public static final AttachmentType<com.projecthero.mod.ironman.suit.SuitShed> IRON_MAN_SHED =
			AttachmentRegistry.create(ProjectHeroMod.id("iron_man_shed"),
					builder -> builder.syncWith(com.projecthero.mod.ironman.suit.SuitShed.STREAM_CODEC, AttachmentSyncPredicate.all()));

	/**
	 * "changes 19": whether the Mark 5's gauntlet blades are currently extended (its slot-3 toggle).
	 * While set the wearer gets +4 melee and cannot place blocks. Not persisted (a relog retracts
	 * them); synced to everyone for the blade FX.
	 */
	public static final AttachmentType<Boolean> IRON_MAN_BLADES = AttachmentRegistry.create(
			ProjectHeroMod.id("iron_man_blades"),
			builder -> builder.initializer(() -> false)
					.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));

	/**
	 * v0.17.7 (user): the Mk V Stealth's CLOAK ({@code EraOneMk5Cloak}) -- the worn suit is not drawn, the wearer looks like a
	 * normal player. Not persisted (a relog decloaks); synced to everyone so every viewer stops drawing the armour.
	 */
	public static final AttachmentType<Boolean> IRON_MAN_MK5_CLOAKED = AttachmentRegistry.create(
			ProjectHeroMod.id("iron_man_mk5_cloaked"),
			builder -> builder.initializer(() -> false)
					.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));

	/** v0.17.7 (user): damage taken while cloaked (the cloak breaks at 20), synced to the wearer only for the HUD chip. */
	public static final AttachmentType<Float> IRON_MAN_MK5_CLOAK_TAKEN = AttachmentRegistry.create(
			ProjectHeroMod.id("iron_man_mk5_cloak_taken"),
			builder -> builder.initializer(() -> 0f)
					.syncWith(ByteBufCodecs.FLOAT, AttachmentSyncPredicate.targetOnly()));

	/**
	 * v0.15.4: the Iron Man mob highlight's on/off state, synced to the WEARER ONLY ({@code targetOnly}). The server's
	 * truth stays {@code TonyStarkState#mobHighlightOn}, but that state is synced to every player (other clients render
	 * battle damage / flight poses from it), so {@code TonyStarkState#SYNC_CODEC} always sends the highlight as off and
	 * {@code IronManSuitTicker} mirrors the real value here, every tick. The client HUD / wheel / glow mixin read this.
	 * The highlight is private to the wearer -- see {@code IronManHighlight}.
	 */
	public static final AttachmentType<Boolean> IRON_MAN_HIGHLIGHT_ON = AttachmentRegistry.create(
			ProjectHeroMod.id("iron_man_highlight_on"),
			builder -> builder.initializer(() -> false)
					.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.targetOnly()));

	/** v0.18.12 (user): whom the player's Iron Man suits outline and lock on to ({@code IronManTargetFilter}). Saved, for all their suits; only they are told. */
	public static final AttachmentType<Integer> IRON_MAN_TARGET_FILTER = AttachmentRegistry.create(
			ProjectHeroMod.id("iron_man_target_filter"),
			builder -> builder.persistent(Codec.INT).copyOnDeath().initializer(() -> com.projecthero.mod.ironman.IronManTargetFilter.DEFAULT)
					.syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()));

	/**
	 * The entire Iron Man / Tony Stark progression (permanent power flag, technology level, per-suit
	 * energy/integrity, active suit, Iron Man ability cooldowns) in one isolated namespaced key.
	 * Persistent and {@code copyOnDeath()} -- the Tony Stark Hero-Tier power and everything gated
	 * behind it must survive death and relog exactly like the Power of Thor and permanently-unlocked
	 * mutations. Synced to <em>everyone</em> (not just the owner) so other players' clients can render
	 * the chest Arc Reactor and suit state on a Tony Stark player they can see ("changes 10": the
	 * reactor was invisible to other players in multiplayer because this used to be target-only). The
	 * server stays authoritative -- every gameplay check runs against the server-side attachment, so a
	 * modified client seeing this data cannot fake the power. Completely separate from every Thor
	 * attachment and from {@link #EXPERIMENTAL_STATE}.
	 */
	public static final AttachmentType<TonyStarkState> TONY_STARK_STATE = AttachmentRegistry.create(
			ProjectHeroMod.id("tony_stark_state"),
			builder -> builder.persistent(TonyStarkState.CODEC)
					.copyOnDeath()
					.initializer(TonyStarkState::new)
					.syncWith(TonyStarkState.SYNC_CODEC, AttachmentSyncPredicate.all())); // v0.14.16: + supersonicUntil

	/**
	 * The whole Zombie Raid progression for one player: the Gravebound Curse timer and its source,
	 * completed-raid count, whether the first-clear Heart of the Grave has been handed over, and
	 * Experimental Power research from Powered Zombie Boss kills. See {@link GraveboundState} for why
	 * the curse is attachment data rather than a status effect (milk, death and relog must not clear
	 * it). Persistent and {@code copyOnDeath()} -- "death must not remove the curse" is an explicit
	 * requirement. Synced to the owning client only, for the curse HUD. Completely separate from every
	 * Thor attachment, from {@link #EXPERIMENTAL_STATE} and from {@link #TONY_STARK_STATE}.
	 */
	public static final AttachmentType<GraveboundState> GRAVEBOUND_STATE = AttachmentRegistry.create(
			ProjectHeroMod.id("gravebound_state"),
			builder -> builder.persistent(GraveboundState.CODEC)
					.copyOnDeath()
					.initializer(GraveboundState::new)
					.syncWith(ByteBufCodecs.fromCodecWithRegistries(GraveboundState.CODEC), AttachmentSyncPredicate.targetOnly()));

	/**
	 * The whole Spider-Man Hero-Class power: the permanent power flag, the organic Web Reserve, the
	 * double-jump and web-ability cooldowns, and the live traversal state (which surface is being
	 * crawled, where a web line is anchored). Persistent and {@code copyOnDeath()} for the same reason
	 * the Tony Stark and experimental stores are -- a permanently-earned Hero Class must survive death
	 * and relog. Completely separate from every other attachment here.
	 *
	 * <p>Synced to <b>everyone</b>, not target-only: other players' clients need the climb state to
	 * draw a ceiling-crawling Spider-Man the right way up, and the anchor to draw his web line. The
	 * server stays authoritative -- every gameplay decision (reserve, cooldowns, dodges, anchors) is
	 * made against the server-side copy, so a client that can see this data still cannot fake any of
	 * it. The mutators in {@code SpiderMan} only re-save on a change a viewer could notice, so this
	 * does not put a packet on the wire every tick.
	 */
	public static final AttachmentType<com.projecthero.mod.spider.data.SpiderManState> SPIDER_MAN_STATE =
			AttachmentRegistry.create(ProjectHeroMod.id("spider_man_state"),
					builder -> builder.persistent(com.projecthero.mod.spider.data.SpiderManState.CODEC)
							.copyOnDeath()
							.initializer(com.projecthero.mod.spider.data.SpiderManState::new)
							.syncWith(ByteBufCodecs.fromCodecWithRegistries(com.projecthero.mod.spider.data.SpiderManState.CODEC),
									AttachmentSyncPredicate.all()));

	/**
	 * v0.18.7: the entity id of the flyer this Spider-Man's swing line is stuck to ({@link com.projecthero.mod.spider.SpiderFlyerTether}),
	 * -1 for none. Synced to everyone so every viewer draws the line to the flyer's body and the flyer's own client knows it is
	 * webbed; written only when the line goes on and comes off. Not saved.
	 */
	public static final AttachmentType<Integer> SPIDER_TETHER_TARGET = AttachmentRegistry.create(
			ProjectHeroMod.id("spider_tether_target"),
			builder -> builder.initializer(() -> -1)
					.syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all()));

	/**
	 * Per-tick scratch state for the surface-adhesion engine (which face is held, how long a hold has
	 * survived with nothing in reach, whether a transition just happened). Neither persisted nor
	 * synced: it is rewritten every tick and is worth neither disk nor bandwidth. Kept as an
	 * attachment rather than a {@code static} map precisely so it belongs to the player entity and
	 * cannot outlive a world -- see {@code ServerStateReset} for why that distinction matters here.
	 * Each side keeps its own copy: the owning client's drives movement, the server's drives the
	 * synced climb state above.
	 */
	public static final AttachmentType<com.projecthero.mod.spider.data.SpiderClimbLocal> SPIDER_CLIMB_LOCAL =
			AttachmentRegistry.create(ProjectHeroMod.id("spider_climb_local"),
					builder -> builder.initializer(com.projecthero.mod.spider.data.SpiderClimbLocal::new));

	/**
	 * Ticks the player has been charging Web Blossom (sneak + hold V). Zero = not charging;
	 * {@code >= 60} fires it. Not persisted; synced to the owning client so the HUD can draw the
	 * 3-second buildup bar.
	 */
	public static final AttachmentType<Integer> SPIDER_BLOSSOM_CHARGE = AttachmentRegistry.create(
			ProjectHeroMod.id("spider_blossom_charge"),
			builder -> builder.initializer(() -> 0)
					.syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()));

	/**
	 * The entire Max Steel Hero-Tier power for one player: the permanent power flag, T.U.R.B.O. Energy,
	 * the transformed state + which Turbo Mode is active + the suit-up animation clock, and the ability
	 * cooldowns. Persistent and {@code copyOnDeath()} for the same reason the Tony Stark / Spider-Man
	 * stores are -- a permanently-bonded Hero Tier power must survive death and relog. The active suit
	 * state itself is torn down on death by {@code MaxSteel.onPlayerRespawn}.
	 *
	 * <p>Synced to <b>everyone</b>, not target-only: other players' clients need the transformed state,
	 * the mode and the suit-up start tick to render a transformed Max Steel and its pixel-by-pixel
	 * suit-up. The server stays authoritative -- every gameplay check runs against the server-side copy.
	 * Completely separate from every other attachment here.
	 */
	public static final AttachmentType<com.projecthero.mod.maxsteel.data.MaxSteelState> MAX_STEEL_STATE =
			AttachmentRegistry.create(ProjectHeroMod.id("max_steel_state"),
					builder -> builder.persistent(com.projecthero.mod.maxsteel.data.MaxSteelState.CODEC)
							.copyOnDeath()
							.initializer(com.projecthero.mod.maxsteel.data.MaxSteelState::new)
							.syncWith(ByteBufCodecs.fromCodecWithRegistries(com.projecthero.mod.maxsteel.data.MaxSteelState.CODEC),
									AttachmentSyncPredicate.all()));

	/**
	 * Whether the player currently has Turbo Flight engaged. Independent of every other flight flag
	 * (Thor {@link #FLYING}, {@link #HERO_FLYING}, {@link #IRON_MAN_FLYING}, {@link #REPULSOR_BOOTS_FLYING}):
	 * separate key, separate lifecycle. Not persisted (a relog drops you safely); synced to everyone so
	 * the thruster pose/particles read on other clients.
	 */
	public static final AttachmentType<Boolean> MAX_STEEL_FLYING = AttachmentRegistry.create(
			ProjectHeroMod.id("max_steel_flying"),
			builder -> builder.initializer(() -> false)
					.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));

	/**
	 * v0.14.2: Max Steel's visible-to-everyone animation state -- move poses, the Turbo Blast / Turbo Cannon charge
	 * clocks, the cannon lock-on target and the mode-swap clock (see {@link com.projecthero.mod.maxsteel.data.MaxSteelFx}).
	 * Synced to all, not persisted. Replaces the v0.9.3 target-only cannon-charge counter.
	 */
	public static final AttachmentType<com.projecthero.mod.maxsteel.data.MaxSteelFx> MAX_STEEL_FX = AttachmentRegistry.create(
			ProjectHeroMod.id("max_steel_fx"),
			builder -> builder.initializer(() -> com.projecthero.mod.maxsteel.data.MaxSteelFx.EMPTY)
					.syncWith(com.projecthero.mod.maxsteel.data.MaxSteelFx.STREAM_CODEC, AttachmentSyncPredicate.all()));

	/**
	 * Whether the Max Steel helmet is retracted (H key), revealing the pilot's face -- the direct
	 * parallel to {@link #IRON_MAN_FACEPLATE_OPEN}. Synced to everyone, not persisted (a relog / a
	 * suit-down closes it). Read client-side by {@code SuperheroArmorRenderer.setHelmetHidden} and
	 * {@code PlayerModelMixin}.
	 */
	public static final AttachmentType<Boolean> MAX_STEEL_FACEPLATE_OPEN = AttachmentRegistry.create(
			ProjectHeroMod.id("max_steel_faceplate_open"),
			builder -> builder.initializer(() -> false)
					.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));

	/**
	 * v0.6.20: whether the Spider-Man costume's mask is pulled off (revealing the wearer's face).
	 * Toggled with the H key while wearing the Spider-Man Suit head piece -- the direct parallel to
	 * {@link #IRON_MAN_FACEPLATE_OPEN} / {@link #MAX_STEEL_FACEPLATE_OPEN}, and like them synced to
	 * everyone and not persisted (a relog puts the mask back on). Read client-side by
	 * {@code SuperheroArmorRenderer} and {@code PlayerModelMixin}.
	 */
	public static final AttachmentType<Boolean> SPIDER_MAN_MASK_OPEN = AttachmentRegistry.create(
			ProjectHeroMod.id("spider_man_mask_open"),
			builder -> builder.initializer(() -> false)
					.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));

	/**
	 * v0.16.2: the game tick the Spider-Man mask's last take-off / put-on animation started ({@link #SPIDER_MAN_MASK_OPEN}
	 * says which way it goes). Synced to everyone so every viewer plays the same peel; not persisted.
	 */
	public static final AttachmentType<Long> SPIDER_MAN_MASK_ANIM_START = AttachmentRegistry.create(
			ProjectHeroMod.id("spider_man_mask_anim_start"),
			builder -> builder.initializer(() -> com.projecthero.mod.spider.SpiderMask.NO_ANIM)
					.syncWith(ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.all()));

	/**
	 * v0.16.2: the Spider-Man Suit v2's Web Wings glide is on ({@code SpiderWebWings}). Server-owned, synced to everyone
	 * (the wings and the gliding pose); not persisted.
	 */
	public static final AttachmentType<Boolean> SPIDER_WEB_GLIDING = AttachmentRegistry.create(
			ProjectHeroMod.id("spider_web_gliding"),
			builder -> builder.initializer(() -> false)
					.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));

	/**
	 * v0.16.1: Spider-Man's live move state -- the animated move, held stances, the tightrope's anchor A and the web
	 * being woven. Not persisted (a relog starts clean); synced to every client so everyone sees the poses.
	 */
	/**
	 * v0.16.1: Spider-Man's automatic wall crawl is switched OFF (N toggles it). False = on, the default. Persistent and
	 * kept through death; synced to the owner (his client runs the climb engine).
	 */
	public static final AttachmentType<Boolean> SPIDER_WALL_CRAWL_OFF = AttachmentRegistry.create(
			ProjectHeroMod.id("spider_wall_crawl_off"),
			builder -> builder.persistent(Codec.BOOL).copyOnDeath().initializer(() -> false)
					.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.targetOnly()));

	/** v0.16.6: this player's one spawn-in calling roll (the Green Lantern ring / a Miraculous) is done in this world. Persistent. */
	public static final AttachmentType<Boolean> SPAWN_CALLING_DONE = AttachmentRegistry.create(
			ProjectHeroMod.id("spawn_calling_done"),
			builder -> builder.persistent(Codec.BOOL).copyOnDeath().initializer(() -> false));

	/** v0.16.1: Spider-Man's notification sounds are muted (Shift+N). False = on, the default. Persistent; synced to the owner. */
	public static final AttachmentType<Boolean> SPIDER_SOUNDS_OFF = AttachmentRegistry.create(
			ProjectHeroMod.id("spider_sounds_off"),
			builder -> builder.persistent(Codec.BOOL).copyOnDeath().initializer(() -> false)
					.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.targetOnly()));

	public static final AttachmentType<com.projecthero.mod.spider.data.SpiderMoveState> SPIDER_MOVE_STATE =
			AttachmentRegistry.create(ProjectHeroMod.id("spider_move_state"),
					builder -> builder.initializer(com.projecthero.mod.spider.data.SpiderMoveState::new)
							.syncWith(ByteBufCodecs.fromCodecWithRegistries(com.projecthero.mod.spider.data.SpiderMoveState.CODEC),
									AttachmentSyncPredicate.all()));

	/**
	 * The whole Punisher Hero-Tier power for one player: the permanent power flag, the unlocked
	 * Arsenal weapons, ability cooldowns, the Adrenaline / Suppressive Fire / Tactical Roll timers,
	 * and Vigilante Training progress. Persistent + {@code copyOnDeath()} like the Tony Stark /
	 * Spider-Man / Max Steel stores. Synced to everyone (the ∞-reserve HUD + ability HUD read it on
	 * other clients); server stays authoritative. Isolated from every other attachment here.
	 */
	/**
	 * v0.15.18: no longer set (Adrenaline is gone); kept because the dormant client stab animation still reads it.
	 * v0.15.16: game time the Punisher started stabbing himself with an Adrenaline dose, or 0 -- the buffs land
	 * {@link com.projecthero.mod.punisher.PunisherConfig#ADRENALINE_STAB_TICKS} later. Synced to everyone so every viewer
	 * plays the stab; not persisted (a relog mid-stab simply drops it).
	 */
	public static final AttachmentType<Long> PUNISHER_STAB_AT = AttachmentRegistry.create(
			ProjectHeroMod.id("punisher_stab_at"),
			builder -> builder.initializer(() -> 0L).syncWith(ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.all()));

	/**
	 * v0.15.18 playtest: the Punisher's last close-quarters move for the client animation -- {@code startTick * 4 + kind}
	 * (kind {@link com.projecthero.mod.punisher.ability.PunisherMelee#ANIM_PUNCH} Brutal Strike /
	 * {@link com.projecthero.mod.punisher.ability.PunisherMelee#ANIM_KICK} Breach Kick), 0 = none. Synced to everyone so
	 * every viewer plays the punch / kick from the same tick; not persisted (a stale value just reads as finished).
	 */
	public static final AttachmentType<Long> PUNISHER_MELEE_ANIM = AttachmentRegistry.create(
			ProjectHeroMod.id("punisher_melee_anim"),
			builder -> builder.initializer(() -> 0L).syncWith(ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.all()));

	public static final AttachmentType<com.projecthero.mod.punisher.data.PunisherState> PUNISHER_STATE =
			AttachmentRegistry.create(ProjectHeroMod.id("punisher_state"),
					builder -> builder.persistent(com.projecthero.mod.punisher.data.PunisherState.CODEC)
							.copyOnDeath()
							.initializer(com.projecthero.mod.punisher.data.PunisherState::new)
							.syncWith(ByteBufCodecs.fromCodecWithRegistries(com.projecthero.mod.punisher.data.PunisherState.CODEC),
									AttachmentSyncPredicate.all()));

	/**
	 * The whole Wolverine Hero-Tier power for one player (v0.12.1): the permanent power flag, claw
	 * deployment, Berserker Rage / Claw Dash / emergency-heal timers, the last-action stamp the client
	 * animates from, and ability cooldowns. Persistent + {@code copyOnDeath()} and synced to everyone
	 * (other clients render the claws and the rage look from it); the server stays authoritative.
	 */
	public static final AttachmentType<com.projecthero.mod.wolverine.data.WolverineState> WOLVERINE_STATE =
			AttachmentRegistry.create(ProjectHeroMod.id("wolverine_state"),
					builder -> builder.persistent(com.projecthero.mod.wolverine.data.WolverineState.CODEC)
							.copyOnDeath()
							.initializer(com.projecthero.mod.wolverine.data.WolverineState::new)
							.syncWith(ByteBufCodecs.fromCodecWithRegistries(com.projecthero.mod.wolverine.data.WolverineState.CODEC),
									AttachmentSyncPredicate.all()));

	/**
	 * The whole Titan Shifter Hero-Tier power for one player (v0.12.31): the unlock, the phase state machine,
	 * transformation cooldown, ability cooldowns and the HUD's Titan-health mirror. Persistent +
	 * {@code copyOnDeath()}; synced to the owner only (the Titan itself is a real entity every client sees).
	 */
	public static final AttachmentType<com.projecthero.mod.titanshifter.data.TitanShifterState> TITAN_SHIFTER_STATE =
			AttachmentRegistry.create(ProjectHeroMod.id("titan_shifter_state"),
					builder -> builder.persistent(com.projecthero.mod.titanshifter.data.TitanShifterState.CODEC)
							.copyOnDeath()
							.initializer(com.projecthero.mod.titanshifter.data.TitanShifterState::new)
							// v0.16.7: synced to everyone -- other players pose a shifter's Partial Shifting moves from it
							.syncWith(ByteBufCodecs.fromCodecWithRegistries(com.projecthero.mod.titanshifter.data.TitanShifterState.CODEC),
									AttachmentSyncPredicate.all()));

	/**
	 * The whole All Might / One For All power for one player (v0.12.33): the power, the chosen form, OFA Power, Full Cowl
	 * and transformation clocks, ability cooldowns and the current pose animation. Persistent + {@code copyOnDeath()}; synced
	 * to every client (other players render the form and the poses from it); the server stays authoritative.
	 */
	/** v0.12.36: the two costume pieces waiting in the All Might costume locker (N in the Power Form). Persistent, kept through death, not synced. */
	/** v0.12.36: this player has already been shown the "craft the Guidebook" welcome message in this world. */
	public static final AttachmentType<Boolean> GUIDEBOOK_HINT_SEEN = AttachmentRegistry.create(
			ProjectHeroMod.id("guidebook_hint_seen"),
			builder -> builder.persistent(com.mojang.serialization.Codec.BOOL).copyOnDeath().initializer(() -> false));

	/** Transient countdown (ticks) for repeating that message on the action bar. */
	public static final AttachmentType<Integer> GUIDEBOOK_HINT_LEFT = AttachmentRegistry.create(
			ProjectHeroMod.id("guidebook_hint_left"));

	public static final AttachmentType<net.minecraft.world.item.component.ItemContainerContents> ALL_MIGHT_LOCKER =
			AttachmentRegistry.create(ProjectHeroMod.id("all_might_locker"),
					builder -> builder.persistent(net.minecraft.world.item.component.ItemContainerContents.CODEC)
							.copyOnDeath()
							.initializer(() -> net.minecraft.world.item.component.ItemContainerContents.EMPTY));

	/**
	 * v0.13.21: the Gamma Serum is in this player's blood -- right-clicking a Gamma Reactor now overloads it and grants
	 * the Gamma power ({@code hulk.GammaOverload}). Persistent and kept through death (the serum is loot-only).
	 */
	public static final AttachmentType<Boolean> GAMMA_DOSED = AttachmentRegistry.create(
			ProjectHeroMod.id("gamma_dosed"),
			builder -> builder.persistent(com.mojang.serialization.Codec.BOOL).copyOnDeath().initializer(() -> false));

	/**
	 * v0.13.11: the Hulk -- the Gamma power, the rage meter and whether he is out. Persistent, kept through
	 * death, synced to every client (others need to see the Hulk; the owner's HUD draws the rage bar).
	 */
	public static final AttachmentType<com.projecthero.mod.hulk.data.HulkState> HULK_STATE =
			AttachmentRegistry.create(ProjectHeroMod.id("hulk_state"),
					builder -> builder.persistent(com.projecthero.mod.hulk.data.HulkState.CODEC)
							.copyOnDeath()
							.initializer(com.projecthero.mod.hulk.data.HulkState::new)
							.syncWith(ByteBufCodecs.fromCodecWithRegistries(com.projecthero.mod.hulk.data.HulkState.CODEC),
									AttachmentSyncPredicate.all()));

	/**
	 * Moon Knight (v0.13.19): the pact, the suit flag, the alter, Vengeance, Khonshu's Resurrection charge, the stowed
	 * armour and the cooldowns. Persistent and copied on death (the Resurrection charge and Vengeance must survive
	 * dying); synced to everyone (other players need the suit / alter / glide flags to draw the suit and cape).
	 */
	public static final AttachmentType<com.projecthero.mod.moonknight.data.MoonKnightState> MOON_KNIGHT_STATE =
			AttachmentRegistry.create(ProjectHeroMod.id("moon_knight_state"),
					builder -> builder.persistent(com.projecthero.mod.moonknight.data.MoonKnightState.CODEC)
							.copyOnDeath()
							.initializer(com.projecthero.mod.moonknight.data.MoonKnightState::new)
							.syncWith(ByteBufCodecs.fromCodecWithRegistries(com.projecthero.mod.moonknight.data.MoonKnightState.CODEC),
									AttachmentSyncPredicate.all()));

	/** Moon Knight's live combat state (cape / weapon / pose flags): synced to all, not saved -- a relog starts clean. */
	public static final AttachmentType<com.projecthero.mod.moonknight.data.MoonKnightAction> MOON_KNIGHT_ACTION =
			AttachmentRegistry.create(ProjectHeroMod.id("moon_knight_action"),
					builder -> builder.initializer(com.projecthero.mod.moonknight.data.MoonKnightAction::new)
							.syncWith(ByteBufCodecs.fromCodecWithRegistries(com.projecthero.mod.moonknight.data.MoonKnightAction.CODEC),
									AttachmentSyncPredicate.all()));

	/**
	 * v0.14.8: the Super Soldier -- the serum power, move cooldowns, the Onslaught ultimate timer and the move pose.
	 * Persistent, kept through death, synced to every client (the owner HUD reads the cooldowns; others see the poses).
	 */
	public static final AttachmentType<com.projecthero.mod.supersoldier.data.SuperSoldierState> SUPER_SOLDIER_STATE =
			AttachmentRegistry.create(ProjectHeroMod.id("super_soldier_state"),
					builder -> builder.persistent(com.projecthero.mod.supersoldier.data.SuperSoldierState.CODEC)
							.copyOnDeath()
							.initializer(com.projecthero.mod.supersoldier.data.SuperSoldierState::new)
							.syncWith(ByteBufCodecs.fromCodecWithRegistries(com.projecthero.mod.supersoldier.data.SuperSoldierState.CODEC),
									AttachmentSyncPredicate.all()));

	public static final AttachmentType<com.projecthero.mod.allmight.data.AllMightState> ALL_MIGHT_STATE =
			AttachmentRegistry.create(ProjectHeroMod.id("all_might_state"),
					builder -> builder.persistent(com.projecthero.mod.allmight.data.AllMightState.CODEC)
							.copyOnDeath()
							.initializer(com.projecthero.mod.allmight.data.AllMightState::new)
							.syncWith(ByteBufCodecs.fromCodecWithRegistries(com.projecthero.mod.allmight.data.AllMightState.CODEC),
									AttachmentSyncPredicate.all()));

	/**
	 * The Spider-Man Symbiote upgrade: {@code hasSymbiote} (has the player bonded with a Symbiote yet),
	 * {@code active} (is the black suit on, or in the middle of coming on / going off), a tiny anti-spam
	 * toggle cooldown, the suit-up/suit-down animation clock ({@code transformDir}/
	 * {@code transformStartTick}/{@code transformDurationTicks} -- exactly the {@code MaxSteelState}
	 * pattern, read by {@code SymbioteTransform} on both sides), and {@code stowedArmor} (whatever real
	 * armour the suit displaced, so it can be handed back on retraction). Only ever meaningful for a
	 * player who <em>also</em> has the Spider-Man Hero Class -- it is not a standalone power.
	 *
	 * <p>Persistent + {@code copyOnDeath()} so the unlock survives death and relog, exactly like a Hero
	 * Class does. {@code active} and the animation clock are deliberately torn down on death / relog /
	 * dimension change / power loss by {@link com.projecthero.mod.symbiote.Symbiote} (there must be
	 * no stuck suit or lingering buff), so their persisted values are only ever a transient convenience.
	 * Synced to <b>everyone</b> so other players' clients can tell a symbiote Spider-Man apart, see the
	 * same suit-up reveal, and so the owning client knows whether H toggles the symbiote or the costume
	 * mask. Server stays authoritative for every check.
	 */
	public static final AttachmentType<com.projecthero.mod.symbiote.SymbioteState> SYMBIOTE_STATE =
			AttachmentRegistry.create(ProjectHeroMod.id("symbiote_state"),
					builder -> builder.persistent(com.projecthero.mod.symbiote.SymbioteState.CODEC)
							.copyOnDeath()
							.initializer(com.projecthero.mod.symbiote.SymbioteState::new)
							.syncWith(ByteBufCodecs.fromCodecWithRegistries(com.projecthero.mod.symbiote.SymbioteState.CODEC),
									AttachmentSyncPredicate.all()));

	/** v0.18.12: which of the three Symbiote suit-ups is playing (picked by the server, seen by everybody). Not saved. */
	public static final AttachmentType<com.projecthero.mod.symbiote.SymbioteSuitUps.Look> SYMBIOTE_SUIT_UP = AttachmentRegistry.create(
			ProjectHeroMod.id("symbiote_suit_up"),
			builder -> builder.syncWith(ByteBufCodecs.fromCodec(com.projecthero.mod.symbiote.SymbioteSuitUps.Look.CODEC),
					AttachmentSyncPredicate.all()));

	/**
	 * v0.17.5 (the Symbiote as a Secondary power): does this Symbiote host also hold a Primary power? Worked out server side by
	 * {@code Symbiote.tick} (every 10 ticks and on change) and synced, so the client can route H / Shift+H and hide the Symbiote HUD
	 * while the Primary owns the keys. Not saved (recomputed), not copied on death (recomputed the next tick).
	 */
	public static final AttachmentType<Boolean> SYMBIOTE_WITH_PRIMARY = AttachmentRegistry.create(
			ProjectHeroMod.id("symbiote_with_primary"),
			builder -> builder.initializer(() -> false)
					.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));

	/**
	 * The Symbiote's own "life" (v0.9.23) -- {@code hp} (the health bar half of every hit is routed
	 * onto), {@code broken} (bar spent, abilities locked), and the Symbiote Blade / Symbiote Spikes
	 * toggles. A second attachment purely because {@link com.projecthero.mod.symbiote.SymbioteState} is
	 * already at the codec's 16-field ceiling. Persistent (the bar must not silently refill on relog),
	 * synced to everyone (HUD, the black-arm render, another player's view). Reset to a healthy default
	 * on death / relog / dimension change by {@link com.projecthero.mod.symbiote.SymbioteVitalsManager}.
	 */
	public static final AttachmentType<com.projecthero.mod.symbiote.SymbioteVitals> SYMBIOTE_VITALS =
			AttachmentRegistry.create(ProjectHeroMod.id("symbiote_vitals"),
					builder -> builder.persistent(com.projecthero.mod.symbiote.SymbioteVitals.CODEC)
							.copyOnDeath()
							.initializer(com.projecthero.mod.symbiote.SymbioteVitals::new)
							.syncWith(ByteBufCodecs.fromCodecWithRegistries(com.projecthero.mod.symbiote.SymbioteVitals.CODEC),
									AttachmentSyncPredicate.all()));

	/**
	 * v0.17.5: the colours a player picked for their Symbiote suit (body / emblem / eyes, see
	 * {@link com.projecthero.mod.symbiote.SymbioteColours}). A cosmetic preference, so it is persistent and kept through death
	 * (and through losing the bond: bond again and it comes back the same colour). Synced to everyone so other players see it.
	 */
	public static final AttachmentType<com.projecthero.mod.symbiote.SymbioteColours> SYMBIOTE_COLOURS =
			AttachmentRegistry.create(ProjectHeroMod.id("symbiote_colours"),
					builder -> builder.persistent(com.projecthero.mod.symbiote.SymbioteColours.CODEC)
							.copyOnDeath()
							.initializer(() -> com.projecthero.mod.symbiote.SymbioteColours.CLASSIC)
							.syncWith(com.projecthero.mod.symbiote.SymbioteColours.STREAM_CODEC,
									AttachmentSyncPredicate.all()));

	/**
	 * v0.16.2: Black Suit Spider-Man's Hunger meter, 0..100 (see {@link com.projecthero.mod.symbiote.SymbioteHunger}).
	 * Not persistent -- it is a combat meter that decays to nothing anyway; synced to the owner for the HUD.
	 */
	public static final AttachmentType<Float> SYMBIOTE_HUNGER = AttachmentRegistry.create(
			ProjectHeroMod.id("symbiote_hunger"),
			builder -> builder.initializer(() -> 0.0f)
					.syncWith(ByteBufCodecs.FLOAT, AttachmentSyncPredicate.targetOnly()));

	/**
	 * v0.16.2: Spider-Man's stealth level for the HUD eye (0 exposed, 1 seen, 2 low, 3 hidden -- see
	 * {@link com.projecthero.mod.spider.SpiderStealth}). Not persistent; synced to the owner.
	 */
	public static final AttachmentType<Integer> SPIDER_STEALTH = AttachmentRegistry.create(
			ProjectHeroMod.id("spider_stealth"),
			builder -> builder.initializer(() -> 1)
					.syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.targetOnly()));

	/**
	 * v0.16.2: when Black Suit Spider-Man's Let It Take Over ends (absolute game time, 0 = never used). The crash
	 * that follows is derived from it ({@code end + CRASH_TICKS}). Synced to everyone for the form's visuals.
	 */
	public static final AttachmentType<Long> SYMBIOTE_TAKEOVER = AttachmentRegistry.create(
			ProjectHeroMod.id("symbiote_takeover"),
			builder -> builder.initializer(() -> 0L)
					.syncWith(ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.all()));

	/**
	 * Marks a mob as a rare <b>Symbiote Host</b> (v0.9.10). Persistent so the buff/aura survive a chunk
	 * reload; not synced (the aura is server-spawned particles). Set once at spawn by
	 * {@code SymbioteHostSpawns}; read every tick by {@code SymbioteHost} off a cheap null-check.
	 */
	public static final AttachmentType<Boolean> SYMBIOTE_HOST = AttachmentRegistry.create(
			ProjectHeroMod.id("symbiote_host"),
			// v0.14.4: synced to everyone so clients can draw the host black (the Symbiote skin tint).
			builder -> builder.persistent(Codec.BOOL).initializer(() -> false)
					.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));

	/**
	 * v0.14.4: a tamed wolf or cat bonded with a Symbiote -- a <b>Symbiote Pet</b>
	 * ({@link com.projecthero.mod.symbiote.SymbiotePet}). The value is where its Symbiote came from:
	 * {@code 1} shared by its Symbiote-bonded owner, {@code 2} a wild Symbiote that crawled onto it (only a
	 * wild one tears free as a new free Symbiote when the pet dies or is shaken loose). Absent = not a pet.
	 * Persistent (the bond survives chunk reloads and restarts) and synced to everyone for the render. Both values
	 * mean the same thing since the v0.14.4 pet-host rework (the combat buffs are transient now, see
	 * {@link #SYMBIOTE_PET_FORM}); the origin only decides what happens to the Symbiote when it leaves.
	 */
	public static final AttachmentType<Integer> SYMBIOTE_PET = AttachmentRegistry.create(
			ProjectHeroMod.id("symbiote_pet"),
			builder -> builder.persistent(Codec.INT)
					.syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all()));

	/**
	 * v0.14.4: a Symbiote Pet's transient combat brain (ability cooldowns, pounce state). Not persisted, not
	 * synced -- it lives and dies with the entity instance, so there is no static per-entity cache to leak.
	 */
	public static final AttachmentType<com.projecthero.mod.symbiote.SymbiotePet.Brain> SYMBIOTE_PET_BRAIN =
			AttachmentRegistry.create(ProjectHeroMod.id("symbiote_pet_brain"),
					builder -> builder.initializer(com.projecthero.mod.symbiote.SymbiotePet.Brain::new));

	/**
	 * v0.14.4 (pet hosts): whether a Symbiote Pet is transformed for combat right now, and the game tick the current
	 * transform / detransform started -- every client runs the same pixel-by-pixel skin reveal from it. Not persisted
	 * (the form is re-evaluated from combat after a reload; absent = its normal self), synced to everyone.
	 */
	public static final AttachmentType<com.projecthero.mod.symbiote.SymbiotePet.Form> SYMBIOTE_PET_FORM =
			AttachmentRegistry.create(ProjectHeroMod.id("symbiote_pet_form"),
					builder -> builder.syncWith(com.projecthero.mod.symbiote.SymbiotePet.Form.STREAM_CODEC,
							AttachmentSyncPredicate.all()));

	/**
	 * Whether the player is currently aiming a firearm down its sights / through its scope (holding
	 * right-click). Drives server-side spread reduction and client-side FOV zoom, scope overlay and
	 * reduced sensitivity. Not persisted (a relog lowers the weapon); synced to everyone so third-
	 * person viewers can see a shouldered stance.
	 */
	public static final AttachmentType<Boolean> FIREARM_AIMING = AttachmentRegistry.create(
			ProjectHeroMod.id("firearm_aiming"),
			builder -> builder.initializer(() -> false)
					.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));

	/**
	 * v0.13.9: Wolverine is holding right-click to block with his claws (see {@code WolverineBlock}). Not
	 * persisted (a relog lowers the guard); synced to everyone so other viewers see the crossed-claws pose.
	 */
	public static final AttachmentType<Boolean> WOLVERINE_BLOCKING = AttachmentRegistry.create(
			ProjectHeroMod.id("wolverine_blocking"),
			builder -> builder.initializer(() -> false)
					.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));

	/**
	 * The entire Green Lantern Hero-Tier power for one player -- Ring Charge, suit state, selected
	 * construct, Mastery progress, cumulative counters and ability cooldowns. Persistent + copyOnDeath
	 * (the power and Mastery must survive death/relog), synced to everyone (other clients render the
	 * suit). Server stays authoritative. Isolated from every other attachment here.
	 */
	public static final AttachmentType<com.projecthero.mod.greenlantern.data.GreenLanternState> GREEN_LANTERN_STATE =
			AttachmentRegistry.create(ProjectHeroMod.id("green_lantern_state"),
					builder -> builder.persistent(com.projecthero.mod.greenlantern.data.GreenLanternState.CODEC)
							.copyOnDeath()
							.initializer(com.projecthero.mod.greenlantern.data.GreenLanternState::new)
							.syncWith(ByteBufCodecs.fromCodecWithRegistries(com.projecthero.mod.greenlantern.data.GreenLanternState.CODEC),
									AttachmentSyncPredicate.all()));

	/**
	 * v0.17.1: the Power Ring's named waypoints (up to five, each tied to the dimension it was saved in) for the Hard-Light
	 * Gateway -- see {@link com.projecthero.mod.greenlantern.recon.GreenLanternWaypoints}. Its own attachment so the big
	 * {@link #GREEN_LANTERN_STATE} codec stays as it is. Persistent and {@code copyOnDeath()}; synced to its owner only.
	 */
	public static final AttachmentType<com.projecthero.mod.greenlantern.recon.GreenLanternWaypoints> GREEN_LANTERN_WAYPOINTS =
			AttachmentRegistry.create(ProjectHeroMod.id("green_lantern_waypoints"),
					builder -> builder.persistent(com.projecthero.mod.greenlantern.recon.GreenLanternWaypoints.CODEC)
							.copyOnDeath()
							.initializer(() -> com.projecthero.mod.greenlantern.recon.GreenLanternWaypoints.EMPTY)
							.syncWith(ByteBufCodecs.fromCodecWithRegistries(com.projecthero.mod.greenlantern.recon.GreenLanternWaypoints.CODEC),
									AttachmentSyncPredicate.targetOnly()));

	/**
	 * Whether Ring Flight is currently engaged. Independent of every other flight flag, exactly like
	 * {@link #MAX_STEEL_FLYING}. Not persisted (a relog drops you safely); synced to everyone so
	 * thruster particles/pose read on other clients.
	 */
	public static final AttachmentType<Boolean> GREEN_LANTERN_FLYING = AttachmentRegistry.create(
			ProjectHeroMod.id("green_lantern_flying"),
			builder -> builder.initializer(() -> false)
					.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));

	/** v0.18.2: the shared flight boost is on ({@code flight.FlightBoost}). Absent unless somebody boosts; not persisted; synced to everyone. */
	public static final AttachmentType<Boolean> FLIGHT_BOOSTING = AttachmentRegistry.create(
			ProjectHeroMod.id("flight_boosting"),
			builder -> builder.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));

	/**
	 * v0.13.21: which hand-held hard-light constructs are switched on right now, as a bitmask (1 = Energy Blade,
	 * 2 = Mining Drill) -- lets every client draw the blade / drill on the wearer's hand. Not persisted (constructs
	 * never survive a relog); synced to everyone.
	 */
	public static final AttachmentType<Integer> GREEN_LANTERN_HAND_CONSTRUCTS = AttachmentRegistry.create(
			ProjectHeroMod.id("green_lantern_hand_constructs"),
			builder -> builder.initializer(() -> 0)
					.syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all()));

	/**
	 * v0.18.11: the Green Lantern construct points in use, for the HUD, the wheel and the Construct Menu. Counted live by
	 * {@code GreenLanternConstructLimit}, so it is not persisted; only the Lantern themself needs it.
	 */
	public static final AttachmentType<com.projecthero.mod.greenlantern.data.GreenLanternPoints> GREEN_LANTERN_POINTS =
			AttachmentRegistry.create(ProjectHeroMod.id("green_lantern_points"),
					builder -> builder.initializer(() -> com.projecthero.mod.greenlantern.data.GreenLanternPoints.EMPTY)
							.syncWith(com.projecthero.mod.greenlantern.data.GreenLanternPoints.STREAM_CODEC, AttachmentSyncPredicate.targetOnly()));

	/**
	 * Current HP of the player's active Directional Shield/Protective Dome, or 0 when neither is up.
	 * Deliberately not part of {@link #GREEN_LANTERN_STATE} -- combat state that must never survive a
	 * relog. Synced to everyone so the barrier's translucency/HP can be inferred by anyone nearby.
	 */
	public static final AttachmentType<Float> GREEN_LANTERN_BARRIER_HP = AttachmentRegistry.create(
			ProjectHeroMod.id("green_lantern_barrier_hp"),
			builder -> builder.initializer(() -> 0f)
					.syncWith(ByteBufCodecs.FLOAT, AttachmentSyncPredicate.all()));

	/**
	 * v0.15.16: the Z bubble's own HP pool, {@link com.projecthero.mod.greenlantern.GreenLanternConfig#SHIELD_HP} when full --
	 * independent of {@link #GREEN_LANTERN_BARRIER_HP} (the "a barrier is up" flag / the Dome's HP) and of the Dome's uptime
	 * meter. Drops as the bubble stops hits, regenerates while it is down. Not persisted; synced so every client can draw
	 * the bubble's damage states and the wearer's HUD bar.
	 */
	public static final AttachmentType<Float> GREEN_LANTERN_SHIELD_HP = AttachmentRegistry.create(
			ProjectHeroMod.id("green_lantern_shield_hp"),
			builder -> builder.initializer(() -> com.projecthero.mod.greenlantern.GreenLanternConfig.SHIELD_HP)
					.syncWith(ByteBufCodecs.FLOAT, AttachmentSyncPredicate.all()));

	/** True while the active barrier is the Protective Dome (Shift+Z) rather than the Directional Shield. */
	public static final AttachmentType<Boolean> GREEN_LANTERN_BARRIER_IS_DOME = AttachmentRegistry.create(
			ProjectHeroMod.id("green_lantern_barrier_is_dome"),
			builder -> builder.initializer(() -> false)
					.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));

	/**
	 * v0.11.8: the Directional Shield/Protective Dome's shared uptime meter, 1.0 = fully charged, 0.0 =
	 * exhausted -- drains over {@link com.projecthero.mod.greenlantern.GreenLanternConfig#BARRIER_METER_MAX_TICKS}
	 * of active use, refills at the same rate while neither is up. Not persisted (same "combat state must
	 * never survive a relog" reasoning as {@link #GREEN_LANTERN_BARRIER_HP}); synced so the HUD bar reads
	 * correctly for everyone.
	 */
	public static final AttachmentType<Float> GREEN_LANTERN_BARRIER_METER = AttachmentRegistry.create(
			ProjectHeroMod.id("green_lantern_barrier_meter"),
			builder -> builder.initializer(() -> 1f)
					.syncWith(ByteBufCodecs.FLOAT, AttachmentSyncPredicate.all()));

	/**
	 * Absolute game-time the X ability's "Green Lantern's Light!" Oath empowerment mode expires, or 0
	 * while inactive (v0.11.7). Not persisted (a relog drops it safely); synced so the HUD can show a
	 * remaining-time countdown on the X key.
	 */
	public static final AttachmentType<Long> GREEN_LANTERN_OATH_UNTIL = AttachmentRegistry.create(
			ProjectHeroMod.id("green_lantern_oath_until"),
			builder -> builder.initializer(() -> 0L)
					.syncWith(ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.all()));

	/** Absolute game-time the player started reciting the X ability's Oath, or 0 while not reciting. */
	public static final AttachmentType<Long> GREEN_LANTERN_OATH_RECITING_SINCE = AttachmentRegistry.create(
			ProjectHeroMod.id("green_lantern_oath_reciting_since"),
			builder -> builder.initializer(() -> 0L)
					.syncWith(ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.all()));

	/**
	 * v0.11.10: whether the automatic underwater air tank ({@code GreenLanternAirTank}) is currently
	 * active for this player. Not persisted (a relog resurfaces you safely); synced to everyone so the
	 * tank's own particle rig reads correctly on other clients too.
	 */
	public static final AttachmentType<Boolean> GREEN_LANTERN_AIR_TANK_ACTIVE = AttachmentRegistry.create(
			ProjectHeroMod.id("green_lantern_air_tank_active"),
			builder -> builder.initializer(() -> false)
					.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));

	/** v0.14.3: Green Lantern move animations / channelled moves / ring removal, for every viewer. Never persisted. */
	public static final AttachmentType<com.projecthero.mod.greenlantern.data.GreenLanternFx> GREEN_LANTERN_FX =
			AttachmentRegistry.create(ProjectHeroMod.id("green_lantern_fx"),
					builder -> builder.initializer(() -> com.projecthero.mod.greenlantern.data.GreenLanternFx.EMPTY)
							.syncWith(com.projecthero.mod.greenlantern.data.GreenLanternFx.STREAM_CODEC,
									AttachmentSyncPredicate.all()));

	/** v0.17.1 Ring Auto-Protection: the Death Save shell, Fall Cushion pad, Air Bubble and Heat Shell, for every viewer. Never persisted. */
	public static final AttachmentType<com.projecthero.mod.greenlantern.data.GreenLanternAutoProtectFx> GREEN_LANTERN_AUTO_PROTECT_FX =
			AttachmentRegistry.create(ProjectHeroMod.id("green_lantern_auto_protect_fx"),
					builder -> builder.initializer(() -> com.projecthero.mod.greenlantern.data.GreenLanternAutoProtectFx.EMPTY)
							.syncWith(com.projecthero.mod.greenlantern.data.GreenLanternAutoProtectFx.STREAM_CODEC,
									AttachmentSyncPredicate.all()));

	/** v0.14.4: Thor move animations / channelled moves / the piece-by-piece armour clock, for every viewer. Never persisted. */
	public static final AttachmentType<com.projecthero.mod.power.ThorFx> THOR_FX =
			AttachmentRegistry.create(ProjectHeroMod.id("thor_fx"),
					builder -> builder.initializer(() -> com.projecthero.mod.power.ThorFx.EMPTY)
							.syncWith(com.projecthero.mod.power.ThorFx.STREAM_CODEC, AttachmentSyncPredicate.all()));

	/**
	 * v0.17.7: a Thor weapon out on a scripted throw (Twin Throw, Stormbreaker's Judgement, Ragnarok) -- the real stack, off the
	 * hand until it comes back ({@link com.projecthero.mod.power.ThorThrown}). Persistent and copyOnDeath so it can never be
	 * lost; synced to every viewer (their view of his hands is empty while it flies).
	 */
	public static final AttachmentType<com.projecthero.mod.power.ThorThrown> THOR_THROWN =
			AttachmentRegistry.create(ProjectHeroMod.id("thor_thrown"),
					builder -> builder.persistent(com.projecthero.mod.power.ThorThrown.CODEC)
							.copyOnDeath()
							.initializer(() -> com.projecthero.mod.power.ThorThrown.EMPTY)
							.syncWith(com.projecthero.mod.power.ThorThrown.STREAM_CODEC, AttachmentSyncPredicate.all()));

	/** v0.14.20: the Mjolnir / Stormbreaker melee combo's last counted step, for every viewer's swing pose. Never persisted. */
	public static final AttachmentType<com.projecthero.mod.power.WeaponComboState> WEAPON_COMBO =
			AttachmentRegistry.create(ProjectHeroMod.id("weapon_combo"),
					builder -> builder.initializer(() -> com.projecthero.mod.power.WeaponComboState.EMPTY)
							.syncWith(com.projecthero.mod.power.WeaponComboState.STREAM_CODEC, AttachmentSyncPredicate.all()));

	/**
	 * v0.13.22: experimental-mutation visuals every viewer needs (move animation + overlay flags). Never persisted --
	 * {@code MutationVisuals.tick} rebuilds it from the real power state -- and synced to everyone tracking the player.
	 */
	public static final AttachmentType<com.projecthero.mod.hero.visual.MutationVisualState> MUTATION_VISUALS = AttachmentRegistry.create(
			ProjectHeroMod.id("mutation_visuals"),
			builder -> builder.initializer(() -> com.projecthero.mod.hero.visual.MutationVisualState.EMPTY)
					.syncWith(com.projecthero.mod.hero.visual.MutationVisualState.STREAM_CODEC, AttachmentSyncPredicate.all()));

	/**
	 * v0.14.8: the Kryptonian -- the power, Solar Energy, flight, kryptonite weakness, the move timers. Persistent, kept
	 * through death and synced to every client (others draw the flight pose and heat-vision beams).
	 */
	public static final AttachmentType<com.projecthero.mod.kryptonian.data.KryptonianState> KRYPTONIAN_STATE =
			AttachmentRegistry.create(ProjectHeroMod.id("kryptonian_state"),
					builder -> builder.persistent(com.projecthero.mod.kryptonian.data.KryptonianState.CODEC)
							.copyOnDeath()
							.initializer(com.projecthero.mod.kryptonian.data.KryptonianState::new)
							.syncWith(ByteBufCodecs.fromCodecWithRegistries(com.projecthero.mod.kryptonian.data.KryptonianState.CODEC),
									AttachmentSyncPredicate.all()));

	/**
	 * v0.15.13: Nova (Richard Rider) -- the power, the suit, the Nova Force bar, flight, the move timers and the visible
	 * effects (beam, shield, Gravity Well, Overload). Persistent, kept through death and synced to every client.
	 */
	public static final AttachmentType<com.projecthero.mod.nova.data.NovaState> NOVA_STATE =
			AttachmentRegistry.create(ProjectHeroMod.id("nova_state"),
					builder -> builder.persistent(com.projecthero.mod.nova.data.NovaState.CODEC)
							.copyOnDeath()
							.initializer(com.projecthero.mod.nova.data.NovaState::new)
							.syncWith(ByteBufCodecs.fromCodecWithRegistries(com.projecthero.mod.nova.data.NovaState.CODEC),
									AttachmentSyncPredicate.all()));

	/**
	 * v0.16.5: Ghost Rider -- the power, the form, Hellfire, Vengeance, the move timers and the visible effects (chain,
	 * shield, stare). Persistent, kept through death and synced to every client.
	 */
	public static final AttachmentType<com.projecthero.mod.ghostrider.data.GhostRiderState> GHOST_RIDER_STATE =
			AttachmentRegistry.create(ProjectHeroMod.id("ghost_rider_state"),
					builder -> builder.persistent(com.projecthero.mod.ghostrider.data.GhostRiderState.CODEC)
							.copyOnDeath()
							.initializer(com.projecthero.mod.ghostrider.data.GhostRiderState::new)
							.syncWith(ByteBufCodecs.fromCodecWithRegistries(com.projecthero.mod.ghostrider.data.GhostRiderState.CODEC),
									AttachmentSyncPredicate.all()));

	/**
	 * v0.16.6: the Miraculous holders (Tikki / Plagg / Trixx) -- the power, the Kwami, the form, the Shift+Z countdown,
	 * the hungry Kwami, the move timers and the kits' synced values. Persistent, kept through death and synced to every client.
	 */
	/** v0.18.7: a Dino Charge Ranger (their own core, was part of the Miraculous state). Persistent, kept through death, synced to all. */
	public static final AttachmentType<com.projecthero.mod.dinocharge.data.RangerState> RANGER_STATE =
			AttachmentRegistry.create(ProjectHeroMod.id("ranger_state"),
					builder -> builder.persistent(com.projecthero.mod.dinocharge.data.RangerState.CODEC)
							.copyOnDeath()
							.initializer(com.projecthero.mod.dinocharge.data.RangerState::new)
							.syncWith(ByteBufCodecs.fromCodecWithRegistries(com.projecthero.mod.dinocharge.data.RangerState.CODEC),
									AttachmentSyncPredicate.all()));

	public static final AttachmentType<com.projecthero.mod.miraculous.data.MiraculousState> MIRACULOUS_STATE =
			AttachmentRegistry.create(ProjectHeroMod.id("miraculous_state"),
					builder -> builder.persistent(com.projecthero.mod.miraculous.data.MiraculousState.CODEC)
							.copyOnDeath()
							.initializer(com.projecthero.mod.miraculous.data.MiraculousState::new)
							.syncWith(ByteBufCodecs.fromCodecWithRegistries(com.projecthero.mod.miraculous.data.MiraculousState.CODEC),
									AttachmentSyncPredicate.all()));

	/**
	 * v0.16.7: the Quirk holders (Hellflame / Overhaul / Engine / Dark Shadow / Erasure / Explosion / Zero Gravity) -- the
	 * power, the costume toggle, the meter, overload, the move timers and the kits' synced values. Persistent, kept
	 * through death and synced to every client.
	 */
	public static final AttachmentType<com.projecthero.mod.quirk.data.QuirkState> QUIRK_STATE =
			AttachmentRegistry.create(ProjectHeroMod.id("quirk_state"),
					builder -> builder.persistent(com.projecthero.mod.quirk.data.QuirkState.CODEC)
							.copyOnDeath()
							.initializer(com.projecthero.mod.quirk.data.QuirkState::new)
							.syncWith(ByteBufCodecs.fromCodecWithRegistries(com.projecthero.mod.quirk.data.QuirkState.CODEC),
									AttachmentSyncPredicate.all()));

	/** v0.16.5: Cyborg (Victor Stone) -- the power, the form, the Power Core, the move timers and the visible effects. */
	public static final AttachmentType<com.projecthero.mod.cyborg.data.CyborgState> CYBORG_STATE =
			AttachmentRegistry.create(ProjectHeroMod.id("cyborg_state"),
					builder -> builder.persistent(com.projecthero.mod.cyborg.data.CyborgState.CODEC)
							.copyOnDeath()
							.initializer(com.projecthero.mod.cyborg.data.CyborgState::new)
							.syncWith(ByteBufCodecs.fromCodecWithRegistries(com.projecthero.mod.cyborg.data.CyborgState.CODEC),
									AttachmentSyncPredicate.all()));

	/** v0.17.7 Cyborg revamp: the crude Mother Box sequence (blown apart, the box drags itself back, the body rebuilt). */
	public static final AttachmentType<com.projecthero.mod.cyborg.data.CyborgOriginState> CYBORG_ORIGIN =
			AttachmentRegistry.create(ProjectHeroMod.id("cyborg_origin"),
					builder -> builder.persistent(com.projecthero.mod.cyborg.data.CyborgOriginState.CODEC)
							.copyOnDeath()
							.initializer(com.projecthero.mod.cyborg.data.CyborgOriginState::new)
							.syncWith(ByteBufCodecs.fromCodecWithRegistries(com.projecthero.mod.cyborg.data.CyborgOriginState.CODEC),
									AttachmentSyncPredicate.all()));

	/** v0.18.11: Ant-Man -- the suit (Hank Pym's / Scott Lang's), size, helmet, the Red / Blue tanks, move timers, afterimages. */
	public static final AttachmentType<com.projecthero.mod.antman.data.AntManState> ANTMAN_STATE =
			AttachmentRegistry.create(ProjectHeroMod.id("antman_state"),
					builder -> builder.persistent(com.projecthero.mod.antman.data.AntManState.CODEC)
							.copyOnDeath()
							.initializer(com.projecthero.mod.antman.data.AntManState::new)
							.syncWith(ByteBufCodecs.fromCodecWithRegistries(com.projecthero.mod.antman.data.AntManState.CODEC),
									AttachmentSyncPredicate.all()));

	/** v0.17.1: the Falcon (Sam Wilson) -- the power (from the worn gear), Thrust, flight, goggles, move timers and effects. */
	public static final AttachmentType<com.projecthero.mod.falcon.data.FalconState> FALCON_STATE =
			AttachmentRegistry.create(ProjectHeroMod.id("falcon_state"),
					builder -> builder.persistent(com.projecthero.mod.falcon.data.FalconState.CODEC)
							.copyOnDeath()
							.initializer(com.projecthero.mod.falcon.data.FalconState::new)
							.syncWith(ByteBufCodecs.fromCodecWithRegistries(com.projecthero.mod.falcon.data.FalconState.CODEC),
									AttachmentSyncPredicate.all()));

	/**
	 * v0.16.5: Cyborg's three Boom Tube waypoints (the Shift+V menu, which works like the Bifrost's). Persistent and kept
	 * through death; sent with {@code CyborgBoomScreenPayload} when the menu opens or changes.
	 */
	public static final AttachmentType<com.projecthero.mod.stormbreaker.BifrostWaypoints> CYBORG_BOOM_WAYPOINTS = AttachmentRegistry.create(
			ProjectHeroMod.id("cyborg_boom_waypoints"),
			builder -> builder.persistent(com.projecthero.mod.stormbreaker.BifrostWaypoints.CODEC)
					.copyOnDeath()
					.initializer(() -> com.projecthero.mod.stormbreaker.BifrostWaypoints.EMPTY));

	/** v0.17.3: Black Panther (T'Challa) -- the power, the suit, Kinetic Energy, the Ancestral Plane, timers. */
	public static final AttachmentType<com.projecthero.mod.undead.data.UndeadState> UNDEAD_STATE = // v0.17.3: Undead (Undead Unluck) -- the six parts, regeneration, Victor
			AttachmentRegistry.create(ProjectHeroMod.id("undead_state"),
					builder -> builder.persistent(com.projecthero.mod.undead.data.UndeadState.CODEC)
							.copyOnDeath()
							.initializer(com.projecthero.mod.undead.data.UndeadState::new)
							.syncWith(ByteBufCodecs.fromCodecWithRegistries(com.projecthero.mod.undead.data.UndeadState.CODEC),
									AttachmentSyncPredicate.all()));

	public static final AttachmentType<com.projecthero.mod.blackpanther.data.BlackPantherState> BLACK_PANTHER_STATE =
			AttachmentRegistry.create(ProjectHeroMod.id("black_panther_state"),
					builder -> builder.persistent(com.projecthero.mod.blackpanther.data.BlackPantherState.CODEC)
							.copyOnDeath()
							.initializer(com.projecthero.mod.blackpanther.data.BlackPantherState::new)
							.syncWith(ByteBufCodecs.fromCodecWithRegistries(com.projecthero.mod.blackpanther.data.BlackPantherState.CODEC),
									AttachmentSyncPredicate.all()));

	/** v0.18.11: Doom's Armour -- the power, the armour, the two bars, the rank and look. */
	public static final AttachmentType<com.projecthero.mod.doomarmour.data.DoomArmourState> DOOM_ARMOUR_STATE =
			AttachmentRegistry.create(ProjectHeroMod.id("doom_armour_state"),
					builder -> builder.persistent(com.projecthero.mod.doomarmour.data.DoomArmourState.CODEC)
							.copyOnDeath()
							.initializer(com.projecthero.mod.doomarmour.data.DoomArmourState::new)
							.syncWith(ByteBufCodecs.fromCodecWithRegistries(com.projecthero.mod.doomarmour.data.DoomArmourState.CODEC),
									AttachmentSyncPredicate.all()));

	/** v0.17.3: the Saiyan -- the power, the form, Ki, mastery, timers. */
	public static final AttachmentType<com.projecthero.mod.saiyan.data.SaiyanState> SAIYAN_STATE =
			AttachmentRegistry.create(ProjectHeroMod.id("saiyan_state"),
					builder -> builder.persistent(com.projecthero.mod.saiyan.data.SaiyanState.CODEC)
							.copyOnDeath()
							.initializer(com.projecthero.mod.saiyan.data.SaiyanState::new)
							.syncWith(ByteBufCodecs.fromCodecWithRegistries(com.projecthero.mod.saiyan.data.SaiyanState.CODEC),
									AttachmentSyncPredicate.all()));

	/** v0.17.3: the Spin (the Spin) -- the power, the Spin bar, the two balls, the holds, Valkyrie, timers. */
	public static final AttachmentType<com.projecthero.mod.spin.data.SpinState> SPIN_STATE =
			AttachmentRegistry.create(ProjectHeroMod.id("spin_state"),
					builder -> builder.persistent(com.projecthero.mod.spin.data.SpinState.CODEC)
							.copyOnDeath()
							.initializer(com.projecthero.mod.spin.data.SpinState::new)
							.syncWith(ByteBufCodecs.fromCodecWithRegistries(com.projecthero.mod.spin.data.SpinState.CODEC),
									AttachmentSyncPredicate.all()));

	/** v0.18.2: the Steel Ball Run quest progress. Never synced: the owner's client is told by {@code QuestNet}. */
	public static final AttachmentType<com.projecthero.mod.spin.quest.QuestState> SPIN_QUEST =
			AttachmentRegistry.create(ProjectHeroMod.id("spin_quest"),
					builder -> builder.persistent(com.projecthero.mod.spin.quest.QuestState.CODEC)
							.copyOnDeath()
							.initializer(com.projecthero.mod.spin.quest.QuestState::new));

	/** v0.17.3: Shazam -- the champion, the transformation, the Lightning bar, the family, the Wizard's judgement. */
	public static final AttachmentType<com.projecthero.mod.shazam.data.ShazamState> SHAZAM_STATE =
			AttachmentRegistry.create(ProjectHeroMod.id("shazam_state"),
					builder -> builder.persistent(com.projecthero.mod.shazam.data.ShazamState.CODEC)
							.copyOnDeath()
							.initializer(com.projecthero.mod.shazam.data.ShazamState::new)
							.syncWith(ByteBufCodecs.fromCodecWithRegistries(com.projecthero.mod.shazam.data.ShazamState.CODEC),
									AttachmentSyncPredicate.all()));

	/**
	 * v0.18.2: the armour Shazam took off when he transformed (head, chest, legs, feet), given back when he turns back
	 * ({@code shazam.ShazamArmour}). Server only, persistent and copied through death, so nothing is lost.
	 */
	public static final AttachmentType<java.util.List<net.minecraft.world.item.ItemStack>> SHAZAM_ARMOUR = AttachmentRegistry.create(
			ProjectHeroMod.id("shazam_armour"),
			builder -> builder.persistent(net.minecraft.world.item.ItemStack.OPTIONAL_CODEC.listOf()).copyOnDeath());

	/** v0.17.3: the Spin -- what the Spin is doing to a creature (spun, locked, aged, healing). Not saved; synced to all. */
	public static final AttachmentType<com.projecthero.mod.spin.data.SpinMark> SPIN_MARK =
			AttachmentRegistry.create(ProjectHeroMod.id("spin_mark"),
					builder -> builder.initializer(() -> com.projecthero.mod.spin.data.SpinMark.NONE)
							.syncWith(ByteBufCodecs.fromCodecWithRegistries(com.projecthero.mod.spin.data.SpinMark.CODEC),
									AttachmentSyncPredicate.all()));

	/** v0.17.3: Starfire -- the power, the Starbolt bar, the Joy/Fury needle, flight, beams, holds, timers. */
	public static final AttachmentType<com.projecthero.mod.starfire.data.StarfireState> STARFIRE_STATE =
			AttachmentRegistry.create(ProjectHeroMod.id("starfire_state"),
					builder -> builder.persistent(com.projecthero.mod.starfire.data.StarfireState.CODEC)
							.copyOnDeath()
							.initializer(com.projecthero.mod.starfire.data.StarfireState::new)
							.syncWith(ByteBufCodecs.fromCodecWithRegistries(com.projecthero.mod.starfire.data.StarfireState.CODEC),
									AttachmentSyncPredicate.all()));

	/** v0.17.3: Raven (Teen Titans) -- the power, Dark Energy, Composure, flight, meditation, the shield, Trigon's Wrath, timers. */
	public static final AttachmentType<com.projecthero.mod.raven.data.RavenState> RAVEN_STATE =
			AttachmentRegistry.create(ProjectHeroMod.id("raven_state"),
					builder -> builder.persistent(com.projecthero.mod.raven.data.RavenState.CODEC)
							.copyOnDeath()
							.initializer(com.projecthero.mod.raven.data.RavenState::new)
							.syncWith(ByteBufCodecs.fromCodecWithRegistries(com.projecthero.mod.raven.data.RavenState.CODEC),
									AttachmentSyncPredicate.all()));
	/** v0.17.3: Beast Boy -- the power, the form, its health pool, Morph Stamina, the chain, the animating move, timers. */
	public static final AttachmentType<com.projecthero.mod.beastboy.data.BeastBoyState> BEAST_BOY_STATE =
			AttachmentRegistry.create(ProjectHeroMod.id("beast_boy_state"),
					builder -> builder.persistent(com.projecthero.mod.beastboy.data.BeastBoyState.CODEC)
							.copyOnDeath()
							.initializer(com.projecthero.mod.beastboy.data.BeastBoyState::new)
							.syncWith(ByteBufCodecs.fromCodecWithRegistries(com.projecthero.mod.beastboy.data.BeastBoyState.CODEC),
									AttachmentSyncPredicate.all()));

	/** v0.17.3: Beast Boy -- this ocelot is the green (Sakutia) one. Saved; synced to all (drawn green). */
	public static final AttachmentType<Boolean> SAKUTIA_OCELOT =
			AttachmentRegistry.create(ProjectHeroMod.id("sakutia_ocelot"),
					builder -> builder.persistent(com.mojang.serialization.Codec.BOOL)
							.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));

	/** v0.16.5: Blue Beetle (Jaime Reyes) -- the power, the armour, Scarab Energy, Adaptation, timers and visible effects. */
	public static final AttachmentType<com.projecthero.mod.bluebeetle.data.BlueBeetleState> BLUE_BEETLE_STATE =
			AttachmentRegistry.create(ProjectHeroMod.id("blue_beetle_state"),
					builder -> builder.persistent(com.projecthero.mod.bluebeetle.data.BlueBeetleState.CODEC)
							.copyOnDeath()
							.initializer(com.projecthero.mod.bluebeetle.data.BlueBeetleState::new)
							.syncWith(ByteBufCodecs.fromCodecWithRegistries(com.projecthero.mod.bluebeetle.data.BlueBeetleState.CODEC),
									AttachmentSyncPredicate.all()));

	/**
	 * v0.14.11: the Flash Ring on a speedster's finger -- the ring as an item stack, the packed suit in its container
	 * component; empty = none. Persistent, kept through death (a full ring drops on death without keepInventory, see
	 * {@code FlashRing}) and synced to everyone (they draw the ring). Always replaced, never mutated in place.
	 */
	public static final AttachmentType<net.minecraft.world.item.ItemStack> FLASH_RING = AttachmentRegistry.create(
			ProjectHeroMod.id("flash_ring"),
			builder -> builder.persistent(net.minecraft.world.item.ItemStack.OPTIONAL_CODEC)
					.copyOnDeath()
					.initializer(() -> net.minecraft.world.item.ItemStack.EMPTY)
					.syncWith(net.minecraft.world.item.ItemStack.OPTIONAL_STREAM_CODEC, AttachmentSyncPredicate.all()));

	/** v0.14.11: the Flash Suit's suit-up / suit-down clock. Never persisted; synced to everyone (they play it). */
	public static final AttachmentType<com.projecthero.mod.flash.FlashFx> FLASH_FX = AttachmentRegistry.create(
			ProjectHeroMod.id("flash_fx"),
			builder -> builder.initializer(() -> com.projecthero.mod.flash.FlashFx.EMPTY)
					.syncWith(com.projecthero.mod.flash.FlashFx.STREAM_CODEC, AttachmentSyncPredicate.all()));

	/**
	 * v0.14.20: the three Bifrost waypoints saved from Stormbreaker's Bifrost screen. Persistent and kept through death,
	 * so they survive relogs, dying and losing (or never having held) the axe. Not synced as an attachment -- the server
	 * sends them with {@link com.projecthero.mod.network.BifrostScreenPayload} whenever the screen opens or changes.
	 */
	public static final AttachmentType<com.projecthero.mod.stormbreaker.BifrostWaypoints> BIFROST_WAYPOINTS = AttachmentRegistry.create(
			ProjectHeroMod.id("bifrost_waypoints"),
			builder -> builder.persistent(com.projecthero.mod.stormbreaker.BifrostWaypoints.CODEC)
					.copyOnDeath()
					.initializer(() -> com.projecthero.mod.stormbreaker.BifrostWaypoints.EMPTY));

	/**
	 * v0.14.20: the overworld game time at which the Bifrost is ready again (0 = ready). Its own server-side cooldown,
	 * separate from the vanilla item cooldown, so a recharging Bifrost never holds Stormbreaker's throw. Persistent and
	 * kept through death so relogging or dying never skips the minute.
	 */
	public static final AttachmentType<Long> BIFROST_READY_AT = AttachmentRegistry.create(
			ProjectHeroMod.id("bifrost_ready_at"),
			builder -> builder.persistent(Codec.LONG).copyOnDeath().initializer(() -> 0L));

	/**
	 * v0.15.1: the Stark Gear slot -- the Stark Glasses worn on the face (empty = none). Persistent, kept through death
	 * (without keepInventory it comes back in the inventory, {@code KeptOnDeath}) and synced to everyone (they see
	 * the glasses). Always replaced, never mutated in place outside {@code StarkGearMenu}'s slot.
	 */
	public static final AttachmentType<net.minecraft.world.item.ItemStack> STARK_GEAR = AttachmentRegistry.create(
			ProjectHeroMod.id("stark_gear"),
			builder -> builder.persistent(net.minecraft.world.item.ItemStack.OPTIONAL_CODEC)
					.copyOnDeath()
					.initializer(() -> net.minecraft.world.item.ItemStack.EMPTY)
					.syncWith(net.minecraft.world.item.ItemStack.OPTIONAL_STREAM_CODEC, AttachmentSyncPredicate.all()));

	/** v0.18.11 (user): Stark things worn at death, on their way back into the inventory ({@code ironman.gear.KeptOnDeath}). Never synced. */
	public static final AttachmentType<java.util.List<net.minecraft.world.item.ItemStack>> KEPT_ON_DEATH = AttachmentRegistry.create(
			ProjectHeroMod.id("kept_on_death"),
			builder -> builder.persistent(net.minecraft.world.item.ItemStack.CODEC.listOf()).copyOnDeath());

	/** v0.18.11 (user): where the suit was left that somebody died in, told after the respawn ({@code ironman.suit.SuitAfterDeath}). Never synced. */
	public static final AttachmentType<java.util.List<net.minecraft.network.chat.Component>> LEFT_SUIT_NOTE = AttachmentRegistry.create(
			ProjectHeroMod.id("left_suit_note"),
			builder -> builder.persistent(net.minecraft.network.chat.ComponentSerialization.CODEC.listOf()).copyOnDeath());

	/**
	 * v0.17.7 (user): a Subdermal Micro-Repeaters suit call under way (null = none) -- the twelve parts' timetable, synced to
	 * everyone so every viewer draws the same frame ({@code ironman.suit.MicroRepeaterCall}). Persistent so a crash mid-call can
	 * finish it on the next join; not copied on death (the call resolves first).
	 */
	public static final AttachmentType<com.projecthero.mod.ironman.suit.MicroRepeaterCall.State> MICRO_REPEATER_CALL = AttachmentRegistry.create(
			ProjectHeroMod.id("micro_repeater_call"),
			builder -> builder.persistent(com.projecthero.mod.ironman.suit.MicroRepeaterCall.State.CODEC)
					.syncWith(com.projecthero.mod.ironman.suit.MicroRepeaterCall.State.STREAM_CODEC, AttachmentSyncPredicate.all()));

	/**
	 * v0.17.7 (user): the four REAL armour stacks of a Micro-Repeaters call that are still on their way (head, chest, legs, feet;
	 * empty once worn). Server only, persistent -- they live on the player, never in a static map, so nothing is lost.
	 */
	public static final AttachmentType<java.util.List<net.minecraft.world.item.ItemStack>> MICRO_REPEATER_STACKS = AttachmentRegistry.create(
			ProjectHeroMod.id("micro_repeater_stacks"),
			builder -> builder.persistent(net.minecraft.world.item.ItemStack.OPTIONAL_CODEC.listOf()));

	/**
	 * v0.15.4: how many pairs of Colantotte Bracelets this player has been issued off a Suit Platform. Each pair is bound to
	 * its owner with the number it was issued as; only the newest pair works, an older one crumbles (see
	 * {@code ironman.gear.ColantotteBracelets}) -- so the platform's Bracelets button can never mint spare copies.
	 */
	public static final AttachmentType<Integer> COLANTOTTE_SERIAL = AttachmentRegistry.create(
			ProjectHeroMod.id("colantotte_serial"),
			builder -> builder.persistent(Codec.INT).copyOnDeath().initializer(() -> 0));

	/**
	 * v0.15.3: the Hulk's Gladiator Gear -- seven slots (helmet, pauldron, harness, bracers, kilt, hammer, axe; see
	 * {@code hulk.gladiator.GladiatorGear}). Persistent, KEPT through death (keepInventory or not) and synced to everyone
	 * (they need the full-kit flag to draw Gladiator Hulk). Always replaced as a whole, never mutated in place.
	 */
	public static final AttachmentType<java.util.List<net.minecraft.world.item.ItemStack>> GLADIATOR_GEAR = AttachmentRegistry.create(
			ProjectHeroMod.id("gladiator_gear"),
			builder -> builder.persistent(net.minecraft.world.item.ItemStack.OPTIONAL_CODEC.listOf())
					.copyOnDeath()
					.initializer(java.util.List::of)
					.syncWith(net.minecraft.world.item.ItemStack.OPTIONAL_LIST_STREAM_CODEC, AttachmentSyncPredicate.all()));

	/**
	 * v0.15.3: which Gladiator Hulk weapon is out of his hands right now (bit 0 hammer, bit 1 axe) -- thrown by the
	 * gladiator moves. Not persistent and not copied on death (a relog or respawn puts both back in his hands); synced to
	 * everyone so the hand bone hides.
	 */
	public static final AttachmentType<Integer> GLADIATOR_WEAPONS_AWAY = AttachmentRegistry.create(
			ProjectHeroMod.id("gladiator_weapons_away"),
			builder -> builder.initializer(() -> 0)
					.syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all()));

	/**
	 * v0.16.1: an entity a Web Shot cocooned while it was stuck on a tightrope or a woven web (fully immobilised and
	 * harmless until a Spider-Man sneak + right-clicks it free or pulls it loose -- see {@code SpiderWrap}). On ANY living
	 * entity, not only players; persistent (it survives a chunk reload and a world save) and synced to everyone so the
	 * client draws the cocoon round it.
	 */
	public static final AttachmentType<Boolean> SPIDER_WRAPPED = AttachmentRegistry.create(
			ProjectHeroMod.id("spider_wrapped"),
			builder -> builder.initializer(() -> false)
					.persistent(Codec.BOOL)
					.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));

	/**
	 * v0.16.2: when a timed cocoon ({@link #SPIDER_WRAPPED} from three quick Web Shots) breaks open, absolute game time;
	 * absent / 0 = the permanent tightrope / weave cocoon. Persistent with the entity, not synced.
	 */
	public static final AttachmentType<Long> SPIDER_WRAP_UNTIL = AttachmentRegistry.create(
			ProjectHeroMod.id("spider_wrap_until"),
			builder -> builder.persistent(Codec.LONG));

	/**
	 * v0.16.2: the player's Physics Flight attitude (Physics mode on / off, roll in degrees), reported by their own client
	 * and shared so everyone sees the body bank and roll ({@link com.projecthero.mod.flight.FlightAttitude}). Cosmetic
	 * only. Not persistent; synced to everyone.
	 */
	public static final AttachmentType<com.projecthero.mod.flight.FlightAttitude> FLIGHT_ATTITUDE = AttachmentRegistry.create(
			ProjectHeroMod.id("flight_attitude"),
			builder -> builder.initializer(() -> com.projecthero.mod.flight.FlightAttitude.NONE)
					.syncWith(com.projecthero.mod.flight.FlightAttitude.STREAM_CODEC, AttachmentSyncPredicate.all()));

	/**
	 * v0.16.4 (user): soaking up an overloading Gamma Reactor's flash ({@code hulk.GammaOverload}) -- which reactor and when its
	 * flash began. Not persistent; synced to everyone (they all see the flash, the energy and the kneeling pose).
	 */
	public static final AttachmentType<com.projecthero.mod.hulk.data.GammaAbsorb> GAMMA_ABSORB = AttachmentRegistry.create(
			ProjectHeroMod.id("gamma_absorb"),
			builder -> builder.syncWith(com.projecthero.mod.hulk.data.GammaAbsorb.STREAM_CODEC, AttachmentSyncPredicate.all()));

	/**
	 * v0.16.4 (user): where a player pulled into his own mind by the Gamma Reactor ({@code hulk.HulkMind}) is sent back to.
	 * Persistent (a crash or relog mid-way still brings him home); not synced, not kept through death.
	 */
	public static final AttachmentType<com.projecthero.mod.hulk.data.HulkMindReturn> HULK_MIND_RETURN = AttachmentRegistry.create(
			ProjectHeroMod.id("hulk_mind_return"),
			builder -> builder.persistent(com.projecthero.mod.hulk.data.HulkMindReturn.CODEC));

	/**
	 * v0.16.7 (user) Era II stage 3: the Mk IX Inferno's heat sink (0-100) -- mirrored from {@code IronManMark9} (which
	 * owns the value) for the wearer's HUD. Not persistent; synced to the wearer only.
	 */
	public static final AttachmentType<Float> IRON_MAN_HEAT_SINK = AttachmentRegistry.create(
			ProjectHeroMod.id("iron_man_heat_sink"),
			builder -> builder.initializer(() -> 0f)
					.syncWith(ByteBufCodecs.FLOAT, AttachmentSyncPredicate.targetOnly()));

	/**
	 * v0.16.7 (user) Hulkbuster: the armour a player had on when the Hulkbuster went on OVER it ("the inner suit", Age of
	 * Ultron) -- the four worn stacks saved whole (components, integrity and energy stamped), see
	 * {@code ironman.HulkbusterInnerSuit}. Persistent and kept through death (the death handler drops it unless
	 * keepInventory is on, exactly like the worn armour); an empty tag = nothing stashed. Synced (v0.18.11): the Hulkbuster V2's suit-up shows the pilot in it.
	 */
	public static final AttachmentType<net.minecraft.nbt.CompoundTag> HULKBUSTER_INNER_SUIT = AttachmentRegistry.create(
			ProjectHeroMod.id("hulkbuster_inner_suit"),
			builder -> builder.persistent(net.minecraft.nbt.CompoundTag.CODEC).copyOnDeath()
					.syncWith(net.minecraft.network.codec.ByteBufCodecs.COMPOUND_TAG, AttachmentSyncPredicate.all()));

	/**
	 * v0.17.2 Stands: a player's Stand (Star Platinum first). Persistent, kept through death, and synced ONLY to the
	 * player and to other Stand users ({@code Stands.SYNC_PREDICATE}) -- the user's rule: non-Stand users must not see,
	 * hear or perceive a Stand, so their clients never receive it. {@code Stands.resyncAll} re-sends every Stand user's
	 * copy when someone new awakens a Stand.
	 */
	public static final AttachmentType<com.projecthero.mod.stand.data.StandState> STAND_STATE =
			AttachmentRegistry.create(ProjectHeroMod.id("stand_state"),
					builder -> builder.persistent(com.projecthero.mod.stand.data.StandState.CODEC)
							.copyOnDeath()
							.initializer(com.projecthero.mod.stand.data.StandState::new)
							.syncWith(ByteBufCodecs.fromCodecWithRegistries(com.projecthero.mod.stand.data.StandState.CODEC),
									com.projecthero.mod.stand.Stands.SYNC_PREDICATE));

	/** v0.17.2 Stands: the pose a Stand user's own body strikes (N) -- visible to everyone. Not persistent. */
	public static final AttachmentType<com.projecthero.mod.stand.data.StandPoseState> STAND_POSE =
			AttachmentRegistry.create(ProjectHeroMod.id("stand_pose"),
					builder -> builder.initializer(() -> com.projecthero.mod.stand.data.StandPoseState.NONE)
							.syncWith(ByteBufCodecs.fromCodecWithRegistries(com.projecthero.mod.stand.data.StandPoseState.CODEC),
									AttachmentSyncPredicate.all()));

	/**
	 * v0.18.2 Tusk: the player is Johnny Joestar -- crippled, so on foot he crawls (the 0.6-block crawl pose, slow). Synced to
	 * everyone (the crawl is a real body, not a Stand effect) so every client draws it and the pose mixin agrees on both sides.
	 */
	public static final AttachmentType<Boolean> TUSK_CRIPPLED = AttachmentRegistry.create(ProjectHeroMod.id("tusk_crippled"),
			builder -> builder.initializer(() -> false).syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));

	/**
	 * v0.18.2 Tusk's Herbal Tea: the game time the cup is empty (0: not drinking). Synced to everyone (a real cup in a real hand);
	 * not saved, so logging out mid-drink spills it.
	 */
	public static final AttachmentType<Long> TUSK_TEA_UNTIL = AttachmentRegistry.create(ProjectHeroMod.id("tusk_tea_until"),
			builder -> builder.initializer(() -> 0L).syncWith(ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.all()));

	/** v0.18.2 Tusk's awakening scene: 0 never had Tusk, 1 still to play (or cut short), 2 seen. Once per player, server only. */
	public static final AttachmentType<Integer> TUSK_AWAKENING = AttachmentRegistry.create(ProjectHeroMod.id("tusk_awakening"),
			builder -> builder.persistent(Codec.INT).copyOnDeath().initializer(() -> 0));

	/** v0.18.2 Tusk round 3: the parts of a Tusk user everyone can see ({@link com.projecthero.mod.stand.data.TuskLook}). Not saved. */
	public static final AttachmentType<com.projecthero.mod.stand.data.TuskLook> TUSK_LOOK = AttachmentRegistry.create(ProjectHeroMod.id("tusk_look"),
			builder -> builder.initializer(() -> com.projecthero.mod.stand.data.TuskLook.NONE)
					.syncWith(com.projecthero.mod.stand.data.TuskLook.STREAM_CODEC, AttachmentSyncPredicate.all()));

	/** v0.18.2 Tusk Act 4: the Spin wound up on a creature ({@link com.projecthero.mod.stand.data.TuskSpin}). Synced to everyone; not saved. */
	public static final AttachmentType<com.projecthero.mod.stand.data.TuskSpin> TUSK_SPIN = AttachmentRegistry.create(ProjectHeroMod.id("tusk_spin"),
			builder -> builder.initializer(() -> com.projecthero.mod.stand.data.TuskSpin.NONE)
					.syncWith(com.projecthero.mod.stand.data.TuskSpin.STREAM_CODEC, AttachmentSyncPredicate.all()));

	/** v0.18.3 Tusk Act 4's Infinite Rotation scene, on its caster ({@link com.projecthero.mod.stand.data.TuskFinaleLook}). Synced to everyone; not saved. */
	public static final AttachmentType<com.projecthero.mod.stand.data.TuskFinaleLook> TUSK_FINALE = AttachmentRegistry.create(ProjectHeroMod.id("tusk_finale"),
			builder -> builder.initializer(() -> com.projecthero.mod.stand.data.TuskFinaleLook.NONE)
					.syncWith(com.projecthero.mod.stand.data.TuskFinaleLook.STREAM_CODEC, AttachmentSyncPredicate.all()));

	/** v0.18.3 the Spin Charge Infinite Rotation leaves ({@link com.projecthero.mod.stand.data.SpinCharge}). Saved, synced to everyone, gone on death. */
	public static final AttachmentType<com.projecthero.mod.stand.data.SpinCharge> SPIN_CHARGE = AttachmentRegistry.create(ProjectHeroMod.id("spin_charge"),
			builder -> builder.persistent(com.projecthero.mod.stand.data.SpinCharge.CODEC)
					.syncWith(com.projecthero.mod.stand.data.SpinCharge.STREAM_CODEC, AttachmentSyncPredicate.all()));

	private ModAttachments() {
	}

	public static void initialize() {
		// Classes are loaded (and their attachments registered) simply by referencing this class;
		// this method exists so ProjectHeroMod has an explicit, readable init call.
	}
}
