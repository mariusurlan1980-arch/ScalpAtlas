import {detectChannel, settleSimulation} from './channel.mjs';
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
function runTests(){
 const checks=[];
 const check=(name,ok)=>{checks.push({name,ok:!!ok});if(!ok)throw Error(name)};
 for(const variant of ["A","B"]) for(const down of [false,true]){
  const f=syntheticFixture(variant,down),s=detectChannel(f.candles,f.live);
  check(`${variant} ${down?"SELL":"BUY"}`,s?.variant===variant&&s?.direction===(down?"SELL":"BUY"));
  const sign=down?-1:1;
  check("WIN "+variant+sign,settleSimulation(s,1000,{time:301000,price:s.entryPrice+sign})?.outcome==="WIN");
  check("LOSS "+variant+sign,settleSimulation(s,1000,{time:301000,price:s.entryPrice-sign})?.pnl===-1);
  check("DRAW "+variant+sign,settleSimulation(s,1000,{time:301000,price:s.entryPrice})?.pnl===0);
  check("wrong time "+variant+sign,settleSimulation(s,1000,{time:300999,price:s.entryPrice})===null);
 }
 const f=syntheticFixture();
 check("too short",detectChannel(f.candles.slice(0,8),f.live)===null);
 check("opposite live",detectChannel(f.candles,{...f.live,open:f.live.close,close:f.live.open})===null);
 check("flat",detectChannel(f.candles.map(()=>({open:10,high:11,low:9,close:10})),f.live)===null);
 check("broken candle",detectChannel(f.candles,{...f.live,low:1000})===null);
 return checks;
}
const results=runTests(); console.log(JSON.stringify(results,null,2)); console.log('PASS '+results.length+' deterministic synthetic checks');
