const ed = require('./ed.js'); const W = 'src/main/java/com/projecthero/mod/wolverine/';
ed(W + 'data/WolverineState.java', [
['	public float skinRecovery;\n	/** {@code abilityId}', `	public float skinRecovery;
	/** v0.18.2: everything the revamp added (claw tier, surge chain, open wound, Focus, the Adamantium Chamber run). */
	public Revamp revamp = Revamp.DEFAULT;
	/** {@code abilityId}`],
['		return new WolverineState(hasPower, clawsOut, clawsChangedAt, rageUntil, emergencyReadyAt,\n', '		WolverineState c = new WolverineState(hasPower, clawsOut, clawsChangedAt, rageUntil, emergencyReadyAt,\n'],
['healPool, lastHurtAt, legFleshStartedAt, skinRecovery);\n	}\n\n	public static final Codec<W', `healPool, lastHurtAt, legFleshStartedAt, skinRecovery);
		c.revamp = revamp;
		return c;
	}

	/** Adamantium claws (false = the bone tier). */
	public boolean adamantium() {
		return revamp.adamantium();
	}

	public static final Codec<W`],
['s.legFleshStartedAt, s.skinRecovery))\n', 's.legFleshStartedAt, s.skinRecovery)),\n			Revamp.CODEC.optionalFieldOf("revamp", Revamp.DEFAULT).forGetter(s -> s.revamp)\n'],
['abilityReadyAt, extra) -> new WolverineState(hasPower,', 'abilityReadyAt, extra, revamp) -> {\n		WolverineState state = new WolverineState(hasPower,'],
['			extra.skinRecovery())));\n', `			extra.skinRecovery());
		state.revamp = revamp;
		return state;
	}));

	/**
	 * v0.18.2. {@code adamantium}: the claw tier; <b>a save from before the revamp has no such field and loads as adamantium</b>, so every
	 * existing Wolverine keeps his metal. {@code surgeChain}: Death Surges since his skin was last whole (each one costs more).
	 * {@code woundTicks}: healing time left on an open wound (0 = none), {@code woundSpot}: which wound is drawn. {@code focusing}: holding N.
	 * {@code chamber}: the Adamantium Chamber run he is in (kept through a logout, so leaving is no way out), {@code metalAt}: game time the
	 * adamantium set (the metal sheen fades off him from then).
	 */
	public record Revamp(boolean adamantium, int surgeChain, int woundTicks, int woundSpot, boolean focusing, ChamberRun chamber, long metalAt) {
		public static final Revamp DEFAULT = new Revamp(true, 0, 0, 0, false, ChamberRun.NONE, 0L);
		public static final Codec<Revamp> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.BOOL.optionalFieldOf("adamantium", true).forGetter(Revamp::adamantium),
				Codec.INT.optionalFieldOf("surge_chain", 0).forGetter(Revamp::surgeChain),
				Codec.INT.optionalFieldOf("wound_ticks", 0).forGetter(Revamp::woundTicks),
				Codec.INT.optionalFieldOf("wound_spot", 0).forGetter(Revamp::woundSpot),
				Codec.BOOL.optionalFieldOf("focusing", false).forGetter(Revamp::focusing),
				ChamberRun.CODEC.optionalFieldOf("chamber", ChamberRun.NONE).forGetter(Revamp::chamber),
				Codec.LONG.optionalFieldOf("metal_at", 0L).forGetter(Revamp::metalAt)
		).apply(i, Revamp::new));

		public Revamp tier(boolean metal) {
			return new Revamp(metal, surgeChain, woundTicks, woundSpot, focusing, chamber, metalAt);
		}

		public Revamp chain(int n) {
			return new Revamp(adamantium, n, woundTicks, woundSpot, focusing, chamber, metalAt);
		}

		public Revamp wound(int ticks, int spot) {
			return new Revamp(adamantium, surgeChain, ticks, spot, focusing, chamber, metalAt);
		}

		public Revamp focus(boolean on) {
			return new Revamp(adamantium, surgeChain, woundTicks, woundSpot, on, chamber, metalAt);
		}

		public Revamp run(ChamberRun run) {
			return new Revamp(adamantium, surgeChain, woundTicks, woundSpot, focusing, run, metalAt);
		}

		public Revamp metal(long at) {
			return new Revamp(adamantium, surgeChain, woundTicks, woundSpot, focusing, chamber, at);
		}
	}

	/** A run in the Adamantium Chamber: where (its master block), the beat seed, how far along ({@code ms}) and the Healing Factor left. */
	public record ChamberRun(boolean active, String dimension, long pos, long seed, int ms, float pool) {
		public static final ChamberRun NONE = new ChamberRun(false, "", 0L, 0L, 0, 0.0f);
		public static final Codec<ChamberRun> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.BOOL.optionalFieldOf("active", false).forGetter(ChamberRun::active),
				Codec.STRING.optionalFieldOf("dimension", "").forGetter(ChamberRun::dimension),
				Codec.LONG.optionalFieldOf("pos", 0L).forGetter(ChamberRun::pos),
				Codec.LONG.optionalFieldOf("seed", 0L).forGetter(ChamberRun::seed),
				Codec.INT.optionalFieldOf("ms", 0).forGetter(ChamberRun::ms),
				Codec.FLOAT.optionalFieldOf("pool", 0.0f).forGetter(ChamberRun::pool)
		).apply(i, ChamberRun::new));

		public ChamberRun at(int newMs, float newPool) {
			return new ChamberRun(active, dimension, pos, seed, newMs, newPool);
		}
	}
`],
]);
ed(W + 'WolverineConfig.java', [
[' (v0.12.41: 250); at 0 it stops healing', ' (v0.12.41: 250); at 0 it stops healing'],
['REGEN_PER_SECOND = 5.0f;\n', `REGEN_PER_SECOND = 4.0f; // v0.18.2: 5 -> 4 (a bit over a minute from empty)
	/** v0.18.2: with less than this share of the pool left he heals at {@link #LOW_POOL_HEAL_FACTOR} speed. */
	public static final float LOW_POOL_FRACTION = 0.25f;
	public static final float LOW_POOL_HEAL_FACTOR = 0.5f;

	// ---- open wounds (v0.18.2) ----
	/** One hit of this share of his max health or more tears a wound open... */
	public static final float WOUND_FRACTION = 0.25f;
	/** ...which takes this much healing time to close (it waits while the pool is empty)... */
	public static final int WOUND_TICKS = 5 * S;
	/** ...and until then every HP he heals costs this many times as much. */
	public static final float WOUND_COST_FACTOR = 2.0f;

	// ---- Focus (hold N, v0.18.2) ----
	/** Healing, wounds and skin all mend this many times faster... */
	public static final int FOCUS_SPEED = 3;
	/** ...at this many times the Healing Factor per point. */
	public static final float FOCUS_COST_FACTOR = 2.0f;
	/** Moving further than this from where it started ends it. */
	public static final double FOCUS_MOVE_LIMIT = 0.2;
`],
['SURVIVE_MAX_ABSORB = 100.0f;', 'SURVIVE_MAX_ABSORB = 100.0f; // v0.18.2: the pool must cover the whole price, or it is an ordinary lethal hit'],
[`	 * v0.15.18: no cooldown / one-use limit any more -- every lethal hit fires a Death Surge, but each one costs this much
	 * Healing Factor. With less than this in the pool the surge does not fire and he dies normally.
	 */
	public static final float SURGE_HEAL_POOL_COST = 30.0f;`, `	 * v0.15.18: no cooldown / one-use limit any more -- every lethal hit fires a Death Surge, but each one costs Healing Factor.
	 * v0.18.2: 80 for the first and {@link #SURGE_COST_STEP} more for each one before his skin is whole again (80, 120, 160...).
	 * With less than that in the pool the surge does not fire and he dies normally.
	 */
	public static final float SURGE_HEAL_POOL_COST = 80.0f;
	public static final float SURGE_COST_STEP = 40.0f;
	/** v0.18.2: growing skin back drains this much Healing Factor a second (40 for the whole body); an empty pool only pauses it. */
	public static final float SKIN_POOL_PER_SECOND = 2.0f;`],
['	public static final float DAMAGE_REDUCTION = 0.35f;\n', `	public static final float DAMAGE_REDUCTION = 0.35f;
	/** v0.18.2: the bone tier -- lighter skeleton, softer claws. */
	public static final float BONE_DAMAGE_REDUCTION = 0.20f;
	/** v0.18.2: every claw move and claw punch of the bone tier deals this share of the adamantium numbers. */
	public static final float BONE_DAMAGE_FACTOR = 0.80f;
	/** v0.18.2: adamantium claws ignore this share of the target's armour. */
	public static final float ARMOUR_IGNORED = 0.30f;
`],
['	public static final double CLAW_MELEE_BONUS = 8.0;\n', `	public static final double CLAW_MELEE_BONUS = 8.0;
	/** v0.18.2: bone claws -- 1 + 3 + 5.6 = 9.6, 80% of the adamantium 12. */
	public static final double BONE_CLAW_MELEE_BONUS = 5.6;
`],
[/	\/\/ ---- Ability 1: Claw Slash[\s\S]*?(?=	\/\/ ---- Ability 3)/, `	// ---- Scent Track (Shift+N, v0.18.2) ----
	public static final int TRACK_TICKS = 30 * S;
	/** The trail is lost once the target is further away than this. */
	public static final double TRACK_MAX_BLOCKS = 100.0;
	/** How far he can pick a target by looking at it. */
	public static final double TRACK_AIM_BLOCKS = 48.0;
	/** A player's trail runs this far behind them: it shows where they went, never where they are. */
	public static final int TRACK_PLAYER_LAG_TICKS = 3 * S;
	public static final int TRACK_COOLDOWN = 2 * S;

	/** Wolverine's forward box strikes (the dash, Claw Rush, Barrage) are this wide (blocks). */
	public static final double STRIKE_WIDTH = 3.0;

	// ---- Ability 1: Claw Rush (R, v0.18.2) -- three slashes walking forward ----
	public static final float[] RUSH_DAMAGE = {8.0f, 8.0f, 12.0f};
	/** Ticks after the press each slash bites (the visible contact of the clip in {@code WolverineClawPose}). */
	public static final int[] RUSH_HITS = {4, 10, 17};
	public static final double RUSH_RANGE = 3.5;
	/** Forward push (blocks a tick) given {@link #RUSH_PUSH_LEAD} ticks before each slash lands. */
	public static final double RUSH_PUSH = 0.6;
	public static final int RUSH_PUSH_LEAD = 3;
	public static final int RUSH_COOLDOWN = 2 * S;

	// ---- Ability 2: Impale (G, v0.18.2) -- stab, lift, throw ----
	/** 22 in all: the stab, then the claws tearing out on the throw. */
	public static final float IMPALE_STAB_DAMAGE = 14.0f;
	public static final float IMPALE_THROW_DAMAGE = 8.0f;
	public static final double IMPALE_RANGE = 3.5;
	public static final int IMPALE_STAB_TICK = 4;
	public static final int IMPALE_THROW_TICK = 22;
	public static final double IMPALE_THROW_SPEED = 1.25;
	public static final double IMPALE_THROW_UP = 0.45;
	/** Wider or taller than this is too big to lift (bosses are never lifted). */
	public static final double IMPALE_MAX_WIDTH = 1.6;
	public static final double IMPALE_MAX_HEIGHT = 3.0;
	public static final int IMPALE_COOLDOWN = 7 * S;
	public static final int IMPALE_MISS_COOLDOWN = 2 * S;

	// ---- Ability 4: Berserker Barrage (Z, v0.18.2) -- a planted forward flurry ----
	public static final int BARRAGE_STRIKES = 8;
	public static final float BARRAGE_DAMAGE = 6.0f;
	public static final int BARRAGE_FIRST_HIT = 5;
	public static final int BARRAGE_INTERVAL_TICKS = 3;
	public static final double BARRAGE_RANGE = 4.0;
	public static final int BARRAGE_COOLDOWN = 16 * S;

`],
['	// ---- Ability 4: Adamantium Execution (Z)', '	// ---- Shift+Z: Adamantium Execution, adamantium tier only'],
[/	\/\*\* Shift\+Z Berserker Plunge[\s\S]*?PLUNGE_COOLDOWN = 12 \* S;\n\n/, ''],
]);
