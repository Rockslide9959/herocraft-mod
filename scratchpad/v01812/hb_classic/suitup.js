// The suit-up, after the one Hulkbuster 1 has now ("the pod is the workshop"), for this body. state(t) -> everything there is at t, in ticks (20 a second)
const Q=require('./suitup_parts.js'),PO=require('./poses.js'),{R,M,PW,cut,G,PF,LIMB,SEAT,LIFT,PZ,SPLIT,HX,FR,BK,I,T,mA,pt,about,turn,nz,cr,cols,down,place}=Q,{rot,mul,ap,dot}=M;
const cl=(v,a=0,b=1)=>Math.max(a,Math.min(b,v)),E={lin:u=>u,in:u=>u*u,in3:u=>u**3,out:u=>1-(1-u)**2,out3:u=>1-(1-u)**3,io:u=>u*u*(3-2*u),io5:u=>u**3*(u*(u*6-15)+10),back:u=>1+2.4*(u-1)**3+1.4*(u-1)**2};
function key(t,ks){if(t<=ks[0][0])return ks[0][1];for(let i=1;i<ks.length;i++)if(t<ks[i][0]){const [a,v]=ks[i-1],[b,w,e]=ks[i];return v+(w-v)*(E[e]||E.io)((t-a)/(b-a))}return ks[ks.length-1][1]}
// a knock when something lands: up in a tick, then a swing that dies away
const knock=(t,t0,per=8,dec=.35)=>{const d=t-t0;if(d<=0)return 0;if(d<1.2)return E.out(d/1.2);return Math.cos((d-1.2)/per*Math.PI*2)*Math.exp(-(d-1.2)*dec)};
const lerp=(a,b,u)=>a.map((v,i)=>v+(b[i]-v)*u),sub=(a,b)=>a.map((v,i)=>v-b[i]);
// blend two rigid moves the short way round, the piece's own middle c travelling straight (plus an arc)
const quat=m=>{const t=m[0][0]+m[1][1]+m[2][2];let q;if(t>0){const s=Math.sqrt(t+1)*2;q=[s/4,(m[2][1]-m[1][2])/s,(m[0][2]-m[2][0])/s,(m[1][0]-m[0][1])/s]}else if(m[0][0]>m[1][1]&&m[0][0]>m[2][2]){const s=Math.sqrt(1+m[0][0]-m[1][1]-m[2][2])*2;q=[(m[2][1]-m[1][2])/s,s/4,(m[0][1]+m[1][0])/s,(m[0][2]+m[2][0])/s]}else if(m[1][1]>m[2][2]){const s=Math.sqrt(1+m[1][1]-m[0][0]-m[2][2])*2;q=[(m[0][2]-m[2][0])/s,(m[0][1]+m[1][0])/s,s/4,(m[1][2]+m[2][1])/s]}else{const s=Math.sqrt(1+m[2][2]-m[0][0]-m[1][1])*2;q=[(m[1][0]-m[0][1])/s,(m[0][2]+m[2][0])/s,(m[1][2]+m[2][1])/s,s/4]}return q},unq=([w,x,y,z])=>[[1-2*(y*y+z*z),2*(x*y-z*w),2*(x*z+y*w)],[2*(x*y+z*w),1-2*(x*x+z*z),2*(y*z-x*w)],[2*(x*z-y*w),2*(y*z+x*w),1-2*(x*x+y*y)]];
function blend(a,b,k,c,arc=[0,0,0]){if(k<=0)return a;const kk=Math.min(1,k);let p=quat(a.R),q=quat(b.R),d=p.reduce((s,v,i)=>s+v*q[i],0);if(d<0){q=q.map(v=>-v);d=-d}const w=Math.acos(Math.min(1,d)),s=Math.sin(w),m=w<1e-3?q:p.map((v,i)=>(v*Math.sin((1-kk)*w)+q[i]*Math.sin(kk*w))/s),r=unq(nz(m)),pm=lerp(pt(a,c),pt(b,c),k),ar=Math.sin(kk*Math.PI),o=ap(r,c);return{R:r,t:pm.map((v,i)=>v+arc[i]*ar-o[i])}}
const ZS=32,HANG=7.5;
// when what happens
const C={slam:22,door:24,open:33,reach:28.5,grip:36,seat:49,legR:53,legL:56,chest:65,armR:69,armL:71,ram:81,lock:85,posts:76,helmB:107,cheek:110.5,podR:115,podL:118,face:125,eyes:128.5,free:132,land:135,s1:142,s2:149,s3:156,end:163,go:147};
const PLATE=[['knee_r',89,14,3],['knee_l',91,14,3],['strap_r',93.2,22,3],['strap_l',95,22,3],['abs',98.4,31,0],['pec_r',100.6,40,3],['pec_l',102.2,40,3],['vpoint',104.4,35,0]];
const LEN=180;
// [time, where, how hard, kind]
const Z=ZS,H=HANG,HITS=[[C.slam,[0,0,Z],1,'slam'],[C.seat,[0,36,Z+1],.4,'clank'],[C.legR,[6,16+H,Z-4],.3,'clank'],[C.legL,[-6,16+H,Z-4],.3,'clank'],[C.chest,[0,38+H,Z-5],.8,'clank'],[C.armR,[13,38+H,Z-4],.3,'clank'],[C.armL,[-13,38+H,Z-4],.3,'clank'],[C.ram,[13,31+H,Z-4],.35,'clank'],[C.ram,[-13,31+H,Z-4],.35,'clank'],[C.lock,[13,31+H,Z-4],.2,'clank'],[C.lock,[-13,31+H,Z-4],.2,'clank'],...PLATE.map(([n,t,y,x])=>[t,[x*(n.endsWith('_l')?-2:2),y+H,Z-7],/pec/.test(n)?.35:.2,'clank']),[C.helmB,[0,46+H,Z+5],.2,'clank'],[C.cheek,[0,54+H,Z-2],.25,'clank'],[C.podR,[13,46+H,Z-2],.6,'clank'],[C.podL,[-13,46+H,Z-2],.6,'clank'],[C.face,[0,46+H,Z-9],.3,'clank'],[C.land,[0,0,Z],.8,'step'],[C.s1,[6,0,16],.5,'step'],[C.s2,[-6,0,0],.5,'step'],[C.s3,[6,0,0],.4,'step']];
// the stance he ends in, and where its feet are
const END=PO.stand(0),EF={};{const bn=R.bonesAt(END);for(const q of ['r','l'])EF[q]=bn['foot_'+q].t[2]+dot(bn['foot_'+q].R[2],M.BONES['foot_'+q][1])}
const L1=Math.hypot(.8,11,.2),L2=Math.hypot(.4,11.4,.3),ANK=3.8;
const mixP=PO.mix;
function state(t,o={}){
 const out=[],S={t,out,pieces:{},podParts:{},inst:[]},rec=(...a)=>S.inst.push(a),add=(n,fs,a,x)=>{for(const f of place(fs,a,x))out.push(f)},piece=(n,a,x)=>{S.pieces[n]=a;S.seen=S.seen||{};rec('piece',n,a,S.open,x&&x.off);add(n,cut(n,S.open),a,x)},podp=(n,a,k=n)=>{rec('pod',k,a,n);(S.podParts[k]=S.podParts[k]||[]).push([n,a]);add(k,G[n],a)};
 out.inst=S.inst;const gone={leg_r:t>=C.chest,leg_l:t>=C.chest,body:t>=C.armL,arm_r:t>=C.armR,arm_l:t>=C.armL};S.gone=gone;S.open=Object.keys(LIMB).filter(k=>!gone[k]).map(k=>k=='leg_r'&&t>=C.legR||k=='leg_l'&&t>=C.legL?'in_'+k:k);// once everything round a limb is shut it isn't drawn any more
 // ---- the pod: falls, brakes hard, drops the last bit; later shuts and leaves
 const AIR=!!(o.air||o.hover),bob=AIR?.8*Math.sin((t-C.slam)*.11)*cl((t-C.slam)/6)*(1-cl((t-C.go)/6)):0;
 const py=bob+(t<C.slam&&o.air?key(t,[[3,-28],[15,-24],[20,2.7],[C.slam,0]]):t<C.slam&&o.hover?key(t,[[3,330],[12,66,'lin'],[19,-1.6,'out3'],[C.slam,0]]):t<C.slam?key(t,[[3,330],[12,95,'lin'],[C.slam-3,9,'out3'],[C.slam,0,'in']]):key(t,[[C.go,0],[C.go+5,7],[C.go+9,16,'lin'],[C.go+25,420,'in']])),pz=26*E.io(cl((t-C.go-1)/9))+(o.air&&t<C.slam?key(t,[[3,330],[12,95,'lin'],[19,-1.6,'out3'],[C.slam,0]]):0);
 let pr=(AIR?.2:.9)*knock(t,C.slam,7,.4)-.6*knock(t,C.chest,7,.4)+.4*knock(t,C.seat,7);if(o.air)pr+=key(t,[[3,16],[13,14],[19,-6],[24,0]]);if(t>C.go)pr=7*Math.sin(cl((t-C.go)/9)*Math.PI)-5*E.io(cl((t-C.go-9)/8));
 const pod=mA(T([0,py,ZS+pz]),turn([0,0,BK],[pr,0,0])),podOn=t>=3&&t<C.go+25;S.pod=pod;S.podOn=podOn;S.py=py;
 const shut=E.io(cl((t-C.go-9)/7)),sw=E.back(cl((t-C.door-1)/(C.open-C.door-1))),dop=(sw*142+5*E.out(cl((t-C.door)/1.2))*(t<C.open?1-cl((t-C.door-1)/7):0))*(1-shut)+2.5*knock(t,C.chest,6)*(1-shut),D={};
 for(const [q,s] of [['r',1],['l',-1]]){D[q]=mA(pod,turn([s*HX,0,FR-1.4],[0,-s*dop,0]));D['b'+q]=mA(pod,turn([s*HX,0,BK+1],[0,s*dop*.84,0]))}
 const seen=podOn&&dop>.5,LIT=t>C.door+3&&(t<C.door+4||t>C.door+5)&&t<C.go+8;
 // ---- the suit hangs on the mast and rocks under everything that lands on it
 let sy=-.4*knock(t,C.seat)-.8*knock(t,C.chest)-.8*knock(t,C.podR)-.8*knock(t,C.podL)+.35*knock(t,C.ram),sp=-1*knock(t,C.seat)+1.5*knock(t,C.chest)+.7*knock(t,C.face),sr=1.5*knock(t,C.podR)-1.5*knock(t,C.podL)-.4*knock(t,C.legR)+.4*knock(t,C.legL);for(const [n,d] of PLATE){sy-=.12*knock(t,d,5,.6);sp+=(/pec|abs/.test(n)?.5:.2)*knock(t,d,5,.6)}
 const hang=mA(pod,turn([0,46,9],[sp,0,sr],[0,HANG+sy,0]));S.hang=hang;S.closed=t>=C.face;const lights={eyes:t<C.eyes?0:t<C.eyes+1?1:t<C.eyes+2?0:1};
 // ---- the pilot: calls, braces, is lifted by the waist into the back half, limbs trailing
 const up=key(t,[[C.grip,0],[C.grip+2,-.02],[C.seat-5,1.05,'io5'],[C.seat-3,1.05],[C.seat,1]]),bk=key(t,[[C.grip+3,0],[C.seat-3,.9],[C.seat,1,'in']]),seated=t>=C.seat,lead=Math.sin(cl((t-C.grip-1)/(C.seat-C.grip-2))*Math.PI);
 const look=[key(t,[[0,0],[4,30],[14,24],[19,-6],[24,-14],[28,0],[C.grip,0],[C.seat-6,-12],[C.seat,4],[C.seat+2,-10],[C.chest-4,-14],[C.chest,0],[C.ram-5,-5],[C.lock,-3],[C.lock+5,0],[88,-4],[100,-3],[C.helmB-3,0]]),key(t,[[25,0],[29,46],[33,40],[37,0],[C.legR-2,0],[C.legR,-14],[C.legL+1,14],[C.legL+4,0],[C.cheek+1,0],[C.podR-1.5,-13],[C.podR+1,-4],[C.podL,13],[C.podL+4,0]]),0];
 const pa=seated?mA(hang,T([0,LIFT,PZ])):mA(T([0,(LIFT+HANG)*up,(ZS+PZ)*bk]),turn([0,21,0],[-9*lead,0,0])),crouch=t<C.grip&&!AIR?E.out(cl((t-18)/3))*(1-E.io(cl((t-26)/6))):0;
 const call=o.off?0:key(t,[[0,0],[4,1,'out'],[13,1],[18,0]]),brace=key(t,[[18,0],[21,1,'out'],[25,1],[32,0]]),spread=key(t,[[C.grip-4,0],[C.grip+1,.9],[C.seat-8,1]]),L={};S.pilot=pa;S.limb=L;
 const body=mA(pa,T([0,-crouch*.35,0]));L.body=body;
 for(const [q,s] of [['r',1],['l',-1]]){const a=LIMB['arm_'+q][2],seat=nz(ap(SEAT['arm_'+q].R,[0,-1,0])),hg=nz([.09*s,-1,0]),cu=nz([.12*s,Math.sin(call*2.6-1.57),-Math.max(.01,Math.cos(call*2.6-1.57))]);let d=q=='r'&&t<18?cu:nz(lerp(hg,nz([.75*s,-.75,-.5]),brace));d=nz(lerp(d,seat,spread));if(!seated)d=nz([d[0],d[1],d[2]-.2*lead*spread]);
  L['arm_'+q]=mA(body,about(a,down(d,Math.abs(d[2])>.8?[0,1,0]:[0,0,-1])));const h=LIMB['leg_'+q][2];L['leg_'+q]=mA(body,turn(h,[seated?0:26*lead*(1+.15*s*Math.sin(t*.7)),0,s*Q.Q_TILT*key(t,[[C.grip,0],[C.seat-6,1]])]))}
 const sm=1-.07*E.io(cl((t-C.helmB+9)/8));L.head=mA(body,turn(LIMB.head[2],look));S.headScale=sm;
 if(!S.closed)for(const k in LIMB)if(!gone[k])for(const f of place(PF[k=='leg_r'&&t>=C.legR-1||k=='leg_l'&&t>=C.legL-1?k+'_shut':k],L[k])){if(k=='head'&&sm<1){const c=pt(L.head,[0,27.5*Q.PS,0]);f.c=f.c.map((v,i)=>c[i]+(v-c[i])*sm);f.hu*=sm;f.hv*=sm}out.push(f)}
 // ---- the pieces
 const off={off:1};
 if(!S.closed&&podOn&&seen){
  piece('back',hang);
  for(const [q,s] of [['r',1],['l',-1]]){
   const dl=q=='r'?C.legR:C.legL,a=112*(1-E.in(cl((t-dl+7)/7)))+4*Math.max(0,knock(t,dl,5,.6))+2.5*knock(t,C.slam,6)*(t<dl-7);piece('legF_'+q,mA(hang,turn([s*9.4,0,SPLIT],[0,-s*a,0])));
   const da=q=='r'?C.armR:C.armL,b=112*(1-E.in(cl((t-da+5)/5)))+4*Math.max(0,knock(t,da,5,.6))+3*knock(t,C.slam,6)*(t<da-5);piece('armF_'+q,mA(hang,turn([s*16.4,0,SPLIT],[0,-s*b,0])))}
 }
 // ---- two claws: the pilot, then the breast halves, then the forearms
 const fit={};
 for(const [q,s] of [['r',1],['l',-1]]){
  const m=v=>[v[0]*s,v[1],v[2]],W=(a,p,f,g,gap,pole,neck=0)=>({neck,p:pt(a,m(p)),f:ap(a.R,m(f)),g:ap(a.R,m(g)),gap,pole:m(pole)});
  const pole=[1,.25,-.9],home=W(pod,[13,89,-15],[0,-1,0],[0,0,1],1.2,[-1,.6,0]),grab=W(body,[4.6,14.5,0],[-1,0,0],[0,0,1],2.7,[.3,-.5,-1.7]),pre=W(T([0,0,0]),[17,27,2],[-1,-.1,0],[0,0,1],4.6,pole);
  // breast half: on the door's rack -> in front of him -> slammed home
  const cc=[s*4.6,35,-3],rackC=mA(D[q],T([s*2.9,8.5,FR+.6]),turn([s*4.6,0,0],[0,180,0])),preC=mA(hang,T([s*5,0,-15]),turn(cc,[0,s*14,0])),uc=key(t,[[C.seat+5,0],[C.chest-5,1],[C.chest-3,1.05]]),hc=E.in3(cl((t-C.chest+3)/3)),Cc=t<C.chest-3?blend(rackC,preC,uc,cc,[s*5,3,-9]):t<C.chest?blend(preC,hang,hc,cc):hang;if(!S.closed&&seen)piece('torso_'+q,Cc);
  const chest=W(Cc,[4.6,38.6,-5],[0,0,1],[1,0,0],2.4,pole,6);chest.pole=chest.f.map((v,i)=>-v+[s*.35,.15,0][i]);
  // forearm and fist: rack -> under the sleeve -> rammed up and turned a quarter until it locks
  const fc=[s*13.4,21,0],slide=t<C.ram?10.5*(1-E.in(cl((t-C.ram+4)/4))):0,tw=90*(1-E.io(cl((t-C.ram-.6)/(C.lock-C.ram-.6)))),fitF=mA(hang,turn([s*12.7,31.5,.2],[0,0,s*6]),T([s*Math.min(1,slide/3)*1.6,-slide,0]),turn([s*13,0,0],[0,s*tw,0])),rackF=mA(D[q],T([s*5,17,FR+5.4])),uf=key(t,[[C.chest+4,0],[C.ram-4,1]]),F=t<C.ram-4?blend(rackF,fitF,uf,fc,[-s*2,-2,-13]):fitF;if(!S.closed&&seen)piece('fore_'+q,F);
  const fore=W(t<C.ram?F:hang,s>0?[0,0,0]:[0,0,0],[0,0,1],[1,0,0],5.6,pole,4);{const c=pt(t<C.ram?F:mA(hang,turn([s*12.7,31.5,.2],[0,0,s*6])),[s*13.2,19.5,-.1]),f=t<C.ram?nz(lerp(ap(D[q].R,[0,0,-1]).map(v=>-v*-1),[0,0,1],cl(uf*1.6))):[0,0,1];const zz=t<C.ram-4?nz([f[0],0,Math.max(.25,f[2])]):[0,0,1];fore.f=zz;fore.g=nz(cr([0,1,0],zz)).map(v=>v*s);fore.p=c.map((v,i)=>v-zz[i]*7.9);fore.pole=zz.map((v,i)=>-v+[s*.35,.15,0][i])}
  const ST=[[0,home],[C.reach,home],[C.reach+5,pre],[C.grip,grab],[C.seat+.8,grab],[C.seat+4.5,chest],[C.chest+.6,chest],[C.chest+4,fore],[C.lock,fore],[C.lock+5.5,home],[999,home]];let i=1;while(t>=ST[i][0])i++;const a=ST[i-1][1],b=ST[i][1],k=a===b?0:E.io(cl((t-ST[i-1][0])/(ST[i][0]-ST[i-1][0]))),arc=Math.sin(k*Math.PI),far=Math.min(1,Math.hypot(...sub(a.p,b.p))/20),out1=i==5?[s*2,4,-16]:i>=5?[s*3,2,-9]:[s*6,1,-3];
  const h={neck:a.neck+(b.neck-a.neck)*k,p:lerp(a.p,b.p,k).map((v,j)=>v+out1[j]*arc*far),f:nz(lerp(a.f,b.f,k).map((v,j)=>v+(j==0?.01*s:.007))),g:nz(lerp(a.g,b.g,k).map((v,j)=>v+(j==0?.004:.006))),gap:a.gap+(b.gap-a.gap)*k+1.6*arc,pole:lerp(a.pole,b.pole,k)};
  if(podOn){const z=nz(h.f),x0=h.g,y=nz(cr(z,x0)),x=cr(y,z),Pm={R:cols(x,y,z),t:h.p},wr=h.p.map((v,j)=>v-z[j]*(3.3+h.neck)),sh=pt(pod,[s*23,81,-15]),v=sub(wr,sh),l=Math.hypot(...v),A1=24,A2=Math.max(15,l-23.4),dl=Math.min(l,A1+A2-.02),ca=cl((A1*A1+dl*dl-A2*A2)/(2*A1*dl),-1,1),n=nz(v),po=nz(h.pole.map((q,i)=>q-n[i]*dot(h.pole,n))),sa=Math.sqrt(1-ca*ca),el=sh.map((q,j)=>q+(n[j]*ca+po[j]*sa)*A1),bkk=po.map(q=>-q);
   podp('sho_'+q,pod);podp('up',{R:down(sub(el,sh),bkk),t:sh},'up_'+q);const lo=down(sub(wr,el),bkk),len=Math.hypot(...sub(wr,el));podp('lo',{R:lo,t:el},'lo_'+q);S.stretch=len;
   rec('pod','rod_'+q,{R:lo.map(r=>[r[0],r[1]*len/20,r[2]]),t:el},'rod');for(const f of place(G.rod,{R:lo,t:el})){out.push(stretchY(f,el,lo,len/20))}
   podp('palm',Pm,'palm_'+q);if(h.neck>.3)strut(Pm,[0,0,-3],[0,0,-3.6-h.neck],2,2,out,'neck_'+q);for(const g of [1,-1]){const e=mA(Pm,T([g*(h.gap+.55),0,0]));podp('fin',e,'fin'+g+q);podp(g>0?'tipA':'tipB',e,'tip'+g+q);strut(Pm,[0,0,-1.1],[g*(h.gap+.55),0,-1.1],1.8,1.4,out,'fing'+g+q)}
   if(t>C.grip&&t<C.seat+.8)S.claw=Pm}
  // shoulder pods ride down a rail behind them, a little way out along their own axis, and are pressed on with a twist
  const ds=q=='r'?C.podR:C.podL,AX=nz([.52*s,.66,-.54]),pc=[s*13.7,43.9,0],y=34*(1-E.io(cl((t-ds+10)/7.4))),pr2=3.4*(1-E.in(cl((t-ds+2.4)/2.4))),tp=35*(1-E.out(cl((t-ds)/3)));if(!S.closed&&t>ds-10.5){const A=mA(hang,T(AX.map((v,i)=>v*pr2+(i==1?y:0))),spin(pc,AX,s*tp));piece('pod_'+q,A,t>=ds+3?{}:off)}
  const rail=E.io(cl((t-ds+15)/6))*(1-E.io(cl((t-ds-3)/5)));if(podOn&&rail>.01){const u=34*(1-rail);podp('drop_'+q,mA(pod,T([0,u,0])));if(t>ds-10.5){const w=E.io(cl((t-ds-1)/2.5)),A=mA(hang,T(AX.map((v,i)=>v*pr2+(i==1?y:0)))),a=pt(A,[s*14,42.5,3.2]),c=[a[0],a[1],pt(pod,[0,0,8.6])[2]];podp('car',{R:I,t:[c[0],c[1],c[2]+.7]},'carP'+q);strutW(c,lerp(a,c,w),2.2,2.4,out,'rail_'+q)}}
 }
 // ---- the outer plates ride down two posts in front of him and are pressed on
 const pd=E.io(cl((t-C.posts)/7))*(1-E.io(cl((t-C.face-2)/7)));if(podOn&&pd>.01)for(const q of ['r','l'])podp('post_'+q,mA(pod,T([0,66*(1-pd),0])));
 const ride=(n,d,cy,fall,press,zf,off)=>{if(t<d-fall-press||S.closed)return;const s=n.endsWith('_l')?-1:1,mid=!/_[rl]$/.test(n),y0=82-HANG-cy,y=y0*(1-E.out(cl((t-d+fall+press)/fall))),u=E.in(cl((t-d+press)/press)),z=-7.5*(1-u)-.25*Math.max(0,knock(t,d,5,.8)),A=mA(hang,T([0,y,z]));piece(n,A,off);
  if(podOn&&t<d+3)for(const e of mid?[1,-1]:[s]){const w=E.io(cl((t-d-.3)/2.5)),yy=Math.max(15,Math.min(84,HANG+cy+y)),c=pt(pod,[e*21,yy,-15]),b=pt(A,[mid?e*(n=='vpoint'?1.6:n=='face'?2.2:3):s*(/pec/.test(n)?6.5:6.5),cy,zf]);podp('car',{R:pod.R,t:c},'car'+n+e);strutW(c,lerp(b,c,w),1.5,2,out,'ride'+n+e)}};
 for(const [n,d,cy] of PLATE)ride(n,d,cy,6.5,2.2,{knee:-6.6,strap:-5.2,abs:-4.4,pec:-7.4,vpoint:-7.5}[n.replace(/_.*/,'')]);
 // ---- the helmet: the back half down a rail behind his head with its two sides folded open, they shut round him, the face comes last
 if(t>C.helmB-10&&!S.closed){const y=32*(1-E.io(cl((t-C.helmB+9)/7))*.9-.1*E.in(cl((t-C.helmB+2)/2))),A=mA(hang,T([0,y,0]));piece('helmB',A);for(const [q,s] of [['r',1],['l',-1]])piece('cheek_'+q,mA(A,turn(M.HEAD=='low'?[s*5.7,0,1.4]:[s*6.35,0,-.4],[0,-s*(74*(1-E.in(cl((t-C.cheek+3)/3)))+3*Math.max(0,knock(t,C.cheek,5,.6))),0])));
  if(podOn&&t<C.face){const w=E.io(cl((t-C.cheek)/5));podp('hrail',mA(pod,T([0,Math.max(0,y)+34*w,0])));const a=pt(A,[0,50,3.6]),c=[a[0],a[1],pt(pod,[0,0,9])[2]];strutW([c[0],c[1]+34*w,c[2]],[a[0],a[1]+34*w,lerp(a,c,Math.min(1,w*3))[2]],3,2.6,out,'hrail')}}
 ride('face',C.face,46,6.5,2.4,-9.2,off);if(t>=C.face&&podOn&&t<C.face+3)for(const e of [1,-1]){const w=E.io(cl((t-C.face)/2.5)),c=pt(pod,[e*21,HANG+46,-15]);podp('car',{R:pod.R,t:c},'carF'+e);strutW(c,lerp(pt(hang,[e*2.2,46,-9.2]),c,w),1.5,2,out,'rideF'+e)}
 // ---- shut: the one real model. It drops, takes three steps out and settles
 if(S.closed){
  const nod=key(t,[[C.face,0],[C.face+1.6,-7],[C.eyes-1,-7],[C.eyes+1.2,5,'out'],[C.free+1,0]]);let p={neck:{r:[nod,0,0]},forearm_r:{r:[0,0,6]},forearm_l:{r:[0,0,-6]}},root;
  if(t<C.free)root=hang;else if(AIR){const g=E.io(cl((t-C.free)/(C.end-C.free))),w=Math.sin(g*Math.PI);p=mixP(p,t>C.end?PO.stand((t-C.end)/20):END,g);
   const plus=(b,r)=>{const q=p[b]=p[b]||{},a=q.r||[0,0,0];p[b]={...q,r:a.map((v,i)=>v+r[i])}};for(const [q,s] of [['r',1],['l',-1]]){plus('arm_'+q,[-8*w,0,s*13*w]);plus('pod_'+q,[-2.8*w,0,s*2.6*w]);plus('forearm_'+q,[12*w,0,0]);plus('thigh_'+q,[(s>0?-10:-4)*w,0,0]);plus('shin_'+q,[(s>0?-14:-9)*w,0,0])}
   root=mA(T([0,HANG*(1-g)-1.6*w,ZS*(1-g)]),turn([0,27,0],[-11*w,0,0]))}else{
   const wd=key(t,[[C.s1,0],[C.s2,1]]),g=(a,b)=>E.io(cl((t-a)/(b-a))),drop=1-E.in(cl((t-C.free)/(C.land-C.free))),half=ZS/2,hop=(a,b,h)=>t>a&&t<b?h*Math.sin((t-a)/(b-a)*Math.PI):0;
   const a1=C.land+1.6,fz={r:ZS-half*g(a1,C.s1)-(half-EF.r)*g(C.s2+.6,C.s3),l:ZS-(ZS-EF.l)*g(C.s1+.6,C.s2)},fh={r:hop(a1,C.s1,3)+hop(C.s2+.6,C.s3,2),l:hop(C.s1+.6,C.s2,3.2)};
   const bz=ZS-ZS*E.lin(0)-key(t,[[C.land+1,0],[C.s1,half*.62],[C.s2,ZS*.84],[C.s3,ZS]]),sink=key(t,[[C.land-.4,0],[C.land+1.7,3.2,'out'],[C.s1-3,1],[C.s1,1.7],[C.s1+1.5,2.5,'out'],[C.s2-3,1],[C.s2,1.5],[C.s2+1.5,2.3,'out'],[C.s3-2,.7],[C.s3,.9],[C.s3+1.5,1.4,'out'],[C.end,.3]]);
   const w=key(t,[[C.free,0],[C.land+2,1]]),spl={r:g(a1,C.s1),l:g(C.s1+.6,C.s2)},lean=key(t,[[C.free,0],[C.land,0],[C.land+2,-12,'out'],[C.s1-3,-5],[C.s1+1,-10],[C.s2-3,-6],[C.s2+1,-9],[C.s3,-6],[C.end,-5]]),sway=key(t,[[a1,0],[C.s1-2,1],[C.s1+2,1],[C.s2-2,-1],[C.s2+2,-1],[C.s3-1,.6],[C.end,0]]);
   p={root:{p:[0,0,0]},hips:{r:[0,0,-1.6*sway]},waist:{r:[lean*.6,5*sway,1.2*sway]},chest:{r:[lean*.6,7*sway,1.4*sway]},neck:{r:[nod-lean*1.1,-11*sway,0]}};
   const Y=-sink;p.root.p[1]=Y;
   for(const [q,s] of [['r',1],['l',-1]]){const F=bz-fz[q],Dn=26.2-sink-ANK-fh[q],d=cl(Math.hypot(F,Dn),5,L1+L2-.03),k=Math.acos(cl((d*d-L1*L1-L2*L2)/(2*L1*L2),-1,1)),a=Math.atan2(F,Dn)+Math.atan2(L2*Math.sin(k),L1+L2*Math.cos(k)),g=180/Math.PI,bg=fh[q]>0?-9*Math.min(1,fh[q]/2):0;
    p['thigh_'+q]={r:[a*g,-6*s*spl[q],6*s*spl[q]]};p['shin_'+q]={r:[-k*g,0,0]};p['foot_'+q]={r:[-(a-k)*g+bg,0,-6*s*spl[q]]};
    const sg=s*sway;p['arm_'+q]={r:[8*w-15*sg+6*knock(t,C.land,9,.25),0,s*(2*w+7*wd+1.5*knock(t,C.land,9,.25))]};p['forearm_'+q]={r:[20*w+5*Math.abs(sway),0,s*(6-13*w)]};p['hand_'+q]={r:[6*w,0,0]};p['pod_'+q]={r:[.35*p['arm_'+q].r[0],0,.2*p['arm_'+q].r[2]]}}
   const fin=E.io(cl((t-C.s3-1)/(C.end-C.s3)));if(fin>0){p=mixP(p,t>C.end?PO.stand((t-C.end)/20):END,fin)}
   if(t>C.land-.3)p=PO.ground(p,0);root=T([0,HANG*drop,bz]);S.fz=fz;S.bz=bz}
  S.pose=p;S.root=root;for(const f of R.suit(p,{...root,s:1})){if(f.b.bone=='head'&&!lights.eyes)f.off=1;out.push(f)}}
 if(podOn){podp('pod',pod);podp('mast',t<C.free?pod:mA(pod,T([0,0,1.4*E.io(cl((t-C.free+1)/2))])));for(const q of ['r','l']){podp('door_'+q,D[q]);podp('bdoor_'+q,D['b'+q])}}
 if(!LIT)for(const f of out)if(f.b.name=='lamp')f.off=1;
 return S}
// helpers: a link of any length between two spots
function stretchY(f,o,m,k){const y=[m[0][1],m[1][1],m[2][1]],d=dot(f.c.map((v,i)=>v-o[i]),y),g={...f,c:f.c.map((v,i)=>v+y[i]*d*(k-1))};if(Math.abs(dot(f.V,y))>.9)g.hv*=k;return g}
function strutW(a,b,w,h,out,k){const v=sub(b,a),l=Math.hypot(...v);if(l<.3)return;const z=nz(v),x=nz(cr(Math.abs(z[1])>.9?[1,0,0]:[0,1,0],z)),y=cr(z,x),m=cols(x,y,z);if(out.inst)out.inst.push(['pod','s_'+k,{R:m.map(r=>[r[0]*w,r[1]*h,r[2]*l]),t:lerp(a,b,.5)},'brk']);for(const f of place(G.brk,{R:m,t:lerp(a,b,.5)})){const s=u=>Math.abs(dot(u,x))*w+Math.abs(dot(u,y))*h+Math.abs(dot(u,z))*l,d=f.c.map((v,i)=>v-(a[i]+b[i])/2);f.c=f.c.map((v,i)=>v+d[i]*(s(f.n)-1));f.hu*=s(f.U);f.hv*=s(f.V);out.push(f)}}
const strut=(A,a,b,w,h,out,k)=>strutW(pt(A,a),pt(A,b),w,h,out,k);
function spin(c,a,deg){const q=deg*Math.PI/180,s=Math.sin(q),k=Math.cos(q),[x,y,z]=a,m=[[k+x*x*(1-k),x*y*(1-k)-z*s,x*z*(1-k)+y*s],[y*x*(1-k)+z*s,k+y*y*(1-k),y*z*(1-k)-x*s],[z*x*(1-k)-y*s,z*y*(1-k)+x*s,k+z*z*(1-k)]];return about(c,m)}
module.exports={state,C,LEN,ZS,HANG,HITS,PLATE,key,E,cl,Q,strutW,stretchY,knock,lerp,blend};
