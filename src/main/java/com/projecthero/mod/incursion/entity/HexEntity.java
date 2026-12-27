package com.projecthero.mod.incursion.entity;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import com.projecthero.mod.doctordoom.DoomFx;
import com.projecthero.mod.event.boss.BossTargets;
import com.projecthero.mod.incursion.IncursionItems;
import com.projecthero.mod.incursion.latveria.LatveriaGuard;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11: Doom's magic where it stands by itself: a green portal somebody steps through ({@link #GATE}) or his men come out of
 * ({@link #DOOR}), one that opens in the floor ({@link #HOLE}, {@link #FLOOR}), his Dark Cloud ({@link #CLOUD}: slows, hurts, bursts when its
 * bright core is hit) and his Rot ({@link #ROT}: eats the floor, which grows back). Never saved. Drawn by {@code HexEntityRenderer}.
 */
public class HexEntity extends Entity {
	public static final int GATE = 0, DOOR = 1, HOLE = 2, FLOOR = 3, CLOUD = 4, ROT = 5, MARK = 6;
	/** {@link #MARK}: only a ring that closes: here something comes down ({@link #life} ticks from now). Ticks before each begins to do something: */
	public static final int OPENS = 16, HOLE_OPENS = 24, CLOUD_CLOSES = 26, ROT_EATS = 32;
	public static final double CLOUD_RADIUS = 5, ROT_RADIUS = 4;
	private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(HexEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> LIFE = SynchedEntityData.defineId(HexEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(HexEntity.class, EntityDataSerializers.FLOAT);
	private UUID owner;
	private int core = 3;
	/** What happens to whoever steps in. */
	private Consumer<Entity> through;
	private final Set<UUID> gone = new HashSet<>();
	private final java.util.Map<BlockPos, BlockState> eaten = new java.util.LinkedHashMap<>();

	public HexEntity(EntityType<? extends HexEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	/** {@code life} ticks from opening to gone; {@code size} = the radius. */
	public static HexEntity open(ServerLevel level, int kind, Vec3 at, float yaw, float size, int life, Entity owner) {
		HexEntity e = IncursionItems.HEX.create(level);
		if (e == null) {
			return null;
		}
		e.entityData.set(KIND, kind);
		e.entityData.set(LIFE, life);
		e.entityData.set(SIZE, size);
		e.owner = owner == null ? null : owner.getUUID();
		e.moveTo(at.x, at.y, at.z, yaw, 0);
		e.refreshDimensions();
		level.addFreshEntity(e);
		DoomFx.sound(level, at, kind == CLOUD || kind == ROT ? SoundEvents.SOUL_ESCAPE.value() : kind == MARK ? SoundEvents.BEACON_ACTIVATE : SoundEvents.END_PORTAL_SPAWN, kind == GATE ? 0.7f : 0.45f, kind == CLOUD ? 0.5f : 1.3f);
		return e;
	}

	private static final EntityDataAccessor<Integer> TINT = SynchedEntityData.defineId(HexEntity.class, EntityDataSerializers.INT);

	/** {@link #MARK}: its colour. */
	public HexEntity tint(int rgb) {
		entityData.set(TINT, rgb);
		return this;
	}

	public int tint() {
		return entityData.get(TINT);
	}

	public HexEntity into(Consumer<Entity> r) {
		through = r;
		return this;
	}

	public int kind() {
		return entityData.get(KIND);
	}

	public int life() {
		return entityData.get(LIFE);
	}

	public float size() {
		return entityData.get(SIZE);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(TINT, 0x20FF40).define(KIND, GATE).define(LIFE, 100).define(SIZE, 1.6f);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (KIND.equals(key) || SIZE.equals(key)) {
			refreshDimensions();
		}
	}

	@Override
	public EntityDimensions getDimensions(Pose pose) {
		return kind() == CLOUD ? EntityDimensions.fixed(1.5f, 1.5f) : EntityDimensions.fixed(0.4f, 0.4f);
	}

	/** The cloud's core floats at the height of a chest. */
	public Vec3 core() {
		return position().add(0, 0.75, 0);
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) {
			return;
		}
		if (tickCount >= life()) {
			discard();
			return;
		}
		switch (kind()) {
			case GATE -> {
				if (tickCount >= OPENS && through != null) {
					Vec3 n = Vec3.directionFromRotation(0, getYRot()), c = position().add(0, size(), 0);
					for (Entity e : level.getEntities(this, new AABB(c, c).inflate(size()), e -> e instanceof ServerPlayer && !e.isSpectator())) {
						Vec3 d = e.getBoundingBox().getCenter().subtract(c);
						if (Math.abs(d.dot(n)) < 0.75 && d.subtract(n.scale(d.dot(n))).length() < size()) {
							send(e);
						}
					}
				}
			}
			case HOLE -> {
				if (tickCount >= HOLE_OPENS && tickCount < HOLE_OPENS + 5 && through != null) {
					for (LivingEntity e : BossTargets.victims(level, owner(level), new AABB(position(), position()).inflate(size(), 1.2, size()))) {
						if (e.position().subtract(position()).horizontalDistance() < size()) {
							send(e);
						}
					}
				}
			}
			case CLOUD -> cloud(level);
			case ROT -> rot(level);
			default -> {
			}
		}
	}

	private void send(Entity e) {
		if (gone.add(e.getUUID())) {
			through.accept(e);
		}
	}

	private Entity owner(ServerLevel level) {
		return owner == null ? null : level.getEntity(owner);
	}

	private void cloud(ServerLevel level) {
		if (tickCount < CLOUD_CLOSES || tickCount > life() - 10) {
			return;
		}
		for (LivingEntity e : BossTargets.victims(level, owner(level), new AABB(position(), position()).inflate(size()))) {
			if (e.position().subtract(position()).horizontalDistance() > size()) {
				continue;
			}
			e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 12, 3, false, false));
			if (tickCount % 20 == 0) {
				HeliodorEntity.strike(e, damageSources().indirectMagic(this, owner(level)), 4);
			}
		}
	}

	/** Its core was hit. */
	private void burst(ServerLevel level) {
		DoomFx.forced(level, DoomFx.GREEN_BIG, core(), 40, 1.6, 0.1);
		DoomFx.forced(level, ParticleTypes.LARGE_SMOKE, core(), 50, 2.2, 0.12);
		DoomFx.sound(level, core(), SoundEvents.GENERIC_EXPLODE.value(), 1, 1.5f);
		discard();
	}

	private void rot(ServerLevel level) {
		if (tickCount == ROT_EATS) {
			eat(level);
		}
		if (tickCount >= ROT_EATS && tickCount % 20 == 0 && tickCount < life() - 12) {
			for (LivingEntity e : BossTargets.victims(level, owner(level), new AABB(position(), position()).inflate(size(), 5, size()))) {
				if (e.position().subtract(position()).horizontalDistance() < size() + 0.3 && e.getY() < getY() + 0.6) {
					HeliodorEntity.strike(e, damageSources().indirectMagic(this, owner(level)), 6);
				}
			}
		}
	}

	/** The floor goes, three deep, as far as it is ours to take. */
	private void eat(ServerLevel level) {
		BlockPos c = BlockPos.containing(position()).below();
		int r = (int) Math.ceil(size());
		DoomFx.sound(level, position(), SoundEvents.WITHER_BREAK_BLOCK, 0.7f, 0.7f);
		LatveriaGuard.allowed(() -> {
			for (int x = -r; x <= r; x++) {
				for (int z = -r; z <= r; z++) {
					double d = Math.sqrt(x * x + z * z);
					for (int y = 0; y < 3 && d + y * 0.8 < size(); y++) {
						BlockPos p = c.offset(x, -y, z);
						BlockState s = level.getBlockState(p);
						if (!s.isAir() && LatveriaGuard.ours(level, p, s)) {
							eaten.put(p, s);
							level.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
						}
					}
				}
			}
		});
	}

	private void growBack(ServerLevel level) {
		if (eaten.isEmpty()) {
			return;
		}
		LatveriaGuard.allowed(() -> eaten.forEach((p, s) -> {
			if (level.getBlockState(p).canBeReplaced()) {
				level.setBlock(p, s, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			}
		}));
		eaten.clear();
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(position(), position()).inflate(size() + 1, 4, size() + 1))) {
			for (int i = 0; i < 4 && !level.noCollision(e); i++) {
				e.teleportTo(e.getX(), Math.floor(e.getY()) + 1, e.getZ());
			}
		}
	}

	@Override
	public void remove(RemovalReason reason) {
		if (level() instanceof ServerLevel level) {
			growBack(level);
		}
		super.remove(reason);
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (kind() != CLOUD || !(level() instanceof ServerLevel level) || !(source.getEntity() instanceof LivingEntity by) || !BossTargets.isVictim(owner(level), by) || tickCount < CLOUD_CLOSES) {
			return false;
		}
		DoomFx.sound(level, core(), SoundEvents.AMETHYST_CLUSTER_HIT, 1.4f, 0.7f + 0.2f * (3 - core));
		DoomFx.forced(level, DoomFx.GREEN_BIG, core(), 10, 0.5, 0.05);
		if (--core <= 0 || amount >= 12) {
			burst(level);
		}
		return true;
	}

	@Override
	public boolean isPickable() {
		return kind() == CLOUD && !isRemoved();
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double d) {
		return d < 128 * 128;
	}

	@Override
	public AABB getBoundingBoxForCulling() {
		return getBoundingBox().inflate(size() * 1.5 + 1);
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
	}
}
