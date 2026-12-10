# v0.18.3 Kamehameha / first-person flight films, from the checkout root. "on [scenes]" hooks the harness in (then ./gradlew runClient),
# "off" takes it out, "films <outdir>" makes the MP4s and frame sheets.
set -e
H=src/client/java/com/projecthero/mod/client
D=scratchpad/v0183/saiyan_kame
case "$1" in
on)
	shift
	cp $D/KameFilmHarness.java.txt $H/KameFilmHarness.java
	cp $D/KameFilmMixin.java.txt $H/mixin/KameFilmMixin.java
	cp $D/KameFilmSkinMixin.java.txt $H/mixin/KameFilmSkinMixin.java
	node -e 'const fs=require("fs");const e=(f,a,b)=>{const t=fs.readFileSync(f,"utf8");if(!t.includes("KameFilm"))fs.writeFileSync(f,t.replace(a,m=>m+b))};
e("src/main/resources/fabric.mod.json","\"com.projecthero.mod.client.ProjectHeroModClient\"",", \"com.projecthero.mod.client.KameFilmHarness\"");
e("src/client/resources/projecthero.client.mixins.json",/"mixins"\s*:\s*\[/,"\"KameFilmMixin\",\"KameFilmSkinMixin\",")'
	mkdir -p run; rm -rf run/kamefilm_out; echo "${*:-all}" > run/kamefilm.flag
	node scratchpad/low_graphics_options.js run/options.txt ;;
off)
	rm -f $H/KameFilmHarness.java $H/mixin/KameFilmMixin.java $H/mixin/KameFilmSkinMixin.java run/kamefilm.flag
	sed -i 's/, "com.projecthero.mod.client.KameFilmHarness"//' src/main/resources/fabric.mod.json
	sed -i 's/"KameFilmMixin","KameFilmSkinMixin",//' src/client/resources/projecthero.client.mixins.json ;;
films)
	O="$2" node -e 'const fs=require("fs"),{execFileSync:x}=require("child_process");
const FF="C:/Users/ethan/AppData/Local/CapCut/Apps/9.5.0.4050/ffmpeg.exe",b="run/kamefilm_out",o=process.env.O;
fs.mkdirSync(o,{recursive:true});
for(const d of fs.readdirSync(b).filter(d=>d.startsWith("film_"))){const s=b+"/"+d+"/screenshots",n=d.slice(5),fr=fs.readdirSync(s).filter(f=>f.endsWith(".png")).sort();
const k=Math.max(1,fr.length/16);
x("node",["scratchpad/contact_sheet.js",o+"/"+n+"_sheet.png","4","0.5",...Array.from({length:Math.min(16,fr.length)},(_,i)=>s+"/"+fr[Math.floor(i*k)])]);
x(FF,["-y","-loglevel","error","-framerate","20","-i",s+"/f%04d.png","-vf","scale=960:-2","-c:v","h264_mf","-b:v","5M","-pix_fmt","yuv420p",o+"/"+n+".mp4"]);console.log(n,fr.length)}' ;;
esac
