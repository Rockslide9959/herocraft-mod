package com.projecthero.mod.space.eclipsetoad;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/** v0.18.2: the Eclipse Toad's heart, hanging in its stomach. Beat it down and the toad throws up everyone inside. Never saved. */
public class ToadHeartEntity extends Mob implements GeoEntity {
	public static final float WIDTH = 4f, HEIGHT = 4.6f;

	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
	private EclipseToadEntity toad;

	public ToadHeartEntity(EntityType<? extends ToadHeartEntity> type, Level level) {
		super(type, level);
		setNoGravity(true);
		noPhysics = true;
	}

	static ToadHeartEntity of(EclipseToadEntity toad) {
		ToadHeartEntity h = new ToadHeartEntity(EclipseToads.HEART, toad.level());
		h.toad = toad;
		return h;
	}

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel server)) {
			return;
		}
		if (toad == null || toad.isRemoved() || toad.stomach().heart() != this) {
			discard();
			return;
		}
		if (tickCount % (panicking() ? 14 : 30) == 0) {
			server.playSound(null, getX(), getY() + 2, getZ(), EclipseToads.HEART_BEAT, SoundSource.HOSTILE, 1.6f, panicking() ? 1.15f : 0.95f);
		}
	}

	public boolean panicking() {
		return getHealth() < getMaxHealth() * 0.45f;
	}

	@Override
	public void aiStep() {
		if (level().isClientSide) {
			super.aiStep();
		}
	}

	@Override
	public void travel(Vec3 input) {
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && (toad == null || source.getEntity() == toad || source.getEntity() == null)) {
			return false;
		}
		boolean hit = super.hurt(source, amount);
		if (hit && level() instanceof ServerLevel server) {
			server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, EclipseToads.FLESH.defaultBlockState()), getX(), getY() + 2, getZ(), 14, 1, 1.2, 1, 0.1);
		}
		return hit;
	}

	@Override
	public void die(DamageSource source) {
		if (toad != null && !isRemoved()) {
			toad.heartBurst(source);
		}
		discard();
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void doPush(Entity e) {
	}

	@Override
	public void knockback(double strength, double x, double z) {
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	public boolean canBeLeashed() {
		return false;
	}

	@Override
	public AnimatableInstanceCache getAnimatableInstanceCache() {
		return cache;
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar c) {
		c.add(new AnimationController<>(this, "beat", 4,
				s -> s.setAndContinue(RawAnimation.begin().thenLoop(panicking() ? "animation.toad_heart.panic" : "animation.toad_heart.beat"))));
	}
}
