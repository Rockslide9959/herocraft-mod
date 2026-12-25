package com.projecthero.mod.ironman.suit;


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
	// v0.18.11 (user: "the suitcase suitups and suitdowns can be changed please and made better according to the video"): each way
	// has its own timetable now (AttacheFilm): the case opens on the floor and the suit is pulled up out of it, and it is taken off
	// in its own order. The armour is not built texel by texel any more -- the client opens and closes it in plates
	// (client IronManPlates) over a silver inner frame.

	/** Unfold (right-click the case): {@link AttacheFilm}, the up timetable. */
	public static final PortableForm MK3_ATTACHE_UNFOLD = registerVisual(new PortableForm("mark_iii",
			() -> IronManItems.STARK_ATTACHE, PortableForm.Place.HAND, PortableForm.Place.FLOOR, AttacheFilm.upBeats(),
			AttacheFilm.upStages(), PortableForm.Direction.CHEST_OUT, "mk3_attache_unfold", AttacheFilm.upPoses()));

	/**
	 * Fold (Shift+C held for the fold hold, then it runs by itself): {@link AttacheFilm}, the down timetable. The framework plays a
	 * fold's frames backwards, so its tables are written on {@code total - age}.
	 */
	public static final PortableForm MK3_ATTACHE_FOLD = registerVisual(new PortableForm("mark_iii",
			() -> IronManItems.STARK_ATTACHE, PortableForm.Place.HAND, PortableForm.Place.FLOOR, AttacheFilm.downBeats(),
			AttacheFilm.downStages(), PortableForm.Direction.CHEST_OUT, "mk3_attache_fold", AttacheFilm.downPoses()));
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
