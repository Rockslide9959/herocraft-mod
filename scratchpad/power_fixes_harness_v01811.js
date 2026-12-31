// v0.18.11 power fixes: writes PowerFixesFilmHarness + its camera from the Sentry's (same stage, keys and recorder), then
//   node scratchpad/ghostrider_harness_v01811.js install PowerFixesFilmHarness PowerFixesFilmCamMixin   (flag: run/syfilm.flag, "<out dir>", then a regex)
const fs = require('fs');
let t = fs.readFileSync('scratchpad/SentryFilmHarness.v01811.java.txt', 'utf8').replace(/\r\n/g, '\n').replace(/SentryFilmHarness/g, 'PowerFixesFilmHarness');
const a = t.indexOf('	private static void plan(Minecraft mc) {'), b = t.indexOf('	private static void tick(Minecraft mc) {');
const arena = t.slice(t.indexOf('	/** Open grass, the suit on or not'), t.indexOf('	private static Object[] join('));
t = t.slice(0, a) + arena + fs.readFileSync('scratchpad/PowerFixesPlan.v01811.java.txt', 'utf8').replace(/\r\n/g, '\n') + t.slice(b);
t = t.replace('\t\tif (rec != null && (s - recFrom)', '\t\tlog(mc);\n\t\tif (rec != null && (s - recFrom)');
fs.writeFileSync('scratchpad/PowerFixesFilmHarness.v01811.java.txt', t);
fs.writeFileSync('scratchpad/PowerFixesFilmCamMixin.v01811.java.txt', fs.readFileSync('scratchpad/SentryFilmCamMixin.v01811.java.txt', 'utf8').replace(/SentryFilm/g, 'PowerFixesFilm'));
