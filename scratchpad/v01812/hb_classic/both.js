// both skins in one process: A.suit(pose), B.suit(pose)
const load=s=>{for(const f of ['render','model','shape','poses','others'])delete require.cache[require.resolve('./'+f+'.js')];process.env.SKIN=s;const R=require('./render.js');return{R,P:require('./poses.js'),O:require('./others.js')}};
const B=load('B'),A=load('A');module.exports={A,B,K:.9};// K: the size it stands at in the world (1 unit here -> .9 of 1/16 block)
