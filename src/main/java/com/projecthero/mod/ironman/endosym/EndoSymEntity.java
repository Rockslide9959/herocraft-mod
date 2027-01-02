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
import net.minecraft.util.Mth;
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
	/** Letting go of its wearer and flying to where it will stand; crawling out of the Stark Workbench it was made in; looking at its maker. */
	public static final int LEAVE = 5, CLIMB = 6, LOOK = 7;
	/** How long those take (half as long off a wearer in a fight), and how much of the first is still on the wearer's arm. */
	public static final int LEAVE_TICKS = 24, CLIMB_TICKS = 70, LOOK_TICKS = 40;
	/** Ticks the last of it takes to run onto its wearer, and a strike with its tendrils. */
	public static final int POUR_TICKS = 14, STRIKE_TICKS = 9;
	private static final double GUARD = 9.0;
	private static final float STRIKE_DAMAGE = 9f;
	private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(EndoSymEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> SPAN = SynchedEntityData.defineId(EndoSymEntity.class, EntityDataSerializers.INT);
	static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(EndoSymEntity.class, EntityDataSerializers.INT);
	static final EntityDataAccessor<Integer> TARGET = SynchedEntityData.defineId(EndoSymEntity.class, EntityDataSerializers.INT);
	/** Where it takes hold of its owner, or lets go of them ({@link EndoSymClip#number}); and the Workbench it comes out of. */
	private static final EntityDataAccessor<Integer> SPOT = SynchedEntityData.defineId(EndoSymEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<BlockPos> BENCH = SynchedEntityData.defineId(EndoSymEntity.class, EntityDataSerializers.BLOCK_POS);

	UUID owner;
	/** Just made: it goes to its maker by itself, over whatever they are wearing. */
	boolean newborn;
	/** v0.18.12: the squad mate it is flying to (or lets go of), or the platform; both null = its owner. */
	UUID to;
	BlockPos dock;
	private float turnedFrom;
	private EndoSymClip.Touch touch;
	private List<Vec3> way = List.of();
	int since;
	private int step, planned = -99, struck;
	private Vec3 end = Vec3.ZERO;
	/** Client: gets ready what drawing it, and flowing onto its owner, needs. */
	public static java.util.function.Consumer<EndoSymEntity> near;
	/** Client: when it began what it is doing, and where it has been (the newest first). */
	public int began;
	/** Client: it has just come together out of the running metal (and still clears), or it was standing before this. */
	public boolean settling;
	private int before;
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

	/** Where it has hold of its owner, is about to, or lets go of them. */
	public EndoSymClip.Touch touch() {
		return EndoSymClip.touch(getEntityData().get(SPOT));
	}

	void touch(EndoSymClip.Touch t) {
		touch = t;
		getEntityData().set(SPOT, EndoSymClip.number(t));
	}

	/** The Workbench it crawls out of. */
	public BlockPos bench() {
		return getEntityData().get(BENCH);
	}

	void bench(BlockPos pos) {
		getEntityData().set(BENCH, pos);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(STATE, STAND).define(SPAN, 0).define(OWNER, -1).define(TARGET, -1).define(SPOT, 1).define(BENCH, BlockPos.ZERO);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (STATE.equals(key)) {
			began = tickCount;
			settling = (state() == STAND || state() == LOOK) && (before == LEAVE || before == CLIMB) || state() == FLY && (before == STAND || before == LOOK) && tickCount > 1;
			before = state();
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
		ServerPlayer on = whom(p);
		int id = dock != null || on == null ? -1 : on.getId();
		if (getEntityData().get(OWNER) != id) {
			getEntityData().set(OWNER, id);
		}
		switch (state()) {
			case STAND -> guard((ServerLevel) level(), p);
			case FLY -> fly((ServerLevel) level(), p);
			case POUR -> {
				if (on != null) {
					Vec3 at = EndoSymClip.at(on, touch);
					setPos(at.x, at.y, at.z);
				}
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
			case LEAVE -> {
				if (tickCount - since >= span() && EndoSymSuit.home(p) != null) {
					to = null;
					state(STAND, 0);
				}
			}
			case CLIMB -> {
				if ((tickCount - since) % 11 == 2) {
					level().playSound(null, getX(), getY(), getZ(), IronManSuitUpSounds.NANO_CRAWL_B, SoundSource.PLAYERS, 0.8f, 0.7f);
				}
				if (tickCount - since >= span()) {
					turnedFrom = getYRot();
					state(LOOK, LOOK_TICKS);
				}
			}
			case LOOK -> look(p);
			default -> {
				if (tickCount - since > span() + 10 && EndoSymSuit.home(p) != null) {
					state(STAND, 0);
				}
			}
		}
	}

	/** Who it goes onto, or has hold of: its owner, or the squad mate it was sent to (null: they are not here any more). */
	private ServerPlayer whom(ServerPlayer p) {
		return to == null ? p : level().getPlayerByUUID(to) instanceof ServerPlayer mate && !mate.isRemoved() ? mate : null;
	}

	/** v0.18.12: it lets go of a squad mate. */
	void letGo(ServerPlayer mate, EndoSymClip.Touch t) {
		to = mate.getUUID();
		getEntityData().set(OWNER, mate.getId());
		touch(t);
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

	/** The way {@code p} is from here (degrees). */
	public float towards(Vec3 to) {
		return (float) Math.toDegrees(Math.atan2(-(to.x - getX()), to.z - getZ()));
	}

	/** It has stood up beside the Workbench: the head finds its maker first (drawn so), then the body turns, and after a moment it goes to them. */
	private void look(ServerPlayer p) {
		float k = Mth.clamp((tickCount - since - 11) / 12f, 0f, 1f);
		setYRot(Mth.rotLerp(k * k * (3 - 2 * k), turnedFrom, towards(p.position())));
		if (tickCount - since < span()) {
			return;
		}
		if (EndoSymSuit.takes(p, this) && distanceTo(p) < 40) {
			comeTo();
			return;
		}
		newborn = false;
		state(STAND, 0);
		EndoSymSuit.moved(p, this);
	}

	// ------------------------------------------------------------------ on its way

	/** v0.18.12: home to the platform at {@code pos}. */
	void goHome(BlockPos pos) {
		comeTo();
		dock = pos.immutable();
	}

	/** v0.18.12: not to them after all: it stands up here. */
	void stop(ServerPlayer p) {
		settle((ServerLevel) level(), p);
	}

	void comeTo() {
		touch = null;
		to = null;
		dock = null;
		setPos(getX(), getY() + (state() == FLY ? 0.0 : state() == PUDDLE ? 0.3 : 1.1), getZ()); // from now on this is the middle of the mass, not its feet
		state(FLY, 0);
		if (level() instanceof ServerLevel l) {
			l.playSound(null, getX(), getY(), getZ(), IronManSuitUpSounds.NANO_SPREAD_A, SoundSource.PLAYERS, 0.9f, 0.8f);
		}
	}

	private void fly(ServerLevel level, ServerPlayer owner) {
		if (dock != null) {
			flyHome(level, owner);
			return;
		}
		ServerPlayer p = whom(owner);
		if (p == null || (to == null ? !EndoSymSuit.takes(p, this) : !EndoSymSuit.canGive(owner, p))) {
			if (to != null) {
				EndoSymSuit.cantReach(owner, to);
			}
			settle(level, owner);
			return;
		}
		int age = tickCount - since;
		Vec3 here = position(), go = p.getKnownMovement();
		boolean falling = SentryCatch.falling(p);
		double pace = go.length(), speed = Math.min(3.4, newborn ? 0.1 + age * 0.04 + pace * 1.3 : 0.2 + age * 0.09 + pace * 1.3); // (it gathers way: near by one still sees it fly)
		if (touch == null || here.distanceTo(end) > speed * 2 + 1.2) { // whichever side of them is towards it, until the last moment
			touch(falling ? EndoSymClip.BACK : EndoSymClip.facing(p, comingFrom(level, p, here))); // (from the back it is at the hands and boots soonest)
		}
		end = EndoSymClip.at(p, touch).add(go);
		double far = here.distanceTo(end);
		if (falling) { // the server alone decides: it is on them before they land, however fast they go
			int left = SentryCatch.ticksToGround(p, 40);
			speed = Math.max(speed + pace, far / Math.max(1, left - 6));
			if (left <= 6) {
				speed = far;
			}
		}
		if (far <= speed + 0.5 || age > 400) {
			setPos(end.x, end.y, end.z);
			if (to == null ? EndoSymSuit.arrived(p, this, touch) : EndoSymSuit.given(owner, p)) {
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
		along(level, here, falling ? speed : in == EndoSymPath.SOLID ? 0.45 : in == EndoSymPath.THIN ? Math.min(speed, 0.9) : speed, age);
	}

	/** v0.18.12: over to its platform; once it is out of sight, or its land ends, it is there at once. */
	private void flyHome(ServerLevel level, ServerPlayer p) {
		int age = tickCount - since;
		Vec3 here = position();
		end = Vec3.atBottomCenterOf(dock.above()).add(0, 0.9, 0);
		double speed = Math.min(2.4, 0.2 + age * 0.07), far = here.distanceTo(end);
		Vec3 ahead = far < 1.0e-3 ? here : here.add(end.subtract(here).scale(Math.min(1.0, 4 / far)));
		if (far <= speed + 0.5 || age > 300 || age > 60 && far > 96 || !level.isPositionEntityTicking(BlockPos.containing(ahead))) {
			if (!EndoSymSuit.rack(p, net.minecraft.core.GlobalPos.of(level.dimension(), dock)) && !isRemoved()) {
				settle(level, p);
			}
			return;
		}
		if (age > 160) {
			way = List.of(here, end);
			step = 1;
		} else if (tickCount - planned >= 8 && (way.isEmpty() || step >= way.size())) {
			way = EndoSymPath.find(level, here, end);
			step = 1;
			planned = tickCount;
		}
		along(level, here, EndoSymPath.kind(level, blockPosition()) == EndoSymPath.SOLID ? 0.45 : speed, age);
	}

	private void along(ServerLevel level, Vec3 here, double left, int age) {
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

	/** The side it will reach them from: straight from here, or from the last corner of its way round what stands between. */
	private Vec3 comingFrom(ServerLevel level, ServerPlayer p, Vec3 here) {
		if (EndoSymPath.clear(level, here, EndoSymClip.middle(p))) {
			return here;
		}
		for (int i = way.size() - 2; i >= step; i--) {
			if (way.get(i).distanceTo(EndoSymClip.middle(p)) > 1.2) {
				return way.get(i);
			}
		}
		return here;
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
		newborn = false;
		to = null;
		dock = null;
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
