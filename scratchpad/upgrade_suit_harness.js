// node scratchpad/upgrade_suit_harness.js install|remove   (the v0.18.11 Upgrade-in-Iron-Man-suits film harness; never commit it installed)
const fs = require('fs'), C = 'src/client/java/com/projecthero/mod/client/';
const J = C + 'UpgradeSuitFilmHarness.java', M = C + 'mixin/UpgradeSuitFilmCamMixin.java';
const MJ = 'src/client/resources/projecthero.client.mixins.json', FM = 'src/main/resources/fabric.mod.json';
const edit = (f, fn) => { let t = fs.readFileSync(f, 'utf8'); const cr = t.includes('\r\n'); t = fn(t.replace(/\r\n/g, '\n')); fs.writeFileSync(f, cr ? t.replace(/\n/g, '\r\n') : t); };
if (process.argv[2] === 'install') {
  fs.writeFileSync(J, fs.readFileSync('scratchpad/UpgradeSuitFilmHarness.v01811.java.txt', 'utf8'));
  fs.writeFileSync(M, fs.readFileSync('scratchpad/SuitUpFilmCamMixin.v01811.java.txt', 'utf8').replace(/\r\n/g, '\n')
    .replace(/SuitUpFilm/g, 'UpgradeSuitFilm').replace(/suitUpFilm/g, 'upgradeSuitFilm').replace(/\t\tvar fol =[\s\S]*?\n\t\t}\n(?=\t\tif \(pos)/, ''));
  edit(MJ, t => t.includes('UpgradeSuitFilm') ? t : t.replace('"mixins": [\n', '"mixins": [\n\t\t"UpgradeSuitFilmCamMixin",\n'));
  edit(FM, t => t.includes('UpgradeSuitFilm') ? t : t.replace('"com.projecthero.mod.client.ProjectHeroModClient"', '"com.projecthero.mod.client.ProjectHeroModClient",\n\t\t\t"com.projecthero.mod.client.UpgradeSuitFilmHarness"'));
} else {
  fs.rmSync(J, { force: true }); fs.rmSync(M, { force: true });
  edit(MJ, t => t.replace('\t\t"UpgradeSuitFilmCamMixin",\n', ''));
  edit(FM, t => t.replace(',\n\t\t\t"com.projecthero.mod.client.UpgradeSuitFilmHarness"', ''));
}
