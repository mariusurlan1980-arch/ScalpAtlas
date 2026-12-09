import {readFileSync,writeFileSync} from "node:fs";
import {fileURLToPath} from "node:url";
import {Script} from "node:vm";
// Experimental DEMO entry evidence. The native executor retains every account/order guard.
export function reversalEntry595(bars,obs){
 const fail=reason=>({mode:"REVERSAL_ENTRY_EVIDENCE",direction:null,reason});
 if(!obs||obs.mode!=="REVERSAL_OPTICAL_OBS_ONLY"||obs.quoteVerified!==false||obs.reason!==null||!["BUY","SELL"].includes(obs.candidate)||!Array.isArray(bars)||bars.length<13)return fail("NO_REVERSAL");
 const sign=obs.candidate==="BUY"?1:-1;
 const a=bars.slice(-17).map(b=>({x:b.x,width:b.width,o:sign*b.open,c:sign*b.close,h:sign===1?b.high:-b.low,l:sign===1?b.low:-b.high}));
 if(a.some(b=>![b.x,b.o,b.c,b.h,b.l].every(Number.isFinite)))return fail("INVALID_BAR");
 const live=a.at(-1),last=a.at(-2),base=a.at(-6),bounce=a.at(-5),closed=a.slice(0,-1);
 const ranges=closed.slice(0,-1).map(b=>b.h-b.l).sort((a,b)=>a-b),typ=ranges[Math.floor(ranges.length/2)];
 if(!(typ>0)||base.x!==obs.extremeX||!(last.width>=3&&live.width>=3)||last.c-last.o<5||live.c-live.o<5)return fail("LIVE_BODY_UNCONFIRMED");
 if(live.l<=base.l||live.l<last.l||live.c<last.c||live.h>bounce.h+.15*typ||live.c-live.o>typ)return fail("LIVE_TOO_LATE_OR_CONTRA");
 return {mode:"REVERSAL_ENTRY_EVIDENCE",direction:obs.candidate,reason:null,previous:obs.candidate,current:obs.candidate,strictCount:bars.length,extremeX:obs.extremeX};
}
export function integrateAutoReversal595(html){
 const once=(s,a,b)=>{if(s.split(a).length!==2)throw Error("unexpected anchor "+a);return s.replace(a,()=>b);};
 if(!html.includes("REVERSAL_OPTICAL_594")||html.includes("REVERSAL_AUTO_595"))throw Error("SA594 required");
 const a="function readOpticalChannelPass568(p,w,h,anchorX,thinHistory,smallBounds583=null){";
 let out=once(html,a,"// REVERSAL_AUTO_595\n"+reversalEntry595.toString()+"\n"+a);
 const b='    try { stairField574.fibOptical=observeFibOptical(bars,stair574); }';
 return once(out,b,'    try { stairField574.reversalEntry595=reversalEntry595(bars,stairField574.reversalOptical594); } catch(_) {}\n'+b);
}
if(process.argv[1]===fileURLToPath(import.meta.url)){
 const [input,output]=process.argv.slice(2);
 if(!input||!output||input===output)throw Error("Distinct input and output required");
 const result=integrateAutoReversal595(readFileSync(input,"utf8"));
 const scripts=[...result.matchAll(/<script>([\s\S]*?)<\/script>/g)];
 if(scripts.length!==1)throw Error("Expected one classic analyzer script");
 new Script(scripts[0][1]);writeFileSync(output,result);
}
