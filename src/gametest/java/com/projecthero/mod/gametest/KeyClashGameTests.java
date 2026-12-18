package com.projecthero.mod.gametest;

import java.util.List;

import com.projecthero.mod.hero.KeyClashRules;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/** v0.18.7: which vanilla keys Project Hero unbinds on first launch (the C / Save Toolbar Activator clash). */
public class KeyClashGameTests implements FabricGameTest {
	private static final List<String> OURS = List.of("key.keyboard.r", "key.keyboard.g", "key.keyboard.x", "key.keyboard.z",
			"key.keyboard.v", "key.keyboard.c", "key.keyboard.h", "key.keyboard.i", "key.keyboard.n", "key.keyboard.p",
			"key.keyboard.comma", "key.keyboard.b");

	@GameTest(template = EMPTY_STRUCTURE)
	public void vanillaDefaultsOnPowerKeysAreFreed(GameTestHelper helper) {
		helper.assertTrue(KeyClashRules.shouldFree(true, "key.keyboard.c", OURS), "Save Toolbar Activator on its default C must be freed");
		helper.assertTrue(KeyClashRules.shouldFree(true, "key.keyboard.x", OURS), "Load Toolbar Activator on its default X must be freed");
		helper.assertTrue(KeyClashRules.shouldFree(true, "key.keyboard.p", OURS), "Social Interactions on its default P must be freed");
		helper.succeed();
	}

	@GameTest(template = EMPTY_STRUCTURE)
	public void playerChoicesAndFreeKeysAreKept(GameTestHelper helper) {
		helper.assertFalse(KeyClashRules.shouldFree(false, "key.keyboard.c", OURS), "a key the player rebound is never touched");
		helper.assertFalse(KeyClashRules.shouldFree(true, "key.keyboard.k", OURS), "a default on a key no power uses stays");
		helper.assertFalse(KeyClashRules.shouldFree(true, KeyClashRules.UNBOUND, OURS), "an unbound key stays unbound");
		// the player moved ability 6 off C: C is free again, so Save Toolbar keeps it
		List<String> moved = OURS.stream().map(k -> k.equals("key.keyboard.c") ? "key.keyboard.j" : k).toList();
		helper.assertFalse(KeyClashRules.shouldFree(true, "key.keyboard.c", moved), "no clash once the power key moved");
		helper.succeed();
	}
}
