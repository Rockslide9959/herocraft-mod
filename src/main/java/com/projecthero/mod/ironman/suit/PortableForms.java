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
	/** v0.17.7: every pose-kind slot in order -- the forms plus null for retired ones (slots never move). */
	private static final List<PortableForm> SLOTS = new ArrayList<>();
	/** v0.17.7: forms that only lend their clock / build / pose / prop to another system (never found by suit or item). */
	private static final java.util.Set<PortableForm> VISUAL = new java.util.HashSet<>();

	// v0.17.7 (user): the Mk VI briefcase, the Mk VII backpack and the Mk VIII thruster pack forms are gone. Their pose-kind
	// slots (0, 1, 2) stay reserved so the later forms keep their synced pose kinds; old packed items load as
	// item.RetiredSuitFormItem and turn back into their armour.
	static {
		retire(3);
	}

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
	// v0.17.7 (user): the Mk IX heat case form is gone too (its pose-kind slot 4 stays reserved).
	static {
		retire(1);
	}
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
		SLOTS.add(form);
		return form;
	}

	/** v0.17.7: reserve {@code n} pose-kind slots of removed forms (static init only), so later forms keep theirs. */
	private static void retire(int n) {
		for (int i = 0; i < n; i++) {
			SLOTS.add(null);
		}
	}

	/**
	 * v0.17.7 (user): appends a VISUAL-ONLY form (static init only, the order is part of the synced pose kinds). It gets a
	 * pose kind ({@link #poseKind}, {@link #byPoseKind}) and so the client build / pose / prop, but {@link #byId},
	 * {@link #byItem}, {@link #byStack} and {@link #all} never return it -- its suit keeps its own deploy / fold logic.
	 */
	public static PortableForm registerVisual(PortableForm form) {
		ALL.add(form);
		SLOTS.add(form);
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
		return POSE_BASE + 2 * SLOTS.indexOf(form) + (up ? 0 : 1);
	}

	/** The form a pose kind belongs to, or null. */
	public static PortableForm byPoseKind(int kind) {
		int i = (kind - POSE_BASE) / 2;
		return kind >= POSE_BASE && i < SLOTS.size() ? SLOTS.get(i) : null;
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
