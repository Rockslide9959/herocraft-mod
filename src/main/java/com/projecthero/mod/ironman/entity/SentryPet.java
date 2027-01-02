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
 * to one tamed wolf. It comes down on the dog from above and folds itself round it ({@link PetAbove}; where there is no room for that it lands
 * beside it and goes over plate by plate, {@link PetPlates}) and stays until it is called back, broken
 * or the dog is gone; then the plates go back the same way and the suit flies home. All of it is a state of the standing suit's own entity
 * ({@link IronManSentryEntity#PHASE_LEND}), which holds the four stacks throughout, follows the dog about unseen and is saved with it.
 */
final class SentryPet {
	/** The shoulder emitters: this often, this far; how hard is {@link PetBoost#shot}. */
	static final int SHOT_TICKS = 30;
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
	/** How high over the animal's feet it hangs before it comes down on it; 0 = no room up there: it lands beside it. And the clock when it was called back. */
	private double over;
	private float turned;
	/** Where on the animal it climbs off, as it was when it started. */
	private PetClimb.Points climb;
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

	/** Young ones too (v0.18.12). */
	static boolean fits(LivingEntity pet) {
		return pet.isAlive() && !pet.isRemoved() && pet.getScale() > 0.8f && pet.getScale() < 1.2f;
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
		if (pet == null && suit.overPet()) { // gone while it was closing round it: it opens again by itself
			if (left && owner != null && suit.stepKind() == IronManSentryEntity.STEP_PET_ABOVE) {
				SentryLend.say(owner, ChatFormatting.GOLD, "pet_left", SentryLend.name(suit));
			}
			if (suit.stepKind() == IronManSentryEntity.STEP_PET_ABOVE) {
				unfold(suit);
			} else {
				suit.setStepper(suit, IronManSentryEntity.STEP_PET_ABOVE_OFF);
				unfolding(null, suit.stageTicks());
			}
			return;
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
				if (suit.overPet()) {
					folding(level, pet, t);
					return;
				}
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
				if (suit.overPet()) {
					unfolding(pet, t);
					return;
				}
				if (t % 4 == 1 && t < PetPlates.OFF_TICKS - 4) {
					IronManSuitUpSounds.playOn(suit, 1.0, 0, IronManSuitUpSounds.UNLOCK, 0.5f, 1.0f + t * 0.01f);
				}
				if (t >= PetPlates.OFF_TICKS) {
					speak(pet);
					suit.lendDone();
				}
			}
		}
	}

	/** All of it is on. */
	private void on(ServerLevel level, LivingEntity pet) {
		suit.noPhysics = true;
		suit.chargeNow();
		suit.setStepper(pet, IronManSentryEntity.STEP_PET);
		suit.lendStage(IronManSentryEntity.LEND_WORN);
		IronManSuitUpSounds.playOn(pet, 0.5, 0, IronManSuitUpSounds.REACTOR_ON, 0.7f, 1.3f);
		speak(pet);
	}

	private void fly(ServerLevel level, ServerPlayer owner, LivingEntity pet, int t) {
		if (owner == null || suit.tripShutIn()) {
			suit.lendDone();
			SentrySend.cantGo(suit, pet); // the next closest one instead
			return;
		}
		if (spot == null || !suit.noPhysics && t % 5 == 0) {
			spot = place(level, pet);
		}
		if (!suit.noPhysics && !suit.travel(pet, spot)) {
			return; // v0.18.11: round what is in the way; no way in: it waits outside
		}
		suit.noPhysics = true; // the last steps: over it, or down beside it
		hold(pet);
		if (over > 0) {
			spot = place(level, pet); // it may have moved, or lain down
			if (over <= 0) {
				suit.noPhysics = false; // under a roof by now: round to its side
				return;
			}
		} else if (spot.distanceTo(pet.position()) > besideBy(pet) + 0.6) {
			spot = beside(level, pet);
		}
		Vec3 step = spot.subtract(suit.position()).scale(0.3);
		if (over > 0) {
			suit.setYRot(Mth.approachDegrees(suit.getYRot(), pet.yBodyRot, 25f));
			suit.setYHeadRot(suit.getYRot());
		} else {
			face(pet, 25f);
		}
		suit.moveTo(suit.getX() + step.x, suit.getY() + step.y, suit.getZ() + step.z, suit.getYRot(), 0f);
		if (suit.position().distanceTo(spot) < 0.12 && over > 0) {
			suit.hangOver(spot, suit.getYRot());
			suit.setStepper(pet, IronManSentryEntity.STEP_PET_ABOVE);
			suit.lendStage(IronManSentryEntity.LEND_CLOSE);
			IronManSuitUpSounds.playOn(suit, 1.0, 0, IronManSuitUpSounds.THRUSTER, 0.7f, 1.2f);
			return;
		}
		if (suit.position().distanceTo(spot) < 0.12) {
			suit.noPhysics = false;
			suit.landed();
			suit.moveTo(spot.x, spot.y, spot.z, suit.getYRot(), 0f);
			suit.setStepper(pet, IronManSentryEntity.STEP_PET_ON);
			suit.lendStage(IronManSentryEntity.LEND_CLOSE);
			IronManSounds.play(suit, IronManSounds.POD_LAND, 0.4f, 1.4f);
		}
	}

	// ------------------------------------------------------------------ v0.18.11 from above (user: "the armour flies above the pet and then descend and opens up and closes and folds around the pet")

	/** Where it goes to: over the animal, if there is room for it to come down from there; else beside it. */
	private Vec3 place(ServerLevel level, LivingEntity pet) {
		over = room(level, pet);
		return over > 0 ? pet.position().add(0, over, 0) : beside(level, pet);
	}

	/** How high over the animal's feet it can hang and come down without going through a block: a full drop, or a shorter one; 0 = not at all. */
	private double room(ServerLevel level, LivingEntity pet) {
		double top = PetBody.top(pet);
		Vec3 at = pet.position(), fwd = Vec3.directionFromRotation(0f, pet.yBodyRot);
		double wide = pet.getBbWidth() / 2 + 0.15;
		if (!level.noCollision(suit, new net.minecraft.world.phys.AABB(at.x - wide, at.y + Math.min(1.0, top * 0.6), at.z - wide, at.x + wide, at.y + top + 0.5, at.z + wide))) {
			return 0;
		}
		for (double gap : new double[] { 0.55, 0.3, 0.1 }) {
			double up = top + gap;
			boolean clear = level.noCollision(suit, suit.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(at.add(0, up, 0)));
			for (double way : new double[] { 0.75, -0.75 }) { // it leans forward as it comes: its head and its boots swing out
				Vec3 end = at.add(fwd.scale(way));
				clear &= level.noCollision(suit, new net.minecraft.world.phys.AABB(end.x - 0.3, at.y + top, end.z - 0.3, end.x + 0.3, at.y + up + (way > 0 ? 1.4 : 0.6), end.z + 0.3));
			}
			if (clear) {
				return up;
			}
		}
		return 0;
	}

	/** Coming down and shutting: it hangs on to the animal all the while; its sounds, and when it is on. */
	private void folding(ServerLevel level, LivingEntity pet, int t) {
		suit.hangOver(pet.position().add(0, over, 0), Mth.approachDegrees(suit.getYRot(), pet.yBodyRot, 25f));
		int c = t + PetAbove.START;
		if (c < PetAbove.JETS_OUT - 4 && c % 14 == 0) { // hanging there, then easing itself down
			IronManSuitUpSounds.playOn(suit, 0.5, 0, IronManSuitUpSounds.THRUSTER, c < 10 ? 0.5f : 0.7f, 1.25f - Math.max(0, c) * 0.008f);
		}
		if (c == 10) {
			IronManSuitUpSounds.playOn(suit, 1.0, 0, IronManSuitUpSounds.ARM_SERVO, 0.6f, 1.1f);
		}
		if (c > 10 && c < 36 && c % 4 == 0) { // its front opens, its limbs let go
			IronManSuitUpSounds.playOn(suit, 0.5, 0, IronManSuitUpSounds.UNLOCK, 0.45f, 1.0f + c * 0.01f);
		}
		if (c == (int) PetAbove.LANDED) {
			IronManSuitUpSounds.playOn(pet, 0.5, 0, IronManSuitUpSounds.LOCK_HEAVY, 0.7f, 1.0f);
			IronManSounds.play(suit, IronManSounds.POD_LAND, 0.35f, 1.5f);
			level.sendParticles(ParticleTypes.CLOUD, pet.getX(), pet.getY() + 0.1, pet.getZ(), pet.getBbWidth() > 1f ? 10 : 4, pet.getBbWidth() * 0.6, 0.02, pet.getBbWidth() * 0.6, 0.03);
		}
		if (c > PetAbove.LANDED && c < PetAbove.FACE && c % 3 == 0) { // panel after panel turns over and shuts
			boolean shut = c > 55;
			IronManSuitUpSounds.playOn(pet, 0.5, 0, shut && c % 2 == 0 ? IronManSuitUpSounds.LOCK : IronManSuitUpSounds.UNLOCK, 0.45f, 1.0f + (c - 47) * 0.012f);
			if (shut) {
				level.sendParticles(ParticleTypes.ELECTRIC_SPARK, pet.getX(), pet.getY() + pet.getBbHeight() * 0.6, pet.getZ(), 2, 0.3, 0.2, 0.3, 0.03);
			}
		}
		if (c == (int) PetAbove.TICKS - 3) {
			IronManSuitUpSounds.playOn(pet, 0.5, 0, IronManSuitUpSounds.FACEPLATE_SHUT, 0.9f, 1.1f);
		}
		if (c >= PetAbove.ON_TICKS) {
			on(level, pet);
		}
	}

	/** Called back half way, or the animal is gone ({@code who} = the suit itself): what it did, backwards. */
	private void unfold(Entity who) {
		turned = suit.stageTicks() + PetAbove.START;
		suit.petTarget(null);
		suit.setStepper(who, IronManSentryEntity.STEP_PET_ABOVE_OFF);
		suit.lendStage(IronManSentryEntity.LEND_OPEN);
		IronManSounds.play(suit, IronManSounds.RELEASE, 0.6f, 1.2f);
	}

	private void unfolding(LivingEntity pet, int t) {
		if (pet != null) {
			suit.hangOver(pet.position().add(0, over, 0), pet.yBodyRot);
		}
		float c = turned - t * PetAbove.BACK_SPEED;
		if (t % 3 == 1 && c > 10f) {
			IronManSuitUpSounds.playOn(suit, 1.0, 0, IronManSuitUpSounds.UNLOCK, 0.45f, 1.1f + t * 0.01f);
		}
		if (t % 12 == 6) {
			IronManSuitUpSounds.playOn(suit, 0.5, 0, IronManSuitUpSounds.THRUSTER, 0.6f, 1.2f);
		}
		if (c <= 0f) {
			suit.homeFromTheAir(); // whole, where it began
		}
	}

	/** The animal looks up at what is coming down on it, then holds its head still. After everything has ticked. */
	private boolean lookUp() {
		LivingEntity pet = suit.stepKind() == IronManSentryEntity.STEP_PET_ABOVE ? wearer() : null;
		if (pet == null) {
			return false;
		}
		if (!PetBody.steered(pet)) {
			pet.setXRot(-PetAbove.lookUp(suit.stageTicks() + PetAbove.START));
			pet.setYHeadRot(pet.yBodyRot);
		}
		return true;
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
		if (suit.overPet()) {
			unfold(pet);
			return;
		}
		// v0.18.11: with Micro-Repeaters it flies to its owner in parts, but back to its place it climbs off by itself (whom: PetClimbs)
		if ((suit.recalling() || PetClimbs.of(pet) == null) && suit.partsBack(pet)) {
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

	/** Off it by itself (user: "build arm off of the dog and then pick itself off of the dog"): false when it is broken, or has no room beside it. Somebody in the saddle stays there ({@link PetClimbs#holds}). */
	private boolean climbOff(ServerLevel level, LivingEntity pet) {
		PetClimb.Points on = PetClimbs.of(pet);
		Vec3 at = on == null || suit.integrity() <= 0f || suit.lendStage() != IronManSentryEntity.LEND_WORN ? null : climbSpot(level, pet, on.lowered(PetBody.low(pet, 0f)));
		if (at == null) {
			return false;
		}
		climb = on;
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
	private Vec3 climbSpot(ServerLevel level, LivingEntity pet, PetClimb.Points on) {
		Vec3 best = null;
		for (float side : new float[] { 1f, -1f }) {
			Vec3 right = Vec3.directionFromRotation(0f, pet.yBodyRot + 90f).scale(side), fwd = Vec3.directionFromRotation(0f, pet.yBodyRot);
			Vec3 at = ground(level, pet, pet.position().add(right.scale(on.beside())));
			Vec3 hand = pet.position().add(right.scale(on.handSide())).add(fwd.scale(on.handFwd()));
			hand = on.onBack() ? hand.add(0, on.back(), 0) : ground(level, pet, hand);
			if (at == null || hand == null || !on.onBack() && Math.abs(hand.y - at.y) > 0.6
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
		PetClimb.Points on = climb == null ? null : climb.lowered(PetBody.low(pet, 0f));
		if (PetClimb.at(t, quick, PetClimb.SLAM) && on != null) {
			Vec3 out = suit.position().subtract(pet.position()).multiply(1, 0, 1).normalize();
			Vec3 hand = pet.position().add(out.scale(on.handSide())).add(Vec3.directionFromRotation(0f, suit.getYRot()).scale(on.handFwd()));
			Vec3 floor = on.onBack() ? hand.add(0, on.back(), 0) : ground(level, pet, hand);
			hand = floor == null ? hand : floor;
			var under = level.getBlockState(net.minecraft.core.BlockPos.containing(hand.add(0, -0.1, 0)));
			if (!under.isAir() && !on.onBack()) {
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
			speak(pet); // it is rid of the lot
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
		if (lookUp()) {
			return;
		}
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
			if (EraOneMk34Access.hit(owner, t, com.projecthero.mod.dampener.DampenedTech.petShot(owner, pet, PetBoost.shot(suit.suitId())))) { // the owner's hit: their credit, and a boss's threat goes to them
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
		if (pet instanceof net.minecraft.world.entity.animal.horse.AbstractHorse h && h.isEating()) {
			h.setEating(false); // head up: the faceplate is on its way there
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
		b = b == null ? PetBody.WOLF : b;
		return pet.isBaby() ? b.beside() - b.side() * (1 - PetBody.size(pet)) : b.beside() * PetBody.size(pet); // (the suit is as big beside a young one)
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

	/** A pet has something to say about it. Not the dog: its shake is the wet one, with drops flying off a dry dog (user: "is it a bug?"). */
	private static void speak(LivingEntity pet) {
		if (!(pet instanceof Wolf) && pet instanceof Mob m) {
			m.playAmbientSound();
		}
	}
}
