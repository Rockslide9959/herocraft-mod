package com.projecthero.mod.city.jobs;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.projecthero.mod.city.CityArea;
import com.projecthero.mod.city.CityDamageTracker;
import com.projecthero.mod.city.CityHandRepair;
import com.projecthero.mod.city.CityLocator;
import com.projecthero.mod.city.big.CityLedger;
import com.projecthero.mod.city.big.CityOffice;
import com.projecthero.mod.city.big.CityStreets;
import com.projecthero.mod.crime.ArsonCrime;
import com.projecthero.mod.crime.CrimeAI;
import com.projecthero.mod.crime.CrimeConfig;
import com.projecthero.mod.crime.CrimeEvent;
import com.projecthero.mod.crime.CrimeType;
import com.projecthero.mod.crime.CrimeVillages;
import com.projecthero.mod.crime.Crimes;
import com.projecthero.mod.dampener.Arrests;
import com.projecthero.mod.syndicate.SyndicateEntityTypes;
import com.projecthero.mod.waypoint.SoftMark;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** v0.18.11 City v2 part 5: everything there is to do on a shift. */
final class Tasks {
	/** A scene is set up when the player gets this near. */
	private static final double SCENE = 40;
	private static final int MINUTE = 1200;

	private Tasks() {
	}

	/** The next thing for this shift, or null if there is nothing to do near the player just now. */
	static Task next(Shift s, ServerLevel level, ServerPlayer p) {
		List<Task> options = switch (s.job) {
			case POLICE -> s.turn % 2 == 0 ? List.of(new Patrol(s)) : List.of(new Call(s), new Patrol(s));
			case FIREFIGHTER -> List.of(new Fire(s));
			case BUILDER -> List.of(new Rebuild(s), new Pothole(s));
			case COURIER -> List.of(new Delivery(s));
			case PARAMEDIC -> List.of(new Patients(s));
			case DETECTIVE -> List.of(new Case(s));
			case BOUNTY_HUNTER -> List.of(new Bounty(s));
		};
		for (Task t : options) {
			if (t.start(level, p)) {
				s.turn++;
				return t;
			}
			t.clear(level);
		}
		return null;
	}

	private static boolean ready(ServerLevel level, ServerPlayer p, BlockPos at) {
		return Task.flat(p, at) < SCENE && level.isPositionEntityTicking(at);
	}

	// ---------------------------------------------------------------- police

	/** A walk along four corners. */
	static final class Patrol extends Task {
		private final List<BlockPos> stops = new ArrayList<>();
		private int at;

		Patrol(Shift s) {
			super(s);
		}

		@Override
		boolean start(ServerLevel level, ServerPlayer player) {
			BlockPos from = player.blockPosition();
			for (int i = 0; i < 4; i++) {
				BlockPos next = CityStreets.pavement(level, from, 28, 50);
				if (next == null) {
					return false;
				}
				stops.add(next);
				from = next;
			}
			place = stops.get(0);
			return true;
		}

		@Override
		State tick(ServerLevel level, ServerPlayer player) {
			if (near(player, place, 5)) {
				at++;
				if (at >= stops.size()) {
					return State.DONE;
				}
				place = stops.get(at);
				CityJobs.chime(player, 1f + at * 0.12f);
			}
			return State.GOING;
		}

		@Override
		Component text() {
			return tr("patrol", at, stops.size());
		}

		@Override
		void marks(ServerLevel level, List<JobPayloads.Mark> out) {
			out.add(new JobPayloads.Mark(place, tr("patrol.mark")));
		}

		@Override
		int pay() {
			return 3;
		}

		@Override
		int reputation() {
			return 4;
		}
	}

	/** A crime in the street: one that is going on already, or one that starts now. */
	static final class Call extends Task {
		/** The crime shows the way itself; from too far away for that, this does. */
		@Override
		void guide(ServerLevel level, com.projecthero.mod.waypoint.Guide g) {
			g.mark(SoftMark.at(SoftMark.Icon.CROOK, place, Component.translatable(type.nameKey())).beyond(CrimeConfig.trigger().alertRadius));
		}

		private UUID crime;
		private CrimeType type;
		private Boolean stopped;
		private boolean helped;

		Call(Shift s) {
			super(s);
		}

		@Override
		boolean start(ServerLevel level, ServerPlayer player) {
			for (CrimeEvent c : Crimes.active(level.getServer())) {
				if (c.dimension() == level.dimension() && c.state().active() && CityStreets.cityOf(level, c.center()) == shift.city && c.center().closerThan(player.blockPosition(), 160)) {
					return take(c);
				}
			}
			if (!Crimes.enabled(level) || level.getDifficulty() == Difficulty.PEACEFUL) {
				return false;
			}
			for (int i = 0; i < 6; i++) {
				BlockPos at = CityStreets.pavement(level, player.blockPosition(), 26, 56);
				CrimeType t = at == null || !level.isPositionEntityTicking(at) ? null : Crimes.pickType(level, at);
				if (t == null || Crimes.otherEventNear(level, at)) {
					continue;
				}
				CrimeEvent c = Crimes.start(level, t, at, false, false);
				if (c != null) {
					return take(c);
				}
			}
			return false;
		}

		private boolean take(CrimeEvent c) {
			crime = c.id();
			type = c.crimeType();
			place = c.center();
			return true;
		}

		/** From the crimes' own listener. */
		void ended(CrimeEvent c, boolean won) {
			if (c.id().equals(crime)) {
				stopped = won;
				helped = c.helpers().contains(shift.player);
			}
		}

		@Override
		State tick(ServerLevel level, ServerPlayer player) {
			if (stopped != null) {
				return stopped && helped ? State.DONE : State.LOST;
			}
			if (age % 10 == 0) {
				CrimeEvent c = Crimes.active(level.getServer()).stream().filter(x -> x.id().equals(crime)).findFirst().orElse(null);
				if (c == null) {
					return State.LOST;
				}
				place = BlockPos.containing(c.where(level));
			}
			return State.GOING;
		}

		@Override
		Component text() {
			return tr("call", Component.translatable(type.nameKey()));
		}

		@Override
		void marks(ServerLevel level, List<JobPayloads.Mark> out) {
			out.add(new JobPayloads.Mark(place, Component.translatable(type.nameKey())));
		}

		@Override
		int pay() {
			return 6;
		}

		@Override
		int reputation() {
			return 8;
		}

		@Override
		Component lost() {
			return tr(Boolean.TRUE.equals(stopped) ? "call.others" : "call.lost");
		}
	}

	// ---------------------------------------------------------------- fire

	/** A fire in the street. It never touches anything that can burn, and only a player puts it out. */
	static final class Fire extends Task {
		@Override
		SoftMark.Icon icon() {
			return SoftMark.Icon.FIRE;
		}

		private static final int LIMIT = 5 * MINUTE;
		private final List<BlockPos> burning = new ArrayList<>();
		private int all;

		Fire(Shift s) {
			super(s);
		}

		@Override
		boolean start(ServerLevel level, ServerPlayer player) {
			place = CityStreets.pavement(level, player.blockPosition(), 40, 110);
			return place != null;
		}

		private boolean light(ServerLevel level) {
			List<BlockPos> spots = new ArrayList<>();
			for (int x = -6; x <= 6; x++) {
				for (int z = -6; z <= 6; z++) {
					BlockPos at = x * x + z * z > 40 ? null : CrimeVillages.groundAt(level, place.getX() + x, place.getZ() + z, place.getY(), 2);
					if (at != null && ArsonCrime.safeFireSpot(level, at) && Math.abs(at.getY() - place.getY()) <= 2) {
						spots.add(at);
					}
				}
			}
			spots.sort(java.util.Comparator.comparingDouble(b -> b.distSqr(place) + Math.floorMod(b.hashCode(), 9)));
			all = Math.min(spots.size(), 9 + 3 * CityJobs.rank(shift));
			if (all < 5) {
				return false;
			}
			burning.addAll(spots.subList(0, all));
			burning.forEach(b -> flame(level, b));
			level.playSound(null, place, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 1f, 0.7f);
			return true;
		}

		private static void flame(ServerLevel level, BlockPos p) {
			if (level.getBlockState(p).isAir()) {
				CityDamageTracker.suppressed(() -> level.setBlock(p, BaseFireBlock.getState(level, p), Block.UPDATE_ALL));
			}
		}

		@Override
		State tick(ServerLevel level, ServerPlayer player) {
			if (all == 0) {
				if (ready(level, player, place) && !light(level)) {
					BlockPos other = CityStreets.pavement(level, player.blockPosition(), 16, 36);
					if (other == null || age > 2 * MINUTE) {
						return State.LOST;
					}
					place = other;
				}
				return age > LIMIT ? State.LOST : State.GOING;
			}
			if (age % 5 == 0) {
				boolean close = near(player, place, 14);
				for (BlockPos p : List.copyOf(burning)) {
					if (!level.isLoaded(p) || level.getBlockState(p).getBlock() instanceof BaseFireBlock) {
						continue;
					}
					if (close && player.distanceToSqr(p.getCenter()) < 9 * 9 && !level.isRainingAt(p)) {
						burning.remove(p);
					} else {
						flame(level, p); // (burnt down by itself: not yet)
					}
				}
				if (burning.isEmpty()) {
					return State.DONE;
				}
			}
			if (age % 6 == 0) {
				BlockPos p = burning.get(level.random.nextInt(burning.size()));
				level.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, p.getX() + 0.5, p.getY() + 0.8, p.getZ() + 0.5, 0, 0, 0.07, 0, 1);
				level.sendParticles(ParticleTypes.LAVA, p.getX() + 0.5, p.getY() + 0.4, p.getZ() + 0.5, 1, 0.2, 0.1, 0.2, 0);
			}
			return age > LIMIT ? State.LOST : State.GOING;
		}

		@Override
		void clear(ServerLevel level) {
			for (BlockPos p : burning) {
				if (level.getBlockState(p).getBlock() instanceof BaseFireBlock) {
					CityDamageTracker.suppressed(() -> level.removeBlock(p, false));
				}
			}
			burning.clear();
		}

		@Override
		Component text() {
			return all == 0 ? tr("fire.go") : tr("fire", all - burning.size(), all);
		}

		@Override
		void marks(ServerLevel level, List<JobPayloads.Mark> out) {
			out.add(new JobPayloads.Mark(burning.isEmpty() ? place : burning.get(0), tr("fire.mark")));
		}

		@Override
		int pay() {
			return 5;
		}

		@Override
		int reputation() {
			return 7;
		}

		@Override
		Component lost() {
			return tr("fire.lost");
		}
	}

	// ---------------------------------------------------------------- builder

	/** Real damage somewhere in the City: helping the builders with it. */
	static final class Rebuild extends Task {
		private static final int WANTED = 30;
		private int need;
		private int put;

		Rebuild(Shift s) {
			super(s);
		}

		@Override
		boolean start(ServerLevel level, ServerPlayer player) {
			return look(level, player, 6);
		}

		private boolean look(ServerLevel level, ServerPlayer player, int least) {
			CityArea city = CityLocator.byId(level, shift.city);
			CityHandRepair.Damage d = city == null ? null : CityHandRepair.nearest(level, city, player.blockPosition(), 140, least);
			if (d == null) {
				return false;
			}
			place = d.pos();
			need = need == 0 ? Math.min(WANTED, d.left()) : need;
			return true;
		}

		@Override
		State tick(ServerLevel level, ServerPlayer player) {
			if (put >= need) {
				return State.DONE;
			}
			if (age % 20 == 0 && !look(level, player, 1)) {
				return put >= need / 3 ? State.DONE : State.LOST; // whole again: the crew was there too
			}
			return State.GOING;
		}

		@Override
		boolean use(ServerLevel level, ServerPlayer player, JobToolItem.Kind tool, BlockPos at) {
			CityArea city = CityLocator.byId(level, shift.city);
			int n = tool != JobToolItem.Kind.BUILDERS_TROWEL || city == null ? 0 : CityHandRepair.fix(level, city, at, 4.5, 1 + CityJobs.rank(shift) / 2);
			put += n;
			return n > 0;
		}

		@Override
		Component text() {
			return tr("rebuild", Math.min(put, need), need);
		}

		@Override
		void marks(ServerLevel level, List<JobPayloads.Mark> out) {
			out.add(new JobPayloads.Mark(place, tr("rebuild.mark")));
		}

		@Override
		int pay() {
			return 3 + need / 6;
		}

		@Override
		int reputation() {
			return 6;
		}

		@Override
		Component lost() {
			return tr("rebuild.lost");
		}
	}

	/** Worn paving that has come loose: a few blocks of a street to lay again. */
	static final class Pothole extends Task {
		private record Stone(BlockPos pos, BlockState state) {
		}

		private final List<Stone> loose = new ArrayList<>();
		private int all;

		Pothole(Shift s) {
			super(s);
		}

		@Override
		boolean start(ServerLevel level, ServerPlayer player) {
			place = CityStreets.pavement(level, player.blockPosition(), 30, 90);
			return place != null;
		}

		private boolean dig(ServerLevel level) {
			CityArea city = CityLocator.byId(level, shift.city);
			if (city == null) {
				return false;
			}
			int want = 6 + 2 * CityJobs.rank(shift);
			for (BlockPos p : BlockPos.withinManhattan(place.below(), 4, 1, 4)) {
				BlockState s = loose.size() < want && level.random.nextInt(5) > 0 ? CityHandRepair.street(level, city, p) : null;
				if (s != null && level.getBlockState(p.below()).isCollisionShapeFullBlock(level, p.below())) {
					loose.add(new Stone(p.immutable(), s));
				}
			}
			if (loose.size() < 4) {
				loose.clear();
				return false;
			}
			all = loose.size();
			for (Stone s : loose) { // (the City notes it as damage: should nobody come, its own builders will)
				level.levelEvent(2001, s.pos, Block.getId(s.state));
				level.setBlock(s.pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			}
			return true;
		}

		@Override
		State tick(ServerLevel level, ServerPlayer player) {
			if (all == 0) {
				if (ready(level, player, place) && !dig(level)) {
					place = CityStreets.pavement(level, player.blockPosition(), 12, 34);
					if (place == null || age > MINUTE) {
						return State.LOST;
					}
				}
				return State.GOING;
			}
			loose.removeIf(s -> level.isLoaded(s.pos) && !CityDamageTracker.airish(level.getBlockState(s.pos)));
			return loose.isEmpty() ? State.DONE : State.GOING;
		}

		@Override
		boolean use(ServerLevel level, ServerPlayer player, JobToolItem.Kind tool, BlockPos at) {
			CityArea city = CityLocator.byId(level, shift.city);
			if (tool != JobToolItem.Kind.BUILDERS_TROWEL || city == null) {
				return false;
			}
			loose.sort(java.util.Comparator.comparingDouble(s -> s.pos.distSqr(at)));
			int most = 1 + CityJobs.rank(shift) / 2;
			int n = 0;
			for (Stone s : loose) {
				if (n < most && s.pos.distSqr(at) < 4.5 * 4.5 && CityHandRepair.put(level, city, s.pos, s.state)) {
					n++;
				}
			}
			return n > 0;
		}

		@Override
		void clear(ServerLevel level) {
			CityArea city = CityLocator.byId(level, shift.city);
			for (Stone s : loose) {
				if (all > 0 && city != null && CityDamageTracker.airish(level.getBlockState(s.pos))) {
					CityHandRepair.put(level, city, s.pos, s.state);
				}
			}
			loose.clear();
		}

		@Override
		Component text() {
			return all == 0 ? tr("pothole.go") : tr("pothole", all - loose.size(), all);
		}

		@Override
		void marks(ServerLevel level, List<JobPayloads.Mark> out) {
			out.add(new JobPayloads.Mark(loose.isEmpty() ? place : loose.get(0).pos.above(), tr("pothole.mark")));
		}

		@Override
		int pay() {
			return 4;
		}

		@Override
		int reputation() {
			return 5;
		}
	}

	// ---------------------------------------------------------------- courier

	/** A parcel to somebody's door. */
	static final class Delivery extends Task {
		@Override
		SoftMark.Icon icon() {
			return SoftMark.Icon.PARCEL;
		}

		private String who = "";
		private double far;
		private int par;
		private boolean delivered;
		/** In an older City nobody has an address: then it goes to a villager. */
		private UUID hand;

		Delivery(Shift s) {
			super(s);
		}

		@Override
		boolean start(ServerLevel level, ServerPlayer player) {
			CityStreets.Door d = CityStreets.door(level, player.blockPosition(), 70, 240);
			if (d != null) {
				place = d.pos();
				who = d.who();
			} else {
				List<Villager> about = level.getEntitiesOfClass(Villager.class, player.getBoundingBox().inflate(90, 24, 90), v -> v.isAlive() && v.distanceTo(player) > 25);
				if (about.isEmpty()) {
					return false;
				}
				Villager v = about.get(level.random.nextInt(about.size()));
				hand = v.getUUID();
				place = v.blockPosition();
				who = v.getName().getString();
			}
			far = flat(player, place);
			par = (int) (far / 4.5 * 20) + 300;
			CityJobs.parcel(player, this, who, CityStreets.address(level, place));
			return true;
		}

		@Override
		State tick(ServerLevel level, ServerPlayer player) {
			if (hand != null && level.getEntity(hand) instanceof Villager v && v.isAlive()) {
				place = v.blockPosition();
			}
			if (delivered) {
				return State.DONE;
			}
			if (age % 20 == 19 && !CityJobs.carries(player)) {
				CityJobs.parcel(player, this, who, CityStreets.address(level, place)); // dropped, or no room for it before
			}
			return State.GOING;
		}

		@Override
		boolean use(ServerLevel level, ServerPlayer player, JobToolItem.Kind tool, BlockPos at) {
			if (tool != JobToolItem.Kind.PARCEL || !near(player, place, 7)) {
				return false;
			}
			delivered = true;
			level.playSound(null, player.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 0.9f, 1f);
			level.sendParticles(ParticleTypes.HAPPY_VILLAGER, place.getX() + 0.5, place.getY() + 1, place.getZ() + 0.5, 10, 0.5, 0.5, 0.5, 0);
			return true;
		}

		boolean quick() {
			return age <= par;
		}

		@Override
		Component text() {
			return tr(quick() ? "delivery.quick" : "delivery", who, Math.max(0, (par - age) / 20));
		}

		@Override
		void marks(ServerLevel level, List<JobPayloads.Mark> out) {
			out.add(new JobPayloads.Mark(place, Component.literal(who)));
		}

		@Override
		int pay() {
			return 2 + (int) Math.round(far / 60) + (quick() ? 2 : 0);
		}

		@Override
		int reputation() {
			return 4;
		}

		@Override
		void clear(ServerLevel level) {
			CityJobs.takeParcels(level.getServer().getPlayerList().getPlayer(shift.player));
		}
	}

	// ---------------------------------------------------------------- paramedic

	/** Villagers who have had an accident. They lie where they fell, and nothing else happens to them until help comes. */
	static final class Patients extends Task {
		private static final int LIMIT = 4 * MINUTE;
		private final List<Villager> hurt = new ArrayList<>();
		private int all;

		Patients(Shift s) {
			super(s);
		}

		@Override
		boolean start(ServerLevel level, ServerPlayer player) {
			List<Villager> about = new ArrayList<>(level.getEntitiesOfClass(Villager.class, player.getBoundingBox().inflate(72, 20, 72),
					v -> v.isAlive() && !v.isBaby() && !v.isTrading() && !v.isPassenger() && !v.isNoAi() && !CityJobs.held(v) && !v.getTags().contains(CrimeAI.VICTIM_TAG) && v.onGround()
							&& !v.isSleeping() && v.distanceTo(player) > 16 && CityStreets.cityOf(level, v.blockPosition()) == shift.city));
			if (about.isEmpty()) {
				return false;
			}
			java.util.Collections.shuffle(about);
			// rather out in the street, and else on a floor that is easy to get to
			about.sort(java.util.Comparator.comparingInt(v -> (level.canSeeSky(v.blockPosition()) ? 0 : 100) + (int) Math.abs(v.getY() - player.getY())));
			Villager first = about.get(0);
			int n = 1 + level.random.nextInt(1 + Math.min(2, 1 + CityJobs.rank(shift) / 2));
			for (Villager v : about) {
				if (hurt.size() < n && v.distanceTo(first) < 16) {
					hurt.add(v);
					CityJobs.hold(v);
					v.setHealth(Math.min(v.getHealth(), 5));
					v.hurtTime = v.hurtDuration = 10;
					level.playSound(null, v.blockPosition(), SoundEvents.VILLAGER_HURT, SoundSource.NEUTRAL, 1f, 0.9f);
				}
			}
			all = hurt.size();
			place = first.blockPosition();
			return true;
		}

		@Override
		State tick(ServerLevel level, ServerPlayer player) {
			hurt.removeIf(v -> {
				if (v.isAlive() && !v.isRemoved()) {
					return false;
				}
				CityJobs.letGo(v);
				all--; // (gone with its part of the City)
				return true;
			});
			if (all <= 0) {
				return State.LOST;
			}
			if (hurt.isEmpty()) {
				return State.DONE;
			}
			for (Villager v : hurt) {
				CityJobs.lie(v);
				if ((age + v.getId()) % 50 == 0) {
					level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, v.getX(), v.getY() + 0.5, v.getZ(), 2, 0.3, 0.1, 0.3, 0);
				}
			}
			place = hurt.get(0).blockPosition();
			return age > LIMIT ? State.LOST : State.GOING;
		}

		@Override
		boolean use(ServerLevel level, ServerPlayer player, JobToolItem.Kind tool, BlockPos at) {
			Villager v = tool != JobToolItem.Kind.FIRST_AID_KIT ? null
					: hurt.stream().filter(x -> x.distanceToSqr(player) < 4.5 * 4.5).min(java.util.Comparator.comparingDouble(x -> x.distanceToSqr(player))).orElse(null);
			if (v == null) {
				return false;
			}
			hurt.remove(v);
			CityJobs.letGo(v);
			v.setHealth(v.getMaxHealth());
			level.sendParticles(ParticleTypes.HEART, v.getX(), v.getY() + 1.6, v.getZ(), 6, 0.4, 0.4, 0.4, 0.02);
			level.playSound(null, v.blockPosition(), SoundEvents.VILLAGER_CELEBRATE, SoundSource.NEUTRAL, 1f, 1f);
			return true;
		}

		@Override
		void clear(ServerLevel level) {
			for (Villager v : hurt) {
				CityJobs.letGo(v);
				v.setHealth(v.getMaxHealth());
			}
			hurt.clear();
		}

		@Override
		Component text() {
			return tr("patients", all - hurt.size(), all);
		}

		@Override
		void marks(ServerLevel level, List<JobPayloads.Mark> out) {
			for (Villager v : hurt) {
				out.add(new JobPayloads.Mark(v.blockPosition(), tr("patients.mark")));
			}
		}

		/** v0.18.11 (user): within 30 blocks the injured glow yellow, through walls, for the paramedic alone; further off there is a marker. */
		@Override
		void guide(ServerLevel level, com.projecthero.mod.waypoint.Guide g) {
			for (Villager v : hurt) {
				g.mark(SoftMark.on(SoftMark.Icon.INJURED, v, tr("patients.mark")).colour(0xFFE600).glow(30));
			}
		}

		@Override
		int pay() {
			return 3 + 2 * all;
		}

		@Override
		int reputation() {
			return 5 + 2 * all;
		}

		@Override
		Component lost() {
			return tr("patients.lost");
		}
	}

	// ---------------------------------------------------------------- detective and bounty hunter

	/** Who it is about: one of those on the Crime Board's posters if there are any, or somebody from out of town. */
	private abstract static class Hunt extends Task {
		@Override
		void guide(ServerLevel level, com.projecthero.mod.waypoint.Guide g) {
			if (target != null && level.getEntity(target) instanceof Mob m) {
				g.on(SoftMark.Icon.CROOK, m, who());
			} else {
				super.guide(level, g);
			}
		}

		@Override
		SoftMark.Icon icon() {
			return SoftMark.Icon.CLUE;
		}

		CityLedger.Wanted wanted;
		int name;
		final List<UUID> spawned = new ArrayList<>();
		UUID target;
		boolean caught;

		Hunt(Shift s) {
			super(s);
		}

		void pick(ServerLevel level) {
			List<CityLedger.Wanted> all = CityLedger.get(level).book(shift.city).wanted().stream().filter(w -> CityJobs.shifts().stream()
					.noneMatch(x -> x.city == shift.city && x.task instanceof Hunt h && h != this && h.wanted == w)).toList();
			wanted = all.isEmpty() ? null : all.get(level.random.nextInt(all.size()));
			name = wanted != null ? wanted.name : level.random.nextInt(1000);
			if (wanted == null && who().equals(CityOffice.crook(shift.crook))) {
				name++;
			}
			shift.crook = name;
		}

		Component who() {
			return CityOffice.crook(name);
		}

		Mob spawn(ServerLevel level, net.minecraft.world.entity.EntityType<? extends Mob> type, BlockPos at, boolean leader, double health) {
			Mob m = CityJobs.spawn(level, type, at, leader ? who() : null, health);
			if (m != null) {
				spawned.add(m.getUUID());
				if (leader) {
					target = m.getUUID();
				}
			}
			return m;
		}

		/** DONE once the target is down or in cuffs, LOST if it is gone some other way. */
		State watch(ServerLevel level) {
			if (caught) {
				return State.DONE;
			}
			Entity e = level.getEntity(target);
			if (e == null) {
				return age > 20 * MINUTE ? State.LOST : State.GOING; // (in a part of the City that isn't loaded)
			}
			place = e.blockPosition();
			if (e instanceof LivingEntity l && (l.isDeadOrDying() || Arrests.arrested(l))) {
				caught = true;
				spawned.remove(target);
				return State.DONE;
			}
			return e.isRemoved() ? State.LOST : State.GOING;
		}

		/** Over the head and the name of whoever stands there. */
		BlockPos sign() {
			return target == null ? place : place.above();
		}

		void bring(ServerLevel level, ServerPlayer p) {
			if (wanted != null) {
				CityOffice.bringIn(level, shift.city, wanted, p);
			}
		}

		@Override
		void clear(ServerLevel level) {
			for (UUID id : spawned) {
				CityJobs.vanish(level, id);
			}
			spawned.clear();
		}
	}

	/** Three clues at the scene, then the hiding place. */
	static final class Case extends Hunt {
		private static final int CLUES = 3;
		private final List<BlockPos> clues = new ArrayList<>();
		private boolean scene;
		private boolean hideout;
		private int found;

		Case(Shift s) {
			super(s);
		}

		@Override
		boolean start(ServerLevel level, ServerPlayer player) {
			if (level.getDifficulty() == Difficulty.PEACEFUL) {
				return false;
			}
			pick(level);
			place = CityStreets.pavement(level, player.blockPosition(), 36, 90);
			return place != null;
		}

		@Override
		State tick(ServerLevel level, ServerPlayer player) {
			if (!scene) {
				if (ready(level, player, place)) {
					for (int i = 0; i < 60 && clues.size() < CLUES; i++) {
						BlockPos at = CrimeVillages.spotNear(level, place, 2, 11, level.random);
						if (at != null && Math.abs(at.getY() - place.getY()) < 4 && clues.stream().allMatch(c -> c.distSqr(at) > 16)) {
							clues.add(at);
						}
					}
					if (clues.size() < CLUES) {
						clues.clear();
						place = CityStreets.pavement(level, player.blockPosition(), 16, 34);
						return place == null || age > 3 * MINUTE ? State.LOST : State.GOING;
					}
					scene = true;
				}
				return State.GOING;
			}
			if (found < CLUES) {
				boolean glass = player.getMainHandItem().getItem() == JobItems.MAGNIFYING_GLASS || player.getOffhandItem().getItem() == JobItems.MAGNIFYING_GLASS;
				if (glass && age % 4 == 0) {
					for (BlockPos c : clues) {
						if (player.distanceToSqr(c.getCenter()) < 11 * 11) {
							level.sendParticles(player, ParticleTypes.WAX_ON, true, c.getX() + 0.5, c.getY() + 0.15, c.getZ() + 0.5, 2, 0.25, 0.1, 0.25, 0.4);
							level.sendParticles(player, ParticleTypes.END_ROD, true, c.getX() + 0.5, c.getY() + 0.1, c.getZ() + 0.5, 1, 0.1, 0.05, 0.1, 0.015);
						}
					}
				}
				return State.GOING;
			}
			if (target == null) {
				if (!hideout) {
					BlockPos at = CityStreets.pavement(level, player.blockPosition(), 45, 110);
					if (at == null) {
						return age > 10 * MINUTE ? State.LOST : State.GOING;
					}
					place = at;
					hideout = true;
				}
				if (ready(level, player, place)) {
					BlockPos at = CrimeVillages.spotNear(level, place, 0, 5, level.random);
					if (at == null || spawn(level, SyndicateEntityTypes.THUG, at, true, 1.4 + 0.2 * CityJobs.rank(shift)) == null) {
						hideout = false;
					}
				}
				return State.GOING;
			}
			State s = watch(level);
			if (s == State.DONE) {
				bring(level, player);
			}
			return s;
		}

		@Override
		boolean use(ServerLevel level, ServerPlayer player, JobToolItem.Kind tool, BlockPos at) {
			BlockPos c = tool != JobToolItem.Kind.MAGNIFYING_GLASS ? null : clues.stream().filter(b -> b.getCenter().distanceToSqr(player.position()) < 4 * 4)
					.min(java.util.Comparator.comparingDouble(b -> b.distSqr(at))).orElse(null);
			if (c == null) {
				return false;
			}
			clues.remove(c);
			found++;
			level.sendParticles(ParticleTypes.HAPPY_VILLAGER, c.getX() + 0.5, c.getY() + 0.3, c.getZ() + 0.5, 6, 0.25, 0.15, 0.25, 0);
			CityJobs.chime(player, 0.9f + 0.15f * found);
			player.displayClientMessage(tr("case.clue." + level.random.nextInt(8)).withStyle(net.minecraft.ChatFormatting.AQUA), true);
			if (found == CLUES) {
				com.projecthero.mod.city.lair.Lairs.tip(level, com.projecthero.mod.city.big.CityStreets.cityOf(level, player.blockPosition()), com.projecthero.mod.city.lair.Lairs.CASE, player);
				player.sendSystemMessage(tr("case.solved", who()).withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE));
			}
			return true;
		}

		@Override
		Component text() {
			return !scene ? tr("case.go") : found < CLUES ? tr("case.search", found, CLUES) : tr("case.catch", who());
		}

		@Override
		void marks(ServerLevel level, List<JobPayloads.Mark> out) {
			out.add(new JobPayloads.Mark(sign(), found < CLUES ? tr("case.mark") : who()));
		}

		@Override
		int pay() {
			return 10;
		}

		@Override
		int reputation() {
			return 12;
		}
	}

	/** Somebody dangerous, and the people they pay. For players with powers. */
	static final class Bounty extends Hunt {
		Bounty(Shift s) {
			super(s);
		}

		@Override
		boolean start(ServerLevel level, ServerPlayer player) {
			if (level.getDifficulty() == Difficulty.PEACEFUL) {
				return false;
			}
			pick(level);
			place = CityStreets.pavement(level, player.blockPosition(), 60, 140);
			return place != null;
		}

		@Override
		State tick(ServerLevel level, ServerPlayer player) {
			if (target == null) {
				if (ready(level, player, place)) {
					int r = CityJobs.rank(shift);
					BlockPos at = CrimeVillages.spotNear(level, place, 0, 6, level.random);
					if (at == null || spawn(level, SyndicateEntityTypes.ENFORCER, at, true, 1.5 + 0.35 * r) == null) {
						place = CityStreets.pavement(level, player.blockPosition(), 20, 38);
						return place == null || age > 4 * MINUTE ? State.LOST : State.GOING;
					}
					for (int i = 0; i < 2 + r / 2; i++) {
						BlockPos by = CrimeVillages.spotNear(level, at, 2, 6, level.random);
						if (by != null) {
							spawn(level, i % 2 == 0 ? SyndicateEntityTypes.THUG : SyndicateEntityTypes.GUNMAN, by, false, 1);
						}
					}
				}
				return State.GOING;
			}
			State s = watch(level);
			if (s == State.DONE) {
				bring(level, player);
			}
			return s;
		}

		@Override
		Component text() {
			return tr(target == null ? "bounty.go" : "bounty", who());
		}

		@Override
		void marks(ServerLevel level, List<JobPayloads.Mark> out) {
			out.add(new JobPayloads.Mark(sign(), who()));
		}

		@Override
		int pay() {
			return 14;
		}

		@Override
		int reputation() {
			return 12;
		}
	}
}
