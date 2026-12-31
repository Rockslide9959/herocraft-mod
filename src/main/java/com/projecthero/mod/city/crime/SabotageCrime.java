package com.projecthero.mod.city.crime;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.UUID;

import com.projecthero.mod.city.CityBlast;
import com.projecthero.mod.city.big.CityPlaces;
import com.projecthero.mod.crime.CrimeAI;
import com.projecthero.mod.crime.CrimeType;
import com.projecthero.mod.crime.CrimeVillages;
import com.projecthero.mod.syndicate.entity.SyndicateGunman;
import com.projecthero.mod.syndicate.entity.SyndicateSkin;
import com.projecthero.mod.waypoint.Guide;
import com.projecthero.mod.waypoint.SoftMark;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * City v2 part 6: bombs in a power plant, a factory or a workshop. Cut the wires (hold use) of every one before the clock runs
 * out, or put all the bombers down: they carry the switch-off. A bomb that goes off tears a hole into the building; the builders come.
 */
public class SabotageCrime extends CityCrime {
	private final List<UUID> bombs = new ArrayList<>();
	private List<BlockPos> spots = new ArrayList<>();
	private int safe;
	private int left;

	public SabotageCrime(UUID id) {
		super(id, CrimeType.SABOTAGE);
	}

	/** v0.18.11 (user): what to find, and what to do now. */
	@Override
	protected void guide(ServerLevel level, Guide g) {
		List<TimeBombEntity> all = bombs(level);
		int done = 0;
		for (TimeBombEntity b : all) {
			if (b.safe()) {
				done++;
			} else {
				g.on(SoftMark.Icon.BOMB, b, Component.translatable("event.projecthero.crime.mark.bomb"));
			}
		}
		crooks(level).forEach(m -> crook(g, m));
		g.step(step("sabotage", done, all.size(), config().defuseSeconds));
	}

	public List<TimeBombEntity> bombs(ServerLevel level) {
		return bombs.stream().map(level::getEntity).filter(TimeBombEntity.class::isInstance).map(TimeBombEntity.class::cast).toList();
	}

	@Override
	protected double worth() {
		return config().paySabotage;
	}

	@Override
	protected int timeLimitTicks() {
		return config().bombSeconds * 20 + 1200;
	}

	@Override
	public BlockPos prepare(ServerLevel level, BlockPos around) {
		CityPlaces.Job j = workplace(level, around, 100, "power_plant", "factory", "lab", "lab_tower", "depot_west", "depot_east", "warehouse", "gas_station", "old/warehouse_docks", "old/maintenance_depot",
				"skyscraper", "midrise", "supermarket", "old/office_tower");
		if (j == null) {
			return null;
		}
		spots = new ArrayList<>(stands(level, j.stand(), j.lot()).stream().filter(s -> level.isPositionEntityTicking(s) && CrimeVillages.standable(level, s)).toList());
		Collections.shuffle(spots, new Random(level.random.nextLong()));
		return spots.isEmpty() ? null : spots.get(0);
	}

	@Override
	protected void begin(ServerLevel level) {
		int want = Math.max(1, config().bombs);
		left = config().bombSeconds * 20;
		List<BlockPos> at = new ArrayList<>();
		for (BlockPos s : spots) {
			if (at.size() < want && at.stream().noneMatch(o -> o.distSqr(s) < 16)) {
				at.add(s);
			}
		}
		for (int i = 0; at.size() < want && i < 12; i++) {
			BlockPos s = CrimeVillages.spotNear(level, center(), 4, 12, level.random);
			if (s != null && Math.abs(s.getY() - center().getY()) < 3 && at.stream().noneMatch(o -> o.distSqr(s) < 16)) {
				at.add(s);
			}
		}
		for (BlockPos s : at) {
			TimeBombEntity b = CityCrimes.BOMB.create(level);
			b.moveTo(s.getX() + 0.5, s.getY(), s.getZ() + 0.5, level.random.nextInt(4) * 90, 0);
			b.left(left);
			level.addFreshEntity(b);
			bombs.add(b.getUUID());
		}
		int n = more(level, 4);
		for (int i = 0; i < n; i++) {
			BlockPos s = by(level, at.get(i % at.size()), 1, 3);
			if (i % 2 == 0) {
				thug(level, s, CrimeAI.Role.GUARD, SyndicateSkin.CITY_ROBBER);
			} else {
				gunman(level, s, i % 4 == 3 ? SyndicateGunman.Kind.SHOTGUN : SyndicateGunman.Kind.PISTOL);
			}
		}
	}

	@Override
	protected void tickCrime(ServerLevel level) {
		List<TimeBombEntity> all = bombs(level);
		int now = 0;
		int ticking = 0;
		for (TimeBombEntity b : all) {
			if (b.safe()) {
				now++;
			} else {
				ticking++;
				left = Math.max(0, b.left());
			}
		}
		if (now > safe) {
			for (TimeBombEntity b : all) {
				if (b.safe() && b.defusedBy() != null && b.getTags().isEmpty()) {
					b.addTag("counted");
					addContribution(b.defusedBy().getUUID(), 15);
				}
			}
			tellNearby(level, Component.translatable("event.projecthero.crime.sabotage.safe", now, all.size()).withStyle(ChatFormatting.GREEN), true);
			safe = now;
		}
		if (ticking == 0 || crooks(level).isEmpty()) {
			succeed(level, 1);
			return;
		}
		if (left <= 0) {
			boom(level, all);
		}
	}

	private void boom(ServerLevel level, List<TimeBombEntity> all) {
		int off = 0;
		for (TimeBombEntity b : all) {
			if (!b.safe()) {
				off++;
				Vec3 at = b.position().add(0, 0.5, 0);
				b.discard();
				CityBlast.at(level, at, 4.2, 22, null);
			}
		}
		if (off * 2 <= all.size() && safe > 0 && off < all.size() - off) {
			succeed(level, safe / (double) all.size());
		} else {
			failCrime(level, "event.projecthero.crime.sabotage.boom");
		}
	}

	@Override
	protected void release(ServerLevel level) {
		for (UUID id : bombs) {
			if (level.getEntity(id) instanceof TimeBombEntity b) {
				level.sendParticles(net.minecraft.core.particles.ParticleTypes.POOF, b.getX(), b.getY() + 0.3, b.getZ(), 6, 0.2, 0.2, 0.2, 0.02);
				b.discard();
			}
		}
	}

	@Override
	protected Vec3 scene(ServerLevel level) {
		return bombs(level).stream().filter(b -> !b.safe()).findFirst().map(TimeBombEntity::position).orElse(Vec3.atBottomCenterOf(center()));
	}

	@Override
	protected Component status(ServerLevel level) {
		return Component.translatable("event.projecthero.crime.sabotage.status", bombs(level).stream().filter(b -> !b.safe()).count(), left / 20, crooks(level).size()).withStyle(ChatFormatting.WHITE);
	}

	@Override
	protected float progress(ServerLevel level) {
		return Mth.clamp(left / (config().bombSeconds * 20f), 0, 1);
	}
}
