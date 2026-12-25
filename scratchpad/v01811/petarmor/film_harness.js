// node scratchpad/v01811/petarmor/film_harness.js install|remove (from the worktree root)
const fs = require('fs'), D = 'scratchpad/v01811/petarmor/', C = 'src/client/java/com/projecthero/mod/client/', MJ = 'src/client/resources/projecthero.client.mixins.json', FM = 'src/main/resources/fabric.mod.json';
const files = [[D + 'PetArmourFilm.java.txt', C + 'PetArmourFilm.java'], [D + 'PetArmourFilmCamMixin.java.txt', C + 'mixin/PetArmourFilmCamMixin.java']];
const edit = (f, fn) => { const t = fs.readFileSync(f, 'utf8'), crlf = t.includes('\r\n'), u = fn(t.replace(/\r\n/g, '\n')); fs.writeFileSync(f, crlf ? u.replace(/\n/g, '\r\n') : u); };
const m = '\t\t"PetArmourFilmCamMixin",\n', e = ',\n\t\t\t"com.projecthero.mod.client.PetArmourFilm"';
if (process.argv[2] === 'install') {
	for (const [a, b] of files) fs.copyFileSync(a, b);
	edit(MJ, t => t.includes(m) ? t : t.replace('"mixins": [\n', '"mixins": [\n' + m)); edit(FM, t => t.includes(e) ? t : t.replace('"com.projecthero.mod.client.ProjectHeroModClient"', '"com.projecthero.mod.client.ProjectHeroModClient"' + e));
} else { for (const [, b] of files) fs.rmSync(b, { force: true }); edit(MJ, t => t.replace(m, '')); edit(FM, t => t.replace(e, '')); }
console.log(process.argv[2], 'done');
