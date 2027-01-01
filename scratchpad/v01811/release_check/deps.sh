#!/bin/bash
# deps.sh <mods folder> [more jars...]   before a game starts: every mod (also the ones packed inside a jar) must find the mods it depends on. Exit 1 = one is missing.
T="$(mktemp -d)"; n=0
look() { # a jar: keep its fabric.mod.json, then the jars packed inside it
  local d="$T/$((++n))" j; mkdir -p "$d"
  unzip -q -o "$1" fabric.mod.json -d "$d" 2>/dev/null && echo "$(basename "$1")" > "$d/from"
  unzip -q -o -j "$1" 'META-INF/jars/*.jar' -d "$d/in" 2>/dev/null
  for j in "$d"/in/*.jar; do [ -f "$j" ] && look "$j"; done
}
for j in "$1"/*.jar "${@:2}"; do look "$j"; done
node -e '
const fs=require("fs"),T=process.argv[1],mods=[],have=new Set(["minecraft","java","fabricloader","mixinextras"]);
for(const d of fs.readdirSync(T)){const f=`${T}/${d}/fabric.mod.json`;if(!fs.existsSync(f))continue;
 const m=JSON.parse(fs.readFileSync(f,"utf8").replace(/[\u0000-\u001f]+/g," "));mods.push([m,fs.readFileSync(`${T}/${d}/from`,"utf8").trim()]);have.add(m.id);for(const p of m.provides||[])have.add(p);}
let bad=0;for(const [m,from] of mods)for(const [id,v] of Object.entries(m.depends||{}))if(!have.has(id)){bad++;console.log(`[deps] MISSING: ${from} needs ${id} ${v}`);}
console.log(`[deps] ${mods.length} mods looked at, ${bad} missing`);process.exit(bad||!mods.length?1:0);' "$(cygpath -m "$T")"; r=$?
rm -rf "${T:?}"; exit $r
