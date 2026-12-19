import {readFileSync,writeFileSync} from "node:fs";
import {Script} from "node:vm";
// SA645: SA644 local breakout plus cumulative directional displacement guard.
function breakoutLocalEvidence(bars,w,h){
  if(!Array.isArray(bars)||bars.length<4||!(w>0&&h>0))return null;
  const recent=bars.slice(-7);
  if(!recent.every((c,i,all)=>c&&[c.open,c.close,c.high,c.low,c.x].every(Number.isFinite)&&
    c.high>=Math.max(c.open,c.close)&&c.low<=Math.min(c.open,c.close)&&
    c.high>c.low&&(i===0||c.x>all[i-1].x)))return null;
  const [a,b,p,l]=recent.slice(-4);
  const d=Math.sign(p.close-p.open);
  if(!d||d*(p.close-a.close)<=0)return null;
  const ranges=[a,b,p].map(c=>c.high-c.low).sort((x,y)=>x-y);
  const t=ranges[1]*.25;
  const v=d===1?Math.max(a.high,b.high,p.high):Math.min(a.low,b.low,p.low);
  if(!(t>0&&l.x<=w&&p.x>=0&&-(v+t)/h>=0&&-(v-t)/h<=1))return null;
  const size=d*(l.close-l.open),distance=d*(l.close-v);
  // SA645: cumulative directional displacement, not individual candle shape.
  const closed=recent.slice(0,-1);
  const volatility=closed.map(c=>c.high-c.low).sort((x,y)=>x-y);
  const typical=(volatility[Math.floor((volatility.length-1)/2)]+volatility[Math.floor(volatility.length/2)])/2;
  const origin=Math.min(d*closed[0].open,...closed.map(c=>d*c.close));
  const displacement=d*l.close-origin;
  const extended645=displacement>3*typical;
  const late617=distance>t||extended645;
  const crossed=d*(l.open-v)<=0&&distance>0;
  const side=crossed&&!late617&&size>0?(d===1?"BUY":"SELL"):"NONE";
  const mode644="TWO_COLOR";
  return {breakout601:true,singleLine616:true,simple632:true,trend:d===1?"UP":"DOWN",side,late617,mode644,extended645,
    level:{left:p.x/w,right:l.x/w,top:-(v+t)/h,bottom:-(v-t)/h}};
}
function tests644(){
  const mk=rows=>rows.map(([open,close,high,low],i)=>({open,close,high,low,x:10+i*20}));
  const mirror=bars=>bars.map(c=>({...c,open:-100-c.open,close:-100-c.close,high:-100-c.low,low:-100-c.high}));
  const valid=mk([[-65,-60,-59,-66],[-60,-61,-59.5,-62],[-61,-57,-56,-62],[-57,-55.5,-55.2,-57.5]]);
  const alter=(i,patch)=>valid.map((c,j)=>i===j?{...c,...patch}:c);
  const direct=alter(2,{low:-61,high:-57}).map((c,i)=>i===3?{...c,close:-56.5,high:-56.2}:c);
  const large=alter(2,{open:-64,low:-65});
  const small=alter(2,{open:-57.2});
  const opposite=alter(2,{open:-56.5});
  const wrong=alter(3,{open:-55,high:-54.8});
  const wait=alter(3,{close:-57});
  const noBreak=alter(3,{close:-56.2});
  const late=alter(3,{close:-50,high:-49});
  const gap=alter(3,{open:-55.8});
  const trendAgainst=alter(0,{open:-54,close:-55,high:-53,low:-56});
  const doji=alter(2,{open:-57});
  let count=0;
  const check=(v,msg)=>{if(!v)throw Error("SA644 "+msg);count++;};
  for(const [sample,label] of [[valid,"mixed history"],[direct,"no wick"],[large,"large body"],[small,"small body"]])
    for(const [bars,side] of [[sample,"BUY"],[mirror(sample),"SELL"]]){
      const q=breakoutLocalEvidence(bars,100,100);
      check(q?.side===side&&q.mode644==="TWO_COLOR","accepted "+label+" "+JSON.stringify(q));
    }
  for(const [sample,label] of [[opposite,"opposite"],[wrong,"wrong color"],[wait,"wait"],[noBreak,"no breakout"],[late,"late"],[gap,"gap"],[trendAgainst,"opposing direction"],[doji,"doji"],[valid.slice(1),"history"]])
    for(const bars of [sample,mirror(sample)])check(!["BUY","SELL"].includes(breakoutLocalEvidence(bars,100,100)?.side),"rejected "+label);
  for(const [sample,waiting] of [[valid,wait],[mirror(valid),mirror(wait)]]){
    const q=breakoutLocalEvidence(sample,100,100),z=breakoutLocalEvidence(waiting,100,100);
    check(z?.side==="NONE"&&JSON.stringify(q.level)===JSON.stringify(z.level),"stable level");
  }
  return "SA644 "+count+" symmetric checks passed";
}
console.log(tests644());
function tests645(){
  const mk=rows=>rows.map(([open,close,high,low],i)=>({open,close,high,low,x:5+i*12}));
  const mirror=bars=>bars.map(c=>({...c,open:-100-c.open,close:-100-c.close,high:-100-c.low,low:-100-c.high}));
  const tail=[[-65,-60,-59,-66],[-60,-61,-59.5,-62],[-61,-57,-56,-62],[-57,-55.5,-55.2,-57.5]];
  const normal=mk([[-65,-64,-62,-67],[-64,-65,-63,-68],[-65,-65,-63,-68],...tail]);
  const extended=mk([[-81,-75,-74,-82],[-75,-70,-69,-76],[-70,-65,-64,-71],...tail]);
  const late=normal.map((c,i)=>i===6?{...c,close:-50,high:-49}:c);
  let count=0;
  const check=(v,msg)=>{if(!v)throw Error("SA645 "+msg);count++;};
  for(const [sample,side] of [[normal,"BUY"],[mirror(normal),"SELL"]]){
    const q=breakoutLocalEvidence(sample,100,100);
    check(q?.side===side&&!q.extended645,"moderate displacement accepted");
  }
  for(const sample of [extended,mirror(extended)]){
    const q=breakoutLocalEvidence(sample,100,100);
    check(q?.side==="NONE"&&q.extended645&&q.late617,"extended movement blocked");
    const q4=breakoutLocalEvidence(sample.slice(-4),100,100);
    check(q4?.side!=="NONE"&&!q4.extended645,"same local breakout without extended history");
    check(JSON.stringify(q.level)===JSON.stringify(q4.level),"unchanged breakout level");
  }
  for(const sample of [late,mirror(late)])check(breakoutLocalEvidence(sample,100,100)?.side==="NONE","late blocked");
  return "SA645 "+count+" symmetric checks passed";
}
console.log(tests645());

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
// SIMPLE uses a local four-candle continuation pattern. The older
// channel/staircase observers still require thirteen; only the local
// breakout evidence is returned from the shorter strict suffix.
once('if(recent.length<13)return {status:"INSUFFICIENT_CANDLES",count:recent.length};',
     'if(recent.length<4)return {status:"INSUFFICIENT_CANDLES",count:recent.length};');
once('if(bars.length<13)return {status:"INSUFFICIENT_CONTIGUOUS_CANDLES",count:bars.length};',
     'if(bars.length<13)return {status:"INSUFFICIENT_CONTIGUOUS_CANDLES",count:bars.length,scaritaV1:thinHistory?null:breakoutLocalEvidence(bars,w,h)};');
const anchor='const detectedStair582=thinHistory?null:detectStaircase574(bars,w,h);';
once(anchor,'return {status:"SIMPLE632",count:bars.length,scaritaV1:thinHistory?null:breakoutLocalEvidence(bars,w,h)};\n  '+anchor);
const smallGate='var smallVerified=smallColors&&smallColors.current===small.dir&&\n              smallColors.previous===small.previousCandleDirection&&\n              smallObservation.staircase&&smallObservation.staircase.strictCount582>=13;';
once(smallGate,'var simple=smallObservation.scaritaV1;\n            var smallVerified=!!simple&&simple.simple632===true&&smallObservation.count>=4&&\n              (simple.trend==="UP"?"BUY":"SELL")===small.dir&&\n              simple.mode644==="TWO_COLOR"&&small.previousCandleDirection===small.dir;');
const rescue='return thin.status==="WATCH"?{...thin,';
once(rescue,'if(strict.scaritaV1?.level)return strict;\n  '+rescue+'scaritaV1:thin.scaritaV1?{...thin.scaritaV1,side:"NONE"}:null,');
const entry='  window.ScalpAtlasAnalyze=function';
once(entry,breakoutLocalEvidence.toString()+'\n'+observeOnly600.toString()+'\n  window.ScaritaObserve600=observeOnly600;\n'+entry);
const script=html.match(/<script>([\s\S]*?)<\/script>/);
if(!script)throw Error("Missing script");
new Script(script[1]);
writeFileSync(file,html);
