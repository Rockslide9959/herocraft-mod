// v0.18.11: texts, recipes and tags of the Power Dampener and the Power Cuffs. Run from the project root; adds or updates only its own keys.
const fs=require('fs');const L='src/main/resources/assets/projecthero/lang/en_us.json';
const T={
"block.projecthero.power_dampener":"Power Dampener",
"block.projecthero.power_dampener_large":"Large Power Dampener",
"block.projecthero.power_dampener.desc":"While it runs, nobody has powers in a %s x %s x %s block area around it. Not even you.",
"block.projecthero.power_dampener.desc_fuel":"Runs on redstone. Right-click to open. Sneak + right-click with an empty hand picks it up while it is off.",
"item.projecthero.power_cuffs":"Power Cuffs",
"item.projecthero.power_cuffs.desc":"Hold right-click on someone who is weak, stunned or without powers. They lose their powers and can't fight or sprint.",
"item.projecthero.power_cuffs.desc_lead":"Then right-click them with an empty hand to lead them, and again to let go.",
"item.projecthero.cuff_key":"Cuff Key",
"item.projecthero.cuff_key.desc":"Right-click someone in Power Cuffs to open them at once. Never wears out.",
"subtitles.projecthero.power_dampener_hum":"Power Dampener hums",
"projecthero.dampener.hud":"POWERS DAMPENED",
"projecthero.dampener.no_powers":"A Power Dampener is holding your powers back.",
"projecthero.dampener.not_allowed":"This server doesn't let you place Power Dampeners.",
"projecthero.dampener.not_here":"A Power Dampener doesn't work in this place.",
"projecthero.dampener.switch_off_first":"Switch it off before you pick it up.",
"projecthero.dampener.not_yours":"Only whoever placed it can pick it up. You can still switch it off or break it.",
"projecthero.dampener.damaged":"It is damaged. Let it repair itself before you pick it up.",
"projecthero.dampener.hit":"Power Dampener: %s / %s health",
"projecthero.dampener.menu.running":"Running: no powers in %s blocks across.",
"projecthero.dampener.menu.off":"Off. Reaches %s blocks across.",
"projecthero.dampener.menu.no_fuel":"Out of fuel. Put in redstone.",
"projecthero.dampener.menu.fuel":"Fuel: %s",
"projecthero.dampener.menu.fuel_slot":"Redstone dust or blocks of redstone",
"projecthero.dampener.menu.health":"Health: %s / %s. It slowly repairs itself.",
"projecthero.dampener.menu.switch_on":"Switch on",
"projecthero.dampener.menu.switch_off":"Switch off",
"projecthero.cuffs.hud":"CUFFED %s",
"projecthero.cuffs.struggle":"Tap [%s] to break free",
"projecthero.cuffs.no_powers":"You have no powers in these cuffs.",
"projecthero.cuffs.cant":"You can't cuff them.",
"projecthero.cuffs.already":"%s is already in cuffs.",
"projecthero.cuffs.rule_off":"This server doesn't allow cuffing players.",
"projecthero.cuffs.fresh":"%s just got out of cuffs. Give it a few seconds.",
"projecthero.cuffs.too_strong":"%s is still too strong. Beat, stun or dampen them first.",
"projecthero.cuffs.moved":"%s got out of your reach.",
"projecthero.cuffs.cuffing":"Cuffing %s: %s%%",
"projecthero.cuffs.being_cuffed":"%s is putting cuffs on you! Get away!",
"projecthero.cuffs.cuffed":"%s is in cuffs.",
"projecthero.cuffs.you_are_cuffed":"%s put you in Power Cuffs.",
"projecthero.cuffs.freeing":"Freeing %s: %s%%",
"projecthero.cuffs.freed":"You freed %s.",
"projecthero.cuffs.freed_by":"%s freed you.",
"projecthero.cuffs.leading":"You are leading %s. Right-click again to let go.",
"projecthero.cuffs.let_go":"You let go of %s.",
"projecthero.cuffs.broke_free":"You broke free!",
"projecthero.cuffs.they_broke_free":"%s broke free!",
"projecthero.cuffs.gave_out":"The cuffs gave out. You are free.",
"projecthero.cuffs.handed_in":"You handed in %s: %s emeralds.",
"gamerule.projectheroCuffsOnPlayers":"Power Cuffs work on players",
"gamerule.projectheroPrisonCells":"Cuffs don't run out in a prison cell (a small shut room with a running Power Dampener)",
"gamerule.projectheroPlaceDampeners":"Who may place a Power Dampener",
"gamerule.projectheroPlaceDampeners.everyone":"Everyone",
"gamerule.projectheroPlaceDampeners.ops":"Operators",
"gamerule.projectheroPlaceDampeners.nobody":"Nobody",
"projecthero.guide.dampener":"Power Dampener & Cuffs",
"projecthero.guide.dampener.body":"Two ways to switch powers off. The Power Dampener is a machine that does it to everyone around it. Power Cuffs do it to one person.",
"projecthero.guide.dampener.machine":"The machine",
"projecthero.guide.dampener.machine.body":"There are two sizes: the Power Dampener covers 50 blocks across, the Large Power Dampener 100. It stands in the middle and reaches as far up and down as to the sides. Put it down, right-click it, add redstone and switch it on. A violet shimmer shows the edge when you come near it. It can't be placed in open space or in the realms made for one story, one fight or one trial.",
"projecthero.guide.dampener.fuel":"Fuel",
"projecthero.guide.dampener.fuel.body":"One redstone dust runs the small one for 60 seconds and the large one for 30. A block of redstone counts as nine. A full stack of blocks keeps the small one going for over 9 hours. Hoppers can fill it, and a comparator reads how full it is.",
"projecthero.guide.dampener.inside":"Inside",
"projecthero.guide.dampener.inside.body":"Nobody inside has powers, and that includes whoever placed it. Moves, strength, speed, toughness, healing and flight all stop, and POWERS DAMPENED shows on your screen. If you were transformed, you change back safely and get your armour back. If you were flying, you float down. Hero weapons still hit like the weapon they are, but their special moves don't work. A power used from outside stops at the edge too. Step out, or switch the machine off, and everything comes back. You lose nothing.",
"projecthero.guide.dampener.suits":"Iron Man and other suits",
"projecthero.guide.dampener.suits.body":"Iron Man suits are only weakened. The suit stays on, but it can't fly and its weapons do half damage. The same goes for suits in Sentry Mode, suits lent to friends or pets, Power Armour and the Falcon's gear. A suit you call or send can still fly through, so it never gets stuck. The Punisher's guns work as always.",
"projecthero.guide.dampener.villains":"Villains",
"projecthero.guide.dampener.villains.body":"Small villains and criminals inside do half damage and don't use their special moves. Bosses don't care about it.",
"projecthero.guide.dampener.breaking":"Breaking one",
"projecthero.guide.dampener.breaking.body":"You can't mine it, but you can beat it apart with any weapon, shoot it with arrows from outside the edge or blow it up. The small one has 60 health and the large one 120. Left alone for 10 seconds, it slowly repairs itself. A broken one drops a few of its parts. Anyone who reaches it can also just switch it off. Whoever placed it can pick it up with sneak + right-click while it is off and whole.",
"projecthero.guide.dampener.cuffs":"Power Cuffs",
"projecthero.guide.dampener.cuffs.body":"Hold right-click on another player for 2 seconds. It only works on someone below 30% health, knocked down, webbed up, stunned, or without powers because of a Power Dampener. Stay close and keep looking at them. It doesn't work on squadmates while friendly fire is off.",
"projecthero.guide.dampener.cuffed":"In cuffs",
"projecthero.guide.dampener.cuffed.body":"Someone in cuffs has no powers and can't attack, break or place blocks, use items or sprint. Walking, talking, eating, drinking and opening doors still work. Whoever put the cuffs on can right-click with an empty hand to lead them, and again to let go.",
"projecthero.guide.dampener.off":"Getting out",
"projecthero.guide.dampener.off.body":"A Cuff Key opens the cuffs at once. A friend can free you by holding right-click for 3 seconds. Whoever cuffed you can too, while sneaking. On your own, keep tapping Jump: it takes about 20 seconds. The cuffs always give out after 3 minutes, also while you are offline, and they come off when you die. After you break free, nobody can cuff you for 10 seconds.",
"projecthero.guide.dampener.criminals":"Arresting criminals",
"projecthero.guide.dampener.criminals.body":"Street crooks and the Syndicate's thugs, gunmen and enforcers can be cuffed once they are below 30% health. The crime counts as stopped. The crook follows you. Take them to a City Cop or a Precinct Desk to get 3 to 5 emeralds, some experience and your cuffs back. If you don't, they slip away after 5 minutes.",
"projecthero.guide.dampener.cells":"Prison cells",
"projecthero.guide.dampener.cells.body":"Off unless the server turns it on (/gamerule projectheroPrisonCells true). In a small room with every door shut, inside a running Power Dampener's reach, the cuffs don't run out and breaking free takes five times as long. A friend, the key or breaking the machine still gets you out.",
"projecthero.guide.dampener.settings":"Server settings",
"projecthero.guide.dampener.settings.body":"/gamerule projectheroCuffsOnPlayers turns cuffing players on or off (criminals can always be cuffed). /gamerule projectheroPlaceDampeners sets who may place a Power Dampener: everyone, ops or nobody.",
};
// keep the file's own layout: drop our old lines, then add ours before the closing brace
let raw=fs.readFileSync(L,'utf8').replace(/\r\n/g,'\n').split('\n').filter(l=>{const m=/^\s*"([^"]+)":/.exec(l);return !(m&&m[1] in T)}).join('\n');
raw=raw.replace(/,?\s*\}\s*$/,'')+',\n'+Object.entries(T).map(([k,v])=>'  '+JSON.stringify(k)+': '+JSON.stringify(v)).join(',\n')+'\n}\n';
JSON.parse(raw);fs.writeFileSync(L,raw);
const D='src/main/resources/data/projecthero/';const w=(p,j)=>{fs.mkdirSync(require('path').dirname(D+p),{recursive:true});fs.writeFileSync(D+p,JSON.stringify(j,null,2)+'\n')};
const R=(id,pattern,key,count=1)=>{w(`recipe/${id}.json`,{type:'minecraft:crafting_shaped',category:'misc',pattern,key:Object.fromEntries(Object.entries(key).map(([k,i])=>[k,{item:i}])),result:{id:'projecthero:'+id,count}});
 const first=Object.values(key)[0];w(`advancement/recipes/${id}.json`,{parent:'minecraft:recipes/root',criteria:{has_part:{trigger:'minecraft:inventory_changed',conditions:{items:[{items:[UNLOCK[id]]}]}},has_the_recipe:{trigger:'minecraft:recipe_unlocked',conditions:{recipe:'projecthero:'+id}}},requirements:[['has_part','has_the_recipe']],rewards:{recipes:['projecthero:'+id]}})};
const UNLOCK={power_dampener:'minecraft:amethyst_shard',power_dampener_large:'projecthero:power_dampener',power_cuffs:'minecraft:chain',cuff_key:'projecthero:power_cuffs'};
const I='minecraft:';
R('power_dampener',['ISI','AEA','IRI'],{I:I+'iron_block',S:I+'echo_shard',A:I+'amethyst_block',E:I+'ender_eye',R:I+'redstone_block'});
R('power_dampener_large',['NSN','DBD','NRN'],{N:I+'netherite_ingot',S:I+'nether_star',D:'projecthero:power_dampener',B:I+'beacon',R:I+'redstone_block'});
R('power_cuffs',['IAI','C C','IRI'],{I:I+'iron_ingot',A:I+'amethyst_shard',C:I+'chain',R:I+'redstone'},2);
R('cuff_key',[' A','N ','N '],{A:I+'amethyst_shard',N:I+'iron_nugget'});
const items='mjolnir stormbreaker flash_ring cat_ring ladybug_earrings ladybug_lucky_bow ladybug_lucky_parachute ladybug_lucky_tnt fox_necklace bee_comb dragon_choker mouse_pendant butterfly_brooch snake_bracelet turtle_bracelet black_panther_necklace crown_of_the_deep casket_of_ancient_winters power_cosmic silver_surfer_board celestial_warhammer oath_sigil gravecaller_bell mother_box crude_mother_box mother_box_fragment omega_relic chain_of_damnation mind_stone caliburn excalibur demon_slayer demon_dweller demon_destroyer demon_slayer_katana five_leaf_grimoire potara_earring starforce_hammer frostbrand necrotic_blade scarab scarab_of_khonshu nova_corps_helmet power_ring helmet_of_fate ultimate_nullifier leviathan_heart gladiator_axe gladiator_hammer hard_light_blade boom_tube_beacon omnitrix recalibrated_omnitrix practice_steel_ball ten_rings panther_habit red_energem black_energem blue_energem green_energem pink_energem hank_pym_ant_man_miniature scott_lang_ant_man_miniature'.split(' ');
w('tags/item/dampened_items.json',{replace:false,values:items.map(i=>({id:'projecthero:'+i,required:false}))});
