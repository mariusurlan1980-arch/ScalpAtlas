import {readFileSync,writeFileSync} from "node:fs";
import {Script} from "node:vm";
// SA648: single impulse strategy; time is independently verified by Android.
function breakoutLocalEvidence(bars,w,h){
  if(!Array.isArray(bars)||bars.length<7||!(w>0&&h>0))return null;
  const recent=bars.slice(-7);
  if(!recent.every((c,i,a)=>c&&[c.open,c.close,c.high,c.low,c.x].every(Number.isFinite)&&
    c.high>=Math.max(c.open,c.close)&&c.low<=Math.min(c.open,c.close)&&c.high>c.low&&
    (i===0||c.x>a[i-1].x)))return null;
  const closed=recent.slice(0,-1),l=recent[6],p=closed[5];
  const body=l.close-l.open,d=Math.sign(body);
  const bodies=closed.map(c=>Math.abs(c.close-c.open)).sort((a,b)=>a-b);
  const reference=(bodies[2]+bodies[3])/2;
  const progress=d*(p.close-closed[0].close);
  const agreeing=closed.filter(c=>d*(c.close-c.open)>0).length;
  const ratio=Math.abs(body)/(l.high-l.low);
  const impulse=reference>0&&Math.abs(body)>=1.5*reference&&ratio>=.7;
  const trend=d!==0&&progress>=reference&&agreeing>=4;
  if(!d||!Number.isFinite(reference)||l.x>w||p.x<0)return null;
  // Retain the native frame/line coherence protocol using a stable open-anchored
  // body zone. This level is not a breakout requirement and uses no future data.
  const v=l.open+d*1.5*reference,t=reference*.25;
  if(!(t>0&&-(v+t)/h>=0&&-(v-t)/h<=1))return null;
  const side=trend&&impulse?(d===1?'BUY':'SELL'):'NONE';
  return {breakout601:true,singleLine616:true,simple632:true,impuls648:true,
    trend:d===1?'UP':'DOWN',side,late617:false,mode644:'ATLAS_IMPULS',
    level:{left:p.x/w,right:l.x/w,top:-(v+t)/h,bottom:-(v-t)/h}};
}
function tests648(){
  const mk=(last=[-62,-58,-57.5,-62.5])=>[
    [-70,-68,-67,-71],[-68,-66,-65,-69],[-66,-64,-63,-67],
    [-64,-66,-63,-67],[-66,-64,-63,-67],[-64,-62,-61,-65],last
  ].map(([open,close,high,low],i)=>({open,close,high,low,x:5+i*12}));
  const mirror=bars=>bars.map(c=>({...c,open:-100-c.open,close:-100-c.close,high:-100-c.low,low:-100-c.high}));
  let count=0;
  const check=(ok,msg)=>{if(!ok)throw Error('SA648 '+msg);count++;};
  for(const [sample,expected] of [[mk(),'BUY'],[mirror(mk()),'SELL']]){
    const q=breakoutLocalEvidence(sample,100,100);
    check(q?.side===expected&&q.impuls648,'trend impulse');
  }
  for(const sample of [mk([-62,-60,-59.5,-62.5]),mk([-62,-58,-54,-64]),mk([-62,-62,-61,-63]),mk([-62,-65,-61,-66])])
    for(const bars of [sample,mirror(sample)])check(!['BUY','SELL'].includes(breakoutLocalEvidence(bars,100,100)?.side),'reject weak/wick/doji/contrary');
  for(const sample of [mk().slice(1),mk().map((c,i)=>i===3?{...c,x:0}:c),mk().map((c,i)=>i===4?{...c,close:NaN}:c)])
    check(breakoutLocalEvidence(sample,100,100)===null,'reject invalid geometry/history');
  const first=breakoutLocalEvidence(mk(),100,100),second=breakoutLocalEvidence(mk([-62,-57,-56.5,-62.5]),100,100);
  check(JSON.stringify(first.level)===JSON.stringify(second.level),'stable open-anchored level');
  console.log('SA648 '+count+' symmetric detector checks passed');
}
tests648();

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
     'if(recent.length<7)return {status:"INSUFFICIENT_CANDLES",count:recent.length};');
once('if(bars.length<13)return {status:"INSUFFICIENT_CONTIGUOUS_CANDLES",count:bars.length};',
     'if(bars.length<13)return {status:"INSUFFICIENT_CONTIGUOUS_CANDLES",count:bars.length,scaritaV1:thinHistory?null:breakoutLocalEvidence(bars,w,h)};');
const anchor='const detectedStair582=thinHistory?null:detectStaircase574(bars,w,h);';
once(anchor,'return {status:"SIMPLE632",count:bars.length,scaritaV1:thinHistory?null:breakoutLocalEvidence(bars,w,h)};\n  '+anchor);
const smallGate='var smallVerified=smallColors&&smallColors.current===small.dir&&\n              smallColors.previous===small.previousCandleDirection&&\n              smallObservation.staircase&&smallObservation.staircase.strictCount582>=13;';
once(smallGate,'var simple=smallObservation.scaritaV1;\n            var smallVerified=!!simple&&simple.simple632===true&&smallObservation.count>=7&&\n              (simple.trend==="UP"?"BUY":"SELL")===small.dir&&\n              simple.mode644==="ATLAS_IMPULS";');
const rescue='return thin.status==="WATCH"?{...thin,';
once(rescue,'if(strict.scaritaV1?.level)return strict;\n  '+rescue+'scaritaV1:thin.scaritaV1?{...thin.scaritaV1,side:"NONE"}:null,');
const entry='  window.ScalpAtlasAnalyze=function';
once(entry,breakoutLocalEvidence.toString()+'\n'+observeOnly600.toString()+'\n  window.ScaritaObserve600=observeOnly600;\n'+entry);
const script=html.match(/<script>([\s\S]*?)<\/script>/);
if(!script)throw Error("Missing script");
new Script(script[1]);
writeFileSync(file,html);
