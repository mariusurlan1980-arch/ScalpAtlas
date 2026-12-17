import {readFileSync,writeFileSync} from "node:fs";
import {Script} from "node:vm";
// SA637: three to six context candles plus four local candles; internal level only.
function breakoutLocalEvidence(bars,w,h){
  if(!Array.isArray(bars)||bars.length<7||!(w>0&&h>0))return null;
  const recent=bars.slice(-Math.min(10,bars.length));
  if(!recent.every((c,i,all)=>c&&[c.open,c.close,c.high,c.low,c.x].every(Number.isFinite)&&
    c.high>=Math.max(c.open,c.close)&&c.low<=Math.min(c.open,c.close)&&
    c.high>c.low&&(i===0||c.x>all[i-1].x)))return null;
  const history=recent.slice(0,-4), short=history.slice(-3);
  const [a,b,p,l]=recent.slice(-4);
  const d=Math.sign(b.close-b.open);
  if(!d||d*(a.close-a.open)<=0||d*(b.close-a.close)<=0||d*(p.close-p.open)>=0)return null;
  const median=values=>{const s=values.slice().sort((x,y)=>x-y);return (s[Math.floor((s.length-1)/2)]+s[Math.floor(s.length/2)])/2;};
  const reference=median(history.map(c=>c.high-c.low));
  if(!(reference>0))return null;
  // SA637: require recent directional context, not six consecutive historical bars.
  const shortShift=d*(short[2].close-short[0].close);
  if(shortShift<reference*.3)return null;
  if(history.length>=6){
    const broad=d*(median(history.slice(-3).map(c=>c.close))-median(history.slice(0,3).map(c=>c.close)));
    if(broad< -reference*.35)return null;
  }
  const advance=d*(b.close-a.open);
  const depth=d*(b.close-(d===1?p.low:p.high));
  if(!(advance>0&&depth>0&&depth<=advance*.6))return null;
  const typical=median([a,b,p].map(c=>c.high-c.low)),t=typical*.35,v=(p.open+p.close)/2;
  if(!(t>0&&l.x<=w&&p.x>=0&&-(v+t)/h>=0&&-(v-t)/h<=1))return null;
  const size=d*(l.close-l.open),distance=d*(l.close-v);
  const extreme=d===1?Math.max(...history.map(c=>c.high)):Math.min(...history.map(c=>c.low));
  // SA637: modestly wider early-entry window; still reject overstretched moves.
  const late617=distance>t||size>typical||size>reference*1.1||
    advance>reference*3||Math.abs(a.close-a.open)>reference*1.65||
    Math.abs(b.close-b.open)>reference*1.65||d*(l.close-extreme)>reference*2;
  const crossed=d*(l.open-v)<=0&&distance>0;
  const side=crossed&&!late617&&size>0?(d===1?"BUY":"SELL"):"NONE";
  return {breakout601:true,singleLine616:true,simple632:true,trend:d===1?"UP":"DOWN",side,late617,
    level:{left:p.x/w,right:l.x/w,top:-(v+t)/h,bottom:-(v-t)/h}};
}
function tests637(){
  const mk=rows=>rows.map(([open,close,high,low],i)=>({open,close,high,low,x:5+i*10}));
  const mirror=bars=>bars.map(c=>({...c,open:-100-c.open,close:-100-c.close,high:-100-c.low,low:-100-c.high}));
  const up=mk([[-71,-69,-68,-73],[-69,-67,-66,-71],[-67,-65,-64,-69],[-65,-63,-62,-67],[-63,-61,-60,-65],[-61,-60,-59,-64],[-60,-56,-55,-61],[-56,-52,-51,-57],[-52,-54,-51,-55],[-54,-52.7,-52,-55]]);
  const contrary=up.map((c,i)=>i<6?{...c,open:-100-c.open,close:-100-c.close,high:-100-c.low,low:-100-c.high}:c);
  const broadContrary=up.map((c,i)=>i<3?{...c,open:c.open+25,close:c.close+25,high:c.high+25,low:c.low+25}:c);
  const flat=up.map((c,i)=>i<6?{...c,open:-65,close:-64,high:-62,low:-67}:c);
  const late=up.map((c,i)=>i===9?{...c,close:-47,high:-46}:c);
  const slightlyLater=up.map((c,i)=>i===9?{...c,close:-51.5,high:-51}:c);
  const extended=up.map((c,i)=>i===6?{...c,open:-65,low:-66}:c);
  const deep=up.map((c,i)=>i===8?{...c,low:-59}:c);
  const wrong=up.map((c,i)=>i===6?{...c,open:-55}:c);
  let count=0;
  function check(condition,label){count++;if(!condition)throw Error("SA637 "+label);}
  for(const [bars,side] of [[up,"BUY"],[mirror(up),"SELL"]]){
    const e=breakoutLocalEvidence(bars,100,100);
    check(e?.side===side,"valid resumption rejected");
    check(breakoutLocalEvidence(bars.slice(-7),100,100)?.side===side,"seven candle setup rejected");
    const wait=bars.map((c,i)=>i===9?{...c,close:c.open}:c);
    const q=breakoutLocalEvidence(wait,100,100);
    check(q?.side==="NONE"&&JSON.stringify(q.level)===JSON.stringify(e.level),"wait moved level");
  }
  check(breakoutLocalEvidence(slightlyLater,100,100)?.side==="BUY","modest entry rejected");
  check(breakoutLocalEvidence(mirror(slightlyLater),100,100)?.side==="SELL","mirrored modest entry rejected");
  for(const v of [contrary,broadContrary,flat,late,extended,deep,wrong,up.slice(-6)])for(const bars of [v,mirror(v)])
    check(!["BUY","SELL"].includes(breakoutLocalEvidence(bars,100,100)?.side),"invalid entry accepted");
  check(breakoutLocalEvidence(extended,100,100)?.late617===true,"extension not tagged");
  return "SA637 "+count+" symmetric trend, entry and rejection checks passed";
}
console.log(tests637());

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
once(smallGate,'var simple=smallObservation.scaritaV1;\n            var smallVerified=!!simple&&simple.simple632===true&&smallObservation.count>=4&&\n              (simple.trend==="UP"?"BUY":"SELL")===small.dir&&\n              small.previousCandleDirection!==small.dir;');
const rescue='return thin.status==="WATCH"?{...thin,';
once(rescue,'if(strict.scaritaV1?.level)return strict;\n  '+rescue+'scaritaV1:thin.scaritaV1?{...thin.scaritaV1,side:"NONE"}:null,');
const entry='  window.ScalpAtlasAnalyze=function';
once(entry,breakoutLocalEvidence.toString()+'\n'+observeOnly600.toString()+'\n  window.ScaritaObserve600=observeOnly600;\n'+entry);
const script=html.match(/<script>([\s\S]*?)<\/script>/);
if(!script)throw Error("Missing script");
new Script(script[1]);
writeFileSync(file,html);
