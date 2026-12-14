package com.projecthero.mod.asta.entity;

import com.projecthero.mod.asta.AstaItems;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7 rework: an anti-magic slash, drawn as a solid curved blade of black with a coloured edge ({@code AstaSlashRenderer}). Two kinds:
 * <ul>
 *   <li>{@link #SWEEP}: the trail of a swing, standing where he swung. It sweeps open across its arc in {@code sweep} ticks (the same
 *   ticks as the arm's swing), then fades.</li>
 *   <li>{@link #WAVE}: a flying crescent; {@code AstaMoves} moves it every tick and does the hitting.</li>
 * </ul>
 * Only a picture: it hits nothing itself, is never saved and ends after {@code life} ticks. Its facing is its yaw and pitch; {@code roll}
 * turns the cut's plane about that facing (0 a flat cut from his right to his left, -90 top to bottom, 180 left to right).
 */
public class AstaSlash extends Entity {
	public static final byte SWEEP = 0, WAVE = 1;
	private static final EntityDataAccessor<Integer> CORE = SynchedEntityData.defineId(AstaSlash.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> EDGE = SynchedEntityData.defineId(AstaSlash.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> RADIUS = SynchedEntityData.defineId(AstaSlash.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> ARC = SynchedEntityData.defineId(AstaSlash.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> ROLL = SynchedEntityData.defineId(AstaSlash.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Float> THICK = SynchedEntityData.defineId(AstaSlash.class, EntityDataSerializers.FLOAT);
	private static final EntityDataAccessor<Byte> KIND = SynchedEntityData.defineId(AstaSlash.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(AstaSlash.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> SWEEP_TICKS = SynchedEntityData.defineId(AstaSlash.class, EntityDataSerializers.INT);

	public AstaSlash(EntityType<? extends AstaSlash> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	/**
	 * Spawns one. {@code arc}: half the cut's sweep, degrees. {@code radius}: blocks from the middle to the blade. {@code thick}: the blade's
	 * widest, blocks.
	 */
	public static AstaSlash spawn(ServerLevel level, byte kind, Vec3 at, float yaw, float pitch, float roll, float radius, float arc, float thick,
			int core, int edge, int sweep, int life) {
		AstaSlash s = new AstaSlash(AstaItems.SLASH, level);
		s.moveTo(at.x, at.y, at.z, yaw, pitch);
		s.entityData.set(KIND, kind);
		s.entityData.set(ROLL, roll);
		s.entityData.set(RADIUS, radius);
		s.entityData.set(ARC, arc);
		s.entityData.set(THICK, thick);
		s.entityData.set(CORE, core);
		s.entityData.set(EDGE, edge);
		s.entityData.set(SWEEP_TICKS, Math.max(1, sweep));
		s.entityData.set(LIFE, life);
		level.addFreshEntity(s);
		return s;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(CORE, 0x101014);
		b.define(EDGE, 0xF2F0E8);
		b.define(RADIUS, 2.5f);
		b.define(ARC, 70f);
		b.define(ROLL, 0f);
		b.define(THICK, 0.5f);
		b.define(KIND, SWEEP);
		b.define(LIFE, 8);
		b.define(SWEEP_TICKS, 3);
	}

	@Override
	public void tick() {
		super.tick();
		if (!level().isClientSide && tickCount > life() + 1) {
			discard();
		}
	}

	/** Moved by its wave every tick (the client lerps between). */
	public void follow(Vec3 at, Vec3 dir) {
		float yaw = (float) (Math.atan2(dir.z, dir.x) * (180.0 / Math.PI)) - 90f;
		float pitch = (float) (-Math.atan2(dir.y, Math.sqrt(dir.x * dir.x + dir.z * dir.z)) * (180.0 / Math.PI));
		moveTo(at.x, at.y, at.z, yaw, pitch);
	}

	/** Keeps a wave alive while it flies (its life restarts the fade clock at the end). */
	public void extend(int life) {
		entityData.set(LIFE, Math.max(life(), life));
	}

	/** Fades out over the next {@code ticks} (its wave hit a wall or ran out). */
	public void endIn(int ticks) {
		entityData.set(LIFE, Math.min(life(), tickCount + ticks));
	}

	public int core() {
		return entityData.get(CORE);
	}

	public int edge() {
		return entityData.get(EDGE);
	}

	public float radius() {
		return entityData.get(RADIUS);
	}

	public float arc() {
		return entityData.get(ARC);
	}

	public float roll() {
		return entityData.get(ROLL);
	}

	public float thick() {
		return entityData.get(THICK);
	}

	public byte kind() {
		return entityData.get(KIND);
	}

	public int life() {
		return entityData.get(LIFE);
	}

	public int sweep() {
		return entityData.get(SWEEP_TICKS);
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	public boolean isPickable() {
		return false;
	}

	@Override
	public boolean isAttackable() {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double d) {
		return d < 96.0 * 96.0;
	}
}
