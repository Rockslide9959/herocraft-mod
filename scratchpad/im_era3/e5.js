const G='src/gametest/java/com/projecthero/mod/gametest/', T='com.projecthero.mod.ironman.suit.EraThree';
module.exports=[
[G+'HeroPackGameTests.java',`IronManSuits.all().size() == 10,`,`IronManSuits.all().size() == 10 + ${T}.SUITS.size(), // v0.18.11: + Era III;`],
[G+'IronManComicV0161GameTests.java',`"mark_9", "mark_8" }; // v0.16.7: + the Era II Mk IX Inferno`,`"mark_9", "mark_8", "mark_11" }; // v0.18.11: + the Era III Mk XI // v0.16.7: + the Era II Mk IX Inferno`],
[G+'IronManComicV0161GameTests.java',`1400, 1500, 1500 };`,`1400, 1500, 1500, 2000 };`],
[G+'IronManEquipMeleeV0177GameTests.java',`"mark_6", "mark_vii", "mark_9", "mark_8" };
		float[] melee = { 6, 6, 7, 6, 6, 8, 9, 7, 7, 24 };`,`"mark_6", "mark_vii", "mark_9", "mark_8", "mark_11" };
		float[] melee = { 6, 6, 7, 6, 6, 8, 9, 7, 7, 24, 9 }; // v0.18.11: + the Mk XI Sentinel`],
[G+'IronManEraOneArmourGameTests.java',`			"mark_9", "mark_8" };`,`			"mark_9", "mark_8", "mark_11" }; // v0.18.11: + the Mk XI Sentinel`],
[G+'IronManEraOneArmourGameTests.java',`{ 4, 9, 7, 4 }, { 3, 8, 6, 3 } };`,`{ 4, 9, 7, 4 }, { 3, 8, 6, 3 }, { 5, 9, 8, 4 } };`],
[G+'IronManEraOneArmourGameTests.java',`4.5f, 2f };`,`4.5f, 2f, 5f };`],
[G+'IronManEraOneArmourGameTests.java',`1, 1, 2, 0 };`,`1, 1, 2, 0, 2 };`],
[G+'IronManEraOneArmourGameTests.java',`1400f, 1500f, 1500f };`,`1400f, 1500f, 1500f, 2000f };`],
[G+'IronManEraOneCoreGameTests.java',`				"mark_2", "mark_6", "mark_vii", "mark_9", "mark_8")), "the Era I order`,`				"mark_2", "mark_6", "mark_vii", "mark_9", "mark_8", "mark_11")), "the Era I order`],
[G+'IronManEraOneCoreGameTests.java',`				"mark_6", "mark_vii", "mark_9", "mark_8")), "the Fabricator`,`				"mark_6", "mark_vii", "mark_9", "mark_8", "mark_11")), "the Fabricator`],
[G+'IronManMark8V0159GameTests.java',`IronManItems.MARK_ORDER.get(IronManItems.MARK_ORDER.size() - 1).equals(M8), "the Mark 8 ends the track"`,`IronManItems.MARK_ORDER.get(9).equals(M8), "the Mark 8 ends Era II (v0.18.11: Era III follows it)"`],
[G+'StarkWorkbenchGameTests.java',`StarkWorkbench.eraSuits(3).isEmpty(), "Era III is not live yet"`,`StarkWorkbench.eraSuits(3).equals(${T}.SUITS), "Era III lists the Sentry Age suits (v0.18.11)"`],
[G+'IronManRecipeCostV01421GameTests.java',`"mark_9".equals(suit) ? 185 : 160;`,`"mark_9".equals(suit) ? 185
					: ${T}.is(suit) ? 260 : 160; // v0.18.11: Era III costs a netherite ingot and an echo shard more`],
[G+'IronManMicroRepeaterGameTests.java',`"mark_2", "mark_6", "mark_vii", "mark_9" }) {
			h.assertTrue(IronManSuits.byId(id) != null`,`"mark_2", "mark_6", "mark_vii", "mark_9", "mark_11" }) {
			h.assertTrue(IronManSuits.byId(id) != null`],
];
