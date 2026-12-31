package com.projecthero.mod.city.crime;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.city.big.BigCities;
import com.projecthero.mod.city.big.CityPlaces;
import com.projecthero.mod.city.big.CityPlan;
import com.projecthero.mod.city.big.Underground;
import com.projecthero.mod.crime.CrimeAI;
import com.projecthero.mod.crime.CrimeType;
import com.projecthero.mod.crime.CrimeVillages;
import com.projecthero.mod.syndicate.entity.SyndicateGunman;
import com.projecthero.mod.syndicate.entity.SyndicateSkin;
import com.projecthero.mod.waypoint.Guide;
import com.projecthero.mod.waypoint.SoftMark;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * City v2 part 6: a bank, a shop or a metro train is robbed. Some of them work on the safe while the others keep everybody away;
 * then each of the first lot runs with a sack, along the streets and out of sight. Disturb them at the safe and they run at once.
 * Stop at least as many sacks as get away.
 */
public class RobberyCrime extends CityCrime {
	private BlockPos door;
	private Underground.Train train;
	/** Those with the sacks (or who will have one). */
	private final Set<UUID> takers = new LinkedHashSet<>();
	private boolean running;
	private int total;
	private int stopped;
	private int escaped;
	private int worked;

	public RobberyCrime(UUID id, CrimeType type) {
		super(id, type);
	}

	public static RobberyCrime bank(UUID id) {
		return new RobberyCrime(id, CrimeType.BANK_ROBBERY);
	}

	public static RobberyCrime shop(UUID id) {
		return new RobberyCrime(id, CrimeType.SHOP_ROBBERY);
	}

	public static RobberyCrime train(UUID id) {
		return new RobberyCrime(id, CrimeType.TRAIN_HEIST);
	}

	public boolean running() {
		return running;
	}

	private int seconds() {
		return Math.max(3, switch (crimeType()) {
			case BANK_ROBBERY -> config().bankSeconds;
			case TRAIN_HEIST -> config().trainSeconds;
			default -> config().shopSeconds;
		});
	}

	@Override
	protected double worth() {
		return switch (crimeType()) {
			case BANK_ROBBERY -> config().payBank;
			case TRAIN_HEIST -> config().payTrain;
			default -> config().payShop;
		};
	}

	@Override
	protected int timeLimitTicks() {
		return config().robberyTimeLimitSeconds * 20;
	}

	@Override
	public BlockPos prepare(ServerLevel level, BlockPos around) {
		if (crimeType() == CrimeType.TRAIN_HEIST) {
			CityPlan p = BigCities.at(level, around);
			train = p == null ? null : Underground.trains(p).stream().filter(t -> Math.hypot(t.aisle().getX() - around.getX(), t.aisle().getZ() - around.getZ()) < 110
					&& level.isPositionEntityTicking(t.aisle()) && CrimeVillages.standable(level, t.aisle()))
					.min(Comparator.comparingDouble(t -> t.aisle().distSqr(around))).orElse(null);
			door = train == null ? null : train.platform();
			return train == null ? null : train.aisle();
		}
		CityPlaces.Job j = crimeType() == CrimeType.BANK_ROBBERY ? workplace(level, around, 120, "old/city_bank")
				: workplace(level, around, 60, "shop", "supermarket", "diner", "gas_station", "old/market_square", "stalls");
		if (j == null || !CrimeVillages.standable(level, j.stand())) {
			return null;
		}
		List<BlockPos> out = wayOut(level, j.stand());
		door = out.isEmpty() ? j.stand() : out.get(out.size() - 1);
		return j.stand();
	}

	@Override
	protected void begin(ServerLevel level) {
		BlockPos at = center();
		boolean shop = crimeType() == CrimeType.SHOP_ROBBERY;
		if (door == null) {
			door = at;
		}
		for (int i = 0; i < 2; i++) {
			BlockPos p = i == 0 ? at : by(level, at, 1, 2);
			if (thug(level, p, CrimeAI.Role.RUNNER, SyndicateSkin.CITY_ROBBER) instanceof Mob m) {
				takers.add(m.getUUID());
				total++;
			}
		}
		if (total == 0) {
			failCrime(level, "event.projecthero.crime.fizzled");
			return;
		}
		int guards = more(level, shop ? 1 : 4);
		for (int i = 0; i < guards; i++) {
			BlockPos p = by(level, i % 2 == 0 || train != null ? door : at, 1, 4);
			if (i % 3 == 2) {
				gunman(level, p, SyndicateGunman.Kind.SHOTGUN);
			} else if (i % 3 == 1 || shop) {
				thug(level, p, CrimeAI.Role.GUARD, SyndicateSkin.CITY_ROBBER);
			} else {
				gunman(level, p, SyndicateGunman.Kind.PISTOL);
			}
		}
	}

	/** v0.18.11 (user): what to find, and what to do now. */
	@Override
	protected void guide(ServerLevel level, Guide g) {
		for (Mob m : takers(level)) {
			g.on(SoftMark.Icon.CROOK, m, Component.translatable("event.projecthero.crime.mark.robber"));
		}
		if (!running) {
			g.mark(SoftMark.at(crimeType() == CrimeType.TRAIN_HEIST ? SoftMark.Icon.TRAIN : SoftMark.Icon.PLACE, center(), displayName()).beyond(24));
		}
		g.step(step(running ? "robbery.run" : "robbery", takers.size()));
	}

	private List<Mob> takers(ServerLevel level) {
		return crooks(level).stream().filter(m -> takers.contains(m.getUUID())).toList();
	}

	@Override
	protected void tickCrime(ServerLevel level) {
		if (train != null) { // it can't leave while they are at it
			com.projecthero.mod.city.metro.Metro.hold(level, train.platform(), 60);
		}
		List<Mob> left = takers(level);
		if (left.isEmpty()) {
			resolve(level);
			return;
		}
		if (!running) {
			work(level, left);
			return;
		}
		for (Mob m : left) {
			if (along(level, m, config().fleeSpeed, config().escapeDistance)) {
				escaped++;
				takers.remove(m.getUUID());
				vanish(level, m);
				tellNearby(level, Component.translatable("event.projecthero.crime.break_in.escaped").withStyle(ChatFormatting.RED), true);
			}
		}
		cover(level, crooks(level).stream().filter(m -> !takers.contains(m.getUUID())).toList(), left.get(0), 1.15);
	}

	private void work(ServerLevel level, List<Mob> left) {
		worked += 10;
		BlockPos at = center();
		for (Mob m : left) {
			if (recentlyHitByPlayer(m)) {
				run(level, worked > seconds() * 10);
				return;
			}
			if (m.distanceToSqr(at.getCenter()) > 9 && m.getNavigation().isDone()) {
				m.getNavigation().moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0.8);
			}
			m.getLookControl().setLookAt(at.getX() + 0.5, at.getY() + 0.6, at.getZ() + 1.4);
			m.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
		}
		Vec3 v = at.getCenter();
		if (crimeType() == CrimeType.SHOP_ROBBERY) {
			if (worked % 30 == 0) {
				sound(level, at, SoundEvents.ARMOR_EQUIP_LEATHER.value(), 0.9f, 0.8f);
				sound(level, at, SoundEvents.BARREL_OPEN, 0.8f, 1.2f);
			}
		} else { // the drill
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, v.x, v.y + 0.5, v.z, 10, 0.3, 0.3, 0.3, 0.4);
			level.sendParticles(ParticleTypes.SMOKE, v.x, v.y + 0.6, v.z, 4, 0.2, 0.2, 0.2, 0.02);
			sound(level, at, SoundEvents.GRINDSTONE_USE, 1.1f, 0.6f + 0.6f * worked / (seconds() * 20f));
			if (worked % 60 == 0) {
				sound(level, at, SoundEvents.BELL_BLOCK, 2.5f, 1.6f); // the alarm
			}
		}
		if (worked >= seconds() * 20) {
			if (crimeType() != CrimeType.SHOP_ROBBERY) {
				level.sendParticles(ParticleTypes.EXPLOSION, v.x, v.y + 0.5, v.z, 2, 0.4, 0.3, 0.4, 0);
				sound(level, at, SoundEvents.GENERIC_EXPLODE.value(), 1.6f, 1.3f);
			}
			run(level, true);
		}
	}

	private void run(ServerLevel level, boolean sacks) {
		running = true;
		tellNearby(level, Component.translatable("event.projecthero.crime.robbery.run").withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
		sound(level, center(), SoundEvents.PILLAGER_CELEBRATE, 1.6f, 1.1f);
		List<BlockPos> streets = train == null ? escape(level, door, config().escapeDistance) : null;
		int side = level.random.nextBoolean() ? 1 : -1;
		for (Mob m : takers(level)) {
			m.getNavigation().stop();
			if (sacks) {
				giveSack(m);
			}
			List<BlockPos> way = new ArrayList<>();
			if (train != null) { // along the platform and off down the tunnel
				BlockPos a = train.aisle();
				var d = train.along();
				way.add(a);
				var across = d.getClockWise();
				int s = train.platform().subtract(a).getX() * across.getStepX() + train.platform().subtract(a).getZ() * across.getStepZ() > 0 ? 1 : -1;
				way.add(a.relative(d, 13 * side - 2));
				way.add(a.relative(d, 16 * side - 2)); // (the gates end here)
				for (int k = 19; k <= 60; k += 8) {
					way.add(a.relative(d, k * side - 2).relative(across, -2 * s).below());
				}
			} else {
				way.addAll(wayOut(level, center()));
				way.addAll(streets);
				if (streets.isEmpty()) {
					way.clear();
				}
			}
			send(m, way);
			side = -side;
		}
	}

	private void resolve(ServerLevel level) {
		if (stopped > 0 && stopped >= escaped) {
			succeed(level, stopped / (double) Math.max(1, total));
		} else {
			failCrime(level, "event.projecthero.crime.got_away");
		}
	}

	@Override
	protected void timeUp(ServerLevel level) {
		escaped += takers(level).size();
		takers.clear();
		resolve(level);
	}

	@Override
	protected void onCrookDown(ServerLevel level, Mob crook, ServerPlayer killer) {
		if (!takers.remove(crook.getUUID())) {
			return;
		}
		stopped++;
		if (hasSack(crook)) {
			spillSack(level, crook);
			if (crimeType() != CrimeType.SHOP_ROBBERY) {
				drop(level, crook, new ItemStack(Items.GOLD_INGOT, 3 + level.random.nextInt(4)));
				drop(level, crook, new ItemStack(Items.EMERALD, 2 + level.random.nextInt(4)));
			}
		}
	}

	private static void drop(ServerLevel level, Mob from, ItemStack s) {
		ItemEntity e = new ItemEntity(level, from.getX(), from.getY() + 0.5, from.getZ(), s);
		e.setDefaultPickUpDelay();
		level.addFreshEntity(e);
	}

	@Override
	protected Vec3 scene(ServerLevel level) {
		if (running) {
			List<Mob> left = takers(level);
			if (!left.isEmpty()) {
				return left.get(0).position();
			}
		}
		return Vec3.atBottomCenterOf(center());
	}

	@Override
	protected Component status(ServerLevel level) {
		if (!running) {
			return Component.translatable("event.projecthero.crime.robbery.work." + crimeType().id(), Math.max(0, seconds() - worked / 20)).withStyle(ChatFormatting.WHITE);
		}
		return Component.translatable("event.projecthero.crime.break_in.status", takers.size(), stopped).withStyle(ChatFormatting.WHITE);
	}

	@Override
	protected float progress(ServerLevel level) {
		if (!running) {
			return 1f - Mth.clamp(worked / (seconds() * 20f), 0, 1) * 0.5f;
		}
		List<Mob> left = takers(level);
		return left.isEmpty() ? 0 : Mth.clamp((float) (toGo(left.get(0)) / config().escapeDistance), 0, 1) * 0.5f;
	}

	/** Tests: off they go. */
	public void runForTest(ServerLevel level) {
		run(level, true);
	}

}
