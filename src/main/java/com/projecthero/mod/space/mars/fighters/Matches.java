package com.projecthero.mod.space.mars.fighters;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.projecthero.mod.space.mars.api.TrialArena;
import com.projecthero.mod.space.mars.api.TrialHazards;
import com.projecthero.mod.space.mars.api.TrialMatches;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

/** v0.18.2 Mars: the ten matches of the Trials of Ares. Each has one trick of its own; {@link FighterMatch} has the rules they share. */
final class Matches {
	private Matches() {
	}

	static void register() {
		TrialMatches.register(1, Hounds::new);
		TrialMatches.register(2, Recruits::new);
		TrialMatches.register(3, Crawlers::new);
		TrialMatches.register(4, Prisoners::new);
		TrialMatches.register(5, Gorehorn::new);
		TrialMatches.register(6, Storm::new);
		TrialMatches.register(7, Chariots::new);
		TrialMatches.register(8, Sinking::new);
		TrialMatches.register(9, Twins::new);
		TrialMatches.register(10, Champion::new);
	}

	// ---------------------------------------------------------------- 1

	/** A pack that circles and comes at your back. Two packs, then the Alpha. */
	static final class Hounds extends FighterMatch {
		Hounds() {
			super("hounds");
		}

		@Override
		protected int waves() {
			return 3;
		}

		@Override
		protected void wave(TrialArena arena, int n) {
			pack(count(n == 2 ? 3 : 4), 2);
			if (n == 2) {
				arena.openGate(4, 160);
				send(MarsFighters.HOUND, 4, 0, 8).alpha();
				sound(arena.gate(4), SoundEvents.WOLF_HOWL, 5, 0.5f);
			}
		}

		private void pack(int n, int gates) {
			for (int g = 0; g < gates; g++) {
				int gate = anyGate();
				arena().openGate(gate, 120);
				for (int i = g; i < n; i += gates) {
					send(MarsFighters.HOUND, gate, (i / gates % 3 - 1) * 1.6, 5 + i / gates / 3 * 2.0);
				}
			}
		}

		/** The Alpha called. */
		void howled() {
			if (alive() < 16) {
				pack(arena().count(2), 2);
			}
		}
	}

	// ---------------------------------------------------------------- 2

	/** Shield walls with a captain behind each. */
	static final class Recruits extends FighterMatch {
		private final List<LegionaryEntity.Wall> walls = new ArrayList<>();

		Recruits() {
			super("recruits");
		}

		@Override
		protected int waves() {
			return 2;
		}

		@Override
		protected void wave(TrialArena arena, int n) {
			int all = count(4), lines = Math.max(1, Math.round(all / 5f));
			List<Integer> gates = gatesNearby();
			for (int l = 0; l < lines; l++) {
				int gate = gates.get((l + n) % gates.size()), size = all / lines + (l < all % lines ? 1 : 0);
				arena.openGate(gate, 160);
				LegionaryEntity.Wall w = new LegionaryEntity.Wall();
				for (int i = 0; i < size; i++) {
					LegionaryEntity e = send(MarsFighters.RECRUIT, gate, (i - (size - 1) / 2.0) * 1.05, 5);
					e.wall = w;
					w.line.add(e);
				}
				w.captain = send(MarsFighters.GUARD, gate, 0, 8);
				w.captain.wall = w;
				w.yaw = arena.gateYaw(gate);
				w.at = arena.gate(gate).add(Vec3.directionFromRotation(0, w.yaw).scale(9.5));
				walls.add(w);
			}
			sound(arena.gate(gates.get(0)), SoundEvents.RAID_HORN.value(), 6, 0.8f);
		}

		@Override
		protected void fight(TrialArena arena, int time) {
			for (LegionaryEntity.Wall w : walls) {
				ServerPlayer near = null;
				for (ServerPlayer p : arena.standing()) {
					if (near == null || p.distanceToSqr(w.at) < near.distanceToSqr(w.at)) {
						near = p;
					}
				}
				boolean was = w.broken;
				w.tick(near);
				if (w.broken && !was && !w.line.isEmpty()) {
					arena.cheer(3);
					arena.roar();
				}
			}
		}
	}

	// ---------------------------------------------------------------- 3

	/** Armoured crawlers on a floor that bites: their own spikes turn them over. */
	static final class Crawlers extends FighterMatch {
		private record Spike(Vec3 at, float radius, int up, @Nullable CrystalCrawlerEntity by) {
		}

		private final List<Spike> spikes = new ArrayList<>();

		Crawlers() {
			super("crawlers");
		}

		@Override
		protected int waves() {
			return 2;
		}

		@Override
		protected void wave(TrialArena arena, int n) {
			int all = count(3) + (n == 1 ? 1 : 0);
			for (int i = 0; i < all; i++) {
				int gate = new int[] { 2, 6, 4, 3, 5 }[(i + n) % 5];
				arena.openGate(gate, 140);
				send(MarsFighters.CRAWLER, gate, i / 5 * 2.4, 6);
			}
		}

		/** The spikes a crawler slams out of the floor. */
		void line(CrystalCrawlerEntity e) {
			for (int i = 0; i < 6; i++) {
				spike(e.spike(i), 1.3f, 8 + i * 3, hazardFor(8), e);
			}
		}

		private void spike(Vec3 at, float radius, int warn, float damage, @Nullable CrystalCrawlerEntity by) {
			Vec3 c = arena().centre().getBottomCenter();
			if (at.subtract(c).horizontalDistance() < arena().floorRadius() - 1) {
				arena().hazards().spikes(new Vec3(at.x, c.y, at.z), radius, warn, 24, damage);
				spikes.add(new Spike(at, radius, arena().time() + warn, by));
			}
		}

		@Override
		protected void fight(TrialArena arena, int time) {
			// the floor itself, under somebody's feet
			if (time > 120 && time % Math.max(24, 70 - arena.teamSize() * 8) == 0 && alive() > 0 && !arena.standing().isEmpty()) {
				ServerPlayer p = arena.standing().get(arena.random().nextInt(arena.standing().size()));
				spike(new Vec3(p.getX(), arena.centre().getY(), p.getZ()), 2, 30, hazardFor(7), null);
			}
			spikes.removeIf(s -> {
				if (s.up > time) {
					return false;
				}
				for (TrialMob m : mobs) {
					if (m != s.by && m instanceof CrystalCrawlerEntity c && c.onGround() && c.position().subtract(s.at).horizontalDistance() < s.radius + 0.9) {
						c.flip();
					}
				}
				return true;
			});
		}
	}

	// ---------------------------------------------------------------- 4

	/** Four prisoners, four styles. The last one gives up. */
	static final class Prisoners extends FighterMatch {
		private int yielded = -1;

		Prisoners() {
			super("prisoners");
		}

		@Override
		protected void wave(TrialArena arena, int n) {
			arena.openGate(4, 160);
			int sets = Math.max(1, Math.round(arena.teamSize() / 3f));
			for (int s = 0; s < sets; s++) {
				for (int i = 0; i < 4; i++) {
					send(MarsFighters.PRISONERS[i], 4, (i - 1.5) * 2.2, 6 + s * 2 + (i == 0 ? -1 : 0));
				}
			}
		}

		@Override
		protected void fight(TrialArena arena, int time) {
			if (yielded < 0 && wave > 0 && alive() == 1 && mobs.stream().anyMatch(m -> m.isAlive())) {
				for (TrialMob m : mobs) {
					if (m.isAlive() && m instanceof PrisonerEntity p) {
						p.surrender();
						yielded = time;
						arena.announce(Component.empty(), Component.translatable("projecthero.mars_match.prisoners.yield", p.getDisplayName()));
						arena.roar();
					}
				}
			}
		}

		@Override
		public boolean finished(TrialArena arena) {
			return yielded >= 0 ? arena.time() - yielded > 50 : super.finished(arena);
		}
	}

	// ---------------------------------------------------------------- 5

	/** A beast that only its own charge can hurt. */
	static final class Gorehorn extends FighterMatch {
		private int dead;

		Gorehorn() {
			super("gorehorn");
		}

		@Override
		protected void begin(TrialArena arena) {
			double r = Math.min(34, arena.floorRadius() * 0.5);
			for (int i = 0; i < 8; i++) {
				double a = (i + 0.5) * Math.PI / 4;
				arena.hazards().raisePillar(arena.centre().offset((int) (Math.cos(a) * r), 0, (int) (Math.sin(a) * r)), 2, 11, 40);
			}
		}

		@Override
		protected int firstWave() {
			return 50;
		}

		@Override
		protected void wave(TrialArena arena, int n) {
			arena.openGate(4, 200);
			send(MarsFighters.GOREHORN, 4, 0, 8, true);
			sound(arena.gate(4), SoundEvents.RAVAGER_ROAR, 6, 0.4f);
		}

		@Override
		protected void fight(TrialArena arena, int time) {
			if (time % 60 == 0 && alive() > 0 && arena.hazards().pillars().size() < 4) {
				Vec3 at = spot(arena.centre().getBottomCenter(), 14, Math.min(40, arena.floorRadius() * 0.6));
				boolean free = mobs.stream().noneMatch(m -> m.position().distanceTo(at) < 9) && arena.fighters().stream().noneMatch(p -> p.position().distanceTo(at) < 5);
				if (free) {
					arena.hazards().raisePillar(BlockPos.containing(at), 2, 11, 40);
				}
			}
			dead = wave > 0 && alive() == 0 ? dead + 1 : 0;
		}

		@Override
		protected boolean lingers(TrialMob m) {
			return true;
		}

		@Override
		public boolean finished(TrialArena arena) {
			return super.finished(arena) && dead > 70;
		}
	}

	// ---------------------------------------------------------------- 6

	/** A sandstorm with things in it. Lightning is on nobody's side. */
	static final class Storm extends FighterMatch {
		private final Map<Vec3, Integer> bolts = new HashMap<>();
		private Vec3 gust = Vec3.ZERO;
		private int gusting;

		Storm() {
			super("storm");
		}

		@Override
		protected void begin(TrialArena arena) {
			arena.hazards().storm(0.9f);
			sound(arena.centre().getCenter(), SoundEvents.LIGHTNING_BOLT_THUNDER, 8, 0.6f);
		}

		@Override
		protected int waves() {
			return 3;
		}

		@Override
		protected int firstWave() {
			return 60;
		}

		@Override
		protected void wave(TrialArena arena, int n) {
			int all = count(3 + n / 2);
			for (int i = 0; i < all; i++) {
				List<ServerPlayer> team = arena.standing();
				Vec3 p = team.isEmpty() ? arena.centre().getBottomCenter() : team.get(i % team.size()).position(), at = spot(p, 13, 18);
				place(MarsFighters.WRAITH, at, (float) (Mth.atan2(p.z - at.z, p.x - at.x) * Mth.RAD_TO_DEG) - 90, false);
			}
			sound(arena.centre().getCenter(), SoundEvents.BREEZE_DEATH, 8, 0.4f);
		}

		@Override
		protected void fight(TrialArena arena, int time) {
			if (time > 100 && time % Math.max(40, 80 - arena.teamSize() * 8) == 0 && !arena.standing().isEmpty()) {
				// near a wraith that is near somebody, so that it can be used
				ServerPlayer p = arena.standing().get(arena.random().nextInt(arena.standing().size()));
				TrialMob near = null;
				for (TrialMob m : mobs) {
					if (m.isAlive() && m.distanceTo(p) < 16 && (near == null || m.distanceTo(p) < near.distanceTo(p))) {
						near = m;
					}
				}
				Vec3 at = near == null ? spot(p.position(), 3, 8) : near.position().lerp(p.position(), 0.35);
				bolts.put(new Vec3(at.x, arena.centre().getY(), at.z), 34);
			}
			for (var it = bolts.entrySet().iterator(); it.hasNext();) {
				var b = it.next();
				Vec3 at = b.getKey();
				int left = b.getValue() - 1;
				b.setValue(left);
				for (int i = 0; i < 5; i++) {
					double a = arena.random().nextDouble() * Math.PI * 2;
					TrialMob.far(level(), ParticleTypes.ELECTRIC_SPARK, at.add(Math.cos(a) * 3, 0.2 + arena.random().nextDouble() * 3, Math.sin(a) * 3), 1, 0, 0, 0, 0.05);
				}
				if (left <= 0) {
					it.remove();
					strike(arena, at);
				}
			}
			if (time % 220 == 120) {
				double a = arena.random().nextDouble() * Math.PI * 2;
				gust = new Vec3(Math.cos(a), 0, Math.sin(a));
				gusting = 60;
				sound(arena.centre().getCenter(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 8, 0.4f);
			}
			if (gusting > 0) {
				gusting--;
				for (ServerPlayer p : arena.standing()) {
					Vec3 from = p.position().subtract(gust.scale(6)).add(0, 1.5, 0);
					level().sendParticles(p, new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.RED_SAND.defaultBlockState()), true, from.x, from.y, from.z, 6, 2, 1, 2, 0.4);
					if (gusting < 35 && p.getBbHeight() < 4 && !p.isShiftKeyDown()) {
						p.push(gust.x * 0.07, 0, gust.z * 0.07);
						p.hurtMarked = true;
					}
				}
			}
		}

		private void strike(TrialArena arena, Vec3 at) {
			LightningBolt b = EntityType.LIGHTNING_BOLT.create(level());
			if (b != null) {
				b.moveTo(at);
				b.setVisualOnly(true);
				level().addFreshEntity(b);
			}
			for (TrialMob m : mobs) {
				if (m instanceof DustWraithEntity w && w.position().subtract(at).horizontalDistance() < 5) {
					w.bake();
					arena.cheer(1);
				}
			}
			for (ServerPlayer p : arena.standing()) {
				if (p.getBoundingBox().intersects(new AABB(at, at).inflate(2.6, 4, 2.6))) {
					p.hurt(level().damageSources().lightningBolt(), hurtFor(7));
				}
			}
		}
	}

	// ---------------------------------------------------------------- 7

	/** Chariots to dodge, stall and steal. */
	static final class Chariots extends FighterMatch {
		private final List<WarChariotEntity> chariots = new ArrayList<>();

		Chariots() {
			super("chariots");
		}

		@Override
		protected void begin(TrialArena arena) {
			double r = Math.min(26, arena.floorRadius() * 0.4);
			for (int i = 0; i < 6; i++) {
				double a = i * Math.PI / 3 + 0.3;
				arena.hazards().raisePillar(arena.centre().offset((int) (Math.cos(a) * r), 0, (int) (Math.sin(a) * r)), 1, 7, 40);
			}
		}

		@Override
		protected int waves() {
			return 2;
		}

		@Override
		protected int firstWave() {
			return 40;
		}

		@Override
		protected void wave(TrialArena arena, int n) {
			int all = Math.min(6, count(2));
			for (int i = 0; i < all; i++) {
				int gate = (n == 0 ? new int[] { 3, 5, 2, 6, 1, 7 } : new int[] { 2, 6, 4, 3, 5, 1 })[i];
				arena.openGate(gate, 160);
				Vec3 at = arena.gate(gate).subtract(Vec3.directionFromRotation(0, arena.gateYaw(gate)).scale(8));
				WarChariotEntity c = new WarChariotEntity(MarsFighters.CHARIOT, level());
				c.moveTo(at.x, at.y, at.z, arena.gateYaw(gate), 0);
				level().addFreshEntity(c);
				arena.track(c, false);
				c.enlist(this, (float) (90 * arena.ease()));
				chariots.add(c);
				for (EntityType<LegionaryEntity> t : List.of(MarsFighters.GUARD, MarsFighters.RECRUIT)) {
					place(t, at, arena.gateYaw(gate), false).startRiding(c, true);
				}
			}
			sound(arena.centre().getCenter(), SoundEvents.RAID_HORN.value(), 8, 0.7f);
		}

		@Override
		protected void fight(TrialArena arena, int time) {
			chariots.removeIf(c -> c.isRemoved());
			for (WarChariotEntity c : chariots) {
				c.beat();
				if (c.manned()) {
					((LegionaryEntity) c.getControllingPassenger()).drive();
					if (c.getPassengers().size() > 1 && c.getPassengers().get(1) instanceof LegionaryEntity l && (time + c.getId() * 7) % 50 == 0) {
						l.hurl(26);
					}
				}
			}
		}

		/** A far spot straight on, for the run after the pass. */
		Vec3 beyond(Vec3 at, Vec3 way) {
			Vec3 c = arena().centre().getBottomCenter(), to = at.add(way.scale(24)).add(new Vec3(-way.z, 0, way.x).scale(arena().random().nextDouble() * 24 - 12)), d = to.subtract(c).multiply(1, 0, 1);
			double edge = arena().floorRadius() - 8;
			return d.length() > edge ? c.add(d.normalize().scale(edge * 0.8)) : to;
		}

		boolean pillarAhead(WarChariotEntity e) {
			return arena().hazards().pillarAt(e.position().add(e.nose().scale(2.2)).add(0, 1, 0), 1.6) >= 0;
		}

		@Override
		public void cleanup(TrialArena arena, boolean won) {
			for (WarChariotEntity c : chariots) {
				c.ejectPassengers();
				c.discard();
			}
			chariots.clear();
			super.cleanup(arena, won);
		}
	}

	// ---------------------------------------------------------------- 8

	/** Pillars over rising lava, sinking one by one. */
	static final class Sinking extends FighterMatch {
		static final int HEIGHT = 6;
		private static final float LAVA = 3;
		private final List<Integer> outer = new ArrayList<>(), inner = new ArrayList<>();
		private final Map<UUID, Integer> burning = new HashMap<>();
		private int middle = -1, shaking = -1, shakeLeft;

		Sinking() {
			super("sinking");
		}

		@Override
		protected void begin(TrialArena arena) {
			middle = arena.hazards().raisePillar(arena.centre(), 6, HEIGHT, 50);
			ring(arena, inner, 6, 2, 11);
			ring(arena, outer, 12, 3, 19);
			int i = 0;
			for (ServerPlayer p : arena.fighters()) {
				double a = i++ * 2.4;
				Vec3 c = arena.centre().getBottomCenter();
				p.stopRiding();
				p.teleportTo(c.x + Math.cos(a) * Math.min(3, i * 0.8), c.y + 0.1, c.z + Math.sin(a) * Math.min(3, i * 0.8));
			}
		}

		private void ring(TrialArena arena, List<Integer> list, int n, int radius, double at) {
			for (int i = 0; i < n; i++) {
				double a = Math.PI * 2 * i / n;
				int id = arena.hazards().raisePillar(arena.centre().offset((int) Math.round(Math.cos(a) * at), 0, (int) Math.round(Math.sin(a) * at)), radius, HEIGHT, 50);
				if (id >= 0) {
					list.add(id);
				}
			}
		}

		@Override
		protected int waves() {
			return 3;
		}

		@Override
		protected int firstWave() {
			return 150;
		}

		@Override
		protected double floor() {
			return arena().centre().getY() + (arena().time() > 55 ? HEIGHT : 0);
		}

		@Override
		protected void wave(TrialArena arena, int n) {
			int all = count(2);
			List<Integer> up = new ArrayList<>(outer);
			up.addAll(inner);
			for (int i = 0; i < all; i++) {
				Vec3 top = up.isEmpty() ? null : arena.hazards().pillarTop(up.get((i * 5 + n * 3) % up.size()));
				Vec3 at = top == null ? spot(arena.centre().getBottomCenter(), 9, 16) : top.add(0, 0.2, 0);
				place(MarsFighters.CINDERGUARD, at, 0, false);
				TrialMob.far(level(), ParticleTypes.LAVA, at, 20, 0.5, 0.5, 0.5, 0);
				sound(at, SoundEvents.BLAZE_SHOOT, 2, 0.5f);
			}
		}

		@Override
		protected void fight(TrialArena arena, int time) {
			TrialHazards h = arena.hazards();
			if (time > 80) {
				h.lava(Math.min(LAVA, (time - 80) / 50f), hazardFor(3));
			}
			if (time == 60) {
				for (ServerPlayer p : arena.fighters()) {
					if (p.getY() < floor() - 1) {
						back(arena, p);
					}
				}
			}
			sink(arena, time);
			double burn = arena.centre().getY() + Math.min(LAVA, (time - 80) / 50f);
			for (TrialMob m : mobs) {
				if (m instanceof CinderguardEntity c) {
					c.soak(c.isInLava() || time > 90 && c.getY() < burn - 0.15); // knocked into the lava, it burns up
				}
			}
			for (ServerPlayer p : arena.fighters()) {
				if (time > 80 && p.getY() < burn) {
					int t = burning.merge(p.getUUID(), 1, Integer::sum);
					if (t > 20) {
						burning.remove(p.getUUID());
						back(arena, p);
						sound(p.position(), SoundEvents.LAVA_POP, 2, 0.6f);
						TrialMob.far(level(), ParticleTypes.LAVA, p.position(), 20, 0.4, 0.3, 0.4, 0);
					}
				} else {
					burning.remove(p.getUUID());
				}
			}
		}

		/** The next one shakes for three seconds, then goes. Outer ones first; three stay, with the middle. */
		private void sink(TrialArena arena, int time) {
			TrialHazards h = arena.hazards();
			if (shaking >= 0) {
				Vec3 top = h.pillarTop(shaking);
				if (top != null && shakeLeft % 4 == 0) {
					TrialMob.dust(level(), top, 14, 1.4, 0.1);
					sound(top, SoundEvents.GRAVEL_BREAK, 1.5f, 0.5f);
				}
				if (--shakeLeft <= 0) {
					h.sinkPillar(shaking, 50);
					shaking = -1;
				}
				return;
			}
			if (time > 300 && time % 130 == 0 && outer.size() + inner.size() > 3) {
				List<Integer> from = outer.isEmpty() ? inner : outer;
				shaking = from.remove(arena.random().nextInt(from.size()));
				shakeLeft = 60;
			}
		}

		/** Onto the nearest pillar that still stands; a giant only fits on the middle one. */
		private void back(TrialArena arena, ServerPlayer p) {
			Vec3 best = arena.hazards().pillarTop(middle);
			if (p.getBbWidth() < 2) {
				for (int id : arena.hazards().pillars()) {
					Vec3 top = arena.hazards().pillarTop(id);
					if (id != shaking && top != null && top.y >= floor() - 0.6 && (best == null || top.distanceToSqr(p.position()) < best.distanceToSqr(p.position()))) {
						best = top;
					}
				}
			}
			if (best != null) {
				p.stopRiding();
				p.teleportTo(best.x, best.y + 0.2, best.z);
				p.setDeltaMovement(0, 0.2, 0);
				p.hurtMarked = true;
				p.resetFallDistance();
				p.clearFire();
			}
		}
	}

	// ---------------------------------------------------------------- 9

	/** Phobos and Deimos: both down within ten seconds, or they get up again. */
	static final class Twins extends FighterMatch {
		static final int WINDOW = 200;
		private TwinEntity phobos, deimos;
		private int down, falls;
		private boolean won;

		Twins() {
			super("twins");
		}

		@Override
		protected void wave(TrialArena arena, int n) {
			arena.openGate(3, 160);
			arena.openGate(5, 160);
			phobos = send(MarsFighters.PHOBOS, 3, 0, 6, true);
			deimos = send(MarsFighters.DEIMOS, 5, 0, 6, true);
		}

		private static boolean out(TwinEntity t) {
			return t.isRemoved() || !t.isAlive() || t.down();
		}

		/** For the tests: whose clock is running, in ticks left. */
		int window() {
			return down;
		}

		@Override
		protected void fight(TrialArena arena, int time) {
			if (phobos == null || won) {
				return;
			}
			boolean a = out(phobos), b = out(deimos);
			if (a && b) {
				won = true;
				for (TwinEntity t : new TwinEntity[] { phobos, deimos }) {
					t.over = true;
					t.hurt(level().damageSources().genericKill(), Float.MAX_VALUE);
				}
				return;
			}
			TwinEntity fallen = a ? phobos : b ? deimos : null, up = fallen == phobos ? deimos : phobos;
			if (fallen == null) {
				down = 0;
				phobos.anger(false);
				deimos.anger(false);
				return;
			}
			if (down == 0) {
				down = WINDOW;
				up.anger(true);
				arena.announce(Component.empty(), Component.translatable("projecthero.mars_match.twins.down", fallen.getDisplayName(), up.getDisplayName()));
				arena.roar();
			}
			if (down % 20 == 0) {
				Component left = Component.translatable("projecthero.mars_match.twins.left", up.getDisplayName(), down / 20);
				arena.fighters().forEach(p -> p.displayClientMessage(left, true));
				sound(fallen.position(), SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 3, 0.6f);
			}
			Vec3 x = up.getBoundingBox().getCenter(), y = fallen.getBoundingBox().getCenter();
			for (int i = 0; i < 12; i++) {
				TrialMob.far(level(), TwinEntity.THREAD, x.lerp(y, arena.random().nextDouble()), 1, 0.05, 0.05, 0.05, 0);
			}
			if (--down <= 0) {
				down = 0;
				falls++;
				if (fallen.isAlive() && !fallen.isRemoved()) {
					fallen.rise(Math.max(0.3f, 0.6f - 0.1f * falls));
				} else {
					down = 1; // gone for good (killed outright): only the other one is left to beat
				}
				up.anger(false);
			}
		}

		@Override
		public float progress(TrialArena arena) {
			if (phobos == null || won) {
				return won ? 0 : 1;
			}
			return ((out(phobos) ? 0 : phobos.getHealth() / phobos.getMaxHealth()) + (out(deimos) ? 0 : deimos.getHealth() / deimos.getMaxHealth())) / 2;
		}
	}

	// ---------------------------------------------------------------- 10

	/** Kharak the Unbroken. */
	static final class Champion extends FighterMatch {
		private KharakEntity kharak;
		private float health = -1;
		private int phase = 1, broken;
		private boolean dying;

		Champion() {
			super("kharak");
		}

		@Override
		protected void begin(TrialArena arena) {
			Vec3 c = arena.centre().getBottomCenter();
			kharak = place(MarsFighters.KHARAK, c.add(0, Math.min(70, arena.airHeight() - 20), 0), arena.gateYaw(4), true);
			kharak.enter();
			sound(c, SoundEvents.RAID_HORN.value(), 10, 0.5f);
		}

		@Override
		protected int waves() {
			return 0;
		}

		@Override
		protected boolean lingers(TrialMob m) {
			return true;
		}

		/** Pillars to hide behind, and for him to throw. */
		void cover() {
			double r = Math.min(24, arena().floorRadius() * 0.35);
			for (int i = 0; i < 7; i++) {
				double a = i * Math.PI * 2 / 7 + 0.4;
				arena().hazards().raisePillar(arena().centre().offset((int) (Math.cos(a) * r), 0, (int) (Math.sin(a) * r)), 1, 7, 40);
			}
		}

		@Override
		protected void fight(TrialArena arena, int time) {
			if (!dying && kharak.isRemoved()) {
				// whatever took him (a banishing power, a command) doesn't win the fight
				float left = health;
				kharak = place(MarsFighters.KHARAK, arena.centre().getBottomCenter(), arena.gateYaw(4), true);
				kharak.restore(phase, broken, left < 0 ? kharak.getMaxHealth() : left);
			}
			dying |= !kharak.isAlive() && !kharak.isRemoved();
			health = kharak.getHealth();
			phase = kharak.phase();
			broken = kharak.brokenMask();
		}

		@Override
		public boolean finished(TrialArena arena) {
			return dying && (kharak.isRemoved() || kharak.laidToRest());
		}

		@Override
		public float progress(TrialArena arena) {
			return kharak == null || kharak.isRemoved() ? 1 : Mth.clamp(kharak.getHealth() / kharak.getMaxHealth(), 0, 1);
		}

		@Override
		public boolean skippable() {
			return false;
		}
	}
}
