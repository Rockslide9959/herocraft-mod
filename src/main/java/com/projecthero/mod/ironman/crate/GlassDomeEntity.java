package com.projecthero.mod.ironman.crate;

import java.util.UUID;

import com.projecthero.mod.ironman.ability.era1.EraOneEject;
import com.projecthero.mod.ironman.entity.IronManEntityTypes;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user: "when ejecting from the suit make the bowl on the head fall off the player forwards instead and then it gets put
 * back on when going back inside the armour"): the Mk IV Hydro's glass dome while it is OFF the head. It is only ever a visible
 * part of the suit, never an item: the helmet stack keeps its dome the whole time, this entity just draws the {@code glass_dome}
 * cube of {@code geo/mark_4.geo.json} somewhere else ({@code client.ironman.GlassDomeRenderer}).
 *
 * <ul>
 *   <li><b>Falling</b> ({@link #fallFrom}): the dome has tipped forwards on the wearer's head ({@link EraOneEject#DOME_TIP_DEG});
 *       it lets go from exactly that pose and drops off the front of the head with a little forward drift, rolling onto its face,
 *       a small glassy bounce or two, then settles on the ground in front of the suit.</li>
 *   <li><b>Lying</b>: once the wearer is shot out, the {@link StandingSuitEntity} adopts it ({@link #linkTo}) and it stays there.
 *       It is not saved: the standing suit remembers where its dome lies and lays a fresh one there after a reload, and it vanishes
 *       with the standing suit (packed into a crate, dropped, climbed into).</li>
 *   <li><b>Rising</b> ({@link #beginRise}): the climb in is done -- the dome lifts off the ground and seats back onto the wearer's
 *       head over {@link EraOneEject#DOME_ON_TICKS}; the client flies it to the head's live pose, and the worn helmet shows its own
 *       dome again the frame this one is seated ({@link #seated}).</li>
 * </ul>
 */
public class GlassDomeEntity extends Entity {
	/** The dome's centre above the entity's feet when it lies on its face (half its 10 px depth at the player scale). */
	public static final double HALF = 0.29;
	/** The player model's scale (the dome is drawn at the size it has on the head). */
	public static final float PLAYER_SCALE = 0.9375f;
	/** Head pivot above the feet (24 px) and the dome's centre above the pivot (4.2 px: the cube is y 23.4..33), unscaled blocks. */
	public static final double PIVOT_Y = 24.0 / 16.0;
	public static final double CENTRE_ABOVE_PIVOT = 4.2 / 16.0;
	/** The dome's front rim (the hinge it tips on), relative to the head pivot: 5 px forward, 0.6 px down. */
	public static final double RIM_FWD = 5.0 / 16.0;
	public static final double RIM_UP = -0.6 / 16.0;
	/** It ends up lying on its face: tipped forward 90 degrees. */
	public static final float LYING_PITCH = 90f;

	private static final double GRAVITY = 0.06;
	private static final double WET_GRAVITY = 0.015;
	/** The forward push as it drops off the front of the head (blocks / tick). */
	private static final double DRIFT = 0.09;
	/** It times out if no standing suit ever adopts it (the eject never came). */
	private static final int UNCLAIMED_TICKS = EraOneEject.DOME_OFF_TICKS + 60;

	private static final EntityDataAccessor<ItemStack> HELMET = SynchedEntityData.defineId(GlassDomeEntity.class, EntityDataSerializers.ITEM_STACK);
	private static final EntityDataAccessor<Float> YAW = SynchedEntityData.defineId(GlassDomeEntity.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> PITCH = SynchedEntityData.defineId(GlassDomeEntity.class, EntityDataSerializers.FLOAT);
	/** The player it is falling off / rising onto (entity id), -1 while it just lies there. */
	private static final EntityDataAccessor<Integer> BOUND = SynchedEntityData.defineId(GlassDomeEntity.class, EntityDataSerializers.INT);
	/** Ticks into the rise back onto the head, -1 when not rising. */
	private static final EntityDataAccessor<Integer> RISE = SynchedEntityData.defineId(GlassDomeEntity.class, EntityDataSerializers.INT);

	/** Client: last tick's pitch / rise (render interpolation). */
	public float pitchO;
	public int riseO = -1;

	private UUID owner;
	private UUID stand;
	private boolean landed;
	private int bounces;
	private float pitchVel;

	public GlassDomeEntity(EntityType<? extends GlassDomeEntity> type, Level level) {
		super(type, level);
	}

	/** The dome lets go of {@code p}'s head (tipped forwards {@link EraOneEject#DOME_TIP_DEG}) and drops off the front. */
	public static GlassDomeEntity fallFrom(ServerPlayer p, ItemStack helmet) {
		GlassDomeEntity d = new GlassDomeEntity(IronManEntityTypes.GLASS_DOME, p.serverLevel());
		float yaw = p.getYHeadRot();
		float pitch = p.getXRot();
		Vec3 c = headCentre(p.position(), yaw, pitch, EraOneEject.DOME_TIP_DEG);
		d.moveTo(c.x, c.y - HALF, c.z, yaw, 0f);
		d.entityData.set(HELMET, helmet.copyWithCount(1));
		d.entityData.set(YAW, yaw);
		d.entityData.set(PITCH, pitch + EraOneEject.DOME_TIP_DEG);
		d.pitchO = pitch + EraOneEject.DOME_TIP_DEG;
		d.entityData.set(BOUND, p.getId());
		d.owner = p.getUUID();
		Vec3 fwd = Vec3.directionFromRotation(0f, yaw);
		d.setDeltaMovement(fwd.x * DRIFT, 0.04, fwd.z * DRIFT);
		d.pitchVel = 9f;
		p.serverLevel().addFreshEntity(d);
		return d;
	}

	/** A dome already lying on its face at {@code centre} (the standing suit laying it back after a reload). */
	public static GlassDomeEntity lying(ServerLevel level, Vec3 centre, float yaw, ItemStack helmet, StandingSuitEntity stand) {
		GlassDomeEntity d = new GlassDomeEntity(IronManEntityTypes.GLASS_DOME, level);
		d.moveTo(centre.x, centre.y - HALF, centre.z, yaw, 0f);
		d.entityData.set(HELMET, helmet.copyWithCount(1));
		d.entityData.set(YAW, yaw);
		d.entityData.set(PITCH, LYING_PITCH);
		d.pitchO = LYING_PITCH;
		d.landed = true;
		d.owner = stand.ownerId();
		d.stand = stand.getUUID();
		level.addFreshEntity(d);
		return d;
	}

	/**
	 * Where the dome's centre is on a head at {@code feet}, looking {@code yaw} / {@code pitch}, tipped forward {@code tipDeg} on its
	 * front rim (0 = sealed). Shared by the server (the drop starts here) and the client (the rise ends here): player scale.
	 */
	public static Vec3 headCentre(Vec3 feet, float yaw, float pitch, float tipDeg) {
		// the head's frame: f forward, u up, from the neck pivot; the tip turns about the front rim, then the head's own pitch
		double f = -RIM_FWD, u = CENTRE_ABOVE_PIVOT - RIM_UP;
		double a = Math.toRadians(tipDeg);
		double f1 = f * Math.cos(a) + u * Math.sin(a) + RIM_FWD;
		double u1 = -f * Math.sin(a) + u * Math.cos(a) + RIM_UP;
		double b = Math.toRadians(pitch);
		double f2 = f1 * Math.cos(b) + u1 * Math.sin(b);
		double u2 = -f1 * Math.sin(b) + u1 * Math.cos(b);
		Vec3 fwd = Vec3.directionFromRotation(0f, yaw);
		double s = PLAYER_SCALE;
		return new Vec3(feet.x + fwd.x * f2 * s, feet.y + (PIVOT_Y + u2) * s, feet.z + fwd.z * f2 * s);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(HELMET, ItemStack.EMPTY);
		builder.define(YAW, 0f);
		builder.define(PITCH, 0f);
		builder.define(BOUND, -1);
		builder.define(RISE, -1);
	}

	// ------------------------------------------------------------------ data

	public ItemStack helmet() {
		return entityData.get(HELMET);
	}

	public float domeYaw() {
		return entityData.get(YAW);
	}

	public float domePitch() {
		return entityData.get(PITCH);
	}

	public int boundId() {
		return entityData.get(BOUND);
	}

	public int riseTick() {
		return entityData.get(RISE);
	}

	public boolean rising() {
		return riseTick() >= 0;
	}

	/** Falling off a head (not yet adopted by a standing suit). */
	public boolean falling() {
		return !rising() && boundId() >= 0;
	}

	public boolean landed() {
		return landed;
	}

	public UUID ownerId() {
		return owner;
	}

	public UUID standId() {
		return stand;
	}

	/** 0..1 of the way back onto the head ({@code partial} into the tick), -1 when not rising. */
	public float riseProgress(float partial) {
		int r = riseTick();
		if (r < 0) {
			return -1f;
		}
		float from = riseO < 0 ? r : riseO;
		return Mth.clamp(Mth.lerp(partial, from, r) / EraOneEject.DOME_ON_TICKS, 0f, 1f);
	}

	/** Back on the head: the worn helmet draws its own dome from now on (this one is no longer drawn). */
	public boolean seated(float partial) {
		return riseProgress(partial) >= 1f;
	}

	/** Is this dome on its way off / onto {@code p}'s head (so the worn helmet must not draw its own)? */
	public boolean carriedFor(Player p, float partial) {
		return boundId() == p.getId() && !isRemoved() && !seated(partial);
	}

	// ------------------------------------------------------------------ control (server)

	/** The standing suit takes it over: it lies there until the climb in. */
	public void linkTo(StandingSuitEntity s) {
		stand = s.getUUID();
		if (!rising()) {
			entityData.set(BOUND, -1);
		}
	}

	/** The climb in is done: up off the ground and back onto {@code p}'s head over {@link EraOneEject#DOME_ON_TICKS}. */
	public void beginRise(ServerPlayer p) {
		stand = null;
		owner = p.getUUID();
		entityData.set(BOUND, p.getId());
		entityData.set(RISE, 0);
		setDeltaMovement(Vec3.ZERO);
		level().playSound(null, getX(), getY() + HALF, getZ(), SoundEvents.GLASS_HIT, SoundSource.PLAYERS, 0.6f, 1.4f);
	}

	// ------------------------------------------------------------------ tick

	@Override
	public void tick() {
		pitchO = domePitch();
		riseO = riseTick();
		super.tick();
		if (!(level() instanceof ServerLevel sl)) {
			return;
		}
		int r = riseTick();
		if (r >= 0) {
			Entity p = sl.getEntity(boundId());
			if (r >= EraOneEject.DOME_ON_TICKS || !(p instanceof ServerPlayer sp) || !sp.isAlive()) {
				discard(); // seated (the worn helmet has it again) -- or the wearer is gone
				return;
			}
			entityData.set(RISE, r + 1);
			return;
		}
		if (stand != null) {
			Entity s = sl.getEntity(stand);
			if (!(s instanceof StandingSuitEntity) || !s.isAlive()) {
				discard(); // the standing suit went (packed, dropped, unloaded): the dome goes with it
				return;
			}
		} else if (tickCount > UNCLAIMED_TICKS) {
			discard(); // never adopted: the eject didn't happen (the wearer died / the suit came off another way)
			return;
		}
		if (!landed) {
			tickFall(sl);
		}
	}

	private void tickFall(ServerLevel sl) {
		boolean wet = isInWater();
		Vec3 v = getDeltaMovement().add(0, -(wet ? WET_GRAVITY : GRAVITY), 0);
		if (wet) {
			v = v.multiply(0.8, 0.8, 0.8);
		}
		move(MoverType.SELF, v);
		float pitch = domePitch();
		if (verticalCollisionBelow || onGround()) {
			if (v.y < -0.12 && bounces < 3) {
				// a little glassy bounce: up a bit, the drift halved, it rocks back on its face
				bounces++;
				setDeltaMovement(v.x * 0.5, -v.y * 0.35, v.z * 0.5);
				pitchVel = -7f / bounces;
				sl.playSound(null, getX(), getY(), getZ(), SoundEvents.GLASS_HIT, SoundSource.PLAYERS, 0.7f / bounces, 1.3f + 0.15f * bounces);
			} else {
				setDeltaMovement(Vec3.ZERO);
				landed = true;
				pitchVel = 0f;
				entityData.set(PITCH, LYING_PITCH);
				sl.playSound(null, getX(), getY(), getZ(), SoundEvents.GLASS_STEP, SoundSource.PLAYERS, 0.6f, 1.4f);
				return;
			}
		} else {
			setDeltaMovement(v.x * 0.97, v.y, v.z * 0.97);
		}
		// it rolls forward onto its face as it drops; a bounce rocks it back a little, then it settles flat
		pitchVel += (LYING_PITCH - pitch) * 0.12f;
		pitchVel *= 0.75f;
		entityData.set(PITCH, Mth.clamp(pitch + pitchVel, -120f, LYING_PITCH + 15f));
	}

	// ------------------------------------------------------------------ entity basics

	@Override
	public boolean shouldBeSaved() {
		return false; // the standing suit lays it again after a reload (it remembers where)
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
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
	}
}
