const v=require('./view.js'),A=require('./art.js');const[,,out,skin]=process.argv;const s=v.load(skin),u=A.under(),b=A.bones();
// bones on top of whichever layer is outermost
const m={W:64,H:64,px:Buffer.from(s.px)};const O=(x,y)=>y<16?x<32?[x+32,y]:null:y<32?[x,y+16]:y>=48&&x>=16&&x<32?[x-16,y]:y>=48&&x>=32&&x<48?[x+16,y]:null;
const m2={W:64,H:64,px:Buffer.from(s.px)};
for(let y=0;y<64;y++)for(let x=0;x<64;x++){const k=(y*64+x)*4;const o=O(x,y);if(b.px[k+3]){b.px.copy(m.px,k,k,k+4);if(o){const q=(o[1]*64+o[0])*4;if(m.px[q+3])b.px.copy(m.px,q,k,k+4);}}if(u.px[k+3]){u.px.copy(m2.px,k,k,k+4);if(o)m2.px[(o[1]*64+o[0])*4+3]=0;}}
v.save(out,v.stack([v.four([{tex:m}],{scale:11,H:390}),v.four([{tex:m2}],{scale:11,H:390}),v.sheet([v.flat(b,5),v.flat(u,5)])]));
