const F='src/main/java/com/projecthero/mod/ironman/fabricator/FabricatorRecipes.java';
module.exports=[
[F,`new FabricationRecipe(r.id(), List.copyOf(inputs), r.time(), r.result(), r.requiredTechLevel(), r.requiredBlueprint())`,`new FabricationRecipe(r.id(), List.copyOf(inputs), r.timeTicks(), r.result(), r.requiredTechLevel(), r.marksBuilt())`],
[F,`// v0.16.1: HULKBUSTER (v0.16.7: Hulkbuster I Bruiser)
`,`// v0.16.1: HULKBUSTER (v0.16.7: Hulkbuster I Bruiser)
		if (!com.projecthero.mod.ironman.suit.EraThree.hidden()) {
			eraThreeSet("mark_11", 8, IronManItems.HYDRAULIC_FRAME); // v0.18.11: Mk XI SENTINEL
		}
`]];
