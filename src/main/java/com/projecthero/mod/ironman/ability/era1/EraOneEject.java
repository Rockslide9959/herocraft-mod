package com.projecthero.mod.ironman.ability.era1;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.IronManSuitTicker;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.crate.StandingSuitEntity;
import com.projecthero.mod.ironman.crate.SuitCrateFoldEntity;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuitUpManager;
import com.projecthero.mod.ironman.suit.IronManSuits;
import com.projecthero.mod.ironman.suit.PortableDeploy;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;

import net.minecraft.ChatFormatting;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * v0.16.7 (user) ERA I: the <b>emergency eject</b>. Hold Shift+C for {@link #HOLD_TICKS} (3 s; a bar fills on the HUD --
 * {@code IronManHud}) in a worn Era I suit and the wearer SHOOTS OUT OF THE BACK of the armour ({@link #launch}: backwards
 * and a little up, fall-safe until they land), while the empty suit stands there on its own for a second and then folds
 * itself into a Suit Crate block ({@link SuitCrateFoldEntity} -> {@code ironman.crate.SuitCrateBlock}) holding the real
 * armour stacks, stamped with the suit's integrity and energy. It works on a wrecked (0 integrity), browned-out or
 * locked-out suit -- that is what it is for.
 *
 * <p>Server-authoritative: the Shift+C press stamps the start, the release (or letting go of Shift) cancels, and
 * {@link #tick} ejects once the hold has lasted. The press and launch maps are static per-world state -- cleared in
 * {@code ServerStateReset} and on disconnect.
 */
public final class EraOneEject {
	/** v0.16.7 (user): hold Shift+C this long. */
	public static final int HOLD_TICKS = 60;
	/** The launch out of the back: horizontal speed (backwards) and lift. */
	public static final double LAUNCH_BACK = 0.85;
	public static final double LAUNCH_UP = 0.55;
	/** The launch stays fall-safe at most this long (it ends on landing). */
	public static final int LAUNCH_SAFE_TICKS = 200;

	private static final Map<UUID, Long> HOLD_START = new ConcurrentHashMap<>();
	/** Players shot out of a suit, by launch tick: no fall damage until they land. */
	private static final Map<UUID, Long> LAUNCHED = new ConcurrentHashMap<>();
	private static boolean hooked;

	/**
	 * v0.17.7 (user) Mk IV round 3: "the Mark 4 has a glass dome around the helmet. When ejecting, the dome comes off first, then
	 * the player is shot out. When getting back in, the reverse: the player goes in, then the dome goes back on." v0.17.7 (user:
	 * "make the bowl on the head fall off the player forwards instead and then it gets put back on when going back inside the
	 * armour"): still worn, the wearer's hands push the dome forwards -- it tips on its front rim over {@link #DOME_RELEASE_TICK}
	 * ({@link #DOME_TIP_DEG}), lets go and drops off the front of the head as a {@code crate.GlassDomeEntity} (a small bounce,
	 * then it lies on its face in front of the suit); at {@link #DOME_OFF_TICKS} {@link #ejectSuit} shoots the wearer out and the
	 * standing suit adopts the dome lying there. After the climb in the dome rises off the ground and seats back onto the head
	 * over {@link #DOME_ON_TICKS} ({@code MK4_DOME_ON}), then seals. Nothing fires while it moves ({@link #domeBusy}).
	 */
	public static final int DOME_OFF_TICKS = 20;
	public static final int DOME_ON_TICKS = 20;
	/** The dome tips forward on its front rim until this tick of the eject, then lets go of the head and falls. */
	public static final int DOME_RELEASE_TICK = 6;
	/** How far it has tipped forward (degrees) when it lets go. */
	public static final float DOME_TIP_DEG = 35f;
	/** The suits wearing the glass dome (the Mk IV Hydro; {@code GantryTimeline.DOME_SUIT}). */
	public static final java.util.Set<String> DOMED = java.util.Set.of(com.projecthero.mod.ironman.gantry.GantryTimeline.DOME_SUIT);

	/** A dome move under way: started when, coming off ({@code off}) or going back on. */
	private record DomeRun(long start, boolean off) {
	}

	private static final Map<UUID, DomeRun> DOME = new ConcurrentHashMap<>();

	private EraOneEject() {
	}

	/** The fall-safety hook (no fall damage while {@link #launched}). Idempotent. */
	public static void initialize() {
		if (hooked) {
			return;
		}
		hooked = true;
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
				!(entity instanceof ServerPlayer p && source.is(DamageTypeTags.IS_FALL) && launched(p)));
	}

	public static void clearSessionState() {
		HOLD_START.clear();
		LAUNCHED.clear();
		DOME.clear();
	}

	public static void forget(UUID player) {
		HOLD_START.remove(player);
		DOME.remove(player);
		LAUNCHED.remove(player);
	}

	/** Is this player holding Shift+C on an Era I suit right now (server)? */
	public static boolean holding(ServerPlayer player) {
		return HOLD_START.containsKey(player.getUUID());
	}

	/** Is this player still in the air from an eject (fall-safe)? */
	public static boolean launched(ServerPlayer player) {
		return LAUNCHED.containsKey(player.getUUID());
	}

	/** 0..1 of the hold done (server; for the gametests and JARVIS-style readouts). */
	public static float progress(ServerPlayer player) {
		Long start = HOLD_START.get(player.getUUID());
		return start == null ? 0f
				: Math.min(1f, (player.level().getGameTime() - start) / (float) holdTicks(IronManArmor.wornSuitId(player)));
	}

	/**
	 * How long Shift+C must be held on {@code suitId}: the eject's 3 s, or -- v0.17.7 (user) round 2, for a suit that folds
	 * into an attache case -- the Era II fold hold ({@link PortableDeploy#FOLD_HOLD_TICKS}); the fold animation then plays by
	 * itself ({@link EraOneAttache#beginFold}).
	 */
	public static int holdTicks(String suitId) {
		return EraOneAttache.folds(suitId) ? PortableDeploy.FOLD_HOLD_TICKS : HOLD_TICKS;
	}

	/** A Shift+C edge on a worn Era I suit ({@link IronManEraOne#ejectKey}). */
	public static void key(ServerPlayer player, IronManSuit suit, boolean pressed) {
		if (pressed && suit != null && EraOneMk5Cloak.ownsShiftC(suit.id())) {
			// v0.17.7 (user): the Mk V's Shift+hold C is the client's suitcase / cloak picker (its choice arrives as a payload,
			// EraOneMk5Cloak) -- no eject hold
			return;
		}
		if (!pressed) {
			HOLD_START.remove(player.getUUID());
			return;
		}
		if (suit == null || !suit.eraOne() || IronManSuitUpManager.inTransition(player) || HOLD_START.containsKey(player.getUUID())
				|| EraOneAttache.foldAnimating(player) || DOME.containsKey(player.getUUID())) {
			return;
		}
		HOLD_START.put(player.getUUID(), player.level().getGameTime());
		// v0.16.7 (user): no text above the hotbar -- the C box in the HUD fills while the hold runs
	}

	/** Per player tick (from {@code IronManSuitTicker}): the launch's fall safety, then finish (or drop) a running hold. */
	public static void tick(ServerPlayer player) {
		tickLaunch(player);
		tickDome(player);
		Long start = HOLD_START.get(player.getUUID());
		if (start == null) {
			return;
		}
		String worn = IronManArmor.wornSuitId(player);
		if (!player.isAlive() || !player.isShiftKeyDown() || !IronManEraOne.isEraOne(worn) || IronManSuitUpManager.inTransition(player)) {
			HOLD_START.remove(player.getUUID());
			return;
		}
		if (player.level().getGameTime() - start >= holdTicks(worn)) {
			HOLD_START.remove(player.getUUID());
			if (EraOneAttache.folds(worn)) {
				EraOneAttache.beginFold(player); // v0.17.7 (user) round 2: the hold is done -- the fold plays by itself
			} else if (domed(worn)) {
				startDomeEject(player); // v0.17.7 (user) Mk IV round 3: the glass dome comes off first, then the eject
			} else {
				ejectSuit(player);
			}
		}
	}

	// ------------------------------------------------------------------ v0.17.7 Mk IV round 3: the glass dome

	/** Does this suit wear the glass dome (the Mk IV Hydro)? */
	public static boolean domed(String suitId) {
		return suitId != null && DOMED.contains(suitId);
	}

	/** Is the dome coming off / going back on for this player right now (nothing fires meanwhile)? */
	public static boolean domeBusy(ServerPlayer player) {
		return DOME.containsKey(player.getUUID());
	}

	/** Gametests: is the dome coming OFF (the eject's first part) for this player? */
	public static boolean domeComingOff(ServerPlayer player) {
		DomeRun r = DOME.get(player.getUUID());
		return r != null && r.off();
	}

	/**
	 * How far the dome has tipped forward on its front rim, 0 (sealed) .. 1 ({@link #DOME_TIP_DEG}, the moment it lets go),
	 * {@code t} ticks into the eject's dome move. Shared by the server (gametests) and the client renderer.
	 */
	public static float domeTipAt(float t) {
		float k = Math.max(0f, Math.min(1f, t / DOME_RELEASE_TICK));
		return k * k * (3f - 2f * k);
	}

	/**
	 * The Mk IV's eject, part one (public for the gametests): the dome unseals, tips forward and drops off the front of the head
	 * while the suit is still worn; after {@link #DOME_OFF_TICKS} {@link #tick} carries on with {@link #ejectSuit} (the wearer
	 * shot out, the suit left standing with its dome lying in front of it).
	 */
	public static boolean startDomeEject(ServerPlayer player) {
		String worn = IronManArmor.wornSuitId(player);
		if (!domed(worn) || DOME.containsKey(player.getUUID())) {
			return false;
		}
		IronManSuit suit = IronManSuits.byId(worn);
		if (suit != null) {
			IronManSuitTicker.shutDownAllSystems(player, TonyStark.state(player), suit); // flight, holds, running moves
		}
		DOME.put(player.getUUID(), new DomeRun(player.level().getGameTime(), true));
		com.projecthero.mod.ironman.ability.EraOneMk34Access.pose(player, com.projecthero.mod.ironman.IronManAbilityFx.MK4_DOME_OFF,
				DOME_OFF_TICKS + 4); // a little past the eject, so the arms never snap back before the suit comes off
		ServerLevel level = player.serverLevel();
		Vec3 head = player.position().add(0, 1.8, 0);
		// the seal lets go: a hiss of air, a glass knock, the latch clicking free
		level.playSound(null, head.x, head.y, head.z, net.minecraft.sounds.SoundEvents.FIRE_EXTINGUISH,
				net.minecraft.sounds.SoundSource.PLAYERS, 0.6f, 1.6f);
		level.playSound(null, head.x, head.y, head.z, net.minecraft.sounds.SoundEvents.GLASS_HIT,
				net.minecraft.sounds.SoundSource.PLAYERS, 0.9f, 0.8f);
		IronManSounds.play(player, IronManSounds.RELEASE, 0.6f, 1.2f);
		level.sendParticles(ParticleTypes.CLOUD, head.x, head.y + 0.2, head.z, 6, 0.25, 0.05, 0.25, 0.02);
		level.sendParticles(ParticleTypes.BUBBLE_POP, head.x, head.y, head.z, 10, 0.3, 0.1, 0.3, 0.02);
		return true;
	}

	/**
	 * v0.17.7 (from {@code StandingSuitEntity}'s climb in, public for the gametests): the wearer is back inside -- the dome lying
	 * in front of the suit rises off the ground and seats back onto the head over {@link #DOME_ON_TICKS} (the
	 * {@code GlassDomeEntity} flies; the stand starts it), then the seal shuts.
	 */
	public static boolean startDomeOn(ServerPlayer player) {
		if (!domed(IronManArmor.wornSuitId(player))) {
			return false;
		}
		DOME.put(player.getUUID(), new DomeRun(player.level().getGameTime(), false));
		com.projecthero.mod.ironman.ability.EraOneMk34Access.pose(player, com.projecthero.mod.ironman.IronManAbilityFx.MK4_DOME_ON,
				DOME_ON_TICKS);
		return true;
	}

	private static void tickDome(ServerPlayer player) {
		DomeRun r = DOME.get(player.getUUID());
		if (r == null) {
			return;
		}
		long since = player.level().getGameTime() - r.start();
		if (!player.isAlive() || !domed(IronManArmor.wornSuitId(player))) {
			DOME.remove(player.getUUID()); // died / the suit came off some other way
			return;
		}
		ServerLevel level = player.serverLevel();
		Vec3 head = player.position().add(0, 1.8, 0);
		if (r.off()) {
			if (since == DOME_RELEASE_TICK) {
				// tipped far enough: it lets go of the head and drops off the front
				com.projecthero.mod.ironman.crate.GlassDomeEntity.fallFrom(player, player.getItemBySlot(EquipmentSlot.HEAD));
				level.playSound(null, head.x, head.y, head.z, net.minecraft.sounds.SoundEvents.IRON_TRAPDOOR_OPEN,
						net.minecraft.sounds.SoundSource.PLAYERS, 0.5f, 1.6f);
			}
			if (since >= DOME_OFF_TICKS) {
				DOME.remove(player.getUUID());
				ejectSuit(player); // the dome is on the ground: now out of the back
			}
			return;
		}
		if (since >= DOME_ON_TICKS) {
			DOME.remove(player.getUUID());
			// sealed: a glass clink, an amethyst ring and the pressure seal hissing shut
			level.playSound(null, head.x, head.y, head.z, net.minecraft.sounds.SoundEvents.GLASS_PLACE,
					net.minecraft.sounds.SoundSource.PLAYERS, 0.9f, 1.2f);
			level.playSound(null, head.x, head.y, head.z, net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME,
					net.minecraft.sounds.SoundSource.PLAYERS, 1.0f, 1.0f);
			level.playSound(null, head.x, head.y, head.z, net.minecraft.sounds.SoundEvents.FIRE_EXTINGUISH,
					net.minecraft.sounds.SoundSource.PLAYERS, 0.4f, 1.8f);
			IronManSounds.play(player, IronManSounds.CLAMP, 0.6f, 1.3f);
		}
	}

	private static void tickLaunch(ServerPlayer player) {
		Long at = LAUNCHED.get(player.getUUID());
		if (at == null) {
			return;
		}
		long since = player.level().getGameTime() - at;
		player.resetFallDistance();
		if (!player.isAlive() || since > LAUNCH_SAFE_TICKS || since > 5 && (player.onGround() || player.isInWater())) {
			LAUNCHED.remove(player.getUUID());
		}
	}

	/**
	 * Take the worn Era I suit off, now: the pieces leave the body (stamped with the suit's integrity and energy), the
	 * player is shot out of the back, and the empty suit is left standing to fold into its crate. Public for the gametests.
	 * Returns the standing suit, or null if no Era I suit was worn.
	 */
	public static SuitCrateFoldEntity eject(ServerPlayer player) {
		return ejectSuit(player) instanceof SuitCrateFoldEntity fold ? fold : null;
	}

	/**
	 * v0.17.7 (user): the suits in this set do NOT fold into a crate -- the empty suit is left STANDING
	 * ({@link StandingSuitEntity}: right-click to open the back piece by piece and step in over 10 s, iron repairs it, sneak +
	 * right-click packs it into a Suit Crate). Every other Era I suit still folds into its crate.
	 */
	public static final java.util.Set<String> STANDING_EJECT = java.util.Set.of("mark_1", "mark_1_v2", "mark_4"); // v0.17.7 (user) round 3: + the Mk IV (its dome comes off first)

	/** Does this suit stay standing after its eject (instead of folding into a crate)? */
	public static boolean standsAfterEject(String suitId) {
		return suitId != null && STANDING_EJECT.contains(suitId);
	}

	/**
	 * The eject, whichever way the suit is left: a {@link StandingSuitEntity} for {@link #STANDING_EJECT} suits, else the
	 * {@link SuitCrateFoldEntity} that folds into its crate. Null if no Era I suit was worn.
	 */
	public static net.minecraft.world.entity.Entity ejectSuit(ServerPlayer player) {
		if (EraOneAttache.folds(IronManArmor.wornSuitId(player))) {
			// v0.17.7 (user): the Mk III folds into a Stark attache case item instead (EraOneAttache) -- no eject
			return EraOneAttache.fold(player);
		}
		float yaw = player.getYRot();
		Vec3 at = player.position();
		boolean stands = standsAfterEject(IronManArmor.wornSuitId(player));
		NonNullList<ItemStack> slots = packSuit(player);
		if (slots == null) {
			return null;
		}
		ServerLevel level = player.serverLevel();
		net.minecraft.world.entity.Entity suit = stands ? StandingSuitEntity.spawn(level, at, yaw, player.getUUID(), slots)
				: SuitCrateFoldEntity.spawn(level, at, yaw, slots);
		if (suit instanceof StandingSuitEntity stand) {
			// v0.17.7 (user): the Mk IV's dome that just fell off in front -- the standing suit keeps it lying there (and lays a
			// fresh one in front of itself if there is none, e.g. an eject that skipped the dome move)
			stand.adoptFallenDome(player);
		}
		launch(player, yaw);
		level.sendParticles(ParticleTypes.CLOUD, at.x, at.y + 1.0, at.z, 14, 0.3, 0.5, 0.3, 0.06);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 1.2, at.z, 14, 0.3, 0.5, 0.3, 0.14);
		level.sendParticles(ParticleTypes.SMOKE, at.x, at.y + 1.2, at.z, 8, 0.2, 0.4, 0.2, 0.03);
		IronManSounds.play(player, IronManSounds.RELEASE, 1.0f, 0.8f);
		IronManSounds.play(player, IronManSounds.CLAMP, 0.8f, 0.6f);
		IronManSounds.play(player, IronManSounds.FACEPLATE_OPEN, 0.8f, 0.7f);
		return suit;
	}

	/**
	 * Strip the worn Era I suit off the body into four stacks (slot 0 helmet .. 3 boots), each stamped with the suit's
	 * integrity and energy; every running system is shut down first. Null if no Era I suit is worn.
	 */
	public static NonNullList<ItemStack> packSuit(ServerPlayer player) {
		String suitId = IronManArmor.wornSuitId(player);
		IronManSuit suit = suitId == null ? null : IronManSuits.byId(suitId);
		// v0.17.7 Mk VI round: an attache-fold suit too (the Mk VI is Era II but folds into the attache case like the Mk III / Mk V)
		if (suit == null || !suit.eraOne() && !EraOneAttache.folds(suitId)) {
			return null;
		}
		float energy = IronManEnergy.energy(player, suitId);
		float integrity = IronManEnergy.integrity(player, suitId);
		IronManSuitTicker.shutDownAllSystems(player, TonyStark.state(player), suit); // flight, holds, running moves
		NonNullList<ItemStack> slots = NonNullList.withSize(4, ItemStack.EMPTY);
		EquipmentSlot[] equip = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
		for (int i = 0; i < 4; i++) {
			ItemStack worn = player.getItemBySlot(equip[i]);
			if (worn.getItem() instanceof IronManArmorItem a && a.suitId().equals(suitId)) {
				ItemStack copy = worn.copy();
				IronManEnergy.stampStack(copy, energy, integrity);
				player.setItemSlot(equip[i], ItemStack.EMPTY);
				slots.set(i, copy);
			}
		}
		player.setAttached(ModAttachments.IRON_MAN_FACEPLATE_OPEN, false);
		if (!IronManArmor.wearingAnyIronMan(player)) {
			TonyStark.setActiveSuit(player, "");
		}
		return slots;
	}

	/** Shoot the player out of the back of the suit: backwards from {@code yaw} and a little up, fall-safe until they land. */
	public static void launch(ServerPlayer player, float yaw) {
		double rad = Math.toRadians(yaw);
		// facing is (-sin, cos); out of the back is the opposite
		Vec3 back = new Vec3(Math.sin(rad), 0.0, -Math.cos(rad));
		player.setDeltaMovement(back.x * LAUNCH_BACK, LAUNCH_UP, back.z * LAUNCH_BACK);
		player.hurtMarked = true; // send the new velocity to the client (movement is client-driven)
		player.resetFallDistance();
		LAUNCHED.put(player.getUUID(), player.level().getGameTime());
	}
}
