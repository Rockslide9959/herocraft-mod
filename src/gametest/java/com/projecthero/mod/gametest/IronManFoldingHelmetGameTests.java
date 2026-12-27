package com.projecthero.mod.gametest;

import static com.projecthero.mod.gametest.EraThreeTestKit.leave;
import static com.projecthero.mod.gametest.EraThreeTestKit.suited;
import static com.projecthero.mod.gametest.EraThreeTestKit.wear;

import com.projecthero.mod.ironman.IronManFaceplate;
import com.projecthero.mod.ironman.IronManFoldingHelmet;
import com.projecthero.mod.ironman.IronManHelmetFoldMesh;
import com.projecthero.mod.ironman.suit.EraThree;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;

/** v0.18.11 (user): H folds the whole helmet of a Mk X to XV behind the neck -- which suits, the timetable, and the shape's promises. */
public class IronManFoldingHelmetGameTests implements FabricGameTest {
	@GameTest(template = EMPTY_STRUCTURE)
	public void onlyMarkTenAndLaterFold(GameTestHelper h) {
		h.assertTrue(IronManFoldingHelmet.SUITS.containsAll(EraThree.SUITS) && IronManFoldingHelmet.folds("mark_8")
				&& IronManFoldingHelmet.SUITS.containsAll(com.projecthero.mod.ironman.suit.EraFour.SUITS)
				&& IronManFoldingHelmet.SUITS.size() == EraThree.SUITS.size() + com.projecthero.mod.ironman.suit.EraFour.SUITS.size() + 1, "both Hulkbusters, the Sentry Age and the nanotech suits, nothing else");
		h.assertFalse(IronManFoldingHelmet.folds("mark_9") || IronManFoldingHelmet.folds("mark_1") || IronManFoldingHelmet.folds(null), "the others keep their faceplate");
		h.succeed();
	}

	/** Under a second each way, back over the very same path, and one key press half way turns it round from where it is. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theFoldTakesUnderASecondAndReverses(GameTestHelper h) {
		float f = 0f;
		int n = 0;
		for (; f < 1f && n < 100; n++) {
			f = IronManFoldingHelmet.step(f, true);
		}
		h.assertTrue(n >= 16 && n <= 20, "0.8 to 1 s to fold, took ticks " + n);
		for (; f > 0f && n < 200; n++) {
			f = IronManFoldingHelmet.step(f, false);
		}
		h.assertTrue(n >= 32 && n <= 40 && f == 0f, "and the same shut again, ticks " + n);
		float half = 0f;
		for (int i = 0; i < 8; i++) {
			half = IronManFoldingHelmet.step(half, true);
		}
		float back = IronManFoldingHelmet.step(half, false);
		h.assertTrue(back < half && half - back < 0.07f, "turned round half way without a jump");
		h.succeed();
	}

	/** The order the user asked for: eyes, faceplate, bottom half, top half, lid; nothing ever runs backwards. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theBeatsComeInOrder(GameTestHelper h) {
		h.assertTrue(IronManFoldingHelmet.eyes(IronManFoldingHelmet.STILL) == 0f && IronManFoldingHelmet.unseal(IronManFoldingHelmet.STILL) == 0f,
				"the eyes are out before anything moves");
		h.assertTrue(IronManFoldingHelmet.eyes(0f) == 1f, "and last back on");
		float plate = 0f, jaw = 0f, roll = 0f;
		for (int i = 0; i <= 200; i++) {
			float f = i / 200f, a = IronManFoldingHelmet.faceplate(f), b = IronManFoldingHelmet.jaw(f), c = IronManFoldingHelmet.roll(f);
			h.assertTrue(a >= plate && b >= jaw && c >= roll, "no beat runs back at " + f);
			h.assertTrue(a >= b && b >= c, "faceplate, then the bottom half, then the top at " + f);
			h.assertTrue(c < 1f || a == 1f, "the plate rides the crown at " + f);
			plate = a;
			jaw = b;
			roll = c;
		}
		for (int layer = 0; layer < 8; layer++) {
			h.assertTrue(IronManFoldingHelmet.tuck(1f, layer) == 1f && IronManFoldingHelmet.tuck(0f, layer) == 0f, "slice " + layer + " is packed at the end");
		}
		h.assertTrue(plate == 1f && jaw == 1f && roll == 1f && IronManFoldingHelmet.lid(1f) == 1f && IronManFoldingHelmet.housing(1f) == 1f, "all home");
		h.succeed();
	}

	/** The slices make up the whole helmet with no hole, and on the way back none goes through the head, whichever way it looks. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void noHolesAndNeverThroughTheHead(GameTestHelper h) {
		h.assertTrue(IronManHelmetFoldMesh.coverageFaults() == 0, "holes in the shut helmet: " + IronManHelmetFoldMesh.coverageFaults());
		for (float yaw : new float[] { 0f, 40f, -40f }) {
			for (int i = 1; i <= 40; i++) {
				float deep = IronManHelmetFoldMesh.deepestInHead(i / 40f, yaw);
				h.assertTrue(deep < 0.05f, "a slice is " + deep + " px inside the head at " + i / 40f + ", turned " + yaw);
			}
		}
		h.succeed();
	}

	/** The open helmet is still the open faceplate to the rest of the game: H flips it, a punch shuts it, taking the helmet off clears it. */
	@GameTest(template = EMPTY_STRUCTURE)
	public void theStateIsStillTheFaceplates(GameTestHelper h) {
		ServerPlayer p = suited(h, "mark_11");
		var zombie = h.spawnWithNoFreeWill(EntityType.ZOMBIE, 5, 2, 5);
		for (String id : IronManFoldingHelmet.SUITS) {
			wear(p, id);
			h.assertTrue(IronManFaceplate.folds(p) && !IronManFaceplate.isOpen(p), id + ": shut to begin with");
			h.assertTrue(IronManFaceplate.toggle(p) && IronManFaceplate.isOpen(p), id + ": H opens it");
			h.assertTrue(IronManFaceplate.toggle(p) && !IronManFaceplate.isOpen(p), id + ": H shuts it");
			IronManFaceplate.toggle(p);
			h.assertTrue(IronManFaceplate.onMeleeHit(p, zombie) && !IronManFaceplate.isOpen(p), id + ": a punch shuts it");
		}
		IronManFaceplate.toggle(p);
		for (var slot : EraThreeTestKit.SLOTS) {
			p.setItemSlot(slot, net.minecraft.world.item.ItemStack.EMPTY);
		}
		IronManFaceplate.reconcile(p);
		h.assertFalse(IronManFaceplate.isOpen(p) || IronManFaceplate.folds(p), "no helmet, nothing open");
		leave(h, p);
		h.succeed();
	}
}
