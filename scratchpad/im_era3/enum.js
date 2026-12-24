// adds one Era III suit to the tests that list every suit. node enum.js <id> <h/c/l/b> <tough> <res> <pool> <melee>
const fs=require('fs');const [,,id,plate,tough,res,pool,melee]=process.argv,G='src/gametest/java/com/projecthero/mod/gametest/';
const prev='mark_'+(+id.slice(5)-1);
function ed(f,fn){let t=fs.readFileSync(G+f,'utf8');const c=t.includes('\r\n');t=t.replace(/\r\n/g,'\n');const n=fn(t);if(n===t)throw f;fs.writeFileSync(G+f,c?n.replace(/\n/g,'\r\n'):n);}
const add=(t,re,s)=>{if(!re.test(t))throw re;return t.replace(re,(m,a,b)=>a+s+b);};
ed('IronManEraOneArmourGameTests.java',t=>{
 t=t.replace(`"${prev}" }; // v0.18.11`,`"${prev}", "${id}" }; // v0.18.11`);
 t=add(t,/(PLATE = [\s\S]*?\})( \}; \/\/ v0\.17\.7)/,`, { ${plate.split('/').join(', ')} }`);
 t=add(t,/(TOUGH = \{[^}]*?)( \};)/,`, ${tough}f`); t=add(t,/(RESISTANCE = \{[^}]*?)( \};)/,`, ${res}`); return add(t,/(POOLS = \{[^}]*?)( \};)/,`, ${pool}f`);});
ed('IronManEquipMeleeV0177GameTests.java',t=>add(add(t,/("mark_8", (?:"mark_1\d"(?:, )?)*)( \};)/,`, "${id}"`),/(float\[\] melee = \{[^}]*?)( \};)/,`, ${melee}`));
ed('IronManEraOneCoreGameTests.java',t=>t.split(`"${prev}")`).join(`"${prev}", "${id}")`));
ed('IronManMicroRepeaterGameTests.java',t=>t.replace(`"${prev}" }`,`"${prev}", "${id}" }`));
ed('IronManComicV0161GameTests.java',t=>add(add(t,/(ORDER = \{[^}]*?)( \};)/,`, "${id}"`),/(INTEGRITY = \{[^}]*?)( \};)/,`, ${pool}`));
console.log('enumerated',id);
