# strip.sh <up|down> <out png> <skin> <wide|slim> times... : front and back of the clip's moments, from the game's own code
D=scratchpad/v01811/mk12_nanotech/pixel; S=$PX; K=$1; O=$2; SK=$3; M=$4; shift 4; mkdir -p $S/cls $S/fr
javac -d $S/cls src/client/java/com/projecthero/mod/client/ironman/nano/NanoPixels.java $D/Frames.java && java -cp $S/cls Frames src/main/resources/assets/projecthero $SK $M $S/fr $K "$@" && node -e "
const v=require('./$D/view.js');const[k,o,m,f,...ts]=process.argv.slice(1);const L=t=>[{tex:f+'/'+k+'_'+t+'_skin.png'},{tex:f+'/'+k+'_'+t+'_suit.png',grow:.05,outerGrow:.25,wideTex:true},{tex:f+'/'+k+'_'+t+'_glow.png',grow:.055,outerGrow:.255,wideTex:true,glow:true}];
const R=y=>v.sheet(ts.map(t=>v.render(L(t),{yaw:y,pitch:12,scale:8,W:150,H:290,slim:m==='slim'})),undefined,4);v.save(o,v.stack([R(-28),R(152)]));" $K $O $M $S/fr "$@"
