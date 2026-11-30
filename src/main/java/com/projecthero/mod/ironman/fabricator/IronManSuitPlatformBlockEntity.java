package com.projecthero.mod.ironman.fabricator;

import java.util.Optional;
import java.util.UUID;

import com.projecthero.mod.ironman.IronManBlocks;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.data.StarkPlatformRegistry;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.suit.IronManSuit;
import com.projecthero.mod.ironman.suit.IronManSuits;

import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Iron Man Suit Platform's state (spec section 33, extended in "changes 9"):
 *
 * <ul>
 *   <li>holds a suit's four pieces (via the GUI's 4 slots or right-click-with-a-piece);</li>
 *   <li>binds to the player who placed it, so several Iron Man players' platforms don't collide, and
 *       auto-adopts an owner if it was placed before this system existed;</li>
 *   <li>actively charges the <em>suit</em> sitting on it -- its own trickle plus any Reactor-Core
 *       energy in the buffer flows into the stored armour's carried charge, and its integrity is
 *       repaired -- so the GUI shows the armour's real energy, not zero. v0.6.2: both rates are a
 *       flat <b>0.1% of the mark's pool per second</b>
 *       ({@link IronManEnergy#platformEnergyPerSecond} / {@link IronManEnergy#platformIntegrityPerSecond}),
 *       and deploying no longer force-repairs;</li>
 *   <li>mirrors its contents into {@link StarkPlatformRegistry} so the suit can be <b>called from an
 *       unloaded chunk</b>;</li>
 *   <li>v0.15.4: suiting up and down happens on a Stark Gantry Floor within 20 blocks
 *       ({@link com.projecthero.mod.ironman.gantry.StarkGantry}), which takes the suit off / hands it back to this rack.</li>
 * </ul>
 */
public class IronManSuitPlatformBlockEntity extends BlockEntity
		implements Container, ExtendedScreenHandlerFactory<BlockPos> {
	public static final int SIZE = 4;
	/**
	 * v0.14.27: every docked suit -- any mark -- is charged and repaired every second. The platform's own Reactor-Core
	 * reserve is gone (an old save's {@code StoredEnergy} key is simply ignored). v0.15.20: repair is 5 integrity/s (was
	 * 10) and the charge is the suit's own passive Arc Reactor rate ({@link IronManEnergy#platformEnergyPerSecond}).
	 * v0.17.7 (user, one armour system): 10 integrity/s for every suit (the Mk I-III had 25/s for a while).
	 */
	public static final float REGEN_INTEGRITY_PER_SECOND = 10f;
	/** Fallback capacity shown for an empty rack. */
	public static final int MAX_ENERGY = 50_000;

	private final NonNullList<ItemStack> pieces = NonNullList.withSize(SIZE, ItemStack.EMPTY);
	private UUID owner;
	// v0.17.7 (user): the packed-form fold / unfold on the rack (PackStart / UnpackStart) is gone with the forms. An old save's
	// keys are ignored: the pieces were still on the rack, so the suit simply stands there unlocked.
	/**
	 * v0.17.7 (user): a Stark attache case (folded Mk III / Mk V) being racked by the platform's arms
	 * ({@link PlatformAttacheIntake}) -- the game time it started (0 = none). Saved as its AGE, so a chunk unloaded mid-way
	 * resumes where it was ({@link #intakePendingAge} holds a loaded age until the level is known). The pieces are already on
	 * the rack; the rack stays locked until it is done.
	 */
	/** v0.17.7: "no clock running" for intakeStart / stowStart (a start can be any game time, even 0 or below in a young world). */
	private static final long NO_START = Long.MIN_VALUE;
	private long intakeStart = NO_START;
	private int intakePendingAge = -1;
	/**
	 * v0.17.7 (user): a worn suit being stowed onto this (empty) rack by the arms ({@link PlatformStow}) -- the game time it started
	 * (0 = none), saved as its AGE like the intake ({@link #stowPendingAge}); who is being stowed, which rack slots take part (the
	 * pieces they wore of {@link #stowSuit} at the start) and which have already come off onto the rack.
	 */
	private long stowStart = NO_START;
	private int stowPendingAge = -1;
	private UUID stowFor;
	private String stowSuit = "";
	private int stowMask;
	private int stowTaken;
	private long lastRegistrySync = Long.MIN_VALUE;
	/**
	 * v0.15.20, user request: the racked suit is below max integrity and being repaired -- the welding arms rise out of
	 * the pad and spark over it (IronManSuitPlatformRenderer). Server-decided and synced on change only (the stacks'
	 * integrity itself is not re-sent every tick).
	 */
	private boolean repairing;
	/** Client: game time {@link #repairing} last flipped, so the arms ease up / back down (MIN_VALUE = since load). */
	private long repairToggledAt = Long.MIN_VALUE;
	/** Ticks the welding arms take to rise out of / sink back into the pad. */
	public static final float REPAIR_ARM_TICKS = 14f;
	/** v0.16.7: is a complete Stark Gantry in range (Era I suits repair / fast-charge only then)? Cached, synced. */
	private boolean gantryNear;
	private long gantryCheckedAt = Long.MIN_VALUE / 2;

	public final ContainerData data = new ContainerData() {
		@Override
		public int get(int i) {
			return switch (i) {
				case 0 -> Math.round(suitEnergy()) / 8;
				case 1 -> Math.max(1, Math.round(suitCapacity())) / 8;
				// integrity as a 0..100 percentage -- the max differs per mark now ("changes 13"), so the
				// screen can't divide a raw value by a fixed constant any more.
				case 2 -> Math.round(100f * suitIntegrity() / Math.max(1f, IronManEnergy.maxIntegrity(storedSuitId())));
				default -> 0;
			};
		}

		@Override
		public void set(int i, int v) {
		}

		@Override
		public int getCount() {
			return 3;
		}
	};

	public IronManSuitPlatformBlockEntity(BlockPos pos, BlockState state) {
		super(IronManBlocks.SUIT_PLATFORM_BE, pos, state);
	}

	public static void serverTick(Level level, BlockPos pos, BlockState state, IronManSuitPlatformBlockEntity be) {
		if (!(level instanceof ServerLevel serverLevel)) {
			return;
		}
		if (be.owner == null) {
			be.tryAdoptOwner(serverLevel);
		}

		float stowAge = be.stowAge(0f); // v0.17.7 (user): the arms stowing a worn suit
		if (stowAge >= 0f) {
			be.stowTick(serverLevel, (int) stowAge);
		}
		float intake = be.intakeAge(0f); // v0.17.7 (user): the arms racking an attache case
		if (intake >= 0f) {
			be.intakeFx(serverLevel, (int) intake);
			if (intake >= PlatformAttacheIntake.TOTAL) {
				be.finishIntake(serverLevel);
			}
		}
		String suitId = be.storedSuitId();
		if (suitId != null) {
			IronManSuit suit = IronManSuits.byId(suitId);
			// "changes 15"/"changes 16": a suit docked on a platform reloads its one-shot wrist laser
			// (Mark 4, or a Mark 7 that has it bound on the weapon wheel).
			if (be.owner != null) {
				ServerPlayer o = serverLevel.getServer().getPlayerList().getPlayer(be.owner);
				if (o != null) {
					TonyStark.setWristLaserSpent(o, suitId, false);
				}
			}
			if (suit != null) {
				// v0.15.20: the suit's passive energy rate + a flat integrity repair for every mark (v0.17.7: 10/s)
				be.regenTick(suit);
			}
		}
		// v0.15.20: the welding arms -- up while a damaged suit is racked, with a quiet weld crackle now and then
		boolean nowRepairing = suitId != null && be.suitIntegrity() < IronManEnergy.maxIntegrity(suitId) - 0.001f
				&& (!com.projecthero.mod.ironman.ability.era1.IronManEraOne.isEraOne(suitId) || be.gantryInRange()); // v0.16.7
		be.setRepairing(serverLevel, nowRepairing);
		if (nowRepairing && level.getGameTime() % 9L == 0L) {
			float pitch = 1.5f + level.random.nextFloat() * 0.5f;
			level.playSound(null, pos, net.minecraft.sounds.SoundEvents.FIRE_EXTINGUISH, net.minecraft.sounds.SoundSource.BLOCKS,
					0.12f, pitch);
			if (level.random.nextInt(3) == 0) {
				level.playSound(null, pos, net.minecraft.sounds.SoundEvents.CHAIN_PLACE, net.minecraft.sounds.SoundSource.BLOCKS,
						0.25f, 1.6f + level.random.nextFloat() * 0.3f);
			}
		}

		if (level.getGameTime() - be.lastRegistrySync >= 40) {
			be.syncRegistry(serverLevel);
			be.setChanged();
		}

		// A suit sent home out of reach (send-home; v0.15.11: no longer death) waits on the return queue: the moment this platform's chunk
		// is loaded and ticking, pull in anything the return queue has waiting for this position.
		com.projecthero.mod.ironman.data.StarkSuitReturnQueue returns =
				com.projecthero.mod.ironman.data.StarkSuitReturnQueue.get(serverLevel);
		if (!returns.isEmpty() && returns.hasPendingFor(serverLevel, pos)) {
			returns.absorb(serverLevel, pos, be);
			be.afterContentsChanged();
		}
	}

	/** One server tick of the platform repair (public for the gametests). v0.16.1: no suit energy -- it only repairs. */
	public void regenTick(IronManSuit suit) {
		String suitId = storedSuitId();
		if (suit == null || suitId == null) {
			return;
		}
		float integ = suitIntegrity();
		float maxInteg = IronManEnergy.maxIntegrity(suitId);
		if (suit.eraOne()) {
			// v0.16.7 (user) Era I: repaired -- and charged +50/s -- only within range of a complete Stark Gantry; on any
			// other rack the reactor just trickles its own regen and the hull stays as it is (the screen says why)
			boolean gantry = gantryInRange();
			float energy = suitEnergy();
			float cap = suit.energyCapacity();
			float newEnergy = Math.min(cap, energy + (gantry ? IronManEnergy.GANTRY_CHARGE_PER_SECOND : suit.energyRegenPerSecond()) / 20f);
			float newInteg = gantry ? Math.min(maxInteg, Math.max(integ, integ + IronManEnergy.platformIntegrityPerSecond(suit) / 20f)) : integ;
			if (newEnergy != energy || newInteg != integ) {
				stampAllPieces(newEnergy, newInteg);
			}
			return;
		}
		if (suit.hasReactor()) {
			// v0.16.7 (user) Era II: any rack repairs (as before) and charges the reactor +25/s -- +50/s next to a Stark Gantry
			float energy = suitEnergy();
			float cap = suit.energyCapacity();
			float rate = gantryInRange() ? IronManEnergy.GANTRY_CHARGE_PER_SECOND : IronManEnergy.ERA_TWO_PLATFORM_CHARGE_PER_SECOND;
			float newEnergy = Math.min(cap, energy + rate / 20f);
			float newInteg = Math.min(maxInteg, Math.max(integ, integ + REGEN_INTEGRITY_PER_SECOND / 20f));
			if (newEnergy != energy || newInteg != integ) {
				stampAllPieces(newEnergy, newInteg);
			}
			return;
		}
		if (integ >= maxInteg) {
			return;
		}
		stampAllPieces(IronManEnergy.FULL, Math.min(maxInteg, Math.max(integ, integ + REGEN_INTEGRITY_PER_SECOND / 20f)));
	}

	/**
	 * v0.16.7 (user) Era I: is a complete Stark Gantry floor within range of this rack? Re-checked once a second on the
	 * server (and whenever asked after that), synced to the client for the platform screen.
	 */
	public boolean gantryInRange() {
		if (level != null && !level.isClientSide() && level.getGameTime() - gantryCheckedAt >= 20L) {
			gantryCheckedAt = level.getGameTime();
			boolean now = com.projecthero.mod.ironman.ability.era1.EraOneGantry.platformInRange(level, worldPosition);
			if (now != gantryNear) {
				gantryNear = now;
				setChanged();
				if (level instanceof ServerLevel sl) {
					sl.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
				}
			}
		}
		return gantryNear;
	}

	/** v0.16.7: gametests -- forget the cached Gantry check so the next {@link #gantryInRange} scans again. */
	public void recheckGantry() {
		gantryCheckedAt = Long.MIN_VALUE / 2;
	}

	/** v0.15.20: is a damaged suit on the rack being welded right now? (Synced -- the client draws the arms from it.) */
	public boolean repairing() {
		return repairing;
	}

	/** v0.15.20, client: 0 (arms sunk in the pad) .. 1 (up and welding), eased over {@link #REPAIR_ARM_TICKS}. */
	public float repairArms(float partialTick) {
		if (repairToggledAt == Long.MIN_VALUE || level == null) {
			return repairing ? 1f : 0f;
		}
		float x = Math.max(0f, Math.min(1f, (level.getGameTime() - repairToggledAt + partialTick) / REPAIR_ARM_TICKS));
		x = x * x * (3f - 2f * x);
		return repairing ? x : 1f - x;
	}

	private void setRepairing(ServerLevel level, boolean on) {
		if (repairing == on) {
			return;
		}
		repairing = on;
		setChanged();
		// a damaged suit just racked (or the last plate just welded): tell the watching clients, along with the
		// up-to-date stacks
		level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
	}

	private void tryAdoptOwner(ServerLevel level) {
		for (ServerPlayer p : level.getPlayers(p -> p.blockPosition().closerThan(worldPosition, 6.0) && TonyStark.hasPower(p))) {
			owner = p.getUUID();
			syncRegistry(level);
			setChanged();
			return;
		}
	}

	public void bindTo(UUID player) {
		this.owner = player;
		setChanged();
		// Push the new owner straight into the registry rather than waiting for the next 40-tick sync --
		// a platform placed and immediately walked away from must still be callable while unloaded.
		if (level instanceof ServerLevel sl) {
			syncRegistry(sl);
		}
	}

	public Optional<UUID> owner() {
		return Optional.ofNullable(owner);
	}

	private void syncRegistry(ServerLevel level) {
		lastRegistrySync = level.getGameTime();
		StarkPlatformRegistry.get(level).put(level, worldPosition, Optional.ofNullable(owner),
				storedSuitId() == null ? "" : storedSuitId(), pieceMask(), suitEnergy(), suitIntegrity());
	}

	public int pieceMask() {
		int mask = 0;
		if (!pieces.get(0).isEmpty()) mask |= 1;   // HELMET
		if (!pieces.get(1).isEmpty()) mask |= 2;   // CHESTPLATE
		if (!pieces.get(2).isEmpty()) mask |= 4;   // LEGGINGS
		if (!pieces.get(3).isEmpty()) mask |= 8;   // BOOTS
		return mask;
	}

	/** The stored suit's carried energy -- read from the chestplate, else any present piece. */
	public float suitEnergy() {
		String suitId = storedSuitId();
		if (suitId == null) {
			return 0f;
		}
		ItemStack ref = referencePiece();
		return ref == null ? 0f : IronManEnergy.stackEnergy(ref, suitId);
	}

	public float suitIntegrity() {
		String suitId = storedSuitId();
		if (suitId == null) {
			return IronManEnergy.MAX_INTEGRITY;
		}
		ItemStack ref = referencePiece();
		return ref == null ? IronManEnergy.maxIntegrity(suitId) : IronManEnergy.stackIntegrity(ref, suitId);
	}

	public float suitCapacity() {
		IronManSuit suit = storedSuitId() == null ? null : IronManSuits.byId(storedSuitId());
		return suit == null ? MAX_ENERGY : suit.energyCapacity();
	}

	private ItemStack referencePiece() {
		if (pieces.get(1).getItem() instanceof IronManArmorItem) {
			return pieces.get(1);
		}
		for (ItemStack s : pieces) {
			if (s.getItem() instanceof IronManArmorItem) {
				return s;
			}
		}
		return null;
	}

	private void stampAllPieces(float energy, float integrity) {
		for (ItemStack s : pieces) {
			if (s.getItem() instanceof IronManArmorItem) {
				IronManEnergy.stampStack(s, energy, integrity);
			}
		}
	}

	public String storedSuitId() {
		if (locked()) {
			// v0.15.8: folding into its case (v0.15.9: or unfolding out of it) -- nothing here can be called, deployed or claimed
			return null;
		}
		for (ItemStack stack : pieces) {
			if (stack.getItem() instanceof IronManArmorItem piece) {
				return piece.suitId();
			}
		}
		return null;
	}

	public boolean isEmptyPlatform() {
		return pieces.stream().allMatch(ItemStack::isEmpty);
	}

	public boolean isFull() {
		return pieces.stream().noneMatch(ItemStack::isEmpty);
	}

	/** Store one Iron Man armour piece; returns true if accepted. */
	public boolean store(ItemStack stack) {
		if (!(stack.getItem() instanceof IronManArmorItem piece)) {
			return false;
		}
		int idx = slotOf(piece.getType());
		if (idx < 0 || locked() || !pieces.get(idx).isEmpty() || !matchesStoredSuit(piece.suitId())) {
			return false;
		}
		pieces.set(idx, stack.split(1));
		afterContentsChanged();
		return true;
	}

	/** v0.16.7 (user): the racked suit's id even while it is folding / unfolding (the renderer needs it), or null. */
	public String rackedSuitId() {
		for (ItemStack stack : pieces) {
			if (stack.getItem() instanceof IronManArmorItem piece) {
				return piece.suitId();
			}
		}
		return null;
	}

	// ---------------- v0.16.7 (user): the Hulkbuster's Uplink ----------------
	//
	// "you can get the uplink from the suit platform and then you can use that the call the armour". The Hulkbuster I
	// can't go on at a Stark Gantry, so the Uplink tab sends the racked suit up to orbit (HulkbusterOrbit) and hands over
	// its Uplink -- a reusable key. Putting that Uplink back into a platform brings the suit home onto the rack (repaired
	// here as usual) and uses the Uplink up. A lost Uplink is re-cut here too ("Re-link", IronManSuitPlatformMenu).

	/** v0.16.7 (user): is the whole Hulkbuster racked here (the Uplink tab is offered)? */
	public boolean holdsHulkbuster() {
		return com.projecthero.mod.ironman.crate.HulkbusterCrate.SUIT_ID.equals(storedSuitId()) && isFull();
	}

	/**
	 * v0.16.7 (user): the racked Hulkbuster goes into {@code player}'s emptied Uplink (else a new one, into the pack) -- "back
	 * in orbit", ready to be called down. False (nothing moves) unless the whole suit is racked here and the player may
	 * use this platform.
	 */
	public boolean packUplink(ServerPlayer player) {
		if (!holdsHulkbuster() || owner != null && !owner.equals(player.getUUID()) || !(level instanceof ServerLevel sl)) {
			return false;
		}
		float integrity = suitIntegrity();
		java.util.List<ItemStack> out = new java.util.ArrayList<>();
		for (int i = 0; i < SIZE; i++) {
			out.add(pieces.get(i));
			pieces.set(i, ItemStack.EMPTY);
		}
		afterContentsChanged();
		// v0.16.7 (user): the suit lifts off to orbit; the player gets its (reusable) Uplink
		com.projecthero.mod.ironman.crate.HulkbusterCrate.mintUplink(player, out, integrity, sl, worldPosition);
		return true;
	}

	/**
	 * v0.16.7 (user): a Hulkbuster Uplink handed to the platform (right-click the pad with it, or shift-click it in the
	 * screen) brings its suit home out of orbit onto the rack, as it is (the platform then repairs it), and is used up. A
	 * never-used (fresh) Uplink racks a new suit at full integrity. All-or-nothing; false if the suit isn't in orbit (it is
	 * down: fold or recall it first), the key is dead, or the rack can't take the Hulkbuster.
	 */
	public boolean storeUplink(Player player, ItemStack uplink) {
		if (!uplink.is(com.projecthero.mod.ironman.item.IronManItems.HULKBUSTER_UPLINK) || locked()
				|| !matchesStoredSuit(com.projecthero.mod.ironman.crate.HulkbusterCrate.SUIT_ID)) {
			return false;
		}
		String sid = com.projecthero.mod.ironman.crate.HulkbusterCrate.SUIT_ID;
		java.util.List<ItemStack> contents = new java.util.ArrayList<>();
		float integrity;
		com.projecthero.mod.ironman.crate.HulkbusterOrbit orbit = null;
		com.projecthero.mod.ironman.crate.HulkbusterOrbit.Slot slot = null;
		if (com.projecthero.mod.ironman.crate.HulkbusterOrbit.isKey(uplink)) {
			// v0.16.7 (user): "the suit only returns to a platform when the player puts the Uplink back into a Suit Platform"
			// -- the key brings its suit down out of orbit onto this rack (only while it IS in orbit)
			if (!(level instanceof ServerLevel sl)) {
				return false;
			}
			orbit = com.projecthero.mod.ironman.crate.HulkbusterOrbit.get(sl.getServer());
			slot = orbit.slotOfKey(uplink);
			if (slot == null || !slot.inOrbit) {
				return false;
			}
			contents.addAll(slot.pieces());
			integrity = slot.integrity;
		} else if (com.projecthero.mod.ironman.item.SuitcaseContents.isLegacyEmpty(uplink)) {
			for (ArmorItem.Type t : new ArmorItem.Type[] { ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE, ArmorItem.Type.LEGGINGS,
					ArmorItem.Type.BOOTS }) {
				contents.add(new ItemStack(com.projecthero.mod.ironman.item.IronManItems.armor(sid, t)));
			}
			integrity = IronManEnergy.maxIntegrity(sid);
		} else {
			contents.addAll(com.projecthero.mod.ironman.item.SuitcaseContents.nonEmpty(uplink));
			integrity = IronManEnergy.stackIntegrity(uplink, sid);
		}
		if (contents.isEmpty()) {
			return false;
		}
		for (ItemStack piece : contents) {
			if (!(piece.getItem() instanceof IronManArmorItem a) || slotOf(a.getType()) < 0 || !pieces.get(slotOf(a.getType())).isEmpty()) {
				return false;
			}
		}
		if (slot != null) {
			orbit.takeDown(slot); // the stacks leave orbit for this rack ...
			orbit.remove(slot); // ... and the slot is closed: the suit lives here now
		}
		for (ItemStack piece : contents) {
			ItemStack s = piece.copyWithCount(1);
			IronManEnergy.stampStack(s, IronManEnergy.FULL, integrity);
			com.projecthero.mod.ironman.crate.HulkbusterOrbit.unlink(s);
			pieces.set(slotOf(((IronManArmorItem) s.getItem()).getType()), s);
		}
		if (owner == null) {
			owner = player.getUUID();
		}
		for (ItemStack s : pieces) {
			com.projecthero.mod.ironman.suit.IronManPlatformReturn.clearHome(s);
		}
		// v0.16.7 (user): the Uplink is used up bringing the suit home (the Uplink tab cuts a new one)
		uplink.shrink(1);
		player.getInventory().setChanged();
		afterContentsChanged();
		return true;
	}


	/** The rack is locked (its suit hidden from calls, the gantry and the menu) while the arms intake a case or stow a suit. */
	public boolean locked() {
		return intaking() || stowing();
	}

	// ---------------- v0.17.7 (user): an attache case racked by the arms ----------------

	/** v0.17.7: are the arms racking an attache case right now? */
	public boolean intaking() {
		return intakeStart != NO_START || intakePendingAge >= 0;
	}

	/** v0.17.7: ticks into the attache intake (client: with the partial tick), or -1 when none is running. */
	public float intakeAge(float partialTick) {
		if (intakePendingAge >= 0 && level != null) {
			// a loaded (or freshly synced) age: resume from it on this side's clock
			intakeStart = level.getGameTime() - intakePendingAge;
			intakePendingAge = -1;
		}
		if (intakeStart == NO_START || level == null) {
			return -1f;
		}
		return Math.max(0f, level.getGameTime() - intakeStart + partialTick);
	}

	/**
	 * v0.17.7 (user): right-click with a Stark attache case -- the case is set down, the arms pick it up, unfold it and clamp the
	 * pieces onto the rack one by one ({@link PlatformAttacheIntake}). The four real stacks (stamped with the suit's integrity
	 * and energy by the fold) move onto the rack NOW and the case is used up; the animation only decides what is shown and when
	 * the rack unlocks, so nothing can be lost or duplicated. Returns null on success, else the lang key saying why not
	 * (nothing moves): busy, already holding a suit, someone else's case, an empty case.
	 */
	public String storeAttache(Player player, ItemStack caseStack) {
		if (!(caseStack.getItem() instanceof com.projecthero.mod.ironman.item.StarkAttacheItem) || level == null) {
			return "message.projecthero.suit_platform.attache_busy";
		}
		if (locked()) {
			return "message.projecthero.suit_platform.attache_busy";
		}
		if (!isEmptyPlatform()) {
			return "message.projecthero.suit_platform.attache_occupied";
		}
		UUID caseOwner = com.projecthero.mod.ironman.ability.era1.EraOneAttache.owner(caseStack);
		if (caseOwner != null && !caseOwner.equals(player.getUUID())) {
			return "message.projecthero.ironman.e1mk3.not_owner";
		}
		String suitId = com.projecthero.mod.ironman.ability.era1.EraOneAttache.suitId(caseStack);
		java.util.List<ItemStack> contents = com.projecthero.mod.ironman.item.SuitcaseContents.nonEmpty(caseStack);
		if (suitId == null || contents.isEmpty()) {
			return "message.projecthero.ironman.e1mk3.case_empty";
		}
		int seen = 0;
		for (ItemStack piece : contents) {
			if (!(piece.getItem() instanceof IronManArmorItem a) || !suitId.equals(a.suitId()) || slotOf(a.getType()) < 0
					|| (seen & (1 << slotOf(a.getType()))) != 0) {
				return "message.projecthero.ironman.e1mk3.case_empty";
			}
			seen |= 1 << slotOf(a.getType());
		}
		for (ItemStack piece : contents) {
			pieces.set(slotOf(((IronManArmorItem) piece.getItem()).getType()), piece.copyWithCount(1));
		}
		if (owner == null) {
			owner = player.getUUID();
		}
		caseStack.shrink(1);
		player.getInventory().setChanged();
		intakeStart = level.getGameTime();
		intakePendingAge = -1;
		afterContentsChanged();
		return null;
	}

	/** v0.17.7: the intake is over -- the suit stands on the rack like any racked suit (and starts repairing / charging). */
	public void finishIntake(ServerLevel level) {
		if (!intaking()) {
			return;
		}
		intakeStart = NO_START;
		intakePendingAge = -1;
		afterContentsChanged();
		level.playSound(null, worldPosition, com.projecthero.mod.ironman.IronManSounds.SUIT_STORED,
				net.minecraft.sounds.SoundSource.BLOCKS, 0.9f, 1.0f);
	}

	/** v0.17.7: gametests -- jump the running intake to {@code age} ticks. */
	public void setIntakeAgeForTests(int age) {
		if (intaking() && level != null) {
			intakeStart = level.getGameTime() - age;
			intakePendingAge = -1;
		}
	}

	// ---------------- v0.17.7 (user): stow a worn suit onto the rack (PlatformStow) ----------------

	/** v0.17.7: are the arms stowing a worn suit right now? */
	public boolean stowing() {
		return stowStart != NO_START || stowPendingAge >= 0;
	}

	/** v0.17.7: ticks into the stow (client: with the partial tick), or -1 when none is running. */
	public float stowAge(float partialTick) {
		if (stowPendingAge >= 0 && level != null) {
			stowStart = level.getGameTime() - stowPendingAge;
			stowPendingAge = -1;
		}
		if (stowStart == NO_START || level == null) {
			return -1f;
		}
		return Math.max(0f, level.getGameTime() - stowStart + partialTick);
	}

	/** v0.17.7: who is being stowed (null when no stow runs). */
	public UUID stowPlayer() {
		return stowing() ? stowFor : null;
	}

	/** v0.17.7: the suit being stowed ("" when none). */
	public String stowSuit() {
		return stowing() ? stowSuit : "";
	}

	/** v0.17.7: rack slots (bit 0 HEAD .. 3 FEET) taking part in the stow / already moved onto the rack. */
	public int stowMask() {
		return stowMask;
	}

	public int stowTaken() {
		return stowTaken;
	}

	/** v0.17.7: the spot (world, feet) the stowed player is held at -- in front of the pad, along FACING. */
	public net.minecraft.world.phys.Vec3 stowSpot() {
		net.minecraft.core.Direction f = getBlockState().hasProperty(IronManSuitPlatformBlock.FACING)
				? getBlockState().getValue(IronManSuitPlatformBlock.FACING) : net.minecraft.core.Direction.NORTH;
		return new net.minecraft.world.phys.Vec3(worldPosition.getX() + 0.5 + f.getStepX() * PlatformStow.PLAYER_DISTANCE,
				worldPosition.getY(), worldPosition.getZ() + 0.5 + f.getStepZ() * PlatformStow.PLAYER_DISTANCE);
	}

	/** v0.17.7: the yaw that faces the stowed player at the pad. */
	public float stowYaw() {
		net.minecraft.core.Direction f = getBlockState().hasProperty(IronManSuitPlatformBlock.FACING)
				? getBlockState().getValue(IronManSuitPlatformBlock.FACING) : net.minecraft.core.Direction.NORTH;
		return f.getOpposite().toYRot();
	}

	/**
	 * v0.17.7 (user): the platform screen's Stow Suit button. Could {@code player} start a stow here right now? Null if so, else the
	 * lang key saying why not (nothing happens): the platform is busy or holds a suit, it is someone else's, no suit is worn (or the
	 * Hulkbuster, which goes home through its Uplink), the player is mid suit-up / fold / flight, too far, or the spot in front of
	 * the pad is blocked.
	 */
	public String stowRefusal(ServerPlayer player) {
		if (level == null || locked()) {
			return "message.projecthero.suit_platform.stow_busy";
		}
		if (!isEmptyPlatform()) {
			return "message.projecthero.suit_platform.stow_occupied";
		}
		if (owner != null && !owner.equals(player.getUUID())) {
			return "message.projecthero.suit_platform.stow_not_yours";
		}
		String suit = com.projecthero.mod.ironman.IronManArmor.wornSuitId(player);
		if (suit == null || IronManSuits.byId(suit) == null || stowWornMask(player, suit) == 0) {
			return "message.projecthero.suit_platform.stow_no_suit";
		}
		if (com.projecthero.mod.ironman.crate.HulkbusterCrate.SUIT_ID.equals(suit)) {
			return "message.projecthero.suit_platform.stow_hulkbuster";
		}
		if (com.projecthero.mod.ironman.suit.IronManSuitUpManager.inTransition(player)
				|| com.projecthero.mod.ironman.suit.PortableDeploy.running(player) || PlatformStow.stowing(player)
				|| com.projecthero.mod.ironman.IronManFlight.isFlying(player) || player.isPassenger() || player.isSleeping()) {
			return "message.projecthero.suit_platform.stow_hold_still";
		}
		net.minecraft.world.phys.Vec3 spot = stowSpot();
		if (player.level() != level || player.position().distanceTo(net.minecraft.world.phys.Vec3.atCenterOf(worldPosition)) > PlatformStow.START_RANGE) {
			return "message.projecthero.suit_platform.stow_too_far";
		}
		net.minecraft.world.phys.AABB box = player.getDimensions(player.getPose()).makeBoundingBox(spot);
		if (!level.noCollision(player, box)) {
			return "message.projecthero.suit_platform.stow_blocked";
		}
		return null;
	}

	/** Rack-slot mask of the pieces of {@code suit} {@code player} wears. */
	private static int stowWornMask(ServerPlayer player, String suit) {
		int mask = 0;
		for (int slot = 0; slot < SIZE; slot++) {
			if (com.projecthero.mod.ironman.IronManArmor.isPieceWorn(player, STOW_EQUIP[slot], suit)) {
				mask |= 1 << slot;
			}
		}
		return mask;
	}

	/** Rack slot -> armour slot (0 HEAD .. 3 FEET). */
	public static final net.minecraft.world.entity.EquipmentSlot[] STOW_EQUIP = { net.minecraft.world.entity.EquipmentSlot.HEAD,
			net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.entity.EquipmentSlot.LEGS,
			net.minecraft.world.entity.EquipmentSlot.FEET };

	/**
	 * v0.17.7 (user): start stowing {@code player}'s worn suit onto this rack. Null on success (the player is put on the spot in front
	 * of the pad facing it and held there; the arms take over), else the refusal key ({@link #stowRefusal}) and nothing happens. The
	 * pieces stay on the player until each one's {@link PlatformStow#takeAt}, so a piece is always in exactly one place.
	 */
	public String beginStow(ServerPlayer player) {
		String why = stowRefusal(player);
		if (why != null) {
			return why;
		}
		ServerLevel sl = (ServerLevel) level;
		String suit = com.projecthero.mod.ironman.IronManArmor.wornSuitId(player);
		stowFor = player.getUUID();
		stowSuit = suit;
		stowMask = stowWornMask(player, suit);
		stowTaken = 0;
		stowStart = level.getGameTime();
		stowPendingAge = -1;
		if (owner == null) {
			owner = player.getUUID();
		}
		net.minecraft.world.phys.Vec3 spot = stowSpot();
		player.stopRiding();
		player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
		player.teleportTo(sl, spot.x, spot.y, spot.z, stowYaw(), 0f);
		player.setYHeadRot(stowYaw());
		setFrozen(player, true);
		PlatformStow.mark(player.getUUID(), sl, worldPosition);
		player.displayClientMessage(Component.translatable("message.projecthero.suit_platform.stow_started",
				Component.translatable(IronManSuits.byId(suit).nameKey())).withStyle(net.minecraft.ChatFormatting.AQUA), true);
		sl.playSound(null, worldPosition, com.projecthero.mod.ironman.IronManSounds.SERVO, net.minecraft.sounds.SoundSource.BLOCKS, 0.8f, 1.1f);
		afterContentsChanged();
		return null;
	}

	/** v0.17.7: one server tick of a running stow -- hold the player, move each piece at its take tick, the sounds, the end. */
	private void stowTick(ServerLevel sl, int age) {
		ServerPlayer p = stowFor == null ? null : sl.getServer().getPlayerList().getPlayer(stowFor);
		net.minecraft.world.phys.Vec3 spot = stowSpot();
		if (p == null || !p.isAlive() || p.level() != sl || p.position().distanceTo(spot) > PlatformStow.DRIFT_ABORT) {
			// gone (logged out with the chunk reloaded later, died, changed dimension, knocked away): stop where it is -- what is
			// on the rack stays racked, what is still worn stays worn; nothing is lost or copied
			endStow(p);
			return;
		}
		setFrozen(p, true);
		if (p.position().distanceToSqr(spot) > 0.04) {
			p.teleportTo(sl, spot.x, spot.y, spot.z, p.getYRot(), p.getXRot());
		}
		for (int slot = 0; slot < SIZE; slot++) {
			int bit = 1 << slot;
			if ((stowMask & bit) == 0 || (stowTaken & bit) != 0) {
				continue;
			}
			if (age >= PlatformStow.takeAt(slot)) {
				takeStowPiece(p, slot);
			}
		}
		stowFx(sl, age);
		if (age >= PlatformStow.TOTAL) {
			finishStowNow(p);
		}
	}

	/** Move rack slot {@code slot}'s piece off {@code p}'s body onto the rack (if they still wear it), stamped with the suit's state. */
	private void takeStowPiece(ServerPlayer p, int slot) {
		stowTaken |= 1 << slot;
		net.minecraft.world.entity.EquipmentSlot eq = STOW_EQUIP[slot];
		if (!com.projecthero.mod.ironman.IronManArmor.isPieceWorn(p, eq, stowSuit) || !pieces.get(slot).isEmpty()) {
			afterContentsChanged(); // taken off some other way meanwhile: nothing to move (never conjure one)
			return;
		}
		ItemStack piece = p.getItemBySlot(eq).copy();
		IronManEnergy.stampStack(piece, IronManEnergy.energy(p, stowSuit), IronManEnergy.integrity(p, stowSuit));
		p.setItemSlot(eq, ItemStack.EMPTY);
		pieces.set(slot, piece);
		if (slot == 0) {
			p.setAttached(com.projecthero.mod.attachment.ModAttachments.IRON_MAN_FACEPLATE_OPEN, false);
		}
		if (!com.projecthero.mod.ironman.IronManArmor.wearingAnyIronMan(p)) {
			TonyStark.setActiveSuit(p, "");
		}
		afterContentsChanged();
	}

	/**
	 * v0.17.7: end the stow now -- every piece of the suit {@code p} still wears from the stow goes onto the rack (logout, the end of the
	 * timetable), the racked pieces are stamped with one integrity / energy, the player is let go. Safe to call twice.
	 */
	public void finishStowNow(ServerPlayer p) {
		if (!stowing()) {
			return;
		}
		if (p != null) {
			for (int slot = 0; slot < SIZE; slot++) {
				if ((stowMask & (1 << slot)) != 0 && (stowTaken & (1 << slot)) == 0) {
					takeStowPiece(p, slot);
				}
			}
		}
		ItemStack ref = referencePiece();
		if (ref != null) {
			stampAllPieces(IronManEnergy.stackEnergy(ref, stowSuit), IronManEnergy.stackIntegrity(ref, stowSuit));
		}
		if (level instanceof ServerLevel sl) {
			sl.playSound(null, worldPosition, com.projecthero.mod.ironman.IronManSounds.SUIT_STORED,
					net.minecraft.sounds.SoundSource.BLOCKS, 0.9f, 1.0f);
		}
		if (p != null) {
			p.displayClientMessage(Component.translatable("message.projecthero.suit_platform.stow_done",
					IronManSuits.byId(stowSuit) == null ? Component.literal(stowSuit) : Component.translatable(IronManSuits.byId(stowSuit).nameKey())).withStyle(net.minecraft.ChatFormatting.AQUA), true);
		}
		endStow(p);
	}

	/** Clear the stow state and let the player go (whatever has moved stays where it is). */
	private void endStow(ServerPlayer p) {
		UUID who = stowFor;
		stowStart = NO_START;
		stowPendingAge = -1;
		stowFor = null;
		stowSuit = "";
		stowMask = 0;
		stowTaken = 0;
		PlatformStow.unmark(who);
		if (p != null) {
			setFrozen(p, false);
		}
		afterContentsChanged();
	}

	/** v0.17.7: gametests -- jump the running stow to {@code age} ticks (the next server tick acts on it). */
	public void setStowAgeForTests(int age) {
		if (stowing() && level != null) {
			stowStart = level.getGameTime() - age;
			stowPendingAge = -1;
		}
	}

	/** v0.17.7: gametests -- run one stow tick now at its current age. */
	public void stowTickForTests() {
		float age = stowAge(0f);
		if (age >= 0f && level instanceof ServerLevel sl) {
			stowTick(sl, (int) age);
		}
	}

	/** v0.17.7: the stow's sounds and sparks (everyone near hears / sees them). */
	private void stowFx(ServerLevel sl, int age) {
		net.minecraft.sounds.SoundSource src = net.minecraft.sounds.SoundSource.BLOCKS;
		if (age == 1) {
			sl.playSound(null, worldPosition, net.minecraft.sounds.SoundEvents.PISTON_EXTEND, src, 0.6f, 1.3f); // hatches open
		} else if (age == PlatformStow.TOTAL - 8) {
			sl.playSound(null, worldPosition, net.minecraft.sounds.SoundEvents.PISTON_CONTRACT, src, 0.5f, 1.4f); // arms fold away
		}
		net.minecraft.world.phys.Vec3 spot = stowSpot();
		for (int slot = 0; slot < SIZE; slot++) {
			if ((stowMask & (1 << slot)) == 0) {
				continue;
			}
			float pitch = 1.0f + 0.07f * slot;
			if (age == PlatformStow.start(slot)) {
				sl.playSound(null, worldPosition, com.projecthero.mod.ironman.IronManSounds.SERVO, src, 0.55f, pitch + 0.15f); // reach
			} else if (age == PlatformStow.gripAt(slot)) {
				sl.playSound(null, worldPosition, com.projecthero.mod.ironman.IronManSounds.CLAMP, src, 0.8f, pitch + 0.2f); // grip
				net.minecraft.world.phys.Vec3 at = spot.add(0, STOW_BODY_HEIGHT[slot], 0);
				sl.sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 6, 0.1, 0.08, 0.1, 0.05);
			} else if (age > PlatformStow.gripAt(slot) && age < PlatformStow.takeAt(slot) && (age - PlatformStow.gripAt(slot)) % 4 == 2) {
				// the plates folding in: quick mechanical clicks
				sl.playSound(null, worldPosition, net.minecraft.sounds.SoundEvents.IRON_TRAPDOOR_CLOSE, src, 0.35f, 1.6f + 0.05f * slot);
			} else if (age == PlatformStow.takeAt(slot)) {
				sl.playSound(null, worldPosition, net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_NETHERITE.value(), src, 0.7f, 1.2f); // off
				sl.playSound(null, worldPosition, com.projecthero.mod.ironman.IronManSounds.RELEASE, src, 0.6f, pitch);
			} else if (age == PlatformStow.placeAt(slot)) {
				sl.playSound(null, worldPosition, com.projecthero.mod.ironman.IronManSounds.CLAMP, src, 0.9f, pitch); // set on the rack
				net.minecraft.world.phys.Vec3 at = rackPoint(SLOT_HEIGHT[slot], 0.14);
				sl.sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 8, 0.12, 0.08, 0.12, 0.08);
			} else if (age == PlatformStow.placeAt(slot) + 2) {
				sl.playSound(null, worldPosition, com.projecthero.mod.ironman.IronManSounds.CASE_UNFOLD, src, 0.55f, 1.3f + 0.05f * slot);
			}
		}
	}

	/** Height (blocks above the feet) of the centre of each worn piece on a standing player (0 HEAD .. 3 FEET). */
	public static final double[] STOW_BODY_HEIGHT = { 1.62, 1.12, 0.62, 0.16 };

	/** Where (world) rack slot {@code slot}'s piece is clamped on: the front of the racked suit at that piece's height. */
	private net.minecraft.world.phys.Vec3 rackPoint(double y, double z) {
		net.minecraft.core.Direction f = getBlockState().hasProperty(IronManSuitPlatformBlock.FACING)
				? getBlockState().getValue(IronManSuitPlatformBlock.FACING) : net.minecraft.core.Direction.NORTH;
		return new net.minecraft.world.phys.Vec3(worldPosition.getX() + 0.5 + f.getStepX() * z, worldPosition.getY() + 0.2 + y,
				worldPosition.getZ() + 0.5 + f.getStepZ() * z);
	}

	/** Rack-frame height (blocks above the pad top) of the middle of each slot's piece on the 0.62-scale rack. */
	public static final double[] SLOT_HEIGHT = { 1.06, 0.74, 0.42, 0.10 };

	/** v0.17.7: one server tick of the intake's sounds and sparks (everyone near hears / sees them). */
	private void intakeFx(ServerLevel sl, int age) {
		net.minecraft.sounds.SoundSource src = net.minecraft.sounds.SoundSource.BLOCKS;
		if (age == 0) {
			sl.playSound(null, worldPosition, net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_IRON.value(), src, 0.7f, 0.8f);
		} else if (age == PlatformAttacheIntake.REACH - 1) {
			sl.playSound(null, worldPosition, net.minecraft.sounds.SoundEvents.NETHERITE_BLOCK_PLACE, src, 0.7f, 1.3f); // set down
		} else if (age == PlatformAttacheIntake.REACH + 1) {
			sl.playSound(null, worldPosition, net.minecraft.sounds.SoundEvents.PISTON_EXTEND, src, 0.5f, 1.4f); // hatches
			sl.playSound(null, worldPosition, com.projecthero.mod.ironman.IronManSounds.SERVO, src, 0.7f, 1.2f);
		} else if (age == PlatformAttacheIntake.LIFT - 1) {
			sl.playSound(null, worldPosition, com.projecthero.mod.ironman.IronManSounds.CLAMP, src, 0.7f, 1.3f); // grip
		} else if (age == PlatformAttacheIntake.LIFT + 1) {
			sl.playSound(null, worldPosition, com.projecthero.mod.ironman.IronManSounds.SERVO, src, 0.8f, 0.95f); // lift
		} else if (age == PlatformAttacheIntake.OPEN) {
			sl.playSound(null, worldPosition, com.projecthero.mod.ironman.IronManSounds.CASE_UNFOLD, src, 1.0f, 1.0f); // latches
		} else if (age == PlatformAttacheIntake.OPEN + 2 || age == PlatformAttacheIntake.OPEN + 4) {
			sl.playSound(null, worldPosition, net.minecraft.sounds.SoundEvents.IRON_TRAPDOOR_OPEN, src, 0.7f,
					1.25f + (age - PlatformAttacheIntake.OPEN) * 0.05f);
		} else if (age == PlatformAttacheIntake.SET_HALVES + 1) {
			sl.playSound(null, worldPosition, com.projecthero.mod.ironman.IronManSounds.SERVO, src, 0.6f, 1.1f);
		} else if (age == PlatformAttacheIntake.PIECES - 1) {
			sl.playSound(null, worldPosition, com.projecthero.mod.ironman.IronManSounds.CLAMP, src, 0.6f, 0.9f); // halves down
		} else if (age == PlatformAttacheIntake.CLOSE + 2) {
			sl.playSound(null, worldPosition, net.minecraft.sounds.SoundEvents.IRON_TRAPDOOR_CLOSE, src, 0.7f, 1.3f); // halves shut
		} else if (age == PlatformAttacheIntake.CLOSE + 6) {
			sl.playSound(null, worldPosition, net.minecraft.sounds.SoundEvents.PISTON_CONTRACT, src, 0.5f, 1.4f); // into the pad
		}
		for (int k = 0; k < PlatformAttacheIntake.ORDER.length; k++) {
			int slot = PlatformAttacheIntake.ORDER[k];
			if (pieces.get(slot).isEmpty()) {
				continue;
			}
			int start = PlatformAttacheIntake.windowStart(k), place = PlatformAttacheIntake.placeAt(slot);
			if (age == start) {
				sl.playSound(null, worldPosition, com.projecthero.mod.ironman.IronManSounds.SERVO, src, 0.5f,
						1.05f + sl.random.nextFloat() * 0.25f); // reach into the case
			} else if (age == start + 4) {
				sl.playSound(null, worldPosition, com.projecthero.mod.ironman.IronManSounds.RELEASE, src, 0.5f, 1.5f); // grip
			} else if (age == place) {
				// clamped onto the rack: a weld flash, sparks and the clamp
				sl.playSound(null, worldPosition, com.projecthero.mod.ironman.IronManSounds.CLAMP, src, 0.9f, 1.0f + 0.08f * k);
				sl.playSound(null, worldPosition, net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_NETHERITE.value(), src, 0.6f, 1.1f);
				net.minecraft.world.phys.Vec3 at = rackPoint(SLOT_HEIGHT[slot], 0.14);
				sl.sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 8, 0.12, 0.08, 0.12, 0.08);
				sl.sendParticles(net.minecraft.core.particles.ParticleTypes.SMALL_FLAME, at.x, at.y, at.z, 2, 0.05, 0.05, 0.05, 0.01);
			} else if (age > place && age <= place + 2) {
				sl.playSound(null, worldPosition, net.minecraft.sounds.SoundEvents.FIRE_EXTINGUISH, src, 0.12f, 1.7f); // weld hiss
				net.minecraft.world.phys.Vec3 at = rackPoint(SLOT_HEIGHT[slot], 0.14);
				sl.sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 3, 0.1, 0.06, 0.1, 0.05);
			}
		}
	}


	// ---------------- v0.15.4: suiting up / down is the Stark Gantry's job ----------------
	//
	// The platform's own deploy / retrieve (v0.14.21 flying pieces, v0.15.1 robotic-arm deploy, v0.15.3 robotic-arm
	// retrieve) is gone. Explicit user request: a 5x5 Stark Gantry Floor within 20 blocks lists every racked suit; picking
	// one moves the whole suit off this rack into the floor in one tick (takeAllPieces) and the gantry's arms fit it.
	// Taking it off on the gantry hands each piece back here (store) once the arms have lowered it into the floor.

	/** The movement lock placed on a wearer while a gantry works on them (transient: never saved, gone on relog). */
	public static final net.minecraft.resources.ResourceLocation FREEZE_ID =
			net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("projecthero", "platform_suit_up_freeze");

	/**
	 * v0.15.4: hand every racked piece to a Stark Gantry in one tick (the real stacks, slot-indexed 0 HEAD .. 3 FEET).
	 * The rack is empty afterwards; nothing is copied.
	 */
	public ItemStack[] takeAllPieces() {
		ItemStack[] out = new ItemStack[SIZE];
		for (int i = 0; i < SIZE; i++) {
			out[i] = pieces.get(i);
			pieces.set(i, ItemStack.EMPTY);
		}
		afterContentsChanged();
		return out;
	}

	/** v0.15.4: could this rack take {@code suitId}'s pieces in the given rack slots (bit i = slot i) right now? */
	public boolean canAccept(String suitId, int rackMask) {
		if (!matchesStoredSuit(suitId)) {
			return false;
		}
		for (int i = 0; i < SIZE; i++) {
			if ((rackMask & (1 << i)) != 0 && !pieces.get(i).isEmpty()) {
				return false;
			}
		}
		return true;
	}

	/** Lock (or release) a player's walking and jumping -- used by the Stark Gantry. Transient modifiers: never saved. */
	public static void setFrozen(ServerPlayer player, boolean frozen) {
		for (net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> a : java.util.List.of(
				net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED,
				net.minecraft.world.entity.ai.attributes.Attributes.JUMP_STRENGTH)) {
			net.minecraft.world.entity.ai.attributes.AttributeInstance inst = player.getAttribute(a);
			if (inst == null) {
				continue;
			}
			if (!frozen) {
				inst.removeModifier(FREEZE_ID);
			} else if (!inst.hasModifier(FREEZE_ID)) {
				inst.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(FREEZE_ID, -1.0,
						net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
			}
		}
	}

	public static boolean isFrozen(ServerPlayer player) {
		net.minecraft.world.entity.ai.attributes.AttributeInstance inst =
				player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
		return inst != null && inst.hasModifier(FREEZE_ID);
	}

	/**
	 * Safety net, called every player tick from {@code IronManSuitUpManager.tick}: a movement lock left behind with no
	 * suit-up running (the gantry's chunk unloaded mid-sequence, a crash between ticks...) is lifted. A gantry sequence
	 * always holds the player's suit-up state, and that hold expires on its own, so this can never strand anyone.
	 */
	public static void releaseStrayFreeze(ServerPlayer player) {
		// v0.17.7 (user): a stow holds its player still (until its platform ends it -- or is gone: broken, unloaded)
		if (PlatformStow.stowing(player)) {
			if (PlatformStow.platformOf(player) != null) {
				return;
			}
			PlatformStow.unmark(player.getUUID());
		}
		// v0.17.7 (user): the Mk III attache unfold holds the player still without a suit-up transition
		if (isFrozen(player) && !com.projecthero.mod.ironman.ability.era1.EraOneAttache.unfolding(player)
				&& !com.projecthero.mod.ironman.ability.era1.EraOneAttache.foldAnimating(player)) {
			setFrozen(player, false);
		}
	}

	/** Rack slot (0 HEAD, 1 CHEST, 2 LEGS, 3 FEET) of an armour type, or -1. */
	public static int slotOf(ArmorItem.Type type) {
		return switch (type) {
			case HELMET -> 0;
			case CHESTPLATE -> 1;
			case LEGGINGS -> 2;
			case BOOTS -> 3;
			default -> -1;
		};
	}

	public NonNullList<ItemStack> pieces() {
		return pieces;
	}

	/** Does this platform hold that exact piece? */
	public boolean holds(String suitId, ArmorItem.Type type) {
		int idx = slotOf(type);
		return idx >= 0 && pieces.get(idx).getItem() instanceof IronManArmorItem p && p.suitId().equals(suitId);
	}

	/** Remove that piece so a courier entity can carry it to its owner. Returns true if it was there. */
	public boolean takePiece(String suitId, ArmorItem.Type type) {
		return !takePieceStack(suitId, type).isEmpty();
	}

	/**
	 * v0.14.21: remove and RETURN the real stack in that slot (EMPTY if it is not there). (v0.15.4: a Stark Gantry takes
	 * the whole suit off the rack the moment it starts, so there is never a half-deployed rack to steal from.)
	 */
	public ItemStack takePieceStack(String suitId, ArmorItem.Type type) {
		if (!holds(suitId, type)) {
			return ItemStack.EMPTY;
		}
		ItemStack out = pieces.get(slotOf(type));
		pieces.set(slotOf(type), ItemStack.EMPTY);
		afterContentsChanged();
		return out;
	}

	/** The carried charge on a still-stored piece (so a courier can hand the real values across). */
	public float pieceEnergy(String suitId) {
		return suitEnergy();
	}

	public float pieceIntegrity() {
		return suitIntegrity();
	}

	private void afterContentsChanged() {
		if (intaking() && isEmptyPlatform() && !stowing()) {
			intakeStart = NO_START; // v0.17.7: nothing left to rack
			intakePendingAge = -1;
		}
		setChanged();
		if (level instanceof ServerLevel sl) {
			syncRegistry(sl);
			// "changes 16": push the new contents to every client watching this chunk, so the Hall-of-
			// Armor display always matches what is actually racked -- it used to only update the moment
			// the platform GUI was opened (menu slot sync), so a called-away suit stayed on show and a
			// full platform showed empty after a relog.
			sl.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(),
					net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
		}
	}

	// ---------------- Container ----------------

	@Override public int getContainerSize() { return SIZE; }
	@Override public boolean isEmpty() { return isEmptyPlatform(); }
	@Override public ItemStack getItem(int slot) { return pieces.get(slot); }

	@Override
	public ItemStack removeItem(int slot, int amount) {
		if (locked()) {
			return ItemStack.EMPTY; // v0.15.8: locked while it folds into its case (v0.15.9: or unfolds)
		}
		ItemStack r = ContainerHelper.removeItem(pieces, slot, amount);
		afterContentsChanged();
		return r;
	}

	@Override
	public ItemStack removeItemNoUpdate(int slot) {
		if (locked()) {
			return ItemStack.EMPTY;
		}
		return ContainerHelper.takeItem(pieces, slot);
	}

	@Override
	public void setItem(int slot, ItemStack stack) {
		pieces.set(slot, stack);
		afterContentsChanged();
	}

	@Override
	public boolean canPlaceItem(int slot, ItemStack stack) {
		return !locked() && stack.getItem() instanceof IronManArmorItem piece && slotOf(piece.getType()) == slot
				&& matchesStoredSuit(piece.suitId());
	}

	/**
	 * A rack holds <em>one</em> suit. Letting marks be mixed on a single platform made every
	 * "the stored suit" reading (energy, integrity, the registry entry the call system reads) describe
	 * whichever piece happened to sit in the lowest slot, and made deploying it ambiguous.
	 */
	private boolean matchesStoredSuit(String suitId) {
		String stored = storedSuitId();
		return stored == null || stored.equals(suitId);
	}

	@Override
	public boolean stillValid(Player player) {
		return Container.stillValidBlockEntity(this, player) && TonyStark.hasPower(player);
	}

	@Override
	public void clearContent() {
		pieces.clear();
	}

	/**
	 * <b>Deliberately does not touch {@link StarkPlatformRegistry}.</b> {@code setRemoved()} does not
	 * mean "this platform was broken" -- vanilla also calls it on every block entity in a chunk when
	 * that chunk <em>unloads</em> ({@code LevelChunk.clearAllBlockEntities}, from
	 * {@code ServerLevel.unload}). This used to drop the registry entry there, which deleted the one
	 * record that exists precisely so a suit can be called off a platform in an unloaded chunk: walk
	 * far enough away for the chunk to unload and the platform became invisible to
	 * {@link com.projecthero.mod.ironman.suit.IronManSuitCall}, so the C-key picker stopped listing the
	 * suit and the double-tap call reported "no suit available" -- the exact opposite of what the
	 * registry is for.
	 *
	 * <p>Genuine removal is handled where it can actually be distinguished: {@code onRemove} on
	 * {@link IronManSuitPlatformBlock}, which only fires when the block itself changes. A stale entry
	 * for a platform that somehow vanished without that hook running is still self-healing -- the call
	 * path force-loads the chunk, finds no platform, and drops the record itself.
	 */
	@Override
	public void setRemoved() {
		super.setRemoved();
	}

	// ---------------- menu ----------------

	@Override
	public Component getDisplayName() {
		return Component.translatable("container.projecthero.iron_man_suit_platform");
	}

	@Override
	public AbstractContainerMenu createMenu(int syncId, Inventory inv, Player player) {
		return new IronManSuitPlatformMenu(syncId, inv, this, data);
	}

	@Override
	public BlockPos getScreenOpeningData(ServerPlayer player) {
		return worldPosition;
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		pieces.clear();
		ContainerHelper.loadAllItems(tag, pieces, registries);
		owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
		// v0.17.7: an attache intake resumes from its saved age (resolved against this side's clock on first use)
		intakeStart = NO_START;
		intakePendingAge = tag.contains("IntakeAge") ? Math.max(0, tag.getInt("IntakeAge")) : -1;
		// v0.17.7: a stow resumes from its saved age the same way
		stowStart = NO_START;
		stowPendingAge = tag.contains("StowAge") ? Math.max(0, tag.getInt("StowAge")) : -1;
		stowFor = tag.hasUUID("StowFor") ? tag.getUUID("StowFor") : null;
		stowSuit = tag.getString("StowSuit");
		stowMask = tag.getInt("StowMask");
		stowTaken = tag.getInt("StowTaken");
		if (stowPendingAge >= 0 && stowFor == null) {
			stowPendingAge = -1; // a broken tag: nothing to resume
		}
		gantryNear = tag.getBoolean("GantryNear"); // v0.16.7
		boolean wasRepairing = repairing;
		repairing = tag.getBoolean("Repairing");
		if (level != null && level.isClientSide && wasRepairing != repairing) {
			repairToggledAt = level.getGameTime();
		}
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		ContainerHelper.saveAllItems(tag, pieces, registries);
		if (owner != null) {
			tag.putUUID("Owner", owner);
		}
		if (intaking()) {
			float age = intakeAge(0f);
			tag.putInt("IntakeAge", age >= 0f ? (int) age : Math.max(0, intakePendingAge));
		}
		if (stowing()) {
			float age = stowAge(0f);
			tag.putInt("StowAge", age >= 0f ? (int) age : Math.max(0, stowPendingAge));
			tag.putUUID("StowFor", stowFor);
			tag.putString("StowSuit", stowSuit);
			tag.putInt("StowMask", stowMask);
			tag.putInt("StowTaken", stowTaken);
		}
		if (repairing) {
			tag.putBoolean("Repairing", true);
		}
		if (gantryNear) {
			tag.putBoolean("GantryNear", true); // v0.16.7: for the platform screen
		}
	}

	// "changes 16": send the full state to the client on chunk load AND on every sendBlockUpdated, so
	// the BlockEntityRenderer's stored-suit display is always correct without the GUI ever being opened.

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		CompoundTag tag = new CompoundTag();
		saveAdditional(tag, registries);
		return tag;
	}

	@Override
	public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
		return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
	}
}
