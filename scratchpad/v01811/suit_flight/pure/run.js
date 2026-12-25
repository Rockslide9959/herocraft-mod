// Compiles the pure pathfinder with its tests and runs the parts side by side (no Gradle, no Minecraft). From the checkout root.
const { execFileSync, spawn } = require('child_process'); const fs = require('fs');
const src = 'src/main/java/com/projecthero/mod/ironman/suit/flight/', out = 'build/suitflight_pure'; fs.mkdirSync(out, { recursive: true });
execFileSync('javac', ['-d', out, src + 'FlightGrid.java', src + 'PathSearch.java', 'scratchpad/v01811/suit_flight/pure/PathTests.java'], { stdio: 'inherit' });
const parts = [['0', '750'], ['750', '1500'], ['hand'], ['grow', '0', '30'], ['grow', '30', '60'], ['grow', '60', '90']]; let bad = 0;
const go = p => new Promise(ok => spawn('java', ['-Xmx700m', '-XX:+UseSerialGC', '-cp', out, 'PathTests', ...p], { stdio: 'inherit' }).on('exit', c => { bad |= c; ok(); }));
// the timed hall runs alone, so its number means something
Promise.all(parts.map(go)).then(() => go(['hall'])).then(() => process.exit(bad ? 1 : 0));
