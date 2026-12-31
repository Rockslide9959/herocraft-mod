package com.projecthero.mod.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.projecthero.mod.client.FlightPoseHelper;
import com.projecthero.mod.item.ModItems;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * The limb half of the flight pose (the body tilt lives in {@code PlayerRendererMixin}); together
 * they produce THOR_DESIGN.md's "hammer arm extended" flight look.
 *
 * <p>Only {@link FlightPoseHelper.Tier#FAST} (sprinting) raises the arm at all -- straight along
 * the body's own "up" axis, which the accompanying 90-degree body tilt then lays flat along the
 * direction of travel: the superman pose. {@link FlightPoseHelper.Tier#HOVER} used to raise the arm
 * the same way for an overhead-whirl pose, but standing still in the air with the hammer held
 * overhead read as an unnatural "backwards" grip, so hovering now leaves the arm alone entirely --
 * {@link FlightPoseHelper#armRaise} is 0 for hover, and this whole injection is a no-op for it.
 *
 * <p>Everything is applied as a lerp from vanilla's result toward the target, weighted by
 * {@link FlightPoseHelper#armRaise}, so entering/leaving the pose is a smooth transition rather
 * than a snap. Applies to every humanoid model -- including the armor layers, so the Thor suit
 * follows the pose -- but only for players with the synced flight flag set.
 */
@Mixin(HumanoidModel.class)
public abstract class HumanoidModelMixin<T extends LivingEntity> {
	/**
	 * 180 degrees in radians, negative so the arm sweeps up through the front rather than the back.
	 * ModelPart rotations are radians, and a resting arm hangs along the model's +Y (down) axis, so
	 * a half turn about X points it along the body's up axis.
	 */
	private static final float ARM_RAISED_XROT = -(float) Math.PI;
	/** The free arm tucks in along the body, so the sprint pose reads as one flat line. */
	private static final float FREE_ARM_TUCK_ZROT = 0.15f;

	@Shadow
	public ModelPart head;
	@Shadow
	public ModelPart hat;
	@Shadow
	public ModelPart rightArm;
	@Shadow
	public ModelPart leftArm;
	@Shadow
	public ModelPart rightLeg;
	@Shadow
	public ModelPart leftLeg;

	@Shadow
	public ModelPart body;

	/**
	 * v0.16.1: vanilla never resets {@code body.z} / {@code head.z} / {@code hat.z} (they are always 0 for it) and the
	 * model is shared between players, so a pose that moves them (the hip-bent suit-ups via {@code HipBend}, the Hulk
	 * kneel, Iron Man flight, Super Speed run, Super Strength landing) would otherwise leave them moved for the next
	 * player / frame. (Was in {@code HulkPose}, which ran after the All Might pose and so clobbered it.)
	 * <p>
	 * v0.18.3: at HEAD now, not TAIL. At TAIL it also ran after every pose mixin listed before this one in
	 * {@code projecthero.client.mixins.json} (same priority), undoing the torso half of a lean while the shoulder pivots
	 * kept theirs: the arms floated off the body (Saiyan's Exhausted pose, Gambit's throws and dodges). At HEAD it clears
	 * last frame's pivots before vanilla and before any pose, so mixin order no longer matters.
	 */
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("HEAD"))
	private void projecthero$resetTorsoZ(LivingEntity entity, float limbSwing, float limbSwingAmount,
			float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
		if (entity instanceof Player) {
			this.body.z = 0.0f;
			this.head.z = 0.0f;
			this.hat.z = 0.0f;
			// v0.16.1: Wolverine's torso twist moves the x pivots too
			this.body.x = 0.0f;
			this.head.x = 0.0f;
			this.hat.x = 0.0f;
			// v0.16.4: the Hulk morph swells parts through ModelPart scale -- back to 1 for every player first
			com.projecthero.mod.client.hulk.HulkMorph.resetScale((HumanoidModel<?>) (Object) this);
		}
	}

	/**
	 * v0.17.3 (tester, the "broken neck"): vanilla {@code HumanoidModel.setupAnim} (1.21.1, checked in the bytecode) sets the
	 * head's x/y rotation, the body's x/y rotation, every limb's x/y/z rotation and the y pivots each frame -- but never
	 * {@code head.zRot} or {@code body.zRot}, and the player model is one shared instance. Queen Bee's long transformation
	 * lerped the head toward a haughty tilt ({@code head.zRot} from its own last value), so the tilt stayed on the model for
	 * good: through /kill, a world change, other players. Every pose in the mod that rolls the head or body has the same
	 * hazard, so the roll goes back to the model's rest pose here, at HEAD, before vanilla and before any pose: a pose only
	 * lasts the frame it is applied in. (The x/z pivots are put back at HEAD too, by {@link #projecthero$resetTorsoZ}, the legs' x
	 * pivots by {@code HumanoidModelLimbRegistryMixin}; the scale by {@code HulkMorph.resetScale}.) Players only -- a mob
	 * model's own rest pose is its business.
	 */
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("HEAD"))
	private void projecthero$resetRoll(LivingEntity entity, float limbSwing, float limbSwingAmount,
			float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
		if (entity instanceof Player) {
			com.projecthero.mod.client.PoseRest.resetUnmanaged((HumanoidModel<?>) (Object) this);
		}
	}

	/** v0.18.11: held by the Hulkbuster I's workshop pod, the limbs go where its arms put them. */
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void projecthero$hulkbusterWorkshop(LivingEntity entity, float limbSwing, float limbSwingAmount,
			float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
		com.projecthero.mod.client.ironman.hulkbuster1.WorkshopView.pose(entity, (HumanoidModel<?>) (Object) this);
	}

	/** v0.18.11: whoever stands in a metro train stands and walks there; only those on a seat sit. */
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("HEAD"))
	private void projecthero$metroStand(LivingEntity entity, float limbSwing, float limbSwingAmount,
			float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
		if (entity.getVehicle() instanceof com.projecthero.mod.city.metro.MetroTrainEntity t && !t.sits(entity)) {
			((HumanoidModel<?>) (Object) this).riding = false;
		}
	}

	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void projecthero$metroWalk(LivingEntity entity, float limbSwing, float limbSwingAmount,
			float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
		if (entity.getVehicle() instanceof com.projecthero.mod.city.metro.MetroTrainEntity t && t.known(entity) != null && !t.sits(entity)) {
			var q = t.known(entity);
			HumanoidModel<?> m = (HumanoidModel<?>) (Object) this;
			float pt = net.minecraft.client.Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
			float w = net.minecraft.util.Mth.lerp(pt, q.walkedO, q.walked) * 1.2f;
			float k = Math.min(1, q.pace);
			m.rightLeg.xRot += net.minecraft.util.Mth.cos(w * 0.6662f) * 1.2f * k;
			m.leftLeg.xRot -= net.minecraft.util.Mth.cos(w * 0.6662f) * 1.2f * k;
			m.rightArm.xRot -= net.minecraft.util.Mth.cos(w * 0.6662f) * 0.8f * k;
			m.leftArm.xRot += net.minecraft.util.Mth.cos(w * 0.6662f) * 0.8f * k;
		}
	}

	/** v0.17.7 (user): stepping into a standing Mk I / Mk II after its eject (StandingSuitEntity) -- standing, not sat. */
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("HEAD"))
	private void projecthero$hulkbusterPodStand(LivingEntity entity, float limbSwing, float limbSwingAmount,
			float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
		if (entity.getVehicle() instanceof com.projecthero.mod.ironman.crate.StandingSuitEntity || entity.getVehicle() instanceof com.projecthero.mod.incursion.entity.WitchHexEntity
				|| entity.getVehicle() instanceof com.projecthero.mod.incursion.entity.IncursionDoomEntity) { // v0.18.11: frozen, or held by the throat
			((HumanoidModel<?>) (Object) this).riding = false;
		}
	}

	/**
	 * v0.16.1: while Wolverine's claws are out every swing is one of his claw moves ({@code WolverineClawPose}), which
	 * own the arms outright -- vanilla's punch swing (and its body twist) must not layer on top.
	 */
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("HEAD"))
	private void projecthero$wolverineNoPunch(LivingEntity entity, float limbSwing, float limbSwingAmount,
			float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
		if (entity instanceof Player player && com.projecthero.mod.client.wolverine.WolverineClawPose.ownsArms(player,
				Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false))) {
			((HumanoidModel<?>) (Object) this).attackTime = 0.0f;
		}
	}

	/**
	 * v0.14.31: the Kingpin's Cane strikes (overhead strike / side swipe / thrust) over vanilla's arm swing, for players
	 * and any non-Syndicate mob holding the cane ({@code SyndicateModel} plays them for the Kingpin itself, under his own
	 * move poses). Declared first so every power pose injected after it wins over a strike.
	 */
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void projecthero$kingpinCaneStrike(LivingEntity entity, float limbSwing, float limbSwingAmount,
			float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
		if (!(entity instanceof com.projecthero.mod.syndicate.entity.SyndicateCriminal)
				&& com.projecthero.mod.syndicate.KingpinCaneSwing.wielding(entity)) {
			com.projecthero.mod.client.syndicate.KingpinCanePose.apply(entity, (HumanoidModel<?>) (Object) this);
		}
	}

	/**
	 * Web-swing pose (v0.6.17): the arm that fired this swing's web is thrown up toward the line, so a
	 * swinging Spider-Man looks like he just shot a web into the sky and is hanging from it. The hand
	 * alternates each swing ({@code SpiderManState.swingHandRight}), matching the web line's origin in
	 * {@code SpiderWebLineRenderer}.
	 */
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void projecthero$spiderSwingArm(LivingEntity entity, float limbSwing, float limbSwingAmount,
			float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
		if (!(entity instanceof Player player)
				|| !com.projecthero.mod.spider.SpiderSwing.isSwinging(player)) {
			return;
		}
		com.projecthero.mod.spider.data.SpiderManState s = player.getAttachedOrElse(
				com.projecthero.mod.attachment.ModAttachments.SPIDER_MAN_STATE, null);
		if (s == null) {
			return;
		}
		// v0.16.1: Spider-Man's own swing is posed by SpiderSwingPose (aimed at the anchor every frame) -- this fixed arm
		// is only the fallback for anyone else swinging (e.g. a power without the Spider-Man pose)
		if (s.hasPower) {
			return;
		}
		ModelPart arm = s.swingHandRight ? this.rightArm : this.leftArm;
		arm.xRot = -2.65f;
		arm.yRot = 0.0f;
		arm.zRot = s.swingHandRight ? -0.15f : 0.15f;
	}

	/**
	 * Wolverine Claw Dash: arms thrust forward past the tilted body (so they point along the line of
	 * travel), claws leading, legs trailing, head kept up on the target.
	 */
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void projecthero$clawDashPose(LivingEntity entity, float limbSwing, float limbSwingAmount,
			float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
		if (!(entity instanceof Player player)
				|| com.projecthero.mod.client.wolverine.WolverineDashPose.amount(player) <= 0.0f) {
			return;
		}
		float lean = (float) Math.toRadians(com.projecthero.mod.client.wolverine.WolverineDashPose.LEAN_DEGREES);
		float armX = -(1.5708f + lean);
		this.rightArm.xRot = armX;
		this.rightArm.yRot = -0.14f;
		this.rightArm.zRot = 0.0f;
		this.leftArm.xRot = armX;
		this.leftArm.yRot = 0.14f;
		this.leftArm.zRot = 0.0f;
		this.rightLeg.xRot = 0.25f;
		this.rightLeg.yRot = 0.0f;
		this.leftLeg.xRot = -0.15f;
		this.leftLeg.yRot = 0.0f;
		this.head.xRot -= lean * 0.85f;
		this.hat.xRot = this.head.xRot;
	}

	/**
	 * v0.13.9: Wolverine's right-click claw guard -- both forearms raised in front of his face and angled in so
	 * the claws cross in an X. Driven by the synced blocking flag, so every viewer sees it.
	 */
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void projecthero$wolverineGuardPose(LivingEntity entity, float limbSwing, float limbSwingAmount,
			float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
		if (!(entity instanceof Player player) || !com.projecthero.mod.wolverine.WolverineBlock.isBlocking(player)) {
			return;
		}
		this.rightArm.xRot = -1.95f;
		this.rightArm.yRot = -0.62f;
		this.rightArm.zRot = 0.12f;
		this.leftArm.xRot = -1.95f;
		this.leftArm.yRot = 0.62f;
		this.leftArm.zRot = -0.12f;
	}

	/** All Might's Smash / transformation poses (v0.12.33): driven by the synced power state, so every viewer and the armour shell agree. */
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void projecthero$allMightPose(LivingEntity entity, float limbSwing, float limbSwingAmount,
			float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
		if (entity instanceof Player player) {
			// v0.15.16: Punisher gun handling (low ready / aim / sprint / reload / roll tuck / Adrenaline stab) -- first, so
			// every power pose below still wins over it
			com.projecthero.mod.client.punisher.PunisherGunPose.apply(player, (HumanoidModel<?>) (Object) this, limbSwing, limbSwingAmount);
			com.projecthero.mod.client.allmight.AllMightPose.apply(player, (HumanoidModel<?>) (Object) this);
			// v0.13.15: Banner on his knees through the unwilling Hulk change
			com.projecthero.mod.client.hulk.HulkPose.apply(player, (HumanoidModel<?>) (Object) this);
			// v0.16.4: Banner swelling through the morph into the Hulk (and back)
			com.projecthero.mod.client.hulk.HulkMorph.applyBulge(player, (HumanoidModel<?>) (Object) this,
					com.projecthero.mod.client.ironman.IronManFlightPose.firstPersonHand);
			// v0.17.2: the long Omnitrix transformation's swell (Four Arms)
			com.projecthero.mod.client.omnitrix.OmnitrixSequenceClient.applyBulge(player, (HumanoidModel<?>) (Object) this,
					com.projecthero.mod.client.ironman.IronManFlightPose.firstPersonHand);
			// v0.13.19: Symbiote move animations + suit-up pose
			com.projecthero.mod.client.symbiote.SymbiotePose.apply(player, (HumanoidModel<?>) (Object) this);
			// v0.13.19: Moon Knight moves, glide / shroud stances
			com.projecthero.mod.client.moonknight.MoonKnightPose.apply(player, (HumanoidModel<?>) (Object) this);
			// v0.16.1: Spider-Man -- the 18 moves, the stances, the swing body and the superhero landing
			com.projecthero.mod.client.spider.SpiderPose.apply(player, (HumanoidModel<?>) (Object) this);
			// v0.16.2: the Suit v2's Web Wings glide (arms spread, legs together)
			com.projecthero.mod.client.spider.SpiderWebWingsClient.applyPose(player, (HumanoidModel<?>) (Object) this);
			// v0.16.3: the head-first dive on a long fall
			com.projecthero.mod.client.spider.SpiderDiveClient.applyPose(player, (HumanoidModel<?>) (Object) this);
			// v0.14.7: the Super Speed run (Speed Mode / Overdrive) -- before the move poses, which win over it
			com.projecthero.mod.client.mutation.v0145.SpeedRunPose.apply(player, (HumanoidModel<?>) (Object) this, limbSwing);
			// v0.17.1: the Speed Force Speedster's skating run (and its move poses)
			com.projecthero.mod.client.speedforce.SpeedForcePose.apply(player, (HumanoidModel<?>) (Object) this, limbSwing);
			// v0.13.22: experimental mutation move animations
			com.projecthero.mod.client.mutation.MutationPose.apply(player, (HumanoidModel<?>) (Object) this);
			// v0.18.7: Luffy's Gear bodies (before the Elasticity limbs, which also draw his stretches)
			com.projecthero.mod.client.luffy.LuffyLimbs.apply(player, (HumanoidModel<?>) (Object) this);
			// v0.16.5: Elasticity -- the limbs really stretch, the balloon / canopy bodies, the coil
			com.projecthero.mod.client.mutation.ElasticityClient.applyLimbs(player, (HumanoidModel<?>) (Object) this);
			// v0.17.2 round 3: Upgrade's Stretch Fist and Stretch Grapple, the same real arm
			com.projecthero.mod.client.omnitrix.alien.UpgradeClient.applyArm(player, (HumanoidModel<?>) (Object) this);
			// v0.14.5: Super Strength's superhero landing (moves bones, not just rotates them)
			com.projecthero.mod.client.mutation.v0145.StrengthLandingPose.apply(player, (HumanoidModel<?>) (Object) this);
			// v0.14.2: Max Steel armour up / power down / mode swap / Turbo Blast / Turbo Cannon
			com.projecthero.mod.client.maxsteel.MaxSteelPose.apply(player, (HumanoidModel<?>) (Object) this);
			// (v0.17.4: Green Lantern's poses moved to projecthero$greenLanternPose, after the flight pose)
			// v0.16.1: Wolverine claw slashes (left-click combo) and the claw-ability poses
			com.projecthero.mod.client.wolverine.WolverineClawPose.apply(player, (HumanoidModel<?>) (Object) this);
			// v0.16.2: the Spider-Man mask coming off / going on (H) -- last, it plays over whatever else he is doing
			com.projecthero.mod.client.spider.SpiderMaskAnim.apply(player, (HumanoidModel<?>) (Object) this);
		}
	}

	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void projecthero$flightPose(LivingEntity entity, float limbSwing, float limbSwingAmount,
			float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
		if (!(entity instanceof Player player)) {
			return;
		}

		float partialTick = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
		levelHead(player, partialTick);

		// Legs straighten in proportion to the body lean, so hero flight (which leans without raising
		// the arms) doesn't run-cycle its legs in mid-air.
		float legLean = Math.abs(FlightPoseHelper.lean(player, partialTick)) / FlightPoseHelper.LEAN_FAST_DEGREES;
		if (legLean > 0.02f) {
			float w = Math.min(1.0f, legLean);
			this.rightLeg.xRot = Mth.lerp(w, this.rightLeg.xRot, 0.0f);
			this.rightLeg.yRot = Mth.lerp(w, this.rightLeg.yRot, 0.0f);
			this.rightLeg.zRot = Mth.lerp(w, this.rightLeg.zRot, 0.0f);
			this.leftLeg.xRot = Mth.lerp(w, this.leftLeg.xRot, 0.0f);
			this.leftLeg.yRot = Mth.lerp(w, this.leftLeg.yRot, 0.0f);
			this.leftLeg.zRot = Mth.lerp(w, this.leftLeg.zRot, 0.0f);
		}

		// Hero flight (Wind/rock/flame): lean like Thor but keep the arms pinned straight down at the
		// sides instead of letting them run-cycle in the air. v0.17.5: weighted by a ramp, not switched on at 5 degrees of lean.
		float heroW = FlightPoseHelper.heroFlightWeight(player, partialTick);
		if (heroW > 0.0f
				&& !com.projecthero.mod.client.mutation.FlightClient.posing(player)) { // v0.16.5: Flight's move poses win
			float w = Math.min(1.0f, legLean) * heroW;
			this.rightArm.xRot = Mth.lerp(w, this.rightArm.xRot, 0.0f);
			this.rightArm.yRot = Mth.lerp(w, this.rightArm.yRot, 0.0f);
			this.rightArm.zRot = Mth.lerp(w, this.rightArm.zRot, 0.05f);
			this.leftArm.xRot = Mth.lerp(w, this.leftArm.xRot, 0.0f);
			this.leftArm.yRot = Mth.lerp(w, this.leftArm.yRot, 0.0f);
			this.leftArm.zRot = Mth.lerp(w, this.leftArm.zRot, -0.05f);
		}

		projecthero$flightFeelLimbs(player, partialTick, ageInTicks);

		float raise = FlightPoseHelper.armRaise(player, partialTick);
		if (raise <= 0.001f) {
			return;
		}

		boolean mainHand = player.getMainHandItem().is(ModItems.MJOLNIR);
		boolean offHand = player.getOffhandItem().is(ModItems.MJOLNIR);
		if (!mainHand && !offHand) {
			return;
		}

		HumanoidArm hammerArm = mainHand ? player.getMainArm() : player.getMainArm().getOpposite();
		boolean hammerOnRight = hammerArm == HumanoidArm.RIGHT;
		ModelPart arm = hammerOnRight ? this.rightArm : this.leftArm;
		ModelPart freeArm = hammerOnRight ? this.leftArm : this.rightArm;

		// raise is only ever meaningfully nonzero for Tier.FAST now (see class javadoc) -- straight
		// out, no inward tilt, dead straight in the direction of flight.
		arm.xRot = Mth.lerp(raise, arm.xRot, ARM_RAISED_XROT);
		arm.yRot = Mth.lerp(raise, arm.yRot, 0.0f);
		arm.zRot = Mth.lerp(raise, arm.zRot, 0.0f);

		float tuck = hammerOnRight ? FREE_ARM_TUCK_ZROT : -FREE_ARM_TUCK_ZROT;
		freeArm.xRot = Mth.lerp(raise, freeArm.xRot, 0.0f);
		freeArm.yRot = Mth.lerp(raise, freeArm.yRot, 0.0f);
		freeArm.zRot = Mth.lerp(raise, freeArm.zRot, tuck);

		// Straighten the legs: vanilla keeps walk-cycling them mid-air, which reads as running on
		// nothing while hovering and breaks the flat line of the superman pose while sprinting.
		this.rightLeg.xRot = Mth.lerp(raise, this.rightLeg.xRot, 0.0f);
		this.rightLeg.yRot = Mth.lerp(raise, this.rightLeg.yRot, 0.0f);
		this.rightLeg.zRot = Mth.lerp(raise, this.rightLeg.zRot, 0.0f);
		this.leftLeg.xRot = Mth.lerp(raise, this.leftLeg.xRot, 0.0f);
		this.leftLeg.yRot = Mth.lerp(raise, this.leftLeg.yRot, 0.0f);
		this.leftLeg.zRot = Mth.lerp(raise, this.leftLeg.zRot, 0.0f);
	}

	/**
	 * v0.14.3: Green Lantern moves, channels, the Oath, the shield and suit-up. v0.17.4: after the generic flight pose, with
	 * Ring Flight's own hover / cruise / sprint-flight limbs ({@code GreenLanternFlightPose}) first, so the flight pose no
	 * longer pins the arms over a move made mid-air and every move still plays over the flight pose.
	 */
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void projecthero$greenLanternPose(LivingEntity entity, float limbSwing, float limbSwingAmount,
			float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
		if (entity instanceof Player player) {
			com.projecthero.mod.client.greenlantern.GreenLanternFlightPose.apply(player, (HumanoidModel<?>) (Object) this, ageInTicks);
			com.projecthero.mod.client.greenlantern.GreenLanternPose.apply(player, (HumanoidModel<?>) (Object) this);
		}
	}

	/** v0.14.21: Iron Man's own flight limb poses, take-off crouch and superhero landing. After the generic flight pose. */
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void projecthero$ironManFlightPose(LivingEntity entity, float limbSwing, float limbSwingAmount,
			float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
		if (entity instanceof Player player) {
			com.projecthero.mod.client.ironman.IronManFlightPose.apply(player, (HumanoidModel<?>) (Object) this, ageInTicks);
		}
	}

	/** v0.14.26: Iron Man attack animations -- after the flight pose so a move made mid-air overrides the flight arms. */
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void projecthero$ironManAbilityPose(LivingEntity entity, float limbSwing, float limbSwingAmount,
			float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
		if (entity instanceof Player player) {
			com.projecthero.mod.client.ironman.IronManAbilityPose.apply(player, (HumanoidModel<?>) (Object) this, ageInTicks);
		}
	}

	/** v0.14.8: the Kryptonian -- the one-fist-forward flight pose and the move poses. After the flight pose so it wins. */
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void projecthero$kryptonianPose(LivingEntity entity, float limbSwing, float limbSwingAmount,
			float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
		if (entity instanceof Player player) {
			com.projecthero.mod.client.kryptonian.KryptonianPose.apply(player, (HumanoidModel<?>) (Object) this);
			com.projecthero.mod.client.eyebeam.EyeBeamFx.pose(player, (HumanoidModel<?>) (Object) this); // v0.18.11: every other eye beam
		}
	}

	/** v0.15.13: Nova -- the fist-forward flight pose and the move poses. After the flight pose so it wins. */
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void projecthero$novaPose(LivingEntity entity, float limbSwing, float limbSwingAmount,
			float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
		if (entity instanceof Player player) {
			com.projecthero.mod.client.nova.NovaPose.apply(player, (HumanoidModel<?>) (Object) this);
		}
	}

	/** v0.16.6: the Miraculous heroes' poses (dispatched to the holder's kit). */
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void projecthero$miraculousPose(LivingEntity entity, float limbSwing, float limbSwingAmount,
			float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
		if (entity instanceof Player player) {
			com.projecthero.mod.client.miraculous.MiraculousClient.applyPose(player, (HumanoidModel<?>) (Object) this);
			com.projecthero.mod.client.dinocharge.RangerClient.applyPose(player, (HumanoidModel<?>) (Object) this); // v0.18.7
			com.projecthero.mod.client.quirk.QuirkClient.applyPose(player, (HumanoidModel<?>) (Object) this);
		}
	}

	/** v0.16.5: Ghost Rider's poses (the change, blast, bike, spin, stare, rush and the short moves). */
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void projecthero$ghostRiderPose(LivingEntity entity, float limbSwing, float limbSwingAmount,
			float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
		if (entity instanceof Player player) {
			com.projecthero.mod.client.ghostrider.GhostRiderPose.apply(player, (HumanoidModel<?>) (Object) this);
		}
	}

	/** v0.17.2: a Stand user's N pose (pointing, yare yare, hands in pockets, the JoJo pose) -- the user's body, seen by all. */
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void projecthero$standUserPose(LivingEntity entity, float limbSwing, float limbSwingAmount,
			float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
		if (entity instanceof Player player) {
			com.projecthero.mod.client.stand.StarPlatinumPose.apply(player, (HumanoidModel<?>) (Object) this);
		}
	}

	/** v0.16.5: Cyborg's poses (the cannon arm, burst, punch, grapple, dash, hover, override, scan, Boom Tube). */
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void projecthero$cyborgPose(LivingEntity entity, float limbSwing, float limbSwingAmount,
			float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
		if (entity instanceof Player player) {
			com.projecthero.mod.client.cyborg.CyborgPose.apply(player, (HumanoidModel<?>) (Object) this);
		}
	}

	/** v0.17.1: the Falcon's poses (wrist guns, wing shield, carry, hero landing and the short moves). */
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void projecthero$falconPose(LivingEntity entity, float limbSwing, float limbSwingAmount,
			float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
		if (entity instanceof Player player) {
			com.projecthero.mod.client.falcon.FalconPose.apply(player, (HumanoidModel<?>) (Object) this);
		}
	}

	/** v0.16.7 (user, Titan revamp): a Titan Shifter's Partial Shifting poses (Titan Arm, Crystal Blade, Steam Burst, Cocoon ...). */
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void projecthero$titanShifterPose(LivingEntity entity, float limbSwing, float limbSwingAmount,
			float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
		if (entity instanceof Player player) {
			com.projecthero.mod.client.titanshifter.TitanShifterPose.apply(player, (HumanoidModel<?>) (Object) this);
		}
	}

	/** v0.17.3: Undead's poses (fingers, Kurikara, the blood jets, the beams, the card). */
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void projecthero$undeadPose(LivingEntity entity, float limbSwing, float limbSwingAmount,
			float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
		if (entity instanceof Player player) {
			com.projecthero.mod.client.undead.UndeadPose.apply(player, (HumanoidModel<?>) (Object) this);
		}
	}

	/** v0.17.3: Black Panther's poses (the claws, the stance, the throw, the pounce). */
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void projecthero$blackPantherPose(LivingEntity entity, float limbSwing, float limbSwingAmount,
			float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
		if (entity instanceof Player player) {
			com.projecthero.mod.client.blackpanther.BlackPantherPose.apply(player, (HumanoidModel<?>) (Object) this);
		}
	}

	/** v0.17.7: the Super Soldier's move animations (Assemble, Counter Stance, the Barrage, the Shield Storm). */
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void projecthero$superSoldierPose(LivingEntity entity, float limbSwing, float limbSwingAmount,
			float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
		if (entity instanceof Player player) {
			com.projecthero.mod.client.supersoldier.SuperSoldierPose.apply(player, (HumanoidModel<?>) (Object) this);
		}
	}

	/** v0.16.5: Blue Beetle's poses (blaster arm, cannon, blade swings, grip, shield, flight, the bonding). */
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void projecthero$blueBeetlePose(LivingEntity entity, float limbSwing, float limbSwingAmount,
			float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
		if (entity instanceof Player player) {
			com.projecthero.mod.client.bluebeetle.BlueBeetlePose.apply(player, (HumanoidModel<?>) (Object) this);
		}
	}

	/** v0.17.3 animation round: Starfire's move and flight poses (client.starfire.StarfirePose). After the flight pose so they win. */
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void projecthero$starfirePose(LivingEntity entity, float limbSwing, float limbSwingAmount,
			float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
		if (entity instanceof Player player) {
			com.projecthero.mod.client.starfire.StarfirePose.apply(player, (HumanoidModel<?>) (Object) this);
		}
	}

	/**
	 * v0.14.4: Thor's move animations (Lightning Strike, Thunderclap, Chain Lightning, the throw, Hammer Volley, the
	 * Beam, the Wrath charge and release, the suit-up). Declared after {@link #projecthero$flightPose} so a move made
	 * mid-flight overrides the flight arm pose (the flight body lean still applies underneath).
	 */
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void projecthero$thorPose(LivingEntity entity, float limbSwing, float limbSwingAmount,
			float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
		if (entity instanceof Player player) {
			// v0.14.20: the Mjolnir / Stormbreaker melee combo swings -- before ThorPose so a Thor move wins over them
			com.projecthero.mod.client.thor.WeaponComboPose.apply(player, (HumanoidModel<?>) (Object) this);
			com.projecthero.mod.client.thor.ThorPose.apply(player, (HumanoidModel<?>) (Object) this);
			// v0.17.7: a returning Mjolnir / Stormbreaker -- the hand it lands in comes up for the catch
			com.projecthero.mod.client.thor.ThorCatchClient.applyPose(player, (HumanoidModel<?>) (Object) this);
			// v0.14.11: the Flash Ring suit-up / suit-down
			com.projecthero.mod.client.flash.FlashPose.apply(player, (HumanoidModel<?>) (Object) this);
		}
	}

	/** v0.14.21: the Iron Man suit-up / suit-down / faceplate body language (self-contained, see IronManSuitUpPose). */
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void projecthero$ironManSuitUpPose(LivingEntity entity, float limbSwing, float limbSwingAmount,
			float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
		if (entity instanceof Player player) {
			com.projecthero.mod.client.ironman.IronManSuitUpPose.apply(player, (HumanoidModel<?>) (Object) this);
			// v0.15.15: walking out of / into a Sentry Mode suit -- arms a little out, like the open suit
			com.projecthero.mod.client.ironman.IronManSentryClient.applyStepPose(player, (HumanoidModel<?>) (Object) this);
			com.projecthero.mod.client.ironman.nano.NanoView.pose(player, (HumanoidModel<?>) (Object) this); // v0.18.11
			com.projecthero.mod.client.ironman.extremis.ExtremisSuitUp.pose(player, (HumanoidModel<?>) (Object) this);
		}
	}

	/**
	 * Cancels the body tilt out of the head, so a sprint-flying player looks where they are actually
	 * looking -- straight ahead down the flight path -- instead of having their face rotated a full
	 * 90 degrees into the ground along with the rest of the body.
	 *
	 * <p>The tilt itself is applied by {@code PlayerRendererMixin} as a render-space
	 * {@code Axis.XP.rotationDegrees(-lean)}. Render space and model space differ by
	 * {@code LivingEntityRenderer}'s {@code scale(-1, -1, 1)}, and conjugating an X rotation by that
	 * negates its angle -- so the tilt is a model-space {@code +lean} about X, and subtracting the
	 * same angle from {@code head.xRot} (which {@code ModelPart} applies innermost, in the head's own
	 * frame) puts the head back where it started.
	 *
	 * <p>Driven straight off {@link FlightPoseHelper#lean} rather than the arm-raise blend, so it
	 * tracks the tilt exactly at every point of the transition -- including the SLOW tier, which
	 * leans without raising the arm at all.
	 *
	 * <p>The hat (skin second layer over the head) is re-copied from the head afterwards: vanilla's
	 * {@code HumanoidModel.setupAnim} does {@code hat.copyFrom(head)} <em>before</em> this TAIL
	 * injection runs, so without the re-copy the hat keeps the un-levelled rotation and the body tilt
	 * then drags it off the face -- the "second layer disconnected while flying" bug. Applies to every
	 * flight in the mod because they all drive {@link FlightPoseHelper#lean}.
	 */
	/**
	 * v0.17.3 flight feel ({@code client.flight.FlightFeel}; tester: "make flight feel less stiff", after Undead's flight): hanging in
	 * the air the legs dangle, one a little ahead, swaying slowly apart and together; at speed they trail with a gentle scissor
	 * from the hips, quicker the faster he goes. A hero flier's pinned arms flutter a touch. Added on top of whatever pose the
	 * flight already set, so the per-power arm poses (Kryptonian, Nova, Thor's raised hammer) keep their shape.
	 */
	private void projecthero$flightFeelLimbs(Player player, float partialTick, float ageInTicks) {
		float wave = FlightPoseHelper.limbWave(player, partialTick);
		if (wave <= 0.01f || com.projecthero.mod.client.mutation.FlightClient.posing(player)) {
			return;
		}
		float pace = FlightPoseHelper.pace(player, partialTick);
		float hover = 1.0f - pace;
		float slow = Mth.sin(ageInTicks * 0.07f);
		float slow2 = Mth.sin(ageInTicks * 0.05f + 1.3f);
		// v0.17.5 (Sentry round 3, the flight shake): the phase is integrated per tick (FlightPoseHelper), never age x a changing frequency
		float scissor = Mth.sin(FlightPoseHelper.scissorPhase(player, partialTick));
		// no running on air: vanilla's walk cycle (driven by the flight's horizontal speed) is settled out as soon as he moves,
		// not only once the body has leaned far over
		float settle = Mth.clamp(pace * 2.0f, 0.0f, 1.0f) * Mth.clamp(wave * 2.0f, 0.0f, 1.0f);
		this.rightLeg.xRot = Mth.lerp(settle, this.rightLeg.xRot, 0.0f);
		this.leftLeg.xRot = Mth.lerp(settle, this.leftLeg.xRot, 0.0f);
		// dangling: the right leg a touch forward, the left a touch back, both swaying; trailing: a scissor kick
		this.rightLeg.xRot += wave * (hover * (-0.14f + 0.07f * slow) + pace * 0.09f * scissor);
		this.leftLeg.xRot += wave * (hover * (0.05f - 0.06f * slow2) - pace * 0.09f * scissor);
		this.rightLeg.zRot += wave * (hover * (0.035f + 0.02f * slow2) + pace * 0.02f);
		this.leftLeg.zRot -= wave * (hover * (0.035f + 0.02f * slow) + pace * 0.02f);
		// v0.17.5: a weight instead of a switch (it used to snap on / off as the hover crossed 0.5 or the lean crossed 5 degrees)
		float hoverGate = Mth.clamp((hover - 0.35f) / 0.3f, 0.0f, 1.0f);
		float gate = Math.max(FlightPoseHelper.heroFlightWeight(player, partialTick), hoverGate * hoverGate * (3.0f - 2.0f * hoverGate));
		if (gate > 0.0f) {
			float flutter = Mth.sin(FlightPoseHelper.flutterPhase(player, partialTick) + 0.7f);
			this.rightArm.zRot += gate * wave * (0.04f * hover + 0.03f * pace) * (1.0f + flutter);
			this.leftArm.zRot -= gate * wave * (0.04f * hover + 0.03f * pace) * (1.0f + flutter);
			this.rightArm.xRot += gate * wave * 0.03f * flutter;
			this.leftArm.xRot -= gate * wave * 0.03f * flutter;
		}
	}

	private void levelHead(Player player, float partialTick) {
		float lean = FlightPoseHelper.lean(player, partialTick);
		if (Math.abs(lean) < 0.05f) {
			return;
		}
		this.head.xRot -= lean * ((float) Math.PI / 180.0f);
		this.hat.copyFrom(this.head);
	}

	/**
	 * v0.15.21: a player riding the Hulk's back holds on piggyback-style -- both arms reach forward round his shoulders
	 * and the legs wrap wide round his back, instead of vanilla's chair-sitting pose. Every humanoid layer (armour too).
	 */
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void projecthero$hulkPiggyback(LivingEntity entity, float limbSwing, float limbSwingAmount,
			float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
		if (!(entity instanceof Player) || !com.projecthero.mod.hulk.HulkRiding.ridingHulk(entity)) {
			return;
		}
		float sway = Mth.sin(ageInTicks * 0.12f) * 0.04f;
		this.rightArm.xRot = -1.45f + sway;
		this.rightArm.yRot = -0.5f;
		this.rightArm.zRot = 0.0f;
		this.leftArm.xRot = -1.45f - sway;
		this.leftArm.yRot = 0.5f;
		this.leftArm.zRot = 0.0f;
		this.rightLeg.xRot = -1.2f;
		this.rightLeg.yRot = 0.75f;
		this.rightLeg.zRot = 0.1f;
		this.leftLeg.xRot = -1.2f;
		this.leftLeg.yRot = -0.75f;
		this.leftLeg.zRot = -0.1f;
	}

	/** v0.17.2: a player astride Wildmutt's back (OmnitrixRiding) -- leaning in, hands in his fur, bobbing with his stride. */
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void projecthero$wildmuttRider(LivingEntity entity, float limbSwing, float limbSwingAmount,
			float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
		if (entity instanceof Player && com.projecthero.mod.omnitrix.OmnitrixRiding.ridingWildmutt(entity)) {
			com.projecthero.mod.client.omnitrix.OmnitrixRidePoses.wildmuttRider((HumanoidModel<?>) (Object) this, entity, ageInTicks);
		}
	}

	/** v0.17.4: Doctor Fate's regal levitation and the Helmet of Fate put-on / lift-off / summon poses (client.doctorfate.FatePose). */
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void projecthero$doctorFatePose(LivingEntity entity, float limbSwing, float limbSwingAmount,
			float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
		if (entity instanceof Player player) {
			com.projecthero.mod.client.doctorfate.FatePose.apply(player, (HumanoidModel<?>) (Object) this, ageInTicks);
			com.projecthero.mod.client.doomarmour.DoomArmourPose.apply(player, (HumanoidModel<?>) (Object) this, ageInTicks); // v0.18.11
		}
	}

	/** v0.17.5: Sentry -- the Sunbeam, A Million Suns, the grip, Calm, the kneel and the takeover (client.sentry.SentryPose). */
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void projecthero$sentryPose(LivingEntity entity, float limbSwing, float limbSwingAmount,
			float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
		if (entity instanceof Player player) {
			com.projecthero.mod.client.sentry.SentryPose.apply(player, (HumanoidModel<?>) (Object) this, ageInTicks);
			com.projecthero.mod.client.vision.VisionPose.apply(player, (HumanoidModel<?>) (Object) this); // v0.18.11
		}
	}

	/**
	 * v0.17.1: the shared superhero landing ({@code client.flight.HeroLandingPose}) -- declared last so it wins over the
	 * flight pose it blends in from and every power's own idle / move pose while it holds.
	 */
	@Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
	private void projecthero$heroLandingPose(LivingEntity entity, float limbSwing, float limbSwingAmount,
			float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
		if (entity instanceof Player player && !player.isPassenger()) {
			com.projecthero.mod.client.flight.HeroLandingPose.apply(player, (HumanoidModel<?>) (Object) this);
		}
	}
}
