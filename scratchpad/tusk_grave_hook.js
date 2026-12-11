// v0.18.4 TEMP: hook the Tusk finale harness with the YAGM grave run in ("on") or out ("off"), plus YAGM + OctoLib + Architectury from
// run/yagm_libs/ on the dev runtime classpath only (modLocalRuntime, never committed). Run from the checkout root. Then write
// run/tuskgrave.flag = "<tag>" and run/tuskfin.flag = "<out dir>", low_graphics_options.js, ./gradlew runClient. "off" before committing.
const fs = require('fs');
const { execFileSync } = require('child_process');
const on = process.argv[2] !== 'off';
execFileSync('node', ['scratchpad/tusk_finale_film_hook.js', on ? 'on' : 'off'], { stdio: 'inherit' });
if (on) fs.copyFileSync('scratchpad/TuskFinaleFilmHarness.v0184grave.java.txt', 'src/client/java/com/projecthero/mod/client/TuskFinaleFilmHarness.java');
const f = 'build.gradle';
let t = fs.readFileSync(f, 'utf8');
const nl = t.includes('\r\n') ? '\r\n' : '\n';
const a = '\tmodGametestImplementation fabricApi.module("fabric-gametest-api-v1", project.fabric_api_version)';
const b = a + nl + '\tmodLocalRuntime fileTree(dir: "run/yagm_libs", include: "*.jar") // TEMP-HARNESS' + nl + '\tlocalRuntime fileTree(dir: "run/yagm_plain", include: "*.jar") // TEMP-HARNESS2';
if (on && !t.includes('TEMP-HARNESS')) t = t.replace(a, b);
if (!on) t = t.replace(b, a);
fs.writeFileSync(f, t);
console.log(on ? 'grave hooked' : 'grave unhooked');
