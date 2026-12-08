const fs = require('fs'), ed = require('./ed.js'), T = 'src/gametest/java/com/projecthero/mod/gametest/';
ed(T + 'WolverineGameTests.java', [
[`		ExperimentalPowers.grant(p, Powers.byKey(Wolverine.SUPER_REGENERATION_KEY));
		Wolverine.ascendFromSuperRegeneration(p);
		return p;`, `		Wolverine.grant(p, true);
		return p;`],
[/	@GameTest\(template = EMPTY_STRUCTURE\)\n	public void wolverineRequiresSuperRegeneration[\s\S]*?\n	\}\n\n/, ''],
[/	@GameTest\(template = EMPTY_STRUCTURE\)\n	public void slotRoutingAndCooldownGate[\s\S]*?\n	\}\n\n/, ''],
['ExperimentalPowers.grant(p, Powers.byKey(Wolverine.SUPER_REGENERATION_KEY));', 'ExperimentalPowers.grant(p, Powers.byKey("power_12_super_regeneration"));'],
['deathSurgeFiresOnEveryLethalHitAndCosts30', 'deathSurgeFiresOnEveryLethalHitAndCosts80Then120'],
['HEAL_POOL_MAX - 30.0f)) < 1e-3f, "costs 30 Healing', 'HEAL_POOL_MAX - 80.0f)) < 1e-3f, "costs 80 Healing'],
['HEAL_POOL_MAX - 60.0f)) < 1e-3f, "another 30,', 'HEAL_POOL_MAX - 200.0f)) < 1e-3f, "120 more before the skin is back,'],
['deathSurgeNeeds30HealingFactorOrHeDies', 'deathSurgeNeeds80HealingFactorOrHeDies'],
['setPool(p, 29.5f);', 'setPool(p, 79.5f);'], ['with less than 30 Healing', 'with less than 80 Healing'], ['st.healPool == 29.5f', 'st.healPool == 79.5f'],
['setPool(p, 30.0f);', 'setPool(p, 80.0f);'], ['exactly 30 is enough', 'exactly 80 is enough'], ['"fires at 30"', '"fires at 80"'],
['setPool(p, 0.0f); // no healing factor: his health stays where the test puts it', 'setPool(p, 0.0f); // no healing factor: his health stays where the test puts it (v0.18.2: skin needs some, so the full-HP steps get it back)'],
[`		p.setHealth(max);
		surgeSteps(p, 20); // 100`, `		p.setHealth(max);
		surgeSteps(p, 4);
		helper.assertTrue(Wolverine.state(p).skinRecovery == 0.0f, "v0.18.2: with the Healing Factor empty the skin waits");
		setPool(p, 40.0f);
		surgeSteps(p, 20); // 100`],
[`"full HP: 25% after 5 s, has " + Wolverine.state(p).skinRecovery);
`, `"full HP: 25% after 5 s, has " + Wolverine.state(p).skinRecovery);
		helper.assertTrue(Math.abs(Wolverine.state(p).healPool - 30.0f) < 0.01f, "5 s of skin cost 10, has " + Wolverine.state(p).healPool);
		setPool(p, 0.0f);
`],
[`		p.setHealth(max);
		surgeSteps(p, 19);`, `		p.setHealth(max);
		setPool(p, 30.5f);
		surgeSteps(p, 19);`],
[`		helper.assertTrue(Wolverine.abilityReady(p, WolverineAbilities.SLASH), "Claw Slash's`, `		helper.assertTrue(Wolverine.abilityReady(p, WolverineAbilities.RUSH), "Claw Rush's`],
[`WolverineAbilities.CROSS), "Cross Slash's`, `WolverineAbilities.IMPALE), "Impale's`],
[/	@GameTest\(template = EMPTY_STRUCTURE\)\n	public void zIsBerserkerPlunge[\s\S]*?\n	\}\n\n/, ''],
]);
let s = fs.readFileSync(T + 'WolverineGameTests.java', 'utf8'); if (!/HeroTiers\./.test(s)) s = s.replace(/import com\.projecthero\.mod\.hero\.HeroTiers;\r?\n/, ''); fs.writeFileSync(T + 'WolverineGameTests.java', s.replace('(v0.12.1): the Super Regeneration prerequisite, the state', '(v0.12.1; tiers, new moves, healing costs and the chamber: {@code WolverineRevampGameTests}): the state'));
ed(T + 'SuperRegenerationV0145GameTests.java', [[`com.projecthero.mod.wolverine.Wolverine.hasSuperRegeneration(p),
				"the Wolverine ascension prerequisite still reads this power");`, `ExperimentalPowers.owns(p, KEY), "still owned");`]]);
ed('src/gametest/resources/fabric.mod.json', [['      "com.projecthero.mod.gametest.WolverineGameTests",\n', '      "com.projecthero.mod.gametest.WolverineGameTests",\n      "com.projecthero.mod.gametest.WolverineRevampGameTests",\n']]);
ed('docs/curseforge_description.html', [[/<p>A <strong>Primary<\/strong> power &mdash; the <strong>ascension of Super Regeneration<\/strong>[\s\S]*?as Wolverine\.<\/p>/, `<p>A <strong>Primary</strong> power. Use a <strong>Bone Claw Serum</strong> (4 bone blocks, 4 ghast tears, a golden apple)
for claws of bone, then step into an <strong>Adamantium Chamber</strong> with a <strong>Liquid Adamantium</strong> and survive it
to turn them to metal.</p>`],
[/  <li><strong>Healing factor:<\/strong> 4 HP\/s[\s\S]*?60 s cooldown\)\.<\/li>/, `  <li><strong>Healing factor:</strong> 6 HP/s paid from a 250-point bar, and a <strong>Death Surge</strong> that brings you back
  from a lethal hit while the bar can pay for it.</li>`],
[/  <li><strong>Abilities:<\/strong> <strong>R<\/strong> Claw Slash[\s\S]*?Adamantium Execution\.<\/li>/, `  <li><strong>Abilities:</strong> <strong>R</strong> Claw Rush &middot; <strong>G</strong> Impale &middot; <strong>X</strong> Claw Dash
  &middot; <strong>Z</strong> Berserker Barrage &middot; <strong>V</strong> Frenzy &middot; <strong>C</strong> Berserker Rage, and a second move
  on Shift for each. <strong>N</strong> sniffs, held it heals you faster, with Shift it follows a scent.</li>`]]);
