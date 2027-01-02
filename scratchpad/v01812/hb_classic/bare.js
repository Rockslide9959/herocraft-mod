// The short suit-up for tight places: no pod, the same pieces unfold right beside him and slide on. 62 ticks, the clock Hulkbuster 1 had.
const S=require('./suitup.js'),{Q,key,E,cl}=S,{T,mA,pt,turn,about,down,nz,LIMB,SEAT,LIFT,PZ,PW}=Q,PO=require('./poses.js');
const B={visor:54,light:55,eyes:57,end:62,free:58};
const IN=[['back',14,[0,0,13]],['legF_r',18,[5,0,-11]],['legF_l',20,[-5,0,-11]],['torso_r',26,[13,0,-10]],['torso_l',26,[-13,0,-10]],['armF_r',29,[6,0,-10]],['armF_l',29,[-6,0,-10]],['fore_r',32,[4,-11,0]],['fore_l',32,[-4,-11,0]],['pod_r',35.5,[6,11,-3]],['pod_l',37,[-6,11,-3]],
 ['knee_r',38.5,[0,0,-9]],['knee_l',39.5,[0,0,-9]],['strap_r',41,[5,0,-8]],['strap_l',42,[-5,0,-8]],['abs',44,[0,0,-9]],['pec_r',45.5,[3,0,-9]],['pec_l',46.5,[-3,0,-9]],['vpoint',48,[0,0,-10]],['helmB',50.5,[0,9,7]],['cheek_r',52,[9,1,0]],['cheek_l',52,[-9,1,0]],['face',B.visor,[0,4,-11]]];
const mid={};for(const [n] of IN){const a=[1e9,1e9,1e9],b=[-1e9,-1e9,-1e9];for(const f of PW[n])for(let i=0;i<3;i++){const e=Math.abs(f.U[i])*f.hu+Math.abs(f.V[i])*f.hv;a[i]=Math.min(a[i],f.c[i]-e);b[i]=Math.max(b[i],f.c[i]+e)}mid[n]=a.map((v,i)=>(v+b[i])/2)}
const at=n=>IN.find(q=>q[0]==n)[1],HITS=IN.map(([n,t])=>[t,mid[n],/^(back|torso)/.test(n)?.5:/^(fore|pod)/.test(n)?.35:.22,'clank']);
const knock=(t,t0,per,dec)=>{const d=t-t0;if(d<=0)return 0;if(d<1.2)return E.out(d/1.2);return Math.cos((d-1.2)/per*Math.PI*2)*Math.exp(-(d-1.2)*dec)};
function state(t){const S={inst:[],podOn:false,limb:{}},L=S.limb;let sy=0;for(const [n,d] of IN)sy-=(/^(back|torso)/.test(n)?.4:.15)*knock(t,d,5,.6);
 const gone=S.gone={leg_r:t>=at('torso_r'),leg_l:t>=at('torso_l'),arm_r:t>=at('armF_r'),arm_l:t>=at('armF_l'),body:t>=at('armF_l')};S.shutLeg={r:t>=at('legF_r')-1,l:t>=at('legF_l')-1};
 const open=Object.keys(LIMB).filter(k=>!gone[k]).map(k=>k=='leg_r'&&t>=at('legF_r')||k=='leg_l'&&t>=at('legF_l')?'in_'+k:k),hang=T([0,sy,0]),up=key(t,[[1,0],[9,1.04],[11,1]]);S.closed=t>=B.visor;S.root=hang;S.hang=hang;
 const body=L.body=mA(hang,T([0,LIFT*up,PZ*up])),go=key(t,[[2,0],[13,1]]);S.headScale=1-.07*E.io(cl((t-43)/5));
 L.head=mA(body,turn(LIMB.head[2],[key(t,[[0,0],[5,-12],[18,-16],[26,-10],[32,0]]),key(t,[[27,0],[30,26],[33,0],[35,-22],[38,0]]),0]));
 for(const [q,s] of [['r',1],['l',-1]]){const seat=nz(SEAT['arm_'+q].R.map(r=>-r[1])),d=nz([0,1,2].map(i=>[s*.06,-1,0][i]*(1-go)+seat[i]*go));L['arm_'+q]=mA(body,about(LIMB['arm_'+q][2],down(d)));L['leg_'+q]=mA(body,turn(LIMB['leg_'+q][2],[0,0,s*Q.Q_TILT*go]))}
 if(!S.closed)for(const [n,d,off] of IN){if(t<d-7)continue;const u=E.io(cl((t-d+7)/6.2)),k=Math.max(.05,E.out(cl((t-d+7)/3.5))),c=mid[n],w=1-u;S.inst.push(['piece',n,mA(hang,{R:[[k,0,0],[0,k,0],[0,0,k]],t:off.map((v,i)=>v*w+c[i]*(1-k))}),open,/^(pod|knee|pec|vpoint|strap|abs|face)/.test(n)&&!(n.startsWith('pod')&&t>=d+3)])}
 else{const u=E.io(cl((t-B.eyes)/5));S.pose=PO.mix({neck:{r:[key(t,[[B.visor,0],[B.visor+1.5,-6],[B.eyes,-6],[B.eyes+2,0]]),0,0]}},PO.stand(0),u)}
 S.eyes=t<B.eyes?0:t<B.eyes+1?1:t<B.eyes+2?0:1;return S}
module.exports={state,B,HITS,IN,mid};
