package com.projecthero.mod.space.mars.fighters;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

import org.jetbrains.annotations.Nullable;

/**
 * v0.18.2 Mars: a fighter on the player model. Its moves are {@link FighterClips}: {@link #play} starts one for every client, and
 * {@link #strike(ServerLevel, String, int)} is called on its hit ticks.
 */
public abstract class Gladiator extends TrialMob {
	/** The clip's id, and a counter above it so that the same clip can start again. */
	private static final EntityDataAccessor<Integer> CLIP = SynchedEntityData.defineId(Gladiator.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> FLAGS = SynchedEntityData.defineId(Gladiator.class, EntityDataSerializers.INT);

	/** Ticks into the clip (server). */
	protected int t;

	protected Gladiator(EntityType<? extends Gladiator> type, Level level) {
		super(type, level);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		super.defineSynchedData(b);
		b.define(CLIP, 0);
		b.define(FLAGS, 0);
	}

	/** For the client: changes whenever a clip starts, even the same one. */
	public int clipKey() {
		return entityData.get(CLIP);
	}

	@Nullable
	public FighterClips.Clip clip() {
		return FighterClips.byId(entityData.get(CLIP) & 255);
	}

	public boolean playing(String name) {
		FighterClips.Clip c = clip();
		return c != null && c.name().equals(name);
	}

	public boolean flag(int bit) {
		return (entityData.get(FLAGS) & 1 << bit) != 0;
	}

	protected void flag(int bit, boolean on) {
		int f = entityData.get(FLAGS);
		entityData.set(FLAGS, on ? f | 1 << bit : f & ~(1 << bit));
	}

	protected void play(String name) {
		entityData.set(CLIP, FighterClips.get(name).id() | ((entityData.get(CLIP) >> 8) + 1) % 1000 << 8);
		t = 0;
	}

	/** Holds a looping clip (does nothing if it is on already). */
	protected void loop(String name) {
		if (!playing(name)) {
			play(name);
		}
	}

	protected void stop() {
		if (clip() != null) {
			entityData.set(CLIP, entityData.get(CLIP) & ~255);
		}
		t = 0;
	}

	@Override
	protected boolean busy() {
		return clip() != null && !walksDuring(clip().name());
	}

	@Override
	protected boolean act(ServerLevel level) {
		FighterClips.Clip c = clip();
		if (c == null) {
			return false;
		}
		t++;
		if (!c.loop()) {
			if (halts(c.name())) {
				halt();
			}
			LivingEntity v = getTarget();
			if (v != null && (c.hits().length == 0 || t < c.hits()[0] - 3)) {
				face(v.position(), 12); // then it's committed: a sidestep gets away
			}
		}
		during(level, c.name(), t);
		if (clip() != c) {
			return true;
		}
		for (int i = 0; i < c.hits().length; i++) {
			if (c.hits()[i] == t) {
				strike(level, c.name(), i);
			}
		}
		if (!c.loop() && t >= c.length() && clip() == c) {
			stop();
			after(c.name());
		}
		return !c.loop() || !walksDuring(c.name());
	}

	/** Does it stand still for this move? */
	protected boolean halts(String clip) {
		return true;
	}

	/** Every tick of a clip. */
	protected void during(ServerLevel level, String clip, int t) {
	}

	/** A hit tick of a clip. */
	protected abstract void strike(ServerLevel level, String clip, int hit);

	/** A one-off clip ended. */
	protected void after(String clip) {
	}

	/** A looping clip that it fights on with (the shield held up). */
	protected boolean walksDuring(String clip) {
		return clip.equals("block");
	}

	@Override
	public void die(DamageSource source) {
		stop();
		super.die(source);
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.VINDICATOR_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.VINDICATOR_DEATH;
	}

	@Override
	public float getVoicePitch() {
		return 0.75f + random.nextFloat() * 0.1f;
	}
}
