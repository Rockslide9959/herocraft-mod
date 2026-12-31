package com.projecthero.mod.city.crime;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import com.projecthero.mod.city.big.BigCities;
import com.projecthero.mod.city.big.CityPlan;
import com.projecthero.mod.city.big.CityRoute;
import com.projecthero.mod.crime.CrimeAI;
import com.projecthero.mod.crime.CrimeType;
import com.projecthero.mod.syndicate.entity.SyndicateGunman;
import com.projecthero.mod.syndicate.entity.SyndicateSkin;
import com.projecthero.mod.waypoint.Guide;
import com.projecthero.mod.waypoint.SoftMark;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** City v2 part 6: robbers in a fast car. Stop the car (wreck it, get the driver, or put something across the road), then the crew. */
public class CarChaseCrime extends CityCrime {
	/** Getting in and starting the engine. */
	private static final int START = 160;

	private CompletableFuture<List<Vec3>> route;
	private List<Vec3> way = List.of();
	private GetawayCarEntity car;
	private boolean out;
	private int waiting;

	public CarChaseCrime(UUID id) {
		super(id, CrimeType.CAR_CHASE);
	}

	public GetawayCarEntity car() {
		return car;
	}

	@Override
	protected double worth() {
		return config().payCarChase;
	}

	@Override
	protected int timeLimitTicks() {
		return config().carChaseSeconds * 20 + (out ? 60 * 20 : 0);
	}

	@Override
	public BlockPos prepare(ServerLevel level, BlockPos around) {
		CityPlan p = BigCities.at(level, around);
		if (p == null) {
			return null;
		}
		route = CityRoute.plan(p, around, (int) (config().carSpeed * 10 * config().carChaseSeconds), level.random.nextLong());
		return around;
	}

	@Override
	protected void begin(ServerLevel level) {
	}

	@Override
	protected void tickCrime(ServerLevel level) {
		if (car == null) {
			waiting += 10;
			if (route != null && route.isDone()) {
				way = route.isCompletedExceptionally() ? List.of() : route.join();
				route = null;
				if (way.isEmpty() || !level.isPositionEntityTicking(BlockPos.containing(way.get(0)))) {
					abort(level);
					return;
				}
				park(level);
			} else if (route == null || waiting > 1200) {
				abort(level);
			}
			return;
		}
		List<Mob> crew = crooks(level);
		if (crew.isEmpty()) {
			if (out) {
				succeed(level, 1);
			} else {
				car.crash(level, false);
				succeed(level, 1);
			}
			return;
		}
		if (car.state() == GetawayCarEntity.State.WAITING) {
			waiting += 10;
			if (waiting >= START || car.wear() > 0) {
				car.drive(way);
				sound(level, car.blockPosition(), SoundEvents.RAVAGER_ROAR, 0.8f, 1.7f);
				tellNearby(level, Component.translatable("event.projecthero.crime.car_chase.go").withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
			} else {
				sound(level, car.blockPosition(), SoundEvents.PIGLIN_BRUTE_ANGRY, 0.4f, 0.5f);
			}
		} else if (car.state() == GetawayCarEntity.State.STOPPED || car.isRemoved()) {
			if (!out) {
				out = true;
				crew.forEach(Mob::stopRiding);
				tellNearby(level, Component.translatable("event.projecthero.crime.car_chase.stopped").withStyle(ChatFormatting.GREEN), true);
			}
			for (Mob m : crew) {
				if (m.isPassenger()) {
					m.stopRiding();
				}
			}
			if (!car.isRemoved()) {
				cover(level, crew, car, 1);
			}
		} else if (car.arrived()) {
			failCrime(level, "event.projecthero.crime.got_away");
		}
	}

	/** v0.18.11 (user): what to find, and what to do now. */
	@Override
	protected void guide(ServerLevel level, Guide g) {
		if (car == null) {
			g.at(SoftMark.Icon.CAR, center(), displayName());
			return;
		}
		if (out) {
			super.guide(level, g);
			return;
		}
		g.on(SoftMark.Icon.CAR, car, Component.translatable("event.projecthero.crime.mark.car"));
		g.step(step("car_chase"));
	}

	private void park(ServerLevel level) {
		waiting = 0;
		Vec3 at = way.get(0);
		Vec3 to = way.get(Math.min(3, way.size() - 1));
		car = CityCrimes.CAR.create(level);
		car.crime = this;
		car.paint(level.random.nextInt(4));
		car.moveTo(at.x, at.y, at.z, (float) (Mth.atan2(to.z - at.z, to.x - at.x) * Mth.RAD_TO_DEG) - 90, 0);
		level.addFreshEntity(car);
		int n = Math.min(4, more(level, 3));
		for (int i = 0; i < n; i++) {
			BlockPos p = BlockPos.containing(at);
			Mob m = i == 0 ? thug(level, p, CrimeAI.Role.GUARD, SyndicateSkin.CITY_ROBBER)
					: gunman(level, p, i == 2 ? SyndicateGunman.Kind.SHOTGUN : SyndicateGunman.Kind.PISTOL);
			if (m != null) {
				m.startRiding(car, true);
			}
		}
	}

	@Override
	protected void release(ServerLevel level) {
		if (car != null && !car.isRemoved()) {
			if (car.state() == GetawayCarEntity.State.STOPPED) {
				level.sendParticles(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE, car.getX(), car.getY() + 1, car.getZ(), 40, 1.2, 0.6, 1.2, 0.02);
			}
			car.ejectPassengers();
			car.discard();
		}
	}

	@Override
	protected Vec3 scene(ServerLevel level) {
		return car != null ? car.position() : Vec3.atBottomCenterOf(center());
	}

	@Override
	protected Component status(ServerLevel level) {
		if (car == null || car.state() == GetawayCarEntity.State.WAITING) {
			return Component.translatable("event.projecthero.crime.car_chase.start").withStyle(ChatFormatting.WHITE);
		}
		if (out) {
			return Component.translatable("event.projecthero.crime.car_chase.crew", crooks(level).size()).withStyle(ChatFormatting.WHITE);
		}
		return Component.translatable("event.projecthero.crime.car_chase.status", Math.max(0, Math.round((1 - car.wear()) * 100)), Math.max(0, (timeLimitTicks() - runTicks) / 20)).withStyle(ChatFormatting.WHITE);
	}

	@Override
	protected float progress(ServerLevel level) {
		return car == null ? 1 : out ? Mth.clamp(crooks(level).size() / 3f, 0, 1) : Mth.clamp(1 - car.wear(), 0, 1);
	}
}
