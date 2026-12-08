const fs = require('fs'), ed = require('./ed.js');
const D = 'src/main/resources/data/projecthero/advancement/wolverine/'; fs.mkdirSync(D, { recursive: true });
const adv = (id, icon, parent, frame) => fs.writeFileSync(D + id + '.json', JSON.stringify({ ...(parent ? { parent } : {}), display: { icon: { id: icon }, title: { translate: `advancement.projecthero.wolverine.${id}.title` }, description: { translate: `advancement.projecthero.wolverine.${id}.description` }, frame, show_toast: true, announce_to_chat: true, hidden: false, ...(parent ? {} : { background: 'minecraft:textures/block/bone_block_side.png' }) }, criteria: { code_trigger: { trigger: 'minecraft:impossible' } }, requirements: [['code_trigger']] }, null, 2) + '\n');
adv('bone_claws', 'projecthero:bone_claw_serum', null, 'task'); adv('adamantium', 'projecthero:adamantium_chamber', 'projecthero:wolverine/bone_claws', 'challenge');
const J = 'src/main/java/com/projecthero/mod/';
ed(J + 'wolverine/Wolverine.java', [['		transformationFx(player, adamantium);\n', '		transformationFx(player, adamantium);\n		if (!adamantium) {\n			com.projecthero.mod.event.curse.GraveboundCurse.award(player, "wolverine/bone_claws");\n		}\n']]);
ed(J + 'wolverine/chamber/AdamantiumChamber.java', [['		WolverineRuns.bond(player);\n', '		WolverineRuns.bond(player);\n		com.projecthero.mod.event.curse.GraveboundCurse.award(player, "wolverine/bone_claws");\n		com.projecthero.mod.event.curse.GraveboundCurse.award(player, "wolverine/adamantium");\n']]);
ed(J + 'hero/power/p12/SuperRegenerationHandlers.java', [[' {@code power_12_super_regeneration}\n * -- Wolverine ascends from this power via the Adamantium Serum, so the key is load-bearing.', ' {@code power_12_super_regeneration}.\n * v0.18.2: it no longer leads to Wolverine (he comes from the Bone Claw Serum).']]);
ed(J + 'hero/PowerGrants.java', [["including each hero's prerequisites (Spider-Man's Spider Adhesion,\n * Wolverine's Super Regeneration)", "including each hero's prerequisites (Spider-Man's Spider Adhesion)"]]);
ed('src/client/java/com/projecthero/mod/client/compat/jei/ProjectHeroJeiPlugin.java', [['		// v0.17.5: the villain-hideout artifacts and the core\n', `		// v0.18.2: Wolverine -- bone claws first, then the chamber
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.wolverine.item.WolverineItems.BONE_CLAW_SERUM),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.bone_claw_serum"));
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.wolverine.item.WolverineItems.ADAMANTIUM_SERUM),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.liquid_adamantium"));
		registration.addItemStackInfo(new ItemStack(com.projecthero.mod.wolverine.chamber.AdamantiumChamber.ITEM),
				net.minecraft.network.chat.Component.translatable("projecthero.jei.adamantium_chamber"));
		// v0.17.5: the villain-hideout artifacts and the core
`]]);
ed('docs/ABILITIES_LIST.md', [['- **Wolverine** (13): Claw Slash, Rising Uppercut, Cross Slash, Whirlwind, Claw Dash, Pounce, Berserker Plunge, Adamantium Execution, Frenzy, Bleed Flurry, Berserker Rage, Feral Roar, Sniff', '- **Wolverine** (15): Claw Rush, Rising Uppercut, Impale, Whirlwind, Claw Dash, Pounce, Berserker Barrage, Adamantium Execution, Frenzy, Bleed Flurry, Berserker Rage, Feral Roar, Sniff, Focus, Scent Track']]);
ed('docs/HEROPACK_CONTENT_REFERENCE.md', [['- **Wolverine** — Hero-Tier ascension of Super Regeneration;', '- **Wolverine** — Hero-Tier power from a Bone Claw Serum, then adamantium from the Adamantium Chamber (v0.18.2);']]);
ed('docs/CURSEFORGE_DESCRIPTION.md', [['The ascension of **Super Regeneration**: drink an **Adamantium Serum**.', 'Use a **Bone Claw Serum** for claws of bone, then step into the **Adamantium Chamber** and survive it to turn them to metal.'],
['Claw Slash, Cross Slash, a dragging Claw Dash, **Berserker Rage**, Frenzy and the charged\n  **Adamantium Execution**.', 'Claw Rush, Impale, a dragging Claw Dash, Berserker Barrage, Frenzy, **Berserker Rage** and the\n  charged **Adamantium Execution**. Hold **N** to Focus and heal faster, **Shift+N** to follow a scent.']]);
