const ed = require('./ed.js'), P = 'src/client/java/com/projecthero/mod/client/wolverine/';
ed(P + 'WolverineClawPose.java', [
['UPPER, WHIRL, LEAP, PLUNGE, SLAM }', 'UPPER, WHIRL, LEAP, RUSH, IMPALE, BARRAGE, FOCUS, STRAPPED }'],
[`					|| kind == Kind.LEAP || kind == Kind.PLUNGE || kind == Kind.SLAM;`, `					|| kind == Kind.LEAP || kind == Kind.RUSH || kind == Kind.IMPALE || kind == Kind.BARRAGE || kind == Kind.FOCUS
					|| kind == Kind.STRAPPED;`],
[`	private static final float CHARGE_HOLD = 100000.0f;
`, `	private static final float CHARGE_HOLD = 100000.0f;
	/** v0.18.2: the action stamp Focus puts on the state, so its pose eases in. */
	private static final int ACT_FOCUS = 25;
`],
[/	\/\*\* Z Berserker Plunge, the rise[\s\S]*?	private static final Map<Kind, Clip> MIRRORED/, `	// ---- v0.18.2: the three combos. Every strike key sits on the tick the server lands the hit (WolverineConfig)

	private static final Vector3f BACK_R = v(-0.25f, 0.55f, 0.8f);
	private static final Vector3f BACK_L = v(0.25f, 0.55f, 0.8f);
	private static final Vector3f FWD = v(0, 0, 1);
	private static final Vector3f UP = v(0, -1, 0);

	/** R Claw Rush: a rising right slash (4), a flat left one (10), then both raked down in an X (17), a stride into each. */
	private static final Clip RUSH = new Clip(23.0f, 1.0f,
			k(1.8f, SMOOTH, 0.45f, 0.2f, v(-0.55f, 0.65f, 0.52f), v(0.5f, -0.7f, -0.5f), v(0.2f, 0.35f, -0.9f), UP, 0.35f, -0.35f, NO),
			k(4.0f, SNAP, -0.5f, 0.28f, v(0.35f, -0.55f, -0.76f), v(0.4f, -0.9f, 0.2f), BACK_L, FWD, -0.7f, 0.5f, NO),
			k(5.6f, OUT, -0.55f, 0.25f, v(0.55f, -0.7f, -0.45f), v(0.3f, -0.6f, 0.7f), v(0.6f, 0.2f, 0.65f), v(-0.4f, 0, -0.9f), -0.6f, 0.45f, NO),
			k(8.0f, SMOOTH, -0.5f, 0.2f, v(-0.2f, 0.35f, -0.9f), UP, v(0.88f, 0.0f, 0.45f), v(-0.4f, 0, -0.9f), 0.1f, -0.1f, NO),
			k(10.0f, SNAP, 0.55f, 0.28f, BACK_R, FWD, v(-0.5f, -0.08f, -0.85f), v(-1, 0, 0.3f), 0.5f, -0.7f, NO),
			k(11.6f, OUT, 0.6f, 0.22f, v(-0.6f, 0.3f, 0.6f), FWD, v(-0.75f, -0.05f, -0.6f), v(-0.6f, 0, 0.8f), 0.45f, -0.6f, NO),
			k(14.6f, SMOOTH, 0.0f, -0.22f, v(-0.75f, -0.62f, 0.12f), v(0.4f, 0.6f, -0.7f), v(0.75f, -0.62f, 0.12f), v(-0.4f, 0.6f, -0.7f), 0.1f, -0.2f, -0.25f),
			k(17.0f, SNAP, 0.0f, 0.45f, v(0.45f, -0.35f, -0.8f), v(0.6f, 0.6f, 0.3f), v(-0.42f, -0.28f, -0.85f), v(-0.6f, 0.6f, 0.3f), -0.8f, 0.6f, 0.2f),
			k(19.0f, OUT, 0.0f, 0.48f, v(0.55f, 0.05f, -0.82f), v(0.5f, 0.7f, 0.5f), v(-0.55f, 0.1f, -0.82f), v(-0.5f, 0.7f, 0.5f), -0.8f, 0.6f, 0.2f));

	/** G Impale: both claws drawn back, driven in (4), the target heaved up off the ground (14), held, then flung off them (22). */
	private static final Clip IMPALE = new Clip(29.0f, 1.0f,
			k(2.0f, SMOOTH, 0.0f, 0.12f, BACK_R, v(0, 0, -1), BACK_L, v(0, 0, -1), 0.25f, -0.25f, NO),
			k(4.0f, SNAP, 0.0f, 0.4f, v(0.08f, 0.2f, -1), UP, v(-0.08f, 0.2f, -1), UP, -0.65f, 0.45f, NO),
			k(6.5f, OUT, 0.0f, 0.42f, v(0.08f, 0.25f, -1), UP, v(-0.08f, 0.25f, -1), UP, -0.65f, 0.45f, NO),
			k(13.0f, SMOOTH, 0.0f, -0.14f, v(0.08f, -0.5f, -0.88f), UP, v(-0.08f, -0.5f, -0.88f), UP, -0.35f, 0.35f, -0.35f),
			k(18.5f, SMOOTH, 0.0f, -0.24f, v(0.1f, -0.68f, -0.72f), UP, v(-0.1f, -0.68f, -0.72f), UP, -0.3f, 0.35f, -0.4f),
			k(22.0f, SNAP, 0.0f, 0.4f, v(-0.28f, -0.02f, -0.97f), v(-0.7f, 0.5f, 0), v(0.28f, -0.02f, -0.97f), v(0.7f, 0.5f, 0), -0.65f, 0.45f, 0.1f),
			k(24.5f, OUT, 0.0f, 0.42f, v(-0.6f, 0.3f, -0.75f), v(-0.7f, 0.5f, 0), v(0.6f, 0.3f, -0.75f), v(0.7f, 0.5f, 0), -0.6f, 0.4f, 0.1f));

	/** Z Berserker Barrage: feet planted wide, right and left claws driven forward in turn every 3 ticks from tick 5, the eighth with both. */
	private static final Clip BARRAGE = barrageClip();

	private static Clip barrageClip() {
		int n = WolverineConfig.BARRAGE_STRIKES;
		java.util.List<Key> keys = new java.util.ArrayList<>();
		keys.add(k(2.4f, SMOOTH, 0.4f, 0.2f, v(-0.3f, 0.35f, 0.88f), v(0, 0, -1), v(0.25f, 0.2f, -0.92f), UP, -0.35f, 0.35f, 0.1f));
		for (int i = 0; i < n; i++) {
			float at = WolverineConfig.BARRAGE_FIRST_HIT + i * WolverineConfig.BARRAGE_INTERVAL_TICKS;
			boolean right = i % 2 == 0;
			float high = (i % 4 < 2 ? -0.12f : 0.18f); // two at the chest, two at the gut
			if (i == n - 1) {
				keys.add(k(at, SNAP, 0.0f, 0.46f, v(0.1f, 0.05f, -1), UP, v(-0.1f, 0.05f, -1), UP, -0.6f, 0.45f, 0.1f));
				keys.add(k(at + 2.5f, OUT, 0.0f, 0.48f, v(0.08f, 0.12f, -1), UP, v(-0.08f, 0.12f, -1), UP, -0.6f, 0.45f, 0.1f));
				break;
			}
			Vector3f out = v(0.12f, high, -0.99f);
			Vector3f in = v(-0.32f, 0.3f, 0.9f);
			keys.add(right ? k(at, SNAP, -0.5f, 0.3f, out, UP, v(-in.x, in.y, in.z), v(0, 0, -1), -0.4f, 0.4f, 0.1f)
					: k(at, SNAP, 0.5f, 0.3f, in, v(0, 0, -1), v(-out.x, out.y, out.z), UP, -0.4f, 0.4f, 0.1f));
		}
		return new Clip(34.0f, 1.2f, keys.toArray(new Key[0]));
	}

	/** N held, Focus: head bowed, fists clenched low in front of the hips, not moving. */
	private static final Clip FOCUS = hold(5.0f, k(0.0f, SMOOTH, 0.0f, 0.16f, v(-0.14f, 0.93f, -0.36f), v(1, 0, 0), v(0.14f, 0.93f, -0.36f), v(-1, 0, 0), -0.1f, 0.1f, 0.5f));

	/** In the Adamantium Chamber: arms held out to the needles, chest out, head back. */
	private static final Clip STRAPPED = hold(6.0f, k(0.0f, SMOOTH, 0.0f, -0.08f, v(-0.62f, 0.78f, -0.05f), v(1, 0.3f, 0), v(0.62f, 0.78f, -0.05f), v(-1, 0.3f, 0), 0.0f, 0.0f, -0.3f));

	private static Clip hold(float in, Key a) {
		return new Clip(CHARGE_HOLD, in, a, k(CHARGE_HOLD - 1.0f, SMOOTH, a.yaw(), a.pitch(), a.rDir(), a.rEdge(), a.lDir(), a.lEdge(), a.rLeg(), a.lLeg(), a.head()));
	}

	private static final Map<Kind, Clip> MIRRORED`],
[`			case PLUNGE -> PLUNGE;
			case SLAM -> SLAM;
`, `			case RUSH -> RUSH;
			case IMPALE -> IMPALE;
			case BARRAGE -> BARRAGE;
			case FOCUS -> FOCUS;
			case STRAPPED -> STRAPPED;
`],
[`		HumanoidArm swingArm = arm(player, player.swingingArm);
`, `		if (strapped(s, now)) {
			return new Move(Kind.STRAPPED, player.getMainArm(), 100.0f, 1.0f);
		}
		if (s.revamp.focusing()) {
			return new Move(Kind.FOCUS, player.getMainArm(), s.lastAction == ACT_FOCUS ? Math.max(0.0f, now - s.lastActionTick) : 100.0f, 1.0f);
		}
		HumanoidArm swingArm = arm(player, player.swingingArm);
`],
[`				case 1 -> timed(Kind.HORIZ, swingArm, age, 1.0f);
				case 2 -> timed(Kind.DIAG, swingArm, age, 1.0f);
`, ''],
[`				case 14 -> timed(Kind.PLUNGE, swingArm, age, 1.0f);
`, ''],
[`				case 18 -> timed(Kind.SLAM, swingArm, age, 1.0f);
`, `				case 21 -> timed(Kind.RUSH, HumanoidArm.RIGHT, age, 1.0f);
				case 22 -> timed(Kind.IMPALE, HumanoidArm.RIGHT, age, 1.0f);
				case 23 -> timed(Kind.BARRAGE, HumanoidArm.RIGHT, age, 1.0f);
				case 24 -> timed(Kind.THRUST, HumanoidArm.RIGHT, age + 4.0f, 1.0f); // the stab that found nothing: straight into its recovery
`],
[`	private static Move timed(`, `	/** v0.18.2: in the Adamantium Chamber, from the lid shutting to the burst. */
	static boolean strapped(WolverineState s, float now) {
		return s.revamp.chamber().active() || s.revamp.metalAt() > 0L
				&& now - s.revamp.metalAt() < com.projecthero.mod.wolverine.chamber.AdamantiumChamber.SETTING_TICKS && now >= s.revamp.metalAt();
	}

	private static Move timed(`],
[/	\/\*\* The snap -- the fast part[\s\S]*?	\/\*\* True while \{@code arm\}'s/, `	/** The snaps -- the fast parts of the cuts -- in clip ticks: {from, to} pairs. */
	private static float[] snap(Kind kind) {
		return switch (kind) {
			case DIAG, HORIZ -> new float[] {1.5f, 4.2f};
			case CROSS -> new float[] {2.5f, 5.6f};
			case THRUST -> new float[] {2.0f, 4.4f};
			case UPPER -> new float[] {1.5f, 4.2f};
			case WHIRL -> new float[] {0.5f, 7.5f};
			case LEAP -> new float[] {0.0f, 16.0f};
			case RUSH -> new float[] {1.8f, 5.0f, 8.0f, 11.0f, 14.6f, 18.0f};
			case IMPALE -> new float[] {2.0f, 4.4f, 18.5f, 24.0f};
			case BARRAGE -> new float[] {2.4f, 27.5f};
			default -> null;
		};
	}

	/** True while {@code arm}'s`],
[`		return m.clipTime() >= w[0] && m.clipTime() <= w[1];
`, `		for (int i = 0; i < w.length; i += 2) {
			if (m.clipTime() >= w[i] && m.clipTime() <= w[i + 1]) {
				// the Claw Rush's first two cuts are one hand each
				return m.kind() != Kind.RUSH || i == 4 || (arm == HumanoidArm.RIGHT) == (i == 0);
			}
		}
		return false;
`],
[/	\/\*\* The fraction of the move at which[\s\S]*?\n	\}\n/, `	private static final float[] BARRAGE_HITS = new float[WolverineConfig.BARRAGE_STRIKES];
	static {
		for (int i = 0; i < BARRAGE_HITS.length; i++) {
			BARRAGE_HITS[i] = WolverineConfig.BARRAGE_FIRST_HIT + i * WolverineConfig.BARRAGE_INTERVAL_TICKS;
		}
	}

	/** The clip ticks at which the claws strike home (sparks). */
	public static float[] impacts(Kind kind) {
		return switch (kind) {
			case DIAG, HORIZ, UPPER -> new float[] {3.5f};
			case CROSS -> new float[] {5.0f};
			case THRUST -> new float[] {3.8f};
			case WHIRL -> new float[] {4.0f};
			case RUSH -> new float[] {4.0f, 10.0f, 17.0f};
			case IMPALE -> new float[] {4.0f, 22.0f};
			case BARRAGE -> BARRAGE_HITS;
			default -> new float[0];
		};
	}
`],
[`		return player instanceof AbstractClientPlayer cp && WolverineClawsModel.handsShown(cp, partialTick);`,
 `		Kind kind = current(player, partialTick).kind();
		return kind == Kind.STRAPPED || kind == Kind.FOCUS || player instanceof AbstractClientPlayer cp && WolverineClawsModel.handsShown(cp, partialTick);`],
[`				s.l.rotateX(-tremble);
			}
`, `				s.l.rotateX(-tremble);
			} else if (mv.kind() == Kind.FOCUS || mv.kind() == Kind.STRAPPED) {
				float shake = mv.kind() == Kind.FOCUS ? 0.012f : 0.05f;
				s.r.rotateX(shake * Mth.sin(now * 2.3f));
				s.l.rotateX(shake * Mth.sin(now * 2.7f + 1.0f));
				s.pitch += 0.02f * Mth.sin(now * 0.22f); // a slow, heavy breath
			}
`],
[/	private static final FClip F_PLUNGE[\s\S]*?\n\n/, `
	/** v0.18.2: the lead track is the right arm's, the off track the left arm's (both in the right-arm convention). */
	private static final FClip F_RUSH = new FClip(23.0f, 1.0f, false,
			fk(1.8f, SMOOTH, new float[] {0.14f, -0.22f, 0.06f, -22.0f, -20.0f, -20.0f}, OFF_GUARD),
			fk(4.0f, SNAP, new float[] {-0.46f, 0.2f, -0.18f, 25.0f, 30.0f, 25.0f}, OFF_BACK),
			fk(5.6f, OUT, new float[] {-0.56f, 0.27f, -0.1f, 32.0f, 38.0f, 30.0f}, new float[] {0.2f, 0.0f, 0.08f, 0.0f, -12.0f, 30.0f}),
			fk(8.0f, SMOOTH, OFF_GUARD, new float[] {0.36f, 0.04f, 0.06f, 0.0f, -25.0f, 55.0f}),
			fk(10.0f, SNAP, OFF_BACK, new float[] {-0.48f, 0.1f, -0.18f, 0.0f, 35.0f, 70.0f}),
			fk(11.6f, OUT, OFF_BACK, new float[] {-0.58f, 0.12f, -0.1f, 0.0f, 45.0f, 72.0f}),
			fk(14.6f, SMOOTH, new float[] {0.22f, 0.45f, 0.12f, 30.0f, -25.0f, 0.0f}, new float[] {0.22f, 0.45f, 0.12f, 30.0f, -25.0f, 0.0f}),
			fk(17.0f, SNAP, new float[] {-0.3f, -0.02f, -0.22f, -15.0f, 35.0f, 0.0f}, new float[] {-0.3f, -0.02f, -0.22f, -15.0f, 35.0f, 0.0f}),
			fk(19.0f, OUT, new float[] {-0.38f, -0.12f, -0.15f, -25.0f, 40.0f, 0.0f}, new float[] {-0.38f, -0.12f, -0.15f, -25.0f, 40.0f, 0.0f}));
	private static final FClip F_IMPALE = new FClip(29.0f, 1.0f, true,
			fk(2.0f, SMOOTH, new float[] {0.02f, -0.1f, 0.18f, 0.0f, 0.0f, 0.0f}, null),
			fk(4.0f, SNAP, new float[] {-0.08f, 0.05f, -0.45f, -6.0f, 6.0f, 0.0f}, null),
			fk(6.5f, OUT, new float[] {-0.08f, 0.03f, -0.42f, -6.0f, 6.0f, 0.0f}, null),
			fk(13.0f, SMOOTH, new float[] {-0.06f, 0.2f, -0.3f, 16.0f, 6.0f, 0.0f}, null),
			fk(18.5f, SMOOTH, new float[] {-0.05f, 0.26f, -0.22f, 22.0f, 6.0f, 0.0f}, null),
			fk(22.0f, SNAP, new float[] {0.16f, 0.02f, -0.42f, -8.0f, -18.0f, 0.0f}, null),
			fk(24.5f, OUT, new float[] {0.28f, -0.08f, -0.3f, -14.0f, -26.0f, 0.0f}, null));
	private static final FClip F_BARRAGE = fBarrage();

	private static FClip fBarrage() {
		int n = WolverineConfig.BARRAGE_STRIKES;
		java.util.List<FKey> keys = new java.util.ArrayList<>();
		float[] cocked = {0.06f, -0.1f, 0.2f, 4.0f, -6.0f, 0.0f};
		keys.add(fk(2.4f, SMOOTH, cocked, OFF_GUARD));
		for (int i = 0; i < n; i++) {
			float at = WolverineConfig.BARRAGE_FIRST_HIT + i * WolverineConfig.BARRAGE_INTERVAL_TICKS;
			float y = i % 4 < 2 ? 0.14f : 0.0f;
			float[] out = {-0.22f, y, -0.42f, 2.0f, 14.0f, 10.0f};
			boolean both = i == n - 1;
			keys.add(fk(at, SNAP, both || i % 2 == 0 ? out : cocked, both || i % 2 != 0 ? out : cocked));
			if (both) {
				keys.add(fk(at + 2.5f, OUT, out, out));
			}
		}
		return new FClip(34.0f, 1.2f, false, keys.toArray(new FKey[0]));
	}

	private static final FClip F_FOCUS = new FClip(CHARGE_HOLD, 5.0f, true,
			fk(0.0f, SMOOTH, new float[] {-0.1f, -0.12f, 0.06f, 14.0f, 14.0f, 0.0f}, null),
			fk(CHARGE_HOLD - 1.0f, SMOOTH, new float[] {-0.1f, -0.12f, 0.06f, 14.0f, 14.0f, 0.0f}, null));

`],
[`			case PLUNGE -> F_PLUNGE;
			case SLAM -> F_SLAM;
`, `			case RUSH -> F_RUSH;
			case IMPALE -> F_IMPALE;
			case BARRAGE -> F_BARRAGE;
			case FOCUS -> F_FOCUS;
`],
[`			boolean lead = m.both() || m.arm() == arm;`, `			boolean lead = m.kind() == Kind.RUSH || m.kind() == Kind.BARRAGE ? arm == HumanoidArm.RIGHT : m.both() || m.arm() == arm;`],
]);
ed(P + 'WolverineClawsModel.java', [
[`	public static final ResourceLocation TEXTURE = ProjectHeroMod.id("textures/entity/wolverine_claws.png");
`, `	public static final ResourceLocation TEXTURE = ProjectHeroMod.id("textures/entity/wolverine_claws.png");
	/** v0.18.2: the bone tier's blades -- same curve, thicker and rounder, a little knobbly, pale bone. */
	public static final ResourceLocation BONE_TEXTURE = ProjectHeroMod.id("textures/entity/wolverine_bone_claws.png");
	private static final float BONE_THICKNESS = 0.85f;
`],
[`	private static Blade blade(boolean rightArm, boolean slim, float extension, float length, int index) {`, `	private static Blade blade(boolean rightArm, boolean slim, float extension, float length, int index) {
		return blade(rightArm, slim, extension, length, index, false);
	}

	private static Blade blade(boolean rightArm, boolean slim, float extension, float length, int index, boolean bone) {`],
[`			float mid = -0.1f * WIDTH`, `			if (bone) {
				float knob = 1.0f + 0.1f * (float) Math.sin(u * 11.0f + index * 1.7f) * (1.0f - u);
				e = 0.5f * WIDTH * 0.92f * knob * (float) Math.pow(1.0f - u, 0.6f);
				sp = 0.5f * WIDTH * 0.92f * knob * (1.0f - u * u * u);
				th = 0.5f * BONE_THICKNESS * knob * (1.0f - 0.8f * u * u) * (u >= 1.0f ? 0.0f : 1.0f);
			}
			float mid = -0.1f * WIDTH`],
[`			float extension, float length, int argb) {
		PoseStack.Pose last`, `			float extension, float length, int argb, boolean bone) {
		PoseStack.Pose last`],
[`			Blade b = blade(rightArm, slim, extension, length, i);
			for`, `			Blade b = blade(rightArm, slim, extension, length, i, bone);
			for`],
]);
ed(P + 'WolverineClawsLayer.java', [
[`RenderType.entityCutoutNoCull(WolverineClawsModel.TEXTURE)`, `RenderType.entityCutoutNoCull(bone ? WolverineClawsModel.BONE_TEXTURE : WolverineClawsModel.TEXTURE)`],
[`		int color = Wolverine`, `		boolean bone = !Wolverine.adamantium(player);
		int color = Wolverine`],
[`WORLD_LENGTH, color);`, `WORLD_LENGTH, color, bone);`]]);
ed(P + 'WolverineClawsRenderer.java', [
[`RenderType.entityCutoutNoCull(WolverineClawsModel.TEXTURE)`, `RenderType.entityCutoutNoCull(bone ? WolverineClawsModel.BONE_TEXTURE : WolverineClawsModel.TEXTURE)`],
[`		int color = Wolverine`, `		boolean bone = !Wolverine.adamantium(player);
		int color = Wolverine`],
[`FIRST_PERSON_LENGTH, color);`, `FIRST_PERSON_LENGTH, color, bone);`]]);
ed(P + 'WolverineClawFx.java', [
[`		boolean rage;
	}`, `		boolean rage;
		boolean bone;
	}`],
[`	private static void push(Trail trail, Sample s, boolean rage) {
		trail.rage = rage;`, `	private static void push(Trail trail, Sample s, Player player) {
		trail.rage = Wolverine.raging(player);
		trail.bone = !Wolverine.adamantium(player);`],
[`WolverineClawsModel.FIRST_PERSON_LENGTH, null), Wolverine.raging(player));`, `WolverineClawsModel.FIRST_PERSON_LENGTH, null), player);`],
[`ext, length, cam), Wolverine.raging(player));`, `ext, length, cam), player);`],
[`trail.rage ? 0xFF9C9C : 0xB4DCFF`, `trail.rage ? 0xFF9C9C : trail.bone ? 0xF0E2C0 : 0xB4DCFF`],
[`m.t();
			LAST_T`, `m.clipTime();
			LAST_T`],
[/			if \(m\.kind\(\) == WolverineClawPose\.Kind\.NONE \|\| [\s\S]*?continue;\n			\}\n			float impact = .*\n/, ''],
[`			if (!(before < impact && t >= impact) ||`, `			boolean strike = false;
			for (float impact : WolverineClawPose.impacts(m.kind())) {
				strike |= before < impact && t >= impact;
			}
			if (!strike ||`],
[/		boolean both = m\.kind\(\)[\s\S]*?Kind\.SLAM;\n/, `		boolean both = m.both();
		boolean bone = !Wolverine.adamantium(p);
		boolean thrust = m.kind() == WolverineClawPose.Kind.THRUST || m.kind() == WolverineClawPose.Kind.IMPALE || m.kind() == WolverineClawPose.Kind.BARRAGE;
`],
[`(m.kind() == WolverineClawPose.Kind.THRUST ? 0.3 : 1.0)`, `(thrust ? 0.3 : 1.0)`],
[`i < sparks;`, `i < sparks && !bone;`],
]);
ed('src/main/java/com/projecthero/mod/wolverine/Wolverine.java', [['	static void markAction(', '	public static void markAction(']]);
ed('src/main/java/com/projecthero/mod/wolverine/WolverineFocus.java', [['		Wolverine.revamp(player, r -> r.focus(true));\n', '		Wolverine.markAction(player, 25); // the pose eases in from here (WolverineClawPose)\n		Wolverine.revamp(player, r -> r.focus(true));\n']]);
ed('src/main/java/com/projecthero/mod/wolverine/chamber/AdamantiumChamber.java', [['		Wolverine.setClaws(player, true);\n', '		Wolverine.setClaws(player, true);\n		Wolverine.markAction(player, com.projecthero.mod.wolverine.WolverineShiftAbilities.ACT_ROAR);\n']]);
