# v0.18.2 Saiyan forms films, from the checkout root. "on [scenes]" hooks the harness in (then ./gradlew runClient), "off" takes it out,
# "films" makes the MP4s (real time: one frame a game tick) and frame sheets.
set -e
H=src/client/java/com/projecthero/mod/client
D=scratchpad/v0182/saiyan_forms
case "$1" in
on)
	shift
	cp $D/SaiyanFilmHarness.java.txt $H/SaiyanFilmHarness.java
	cp $D/SaiyanFilmMixin.java.txt $H/mixin/SaiyanFilmMixin.java
	node -e 'const fs=require("fs");const e=(f,a,b)=>{const t=fs.readFileSync(f,"utf8");if(!t.includes("SaiyanFilm"))fs.writeFileSync(f,t.replace(a,m=>m+b))};
e("src/main/resources/fabric.mod.json","\"com.projecthero.mod.client.ProjectHeroModClient\"",", \"com.projecthero.mod.client.SaiyanFilmHarness\"");
e("src/client/resources/projecthero.client.mixins.json",/"client"\s*:\s*\[/,"\"SaiyanFilmMixin\",")'
	mkdir -p run; rm -rf run/saiyanfilm_out; echo "${*:-all}" > run/saiyanfilm.flag
	node scratchpad/low_graphics_options.js run/options.txt ;;
off)
	rm -f $H/SaiyanFilmHarness.java $H/mixin/SaiyanFilmMixin.java run/saiyanfilm.flag
	sed -i 's/, "com.projecthero.mod.client.SaiyanFilmHarness"//' src/main/resources/fabric.mod.json
	sed -i 's/"SaiyanFilmMixin",//' src/client/resources/projecthero.client.mixins.json ;;
films)
	node -e 'const fs=require("fs"),{execFileSync:x}=require("child_process");
const FF="C:/Users/ethan/AppData/Local/CapCut/Apps/9.5.0.4050/ffmpeg.exe",b="run/saiyanfilm_out",o="docs/screenshots/v0.18.2/saiyan_forms";
fs.mkdirSync(o,{recursive:true});
for(const d of fs.readdirSync(b).filter(d=>d.startsWith("film_"))){const s=b+"/"+d+"/screenshots",n=d.slice(5),fr=fs.readdirSync(s).filter(f=>f.endsWith(".png")).sort();
const k=Math.max(1,fr.length/16);
x("node",["scratchpad/contact_sheet.js",o+"/"+n+"_sheet.png","4","0.5",...Array.from({length:Math.min(16,fr.length)},(_,i)=>s+"/"+fr[Math.floor(i*k)])]);
x(FF,["-y","-loglevel","error","-framerate","20","-i",s+"/f%04d.png","-vf","scale=960:-2","-c:v","h264_mf","-b:v","5M","-pix_fmt","yuv420p",o+"/"+n+".mp4"]);console.log(n,fr.length)}' ;;
esac
