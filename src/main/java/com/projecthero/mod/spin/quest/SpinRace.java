package com.projecthero.mod.spin.quest;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.ProjectHeroMod;
import com.projecthero.mod.entity.GiantTracking;
import com.projecthero.mod.hero.PowerSuppression;
import com.projecthero.mod.spin.quest.entity.GyroHorseEntity;

import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.2, quest 6: the race against Gyro. Each racer has their own course and their own Gyro, so any number can race at once. A race:
 * the course is searched off-thread ({@link RaceCourse}), Gyro waits at the start line, the player rides up, 3-2-1, eight gates of 75
 * blocks in order, first through the last one wins. Lost, left or broken off: nothing is lost, ask again.
 *
 * <p><b>Fair.</b> While it runs no power works ({@link PowerSuppression} plus the key gate in {@code AbilityRouter}) and the horse is held
 * to its own base speed, whatever boosts it carries ({@link #levelSpeed}: one counter-modifier, so no other power's code is touched).
 * Gyro's pace follows that base speed.
 *
 * <p><b>Gyro always gets there.</b> His chunk and the one ahead are kept loaded; stuck, he is set down a little further on; if his body
 * can't run (unloaded, removed) he moves along the course on paper and appears again when the ground is there.
 *
 * <p>Nothing is saved: a logout, death, new dimension or server stop ends the race. {@link #RACES} holds players and entities;
 * {@code ServerStateReset} clears it through {@code SpinMod.clearSessionState}.
 */
public final class SpinRace {
	private static final ResourceLocation LEVEL_ID = ProjectHeroMod.id("spin_race_level");

	private enum Phase {
		SEARCH, TO_START, COUNTDOWN, RUN, OVER
	}

	private record Found(List<Vec3> gates, BlockPos desert) {
	}

	private static final class Race {
		final ServerPlayer player;
		final ServerLevel level;
		Phase phase = Phase.SEARCH;
		CompletableFuture<Found> search;
		List<Vec3> gates = List.of();
		int timer;
		Horse horse;
		int next = 1;
		int offHorse;
		Vec3 lastPos;
		final ArrayDeque<Double> moved = new ArrayDeque<>();
		GyroHorseEntity gyro;
		Vec3 gyroPos;
		int gyroNext = 1;
		double gyroBest = Double.MAX_VALUE;
		int gyroStuck;

		Race(ServerPlayer player) {
			this.player = player;
			this.level = player.serverLevel();
		}
	}

	private static final Map<UUID, Race> RACES = new ConcurrentHashMap<>();

	private SpinRace() {
	}

	static void clearSessionState() {
		RACES.clear();
	}

	static void stopAll() {
		for (Race r : List.copyOf(RACES.values())) {
			finish(r, true);
		}
	}

	// ---------------------------------------------------------------- asking

	/** A race of his is being set up or run. */
	public static boolean has(ServerPlayer p) {
		Race r = RACES.get(p.getUUID());
		return r != null && r.phase != Phase.OVER;
	}

	/** The countdown or the race itself: no powers. */
	public static boolean racing(ServerPlayer p) {
		Race r = RACES.get(p.getUUID());
		return r != null && (r.phase == Phase.COUNTDOWN || r.phase == Phase.RUN);
	}

	/** {@code AbilityRouter}: a key press during the race is dropped, and he is told why. */
	public static boolean blocksKeys(ServerPlayer p) {
		if (!racing(p)) {
			return false;
		}
		p.displayClientMessage(Component.translatable("message.projecthero.spin_quest.no_powers").withStyle(ChatFormatting.RED), true);
		return true;
	}

	private static void note(ServerPlayer p, String key, Object... args) {
		p.displayClientMessage(Component.translatable("message.projecthero.spin_quest." + key, args).withStyle(ChatFormatting.YELLOW), false);
	}

	/** The quest screen's "Race Gyro". */
	static void request(ServerPlayer p) {
		if (has(p)) {
			note(p, "race_already");
			return;
		}
		if (SpinQuest.ownHorse(p) == null) {
			note(p, "race_horse");
			return;
		}
		cancel(p);
		Race r = new Race(p);
		RaceCourse.Ground ground = RaceCourse.ground(r.level);
		double x = p.getX(), z = p.getZ();
		BlockPos from = p.blockPosition();
		boolean inDesert = RaceCourse.isDesert(r.level.getBiome(from));
		r.search = CompletableFuture.supplyAsync(() -> {
			List<Vec3> gates = RaceCourse.plan(ground, x, z);
			return new Found(gates, gates != null || inDesert ? null : RaceCourse.nearestDesert(r.level, from));
		}, Util.backgroundExecutor());
		RACES.put(p.getUUID(), r);
		note(p, "race_search");
	}

	/** Puts {@code p} at the start of a given course (where the search ends; the tests come in here). */
	public static void setUp(ServerPlayer p, List<Vec3> gates) {
		Race r = RACES.computeIfAbsent(p.getUUID(), k -> new Race(p));
		r.search = null;
		r.gates = List.copyOf(gates);
		r.gyroPos = lane(r, 0);
		r.phase = Phase.TO_START;
		r.timer = 0;
		QuestNet.send(p, new QuestNet.Course(r.gates));
		Vec3 d = gates.get(0).subtract(p.position());
		if (d.horizontalDistance() <= QuestConfig.START_RADIUS) {
			SpinQuest.say(p, "race_here");
		} else {
			SpinQuest.say(p, "race_there", (int) d.horizontalDistance(), compass(d));
		}
	}

	/** North, north-east...: eight names. */
	private static Component compass(Vec3 d) {
		int k = Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(d.x, -d.z)) / 45), 8);
		return Component.translatable("projecthero.spin_quest.dir" + k);
	}

	/** The screen's "Give up". */
	static void quit(ServerPlayer p) {
		if (has(p)) {
			lose(RACES.get(p.getUUID()), "race_quit");
		}
	}

	/** Over without a word (logout, the admin command). */
	public static void cancel(ServerPlayer p) {
		Race r = RACES.get(p.getUUID());
		if (r != null) {
			finish(r, true);
		}
	}

	// ---------------------------------------------------------------- the end

	private static void finish(Race r, boolean gone) {
		if (r.phase != Phase.OVER) {
			release(r.horse);
			if (r.horse != null) {
				PowerSuppression.release(r.player);
			}
			QuestNet.send(r.player, new QuestNet.Course(List.of()));
		}
		r.phase = Phase.OVER;
		r.timer = 0;
		if (gone || r.gyro == null || r.gyro.isRemoved()) {
			if (r.gyro != null) {
				r.gyro.vanish();
			}
			RACES.remove(r.player.getUUID(), r);
		}
	}

	private static void lose(Race r, String why) {
		note(r.player, why);
		note(r.player, "race_again");
		r.player.level().playSound(null, r.player.getX(), r.player.getY(), r.player.getZ(), SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.7f, 0.8f);
		finish(r, false);
	}

	private static void win(Race r) {
		ServerPlayer p = r.player;
		title(p, Component.translatable("message.projecthero.spin_quest.win_title").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), 60);
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.8f, 1f);
		finish(r, false);
		SpinQuest.won(p, r.horse);
	}

	private static void title(ServerPlayer p, Component text, int stay) {
		p.connection.send(new ClientboundSetTitlesAnimationPacket(0, stay, 8));
		p.connection.send(new ClientboundSetTitleTextPacket(text));
	}

	// ---------------------------------------------------------------- the horse's speed

	/** {@code h} gallops at its base speed at most (or stands, {@code hold}), whatever boosts are on it. A slowdown stays. */
	public static void levelSpeed(Horse h, boolean hold) {
		AttributeInstance a = h.getAttribute(Attributes.MOVEMENT_SPEED);
		if (a == null) {
			return;
		}
		AttributeModifier cur = a.getModifier(LEVEL_ID);
		if (hold) {
			if (cur == null || cur.amount() > -1.0) {
				put(a, -1.0);
			}
			return;
		}
		if (cur != null && cur.amount() <= -1.0) {
			a.removeModifier(LEVEL_ID);
			cur = null;
		}
		double without = cur == null ? a.getValue() : a.getValue() / (1 + cur.amount());
		double want = without > a.getBaseValue() ? a.getBaseValue() / without - 1 : 0;
		if (Math.abs((cur == null ? 0 : cur.amount()) - want) > 1.0e-4) {
			put(a, want);
		}
	}

	private static void put(AttributeInstance a, double amount) {
		a.removeModifier(LEVEL_ID);
		if (Math.abs(amount) > 1.0e-4) {
			a.addTransientModifier(new AttributeModifier(LEVEL_ID, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		}
	}

	private static void release(Horse h) {
		if (h != null && h.getAttribute(Attributes.MOVEMENT_SPEED) != null) {
			h.getAttribute(Attributes.MOVEMENT_SPEED).removeModifier(LEVEL_ID);
		}
	}

	/** The horse's own top gallop, blocks a tick. */
	private static double topSpeed(Horse h) {
		return h.getAttributeBaseValue(Attributes.MOVEMENT_SPEED) * QuestConfig.GALLOP_PER_TICK;
	}

	// ---------------------------------------------------------------- the tick

	static void tickAll() {
		for (Race r : List.copyOf(RACES.values())) {
			tick(r);
		}
	}

	private static void tick(Race r) {
		ServerPlayer p = r.player;
		r.timer++;
		if (r.phase == Phase.OVER) {
			// Gyro catches his breath, then rides off
			if (r.gyro == null || r.gyro.isRemoved() || r.timer > 200) {
				finish(r, true);
			} else {
				r.gyro.drive(r.timer < 120 ? null : r.gyro.position().add(r.gyro.getForward().multiply(20, 0, 20)), 0.45);
			}
			return;
		}
		if (p.hasDisconnected()) {
			finish(r, true);
			return;
		}
		if (p.isRemoved() || !p.isAlive() || p.isSpectator() || p.level() != r.level) {
			lose(r, "race_broken");
			return;
		}
		switch (r.phase) {
			case SEARCH -> search(r);
			case TO_START -> toStart(r);
			case COUNTDOWN -> countdown(r);
			case RUN -> run(r);
			default -> {
			}
		}
	}

	private static void search(Race r) {
		if (r.search == null || !r.search.isDone()) {
			return;
		}
		Found f;
		try {
			f = r.search.join();
		} catch (RuntimeException e) {
			ProjectHeroMod.LOGGER.warn("[ProjectHero] the Steel Ball Run course search failed", e);
			f = new Found(null, null);
		}
		if (f.gates != null) {
			setUp(r.player, f.gates);
			return;
		}
		if (f.desert != null) {
			Vec3 d = Vec3.atCenterOf(f.desert).subtract(r.player.position());
			note(r.player, "race_desert", (int) d.horizontalDistance(), compass(d));
		} else {
			note(r.player, "race_no_ground");
		}
		finish(r, true);
	}

	private static void toStart(Race r) {
		placeGyro(r);
		if (r.gyro != null) {
			r.gyro.drive(null, 0);
		}
		if (r.timer > QuestConfig.WAIT_AT_START) {
			lose(r, "race_waited");
			return;
		}
		if (r.timer % 10 == 0) {
			standing(r, 0);
		}
		Horse h = SpinQuest.ownHorse(r.player);
		if (h != null && r.gyro != null && h.position().subtract(r.gates.get(0)).horizontalDistance() <= QuestConfig.START_RADIUS) {
			r.horse = h;
			r.phase = Phase.COUNTDOWN;
			r.timer = 0;
		}
	}

	private static void countdown(Race r) {
		ServerPlayer p = r.player;
		if (SpinQuest.ownHorse(p) != r.horse) {
			release(r.horse);
			PowerSuppression.release(p);
			r.phase = Phase.TO_START;
			r.timer = 0;
			return;
		}
		PowerSuppression.suppress(p, 5);
		int left = QuestConfig.COUNTDOWN - r.timer;
		if (left > 0) {
			levelSpeed(r.horse, true);
			if (left % 20 == 0 && left <= 60) {
				title(p, Component.literal(Integer.toString(left / 20)).withStyle(ChatFormatting.YELLOW), 16);
				p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.PLAYERS, 0.8f, 1f);
			}
			return;
		}
		title(p, Component.translatable("message.projecthero.spin_quest.go").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), 16);
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.PLAYERS, 0.9f, 2f);
		levelSpeed(r.horse, false);
		r.phase = Phase.RUN;
		r.timer = 0;
		r.lastPos = r.horse.position();
		standing(r, 1);
	}

	private static void run(Race r) {
		ServerPlayer p = r.player;
		Horse h = r.horse;
		PowerSuppression.suppress(p, 5);
		if (h.isRemoved() || !h.isAlive()) {
			lose(r, "race_horse_lost");
			return;
		}
		if (r.timer > QuestConfig.RACE_LIMIT) {
			lose(r, "race_time");
			return;
		}
		boolean up = SpinQuest.ownHorse(p) == h;
		r.offHorse = up ? 0 : r.offHorse + 1;
		if (r.offHorse > QuestConfig.REMOUNT_TICKS) {
			lose(r, "race_dismount");
			return;
		}
		levelSpeed(h, false);
		Vec3 at = h.position();
		r.moved.add(at.subtract(r.lastPos).horizontalDistance());
		r.lastPos = at;
		if (r.moved.size() > QuestConfig.BOOST_WINDOW) {
			r.moved.poll();
		}
		if (r.moved.stream().mapToDouble(Double::doubleValue).sum() > topSpeed(h) * QuestConfig.BOOST_WINDOW * 2 + 6) {
			lose(r, "race_boost");
			return;
		}
		if (up && at.subtract(r.gates.get(r.next)).horizontalDistance() <= QuestConfig.GATE_RADIUS) {
			r.next++;
			if (r.next >= r.gates.size()) {
				win(r);
				return;
			}
			p.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.7f, 0.8f + r.next * 0.1f);
			standing(r, r.next);
		}
		if (runGyro(r)) {
			lose(r, "race_lost");
			return;
		}
		if (r.timer % 5 == 0) {
			standing(r, r.next);
		}
	}

	/** How far down the course somebody heading for gate {@code next} is. */
	private static double along(Race r, int next, Vec3 at) {
		return next * QuestConfig.LEG_LENGTH - at.subtract(r.gates.get(next)).horizontalDistance();
	}

	private static void standing(Race r, int next) {
		boolean running = r.phase == Phase.RUN;
		int lead = running ? (int) Math.round(along(r, r.next, r.horse.position()) - along(r, r.gyroNext, r.gyroPos)) : 0;
		QuestNet.send(r.player, new QuestNet.Standing(next, lead, running, r.offHorse == 0 ? 0 : (QuestConfig.REMOUNT_TICKS - r.offHorse + 19) / 20));
	}

	// ---------------------------------------------------------------- Gyro

	/** Gate {@code i} in Gyro's lane, 3 blocks to the right of the middle. */
	private static Vec3 lane(Race r, int i) {
		Vec3 d = r.gates.get(Math.max(1, i)).subtract(r.gates.get(Math.max(1, i) - 1)).multiply(1, 0, 1).normalize();
		return r.gates.get(i).add(-d.z * 3, 0, d.x * 3);
	}

	private static boolean canStand(Race r) {
		return r.level.isPositionEntityTicking(BlockPos.containing(r.gyroPos));
	}

	/** His body, at {@link Race#gyroPos}, if the ground there is loaded. */
	private static void placeGyro(Race r) {
		if (r.timer % 10 == 1) {
			GiantTracking.keepLoaded(r.level, r.gyroPos);
		}
		if (r.gyro != null && !r.gyro.isRemoved() || !canStand(r)) {
			return;
		}
		Vec3 d = r.gates.get(r.gyroNext).subtract(r.gyroPos);
		r.gyro = GyroHorseEntity.spawn(r.level, surface(r), (float) Math.toDegrees(Math.atan2(-d.x, d.z)));
	}

	private static Vec3 surface(Race r) {
		BlockPos top = r.level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(r.gyroPos));
		return new Vec3(r.gyroPos.x, top.getY(), r.gyroPos.z);
	}

	/** One tick of Gyro's race. True: he is through the last gate. */
	private static boolean runGyro(Race r) {
		double lead = along(r, r.gyroNext, r.gyroPos) - along(r, r.next, r.horse.position());
		double share = lead > QuestConfig.FAR ? QuestConfig.PACE_FAR_AHEAD : lead > 0 ? QuestConfig.PACE_AHEAD
				: lead > -QuestConfig.FAR ? QuestConfig.PACE_BEHIND : QuestConfig.PACE_FAR_BEHIND;
		double pace = topSpeed(r.horse) * share;
		Vec3 goal = lane(r, r.gyroNext);
		Vec3 way = goal.subtract(r.gyroPos).multiply(1, 0, 1);
		Vec3 dir = way.lengthSqr() < 0.01 ? Vec3.ZERO : way.normalize();
		if (r.timer % 10 == 0) {
			GiantTracking.keepLoaded(r.level, r.gyroPos.add(dir.scale(40)));
		}
		placeGyro(r);
		if (r.gyro != null && !r.gyro.isRemoved() && canStand(r)) {
			r.gyroPos = r.gyro.position();
			r.gyro.drive(r.gyroPos.add(dir.scale(16)), pace);
			double left = goal.subtract(r.gyroPos).horizontalDistance();
			if (left < r.gyroBest - 1) {
				r.gyroBest = left;
				r.gyroStuck = 0;
			} else if (++r.gyroStuck > 50) {
				r.gyroPos = r.gyroPos.add(dir.scale(Math.min(6, left)));
				Vec3 to = surface(r);
				r.gyro.teleportTo(to.x, to.y, to.z);
				r.gyroStuck = 0;
			}
		} else {
			// no ground under him: along the course on paper
			r.gyroPos = r.gyroPos.add(dir.scale(Math.min(pace, way.length())));
			if (r.gyro != null && !r.gyro.isRemoved()) {
				r.gyro.vanish();
			}
		}
		if (goal.subtract(r.gyroPos).horizontalDistance() < 3) {
			if (r.gyroNext == r.gates.size() - 1) {
				return true;
			}
			r.gyroNext++;
			r.gyroBest = Double.MAX_VALUE;
			r.gyroStuck = 0;
		}
		return false;
	}

	/** For the tests: Gyro's horse (null while he has no body). */
	public static GyroHorseEntity gyro(ServerPlayer p) {
		Race r = RACES.get(p.getUUID());
		return r == null ? null : r.gyro;
	}

	/** For the tests: the gate he must pass next (-1: no race). */
	public static int nextGate(ServerPlayer p) {
		Race r = RACES.get(p.getUUID());
		return r == null ? -1 : r.next;
	}
}
