package com.projecthero.mod.ironman.entity;

import java.util.List;

import com.projecthero.mod.ironman.IronManEnergy;
import com.projecthero.mod.ironman.data.SuitOrders;
import com.projecthero.mod.ironman.suit.EraThree;
import com.projecthero.mod.ironman.suit.EraThreeCall;
import com.projecthero.mod.ironman.suit.HouseParty;
import com.projecthero.mod.ironman.suit.StarboundCall;
import com.projecthero.mod.ironman.suit.SuitErrands;
import com.projecthero.mod.ironman.suit.SuitHold;
import com.projecthero.mod.ironman.suit.SuitWarnings;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "Build all of it please"): the ONE thing a parked suit is doing by itself, saved with it. Every order a suit gets while it is
 * its own (go there and guard, go back to where you were, walk your rounds, fetch things, come to the House Party) is one of these, and
 * {@link IronManSentryEntity} has room for one: a new order takes the old one's place, and being called, put on, sent home or lent ends it.
 *
 * <p>With its owner gone it still finishes the way; in land nobody loads it stands still and goes on when somebody does.
 */
public final class SentryDuty {
	public enum Job {
		/** Fly to a saved place and stand guard there. */
		PLACE,
		/** Back to where it was, in the mode it was in. */
		RETURN,
		/** Round and round between saved points; whatever it finds it fights. */
		PATROL,
		/** To the chests beside a platform, and to its owner with what they want. */
		FETCH,
		/** With its owner until the party is over. */
		PARTY,
		/** The party is over: it takes one that went down there home. */
		CARRY,
		/** To somebody who is knocked down, to get them up again ({@link SentryRevive}). */
		REVIVE
	}

	static final int NO_WAY = 200, LOAD = 192, REST = 40;

	private final Job job;
	private final String name;
	Vec3 spot;
	private float yaw;
	/** RETURN: to no place in particular: it finds one right where it is once this begins. */
	private boolean here;
	private final int mode;
	private boolean there;
	int ticks;

	/** PATROL: the round, and which point is next. */
	private List<BlockPos> points = List.of();
	int at, rest, failed;
	private boolean waiting;
	/** PARTY: which party (the game time it began), and which one of them this is. */
	private long until;
	private int slot;
	/** PARTY: its shots so far (the older suits' own don't cost them anything). */
	private int shots = -1;
	private boolean marked;
	/** CARRY: whom, and how far it is with that. */
	private java.util.UUID whom;
	private int step, stepTicks;
	private static final int GO = 0, REACH = 1, RISE = 2, HAUL = 3, SET = 4, FREE = 5;
	private static final int REACH_TICKS = 16, RISE_TICKS = 16;
	/** Of its charge a second: at the party with an enemy, at the party without, and with a load. */
	public static final float FIGHT_DRAIN = 0.0013f, IDLE_DRAIN = 0.0002f, CARRY_DRAIN = 0.0008f;
	/** FETCH: how far it is with that. */
	private SentryFetch fetch;
	/** What it goes back to when it is done; null = home to a platform. */
	private SentryDuty before;

	private SentryDuty(Job job, String name, Vec3 spot, float yaw, int mode) {
		this.job = job;
		this.name = name;
		this.spot = spot;
		this.yaw = yaw;
		this.mode = mode;
	}

	public static SentryDuty place(String name, BlockPos pos, float yaw) {
		return new SentryDuty(Job.PLACE, name, Vec3.atBottomCenterOf(pos), yaw, IronManSentryEntity.REGULAR);
	}

	public static SentryDuty back(BlockPos pos, float yaw, int mode) {
		return new SentryDuty(Job.RETURN, "", Vec3.atBottomCenterOf(pos), yaw, mode);
	}

	/** v0.18.12: back to exactly {@code spot}. */
	static SentryDuty back(Vec3 spot, float yaw, int mode) {
		return new SentryDuty(Job.RETURN, "", spot, yaw, mode);
	}

	float yaw() {
		return yaw;
	}

	/** v0.18.11 (user): its job is over: on guard in {@code mode} near wherever it is by then. */
	public static SentryDuty here(int mode) {
		SentryDuty d = new SentryDuty(Job.RETURN, "", Vec3.ZERO, 0f, mode);
		d.here = true;
		return d;
	}

	/** The round {@code points}, starting with the one nearest to {@code from}. */
	public static SentryDuty patrol(String name, List<BlockPos> points, BlockPos from) {
		SentryDuty d = new SentryDuty(Job.PATROL, name, Vec3.ZERO, 0f, IronManSentryEntity.REGULAR);
		d.points = List.copyOf(points);
		for (int i = 1; i < points.size(); i++) {
			d.at = points.get(i).distSqr(from) < points.get(d.at).distSqr(from) ? i : d.at;
		}
		d.spot = Vec3.atBottomCenterOf(points.get(d.at));
		return d;
	}

	/**
	 * For what is wanted: to the Sorting Stations round the platform at {@code pad} (null: round where {@code s} stands), to the chests beside it, and
	 * to its owner; {@code s} = the suit if it stands somewhere, null = it comes off a rack.
	 */
	public static SentryDuty fetch(BlockPos pad, IronManSentryEntity s) {
		SentryDuty d = new SentryDuty(Job.FETCH, "", pad == null ? s.position() : Vec3.atBottomCenterOf(pad.above()), 0f, IronManSentryEntity.REGULAR);
		d.fetch = new SentryFetch(d, pad, pad == null ? s.blockPosition() : pad);
		d.before = s == null ? null : wasDoing(s);
		return d;
	}

	public static SentryDuty party(Vec3 owner, long until, int slot, IronManSentryEntity s) {
		SentryDuty d = new SentryDuty(Job.PARTY, "", owner, 0f, IronManSentryEntity.REGULAR);
		d.until = until;
		d.slot = slot;
		d.before = s == null ? null : wasDoing(s);
		return d;
	}

	/** To the fallen suit {@code t} and home with it; then what it was to do after the party. */
	public static SentryDuty carry(IronManSentryEntity t, SentryDuty party) {
		SentryDuty d = new SentryDuty(Job.CARRY, "", t.position(), 0f, IronManSentryEntity.REGULAR);
		d.whom = t.getUUID();
		d.until = party.until;
		d.before = party.before;
		return d;
	}

	/** To {@code p}, who is down; then what it did before. */
	static SentryDuty revive(ServerPlayer p, IronManSentryEntity s) {
		SentryDuty d = new SentryDuty(Job.REVIVE, "", p.position(), 0f, IronManSentryEntity.REGULAR);
		d.whom = p.getUUID();
		d.before = s.duty() != null && s.duty().job == Job.PARTY ? s.duty() : wasDoing(s);
		d.until = d.before.until;
		return d;
	}

	/** Is it on its way to {@code downed}, or with them? */
	boolean revives(java.util.UUID downed) {
		return job == Job.REVIVE && downed.equals(whom);
	}

	/** Its palm is on somebody's chest. */
	boolean kneels() {
		return job == Job.REVIVE && step == REACH && stepTicks >= SentryRevive.KNEEL_TICKS;
	}

	/** At the party or on its business: empty or destroyed it falls. */
	boolean heavyDuty() {
		return job == Job.PARTY || job == Job.CARRY || partyRevive();
	}

	private boolean partyRevive() {
		return job == Job.REVIVE && before != null && before.job == Job.PARTY;
	}

	/** Is it at the party {@code id}, fighting or seeing to somebody there? */
	public boolean partyOf(long id) {
		return (job == Job.PARTY || partyRevive()) && until == id;
	}

	/** The party this one is at (or was). */
	public long partyId() {
		return until;
	}

	boolean carries(java.util.UUID fallen) {
		return job == Job.CARRY && step < FREE && fallen.equals(whom);
	}

	/** It has the other one in its arms. */
	public boolean loadedUp() {
		return job == Job.CARRY && step >= RISE && step < FREE;
	}

	/** What {@code s} does afterwards: its place or its round again, or on guard wherever the job ended. */
	private static SentryDuty wasDoing(IronManSentryEntity s) {
		SentryDuty d = s.duty();
		if (d != null && (d.job == Job.PLACE || d.job == Job.PATROL)) {
			return d;
		}
		return here(s.modeBeforeFight() >= 0 ? s.modeBeforeFight() : s.mode());
	}

	public Job job() {
		return job;
	}

	/** The place's or the round's name, or "". */
	public String name() {
		return name;
	}

	public Vec3 spot() {
		return spot;
	}

	/** Which one of the party it is. */
	int slot() {
		return slot;
	}

	/** Is this how it stands from now on, so that a suit gone to charge comes back to it? */
	boolean lasting() {
		return job != Job.FETCH && job != Job.REVIVE && !heavyDuty();
	}

	/** Has it still a way to go (or its hands full)? On its rounds it is at anybody's service. */
	public boolean under() {
		return !there;
	}

	/** On its rounds, and the next point is in land nobody loads. */
	public boolean waiting() {
		return waiting;
	}

	/** What it takes, as a share of its charge, to set off on this from {@code from}. */
	public float cost(BlockPos from, ServerPlayer p) {
		double way = Math.sqrt(spot.distanceToSqr(from.getX(), from.getY(), from.getZ()));
		return job == Job.PARTY ? HouseParty.COST : EraThree.callCost(job == Job.FETCH ? way + Math.sqrt(p.distanceToSqr(spot)) : way);
	}

	/** One tick. True = this was all it does; false = its own mode runs as ever. */
	boolean tick(IronManSentryEntity s, ServerLevel level, ServerPlayer owner) {
		ticks++;
		return switch (job) {
			case PLACE, RETURN -> go(s, level, owner);
			case PATROL -> round(s, level, owner);
			case FETCH -> fetch.tick(s, level);
			case PARTY -> party(s, level, owner);
			case CARRY -> carrying(s, level, owner);
			case REVIVE -> reviving(s, level);
		};
	}

	/** On to {@code spot} through land that is kept loaded for it. 1 = there, 0 = on its way, -1 = there is no way. */
	int fly(IronManSentryEntity s, ServerLevel level) {
		BlockPos to = BlockPos.containing(spot);
		if (ticks % 40 == 1) {
			SentryLend.ticket(level, to);
		}
		EraThreeCall.escort(s);
		if (!level.isPositionEntityTicking(to) && s.distanceToSqr(spot) < LOAD * LOAD && ticks < 160) {
			s.hang(); // (the land it is going to is still coming)
			return 0;
		}
		if (s.travel(null, spot)) {
			return 1;
		}
		return !s.tripShutIn() && s.tripWaited() <= NO_WAY ? 0 : s.hop(spot, null) ? 1 : -1; // (v0.18.11: no way at all: it hops there)
	}

	private boolean go(IronManSentryEntity s, ServerLevel level, ServerPlayer owner) {
		if (here) {
			Vec3 at = mode == IronManSentryEntity.REGULAR ? SentryRest.near(level, s, s.position(), null) : null;
			if (at == null) { // in Defense it goes on with its owner; or there is nothing to stand on: the nearest ground
				s.endDuty();
				s.setMode(mode);
				if (mode == IronManSentryEntity.REGULAR) {
					s.comeToRest();
				}
				return false;
			}
			here = false;
			spot = at;
			yaw = s.getYRot();
		}
		if (there) {
			if (s.mode() != IronManSentryEntity.REGULAR || spot.distanceToSqr(s.position()) > 64 * 64) {
				s.endDuty(); // somebody gave it other orders
			}
			return false;
		}
		if (job == Job.RETURN && mode != IronManSentryEntity.REGULAR && owner != null && ticks % 20 == 1) {
			spot = s.landingSpot(level, owner); // it was with them, and they have gone on
		}
		if (job == Job.PLACE && owner != null && s.entrance(level, owner, spot)) {
			return true;
		}
		int got = fly(s, level);
		if (got > 0) {
			there = true;
			s.standAt(spot, yaw, mode);
			if (job == Job.RETURN) {
				s.endDuty();
			} else {
				say(s, ChatFormatting.AQUA, "arrived", EraThreeCall.name(s.suitId()), name);
			}
		} else if (got < 0) {
			noWay(s);
		}
		return true;
	}

	static void noWay(IronManSentryEntity s) {
		s.endDuty();
		s.comeToRest();
		say(s, ChatFormatting.RED, "no_way", EraThreeCall.name(s.suitId()));
	}

	// ------------------------------------------------------------------ its rounds

	private boolean round(IronManSentryEntity s, ServerLevel level, ServerPlayer owner) {
		if (s.mode() != IronManSentryEntity.REGULAR || points.isEmpty()) {
			s.endDuty();
			return false;
		}
		if (!there) { // to its first point, wherever that is: from there on it needs somebody to keep the land loaded
			int got = fly(s, level);
			if (got > 0) {
				there = true;
				s.standAt(spot, s.getYRot(), IronManSentryEntity.REGULAR);
				next();
			} else if (got < 0) {
				noWay(s);
			}
			return true;
		}
		if (ticks % 20 == 0 && !waiting) {
			s.drain(IronManEnergy.capacity(s.suitId()) * SentryPower.FLY_COST);
		}
		if (owner != null && s.fightHere(level, owner)) {
			waiting = false;
			rest = 0;
			return true;
		}
		if (rest > 0) {
			rest--;
			s.standStill();
			return true;
		}
		if (!s.travelling() && (!waiting || ticks % 20 == 0)) {
			waiting = !level.isPositionEntityTicking(BlockPos.containing(spot));
		}
		if (waiting) { // nobody is near that part of the round: it stands here until somebody is
			s.standStill();
			return true;
		}
		if (s.travel(null, spot)) {
			failed = 0;
			s.standAt(spot, s.getYRot(), IronManSentryEntity.REGULAR);
			next();
		} else if (s.tripShutIn() || s.tripWaited() > NO_WAY) {
			if (++failed >= points.size()) {
				noWay(s);
				return true;
			}
			s.forgetTrip();
			next();
		}
		return true;
	}

	private void next() {
		at = (at + 1) % points.size();
		spot = Vec3.atBottomCenterOf(points.get(at));
		rest = REST;
	}

	// ------------------------------------------------------------------ things to bring

	/** FETCH: waiting at a Sorting Station. */
	public boolean atSorter() {
		return fetch != null && fetch.atSorter();
	}

	/** FETCH: on its way to its owner with the things. */
	public boolean bringing() {
		return fetch != null && fetch.bringing();
	}

	/** FETCH: is it still at that station for {@code asked}? */
	public boolean awaits(com.projecthero.mod.ironman.sorter.SortingStationBlockEntity.FetchJob asked) {
		return fetch != null && fetch.awaits(asked);
	}

	/** This is over: back to what it did before, or home. */
	void done(IronManSentryEntity s, ServerLevel level, String word) {
		if (word != null) {
			say(s, "nothing".equals(word) || word.startsWith("sorter_") ? ChatFormatting.RED : ChatFormatting.AQUA, word, EraThreeCall.name(s.suitId()));
		}
		if (before != null) {
			before.there = false;
			before.ticks = before.rest = 0;
			s.giveDuty(before, 0f);
			return;
		}
		s.endDuty();
		BlockPos dock = SentrySendHome.dock(level, s.ownerId(), s.suitId(), s, s.blockPosition(), s.getUUID());
		if (dock == null || !s.flyHome(dock)) {
			s.comeToRest();
		}
	}

	// ------------------------------------------------------------------ the party

	private boolean party(IronManSentryEntity s, ServerLevel level, ServerPlayer owner) {
		if (!HouseParty.on(owner, until)) {
			done(s, level, null);
			return true;
		}
		if (!marked && s.distanceTo(owner) < 32) {
			marked = true;
			s.wornOut(); // (user) from now on a repair takes it long
		}
		s.besideOwner(level, owner, slot);
		if (shots >= 0 && s.shotCounter() > shots && !s.eraThree()) {
			s.drain(IronManEnergy.capacity(s.suitId()) * EraThree.SHOT_COST * (s.shotCounter() - shots));
		}
		shots = s.shotCounter();
		if (ticks % 20 == 0) {
			s.drain(IronManEnergy.capacity(s.suitId()) * (s.fighting() ? FIGHT_DRAIN : IDLE_DRAIN));
		}
		return true;
	}

	// ------------------------------------------------------------------ somebody who is down

	/** How far they were from the place it kneels at when that was chosen. */
	private double spotReach;

	private boolean reviving(IronManSentryEntity s, ServerLevel level) {
		stepTicks++;
		ServerPlayer p = level.getPlayerByUUID(whom) instanceof ServerPlayer x && x.isAlive() ? x : null;
		if (p == null || !com.projecthero.mod.squad.SquadKnockdown.isKnocked(p) || !SentryRevive.mine(s, p)) {
			s.kneeling(false);
			done(s, level, null); // they are up, or gone
			return true;
		}
		if (step == REACH) {
			if (!SentryRevive.reaches(s.position(), p, spotReach)) { // (they crawled off)
				s.kneeling(false);
				spotReach = 0;
				step(GO);
				return true;
			}
			s.standStill();
			if (!SentryRevive.stands(level, s, s.position())) {
				s.hang();
			}
			s.turnTo(facing(s.position(), p.position()));
			SentryRevive.hum(s, stepTicks);
			return true;
		}
		if (spotReach == 0 || ticks % 10 == 0 && !SentryRevive.reaches(spot, p, spotReach)) {
			Vec3 at = SentryRevive.spot(level, s, p);
			if (at == null) {
				return lostWay(s, level, p);
			}
			spot = at;
			spotReach = SentryRevive.reachFrom(spot, p);
		}
		int got = fly(s, level);
		if (got < 0) {
			return lostWay(s, level, p);
		}
		if (got > 0 && SentryRevive.reaches(spot, p, spotReach)) {
			s.standAt(spot, facing(spot, p.position()), IronManSentryEntity.REGULAR);
			s.kneeling(true);
			step(REACH);
		}
		return true;
	}

	/** Another one may try. */
	private boolean lostWay(IronManSentryEntity s, ServerLevel level, ServerPlayer p) {
		s.reviveAgainAt(level.getGameTime() + SentryRevive.NO_WAY);
		SentryRevive.over(p);
		done(s, level, null);
		return true;
	}

	// ------------------------------------------------------------------ a fallen one home

	private void step(int to) {
		step = to;
		stepTicks = 0;
	}

	private boolean carrying(IronManSentryEntity s, ServerLevel level, ServerPlayer owner) {
		stepTicks++;
		IronManSentryEntity t = step < RISE ? level.getEntity(whom) instanceof IronManSentryEntity x && !x.isRemoved() && x.fallen() ? x : null : s.load();
		if (t == null && step < FREE || step < RISE && !t.fall().claimedBy(s)) {
			s.reaching(false);
			done(s, level, null); // its owner has it, or something came between
			return true;
		}
		if (step >= RISE && ticks % 20 == 0) {
			s.drain(IronManEnergy.capacity(s.suitId()) * CARRY_DRAIN);
		}
		switch (step) {
			case GO -> {
				if (stepTicks % 20 == 1) {
					Vec3 at = t.fall().rests() ? t.fall().beside(level, s) : t.position().add(0, 2, 0);
					if (at == null) { // no room to stand by it: the drones' job
						t.fall().letGo();
						done(s, level, null);
						return true;
					}
					spot = at;
				}
				int got = fly(s, level);
				if (got < 0) {
					t.fall().letGo();
					noWay(s);
				} else if (got > 0 && t.fall().rests() && spot.distanceTo(t.position()) < 2) {
					s.standAt(spot, facing(spot, t.position()), IronManSentryEntity.REGULAR);
					s.reaching(true);
					step(REACH);
				}
			}
			case REACH -> {
				s.standStill();
				if (stepTicks >= REACH_TICKS) {
					s.reaching(false);
					if (!t.fall().lifted(s)) {
						t.fall().letGo();
						done(s, level, null);
						return true;
					}
					level.playSound(null, s.getX(), s.getY(), s.getZ(), net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_NETHERITE.value(), net.minecraft.sounds.SoundSource.PLAYERS, 0.9f, 0.7f);
					step(RISE);
				}
			}
			case RISE -> {
				s.standStill();
				if (stepTicks >= RISE_TICKS) {
					step(HAUL);
				}
			}
			case HAUL -> haul(s, t, level, owner);
			case SET -> {
				s.standStill();
				if (stepTicks == 1) {
					s.reaching(true);
					t.fall().place(t.homeDock());
				}
				if (stepTicks >= SentryFall.PLACE_TICKS) {
					t.rackFallen(level, false);
					s.reaching(false);
					step(FREE);
				}
			}
			default -> {
				s.standStill();
				if (stepTicks >= 8) {
					done(s, level, null);
				}
			}
		}
		return true;
	}

	private void haul(IronManSentryEntity s, IronManSentryEntity t, ServerLevel level, ServerPlayer owner) {
		if (stepTicks % 20 == 1) {
			if (t.fall().bringHome(level, owner) && t.homeDock() != null) {
				Vec3 by = level.isPositionEntityTicking(t.homeDock()) ? SentrySendHome.beside(level, s, t.homeDock()) : null;
				spot = by != null ? by : Vec3.atBottomCenterOf(t.homeDock().above());
			} else if (owner != null) {
				spot = s.landingSpot(level, owner);
			} else { // nowhere to go with it
				s.ejectPassengers();
				done(s, level, null);
				return;
			}
		}
		int got = fly(s, level);
		if (got < 0) {
			s.ejectPassengers();
			noWay(s);
		} else if (got > 0) {
			if (t.homeDock() == null) { // there is no platform for it: down beside its owner
				s.standAt(spot, s.getYRot(), IronManSentryEntity.REGULAR);
				t.fall().layDown();
				s.ejectPassengers();
				step(FREE);
			} else if (level.isPositionEntityTicking(t.homeDock())) {
				s.standAt(spot, facing(spot, Vec3.atBottomCenterOf(t.homeDock())), IronManSentryEntity.REGULAR);
				step(SET);
			}
		}
	}

	private static float facing(Vec3 from, Vec3 to) {
		return (float) (net.minecraft.util.Mth.atan2(to.z - from.z, to.x - from.x) * (180.0 / Math.PI)) - 90f;
	}

	static void say(IronManSentryEntity s, ChatFormatting colour, String key, Object... args) {
		ServerPlayer p = s.getServer() == null ? null : StarboundCall.owner(s.getServer(), s.ownerId());
		if (p != null) {
			SuitErrands.note(p, key);
			p.displayClientMessage(Component.translatable("message.projecthero.ironman.suit_duty." + key, args).withStyle(colour), true);
		}
	}

	// ------------------------------------------------------------------ saved with the suit

	public CompoundTag save() {
		CompoundTag t = new CompoundTag();
		t.putString("Job", job.name());
		t.putString("Name", name);
		t.putDouble("X", spot.x);
		t.putDouble("Y", spot.y);
		t.putDouble("Z", spot.z);
		t.putFloat("Yaw", yaw);
		t.putInt("Mode", mode);
		t.putBoolean("There", there);
		t.putBoolean("Here", here);
		if (!points.isEmpty()) {
			t.putLongArray("Points", points.stream().mapToLong(BlockPos::asLong).toArray());
			t.putInt("At", at);
		}
		if (job == Job.PARTY) {
			t.putLong("Until", until);
			t.putInt("Slot", slot);
		}
		if (job == Job.CARRY && whom != null) {
			t.putLong("Until", until);
			t.putUUID("Whom", whom);
			t.putInt("Step", step == REACH ? GO : step == RISE || step == SET ? HAUL : step);
		}
		if (job == Job.REVIVE && whom != null) {
			t.putUUID("Whom", whom);
			t.putLong("Until", until);
		}
		if (fetch != null) {
			fetch.save(t);
		}
		if (before != null) {
			t.put("Before", before.save());
		}
		return t;
	}

	/** The same order from the beginning: it flies there again. */
	public SentryDuty again() {
		there = false;
		ticks = 0;
		return this;
	}

	/** Null for one this version doesn't know. */
	public static SentryDuty load(CompoundTag t) {
		for (Job j : Job.values()) {
			if (j.name().equals(t.getString("Job"))) {
				SentryDuty d = new SentryDuty(j, t.getString("Name"), new Vec3(t.getDouble("X"), t.getDouble("Y"), t.getDouble("Z")), t.getFloat("Yaw"), t.getInt("Mode"));
				d.there = t.getBoolean("There");
				d.here = t.getBoolean("Here");
				d.points = java.util.Arrays.stream(t.getLongArray("Points")).limit(SuitOrders.MAX_POINTS).mapToObj(BlockPos::of).toList();
				d.at = d.points.isEmpty() ? 0 : Math.floorMod(t.getInt("At"), d.points.size());
				d.until = t.getLong("Until");
				d.slot = t.getInt("Slot");
				d.fetch = j == Job.FETCH ? SentryFetch.load(d, t) : null;
				if (j == Job.CARRY) {
					if (!t.hasUUID("Whom")) {
						return null;
					}
					d.whom = t.getUUID("Whom");
					d.step = net.minecraft.util.Mth.clamp(t.getInt("Step"), GO, FREE);
				}
				if (j == Job.REVIVE) {
					if (!t.hasUUID("Whom")) {
						return null;
					}
					d.whom = t.getUUID("Whom");
				}
				d.before = t.contains("Before") ? load(t.getCompound("Before")) : null;
				return d;
			}
		}
		return null;
	}
}
