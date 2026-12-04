import {replayChannel} from './replay.mjs';
function syntheticFixture(variant="A",down=false){
 const make=(i,o,c,h,l)=>({open:100+i*.2+o,close:100+i*.2+c,high:100+i*.2+h,low:100+i*.2+l});
 const pat=[[.65,1.15,1.3,.5],[1.15,1.7,1.9,1],[1.7,.95,1.8,.85],[.95,.25,1.05,.05]];
 const candles=Array.from({length:18},(_,i)=>make(i,...pat[i%4]));
 candles[16]=make(16,1.5,.9,1.65,.8);
 candles[17]=make(17,.9,.25,1.05,.05);
 const live=variant==="A"?make(18,.22,.59,.65,.1):make(18,.23,1.05,1.15,.1);
 const flip=c=>({open:300-c.open,close:300-c.close,high:300-c.low,low:300-c.high});
 return down?{candles:candles.map(flip),live:flip(live)}:{candles,live};
}
function testReplay(){
 const step=300000,base=18*step;
 const checks=[];
 const check=(name,ok)=>{if(!ok)throw Error(name);checks.push(name)};
 const frame=(variant,down,offset,at=0,pair="EUR/JPY OTC")=>{
   const f=syntheticFixture(variant,down), start=base+offset;
   return {account:"QT Demo",timeframe:"M5",pair,payout:92,time:start+at,price:f.live.close,
    candles:f.candles.map((c,i)=>({...c,start:start-(f.candles.length-i)*step})),live:{...f.live,start}};
 };
 const entry=(variant="A",down=false,offset=0)=>[frame(variant,down,offset,1000),frame(variant,down,offset,2500)];
 const quote=(e,delta,pair=e.pair,time=e.time+step)=>({account:"QT Demo",timeframe:"M5",pair,time,price:e.price+delta});
 for(const v of ["A","B"])for(const d of [false,true]){
   const es=entry(v,d),e=es[1], sign=d?-1:1;
   for(const [delta,outcome] of [[sign,"WIN"],[-sign,"LOSS"],[0,"DRAW"]]){
     const r=replayChannel([...es,quote(e,delta)]);
     check(v+" "+(d?"SELL":"BUY")+" "+outcome,r.records.length===1&&r.records[0].outcome===outcome&&r.records[0].variant===v);
   }
 }
 const es=entry(),e=es[1];
 check("single frame rejected",replayChannel([e]).records.length===0);
 check("insufficient confirmation interval",replayChannel([es[0],{...e,time:es[0].time+1000}]).records.length===0);
 check("real account rejected",replayChannel(es.map(f=>({...f,account:"QT Real"}))).records.length===0);
 check("wrong payout rejected",replayChannel(es.map(f=>({...f,payout:87}))).records.length===0);
 check("wrong timeframe rejected",replayChannel(es.map(f=>({...f,timeframe:"M1"}))).records.length===0);
 check("gap in candles rejected",replayChannel(es.map(f=>({...f,candles:f.candles.slice(0,-1)}))).records.length===0);
 check("late quote not counted",replayChannel([...es,quote(e,1,e.pair,e.time+step+1)]).records[0].outcome==="MISSING");
 check("different pair at expiry not counted",replayChannel([...es,quote(e,1,"GBP/USD")]).records[0].outcome==="MISSING");
 check("different pair during trade interrupted",replayChannel([...es,quote(e,1,"GBP/USD",e.time+1000)]).records[0].outcome==="INTERRUPTED");
 check("pending not counted",replayChannel(es).stats[0].resolved===0&&replayChannel(es).records[0].outcome==="PENDING");
 check("single active position",replayChannel([...es,frame("A",false,0,5000),quote(e,1)]).records.length===1);
 check("variant target respected",replayChannel([...es,quote(e,1),...entry("A",false,step*2)],1).records.length===1);
 let rejected=false;try{replayChannel([e,es[0]])}catch(_){rejected=true}
 check("out-of-order rejected",rejected);
 return checks;
}
console.log(testReplay());
