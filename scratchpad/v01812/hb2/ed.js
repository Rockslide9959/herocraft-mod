// small exact edits that keep a file's line ends: ed(file, [[old, new], ...])
const fs=require('fs');module.exports=(f,l)=>{let t=fs.readFileSync(f,'utf8');const crlf=t.includes('\r\n');t=t.replace(/\r\n/g,'\n');for(const [a,b] of l){const n=t.split(a).length-1;if(n!==1)throw new Error(f+': '+n+'x '+a.slice(0,90));t=t.replace(a,()=>b)}if(crlf)t=t.replace(/\n/g,'\r\n');fs.writeFileSync(f,t)};
