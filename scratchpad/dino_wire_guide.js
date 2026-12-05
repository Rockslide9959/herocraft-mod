const fs = require('fs');
const f = 'src/main/java/com/projecthero/mod/hero/guide/HeroPackGuide.java';
let s = fs.readFileSync(f, 'utf8'); const crlf = s.includes('\r\n'); s = s.replace(/\r\n/g, '\n');
const rep = (a, b) => { if (!s.includes(a)) { console.log('MISS', a.slice(0, 70)); return; } s = s.replace(a, b); };
rep('-> CH_DINO_CHARGE; // v0.18.2: one chapter for the team', '-> dinoChargeChapterIndex(); // v0.18.2: one chapter for the team');
rep(`		out.add(spaceChapter());`, `		out.add(spaceChapter());
		// v0.18.2: Power Rangers Dino Charge (dinoChargeChapterIndex), after Space so no index moves
		out.add(dinoChargeChapter());`);
rep(`		if (chapterIndex == spaceChapterIndex()) {
			return "projecthero:space_helmet"; // v0.17.7
		}`, `		if (chapterIndex == spaceChapterIndex()) {
			return "projecthero:space_helmet"; // v0.17.7
		}
		if (chapterIndex == dinoChargeChapterIndex()) {
			return "projecthero:red_energem"; // v0.18.2
		}`);
rep(`		link(miraculous, "projecthero.guide.ryuko", CH_RYUKO); // v0.17.3
`, `		link(miraculous, "projecthero.guide.ryuko", CH_RYUKO); // v0.17.3
		link(miraculous, "projecthero.guide.dino_charge", dinoChargeChapterIndex()); // v0.18.2: the Rangers ride the Miraculous core
`);
rep(`	public static int spaceChapterIndex() {
		return rebalanceChapterIndex() + 1;
	}
`, `	public static int spaceChapterIndex() {
		return rebalanceChapterIndex() + 1;
	}

	/** v0.18.2: the Power Rangers Dino Charge chapter (right after Space). */
	public static int dinoChargeChapterIndex() {
		return spaceChapterIndex() + 1;
	}

	/** v0.18.2: the Dino Charge chapter's shared sections, in order (heading key + {@code .body}). */
	public static final java.util.List<String> DINO_CHARGE_SECTIONS = java.util.List.of("team", "temple", "trial_resonance", "trial_quest",
			"morph", "countdown", "recharge", "super_charge", "zord_strike", "team_bond", "passives");

	/**
	 * v0.18.2: Power Rangers Dino Charge (docs/DINO_CHARGE_DESIGN.md) -- the temple, the Energem Trial, morphing, the Charger, Super
	 * Charge, Team Bond, then each Ranger's controls from the kit's {@code idsOf}.
	 */
	private static Chapter dinoChargeChapter() {
		return chapter("projecthero.guide.dino_charge", lines -> {
			lines.add(Component.translatable("projecthero.guide.dino_charge.tier").withStyle(ChatFormatting.GOLD));
			para(lines, "projecthero.guide.dino_charge.body");
			blank(lines);
			for (String section : DINO_CHARGE_SECTIONS) {
				head(lines, "projecthero.guide.dino_charge." + section);
				para(lines, "projecthero.guide.dino_charge." + section + ".body");
				blank(lines);
			}
			com.projecthero.mod.hero.AbilitySlot[] slots = { com.projecthero.mod.hero.AbilitySlot.SLOT_1, com.projecthero.mod.hero.AbilitySlot.SLOT_2,
					com.projecthero.mod.hero.AbilitySlot.SLOT_3, com.projecthero.mod.hero.AbilitySlot.SLOT_4,
					com.projecthero.mod.hero.AbilitySlot.SLOT_5, com.projecthero.mod.hero.AbilitySlot.SLOT_6 };
			for (com.projecthero.mod.miraculous.Kwami k : com.projecthero.mod.miraculous.Kwami.values()) {
				if (!k.ranger()) {
					continue;
				}
				head(lines, "projecthero.guide.dino_charge.controls." + k.heroKey);
				com.projecthero.mod.miraculous.KwamiKit kit = com.projecthero.mod.miraculous.MiraculousKits.of(k);
				for (int i = 0; i < slots.length; i++) {
					String[] ids = kit.idsOf(slots[i]);
					for (int j = 0; j < Math.min(2, ids.length); j++) {
						lines.add(Component.literal(" " + SLOT_LABELS[i][j] + "  ").withStyle(ChatFormatting.GOLD)
								.append(Component.translatable("projecthero.miraculous.ability." + ids[j]).withStyle(ChatFormatting.WHITE)));
						para(lines, "projecthero.miraculous.ability." + ids[j] + ".desc");
					}
				}
				blank(lines);
			}
			head(lines, "projecthero.guide.dino_charge.commands");
			para(lines, "projecthero.guide.dino_charge.commands.body");
		});
	}
`);
fs.writeFileSync(f, crlf ? s.replace(/\n/g, '\r\n') : s);
const t = 'src/gametest/java/com/projecthero/mod/gametest/HeroPackGameTests.java';
let u = fs.readFileSync(t, 'utf8');
if (!u.includes('chapters.size() == 83 + Powers.enabled().size(), //')) console.log('MISS test'); 
u = u.replace('chapters.size() == 83 + Powers.enabled().size(), //', 'chapters.size() == 84 + Powers.enabled().size(), // v0.18.2: + Dino Charge (last);');
fs.writeFileSync(t, u); console.log('done');
