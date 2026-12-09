// Experimental closed-bar reversal hypothesis. No broker access or order execution.
// Five-minute historical bars must be independently sourced. No live performance claim.
// The fixed pivot and confirmation thresholds are research assumptions.
export function observeReversal594(frame){
 const reject=reason=>({mode:"REVERSAL_RESEARCH_ONLY",candidate:null,reason});
 if(!frame||frame.account!=="QT Demo"||frame.timeframe!==5||frame.payout!==92)return reject("DEMO_M5_92_REQUIRED");
 const {bars}=frame;
 if(!Array.isArray(bars)||bars.length<10||bars.length>100||bars.some((b,i)=>!b||b.closed!==true||!Number.isSafeInteger(b.t)||![b.o,b.h,b.l,b.c].every(Number.isFinite)||b.h<=b.l||b.h<Math.max(b.o,b.c)||b.l>Math.min(b.o,b.c)||(i>0&&b.t-bars[i-1].t!==300000)))return reject("HISTORY_UNCONFIRMED");
 const inspect=direction=>{
  const sign=direction==="BUY"?1:-1;
  const a=bars.slice(-16).map(b=>({o:sign*b.o,c:sign*b.c,h:sign===1?b.h:-b.l,l:sign===1?b.l:-b.h}));
  const n=a.length-1, ranges=a.slice(0,-1).map(b=>b.h-b.l).sort((a,b)=>a-b),typ=ranges[Math.floor(ranges.length/2)];
  const p=n-4, base=a[p], before=a.slice(Math.max(0,p-5),p), bounce=a[p+1], pull=a[p+2], prev=a[p+3], last=a[n];
  if(before.length<4||before.some(b=>b.l<=base.l)||before[0].c-base.l<2*typ||base.l>=bounce.l)return null;
  const top=bounce.h,span=top-base.l;
  if(span<typ||bounce.c<=bounce.o||pull.c>=pull.o||prev.c>=prev.o||Math.min(pull.l,prev.l,last.l)<=base.l)return null;
  const depth=(top-Math.min(pull.l,prev.l,last.l))/span;
  if(depth<.236||depth>.786||last.c<=last.o||last.c<=prev.h||last.c-last.o<.15*typ||last.c>top+.15*typ)return null;
  return {mode:"REVERSAL_RESEARCH_ONLY",candidate:direction,reason:null,depth,extreme:sign*base.l,observedAt:bars.at(-1).t+300000};
 };
 const a=inspect("BUY"),b=inspect("SELL");return a&&!b?a:b&&!a?b:reject("NO_UNAMBIGUOUS_REVERSAL");
}
export function testReversal594(){
 const raw=[[110,111,108,109],[109,110,106,107],[107,108,104,105],[105,106,102,103],[103,104,100.8,102],[102,103,99,100],[100,104,99.5,103.7],[103.7,103.8,101.5,102],[102,102.2,101,101.7],[101.7,103.6,101.5,103.3]];
 const bars=raw.map(([o,h,l,c],i)=>({o,h,l,c,t:1800000000000+i*300000,closed:true}));
 const f={account:"QT Demo",timeframe:5,payout:92,bars};
 const change=(i,x)=>bars.map((b,j)=>j===i?{...b,...x}:b);
 const mirror=bars.map(b=>({...b,o:210-b.o,h:210-b.l,l:210-b.h,c:210-b.c}));
 return [["BUY",f,"BUY"],["SELL",{...f,bars:mirror},"SELL"],["real",{...f,account:"QT Real"},null],["payout",{...f,payout:91},null],["M1",{...f,timeframe:1},null],["gap",{...f,bars:change(9,{t:bars[9].t+300000})},null],["open",{...f,bars:change(9,{closed:false})},null],["broken minimum",{...f,bars:change(8,{l:98})},null],["no resumption",{...f,bars:change(9,{c:101.6})},null],["late",{...f,bars:change(9,{c:105,h:105.2})},null]].map(([name,input,want])=>({name,pass:observeReversal594(input).candidate===want}));
}
