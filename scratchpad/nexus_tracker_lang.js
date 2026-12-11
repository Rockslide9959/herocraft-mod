// v0.18.4 Nexus Tracker: inserts lang keys after anchor keys (line-based, key by key, keeps the rest of the file).
const fs = require('fs');
const f = process.argv[2];
let s = fs.readFileSync(f, 'utf8');
const nl = s.includes('\r\n') ? '\r\n' : '\n';
const lines = s.split(nl);
function after(anchor, entries) {
  const i = lines.findIndex(l => l.startsWith('  "' + anchor + '":'));
  if (i < 0) throw new Error('anchor ' + anchor);
  const add = entries.filter(([k]) => !lines.some(l => l.startsWith('  "' + k + '":'))).map(([k, v]) => '  ' + JSON.stringify(k) + ': ' + JSON.stringify(v) + ',');
  lines.splice(i + 1, 0, ...add);
}
after('item.projecthero.purge_charge.hint2', [
  ['item.projecthero.nexus_tracker', 'Nexus Tracker'],
  ['item.projecthero.nexus_tracker.hint', 'Hold it in either hand: it locks onto one Ultron Nexus and shows the way, even through terrain. When that Nexus falls it moves on to the next-nearest.'],
  ['item.projecthero.nexus_tracker.use', 'Right-click: next Nexus'],
  ['item.projecthero.nexus_tracker.sneak', 'Sneak + right-click: back to the nearest'],
  ['hud.projecthero.nexus_tracker.line', 'Nexus %s of %s · %s m'],
  ['hud.projecthero.nexus_tracker.next', 'Next Nexus: %s m'],
  ['hud.projecthero.nexus_tracker.target', 'Target: Nexus %s of %s · %s m'],
  ['hud.projecthero.nexus_tracker.none', 'No Nexus detected'],
  ['hud.projecthero.nexus_tracker.no_signal', 'No signal here'],
  ['hud.projecthero.nexus_tracker.scanning', 'Scanning...'],
]);
after('projecthero.guide.ultron_contagion.nexus.body', [
  ['projecthero.guide.ultron_contagion.tracker', 'Nexus Tracker'],
  ['projecthero.guide.ultron_contagion.tracker.body', 'Can\'t find the spires? Craft a Nexus Tracker (2 Ultron Scrap, 4 iron ingots, 2 redstone and a compass). Hold it in either hand: a red diamond marks one Nexus through the terrain (an arrow at the screen edge when it is behind you) and the line under your crosshair reads "Nexus 2 of 4 · 312 m". It finds every Nexus in the Overworld, even ones far away in unloaded land. It stays locked on its target as you walk; when that Nexus falls it chimes and moves on to the next-nearest ("Next Nexus: 240 m"), until it reads "No Nexus detected". Right-click picks the next Nexus, Sneak + right-click goes back to the nearest. Outside the Overworld it reads "No signal here".'],
]);
s = lines.join(nl);
JSON.parse(s);
fs.writeFileSync(f, s);
console.log('ok');
