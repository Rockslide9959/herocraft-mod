package com.projecthero.mod.ironman;

import com.projecthero.mod.ProjectHeroMod;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * v0.18.11 (user: "can you add the sound effects from the suitups from the video to the suitups in game please"): the suit-up
 * sounds, cut from the user's film reel ("All Iron Man Suit Up Scenes (2008-2019)") by {@code scratchpad/v01811/suitup_sounds.js},
 * which holds the time of every cut. {@link #REACTOR_HUM} is the only recreated one (the film's hum always has music over it).
 * docs/IRONMAN_SUITUP_SOUNDS.md says which scene each comes from and where it plays.
 *
 * <p>Play them with {@link #play} / {@link #playAt} on the tick the piece moves, once; {@link #cut} when a suit-up is cut short.
 */
public final class IronManSuitUpSounds {
	/** A robot arm or a suit's motor turning: 0.3-0.7 s, five of them. */
	public static final SoundEvent ARM_SERVO = register("arm_servo");
	/** One bolt: 0.1 s, five of them. */
	public static final SoundEvent BOLT = register("bolt");
	/** A row of bolts or small plates ticking shut: 0.7 s and 0.3 s. */
	public static final SoundEvent RATCHET = register("ratchet");
	/** A plate snapping onto the body: 0.13 s, six of them. */
	public static final SoundEvent LOCK = register("lock");
	/** A plate let go: 0.1-0.2 s, five of them. */
	public static final SoundEvent UNLOCK = register("unlock");
	/** A big piece dropping home, with weight under it: three of them. */
	public static final SoundEvent LOCK_HEAVY = register("lock_heavy");
	/** Plates sliding over each other, half hiss: 0.2 s, four of them. */
	public static final SoundEvent SLIDE = register("slide");
	/** The helmet folding shut; its last clunk is 0.5 s in. */
	public static final SoundEvent HELMET_CLOSE = register("helmet_close");
	public static final SoundEvent FACEPLATE_SHUT = register("faceplate_shut");
	public static final SoundEvent FACEPLATE_OPEN = register("faceplate_open");
	/** The rising tone of a reactor lighting: 0.7-0.9 s. */
	public static final SoundEvent REACTOR_ON = register("reactor_on");
	/** Recreated, not from the film: the low hum that goes under {@link #REACTOR_ON}. */
	public static final SoundEvent REACTOR_HUM = register("reactor_hum");
	/** A flying piece's jet: 0.4-0.9 s. */
	public static final SoundEvent THRUSTER = register("thruster");
	/** A flying piece hitting the body: four of them. */
	public static final SoundEvent PIECE_HIT = register("piece_hit");
	public static final SoundEvent FLOOR_OPEN = register("floor_open");
	public static final SoundEvent FLOOR_SHUT = register("floor_shut");
	/** The Mark V's suitcase springing up over the shoulders. */
	public static final SoundEvent CASE_OPEN = register("case_open");
	/** The Mark V's small plates fanning out along a limb: three of them. */
	public static final SoundEvent CASE_PLATES = register("case_plates");
	/** A standing suit opening, all of it: 1.5 s. */
	public static final SoundEvent SUIT_OPEN = register("suit_open");
	/** A standing suit folding shut: 0.8 s and 1.0 s. */
	public static final SoundEvent SUIT_CLOSE = register("suit_close");

	// the Hulkbuster's own, heavier and heard further away
	/** Big motors: 1 s, two of them. */
	public static final SoundEvent HB_SERVO = register("hb_servo");
	/** A whole arm: it flies in, seats 0.4 s in, and three bolts drive home by 0.8 s. */
	public static final SoundEvent HB_ARM_IN = register("hb_arm_in");
	/** Three bolts: 0.4 s. */
	public static final SoundEvent HB_RATCHET = register("hb_ratchet");
	/** A plate seating: 0.3 s, four of them. */
	public static final SoundEvent HB_LOCK = register("hb_lock");
	/** The heaviest hit, for the body coming down: two of them. */
	public static final SoundEvent HB_SLAM = register("hb_slam");
	public static final SoundEvent HB_STEP = register("hb_step");
	/** A part flying in: 1.0 s and 0.5 s. */
	public static final SoundEvent HB_FLY = register("hb_fly");
	/** The helmet: 0.85 s, its last clunk 0.7 s in. */
	public static final SoundEvent HB_HELMET = register("hb_helmet");
	/** The rising whine as it powers up: 0.8 s. */
	public static final SoundEvent HB_CHARGE = register("hb_charge");

	// the Mk XII's nanotech (the reel's own nanotech scenes); clients play them from the clip's clock, on the wearer
	public static final SoundEvent NANO_TAP = register("nano_tap");
	public static final SoundEvent NANO_WAKE = register("nano_wake");
	public static final SoundEvent NANO_SPREAD_A = register("nano_spread_a");
	public static final SoundEvent NANO_SPREAD_B = register("nano_spread_b");
	public static final SoundEvent NANO_CRAWL_A = register("nano_crawl_a");
	public static final SoundEvent NANO_CRAWL_B = register("nano_crawl_b");
	public static final SoundEvent NANO_CRAWL_C = register("nano_crawl_c");
	public static final SoundEvent NANO_PLATE = register("nano_plate");
	public static final SoundEvent NANO_FORM = register("nano_form");
	public static final SoundEvent NANO_HELMET = register("nano_helmet");
	public static final SoundEvent NANO_OFF_A = register("nano_off_a");
	public static final SoundEvent NANO_OFF_B = register("nano_off_b");
	public static final SoundEvent NANO_WAKE_REV = register("nano_wake_rev");
	public static final SoundEvent NANO_SPREAD_REV = register("nano_spread_rev");
	public static final SoundEvent REACTOR_OFF = register("reactor_off");

	/** The ones long enough to run on after a suit-up is cut short. */
	private static final SoundEvent[] LONG = { ARM_SERVO, RATCHET, HELMET_CLOSE, FACEPLATE_OPEN, REACTOR_ON, REACTOR_HUM, THRUSTER, FLOOR_OPEN, CASE_OPEN,
			CASE_PLATES, SUIT_OPEN, SUIT_CLOSE, HB_SERVO, HB_ARM_IN, HB_RATCHET, HB_FLY, HB_HELMET, HB_CHARGE };
	/** Several people suiting up side by side: at most this many of one sound start together within {@link #CROWD} blocks. */
	private static final int SAME = 3;
	private static final double CROWD = 24.0;

	/** What has started this tick (no world is held: only its key). */
	private record Started(ResourceKey<Level> dimension, SoundEvent event, Vec3 at) {
	}

	private static final List<Started> STARTED = new ArrayList<>();
	private static long startedAt = -1;

	/** Who has just had their faceplate clunk shut, and on which server tick: the "suit online" beat after it doesn't play it twice. */
	private static final Map<UUID, Integer> SHUT = new HashMap<>();
	private static final int SHUT_MEMORY = 120;

	private IronManSuitUpSounds() {
	}

	public static void clearSessionState() {
		STARTED.clear();
		SHUT.clear();
		startedAt = -1;
	}

	/** The faceplate lands shut; silent if this suit-up already played it. */
	public static void faceplateShut(ServerPlayer player, float volume) {
		int now = player.server.getTickCount();
		Integer last = SHUT.put(player.getUUID(), now);
		if (last == null || now - last > SHUT_MEMORY) {
			playOn(player, 1.6, 0, FACEPLATE_SHUT, volume, 1.0f);
		}
	}

	/** Puts a suit piece on without vanilla's own "equip" clink: the suit-up plays the film's sound for it. */
	public static void wear(ServerPlayer player, EquipmentSlot slot, ItemStack piece) {
		boolean silent = player.isSilent();
		player.setSilent(true);
		try {
			player.setItemSlot(slot, piece);
		} finally {
			player.setSilent(silent);
		}
	}

	/** At an entity, heard by everyone nearby. */
	public static void play(Entity at, SoundEvent event, float volume, float pitch) {
		if (!SuitCloak.whisperInner(at, event, volume, pitch)) { // v0.18.11: a cloaked helmet opens unheard
			playAt(at.level(), at.getX(), at.getY() + at.getBbHeight() * 0.6, at.getZ(), event, volume, pitch);
		}
	}

	/** On a body: {@code up} blocks over the feet and {@code right} blocks to the right, so a piece is heard where it goes on. */
	public static void playOn(Entity body, double up, double right, SoundEvent event, float volume, float pitch) {
		double yaw = Math.toRadians(body.getYRot());
		playAt(body.level(), body.getX() - Math.cos(yaw) * right, body.getY() + up, body.getZ() - Math.sin(yaw) * right, event, volume, pitch);
	}

	public static void playAt(Level level, double x, double y, double z, SoundEvent event, float volume, float pitch) {
		playAt(level, x, y, z, event, SoundSource.PLAYERS, volume, pitch);
	}

	/** {@code pitch} is brought most of the way back to 1: a recording played much faster or slower stops sounding like the film. */
	public static void playAt(Level level, double x, double y, double z, SoundEvent event, SoundSource source, float volume, float pitch) {
		if (!(level instanceof ServerLevel server) || crowded(server, new Vec3(x, y, z), event)) {
			return;
		}
		server.playSound(null, x, y, z, event, source, volume, 1f + (pitch - 1f) * 0.4f);
	}

	private static boolean crowded(ServerLevel level, Vec3 at, SoundEvent event) {
		long now = level.getServer().getTickCount();
		if (now != startedAt) {
			STARTED.clear();
			startedAt = now;
		}
		int same = 0;
		for (Started s : STARTED) {
			if (s.event == event && s.dimension == level.dimension() && s.at.distanceToSqr(at) < CROWD * CROWD) {
				same++;
			}
		}
		if (same >= SAME) {
			return true;
		}
		STARTED.add(new Started(level.dimension(), event, at));
		return false;
	}

	/** The reactor lighting: the film's rising tone with the hum under it. */
	public static void reactor(Entity at, float volume, float pitch) {
		playOn(at, at.getBbHeight() * 0.65, 0, REACTOR_ON, volume, pitch);
		playOn(at, at.getBbHeight() * 0.65, 0, REACTOR_HUM, volume * 0.45f, pitch);
	}

	/** A suit-up was cut short: whatever is still running stops for everyone who could hear it. */
	public static void cut(Entity at) {
		if (!(at.level() instanceof ServerLevel level)) {
			return;
		}
		for (ServerPlayer p : level.players()) {
			if (p.distanceToSqr(at) < 40 * 40) {
				for (SoundEvent e : LONG) {
					p.connection.send(new ClientboundStopSoundPacket(e.getLocation(), null));
				}
			}
		}
	}

	public static void initialize() {
		// referencing the class registers every event
	}

	private static SoundEvent register(String name) {
		ResourceLocation id = ResourceLocation.fromNamespaceAndPath(ProjectHeroMod.MOD_ID, "ironman_suitup_" + name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}
}
