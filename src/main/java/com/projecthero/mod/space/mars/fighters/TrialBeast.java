package com.projecthero.mod.space.mars.fighters;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * v0.18.2 Mars: a fighter with its own GeckoLib body. {@link #rest} is what it loops ({@link #loops}, synced), {@link #play} runs one of
 * {@link #moves} over it. A move counts from minus {@link #BLEND}, so its ticks match the clip's.
 */
public abstract class TrialBeast extends TrialMob implements GeoEntity {
	/** Ticks the controller blends into a clip before it plays. */
	static final int BLEND = 4;

	private static final EntityDataAccessor<Integer> LOOP = SynchedEntityData.defineId(TrialBeast.class, EntityDataSerializers.INT);

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
	/** The move it is in ("" = none), and its tick. */
	protected String move = "";
	protected int t;

	protected TrialBeast(EntityType<? extends TrialBeast> type, Level level) {
		super(type, level);
	}

	/** The model's name; its files are named after it. */
	public abstract String model();

	/** Clips that loop; the first is the usual one. */
	protected abstract String[] loops();

	/** Clips that play once. One starting with ! holds its last frame. */
	protected abstract String[] moves();

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		super.defineSynchedData(b);
		b.define(LOOP, 0);
	}

	protected void rest(String name) {
		String[] all = loops();
		for (int i = 0; i < all.length; i++) {
			if (all[i].equals(name)) {
				entityData.set(LOOP, i);
				return;
			}
		}
		throw new IllegalArgumentException(model() + " has no loop " + name);
	}

	public String resting() {
		return loops()[Math.floorMod(entityData.get(LOOP), loops().length)];
	}

	/** Starts a move (its clip has the same name). */
	protected void play(String name) {
		move = name;
		t = -BLEND;
		triggerAnim("action", name);
	}

	/** A move with no clip of its own (it loops {@link #rest} meanwhile). */
	protected void begin(String name) {
		stopTriggeredAnim("action", null);
		move = name;
		t = 0;
	}

	protected void end() {
		if (!move.isEmpty()) {
			stopTriggeredAnim("action", null);
		}
		move = "";
		t = 0;
	}

	protected boolean in(String name) {
		return move.equals(name);
	}

	@Override
	protected boolean busy() {
		return !move.isEmpty();
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return cache;
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		String at = "animation." + model() + ".";
		AnimationController<TrialBeast> a = new AnimationController<>(this, "action", BLEND, s -> s.setAndContinue(RawAnimation.begin().thenLoop(at + shown(s.getLimbSwingAmount()))));
		for (String n : moves()) {
			a.triggerableAnim(n.replace("!", ""), n.startsWith("!") ? RawAnimation.begin().thenPlayAndHold(at + n.substring(1)) : RawAnimation.begin().thenPlay(at + n));
		}
		controllers.add(a);
	}

	/** Client: the loop to draw; small beasts pick their own gait. */
	protected String shown(float speed) {
		return resting();
	}
}
