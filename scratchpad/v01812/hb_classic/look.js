// quick look while building: node look.js out.png [view ...]
const R=require('./render.js'),V={front:[0,4,10.6,[0,28,0]],q:[-35,8,10.6,[0,28,0]],side:[-90,4,10.6,[0,28,0]],back:[180,4,10.6,[0,28,0]],ql:[35,8,10.6,[0,28,0]],qb:[145,8,10.6,[0,28,0]],head:[0,2,30,[0,47,0]],hand:[-60,5,26,[14,20,-1]],arm:[-60,8,18,[13,27,0]],pod:[-35,20,24,[12,43,0]],leg:[-30,6,20,[6,13,0]],headq:[-35,8,30,[0,47,0]]};
const a=process.argv.slice(3),w=520,h=640,o=R.image(w*a.length,h),f=R.suit();a.forEach((n,i)=>{const [yaw,pitch,scale,at]=V[n];R.blit(o,R.shot(w,h,{yaw,pitch,scale,at},f),i*w,0)});R.save(process.argv[2],o);
const A=R.atlas();console.log('boxes',R.M.B.length,'sheet',A.W,A.H,'used',A.used,'hidden sides left out',A.skipped);
