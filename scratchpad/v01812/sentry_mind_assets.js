// v0.18.12 Sentry Essence and the mindscapes: the item icon and every text, key by key.  node scratchpad/v01812/sentry_mind_assets.js
const fs=require('fs'),{encodePng}=require('../lib_png.js');
// the icon: a drop of living gold with a dark heart, held in a cracked glass shard
const art=['................','.......g........','......gGg.......','......gHg.......','.....gGHGg......','.....gHHGg......','....gGHWGGg.....','....gHWHGGg.....','...gGHHGGDGg....','...gGHGGDDGg....','...gGGGDVDGg....','...gGGGDDGGg....','....gGGGGGg.....','.....ggggg......','................','................'];
const pal={g:[154,98,14],G:[245,184,48],H:[255,226,122],W:[255,250,224],D:[92,44,120],V:[28,10,44]};
const px=Buffer.alloc(16*16*4);art.forEach((r,y)=>[...r].forEach((c,x)=>{const p=pal[c];if(p)px.set([...p,255],(y*16+x)*4);}));
fs.writeFileSync('src/main/resources/assets/projecthero/textures/item/sentry_essence.png',encodePng(16,16,px));
const f='src/main/resources/assets/projecthero/lang/en_us.json';let s=fs.readFileSync(f,'utf8');const nl=s.includes('\r\n')?'\r\n':'\n';
const had=Object.keys(JSON.parse(s)).length;
const gone=['screen.projecthero.shame_rooms','screen.projecthero.shame_rooms.room','screen.projecthero.shame_rooms.hint','screen.projecthero.shame_rooms.light','screen.projecthero.shame_rooms.cleared','screen.projecthero.shame_rooms.failed'];
const m='hud.projecthero.sentry.mind.';
const set={
'item.projecthero.sentry_serum.desc1':'Drink to gain the power of a million exploding suns.',
'item.projecthero.sentry_serum.desc2':'Every sun casts a shadow. Be ready to face it.',
'item.projecthero.sentry_serum.hint':"Craft the Sentry Serum from Sentry Essence, a Super Soldier Serum, a Tamaranean Starstone and a Kryptonian Crystal, in any slots. Drinking it makes you the Sentry and replaces your Primary power, but first you have to win a trial in your own mind: climb to the sun before the Void catches you. Lose, and the Void takes your body at once. The Guidebook has the trial, every move and every number.",
'item.projecthero.sentry_essence':'Sentry Essence',
'item.projecthero.sentry_essence.desc1':'A drop of living sunlight. Something dark moves in it.',
'item.projecthero.sentry_essence.desc2':'Craft with a Super Soldier Serum, a Starstone and a Kryptonian Crystal.',
'item.projecthero.sentry_essence.hint':"Sentry Essence only comes from the sealed O.X.E. serum vat in The Vault (a Tier 4 dungeon), in the vault room behind Warden Kross's arena. The vat opens when Kross falls. Every player gets one try at each vat, with a 40% chance of an essence; if it is empty, look for another Vault. Craft it with a Super Soldier Serum, a Tamaranean Starstone and a Kryptonian Crystal to make the Sentry Serum.",
'block.projecthero.oxe_serum_vat.taken':'You already had your try at this vat.',
'block.projecthero.oxe_serum_vat.got':'You draw a Sentry Essence from the vat.',
'block.projecthero.oxe_serum_vat.empty':'Nothing usable left. Find another Vault.',
'block.projecthero.oxe_serum_vat.hint':"A sealed O.X.E. serum vat. It stands in The Vault's vault room and opens when Warden Kross is defeated. Use it for a 40% chance of a Sentry Essence (one try per player).",
'message.projecthero.sentry.sun_trial.lost':'The Void was faster. Your body is its own now: beat it in the Shame Rooms to get it back.',
'hud.projecthero.sentry.mind_open':'Fight your way back through the Shame Rooms.',
[m+'light']:'Light %s',
[m+'won']:'The room fills with light.',[m+'lost']:'The dark closes in...',
[m+'sun']:'CLIMB TO THE SUN',[m+'sun.count']:'%s / %s',
[m+'sun.hint']:"Jump from piece to piece and stay ahead of the black tide. Pieces with a violet edge break. Don't stand still: hands come up under you. Run out of Light and the Void takes you.",
[m+'sun.won']:'You reach the sun.',[m+'sun.lost']:'The Void drags you under...',
[m+'maze']:'THE HALLWAY',[m+'maze.count']:'Lights found: %s / %s',[m+'maze.door']:'The door is open. Run!',
[m+'maze.hint']:'Find the three lights under the gold pillars, then the door. The Void hunts you. Click to dazzle it when it is close: that costs Light, and your Light burns down.',
[m+'floor']:'THE OLD ROOM',[m+'floor.count']:'Lights caught: %s / %s',
[m+'floor.hint']:'Catch each light before it goes out. Boards with a violet edge are about to fall: get off them or jump across.',
[m+'face']:'FACE TO FACE',[m+'face.count']:'Blows landed: %s / %s',[m+'face.open']:'It is open. Get close and strike!',
[m+'face.hint']:'Step off the dark circles, jump the rings, run for the gap in the walls. When gold breaks through its chest, get close and click to strike.',
'projecthero.guide.sentry.getting.body':"Craft the Sentry Serum, a golden vial, from four things in any slots: Sentry Essence, a Super Soldier Serum (the refined one), a Tamaranean Starstone and a Kryptonian Crystal. The essence only comes from the sealed O.X.E. serum vat in The Vault (Tier 4 dungeon), in the vault room behind Warden Kross's arena. The vat opens when Kross falls and gives every player one try, with a 40% chance of an essence. If it is empty for you, you need another Vault. Drink the serum and your trial begins at once. It replaces your Primary power.",
'projecthero.guide.sentry.sun_trial':'The first trial: climb to the sun',
'projecthero.guide.sentry.sun_trial.body':"The serum pulls you into your own mind. Your body kneels where you drank it and nothing can hurt it meanwhile. Broken memories wind up a dark shaft to a golden sun, and the Void rises under you as a black tide, faster the further you get ahead of it. You start with 100 Light. Falling into the tide costs 30 and puts you back on a piece above it. Hands grab you (10 Light) from a dark circle under your feet, sooner if you stand still. Pieces with a violet edge break a second after you land on them, and some drift. Small lights on the way give 10 back. Reach the sun and the power is yours, with no Void at all. Run out of Light and the Void takes your body right there: you keep the power, but you have to beat the Void first. Logging out starts the climb again from the bottom.",
'projecthero.guide.sentry.rooms.body':"For the first 30 s you can only watch. Then the Shame Rooms open, three places in your mind that you walk through in first person with 100 Light each. The Hallway: a dark maze. Find the three lights under the gold pillars, then run for the door. The Void walks the maze after you, faster than you walk but slower than you run, and a little faster with every light. If it catches you that costs 34 Light. Click to dazzle it for 3 seconds from close by (10 Light). Your Light also burns down by itself. The Old Room: catch ten lights, one at a time, before they go out (18 Light each if you miss), while the floor turns black and falls from under you (a fall costs 34). Face to Face: step off the dark circles, jump over the rings and run through the gap in the walls. When gold breaks through its chest, get close and click to strike, at most twice each time. Six blows win, and it gets quicker after every second one. Each room you clear takes a third of the Void's control. Run out of Light and you fall back a room, the Void gets that third back and you have to wait 20 s. The longer the takeover runs, the harder the rooms get.",
'projecthero.guide.sentry.commands.body':'/projecthero power tune sentry sun <0-100> | void <0-100> | cooldowns | trial | takeover | release. Grant the power with /projecthero power grant <player> sentry (no trial then).',
};
for(const k of gone)s=s.replace(new RegExp('^  "'+k.replace(/\./g,'\\.')+'": .*\\r?\\n','m'),'');
let after='item.projecthero.sentry_serum.hint';
for(const [k,v] of Object.entries(set)){const line=`  ${JSON.stringify(k)}: ${JSON.stringify(v)},`,re=new RegExp('^  "'+k.replace(/\./g,'\\.')+'": .*$','m');
 if(re.test(s)){s=s.replace(re,()=>line);}else{const at=new RegExp('^  "'+after.replace(/\./g,'\\.')+'": .*$','m');s=s.replace(at,l=>l.replace(/\r$/,'')+nl+line);}after=k;}
if(nl==='\r\n')s=s.replace(/\r?\n/g,'\r\n');
const o=JSON.parse(s);fs.writeFileSync(f,s);console.log('keys',had,'->',Object.keys(o).length);
