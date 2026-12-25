package com.projecthero.mod.ironman.ability.era1;

import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.projecthero.mod.beamclash.BeamClash;
import com.projecthero.mod.hero.power.AbilityHelpers;
import com.projecthero.mod.ironman.IronManAbilityFx;
import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.ability.EraOneMk34Access;
import com.projecthero.mod.ironman.ability.IronManBlockBreak;
import com.projecthero.mod.ironman.entity.IronManMissileEntity;
import com.projecthero.mod.ironman.hulkbuster2.HulkbusterAssembly;
import com.projecthero.mod.ironman.suit.EraThree;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import com.projecthero.mod.ironman.hulkbuster2.VeronicaCrateEntity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 Mk XV Hulkbuster V2 ({@code hulkbuster_2}): G Piledriver, Shift+G Wrecking Ball, X Freight Train, Shift+X Fault Line, C
 * Broadside, and the wheel weapons only it has (Jackhammer Arm, Containment Cage, Veronica Drop). One of its big moves at a time.
 */
public final class EraThreeHulkbuster {
	public static final String SUIT = EraThree.HULKBUSTER;
	public static final String PILE_ID = "e3hb2_piledriver", BALL_ID = "e3hb2_wrecking_ball", TRAIN_ID = "e3hb2_freight_train",
			FAULT_ID = "e3hb2_fault_line", C_ID = "e3hb2_broadside";
	public static final String OVERLOAD_ID = EraThreeCommon.overloadId(SUIT);

	/** Piledriver: the free hand pins them, the other hammers. */
	public static final double PILE_REACH = 6.0;
	public static final int PILE_BLOWS = 5, PILE_FIRST = 6, PILE_EVERY = 4;
	public static final float PILE_DAMAGE = 12f, PILE_LAST = 26f;
	public static final float PILE_ENERGY = 45f;
	public static final int PILE_COOLDOWN_TICKS = 10 * 20;

	/** Wrecking Ball: up, slammed to one side, the other, then thrown. Bosses take the blows standing. */
	public static final double BALL_REACH = 6.0, BALL_RADIUS = 3.2, BALL_THROW = 2.2;
	public static final int BALL_FIRST = 9, BALL_SECOND = 19, BALL_RELEASE = 29;
	public static final float BALL_SLAM = 16f, BALL_SPLASH = 9f, BALL_DAMAGE = 28f;
	public static final float BALL_ENERGY = 60f;
	public static final int BALL_COOLDOWN_TICKS = 14 * 20;

	/** Freight Train: a run nothing stops, whoever is hit is carried along. */
	public static final double TRAIN_BLOCKS = 20.0, TRAIN_SPEED = 1.25, TRAIN_WIDTH = 2.0;
	public static final float TRAIN_DAMAGE = 24f, TRAIN_WALL = 20f;
	public static final float TRAIN_ENERGY = 50f;
	public static final int TRAIN_COOLDOWN_TICKS = 9 * 20;

	/** Fault Line: a leap, a stomp, and the ground splits ahead. */
	public static final double FAULT_LENGTH = 14.0, FAULT_WIDTH = 2.2, FAULT_STOMP_RADIUS = 5.0;
	public static final int FAULT_STEP_TICKS = 1;
	public static final float FAULT_DAMAGE = 30f, FAULT_STOMP = 20f;
	public static final float FAULT_ENERGY = 55f;
	public static final int FAULT_COOLDOWN_TICKS = 12 * 20;

	/** Broadside: feet bolted down, everything fires at once. */
	public static final int SIDE_BRACE = 12, SIDE_TICKS = 80;
	public static final double SIDE_RANGE = 48.0, SIDE_WIDTH = 1.4;
	public static final float SIDE_BEAM = 11f, SIDE_PALM = 9f, SIDE_ROCKET = 14f;
	public static final float SIDE_ENERGY = 260f, SIDE_CLASH_POWER = 2.2f;
	public static final int SIDE_COOLDOWN_TICKS = 60 * 20;
	private static final int SIDE_COLOUR = 0x9FE8FF;

	/** Jackhammer Arm. */
	public static final double JACK_REACH = 5.5;
	public static final int JACK_TICKS = 40, JACK_EVERY = 4;
	public static final float JACK_DAMAGE = 7f, JACK_ENERGY = 26f;
	public static final int JACK_COOLDOWN_TICKS = 8 * 20;

	/** Containment Cage. */
	public static final double CAGE_RANGE = 26.0;
	public static final float CAGE_DAMAGE = 14f, CAGE_ENERGY = 40f;
	public static final int CAGE_COOLDOWN_TICKS = 20 * 20;

	/** Veronica Drop. */
	public static final double DROP_RANGE = 48.0, DROP_RADIUS = 5.0;
	public static final int DROP_WARN_TICKS = 24;
	public static final float DROP_DAMAGE = 42f, DROP_ENERGY = 60f;
	public static final int DROP_COOLDOWN_TICKS = 26 * 20;

	private enum Act {
		NONE, PILE, BALL, TRAIN, FAULT_UP, FAULT_SPLIT, SIDE, JACK
	}

	/** Per-player runtime: numbers and entity ids only. */
	private static final class S {
		Act act = Act.NONE;
		int tick;
		int target = -1;
		Vec3 from = Vec3.ZERO;
		Vec3 dir = Vec3.ZERO;
		double length;
		int thrown = -1;
		int thrownTicks;
		final Set<Integer> hit = new HashSet<>();
	}

	private static final Map<UUID, S> PLAYERS = new java.util.concurrent.ConcurrentHashMap<>(); // a disconnect can be told on the network thread

	private EraThreeHulkbuster() {
	}

	static void init() {
		EraOneMk3Moves.tap(PILE_ID, (p, suit, m) -> pile(p));
		EraOneMk3Moves.tap(BALL_ID, (p, suit, m) -> ball(p));
		EraOneMk3Moves.tap(TRAIN_ID, (p, suit, m) -> train(p));
		EraOneMk3Moves.tap(FAULT_ID, (p, suit, m) -> fault(p));
		EraThreeCommon.registerC(new EraThreeCommon.CKey(SUIT, C_ID, OVERLOAD_ID, C_ID, SIDE_COOLDOWN_TICKS, SIDE_ENERGY, EraThreeHulkbuster::broadside));
	}

	static void initialize() {
		HulkbusterAssembly.initialize();
		com.projecthero.mod.ironman.hulkbuster2.HulkbusterCall.initialize();
		ServerTickEvents.END_SERVER_TICK.register(EraThreeHulkbuster::serverTick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> PLAYERS.remove(handler.getPlayer().getUUID()));
	}

	public static void clearSessionState() {
		PLAYERS.clear();
	}

	private static S free(ServerPlayer p) {
		S s = PLAYERS.computeIfAbsent(p.getUUID(), k -> new S());
		return s.act == Act.NONE ? s : null;
	}

	private static void begin(S s, Act act) {
		s.act = act;
		s.tick = 0;
		s.target = -1;
		s.hit.clear();
	}

	private static boolean noTarget(ServerPlayer p) {
		p.displayClientMessage(Component.translatable("message.projecthero.ironman.hulkbuster_2.no_target"), true);
		return false;
	}

	/** Whoever the player looks at, else the nearest thing in front (the suit's eyes are over a zombie's head). */
	private static LivingEntity inFront(ServerPlayer p, double reach) {
		LivingEntity t = EraOneMk34Access.target(p, reach);
		if (t != null) {
			return t;
		}
		List<LivingEntity> in = EraOneMk34Access.cone(p, p.position().add(0, 1.4, 0), EraOneMk1Moves.flatLook(p), reach, 40.0);
		return in.isEmpty() ? null : in.get(0);
	}

	private static LivingEntity target(ServerPlayer p, S s) {
		return p.level().getEntity(s.target) instanceof LivingEntity e && e.isAlive() ? e : null;
	}

	private static void hold(LivingEntity e, Vec3 at) {
		if (EraOneMk5Moves.boss(e)) {
			return;
		}
		if (e instanceof ServerPlayer sp) {
			sp.connection.teleport(at.x, at.y, at.z, sp.getYRot(), sp.getXRot());
		} else {
			e.teleportTo(at.x, at.y, at.z);
		}
		e.setDeltaMovement(Vec3.ZERO);
		e.resetFallDistance();
		if (e instanceof Mob m) {
			m.getNavigation().stop();
		}
	}

	private static void quake(ServerLevel level, Vec3 at, double radius) {
		EraOneMk34Access.groundRing(level, at, radius * 0.5, (int) (6 + radius * 3));
		EraOneMk34Access.groundRing(level, at, radius, (int) (8 + radius * 5));
		BlockState st = level.getBlockState(BlockPos.containing(at.x, at.y - 0.2, at.z));
		if (!st.isAir()) {
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, st), at.x, at.y + 0.1, at.z, 40, radius * 0.35, 0.1, radius * 0.35, 0.2);
		}
	}

	private static void breakAt(ServerPlayer p, Vec3 at, int radius) {
		ServerLevel level = p.serverLevel();
		if (AbilityHelpers.canGrief() && level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
			IronManBlockBreak.breakCluster(level, p, BlockPos.containing(at), radius);
		}
	}

	private static boolean blow(ServerPlayer p, LivingEntity e, float damage) {
		e.invulnerableTime = 0;
		return EraOneMk34Access.hit(p, e, damage);
	}

	// ================================================================== G: Piledriver

	private static boolean pile(ServerPlayer p) {
		S s = free(p);
		if (s == null) {
			return false;
		}
		LivingEntity t = inFront(p, PILE_REACH);
		if (t == null) {
			return noTarget(p);
		}
		begin(s, Act.PILE);
		s.target = t.getId();
		EraOneMk34Access.pose(p, IronManAbilityFx.HB2_PILE, PILE_FIRST + (PILE_BLOWS - 1) * PILE_EVERY + 7);
		IronManSounds.play(p, IronManSounds.CLAMP, 1.2f, 0.7f);
		return true;
	}

	private static boolean tickPile(ServerPlayer p, S s) {
		LivingEntity t = target(p, s);
		if (t == null || t.distanceTo(p) > 14) {
			return false;
		}
		Vec3 look = EraOneMk1Moves.flatLook(p);
		Vec3 at = EraOneMk34Access.groundAt(p, p.position().add(look.scale(1.9 + t.getBbWidth() / 2)).add(0, 1, 0));
		hold(t, at);
		int n = s.tick - PILE_FIRST;
		if (n < 0 || n % PILE_EVERY != 0) {
			return true;
		}
		int blow = n / PILE_EVERY + 1;
		boolean last = blow >= PILE_BLOWS;
		ServerLevel level = p.serverLevel();
		blow(p, t, last ? PILE_LAST : PILE_DAMAGE);
		Vec3 c = EraOneMk34Access.centre(t);
		level.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 16, 0.3, 0.3, 0.3, 0.4);
		EraOneMk34Access.sound(p, IronManSounds.PUNCH, 1.2f, 0.6f + blow * 0.05f);
		EraOneMk34Access.soundAt(level, c, SoundEvents.ANVIL_LAND, 0.6f, 0.6f + blow * 0.08f);
		if (last) {
			quake(level, at, 3.0);
			level.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y, c.z, 1, 0, 0, 0, 0);
			EraOneMk34Access.shove(t, p.position(), 1.6, 0.4);
		}
		return !last;
	}

	// ================================================================== Shift+G: Wrecking Ball

	private static boolean ball(ServerPlayer p) {
		S s = free(p);
		if (s == null) {
			return false;
		}
		LivingEntity t = inFront(p, BALL_REACH);
		if (t == null) {
			return noTarget(p);
		}
		begin(s, Act.BALL);
		s.target = t.getId();
		EraOneMk34Access.pose(p, IronManAbilityFx.HB2_BALL, BALL_RELEASE + 8);
		IronManSounds.play(p, IronManSounds.SERVO, 1.2f, 0.6f);
		return true;
	}

	private static boolean tickBall(ServerPlayer p, S s) {
		LivingEntity t = target(p, s);
		if (t == null || t.distanceTo(p) > 16) {
			return false;
		}
		Vec3 look = EraOneMk1Moves.flatLook(p);
		Vec3 right = EraOneMk34Access.rightOf(p, look);
		// over one shoulder and down, over the other and down, then away
		double k = s.tick <= BALL_FIRST ? (double) s.tick / BALL_FIRST : s.tick <= BALL_SECOND ? (double) (s.tick - BALL_FIRST) / (BALL_SECOND - BALL_FIRST)
				: (double) (s.tick - BALL_SECOND) / (BALL_RELEASE - BALL_SECOND);
		double side = s.tick <= BALL_FIRST ? 1.6 * k : s.tick <= BALL_SECOND ? 1.6 - 3.2 * k : -1.6 + 1.6 * k;
		double height = s.tick <= BALL_SECOND ? Math.sin(Math.PI * Math.min(1.0, k)) * 3.4 : 2.6 * k;
		hold(t, p.position().add(look.scale(1.8)).add(right.scale(side)).add(0, height + 0.05, 0));
		if (s.tick == BALL_FIRST || s.tick == BALL_SECOND) {
			ServerLevel level = p.serverLevel();
			Vec3 at = EraOneMk5Moves.boss(t) ? t.position() : EraOneMk34Access.groundAt(p, t.position().add(0, 1, 0));
			blow(p, t, BALL_SLAM);
			for (LivingEntity e : EraOneMk34Access.around(p, at.add(0, 0.5, 0), BALL_RADIUS)) {
				if (e != t && EraOneMk34Access.hit(p, e, BALL_SPLASH)) {
					EraOneMk34Access.shove(e, at, 0.9, 0.4);
				}
			}
			quake(level, at, BALL_RADIUS);
			EraOneMk34Access.soundAt(level, at, SoundEvents.GENERIC_EXPLODE, 0.8f, 0.7f);
			EraOneMk34Access.soundAt(level, at, SoundEvents.ANVIL_LAND, 0.8f, 0.5f);
		}
		if (s.tick < BALL_RELEASE) {
			return true;
		}
		blow(p, t, BALL_DAMAGE);
		if (t.isAlive() && !EraOneMk5Moves.boss(t)) {
			t.setDeltaMovement(p.getLookAngle().scale(BALL_THROW).add(0, 0.3, 0));
			t.hurtMarked = true;
			s.thrown = t.getId();
			s.thrownTicks = 40;
		}
		EraOneMk34Access.sound(p, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.3f, 0.6f);
		return false;
	}

	/** The thrown one bowls over whoever it hits. */
	private static void tickThrown(ServerPlayer p, S s) {
		if (!(p.level().getEntity(s.thrown) instanceof LivingEntity t) || !t.isAlive() || --s.thrownTicks <= 0) {
			s.thrown = -1;
			return;
		}
		boolean stopped = t.horizontalCollision || t.onGround() && s.thrownTicks < 34;
		for (LivingEntity e : EraOneMk34Access.around(p, EraOneMk34Access.centre(t), stopped ? BALL_RADIUS : 1.4)) {
			if (e != t && s.hit.add(e.getId()) && EraOneMk34Access.hit(p, e, BALL_SPLASH)) {
				EraOneMk34Access.shove(e, t.position(), 0.9, 0.4);
			}
		}
		if (stopped) {
			s.thrown = -1;
			quake(p.serverLevel(), t.position(), 2.0);
			EraOneMk34Access.soundAt(p.serverLevel(), t.position(), SoundEvents.ANVIL_LAND, 0.9f, 0.7f);
		}
	}

	// ================================================================== X: Freight Train

	private static boolean train(ServerPlayer p) {
		S s = free(p);
		if (s == null) {
			return false;
		}
		begin(s, Act.TRAIN);
		s.dir = p.onGround() ? EraOneMk1Moves.flatLook(p) : p.getLookAngle().normalize();
		s.from = p.position();
		double wall = TRAIN_BLOCKS + 1.0;
		for (double y : new double[] { 1.2, 2.2, 3.2 }) { // over what it can step on
			wall = Math.min(wall, EraOneMk34Access.wallDistance(p, s.from.add(0, y, 0), s.dir, TRAIN_BLOCKS + 1.0));
		}
		s.length = Math.max(0.0, Math.min(TRAIN_BLOCKS, wall - 1.0));
		EraOneMk34Access.sound(p, IronManSounds.THRUSTER, 1.4f, 0.6f);
		EraOneMk34Access.sound(p, IronManSounds.FLIGHT_BURST, 1.0f, 0.7f);
		return true;
	}

	private static boolean tickTrain(ServerPlayer p, S s) {
		ServerLevel level = p.serverLevel();
		double done = p.position().subtract(s.from).dot(s.dir);
		boolean over = done >= s.length - 0.4 || s.tick > TRAIN_BLOCKS / TRAIN_SPEED + 6 || s.tick > 3 && p.horizontalCollision;
		EraOneMk34Access.pose(p, IronManAbilityFx.HB2_TRAIN, 5);
		p.resetFallDistance();
		Vec3 body = p.position().add(0, p.getBbHeight() * 0.4, 0);
		for (LivingEntity e : EraOneMk34Access.along(p, body, body.add(s.dir.scale(2.6)), TRAIN_WIDTH)) {
			if (s.hit.add(e.getId())) {
				EraOneMk34Access.hit(p, e, TRAIN_DAMAGE);
				EraOneMk34Access.soundAt(level, e.position(), SoundEvents.ANVIL_LAND, 0.7f, 0.7f);
			}
		}
		Vec3 front = p.position().add(s.dir.scale(2.2));
		for (int id : s.hit) {
			if (level.getEntity(id) instanceof LivingEntity e && e.isAlive() && !EraOneMk5Moves.boss(e)) {
				if (over) {
					if (s.length < TRAIN_BLOCKS - 0.01) {
						blow(p, e, TRAIN_WALL);
					}
					EraOneMk34Access.shove(e, p.position(), 1.4, 0.5);
					continue;
				}
				Vec3 v = front.subtract(e.position()).multiply(1, 0, 1);
				double max = TRAIN_SPEED * 1.5;
				e.setDeltaMovement((v.length() > max ? v.normalize().scale(max) : v).add(0, s.dir.y * TRAIN_SPEED + 0.05, 0));
				e.hurtMarked = true;
				e.resetFallDistance();
			}
		}
		Vec3 feet = p.position();
		level.sendParticles(ParticleTypes.FLAME, feet.x, feet.y + 0.3, feet.z, 8, 0.4, 0.1, 0.4, 0.04);
		level.sendParticles(ParticleTypes.LARGE_SMOKE, feet.x, feet.y + 0.3, feet.z, 3, 0.4, 0.1, 0.4, 0.02);
		if (!over) {
			EraOneMk34Access.launch(p, s.dir.scale(TRAIN_SPEED));
			return true;
		}
		EraOneMk34Access.launch(p, s.dir.scale(0.2));
		if (s.length < TRAIN_BLOCKS - 0.01) {
			Vec3 wall = p.position().add(s.dir.scale(1.6)).add(0, 1.6, 0);
			level.sendParticles(ParticleTypes.EXPLOSION, wall.x, wall.y, wall.z, 3, 0.6, 0.8, 0.6, 0);
			EraOneMk34Access.soundAt(level, wall, SoundEvents.GENERIC_EXPLODE, 1.0f, 0.7f);
			breakAt(p, wall, 2);
		}
		return false;
	}

	// ================================================================== Shift+X: Fault Line

	private static boolean fault(ServerPlayer p) {
		S s = free(p);
		if (s == null) {
			return false;
		}
		begin(s, Act.FAULT_UP);
		s.dir = EraOneMk1Moves.flatLook(p);
		if (com.projecthero.mod.ironman.IronManFlight.isFlying(p)) {
			com.projecthero.mod.ironman.IronManFlight.setFlying(p, false);
		} else {
			EraOneMk34Access.launch(p, new Vec3(s.dir.x * 0.25, 0.85, s.dir.z * 0.25));
		}
		EraOneMk34Access.pose(p, IronManAbilityFx.HB2_FAULT_LEAP, 80);
		EraOneMk34Access.sound(p, IronManSounds.FLIGHT_BURST, 1.0f, 0.7f);
		return true;
	}

	private static boolean tickFaultUp(ServerPlayer p, S s) {
		p.resetFallDistance();
		if (s.tick > 80) {
			return false;
		}
		if (s.tick >= 8 && !p.onGround()) {
			EraOneMk34Access.launch(p, new Vec3(p.getDeltaMovement().x * 0.8, -1.6, p.getDeltaMovement().z * 0.8));
		}
		if (s.tick < 5 || !p.onGround()) {
			return true;
		}
		ServerLevel level = p.serverLevel();
		Vec3 at = p.position();
		for (LivingEntity e : EraOneMk34Access.around(p, at.add(0, 0.5, 0), FAULT_STOMP_RADIUS)) {
			if (EraOneMk34Access.hit(p, e, FAULT_STOMP)) {
				EraOneMk34Access.shove(e, at, 0.6, 0.5);
			}
		}
		quake(level, at, FAULT_STOMP_RADIUS);
		level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.3, at.z, 2, 0.6, 0.1, 0.6, 0);
		EraOneMk34Access.pose(p, IronManAbilityFx.HB2_FAULT_STOMP, 18);
		EraOneMk34Access.soundAt(level, at, SoundEvents.GENERIC_EXPLODE, 1.3f, 0.5f);
		EraOneMk34Access.sound(p, IronManSounds.POD_LAND, 1.2f, 0.6f);
		s.act = Act.FAULT_SPLIT;
		s.tick = 0;
		s.from = at;
		s.dir = EraOneMk1Moves.flatLook(p);
		s.hit.clear();
		return true;
	}

	private static boolean tickFaultSplit(ServerPlayer p, S s) {
		double d = 1.5 + (s.tick - 1) * 1.25;
		if (d > FAULT_LENGTH) {
			return false;
		}
		ServerLevel level = p.serverLevel();
		Vec3 q = EraOneMk34Access.groundAt(p, s.from.add(s.dir.scale(d)).add(0, 1.2, 0));
		BlockState st = level.getBlockState(BlockPos.containing(q.x, q.y - 0.2, q.z));
		if (!st.isAir()) {
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, st), q.x, q.y + 0.2, q.z, 30, 0.5, 0.5, 0.5, 0.3);
		}
		level.sendParticles(ParticleTypes.LAVA, q.x, q.y + 0.1, q.z, 2, 0.4, 0.1, 0.4, 0);
		level.sendParticles(ParticleTypes.CLOUD, q.x, q.y + 0.2, q.z, 5, 0.5, 0.2, 0.5, 0.06);
		EraOneMk34Access.soundAt(level, q, SoundEvents.DEEPSLATE_BREAK, 1.2f, 0.6f);
		for (LivingEntity e : EraOneMk34Access.around(p, q.add(0, 0.8, 0), FAULT_WIDTH)) {
			if (s.hit.add(e.getId())) {
				blow(p, e, FAULT_DAMAGE);
				e.setDeltaMovement(e.getDeltaMovement().multiply(0.3, 0, 0.3).add(0, EraOneMk5Moves.boss(e) ? 0.15 : 0.95, 0));
				e.hurtMarked = true;
			}
		}
		return true;
	}

	// ================================================================== C: Broadside

	private static boolean broadside(ServerPlayer p) {
		S s = free(p);
		if (s == null) {
			return false;
		}
		begin(s, Act.SIDE);
		s.from = p.position();
		IronManSounds.play(p, IronManSounds.UNIBEAM_CHARGE, 1.2f, 0.7f);
		IronManSounds.play(p, IronManSounds.CLAMP, 1.2f, 0.6f);
		return true;
	}

	private static boolean tickSide(ServerPlayer p, S s) {
		EraOneMk34Access.launch(p, new Vec3(0, p.onGround() || com.projecthero.mod.ironman.IronManFlight.isFlying(p) ? 0 : -0.4, 0)); // bolted down
		p.resetFallDistance();
		IronManAbilityFx.hold(p, IronManAbilityFx.HB2_BROADSIDE);
		Vec3 chest = EraOneMk34Access.chest(p);
		if (s.tick < SIDE_BRACE) {
			p.serverLevel().sendParticles(ParticleTypes.END_ROD, chest.x, chest.y, chest.z, 3, 0.3, 0.3, 0.3, 0.05);
			return true;
		}
		Vec3 dir = EraOneMk34Access.aimPoint(p, SIDE_RANGE).subtract(chest).normalize();
		double len = EraOneMk34Access.wallDistance(p, chest, dir, SIDE_RANGE);
		int t = s.tick - SIDE_BRACE;
		if (BeamClash.locked(p)) {
			BeamClash.report(p, chest, dir, SIDE_RANGE, SIDE_CLASH_POWER, SIDE_COLOUR);
			s.tick--; // the clash draws and settles it; the clock waits
			return true;
		}
		BeamClash.report(p, chest, dir, len, SIDE_CLASH_POWER, SIDE_COLOUR);
		if (t % 10 == 0) {
			EraOneMk34Access.beam(p, chest, dir, SIDE_RANGE, SIDE_WIDTH, true, EraOneMk34Access.BEAM_MEGA, SIDE_BEAM, 0.4);
			IronManSounds.play(p, IronManSounds.BEAM_CRACKLE, 1.1f, 0.6f);
		} else {
			EraOneMk34Access.broadcastBeam(p, chest, chest.add(dir.scale(len)), EraOneMk34Access.BEAM_MEGA);
		}
		if (t % 5 == 2) {
			boolean left = t / 5 % 2 == 0;
			Vec3 palm = left ? EraOneMk34Access.leftPalm(p) : EraOneMk34Access.palm(p);
			for (LivingEntity e : EraOneMk34Access.beam(p, palm, EraOneMk34Access.aimPoint(p, SIDE_RANGE).subtract(palm).normalize(), SIDE_RANGE, 0.9, false,
					EraOneMk34Access.BEAM_REPULSOR, SIDE_PALM, 0.3)) {
				e.invulnerableTime = 0;
			}
			IronManSounds.play(p, IronManSounds.REPULSOR_BLAST, 0.8f, 0.8f);
		}
		if (t % 8 == 4) {
			Vec3 from = EraOneMk34Access.shoulder(p, t / 8 % 2).add(0, 0.4, 0);
			Vec3 to = EraOneMk34Access.aimPoint(p, SIDE_RANGE).add((p.getRandom().nextDouble() - 0.5) * 4, 0, (p.getRandom().nextDouble() - 0.5) * 4);
			IronManMissileEntity m = EraOneMk34Access.missile(p, from, to.subtract(from).normalize(), 1.4, SIDE_ROCKET, SIDE_ROCKET * 0.6f, 2.6f);
			EraOneMk34Access.spawn(p, m);
			EraOneMk34Access.sound(p, IronManSounds.ROCKET_LAUNCH, 0.7f, 1.1f);
		}
		if (t < SIDE_TICKS) {
			return true;
		}
		IronManSounds.play(p, IronManSounds.UNIBEAM_END, 1.1f, 0.6f);
		return false;
	}

	/** Is the Broadside firing? */
	public static boolean broadsiding(ServerPlayer p) {
		S s = PLAYERS.get(p.getUUID());
		return s != null && s.act == Act.SIDE;
	}

	// ================================================================== the wheel

	static boolean jackhammer(ServerPlayer p) {
		S s = free(p);
		if (s == null) {
			return false;
		}
		begin(s, Act.JACK);
		EraOneMk34Access.pose(p, IronManAbilityFx.HB2_JACK, JACK_TICKS + 3);
		IronManSounds.play(p, IronManSounds.MINIGUN_SPIN, 1.0f, 0.6f);
		return true;
	}

	private static boolean tickJack(ServerPlayer p, S s) {
		if (s.tick % JACK_EVERY != 0) {
			return s.tick < JACK_TICKS;
		}
		ServerLevel level = p.serverLevel();
		Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
		Vec3 struck = null;
		for (LivingEntity e : EraOneMk34Access.cone(p, eye.add(0, -1.0, 0), look, JACK_REACH, 32.0)) {
			struck = struck == null ? EraOneMk34Access.centre(e) : struck;
			blow(p, e, JACK_DAMAGE);
			e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 12, 2, false, false), p);
		}
		double wall = EraOneMk34Access.wallDistance(p, eye, look, JACK_REACH);
		Vec3 tip = struck != null ? struck : eye.add(look.scale(wall));
		if (wall < JACK_REACH - 0.01) {
			breakAt(p, eye.add(look.scale(wall + 0.6)), 1);
		}
		level.sendParticles(ParticleTypes.CRIT, tip.x, tip.y, tip.z, 14, 0.3, 0.3, 0.3, 0.4);
		level.sendParticles(ParticleTypes.POOF, tip.x, tip.y, tip.z, 3, 0.3, 0.3, 0.3, 0.05);
		EraOneMk34Access.soundAt(level, tip, SoundEvents.ANVIL_LAND, 0.45f, 1.3f);
		EraOneMk34Access.sound(p, IronManSounds.PUNCH, 0.8f, 0.7f);
		return s.tick < JACK_TICKS;
	}

	/** Whoever is under the crosshair, else nearest to it: from eyes that high a level look goes over everybody's head. */
	private static LivingEntity pick(ServerPlayer p, double range) {
		LivingEntity t = EraOneMk34Access.target(p, range);
		if (t != null) {
			return t;
		}
		List<LivingEntity> near = EraOneMk34Access.cone(p, p.getEyePosition(), p.getLookAngle(), range, 18.0);
		return near.isEmpty() ? null : near.get(0);
	}

	static boolean containmentCage(ServerPlayer p) {
		LivingEntity t = pick(p, CAGE_RANGE);
		if (t == null) {
			return noTarget(p);
		}
		com.projecthero.mod.ironman.entity.BarrierEntity.cage(p, t);
		EraOneMk34Access.hit(p, t, CAGE_DAMAGE);
		EraOneMk34Access.pose(p, IronManAbilityFx.HB2_CAGE, 14);
		EraOneMk34Access.soundAt(p.serverLevel(), t.position(), IronManSounds.POD_LAND, 1.0f, 1.1f);
		return true;
	}

	static boolean veronicaDrop(ServerPlayer p) {
		// looking at the ground picks that ground; looking out level, the nearest enemy that way
		boolean ground = p.getXRot() > 12f && EraOneMk34Access.wallDistance(p, p.getEyePosition(), p.getLookAngle(), DROP_RANGE) < DROP_RANGE - 0.01;
		LivingEntity t = ground ? EraOneMk34Access.target(p, DROP_RANGE) : pick(p, DROP_RANGE);
		Vec3 spot = EraOneMk34Access.groundAt(p, (t != null ? t.position() : EraOneMk34Access.aimPoint(p, DROP_RANGE)).add(0, 1, 0));
		ServerLevel level = p.serverLevel();
		IronManSounds.play(p, IronManSounds.TARGET_LOCK, 1.0f, 0.7f);
		EraOneMk34Access.pose(p, IronManAbilityFx.HB2_DROP, DROP_WARN_TICKS + 8);
		for (int i = 0; i < DROP_WARN_TICKS; i += 4) {
			EraOneMk34Access.later(p, i, w -> EraOneMk34Access.ring(w.serverLevel(), spot.add(0, 0.2, 0), DROP_RADIUS, IronManArmoury.SHIELD_STYLE.dustBig(), 36));
		}
		EraOneMk34Access.later(p, DROP_WARN_TICKS - VeronicaCrateEntity.FALL, w -> {
			VeronicaCrateEntity.drop(w.serverLevel(), spot, w.getYRot());
			EraOneMk34Access.soundAt(w.serverLevel(), spot, IronManSounds.THRUSTER, 1.4f, 0.7f);
		});
		EraOneMk34Access.later(p, DROP_WARN_TICKS, w -> dropLands(w, spot));
		level.sendParticles(ParticleTypes.END_ROD, spot.x, spot.y + 0.3, spot.z, 10, 0.3, 0.1, 0.3, 0.05);
		return true;
	}

	/** Veronica's crate hits the ground (public for the tests). */
	public static int dropLands(ServerPlayer p, Vec3 spot) {
		ServerLevel level = p.serverLevel();
		int n = 0;
		for (LivingEntity e : EraOneMk34Access.around(p, spot.add(0, 0.5, 0), DROP_RADIUS)) {
			double d = e.position().distanceTo(spot);
			if (blow(p, e, (float) (DROP_DAMAGE * (d < 2.0 ? 1.0 : 0.6)))) {
				n++;
			}
			EraOneMk34Access.shove(e, spot, 1.2, 0.6);
		}
		quake(level, spot, DROP_RADIUS);
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, spot.x, spot.y + 0.4, spot.z, 1, 0, 0, 0, 0);
		EraOneMk34Access.soundAt(level, spot, SoundEvents.GENERIC_EXPLODE, 1.6f, 0.6f);
		EraOneMk34Access.soundAt(level, spot, IronManSounds.POD_LAND, 1.4f, 0.7f);
		breakAt(p, spot.add(0, -1, 0), 2);
		return n;
	}

	// ================================================================== tick

	private static void serverTick(MinecraftServer server) {
		for (Iterator<Map.Entry<UUID, S>> it = PLAYERS.entrySet().iterator(); it.hasNext(); ) {
			Map.Entry<UUID, S> e = it.next();
			ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
			if (p == null || !tickPlayer(p, e.getValue())) {
				it.remove();
			}
		}
	}

	/** Gametests: mock players are not on the server's list, so the test ticks its own. */
	public static void tickForTests(ServerPlayer p) {
		S s = PLAYERS.get(p.getUUID());
		if (s != null && !tickPlayer(p, s)) {
			PLAYERS.remove(p.getUUID());
		}
	}

	/** False once nothing is running for the player any more. */
	private static boolean tickPlayer(ServerPlayer p, S s) {
		if (!p.isAlive() || !EraThreeCommon.wearing(p, SUIT)) {
			return false;
		}
		if (s.thrown >= 0) {
			tickThrown(p, s);
		}
		s.tick++;
		boolean on = switch (s.act) {
			case PILE -> tickPile(p, s);
			case BALL -> tickBall(p, s);
			case TRAIN -> tickTrain(p, s);
			case FAULT_UP -> tickFaultUp(p, s);
			case FAULT_SPLIT -> tickFaultSplit(p, s);
			case SIDE -> tickSide(p, s);
			case JACK -> tickJack(p, s);
			case NONE -> false;
		};
		if (!on) {
			s.act = Act.NONE;
		}
		return on || s.thrown >= 0;
	}
}
