package com.projecthero.mod.ironman.entity;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import com.projecthero.mod.attachment.ModAttachments;
import com.projecthero.mod.ironman.IronManSuitUpSounds;
import com.projecthero.mod.ironman.suit.IronManSuitFx;
import com.projecthero.mod.ironman.suit.MicroRepeaterCall;
import com.projecthero.mod.ironman.suit.MicroRepeaterSchedule;
import com.projecthero.mod.ironman.suit.MicroRepeaterSchedule.Part;
import com.projecthero.mod.ironman.suit.flight.SuitFlight;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * v0.18.11 (user: "For micro repeaters sending suits should fly in pieces please"): the sender wears Micro-Repeaters, so the suit goes over to
 * the squad mate or the dog, and back to where it stood, in the same twelve parts and by the same flight ({@link SuitFlight}) as a suit that
 * is called. Only how it looks and when it is done: the four stacks stay in the suit's own entity from beginning to end, which waits unseen,
 * so whatever becomes of anybody while parts are in the air nothing can be lost or doubled.
 */
public final class LentParts implements SuitFlight.Host {
	/** Who still has parts coming off them -> the flight those are in (entities: cleared in {@code ServerStateReset}). */
	private static final Map<LivingEntity, Giving> GIVING = new ConcurrentHashMap<>();
	/** Whose timetable may go in this many ticks: by then every screen draws the suit itself. */
	private static final Map<Entity, int[]> DONE = new ConcurrentHashMap<>();
	private static final int LINGER = 6;

	private final IronManSentryEntity suit;
	private final Entity to;
	private final SuitFlight flight;
	private final MicroRepeaterCall.Turn turn = new MicroRepeaterCall.Turn();
	private MicroRepeaterCall.State state;

	private LentParts(IronManSentryEntity suit, Entity to, SuitFlight flight, MicroRepeaterCall.State state) {
		this.suit = suit;
		this.to = to;
		this.flight = flight;
		this.state = state;
	}

	/** Does what {@code owner} sends or calls back go in parts? */
	static boolean apply(ServerPlayer owner, IronManSentryEntity suit) {
		return owner != null && MicroRepeaterCall.may(owner, suit.suitId());
	}

	/** The suit sets off for {@code to}, off {@code wearer} or (null) from where it stands. Null when it is shut in there: then it goes whole. */
	static LentParts begin(IronManSentryEntity suit, Entity to, LivingEntity wearer) {
		return begin(suit, to, wearer, wearer == null ? suit.position() : wearer.position(), wearer == null ? suit.getYRot() : wearer.yBodyRot);
	}

	/** {@code feet}, {@code yaw}: where and how it stands before it comes apart. */
	static LentParts begin(IronManSentryEntity suit, Entity to, LivingEntity wearer, Vec3 feet, float yaw) {
		ServerLevel level = (ServerLevel) suit.level();
		long seed = level.random.nextLong();
		if (SuitFlight.sealedIn(to, feet, feet, suit.owner(level))) {
			return null;
		}
		SuitFlight f = SuitFlight.burst(to, feet, yaw, feet, seed, Vec3.ZERO, false);
		if (f == null) {
			return null;
		}
		f.off(wearer);
		boolean plates = MicroRepeaterSchedule.plates(suit.suitId());
		if (plates) {
			f.plates(true);
		}
		if (suit.owner(level) != null) {
			f.by(suit.owner(level)); // (theirs to break things with, whoever it goes to)
		}
		MicroRepeaterCall.State st = new MicroRepeaterCall.State(suit.suitId(), level.getGameTime(), seed,
				wearer == null ? MicroRepeaterSchedule.KIND_LENT : MicroRepeaterSchedule.KIND_WORN, Optional.empty(), feet.x, feet.y, feet.z, yaw, 0,
				MicroRepeaterSchedule.CALM, false, -1, MicroRepeaterCall.State.NONE);
		DONE.remove(to);
		to.setAttached(ModAttachments.LENT_PARTS, st);
		if (wearer != null) {
			giving(wearer, to, suit.suitId(), f);
		}
		IronManSuitUpSounds.playAt(level, feet.x, feet.y + 1, feet.z, IronManSuitUpSounds.SUIT_OPEN, SoundSource.PLAYERS, 0.9f, 1.0f);
		if (!plates) level.sendParticles(ParticleTypes.ELECTRIC_SPARK, feet.x, feet.y + 1.0, feet.z, 14, 0.3, 0.5, 0.3, 0.08);
		return new LentParts(suit, to, f, st);
	}

	/** One tick; true once the whole suit is on and has shut. */
	boolean tick() {
		ServerLevel level = (ServerLevel) suit.level();
		int age = age();
		if (!state.allOn()) {
			flight.tick(to, this);
			if (state.dock() < 0 && flight.docking()) {
				put(state.withDock(age));
				if (to instanceof ServerPlayer p) {
					IronManSuitFx.startPose(p, IronManSuitFx.POSE_RECEIVE, 200, IronManSuitFx.STYLE_PLATES, 0);
				}
			}
			flight.send(to, suit.suitId());
		}
		MicroRepeaterSchedule.Timing t = state.timing();
		for (Part p : MicroRepeaterSchedule.PARTS) {
			if (age == t.arrive(p) + t.latch(p)) {
				IronManSuitUpSounds.playAt(level, to.getX(), to.getY() + up(p), to.getZ(), IronManSuitUpSounds.LOCK, 0.7f, 0.9f + level.random.nextFloat() * 0.3f);
			}
		}
		if (state.allOn() && age == t.done(Part.FACEPLATE)) {
			IronManSuitUpSounds.playOn(to, up(Part.HELMET), 0, IronManSuitUpSounds.FACEPLATE_SHUT, 1.0f, 1.0f);
		}
		return state.allOn() && age >= t.total();
	}

	private int age() {
		return (int) (suit.level().getGameTime() - state.start());
	}

	private double up(Part p) {
		return SuitFlight.place(to, p).y;
	}

	private void put(MicroRepeaterCall.State st) {
		state = st;
		to.setAttached(ModAttachments.LENT_PARTS, st);
	}

	int count() {
		int n = 0;
		for (int v : state.landed()) {
			n += v < 0 ? 0 : 1;
		}
		return n;
	}

	boolean docking() {
		return state.dock() >= 0;
	}

	/** Nothing gets through to them, or out of where it stood. */
	boolean shutIn() {
		return flight.shutIn();
	}

	boolean stuck() {
		return flight.shutIn() || flight.waiting();
	}

	/** Where most of it is (its chest), for a suit that has to pull itself together on the way. */
	Vec3 where() {
		return state.on(Part.CHEST) ? to.position().add(0, 1, 0) : flight.pos(Part.CHEST);
	}

	/** It is on (or given up): the parts are no longer drawn. */
	void end(boolean whole) {
		if (to instanceof ServerPlayer p && state.dock() >= 0) {
			IronManSuitFx.endPose(p);
		}
		if (whole) {
			DONE.put(to, new int[] { LINGER });
		} else {
			to.removeAttached(ModAttachments.LENT_PARTS);
		}
	}

	@Override
	public Part next(java.util.function.Predicate<Part> ready) {
		return MicroRepeaterCall.nextPart(state, age(), turn, flight, ready);
	}

	@Override
	public void landed(Part p, boolean fast) {
		put(state.withLanded(p, age(), fast));
		MicroRepeaterCall.clank((ServerLevel) suit.level(), to, up(p), suit.suitId());
	}

	// ------------------------------------------------------------------ whoever it comes off

	/** {@code wearer}'s suit comes off part by part, on its way to {@code to}. */
	static void giving(LivingEntity wearer, Entity to, String suitId, SuitFlight f) {
		GIVING.put(wearer, new Giving(f));
		wearer.setAttached(ModAttachments.LENT_LEAVING, new Leaving(to.getId(), suitId, wearer.level().getGameTime()));
	}

	/** (The last part is let go a moment later on the screens, which play the flight back late.) */
	private static final class Giving {
		final SuitFlight flight;
		int left = LINGER, ticks;

		Giving(SuitFlight flight) {
			this.flight = flight;
		}
	}

	/** Synced: the parts still on somebody are those of the flight to entity {@code target}. */
	public record Leaving(int target, String suitId, long start) {
		public static final StreamCodec<FriendlyByteBuf, Leaving> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Leaving::target,
				ByteBufCodecs.STRING_UTF8, Leaving::suitId, ByteBufCodecs.VAR_LONG, Leaving::start, Leaving::new);
	}

	/** Every server tick. */
	static void tickAll() {
		GIVING.entrySet().removeIf(e -> {
			Giving g = e.getValue();
			if (e.getKey().isRemoved() || ++g.ticks > 400 || g.flight.undone() && --g.left <= 0) {
				e.getKey().removeAttached(ModAttachments.LENT_LEAVING);
				return true;
			}
			return false;
		});
		DONE.entrySet().removeIf(e -> {
			if (e.getKey().isRemoved() || --e.getValue()[0] <= 0) {
				e.getKey().removeAttached(ModAttachments.LENT_PARTS);
				return true;
			}
			return false;
		});
	}

	static void clearSessionState() {
		GIVING.clear();
		DONE.clear();
	}
}
