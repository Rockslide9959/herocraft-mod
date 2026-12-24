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
const suits={mark_11:{x:'im11',r:18,c:20,b:12,a:22,u:18}};
for(const s in suits){const d=suits[s]; for(const k of ['repulsor','charged','barrage','arm_rocket','unibeam','weapon','wheel']){ ADD[O+d.x+'_'+k]=cur[O+'im7_'+k];
 let g=cur[G+'im7_'+k]; g=k==='repulsor'?g.replace(', 17 to',', '+d.r+' to'):k==='charged'?g.replace('19 each (38',d.c+' each ('+2*d.c):k==='barrage'?g.replace('12 each',d.b+' each'):k==='arm_rocket'?g.replace(/: 20 to/,': '+d.a+' to'):k==='unibeam'?g.replace('then 17 every','then '+d.u+' every'):g; ADD[G+d.x+'_'+k]=g; }}
const CHANGE={'message.projecthero.ironman.sentry.drained':'Sentry suit out of energy -- powered down'};
const all={...ADD,...CHANGE}; let n=0,add=[];
for(const k in all){ if(k in cur){ if(cur[k]!==all[k]){ const a='  '+JSON.stringify(k)+': '+JSON.stringify(cur[k]); if(!t.includes(a)) throw k; t=t.replace(a,()=>'  '+JSON.stringify(k)+': '+JSON.stringify(all[k])); n++; } } else add.push('  '+JSON.stringify(k)+': '+JSON.stringify(all[k])); }
if(add.length){ t=t.replace(/\s*\}\s*$/,()=>','+nl+add.join(','+nl)+nl+'}'+nl); }
JSON.parse(t); fs.writeFileSync(F,t); console.log('added',add.length,'changed',n);
console.log(ADD[G+'im11_arm_rocket'],'\n',ADD[P+'wear.era3'].slice(0,250));
