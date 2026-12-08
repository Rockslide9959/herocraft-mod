require('./edit.js');const fs=require('fs');
const M='src/main/java/com/projecthero/mod/',R='src/main/resources/';
const J=(f,o)=>fs.writeFileSync(f,JSON.stringify(o,null,2)+'\n');
// items, recipes
ed(M+'mutant/MutantMod.java',[['\t\tMutantAwakening.initialize();\n','\t\tMutantAwakening.initialize();\n\t\tXGene.initialize();\n\t\tMutants.register(new Mutants.Mutant(Wolverine.KEY, Wolverine::hasPower, p -> Wolverine.grant(p, false),\n\t\t\t\t(level, p) -> Wolverine.setClaws(p, true, true), 0xE8B23A)); // bone claws tear out of his fists\n'],['\t\tMutantAwakening.tick(player);\n','\t\tMutantAwakening.tick(player);\n\t\tXGene.tickSick(player);\n'],['import net.minecraft.server','import com.projecthero.mod.wolverine.Wolverine;\n\nimport net.minecraft.server']]);
J(R+'data/projecthero/recipe/dormant_x_gene.json',{type:'projecthero:x_gene',category:'misc'});
J(R+'data/projecthero/recipe/awakened_x_gene_smelting.json',{type:'minecraft:smelting',category:'misc',cookingtime:12000,experience:5,ingredient:{item:'projecthero:dormant_x_gene'},result:{id:'projecthero:awakened_x_gene',count:1}});
for(const n of ['dormant_x_gene','awakened_x_gene'])J(R+`assets/projecthero/models/item/${n}.json`,{parent:'minecraft:item/generated',textures:{layer0:'projecthero:item/'+n}});
fs.rmSync(R+'data/projecthero/recipe/bone_claw_serum.json');
ed(R+'data/projecthero/advancement/wolverine/bone_claws.json',[['"projecthero:bone_claw_serum"','"projecthero:awakened_x_gene"']]);
ed(M+'wolverine/item/WolverineItems.java',[['\t\toutput.accept(BONE_CLAW_SERUM);\n',''],['\tpublic static Item BONE_CLAW_SERUM;','\t/** Gone from crafting and the creative tab since the X-Gene (v0.18.2); registered so serums already crafted still work. */\n\tpublic static Item BONE_CLAW_SERUM;']]);
ed(M+'wolverine/item/BoneClawSerumItem.java',[['/** v0.18.2: the way to become Wolverine. Anyone can use it;','/** Can\'t be made any more (the X-Gene replaced it); serums already crafted still work. Anyone can use it;']]);
ed(M+'item/ModCreativeTab.java',[['com.projecthero.mod.adamwarlock.AdamWarlockPod.addToCreativeTab(output);','com.projecthero.mod.mutant.XGene.addToCreativeTab(output);\n\t\t\t\tcom.projecthero.mod.adamwarlock.AdamWarlockPod.addToCreativeTab(output);']]);
const JEI='src/client/java/com/projecthero/mod/client/compat/jei/ProjectHeroJeiPlugin.java';
ed(JEI,[['\t\tregistration.addItemStackInfo(new ItemStack(com.projecthero.mod.wolverine.item.WolverineItems.BONE_CLAW_SERUM),\n\t\t\t\tnet.minecraft.network.chat.Component.translatable("projecthero.jei.bone_claw_serum"));\n','\t\txGene(registration);\n'],
['\t/** v0.17.5: JEI info pages for Power Armour','\t/** v0.18.2: the Dormant X-Gene, a special recipe like the Super Soldier Serum above. */\n\tprivate static void xGene(IRecipeRegistration registration) {\n\t\tnet.minecraft.core.NonNullList<net.minecraft.world.item.crafting.Ingredient> in = net.minecraft.core.NonNullList.create();\n\t\tfor (java.util.List<ItemStack> slot : com.projecthero.mod.mutant.XGeneRecipe.displayIngredients()) {\n\t\t\tin.add(net.minecraft.world.item.crafting.Ingredient.of(slot.stream()));\n\t\t}\n\t\tItemStack dormant = new ItemStack(com.projecthero.mod.mutant.XGene.DORMANT);\n\t\tregistration.addRecipes(mezz.jei.api.constants.RecipeTypes.CRAFTING, java.util.List.of(\n\t\t\t\tnew net.minecraft.world.item.crafting.RecipeHolder<net.minecraft.world.item.crafting.CraftingRecipe>(ProjectHeroMod.id("jei/dormant_x_gene"),\n\t\t\t\t\t\tnew net.minecraft.world.item.crafting.ShapelessRecipe("", net.minecraft.world.item.crafting.CraftingBookCategory.MISC, dormant, in))));\n\t\tregistration.addItemStackInfo(dormant, net.minecraft.network.chat.Component.translatable("projecthero.jei.dormant_x_gene"));\n\t\tregistration.addItemStackInfo(new ItemStack(com.projecthero.mod.mutant.XGene.AWAKENED),\n\t\t\t\tnet.minecraft.network.chat.Component.translatable("projecthero.jei.awakened_x_gene"));\n\t}\n\n\t/** v0.17.5: JEI info pages for Power Armour']]);
// sentinels
ed(M+'sentinel/SentinelTargets.java',[['if (HeroTiers.hasExperimental(sp)) {','if (HeroTiers.hasExperimental(sp) || com.projecthero.mod.mutant.Mutants.isMutant(sp)) {'],['included), then any other','included -- or Rogue, Gambit or Wolverine), then any other']]);
// guidebook
const G=M+'hero/guide/HeroPackGuide.java';
ed(G,[
['\t\tout.set(rebalanceAt, rebalanceChapter(out));','\t\t// v0.18.2: the X-Gene (xGeneChapterIndex), after the Stands so no index moves; filed under Mutants. Mutant powers go after it.\n\t\tout.add(xGeneChapter());\n\t\tout.set(rebalanceAt, rebalanceChapter(out));'],
['\t\tDC("dc", 0xFF3A8CFF','\t\t/** v0.18.2 (user: "call the powers mutants"): the X-Gene, Rogue, Gambit and Wolverine. */\n\t\tMUTANTS("mutants", 0xFFFFC43A, "projecthero:awakened_x_gene"),\n\t\tDC("dc", 0xFF3A8CFF'],
['return this == MARVEL || this == DC','return this == MARVEL || this == MUTANTS || this == DC'],
['{ Category.MARVEL, Category.DC,','{ Category.MARVEL, Category.MUTANTS, Category.DC,'],
['\t\tlink(marvel, "projecthero.guide.wolverine", CH_WOLVERINE);\n',''],
['\t\tList<IndexEntry> marvel = map.get(Category.MARVEL);\n','\t\tList<IndexEntry> mutants = map.get(Category.MUTANTS); // v0.18.2\n\t\tlink(mutants, "projecthero.guide.x_gene", xGeneChapterIndex());\n\t\tlink(mutants, "projecthero.guide.wolverine", CH_WOLVERINE);\n\n\t\tList<IndexEntry> marvel = map.get(Category.MARVEL);\n'],
['ch == CH_COMBOS || ch == CH_MASTER_CONTROL) {\n\t\t\t\t\tcontinue;','ch == CH_COMBOS || ch == CH_MASTER_CONTROL\n\t\t\t\t\t\t|| ch == xGeneChapterIndex()) {\n\t\t\t\t\tcontinue;'],
['\t\tif (chapterIndex == spaceChapterIndex()) {\n','\t\tif (chapterIndex == xGeneChapterIndex()) {\n\t\t\treturn "projecthero:awakened_x_gene"; // v0.18.2\n\t\t}\n\t\tif (chapterIndex == spaceChapterIndex()) {\n'],
['\tpublic static Chapter symbioteChapter() {\n','\t/** v0.18.2: the X-Gene\'s chapter, right after the Stands. */\n\tpublic static int xGeneChapterIndex() {\n\t\treturn dinoChargeChapterIndex() + 1 + STANDS.size();\n\t}\n\n\tprivate static Chapter xGeneChapter() {\n\t\treturn chapter("projecthero.guide.x_gene", lines -> {\n\t\t\tpara(lines, "projecthero.guide.x_gene.body");\n\t\t\tfor (String section : List.of("dormant", "awakened", "pool", "sentinels")) {\n\t\t\t\tblank(lines);\n\t\t\t\thead(lines, "projecthero.guide.x_gene." + section);\n\t\t\t\tpara(lines, "projecthero.guide.x_gene." + section + ".body");\n\t\t\t}\n\t\t});\n\t}\n\n\tpublic static Chapter symbioteChapter() {\n'],
['v0.18.2 revamp: Bone Claw Serum, then','v0.18.2 revamp: the X-Gene, then'],
]);
ed(M+'command/WolverineCommand.java',[['Survival route: a Bone Claw Serum,','Survival route: the X-Gene,']]);
ed(M+'hero/power/p12/SuperRegenerationHandlers.java',[['(he comes from the Bone Claw Serum)','(he comes from the X-Gene)']]);
ed(M+'wolverine/Wolverine.java',[['it starts with the <b>Bone Claw Serum</b>','it starts with the <b>X-Gene</b>']]);
const P='projecthero.guide.';
lang({
 'item.projecthero.dormant_x_gene':'Dormant X-Gene','item.projecthero.dormant_x_gene.desc1':'Smelt it for 10 minutes to wake it up.','item.projecthero.dormant_x_gene.desc2':'Drunk early it works half the time. The other half makes you very sick.',
 'item.projecthero.awakened_x_gene':'Awakened X-Gene','item.projecthero.awakened_x_gene.desc1':'Drink it to become a random Mutant.','item.projecthero.awakened_x_gene.desc2':'Replaces your Primary power. Never gives the Mutant you already are.',
 'message.projecthero.x_gene.busy':'Your X-Gene is already waking up.','message.projecthero.x_gene.too_sick':'You\'re too sick to drink another one.','message.projecthero.x_gene.nothing':'There is no Mutant power left for you.','message.projecthero.x_gene.sick':'Your body rejects the X-Gene. You feel very sick.','message.projecthero.x_gene.awakened':'Your X-Gene has awakened',
 'projecthero.jei.dormant_x_gene':'Smelt it in a Furnace for 10 minutes to get the Awakened X-Gene. Drunk as it is, it works half the time; the other half you are very sick for a minute and get nothing.','projecthero.jei.awakened_x_gene':'Drink it to become a Mutant, picked at random. It replaces your Primary power and never gives the Mutant you already are.',
 [P+'category.mutants']:'Mutants',[P+'category.mutants.desc']:'The X-Gene and the powers it wakes up.',
 [P+'x_gene']:'The X-Gene',[P+'x_gene.body']:'Some people are born with powers asleep in their blood. The X-Gene wakes them up. Drink one and you become a Mutant. Which one is luck.',
 [P+'x_gene.dormant']:'Dormant X-Gene',[P+'x_gene.dormant.body']:'Craft it on a crafting table, in any order: a Potion of Regeneration, a Potion of Strength (longer and stronger ones work too), a Fermented Spider Eye, a Golden Apple and a Glass Bottle. You can drink it as it is. Half the time it works. The other half you are very sick for a minute and get no power. It is used up either way. The sickness never takes your last heart, and milk doesn\'t help.',
 [P+'x_gene.awakened']:'Awakened X-Gene',[P+'x_gene.awakened.body']:'Smelt a Dormant X-Gene in a Furnace for 10 minutes. This one always works. Your eyes glow, you double over, and the mutation bursts out. Nothing can hurt you while it happens.',
 [P+'x_gene.pool']:'Which Mutant?',[P+'x_gene.pool.body']:'Every Mutant in this section has the same chance. If you are already a Mutant you always get a different one, so drink another if you don\'t like what you got. Wolverine counts as the same Mutant with bone or adamantium claws. Like any hero power, it replaces your Primary power.',
 [P+'x_gene.sentinels']:'Sentinels',[P+'x_gene.sentinels.body']:'Sentinels hunt Mutants first, the same as anyone with a Mutation.',
 [P+'category.marvel.desc']:'Avengers, street heroes and cosmic champions.',
 [P+'wolverine.tier']:'Mutant - Primary Power - Bone claws, then adamantium',
 [P+'wolverine.step.prereq']:'1. Drink an X-Gene (see its page in this section). It wakes up a random Mutant; if it isn\'t Wolverine, drink another. You are now Wolverine with bone claws.',
 'advancement.projecthero.wolverine.bone_claws.description':'Grow bone claws',
 [P+'sentinel_purge.trigger.body']:'On Overworld nights, from day 3, the Sentinels may detect a player with powers. Mutants (Rogue, Gambit, Wolverine and the mutation powers) are found twice as often as other superhumans; ordinary players never are. Using a Trask Signal starts a purge on purpose. Everyone within 48 blocks is drawn in, and anyone who walks in later joins.',
 'item.projecthero.bone_claw_serum.desc1':'An old serum. Right-click to become Wolverine, with claws of bone.',
},['projecthero.jei.bone_claw_serum'],P+'wolverine.emergency.body');
// docs
ed('docs/WOLVERINE_REFERENCE.md',[['`bone_claw_serum` (bone blocks in the corners, ghast tears, golden apple in the middle) makes anyone','the X-Gene ([MUTANTS_REFERENCE.md](MUTANTS_REFERENCE.md)) makes anyone'],['1. Use a **Bone Claw Serum** (bone tier).','1. Drink an **X-Gene** until it gives Wolverine (bone tier; the Bone Claw Serum can no longer be made, old ones still work).']]);
ed('docs/HEROPACK_CONTENT_REFERENCE.md',[['from a Bone Claw Serum, then','from the X-Gene, then']]);
ed('docs/CURSEFORGE_DESCRIPTION.md',[['Use a **Bone Claw Serum** for claws of bone','A Mutant: drink an **X-Gene** until you wake up with claws of bone']]);
ed('docs/curseforge_description.html',[['A <strong>Primary</strong> power. Use a <strong>Bone Claw Serum</strong> (4 bone blocks, 4 ghast tears, a golden apple)\nfor claws of bone,','A <strong>Primary</strong> power and a Mutant. Drink an <strong>X-Gene</strong> until you wake up with claws of bone,']]);
