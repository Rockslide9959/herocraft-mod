package com.projecthero.mod.ironman.suit;

import static com.projecthero.mod.ironman.gantry.GantryTimeline.FACEPLATE;
import static com.projecthero.mod.ironman.gantry.GantryTimeline.HELMET;
import static com.projecthero.mod.ironman.gantry.GantryTimeline.JACKET;
import static com.projecthero.mod.ironman.gantry.GantryTimeline.L_ARM;
import static com.projecthero.mod.ironman.gantry.GantryTimeline.L_BOOT;
import static com.projecthero.mod.ironman.gantry.GantryTimeline.L_GAUNTLET;
import static com.projecthero.mod.ironman.gantry.GantryTimeline.L_SLEEVE;
import static com.projecthero.mod.ironman.gantry.GantryTimeline.PANTS;
import static com.projecthero.mod.ironman.gantry.GantryTimeline.R_ARM;
import static com.projecthero.mod.ironman.gantry.GantryTimeline.R_BOOT;
import static com.projecthero.mod.ironman.gantry.GantryTimeline.R_GAUNTLET;
import static com.projecthero.mod.ironman.gantry.GantryTimeline.R_SLEEVE;
import static com.projecthero.mod.ironman.gantry.GantryTimeline.THIGH_BOTTOM;
import static com.projecthero.mod.ironman.gantry.GantryTimeline.THIGH_TOP;
import static com.projecthero.mod.ironman.gantry.GantryTimeline.TORSO_BOTTOM;
import static com.projecthero.mod.ironman.gantry.GantryTimeline.TORSO_TOP;
import static com.projecthero.mod.ironman.suit.PortableForm.poseKey;

import java.util.ArrayList;
import java.util.List;

import com.projecthero.mod.ironman.item.IronManItems;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * v0.16.7 (user) Iron Man Era II stage 2: the registry of {@link PortableForm portable forms}, one per suit id. Forms
 * are registered statically, in a fixed order, on both sides -- a form's index is part of its synced pose kind
 * ({@link #poseKind}), so no extra packet is needed for other players to know which prop to draw.
 *
 * <p>Add a suit's form in the static block below (the order must never change between client and server; append only).
 * See {@code docs/IRONMAN_ERA2_FOLD.md}.
 */
public final class PortableForms {
	/** Pose kinds {@code POSE_BASE + 2 * index} (deploy) and {@code + 1} (fold) belong to the portable forms. */
	public static final int POSE_BASE = 100;

	private static final List<PortableForm> ALL = new ArrayList<>();
	/** v0.17.7: forms that only lend their clock / build / pose / prop to another system (never found by suit or item). */
	private static final java.util.Set<PortableForm> VISUAL = new java.util.HashSet<>();

	/**
	 * The Mk VI Suitcase (mark_2): a red / gold briefcase carried in the hand. Deploy: it drops in front of you, flips
	 * open on the floor and the suit climbs on boots first -- legs, then arms + chest, the helmet, the faceplate last;
	 * 3.6 s. The fold is the same frames backwards, ending with the case back in your hand.
	 */
	public static final PortableForm MK6_BRIEFCASE = register(new PortableForm("mark_2", () -> IronManItems.MARK_V_SUITCASE,
			PortableForm.Place.HAND, PortableForm.Place.FLOOR,
			new PortableForm.Beats(4, 12, 20, 60, 62, 72),
			PortableForm.stages(PortableForm.noStages(),
					R_BOOT, 16, 25, L_BOOT, 17, 26,
					PANTS, 20, 38,
					THIGH_TOP, 24, 29, THIGH_BOTTOM, 28, 34,
					R_GAUNTLET, 32, 37, L_GAUNTLET, 32, 37,
					TORSO_TOP, 34, 39, TORSO_BOTTOM, 38, 44,
					R_ARM, 36, 44, L_ARM, 36, 44,
					JACKET, 40, 52, R_SLEEVE, 38, 50, L_SLEEVE, 38, 50,
					HELMET, 48, 56, FACEPLATE, 50, 57),
			PortableForm.Direction.CLIMB, "mk6_briefcase",
			new float[][] {
					// carrying the case at the side
					poseKey(0, 0f, 0f, 0.05f, 0f, 0f, -0.05f, 0f, 0f, 0f, 0f, 0.15f, 0f),
					// let go: the hand swings a little forward, eyes on the case
					poseKey(5, -0.35f, 0f, 0.12f, 0f, 0f, -0.08f, 0f, 0.03f, 0f, -0.03f, 0.5f, 0f),
					poseKey(14, -0.1f, 0f, 0.22f, -0.05f, 0f, -0.22f, 0f, 0.08f, 0f, -0.08f, 0.62f, 0f),
					// boots and legs: feet apart, watching the plates climb
					poseKey(28, -0.05f, 0f, 0.38f, -0.05f, 0f, -0.38f, 0f, 0.12f, 0f, -0.12f, 0.5f, 0f),
					// arms + chest: arms out as the plates climb them
					poseKey(38, -0.1f, 0f, 0.8f, -0.1f, 0f, -0.8f, 0f, 0.12f, 0f, -0.12f, 0.2f, 0f),
					poseKey(50, 0.05f, 0f, 0.95f, 0.05f, 0f, -0.95f, 0f, 0.12f, 0f, -0.12f, -0.12f, 0f),
					// helmet + seal: chin up, arms down
					poseKey(58, 0f, 0f, 0.3f, 0f, 0f, -0.3f, 0f, 0.08f, 0f, -0.08f, -0.15f, 0f),
					poseKey(72, 0f, 0f, 0.1f, 0f, 0f, -0.1f, 0f, 0.04f, 0f, -0.04f, 0f, 0f) }));

	// ---------------- v0.16.7 (user) Era II stage 2: the Mk VII + Mk VIII backpacks ----------------

	/**
	 * The backpacks' shared stage table: chest first (the plates wrap round from the pack), the upper arms slide out of
	 * the shoulders and the gauntlets follow down to the wrists, then the legs slide down, the boots, the helmet over the
	 * top and the faceplate drops last. {@link PortableForm.Direction#DROP}: every texel stage builds top-down.
	 */
	private static int[][] packStages() {
		return PortableForm.stages(PortableForm.noStages(),
				TORSO_TOP, 12, 18, TORSO_BOTTOM, 16, 23,
				JACKET, 17, 32,
				R_SLEEVE, 19, 33, L_SLEEVE, 20, 34,
				R_ARM, 21, 28, L_ARM, 22, 29,
				R_GAUNTLET, 26, 34, L_GAUNTLET, 27, 35,
				THIGH_TOP, 34, 39, THIGH_BOTTOM, 37, 44,
				PANTS, 38, 52,
				R_BOOT, 46, 53, L_BOOT, 47, 54,
				HELMET, 52, 60, FACEPLATE, 58, 64);
	}

	/**
	 * The backpacks' body pose: a brace as the shell blooms, the arms swing out wide while the plates wrap the chest and
	 * the arms, come down while the legs are covered (feet apart, eyes down), chin up for the helmet, a small nod as the
	 * faceplate locks, then settle.
	 */
	private static float[][] packPose() {
		return new float[][] {
				poseKey(0, 0f, 0f, 0.05f, 0f, 0f, -0.05f, 0f, 0f, 0f, 0f, 0f, 0f),
				// the shell blooms: shoulders roll back, chin dips
				poseKey(7, 0.3f, 0f, 0.22f, 0.3f, 0f, -0.22f, 0f, 0.03f, 0f, -0.03f, 0.28f, 0f),
				// the plates wrap the chest and the arms: arms out wide
				poseKey(16, 0.05f, 0f, 0.95f, 0.05f, 0f, -0.95f, 0f, 0.07f, 0f, -0.07f, 0.05f, 0f),
				poseKey(24, -0.05f, 0f, 1.2f, -0.05f, 0f, -1.2f, 0f, 0.09f, 0f, -0.09f, -0.05f, 0f),
				poseKey(32, -0.08f, 0f, 1.15f, -0.08f, 0f, -1.15f, 0f, 0.1f, 0f, -0.1f, 0.12f, 0f),
				// the legs: arms come down, feet apart, looking down at them
				poseKey(40, 0f, 0f, 0.5f, 0f, 0f, -0.5f, 0f, 0.16f, 0f, -0.16f, 0.4f, 0f),
				poseKey(50, 0f, 0f, 0.38f, 0f, 0f, -0.38f, 0f, 0.14f, 0f, -0.14f, 0.32f, 0f),
				// the helmet: chin up
				poseKey(58, 0f, 0f, 0.26f, 0f, 0f, -0.26f, 0f, 0.09f, 0f, -0.09f, -0.22f, 0f),
				// the faceplate locks: a small nod, then settle
				poseKey(65, 0f, 0f, 0.16f, 0f, 0f, -0.16f, 0f, 0.05f, 0f, -0.05f, 0.1f, 0f),
				poseKey(70, 0f, 0f, 0.1f, 0f, 0f, -0.1f, 0f, 0.04f, 0f, -0.04f, -0.03f, 0f),
				poseKey(76, 0f, 0f, 0.08f, 0f, 0f, -0.08f, 0f, 0.03f, 0f, -0.03f, 0f, 0f) };
	}

	/**
	 * The Mk VII Silver Centurion (mark_6): a silver / red backpack worn on the back. Deploy (C): its four shell plates
	 * bloom open, plates stream out of it and wrap round the body -- chest and arms first, the legs slide down, the
	 * helmet, the faceplate drops -- and the emptied pack folds flat into the suit's back (3.8 s). Fold (hold Shift+C):
	 * the same frames backwards, ending with the pack on your back.
	 */
	public static final PortableForm MK7_BACKPACK = register(new PortableForm("mark_6",
			() -> IronManItems.CENTURION_BACKPACK, PortableForm.Place.BACK, PortableForm.Place.BACK,
			new PortableForm.Beats(2, 10, 12, 64, 64, 76), packStages(), PortableForm.Direction.DROP, "mk7_backpack",
			packPose()));

	/**
	 * The Mk VIII Space (mark_vii): a white thruster pack with twin O2 tanks and gold caps. Deploy: the shell opens, the
	 * plates wrap forward round the body, the gold visor seals -- and the O2 tanks stay on, settling flush onto the suit's
	 * back as part of it ({@code ModAttachments.IRON_MAN_PACK_TANKS}). Fold: packs back down to the tanks + shell.
	 */
	public static final PortableForm MK8_THRUSTER_PACK = register(new PortableForm("mark_vii",
			() -> IronManItems.SPACE_THRUSTER_PACK, PortableForm.Place.BACK, PortableForm.Place.BACK,
			new PortableForm.Beats(2, 10, 12, 64, 64, 76), packStages(), PortableForm.Direction.DROP, "mk8_thruster_pack",
			packPose()));

	/** Does {@code form}'s pack leave part of itself on the suit (the Mk VIII's O2 tanks)? */
	public static boolean keepsTanks(PortableForm form) {
		return form == MK8_THRUSTER_PACK;
	}

	// ---------------- end of the backpacks ----------------
	// ---- v0.16.7 (user) Era II: Hulkbuster I drop crate ----
	/**
	 * The Hulkbuster I (mark_8): an orbital drop crate. It does NOT use the framework's clock / texel build (the Hulkbuster
	 * is a 3-block GeckoLib body, not armour drawn on the player): {@code PortableDeploy.deploy} / {@code fold} hand a
	 * BLOCK form to {@link com.projecthero.mod.ironman.crate.HulkbusterCrate}, and the crate entity
	 * ({@code HulkbusterCrateEntity}) runs its own synced clock. Registering it gives the Hulkbuster the shared controls
	 * (C calls, hold Shift+C folds) and the Uplink's lookup. Beats are nominal (drop 28, open 60).
	 */
	public static final PortableForm HULKBUSTER_CRATE = register(new PortableForm("mark_8", () -> IronManItems.HULKBUSTER_UPLINK,
			PortableForm.Place.BLOCK, PortableForm.Place.BLOCK,
			new PortableForm.Beats(0, 28, 60, 60, 60, 60),
			PortableForm.noStages(),
			PortableForm.Direction.CLIMB, "hb_crate",
			new float[0][]));
	// ---- end Hulkbuster I drop crate ----
	// ---- v0.16.7 (user) Era II stage 2: the Mk IX heat case (append-only: keep this block after MK6_BRIEFCASE) ----
	/**
	 * The Mk IX Inferno (mark_9): a squat charcoal heat-proof case carried in the hand. Deploy: it is set down in front
	 * of you, both leaves swing open sideways on a glow of heat, the black plate climbs on boots first and the orange eyes
	 * ignite last; 4.2 s. The fold is the same frames backwards, ending with the case in your hand. Works in fire and
	 * lava: the pieces stay in their slots (full-set immunity) until the fold's last tick, a deploy is damage-immune, and
	 * {@link PortableDeploy#heatGrace} covers the moment after (see {@code docs/IRONMAN_ERA2_FOLD.md}).
	 */
	public static final PortableForm MK9_HEAT_CASE = register(new PortableForm("mark_9", () -> IronManItems.MARK_9_HEAT_CASE,
			PortableForm.Place.HAND, PortableForm.Place.FLOOR,
			new PortableForm.Beats(6, 18, 28, 70, 72, 84),
			PortableForm.stages(PortableForm.noStages(),
					R_BOOT, 26, 34, L_BOOT, 27, 35,
					PANTS, 30, 46,
					THIGH_TOP, 32, 38, THIGH_BOTTOM, 36, 42,
					R_GAUNTLET, 40, 45, L_GAUNTLET, 40, 45,
					TORSO_TOP, 42, 47, TORSO_BOTTOM, 46, 52,
					R_ARM, 44, 52, L_ARM, 44, 52,
					JACKET, 48, 60, R_SLEEVE, 46, 58, L_SLEEVE, 46, 58,
					HELMET, 56, 64, FACEPLATE, 60, 67),
			PortableForm.Direction.CLIMB, "mk9_heat_case",
			new float[][] {
					// carrying the case at the side
					poseKey(0, 0f, 0f, 0.05f, 0f, 0f, -0.05f, 0f, 0f, 0f, 0f, 0.15f, 0f),
					// lowering it forward, eyes on it
					poseKey(6, -0.5f, 0f, 0.06f, 0.08f, 0f, -0.08f, 0f, 0.02f, 0f, -0.02f, 0.55f, 0f),
					// set down: the hand follows through, then comes back
					poseKey(12, -0.38f, 0f, 0.14f, 0.05f, 0f, -0.14f, 0f, 0.05f, 0f, -0.05f, 0.65f, 0f),
					poseKey(20, -0.05f, 0f, 0.25f, 0f, 0f, -0.25f, 0f, 0.08f, 0f, -0.08f, 0.6f, 0f),
					// the leaves swing open on the heat: the left forearm up against the glow, head turned a little
					poseKey(28, -0.15f, 0f, 0.42f, -1.05f, 0.35f, -0.22f, 0f, 0.13f, 0f, -0.13f, 0.38f, 0.18f),
					// boots and legs: feet apart, watching the plates climb
					poseKey(38, -0.05f, 0f, 0.42f, -0.1f, 0f, -0.42f, 0f, 0.14f, 0f, -0.14f, 0.45f, 0f),
					// arms + chest: arms out as the plates climb them
					poseKey(48, -0.1f, 0f, 0.85f, -0.1f, 0f, -0.85f, 0f, 0.14f, 0f, -0.14f, 0.18f, 0f),
					poseKey(58, 0.05f, 0f, 1.0f, 0.05f, 0f, -1.0f, 0f, 0.14f, 0f, -0.14f, -0.1f, 0f),
					// helmet + eyes: chin up, fists down
					poseKey(68, 0f, 0f, 0.28f, 0f, 0f, -0.28f, 0f, 0.09f, 0f, -0.09f, -0.2f, 0f),
					// the settle
					poseKey(76, 0f, 0f, 0.1f, 0f, 0f, -0.1f, 0f, 0.05f, 0f, -0.05f, -0.03f, 0f),
					poseKey(84, 0f, 0f, 0.08f, 0f, 0f, -0.08f, 0f, 0.04f, 0f, -0.04f, 0f, 0f) }));
	// ---- end Mk IX heat case ----
	// ---- v0.17.7 (user) the Mk III attache case: VISUAL-ONLY forms (append-only: keep after the Mk IX) ----
	//
	// The Mk III Classic's Shift+C fold / right-click unfold stay EraOneAttache's own server logic (owner-only, cancel
	// restores the case); these two forms only lend it the portable framework's synced clock, per-texel build, body pose and
	// prop pass. They are never returned by byId / byItem / byStack / all(), so C, Shift+C, the platform and the packing code
	// never see a "portable" Mk III.
	//
	// Round 2 (user: "when putting on the armour the suit starts unfolding from the chest ... and do the same for the
	// reverse"): both forms share ONE timetable, out from the chest. The unfold plays it forwards, the fold (Shift+C held
	// for the fold hold, then it runs by itself) plays the very same frames backwards.

	/** Shared beats: in the hand 0-3, up to the chest 3-11, pressed on and split 11-16, its halves gone into the torso by 22. */
	private static PortableForm.Beats mk3AttacheBeats() {
		return new PortableForm.Beats(3, 11, 16, 55, 22, 60);
	}

	/**
	 * Shared stage windows, out from the arc reactor: the torso spreads from the chest plate 13-26, the arms run shoulder to
	 * fingers 21-35 (gauntlets 28-35), the legs hips to soles 22-38 (boots 31-38), the helmet comes up from the neck 38-50 and
	 * the faceplate closes 49-55.
	 */
	private static int[][] mk3AttacheStages() {
		return PortableForm.stages(PortableForm.noStages(),
				TORSO_TOP, 13, 24, TORSO_BOTTOM, 14, 26, JACKET, 13, 26,
				R_ARM, 21, 27, L_ARM, 21, 27, R_SLEEVE, 21, 33, L_SLEEVE, 21, 33,
				R_GAUNTLET, 28, 35, L_GAUNTLET, 28, 35,
				THIGH_TOP, 22, 28, THIGH_BOTTOM, 25, 32, PANTS, 22, 38,
				R_BOOT, 31, 38, L_BOOT, 31, 38,
				HELMET, 38, 50, FACEPLATE, 49, 55);
	}

	/** Shared body pose (the fold runs it backwards). */
	private static float[][] mk3AttachePoses() {
		return new float[][] {
				// carrying the case at the side
				poseKey(0, 0f, 0f, 0.05f, 0f, 0f, -0.05f, 0f, 0f, 0f, 0f, 0.1f, 0f),
				poseKey(3, -0.1f, 0f, 0.05f, 0f, 0f, -0.05f, 0f, 0f, 0f, 0f, 0.15f, 0f),
				// both hands hold it by its lower corners against the chest (clear of its face), eyes on it
				poseKey(11, -0.62f, -0.08f, 0.02f, -0.62f, 0.08f, -0.02f, 0f, 0.02f, 0f, -0.02f, 0.4f, 0f),
				// pressed on: it splits and its halves swing round the torso -- the hands follow them out
				poseKey(15, -0.5f, 0.05f, 0.25f, -0.5f, -0.05f, -0.25f, 0f, 0.03f, 0f, -0.03f, 0.35f, 0f),
				// the torso spreads from the chest: the hands let go and open out
				poseKey(20, -0.3f, 0f, 0.7f, -0.3f, 0f, -0.7f, 0f, 0.06f, 0f, -0.06f, 0.15f, 0f),
				// the arms run out to the fingers: arms out wide, feet apart for the legs
				poseKey(27, -0.05f, 0f, 1.2f, -0.05f, 0f, -1.2f, 0f, 0.12f, 0f, -0.12f, 0.05f, -0.2f),
				// the gauntlets close: both hands up in front of the chest, watching them
				poseKey(34, -1.2f, -0.1f, 0.25f, -1.2f, 0.1f, -0.25f, 0f, 0.12f, 0f, -0.12f, 0.4f, 0f),
				// the boots: arms down, looking at the feet
				poseKey(40, 0f, 0f, 0.25f, 0f, 0f, -0.25f, 0f, 0.1f, 0f, -0.1f, 0.35f, 0f),
				// the helmet comes up from the neck: chin up
				poseKey(47, 0f, 0f, 0.28f, 0f, 0f, -0.28f, 0f, 0.08f, 0f, -0.08f, -0.18f, 0f),
				// the faceplate snaps down: a small nod, then settle
				poseKey(55, 0f, 0f, 0.15f, 0f, 0f, -0.15f, 0f, 0.05f, 0f, -0.05f, 0.12f, 0f),
				poseKey(60, 0f, 0f, 0.08f, 0f, 0f, -0.08f, 0f, 0.03f, 0f, -0.03f, 0f, 0f) };
	}

	/**
	 * Unfold (right-click the case), 3 s, out from the chest: the case is raised from the hand to the chest, pressed flat on
	 * it and split, its halves swinging round the torso and sinking in while the chest plate spreads from the arc reactor;
	 * then the shoulders, arms and hands, the hips, legs and feet, the neck and helmet, and the faceplate snaps down last.
	 */
	public static final PortableForm MK3_ATTACHE_UNFOLD = registerVisual(new PortableForm("mark_iii",
			() -> IronManItems.STARK_ATTACHE, PortableForm.Place.HAND, PortableForm.Place.HAND, mk3AttacheBeats(),
			mk3AttacheStages(), PortableForm.Direction.CHEST_OUT, "mk3_attache_unfold", mk3AttachePoses()));

	/**
	 * Fold (Shift+C held for the fold hold, then it runs by itself), 3 s, the unfold's frames backwards: the faceplate lifts,
	 * the helmet folds down into the neck, the hands and feet fold in, the arms and legs collapse toward the body, the torso
	 * shrinks into the arc reactor, and the case's halves swing out of the torso sides, close in front of the chest and the
	 * right hand takes the case down to the side.
	 */
	public static final PortableForm MK3_ATTACHE_FOLD = registerVisual(new PortableForm("mark_iii",
			() -> IronManItems.STARK_ATTACHE, PortableForm.Place.HAND, PortableForm.Place.HAND, mk3AttacheBeats(),
			mk3AttacheStages(), PortableForm.Direction.CHEST_OUT, "mk3_attache_fold", mk3AttachePoses()));
	// ---- end Mk III attache ----

	private PortableForms() {
	}

	/** Appends a form (static init only -- the order is part of the synced pose kinds). */
	public static PortableForm register(PortableForm form) {
		for (PortableForm f : ALL) {
			if (f.suitId().equals(form.suitId())) {
				throw new IllegalStateException("two portable forms for " + form.suitId());
			}
		}
		ALL.add(form);
		return form;
	}

	/**
	 * v0.17.7 (user): appends a VISUAL-ONLY form (static init only, the order is part of the synced pose kinds). It gets a
	 * pose kind ({@link #poseKind}, {@link #byPoseKind}) and so the client build / pose / prop, but {@link #byId},
	 * {@link #byItem}, {@link #byStack} and {@link #all} never return it -- its suit keeps its own deploy / fold logic.
	 */
	public static PortableForm registerVisual(PortableForm form) {
		ALL.add(form);
		VISUAL.add(form);
		return form;
	}

	/** v0.17.7: is {@code form} a visual-only form ({@link #registerVisual})? */
	public static boolean visualOnly(PortableForm form) {
		return form != null && VISUAL.contains(form);
	}

	/** The real portable forms (C deploys, Shift+C folds) -- never the visual-only ones. */
	public static List<PortableForm> all() {
		return ALL.stream().filter(f -> !VISUAL.contains(f)).toList();
	}

	/** The form of suit {@code suitId}, or null if it has none. */
	public static PortableForm byId(String suitId) {
		if (suitId == null) {
			return null;
		}
		for (PortableForm f : ALL) {
			if (!VISUAL.contains(f) && f.suitId().equals(suitId)) {
				return f;
			}
		}
		return null;
	}

	/** The form whose packed item {@code item} is, or null. */
	public static PortableForm byItem(Item item) {
		for (PortableForm f : ALL) {
			if (!VISUAL.contains(f) && f.packedItem().get() == item) {
				return f;
			}
		}
		return null;
	}

	/** The form whose packed item {@code stack} is, or null. */
	public static PortableForm byStack(ItemStack stack) {
		return stack == null || stack.isEmpty() ? null : byItem(stack.getItem());
	}

	/** The synced pose kind of {@code form}'s deploy ({@code up}) or fold. */
	public static int poseKind(PortableForm form, boolean up) {
		return POSE_BASE + 2 * ALL.indexOf(form) + (up ? 0 : 1);
	}

	/** The form a pose kind belongs to, or null. */
	public static PortableForm byPoseKind(int kind) {
		int i = (kind - POSE_BASE) / 2;
		return kind >= POSE_BASE && i < ALL.size() ? ALL.get(i) : null;
	}

	/** Is {@code kind} a portable deploy (true) -- false for a fold or anything else. */
	public static boolean deployPose(int kind) {
		return byPoseKind(kind) != null && (kind - POSE_BASE) % 2 == 0;
	}

	/** Is {@code kind} a portable fold? */
	public static boolean foldPose(int kind) {
		return byPoseKind(kind) != null && (kind - POSE_BASE) % 2 == 1;
	}
}
