// v0.18.7 Viltrumite invasion: the outpost blocks' and Viltrumite Blood's textures, models, blockstates, the pickaxe/diamond tags and
// the lang lines (merged into en_us.json key by key: new keys go before the closing brace, existing ones are left alone).
//   node scratchpad/viltrumite_v0187/gen_viltrumite_assets.js [repoRoot]
const fs = require("fs"), path = require("path");
const { Canvas } = require("./png.js");
const root = process.argv[2] || path.resolve(__dirname, "../..");
const A = path.join(root, "src/main/resources/assets/projecthero"), D = path.join(root, "src/main/resources/data");
const hash = (x, y, s) => { let n = (x * 374761393 + y * 668265263 + s * 2147483647) | 0; n = (n ^ (n >>> 13)) * 1274126177 | 0; return ((n ^ (n >>> 16)) >>> 0) / 4294967296; };
const mix = (a, b, t) => [a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t, 255];
const write = (rel, obj) => { const f = path.join(A, rel); fs.mkdirSync(path.dirname(f), { recursive: true }); fs.writeFileSync(f, typeof obj === "string" ? obj : JSON.stringify(obj, null, 2) + "\n"); };

// ---------------------------------------------------------------- textures
function hull(lit) {
	const c = new Canvas(16, 16);
	const base = [34, 34, 42], hi = [70, 70, 84], seam = [200, 198, 206], red = [235, 40, 40];
	for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
		let col = mix(base, hi, hash(x, y, 3) * 0.35);
		if (x === 0 || y === 0) col = mix(col, hi, 0.6); // bevel light
		if (x === 15 || y === 15) col = mix(col, [10, 10, 14], 0.6);
		if (y === 7 && x > 1 && x < 14 || x === 7 && (y < 3 || y > 11)) col = mix(col, seam, 0.55); // white Viltrumite panel lines
		if ((x === 3 || x === 12) && (y === 3 || y === 12)) col = mix(col, seam, 0.8); // rivets
		if (lit && (y === 10 || y === 11) && x > 1 && x < 14) col = y === 10 ? red : mix(red, [140, 10, 10], 0.5);
		c.set(x, y, col);
	}
	return c;
}
function core() {
	const c = new Canvas(16, 16);
	for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
		const d = Math.hypot(x - 7.5, y - 7.5);
		let col = [228, 226, 234, 255];
		if (x === 0 || y === 0 || x === 15 || y === 15) col = [150, 148, 158, 255];
		else if (d < 5.2) col = mix([255, 120, 90], [150, 0, 10], Math.min(1, d / 5.2) * 0.9 + hash(x, y, 9) * 0.1);
		else if (d < 6.2) col = [40, 40, 48, 255];
		if (d < 1.6) col = [255, 230, 210, 255];
		c.set(x, y, col);
	}
	return c;
}
function blood() {
	const c = new Canvas(16, 16);
	const glass = [210, 220, 230, 170], rim = [120, 120, 132, 255], cork = [110, 80, 60, 255];
	for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
		let col = null;
		const inBody = y >= 5 && y <= 14 && x >= 5 && x <= 10 && !(y === 14 && (x === 5 || x === 10));
		const inNeck = y >= 2 && y <= 4 && x >= 7 && x <= 8;
		if (y === 1 && x >= 6 && x <= 9) col = cork;
		else if (inNeck) col = x === 7 ? [235, 240, 245, 200] : glass;
		else if (inBody) {
			const edge = x === 5 || x === 10 || y === 14 || y === 5;
			if (edge) col = rim;
			else col = y < 7 ? glass : mix([150, 0, 10], [70, 0, 6], (y - 7) / 7 + (x === 6 ? -0.25 : 0));
			if (x === 6 && y >= 7 && y <= 12) col = [210, 40, 40, 255]; // the shine
		}
		c.set(x, y, col || [0, 0, 0, 0]);
	}
	return c;
}
const T = path.join(A, "textures");
fs.mkdirSync(path.join(T, "block"), { recursive: true });
fs.mkdirSync(path.join(T, "item"), { recursive: true });
hull(false).write(path.join(T, "block/viltrumite_hull.png"));
hull(true).write(path.join(T, "block/viltrumite_hull_lit.png"));
core().write(path.join(T, "block/viltrumite_core.png"));
blood().write(path.join(T, "item/viltrumite_blood.png"));

// ---------------------------------------------------------------- models and blockstates
for (const b of ["viltrumite_hull", "viltrumite_hull_lit", "viltrumite_core"]) {
	write(`blockstates/${b}.json`, { variants: { "": { model: `projecthero:block/${b}` } } });
	write(`models/block/${b}.json`, { parent: "minecraft:block/cube_all", textures: { all: `projecthero:block/${b}` } });
	write(`models/item/${b}.json`, { parent: `projecthero:block/${b}` });
}
write("models/item/viltrumite_blood.json", { parent: "minecraft:item/generated", textures: { layer0: "projecthero:item/viltrumite_blood" } });
write("models/item/viltrumite_spawn_egg.json", { parent: "minecraft:item/template_spawn_egg" });

// ---------------------------------------------------------------- tags (append to the existing lists)
function tagAdd(rel, ids) {
	const f = path.join(D, rel);
	let s = fs.readFileSync(f, "utf8");
	const nl = s.includes("\r\n") ? "\r\n" : "\n";
	const missing = ids.filter(id => !s.includes(`"${id}"`));
	if (!missing.length) return;
	const close = s.lastIndexOf("]");
	let head = s.slice(0, close).replace(/\s+$/, "");
	const indent = (head.match(/\n(\s+)"[^"]+"\s*$/) || [null, "    "])[1];
	head += "," + nl + missing.map(id => indent + `"${id}"`).join("," + nl) + nl + "  ";
	fs.writeFileSync(f, head + s.slice(close));
}
const blocks = ["projecthero:viltrumite_hull", "projecthero:viltrumite_hull_lit", "projecthero:viltrumite_core"];
tagAdd("minecraft/tags/block/mineable/pickaxe.json", blocks);
tagAdd("minecraft/tags/block/needs_diamond_tool.json", blocks);

// ---------------------------------------------------------------- lang
const LANG = {
	"entity.projecthero.viltrumite": "Viltrumite",
	"entity.projecthero.viltrumite_scout": "Viltrumite Scout",
	"entity.projecthero.anissa": "Anissa",
	"entity.projecthero.lucan": "Lucan",
	"entity.projecthero.vidor": "Vidor",
	"entity.projecthero.lucan_and_vidor": "Lucan and Vidor",
	"entity.projecthero.kregg": "Kregg",
	"entity.projecthero.thula": "Thula",
	"entity.projecthero.conquest": "Conquest",
	"entity.projecthero.thragg": "Thragg",
	"block.projecthero.viltrumite_hull": "Viltrumite Hull",
	"block.projecthero.viltrumite_hull_lit": "Lit Viltrumite Hull",
	"block.projecthero.viltrumite_core": "Viltrumite Outpost Core",
	"item.projecthero.viltrumite_blood": "Viltrumite Blood",
	"item.projecthero.viltrumite_blood.desc": "Taken from Thragg, Grand Regent of the Viltrum Empire. It still feels warm.",
	"item.projecthero.viltrumite_blood.later": "Its power awakens in a later update.",
	"item.projecthero.viltrumite_spawn_egg": "Viltrumite Spawn Egg",
	"boss.projecthero.viltrumite.enraged": " (Enraged)",
	"boss.projecthero.thragg.phase": " - Phase %s",
	"boss.projecthero.viltrumite_scout.timer": "Before he leaves: %s",
	"subtitle.projecthero.viltrumite_scout.line1": "So you are the ones walking across other worlds as if you owned them.",
	"subtitle.projecthero.viltrumite_scout.line2": "Mars. Its moon. Little victories for a little species.",
	"subtitle.projecthero.viltrumite_scout.line3": "The Empire has noticed you. Show me what this planet is worth.",
	"chat.projecthero.viltrumite_scout.leaves": "Viltrumite Scout: Enough. I'll be back... with friends.",
	"chat.projecthero.viltrumite_scout.dies": "Viltrumite Scout: Viltrum... will send... more...",
	"chat.projecthero.viltrumite_scout.beaten": "The scout is dead. Viltrum will notice he is gone: expect another in about a week.",
	"title.projecthero.viltrum.invasion": "THE VILTRUMITE INVASION",
	"title.projecthero.viltrum.invasion.sub": "They are coming. One at a time... at first.",
	"title.projecthero.viltrum.landing": "A Viltrumite squad is landing nearby!",
	"title.projecthero.viltrum.boss_landing": "%s has landed nearby!",
	"title.projecthero.viltrum.thragg": "THRAGG IS COMING",
	"title.projecthero.viltrum.thragg.sub": "The Grand Regent brings an army to Earth",
	"title.projecthero.viltrum.thragg.arrives": "Grand Regent of the Viltrum Empire",
	"title.projecthero.viltrum.won": "EARTH STANDS",
	"title.projecthero.viltrum.won.sub": "Thragg has fallen. The fleet is leaving.",
	"title.projecthero.viltrum.retreat.sub": "Thragg fell on Viltrum. The fleet is retreating from Earth.",
	"title.projecthero.viltrum.lost": "EARTH IS OCCUPIED",
	"title.projecthero.viltrum.lost.sub": "Thragg has left. Viltrum keeps watch over this world.",
	"chat.projecthero.viltrum.day": "Viltrumite invasion: day %s, pressure %s%%",
	"chat.projecthero.viltrum.landed": "Viltrumites have landed and are building an outpost %s.",
	"chat.projecthero.viltrum.landed.where": "near %s, %s",
	"chat.projecthero.viltrum.boss_landed": "%s has landed with an outpost %s. Beat them to wipe it out.",
	"chat.projecthero.viltrum.core_broken": "An outpost core was destroyed! Its territory is gone. Pressure: %s%%",
	"chat.projecthero.viltrum.boss_beaten": "%s beaten! Their outpost is collapsing. Pressure: %s%%",
	"chat.projecthero.viltrum.finale": "Thragg's fleet is coming down near %s, %s. Everyone, get there.",
	"chat.projecthero.viltrum.wave": "Viltrumite wave %s",
	"chat.projecthero.thragg.arrives": "Thragg: I am Thragg, Grand Regent of Viltrum. Kneel, or be broken.",
	"chat.projecthero.thragg.leaves": "Thragg: Pathetic. Keep your little world; Viltrum will keep watching it.",
	"chat.projecthero.thragg.blood": "You took Viltrumite Blood from Thragg.",
	"chat.projecthero.thragg.arena": "Thragg: You came all this way to die on Viltrum? Then come.",
	"message.projecthero.viltrum.core_guarded": "%s guards this core. Defeat them first.",
	"bar.projecthero.viltrum.pressure": "Viltrumite Invasion - Day %s - Pressure %s%% - %s outposts",
	"bar.projecthero.viltrum.finale": "Viltrumite Invasion - THRAGG",
	"hud.projecthero.viltrum.territory": "Viltrumite territory",
	"hud.projecthero.viltrum.boss_territory": "Viltrumite territory (boss)",
	"hud.projecthero.viltrum.nearest": "Nearest outpost: %s m %s",
};
function langMerge(file, entries) {
	let s = fs.readFileSync(file, "utf8");
	const nl = s.includes("\r\n") ? "\r\n" : "\n";
	const have = JSON.parse(s);
	const add = Object.entries(entries).filter(([k]) => !(k in have));
	if (!add.length) return 0;
	const close = s.lastIndexOf("}");
	const head = s.slice(0, close).replace(/\s+$/, "");
	s = head + "," + nl + add.map(([k, v]) => `  ${JSON.stringify(k)}: ${JSON.stringify(v)}`).join("," + nl) + nl + "}" + nl;
	JSON.parse(s);
	fs.writeFileSync(file, s);
	return add.length;
}
module.exports = { langMerge };
if (require.main === module) {
	console.log("lang +" + langMerge(path.join(A, "lang/en_us.json"), LANG));
}
