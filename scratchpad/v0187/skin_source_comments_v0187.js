// v0.18.7: writes the borrowed-skin source URLs (scratchpad/v0187/skin_sources_v0187.tsv) as a comment above each place the
// textures are registered, and as a "Skins" section in each dungeon's reference doc. CRLF-safe; run once.
const fs = require('fs');
const src = {};
for (const l of fs.readFileSync('scratchpad/v0187/skin_sources_v0187.tsv', 'utf8').split(/\r?\n/)) {
	const [t, u] = l.split('\t');
	if (u) src[t] = u;
}
const M = 'src/main/java/com/projecthero/mod/', C = 'src/client/java/com/projecthero/mod/client/';
const spots = [
	[M + 'atlantis/entity/AtlanteanSoldier.java', /^(\s*)public enum Skin \{/m, 'atlantis/'],
	[M + 'leviathan/entity/DrownedCultist.java', /^(\s*)public enum Kind \{/m, 'leviathan/'],
	[M + 'abyssalrig/entity/RigDiver.java', /^(\s*)public enum Kind \{/m, 'abyssal_rig/diver'],
	[M + 'abyssalrig/entity/RigMutant.java', /^(\s*)public static final ResourceLocation ANGLER =/m, 'abyssal_rig/mutant'],
	[C + 'ghostgalleon/GhostRenderer.java', /^(\s*)static final ResourceLocation\[\] PIRATE = /m, 'ghost_galleon/'],
	[C + 'coraltemple/CoralTempleClient.java', /^(\s*)private static final Map<TideCultist\.Kind, ResourceLocation> SKINS/m, 'coral_temple/cultist'],
	[C + 'coraltemple/CoralTempleClient.java', /^(\s*)private static final ResourceLocation SKIN = ProjectHeroMod\.id\("textures\/entity\/coral_temple\/tide_priestess/m, 'coral_temple/tide_priestess'],
	[C + 'subpen/DrownedSailorRenderer.java', /^(\s*)public static final ResourceLocation TEXTURE = /m, 'sub_pen/'],
	[M + 'syndicate/entity/SyndicateSkin.java', /^(\s*)\/\*\* v0\.18\.7 Sunken Submarine Pen: a salvage mercenary/m, 'syndicate/sub_pen/'],
	[M + 'hellgate/entity/HellMob.java', /^(\s*)public enum Skin \{/m, 'hellgate/'],
	[C + 'prison/PrisonMobRenderer.java', /^(\s*)private static final ResourceLocation\[\] CONVICTS = /m, 'prison/', t => !/ironjaw|livewire|mesmera|subject_zero/.test(t)],
	[C + 'prison/PrisonBossRenderer.java', /^(\s*)public class PrisonBossRenderer/m, 'prison/', t => /ironjaw|livewire|mesmera|subject_zero/.test(t)],
	[M + 'kree/entity/KreeSoldier.java', /^(\s*)public enum Skin \{/m, 'kree/'],
];
for (const [file, re, prefix, filt] of spots) {
	let s = fs.readFileSync(file, 'utf8');
	const eol = s.includes('\r\n') ? '\r\n' : '\n';
	const m = s.match(re);
	if (!m) throw new Error('anchor not found in ' + file);
	const ind = m[1];
	const lines = Object.entries(src).filter(([t]) => t.startsWith(prefix) && (!filt || filt(t)));
	const c = [ind + '// v0.18.7 borrowed skins (The Skindex, shipped publicly like every other skin; the _glow layers are made from them):']
		.concat(lines.map(([t, u]) => ind + '//   textures/entity/' + t + ' <- ' + u)).join(eol) + eol;
	s = s.slice(0, m.index) + c + s.slice(m.index);
	fs.writeFileSync(file, s);
	console.log(file, lines.length);
}
const docs = { 'SUNKEN_CITY_REFERENCE.md': ['atlantis/'], 'LEVIATHAN_GRAVEYARD_REFERENCE.md': ['leviathan/'], 'ABYSSAL_RIG_REFERENCE.md': ['abyssal_rig/'],
	'GHOST_GALLEON_DESIGN.md': ['ghost_galleon/'], 'CORAL_TEMPLE_REFERENCE.md': ['coral_temple/'], 'SUB_PEN_REFERENCE.md': ['sub_pen/', 'syndicate/sub_pen/'],
	'HELL_GATE_REFERENCE.md': ['hellgate/'], 'SUPERVILLAIN_PRISON_REFERENCE.md': ['prison/'], 'KREE_WARSHIP_REFERENCE.md': ['kree/'] };
for (const [doc, pre] of Object.entries(docs)) {
	const f = 'docs/' + doc;
	let s = fs.readFileSync(f, 'utf8');
	const eol = s.includes('\r\n') ? '\r\n' : '\n';
	const rows = Object.entries(src).filter(([t]) => pre.some(p => t.startsWith(p)));
	const sec = ['', '## Skins (v0.18.7 retexture)', '',
		'The player-model mobs wear hand-made skins borrowed from The Skindex (they ship publicly, like every borrowed skin).',
		'Slim-armed skins on a wide model had their arms widened; `_glow` layers are built from each skin\'s bright head pixels',
		'(`scratchpad/v0187/install_skins_v0187.js`). Review stills: `docs/screenshots/v0.18.7/dungeon_mob_skins/`.', '',
		'| Texture | Source |', '|---|---|'].concat(rows.map(([t, u]) => '| `textures/entity/' + t + '` | ' + u + ' |'));
	s = s.replace(/\s*$/, '') + eol + sec.join(eol) + eol;
	fs.writeFileSync(f, s);
	console.log(doc, rows.length);
}
