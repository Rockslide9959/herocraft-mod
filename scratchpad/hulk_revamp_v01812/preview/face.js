// his face, drawn pixel by pixel from the middle outwards (both halves the same). digits = skin shade, w white, i iris, k black
const SK=["66666655","66666655","66666655","56777665","45677765","34566654","12345543","11122223","11kkwwk3","11wiwk24","43222235","76456765","66457776","66666655"];
const JW=["6665555","6555555","0000255","3441025","5544255","7765554","5666543"];
exports.FACE=(k,{ax,sg,x,y,hu,hv,n,G,K,hx})=>{
 const col=Math.floor(Math.abs(x)*2+.01),row=Math.floor((hv-y)*2+.01),W={w:hx('#eef7dc'),i:hx('#1d7a1a'),k:K[0]};
 const pick=M=>{const c=(M[Math.min(M.length-1,row)]||'')[Math.min(7,col)]||'4';return W[c]||G[Math.max(0,Math.min(9,+c+(n>.86?1:n<.1?-1:0)))]};
 if(k=='skull'&&ax==2&&sg<0)return pick(SK);
 if(k=='jaw'&&ax==2&&sg<0)return pick(JW);
 if(k=='brow'){if(ax==2&&sg<0)return G[row==0?4:row==1?2:1];if(ax==1)return G[sg>0?6:0]}
 if(k=='nose'){if(ax==2&&sg<0)return G[row<1?5:row<4?(col==0?8:6):(col==0?4:1)];if(ax==1)return G[sg>0?6:0];if(ax==0)return G[row<3?4:3]}
 return null};
