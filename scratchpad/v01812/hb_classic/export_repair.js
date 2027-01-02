// Bakes the chest and helmet repair for the mod: assets/projecthero/hulkbuster_1/repair.bin + textures/armor/hulkbuster_1_repair(.png|_glowmask.png), read by WorkshopClip.
// node export_repair.js      Everything is in the chest bone's own space. A torn-off plate ends the moment it is let go: the game drops it.
const path=require('path'),RP=require('./repair.js'),Q=require('./suitup_parts.js'),{R,PW,cut}=Q,{CFG,shapes,scene,lights,weldAt,U}=RP,AT=R.atlas(),RES=path.join(__dirname,'../../../src/main/resources/assets/projecthero');require('os').setPriority(10);
const W=require('./clipfile.js').make({suit:AT,AW:512,AH:512,name:'hulkbuster_1_repair'}),M=RP.R,sheet={W:M.TW,H:M.TH,px:M.tex,glow:M.glow};
const plate=(name,n)=>W.shape(name,()=>W.masked(cut(n,[]).filter(f=>n!='abs'||/_abs_/.test(f.b.name)),n,n=='face'?0:1)),part=n=>W.shape(n,()=>W.sheet(sheet,shapes[n],q=>q.l=='dim'?1:2));
// the dome's own lowest ring stays on the breast while the rest of the head is off
const ring=()=>W.shape('bay_collar',()=>['torso_r','torso_l','back'].flatMap(n=>W.masked(cut(n,[]).filter(f=>f.b.bone=='head'),n,1)));
const flat=a=>[0,1,2].flatMap(i=>[...a.m[i],a.t[i]]),un=p=>[-p[0]/U,p[1]/U,p[2]/U],ID=[1,0,0,0,0,1,0,0,0,0,1,0];
// a limb's piece is every side of its bone: whole from all round while it is carried
const limb=(name,bone)=>W.shape(name,()=>W.sides(AT.faces.filter(g=>g.solid&&g.q.bone==bone),1));
// WorkshopClip.repair has this order
for(const n of ['chest','helmet','arm_l','arm_r','leg_l','leg_r']){const c=CFG[n],B=c.B,gone=Object.fromEntries(c.olds.map(o=>['old_'+o[0],o[2]])),pc=k=>c.plates[k].c;
 const at=t=>{const o=new Map();for(const s of scene(n,t)){if(s.old&&t>gone[s.id])continue;const k=s.id.slice(4);o.set(s.id,[c.limb&&s.fresh?limb(n+'.'+s.id,c.plates[k].bone):s.old||s.fresh?plate(n+'.'+s.id,c.plates[k].q):part(s.shape),flat(s.m)])}if(n=='helmet')o.set('collar',[ring(),ID]);o.lights=lights(n,t);return o};
 const hits=[[B.hook,[(c.hookX||0)+c.hooks[0],c.hooks[1],c.hooks[2]],1,'dock'],[B.hook,[(c.hookX||0)-c.hooks[0],c.hooks[1],c.hooks[2]],.01,'dock'],...c.bolts.map(([p,t])=>[t,p,.3,'bolt']),...c.olds.map(o=>[o[1]+5,pc(o[0]),.7,'pull']),...c.news.map(o=>[o[2],pc(o[0]),.75,'fit'])];for(let t=c.weld[0];t<=c.weld[1];t+=.4)hits.push([t,weldAt(c,t),0,'weld']);
 const cues=[[1,'in',c.pod,.9],[B.hook,'dock',[c.hookX||0,c.hooks[1],c.hooks[2]],1],...c.bolts.map(([p,t])=>[t-.6,'bolt',p,.7]),...c.olds.flatMap(o=>[[o[1]-2,'servo',pc(o[0]),.6],[o[1]+4,'tear',pc(o[0]),1]]),...(c.core?[[B.core,'core',c.core[0],.8]]:[]),...c.news.flatMap(o=>[[o[1]+1,'servo',pc(o[0]),.6],[o[2],'fit',pc(o[0]),1]])];for(let t=c.weld[0];t<c.weld[1];t+=3)cues.push([t,'weld',weldAt(c,t),.8]);cues.push([B.lit,'power',c.core?c.core[0]:pc(c.news[0][0]),1],[B.off-3,'servo',c.pod,.7],[B.off+1,'out',c.pod,1]);
 W.clip(n,at,B.end,{end:B.end,visor:B.hook,light:B.lit,eyes:B.off},hits.map(h=>[h[0],un(h[1]),h[2],h[3]]),cues.map(q=>[q[0],q[1],un(q[2]),q[3]]))}
W.write(path.join(RES,'hulkbuster_1/repair.bin'),path.join(RES,'textures/armor/hulkbuster_1_repair'));
