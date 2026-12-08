const fs = require('fs'), ed = require('./ed.js'), L = 'src/main/resources/assets/projecthero/lang/en_us.json';
let s = fs.readFileSync(L, 'utf8'); const crlf = s.includes('\r\n'); let a = s.replace(/\r\n/g, '\n').split('\n');
const at = k => a.findIndex(l => l.startsWith('  ' + JSON.stringify(k) + ':'));
const del = k => { const i = at(k); if (i < 0) throw new Error('no ' + k); a.splice(i, 1); };
const sub = (k, f, t) => { const i = at(k); if (i < 0 || !a[i].includes(f)) throw new Error('no ' + k + ' / ' + f); a[i] = a[i].replace(f, t); };
let cursor = 'message.projecthero.wolverine.evolved';
const set = (k, v) => { const i = at(k), line = '  ' + JSON.stringify(k) + ': ' + JSON.stringify(v) + ','; if (i >= 0) { if (!a[i].endsWith(',')) throw new Error('last line ' + k); a[i] = line; } else a.splice(at(cursor) + 1, 0, line); cursor = k; };

sub('projecthero.power.power_12_super_regeneration.desc', ' Ascends into Wolverine with an Adamantium Serum.', '');
sub('projecthero.guide.controls.utility2', "Wolverine's sniff", "Wolverine's senses (tap: Sniff, hold: Focus, Shift: Scent Track)");
for (const k of ['claw_slash', 'cross_slash', 'berserker_plunge']) { del('projecthero.wolverine.ability.' + k); del('projecthero.guide.wolverine.ability.' + k); }
del('message.projecthero.adamantium_serum.already'); del('message.projecthero.adamantium_serum.no_regeneration');
set('item.projecthero.adamantium_serum', 'Liquid Adamantium');
set('item.projecthero.adamantium_serum.desc1', 'White-hot metal for an Adamantium Chamber. Carry it in and it is used up only if you live.');
set('item.projecthero.adamantium_serum.desc2', 'Only a Wolverine with bone claws can survive it.');
set('item.projecthero.bone_claw_serum', 'Bone Claw Serum');
set('item.projecthero.bone_claw_serum.desc1', 'Right-click to become Wolverine, with claws of bone.');
set('item.projecthero.bone_claw_serum.desc2', 'Replaces your Primary power.');
set('message.projecthero.bone_claw_serum.already', 'You already have claws.');
set('block.projecthero.adamantium_chamber', 'Adamantium Chamber');
set('block.projecthero.adamantium_chamber.tip', 'Step in with bone claws and a Liquid Adamantium to bond the metal to your bones.');
set('block.projecthero.adamantium_chamber.tip2', 'It can kill you: go in with a full Healing Factor.');
const C = 'message.projecthero.adamantium_chamber.';
set(C + 'no_claws', 'Only a Wolverine with bone claws can use the Adamantium Chamber.');
set(C + 'already', 'Your claws are already adamantium.');
set(C + 'busy', 'The chamber is in use.');
set(C + 'no_liquid', 'The chamber needs one Liquid Adamantium. Carry it in with you.');
set(C + 'creative_fail', 'That would have killed you. (Creative mode: you keep your bone claws.)');
set(C + 'aborted', 'The process was cut short. Your Healing Factor is spent, but nothing was used up.');
set('death.attack.projecthero.adamantium_poisoning', '%1$s did not survive the adamantium');
set('death.attack.projecthero.adamantium_poisoning.player', '%1$s did not survive the adamantium');
const W = 'screen.projecthero.adamantium_chamber.';
set(W + 'title', 'Adamantium Chamber');
set(W + 'warn_death', 'This can kill you. Once the lid shuts you cannot leave.');
set(W + 'warn_rules', 'The needles drain your Healing Factor for 30 seconds. Press the key on each heartbeat as it crosses the line: hits slow the drain, misses cost a big chunk. If the bar runs out you die, and no Death Surge will save you.');
set(W + 'warn_pool', 'More Healing Factor means more room for mistakes.');
set(W + 'warn_half', 'Your bar is far from full: you can only afford a few misses.');
set(W + 'warn_low', 'You do not have enough to survive this. Let your Healing Factor refill first.');
set(W + 'leave', 'Leave');
set(W + 'begin', 'Begin');
set(W + 'pool', 'Healing Factor');
set(W + 'stage.0', 'Hands');
set(W + 'stage.1', 'Body');
set(W + 'stage.2', 'Skull');
set(W + 'ready', 'Get ready...');
set(W + 'tip', 'Press each key as it crosses the line. The arrow keys work too.');
set(W + 'setting', 'The metal is setting...');
const M = 'message.projecthero.wolverine.';
set(M + 'evolved', 'The adamantium has bonded to your bones.');
set(M + 'evolved_bone', 'Something tears through the backs of your hands. Claws. Your own.');
set(M + 'adamantium_hint', 'Full claw damage, hits that ignore 30% of armour, 35% less physical damage, and Adamantium Execution on Shift+Z.');
set(M + 'needs_adamantium', 'Adamantium Execution needs adamantium claws.');
set(M + 'focus_stand', 'Stand still on solid ground to Focus.');
set(M + 'track', 'Tracking %s');
set(M + 'track_none', 'No scent to follow. Look at a target, or Sniff first.');
set(M + 'track_lost', 'The scent is gone.');
set(M + 'tracked', 'Something has your scent.');
const A = 'projecthero.wolverine.ability.';
cursor = A + 'claw_dash';
set(A + 'claw_rush', 'Claw Rush'); set(A + 'impale', 'Impale'); set(A + 'berserker_barrage', 'Berserker Barrage');
set(A + 'sniff', 'Sniff'); set(A + 'focus', 'Hold: Focus'); set(A + 'scent_track', 'Scent Track');
const H = 'hud.projecthero.wolverine.';
set(H + 'claws_deployed', 'Adamantium: Deployed'); set(H + 'claws_retracted', 'Adamantium: Retracted');
set(H + 'bone_deployed', 'Bone: Deployed'); set(H + 'bone_retracted', 'Bone: Retracted');
set(H + 'wound', 'Wound: x2 cost'); set(H + 'skin_drain', 'Skin -%s/s'); set(H + 'low_pool', 'Half speed'); set(H + 'focus', 'FOCUS x3');
set(H + 'surge_cost', 'Next Surge: %s'); set(H + 'surge_none', 'No Surge left'); set(H + 'tracking', '%s  %sm');
const G = 'projecthero.guide.wolverine.';
set(G + 'tier', 'Primary Power - Bone claws, then adamantium');
set(G + 'body', 'A healing factor that shrugs off almost anything, a stronger body, and claws that come out of your own hands. You start with bone; the metal has to be earned. It is a fighter\'s power: close range, brutal, and very hard to put down.');
set(G + 'step.prereq', '1. Craft a Bone Claw Serum (4 bone blocks, 4 ghast tears, a golden apple) and use it. Anyone can; it replaces your Primary power. You are now Wolverine with bone claws.');
set(G + 'step.serum', '2. Craft an Adamantium Chamber and a Liquid Adamantium (4 diamonds, 2 netherite ingots, 2 blaze powder, a golden apple), carry the liquid and step into the tank. Survive it and the metal is yours. Adamantium Serums from older versions are now Liquid Adamantium, and every Wolverine from before keeps adamantium claws.');
set(G + 'chamber', 'THE ADAMANTIUM CHAMBER');
set(G + 'chamber.recipe', 'Recipe: iron block, glass, iron block / lightning rod, cauldron, lightning rod / iron block, blast furnace, iron block. It is reusable, and needs a space 2 wide, 2 deep and 3 tall.');
set(G + 'chamber.body', 'Go in with a FULL Healing Factor: it is what keeps you alive. Once you press Begin the lid shuts and there is no way out. For 30 seconds the needles drain your Healing Factor while heartbeats run toward a line; press the key on each one (your movement keys, or the arrows) as it crosses. It gets faster over three stages: hands, body, skull. After a hit you lose 3 a second, after a miss 10, and each miss takes 12 at once. Last to the end and you burst out with adamantium claws, your Healing Factor at 0 and the Liquid Adamantium used up. Run out and you die for good: no Death Surge, no totem. You keep your bone claws and the Liquid Adamantium. Logging out does not save you: the run picks up where it was.');
set(G + 'tiers', 'BONE AND ADAMANTIUM');
set(G + 'tiers.body', 'Bone: pale claws, every claw hit and move 20% weaker, 20% less physical damage taken, no Adamantium Execution. Adamantium: full damage (the numbers on these pages), 35% less physical damage taken, and your claw hits ignore 30% of the target\'s armour.');
set(G + 'claws', 'THE CLAWS');
sub(G + 'claws.body', "With them out your bare-hand attack is 12 damage (1 + your +3 strength + the claws' +8).", "With them out your bare-hand attack is 12 damage (1 + your +3 strength + the claws' +8), or 9.6 with bone claws.");
sub(G + 'claws.body', 'throws adamantium sparks', 'throws sparks off adamantium');
cursor = G + 'ability.claw_dash';
set(G + 'ability.claw_rush', 'Three slashes, each with a step forward: 8, 8 and 12 damage to everything in front of you. 2-second cooldown.');
set(G + 'ability.impale', 'Drive both claws into the nearest enemy in front of you (14), lift it off the ground and throw it off them (8 more). Bosses and anything too big take the damage but stay on their feet. Never lifts squadmates or players with PvP off. 7-second cooldown, 2 if you miss.');
set(G + 'ability.berserker_barrage', 'Plant your feet and hammer everything in front of you with 8 fast strikes of 6. Everything they hit bleeds: 1 more damage a second for 4 seconds. The last strike knocks it back. 16-second cooldown.');
set(G + 'ability.adamantium_execution', 'Adamantium claws only. Hold for 5 seconds to charge (you move slowly while charging), then release: whatever you are looking at within 10 blocks glows red for you and Wolverine launches straight at them for a 60-damage claw strike with heavy knockback. A whiff only costs 8 seconds. 30-second cooldown.');
sub(G + 'ability.rising_uppercut', 'Claw Slash', 'Claw Rush'); sub(G + 'ability.whirlwind', 'Cross Slash', 'Impale');
set(G + 'sniff', 'Tap: Sniff. Every living thing within 40 blocks is highlighted for 20 seconds, on your screen only. No cooldown.');
set(G + 'focus', 'Hold: Focus. Stand still and you heal 3x as fast, wounds and skin too, at double the Healing Factor. It ends when you let go, move, attack or get hit.');
set(G + 'track', 'Scent Track. Look at a target up to 48 blocks away (or Sniff first: it takes the nearest one) and an amber trail leads you to it for 30 seconds, up to 100 blocks. Only you see it. A player\'s trail runs 3 seconds behind them, water washes it off, and they are told something has their scent.');
set(G + 'passives.body', 'Healing factor: 6 HP a second, and every HP it heals costs 1 of your Healing Factor (the green bar, 250 at full). At 0 you stop healing. Under 25% you heal at half speed. After 5 seconds without taking damage it refills by 4 a second. Open wounds: one hit for a quarter of your max health or more tears you open, the muscle shows, and healing costs double until it has closed (about 5 seconds of healing). Also: 75% knockback resistance, 75% less fall damage, strong Poison and Wither resistance, +3 melee damage with anything in your hand, and a 2-block jump. Any mob hunting you glows orange, for you alone. Lethal falls: a fall that would kill you leaves you at half a heart if your Healing Factor can pay for it (the damage, at most 100). Your legs turn to raw flesh and you are slowed for 20 seconds.');
set(G + 'emergency.body', 'A lethal hit does not kill you: you burst apart and rise at 30% health as raw flesh and bone, untouchable for 5 seconds. The first one costs 80 Healing Factor, and every one after that costs 40 more (120, 160...) until your skin is whole again. A full bar saves you twice in a row. If you cannot pay, you die. /kill and the void always work. Your skin only grows back at FULL health: 20 seconds in total, costing 2 Healing Factor a second. With an empty bar it waits for the refill, then carries on. Until it is half back you are slowed, blinded and weakened. The HUD shows what the next Surge costs, and why your bar is draining.');
const J = 'projecthero.jei.';
cursor = J + 'heart_shaped_herb_soup2';
if (a[at(cursor)].endsWith(',') === false) throw new Error('jei last');
set(J + 'bone_claw_serum', 'Right-click to become Wolverine with bone claws. Replaces your Primary power.');
set(J + 'liquid_adamantium', 'Carry one into an Adamantium Chamber as a Wolverine with bone claws. It is only used up if you survive.');
set(J + 'adamantium_chamber', 'A Wolverine with bone claws steps in with a Liquid Adamantium and plays for their life: last 30 seconds for adamantium claws. Go in with a full Healing Factor. Needs a space 2 wide, 2 deep and 3 tall.');
const V = 'advancement.projecthero.wolverine.';
set(V + 'bone_claws.title', 'What Are These?'); set(V + 'bone_claws.description', 'Become Wolverine with a Bone Claw Serum');
set(V + 'adamantium.title', 'Weapon X'); set(V + 'adamantium.description', 'Survive the Adamantium Chamber');
s = a.join('\n'); JSON.parse(s); fs.writeFileSync(L, crlf ? s.replace(/\n/g, '\r\n') : s);

ed('src/main/java/com/projecthero/mod/hero/guide/HeroPackGuide.java', [
['(v0.12.1) -- Hero Tier, an ascension of Super Regeneration. Appended', '(v0.12.1; v0.18.2 revamp: Bone Claw Serum, then the Adamantium Chamber) -- Hero Tier. Appended'],
[`			para(lines, "projecthero.guide.wolverine.step.serum");
`, `			para(lines, "projecthero.guide.wolverine.step.serum");
			blank(lines);
			head(lines, "projecthero.guide.wolverine.chamber");
			para(lines, "projecthero.guide.wolverine.chamber.recipe");
			para(lines, "projecthero.guide.wolverine.chamber.body");
			blank(lines);
			head(lines, "projecthero.guide.wolverine.tiers");
			para(lines, "projecthero.guide.wolverine.tiers.body");
`],
['case "R" -> "claw_slash"; case "G" -> "cross_slash"; case "X" -> "claw_dash";', 'case "R" -> "claw_rush"; case "G" -> "impale"; case "X" -> "claw_dash";'],
['case "Z" -> "berserker_plunge"', 'case "Z" -> "berserker_barrage"'],
[`					.append(Component.translatable("projecthero.guide.wolverine.sniff").withStyle(ChatFormatting.WHITE)));
`, `					.append(Component.translatable("projecthero.guide.wolverine.sniff").withStyle(ChatFormatting.WHITE)));
			lines.add(Component.literal(" N  ").withStyle(ChatFormatting.GOLD)
					.append(Component.translatable("projecthero.guide.wolverine.focus").withStyle(ChatFormatting.WHITE)));
			lines.add(Component.literal(" Shift+N  ").withStyle(ChatFormatting.GOLD)
					.append(Component.translatable("projecthero.guide.wolverine.track").withStyle(ChatFormatting.WHITE)));
`]]);
ed('src/client/java/com/projecthero/mod/client/gui/WolverineHud.java', [
['"projecthero.wolverine.ability.claw_slash", "projecthero.wolverine.ability.cross_slash"', '"projecthero.wolverine.ability.claw_rush", "projecthero.wolverine.ability.impale"'],
['ability.berserker_plunge', 'ability.berserker_barrage'],
[' *   Claws: Deployed  RAGE 12s  Full HP to heal        status tags\n', ' *   Adamantium: Deployed  RAGE 12s  Next Surge: 120   status tags (v0.18.2: the tier, and why the bar drains)\n'],
['mc.level == null || !Wolverine.hasPower(mc.player)) {', 'mc.level == null || !Wolverine.hasPower(mc.player)\n				|| com.projecthero.mod.client.wolverine.chamber.ChamberClient.active()) { // (the chamber has its own panel)'],
[`			st.slot(i, VanillaHud.keyLabel(slot), true, shift, shift ? sFrac : pFrac,`, `			boolean usable = !(shift && slot == AbilitySlot.SLOT_4 && !s.adamantium()); // no Execution with bone claws
			st.slot(i, VanillaHud.keyLabel(slot), usable, shift, shift ? sFrac : pFrac,`],
[`Component.translatable(s.clawsOut ? "hud.projecthero.wolverine.claws_deployed"
				: "hud.projecthero.wolverine.claws_retracted").getString(), s.clawsOut ? 0xFFE8E8E8 : 0xFF909090));`,
`Component.translatable("hud.projecthero.wolverine." + (s.adamantium() ? "claws_" : "bone_")
				+ (s.clawsOut ? "deployed" : "retracted")).getString(), !s.clawsOut ? 0xFF909090 : s.adamantium() ? 0xFFE8E8E8 : 0xFFF0E2C0));`],
[`		st.tags(tags);
`, `		// v0.18.2: why the bar drains, and what the next Death Surge costs once that is more than the usual 80 or more than he has
		if (s.revamp.focusing()) {
			tags.add(tag("focus", VanillaHud.GREEN));
		}
		if (s.revamp.woundTicks() > 0) {
			tags.add(tag("wound", VanillaHud.RED));
		}
		if (s.skinRecovery < 1.0f && !skinPaused && pool > 0f) {
			tags.add(tag("skin_drain", 0xFFE0A070, WolverineConfig.SKIN_POOL_PER_SECOND * (s.revamp.focusing() ? WolverineConfig.FOCUS_SPEED * WolverineConfig.FOCUS_COST_FACTOR : 1)));
		}
		if (pool > 0f && WolverinePassives.lowPool(s)) {
			tags.add(tag("low_pool", VanillaHud.RED));
		}
		if (!WolverinePassives.surgeAffordable(s)) {
			tags.add(tag("surge_none", VanillaHud.RED));
		} else if (s.skinRecovery < 1.0f) {
			tags.add(tag("surge_cost", VanillaHud.GOLD, (int) WolverinePassives.surgeCost(s)));
		}
		if (com.projecthero.mod.client.wolverine.WolverineTrackClient.active()) {
			String name = mc.font.plainSubstrByWidth(com.projecthero.mod.client.wolverine.WolverineTrackClient.name(), 70);
			tags.add(tag("tracking", 0xFFFFB347, name, com.projecthero.mod.client.wolverine.WolverineTrackClient.distance()));
		}
		st.tags(tags);
`],
[`		st.moveList(rows);
	}
`, `		rows.add(MoveListOverlay.Row.of(MoveListOverlay.key(7), Component.translatable("projecthero.wolverine.ability.sniff"),
				Component.translatable("projecthero.wolverine.ability.scent_track"), Component.translatable("projecthero.wolverine.ability.focus")));
		st.moveList(rows);
	}

	private static VanillaHud.Tag tag(String key, int colour, Object... args) {
		Object[] shown = new Object[args.length];
		for (int i = 0; i < args.length; i++) {
			shown[i] = args[i] instanceof Float f ? String.valueOf(Math.round(f)) : args[i];
		}
		return new VanillaHud.Tag(Component.translatable("hud.projecthero.wolverine." + key, shown).getString(), colour);
	}
`],
['import com.projecthero.mod.wolverine.WolverineConfig;\n', 'import com.projecthero.mod.wolverine.WolverineConfig;\nimport com.projecthero.mod.wolverine.WolverinePassives;\n'],
]);
