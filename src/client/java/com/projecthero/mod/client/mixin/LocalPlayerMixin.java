package com.projecthero.mod.client.mixin;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.hero.data.ExperimentalState;
import com.projecthero.mod.hero.power.p18.DensityManipulationHandlers;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Super Speed movement feel, local player only:
 * <ul>
 *   <li>carry ground momentum through jumps (so a running jump goes much further), and</li>
 *   <li>run across the surface of water while moving fast.</li>
 * </ul>
 *
 * <p>Purely client-side. The player's own client simulates the motion and reports the resulting
 * positions; the server accepts them because Super Speed's large {@code MOVEMENT_SPEED} attribute
 * widens the server's movement tolerance to match. Inert unless Super Speed's {@code speed_mode}
 * toggle or {@code overdrive} is currently active.
 */
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerMixin {
	@Unique
	private double projecthero$groundSpeed;
	/** Peak downward speed seen since the elastic hero last left the ground. */
	@Unique
	private double projecthero$elasticFall;
	@Unique
	private boolean projecthero$wasOnGround = true;
	/** v0.14.7: running up a wall last tick (Super Speed). */
	@Unique
	private boolean projecthero$wallRunning;

	/**
	 * Elasticity bounce, local player only (v0.10.13; v0.16.5 rework): a real fall springs back up, scaled to the fall,
	 * so the bounces die away on their own; holding Shift lands dead ({@code ElasticityClient.landingBounce}).
	 */
	@Inject(method = "aiStep", at = @At("TAIL"))
	private void projecthero$elasticBounce(CallbackInfo ci) {
		LocalPlayer self = (LocalPlayer) (Object) this;
		if (!com.projecthero.mod.hero.power.p17.ElasticityHandlers.owns(self)) {
			projecthero$elasticFall = 0.0;
			projecthero$wasOnGround = self.onGround();
			return;
		}
		Vec3 v = self.getDeltaMovement();
		boolean onGround = self.onGround();
		if (!onGround) {
			if (v.y < -projecthero$elasticFall) {
				projecthero$elasticFall = -v.y;
			}
			projecthero$wasOnGround = false;
			return;
		}
		if (!projecthero$wasOnGround && projecthero$elasticFall > 0.55) {
			// v0.16.5: a springy bounce scaled to the fall (higher as the Rubber Ball); hold Shift to land dead
			double bounce = com.projecthero.mod.client.mutation.ElasticityClient.landingBounce(self, projecthero$elasticFall);
			if (bounce > 0.0) {
				self.setDeltaMovement(v.x * 1.02, bounce, v.z * 1.02);
				self.resetFallDistance();
			}
		}
		projecthero$elasticFall = 0.0;
		projecthero$wasOnGround = true;
	}

	@Inject(method = "aiStep", at = @At("HEAD"))
	private void projecthero$phaseNoclip(CallbackInfo ci) {
		LocalPlayer self = (LocalPlayer) (Object) this;
		if (DensityManipulationHandlers.phasing(self) && !com.projecthero.mod.flight.PhaseFlight.active(self) // v0.18.11: on another flight he keeps it
				|| com.projecthero.mod.hero.power.p05.GeokinesisHandlers.earthSwimming(self)) {
			self.noPhysics = true;
		} else if (!self.isSpectator()) {
			self.noPhysics = false;
		}
	}

	/**
	 * Spider-Man's rope forces, applied before vanilla's own step so gravity and drag land on top of
	 * them and the swing genuinely falls into its arc. See {@code SpiderSwingClient} for why the
	 * physics run on this side.
	 */
	@Inject(method = "aiStep", at = @At("HEAD"))
	private void projecthero$spiderSwing(CallbackInfo ci) {
		com.projecthero.mod.client.spider.SpiderSwingClient.tick((LocalPlayer) (Object) this);
	}

	/**
	 * Flight power feel, local player only (v0.10.13):
	 * <ul>
	 *   <li>Toggle Flight cruises at ~15 blocks/s, ~25 while sprinting (a clamp on the horizontal
	 *       delta, so it lands on those numbers regardless of vanilla's fly-speed maths).</li>
	 *   <li>Super Sonic Flight cruises at ~50 blocks/s.</li>
	 *   <li>Falling <em>without</em> flying gives improved aerial control -- a gentle wingsuit-style
	 *       nudge in the direction you are steering, and a softer terminal velocity.</li>
	 * </ul>
	 */
	@Inject(method = "aiStep", at = @At("TAIL"))
	private void projecthero$flightControl(CallbackInfo ci) {
		LocalPlayer self = (LocalPlayer) (Object) this;
		ExperimentalState st = self.getAttachedOrElse(ModAttachments.EXPERIMENTAL_STATE, null);
		if (st == null || !st.ownedPowers.contains("power_03_flight")) {
			return;
		}
		Vec3 v = self.getDeltaMovement();
		double horiz = Math.sqrt(v.x * v.x + v.z * v.z);

		if (self.getAbilities().flying && com.projecthero.mod.client.flight.DirectionalFlight.engaged()) {
			return; // v0.14.16: directional flight applies these same caps itself (flight.DirectionalFlightModel#flightPower)
		}
		if (self.getAbilities().flying && horiz > 1.0e-4) {
			// v0.16.5 rework: 20 b/s cruising, 50 sprinting on Lift, x1.6 Afterburner, x1.5 Slipstream
			double capPerTick = com.projecthero.mod.client.mutation.FlightClient.capBps(self) / 20.0;
			if (horiz > capPerTick) {
				double f = capPerTick / horiz;
				self.setDeltaMovement(v.x * f, v.y, v.z * f);
			}
			return;
		}

		// Not flying: improved aerial control while falling.
		if (!self.onGround() && !self.isInWater() && v.y < 0.0) {
			float fwd = self.zza;
			float str = self.xxa;
			if (fwd != 0.0f || str != 0.0f) {
				float yaw = self.getYRot() * ((float) Math.PI / 180.0f);
				double sin = Math.sin(yaw);
				double cos = Math.cos(yaw);
				Vec3 wish = new Vec3(-sin * fwd + cos * str, 0.0, cos * fwd + sin * str);
				if (wish.lengthSqr() > 1.0e-4) {
					wish = wish.normalize().scale(0.055);
					self.setDeltaMovement(v.x + wish.x, Math.max(v.y, -1.4), v.z + wish.z);
					return;
				}
			}
			if (v.y < -1.4) {
				self.setDeltaMovement(v.x, -1.4, v.z);
			}
		}
	}

	@Inject(method = "aiStep", at = @At("TAIL"))
	private void projecthero$speedMovement(CallbackInfo ci) {
		LocalPlayer self = (LocalPlayer) (Object) this;
		if (projecthero$xlr8WallRun(self)) {
			return;
		}
		projecthero$xlr8WaterSurface(self);
		if (!projecthero$speedModeActive(self)) {
			projecthero$groundSpeed = 0.0;
			projecthero$wallRunning = false;
			return;
		}

		// v0.14.7 wall run: running into a wall while looking steeply up runs you straight up it; clearing the top
		// edge gives a small forward hop onto it. Look away, stop pressing forward or leave the wall -> normal physics.
		boolean canWallRun = self.getXRot() <= com.projecthero.mod.hero.power.p04.SuperSpeedHandlers.WALL_RUN_PITCH
				&& self.zza > 0.0f && !self.isShiftKeyDown() && !self.getAbilities().flying && !self.isPassenger()
				&& !self.isInWater() && !self.isFallFlying()
				&& !com.projecthero.mod.hero.power.p04.SuperSpeedHandlers.phasing(self);
		if (canWallRun && self.horizontalCollision) {
			Float until = self.getAttachedOrElse(ModAttachments.EXPERIMENTAL_STATE, null) == null ? null
					: self.getAttachedOrElse(ModAttachments.EXPERIMENTAL_STATE, null).resources.get("power_04_super_speed/overdrive_until");
			boolean overdrive = until != null && until > self.level().getGameTime();
			Vec3 cur = self.getDeltaMovement();
			self.setDeltaMovement(cur.x, overdrive ? 1.0 : 0.7, cur.z);
			self.resetFallDistance();
			projecthero$wallRunning = true;
			return;
		}
		if (projecthero$wallRunning) {
			projecthero$wallRunning = false;
			if (canWallRun && !self.onGround()) {
				// over the top: hop forward onto it
				float yaw = self.getYRot() * ((float) Math.PI / 180.0f);
				self.setDeltaMovement(-Math.sin(yaw) * 0.45, 0.5, Math.cos(yaw) * 0.45);
				self.resetFallDistance();
				return;
			}
		}

		Vec3 v = self.getDeltaMovement();
		double horiz = Math.sqrt(v.x * v.x + v.z * v.z);

		// v0.14.17: find the water surface FIRST. The run is held up by this method (move() itself never lands on
		// water), so before, every water tick also counted as "in the air" and the jump-momentum easing below kept
		// dragging the speed back up toward the last on-land speed in whatever direction you were already going:
		// release the keys or steer and you just slid on and on. On water you now steer, accelerate and stop exactly
		// as on the ground (the snapped-on onGround gives the next tick ground friction and grip). You stay up while
		// moving fast or while holding a movement key (so turning round does not drop you in); let go and you sink.
		boolean steering = self.zza != 0.0f || self.xxa != 0.0f;
		double surfaceY = Double.NaN;
		if (!self.isShiftKeyDown() && !self.getAbilities().flying && (horiz > 0.08 || steering)) {
			BlockPos feet = self.blockPosition();
			FluidState fluid = self.level().getFluidState(feet);
			// If the player has already sunk a touch, the water is one block below the feet position.
			if (!fluid.is(FluidTags.WATER) && self.level().getFluidState(feet.below()).is(FluidTags.WATER)) {
				feet = feet.below();
				fluid = self.level().getFluidState(feet);
			}
			if (fluid.is(FluidTags.WATER) && self.level().getFluidState(feet.above()).isEmpty()) {
				double y = feet.getY() + fluid.getHeight(self.level(), feet);
				if (self.getY() >= y - 1.2 && self.getY() <= y + 0.5) {
					surfaceY = y;
				}
			}
		}
		boolean onWater = !Double.isNaN(surfaceY);

		if (self.onGround() || onWater) {
			// v0.15.15: cap raised 3.0 -> 5.0 so Overdrive's 120 b/s (3.3 a tick after friction; 4.9 in the Flash Suit)
			// carries through a jump at full speed
			projecthero$groundSpeed = Math.min(5.0, horiz);
		} else if (projecthero$groundSpeed > 0.05 && horiz > 1.0e-4 && horiz < projecthero$groundSpeed) {
			// ease the horizontal speed back up toward what it was the instant we left the ground
			double target = horiz + (projecthero$groundSpeed - horiz) * 0.5;
			double f = target / horiz;
			self.setDeltaMovement(v.x * f, v.y, v.z * f);
			v = self.getDeltaMovement();
		}

		if (onWater) {
			if (self.getY() < surfaceY) {
				self.setPos(self.getX(), surfaceY, self.getZ());
			}
			self.setDeltaMovement(v.x, Math.max(0.0, v.y), v.z);
			self.setOnGround(true);
			self.resetFallDistance();
		}
	}

	/**
	 * v0.17.2 (user: "xlr8 also runs on a water a little bit in the water and not on top of the water"): his Speed Mode stands on
	 * water the way a strider stands on lava, and vanilla only gives that a half-block-high floor -- so he ran half sunk. Held at
	 * the real surface here instead (as the speedsters' water run is), while he is moving or steering and not sneaking.
	 */
	@Unique
	private void projecthero$xlr8WaterSurface(LocalPlayer self) {
		if (!com.projecthero.mod.omnitrix.alien.xlr8.Xlr8Kit.is(self)
				|| (com.projecthero.mod.omnitrix.Omnitrix.state(self).kitFlags & com.projecthero.mod.omnitrix.alien.xlr8.Xlr8Kit.F_SPEED) == 0
				|| self.isShiftKeyDown() || self.getAbilities().flying || self.isPassenger() || self.isUnderWater()) {
			return;
		}
		Vec3 v = self.getDeltaMovement();
		BlockPos feet = self.blockPosition();
		FluidState fluid = self.level().getFluidState(feet);
		if (!fluid.is(FluidTags.WATER) && self.level().getFluidState(feet.below()).is(FluidTags.WATER)) {
			feet = feet.below();
			fluid = self.level().getFluidState(feet);
		}
		if (!fluid.is(FluidTags.WATER) || !self.level().getFluidState(feet.above()).isEmpty()) {
			return;
		}
		double surface = feet.getY() + fluid.getHeight(self.level(), feet);
		if (self.getY() < surface && self.getY() > surface - 1.2) {
			self.setPos(self.getX(), surface, self.getZ());
			self.setDeltaMovement(v.x, Math.max(0.0, v.y), v.z);
			self.setOnGround(true);
			self.resetFallDistance();
		}
	}

	@Unique
	/**
	 * v0.17.2 (user: "make xlr8s wall run faster like how it is for speedsters"): XLR8 in Speed Mode runs up a wall at the
	 * speedsters' wall-run speed (his kit's {@code climbs} only made it a ladder) and hops onto the top. Returns true while it
	 * drives him.
	 */
	private boolean projecthero$xlr8WallRun(LocalPlayer self) {
		if (!com.projecthero.mod.omnitrix.alien.xlr8.Xlr8Kit.is(self)
				|| (com.projecthero.mod.omnitrix.Omnitrix.state(self).kitFlags & com.projecthero.mod.omnitrix.alien.xlr8.Xlr8Kit.F_SPEED) == 0) {
			return false;
		}
		boolean canWallRun = self.getXRot() <= com.projecthero.mod.hero.power.p04.SuperSpeedHandlers.WALL_RUN_PITCH
				&& self.zza > 0.0f && !self.isShiftKeyDown() && !self.getAbilities().flying && !self.isPassenger()
				&& !self.isInWater() && !self.isFallFlying();
		if (canWallRun && self.horizontalCollision) {
			Vec3 cur = self.getDeltaMovement();
			self.setDeltaMovement(cur.x, 0.7, cur.z);
			self.resetFallDistance();
			projecthero$wallRunning = true;
			return true;
		}
		if (projecthero$wallRunning) {
			projecthero$wallRunning = false;
			if (canWallRun && !self.onGround()) {
				// over the top: hop forward onto it
				float yaw = self.getYRot() * ((float) Math.PI / 180.0f);
				self.setDeltaMovement(-Math.sin(yaw) * 0.45, 0.5, Math.cos(yaw) * 0.45);
				self.resetFallDistance();
				return true;
			}
		}
		return false;
	}

	private boolean projecthero$speedModeActive(LocalPlayer self) {
		ExperimentalState st = self.getAttachedOrElse(ModAttachments.EXPERIMENTAL_STATE, null);
		if (st == null || !st.ownedPowers.contains("power_04_super_speed")) {
			return false;
		}
		if (st.activeToggles.contains("power_04_super_speed/speed_mode")) {
			return true;
		}
		Float until = st.resources.get("power_04_super_speed/overdrive_until");
		return until != null && until > self.level().getGameTime();
	}
}
