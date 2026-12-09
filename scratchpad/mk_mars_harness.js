// Builds scratchpad/MarsFilmHarness.v0182.java.txt from the Moon harness's frame + the Mars plans below.
const fs = require('fs');
let s = fs.readFileSync('scratchpad/MoonFilmHarness.v0182.java.txt', 'utf8').replace(/\r\n/g, '\n');
const cut = (from, to, rep) => { const a = s.indexOf(from), b = s.indexOf(to, a); if (a < 0 || b < 0) throw new Error('cut ' + from); s = s.slice(0, a) + rep + s.slice(b); };
s = s.replace(/MoonFilmHarness/g, 'MarsFilmHarness').replace(/moon\.flag/g, 'mars.flag').replace(/SpaceDimensions\.MOON/g, 'SpaceDimensions.MARS').replace(/moon_film/g, 'mars_film').replace('"MOON_"', '"MARS_"')
  .replace(/moon-watchdog/, 'mars-watchdog').replace('import com.projecthero.mod.space.worldgen.MoonMaw;\n', '').replace('import com.projecthero.mod.space.worldgen.MoonRegions;\n', 'import com.projecthero.mod.space.mars.surface.*;\n')
  .replace(/\bmoon\b(?=[.;]| =)/g, 'mars').replace(/lunar noon/, 'noon').replace('24000L', 'mode.contains("night") ? 18000L : 5000L').replace('|terrain" or "|maw" or "|mobs"', '|map" (a map and timings), "|stills", "|films", "|storm", add "_night" for night')
  .replace('mode.equals("mobs") ? 5 : 14', 'mode.startsWith("walk") ? 12 : mode.startsWith("patrol") || mode.startsWith("sink") ? 8 : 20').replace('new WorldOptions(5175L', 'new WorldOptions(Long.getLong("mars.seed", 5175L)').replace('780_000L', 'mode.startsWith("patrol") ? 110_000L : mode.startsWith("sink") ? 170_000L : 1_500_000L');
cut('			if (mode.equals("mobs")) {', '		}\n		if (tk > 70) {', '			plan(mc);\n');
cut('	private static void terrain(Minecraft mc) {', '	private static void createWorld() {', fs.readFileSync('scratchpad/MarsFilmPlans.v0182.java.txt', 'utf8').replace(/\r\n/g, '\n') + '\n');
fs.writeFileSync('scratchpad/MarsFilmHarness.v0182.java.txt', s);
// v0.18.1's terrain, for comparing
const OLD = 'src/client/java/com/projecthero/mod/client/OldMarsTerrain.java';
if (process.argv[2] === 'on') {
  fs.writeFileSync(OLD, require('child_process').execSync('git show v0.18.1:src/main/java/com/projecthero/mod/space/worldgen/PlanetTerrain.java').toString()
    .replace(/PlanetTerrain/g, 'OldMarsTerrain').replace('package com.projecthero.mod.space.worldgen;', 'package com.projecthero.mod.client;\n\nimport com.projecthero.mod.space.worldgen.*;'));
  fs.writeFileSync('src/client/java/com/projecthero/mod/client/MarsFilmHarness.java', s);
  const p = 'src/main/resources/fabric.mod.json', j = fs.readFileSync(p, 'utf8');
  if (!j.includes('MarsFilmHarness')) fs.writeFileSync(p, j.replace(/("client"\s*:\s*\[\s*)/, '$1"com.projecthero.mod.client.MarsFilmHarness", '));
}
if (process.argv[2] === 'off') {
  fs.rmSync(OLD, { force: true });
  fs.rmSync('src/client/java/com/projecthero/mod/client/MarsFilmHarness.java', { force: true });
  const p = 'src/main/resources/fabric.mod.json', j = fs.readFileSync(p, 'utf8');
  fs.writeFileSync(p, j.replace('"com.projecthero.mod.client.MarsFilmHarness", ', ''));
}
