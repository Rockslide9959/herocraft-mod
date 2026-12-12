# v0.18.5 Potara suit stills, from the checkout root. "on" hooks the harness in (then ./gradlew runClient), "off" takes it out.
set -e
H=src/client/java/com/projecthero/mod/client
D=scratchpad/v0185/potara_suit
case "$1" in
on)
	cp $D/PotaraFilmHarness.java.txt $H/PotaraFilmHarness.java
	cp $D/PotaraFilmMixin.java.txt $H/mixin/PotaraFilmMixin.java
	cp $D/PotaraFilmSkinMixin.java.txt $H/mixin/PotaraFilmSkinMixin.java
	node -e 'const fs=require("fs");const e=(f,a,b)=>{const t=fs.readFileSync(f,"utf8");if(!t.includes("PotaraFilm"))fs.writeFileSync(f,t.replace(a,m=>m+b))};
e("src/main/resources/fabric.mod.json","\"com.projecthero.mod.client.ProjectHeroModClient\"",", \"com.projecthero.mod.client.PotaraFilmHarness\"");
e("src/client/resources/projecthero.client.mixins.json",/"client"\s*:\s*\[/,"\"PotaraFilmMixin\",\"PotaraFilmSkinMixin\",")'
	mkdir -p run; rm -rf run/potarafilm_out; echo all > run/potarafilm.flag
	node scratchpad/low_graphics_options.js run/options.txt ;;
off)
	rm -f $H/PotaraFilmHarness.java $H/mixin/PotaraFilmMixin.java $H/mixin/PotaraFilmSkinMixin.java run/potarafilm.flag
	sed -i 's/, "com.projecthero.mod.client.PotaraFilmHarness"//' src/main/resources/fabric.mod.json
	sed -i 's/"PotaraFilmMixin","PotaraFilmSkinMixin",\?//' src/client/resources/projecthero.client.mixins.json ;;
esac
