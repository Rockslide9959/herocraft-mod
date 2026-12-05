const fs = require('fs');
const LIST = '"ladybug", "cat_noir", "rena_rouge", "hawk_moth", "carapace", "pegasus", "viperion", "multimouse", "queen_bee", "ryuko"';
const ADD = ', "red_ranger", "black_ranger", "blue_ranger", "green_ranger", "pink_ranger"';
for (const f of ['src/main/java/com/projecthero/mod/hero/HeroTiers.java', 'src/main/java/com/projecthero/mod/hero/PowerGrants.java', 'src/main/java/com/projecthero/mod/command/HeroCommand.java']) {
  let s = fs.readFileSync(f, 'utf8'); const n = s.split(LIST).length - 1;
  s = s.split(LIST).join(LIST + ADD);
  if (f.endsWith('HeroTiers.java')) {
    const re = /(\t+)(case "ryuko" -> com\.projecthero\.mod\.miraculous\.Miraculous\.holds\(player, com\.projecthero\.mod\.miraculous\.Kwami\.LONGG\); \/\/ v0\.17\.3)/;
    s = s.replace(re, (m, t) => m + ['RED', 'BLACK', 'BLUE', 'GREEN', 'PINK'].map(c => `\r\n${t}case "${c.toLowerCase()}_ranger" -> com.projecthero.mod.miraculous.Miraculous.holds(player, com.projecthero.mod.miraculous.Kwami.${c}_ENERGEM); // v0.18.2`).join(''));
    if (!s.includes('"red_ranger" -> ')) console.log('MISS holds');
  }
  if (!s.includes('\r\n')) s = s.replace(/\r\n/g, '\n');
  fs.writeFileSync(f, s); console.log(f, n);
}
