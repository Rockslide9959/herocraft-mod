package com.projecthero.mod.dinocharge.entity;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.projecthero.mod.dinocharge.DinoChargeEntities;
import com.projecthero.mod.dinocharge.RangerCombat;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2, Shift+Z: a Ranger's Zord Strike -- a glowing see-through energy Zord in the Ranger's colour (the client draws it
 * from voxel boxes, {@code ZordStrikeRenderer}). Moves and hits on the server; never saved.
 *
 * <ul>
 * <li>T-Rex Stampede / Tricera Rampage: charges ~33 blocks along the Ranger's look, everything in its path takes 28.</li>
 * <li>Para Zord Echo: a travelling sonic wave (not a beam) 28 blocks out, 28 + Slowness and Nausea.</li>
 * <li>Stego Spike Storm: plants itself in front of the Ranger and rains spikes on everything within 8 for 2 s, 28 each.</li>
 * <li>Raptor Pack Hunt: 3 raptors (5 in Super Charge) hunt for 8 s, 28 shared across the pack's bites on each target.</li>
 * </ul>
 * Bosses take at most 15% of their max health from it ({@link RangerCombat#hit} with {@code zord}).
 */
public class ZordStrikeEntity extends Entity {
	public enum Kind {
		TREX, PARA, STEGO, RAPTOR, TRICERA;

		public int life() {
			return switch (this) {
				// v0.18.7 (user): about twice as long on screen, the same damage per target
				case TREX, TRICERA -> 44;
				case PARA -> 32;
				case STEGO -> 88;
				case RAPTOR -> 320;
			};
		}
	}

	/** v0.18.7 balance: 40 (was 28), Super Soldier's ultimate level; Super Charge x1.25 = 50. */
	public static final float DAMAGE = 40f;

	private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(ZordStrikeEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> SUPER = SynchedEntityData.defineId(ZordStrikeEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Integer> OWNER_ID = SynchedEntityData.defineId(ZordStrikeEntity.class, EntityDataSerializers.INT);

	private @Nullable UUID owner;
	private Vec3 dir = new Vec3(0, 0, 1);
	private int age;
	private final Set<UUID> hit = new HashSet<>();
	private final Map<UUID, Float> dealt = new HashMap<>();

	public ZordStrikeEntity(EntityType<? extends ZordStrikeEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	/** Calls the Zord for {@code ranger}; null if it could not be placed. */
	public static @Nullable ZordStrikeEntity summon(ServerPlayer ranger, Kind kind, boolean superCharged) {
		ZordStrikeEntity z = DinoChargeEntities.ZORD_STRIKE.create(ranger.level());
		if (z == null) {
			return null;
		}
		Vec3 look = ranger.getLookAngle();
		Vec3 flat = new Vec3(look.x, 0, look.z);
		flat = flat.lengthSqr() < 1.0e-4 ? new Vec3(0, 0, 1) : flat.normalize();
		z.owner = ranger.getUUID();
		z.dir = kind == Kind.PARA ? look.normalize() : flat;
		z.entityData.set(KIND, kind.ordinal());
		z.entityData.set(SUPER, superCharged);
		z.entityData.set(OWNER_ID, ranger.getId());
		Vec3 at = switch (kind) {
			case STEGO -> ranger.position().add(flat.scale(3));
			case PARA -> ranger.getEyePosition().add(look.scale(1.5)).subtract(0, 0.8, 0);
			default -> ranger.position().subtract(flat.scale(1.5));
		};
		z.moveTo(at.x, at.y, at.z, (float) Math.toDegrees(Math.atan2(-flat.x, flat.z)), 0f);
		ranger.level().addFreshEntity(z);
		return z;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(KIND, 0);
		builder.define(SUPER, false);
		builder.define(OWNER_ID, -1);
	}

	public Kind kind() {
		int i = entityData.get(KIND);
		Kind[] all = Kind.values();
		return all[Math.max(0, Math.min(all.length - 1, i))];
	}

	public boolean superCharged() {
		return entityData.get(SUPER);
	}

	public int ownerEntityId() {
		return entityData.get(OWNER_ID);
	}

	/** Raptors in the pack. */
	public int raptors() {
		return superCharged() ? 5 : 3;
	}

	public int age() {
		return age;
	}

	private @Nullable ServerPlayer ownerPlayer() {
		if (owner == null || !(level() instanceof ServerLevel sl)) {
			return null;
		}
		return sl.getPlayerByUUID(owner) instanceof ServerPlayer sp ? sp : null;
	}

	@Override
	public void tick() {
		super.tick();
		age++;
		if (level().isClientSide()) {
			return;
		}
		ServerPlayer p = ownerPlayer();
		if (p == null || !p.isAlive() || p.level() != level() || age > kind().life()) {
			((ServerLevel) level()).sendParticles(RangerCombat.dust(energemColour(), 2.4f), getX(), getY() + 1.2, getZ(), 40, 1.2, 1.0, 1.2, 0);
			((ServerLevel) level()).sendParticles(ParticleTypes.END_ROD, getX(), getY() + 1.2, getZ(), 12, 1.0, 0.8, 1.0, 0.08);
			discard();
			return;
		}
		switch (kind()) {
			case TREX, TRICERA -> charge(p);
			case PARA -> wave(p);
			case STEGO -> spikes(p);
			case RAPTOR -> pack(p);
		}
	}

	private void charge(ServerPlayer p) {
		Vec3 next = position().add(dir.scale(0.75));
		trailFx(1.2);
		// climb one block steps, drop down small ledges
		setPos(next.x, groundY(next), next.z);
		if (age % 3 == 0) {
			level().playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_STEP, SoundSource.PLAYERS, 1.2f, 0.6f);
		}
		if (age == 1) {
			level().playSound(null, getX(), getY(), getZ(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 0.8f, 1.5f);
		}
		boolean tricera = kind() == Kind.TRICERA;
		for (LivingEntity e : RangerCombat.around(p, position().add(0, 1.2, 0), 2.6)) {
			if (hit.add(e.getUUID())) {
				RangerCombat.hit(p, e, position().subtract(dir), DAMAGE, tricera ? 3.0 : 2.0, tricera ? 0.8 : 0.5, true);
			}
		}
	}

	/** v0.18.7: the Energem-coloured streak and ground dust behind a charging Zord. */
	private void trailFx(double h) {
		ServerLevel sl = (ServerLevel) level();
		com.projecthero.mod.dinocharge.Energem e = energemColour();
		Vec3 back = position().subtract(dir.scale(1.5));
		sl.sendParticles(RangerCombat.dust(e, 2.0f), back.x, back.y + h, back.z, 6, 0.6, 0.5, 0.6, 0);
		sl.sendParticles(ParticleTypes.END_ROD, back.x, back.y + h, back.z, 1, 0.4, 0.3, 0.4, 0.02);
		var below = level().getBlockState(blockPosition().below());
		if (!below.isAir() && age % 2 == 0) {
			sl.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, below), getX(), getY() + 0.1, getZ(), 8, 0.8, 0.1, 0.8, 0.2);
		}
	}

	/** v0.18.7: a ring of the Energem's colour. */
	private void ringFx(double r, double y) {
		ServerLevel sl = (ServerLevel) level();
		com.projecthero.mod.dinocharge.Energem e = energemColour();
		int n = (int) Math.max(10, r * 6);
		for (int i = 0; i < n; i++) {
			double a = Math.PI * 2 * i / n;
			Vec3 side = new Vec3(-dir.z, 0, dir.x);
			Vec3 p = kind() == Kind.PARA ? position().add(side.scale(Math.cos(a) * r)).add(0, y + Math.sin(a) * r * 0.6, 0)
					: position().add(Math.cos(a) * r, y, Math.sin(a) * r);
			sl.sendParticles(RangerCombat.dust(e, 1.5f), p.x, p.y, p.z, 1, 0, 0, 0, 0);
		}
	}

	private com.projecthero.mod.dinocharge.Energem energemColour() {
		for (com.projecthero.mod.dinocharge.Energem e : com.projecthero.mod.dinocharge.Energem.values()) {
			if (e.zord == kind()) {
				return e;
			}
		}
		return com.projecthero.mod.dinocharge.Energem.RED_ENERGEM;
	}

	private double groundY(Vec3 at) {
		var pos = net.minecraft.core.BlockPos.containing(at.x, at.y + 1.0, at.z);
		for (int i = 0; i < 4; i++) {
			if (!level().getBlockState(pos.below()).getCollisionShape(level(), pos.below()).isEmpty()
					&& level().getBlockState(pos).getCollisionShape(level(), pos).isEmpty()) {
				return pos.getY();
			}
			pos = pos.below();
		}
		return at.y;
	}

	private void wave(ServerPlayer p) {
		Vec3 next = position().add(dir.scale(1.0));
		setPos(next.x, next.y, next.z);
		ringFx(1.2 + age * 0.08, 0.8);
		if (age % 2 == 0) {
			((ServerLevel) level()).sendParticles(ParticleTypes.SONIC_BOOM, getX(), getY() + 0.8, getZ(), 1, 0, 0, 0, 0);
		}
		if (age == 1) {
			level().playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 1f, 1.3f);
		}
		for (LivingEntity e : RangerCombat.around(p, position().add(0, 0.8, 0), 2.4)) {
			if (hit.add(e.getUUID()) && RangerCombat.hit(p, e, position().subtract(dir), DAMAGE, 1.6, 0.3, true)) {
				RangerCombat.effect(e, MobEffects.MOVEMENT_SLOWDOWN, 100, 1);
				RangerCombat.effect(e, MobEffects.CONFUSION, 100, 0);
			}
		}
	}

	private void spikes(ServerPlayer p) {
		if (age == 1) {
			level().playSound(null, getX(), getY(), getZ(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.PLAYERS, 0.7f, 0.9f);
		}
		if (age % 10 == 0) {
			ringFx(Math.min(8.0, 2.0 + age * 0.1), 0.15);
		}
		if (age < 8) {
			return; // it rears up
		}
		ServerLevel sl = (ServerLevel) level();
		for (int i = 0; i < 3; i++) {
			double a = random.nextDouble() * Math.PI * 2;
			double r = random.nextDouble() * 8;
			sl.sendParticles(RangerCombat.dust(com.projecthero.mod.dinocharge.Energem.BLUE_ENERGEM, 1.6f), getX() + Math.cos(a) * r, getY() + 4,
					getZ() + Math.sin(a) * r, 4, 0.05, 1.5, 0.05, 0);
		}
		if (age % 6 == 0) {
			level().playSound(null, getX(), getY(), getZ(), SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 0.8f, 1.2f);
			for (LivingEntity e : RangerCombat.around(p, position(), 8.0)) {
				if (hit.add(e.getUUID())) {
					RangerCombat.hit(p, e, position(), DAMAGE, 0.4, 0.6, true);
					sl.sendParticles(ParticleTypes.CRIT, e.getX(), e.getY() + e.getBbHeight(), e.getZ(), 10, 0.2, 0.8, 0.2, 0.1);
				}
			}
		}
	}

	private void pack(ServerPlayer p) {
		if (age == 1) {
			level().playSound(null, getX(), getY(), getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 0.7f, 1.9f);
		}
		List<LivingEntity> prey = RangerCombat.around(p, position(), 14.0);
		prey.removeIf(e -> dealt.getOrDefault(e.getUUID(), 0f) >= DAMAGE);
		LivingEntity lead = prey.isEmpty() ? null : prey.get(0);
		// the pack runs at the nearest prey (or follows the Ranger)
		Vec3 goal = lead != null ? lead.position() : p.position().add(p.getLookAngle().scale(2));
		Vec3 to = goal.subtract(position());
		Vec3 flat = new Vec3(to.x, 0, to.z);
		if (flat.lengthSqr() > 1.0) {
			dir = flat.normalize();
			Vec3 next = position().add(dir.scale(Math.min(0.7, flat.length())));
			setPos(next.x, groundY(next), next.z);
			setYRot((float) Math.toDegrees(Math.atan2(-dir.x, dir.z)));
		}
		if (age % 10 != 0) {
			return;
		}
		// each round: one bite per raptor, spread over the prey within 3, 28 per target at most
		float bite = DAMAGE / 8f;
		int bites = raptors();
		List<LivingEntity> close = RangerCombat.around(p, position(), 3.5);
		close.removeIf(e -> dealt.getOrDefault(e.getUUID(), 0f) >= DAMAGE);
		for (int i = 0; i < bites && !close.isEmpty(); i++) {
			LivingEntity e = close.get(i % close.size());
			if (RangerCombat.hit(p, e, position(), bite, 0.2, 0.1, true)) {
				dealt.merge(e.getUUID(), bite, Float::sum);
				level().playSound(null, e.getX(), e.getY(), e.getZ(), SoundEvents.EVOKER_FANGS_ATTACK, SoundSource.PLAYERS, 0.5f, 1.6f);
			}
		}
	}

	@Override
	public boolean isPickable() {
		return false;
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
