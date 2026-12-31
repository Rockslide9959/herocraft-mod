package com.projecthero.mod.city.crime;

import java.util.List;
import java.util.UUID;

import com.projecthero.mod.city.big.Citizen;
import com.projecthero.mod.city.big.Citizens;
import com.projecthero.mod.city.jobs.CityJobs;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * City v2 part 6: somebody of the City is led away on a rope. Get the one who holds it; another one takes over while there is one.
 * If they get away with them, that person sits in a cell of a hidden base (or gets free alone after a day).
 */
public class KidnappingCrime extends CityCrime {
	private UUID victim;
	private Component name = Component.empty();
	private UUID leader;
	private int start;

	public KidnappingCrime(UUID id) {
		super(id, CrimeType.KIDNAPPING);
	}

	public UUID victim() {
		return victim;
	}

	@Override
	protected double worth() {
		return config().payKidnapping;
	}

	@Override
	protected int timeLimitTicks() {
		return config().kidnapTimeLimitSeconds * 20;
	}

	@Override
	public BlockPos prepare(ServerLevel level, BlockPos around) {
		List<Villager> near = level.getEntitiesOfClass(Villager.class, new AABB(around).inflate(48, 10, 48),
				v -> v.isAlive() && !v.isBaby() && !v.isSleeping() && !v.isTrading() && !v.isPassenger() && !v.isNoAi() && !CityJobs.held(v) && !CityCrimes.led(v)
						&& !v.getTags().contains(CrimeAI.VICTIM_TAG) && v.onGround() && Citizens.of(v) != null && level.canSeeSky(v.blockPosition().above(2)));
		if (near.isEmpty()) {
			return null;
		}
		Villager v = near.get(level.random.nextInt(near.size()));
		victim = v.getUUID();
		Citizen c = Citizens.of(v);
		name = c == null ? v.getDisplayName() : Component.literal(c.name());
		return v.blockPosition();
	}

	/** v0.18.11 (user): what to find, and what to do now. */
	@Override
	protected void guide(ServerLevel level, Guide g) {
		super.guide(level, g);
		Villager v = victim(level);
		if (v != null) {
			g.mark(SoftMark.on(SoftMark.Icon.CAPTIVE, v, name));
		}
		g.step(step("kidnapping", name, crooks(level).size()));
	}

	private Villager victim(ServerLevel level) {
		return victim != null && level.getEntity(victim) instanceof Villager v && v.isAlive() ? v : null;
	}

	@Override
	protected void begin(ServerLevel level) {
		Villager v = victim(level);
		if (v == null) {
			failCrime(level, "event.projecthero.crime.fizzled");
			return;
		}
		v.addTag(CrimeAI.VICTIM_TAG);
		CityCrimes.lead(v, true);
		int n = more(level, 3);
		for (int i = 0; i < n; i++) {
			BlockPos at = by(level, v.blockPosition(), 1.5, 3);
			Mob m = i == 1 ? gunman(level, at, SyndicateGunman.Kind.PISTOL) : thug(level, at, i == 0 ? CrimeAI.Role.RUNNER : CrimeAI.Role.GUARD, SyndicateSkin.CITY_ROBBER);
			if (i == 0 && m != null) {
				leader = m.getUUID();
			}
		}
		sound(level, v.blockPosition(), SoundEvents.VILLAGER_HURT, 1.4f, 0.9f);
	}

	@Override
	protected void tickCrime(ServerLevel level) {
		Villager v = victim(level);
		if (v == null) {
			failCrime(level, "event.projecthero.crime.fizzled");
			return;
		}
		List<Mob> all = crooks(level);
		if (all.isEmpty()) {
			free(level, v);
			tellNearby(level, Component.translatable("event.projecthero.crime.kidnapping.free", name).withStyle(ChatFormatting.GREEN), true);
			succeed(level, 1);
			return;
		}
		Mob lead = all.stream().filter(m -> m.getUUID().equals(leader)).findFirst().orElse(null);
		if (lead == null) { // the next one takes the rope
			if (v.isLeashed()) {
				v.dropLeash(true, false);
			}
			lead = nearest(all, v);
			if (lead == null || start++ % 6 != 5) {
				if (lead != null) {
					lead.getNavigation().moveTo(v, 1);
				}
				return;
			}
			leader = lead.getUUID();
			roles.put(leader, CrimeAI.Role.RUNNER);
			CrimeAI.apply(lead, CrimeAI.Role.RUNNER);
		}
		if (v.getLeashHolder() != lead) {
			if (v.distanceToSqr(lead) > 16) {
				lead.getNavigation().moveTo(v, 1);
				return;
			}
			v.setLeashedTo(lead, true);
			sound(level, v.blockPosition(), SoundEvents.LEASH_KNOT_PLACE, 1, 1);
		}
		if (!sent(lead)) {
			send(lead, escape(level, v.blockPosition(), config().kidnapDistance));
		}
		if (v.distanceToSqr(lead) > 49) {
			v.teleportTo(lead.getX(), lead.getY(), lead.getZ());
		}
		v.getNavigation().moveTo(lead, 0.75);
		if (level.random.nextInt(8) == 0) {
			sound(level, v.blockPosition(), SoundEvents.VILLAGER_NO, 1.1f, 1.1f);
		}
		if (along(level, lead, config().kidnapSpeed, config().kidnapDistance)) {
			gone(level, v);
			return;
		}
		cover(level, all, lead, 1);
	}

	private void gone(ServerLevel level, Villager v) {
		long city = com.projecthero.mod.city.big.CityStreets.cityOf(level, v.blockPosition());
		if (v.isLeashed()) {
			v.dropLeash(true, false);
		}
		CityCrimes.lead(v, false);
		v.removeTag(CrimeAI.VICTIM_TAG);
		int who = Citizens.take(level, v, 24000);
		if (who >= 0) {
			com.projecthero.mod.city.lair.Lairs.jail(level, city, who);
		}
		victim = null;
		failCrime(level, "event.projecthero.crime.kidnapping.lost");
	}

	@Override
	protected void timeUp(ServerLevel level) {
		Villager v = victim(level);
		if (v == null) {
			super.timeUp(level);
		} else {
			gone(level, v);
		}
	}

	private void free(ServerLevel level, Villager v) {
		if (v.isLeashed()) {
			v.dropLeash(true, false);
		}
		CityCrimes.lead(v, false);
		v.removeTag(CrimeAI.VICTIM_TAG);
		v.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
		sound(level, v.blockPosition(), SoundEvents.VILLAGER_CELEBRATE, 1.2f, 1);
	}

	@Override
	protected void release(ServerLevel level) {
		if (victim != null) {
			Villager v = victim(level);
			if (v != null) {
				free(level, v);
			}
			CityCrimes.release(victim);
		}
	}

	@Override
	protected Vec3 scene(ServerLevel level) {
		Villager v = victim(level);
		return v == null ? Vec3.atBottomCenterOf(center()) : v.position();
	}

	@Override
	protected Component status(ServerLevel level) {
		return Component.translatable("event.projecthero.crime.kidnapping.status", name, crooks(level).size()).withStyle(ChatFormatting.WHITE);
	}

	@Override
	protected float progress(ServerLevel level) {
		Mob lead = crooks(level).stream().filter(m -> m.getUUID().equals(leader)).findFirst().orElse(null);
		return lead == null || !sent(lead) ? 1 : Mth.clamp((float) (toGo(lead) / config().kidnapDistance), 0.02f, 1);
	}
}
