package com.projecthero.mod.ironman.entity;

import java.util.UUID;

import com.projecthero.mod.ironman.IronManSounds;
import com.projecthero.mod.ironman.suit.EraThreeCall;
import com.projecthero.mod.ironman.suit.HouseParty;
import com.projecthero.mod.space.SpaceDimensions;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "if armours run out of power or get destroyed then they fall to the ground in their powered down or destroyed state"): a suit that
 * went down at a House Party. It really falls, tumbles, hits, slides and lies there, fitted to the ground, out of everybody's way, until it is
 * picked up: by another suit ({@link SentryDuty}'s CARRY), by the recovery drones, or by its owner's own hands.
 *
 * <p>The suit stays one entity with its four pieces the whole time; the drones are only drawn round it ({@code RecoveryDrones}, client).
 */
public final class SentryFall {
	/** Why it is down. */
	public static final int EMPTY = 1, DESTROYED = 2;
	/** What it is going through (synced). */
	public static final int SPUTTER = 1, FALL = 2, LAND = 3, REST = 4, COME = 5, LIFT = 6, PLACE = 7, AWAY = 8, HELD = 9;
	/** How it lies (synced). The first two on its back, the next two on its face. */
	public static final int BACK = 0, BACK_ARM = 1, FRONT = 2, FRONT_REACH = 3, SEATED = 4;

	public static final int SPUTTER_TICKS = 18, COME_TICKS = 56, PLACE_TICKS = 14, AWAY_TICKS = 34;
	/** Half as thick as a suit is from chest to back, and how much of its height lies above its middle. */
	public static final double THICK = 0.17, HALF = 0.78;
	/** How fast it goes, of its usual speed, on the drones' cables or in another suit's arms. */
	static final float DRONE_PACE = 0.42f, CARRY_PACE = 0.5f;
	/** Nobody has picked it up this long after the party: the drones come. */
	private static final int DRONES_AFTER = 30;
	private static final int NO_WAY = 200;

	private final IronManSentryEntity s;
	private int kind, stage, pose;
	private int ticks;
	private final Tumble tumble = new Tumble();
	private boolean ground, slammed;
	/** The party it fell at; while that goes on it stays where it lies. */
	private long party;
	/** It is to be brought home; and it has been set down for good because there was nowhere to bring it. */
	private boolean recover, left, toOwner;
	/** The suit that is coming for it. */
	private UUID claim;
	private int claimLost;
	private BlockPos rack;

	SentryFall(IronManSentryEntity s, int kind, long party) {
		this.s = s;
		this.kind = kind;
		this.party = party;
	}

	// ------------------------------------------------------------------ how a body goes over (both sides run this)

	/** Its angle: 0 upright, 90 on its face, -90 on its back, and round and round in the air. */
	public static final class Tumble {
		public float angle, before, speed;

		/** One tick; true when it slams down flat in it. {@code way}: 1 forward, -1 backward. */
		public boolean step(boolean onGround, int way, float spin) {
			before = angle;
			if (!onGround) {
				speed += (way * spin - speed) * 0.12f;
				angle += speed;
				return false;
			}
			double r = Math.toRadians(angle);
			float pull = (float) (2.4 * Math.sin(2 * r));
			if (Math.abs(pull) < 0.35f && Math.abs(Math.cos(r)) > 0.5) {
				pull = way * 0.5f; // (balanced on its feet or its head: over it goes)
			}
			speed = speed * 0.96f + pull;
			float next = angle + speed, flat = Math.round((next - 90f) / 180f) * 180f + 90f;
			if (flat(angle) && Math.abs(speed) < 3f) {
				speed = 0f;
				return false;
			}
			if ((angle - flat) * (next - flat) <= 0f) { // down flat
				angle = flat;
				boolean hard = Math.abs(speed) > 4f;
				speed = hard ? -speed * 0.2f : 0f;
				return true;
			}
			angle = next;
			return false;
		}

		public boolean lies() {
			return flat(angle) && speed == 0f;
		}

		private static boolean flat(float a) {
			return Math.abs(Math.cos(Math.toRadians(a))) < 0.01;
		}

		public boolean faceUp() {
			return Math.sin(Math.toRadians(angle)) < 0;
		}
	}

	/** The way {@code id}'s suit goes over, and how fast it turns in the air. */
	public static int way(int id) {
		return (id * 31 >> 2 & 1) == 0 ? 1 : -1;
	}

	public static float spin(int id, int kind) {
		return (kind == DESTROYED ? 12f : 6.5f) + (id * 7 % 5) * 0.6f;
	}

	// ------------------------------------------------------------------ told to the clients

	public static int kindOf(int synced) {
		return synced & 3;
	}

	public static int stageOf(int synced) {
		return synced >> 2 & 15;
	}

	public static int poseOf(int synced) {
		return synced >> 6 & 7;
	}

	int synced() {
		return kind | stage << 2 | pose << 6;
	}

	private void stage(int to) {
		stage = to;
		ticks = 0;
		s.fallChanged();
	}

	int stage() {
		return stage;
	}

	/** Down on the ground, for anybody to pick up or repair. */
	boolean rests() {
		return stage == REST;
	}

	/** Nobody has it yet. */
	public boolean loose() {
		return stage <= REST;
	}

	/** It fell at a party and has not been brought home. */
	public boolean waits() {
		return loose() && !left;
	}

	/** Lies on for good (or until its owner says so): there was no platform for it. */
	boolean left() {
		return left;
	}

	int kind() {
		return kind;
	}

	/** Iron made it whole enough, but it is empty as well. */
	void nowEmpty() {
		kind = EMPTY;
		s.fallChanged();
	}

	// ------------------------------------------------------------------ down it goes

	void begin(ServerLevel level) {
		Vec3 at = s.position().add(0, 1, 0);
		IronManSounds.play(s, IronManSounds.POWER_FAIL, 1.0f, kind == DESTROYED ? 0.8f : 1.0f);
		if (kind == DESTROYED) {
			level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0, 0, 0, 0);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 46, 0.3, 0.5, 0.3, 0.45);
			level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, 26, 0.35, 0.6, 0.35, 0.05);
			level.sendParticles(ParticleTypes.LAVA, at.x, at.y, at.z, 6, 0.2, 0.3, 0.2, 0);
			level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.55f, 1.5f);
			double a = s.getRandom().nextDouble() * Math.PI * 2;
			s.setDeltaMovement(s.getDeltaMovement().scale(0.6).add(Math.cos(a) * 0.22, 0.24, Math.sin(a) * 0.22));
			stage(FALL);
		} else {
			stage(SPUTTER);
		}
	}

	void tick(ServerLevel level, ServerPlayer owner) {
		ticks++;
		if (stage == HELD) {
			if (!(s.getVehicle() instanceof IronManSentryEntity)) {
				claim = null;
				rack = null;
				tumble.angle = -90f;
				fallAgain();
			} else if (rack == null) {
				return;
			}
		}
		switch (stage) {
			case SPUTTER -> sputter(level);
			case FALL, LAND -> fall(level);
			case REST -> rest(level, owner);
			case COME -> {
				keepLand(level);
				if (ticks == COME_TICKS - 12) {
					IronManSounds.play(s, IronManSounds.CLAMP, 0.8f, 1.5f);
				}
				if (ticks % 10 == 1) {
					hum(level);
				}
				if (ticks >= COME_TICKS) {
					stage(LIFT);
				}
			}
			case LIFT -> lift(level, owner);
			case PLACE -> {
				if (s.getVehicle() == null) {
					s.setDeltaMovement(Vec3.ZERO);
					if (ticks >= PLACE_TICKS) {
						s.rackFallen(level, true);
					}
				}
			}
			default -> {
			}
		}
	}

	/** Out of power: the jets cough, the lights go on and off, and it sinks away under itself. */
	private void sputter(ServerLevel level) {
		boolean jet = !s.onGround() && s.getRandom().nextInt(SPUTTER_TICKS) > ticks;
		s.jets(jet);
		if (ticks % 5 == 1 && !s.onGround()) {
			IronManSounds.play(s, IronManSounds.THRUSTER, 0.5f, 0.55f + s.getRandom().nextFloat() * 0.3f);
			level.sendParticles(ParticleTypes.SMOKE, s.getX(), s.getY() + 0.1, s.getZ(), 8, 0.15, 0.1, 0.15, 0.02);
		}
		if (ticks % 6 == 3) {
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, s.getX(), s.getY() + 1.3, s.getZ(), 3, 0.15, 0.15, 0.15, 0.05);
		}
		if (!s.onGround() || !SpaceDimensions.isSpace(level.dimension())) {
			Vec3 v = s.getDeltaMovement().scale(0.88);
			double sink = s.onGround() ? -0.08 : jet ? 0.015 : -0.035;
			s.setDeltaMovement(v.x + (s.getRandom().nextDouble() - 0.5) * 0.05, Mth.clamp(v.y + sink, -0.25, 0.12), v.z + (s.getRandom().nextDouble() - 0.5) * 0.05);
			s.move(MoverType.SELF, s.getDeltaMovement());
		}
		if (ticks >= SPUTTER_TICKS) {
			s.jets(false);
			stage(FALL);
		}
	}

	/** The platform it was at the door of isn't free any more. */
	void again() {
		rack = null;
		s.rackAt(null);
		claim = null;
		tumble.angle = 0f;
		fallAgain();
	}

	/** It is on its platform; the drones are off. */
	void away() {
		stage(AWAY);
	}

	private void fallAgain() {
		s.noPhysics = false;
		ground = slammed = false;
		stage(FALL);
	}

	private void fall(ServerLevel level) {
		boolean space = SpaceDimensions.isSpace(level.dimension()), wet = s.isInWater() || s.isInLava();
		Vec3 v = s.getDeltaMovement();
		if (space && !ground) {
			v = v.scale(0.94);
		} else {
			v = new Vec3(v.x * 0.98, (v.y - (wet ? 0.014 : 0.08)) * (wet ? 0.86 : 0.98), v.z * 0.98);
			if (wet) {
				v = new Vec3(v.x * 0.85, v.y, v.z * 0.85);
			}
		}
		double down = -v.y;
		s.setDeltaMovement(v);
		s.move(MoverType.SELF, v);
		v = s.getDeltaMovement();
		if (wet && ticks % 3 == 0 && s.isInWater()) {
			level.sendParticles(ParticleTypes.BUBBLE, s.getX(), s.getY() + 0.4, s.getZ(), 5, 0.3, 0.3, 0.3, 0.03);
		}
		if (kind == DESTROYED && ticks % 2 == 0 && !ground) {
			level.sendParticles(ParticleTypes.LARGE_SMOKE, s.getX(), s.getY() + 0.6, s.getZ(), 2, 0.15, 0.2, 0.15, 0.01);
		}
		if (s.onGround()) {
			if (!ground) {
				ground = true;
				faceOpenGround(level);
				hit(level, down);
				stage(LAND);
			}
			double up = down > 0.45 ? Math.min(0.32, down * 0.26) : 0;
			if (up > 0) {
				v = new Vec3(v.x * 0.7, up, v.z * 0.7);
			} else {
				v = new Vec3(v.x * 0.74, 0, v.z * 0.74);
				if (v.horizontalDistanceSqr() > 0.004 && ticks % 2 == 0) {
					dust(level, 4, 0.02);
				}
			}
			s.setDeltaMovement(v);
		}
		if (tumble.step(ground, way(s.getId()), spin(s.getId(), kind)) && !slammed) {
			slammed = true;
			hit(level, 0.6);
		}
		if (ground && s.onGround() && tumble.lies() && s.getDeltaMovement().horizontalDistanceSqr() < 0.001 || ticks > 400 || space && !ground && ticks > 60) {
			lieDown(level);
		}
	}

	/** Metal on stone. */
	private void hit(ServerLevel level, double down) {
		float hard = (float) Mth.clamp(down, 0.15, 1.4);
		dust(level, (int) (10 + hard * 34), 0.05 + hard * 0.1);
		if (down > 0.5) {
			level.sendParticles(ParticleTypes.POOF, s.getX(), s.getY() + 0.1, s.getZ(), (int) (hard * 12), 0.5, 0.05, 0.5, 0.05);
			level.sendParticles(ParticleTypes.ELECTRIC_SPARK, s.getX(), s.getY() + 0.2, s.getZ(), (int) (hard * 14), 0.4, 0.1, 0.4, 0.2);
		}
		level.playSound(null, s.getX(), s.getY(), s.getZ(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.2f + hard * 0.35f, 0.62f + s.getRandom().nextFloat() * 0.12f);
		IronManSounds.play(s, IronManSounds.POD_LAND, 0.3f + hard * 0.4f, 0.9f);
	}

	private void dust(ServerLevel level, int n, double speed) {
		BlockState on = level.getBlockState(BlockPos.containing(s.getX(), s.getY() - 0.2, s.getZ()));
		if (!on.isAir()) {
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, on), s.getX(), s.getY() + 0.1, s.getZ(), n, 0.45, 0.05, 0.45, speed);
		}
	}

	// ------------------------------------------------------------------ how it lies

	private static final int[] TURNS = { 0, 25, -25, 50, -50, 75, -75, 100, -100, 130, -130, 160 };

	/** Turned so that neither its head nor its feet are in a wall. False when there is no such way. */
	private boolean faceOpenGround(ServerLevel level) {
		for (int t : TURNS) {
			if (open(level, s.getYRot() + t, 1) && open(level, s.getYRot() + t, -1)) {
				s.setYRot(s.getYRot() + t);
				s.setYHeadRot(s.getYRot());
				return true;
			}
		}
		return false;
	}

	/** Room for that end of it, a step up or down or level? */
	private boolean open(ServerLevel level, float yaw, int end) {
		Vec3 fwd = Vec3.directionFromRotation(0f, yaw).scale(end);
		double lift = 0;
		for (double d : new double[] { 0.45, 0.9 }) {
			boolean ok = false;
			for (double up : new double[] { 0, 0.5, 1.0 }) {
				if (up <= lift + 0.5 && free(level, s.position().add(fwd.scale(d)).add(0, up, 0))) {
					lift = up;
					ok = true;
					break;
				}
			}
			if (!ok) {
				return false;
			}
		}
		return true;
	}

	private static boolean free(ServerLevel level, Vec3 at) {
		return level.noCollision(new AABB(at.x - 0.2, at.y + 0.04, at.z - 0.2, at.x + 0.2, at.y + 0.42, at.z + 0.2));
	}

	private void lieDown(ServerLevel level) {
		boolean room = faceOpenGround(level);
		pose = !room ? SEATED : (tumble.faceUp() ? BACK : FRONT) + s.getRandom().nextInt(2);
		if (!room) { // in a hole: sitting against its wall, its legs where there is some room
			for (int t : TURNS) {
				if (free(level, s.position().add(Vec3.directionFromRotation(0f, s.getYRot() + t).scale(0.5)))) {
					s.setYRot(s.getYRot() + t);
					break;
				}
			}
		}
		s.setDeltaMovement(Vec3.ZERO);
		s.noPhysics = true;
		stage(REST);
		s.recordPosition(level);
	}

	private void rest(ServerLevel level, ServerPlayer owner) {
		s.setDeltaMovement(Vec3.ZERO);
		if (ticks % 10 == 0 && !SpaceDimensions.isSpace(level.dimension())) {
			AABB under = new AABB(s.getX() - 0.28, s.getY() - 0.12, s.getZ() - 0.28, s.getX() + 0.28, s.getY() + 0.1, s.getZ() + 0.28);
			if (level.noCollision(under)) {
				tumble.angle = pose == SEATED ? 0f : pose < FRONT ? -90f : 90f; // the ground is gone
				tumble.speed = 0f;
				fallAgain();
				return;
			}
			for (int up = 0; up < 3 && !level.noCollision(under.move(0, 0.2, 0).deflate(0.05, 0, 0.05)); up++) {
				s.setPos(s.getX(), Math.floor(s.getY()) + 1, s.getZ()); // somebody built where it lies
				under = under.move(0, 1, 0);
			}
		}
		if (!recover && !left && !HouseParty.runs(s.ownerId(), party)) {
			recover = true;
			ticks = 1;
		}
		if (!recover) {
			return;
		}
		if (claim != null) {
			keepLand(level);
			boolean coming = level.getEntity(claim) instanceof IronManSentryEntity c && !c.isRemoved() && c.duty() != null && c.duty().carries(s.getUUID());
			claimLost = coming ? 0 : claimLost + 1;
			if (claimLost > 20) {
				claim = null;
				ticks = 1;
			}
			return;
		}
		if (ticks >= DRONES_AFTER && ticks % 20 == DRONES_AFTER % 20) {
			drones(level, owner);
		}
	}

	private void keepLand(ServerLevel level) {
		if (level.getGameTime() % 40 == 0) {
			SentryLend.ticket(level, s.blockPosition());
		}
	}

	// ------------------------------------------------------------------ brought home

	/** The party is over: this is where it goes. False: nowhere, and nobody to bring it to. */
	public boolean bringHome(ServerLevel level, ServerPlayer owner) {
		recover = true;
		left = false;
		ticks = Math.min(ticks, 1);
		return whereTo(level) || owner != null;
	}

	private boolean whereTo(ServerLevel level) {
		BlockPos now = s.homeDock();
		if (now != null && (level.isPositionEntityTicking(now) ? !SentrySendHome.takes(level, now, s.ownerId(), s.suitId())
				: com.projecthero.mod.ironman.data.StarkPlatformRegistry.get(level).at(level, now).isEmpty())) { // (broken in land nobody loads)
			now = null;
		}
		if (now == null) {
			now = SentrySendHome.dock(level, s.ownerId(), s.suitId(), s, s.blockPosition(), s.getUUID());
			s.dockAt(now);
		}
		return now != null;
	}

	/** Set down beside its owner: there is no platform for it. */
	void layDown() {
		left = true;
		recover = false;
		SentryDuty.say(s, ChatFormatting.GOLD, "laid_down", EraThreeCall.name(s.suitId()));
	}

	/** Another suit is coming for it. */
	public void claim(IronManSentryEntity by) {
		claim = by.getUUID();
		claimLost = 0;
	}

	boolean claimedBy(IronManSentryEntity by) {
		return by.getUUID().equals(claim);
	}

	void letGo() {
		claim = null;
		ticks = 1;
	}

	/** Up into {@code by}'s arms. */
	boolean lifted(IronManSentryEntity by) {
		s.noPhysics = true;
		if (!s.startRiding(by, true)) {
			return false;
		}
		stage(HELD);
		return true;
	}

	/** Out of its carrier's arms and on to the platform at {@code dock}. */
	void place(BlockPos dock) {
		rack = dock;
		s.rackAt(dock);
		stage(PLACE);
	}

	/** Stark recovery drones, out of the sky. */
	private void drones(ServerLevel level, ServerPlayer owner) {
		toOwner = !whereTo(level);
		if (toOwner && owner == null) {
			return; // nowhere to bring it and nobody to bring it to: it waits
		}
		keepLand(level);
		IronManSounds.play(s, IronManSounds.SCAN, 0.8f, 1.3f);
		stage(COME);
	}

	/** They hum. */
	private void hum(ServerLevel level) {
		level.playSound(null, s.getX(), s.getY() + 1.5, s.getZ(), IronManSounds.THRUSTER, SoundSource.PLAYERS, 0.3f, 1.9f);
		level.playSound(null, s.getX(), s.getY() + 1.5, s.getZ(), SoundEvents.BEE_LOOP, SoundSource.PLAYERS, 0.25f, 0.6f);
	}

	private void lift(ServerLevel level, ServerPlayer owner) {
		if (ticks % 10 == 1) {
			hum(level);
		}
		if (toOwner && owner == null) {
			if (ticks % 40 == 0) { // they left: down again, and it waits for them
				fallAgain();
			}
			return;
		}
		if (!toOwner && ticks % 20 == 1 && !whereTo(level)) {
			toOwner = true;
			return;
		}
		BlockPos dock = s.homeDock();
		if (!toOwner && ticks % 40 == 1) {
			SentryLend.ticket(level, dock);
		}
		if (toOwner && (ownerSpot == null || ticks % 20 == 1)) {
			ownerSpot = s.landingSpot(level, owner);
		}
		Vec3 to = toOwner ? ownerSpot : Vec3.atBottomCenterOf(dock.above());
		boolean there = s.travel(null, to), stuck = s.tripShutIn() || s.tripWaited() > NO_WAY;
		if (toOwner && (there || stuck)) {
			s.forgetTrip();
			left = true;
			recover = false;
			tumble.angle = 0f;
			fallAgain();
			SentryDuty.say(s, ChatFormatting.GOLD, "laid_down", EraThreeCall.name(s.suitId()));
		} else if (there && level.isPositionEntityTicking(dock)) {
			s.forgetTrip();
			s.rackAt(dock);
			stage(PLACE);
		} else if (stuck) { // no way out of there for them: straight to its platform
			SentryDuty.say(s, ChatFormatting.GOLD, "dug_out", EraThreeCall.name(s.suitId()));
			s.queueFallen(level);
		}
	}

	private Vec3 ownerSpot;

	/** Under the world: straight to its platform. False when it has none. */
	boolean lost(ServerLevel level) {
		if (!whereTo(level)) {
			return false;
		}
		SentryDuty.say(s, ChatFormatting.GOLD, "from_below", EraThreeCall.name(s.suitId()));
		s.queueFallen(level);
		return true;
	}

	/** A place to stand beside it, for whoever picks it up: at its side first. Null = none. */
	Vec3 beside(ServerLevel level, IronManSentryEntity by) {
		Vec3 best = null;
		double bestAt = Double.MAX_VALUE;
		var dims = IronManEntityTypes.SENTRY.getDimensions();
		for (int i = 0; i < 12; i++) {
			double off = 90 + (i % 2 == 0 ? 0 : 180) + (i / 2 + 1) / 2 * (i / 2 % 2 == 0 ? 22 : -22);
			Vec3 out = s.position().add(Vec3.directionFromRotation(0f, (float) (s.getYRot() + off)).scale(0.95));
			for (double up : new double[] { 0, 0.5, 1, -0.5, -1 }) {
				Vec3 at = out.add(0, up, 0);
				if (level.noCollision(dims.makeBoundingBox(at.add(0, 0.02, 0))) && !level.noCollision(dims.makeBoundingBox(at).move(0, -0.1, 0).setMaxY(at.y + 0.1))) {
					double d = i / 4 * 4 + at.distanceTo(by.position()) * 0.5;
					if (d < bestAt) {
						bestAt = d;
						best = at;
					}
					break;
				}
			}
		}
		return best;
	}

	// ------------------------------------------------------------------ saved with the suit

	CompoundTag save() {
		CompoundTag t = new CompoundTag();
		t.putInt("Kind", kind);
		t.putInt("Stage", s.getVehicle() instanceof IronManSentryEntity ? HELD : stage);
		t.putInt("Pose", pose);
		t.putLong("Party", party);
		t.putBoolean("Recover", recover);
		t.putBoolean("Left", left);
		t.putBoolean("ToOwner", toOwner);
		t.putFloat("Angle", tumble.angle);
		return t;
	}

	static SentryFall load(IronManSentryEntity s, CompoundTag t) {
		SentryFall f = new SentryFall(s, Mth.clamp(t.getInt("Kind"), EMPTY, DESTROYED), t.getLong("Party"));
		int was = t.getInt("Stage");
		f.pose = Mth.clamp(t.getInt("Pose"), BACK, SEATED);
		f.recover = t.getBoolean("Recover");
		f.left = t.getBoolean("Left");
		f.toOwner = t.getBoolean("ToOwner");
		f.tumble.angle = t.getFloat("Angle");
		f.stage = switch (was) {
			case REST, COME -> REST;
			case LIFT -> LIFT;
			case PLACE -> LIFT;
			case HELD -> HELD;
			default -> FALL;
		};
		return f;
	}
}
