package com.projecthero.mod.ironman.endosym;

import java.util.List;
import java.util.UUID;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.ironman.IronManSuitUpSounds;
import com.projecthero.mod.ironman.entity.IronManEntityTypes;
import com.projecthero.mod.ironman.entity.SentryCatch;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Mk XVIII: the living suit out in the world. Only its body: the suit itself is what its owner's {@link EndoSymSuit.Home} says, so this is never
 * saved, carries nothing, and can't be lost or doubled. It stands guard, flows to its owner as a mass of armour and tendrils, or forms up beside them.
 */
public class EndoSymEntity extends Entity {
	/** Standing guard; on its way; forming up off its wearer; flowing onto them; pulling itself together (nothing left of it). */
	public static final int STAND = 0, FLY = 1, FORM = 2, POUR = 3, PUDDLE = 4;
	/** Ticks the last of it takes to run onto its wearer, and a strike with its tendrils. */
	public static final int POUR_TICKS = 14, STRIKE_TICKS = 9;
	private static final double GUARD = 9.0;
	private static final float STRIKE_DAMAGE = 9f;
	private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(EndoSymEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> SPAN = SynchedEntityData.defineId(EndoSymEntity.class, EntityDataSerializers.INT);
	static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(EndoSymEntity.class, EntityDataSerializers.INT);
	static final EntityDataAccessor<Integer> TARGET = SynchedEntityData.defineId(EndoSymEntity.class, EntityDataSerializers.INT);

	UUID owner;
	private EndoSymClip.Touch touch;
	private List<Vec3> way = List.of();
	int since;
	private int step, planned = -99, struck;
	private Vec3 end = Vec3.ZERO;
	/** Client: gets ready what drawing it, and flowing onto its owner, needs. */
	public static java.util.function.Consumer<EndoSymEntity> near;
	/** Client: when it began what it is doing, and where it has been (the newest first). */
	public int began;
	public final java.util.ArrayDeque<Vec3> trail = new java.util.ArrayDeque<>();

	public EndoSymEntity(EntityType<? extends EndoSymEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	static EndoSymEntity spawn(ServerPlayer p, Vec3 at, float yaw, int state, int span) {
		EndoSymEntity e = new EndoSymEntity(IronManEntityTypes.ENDO_SYM, p.serverLevel());
		e.owner = p.getUUID();
		e.getEntityData().set(OWNER, p.getId());
		e.moveTo(at.x, at.y, at.z, yaw, 0f);
		e.state(state, span);
		p.serverLevel().addFreshEntity(e);
		return e;
	}

	void state(int state, int span) {
		getEntityData().set(STATE, state);
		getEntityData().set(SPAN, span);
		since = tickCount;
		way = List.of();
		planned = -99;
	}

	public int state() {
		return getEntityData().get(STATE);
	}

	/** How long forming up takes. */
	public int span() {
		return getEntityData().get(SPAN);
	}

	public int ownerEntityId() {
		return getEntityData().get(OWNER);
	}

	public int targetEntityId() {
		return getEntityData().get(TARGET);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(STATE, STAND).define(SPAN, 0).define(OWNER, -1).define(TARGET, -1);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (STATE.equals(key)) {
			began = tickCount;
		}
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
	}

	ServerPlayer owner() {
		return owner != null && level().getPlayerByUUID(owner) instanceof ServerPlayer p ? p : null;
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			if (near != null && tickCount % 4 == 0) {
				near.accept(this);
			}
			trail.addFirst(position());
			while (trail.size() > 24) {
				trail.removeLast();
			}
			return;
		}
		ServerPlayer p = owner();
		if (p == null || !EndoSymSuit.isBody(p, this)) {
			discard(); // (gone, in another dimension, or it is somewhere else by now)
			return;
		}
		if (getEntityData().get(OWNER) != p.getId()) {
			getEntityData().set(OWNER, p.getId());
		}
		switch (state()) {
			case STAND -> guard((ServerLevel) level(), p);
			case FLY -> fly((ServerLevel) level(), p);
			case POUR -> {
				Vec3 at = EndoSymClip.at(p, touch);
				setPos(at.x, at.y, at.z);
				if (tickCount - since >= POUR_TICKS) {
					EndoSymSuit.forget(p);
					discard();
				}
			}
			case PUDDLE -> {
				if (EndoSymSuit.nanites(p) > 0.25f) {
					state(FORM, 40);
				}
			}
			default -> {
				if (tickCount - since > span() + 10 && EndoSymSuit.home(p) != null) {
					state(STAND, 0);
				}
			}
		}
	}

	// ------------------------------------------------------------------ guard

	private void guard(ServerLevel level, ServerPlayer p) {
		if (getEntityData().get(TARGET) >= 0 && tickCount - struck > STRIKE_TICKS) {
			getEntityData().set(TARGET, -1);
		}
		BlockPos under = BlockPos.containing(getX(), getY() - 0.05, getZ());
		if (tickCount % 5 == 0 && getY() > level.getMinBuildHeight() && level.getBlockState(under).getCollisionShape(level, under).isEmpty()) {
			setPos(getX(), getY() - 0.5, getZ()); // the ground went away: it runs down after it
			EndoSymSuit.moved(p, this);
		}
		if (tickCount - struck < 26 || tickCount % 4 != 0) {
			return;
		}
		LivingEntity best = null;
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(GUARD), e -> e.isAlive() && HeroTargets.isHostile(p, e))) {
			if (distanceToSqr(e) < GUARD * GUARD && (best == null || distanceToSqr(e) < distanceToSqr(best)) && EndoSymPath.clear(level, middle(), e.getBoundingBox().getCenter())) {
				best = e;
			}
		}
		if (best != null) {
			struck = tickCount;
			getEntityData().set(TARGET, best.getId());
			setYRot((float) Math.toDegrees(Math.atan2(-(best.getX() - getX()), best.getZ() - getZ())));
			best.hurt(damageSources().playerAttack(p), STRIKE_DAMAGE);
			level.playSound(null, getX(), getY(), getZ(), IronManSuitUpSounds.NANO_CRAWL_B, SoundSource.PLAYERS, 0.7f, 0.8f);
		}
	}

	public Vec3 middle() {
		return position().add(0, 1.1, 0);
	}

	// ------------------------------------------------------------------ on its way

	void comeTo() {
		touch = null;
		state(FLY, 0);
		if (level() instanceof ServerLevel l) {
			l.playSound(null, getX(), getY(), getZ(), IronManSuitUpSounds.NANO_SPREAD_A, SoundSource.PLAYERS, 0.9f, 0.8f);
		}
	}

	private void fly(ServerLevel level, ServerPlayer p) {
		if (!EndoSymSuit.canWear(p)) {
			settle(level, p);
			return;
		}
		int age = tickCount - since;
		Vec3 here = position();
		if (touch == null || here.distanceTo(end) > 5) {
			touch = SentryCatch.falling(p) ? EndoSymClip.BACK : EndoSymClip.nearest(p, here); // (from the back it is at the hands and boots soonest)
		}
		Vec3 go = p.getKnownMovement();
		end = EndoSymClip.at(p, touch).add(go);
		double far = here.distanceTo(end), pace = go.length(), speed = Math.min(3.4, 1.0 + pace * 1.3 + age * 0.025);
		boolean falling = SentryCatch.falling(p);
		if (falling) { // the server alone decides: it is on them before they land, however fast they go
			int left = SentryCatch.ticksToGround(p, 40);
			speed = Math.max(speed + pace, far / Math.max(1, left - 6));
			if (left <= 6) {
				speed = far;
			}
		}
		if (far <= speed + 0.5 || age > 400) {
			setPos(end.x, end.y, end.z);
			if (EndoSymSuit.arrived(p, this, touch)) {
				state(POUR, POUR_TICKS);
			}
			return;
		}
		if (falling || age > 160) {
			way = List.of(here, end);
			step = 1;
		} else if (tickCount - planned >= 8 && (way.isEmpty() || way.get(way.size() - 1).distanceTo(end) > 1.5 || step >= way.size())) {
			way = EndoSymPath.find(level, here, end);
			step = 1;
			planned = tickCount;
		}
		int in = EndoSymPath.kind(level, blockPosition());
		double left = falling ? speed : in == EndoSymPath.SOLID ? 0.45 : in == EndoSymPath.THIN ? Math.min(speed, 0.9) : speed;
		while (left > 0 && step < way.size()) {
			Vec3 to = step == way.size() - 1 ? end : way.get(step);
			double d = here.distanceTo(to);
			if (d > left) {
				here = here.add(to.subtract(here).scale(left / d));
				left = 0;
			} else {
				here = to;
				left -= d;
				step++;
			}
		}
		setPos(here.x, here.y, here.z);
		if (age % 9 == 0) {
			level.playSound(null, getX(), getY(), getZ(), IronManSuitUpSounds.NANO_CRAWL_A, SoundSource.PLAYERS, 0.6f, 0.75f);
		}
	}

	/** Nobody to flow onto any more: down to the ground, and it stands up there. */
	private void settle(ServerLevel level, ServerPlayer p) {
		Vec3 at = position();
		BlockPos.MutableBlockPos q = BlockPos.containing(at).mutable();
		for (int i = 0; i < 64 && q.getY() > level.getMinBuildHeight() && EndoSymPath.kind(level, q) == EndoSymPath.SOLID; i++) {
			q.move(0, 1, 0);
		}
		for (int i = 0; i < 80 && q.getY() > level.getMinBuildHeight() && level.getBlockState(q.below()).getCollisionShape(level, q.below()).isEmpty(); i++) {
			q.move(0, -1, 0);
		}
		if (q.getY() <= level.getMinBuildHeight()) {
			q.set(p.blockPosition());
		}
		moveTo(q.getX() + 0.5, q.getY(), q.getZ() + 0.5, getYRot(), 0f);
		state(FORM, 30);
		EndoSymSuit.moved(p, this);
	}

	// ------------------------------------------------------------------ others

	@Override
	public InteractionResult interact(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND || state() != STAND) {
			return InteractionResult.PASS;
		}
		if (player instanceof ServerPlayer p) {
			if (!p.getUUID().equals(owner)) {
				return InteractionResult.PASS;
			}
			if (p.isShiftKeyDown()) {
				EndoSymSuit.pack(p);
			} else {
				EndoSymSuit.call(p, true);
			}
		}
		return InteractionResult.sidedSuccess(level().isClientSide());
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (level().isClientSide() || isRemoved() || state() != STAND || amount <= 0f) {
			return false;
		}
		ServerPlayer p = owner();
		if (p == null || source.getEntity() instanceof LivingEntity e && (e == p || !HeroTargets.isHostile(p, e))) {
			return false; // (nobody hits a friend's suit by accident)
		}
		((ServerLevel) level()).sendParticles(ParticleTypes.CRIT, getX(), getY() + 1.1, getZ(), 6, 0.25, 0.4, 0.25, 0.15);
		if (EndoSymSuit.lose(p, amount * 4f)) {
			state(PUDDLE, 0);
		}
		return true;
	}

	@Override
	public boolean isPickable() {
		return state() == STAND;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double d) {
		return d < 128 * 128;
	}
}
