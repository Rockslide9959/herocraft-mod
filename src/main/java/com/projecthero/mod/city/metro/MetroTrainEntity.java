package com.projecthero.mod.city.metro;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import com.projecthero.mod.city.big.MetroStations;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A metro train: three cars, 27 blocks long, always along x or z. Its position is worked out from {@link MetroSchedule} on both
 * sides, so nothing about its movement has to be sent but now and then the time on its round trip.
 *
 * <p>Whoever is inside is a passenger with a place of their own in the cabin ({@link Seat}): {@code a} along the train and
 * {@code s} across it, from its middle. A player's own game moves them about in there and tells the server.
 */
public class MetroTrainEntity extends Entity {
	public static final double HALF_LENGTH = 13.5;
	public static final double HALF_WIDTH = 1.45;
	/** Where the middle of each door is along the train, and half its width. */
	public static final double[] DOORS = {-11.5, -6.5, -2.5, 2.5, 6.5, 11.5};
	public static final double DOOR = 1.0;
	public static final float SEAT_DEPTH = 0.55f;
	private static final int ROOM = 40;

	/** Lines, stops and names; set once. */
	private static final EntityDataAccessor<CompoundTag> INFO = SynchedEntityData.defineId(MetroTrainEntity.class, EntityDataSerializers.COMPOUND_TAG);
	private static final EntityDataAccessor<Integer> CLOCK = SynchedEntityData.defineId(MetroTrainEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> HELD = SynchedEntityData.defineId(MetroTrainEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<CompoundTag> SEATS = SynchedEntityData.defineId(MetroTrainEntity.class, EntityDataSerializers.COMPOUND_TAG);

	/** Set by the client: moves the player's own place in the cabin. */
	public static Consumer<MetroTrainEntity> clientTick = t -> {
	};

	/** Somebody's place in the cabin. */
	public static final class Seat {
		public float a;
		public float s;
		public boolean sits;
		/** Clients: where others are shown (smoothly), and how much they walk. */
		public float shownA;
		public float shownS;
		public float walked;
		public float walkedO;
		public float pace;

		Seat(float a, float s) {
			this.a = this.shownA = a;
			this.s = this.shownS = s;
		}
	}

	private final Map<UUID, Seat> seats = new HashMap<>();
	private final Map<UUID, Integer> welcome = new HashMap<>();
	private boolean seatsChanged;
	private MetroSchedule schedule;
	private double clock;
	private double drift;
	private MetroSchedule.At at;
	private float doorsO;
	private double speedO;
	/** The running of the line this belongs to (server). */
	Metro.Track track;
	private Vec3 exit;
	private int announced = -1;

	public MetroTrainEntity(EntityType<? extends MetroTrainEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
		setInvulnerable(true);
	}

	void setUp(Metro.Track t) {
		track = t;
		CompoundTag n = new CompoundTag();
		n.putBoolean("X", t.line.alongX());
		n.putInt("Mid", t.line.mid());
		n.putInt("Walk", t.line.walk());
		n.putInt("Side", t.side);
		n.putInt("Line", t.line.index());
		n.putIntArray("Stops", t.line.stops());
		ListTag names = new ListTag();
		for (MetroStations.Station s : t.line.stations()) {
			names.add(StringTag.valueOf(s.name()));
		}
		n.put("Names", names);
		entityData.set(INFO, n);
		schedule = t.schedule;
		run(t.clock(), t.held);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder b) {
		b.define(INFO, new CompoundTag());
		b.define(CLOCK, 0);
		b.define(HELD, false);
		b.define(SEATS, new CompoundTag());
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (!level().isClientSide()) {
			return;
		}
		if (key.equals(INFO)) {
			int[] stops = entityData.get(INFO).getIntArray("Stops");
			schedule = stops.length > 1 ? new MetroSchedule(stops) : null;
		} else if (key.equals(CLOCK) && schedule != null) {
			double off = Mth.positiveModulo(entityData.get(CLOCK) - clock + schedule.cycle() / 2.0, schedule.cycle()) - schedule.cycle() / 2.0;
			if (Math.abs(off) > 12 || at == null) {
				clock = entityData.get(CLOCK);
				drift = 0;
			} else {
				drift = off;
			}
		} else if (key.equals(SEATS)) {
			readSeats();
		}
	}

	// ---------------------------------------------------------------- what it is

	public boolean alongX() {
		return entityData.get(INFO).getBoolean("X");
	}

	/** -1 or 1: on which side of the line's middle its track is, and so on which side its doors open. */
	public int side() {
		return entityData.get(INFO).getInt("Side") < 0 ? -1 : 1;
	}

	public int line() {
		return entityData.get(INFO).getInt("Line");
	}

	public String stopName(int stop) {
		ListTag names = entityData.get(INFO).getList("Names", Tag.TAG_STRING);
		return stop >= 0 && stop < names.size() ? names.getString(stop) : "";
	}

	public int stops() {
		return entityData.get(INFO).getIntArray("Stops").length;
	}

	/** Where it is on its round now; null for a moment on clients. */
	public MetroSchedule.At where() {
		return at;
	}

	public boolean held() {
		return entityData.get(HELD);
	}

	public float doors(float pt) {
		return at == null ? 0 : Mth.lerp(pt, doorsO, openness());
	}

	private float openness() {
		return held() && at.docked() && at.tick() > MetroSchedule.OPENING ? Math.max(at.doors(), 0.999f) : at.doors();
	}

	public boolean doorsOpen() {
		return at != null && at.docked() && openness() > 0.6f;
	}

	/** Signed, blocks per tick. */
	public double speed() {
		return at == null ? 0 : at.speed();
	}

	/** Blocks per tick faster than a tick ago. */
	public double pull() {
		return speed() - speedO;
	}

	// ---------------------------------------------------------------- moving

	/** Puts it where it is at this time. */
	private void run(double time, boolean held) {
		if (schedule == null) {
			return;
		}
		clock = Mth.positiveModulo(time, schedule.cycle());
		doorsO = at == null ? 0 : openness();
		speedO = speed();
		at = schedule.at(clock);
		CompoundTag n = entityData.get(INFO);
		double along = at.along() + 0.5;
		double across = n.getInt("Mid") + 0.5 + 2 * side();
		setPos(alongX() ? along : across, n.getInt("Walk"), alongX() ? across : along);
		setBoundingBox(makeBoundingBox());
	}

	@Override
	public void tick() {
		if (level().isClientSide()) {
			if (schedule != null) {
				double step = held() ? 0 : 1;
				double mend = Mth.clamp(drift, -0.15, 0.15);
				drift -= mend;
				run(clock + step + mend, held());
				for (Entity e : getPassengers()) {
					seat(e);
				}
				clientTick.accept(this);
				smooth();
			}
			return;
		}
		if (track == null || track.entity != this) {
			discard();
			return;
		}
		serverRun();
		docking((ServerLevel) level());
		if (Math.abs(speed()) > 0.08) {
			clearTrack((ServerLevel) level());
		}
	}

	/** Moves on; also called for a train just outside the land that ticks. */
	void serverRun() {
		run(track.clock(), track.held);
		if (tickCount % 20 == 1 || entityData.get(HELD) != track.held) {
			entityData.set(HELD, track.held);
			entityData.set(CLOCK, (int) Math.floor(clock));
		}
		seats.keySet().removeIf(id -> getPassengers().stream().noneMatch(p -> p.getUUID().equals(id)) && (seatsChanged = true));
		if (seatsChanged && tickCount % 2 == 0) {
			writeSeats();
		}
	}

	@Override
	public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
		// (it knows better itself)
	}

	@Override
	public void lerpMotion(double x, double y, double z) {
	}

	// ---------------------------------------------------------------- the cabin

	/** Along the train from its middle. */
	public double along(Vec3 p) {
		return alongX() ? p.x - getX() : p.z - getZ();
	}

	/** Across the train from its middle, positive on the platform's side. */
	public double across(Vec3 p) {
		return (alongX() ? p.z - getZ() : p.x - getX()) * side();
	}

	/** From along and across (positive on the platform's side) into the world. */
	public Vec3 spot(double a, double s, double up) {
		return alongX() ? new Vec3(getX() + a, getY() + up, getZ() + s * side()) : new Vec3(getX() + s * side(), getY() + up, getZ() + a);
	}

	/** Which door this place along the train is in front of, or -1. */
	public static int doorAt(double a, double slack) {
		for (int i = 0; i < DOORS.length; i++) {
			if (Math.abs(a - DOORS[i]) <= DOOR - 0.3 + slack) {
				return i;
			}
		}
		return -1;
	}

	/** Can somebody stand here inside? */
	public static boolean roomAt(double a, double s) {
		double wide = Math.abs(s);
		if (Math.abs(a) > HALF_LENGTH - 0.75) {
			return false;
		}
		return wide <= HALF_WIDTH - 0.12 - SEAT_DEPTH - 0.28 || wide <= HALF_WIDTH - 0.4 && doorAt(a, 0.02) >= 0;
	}

	/** The seats: one beside the other along both walls between the doors. */
	public static double[] nearestSeat(double a, double s) {
		double[] best = null;
		double least = 1.7;
		for (int car = -1; car <= 1; car++) {
			for (int k : new int[] {-1, 0, 1}) {
				for (int side = -1; side <= 1; side += 2) {
					double sa = car * 9 + k * 0.95;
					double ss = side * (HALF_WIDTH - 0.12 - SEAT_DEPTH / 2);
					double d = Math.hypot(sa - a, ss - s);
					if (d < least) {
						least = d;
						best = new double[] {sa, ss};
					}
				}
			}
		}
		return best;
	}

	/** The nearest seat, if nobody sits there. */
	public double[] freeSeat(Seat q) {
		double[] seat = nearestSeat(q.a, q.s);
		return seat == null || seats.values().stream().anyMatch(o -> o != q && o.sits && Math.hypot(o.a - seat[0], o.s - seat[1]) < 0.5) ? null : seat;
	}

	public Seat seat(Entity e) {
		return seats.computeIfAbsent(e.getUUID(), k -> {
			double a = Mth.clamp(along(e.position()), -HALF_LENGTH + 0.8, HALF_LENGTH - 0.8);
			double s = Mth.clamp(across(e.position()), -HALF_WIDTH + 0.45, HALF_WIDTH - 0.2);
			if (!roomAt(a, Math.min(s, HALF_WIDTH - 0.4))) {
				s = 0;
			}
			seatsChanged = true;
			return new Seat((float) a, (float) s);
		});
	}

	public boolean sits(Entity e) {
		Seat s = seats.get(e.getUUID());
		return s != null && s.sits;
	}

	private void writeSeats() {
		seatsChanged = false;
		CompoundTag t = new CompoundTag();
		seats.forEach((id, s) -> {
			CompoundTag q = new CompoundTag();
			q.putFloat("a", s.a);
			q.putFloat("s", s.s);
			q.putBoolean("d", s.sits);
			t.put(id.toString(), q);
		});
		entityData.set(SEATS, t);
	}

	private void readSeats() {
		CompoundTag t = entityData.get(SEATS);
		for (String k : t.getAllKeys()) {
			UUID id = UUID.fromString(k);
			CompoundTag q = t.getCompound(k);
			Seat s = seats.get(id);
			if (s == null) {
				seats.put(id, s = new Seat(q.getFloat("a"), q.getFloat("s")));
			} else if (ownPlayer(id)) {
				continue; // (this game decides that itself)
			}
			s.a = q.getFloat("a");
			s.s = q.getFloat("s");
			s.sits = q.getBoolean("d");
		}
	}

	private boolean ownPlayer(UUID id) {
		for (Entity e : getPassengers()) {
			if (e.getUUID().equals(id)) {
				return e.isControlledByLocalInstance() || e instanceof net.minecraft.world.entity.player.Player p && p.isLocalPlayer();
			}
		}
		return false;
	}

	private void smooth() {
		seats.keySet().removeIf(id -> getPassengers().stream().noneMatch(p -> p.getUUID().equals(id)) && !entityData.get(SEATS).contains(id.toString()));
		seats.forEach((id, s) -> {
			float f = ownPlayer(id) ? 1 : 0.4f;
			float da = (s.a - s.shownA) * f;
			float ds = (s.s - s.shownS) * f;
			s.shownA += da;
			s.shownS += ds;
			s.pace += (Math.min(1, Mth.sqrt(da * da + ds * ds) * 4) - s.pace) * 0.4f;
			s.walkedO = s.walked;
			s.walked += s.pace;
		});
	}

	/** Clients: this player's place, for the way they walk. */
	public Seat known(Entity e) {
		return seats.get(e.getUUID());
	}

	@Override
	protected void positionRider(Entity e, MoveFunction move) {
		Seat s = seat(e);
		boolean client = level().isClientSide();
		Vec3 p = spot(client ? s.shownA : s.a, client ? s.shownS : s.s, s.sits ? 0.45 - 0.6 : 0.02);
		move.accept(e, p.x, p.y, p.z);
		e.fallDistance = 0;
		if (s.sits && e instanceof LivingEntity l) {
			float face = alongX() ? (s.s * side() > 0 ? 180 : 0) : s.s * side() > 0 ? 90 : -90;
			l.yBodyRot = face;
		}
	}

	/** A player says where they are now. */
	void walked(ServerPlayer p, float a, float s, int pose) {
		Seat q = seats.get(p.getUUID());
		if (q == null || !hasPassenger(p) || !Float.isFinite(a) || !Float.isFinite(s)) {
			return;
		}
		if (pose == MetroPayloads.Walk.OUT) {
			if (doorsOpen() && doorAt(q.a, 0.5) >= 0) {
				alight(p, q.a);
			}
			return;
		}
		if (pose == MetroPayloads.Walk.SIT) {
			double[] seat = freeSeat(q);
			if (seat != null) {
				q.a = (float) seat[0];
				q.s = (float) seat[1];
				q.sits = true;
			}
		} else if (roomAt(a, s) || doorsOpen() && s > 0 && s <= HALF_WIDTH + 0.1 && doorAt(a, 0.1) >= 0) {
			if (q.sits || Math.hypot(a - q.a, s - q.s) < 2.5) {
				q.a = a;
				q.s = s;
			}
			q.sits = false;
		}
		seatsChanged = true;
	}

	// ---------------------------------------------------------------- getting on and off

	private void docking(ServerLevel level) {
		welcome.entrySet().removeIf(w -> { // (after the game's own line about leaving a vehicle)
			if (tickCount < w.getValue()) {
				return false;
			}
			if (level.getPlayerByUUID(w.getKey()) instanceof ServerPlayer p && p.getVehicle() == this) {
				Metro.boarded(this, p, at);
			}
			return true;
		});
		if (at.docked()) {
			int k = at.stop() * 4;
			if (announced / 4 != at.stop() || announced < 0) {
				announced = k;
				Metro.arrived(this, at);
			}
			if (at.tick() >= MetroSchedule.OPENING && (announced & 1) == 0) {
				announced |= 1;
				level.playSound(null, this, MetroContent.DOORS_OPEN, net.minecraft.sounds.SoundSource.NEUTRAL, 1.6f, 1);
			}
			if (at.left() <= MetroSchedule.SHUT + 34 && !held() && (announced & 2) == 0) {
				announced |= 2;
				level.playSound(null, this, MetroContent.DOORS_SHUT, net.minecraft.sounds.SoundSource.NEUTRAL, 1.6f, 1);
			}
			if (doorsOpen()) {
				for (ServerPlayer p : level.players()) {
					if (p.getVehicle() == this) {
						if (p.isShiftKeyDown()) {
							Seat s = seat(p);
							alight(p, DOORS[nearestDoor(s.a)]);
						}
					} else if (atDoor(p)) {
						board(p);
					}
				}
			}
		} else if (announced >= 0) {
			announced = -1;
			Metro.left(this, at);
		}
		if (!doorsOpen() && tickCount % 10 == 0) {
			for (Entity e : getPassengers()) {
				if (e instanceof ServerPlayer p && p.isShiftKeyDown()) {
					p.displayClientMessage(Component.translatable("city.projecthero.metro.doors_shut"), true);
				}
			}
		}
	}

	private static int nearestDoor(double a) {
		int best = 0;
		for (int i = 1; i < DOORS.length; i++) {
			if (Math.abs(a - DOORS[i]) < Math.abs(a - DOORS[best])) {
				best = i;
			}
		}
		return best;
	}

	/** Has this player just walked over the edge of the platform into an open door? */
	private boolean atDoor(ServerPlayer p) {
		if (p.isSpectator() || p.isPassenger() || !p.isAlive() || Math.abs(p.getY() - getY()) > 1.2) {
			return false;
		}
		double s = across(p.position());
		return s < HALF_WIDTH + 0.22 && s > -HALF_WIDTH && Math.abs(along(p.position())) < HALF_LENGTH && doorAt(along(p.position()), 0.25) >= 0;
	}

	private void board(ServerPlayer p) {
		if (!Metro.pays(p, line(), at.stop())) {
			Vec3 back = spot(DOORS[nearestDoor(along(p.position()))], HALF_WIDTH + 1.1, 0);
			p.connection.teleport(back.x, back.y, back.z, p.getYRot(), p.getXRot());
			return;
		}
		if (p.startRiding(this, true)) {
			p.setAttached(MetroContent.RIDING, true);
			seat(p);
			welcome.put(p.getUUID(), tickCount + 3);
		}
	}

	/** Out onto the platform. */
	void alight(ServerPlayer p, double a) {
		exit = spot(Mth.clamp(a, -HALF_LENGTH + 1, HALF_LENGTH - 1), HALF_WIDTH + 0.5, 0);
		p.stopRiding();
		exit = null;
		p.removeAttached(MetroContent.RIDING);
		Metro.alighted(p, at);
	}

	/** Puts everybody on the platform of the stop they left last (the game is closing). */
	void emptyOut(ServerPlayer p) {
		BlockPos b = track.line.stations().get(at.stop()).platform();
		exit = Vec3.atBottomCenterOf(b);
		p.stopRiding();
		exit = null;
		p.setPos(b.getX() + 0.5, b.getY(), b.getZ() + 0.5);
		p.removeAttached(MetroContent.RIDING);
	}

	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity e) {
		return exit != null ? exit : e.position();
	}

	@Override
	protected boolean canAddPassenger(Entity e) {
		return e instanceof net.minecraft.world.entity.player.Player && getPassengers().size() < ROOM;
	}

	@Override
	protected boolean canRide(Entity vehicle) {
		return false;
	}

	/** Whatever stands on the track is thrown out of the way, and an empty minecart is broken. */
	private void clearTrack(ServerLevel level) {
		int go = speed() > 0 ? 1 : -1;
		Vec3 a = spot(go * (HALF_LENGTH - 1), -HALF_WIDTH + 0.2, -1);
		Vec3 b = spot(go * (HALF_LENGTH + 0.4 + Math.abs(speed())), HALF_WIDTH - 0.2, 2.4);
		List<Entity> hit = level.getEntities(this, new AABB(a, b), e -> !hasPassenger(e) && !e.isSpectator() && (e instanceof LivingEntity || e instanceof AbstractMinecart));
		DamageSource by = hit.isEmpty() ? null : level.damageSources().source(MetroContent.HIT_BY_TRAIN, this);
		for (Entity e : hit) {
			if (e instanceof AbstractMinecart m) {
				m.hurt(by, 40);
				continue;
			}
			if (e.hurt(by, (float) (4 + 8 * Math.abs(speed())))) {
				double v = Math.abs(speed()) * 1.1 + 0.3;
				Vec3 push = alongX() ? new Vec3(go * v, 0.35, 0) : new Vec3(0, 0.35, go * v);
				e.setDeltaMovement(push);
				e.hurtMarked = true;
			}
		}
	}

	// ---------------------------------------------------------------- plain things

	@Override
	protected AABB makeBoundingBox() {
		double l = HALF_LENGTH;
		double w = HALF_WIDTH;
		return entityData != null && alongX() ? new AABB(getX() - l, getY() - 0.9, getZ() - w, getX() + l, getY() + 2.75, getZ() + w)
				: new AABB(getX() - w, getY() - 0.9, getZ() - l, getX() + w, getY() + 2.75, getZ() + l);
	}

	@Override
	public boolean isPickable() {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean ignoreExplosion(Explosion explosion) {
		return true;
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		return false;
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double d) {
		return d < 128 * 128;
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
	}
}
