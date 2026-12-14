// v0.18.7 Luffy: every en_us key, merged into en_us.json key by key (existing keys are replaced in place, new ones appended before
// the closing brace; CRLF kept). usage: node scratchpad/luffy/lang.js src/main/resources/assets/projecthero/lang/en_us.json
const fs = require('fs');
const L = {};
const k = (key, v) => { L[key] = v; };

// ---- the fruit
k('item.projecthero.gum_gum_fruit', 'Gum-Gum Fruit');
k('item.projecthero.gum_gum_fruit.tooltip', 'Eat it to become Luffy: a rubber body and seven Gears. Replaces your Primary power.');
k('item.projecthero.gum_gum_fruit.tooltip2', 'One Devil Fruit per body. A second one kills you. You can never swim again.');
k('projecthero.jei.gum_gum_fruit', 'Found in shipwreck treasure chests and buried treasure (about 1 in 33 each), and dropped by the big bosses (Titan, Darkseid, Galactus, Doctor Doom, Thragg and the rest: 1 in 5 for each player who helped win). Eat it to become Luffy: a rubber body, Stamina and seven Gears (H). A second Devil Fruit kills you. Random serums never give it.');

// ---- gears
const gears = {
  base: ['Base', 'Base', 'The rubber body: punches that reach 12 blocks, grabs and swings. Stamina refills here.'],
  gear2: ['Gear 2', 'Gear 2', 'Pumped blood: pink skin and steam, 40% faster, the Jet moves. Drains stamina while on.'],
  gear3: ['Gear 3', 'Gear 3', 'Bone balloon: giant inflated fists and feet. Slow, huge areas, every move costs a lot.'],
  boundman: ['Gear 4: Boundman', 'Bound', 'A bulky bouncing body: free flight (X), Kong punches. 30 s shrunk and powerless after.'],
  snakeman: ['Gear 4: Snakeman', 'Snake', 'Lean and quick, black arms: fast punches that home in and bend round walls. 30 s lockout after.'],
  tankman: ['Gear 4: Tankman', 'Tank', 'Round and swollen: shrugs hits off, stores them (C) and fires them back (hold G). 30 s lockout after.'],
  gear5: ['Gear 5', 'Gear 5', 'The cartoon body: white, wreathed in cloud, supers up to 100. Stamina burns very fast, then 60 s exhausted.'],
};
for (const [g, [n, s, d]] of Object.entries(gears)) {
  k(`projecthero.luffy.gear.${g}`, n);
  k(`projecthero.luffy.gear.${g}.short`, s);
  k(`projecthero.luffy.gear.${g}.desc`, d);
}

// ---- moves: [name, what it does]
const M = {
  base: {
    r: ['Gum-Gum Pistol', 'The arm stretches out 12 blocks and snaps back with a punch.'],
    sr: ['Gum-Gum Gatling', 'A flurry of stretched punches into everything in front.'],
    g: ['Gum-Gum Rifle', 'A twisted arm unwinds into a spinning punch that throws hard.'],
    hg: ['Gum-Gum Bazooka', 'Both palms shove forward: short reach, huge knockback.'],
    sg: ['Gum-Gum Whip', 'A stretched leg sweeps all the way round him.'],
    x: ['Gum-Gum Rocket', 'Grab a block or creature and slingshot yourself to it.'],
    sx: ['Rubber Swing', 'Grab something high ahead and swing forward.'],
    c: ['Gum-Gum Balloon', 'Puff up: blows are halved and thrown back, shots bounce off.'],
    sc: ['Gum-Gum Stamp', 'A stretched kick that knocks the target up.'],
    z: ['Gum-Gum Axe', 'A leg rises high and comes down on the aimed spot.'],
    hz: ['Gum-Gum Storm', 'A storm of punches over a wide area ahead.'],
    sz: ['Gum-Gum Spear Rush', 'Fly to the target feet first and strike.'],
  },
  gear2: {
    r: ['Jet Pistol', 'A punch too fast to see, 16 blocks out.'],
    sr: ['Jet Gatling', 'Ten blurred punches into everything in front.'],
    g: ['Jet Rifle', 'A spinning jet punch that throws hard.'],
    hg: ['Jet Bazooka', 'A double palm shove at jet speed.'],
    sg: ['Jet Whip', 'A leg sweep so fast it whistles.'],
    x: ['Jet Rocket', 'A longer, faster slingshot grab.'],
    sx: ['Jet Step', 'Blink 9 blocks in a puff of steam.'],
    c: ['Jet Balloon', 'Puff up: blows halved and thrown back, shots bounce off.'],
    sc: ['Jet Stamp', 'A jet kick that knocks the target up.'],
    z: ['Jet Spear', 'Both feet together, driven 18 blocks into one target.'],
    hz: ['Red Hawk', 'A fist set alight by friction: a burning blast on the aimed spot.'],
    sz: ['Jet Culverin Dash', 'Fly to the target and hit it with a jet punch.'],
  },
  gear3: {
    r: ['Gigant Pistol', 'A giant inflated fist slams into the target and everything round it.'],
    sr: ['Elephant Gatling', 'Six giant fists pound the area in front.'],
    g: ['Gigant Rifle', 'A giant twisted fist that hits a crowd.'],
    hg: ['Elephant Gun', 'A giant fist dropped on the aimed spot.'],
    sg: ['Gigant Whip', 'A giant leg sweeps a wide circle.'],
    x: ['Gigant Rocket', 'Slingshot to a block or creature with giant fists out.'],
    sx: ['Rubber Swing', 'Grab something high ahead and swing forward.'],
    c: ['Gigant Balloon', 'A huge balloon guard that lasts longer.'],
    sc: ['Gigant Stamp', 'A giant foot stamps the aimed spot and throws things up.'],
    z: ['Gigant Axe', 'A giant leg comes down on the aimed spot.'],
    hz: ['Grizzly Magnum', 'Both giant fists come down together on the aimed spot.'],
    sz: ['Gigant Rocket Strike', 'Fly to the target and hit it with a giant fist.'],
  },
  boundman: {
    r: ['Kong Gun', 'A coiled fist fired 20 blocks: a heavy blast.'],
    sr: ['Kong Organ', 'Eight coiled fists fired in a row.'],
    g: ['Rhino Schneider', 'Both feet driven out together like a battering ram.'],
    hg: ['Leo Bazooka', 'A coiled double palm that throws enemies far.'],
    sg: ['Bound Whip', 'A bouncing leg sweep round him.'],
    x: ['Bounce Flight', 'Free flight on or off: bounce off the air itself.'],
    sx: ['Bound Leap', 'A huge bouncing leap.'],
    c: ['Kong Guard', 'Brace the bulk: blows halved and thrown back.'],
    sc: ['Rhino Stamp', 'Both feet stamp the aimed spot.'],
    z: ['Kong Rifle', 'A twisted coiled fist into one target and those near it.'],
    hz: ['King Kong Gun', 'A giant coiled fist on the aimed spot: a huge blast.'],
    sz: ['Rhino Rush', 'Fly at the target feet first.'],
  },
  snakeman: {
    r: ['Jet Culverin', 'A homing punch that finds the nearest target in front.'],
    sr: ['Black Mamba', 'Twelve homing punches that weave toward targets.'],
    g: ['Python', 'A punch that bends round walls to hit the target.'],
    hg: ['Snake Bazooka', 'A homing double palm.'],
    sg: ['Snake Whip', 'A long weaving leg sweep.'],
    x: ['Snake Dash', 'Slither forward, hitting everything on the way.'],
    sx: ['Coil Dodge', 'Coil aside: untouchable for a moment.'],
    c: ['Snake Guard', 'Coil round yourself: blows halved and thrown back.'],
    sc: ['Jet Stamp Gatling', 'A run of homing kicks.'],
    z: ['King Cobra', 'One huge homing punch that bends round walls.'],
    hz: ['Black Mamba Storm', 'Sixteen homing punches over a wide area.'],
    sz: ['Python Blitz', 'Fly to the target and strike.'],
  },
  tankman: {
    r: ['Cannon Fist', 'A heavy punch that hits a small area.'],
    sr: ['Tank Gatling', 'Eight heavy punches into the area in front.'],
    g: ['Chaser', 'Roll forward like a cannonball, hitting everything.'],
    hg: ['Cannonball Release', 'Fire back the damage Absorb stored.'],
    sg: ['Tank Stomp', 'Stamp round yourself, throwing things up.'],
    x: ['Tank Roll', 'A quick roll forward.'],
    sx: ['Brace', 'Dig in for 5 s: no knockback and less damage.'],
    c: ['Absorb', 'For 4 s every blow is stored instead of taken.'],
    sc: ['Tank Stamp', 'A heavy kick that knocks the target up.'],
    z: ['Champion Rifle', 'A twisted heavy punch into one target and those near it.'],
    hz: ['Tank Burst', 'Burst outward: a blast all round you.'],
    sz: ['Cannonball Dive', 'Fly to the target and crash into it.'],
  },
  gear5: {
    r: ['Dawn Pistol', 'A cartoon punch 24 blocks long.'],
    sr: ['Dawn Gatling', 'Ten huge cartoon punches.'],
    g: ['Lightning Grab', 'Catch a lightning bolt and throw it down the look line.'],
    hg: ['Dawn Bazooka', 'A double palm that blasts everything back.'],
    sg: ['Ground Grab', 'Lift the ground like rubber, swing it over and slam it down. Nothing is broken.'],
    x: ['Cloud Step', 'Free flight on or off: walk on the clouds.'],
    sx: ['Toon Dodge', 'Stretch out of the way: untouchable for a moment.'],
    c: ['Nika Balloon', 'A huge balloon guard.'],
    sc: ['Dawn Stamp', 'A giant cartoon kick that knocks the target up.'],
    z: ['Dawn Rocket', 'A twisted giant punch: up to 80.'],
    hz: ['Bajrang Gun', 'An enormous fist dropped on the aimed spot: up to 100.'],
    sz: ['Nika Lightning Dash', 'Fly to the target on a streak of lightning and strike.'],
  },
};
for (const [g, moves] of Object.entries(M)) for (const [slot, [n, d]] of Object.entries(moves)) {
  k(`projecthero.luffy.move.${g}_${slot}`, n);
  k(`projecthero.luffy.move.${g}_${slot}.desc`, d);
}
k('projecthero.luffy.move.armament', 'Armament Haki');
k('projecthero.luffy.move.armament.desc', 'Toggle: blackened arms, hits 20% harder and 30% of each goes through armour. Drains a little stamina.');
k('projecthero.luffy.move.observation', 'Observation Haki');
k('projecthero.luffy.move.observation.desc', 'Toggle: hostile mobs within 24 blocks glow and 1 in 4 of their blows and shots miss you. Drains a little stamina.');
k('projecthero.luffy.move.conqueror', "Conqueror's Haki");
k('projecthero.luffy.move.conqueror.desc', 'Hold V in Gear 5: a shout that drops weak hostile mobs within 24 blocks where they stand and stuns everything else, bosses for 2 s. 90 s cooldown.');

// ---- unlocks
k('projecthero.luffy.unlock.gear3', 'Gear 3 unlocked');
k('projecthero.luffy.unlock.gear4', 'Gear 4 unlocked: Boundman, Snakeman, Tankman');
k('projecthero.luffy.unlock.gear5', 'Gear 5 awakened');

// ---- messages
const msg = {
  title: 'GUM-GUM FRUIT', subtitle: 'Your body is rubber now',
  acquired: 'You ate the Gum-Gum Fruit. You are Luffy!',
  acquired_hint: 'H changes Gear (hold for the wheel). R, G, X, C, Z punch and stretch; V is Haki. Keep out of deep water. The I menu has every move.',
  no_power: "You don't have the Gum-Gum Fruit's power.", water: 'The sea drains your strength: no powers underwater.',
  shrunk: "You're shrunk and powerless after Gear 4.", exhausted: "You're exhausted after Gear 5: no Gears yet.",
  locked: '%s is not unlocked yet.', low_stamina: 'Not enough stamina.', gear_on: '%s!',
  shrunk_start: 'Gear 4 is over: shrunk and powerless for %s s.', exhausted_start: 'Gear 5 is over: exhausted for %s s.',
  out_of_stamina: 'Out of stamina: back to Base.', lockout_over: 'Your strength is back.',
  unlock_title: 'NEW GEAR',
  'unlocked.gear3': 'Gear 3 unlocked: giant inflated fists. Pick it on the Gear wheel (hold H).',
  'unlocked.gear4': 'Gear 4 unlocked: Boundman, Snakeman and Tankman. Each leaves you shrunk for 30 s when it ends.',
  'unlocked.gear5': 'Gear 5 awakened: the cartoon body. Hold V in Gear 5 for Conqueror\'s Haki.',
  nothing_stored: 'Nothing stored: Absorb (C) some blows first.', nothing_to_grab: 'Nothing in reach to grab.',
  conqueror_wait: "Conqueror's Haki is ready in %s s.", conqueror: "Conqueror's Haki! %s fainted.",
  absorb_full: 'Absorb is full.', gag: 'Blegh! It tastes awful...', drums: 'You hear drums...',
  awakened: 'The drums beat louder and louder. Gear 5!', fruit_drop: 'A strange swirled fruit falls from the defeated boss.',
  second_fruit: 'A second Devil Fruit tears your body apart.',
  armament_on: 'Armament Haki on', armament_off: 'Armament Haki off', observation_on: 'Observation Haki on', observation_off: 'Observation Haki off',
};
for (const [key, v] of Object.entries(msg)) k(`message.projecthero.luffy.${key}`, v);

// ---- HUD and screens
const hud = {
  stamina: 'Stamina', shrunk: 'Shrunk %s s', exhausted: 'Exhausted %s s', water: 'Underwater: powerless', wading: 'Wading: weakened',
  armament: 'Armament', observation: 'Observation', absorbed: 'Stored %s', flying: 'Flying', conqueror_wait: "Conqueror's %s s", conqueror_ready: "Conqueror's ready",
};
for (const [key, v] of Object.entries(hud)) k(`hud.projecthero.luffy.${key}`, v);
k('screen.projecthero.luffy.gear_wheel', 'Gear wheel');
k('screen.projecthero.luffy.gear_wheel.hint', 'Point at a Gear and let go of H');
k('screen.projecthero.luffy.progress.gear3', 'Locked. Use %s / %s Gear 2 moves.');
k('screen.projecthero.luffy.progress.gear4', 'Locked. Use %s / %s Gear 3 moves.');
k('screen.projecthero.luffy.progress.need_gear3', 'Locked. Unlock Gear 3 first.');
k('screen.projecthero.luffy.progress.gear5', 'Locked. Something awakens the first time you nearly die in Gear 4...');
k('screen.projecthero.luffy.progress.need_gear4', 'Locked. Unlock Gear 4 first.');
k('screen.projecthero.power_info.tab.luffy_moves', 'Moves');
k('screen.projecthero.power_info.tab.luffy_forms', 'Gears');

// ---- the Guidebook chapter
k('projecthero.guide.luffy', 'Luffy (Gum-Gum Fruit)');
k('projecthero.guide.luffy.tier', 'Hero-Tier power. Replaces your Primary power.');
k('projecthero.guide.luffy.body', 'Eat the Gum-Gum Fruit and your body turns to rubber. Your arms and legs stretch into punches, grabs and swings, and seven Gears change every move you have.');
const sections = {
  getting: ['Getting it', 'The Gum-Gum Fruit is purple with swirls. It turns up in shipwreck treasure chests and buried treasure (about 1 in 33 each). The big bosses drop one for 1 in 5 of the players who helped win (Titan, Darkseid, Galactus, Doctor Doom, Thragg and the rest). A world can hold several. Eating one plays a short scene, then you are Luffy. Random serums never give it.'],
  one_fruit: ['One fruit per body', 'Eating a second Devil Fruit kills you, even with a totem. That still counts after the power is taken away.'],
  water: ['The sea', 'Fully underwater you sink, every power switches off and your air runs out twice as fast. In water up to your waist you are weakened: moves cost 50% more stamina, hit 25% softer and you move slower.'],
  rubber: ['Rubber body', 'No fall damage (you bounce; sneak to land without bouncing). Lightning does nothing. Blunt and melee hits do 50% less. Arrows and bullets bounce off. Swords, axes and tridents cut you normally.'],
  stamina: ['Stamina', 'Your Meter bar. Gears and big moves drain it. It refills in Base, fastest when you rest for 3 s. Eating meat gives 30 at once. In a Gear at 0 you drop back to Base.'],
  gears: ['Gears (H)', 'Tap H for the next unlocked Gear, hold H for the Gear wheel, Shift+H to go back to Base. Gear 2 is ready at once. Gear 3 unlocks after 100 Gear 2 moves. Gear 4 (all three forms) unlocks after 60 Gear 3 moves. The wheel and the Gears tab show your progress.'],
  gear4: ['Gear 4', 'Boundman, Snakeman and Tankman each need 30 stamina to enter and drain 2.5 a second. When Gear 4 ends you are shrunk and powerless for 30 s.'],
  gear5: ['Gear 5', 'A one-time awakening. The first time a hit would bring you to 20% health or less in Gear 4, the hit is turned aside and the drums begin. Gear 5 is yours from then on. It needs 40 stamina to enter and burns 4 a second. When it ends you are exhausted for 60 s (no Gears). Hold V in Gear 5 for Conqueror\'s Haki.'],
  haki: ['Haki (V)', 'V toggles Armament Haki: blackened arms, 20% harder hits and 30% of each goes through armour. Shift+V toggles Observation Haki: hostile mobs near you glow and 1 in 4 of their blows and shots miss. Each drains 0.5 stamina a second.'],
  damage: ['Damage', 'Like Thor: ordinary moves 22-30, areas and big hitters 45-60, never more than 60 a hit. Gear 5\'s supers reach 70-100 (cap 100). Squadmates are never hit. Nothing breaks blocks: Ground Grab lifts copies of the ground and puts nothing back wrong.'],
};
for (const [s, [h, b]] of Object.entries(sections)) {
  k(`projecthero.guide.luffy.${s}_head`, h);
  k(`projecthero.guide.luffy.${s}_text`, b);
}
k('projecthero.guide.luffy.controls', 'Keys in every Gear');
k('projecthero.guide.luffy.gear_moves', 'Moves in %s');
k('projecthero.guide.luffy.commands', 'Commands (operators)');
k('projecthero.guide.luffy.commands.body', '/projecthero power grant luffy <player>. /projecthero power tune luffy: unlock gear3|boundman|snakeman|tankman|gear5|all, lock, gear <gear>, stamina <0-100>, uses <gear 2 moves> <gear 3 moves>, awaken (plays the Gear 5 scene), cooldowns.');

// ---- merge
const path = process.argv[2];
let text = fs.readFileSync(path, 'utf8');
const nl = text.includes('\r\n') ? '\r\n' : '\n';
const esc = (v) => JSON.stringify(v);
let added = 0, replaced = 0;
for (const [key, v] of Object.entries(L)) {
  const re = new RegExp('^(\\s*)' + esc(key).replace(/[.*+?^${}()|[\]\\]/g, '\\$&') + '\\s*:\\s*".*?(?<!\\\\)"(,?)\\s*$', 'm');
  if (re.test(text)) {
    text = text.replace(re, (all, ind, comma) => `${ind}${esc(key)}: ${esc(v)}${comma}`);
    replaced++;
  } else {
    const end = text.lastIndexOf('}');
    const before = text.slice(0, end).replace(/\s*$/, '');
    text = before + ',' + nl + '  ' + esc(key) + ': ' + esc(v) + nl + text.slice(end);
    added++;
  }
}
JSON.parse(text);
fs.writeFileSync(path, text);
console.log(`added ${added}, replaced ${replaced}`);
