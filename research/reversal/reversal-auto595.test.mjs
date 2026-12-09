import assert from "node:assert/strict";
import {observeReversalOptical594 as obs} from "./reversal-optical594.mjs";
import {reversalEntry595} from "./reversal-auto595.mjs";
const raw=[[114,115,112,113],[113,114,110,111],[110,111,108,109],[109,110,106,107],[107,108,104,105],[105,106,102,103],[103,104,100.8,102],[102,103,99,100],[100,104,99.5,103.7],[103.7,103.8,101.5,102],[102,102.2,101,101.7],[101.7,103.6,101.5,103.3],[103.3,103.9,103,103.7]];
const bars=raw.map(([open,high,low,close],i)=>({x:i*12,width:7,open:open*20,high:high*20,low:low*20,close:close*20}));
const mirror=bars.map(b=>({...b,open:4400-b.open,high:4400-b.low,low:4400-b.high,close:4400-b.close}));
const mod=(i,p)=>bars.map((b,j)=>j===i?{...b,...p}:b);
for(const [name,b,want] of [["BUY",bars,"BUY"],["SELL",mirror,"SELL"],["contrary",mod(12,{close:2065}),null],["late",mod(12,{high:2120,close:2115}),null],["gap",bars.map((b,i)=>i>=6?{...b,x:b.x+12}:b),null],["small body",mod(12,{close:2068}),null],["broken minimum",mod(12,{low:1970}),null],["missing width",mod(12,{width:1}),null]])assert.equal(reversalEntry595(b,obs(b)).direction,want,name);
console.log("SA595: 8 reversal live evidence checks");
