package com.projecthero.mod.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.projecthero.mod.hero.power.p04.SuperSpeedHandlers;
import com.projecthero.mod.hero.power.p05.GeoBareHands;
import com.projecthero.mod.hero.power.p17.ElasticityHandlers;
import com.projecthero.mod.symbiote.SymbioteBareHands;

import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Two per-block hooks:
 * <ul>
 *   <li>Super Speed: you mine as fast as you move. {@code getDestroySpeed} is multiplied by a factor
 *       that tracks the movement state (×2 at base, more in Speed Mode / Overdrive).</li>
 *   <li>Symbiote: a bonded host's empty hand mines and harvests like a wooden pickaxe / axe / shovel
 *       ({@link SymbioteBareHands}).</li>
 * </ul>
 * Inert for every other player/state.
 */
@Mixin(Player.class)
public abstract class PlayerMixin {
	@Shadow
	protected abstract boolean canPlayerFitWithinBlocksAndEntitiesWhen(Pose pose);

	/** A Titan Shifter cannot sneak out of their own Titan -- the Titan Shift key is the only way down. */
	@Inject(method = "wantsToStopRiding", at = @At("HEAD"), cancellable = true)
	private void projecthero$titanStaysSeated(CallbackInfoReturnable<Boolean> cir) {
		Player self = (Player) (Object) this;
		if (com.projecthero.mod.titanshifter.entity.TitanFormEntity.isOwnerRider(self)) {
			cir.setReturnValue(false);
		}
		// v0.17.7 (user): the Hulkbuster climb-out / climb-in plays to the end -- Shift (still held from Shift + hold C) no longer drops you
		if (self.getVehicle() instanceof com.projecthero.mod.ironman.entity.IronManSentryEntity hb && hb.holdsClimber(self)) {
			cir.setReturnValue(false);
		}
		// v0.18.7: on a Zord / the Megazord Shift is the Shift+key modifier (Shift+V climbs off, Shift + hold Z sends it home)
		if (self.getVehicle() instanceof com.projecthero.mod.dinocharge.zord.ZordEntity
				|| self.getVehicle() instanceof com.projecthero.mod.dinocharge.zord.MegazordEntity) {
			cir.setReturnValue(false);
		}
		// v0.18.11 round 10: on Antony Shift is the Shift+key modifier; Shift+X gets off
		if (com.projecthero.mod.antman.AntManAbilities.ridingAntony(self)) {
			cir.setReturnValue(false);
		}
		// v0.18.2: nobody climbs out of a rocket in flight
		if (com.projecthero.mod.space.rocket.Rockets.strappedIn(self)) {
			cir.setReturnValue(false);
		}
		// v0.17.2 round 3: a squad mate inside Cannonbolt's ball gets out when he uncurls, not before
		if (com.projecthero.mod.omnitrix.alien.cannonbolt.CannonboltStow.stowed(self)) {
			cir.setReturnValue(false);
		}
		// v0.16.5: on the Hell Cycle Shift is Ghost Rider's Shift+key modifier (Shift+X = Cycle Jump) -- X sends the bike back
		// v0.18.11: nor on a ride he possessed (V lets it go)
		if (com.projecthero.mod.ghostrider.GhostRiderRide.mounted(self)) {
			cir.setReturnValue(false);
		}
		// v0.17.1: in a Green Lantern Car / Jet, Shift is the Shift+R modifier -- hold it half a second to get out
		if (self.getVehicle() instanceof com.projecthero.mod.greenlantern.entity.HardLightVehicleEntity v) {
			cir.setReturnValue(v.passengerWantsOut(self));
		}
	}

	/**
	 * v0.16.2: hanging upside down on a web line, Sneak lowers him down the line -- it must not crouch him too (the box
	 * would shrink 0.3 and the flipped body jump with it).
	 */
	@Inject(method = "updatePlayerPose", at = @At("HEAD"), cancellable = true)
	private void projecthero$hangStandsStraight(CallbackInfo ci) {
		Player self = (Player) (Object) this;
		if (com.projecthero.mod.spider.SpiderMoves.hangingUpsideDown(self)) {
			if (self.getPose() != Pose.STANDING) {
				self.setPose(Pose.STANDING);
			}
			ci.cancel();
		}
	}

	/**
	 * Elasticity: squeeze through a one-block gap without needing a trapdoor to trigger the crawl.
	 * While the elastic hero owns the power and neither the standing nor the crouching pose fits where
	 * they are (or a low opening is directly ahead), drop straight to the swimming/crawl pose.
	 */
	@Inject(method = "updatePlayerPose", at = @At("TAIL"))
	private void projecthero$elasticCrawl(CallbackInfo ci) {
		Player self = (Player) (Object) this;
		if (!ElasticityHandlers.owns(self) || self.getAbilities().flying || self.isPassenger()) {
			return;
		}
		if (self.getPose() == Pose.SWIMMING || self.isVisuallySwimming()) {
			return;
		}
		boolean stuck = !canPlayerFitWithinBlocksAndEntitiesWhen(Pose.STANDING)
				&& !canPlayerFitWithinBlocksAndEntitiesWhen(Pose.CROUCHING);
		boolean openingAhead = false;
		if (self.isShiftKeyDown() && !stuck) {
			net.minecraft.world.phys.Vec3 look = self.getLookAngle();
			double fx = look.x;
			double fz = look.z;
			double flen = Math.sqrt(fx * fx + fz * fz);
			if (flen > 1.0e-3) {
				fx /= flen;
				fz /= flen;
				net.minecraft.core.BlockPos ahead = net.minecraft.core.BlockPos.containing(
						self.getX() + fx * 0.7, self.getY() + 0.1, self.getZ() + fz * 0.7);
				openingAhead = self.level().getBlockState(ahead).getCollisionShape(self.level(), ahead).isEmpty()
						&& !self.level().getBlockState(ahead.above()).getCollisionShape(self.level(), ahead.above()).isEmpty();
			}
		}
		if ((stuck || openingAhead) && canPlayerFitWithinBlocksAndEntitiesWhen(Pose.SWIMMING)) {
			self.setPose(Pose.SWIMMING);
		}
	}

	@Inject(method = "getDestroySpeed", at = @At("RETURN"), cancellable = true)
	private void projecthero$speedMining(BlockState state, CallbackInfoReturnable<Float> cir) {
		float factor = SuperSpeedHandlers.speedFactor((Player) (Object) this);
		if (factor > 1.01f) {
			cir.setReturnValue(cir.getReturnValue() * factor);
		}
	}

	/**
	 * v0.16.5 (user): Water Manipulation mines underwater as if on dry ground -- the submerged slowdown is lifted by the
	 * SUBMERGED_MINING_SPEED attribute (WaterHandlers), and this lifts vanilla's x5 "not on the ground" penalty while
	 * swimming or floating in water.
	 */
	@Inject(method = "getDestroySpeed", at = @At("RETURN"), cancellable = true)
	private void projecthero$waterMining(BlockState state, CallbackInfoReturnable<Float> cir) {
		Player self = (Player) (Object) this;
		// v0.17.5: Beast Boy's sea animals too
		if (!self.onGround() && self.isInWater() && (com.projecthero.mod.hero.power.p25.WaterHandlers.owns(self)
				|| com.projecthero.mod.beastboy.BeastBoyForms.waterBody(self))) {
			cir.setReturnValue(cir.getReturnValue() * 5.0f);
		}
	}

	/** v0.18.2: the Voidmaw Pickaxe digs at full speed while you float (zero gravity, jetpack). */
	@Inject(method = "getDestroySpeed", at = @At("RETURN"), cancellable = true)
	private void projecthero$voidmawPickaxe(BlockState state, CallbackInfoReturnable<Float> cir) {
		Player self = (Player) (Object) this;
		if (!self.onGround() && !self.isInWater() && com.projecthero.mod.space.belt.VoidmawPickaxe.floatsFree(self)) {
			cir.setReturnValue(cir.getReturnValue() * 5.0f);
		}
	}

	/**
	 * v0.16.6 (user): Spider-Man (any wall-crawler) stuck to a wall or ceiling mines at normal speed -- this lifts vanilla's
	 * x5 "not on the ground" penalty while attached (SpiderClimb.attached reads the side's own copy of the climb engine).
	 */
	@Inject(method = "getDestroySpeed", at = @At("RETURN"), cancellable = true)
	private void projecthero$wallCrawlMining(BlockState state, CallbackInfoReturnable<Float> cir) {
		Player self = (Player) (Object) this;
		if (!self.onGround() && com.projecthero.mod.spider.SpiderClimb.attached(self)) {
			cir.setReturnValue(cir.getReturnValue() * 5.0f);
		}
	}

	@Inject(method = "getDestroySpeed", at = @At("RETURN"), cancellable = true)
	private void projecthero$geoMining(BlockState state, CallbackInfoReturnable<Float> cir) {
		Player self = (Player) (Object) this;
		if (GeoBareHands.applies(self)) {
			// v0.16.5: stone / dirt (natural ground) break twice as fast, whatever is held.
			float boosted = GeoBareHands.miningSpeed(state, cir.getReturnValue());
			if (boosted > cir.getReturnValue()) {
				cir.setReturnValue(boosted);
			}
		}
	}

	@Inject(method = "getDestroySpeed", at = @At("RETURN"), cancellable = true)
	private void projecthero$symbioteBareHands(BlockState state, CallbackInfoReturnable<Float> cir) {
		Player self = (Player) (Object) this;
		if (SymbioteBareHands.applies(self)) {
			float boosted = SymbioteBareHands.miningSpeed(state, cir.getReturnValue());
			if (boosted > cir.getReturnValue()) {
				cir.setReturnValue(boosted);
			}
		}
	}

	@Inject(method = "getDestroySpeed", at = @At("RETURN"), cancellable = true)
	private void projecthero$hulkHands(BlockState state, CallbackInfoReturnable<Float> cir) {
		Player self = (Player) (Object) this;
		if (com.projecthero.mod.hulk.HulkBareHands.applies(self)) {
			float boosted = com.projecthero.mod.hulk.HulkBareHands.miningSpeed(state, cir.getReturnValue());
			if (boosted > cir.getReturnValue()) {
				cir.setReturnValue(boosted);
			}
		}
	}

	@Inject(method = "getDestroySpeed", at = @At("RETURN"), cancellable = true)
	private void projecthero$wolverineClaws(BlockState state, CallbackInfoReturnable<Float> cir) {
		Player self = (Player) (Object) this;
		if (com.projecthero.mod.wolverine.WolverineBareHands.applies(self)) {
			float boosted = com.projecthero.mod.wolverine.WolverineBareHands.miningSpeed(state, cir.getReturnValue());
			if (boosted > cir.getReturnValue()) {
				cir.setReturnValue(boosted);
			}
		}
	}

	@Inject(method = "hasCorrectToolForDrops(Lnet/minecraft/world/level/block/state/BlockState;)Z",
			at = @At("RETURN"), cancellable = true)
	private void projecthero$symbioteHarvest(BlockState state, CallbackInfoReturnable<Boolean> cir) {
		if (Boolean.TRUE.equals(cir.getReturnValue())) {
			return;
		}
		Player self = (Player) (Object) this;
		if (SymbioteBareHands.applies(self) && SymbioteBareHands.correctToolForDrops(state)) {
			cir.setReturnValue(true);
		}
		if (GeoBareHands.applies(self) && GeoBareHands.correctToolForDrops(state)) {
			cir.setReturnValue(true);
		}
		if (com.projecthero.mod.wolverine.WolverineBareHands.applies(self)
				&& com.projecthero.mod.wolverine.WolverineBareHands.correctToolForDrops(state)) {
			cir.setReturnValue(true);
		}
		if (com.projecthero.mod.hulk.HulkBareHands.applies(self) && com.projecthero.mod.hulk.HulkBareHands.correctToolForDrops(state)) {
			cir.setReturnValue(true);
		}
	}
}
