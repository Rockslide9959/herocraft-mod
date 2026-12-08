// makes the harness from the ape one (same plumbing)
const fs=require('fs');const A='scratchpad/v0182/saiyan_ape/',D='scratchpad/v0182/saiyan_forms/';
let h=fs.readFileSync(A+'ApeFilmHarness.java.txt','utf8').replace(/\r\n/g,'\n');
let top=h.slice(h.indexOf('package'),h.indexOf('	/**\n	 * One film.'));
let start=h.slice(h.indexOf('	private static void script()'),h.indexOf('		double[] none = {};'));
const fix=s=>s.replace(/ApeFilmHarness/g,'SaiyanFilmHarness').replace(/apefilm/g,'saiyanfilm').replace('	private static final SaiyanApe APE = SaiyanApe.INSTANCE;\n','').replace('import com.projecthero.mod.saiyan.ape.SaiyanApe;\n','import com.projecthero.mod.saiyan.*;\nimport com.projecthero.mod.saiyan.kit.*;\n').replace('480_000L','900_000L');
const head='// v0.18.2 Saiyan forms film harness (self-driving, self-closing; watchdog 15 min). Use film.sh. Never commit it inside src.\n// run/saiyanfilm.flag: the scenes to film, or "all".\n';
fs.writeFileSync(D+'SaiyanFilmHarness.java.txt',head+fix(top)+fs.readFileSync(D+'scenes.part','utf8').replace('//SCRIPT',fix(start).trimEnd()));
fs.writeFileSync(D+'SaiyanFilmMixin.java.txt',fs.readFileSync(A+'ApeFilmMixin.java.txt','utf8').replace(/ApeFilmHarness/g,'SaiyanFilmHarness').replace(/ApeFilmMixin/g,'SaiyanFilmMixin'));
fs.writeFileSync(D+'film.sh',fs.readFileSync(A+'film.sh','utf8').replace(/ApeFilm/g,'SaiyanFilm').replace(/apefilm/g,'saiyanfilm').replace(/saiyan_ape/g,'saiyan_forms').replace('Great Ape','Saiyan forms'));
