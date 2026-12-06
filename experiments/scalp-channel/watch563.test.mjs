import {readFileSync} from 'node:fs';
import assert from 'node:assert/strict';
import {detectChannel} from './channel.mjs';
// Approximate chart-pixel geometry from the EUR/GBP screenshot; not broker price data.
const rows=[[113,-1,216,287,216,303],[122.5,-1,286,301,272,353],[132.5,1,276,302,273,309],[142.5,1,248,276,247,287],[152.5,1,217,250,211,256],[162.5,-1,218,267,186,276],[172.5,-1,261,274,257,286],[182.5,-1,272,279,240,281],[192.5,-1,280,339,279,367],[202.5,1,237,340,236,342],[212.5,1,223,239,221,255],[222.5,-1,223,260,222,270],[232.5,-1,259,318,256,319],[242.5,-1,317,360,314,363],[252.5,1,333,358,328,360],[262.5,-1,331,370,326,373],[272.5,1,360,369,355,377],[282.5,1,345,362,340,362],[292.5,-1,346,367,342,368],[302.5,-1,366,441,357,446],[312.5,1,355,441,352,444],[322.5,-1,357,375,352,402],[332.5,-1,374,394,351,409],[342.5,-1,394,498,393,502],[352.5,1,441,497,439,504]];
const bars=rows.map(([x,d,t,b,h,l])=>({open:d===1?-b:-t,close:d===1?-t:-b,high:-h,low:-l}));
const past=bars.slice(0,-1),live=bars.at(-1);
for(const inverted of [false,true]){
 const flip=c=>inverted?{open:-600-c.open,close:-600-c.close,high:-600-c.low,low:-600-c.high}:c;
 const h=past.map(flip),l=flip(live);
 assert.equal(detectChannel(h,l,true,12),null);
 assert.equal(detectChannel(h,l,true,12,true)?.variant,"WATCH");
 assert.equal(detectChannel(h,l,true,12,true)?.direction,inverted?"BUY":"SELL");
 assert.equal(detectChannel(h,l,false,12,true),detectChannel(h,l,false,12));
}
const flat=Array.from({length:24},()=>({open:100,close:101,high:102,low:99}));
assert.equal(detectChannel(flat,flat[0],true,12,true),null);
const straight=flat.map((c,i)=>Object.fromEntries(Object.entries(c).map(([k,v])=>[k,v+i*3])));
assert.equal(detectChannel(straight,straight.at(-1),true,12,true),null);

const optical=readFileSync('experiments/scalp-channel/optical.mjs','utf8');
const fallback=optical.split('if(!structure){')[1].split('const signal=entry||structure;')[0];
assert.ok(fallback.includes('detectChannel(past,live,true,12,true)'));
assert.ok(!fallback.includes('entry='));
const k=readFileSync('.github/native-overlay/ScalpOverlayService.kt','utf8');
assert.ok(k.includes('variant557 in listOf("A","B")'));
assert.ok(k.includes('payout429 != 92'));
console.log('PASS 10 geometry checks and 4 static safety checks');
