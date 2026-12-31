// adds the keys of a JSON file to en_us.json before its last entry, keeping the rest of the file byte for byte: node lang.js keys.json
const fs=require('fs');const f='src/main/resources/assets/projecthero/lang/en_us.json';let s=fs.readFileSync(f,'utf8');const nl=s.includes('\r\n')?'\r\n':'\n';const have=JSON.parse(s),add=JSON.parse(fs.readFileSync(process.argv[2],'utf8'));
const ind=(s.match(/\n([ \t]+)"/)||[,'  '])[1];let fresh=[];
for(const[k,v]of Object.entries(add)){if(k in have){if(have[k]!==v){const a=JSON.stringify(k);const i=s.indexOf(a+':');const e=s.indexOf('\n',i);const line=s.slice(i,e).replace(/\r$/,'');s=s.slice(0,i)+a+': '+JSON.stringify(v)+(line.trimEnd().endsWith(',')?',':'')+s.slice(i+line.length)}}else fresh.push(ind+JSON.stringify(k)+': '+JSON.stringify(v))}
if(fresh.length){const i=s.lastIndexOf('}');const head=s.slice(0,i).trimEnd();s=head+','+nl+fresh.join(','+nl)+nl+s.slice(i)}
JSON.parse(s);fs.writeFileSync(f,s);console.log('added',fresh.length);
