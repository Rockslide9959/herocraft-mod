// TEMP: hooks ShazamTouchHarness in, or out with "off". Run from the worktree root: node scratchpad/shazam/touch_harness_hook.js [off]
const fs = require('fs'), off = process.argv[2] === 'off', sp = 'scratchpad/shazam/', c = 'src/client/java/com/projecthero/mod/client/';
const parts = fs.readFileSync(sp + 'ShazamTouchHarnessMixins.v0182.java.txt', 'utf8').split(/^=== (\S+)\r?\n/m).slice(1);
const files = [[c + 'ShazamTouchHarness.java', fs.readFileSync(sp + 'ShazamTouchHarness.v0182.java.txt', 'utf8')]];
for (let i = 0; i < parts.length; i += 2) files.push([c + 'mixin/' + parts[i], parts[i + 1]]);
for (const [f, t] of files) off ? fs.rmSync(f, { force: true }) : fs.writeFileSync(f, t);
function edit(f, a, add) { let t = fs.readFileSync(f, 'utf8'); const nl = t.includes('\r\n') ? '\r\n' : '\n'; t = t.replace(nl + add, ''); if (!off) { if (!t.includes(a)) throw new Error(f); t = t.replace(a, a + nl + add); } fs.writeFileSync(f, t); }
edit('src/client/resources/projecthero.client.mixins.json', '\t\t"AlienXHallCameraMixin",', '\t\t"ShazamTouchHarnessMixin", "ShazamTouchHarnessSkinMixin",');
edit(c + 'ProjectHeroModClient.java', '\t\tModKeyBindings.initialize();', '\t\tShazamTouchHarness.init(); // TEMP-HARNESS');
