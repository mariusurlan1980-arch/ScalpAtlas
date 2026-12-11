import {readFileSync,writeFileSync} from "node:fs";
import {Script} from "node:vm";

// Read-only evidence based on the same contiguous optical candles.
function scaritaEvidence600(bars,stair){
  if(!stair || !["BUY","SELL"].includes(stair.direction) || bars.length<13)return null;
  const ref=bars.slice(-13,-3).map(c=>Math.abs(c.close-c.open)).sort((a,b)=>a-b);
  const bodies=bars.slice(-3).map(c=>c.close-c.open);
  if(ref.length!==10||![...ref,...bodies].every(Number.isFinite))return null;
  const typicalBody=(ref[4]+ref[5])/2;
  if(!(typicalBody>0))return null;
  return {trend:stair.direction,bodies,typicalBody};
}
function observeOnly600(url,frameId){
  const image=new Image();
  image.onerror=()=>send({type:"OBS600",frameId,evidence:null});
  image.onload=()=>{
    try{
      canvas.width=image.width;canvas.height=image.height;ctx.drawImage(image,0,0);
      const w=canvas.width,h=canvas.height,p=ctx.getImageData(0,0,w,h).data;
      const normal=findCandle(p,w,h),small=findCandle(p,w,h,true);
      let c=normal,bounds=null;
      if(small&&small.bodyHeight>=3&&small.bodyHeight<=4&&small.opticalQuality>=80&&
        (!normal||small.x>normal.x+2||(Math.abs(small.x-normal.x)<=2&&small.dir===normal.dir))){
        c=small;bounds={left:small.left583,right:small.right583};
      }
      const result=c?readOpticalChannel(p,w,h,c.x,bounds):null;
      send({type:"OBS600",frameId,evidence:result?.scaritaV1||null});
    }catch(_){send({type:"OBS600",frameId,evidence:null});}
  };
  image.src=url;
}
const file=process.argv[2];
if(!file)throw Error("Specify assembled HTML");
let html=readFileSync(file,"utf8");
const once=(a,b)=>{if(html.split(a).length!==2)throw Error("Unexpected anchor: "+a);html=html.replace(a,()=>b);};
const anchor='const stairField574={...(stair574?{staircase:stair574}:{}),...(colors578?{twoCandle578:colors578}:{})};';
once(anchor,anchor+'\n  if(!thinHistory){stairField574.scaritaV1=scaritaEvidence600(bars,stair574); }');
const rescue='return thin.status==="WATCH"?{...thin,';
once(rescue,rescue+'...(strict.scaritaV1?{scaritaV1:strict.scaritaV1}:{}),');
const entry='  window.ScalpAtlasAnalyze=function';
once(entry,scaritaEvidence600.toString()+'\n'+observeOnly600.toString()+'\n  window.ScaritaObserve600=observeOnly600;\n'+entry);
const script=html.match(/<script>([\s\S]*?)<\/script>/);
if(!script)throw Error("Missing script");
new Script(script[1]);
writeFileSync(file,html);
