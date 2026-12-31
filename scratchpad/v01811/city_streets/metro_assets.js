// node scratchpad/v01811/city_streets/metro_assets.js : textures, models, loot tables of the metro
const Img=require('./png.js'),fs=require('fs'),path=require('path');
const A='src/main/resources/assets/projecthero/',D='src/main/resources/data/projecthero/';
const json=(f,o)=>{fs.mkdirSync(path.dirname(f),{recursive:true});fs.writeFileSync(f,JSON.stringify(o,null,2)+'\n')};
// ---- the train, 256 x 256, 16 px a block
for(const [n,c,dark] of [['a',[34,98,190],[22,62,128]],['b',[206,52,44],[136,30,28]]]){
 const m=new Img(256,256);
 // 0,0 lower wall panel 144x14
 m.rect(0,0,144,14,[226,230,234],3).rect(0,0,144,1,[250,252,253]).rect(0,4,144,5,c,4).rect(0,9,144,1,dark).rect(0,13,144,1,[150,156,164]);
 for(let x=0;x<144;x+=12)m.shade(x,0,1,14,.9);
 // 0,16 upper wall 144x10
 m.rect(0,16,144,10,[232,235,238],3).rect(0,24,144,2,c,3).rect(0,16,144,1,[160,166,174]);
 // 0,28 posts and door frames 32x36 (steel)
 m.rect(0,28,32,36,[168,175,184],5);for(let y=28;y<64;y+=6)m.shade(0,y,32,1,.88);
 // 34,28 door leaf 16x35 with a window
 m.rect(34,28,16,35,[212,217,222],3).rect(34,28,1,35,[140,146,154]).rect(49,28,1,35,[140,146,154]).rect(34,50,16,4,c,3).rect(37,32,10,15,[60,66,74]).rect(38,33,8,13,[126,176,206,255],4).rect(39,34,2,9,[186,222,240]).rect(34,62,16,1,[110,116,124]);
 // 52,28 floor 32x32
 m.rect(52,28,32,32,[84,88,96],7);for(let i=0;i<50;i++)m.px(52+m.rnd()*32,28+m.rnd()*32,[120,126,134]);
 // 86,28 yellow edge 16x4 ; 86,34 light 16x8 ; 86,44 dark metal 32x16
 m.rect(86,28,16,4,[240,196,36],6).rect(86,34,16,8,[255,252,236]).rect(86,44,32,16,[44,47,54],5);
 // 104,28 seat 16x12 fabric
 m.rect(104,28,16,12,c,8);for(let y=0;y<12;y+=3)for(let x=(y%2);x<16;x+=4)m.px(104+x,28+y,[240,210,90]);m.shade(104,38,16,2,.75);
 // 122,28 roof 32x32 ribbed
 m.rect(122,28,32,32,[150,156,164],4);for(let x=122;x<154;x+=4)m.shade(x,28,1,32,.86);
 // 0,66 inner wall 144x12 ; 0,80 bellows 32x36
 m.rect(0,66,144,12,[214,218,214],3).shade(0,77,144,1,.8);
 m.rect(0,80,32,36,[36,37,41],3);for(let x=0;x<32;x+=4)m.shade(x,80,2,36,1.5);
 // 34,80 front face 46x44 (2.9 x 2.75 blocks)
 const X=34,Y=80;m.rect(X,Y,46,44,[228,232,236],3).rect(X,Y+28,46,8,c,4).rect(X,Y+36,46,1,dark);
 m.rect(X+4,Y+9,38,17,[22,26,32]).rect(X+5,Y+10,36,15,[52,74,92],4);for(let i=0;i<12;i++)m.rect(X+8+i,Y+22-i,3,1,[112,146,168]);m.rect(X+22,Y+9,2,17,[22,26,32]);
 m.rect(X+9,Y+2,28,5,[16,17,20]);m.rect(X,Y+42,46,2,[70,74,82]);m.shade(X,Y,1,44,.8).shade(X+45,Y,1,44,.8);
 // 82,80 headlight 6x6, 90,80 tail light 6x6 ; 98,80 wheel 16x16 ; 116,80 cab wall 40x40
 m.rect(82,80,6,6,[255,250,220]).rect(90,80,6,6,[230,30,26]);
 for(let y=0;y<16;y++)for(let x=0;x<16;x++){const r=Math.hypot(x-7.5,y-7.5);if(r<8)m.px(98+x,80+y,r>6.4?[150,154,160]:r>5?[70,73,80]:r<2?[170,174,180]:[96,100,108])}
 m.rect(116,80,40,40,[204,208,206],3).rect(130,84,12,34,[178,184,186],2).rect(132,87,8,10,[40,52,62]).rect(139,102,2,2,[60,64,70]);
 // 160,0 glass 48x18
 m.rect(160,0,48,18,[150,200,225,70]);for(let i=0;i<16;i++)m.rect(164+i,16-i,5,1,[225,242,250,95]);
 // 160,20 next-stop display 48x8 ; 160,30 steel pole 4x32
 m.rect(160,20,48,8,[14,15,18]).rect(160,30,4,32,[214,220,226],4).shade(163,30,1,32,.75);
 m.save(A+'textures/entity/city/metro_train_'+n+'.png');
}
// ---- boards, 128 x 128
{const m=new Img(128,128);m.rect(0,0,64,24,[18,20,24],2).rect(0,0,64,1,[70,74,82]).rect(0,23,64,1,[70,74,82]).rect(0,26,64,6,[60,64,72],4).rect(0,34,64,40,[240,242,244],2).rect(0,34,64,1,[90,96,106]).rect(0,73,64,1,[90,96,106]).rect(0,34,1,40,[90,96,106]).rect(63,34,1,40,[90,96,106]);
 m.rect(70,0,8,8,[34,98,190]).rect(80,0,8,8,[206,52,44]).rect(90,0,8,8,[250,250,250]).rect(100,0,8,8,[250,196,40]);m.save(A+'textures/entity/city/metro_boards.png');}
// ---- blocks
{const g=new Img(16,16);g.rect(0,0,16,16,[170,212,232,70]).rect(0,0,16,2,[176,184,194]).rect(0,14,16,2,[120,126,136]).rect(0,2,1,12,[150,158,168,200]).rect(15,2,1,12,[150,158,168,200]);for(let i=0;i<8;i++)g.rect(3+i,11-i,3,1,[226,244,252,110]);g.rect(0,12,16,1,[240,196,36]);g.save(A+'textures/block/metro_gate.png');
 const f=new Img(16,16);f.rect(0,0,16,16,[118,124,134],4).rect(0,6,16,2,[240,196,36],4);f.save(A+'textures/block/metro_gate_frame.png');
 const s=new Img(16,16);s.rect(0,0,16,16,[30,84,168],4).shade(0,15,16,1,.7);s.save(A+'textures/block/metro_machine_side.png');
 const l=new Img(16,16);l.rect(0,0,16,16,[30,84,168],4).rect(3,3,10,5,[20,22,28]).rect(4,4,8,3,[52,56,64]).rect(5,10,6,1,[240,196,36]).rect(2,14,12,2,[60,64,72]);l.save(A+'textures/block/metro_machine_lower.png');
 const u=new Img(16,16);u.rect(0,0,16,16,[30,84,168],4).rect(1,2,14,2,[250,250,250]).rect(2,5,9,9,[14,18,26]).rect(3,6,7,7,[70,190,226],8).rect(4,8,5,1,[250,250,250]).rect(4,10,3,1,[250,196,40]).rect(12,6,2,1,[80,220,110]).rect(12,9,2,4,[24,26,30]);
 for(const x of[3,12]){u.px(x,2,[30,84,168])}u.save(A+'textures/block/metro_machine_upper.png');
 const t=new Img(16,16);t.rect(1,4,14,9,[246,240,220],3).rect(1,4,14,2,[34,98,190]).rect(1,11,14,2,[206,52,44]).rect(4,7,5,1,[60,60,66]).rect(4,9,7,1,[120,120,126]).rect(12,7,1,3,[30,30,34]);for(const y of[4,6,8,10,12]){t.px(1,y,[0,0,0,0]);t.px(14,y,[0,0,0,0])}t.save(A+'textures/item/metro_ticket.png');
 const b=new Img(16,16);b.rect(0,2,16,11,[18,20,24]).rect(0,2,16,1,[90,94,104]).rect(0,12,16,1,[90,94,104]).rect(2,5,8,1,[250,196,40]).rect(2,8,6,1,[250,196,40]).rect(12,5,2,1,[250,196,40]).rect(12,8,2,1,[250,196,40]);b.save(A+'textures/item/metro_board.png');
 const p=new Img(16,16);p.rect(0,2,16,12,[240,242,244]).rect(0,2,16,1,[90,96,106]).rect(0,13,16,1,[90,96,106]).rect(2,7,12,1,[34,98,190]).rect(7,4,1,8,[206,52,44]);for(const x of[2,7,13])p.rect(x,7,1,1,[20,20,24]);p.save(A+'textures/item/metro_map.png');}
const Y={north:0,east:90,south:180,west:270},v=(o)=>o;
const turn=(m,y)=>y?{model:m,y}:{model:m};
const T='projecthero:block/';
const box=(f,t,tex,faces)=>({from:f,to:t,faces:Object.fromEntries((faces||['north','south','east','west','up','down']).map(k=>[k,{texture:'#'+(typeof tex==='string'?tex:tex[k]||tex.all)}]))});
const pane=(x0,x1)=>({from:[x0,0,1],to:[x1,16,2],faces:{north:{texture:'#glass',uv:[x0,0,x1,16]},south:{texture:'#glass',uv:[x0,0,x1,16]},east:{texture:'#frame',uv:[0,0,1,16]},west:{texture:'#frame',uv:[0,0,1,16]},up:{texture:'#frame',uv:[0,0,16,1]}}});
const gt={glass:T+'metro_gate',frame:T+'metro_gate_frame',particle:T+'metro_gate_frame'};
json(A+'models/block/metro_gate.json',{parent:'block/block',ambientocclusion:false,render_type:'translucent',textures:gt,elements:[box([0,0,0],[16,1,3],'frame'),pane(0,16)]});
json(A+'models/block/metro_gate_open.json',{parent:'block/block',ambientocclusion:false,textures:gt,elements:[box([0,0,0],[16,1,3],'frame')]});
json(A+'blockstates/metro_gate.json',{variants:Object.fromEntries(Object.entries(Y).flatMap(([f,y])=>[[`facing=${f},open=false`,turn(T+'metro_gate',y)],[`facing=${f},open=true`,turn(T+'metro_gate_open',y)]]))});
json(A+'models/item/metro_gate.json',{parent:T+'metro_gate'});
const mt={side:T+'metro_machine_side',lower:T+'metro_machine_lower',upper:T+'metro_machine_upper',particle:T+'metro_machine_side'};
const mb=(h,front)=>({parent:'block/block',textures:mt,elements:[{from:[1,0,5],to:[15,h,16],faces:Object.fromEntries(['north','south','east','west','up','down'].map(k=>[k,{texture:'#'+(k==='north'?front:'side'),uv:k==='north'?[0,16-h,16,16]:undefined}]))}]});
json(A+'models/block/metro_ticket_machine_lower.json',mb(16,'lower'));json(A+'models/block/metro_ticket_machine_upper.json',mb(14,'upper'));
json(A+'blockstates/metro_ticket_machine.json',{variants:Object.fromEntries(Object.entries(Y).flatMap(([f,y])=>['lower','upper'].map(h=>[`facing=${f},half=${h}`,turn(T+'metro_ticket_machine_'+h,y)])))});
json(A+'models/item/metro_ticket_machine.json',{parent:'block/block',textures:mt,display:{gui:{rotation:[30,225,0],translation:[0,-3,0],scale:[.42,.42,.42]}},elements:[{from:[1,0,5],to:[15,16,16],faces:Object.fromEntries(['north','south','east','west','down'].map(k=>[k,{texture:'#'+(k==='north'?'lower':'side')}]))},{from:[1,16,5],to:[15,30,16],faces:Object.fromEntries(['north','south','east','west','up'].map(k=>[k,{texture:'#'+(k==='north'?'upper':'side'),uv:[0,2,16,16]}]))}]});
for(const b of['metro_board','metro_map']){json(A+'models/block/'+b+'.json',{textures:{particle:T+'metro_gate_frame'}});json(A+'blockstates/'+b+'.json',{variants:{'':{model:T+b}}});json(A+'models/item/'+b+'.json',{parent:'item/generated',textures:{layer0:'projecthero:item/'+b}})}
json(A+'models/item/metro_ticket.json',{parent:'item/generated',textures:{layer0:'projecthero:item/metro_ticket'}});
for(const b of['metro_gate','metro_ticket_machine','metro_board','metro_map']){const e={type:'minecraft:item',name:'projecthero:'+b};if(b==='metro_ticket_machine')e.conditions=[{condition:'minecraft:block_state_property',block:'projecthero:'+b,properties:{half:'lower'}}];
 json(D+'loot_table/blocks/'+b+'.json',{type:'minecraft:block',pools:[{rolls:1,entries:[e],conditions:[{condition:'minecraft:survives_explosion'}]}]})}
json(D+'damage_type/metro_train.json',{message_id:'projecthero.metro_train',scaling:'never',exhaustion:0.1});
// tags and texts
const add=(f,vals)=>{const s=fs.readFileSync(f,'utf8'),o=JSON.parse(s);for(const x of vals)if(!o.values.includes(x))o.values.push(x);fs.writeFileSync(f,(s.includes('\r\n')?JSON.stringify(o,null,2).replace(/\n/g,'\r\n')+'\r\n':JSON.stringify(o,null,2)+'\n'))};
add('src/main/resources/data/minecraft/tags/block/mineable/pickaxe.json',['metro_gate','metro_ticket_machine','metro_board','metro_map'].map(x=>'projecthero:'+x));
