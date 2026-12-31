package com.projecthero.mod.ironman.extremis;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.projecthero.mod.ironman.IronManArmor;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.IronManSuitUpSounds;
import com.projecthero.mod.ironman.TonyStark;
import com.projecthero.mod.ironman.entity.IronManEntityTypes;
import com.projecthero.mod.ironman.entity.IronManSentryEntity;
import com.projecthero.mod.ironman.entity.SentryLend;
import com.projecthero.mod.ironman.entity.SentrySendHome;
import com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlock;
import com.projecthero.mod.ironman.fabricator.IronManSuitPlatformBlockEntity;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterAssembly;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterBuild;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterCall;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterUplink;
import com.projecthero.mod.ironman.item.IronManArmorItem;
import com.projecthero.mod.ironman.nanite.EraFourUnit;
import com.projecthero.mod.ironman.nano.NanoUnit;
import com.projecthero.mod.ironman.suit.EraFour;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.ironman.suit.IronManPlatformReturn;
import com.projecthero.mod.ironman.suit.IronManSuitUpManager;
import com.projecthero.mod.ironman.suit.StarboundCall;
import com.projecthero.mod.ironman.suit.SuitStatus;
import com.projecthero.mod.ironman.suit.flight.SoloFlight;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "with extremis player should be able to call every armour"): the two kinds of suit that no other way of flying fits.
 *
 * <ul>
 *   <li><b>A nanotech suit</b> (Mk XVII to XX; the Mk XII only when it goes home out of its unit): it flows into its chest unit, the unit flies, and
 *       the suit grows out of it again: on its owner ({@code EraFourUnit.unfold}) or on a Suit Platform.</li>
 *   <li><b>The Hulkbuster V2</b>: its big pieces lift off one after another and are up and away; round its owner, or on the platform, they come
 *       down and join up again ({@link HulkbusterBuild}, the approved suit-up).</li>
 * </ul>
 *
 * The four real pieces are in here from the first tick to the last, and saved with it. If its owner is gone it waits, and goes on once they are back.
 */
public class SuitCarrierEntity extends Entity {
	/** Comes apart; on its way; comes together; waits for its owner; done (drawn a moment longer, until what replaces it is in view). */
	public static final int LEAVE = 0, FLY = 1, JOIN = 2, WAIT = 3, DONE = 4;
	/** A nanotech suit into its unit, and out of it on a platform. */
	public static final int FOLD_TICKS = 30, GROW_TICKS = 40;
	/** The unit's middle over the suit's feet, and in front of its middle. */
	public static final double UNIT_UP = 20.4 / 16, UNIT_AHEAD = 0.16;
	private static final double SPEED = 2.4;
	private static final int DONE_TICKS = 4, LAND_TICKS = 300;

	@SuppressWarnings("unchecked")
	private static final EntityDataAccessor<ItemStack>[] SLOTS = new EntityDataAccessor[] {
			SynchedEntityData.defineId(SuitCarrierEntity.class, EntityDataSerializers.ITEM_STACK),
			SynchedEntityData.defineId(SuitCarrierEntity.class, EntityDataSerializers.ITEM_STACK),
			SynchedEntityData.defineId(SuitCarrierEntity.class, EntityDataSerializers.ITEM_STACK),
			SynchedEntityData.defineId(SuitCarrierEntity.class, EntityDataSerializers.ITEM_STACK) };
	private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(SuitCarrierEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Long> START = SynchedEntityData.defineId(SuitCarrierEntity.class, EntityDataSerializers.LONG);
	private static final EntityDataAccessor<Float> FACING = SynchedEntityData.defineId(SuitCarrierEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> HEADROOM = SynchedEntityData.defineId(SuitCarrierEntity.class, EntityDataSerializers.FLOAT);

	private UUID owner;
	/** Home to this platform; null = to its owner. */
	private BlockPos dock;
	/** The pieces have left: never give them out again. */
	private boolean emptied;
	private SoloFlight flight;
	private Marker aim;
	private int flown, lingers;

	public SuitCarrierEntity(EntityType<? extends SuitCarrierEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	/**
	 * {@code pieces} (all four, stamped) set off from where the suit stands ({@code feet}); {@code dock} null = to its owner. {@code away}: it is in
	 * its unit, or out of sight, already.
	 */
	public static SuitCarrierEntity send(ServerLevel level, UUID owner, List<ItemStack> pieces, Vec3 feet, float yaw, BlockPos dock, boolean away) {
		SuitCarrierEntity e = new SuitCarrierEntity(IronManEntityTypes.SUIT_CARRIER, level);
		e.owner = owner;
		e.dock = dock == null ? null : dock.immutable();
		for (ItemStack s : pieces) {
			if (s.getItem() instanceof IronManArmorItem a) {
				e.entityData.set(SLOTS[com.projecthero.mod.ironman.item.SuitcaseContents.slotOf(a.getType())], s.copy());
			}
		}
		e.entityData.set(FACING, yaw);
		e.entityData.set(HEADROOM, HulkbusterAssembly.headroomAt(level, feet));
		e.phase(away ? FLY : LEAVE);
		Vec3 at = e.big() ? feet : unitAt(feet, yaw);
		e.moveTo(at.x, at.y, at.z, yaw, 0f);
		level.addFreshEntity(e);
		e.note(level);
		if (!away) {
			IronManSuitUpSounds.playAt(level, feet.x, feet.y + 1, feet.z, IronManSuitUpSounds.SUIT_OPEN, 0.9f, 1.0f);
		}
		return e;
	}

	private static Vec3 unitAt(Vec3 feet, float yaw) {
		return feet.add(Vec3.directionFromRotation(0f, yaw).scale(UNIT_AHEAD)).add(0, UNIT_UP, 0);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		for (EntityDataAccessor<ItemStack> s : SLOTS) {
			builder.define(s, ItemStack.EMPTY);
		}
		builder.define(PHASE, LEAVE);
		builder.define(START, 0L);
		builder.define(FACING, 0f);
		builder.define(HEADROOM, 24f);
	}

	// ------------------------------------------------------------------ what it is

	public ItemStack piece(int i) {
		return entityData.get(SLOTS[i]);
	}

	public String suitId() {
		for (int i = 0; i < 4; i++) {
			if (piece(i).getItem() instanceof IronManArmorItem a) {
				return a.suitId();
			}
		}
		return "";
	}

	/** The Hulkbuster V2 (else a chest unit). */
	public boolean big() {
		return EraThree.HULKBUSTER.equals(suitId());
	}

	public int phase() {
		return entityData.get(PHASE);
	}

	public long start() {
		return entityData.get(START);
	}

	public float facing() {
		return entityData.get(FACING);
	}

	/** The Hulkbuster's clip, or null while there is nothing of it to see. */
	public HulkbusterBuild clip() {
		int ph = phase();
		return !big() || ph == FLY || ph == WAIT ? null
				: new HulkbusterBuild(ph == LEAVE ? HulkbusterBuild.DOWN : HulkbusterBuild.UP, start(), start() + 1, facing(), true, entityData.get(HEADROOM));
	}

	/** The nanotech suit round its unit: 1 all of it, 0 none. {@code now} = game time and partial tick. */
	public float suit(double now) {
		double t = now - start();
		return switch (phase()) {
			case LEAVE -> (float) Math.max(0, Math.min(1, 1 - t / FOLD_TICKS));
			case JOIN -> (float) Math.max(0, Math.min(1, t / GROW_TICKS));
			case DONE -> 1f;
			default -> 0f;
		};
	}

	public UUID ownerId() {
		return owner;
	}

	public BlockPos dock() {
		return dock;
	}

	private void phase(int ph) {
		entityData.set(PHASE, ph);
		entityData.set(START, level().getGameTime());
		flight = null;
		flown = 0;
	}

	private long age() {
		return level().getGameTime() - start();
	}

	private List<ItemStack> takeAll() {
		List<ItemStack> out = new ArrayList<>();
		if (!emptied) {
			emptied = true;
			for (int i = 0; i < 4; i++) {
				out.add(piece(i).copy());
			}
			if (level() instanceof ServerLevel sl) {
				SuitSpots.get(sl.getServer()).remove(getUUID());
			}
		}
		return out;
	}

	private void note(ServerLevel level) {
		if (!emptied && owner != null) {
			String id = suitId();
			ItemStack chest = piece(1);
			SuitSpots.get(level.getServer()).put(new SuitSpots.Spot(getUUID(), owner, id, GlobalPos.of(level.dimension(), blockPosition()),
					SuitStatus.share(IronManEnergy.stackEnergy(chest, id), IronManEnergy.capacity(id)), SuitStatus.share(IronManEnergy.stackIntegrity(chest, id), IronManEnergy.maxIntegrity(id)),
					true, Optional.ofNullable(dock)));
		}
	}

	// ------------------------------------------------------------------ every tick

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		if (phase() == DONE) {
			if (--lingers <= 0) {
				finishOff(level);
			}
			return;
		}
		if (suitId().isEmpty() || emptied) {
			discard();
			return;
		}
		ServerPlayer p = StarboundCall.owner(level.getServer(), owner);
		if (tickCount % 20 == 1) {
			note(level);
			if (p != null) {
				SentryLend.ticket(level, blockPosition());
			}
		}
		switch (phase()) {
			case LEAVE -> {
				if (big() ? clip().over(level.getGameTime()) : age() >= FOLD_TICKS) {
					phase(FLY);
				}
			}
			case FLY -> {
				if (dock == null && !with(p)) {
					waitFor(level);
				} else if (big()) {
					cross(level, p);
				} else {
					fly(level, p);
				}
			}
			case JOIN -> {
				if (big() ? clip().over(level.getGameTime()) : age() >= GROW_TICKS) {
					rack(level);
				}
			}
			default -> {
				if (with(p) && age() > 20) {
					phase(FLY); // they are back
				}
			}
		}
	}

	/** Are they where it can come to them? */
	private boolean with(ServerPlayer p) {
		return p != null && p.isAlive() && !p.isSpectator() && p.level() == level();
	}

	/** Its owner died, left or went through a portal: the unit hangs there; the Hulkbuster stands together where it was. */
	private void waitFor(ServerLevel level) {
		if (big()) {
			standHere(level, position());
		} else {
			phase(WAIT);
		}
	}

	private void standHere(ServerLevel level, Vec3 at) {
		String id = suitId();
		float integrity = IronManEnergy.stackIntegrity(piece(1), id);
		IronManSentryEntity s = IronManSentryEntity.standInCrate(level, owner, id, takeAll(), at, facing(), integrity);
		s.setCrated(false);
		s.recordPosition(level);
		discard();
	}

	// ------------------------------------------------------------------ the unit

	private void fly(ServerLevel level, ServerPlayer p) {
		Entity to;
		Vec3 hand;
		if (dock == null) {
			to = p;
			hand = unitAt(p.position(), p.yBodyRot);
		} else {
			if (flown % 40 == 0) {
				SentryLend.ticket(level, dock);
			}
			if (aim == null) {
				aim = new Marker(EntityType.MARKER, level); // (only a place to fly to: it never enters the world)
			}
			hand = unitAt(level.isLoaded(dock) ? EveryMark.stage(level, dock, suitId()) : Vec3.atBottomCenterOf(dock.above()), dockYaw(level));
			aim.setPos(hand.x, hand.y - 0.3, hand.z);
			to = aim;
		}
		flown++;
		if (flight == null) {
			flight = SoloFlight.from(level, to, position(), List.of());
			if (flight == null) {
				return; // (no room at all: again next tick)
			}
			IronManSounds.playAt(level, getX(), getY(), getZ(), IronManSounds.THRUSTER, 0.5f, 1.7f);
		}
		flight.askForLand(to);
		flight.look(to, hand);
		double speed = Math.min(SPEED, 0.35 + flown * 0.06);
		double left = position().distanceTo(hand);
		speed = Math.min(speed, Math.max(0.35, left * 0.45)); // it eases in
		Vec3 was = position(), at = flight.direct() ? flight.straight(speed) : flight.follow(to, speed);
		if (at.distanceToSqr(was) > 1e-4) {
			setYRot((float) Math.toDegrees(Math.atan2(-(at.x - was.x), at.z - was.z)));
		}
		setPos(at.x, at.y, at.z);
		if (at.distanceTo(hand) < 0.4 || flight.direct() && at.distanceTo(flight.target()) < 0.05) {
			if (dock == null) {
				give(level, p);
			} else if (level.isPositionEntityTicking(dock)) {
				arrive(level);
			}
		} else if (dock != null && flight.waiting() && flown > LAND_TICKS && p != null) {
			dock = null; // no way in there: to its owner instead
			phase(FLY);
		}
	}

	/** On his chest: out it grows. With another suit on or another unit there it goes into his pack. */
	private void give(ServerLevel level, ServerPlayer p) {
		String id = suitId();
		List<ItemStack> pieces = takeAll();
		if (EraFour.nano(id) && TonyStark.hasPower(p) && !EraFourUnit.has(p) && !NanoUnit.has(p)) {
			EraFourUnit.put(p, pieces);
			EraFourUnit.unfold(p);
		} else {
			pieces.forEach(s -> IronManSuitUpManager.giveBack(p, s));
		}
		discard();
	}

	// ------------------------------------------------------------------ the big pieces

	/** High over everything: seen from nowhere, only its time passes. */
	private void cross(ServerLevel level, ServerPlayer p) {
		Vec3 to = dock == null ? p.position() : Vec3.atBottomCenterOf(dock.above());
		if (dock != null && flown % 40 == 0) {
			SentryLend.ticket(level, dock);
		}
		if (++flown < Math.min(160, 6 + to.distanceTo(position()) / SPEED)) {
			return;
		}
		if (dock != null) {
			if (IronManSentryEntity.landReady(level, to)) {
				arrive(level);
			} else if (flown > LAND_TICKS + 160) {
				standHere(level, position());
			}
			return;
		}
		if (IronManArmor.wearingAnyIronMan(p) || IronManSuitUpManager.inTransition(p)) {
			standHere(level, position());
			return;
		}
		String id = suitId();
		if (HulkbusterAssembly.room(p) != null) {
			float energy = IronManEnergy.stackEnergy(piece(1), id), integrity = IronManEnergy.stackIntegrity(piece(1), id);
			HulkbusterUplink.onto(p, takeAll(), energy, integrity);
			discard();
			return;
		}
		Vec3 spot = HulkbusterCall.openSpot(p, level);
		HulkbusterAssembly.noRoom(p);
		standHere(level, spot == null ? position() : spot);
	}

	// ------------------------------------------------------------------ home

	private float dockYaw(ServerLevel level) {
		if (level.isLoaded(dock)) {
			var st = level.getBlockState(dock);
			if (st.hasProperty(IronManSuitPlatformBlock.FACING)) {
				return st.getValue(IronManSuitPlatformBlock.FACING).toYRot();
			}
		}
		return getYRot();
	}

	/** At its platform. Taken meanwhile: another one, else back to its owner. */
	private void arrive(ServerLevel level) {
		if (!SentrySendHome.takes(level, dock, owner, suitId())) {
			BlockPos other = SentrySendHome.dockFor(level, owner, suitId(), blockPosition());
			ServerPlayer p = StarboundCall.owner(level.getServer(), owner);
			if (p != null && other == null) {
				SentrySendHome.tell(p, "no_platform", suitId());
			}
			if (other == null && big()) {
				standHere(level, HulkbusterAssembly.fitsAt(level, position()) ? position() : position().add(0, 1, 0));
				return;
			}
			dock = other;
			phase(FLY);
			return;
		}
		Vec3 feet = EveryMark.stage(level, dock, suitId());
		float yaw = dockYaw(level);
		entityData.set(FACING, yaw);
		entityData.set(HEADROOM, HulkbusterAssembly.headroomAt(level, feet));
		Vec3 at = big() ? feet : unitAt(feet, yaw);
		moveTo(at.x, at.y, at.z, yaw, 0f);
		phase(JOIN);
	}

	private void rack(ServerLevel level) {
		if (level.getBlockEntity(dock) instanceof IronManSuitPlatformBlockEntity && SentrySendHome.takes(level, dock, owner, suitId())) {
			List<ItemStack> pieces = takeAll();
			IronManPlatformReturn.depositNow(level.getServer(), owner, GlobalPos.of(level.dimension(), dock), pieces);
			IronManSounds.playAt(level, getX(), getY(), getZ(), IronManSounds.CLAMP, 0.9f, 0.8f);
			entityData.set(PHASE, DONE); // (not its clock: the last picture stays)
			lingers = DONE_TICKS;
		} else {
			arrive(level);
		}
	}

	private void finishOff(ServerLevel level) {
		if (!emptied) { // (saved in its very last moment)
			phase(FLY);
			return;
		}
		discard();
	}

	// ------------------------------------------------------------------ an entity like few others

	@Override
	public void remove(RemovalReason reason) {
		if (level() instanceof ServerLevel sl) {
			if (reason.shouldDestroy()) {
				for (ItemStack s : takeAll()) { // killed by a command, or out of the world: never lost
					sl.addFreshEntity(new ItemEntity(sl, getX(), Math.max(getY(), sl.getMinBuildHeight() + 1), getZ(), s));
				}
				SuitSpots.get(sl.getServer()).remove(getUUID());
			} else {
				note(sl);
			}
		}
		super.remove(reason);
	}

	@Override
	public boolean shouldBeSaved() {
		return !emptied && super.shouldBeSaved();
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		return false;
	}

	@Override
	public boolean isPickable() {
		return false;
	}

	@Override
	public boolean canUsePortal(boolean allowPassengers) {
		return false;
	}

	@Override
	public boolean isInvulnerable() {
		return true;
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 160 * 160;
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
		ListTag list = tag.getList("Pieces", Tag.TAG_COMPOUND);
		for (int i = 0; i < 4 && i < list.size(); i++) {
			entityData.set(SLOTS[i], ItemStack.parseOptional(registryAccess(), list.getCompound(i)));
		}
		owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
		dock = tag.contains("Dock") ? BlockPos.of(tag.getLong("Dock")) : null;
		entityData.set(FACING, tag.getFloat("Facing"));
		int ph = tag.getInt("Phase");
		phase(ph == DONE ? FLY : ph);
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
		ListTag list = new ListTag();
		for (int i = 0; i < 4; i++) {
			list.add(piece(i).isEmpty() ? new CompoundTag() : piece(i).save(registryAccess()));
		}
		tag.put("Pieces", list);
		if (owner != null) {
			tag.putUUID("Owner", owner);
		}
		if (dock != null) {
			tag.putLong("Dock", dock.asLong());
		}
		tag.putFloat("Facing", facing());
		tag.putInt("Phase", phase());
	}

	/** Is it {@code p}'s? */
	public boolean isOwner(Player p) {
		return p.getUUID().equals(owner);
	}
}
