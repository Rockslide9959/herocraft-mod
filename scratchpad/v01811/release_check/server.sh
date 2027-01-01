#!/bin/bash
# server.sh <finished jar> <minecraft-server.jar (Mojang's bundle)>   a real dedicated server (not dev) with Fabric API and GeckoLib of the test modpack.
# Makes a fresh world, loads land in the Overworld, Nether and End, tries the commands, then stops by itself.
M="$HOME/curseforge/minecraft/Instances/herocraft test/mods"; I=$(cygpath -m "$HOME")/curseforge/minecraft/Install; R=build/realserver
rm -rf $R; mkdir -p $R/mods $R/bundle; cp "$1" "$M"/{fabric-api,geckolib}-*.jar $R/mods/ || exit 1
unzip -q "$2" 'META-INF/*' -d $R/bundle
node -e '
const fs=require("fs"),path=require("path"),[I,R]=process.argv.slice(1),out=[];
for(const l of JSON.parse(fs.readFileSync(`${I}/versions/fabric-loader-0.19.3-1.21.1/fabric-loader-0.19.3-1.21.1.json`)).libraries.slice()){
 const [g,a,v,c]=l.name.split(":");if(g.startsWith("org.lwjgl"))continue;
 if(!/fabricmc|ow2/.test(g))continue;
 const p=`${I}/libraries/${g.replace(/\./g,"/")}/${a}/${v}/${a}-${v}.jar`;if(fs.existsSync(p))out.push(p);else console.error("missing",p);}
const walk=d=>{for(const f of fs.readdirSync(d)){const p=path.join(d,f);fs.statSync(p).isDirectory()?walk(p):p.endsWith(".jar")&&out.push(path.resolve(p).replace(/\\/g,"/"));}};
walk(R+"/bundle/META-INF/libraries");walk(R+"/bundle/META-INF/versions");
fs.writeFileSync(R+"/cp.txt","-cp\n\""+out.join(";")+"\"\n");' $I $R
echo "eula=true" > $R/eula.txt # the same answer as in the project's own run/eula.txt
printf 'online-mode=false\nserver-ip=127.0.0.1\nserver-port=25799\nlevel-seed=17051\nview-distance=6\nsimulation-distance=5\nmax-tick-time=-1\n' > $R/server.properties
cd $R; L=log.txt; : > $L
waitfor() { for i in $(seq 1 "$2"); do grep -qE "$1" $L && return 0; sleep 1; done; echo "TIMEOUT waiting for: $1"; return 1; }
( waitfor 'Done \(' 300 >&2 || { echo stop; exit; }
  echo "forceload add 0 0 255 255"; echo "execute in minecraft:the_nether run forceload add 0 0 127 127"; echo "execute in minecraft:the_end run forceload add 0 0 127 127"
  echo "forceload add 2000 2000 2255 2255"; sleep 90
  echo "projecthero power grant asta"; echo "projecthero locate grimoire_tower"; echo "projecthero locate anthill"; echo "projecthero uniquepowers list"; echo "forceload query"; echo "save-all flush"; sleep 15; echo "stop" ) 2>>$L |
  java -Xmx3g "@cp.txt" net.fabricmc.loader.impl.launch.knot.KnotServer nogui >> $L 2>&1
echo "exit ${PIPESTATUS[1]}"
