package com.projecthero.mod.doctordoom.entity;

import java.util.UUID;

import com.projecthero.mod.doctordoom.DoomClockEvent;
import com.projecthero.mod.doctordoom.DoomFx;
import com.projecthero.mod.doctordoom.DoomTuning;
import com.projecthero.mod.doctordoom.DoomVariants;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.7: a tear in reality -- the Doomsday Clock's multiverse rift. A jagged, crackling slit hanging over the ground (drawn by
 * {@code DoomRiftRenderer}, {@link #size} wide). After {@link DoomTuning#RIFT_SPAWN_DELAY} it lets through its payload: a Doombot
 * strike team, or a variant boss. The <b>Great Rift</b> ({@link #great}) is huge and stays until the event ends: Doom comes
 * through it at zero. Nothing about it is solid and it never touches a block.
 */
public class DoomRiftEntity extends Entity {
	private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(DoomRiftEntity.class, EntityDataSerializers.FLOAT);

	private UUID eventId;
	private int bots;
	private String variant = "";
	private boolean spawned, great;
	private int life = DoomTuning.RIFT_LIFE;

	public DoomRiftEntity(EntityType<? extends DoomRiftEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	public static DoomRiftEntity open(ServerLevel level, Vec3 at, float size, UUID eventId, int bots, String variant) {
		DoomRiftEntity r = DoomEntityTypes.RIFT.create(level);
		r.moveTo(at.x, at.y, at.z, level.random.nextFloat() * 360f, 0f);
		r.entityData.set(SIZE, size);
		r.eventId = eventId;
		r.bots = bots;
		r.variant = variant == null ? "" : variant;
		level.addFreshEntity(r);
		DoomFx.sound(level, at, SoundEvents.END_PORTAL_SPAWN, 1.2f, 1.6f);
		DoomFx.forced(level, DoomFx.RIFT_BIG, at.x, at.y + 1.5 * size, at.z, 40, 0.4 * size, 1.2 * size, 0.4 * size, 0.05);
		return r;
	}

	public static DoomRiftEntity great(ServerLevel level, Vec3 at, UUID eventId) {
		DoomRiftEntity r = open(level, at, 4.0f, eventId, 0, "");
		r.great = true;
		r.spawned = true;
		return r;
	}

	/** v0.18.8: how long it stays open (ticks); the incursion rifts and set-piece rifts set their own. */
	public DoomRiftEntity life(int ticks) {
		life = ticks;
		return this;
	}

	/** v0.18.8: closes it now (an incursion sealed or collapsed). */
	public void close(ServerLevel level) {
		float s = size();
		DoomFx.forced(level, DoomFx.RIFT_BIG, getX(), getY() + 1.5 * s, getZ(), 40, 0.4 * s, 1.0 * s, 0.4 * s, 0.1);
		DoomFx.sound(level, position(), SoundEvents.BEACON_DEACTIVATE, 1.5f, 0.6f);
		discard();
	}

	public float size() {
		return entityData.get(SIZE);
	}

	public boolean isGreat() {
		return great;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(SIZE, 1.0f);
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		float s = size();
		if (tickCount % 5 == 0) {
			DoomFx.forced(level, DoomFx.RIFT, getX(), getY() + 1.5 * s, getZ(), (int) (3 * s), 0.3 * s, 1.0 * s, 0.3 * s, 0.02);
			if (level.random.nextInt(4) == 0) {
				DoomFx.forced(level, ParticleTypes.REVERSE_PORTAL, getX(), getY() + 1.5 * s, getZ(), (int) (6 * s), 0.2 * s, 1.0 * s, 0.2 * s, 0.1);
			}
		}
		if (tickCount % 40 == 0) {
			DoomFx.sound(level, position(), SoundEvents.PORTAL_AMBIENT, 0.5f * s, 0.6f);
		}
		if (great) {
			if (eventId != null && tickCount % 100 == 0 && DoomClockEvent.find(level.getServer(), eventId) == null) {
				discard();
			}
			return;
		}
		if (!spawned && tickCount >= DoomTuning.RIFT_SPAWN_DELAY) {
			spawned = true;
			spawnPayload(level);
		}
		if (tickCount > life) {
			DoomFx.forced(level, DoomFx.RIFT_BIG, getX(), getY() + 1.5 * s, getZ(), 20, 0.3, 1.0, 0.3, 0.05);
			discard();
		}
	}

	private void spawnPayload(ServerLevel level) {
		DoomClockEvent e = eventId == null ? null : DoomClockEvent.find(level.getServer(), eventId);
		Vec3 at = position();
		DoomFx.sound(level, at, SoundEvents.WITHER_SHOOT, 1.0f, 0.5f);
		if (!variant.isEmpty()) {
			Mob v = DoomVariants.spawn(level, variant, at, false);
			if (v != null && e != null) {
				e.own(v);
				e.noteVariant(v);
			}
		}
		double gone = e == null ? 0.0 : 1.0 - e.clockFraction();
		for (int i = 0; i < bots; i++) {
			double a = i * Math.PI * 2 / Math.max(1, bots) + random.nextDouble();
			// v0.18.8: strike teams by role -- a Bruiser from day 2, a Sentinel from day 4
			DoombotEntity b = DoombotEntity.spawn(level, at.add(Math.cos(a) * 1.5, 0.5, Math.sin(a) * 1.5), DoombotEntity.roleFor(i, gone));
			if (b != null && e != null) {
				e.own(b);
			}
		}
	}

	@Override
	public boolean isPickable() {
		return false;
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double d) {
		return d < 256 * 256;
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
		eventId = tag.hasUUID("Event") ? tag.getUUID("Event") : null;
		bots = tag.getInt("Bots");
		variant = tag.getString("Variant");
		spawned = tag.getBoolean("Spawned");
		great = tag.getBoolean("Great");
		entityData.set(SIZE, tag.contains("Size") ? tag.getFloat("Size") : 1.0f);
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
		if (eventId != null) {
			tag.putUUID("Event", eventId);
		}
		tag.putInt("Bots", bots);
		tag.putString("Variant", variant);
		tag.putBoolean("Spawned", spawned);
		tag.putBoolean("Great", great);
		tag.putFloat("Size", size());
	}
}
