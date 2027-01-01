// v0.18.12: node gen_glow.js -> textures/entity/hulk_glow_a.png (eyes, chest, fists, forearms) and hulk_glow_b.png (shoulders, back, veins), 512x512
const fs=require('fs'),path=require('path'),G=require('./preview/glow.js'),R=require('./preview/render.js');const E=path.join(__dirname,'../../src/main/resources/assets/projecthero/textures/entity/');
G.sheets().forEach((s,i)=>{fs.writeFileSync(E+'hulk_glow_'+'ab'[i]+'.png',R.png(s,512,512,4));let n=0;for(let k=3;k<s.length;k+=4)if(s[k])n++;console.log('ab'[i],n)});
