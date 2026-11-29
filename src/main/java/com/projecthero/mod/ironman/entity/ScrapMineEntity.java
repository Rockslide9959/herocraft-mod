package com.projecthero.mod.ironman.entity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.ironman.ability.IronManComicAccess;
import com.projecthero.mod.ironman.ability.era1.EraOneMk1Moves;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.17.7 (user asked for a new Mk I Shift+V once the standing suit took over repairs): the <b>Scrap Mine</b> -- a
 * pressure plate of cave scrap with a blinking charge, set down at the wearer's feet. It arms after
 * {@link EraOneMk1Moves#SCRAP_MINE_ARM_TICKS} (1 s), then the first hostile within {@link EraOneMk1Moves#SCRAP_MINE_TRIGGER}
 * sets it off: {@link EraOneMk1Moves#SCRAP_MINE_DAMAGE} to everything (not the owner, squadmates or pets) within
 * {@link EraOneMk1Moves#SCRAP_MINE_RADIUS}, shoved away, shrapnel and fire -- no block damage. At most
 * {@link EraOneMk1Moves#SCRAP_MINE_MAX} per owner (a third retires the oldest); unexploded it fizzles after
 * {@link EraOneMk1Moves#SCRAP_MINE_LIFE_TICKS} (30 s), or when its owner is gone. Never saved (a reload never leaves an
 * ownerless mine behind) and never hurt.
 */
public class ScrapMineEntity extends Entity {
	private static final EntityDataAccessor<Boolean> ARMED = SynchedEntityData.defineId(ScrapMineEntity.class, EntityDataSerializers.BOOLEAN);
	private static final DustParticleOptions RED = new DustParticleOptions(new org.joml.Vector3f(1f, 0.1f, 0.05f), 0.8f);

	private UUID owner;
	private int age;

	public ScrapMineEntity(EntityType<? extends ScrapMineEntity> type, Level level) {
		super(type, level);
	}

	/** Set a mine down at {@code at} for {@code owner}, retiring their oldest past the cap. */
	public static ScrapMineEntity place(ServerPlayer owner, Vec3 at) {
		ServerLevel level = owner.serverLevel();
		List<ScrapMineEntity> mine = owned(owner);
		mine.sort(Comparator.comparingInt((ScrapMineEntity m) -> m.age).reversed());
		for (int i = 0; i <= mine.size() - EraOneMk1Moves.SCRAP_MINE_MAX; i++) {
			mine.get(i).fizzle(level);
		}
		ScrapMineEntity e = new ScrapMineEntity(IronManEntityTypes.SCRAP_MINE, level);
		e.owner = owner.getUUID();
		e.moveTo(at.x, at.y, at.z, owner.getYRot(), 0f);
		level.addFreshEntity(e);
		return e;
	}

	/** This player's live mines in their level (within 96 blocks). */
	public static List<ScrapMineEntity> owned(ServerPlayer owner) {
		List<ScrapMineEntity> out = new ArrayList<>(owner.serverLevel().getEntitiesOfClass(ScrapMineEntity.class,
				new AABB(owner.blockPosition()).inflate(96.0), m -> m.isAlive() && owner.getUUID().equals(m.owner)));
		return out;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(ARMED, false);
	}

	public boolean armed() {
		return entityData.get(ARMED);
	}

	public UUID ownerId() {
		return owner;
	}

	public int mineAge() {
		return age;
	}

	@Override
	public void tick() {
		super.tick();
		if (!onGround()) {
			setDeltaMovement(getDeltaMovement().add(0.0, -0.06, 0.0).multiply(0.9, 0.98, 0.9));
			move(MoverType.SELF, getDeltaMovement());
		} else {
			setDeltaMovement(Vec3.ZERO);
		}
		if (!(level() instanceof ServerLevel sl)) {
			return;
		}
		age++;
		ServerPlayer p = owner == null ? null : sl.getServer().getPlayerList().getPlayer(owner);
		if (p == null || p.level() != sl || !p.isAlive() || age >= EraOneMk1Moves.SCRAP_MINE_LIFE_TICKS || getY() < sl.getMinBuildHeight()) {
			fizzle(sl);
			return;
		}
		if (age == EraOneMk1Moves.SCRAP_MINE_ARM_TICKS) {
			entityData.set(ARMED, true);
			sl.playSound(null, getX(), getY(), getZ(), SoundEvents.TRIPWIRE_ATTACH, SoundSource.PLAYERS, 0.8f, 1.2f);
			sl.playSound(null, getX(), getY(), getZ(), SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.PLAYERS, 0.6f, 1.6f);
		}
		if (armed()) {
			if (age % 20 == 0) {
				sl.sendParticles(RED, getX(), getY() + 0.2, getZ(), 2, 0.02, 0.02, 0.02, 0.0);
				sl.playSound(null, getX(), getY(), getZ(), SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.PLAYERS, 0.25f, 1.8f);
			}
			if (age % 2 == 0 && triggered(p)) {
				explode(sl, p);
			}
		} else if (age % 5 == 0) {
			sl.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 0.1, getZ(), 1, 0.05, 0.02, 0.05, 0.0);
		}
	}

	private boolean triggered(ServerPlayer p) {
		Vec3 c = position().add(0, 0.5, 0);
		for (LivingEntity e : IronManComicAccess.around(p, c, EraOneMk1Moves.SCRAP_MINE_TRIGGER)) {
			if (HeroTargets.isHostile(p, e)) {
				return true;
			}
		}
		return false;
	}

	/** Boom: the burst, then gone. Public for the gametests. Returns how many it hit. */
	public int explode(ServerLevel sl, ServerPlayer p) {
		Vec3 c = position().add(0, 0.4, 0);
		int n = 0;
		for (LivingEntity e : IronManComicAccess.around(p, c, EraOneMk1Moves.SCRAP_MINE_RADIUS)) {
			IronManComicAccess.hit(p, e, EraOneMk1Moves.SCRAP_MINE_DAMAGE);
			IronManComicAccess.shove(e, position(), EraOneMk1Moves.SCRAP_MINE_KNOCK, 0.4);
			n++;
		}
		sl.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y, c.z, 2, 0.4, 0.1, 0.4, 0);
		sl.sendParticles(ParticleTypes.FLAME, c.x, c.y, c.z, 24, 0.6, 0.3, 0.6, 0.06);
		sl.sendParticles(ParticleTypes.LARGE_SMOKE, c.x, c.y, c.z, 12, 0.6, 0.3, 0.6, 0.03);
		sl.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.IRON_NUGGET)), c.x, c.y, c.z, 30, 0.3, 0.2, 0.3, 0.35);
		sl.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 20, 0.5, 0.3, 0.5, 0.4);
		IronManComicAccess.groundRing(sl, position().add(0, 0.05, 0), EraOneMk1Moves.SCRAP_MINE_RADIUS * 0.6, 14);
		sl.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 1.0f, 1.25f);
		sl.playSound(null, c.x, c.y, c.z, SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 1.0f, 0.7f);
		sl.playSound(null, c.x, c.y, c.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.5f, 1.6f);
		discard();
		return n;
	}

	/** Gone without a bang (timed out, retired, owner gone). */
	public void fizzle(ServerLevel sl) {
		sl.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 0.1, getZ(), 8, 0.15, 0.05, 0.15, 0.02);
		sl.playSound(null, getX(), getY(), getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.4f, 1.6f);
		discard();
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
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
