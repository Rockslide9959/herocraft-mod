package com.projecthero.mod.city.crime;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import com.projecthero.mod.crime.CrimeAI;
import com.projecthero.mod.crime.CrimeType;
import com.projecthero.mod.crime.CrimeVillages;
import com.projecthero.mod.syndicate.entity.SyndicateSkin;
import com.projecthero.mod.waypoint.Guide;
import com.projecthero.mod.waypoint.SoftMark;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** City v2 part 6: two gangs go at each other in the street. They only turn on who hits them or comes close; stop them all. */
public class GangFightCrime extends CityCrime {
	static final String RED = "projecthero_gang_red";
	static final String BLUE = "projecthero_gang_blue";
	private int total;

	public GangFightCrime(UUID id) {
		super(id, CrimeType.GANG_FIGHT);
	}

	/** They never finish each other off: that is what the police and the heroes are for. */
	static boolean onlyBruises(LivingEntity e, DamageSource source) {
		if (!(source.getEntity() instanceof Mob by) || e.getTags().isEmpty() || by.getTags().isEmpty()) {
			return false;
		}
		boolean gang = e.getTags().contains(RED) || e.getTags().contains(BLUE);
		return gang && (by.getTags().contains(RED) || by.getTags().contains(BLUE)) && e.getHealth() < e.getMaxHealth() * 0.4f;
	}

	@Override
	protected double worth() {
		return config().payGangFight;
	}

	@Override
	protected int timeLimitTicks() {
		return config().gangFightSeconds * 20;
	}

	@Override
	protected void begin(ServerLevel level) {
		int n = Math.max(1, config().gangSize) + Math.max(0, nearby(level).size() - 1);
		double a = level.random.nextDouble() * Math.PI * 2;
		for (int i = 0; i < n * 2; i++) {
			boolean red = i % 2 == 0;
			double k = red ? 5 : -5;
			BlockPos side = center().offset(Mth.floor(Math.cos(a) * k), 0, Mth.floor(Math.sin(a) * k));
			BlockPos at = CrimeVillages.spotNear(level, side, 0, 3, level.random);
			Mob m = thug(level, at == null ? center() : at, CrimeAI.Role.MUGGER, red ? SyndicateSkin.GANG_RED : SyndicateSkin.GANG_BLUE);
			if (m != null) {
				m.addTag(red ? RED : BLUE);
				total++;
			}
		}
		if (total == 0) {
			failCrime(level, "event.projecthero.crime.fizzled");
		}
	}

	@Override
	protected void tickCrime(ServerLevel level) {
		List<Mob> all = crooks(level);
		if (all.isEmpty()) {
			succeed(level, 1);
			return;
		}
		for (Mob m : all) {
			if (m.getTarget() instanceof Player p && p.isAlive() && (recentlyHitByPlayer(m) || p.distanceToSqr(m) < 64)) {
				continue; // busy with somebody who got in between
			}
			boolean red = m.getTags().contains(RED);
			Mob foe = all.stream().filter(o -> o.getTags().contains(RED) != red).min(Comparator.comparingDouble(o -> o.distanceToSqr(m))).orElse(null);
			if (foe != null) {
				m.setTarget(foe);
			} else {
				Player p = level.getNearestPlayer(m, 30);
				if (p != null && !p.isCreative() && !p.isSpectator()) {
					m.setTarget(p); // one gang is down: now it is about you
				} else if (m.getTarget() instanceof Mob) {
					m.setTarget(null);
				}
			}
		}
	}

	@Override
	protected Vec3 scene(ServerLevel level) {
		List<Mob> all = crooks(level);
		return all.isEmpty() ? Vec3.atBottomCenterOf(center()) : all.get(0).position();
	}

	/** v0.18.11 (user): what to find, and what to do now. */
	@Override
	protected void guide(ServerLevel level, Guide g) {
		for (Mob m : crooks(level)) {
			boolean red = m.getTags().contains(RED);
			g.mark(SoftMark.on(SoftMark.Icon.CROOK, m, Component.translatable("event.projecthero.crime.mark." + (red ? "red" : "blue"))).colour(red ? 0xFF6A5A : 0x6A8CFF));
		}
		g.step(step("gang_fight", crooks(level).size()));
	}

	private long count(ServerLevel level, String gang) {
		return crooks(level).stream().filter(m -> m.getTags().contains(gang)).count();
	}

	@Override
	protected Component status(ServerLevel level) {
		return Component.translatable("event.projecthero.crime.gang_fight.status", count(level, RED), count(level, BLUE)).withStyle(ChatFormatting.WHITE);
	}

	@Override
	protected float progress(ServerLevel level) {
		return Mth.clamp(crooks(level).size() / (float) Math.max(1, total), 0, 1);
	}
}
