// v0.18.8 Viltrumite invasion revamp: the Shield Pylon block (texture, model, blockstate, tags) and the lang lines, merged into
// en_us.json key by key (new keys go before the closing brace, changed ones are replaced in place, the rest is left alone).
//   node scratchpad/viltrumite_v0188/gen_viltrumite_v0188_assets.js
const fs = require("fs"), path = require("path");
const { Canvas } = require("../viltrumite_v0187/png.js");
const root = path.resolve(__dirname, "../..");
const A = path.join(root, "src/main/resources/assets/projecthero"), D = path.join(root, "src/main/resources/data");
const write = (rel, obj) => { const f = path.join(A, rel); fs.mkdirSync(path.dirname(f), { recursive: true }); fs.writeFileSync(f, JSON.stringify(obj, null, 2) + "\n"); };
const hash = (x, y, s) => { let n = (x * 374761393 + y * 668265263 + s * 2147483647) | 0; n = (n ^ (n >>> 13)) * 1274126177 | 0; return ((n ^ (n >>> 16)) >>> 0) / 4294967296; };
const mix = (a, b, t) => [a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t, 255];

// ---------------------------------------------------------------- the Shield Pylon: a hull frame round a glowing red-pink crystal
function pylon(top) {
	const c = new Canvas(16, 16);
	for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
		let col = mix([34, 34, 42], [70, 70, 84], hash(x, y, 5) * 0.35);
		const inner = x >= 3 && x <= 12 && y >= 2 && y <= 13;
		if (x === 0 || y === 0) col = mix(col, [70, 70, 84], 0.6);
		if (x === 15 || y === 15) col = mix(col, [10, 10, 14], 0.6);
		if (top ? Math.hypot(x - 7.5, y - 7.5) < 5 : inner) {
			const d = top ? Math.hypot(x - 7.5, y - 7.5) / 5 : Math.abs(x - 7.5) / 5;
			col = mix([255, 170, 190], [190, 10, 40], Math.min(1, d) * 0.85 + hash(x, y, 11) * 0.15);
			if ((x + y) % 5 === 0) col = mix(col, [255, 235, 240], 0.5); // facets
		}
		if (!top && (y === 1 || y === 14) && x > 1 && x < 14) col = [200, 198, 206, 255]; // the white bands
		c.set(x, y, col);
	}
	return c;
}
const T = path.join(A, "textures/block");
pylon(false).write(path.join(T, "viltrumite_pylon.png"));
pylon(true).write(path.join(T, "viltrumite_pylon_top.png"));
write("blockstates/viltrumite_pylon.json", { variants: { "": { model: "projecthero:block/viltrumite_pylon" } } });
write("models/block/viltrumite_pylon.json", { parent: "minecraft:block/cube_column",
	textures: { side: "projecthero:block/viltrumite_pylon", end: "projecthero:block/viltrumite_pylon_top" } });
write("models/item/viltrumite_pylon.json", { parent: "projecthero:block/viltrumite_pylon" });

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
tagAdd("minecraft/tags/block/mineable/pickaxe.json", ["projecthero:viltrumite_pylon"]);
tagAdd("minecraft/tags/block/needs_iron_tool.json", ["projecthero:viltrumite_pylon"]);

// ---------------------------------------------------------------- lang
const L = {
	"block.projecthero.viltrumite_pylon": "Viltrumite Shield Pylon",
	"message.projecthero.viltrumite.clash": "Clash! You met it head on: it reels, and takes extra damage for a moment.",
	"message.projecthero.viltrum.core_shielded": "The core is shielded: %s Shield Pylons still stand.",
	"message.projecthero.viltrum.pylon_broken": "Shield Pylon down! %s left, and the crew is coming for you.",
	"message.projecthero.viltrum.core_exposed": "The last Shield Pylon is down: the core is exposed!",
	"message.projecthero.viltrum.pushed_back": "Territory pushed back: radius %s.",
	"boss.projecthero.conquest.unarmoured": " (Armour off)",
	"boss.projecthero.thragg.bloodlust": " - Bloodlust",
	"boss.projecthero.viltrumite.staggered": " (Staggered)",
	"hud.projecthero.viltrum.outpost": "Viltrumite outpost",
	"hud.projecthero.viltrum.outpost_of": "%s's outpost",
	"hud.projecthero.viltrum.outpost_stats": "Radius %s · Pylons %s/%s · Crew %s",
	"hud.projecthero.viltrum.core_shielded": "Core: shielded (break the pylons)",
	"hud.projecthero.viltrum.core_guarded": "Core: guarded by %s",
	"hud.projecthero.viltrum.core_exposed": "Core: exposed, break it!",
	// the scout's cutscene (five lines since v0.18.8)
	"subtitle.projecthero.viltrumite_scout.line1": "So you are the ones walking across other worlds as if you owned them.",
	"subtitle.projecthero.viltrumite_scout.line2": "Mars. Its moon. Little victories for a little species.",
	"subtitle.projecthero.viltrumite_scout.line3": "I have watched whole worlds kneel. Yours would not take an afternoon.",
	"subtitle.projecthero.viltrumite_scout.line4": "Viltrum gives every world the same choice: serve the Empire, or burn.",
	"subtitle.projecthero.viltrumite_scout.line5": "The Empire has noticed you. Show me what this planet is worth.",
	// Thragg's arrival and defeat
	"subtitle.projecthero.thragg.arrive1": "So this is the little world that has been killing my soldiers.",
	"subtitle.projecthero.thragg.arrive2": "Look at you. Soft. Fragile. And still you stand there with your fists up.",
	"subtitle.projecthero.thragg.arrive3": "I am Thragg, Grand Regent of Viltrum.",
	"subtitle.projecthero.thragg.arrive4": "Kneel, or be broken.",
	"subtitle.projecthero.thragg.down": "This... is not the end of Viltrum. The Empire remembers every world that bled it.",
	"chat.projecthero.thragg.arrives": "Thragg: Viltrum does not forgive. Viltrum does not forget.",
	"taunt.projecthero.conquest.bringit": "Come on! Hit me! Hit me as hard as you can!",
};
const T3 = (id, ev, a) => a.forEach((s, i) => { L[`taunt.projecthero.${id}.${ev}.${i + 1}`] = s; });
// the scout: cold, curious, testing you
T3("viltrumite_scout", "open", ["Let us see what you are made of.", "Hold still. I want to remember how you fall.", "Do not disappoint me."]);
T3("viltrumite_scout", "move", ["Too slow.", "Again.", "Is that everything?"]);
T3("viltrumite_scout", "low", ["You... are more than they said.", "Interesting. Very interesting.", "I will tell them you can bleed us."]);
// Anissa: cruel, quick, toys with her prey
T3("anissa", "open", ["Oh, you're the one they sent me for? How sweet.", "Run. Please. It's more fun when they run.", "I'll make this last."]);
T3("anissa", "move", ["Keep up!", "You break so beautifully.", "Did that hurt? Let me do it again."]);
T3("anissa", "phase", ["Now you've made me angry.", "Fine. No more playing.", "That actually stung."]);
T3("anissa", "low", ["You'll pay for every drop.", "Impossible... you're nothing!", "I don't lose. Not to you."]);
// Lucan and Vidor: brothers, finishing each other's lines (Vidor's replies below)
T3("lucan", "open", ["Brother, look what crawled out to meet us.", "Left or right, brother?", "One of us is plenty, but where's the fun in that?"]);
T3("lucan", "move", ["Catch!", "Yours, brother!", "Now!"]);
T3("lucan", "phase", ["You killed him. You killed my brother!", "I'll tear this world apart for him!", "No... NO!"]);
T3("lucan", "low", ["Vidor... help me.", "Not like this.", "Viltrum will avenge us."]);
T3("vidor", "open", ["...and it's even smaller than we were told.", "...both, brother. Always both.", "...none at all, brother."]);
T3("vidor", "move", ["Got it!", "And back to you!", "Together!"]);
T3("vidor", "phase", ["Lucan! You'll pay for him!", "My brother... you took my brother!", "Now I have nothing to hold me back."]);
T3("vidor", "low", ["Lucan... I'm sorry.", "Not yet. Not yet!", "Viltrum will remember us."]);
for (let i = 1; i <= 3; i++) {
	L[`taunt.projecthero.vidor.reply.open.${i}`] = L[`taunt.projecthero.vidor.open.${i}`];
	L[`taunt.projecthero.vidor.reply.move.${i}`] = L[`taunt.projecthero.vidor.move.${i}`];
}
// Kregg: a brute, slow and proud
T3("kregg", "open", ["You. Small. I crush.", "Kregg breaks things. You are a thing.", "Stand still and this ends quick."]);
T3("kregg", "move", ["Into the ground!", "Kregg not done!", "Down you go!"]);
T3("kregg", "low", ["Kregg... does not fall!", "You hit hard. For small.", "Kregg will stand. Always."]);
// Thula: a hunter who keeps to the sky
T3("thula", "open", ["I hunt from above. You will never see me coming.", "Look up, little thing.", "Prey always looks at the ground."]);
T3("thula", "move", ["From the sky!", "Feel how far the ground is?", "Again, from above!"]);
T3("thula", "low", ["Clipped my wings? Not yet!", "The hunter... hunted?", "I will not fall from the sky."]);
// Conquest: an old war-dog who loves a real fight
T3("conquest", "open", ["Finally! Someone worth the trip!", "I've waited a long time for a real fight. Don't you dare die early.", "Ha! Come here and let me feel it!"]);
T3("conquest", "move", ["Yes! YES! Again!", "That's it! Fight me!", "Is this all your world has?"]);
T3("conquest", "phase", ["The armour's coming off. Now we really fight.", "Hah! You cracked it! Good! GOOD!", "Let's see you take me without it."]);
T3("conquest", "low", ["Ha... ha... this is how a Viltrumite should die.", "Best fight in a century!", "Don't stop now... finish it!"]);
// Thragg: the Grand Regent, contempt
T3("thragg", "open", ["You will learn what Viltrum is.", "I conquered worlds before your kind could make fire.", "On your knees."]);
T3("thragg", "move", ["Break.", "Viltrum is strength.", "You were never a threat."]);
T3("thragg", "phase", ["Enough. Now you face the Grand Regent.", "Soldiers! Take them.", "I have not bled in a thousand years. You will pay for every drop."]);
T3("thragg", "low", ["I am Viltrum. Viltrum does not fall!", "Impossible...", "You... will not... break me."]);

// the Guidebook's Viltrumite chapter (v0.18.8: two new sections, "fighting" and "pylons", and the rest brought up to date)
const G = "projecthero.guide.viltrum_invasion.";
Object.assign(L, {
	[G + "scout.body"]: "On the rocket ride home a small dark figure follows your ship. One minute after you land, a Viltrumite Scout drops out of the sky, brakes into a hover in front of you, folds his arms and talks. When he is done he comes straight at you, and you have 3 minutes. Beat him and the invasion is put off: another scout comes about 7 days later. Run out of time and he leaves to bring his friends.",
	[G + "fighting"]: "Fighting them",
	[G + "fighting.body"]: "Viltrumites fight the way they do in the show: punch rushes that carry you through the air, grabs that drag you along the ground, hammer blows that spike you into it, throws into walls. It never breaks your blocks: you only feel it (a shake, a burst of the ground you hit, and a second blow). Without a power you can only run: a player with no power and no suit from this mod hits a Viltrumite for a quarter of the damage. With a power you can meet one head on: swing at it (or fly straight at it) just as its dash or rush reaches you and you Clash. You are both thrown apart, nobody is hurt, and it reels for a second and a half, taking half again as much damage.",
	[G + "outposts.body"]: "A squad lands on clear natural ground away from bases and builds an outpost around a glowing Outpost Core. Outposts never break or replace your blocks. You can see them from far away: a red beam rises from every core (gold once the core can be broken). Each holds territory that grows every day: a red wall of light marks the border when you get close, the edges of your screen glow red inside, and the radar in the top right shows every territory and core near you. Inside one, the panel under the radar shows the outpost, its radius, its Shield Pylons, its crew and the state of its core.",
	[G + "pylons"]: "Shield Pylons and pushing back",
	[G + "pylons.body"]: "Each outpost has Shield Pylons on its pillars (4, or 8 on a fortified one) and its core cannot be broken while any of them stands: a pink shield hangs round it. Pylons break quickly with an iron pickaxe or better, but breaking one sends the whole crew after you. Every pylon broken pushes the territory back 8 blocks, and every Viltrumite you kill inside it 4 more (never below its starting size). With the pylons down (and its boss beaten, if it has one), break the core: the outpost collapses and leaves a Viltrumite Cache of Viltrumite Plating, iron, gold, diamonds, sometimes netherite scrap, and a burst of experience. Fortified and boss outposts leave twice as much.",
	[G + "soldiers.body"]: "Every Viltrumite is as strong as a Kryptonian. They close in at a steady cruise, but fly away from one and it speeds up into a chase (a white speed trail): normal flight gets caught, only a really fast flier gets away. Besides their punch rushes, drags and throws they dive into the ground and clap hard enough to stun. Watch for the tell (one stops, rears back and flashes), then a dash: the Dash Strike bursts straight at you into a punch, the Flyby shoots past you, hitting you on the way, and turns back. Step aside, or Clash it. Swing at one or aim a beam at it and it may sidestep. They open on the strongest powered player near them, but whoever hurts one the most draws it off. They never run: they fight to the end, and only heal once out of a fight. They drop Viltrumite Plating.",
	[G + "bosses.body"]: "Each lands with a fortified outpost whose core cannot be broken while they live, and each talks and fights in their own way. Day 5: Anissa, cruel and quick (Blur Barrage, Backbreaker, chain dives). Day 10: Lucan and Vidor, brothers who bat you back and forth between them and dive together (beat one and the other goes into a rage). Day 15: Kregg, a slow brute (Pile Driver, Shoulder Charge, quakes). Day 18: Thula, who hunts from the sky (Talon Rake, Sky Drop: she carries you up and lets go). Day 22: Conquest, scarred and armoured, who loves a real fight (Bring It: he guards, then answers whoever hit him hardest; Headbutt; long drags) and fights on harder once his armour comes off. Beating one wipes out its outpost, drops a Coordinate Fragment and its cache. They all switch targets between the players hurting them.",
	[G + "finale.body"]: "Around day 30 (or at 100 pressure) Thragg's fleet comes down near the strongest player. Three waves of Viltrumites, then the sky turns red: a ring of his soldiers comes down, the Grand Regent descends through it and lands with a shockwave, and sends them away to fight you himself. He is massive. His health grows with every player fighting him, and he has three phases: soldiers and his Command (every Viltrumite near goes for his target) in the second, the Planet Breaker and Bloodlust (rush after rush) in the third, with Force Pulses throughout.",
	[G + "endings.body"]: "Beat Thragg and he drops to one knee, his fleet takes off and the invasion ends: every outpost collapses. If nobody is left standing near him for a minute, he leaves and Earth is occupied: the outposts stay frozen and a few Viltrumites keep turning up, until Thragg is beaten on Viltrum.",
	[G + "rewards.body"]: "Viltrumite Plating from every Viltrumite, a Viltrumite Cache from every outpost you bring down, a Coordinate Fragment from each named Viltrumite, and Viltrumite Blood for everyone who fought Thragg. Its power awakens in a later update.",
});

const lf = path.join(A, "lang/en_us.json");
let s = fs.readFileSync(lf, "utf8");
const nl = s.includes("\r\n") ? "\r\n" : "\n";
const esc = v => JSON.stringify(v).slice(1, -1);
let added = 0, changed = 0;
const add = [];
for (const [k, v] of Object.entries(L)) {
	const re = new RegExp(`("${k.replace(/\./g, "\\.")}"\\s*:\\s*)"((?:[^"\\\\]|\\\\.)*)"`);
	if (re.test(s)) {
		const before = s;
		s = s.replace(re, (m, p) => p + JSON.stringify(v));
		if (s !== before) changed++;
	} else {
		add.push(`  "${k}": "${esc(v)}"`);
		added++;
	}
}
if (add.length) {
	const close = s.lastIndexOf("}");
	s = s.slice(0, close).replace(/\s+$/, "") + "," + nl + add.join("," + nl) + nl + "}" + nl;
}
JSON.parse(s);
fs.writeFileSync(lf, s);
console.log("lang: added", added, "changed", changed);
