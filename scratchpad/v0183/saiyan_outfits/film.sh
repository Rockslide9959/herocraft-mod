# v0.18.3 Saiyan outfit stills, from the checkout root. "on" hooks the harness in (then ./gradlew runClient), "off" takes it out,
# "sheets" makes the comparison sheets in docs/screenshots/v0.18.3/.
set -e
H=src/client/java/com/projecthero/mod/client
D=scratchpad/v0183/saiyan_outfits
case "$1" in
on)
	cp $D/OutfitFilmHarness.java.txt $H/OutfitFilmHarness.java
	cp $D/OutfitFilmMixin.java.txt $H/mixin/OutfitFilmMixin.java
	cp $D/OutfitSkinMixin.java.txt $H/mixin/OutfitSkinMixin.java
	node -e 'const fs=require("fs");const e=(f,a,b)=>{const t=fs.readFileSync(f,"utf8");if(!t.includes("OutfitFilm"))fs.writeFileSync(f,t.replace(a,m=>m+b))};
e("src/main/resources/fabric.mod.json","\"com.projecthero.mod.client.ProjectHeroModClient\"",", \"com.projecthero.mod.client.OutfitFilmHarness\"");
e("src/client/resources/projecthero.client.mixins.json",/"client"\s*:\s*\[/,"\"OutfitFilmMixin\",\"OutfitSkinMixin\",")'
	mkdir -p run; rm -rf run/outfitfilm_out; echo all > run/outfitfilm.flag
	node scratchpad/low_graphics_options.js run/options.txt ;;
off)
	rm -f $H/OutfitFilmHarness.java $H/mixin/OutfitFilmMixin.java $H/mixin/OutfitSkinMixin.java run/outfitfilm.flag
	sed -i 's/, "com.projecthero.mod.client.OutfitFilmHarness"//' src/main/resources/fabric.mod.json
	sed -i 's/"OutfitFilmMixin","OutfitSkinMixin",\?//' src/client/resources/projecthero.client.mixins.json ;;
esac
