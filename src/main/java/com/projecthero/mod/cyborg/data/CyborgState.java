package com.projecthero.mod.cyborg.data;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * v0.16.5: the whole Cyborg power for one player in one attachment ({@code projecthero:cyborg_state}): persistent,
 * {@code copyOnDeath} and synced to every client (others see the plates, the cannon beam, the Defense Matrix and the
 * poses; the owner's HUD needs the Power Core, the cooldowns and the Scan). Only {@code Cyborg} and its move classes
 * change it, always through a {@link #copy()}.
 */
public final class CyborgState {
	public static final int ANIM_NONE = 0;
	/** The Mother Box fusing with him (the 10 s conversion). */
	public static final int ANIM_CONVERT = 1;
	public static final int ANIM_PLATES_ON = 2;
	public static final int ANIM_PLATES_OFF = 3;
	public static final int ANIM_CANNON = 4;
	public static final int ANIM_BURST = 5;
	public static final int ANIM_PUNCH = 6;
	public static final int ANIM_GRAPPLE = 7;
	public static final int ANIM_DASH = 8;
	public static final int ANIM_OVERRIDE = 9;
	public static final int ANIM_SCAN = 10;
	public static final int ANIM_BOOM_TUBE = 11;
	public static final int ANIM_WAYPOINT = 12;
	public static final int ANIM_REPAIR = 13;
	/** v0.16.5 balance pass: Shift+G Arm Saw, Z Missile Barrage, V Circuit Link. */
	public static final int ANIM_SAW = 14;
	public static final int ANIM_MISSILES = 15;
	public static final int ANIM_LINK = 16;
	/** v0.17.7 revamp: Shift+G Piston Slam, Z Arm Laser, Shift+C Full Arsenal (its end nova), the crude Mother Box rebuild. */
	public static final int ANIM_SLAM = 17;
	public static final int ANIM_LASER = 18;
	public static final int ANIM_ARSENAL = 19;
	public static final int ANIM_NOVA = 20;
	/** The crude Mother Box building the body back onto him: legs, arms, chest, head (CyborgOrigin). */
	public static final int ANIM_REBUILD = 21;
	/** A tool picked on the wheel / the tool used (V): the forearm re-forms into it. */
	public static final int ANIM_TOOL = 22;

	public boolean hasPower;
	/** Combat form: the plates show and the kit works (H). Civilian: a hologram hides them. */
	public boolean combat;
	/** Game time the last form change started (the client plays the plates spreading / folding away from it). */
	public long formChangeAt;
	/** 0..{@code CyborgConfig.CORE_MAX}. */
	public float core;
	public int animId;
	public long animStart;
	/** {@code abilityId} -> absolute game time it is ready again. */
	public final Map<String, Long> abilityReadyAt;
	/** The Sonic Cannon is charging since this game time (0 = not charging). */
	public long chargeStart;
	/** Jet Flight (double-tap jump / Shift+X): flying on the boot thrusters and the jetpack. */
	public boolean hovering;
	/** The Defense Matrix stands until this game time. */
	public long shieldUntil;
	/** Damage the Defense Matrix can still take. */
	public float shieldHp;
	/** The saved Boom Tube waypoint: x, y, z (empty = none). */
	public List<Double> waypoint;
	/** ... and its dimension. */
	public String waypointDim;
	/** The short-lived visuals (the cannon beam, the grapple cable). */
	public Fx fx;
	/** The Scan's HUD readout runs until this game time. */
	public long scanUntil;
	/** v0.17.7 revamp: the arm tools, the Arm Laser and Full Arsenal. */
	public Kit kit;

	/**
	 * v0.17.7 revamp: the tool wheel (Shift + hold V) and the newer moves, nested so the codec stays inside the 16-field limit.
	 * Tools: {@code CyborgTools}.
	 */
	public static final class Kit {
		/** The equipped arm tool ({@code CyborgTools} index). */
		public int tool;
		/** A hand tool (drill, saw, torch, medical arm) is out on the forearm. */
		public boolean toolOut;
		/** Game time the forearm last re-formed (a tool picked, put out or away, or used). */
		public long toolChange;
		/** The Arm Laser (held Z) burns until this game time, and where it ends (x, y, z). */
		public long laserUntil;
		public List<Double> laserEnd;
		/** Full Arsenal runs from {@link #arsenalStart} until this game time (then the nova). */
		public long arsenalStart;
		public long arsenalUntil;
		/** v0.17.7 (user): the Flight Boost (double-tap Left Ctrl while sprint-flying) is on; it ends with the sprint flight. */
		public boolean boost;

		public Kit() {
			this(0, false, 0L, 0L, List.of(), 0L, 0L, false);
		}

		public Kit(int tool, boolean toolOut, long toolChange, long laserUntil, List<Double> laserEnd, long arsenalStart, long arsenalUntil) {
			this(tool, toolOut, toolChange, laserUntil, laserEnd, arsenalStart, arsenalUntil, false);
		}

		public Kit(int tool, boolean toolOut, long toolChange, long laserUntil, List<Double> laserEnd, long arsenalStart, long arsenalUntil,
				boolean boost) {
			this.boost = boost;
			this.tool = tool;
			this.toolOut = toolOut;
			this.toolChange = toolChange;
			this.laserUntil = laserUntil;
			this.laserEnd = List.copyOf(laserEnd);
			this.arsenalStart = arsenalStart;
			this.arsenalUntil = arsenalUntil;
		}

		public Kit copy() {
			return new Kit(tool, toolOut, toolChange, laserUntil, laserEnd, arsenalStart, arsenalUntil, boost);
		}

		public static final Codec<Kit> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.INT.optionalFieldOf("tool", 0).forGetter(k -> k.tool),
				Codec.BOOL.optionalFieldOf("tool_out", false).forGetter(k -> k.toolOut),
				Codec.LONG.optionalFieldOf("tool_change", 0L).forGetter(k -> k.toolChange),
				Codec.LONG.optionalFieldOf("laser_until", 0L).forGetter(k -> k.laserUntil),
				Codec.DOUBLE.listOf().optionalFieldOf("laser_end", List.of()).forGetter(k -> k.laserEnd),
				Codec.LONG.optionalFieldOf("arsenal_start", 0L).forGetter(k -> k.arsenalStart),
				Codec.LONG.optionalFieldOf("arsenal_until", 0L).forGetter(k -> k.arsenalUntil),
				Codec.BOOL.optionalFieldOf("boost", false).forGetter(k -> k.boost)
		).apply(i, Kit::new));
	}

	/** v0.16.5: the short-lived, purely visual state, nested so the codec stays inside the 16-field limit. */
	public static final class Fx {
		/** The cannon beam shows until this game time, and where it ended (x, y, z). */
		public long beamUntil;
		public List<Double> beamEnd;
		/** The Grapple Claw cable shows until this game time; its claw sits at {@link #cableEnd} or on {@link #cableTarget}. */
		public long cableUntil;
		public List<Double> cableEnd;
		/** The creature the claw caught (-1 = a block). */
		public int cableTarget;
		/** Game time the jetpack last started building onto his back (take-off) or folding away (landing). */
		public long jetChange;
		/** The X Jet Dash runs on the jetpack until this game time. */
		public long jetDashUntil;
		/** The Arm Saw is out until this game time. */
		public long sawUntil;

		public Fx() {
			this(0L, List.of(), 0L, List.of(), -1, 0L, 0L, 0L);
		}

		public Fx(long beamUntil, List<Double> beamEnd, long cableUntil, List<Double> cableEnd, int cableTarget, long jetChange, long jetDashUntil,
				long sawUntil) {
			this.beamUntil = beamUntil;
			this.beamEnd = List.copyOf(beamEnd);
			this.cableUntil = cableUntil;
			this.cableEnd = List.copyOf(cableEnd);
			this.cableTarget = cableTarget;
			this.jetChange = jetChange;
			this.jetDashUntil = jetDashUntil;
			this.sawUntil = sawUntil;
		}

		public Fx copy() {
			return new Fx(beamUntil, beamEnd, cableUntil, cableEnd, cableTarget, jetChange, jetDashUntil, sawUntil);
		}

		public static final Codec<Fx> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.LONG.optionalFieldOf("beam_until", 0L).forGetter(f -> f.beamUntil),
				Codec.DOUBLE.listOf().optionalFieldOf("beam_end", List.of()).forGetter(f -> f.beamEnd),
				Codec.LONG.optionalFieldOf("cable_until", 0L).forGetter(f -> f.cableUntil),
				Codec.DOUBLE.listOf().optionalFieldOf("cable_end", List.of()).forGetter(f -> f.cableEnd),
				Codec.INT.optionalFieldOf("cable_target", -1).forGetter(f -> f.cableTarget),
				Codec.LONG.optionalFieldOf("jet_change", 0L).forGetter(f -> f.jetChange),
				Codec.LONG.optionalFieldOf("jet_dash_until", 0L).forGetter(f -> f.jetDashUntil),
				Codec.LONG.optionalFieldOf("saw_until", 0L).forGetter(f -> f.sawUntil)
		).apply(i, Fx::new));
	}

	public CyborgState() {
		this(false, false, 0L, 0f, 0, 0L, new HashMap<>(), 0L, false, 0L, 0f, List.of(), "", new Fx(), 0L, new Kit());
	}

	public CyborgState(boolean hasPower, boolean combat, long formChangeAt, float core, int animId, long animStart,
			Map<String, Long> abilityReadyAt, long chargeStart, boolean hovering, long shieldUntil, float shieldHp, List<Double> waypoint,
			String waypointDim, Fx fx, long scanUntil, Kit kit) {
		this.hasPower = hasPower;
		this.combat = combat;
		this.formChangeAt = formChangeAt;
		this.core = core;
		this.animId = animId;
		this.animStart = animStart;
		this.abilityReadyAt = new HashMap<>(abilityReadyAt);
		this.chargeStart = chargeStart;
		this.hovering = hovering;
		this.shieldUntil = shieldUntil;
		this.shieldHp = shieldHp;
		this.waypoint = List.copyOf(waypoint);
		this.waypointDim = waypointDim;
		this.fx = fx.copy();
		this.scanUntil = scanUntil;
		this.kit = kit.copy();
	}

	public CyborgState copy() {
		return new CyborgState(hasPower, combat, formChangeAt, core, animId, animStart, abilityReadyAt, chargeStart, hovering, shieldUntil,
				shieldHp, waypoint, waypointDim, fx, scanUntil, kit);
	}

	public static final Codec<CyborgState> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.BOOL.optionalFieldOf("has_power", false).forGetter(s -> s.hasPower),
			Codec.BOOL.optionalFieldOf("combat", false).forGetter(s -> s.combat),
			Codec.LONG.optionalFieldOf("form_change_at", 0L).forGetter(s -> s.formChangeAt),
			Codec.FLOAT.optionalFieldOf("core", 0f).forGetter(s -> s.core),
			Codec.INT.optionalFieldOf("anim_id", 0).forGetter(s -> s.animId),
			Codec.LONG.optionalFieldOf("anim_start", 0L).forGetter(s -> s.animStart),
			Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("ability_ready_at", Map.of())
					.forGetter(s -> new HashMap<>(s.abilityReadyAt)),
			Codec.LONG.optionalFieldOf("charge_start", 0L).forGetter(s -> s.chargeStart),
			Codec.BOOL.optionalFieldOf("hovering", false).forGetter(s -> s.hovering),
			Codec.LONG.optionalFieldOf("shield_until", 0L).forGetter(s -> s.shieldUntil),
			Codec.FLOAT.optionalFieldOf("shield_hp", 0f).forGetter(s -> s.shieldHp),
			Codec.DOUBLE.listOf().optionalFieldOf("waypoint", List.of()).forGetter(s -> s.waypoint),
			Codec.STRING.optionalFieldOf("waypoint_dim", "").forGetter(s -> s.waypointDim),
			Fx.CODEC.optionalFieldOf("fx", new Fx()).forGetter(s -> s.fx),
			Codec.LONG.optionalFieldOf("scan_until", 0L).forGetter(s -> s.scanUntil),
			Kit.CODEC.optionalFieldOf("kit", new Kit()).forGetter(s -> s.kit)
	).apply(i, CyborgState::new));
}
