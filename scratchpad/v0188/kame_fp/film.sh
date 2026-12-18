# v0.18.8 first-person Kamehameha films, from the checkout root. "on [scenes]" hooks the harness in (then ./gradlew runClient),
# "off" takes it out, "films <outdir>" makes the MP4s and frame sheets.
set -e
H=src/client/java/com/projecthero/mod/client
D=scratchpad/v0188/kame_fp
case "$1" in
on)
	shift
	cp $D/KameFpHarness.java.txt $H/KameFpHarness.java
	cp $D/KameFpMixin.java.txt $H/mixin/KameFpMixin.java
	cp $D/KameFpSkinMixin.java.txt $H/mixin/KameFpSkinMixin.java
	node -e 'const fs=require("fs");const e=(f,a,b)=>{const t=fs.readFileSync(f,"utf8");if(!t.includes("KameFp"))fs.writeFileSync(f,t.replace(a,m=>m+b))};
e("src/main/resources/fabric.mod.json","\"com.projecthero.mod.client.ProjectHeroModClient\"",", \"com.projecthero.mod.client.KameFpHarness\"");
e("src/client/resources/projecthero.client.mixins.json",/"mixins"\s*:\s*\[/,"\"KameFpMixin\",\"KameFpSkinMixin\",")'
	mkdir -p run; rm -rf run/kamefp_out; echo "${*:-all}" > run/kamefp.flag
	node scratchpad/low_graphics_options.js run/options.txt ;;
off)
	rm -f $H/KameFpHarness.java $H/mixin/KameFpMixin.java $H/mixin/KameFpSkinMixin.java run/kamefp.flag
	sed -i 's/, "com.projecthero.mod.client.KameFpHarness"//' src/main/resources/fabric.mod.json
	sed -i 's/"KameFpMixin","KameFpSkinMixin",//' src/client/resources/projecthero.client.mixins.json ;;
films)
	O="$2" node -e 'const fs=require("fs"),{execFileSync:x}=require("child_process");
const FF="C:/Users/ethan/AppData/Local/CapCut/Apps/9.5.0.4050/ffmpeg.exe",b="run/kamefp_out",o=process.env.O;
fs.mkdirSync(o,{recursive:true});
for(const d of fs.readdirSync(b).filter(d=>d.startsWith("film_"))){const s=b+"/"+d+"/screenshots",n=d.slice(5),fr=fs.readdirSync(s).filter(f=>f.endsWith(".png")).sort();
const k=Math.max(1,fr.length/16);
x("node",["scratchpad/contact_sheet.js",o+"/"+n+"_sheet.png","4","0.5",...Array.from({length:Math.min(16,fr.length)},(_,i)=>s+"/"+fr[Math.floor(i*k)])]);
x(FF,["-y","-loglevel","error","-framerate","20","-i",s+"/f%04d.png","-vf","scale=960:-2","-c:v","h264_mf","-b:v","5M","-pix_fmt","yuv420p",o+"/"+n+".mp4"]);console.log(n,fr.length)}' ;;
esac
