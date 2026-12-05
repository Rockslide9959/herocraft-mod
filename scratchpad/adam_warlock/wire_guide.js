// node scratchpad/adam_warlock/wire_guide.js -- Adam Warlock's Guidebook chapter (after Space, so no index moves). CRLF-safe, idempotent.
'use strict';
const fs = require('fs');
const file = 'src/main/java/com/projecthero/mod/hero/guide/HeroPackGuide.java';
const raw = fs.readFileSync(file, 'utf8');
const crlf = raw.includes('\r\n');
let s = raw.replace(/\r\n/g, '\n');
let fails = 0;
function after(anchor, insert, marker) {
	if (s.includes(marker)) { console.log('skip', marker); return; }
	const at = s.indexOf(anchor);
	if (at < 0 || s.indexOf(anchor, at + 1) >= 0) { console.log('ANCHOR BAD', anchor.slice(0, 70)); fails++; return; }
	const end = s.indexOf('\n', at + anchor.length) + 1;
	s = s.slice(0, end) + insert + s.slice(end);
	console.log('ok', marker);
}
// controls + accessor, after Vision's accessor
after('\t\treturn chapters().get(CH_VISION);\n\t}\n', `
	/** v0.18.2 Adam Warlock: the chapter's control rows {key, ability id}; each shows {@code projecthero.adam_warlock.ability.<id>} and its {@code .desc}. */
	public static final String[][] ADAM_WARLOCK_CONTROLS = { { "2x Space", "flight" }, { "R", "quantum_blast" }, { "Hold Shift+R", "soul_beam" },
			{ "G", "cosmic_strike" }, { "Shift+G", "transmutation" }, { "Z", "cosmic_nova" }, { "Shift+Z", "judgement" }, { "X", "quantum_step" },
			{ "Shift+X", "quantum_portal" }, { "C", "telepathy" }, { "Shift+C", "soul_siphon" }, { "V", "awareness" }, { "Shift+V", "cocoon" } };

	/** Adam Warlock (v0.18.2). */
	public static Chapter adamWarlockChapter() {
		return chapters().get(adamWarlockChapterIndex());
	}
`, 'ADAM_WARLOCK_CONTROLS =');
// the chapter itself, after Space
after('\t\tout.add(spaceChapter());\n', `		// v0.18.2: Adam Warlock (adamWarlockChapterIndex), after Space so no index moves; filed under Marvel
		out.add(adamWarlockChapter(out));
`, 'out.add(adamWarlockChapter(out));');
// the index + builder, after spaceChapterIndex()
after('\tpublic static int spaceChapterIndex() {\n\t\treturn rebalanceChapterIndex() + 1;\n\t}\n', `
	/** v0.18.2: Adam Warlock's chapter (right after Space). */
	public static int adamWarlockChapterIndex() {
		return spaceChapterIndex() + 1;
	}

	/** v0.18.2 Adam Warlock (docs/ADAM_WARLOCK_DESIGN.md): the story ("Him"), the bars, the cocoon, the controls. */
	private static Chapter adamWarlockChapter(List<Chapter> built) {
		return chapter("projecthero.guide.adam_warlock", lines -> {
			lines.add(Component.translatable("projecthero.guide.adam_warlock.tier").withStyle(ChatFormatting.GOLD));
			para(lines, "projecthero.guide.adam_warlock.body");
			blank(lines);
			for (String section : ADAM_WARLOCK_SECTIONS) {
				head(lines, "projecthero.guide.adam_warlock." + section + "_head");
				para(lines, "projecthero.guide.adam_warlock." + section + "_text");
				blank(lines);
			}
			head(lines, "projecthero.guide.adam_warlock.controls");
			for (String[] row : ADAM_WARLOCK_CONTROLS) {
				lines.add(Component.literal(" " + row[0] + "  ").withStyle(ChatFormatting.GOLD)
						.append(Component.translatable("projecthero.adam_warlock.ability." + row[1]).withStyle(ChatFormatting.WHITE)));
				para(lines, "projecthero.adam_warlock.ability." + row[1] + ".desc");
			}
			blank(lines);
			head(lines, "projecthero.guide.adam_warlock.commands");
			para(lines, "projecthero.guide.adam_warlock.commands.body");
		});
	}

	/** v0.18.2: Adam Warlock's sections, in order (each a {@code _head} and a {@code _text} key). */
	public static final java.util.List<String> ADAM_WARLOCK_SECTIONS = java.util.List.of("him", "getting", "body", "energy", "strain", "cocoon");
`, 'public static int adamWarlockChapterIndex()');
// the icon
after('\t\tif (chapterIndex == spaceChapterIndex()) {\n\t\t\treturn "projecthero:space_helmet"; // v0.17.7\n\t\t}\n',
	'\t\tif (chapterIndex == adamWarlockChapterIndex()) {\n\t\t\treturn "projecthero:sovereign_birthing_pod"; // v0.18.2\n\t\t}\n',
	'chapterIndex == adamWarlockChapterIndex()');
// Marvel index link
after('\t\tlink(marvel, "projecthero.guide.vision", CH_VISION); // v0.17.3\n',
	'\t\tlink(marvel, "projecthero.guide.adam_warlock", adamWarlockChapterIndex()); // v0.18.2\n', '"projecthero.guide.adam_warlock", adamWarlockChapterIndex()');
fs.writeFileSync(file, crlf ? s.replace(/\n/g, '\r\n') : s);
if (fails) { console.log(fails + ' FAILED'); process.exit(1); }
