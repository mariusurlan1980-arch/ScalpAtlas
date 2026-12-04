import {detectChannel} from './channel.mjs';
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


function testWatch(){
 const checks=[],check=(name,v)=>{if(!v)throw Error(name);checks.push(name)};
 for(const down of [false,true]){
   const f=syntheticFixture("A",down);
   const live={...f.live,open:f.live.close,close:f.live.open};
   check("no entry on opposite body "+down,detectChannel(f.candles,live)===null);
   const s=detectChannel(f.candles,live,true);
   check("WATCH direction "+down,s?.variant==="WATCH"&&s.direction===(down?"SELL":"BUY"));
   const broken={open:1,close:2,high:3,low:0};
   check("broken channel not watched "+down,detectChannel(f.candles,broken,true)===null);
 }
 const f=syntheticFixture();
 check("flat not watched",detectChannel(f.candles.map(()=>({open:10,high:11,low:9,close:10})),f.live,true)===null);
 return checks;
}
console.log(testWatch());
