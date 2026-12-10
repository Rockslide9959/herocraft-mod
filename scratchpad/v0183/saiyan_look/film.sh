# v0.18.3 Saiyan Look menu films/stills, from the checkout root. "on" hooks the harness in (then ./gradlew runClient), "off" takes it
# out, "films <outdir>" makes the MP4s and frame sheets from run/lookfilm_out.
set -e
H=src/client/java/com/projecthero/mod/client
D=scratchpad/v0183/saiyan_look
case "$1" in
on)
	cp $D/LookFilmHarness.java.txt $H/LookFilmHarness.java
	cp $D/LookFilmMixin.java.txt $H/mixin/LookFilmMixin.java
	cp $D/LookSkinMixin.java.txt $H/mixin/LookSkinMixin.java
	node -e 'const fs=require("fs");const e=(f,a,b)=>{const t=fs.readFileSync(f,"utf8");if(!t.includes("LookFilm"))fs.writeFileSync(f,t.replace(a,m=>m+b))};
e("src/main/resources/fabric.mod.json","\"com.projecthero.mod.client.ProjectHeroModClient\"",", \"com.projecthero.mod.client.LookFilmHarness\"");
e("src/client/resources/projecthero.client.mixins.json",/"mixins"\s*:\s*\[/,"\"LookFilmMixin\",\"LookSkinMixin\",")'
	mkdir -p run; rm -rf run/lookfilm_out; echo all > run/lookfilm.flag
	node scratchpad/low_graphics_options.js run/options.txt ;;
off)
	rm -f $H/LookFilmHarness.java $H/mixin/LookFilmMixin.java $H/mixin/LookSkinMixin.java run/lookfilm.flag
	sed -i 's/, "com.projecthero.mod.client.LookFilmHarness"//' src/main/resources/fabric.mod.json
	sed -i 's/"LookFilmMixin","LookSkinMixin",//' src/client/resources/projecthero.client.mixins.json ;;
films)
	O="$2" node -e 'const fs=require("fs"),{execFileSync:x}=require("child_process");
const FF="C:/Users/ethan/AppData/Local/CapCut/Apps/9.5.0.4050/ffmpeg.exe",b="run/lookfilm_out",o=process.env.O;
fs.mkdirSync(o,{recursive:true});
for(const d of fs.readdirSync(b).filter(d=>d.startsWith("film_"))){const s=b+"/"+d+"/screenshots",n=d.slice(5),fr=fs.readdirSync(s).filter(f=>f.endsWith(".png")).sort();
const k=Math.max(1,fr.length/16);
x("node",["scratchpad/contact_sheet.js",o+"/"+n+"_sheet.png","4","0.5",...Array.from({length:Math.min(16,fr.length)},(_,i)=>s+"/"+fr[Math.floor(i*k)])]);
x(FF,["-y","-loglevel","error","-framerate","20","-i",s+"/f%04d.png","-vf","scale=960:-2","-c:v","h264_mf","-b:v","5M","-pix_fmt","yuv420p",o+"/"+n+".mp4"]);console.log(n,fr.length)}' ;;
esac
