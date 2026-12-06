import {readFileSync} from 'node:fs';
import assert from 'node:assert/strict';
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


for(const down of [false,true]){
 const x=syntheticFixture("A"),past=x.candles.map(c=>({...c}));
 const base=100+17*.2+.05;
 past[17]={open:base+1.05,close:base+.33*1.75+.03,high:base+1.1,low:base+.33*1.75};
 const b=100+18*.2+.05;
 const live={open:past[17].close,close:b+.38*1.75,high:b+.70,low:past[17].close-.02};
 const flip=c=>down?{open:300-c.open,close:300-c.close,high:300-c.low,low:300-c.high}:c;
 const h=past.map(flip),l=flip(live);
 assert.equal(detectChannel(h,l,false,12),null);
 assert.equal(detectChannel(h,l,false,12,false,true)?.variant,"A");
 assert.equal(detectChannel(h,l,true,12,false,true)?.variant,"WATCH");
 assert.equal(detectChannel(h,l,false,12,false,true)?.direction,down?"SELL":"BUY");
 const late={...live,open:b-.35,low:b-.40};
 assert.notEqual(detectChannel(h,flip(late),false,12,false,true)?.variant,"A");
 const middle=syntheticFixture("B",down);
 assert.notEqual(detectChannel(middle.candles,middle.live,false,12,false,true)?.variant,"A");
 const flat=Array.from({length:18},()=>({open:100,close:101,high:102,low:99}));
 assert.equal(detectChannel(flat,flat[0],true,12,false,true),null);
}
const k=readFileSync('.github/native-overlay/ScalpOverlayService.kt','utf8');
assert.ok(k.includes('variant557 in listOf("A","B")'));
assert.ok(k.includes('payout429 != 92'));
assert.ok(k.includes('tradePositionGate.state() == TradePositionGate.State.READY'));
console.log('PASS 14 synthetic checks and 3 execution guard source checks');