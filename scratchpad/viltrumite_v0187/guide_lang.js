// v0.18.7: the Guidebook chapter text for the Viltrumite invasion (merged key by key).
const path = require("path");
const { langMerge } = require("./gen_viltrumite_assets.js");
const G = "projecthero.guide.viltrum_invasion";
const L = {
	[G]: "The Viltrumite Invasion",
	[G + ".body"]: "Travel far enough and the Viltrum Empire notices. Beat the bosses of two different planets and Viltrum is told about you. Nothing happens yet... until you fly home.",
	[G + ".trigger"]: "How it starts",
	[G + ".trigger.body"]: "Planet bosses count once each: the Moon (Eclipse Toads), Mars (the Sandworm, the Trials of Ares or the Colossus) and the asteroid belt (Rulk's worm). A win counts for your whole squad. On the second different planet Viltrum is informed, silently.",
	[G + ".scout"]: "The scout",
	[G + ".scout.body"]: "On the rocket ride home a small dark figure follows your ship. One minute after you land, a Viltrumite Scout floats down and talks to you, then the fight starts. You have 3 minutes. Beat him and the invasion is put off: another scout comes about 7 days later. Run out of time and he leaves to bring his friends.",
	[G + ".invasion"]: "The invasion",
	[G + ".invasion.body"]: "It runs for about 30 Minecraft days. It starts with lone Viltrumites turning up one at a time, and gets worse every few days: more of them, more often, and squads that land to build outposts. Days pass slower while the pressure is low. Peaceful difficulty pauses it.",
	[G + ".outposts"]: "Outposts and territory",
	[G + ".outposts.body"]: "A squad lands on clear natural ground away from bases and builds an outpost around a glowing Outpost Core. Outposts never break or replace your blocks. Each one holds territory that grows every day (red border particles, and the HUD shows when you are inside and how far the nearest outpost is). Viltrumites spawn and patrol inside it. Break the core (diamond pickaxe or better) and the outpost collapses and its territory is gone.",
	[G + ".pressure"]: "Pressure",
	[G + ".pressure.body"]: "The boss bar shows the day, the pressure and how many outposts are up. Pressure rises every day, faster the more territory they hold. Destroying a core takes 8 off, beating a named Viltrumite 12. Lower pressure slows the countdown to Thragg; at 100 pressure he comes early.",
	[G + ".soldiers"]: "Viltrumites",
	[G + ".soldiers.body"]: "Every Viltrumite is as strong as a Kryptonian: without powers, even in netherite, run. They fly, hover and dash, throw punch combos, grab and throw you, dive into the ground and clap hard enough to stun. They go for the strongest powered player near them, heal fast once out of a fight, and back off when badly hurt, then come back. They drop Viltrumite Plating.",
	[G + ".bosses"]: "Named Viltrumites",
	[G + ".bosses.body"]: "Each lands with a fortified outpost whose core cannot be broken while they live. Day 5: Anissa. Day 10: Lucan and Vidor together (beat one and the other goes into a rage). Day 15: Kregg, who drives you into the ground. Day 18: Thula, who fights from the air. Day 22: Conquest, the hardest, who fights on harder once his armour comes off. Beating one wipes out its outpost and drops a Coordinate Fragment. They all switch targets between the players hurting them.",
	[G + ".finale"]: "Thragg",
	[G + ".finale.body"]: "Around day 30 (or at 100 pressure) Thragg's fleet comes down near the strongest player. Three waves of Viltrumites, then the Grand Regent himself. His health grows with every player fighting him, and he has three phases.",
	[G + ".endings"]: "Endings",
	[G + ".endings.body"]: "Beat Thragg and the invasion ends: every outpost collapses and the soldiers leave. If nobody is left standing near him for a minute, he leaves and Earth is occupied: the outposts stay frozen and a few Viltrumites keep turning up, until Thragg is beaten on Viltrum.",
	[G + ".viltrum"]: "Going to Viltrum",
	[G + ".viltrum.body"]: "Coordinate Fragments lead to Viltrum itself. Beat Thragg in his arena there and the invasion of Earth ends at once.",
	[G + ".rewards"]: "Rewards",
	[G + ".rewards.body"]: "Viltrumite Plating from every Viltrumite, a Coordinate Fragment from each named Viltrumite, and Viltrumite Blood for everyone who fought Thragg. Its power awakens in a later update.",
	[G + ".commands"]: "Commands (operators)",
	[G + ".commands.body"]: "/projecthero viltrum status, start, end, skip <days>, pressure <0-100>, inform, scout, outpost [fortified], finale, boss <name>.",
};
console.log("guide lang +" + langMerge(path.join(process.argv[2] || ".", "src/main/resources/assets/projecthero/lang/en_us.json"), L));
