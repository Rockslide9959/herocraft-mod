package com.projecthero.mod.ironman.entity;

import java.util.UUID;

import com.projecthero.mod.combat.HeroTargets;
import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.ability.era1.EraThreeCommon;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.ironman.IronManSuitUpSounds;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "make it so that you van give your dog and armour aswell please", "Yes let the dog shoot at enemies please"): one suit sent
 * to one tamed wolf. It lands beside the dog, goes over to it plate by plate ({@link PetPlates}) and stays until it is called back, broken
 * or the dog is gone; then the plates go back the same way and the suit flies home. All of it is a state of the standing suit's own entity
 * ({@link IronManSentryEntity#PHASE_LEND}), which holds the four stacks throughout, follows the dog about unseen and is saved with it.
 */
final class SentryPet {
	/** The shoulder emitters: this often, this hard, this far. */
	static final int SHOT_TICKS = 30;
	static final float SHOT_DAMAGE = 4f;
	static final double SHOT_RANGE = 16.0;
	/** Its head turns this far from its body; and so long before a shot it stops to turn round. */
	static final float NECK = 30f;
	private static final int TURN_TICKS = 10;
	/** The dog is nowhere to be found (its chunk still loading, or it is gone for good): this long, then home. */
	private static final int LOST_TICKS = 200;

	final UUID id;
	private final IronManSentryEntity suit;
	private LivingEntity dog;
	private Vec3 spot;
	private int lost, quiet = PetPlates.FOLD_AFTER, nextShot;
	/** Who it is shooting at, which way its head is turned for that, and whether it has them in front of it. */
	private LivingEntity foe;
	private float headYaw, headPitch;
	private boolean turning, faced;

	SentryPet(IronManSentryEntity suit, UUID id) {
		this.suit = suit;
		this.id = id;
		suit.setInvisible(false); // a parked Wraith is cloaked; it hides again once it stands guard
	}

	/** Which pets can wear one at all ({@link PetBody}; the client's plates for each are in {@code PetArmorPlates}). */
	static boolean kind(Entity e) {
		return PetBody.of(e) != null;
	}

	static boolean fits(LivingEntity pet) {
		return pet.isAlive() && !pet.isRemoved() && !pet.isBaby() && pet.getScale() > 0.8f && pet.getScale() < 1.2f;
	}

	/** The dog, if it is loaded, alive and still in this world. */
	LivingEntity wearer() {
		if (dog == null || dog.isRemoved() || dog.level() != suit.level()) {
			dog = ((ServerLevel) suit.level()).getEntity(id) instanceof LivingEntity e && !e.isRemoved() ? e : null;
		}
		return dog != null && dog.isAlive() ? dog : null;
	}

	void tick(ServerLevel level, ServerPlayer owner) {
		boolean dead = dog != null && (dog.isDeadOrDying() || dog.getRemovalReason() != null && dog.getRemovalReason().shouldDestroy());
		boolean left = dog != null && dog.getRemovalReason() == Entity.RemovalReason.CHANGED_DIMENSION;
		LivingEntity pet = wearer();
		if (pet != null) {
			SentryLend.LENT.putIfAbsent(id, suit); // after a reload
		}
		if (pet == null) {
			if (left && owner != null) {
				SentryLend.say(owner, ChatFormatting.GOLD, "pet_left", SentryLend.name(suit));
			}
			if (dead || left || suit.lendStage() != IronManSentryEntity.LEND_WORN || ++lost > LOST_TICKS) {
				suit.lendDone();
			}
			return;
		}
		lost = 0;
		int t = suit.stageTicks();
		switch (suit.lendStage()) {
			case IronManSentryEntity.LEND_FLY -> fly(level, owner, pet, t);
			case IronManSentryEntity.LEND_PARTS -> {
				if (owner == null || !fits(pet)) {
					suit.lendDone();
				} else {
					if (suit.partsDocking()) {
						hold(pet);
					}
					if (suit.partsOn()) {
						on(level, pet);
					}
				}
			}
			case IronManSentryEntity.LEND_CLOSE -> {
				hold(pet);
				for (PetPlates.Part p : PetPlates.PARTS) {
					if (t == p.start() + 1) {
						IronManSuitUpSounds.playOn(suit, 1.0, 0, IronManSuitUpSounds.UNLOCK, 0.3f, 1.3f);
					}
					if (t == p.lands()) {
						clamp(level, pet, p);
					}
				}
				if (t >= PetPlates.ON_TICKS) {
					on(level, pet);
				}
			}
			case IronManSentryEntity.LEND_WORN -> worn(level, owner, pet);
			default -> {
				hold(pet);
				if (suit.risingOffPet()) {
					rise(level, pet, t);
					return;
				}
				if (t % 4 == 1 && t < PetPlates.OFF_TICKS - 4) {
					IronManSuitUpSounds.playOn(suit, 1.0, 0, IronManSuitUpSounds.UNLOCK, 0.5f, 1.0f + t * 0.01f);
				}
				if (t >= PetPlates.OFF_TICKS) {
					shake(level, pet);
					suit.lendDone();
				}
			}
		}
	}

	/** All of it is on. */
	private void on(ServerLevel level, LivingEntity pet) {
		suit.noPhysics = true;
		suit.setStepper(pet, IronManSentryEntity.STEP_PET);
		suit.lendStage(IronManSentryEntity.LEND_WORN);
		IronManSuitUpSounds.playOn(pet, 0.5, 0, IronManSuitUpSounds.REACTOR_ON, 0.7f, 1.3f);
		shake(level, pet);
	}

	private void fly(ServerLevel level, ServerPlayer owner, LivingEntity pet, int t) {
		if (owner == null || suit.tripShutIn() || suit.distanceTo(pet) > SentryLend.RANGE * 2) {
			if (owner != null) {
				SentryLend.say(owner, ChatFormatting.RED, "cant_reach", pet.getDisplayName());
			}
			suit.lendDone();
			return;
		}
		if (spot == null || !suit.noPhysics && t % 5 == 0) {
			spot = beside(level, pet);
		}
		if (!suit.noPhysics && !suit.travel(pet, spot)) {
			return; // v0.18.11: round what is in the way; no way in: it waits outside
		}
		suit.noPhysics = true; // the last steps: down beside it
		hold(pet);
		if (spot.distanceTo(pet.position()) > besideBy(pet) + 0.6) {
			spot = beside(level, pet);
		}
		Vec3 step = spot.subtract(suit.position()).scale(0.3);
		face(pet, 25f);
		suit.moveTo(suit.getX() + step.x, suit.getY() + step.y, suit.getZ() + step.z, suit.getYRot(), 0f);
		if (suit.position().distanceTo(spot) < 0.12) {
			suit.noPhysics = false;
			suit.landed();
			suit.moveTo(spot.x, spot.y, spot.z, suit.getYRot(), 0f);
			suit.setStepper(pet, IronManSentryEntity.STEP_PET_ON);
			suit.lendStage(IronManSentryEntity.LEND_CLOSE);
			IronManSounds.play(suit, IronManSounds.POD_LAND, 0.4f, 1.4f);
		}
	}

	/** Called back, broken, or its owner wants the suit: off, plate by plate. */
	void end() {
		LivingEntity pet = wearer();
		if (suit.lendStage() == IronManSentryEntity.LEND_OPEN) {
			return;
		}
		if (suit.lendStage() == IronManSentryEntity.LEND_WORN && pet != null && PetFlight.land(pet, suit.ownerInWorld())) {
			return; // a flying mount: down first; worn() asks again every tick
		}
		if (pet == null || suit.lendStage() == IronManSentryEntity.LEND_FLY || suit.lendStage() == IronManSentryEntity.LEND_PARTS) {
			suit.lendDone();
			return;
		}
		// v0.18.11: with Micro-Repeaters it flies to its owner in parts, but back to its place it climbs off by itself
		if (suit.recalling() && suit.partsBack(pet)) {
			return;
		}
		if (climbOff((ServerLevel) suit.level(), pet)) {
			return;
		}
		if (suit.lendStage() == IronManSentryEntity.LEND_WORN) {
			Vec3 at = beside((ServerLevel) suit.level(), pet);
			suit.moveTo(at.x, at.y, at.z, suit.getYRot(), 0f);
			face(pet, 360f);
		}
		suit.petTarget(null);
		suit.noPhysics = false;
		suit.setStepper(pet, IronManSentryEntity.STEP_PET_OFF);
		suit.lendStage(IronManSentryEntity.LEND_OPEN);
		IronManSounds.play(suit, IronManSounds.RELEASE, 0.8f, 1.2f);
	}

	/** Off it by itself (user: "build arm off of the dog and then pick itself off of the dog"): false when it is broken, has no room beside it, or somebody rides the animal. */
	private boolean climbOff(ServerLevel level, LivingEntity pet) {
		Vec3 at = suit.integrity() <= 0f || pet.isVehicle() || suit.lendStage() != IronManSentryEntity.LEND_WORN ? null : climbSpot(level, pet);
		if (at == null) {
			return false;
		}
		suit.petTarget(null);
		suit.noPhysics = false;
		suit.moveTo(at.x, at.y, at.z, pet.yBodyRot, 0f);
		suit.setYHeadRot(pet.yBodyRot);
		suit.setStepper(pet, suit.recalling() ? IronManSentryEntity.STEP_PET_RISE_QUICK : IronManSentryEntity.STEP_PET_RISE);
		suit.lendStage(IronManSentryEntity.LEND_OPEN);
		IronManSounds.play(suit, IronManSounds.RELEASE, 0.6f, 1.2f);
		return true;
	}

	/** Beside the dog, on the ground there: room to stand, and ground for the hand it gets up on. Level ground first, its right side first. */
	private Vec3 climbSpot(ServerLevel level, LivingEntity pet) {
		Vec3 best = null;
		PetBody b = PetBody.of(pet);
		float size = b == PetBody.WOLF ? 1f : PetBody.size(pet);
		for (float side : new float[] { 1f, -1f }) {
			Vec3 right = Vec3.directionFromRotation(0f, pet.yBodyRot + 90f).scale(side), fwd = Vec3.directionFromRotation(0f, pet.yBodyRot);
			Vec3 at = ground(level, pet, pet.position().add(right.scale(PetClimb.beside(b) * size)));
			Vec3 hand = b.onBack() ? at : ground(level, pet, pet.position().add(right.scale(b.handSide() * size)).add(fwd.scale(b.handFwd() * size)));
			if (at == null || hand == null || Math.abs(hand.y - at.y) > 0.6
					|| !level.noCollision(suit, suit.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(at).deflate(0.02))
					|| !level.noCollision(suit, new net.minecraft.world.phys.AABB(hand, hand.add(0, 1.0, 0)).inflate(0.11, 0, 0.11).move(0, 0.02, 0))) {
				continue;
			}
			if (best == null || Math.abs(at.y - pet.getY()) + 0.1 < Math.abs(best.y - pet.getY())) {
				best = at;
			}
		}
		return best;
	}

	private Vec3 ground(ServerLevel level, LivingEntity pet, Vec3 at) {
		var hit = level.clip(new ClipContext(at.add(0, 1.1, 0), at.add(0, -0.6, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, pet));
		return hit.getType() == HitResult.Type.MISS || hit.isInside() ? null : hit.getLocation();
	}

	/** The climb's sounds and sparks, and when it stands. */
	private void rise(ServerLevel level, LivingEntity pet, int t) {
		boolean quick = suit.stepKind() == IronManSentryEntity.STEP_PET_RISE_QUICK;
		float c = PetClimb.clock(t, quick);
		if (c < 34f && t % 3 == 1) { // plates letting go of the dog, and the ones before them shutting on the suit
			IronManSuitUpSounds.playOn(suit, 1.0, 0, IronManSuitUpSounds.UNLOCK, 0.35f, 1.1f + c * 0.008f);
		}
		if (c > 5f && c < PetClimb.WHOLE && t % 3 == 2) {
			IronManSuitUpSounds.playOn(suit, 1.0, 0, IronManSuitUpSounds.LOCK, 0.45f, 1.0f + c * 0.008f);
		}
		if (PetClimb.at(t, quick, 2f) || PetClimb.at(t, quick, PetClimb.PUSH)) {
			IronManSuitUpSounds.playOn(suit, 1.0, 0, IronManSuitUpSounds.ARM_SERVO, 0.6f, quick ? 1.4f : 1.0f);
		}
		if (PetClimb.at(t, quick, PetClimb.SLAM) && !(PetBody.of(pet) instanceof PetBody b && !b.onBack())) { // on a mount's own armour
			IronManSuitUpSounds.playOn(suit, 1.0, 0, IronManSuitUpSounds.LOCK_HEAVY, 0.6f, 1.3f);
		} else if (PetClimb.at(t, quick, PetClimb.SLAM)) {
			PetBody body = PetBody.of(pet);
			float size = body == PetBody.WOLF ? 1f : PetBody.size(pet);
			Vec3 out = suit.position().subtract(pet.position()).multiply(1, 0, 1).normalize();
			Vec3 hand = pet.position().add(out.scale(body.handSide() * size)).add(Vec3.directionFromRotation(0f, suit.getYRot()).scale(body.handFwd() * size));
			Vec3 on = ground(level, pet, hand);
			hand = on == null ? hand : on;
			var under = level.getBlockState(net.minecraft.core.BlockPos.containing(hand.add(0, -0.1, 0)));
			if (!under.isAir()) {
				level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, under), hand.x, hand.y + 0.05, hand.z, 14, 0.15, 0.02, 0.15, 0.08);
				level.playSound(null, hand.x, hand.y, hand.z, under.getSoundType().getHitSound(), SoundSource.NEUTRAL, 0.9f, 0.7f);
			}
			IronManSounds.play(suit, IronManSounds.POD_LAND, 0.35f, 1.5f);
		}
		if (PetClimb.at(t, quick, PetClimb.FACE)) {
			IronManSuitUpSounds.playOn(suit, 1.0, 0, IronManSuitUpSounds.FACEPLATE_SHUT, 0.9f, 1.0f);
		}
		if (PetClimb.at(t, quick, PetClimb.WHOLE)) {
			IronManSuitUpSounds.playOn(suit, 1.0, 0, IronManSuitUpSounds.LOCK_HEAVY, 0.7f, 1.0f);
			shake(level, pet); // it is rid of the lot
		}
		if (PetClimb.at(t, quick, PetClimb.EYES)) {
			IronManSuitUpSounds.playOn(suit, 1.0, 0, IronManSuitUpSounds.REACTOR_ON, 0.6f, 1.2f);
		}
		if (t >= (quick ? PetClimb.QUICK_TICKS : PetClimb.TICKS)) {
			suit.lendDone();
		}
	}

	private void worn(ServerLevel level, ServerPlayer owner, LivingEntity pet) {
		suit.follow(pet);
		if (suit.calledBack() || suit.integrity() <= 0f || PetBody.lost(suit.ownerId(), pet)) {
			end();
			return;
		}
		if (nextShot > 0) {
			nextShot--;
		}
		LivingEntity t = owner == null || !suit.powered() || suit.reactorCharge() <= 1f ? null : target(level, owner, pet);
		suit.petTarget(t);
		if (t != foe) {
			foe = t;
			faced = false;
		}
		if (t != null && quiet >= PetPlates.FOLD_AFTER) { // they rise and turn first
			nextShot = Math.max(nextShot, PetPlates.UNFOLD);
			IronManSuitUpSounds.playOn(suit, 1.0, 0, IronManSuitUpSounds.UNLOCK, 0.45f, 1.5f);
		}
		quiet = t == null ? quiet + 1 : 0;
		if (t != null && nextShot == 0 && faced) {
			nextShot = SHOT_TICKS;
			shoot(level, owner, pet, t);
		} else if (quiet >= EraThree.QUIET_TICKS && !PetFlight.airborne(pet) && suit.tickCount % 20 == 0) {
			suit.charge(IronManEnergy.capacity(suit.suitId()) * EraThree.QUIET_REGEN); // as a quiet suit in Stay does
		}
	}

	/**
	 * v0.18.11 (user's film: "the sitting dog fires while its head and body face the other way"): it looks at what it shoots, all the while; with
	 * them behind it, its body turns too, sitting or not (on the move it stops for that, just before the shot). After everything has ticked,
	 * or the dog's own wish to look at its owner would pull its head away again.
	 */
	void look() {
		LivingEntity pet = foe == null || suit.lendStage() != IronManSentryEntity.LEND_WORN ? null : wearer();
		if (pet == null || foe.isRemoved() || foe.level() != pet.level()) {
			foe = null;
			turning = faced = false;
			return;
		}
		if (PetBody.steered(pet)) { // its rider's to turn: only the emitters swing round
			turning = false;
			faced = true;
			return;
		}
		if (!turning) {
			turning = true;
			headYaw = pet.getYHeadRot();
			headPitch = pet.getXRot();
		}
		Vec3 to = foe.getBoundingBox().getCenter().subtract(pet.getEyePosition());
		float yaw = to.horizontalDistanceSqr() < 0.01 ? headYaw : (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90f;
		float pitch = Mth.clamp((float) (-Mth.atan2(to.y, to.horizontalDistance()) * Mth.RAD_TO_DEG), -40f, 30f);
		float off = Mth.degreesDifferenceAbs(pet.yBodyRot, yaw);
		boolean walking = pet instanceof Mob m && !m.getNavigation().isDone();
		if (off > NECK && walking && nextShot <= TURN_TICKS) {
			((Mob) pet).getNavigation().stop();
			walking = false;
		}
		if (!walking) {
			SentryLend.turnBody(pet, yaw);
		}
		headYaw = Mth.approachDegrees(headYaw, pet.yBodyRot + Mth.clamp(Mth.wrapDegrees(yaw - pet.yBodyRot), -NECK - 10f, NECK + 10f), 24f);
		headPitch = Mth.approachDegrees(headPitch, pitch, 12f);
		pet.setYHeadRot(headYaw);
		pet.setXRot(headPitch);
		faced = Mth.degreesDifferenceAbs(headYaw, yaw) < 12f && Mth.degreesDifferenceAbs(pet.yBodyRot, yaw) < NECK + 10f;
	}

	/** What it is biting, whoever hurt its owner, whoever hurt it, what its owner is fighting, else the nearest threat: in reach and in sight, by the Sentry's own rules. */
	private LivingEntity target(ServerLevel level, ServerPlayer owner, LivingEntity pet) {
		LivingEntity[] first = { pet instanceof Mob m ? m.getTarget() : null,
				owner.tickCount - owner.getLastHurtByMobTimestamp() < HeroTargets.RECENT_ATTACK_TICKS ? owner.getLastHurtByMob() : null,
				pet.tickCount - pet.getLastHurtByMobTimestamp() < HeroTargets.RECENT_ATTACK_TICKS ? pet.getLastHurtByMob() : null,
				owner.tickCount - owner.getLastHurtMobTimestamp() < HeroTargets.RECENT_ATTACK_TICKS ? owner.getLastHurtMob() : null };
		for (int i = 0; i < first.length; i++) {
			if (first[i] != null && mayShoot(level, owner, pet, first[i], i == 2)) {
				return first[i];
			}
		}
		LivingEntity best = null;
		for (LivingEntity e : HeroTargets.hostiles(level, owner, HeroTargets.around(pet.position(), SHOT_RANGE))) {
			if ((best == null || e.distanceToSqr(pet) < best.distanceToSqr(pet)) && mayShoot(level, owner, pet, e, false)) {
				best = e;
			}
		}
		return best;
	}

	/** {@code hurtDog}: it bit the dog, which is reason enough on its own. Never a villager or anybody's tamed animal. */
	static boolean mayShoot(ServerLevel level, ServerPlayer owner, LivingEntity pet, LivingEntity e, boolean hurtDog) {
		if (e == pet || !e.isAlive() || e.level() != level || e.distanceTo(pet) > SHOT_RANGE || e instanceof AbstractVillager
				|| HeroTargets.ownerOf(e) != null && !(e instanceof net.minecraft.world.entity.monster.Enemy)) {
			return false;
		}
		if (hurtDog ? !HeroTargets.canHarm(owner, e) || e instanceof net.minecraft.world.entity.player.Player p && com.projecthero.mod.squad.Squads.sparesFromHarm(owner, p)
				: !HeroTargets.isHostile(owner, e)) {
			return false;
		}
		return level.clip(new ClipContext(shoulders(pet), e.getBoundingBox().getCenter(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, pet))
				.getType() == HitResult.Type.MISS;
	}

	private static Vec3 shoulders(LivingEntity pet) {
		return PetBody.shoulders(pet);
	}

	private void shoot(ServerLevel level, ServerPlayer owner, LivingEntity pet, LivingEntity t) {
		Vec3 end = t.getBoundingBox().getCenter();
		EraThreeCommon.sentryActing = true;
		try {
			if (EraOneMk34Access.hit(owner, t, SHOT_DAMAGE)) { // the owner's hit: their credit, and a boss's threat goes to them
				EraOneMk34Access.shove(t, shoulders(pet), 0.15, 0.05);
			}
		} finally {
			EraThreeCommon.sentryActing = false;
		}
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, end.x, end.y, end.z, 5, 0.15, 0.15, 0.15, 0.05);
		IronManSounds.play(suit, IronManSounds.REPULSOR_BLAST, 0.45f, 1.5f);
		suit.drain(IronManEnergy.capacity(suit.suitId()) * EraThree.SHOT_COST);
		suit.petShot();
	}

	/** It stands still for the fitting; sitting stays sitting. */
	private static void hold(LivingEntity pet) {
		if (pet instanceof Mob m) {
			m.getNavigation().stop();
		}
		pet.setDeltaMovement(0.0, Math.min(0.0, pet.getDeltaMovement().y), 0.0);
	}

	private void face(LivingEntity pet, float step) {
		Vec3 to = pet.position().subtract(suit.position());
		if (to.horizontalDistanceSqr() > 1.0e-4) {
			suit.setYRot(Mth.approachDegrees(suit.getYRot(), (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90f, step));
			suit.setYHeadRot(suit.getYRot());
		}
	}

	private static double besideBy(LivingEntity pet) {
		PetBody b = PetBody.of(pet);
		return (b == null ? PetBody.WOLF : b).beside() * PetBody.size(pet);
	}

	/** Room for the suit to stand by the dog: its right side first, then round it; walled in, over it. */
	private Vec3 beside(ServerLevel level, LivingEntity pet) {
		for (int pass = 0; pass < 2; pass++) {
			for (float turn : new float[] { 90f, -90f, 45f, -45f, 135f, -135f, 0f, 180f }) {
				Vec3 at = pet.position().add(Vec3.directionFromRotation(0f, pet.getYRot() + turn).scale(besideBy(pet)));
				var box = suit.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(at.add(0, 0.05, 0)).deflate(0.02);
				if (level.noCollision(suit, box) && (pass > 0 || !level.noCollision(suit, box.move(0, -1.1, 0)))) {
					return at;
				}
			}
		}
		return pet.position();
	}

	private static void clamp(ServerLevel level, LivingEntity pet, PetPlates.Part p) {
		boolean face = p.name().equals("FACE");
		IronManSuitUpSounds.playOn(pet, 0.5, 0, face ? IronManSuitUpSounds.FACEPLATE_SHUT : p.name().equals("HELMET") ? IronManSuitUpSounds.LOCK_HEAVY : IronManSuitUpSounds.LOCK,
				face ? 0.9f : 0.5f, 1.1f + p.start() * 0.006f);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, pet.getX(), pet.getY() + pet.getBbHeight() * 0.6, pet.getZ(), 2, 0.3, 0.2, 0.3, 0.03);
	}

	/** The wolf's own shake, as after a swim; any other pet has something to say about it. */
	private static void shake(ServerLevel level, LivingEntity pet) {
		if (pet instanceof Wolf) {
			level.broadcastEntityEvent(pet, (byte) 8);
			level.playSound(null, pet.getX(), pet.getY(), pet.getZ(), SoundEvents.WOLF_SHAKE, SoundSource.NEUTRAL, 0.5f, 1.0f);
		} else if (pet instanceof Mob m) {
			m.playAmbientSound();
		}
	}
}
