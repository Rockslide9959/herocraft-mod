// v0.18.2: en_us keys for The World, Tusk and Mandom -- added key by key after the Stand block (CRLF kept), a few existing values
// updated in place (the chapter title, the Arrow's pool, the commands). node add_lang.js <en_us.json>
const fs = require('fs');
const f = process.argv[2];
let raw = fs.readFileSync(f, 'utf8');
const crlf = raw.includes('\r\n');
let s = raw.replace(/\r\n/g, '\n');
const cur = JSON.parse(s);

// The World's shared moves: Star Platinum's text, in DIO's names
const swap = t => t.replace(/Star Platinum/g, 'The World').replace(/Platinum Smash/g, 'Muda Smash').replace(/ORA Barrage/g, 'MUDA Barrage')
	.replace(/ORAAA Uppercut/g, 'Muda Kick').replace(/Star Breaker/g, 'WRYYY Breaker').replace(/Ora Chase/g, 'Muda Chase')
	.replace(/Star Finger/g, 'a Knife Throw').replace(/ORA ORA ORA/g, 'MUDA MUDA MUDA').replace(/\bORA\b/g, 'MUDA').replace(/Jotaro/g, 'DIO');
const sp = k => swap(cur['projecthero.stand.move.' + k] || '');

const add = {
	// names
	'projecthero.hero_tier.stand_the_world': 'Stand (The World)',
	'projecthero.hero_tier.stand_tusk': 'Stand (Tusk)',
	'projecthero.hero_tier.stand_mandom': 'Stand (Mandom)',
	'projecthero.stand.the_world': 'The World',
	'projecthero.stand.tusk': 'Tusk',
	'projecthero.stand.mandom': 'Mandom',
	'entity.projecthero.throwing_knife': 'Throwing Knife',
	'entity.projecthero.tusk_nail': 'Spinning Nail',
	'entity.projecthero.spin_hole': 'Spin Hole',
	'entity.projecthero.slow_dancer': 'Slow Dancer',
	'message.projecthero.stand.no_target': 'No target in sight',
	// The World: shared moves under DIO's names
	'projecthero.stand.move.muda_smash': 'Muda Smash', 'projecthero.stand.move.muda_smash.desc': sp('platinum_smash.desc'),
	'projecthero.stand.move.muda_barrage': 'MUDA Barrage', 'projecthero.stand.move.muda_barrage.desc': sp('ora_barrage.desc'),
	'projecthero.stand.move.muda_chase': 'Muda Chase', 'projecthero.stand.move.muda_chase.desc': sp('ora_chase.desc'),
	'projecthero.stand.move.tw_stand_jump': 'Stand Jump', 'projecthero.stand.move.tw_stand_jump.desc': sp('stand_jump.desc'),
	'projecthero.stand.move.wryyy_breaker': 'WRYYY Breaker', 'projecthero.stand.move.wryyy_breaker.desc': sp('star_breaker.desc'),
	'projecthero.stand.move.tw_guard': 'Stand Guard', 'projecthero.stand.move.tw_guard.desc': sp('stand_guard.desc'),
	'projecthero.stand.move.tw_grab': 'Stand Grab', 'projecthero.stand.move.tw_grab.desc': sp('stand_grab.desc'),
	'projecthero.stand.move.muda_kick': 'Muda Kick', 'projecthero.stand.move.muda_kick.desc': sp('ora_uppercut.desc'),
	'projecthero.stand.move.summon.desc_the_world': sp('summon.desc'),
	// The World: its own
	'projecthero.stand.move.knife_throw': 'Knife Throw',
	'projecthero.stand.move.knife_throw.desc': 'A fan of 5 steel knives along your look, 7 damage each. In stopped time they fly a moment and hang in the air, then all land when time resumes. 10 Stamina, 4 s.',
	'projecthero.stand.move.road_roller': 'Road Roller Da!',
	'projecthero.stand.move.road_roller.desc': 'A road roller drops out of the sky onto the creature you aim at (or the block you look at), up to 24 blocks away. It lands after 0.6 s: 34 damage to everything within 3.5 blocks, stunned for 1 s. 25 Stamina, 30 s.',
	'projecthero.stand.move.time_step': 'Time Skip Step',
	'projecthero.stand.move.time_step.desc': 'Stop time for an instant and step: behind the creature you aim at (16 blocks), facing its back, or else 8 blocks forward, short of walls. 12 Stamina, 6 s.',
	'projecthero.stand.move.za_warudo': 'ZA WARUDO',
	'projecthero.stand.move.za_warudo.desc': 'ULTIMATE. "ZA WARUDO! Toki wo tomare!" Time stops across your whole dimension for a flat 9 seconds (DIO\'s record), paid up front: 40 Stamina, no drain. Only you move -- and Star Platinum users, who move in your stop as you do in theirs. Your hits are held back and land together, 30% harder, when time resumes. You walk, not fly. Shift+Z again ends it early. 100 s cooldown.',
	'projecthero.stand.move.knife_ring': 'Knife Ring',
	'projecthero.stand.move.knife_ring.desc': '8 knives appear in a ring around the creature you aim at (20 blocks), all pointing in, and close on it: 7 damage each. Best in stopped time, where they hang just short of the target until time resumes. 15 Stamina, 14 s.',
	// Tusk
	'projecthero.stand.move.summon.desc_tusk': 'Tusk appears at your shoulder: a small figure that grows with each Act. H again and it hides. Any move calls it out.',
	'projecthero.stand.move.nail_shot': 'Nail Shot',
	'projecthero.stand.move.nail_shot.desc': 'Act 1. Fire one spinning fingernail: 6 damage. Uses 1 of your 10 nails (one grows back every 1.5 s). 0.3 s.',
	'projecthero.stand.move.nail_volley': 'Nail Volley',
	'projecthero.stand.move.nail_volley.desc': 'Act 1. Up to 5 nails at once in a tight fan, 5 damage each (as many as you have). 8 Stamina, 4 s.',
	'projecthero.stand.move.golden_rectangle': 'Golden Rectangle',
	'projecthero.stand.move.golden_rectangle.desc': 'Act 2. A golden nail spun on the Golden Rectangle: 10 damage, and where it strikes a hole opens and chases the nearest enemy within 16 blocks for 6 s, cutting 3 damage every 0.5 s. Up to 4 holes. 10 Stamina, 3 s.',
	'projecthero.stand.move.hole_hunt': 'Hole Hunt',
	'projecthero.stand.move.hole_hunt.desc': 'Act 2. Every hole of yours turns on the creature you aim at (or the nearest to it) and chases twice as fast for 3 s. Needs a hole. 8 Stamina, 5 s.',
	'projecthero.stand.move.tusk_leap': 'Leap',
	'projecthero.stand.move.tusk_leap.desc': 'Push off with your arms: a leap about 7 blocks forward and 2 up. No fall damage from it. 6 Stamina, 2.5 s.',
	'projecthero.stand.move.wormhole_travel': 'Wormhole Travel',
	'projecthero.stand.move.wormhole_travel.desc': 'Act 3. Tusk shoots you into your own wormhole: you come out up to 14 blocks along your look, through walls. Uses a nail. 15 Stamina, 8 s.',
	'projecthero.stand.move.wormhole_shot': 'Wormhole Shot',
	'projecthero.stand.move.wormhole_shot.desc': 'Act 3. A nail into a wormhole that opens beside the creature you look toward, up to 32 blocks away. Walls don\'t matter. 14 damage. 14 Stamina, 5 s.',
	'projecthero.stand.move.infinite_rotation': 'Infinite Rotation',
	'projecthero.stand.move.infinite_rotation.desc': 'Act 4, only on horseback. The Golden Spin nail: 9 damage, and what it hits keeps spinning for 10 s -- 5 damage every 0.5 s straight through armour, slowed the whole time. 30 Stamina, 40 s.',
	'projecthero.stand.move.slow_dancer': 'Call Slow Dancer',
	'projecthero.stand.move.slow_dancer.desc': 'Whistle: your horse Slow Dancer comes to you, saddled (a new one if yours is gone). On any horse you ride 50% faster. 10 s.',
	'projecthero.stand.move.regrow_nails': 'Regrow Nails',
	'projecthero.stand.move.regrow_nails.desc': 'All 10 nails grow back at once. 20 Stamina, 20 s.',
	'projecthero.stand.move.crippled': 'Johnny\'s Legs',
	'projecthero.stand.move.crippled.desc': 'You can\'t walk: on foot you crawl, about 1 block tall. Sprint to run (still slow). Your jump carries you forward over 1-block gaps, X leaps further, and on a horse you are fast.',
	'message.projecthero.tusk.locked': 'Act %s is locked: %s more Tusk XP',
	'message.projecthero.tusk.need_horse': 'Act 4 only works on horseback',
	'message.projecthero.tusk.no_nails': 'No nails left',
	'message.projecthero.tusk.no_holes': 'No holes to send',
	'message.projecthero.tusk.no_room': 'No room on the other side',
	'message.projecthero.tusk.act': 'Tusk Act %s',
	'message.projecthero.tusk.unlocked': 'Tusk Act %s unlocked!',
	'message.projecthero.tusk.unlocked_title': 'TUSK ACT %s',
	'message.projecthero.tusk.unlocked_2': 'The Golden Rectangle: nails that leave chasing holes',
	'message.projecthero.tusk.unlocked_3': 'Wormholes: shoot through them, travel through them',
	'message.projecthero.tusk.unlocked_4': 'Infinite Rotation (on horseback)',
	'hud.projecthero.tusk.act': 'Act %s/%s',
	'hud.projecthero.tusk.max': 'MAX',
	'hud.projecthero.tusk.nails': 'Nails',
	'screen.projecthero.stand_menu.tusk_act': 'Act %s',
	'screen.projecthero.stand_menu.tusk_acts': 'Acts',
	'screen.projecthero.stand_menu.tusk_xp': 'Tusk XP %s / %s for Act %s. Earned by hitting with Tusk (+10 a kill).',
	'screen.projecthero.stand_menu.tusk_xp_max': 'Tusk XP %s. Every Act is open.',
	'screen.projecthero.stand_menu.tusk_act_tag': 'Act %s',
	// Mandom
	'projecthero.stand.move.summon.desc_mandom': 'Mandom shows on your wrist like a watch. H again and it hides. Its rewind works either way.',
	'projecthero.stand.move.revolver_shot': 'Revolver Shot',
	'projecthero.stand.move.revolver_shot.desc': 'Ringo\'s revolver: one shot at what you aim at, up to 48 blocks, 9 damage. 6 rounds; it reloads itself 2 s after the last.',
	'projecthero.stand.move.fan_the_hammer': 'Fan the Hammer',
	'projecthero.stand.move.fan_the_hammer.desc': 'Every round left, one every 0.15 s, 6 damage each. 3 s.',
	'projecthero.stand.move.sidestep': 'Sidestep',
	'projecthero.stand.move.sidestep.desc': 'A quick 5-block dash to the side you are strafing (right if you aren\'t), or back if you are backing off. 8 Stamina, 2.5 s.',
	'projecthero.stand.move.mandom_rewind': 'Rewind',
	'projecthero.stand.move.mandom_rewind.desc': 'Mandom turns the whole world back 6 seconds: blocks, creatures (the dead come back), what was dropped or fired since, your squad and you. Only you remember: your rounds, Stamina and cooldowns stay as they are now. Other players outside your squad are never moved. 6 s cooldown.',
	'projecthero.stand.move.revolver_reload': 'Reload',
	'projecthero.stand.move.revolver_reload.desc': 'A full cylinder in 1 second.',
	'message.projecthero.mandom.no_history': 'Nothing to rewind to yet',
	'message.projecthero.mandom.rewound': 'Mandom: %s seconds back',
	'hud.projecthero.mandom.rounds': 'Rounds',
	'hud.projecthero.mandom.reloading': 'Reloading',
	'screen.projecthero.stand_menu.mandom_title': 'Mandom',
	'screen.projecthero.stand_menu.mandom_info': 'V turns the world back %s seconds; %s s cooldown. The world keeps a rolling 6-second history while you hold Mandom (in your dimension).',
	'screen.projecthero.stand_menu.muda_text': 'MUDA text: %s',
	'screen.projecthero.stand_menu.muda_text.tip': 'Floating MUDA MUDA MUDA over the barrage (other Stand users see it too).',
	// Guidebook
	'projecthero.guide.stand.the_world': 'The World',
	'projecthero.guide.stand.the_world.body': 'DIO\'s Stand. A puncher like Star Platinum (the same fists, under DIO\'s names), with throwing knives, a road roller from the sky and a step through stopped time. Stats: Power A, Speed A, Range C, Stamina A, Precision B, Potential B.',
	'projecthero.guide.stand.the_world.time_stop': 'ZA WARUDO',
	'projecthero.guide.stand.the_world.time_stop.body': 'The World\'s time stop is a flat 9 seconds paid up front (40 Stamina, no drain), 100 s cooldown, and you walk rather than fly. The World and Star Platinum users move in each other\'s stopped time.',
	'projecthero.guide.stand.tusk': 'Tusk',
	'projecthero.guide.stand.tusk.body': 'Johnny Joestar\'s Stand: a small figure at your shoulder that fires your spinning fingernails. You have 10 nails; one grows back every 1.5 s. Act 1 stats: Power E, Speed E, Range E, Stamina B, Precision E, Potential A (they rise with each Act).',
	'projecthero.guide.stand.tusk.acts': 'Acts',
	'projecthero.guide.stand.tusk.acts.body': 'Tusk XP comes from hitting with Tusk (the damage dealt, +10 a kill). Act 2 opens at 150, Act 3 at 400, Act 4 at 800. There is no Act key: use a move of an Act and Tusk switches to it. Act 4 only works on horseback. The HUD and the Stand Menu show your Act and XP.',
	'projecthero.guide.stand.tusk.crippled': 'Johnny\'s legs',
	'projecthero.guide.stand.tusk.crippled.body': 'With Tusk you can\'t walk: on foot you crawl, about 1 block tall and slow (sprint to run, still slow). Your jump carries you forward over 1-block gaps, X leaps about 7 blocks, and V whistles for your horse Slow Dancer. Any horse you ride runs 50% faster.',
	'projecthero.guide.stand.mandom': 'Mandom',
	'projecthero.guide.stand.mandom.body': 'Ringo Roadagain\'s Stand. It has no fists: its power is time. You fight with Ringo\'s revolver. Stats: Power none, Speed A, Range none, Stamina E, Precision none, Potential C.',
	'projecthero.guide.stand.mandom.rewind': 'Six seconds',
	'projecthero.guide.stand.mandom.rewind.body': 'While you hold Mandom the world keeps a rolling 6-second history. V turns everything back 6 seconds, like Viperion\'s Second Chance: blocks, creatures, the dead, dropped items, your squad and you. Only you remember -- your own rounds, Stamina and cooldowns are not undone. 6 s cooldown.',
	// subtitles
	'subtitles.projecthero.stand.the_world.summon': 'The World appears',
	'subtitles.projecthero.stand.the_world.dismiss': 'The World fades',
	'subtitles.projecthero.stand.the_world.muda': 'Stand shouts MUDA',
	'subtitles.projecthero.stand.the_world.muda_barrage': 'MUDA MUDA MUDA',
	'subtitles.projecthero.stand.the_world.muda_finisher': 'MUDAAA!',
	'subtitles.projecthero.stand.the_world.wryyy': 'WRYYY!',
	'subtitles.projecthero.stand.the_world.time_stop': 'ZA WARUDO!',
	'subtitles.projecthero.stand.the_world.time_resume': 'Time resumes',
	'subtitles.projecthero.stand.the_world.kick': 'Stand kicks',
	'subtitles.projecthero.stand.the_world.knife_throw': 'Knives thrown',
	'subtitles.projecthero.stand.the_world.road_roller': 'ROAD ROLLER DA!',
	'subtitles.projecthero.stand.the_world.time_step': 'Time skips',
	'subtitles.projecthero.stand.tusk.summon': 'Tusk appears',
	'subtitles.projecthero.stand.tusk.nail_shot': 'Nail fired',
	'subtitles.projecthero.stand.tusk.golden_nail': 'Golden nail spins',
	'subtitles.projecthero.stand.tusk.hole': 'Spin hole opens',
	'subtitles.projecthero.stand.tusk.wormhole': 'Wormhole opens',
	'subtitles.projecthero.stand.tusk.infinite_rotation': 'Infinite rotation',
	'subtitles.projecthero.stand.tusk.act_change': 'Tusk changes Act',
	'subtitles.projecthero.stand.tusk.leap': 'Johnny leaps',
	'subtitles.projecthero.stand.tusk.whistle': 'Whistle for horse',
	'subtitles.projecthero.stand.mandom.summon': 'Mandom ticks',
	'subtitles.projecthero.stand.mandom.rewind': 'Time rewinds',
	'subtitles.projecthero.stand.mandom.revolver_shot': 'Revolver fires',
	'subtitles.projecthero.stand.mandom.reload': 'Revolver reloads',
	'subtitles.projecthero.stand.mandom.empty_click': 'Revolver clicks empty',
};
const replace = {
	'projecthero.guide.stand': 'Stands',
	'projecthero.guide.stand.body': 'A Stand is a fighting spirit that stands beside its user. Four can awaken: Star Platinum (overwhelming fists and the power to stop time), The World (DIO\'s fists, knives and a 9-second time stop), Tusk (spinning nails that grow through four Acts) and Mandom (turns the world back six seconds).',
	'projecthero.guide.stand.arrow.body': 'Found in desert pyramid chests, trail ruins (archaeology) and ancient city chests. Right-click to stab yourself: it costs 4 hearts and awakens a random Stand -- Star Platinum, The World, Tusk or Mandom. It replaces your Primary power, and random serums never give one.',
	'projecthero.guide.stand.commands.body': '/projecthero power grant <player> stand_star_platinum (or stand_the_world, stand_tusk, stand_mandom) awakens that Stand. Every Stand user has Regeneration I. Ops: /projecthero power tune stand stamina <0-100>, cooldowns.',
};
for (const [k, v] of Object.entries(replace)) {
	const re = new RegExp('(\\n  ' + JSON.stringify(k).replace(/[.*+?^${}()|[\]\\]/g, '\\$&') + ': )"(?:[^"\\\\]|\\\\.)*"');
	if (!re.test(s)) throw new Error('missing ' + k);
	s = s.replace(re, (m, a) => a + JSON.stringify(v));
}
const anchor = '\n  "subtitles.projecthero.stand.awaken": ';
const ai = s.indexOf(anchor);
if (ai < 0) throw new Error('anchor');
const lineEnd = s.indexOf('\n', ai + 1);
let block = '';
let n = 0;
for (const [k, v] of Object.entries(add)) {
	if (k in cur) continue;
	if (!v) throw new Error('empty ' + k);
	block += '\n  ' + JSON.stringify(k) + ': ' + JSON.stringify(v) + ',';
	n++;
}
// the anchor line must end with a comma (it is not the last key)
let line = s.slice(ai, lineEnd);
if (!line.trimEnd().endsWith(',')) throw new Error('anchor is last');
s = s.slice(0, lineEnd) + block + s.slice(lineEnd);
JSON.parse(s);
fs.writeFileSync(f, crlf ? s.replace(/\n/g, '\r\n') : s);
console.log('added ' + n + ', replaced ' + Object.keys(replace).length);
