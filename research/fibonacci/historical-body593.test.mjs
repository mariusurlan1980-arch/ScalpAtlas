import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {integrateHistorical593} from "./historical-body593.mjs";
const src=readFileSync(new URL("../../scalp-atlas-new/shockNativeEngine.ts",import.meta.url),"utf8");
const engine=new Function(src.replace("export const SHOCK_NATIVE_HTML","const SHOCK_NATIVE_HTML")+"\nreturn SHOCK_NATIVE_HTML;")();
function makeReader(html){
 const script=html.slice(html.indexOf("<script>")+8,html.indexOf("</script>")).replace("send({type:'READY'});","window.read593=readOpticalChannelPass568; send({type:'READY'});");
 const win={};new Function("document","window","AndroidBridge",script)({getElementById(){return {getContext(){return {}}}}},win,{postMessage(){}});return win.read593;
}
function raster593({tall=240,gap=false,activeTall=false,oversize=false}={}){
 const w=720,h=900,p=new Uint8ClampedArray(w*h*4);
 for(let i=0;i<p.length;i+=4){p[i]=24;p[i+1]=30;p[i+2]=44;p[i+3]=255;}
 const rect=(l,t,r,b,c)=>{for(let y=t;y<=b;y++)for(let x=l;x<=r;x++){const i=(y*w+x)*4;p[i]=c[0];p[i+1]=c[1];p[i+2]=c[2];}};
 for(let i=0;i<16;i++){
   if(gap&&i===12)continue;
   const x=45+i*13,top=350+(i%4)*12,len=i===(activeTall?15:13)?(oversize?285:tall):24,col=i%2?[40,190,75]:[210,65,35];
   rect(x-4,top,x+4,top+len-1,col);
 }
 return [p,w,h,45+15*13,false,null];
}
const a=makeReader(engine),b=makeReader(integrateHistorical593(engine));
for(const [name,opt] of [["tall",{}],["normal",{tall:24}],["gap",{gap:true}],["active",{activeTall:true}],["oversized",{oversize:true}]]){
 const x=raster593(opt),old=a(...x),next=b(...x);
 if(name==="tall"){assert.equal(old.count,2);assert.ok(next.count>=13);}
 else assert.deepEqual(next,old,name);
}
console.log("SA593: five historical body raster tests");
