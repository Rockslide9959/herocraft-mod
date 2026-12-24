// adds the Era III keys to en_us.json (key by key; existing keys are only changed where listed in CHANGE)
const fs=require('fs'),F='src/main/resources/assets/projecthero/lang/en_us.json';
let t=fs.readFileSync(F,'utf8'); const nl=t.includes('\r\n')?'\r\n':'\n'; const cur=JSON.parse(t);
const O='hud.projecthero.ironman.comic.',G='projecthero.guide.iron_man.comic.',P='projecthero.ironman_page.',C='message.projecthero.ironman.era3_call.';
const ADD={
'item.projecthero.arc_reactor_mk3':'Arc Reactor Mk3','item.projecthero.ai_core':'AI Core',
'item.projecthero.mark_11_blueprint':'Mk XI Sentinel Blueprint',
'item.projecthero.iron_man_mark_11_helmet':'Mk XI Sentinel Helmet','item.projecthero.iron_man_mark_11_chestplate':'Mk XI Sentinel Chestplate',
'item.projecthero.iron_man_mark_11_leggings':'Mk XI Sentinel Leggings','item.projecthero.iron_man_mark_11_boots':'Mk XI Sentinel Boots',
'projecthero.ironman.suit.mark_11.name':'Mk XI','projecthero.ironman.suit.mark_11.short':'Mk XI','projecthero.ironman.suit.mark_11.comic':'Sentinel',
'entity.projecthero.iron_man_aegis_dome':'Aegis Dome',
'screen.projecthero.ironman_comic.special.mark_11':'The protector: the biggest Energy Shield, the Aegis Dome, and armour that is strongest from the front',
'screen.projecthero.stark_workbench.era_live.3':'The Sentry Age: suits that guard, patrol and fly to you when you press C',
'projecthero.guide.iron_man.step.mark_11':'Develop the Mk XI Sentinel (Arc Reactor Mk3, AI Core, Hydraulic Frames)',
'projecthero.guide.iron_man.era3':'Era III: the Sentry Age',
'projecthero.guide.iron_man.era3.body':'After the Hulkbuster come the Sentry Age suits. Each needs an Arc Reactor Mk3 (an Advanced Arc Reactor, a Netherite Ingot, two Titanium-Gold Plates and a Stark Circuit) in its chestplate and an AI Core (a Suit Computer, a Targeting Module, an Echo Shard and two Amethyst Shards) in its helmet. SENTRY MODE: hold Shift+C to step out. Sneak + right-click the suit for Stay (guards its spot), Defense (covers you) or Follow; right-click it to walk back in. A parked suit runs on its real reactor charge: Stay is free and slowly fills it back up when things are quiet, Follow and Defense use a little every second and every shot costs some. Empty, it goes dark until it is back to 10%. A suit at 0 integrity shuts down but is never lost. THE C CALL: with no Iron Man suit on, tap C and the suit you parked last flies to you, opens and you step in, with no Stark Gear at all. With two or more parked, hold C to choose. It works from anywhere in the same dimension; further away takes longer and costs more charge. Sentries never hurt you, your squad, your pets or your base.',
'projecthero.guide.iron_man.mark_11':'Mk XI Sentinel',
'projecthero.guide.iron_man.mark_11.body':'The SENTINEL armour, built to protect: the biggest Energy Shield of any suit, a taunt, a leap to a friend and the Aegis Dome.',
[O+'e3mk11_bulwark_bash']:'Bulwark Bash',[G+'e3mk11_bulwark_bash']:'A shield-arm smash: 26 to everything in front within 6 blocks, a big shove and Slowness II for 2 s.',
[O+'e3mk11_guardians_challenge']:"Guardian's Challenge",[G+'e3mk11_guardians_challenge']:'A pulse out to 10 blocks: 16 damage, and every enemy it hits attacks you for 8 s. You take 30% less damage meanwhile.',
[O+'e3mk11_shield_charge']:'Shield Charge',[G+'e3mk11_shield_charge']:'Ram 12 blocks behind the shield: 22 damage, and enemies are carried along. Driving them into a wall adds 12.',
[O+'e3mk11_guardian_leap']:'Guardian Leap',[G+'e3mk11_guardian_leap']:'Jet to the friend you look at (up to 30 blocks) or to where you look. The landing hits for 18 within 4 blocks, and you and friends there get 4 bonus hearts for 8 s.',
[O+'e3mk11_aegis_dome']:'Aegis Dome',[G+'e3mk11_aegis_dome']:'Tap C: a dome reaching 7 blocks out from you, for 12 s or until it has taken 400 damage. It stops enemy shots and pushes enemies out; you and your friends walk and shoot through it.',
[O+'e3mk11_reactor_overload']:'Reactor Overload',[G+'e3mk11_reactor_overload']:'Hold C 1 s: the reactor surges and your next hit deals double damage.',
[P+'era.era3']:'Era III -- the Sentry Age: guards on its own and flies to you on C, runs on an Arc Reactor Mk3',
[P+'keys.intro.era3']:'Every key has a tap move and a Shift move, each on its own cooldown and each paid from the reactor; holding Shift+C steps you out into Sentry Mode. Damage is per hit (per bolt, per missile, per pulse). Hold Left Alt in game to read the key strip.',
[P+'wear.era3']:cur[P+'wear.era2'].replace(/^Era II suits are called to you, worn like armour or fitted by a Stark Gantry \(.*?all four carried\)\./,'Era III suits fly to you when you press C (left in Sentry Mode), and can be worn like armour or fitted by a Stark Gantry.'),
[P+'move.mark_11_sentry.desc']:'Hold Shift+C for half a second: you step out and the Sentinel stands guard, in the mode it had last. In Stay it covers 24 blocks (the others cover 20): a Repulsor Blast (18) every 1.5 s and four shoulder rockets (10 each) every 5 s. When you are within 10 blocks of it and under half health, or three enemies are that close to it, it raises its own dome (6 blocks, 8 s, 250 damage) every 40 s at most. Sneak + right-click it for Stay, Defense or Follow; right-click it to walk back in.',
[P+'move.era3_call']:'Call your suit',[P+'move.era3_call_cost']:'3% to 30% of its charge',
[P+'move.era3_call.desc']:'With no Iron Man suit on: the suit you parked last flies to you, lands with its back to you, opens and you step in. No Stark Gear needed. With two or more parked, hold C to choose from a list. Same dimension only; within 48 blocks it flies straight over, further away takes 2 s and 1 s more for every 80 blocks (20 s at most).',
[P+'mark_11.lore']:'The SENTINEL armour, built to protect the people beside you: the toughest of the Sentry Age suits and the slowest. It wears the Mk VI body for now.',
[P+'mark_11.passive']:'GUARD PLATING: hits from in front of you do 20%% less; hits from behind do 20%% more, so face what you fight. The Energy Shield on its weapon wheel is the biggest of any suit (180).',
[P+'mark_11.obtain']:'Fabricate it at the Stark Workbench (Era III tab) with a Mk XI Sentinel Blueprint, which unlocks once the whole Hulkbuster is built (Arc Reactor Mk3, AI Core, Hydraulic Frames).',
[P+'mark_11.wear']:'Hold Shift+C for half a second to step out into Sentry Mode; tap C with no suit on and it comes to you.',
[P+'mark_11.tips']:"Challenge a crowd, then raise the dome: enemies come for you and can't get in. Leap to a friend in trouble for the bonus hearts. Park it in Stay at your base.",
'projecthero.jei.ironman_mark_11':"Mk XI Sentinel armour: the protector. Repulsor Blast 18, hold R for 20 + 20, Shift+R a 10-shot Barrage (12 each), G Bulwark Bash 26, Shift+G Guardian's Challenge 16 (enemies attack you, you take 30% less), Z Arm Rocket 22, Shift+Z a vented Unibeam (18 every 0.5 s), X Shield Charge 22, Shift+X Guardian Leap 18, C Aegis Dome. Biggest Energy Shield of any suit (180).",
'projecthero.jei.ironman_mark_11.sentry':'Hold Shift+C: Sentry Mode. In Stay it guards 24 blocks and raises its own dome when you are hurt or three enemies are close.',
'projecthero.jei.ironman_era3.call':'Left in Sentry Mode, it flies to you when you press C with no Iron Man suit on. No Stark Gear needed. Hold C to choose when several are parked.',
'projecthero.jei.ironman_era3.parts':'For the Era III (Sentry Age) suits: the Arc Reactor Mk3 goes in each chestplate, the AI Core in each helmet. Craft them here or in the Stark Workbench.',
[C+'coming']:'%s is on its way',[C+'coming_far']:'%s is on its way: %s blocks, about %s s',[C+'on_its_way']:'Your suit is already on its way',
[C+'other_dimension']:"%s is parked in another dimension and can't reach you",[C+'wrecked']:"%s is at 0 integrity and can't fly",
[C+'low_charge']:'%s needs %s%% charge to reach you',[C+'lost']:"%s could not be reached",
};
function names(id,n,nm){ const o={['item.projecthero.'+id+'_blueprint']:'Mk '+n+' '+nm+' Blueprint',['projecthero.ironman.suit.'+id+'.name']:'Mk '+n,['projecthero.ironman.suit.'+id+'.short']:'Mk '+n,['projecthero.ironman.suit.'+id+'.comic']:nm,['projecthero.guide.iron_man.'+id]:'Mk '+n+' '+nm};
 for(const p of ['Helmet','Chestplate','Leggings','Boots']) o['item.projecthero.iron_man_'+id+'_'+p.toLowerCase()]='Mk '+n+' '+nm+' '+p; return o; }
// ---- Mk XII Wraith
Object.assign(ADD,names('mark_12','XII','Wraith'),{
'screen.projecthero.ironman_comic.special.mark_12':'The ghost: a full cloak, a stab from behind, an EMP, and a hidden scout in Sentry Mode',
'projecthero.guide.iron_man.step.mark_12':'Develop the Mk XII Wraith (Arc Reactor Mk3, AI Core, Stealth Coating)',
'projecthero.guide.iron_man.mark_12.body':'The WRAITH armour, built not to be seen: a cloak for suit and wearer, silent steps and jets, and the strongest opening hit of the Sentry Age.',
[O+'e3mk12_backstab_blink']:'Backstab Blink',[G+'e3mk12_backstab_blink']:'Appear behind the target you look at (12 blocks) and stab for 24. 50% more if it had not noticed you.',
[O+'e3mk12_blackout']:'Blackout',[G+'e3mk12_blackout']:'An EMP out to 14 blocks: 20 damage. Mobs freeze for 4 s, bosses are slowed for 3 s, and enemy Iron Man suits lose flight and moves for 3 s.',
[O+'e3mk12_ghost_step']:'Ghost Step',[G+'e3mk12_ghost_step']:'Dash 12 blocks, straight through mobs. It leaves an image of the suit behind that enemies attack for 3 s.',
[O+'e3mk12_full_cloak']:'Full Cloak',[G+'e3mk12_full_cloak']:'Toggle: suit and wearer vanish and mobs forget you unless you come within 3 blocks. Attacking shows you for 3 s, then the cloak returns. Your first hit out of the cloak does 60% more.',
[O+'e3mk12_ghost_net']:'Ghost Net',[G+'e3mk12_ghost_net']:'Tap C: marks up to 8 enemies within 40 blocks for 15 s. You and your squad see them through walls, and they take 15% more damage from all of you.',
[O+'e3mk12_reactor_overload']:cur[O+'e3mk11_reactor_overload'],[G+'e3mk12_reactor_overload']:cur[G+'e3mk11_reactor_overload'],
[P+'move.mark_12_sentry.desc']:'Hold Shift+C for half a second: you step out and the Wraith vanishes on the spot. Only you and your squad see it, as a ghost. Every enemy within 48 blocks of it shows through walls for you and your squad. It holds its fire (a silent Repulsor Blast, 15) unless it is in Defense or something hits you.',
[P+'mark_12.lore']:'The WRAITH armour, built not to be seen: the lightest and most fragile of the Sentry Age suits. It wears the Mk VI body for now.',
[P+'mark_12.passive']:'SILENT RUNNING: your steps, landings and jets make no sound, and sculk never hears you. The first hit out of Full Cloak does 60%% more. In water or rain the cloak leaks: drops show where you are, and mobs notice you from 10 blocks.',
[P+'mark_12.obtain']:'Fabricate it at the Stark Workbench (Era III tab) with a Mk XII Wraith Blueprint, which unlocks once the whole Mk XI Sentinel is built (Arc Reactor Mk3, AI Core, Stealth Coating).',
[P+'mark_12.wear']:cur[P+'mark_11.wear'],
[P+'mark_12.tips']:'Cloak first, then Backstab Blink: both bonuses count. Ghost Step out while they hit the image, and wait 3 s to vanish again. Park it by an enemy camp to watch it through the walls.',
'projecthero.jei.ironman_mark_12':'Mk XII Wraith armour: the ghost. Repulsor Blast 16, hold R for 19 + 19, Shift+R a 10-shot Barrage (10 each), G Backstab Blink 24, Shift+G Blackout 20 (freezes mobs 4 s), Z Arm Rocket 19, Shift+Z a vented Unibeam (16 every 0.5 s), X Ghost Step, Shift+X Full Cloak, C Ghost Net (8 marks, +15% damage).',
'projecthero.jei.ironman_mark_12.sentry':'Hold Shift+C: Sentry Mode. It turns invisible and shows you and your squad every enemy within 48 blocks through walls.',
'hud.projecthero.ironman.e3.mark_12.3':'CLOAK',
});
for(const [k,v] of Object.entries({no_room:'No room behind it',backstab:'Backstab!',blackout:'Blackout: %s frozen',cloak_on:'Full Cloak on: %s lost sight of you',cloak_off:'Full Cloak off',
 cloak_broken:'Seen! Cloak back in %s s',net:'Ghost Net: %s marked',net_none:'No enemies within 40 blocks',jammed:'EMP! Suit systems down'})) ADD['message.projecthero.ironman.e3mk12.'+k]=v;
// ---- Mk XIII Leviathan
Object.assign(ADD,names('mark_13','XIII','Leviathan'),{
'entity.projecthero.iron_man_tidal_wall':'Tidal Wall',
'screen.projecthero.ironman_comic.special.mark_13':'The deep sea: a wave that carries enemies off, a hook that drags them under, and a water patrol in Sentry Mode',
'projecthero.guide.iron_man.step.mark_13':'Develop the Mk XIII Leviathan (Arc Reactor Mk3, AI Core, Pressure Hull)',
'projecthero.guide.iron_man.mark_13.body':'The LEVIATHAN armour, built for the deep sea: fast and clear-sighted under water, where its hull mends itself, and still able to bring the sea with it on land.',
[O+'e3mk13_hydro_claw']:'Hydro Claw',[G+'e3mk13_hydro_claw']:'Grab and crush the target you look at (6 blocks) for 26. 25% more if you or it are in water.',
[O+'e3mk13_tidal_wall']:'Tidal Wall',[G+'e3mk13_tidal_wall']:'A wave 9 blocks wide rolls 20 blocks ahead: 38 damage, and it carries enemies along. It leaves no water behind.',
[O+'e3mk13_riptide_surge']:'Riptide Surge',[G+'e3mk13_riptide_surge']:'Rush 20 blocks in water, 10 on land: 18 damage, and enemies you hit are dragged along.',
[O+'e3mk13_undertow']:'Undertow',[G+'e3mk13_undertow']:'Hook a target within 24 blocks for 24 damage. In water it is dragged 12 blocks down; on land it is lifted and slammed.',
[O+'e3mk13_deep_sonar']:'Deep Sonar',[G+'e3mk13_deep_sonar']:'Tap C: shows you every creature within 48 blocks for 12 s. Enemies in water take 8 damage and are stunned for 2 s.',
[O+'e3mk13_reactor_overload']:cur[O+'e3mk11_reactor_overload'],[G+'e3mk13_reactor_overload']:cur[G+'e3mk11_reactor_overload'],
[O+'imw_torpedo_fan']:'Torpedo Fan',[G+'imw_torpedo_fan']:'V: four torpedoes, 14 each, that home in on the enemies in front of you. Full speed under water.',
'screen.projecthero.weapon_wheel.desc.armoury.imw_torpedo_fan':'4 homing torpedoes','hud.projecthero.ironman.armoury.tag.imw_torpedo_fan':'TORP',
[P+'move.mark_13_sentry.desc']:'Hold Shift+C for half a second: you step out and the Leviathan stands guard. In Stay, with water nearby, it swims a 24-block circle round its post, fires homing torpedoes (16 every 3 s) and drags enemies in the water within 10 blocks under (8 a second). On dry land it holds its spot with a Repulsor Blast (17). It stops for you when you come within 5 blocks.',
[P+'mark_13.lore']:'The LEVIATHAN armour, built for the deep sea and the fights around it. It wears the Mk VI body for now.',
[P+'mark_13.passive']:'DEEP DIVER: you see clearly and dig at full speed under water, fly 24 blocks a second there (40 sprinting), and the hull repairs 10 integrity a second. Lightning does 50%% more to it, and after 5 minutes on dry land its reactor refills at half speed until you touch water.',
[P+'mark_13.obtain']:'Fabricate it at the Stark Workbench (Era III tab) with a Mk XIII Leviathan Blueprint, which unlocks once the whole Mk XII Wraith is built (Arc Reactor Mk3, AI Core, Pressure Hull).',
[P+'mark_13.wear']:cur[P+'mark_11.wear'],
[P+'mark_13.tips']:'Fight next to water: Hydro Claw hits harder there and your hull mends itself. Send the Tidal Wall at a crowd by a cliff. Park it by a dock or an ocean monument to clear the water.',
'projecthero.jei.ironman_mark_13':'Mk XIII Leviathan armour: the deep sea. Repulsor Blast 17, hold R for 20 + 20, Shift+R a 10-shot Barrage (11 each), G Hydro Claw 26, Shift+G Tidal Wall 38, Z Arm Rocket 24, Shift+Z a vented Unibeam (17 every 0.5 s), X Riptide Surge 18, Shift+X Undertow 24, C Deep Sonar. Torpedo Fan on the weapon wheel.',
'projecthero.jei.ironman_mark_13.sentry':'Hold Shift+C: Sentry Mode. In Stay near water it swims round its post, fires torpedoes and drags enemies under.',
});
for(const [k,v] of Object.entries({sonar:'Deep Sonar: %s found, %s stunned',dried_out:'Dried out: the reactor refills at half speed until you touch water',wet_again:'Back in the water: reactor at full speed'})) ADD['message.projecthero.ironman.e3mk13.'+k]=v;
// ---- Mk XIV Starbound
Object.assign(ADD,names('mark_14','XIV','Starbound'),{
'entity.projecthero.iron_man_orbital_lance':'Orbital Lance',
'screen.projecthero.ironman_comic.special.mark_14':'The orbital suit: a beam from the sky, two blinks, a snap-back point, and a high watch in Sentry Mode',
'projecthero.guide.iron_man.step.mark_14':'Develop the Mk XIV Starbound (Arc Reactor Mk3, AI Core, Thermal Shielding)',
'projecthero.guide.iron_man.mark_14.body':'The STARBOUND armour, built for orbit: the fastest of the Sentry Age suits, with no height limit, safe in space, and a lance that falls out of the sky.',
[O+'e3mk14_star_cutter']:'Star Cutter',[G+'e3mk14_star_cutter']:'A laser sweeps across everything in front of you, 14 blocks far: 24 damage.',
[O+'e3mk14_orbital_lance']:'Orbital Lance',[G+'e3mk14_orbital_lance']:'A beam from the sky where you aim (64 blocks), 6 s long: 12 damage every 0.5 s within 3 blocks. It follows your aim slowly. Needs open sky and breaks no blocks.',
[O+'e3mk14_blink']:'Blink',[G+'e3mk14_blink']:'Teleport up to 16 blocks where you look. Two charges, each back after 6 s.',
[O+'e3mk14_slingshot_point']:'Slingshot Point',[G+'e3mk14_slingshot_point']:'Leaves a point where you stand. Press again within 30 s and 100 blocks to snap back to it.',
[O+'e3mk14_star_mark']:'Star Mark',[G+'e3mk14_star_mark']:'Tap C: marks the target you look at (64 blocks) for 12 s. It takes 15% more from you, and your parked Starbound fires at it first.',
[O+'e3mk14_reactor_overload']:cur[O+'e3mk11_reactor_overload'],[G+'e3mk14_reactor_overload']:cur[G+'e3mk11_reactor_overload'],
[P+'move.mark_14_sentry.desc']:'Hold Shift+C for half a second: you step out, and once you walk away the Starbound rises 16 blocks above its post (lower under a roof) and keeps watch. A laser (22 every 2 s) reaches 48 blocks: what you marked with Star Mark first, then what hits you, then enemies within 24 blocks of the post. Stand by the post and it comes down to you.',
[P+'mark_14.lore']:'The STARBOUND armour, built for orbit and everything below it. It wears the Mk VI body for now.',
[P+'mark_14.passive']:'SKY REACTOR: in daylight under the open sky the reactor refills twice as fast; under a roof, half as fast. No height limit, and fire, lava, freezing and space do nothing to you.',
[P+'mark_14.obtain']:'Fabricate it at the Stark Workbench (Era III tab) with a Mk XIV Starbound Blueprint, which unlocks once the whole Mk XIII Leviathan is built (Arc Reactor Mk3, AI Core, Thermal Shielding).',
[P+'mark_14.wear']:cur[P+'mark_11.wear'],
[P+'mark_14.tips']:'Leave a Slingshot Point before you dive in, then snap out. Mark a boss, call the Orbital Lance on it and keep your aim on it as it moves. Fight outside: a roof takes the lance and half your regen.',
'projecthero.jei.ironman_mark_14':'Mk XIV Starbound armour: the orbital suit. Repulsor Blast 18, hold R for 21 + 21, Shift+R a 10-shot Barrage (12 each), G Star Cutter 24, Shift+G Orbital Lance (12 every 0.5 s for 6 s), Z Arm Rocket 21, Shift+Z a vented Unibeam (20 every 0.5 s), X Blink (two charges), Shift+X Slingshot Point, C Star Mark.',
'projecthero.jei.ironman_mark_14.sentry':'Hold Shift+C: Sentry Mode. It hovers 16 blocks above its post and lasers enemies up to 48 blocks away, your Star Mark first.',
'hud.projecthero.ironman.e3.mark_14.3':'x%s',
});
for(const [k,v] of Object.entries({no_sky:'The Orbital Lance needs open sky above the target',no_charge:'No Blink charge ready',no_room:'No room there',point_set:'Slingshot Point set: press again within %s s to snap back',
 point_far:'Slingshot Point out of reach (over %s blocks)',point_gone:'Slingshot Point faded',marked:'Star Mark: %s'})) ADD['message.projecthero.ironman.e3mk14.'+k]=v;
// ---- Mk XV Legion Command
Object.assign(ADD,names('mark_15','XV','Legion Command'),{
'screen.projecthero.ironman_comic.special.mark_15':'The field commander: up to three of your parked suits fight on your orders',
'projecthero.guide.iron_man.step.mark_15':'Develop the Mk XV Legion Command (an AI Core in every piece, a Nether Star in the chest)',
'projecthero.guide.iron_man.mark_15.body':'The LEGION COMMAND armour, the end of the Sentry Age: leave your other suits in Sentry Mode, and the nearest three (Mk VI, VII, VIII, IX, XI, XII, XIII and XIV) take your orders.',
[O+'e3mk15_commanders_blow']:"Commander's Blow",[G+'e3mk15_commanders_blow']:'A heavy punch at the target you look at (6 blocks): 28 damage. Up to three of your suits within 48 blocks attack it too, for 10 s.',
[O+'e3mk15_house_party']:'House Party',[G+'e3mk15_house_party']:'You and up to three of your suits fire at one spot (48 blocks): 30 damage within 5 blocks, plus 15 for each suit with a clear shot.',
[O+'e3mk15_vanguard_dash']:'Vanguard Dash',[G+'e3mk15_vanguard_dash']:'Dash 14 blocks on a trail of repulsor fire: 20 damage to every enemy you pass.',
[O+'e3mk15_trade_places']:'Trade Places',[G+'e3mk15_trade_places']:'Swap places with the parked suit you look at, or your nearest one, up to 64 blocks away.',
[O+'e3mk15_order']:'Order',[G+'e3mk15_order']:'Tap C to order up to three parked suits within 48 blocks. On an enemy: attack it. On the ground: go there and hold. Looking up: regroup on you, and once more to send them back to their posts. Each led suit costs you 2 energy a second.',
[O+'e3mk15_reactor_overload']:cur[O+'e3mk11_reactor_overload'],[G+'e3mk15_reactor_overload']:cur[G+'e3mk11_reactor_overload'],
[P+'move.mark_15_sentry.desc']:'Hold Shift+C for half a second: you step out and the Legion Command fights beside you with a Repulsor Blast (20 every 1.5 s). Whatever it fights, up to three of your parked suits within 48 blocks attack too, then return to their posts. Each costs it 2 energy a second.',
[P+'mark_15.lore']:'The LEGION COMMAND armour, made to lead the others. It wears the Mk VI body for now.',
[P+'mark_15.passive']:'COMMAND LINK: suits you lead do 25%% more damage and use half the energy while they are within 48 blocks of you. Each one costs you 2 energy a second. Alone, it has no bonus at all.',
[P+'mark_15.obtain']:'Fabricate it at the Stark Workbench (Era III tab) with a Mk XV Legion Command Blueprint, which unlocks once the whole Mk XIV Starbound is built (Arc Reactor Mk3, an AI Core in every piece, a Nether Star in the chest).',
[P+'mark_15.wear']:cur[P+'mark_11.wear'],
[P+'mark_15.tips']:'Park three charged suits first, then put this one on. Look up and tap C to gather them, tap C on a boss to send them in, and save House Party for when all three have a clear shot. Trade Places gets you out of a corner.',
'projecthero.jei.ironman_mark_15':"Mk XV Legion Command armour: the field commander. Repulsor Blast 20, hold R for 22 + 22, Shift+R a 10-shot Barrage (13 each), G Commander's Blow 28, Shift+G House Party (30, plus 15 a suit), Z Arm Rocket 23, Shift+Z a vented Unibeam (20 every 0.5 s), X Vanguard Dash 20, Shift+X Trade Places, C Order.",
'projecthero.jei.ironman_mark_15.sentry':'Hold Shift+C: Sentry Mode. It fights beside you and sends up to three of your parked suits at the same target.',
'hud.projecthero.ironman.e3.mark_15.6':'x%s',
});
for(const [k,v] of Object.entries({attack:'%s suits: attack %s',hold:'%s suits: go there and hold',regroup:'%s suits: regroup on you',stand_down:'%s suits: back to their posts',no_suits:'No powered suit of yours in reach',
 no_room:'No room to swap there',order_where:'Look at an enemy, the ground, or straight up',party:'House Party: you and %s suits',link_lost:'Reactor empty: Command Link lost'})) ADD['message.projecthero.ironman.e3mk15.'+k]=v;
const suits={mark_11:{x:'im11',r:18,c:20,b:12,a:22,u:18},mark_12:{x:'im12',r:16,c:19,b:10,a:19,u:16},mark_13:{x:'im13',r:17,c:20,b:11,a:24,u:17},mark_14:{x:'im14',r:18,c:21,b:12,a:21,u:20},mark_15:{x:'im15',r:20,c:22,b:13,a:23,u:20}};
for(const s in suits){const d=suits[s]; for(const k of ['repulsor','charged','barrage','arm_rocket','unibeam','weapon','wheel']){ ADD[O+d.x+'_'+k]=cur[O+'im7_'+k];
 let g=cur[G+'im7_'+k]; g=k==='repulsor'?g.replace(', 17 to',', '+d.r+' to'):k==='charged'?g.replace('19 each (38',d.c+' each ('+2*d.c):k==='barrage'?g.replace('12 each',d.b+' each'):k==='arm_rocket'?g.replace(/: 20 to/,': '+d.a+' to'):k==='unibeam'?g.replace('then 17 every','then '+d.u+' every'):g; ADD[G+d.x+'_'+k]=g; }}
const CHANGE={'message.projecthero.ironman.sentry.drained':'Sentry suit out of energy -- powered down'};
const all={...ADD,...CHANGE}; let n=0,add=[];
for(const k in all){ if(k in cur){ if(cur[k]!==all[k]){ const a='  '+JSON.stringify(k)+': '+JSON.stringify(cur[k]); if(!t.includes(a)) throw k; t=t.replace(a,()=>'  '+JSON.stringify(k)+': '+JSON.stringify(all[k])); n++; } } else add.push('  '+JSON.stringify(k)+': '+JSON.stringify(all[k])); }
if(add.length){ t=t.replace(/\s*\}\s*$/,()=>','+nl+add.join(','+nl)+nl+'}'+nl); }
JSON.parse(t); fs.writeFileSync(F,t); console.log('added',add.length,'changed',n);
console.log(ADD[G+'im11_arm_rocket'],'\n',ADD[P+'wear.era3'].slice(0,250));
