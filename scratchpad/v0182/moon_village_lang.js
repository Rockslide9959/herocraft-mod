// v0.18.2 Moon villages: lang and sounds.json entries, merged key by key (existing keys are updated in place).
// node scratchpad/v0182/moon_village_lang.js
'use strict';
const fs = require('fs'), path = require('path');
const A = path.join(__dirname, '..', '..', 'src/main/resources/assets/projecthero');
function merge(file, add) {
  let s = fs.readFileSync(file, 'utf8'); const eol = s.includes('\r\n') ? '\r\n' : '\n', cur = JSON.parse(s), fresh = [];
  for (const [k, v] of Object.entries(add)) {
    if (!(k in cur)) fresh.push([k, v]);
    else if (typeof v === 'string' && cur[k] !== v) s = s.replace(JSON.stringify(k) + ': ' + JSON.stringify(cur[k]), () => JSON.stringify(k) + ': ' + JSON.stringify(v));
  }
  if (fresh.length) s = s.replace(/\s*\}\s*$/, () => ',' + eol + fresh.map(([k, v]) => '  ' + JSON.stringify(k) + ': ' + JSON.stringify(v, null, 2).replace(/\n/g, eol + '  ')).join(',' + eol) + eol + '}' + eol);
  JSON.parse(s); fs.writeFileSync(file, s); console.log(path.basename(file), 'new keys:', fresh.length);
}
const L = {}, P = 'projecthero.';
const names = { moonwood_stem: 'Moonwood Stem', moonwood_planks: 'Moonwood Planks', moonwood_slab: 'Moonwood Slab', moonwood_stairs: 'Moonwood Stairs', moonwood_fence: 'Moonwood Fence', rope_rail: 'Rope Rail', woven_rope: 'Woven Rope', crystal_lantern: 'Crystal Lantern', ember_lantern: 'Ember Lantern', moon_crystal: 'Moonfolk Crystal', moon_crystal_cluster: 'Moonfolk Crystal Cluster', moonmoss: 'Moonmoss', moonmoss_strands: 'Moonmoss Strands', moonglow_cap_block: 'Moonglow Cap Block', moonglow_mushroom: 'Moonglow Mushroom', air_bloom: 'Air Bloom', moon_plaster: 'Moon Plaster', moonweave_indigo: 'Indigo Moonweave', moonweave_ochre: 'Ochre Moonweave', moonweave_rose: 'Rose Moonweave', moonweave_rug_indigo: 'Indigo Moonweave Rug', moonweave_rug_ochre: 'Ochre Moonweave Rug', moonweave_rug_rose: 'Rose Moonweave Rug', sleeping_mat: 'Sleeping Mat', moon_jar: 'Moonfolk Jar', drying_mushrooms: 'Drying Mushrooms', air_veil: 'Air Veil', village_heart: 'Hearth Crystal', mural_maw: 'Wall Painting', mural_folk: 'Wall Painting', mural_horn: 'Wall Painting' };
for (const k in names) L['block.' + P + k] = names[k];
Object.assign(L, {
  'item.projecthero.moonglow_cap': 'Moonglow Cap', 'item.projecthero.moonglow_cap.desc': 'Moonstep for 20 seconds: you fall slowly and jump higher.',
  'item.projecthero.moon_bun': 'Moon Bun', 'item.projecthero.moon_bun.desc': 'Moonstep for 90 seconds: you fall slowly and jump higher.',
  'item.projecthero.moonglow_stew': 'Moonglow Stew', 'item.projecthero.moonglow_stew.desc': 'Moonstep for 5 minutes: you fall slowly and jump higher.',
  'item.projecthero.moonsteel_sword': 'Moonsteel Sword', 'item.projecthero.moonsteel_spear': 'Moonsteel Spear', 'item.projecthero.crescent_axe': 'Crescent Axe',
  'item.projecthero.bone_horn': 'Bone Horn', 'item.projecthero.bone_horn.desc': 'Blow it at the bottom of the Maw to wake what sleeps there. It never wears out.',
  'item.projecthero.maw_compass': 'Maw Compass', 'item.projecthero.maw_compass.desc': 'Points to the Maw. Works on the Moon.',
  'item.projecthero.moonfolk_spawn_egg': 'Moonfolk Spawn Egg',
  'effect.projecthero.moonstep': 'Moonstep',
  'entity.projecthero.moonfolk': 'Moonfolk', 'entity.projecthero.moonfolk.elder': 'Moonfolk Elder', 'entity.projecthero.moonfolk.miner': 'Moonfolk Miner', 'entity.projecthero.moonfolk.air_keeper': 'Air Keeper', 'entity.projecthero.moonfolk.farmer': 'Moonfolk Farmer', 'entity.projecthero.moonfolk.smith': 'Moonfolk Smith', 'entity.projecthero.moonfolk.folk': 'Moonfolk', 'entity.projecthero.moonfolk.child': 'Moonfolk Child',
  'structure.projecthero.moon_village': 'Moon Village',
  'hud.projecthero.space.fresh_air': 'Fresh air',
  'hud.projecthero.moon_village': 'Moon Village', 'hud.projecthero.moon_village.trust': 'Trust %s/%s', 'hud.projecthero.moon_village.see_elder': 'See the Elder', 'hud.projecthero.moon_village.horn': 'Blow the horn in the Maw', 'hud.projecthero.moon_village.beaten': 'Friend of the Moonfolk',
  'message.projecthero.moonfolk.trust': 'Trust %s/%s', 'message.projecthero.moonfolk.trust_lost': 'You lost their trust: %s/%s',
  'message.projecthero.moonfolk.trusted': 'The Moonfolk trust you. Their Elder wants to talk to you.',
  'message.projecthero.moonfolk.horn': 'The Elder gives you the Bone Horn. Blow it at the bottom of the Maw.',
  'message.projecthero.moonfolk.compass': 'The Maw Compass points to the nearest Maw, about %s blocks away.',
  'message.projecthero.moonfolk.no_maw': 'The Elder knows of no Maw near here. Ask again in another village.',
  'message.projecthero.moonfolk.beaten': 'The Moon Eater is dead. Every Moon village will sell to you for less from now on.',
  'message.projecthero.moonfolk.party': 'The Moonfolk know what you did. They are cheering for you!',
  'message.projecthero.moonfolk.refuse.0': 'They turn away from you. Give them a minute.',
  'message.projecthero.moonfolk.folk.0': 'You breathe our air now. Be welcome.', 'message.projecthero.moonfolk.folk.1': 'The Air Blooms make every breath down here. Mind your feet.', 'message.projecthero.moonfolk.folk.2': 'Have you seen the paintings in the Elder\'s hall?', 'message.projecthero.moonfolk.folk.3': 'Some nights the floor hums. We don\'t talk about it.', 'message.projecthero.moonfolk.folk.4': 'We lived up there once, under the blue star.', 'message.projecthero.moonfolk.folk.5': 'Trade with us. That is how the Elder gets to know you.',
  'message.projecthero.moonfolk.child.0': 'Are you from the blue star?', 'message.projecthero.moonfolk.child.1': 'I can jump higher than you!', 'message.projecthero.moonfolk.child.2': 'Why are your eyes so small?',
  'message.projecthero.moonfolk.thanks.0': 'The floor is quiet now. Thank you.', 'message.projecthero.moonfolk.thanks.1': 'We are painting you on the wall next.',
  'message.projecthero.moon_maw.stirs': 'Far below you, something huge turns over. It is not ready to wake yet.',
  'screen.projecthero.elder.title': 'The Elder', 'screen.projecthero.elder.trust': 'Trust: %s of %s trades',
  'screen.projecthero.elder.stranger': 'You came down through the Veil, so you are our guest. But I do not know you yet, and what lies below us is not a story for strangers. Trade with my people. Then come back to me.',
  'screen.projecthero.elder.quest': 'You have dealt fairly with us, so listen. Something sleeps at the bottom of the Maw. It ate our cities, and one day it will wake. Better it wakes when you choose. Bring me three things and I will finish the horn that calls it.',
  'screen.projecthero.elder.horn': 'The horn is yours. Follow the compass to the Maw, climb down to the very bottom, and blow. If you lose the horn or the compass, come to me, or to the Elder of any village.',
  'screen.projecthero.elder.beaten': 'For the first time in a thousand years the floor is quiet. My people will never ask full price of you again. Sit with us. There is always stew.',
  'screen.projecthero.elder.hint.lurker_claw': 'Lurkers hide under the Silver Dunes', 'screen.projecthero.elder.hint.astronaut_log': 'carried by lost astronauts', 'screen.projecthero.elder.hint.hollow_mask': 'Hollows wear them in the Shadow Craters',
  'screen.projecthero.elder.given': 'Given', 'screen.projecthero.elder.have': 'You have it', 'screen.projecthero.elder.hand_over': 'Hand over', 'screen.projecthero.elder.compass': 'Where is the Maw?', 'screen.projecthero.elder.new_horn': 'I lost the horn', 'screen.projecthero.elder.close': 'Goodbye',
  'subtitles.projecthero.moonfolk_ambient': 'Moonfolk hums', 'subtitles.projecthero.moonfolk_yes': 'Moonfolk agrees', 'subtitles.projecthero.moonfolk_no': 'Moonfolk refuses', 'subtitles.projecthero.moonfolk_hurt': 'Moonfolk hurts', 'subtitles.projecthero.moonfolk_death': 'Moonfolk dies', 'subtitles.projecthero.moonfolk_cheer': 'Moonfolk cheers', 'subtitles.projecthero.air_veil': 'Air Veil shimmers', 'subtitles.projecthero.bone_horn': 'Bone Horn sounds', 'subtitles.projecthero.maw_rumble': 'Something stirs below',
  'projecthero.guide.space.moon_village': 'Moon Villages',
  'projecthero.guide.space.moon_village.body': 'People live under the Moon. Look for a long crack in the ground with blue light coming out of it, in any of the Moon\'s four biomes, or search for one with a tier 3 Locator. A ramp leads down the crack and round a deep well into a huge cave, so you can walk all the way in and out. Near the top you pass the Air Veil, a shimmering film that keeps the air in. Under it you breathe without a helmet, the O2 bar says Fresh air, and your own breath and an early Iron Man suit\'s reserve refill. Monsters can\'t pass the Veil and never spawn inside.',
  'projecthero.guide.space.moonfolk': 'The Moonfolk',
  'projecthero.guide.space.moonfolk.body': 'Tall, pale, big-eyed and friendly. They work, rest by the Hearth, stroll and sleep at their own hours; right-click one to talk or trade, and it wakes if it was asleep. They take Helium-3 Crystals, and each will also buy one thing from Earth. Miner: Moon Rock, Moonfolk Crystal, iron, gold, redstone, lapis and diamonds. Air Keeper: full Oxygen Tanks, refills, Space Helmets, Helium-3 Canisters. Farmer: Moonglow Caps, Moon Buns and Moonglow Stew, which give Moonstep (you fall slowly and jump higher, on any world). Smith: Moonsteel Sword, Moonsteel Spear (1 block more reach) and Crescent Axe, as strong as diamond and repaired with Helium-3 Crystals. Every player has their own stock, and it refills after 10 minutes. Don\'t hit them: it costs trust, and that one won\'t deal with you for a minute. A villager who dies is replaced after a Minecraft day.',
  'projecthero.guide.space.moon_quest': 'The Elder and the Maw',
  'projecthero.guide.space.moon_quest.body': 'The Elder sits in a painted hall. Make 9 trades with the Moonfolk, in any village, and the Elder trusts you; the top left of the screen shows your trust while you are in a village. Hitting a Moonfolk costs 2 trust, killing one costs 5. Then the Elder asks for a Lurker Claw, an Astronaut Log and a Hollow Mask. Bring them together or one at a time. In return you get the Bone Horn and a Maw Compass that points to the nearest Maw. Climb to the bottom of the Maw and blow the horn. That wakes the Eclipse Toad, so come ready to fight. Beat it and every Moon village sells to you for less, for good. The horn is never used up, and any Elder replaces a lost horn or compass for free. Everyone does this quest for themselves.',
});
merge(path.join(A, 'lang/en_us.json'), L);
const snd = (sub, files, extra = {}) => ({ subtitle: 'subtitles.projecthero.' + sub, sounds: files.map(f => ({ name: 'projecthero:moon/' + f, ...extra })) });
merge(path.join(A, 'sounds.json'), { moonfolk_ambient: snd('moonfolk_ambient', ['hum1', 'hum2', 'hum3']), moonfolk_yes: snd('moonfolk_yes', ['yes1', 'yes2']), moonfolk_no: snd('moonfolk_no', ['no1']), moonfolk_hurt: snd('moonfolk_hurt', ['hurt1', 'hurt2']), moonfolk_death: snd('moonfolk_death', ['death']), moonfolk_cheer: snd('moonfolk_cheer', ['cheer1', 'cheer2']), air_veil: snd('air_veil', ['veil']), bone_horn: snd('bone_horn', ['horn']), maw_rumble: snd('maw_rumble', ['rumble']) });
