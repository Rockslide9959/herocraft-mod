package com.projecthero.mod.symbiote.trial;

import java.util.Optional;
import java.util.UUID;

import org.joml.Vector3f;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: a tendril of the last part of the mind trial. It shoots out of the dark, takes hold of the player and pulls. The entity itself is
 * the thick knot on it, an arm's length from them: hit that twice and the tendril tears. The pull is felt on the player's own client
 * ({@code TrialClient}), the way walking is.
 */
public class GripEntity extends Entity {
	/** Ticks it takes to reach the player; and how long a torn one takes to shrink away. */
	public static final int REACH_TICKS = 14, TORN_TICKS = 9;
	public static final int TOUGH = 2;
	private static final EntityDataAccessor<Optional<UUID>> OWNER = SynchedEntityData.defineId(GripEntity.class, EntityDataSerializers.OPTIONAL_UUID);
	private static final EntityDataAccessor<Vector3f> ROOT = SynchedEntityData.defineId(GripEntity.class, EntityDataSerializers.VECTOR3);
	private static final EntityDataAccessor<Integer> DAMAGE = SynchedEntityData.defineId(GripEntity.class, EntityDataSerializers.INT);
	private int lastHit = -100;
	private int torn = -1;
	/** Client: when it tore, in {@link #tickCount}. */
	public int clientTorn = -1;
	/** Client: when it was last hit. */
	public int clientHit = -100;

	public GripEntity(EntityType<? extends GripEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(OWNER, Optional.empty());
		builder.define(ROOT, new Vector3f());
		builder.define(DAMAGE, 0);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (DAMAGE.equals(key) && level().isClientSide()) {
			clientHit = tickCount;
			if (damage() >= TOUGH && clientTorn < 0) {
				clientTorn = tickCount;
			}
		}
	}

	void set(ServerPlayer owner, Vec3 root) {
		entityData.set(OWNER, Optional.of(owner.getUUID()));
		entityData.set(ROOT, root.toVector3f());
		follow(owner);
	}

	public Optional<UUID> ownerId() {
		return entityData.get(OWNER);
	}

	public Vec3 root() {
		return new Vec3(entityData.get(ROOT));
	}

	public int damage() {
		return entityData.get(DAMAGE);
	}

	/** Pulling right now? */
	public boolean holds() {
		return tickCount >= REACH_TICKS && damage() < TOUGH;
	}

	/** The knot sits on the line from the player to where the tendril comes from. */
	void follow(Player p) {
		Vec3 chest = p.position().add(0, 1.05, 0);
		Vec3 out = root().subtract(chest);
		double far = out.length();
		Vec3 at = chest.add(out.scale(Math.min(1.7, far * 0.6) / Math.max(0.01, far)));
		setPos(at.x, at.y - getBbHeight() / 2, at.z);
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			return;
		}
		if (tickCount % 5 == 0 && !SymbioteTrial.live(ownerId().orElse(null), getUUID())) {
			discard();
		} else if (torn >= 0 && ++torn > TORN_TICKS) {
			discard();
		}
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (level().isClientSide() || torn >= 0 || !(source.getEntity() instanceof ServerPlayer p) || !p.getUUID().equals(ownerId().orElse(null))
				|| tickCount - lastHit < 5) {
			return false;
		}
		lastHit = tickCount;
		entityData.set(DAMAGE, damage() + 1);
		boolean tears = damage() >= TOUGH;
		if (tears) {
			torn = 0;
		}
		SymbioteTrial.gripHit(p, this, tears);
		return true;
	}

	@Override
	public boolean isPickable() {
		return !isRemoved() && damage() < TOUGH;
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
	}
}
