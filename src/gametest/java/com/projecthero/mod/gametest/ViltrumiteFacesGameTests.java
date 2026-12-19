package com.projecthero.mod.gametest;

import com.projecthero.mod.viltrumite.ViltrumiteEntity;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/** v0.18.8 Viltrumite faces: the pool is complete (men first, then women) and a squad never repeats a face while one is free. */
public class ViltrumiteFacesGameTests implements FabricGameTest {
	@GameTest(template = EMPTY_STRUCTURE)
	public void everyFaceShips(GameTestHelper helper) {
		helper.assertTrue(ViltrumiteEntity.MEN >= 8 && ViltrumiteEntity.VARIANTS - ViltrumiteEntity.MEN >= 6, "at least 8 men and 6 women");
		for (int i = 0; i < ViltrumiteEntity.VARIANTS; i++) {
			String p = "/assets/projecthero/textures/entity/viltrumite/viltrumite_" + i + ".png";
			helper.assertTrue(ViltrumiteEntity.class.getResource(p) != null, "missing " + p);
			helper.assertTrue(ViltrumiteEntity.isWoman(i) == (i >= ViltrumiteEntity.MEN), "men first, then women: " + i);
		}
		helper.assertTrue(ViltrumiteEntity.class.getResource("/assets/projecthero/textures/entity/viltrumite/viltrumite_" + ViltrumiteEntity.VARIANTS + ".png") == null,
				"no stale face past the pool");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void squadFacesAreDistinct(GameTestHelper helper) {
		boolean[] used = new boolean[ViltrumiteEntity.VARIANTS];
		for (int i = 0; i < ViltrumiteEntity.VARIANTS; i++) {
			int f = ViltrumiteEntity.freeFace(used, 3, i * 7);
			helper.assertTrue(!used[f], "face " + f + " picked twice while others were free");
			used[f] = true;
		}
		helper.assertTrue(ViltrumiteEntity.freeFace(used, 5, 1) == 5, "all taken: keeps its own face");
		helper.succeed();
	}
}
