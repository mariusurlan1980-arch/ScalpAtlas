// Experimental Fibonacci + staircase observer. No broker access, dispatch, or auto-entry.
// Explicit anchors and verified closed M5 bar records required. No fabricated prices.
// Thresholds are hypotheses for comparative demo research, not validated signals.
// The existing engine is not imported or modified.
export function observeFibPullback(frame){
 const reject=reason=>({mode:"OBSERVATION_ONLY",reason,candidate:null});
 if(!frame||frame.account!=="QT Demo"||frame.timeframe!==5||frame.payout!==92)return reject("DEMO_M5_92_REQUIRED");
 const {bars,start,peak,stairDirection}=frame;
 if(!Array.isArray(bars)||bars.length<8||bars.length>100||!["BUY","SELL"].includes(stairDirection))return reject("STRUCTURE_REQUIRED");
 if(!Number.isInteger(start)||!Number.isInteger(peak)||start<0||peak-start<3||peak>bars.length-3||bars.length-1-peak>8)return reject("ANCHORS_REQUIRED");
 if(bars.some((b,i)=>!b||b.closed!==true||![b.o,b.h,b.l,b.c].every(Number.isFinite)||b.h<=b.l||b.h<Math.max(b.o,b.c)||b.l>Math.min(b.o,b.c)||(i&&b.t-bars[i-1].t!==300000)||!Number.isSafeInteger(b.t)))return reject("CANDLES_UNCONFIRMED");
 const sign=stairDirection==="BUY"?1:-1;
 const a=bars.map(b=>({o:sign*b.o,c:sign*b.c,h:sign===1?b.h:-b.l,l:sign===1?b.l:-b.h}));
 const low=a[start].l,high=a[peak].h,span=high-low;
 if(!(span>0))return reject("INVALID_IMPULSE");
 const impulse=a.slice(start,peak+1),pull=a.slice(peak+1,-1),last=a.at(-1),prev=a.at(-2);
 if(impulse.some(b=>b.l<low||b.h>high)||impulse.filter(b=>b.c>b.o).length<2)return reject("ANCHORS_NOT_EXTREMA");
 const depth=(high-Math.min(...pull.map(b=>b.l),last.l))/span;
 if(pull.some(b=>b.h>high)||last.h>high)return reject("IMPULSE_ALREADY_BROKEN");
 if(depth<.382-1e-9||depth>.618+1e-9)return reject("RETRACEMENT_OUTSIDE_ZONE");
 if(!(prev.c<prev.o&&last.c>last.o&&last.c>prev.c&&last.c-last.o>=span*.04))return reject("RESUMPTION_UNCONFIRMED");
 const levels=[.382,.5,.618].map(r=>({retracement:r,value:sign*(high-span*r)}));
 return {mode:"OBSERVATION_ONLY",reason:null,candidate:stairDirection,depth,levels,anchorStart:sign*low,anchorEnd:sign*high,observedAt:bars.at(-1).t+300000};
}

export function selfTestFibPullback(){
 const base=[[100.3,102.2,100,101.8],[101.8,104.1,101.4,103.7],[103.7,104.2,102.3,102.8],[102.8,106.5,102.5,106],[106,106.5,104.7,105.1],[105.1,110,104.9,109.5],[109.5,109.8,107,107.4],[107.4,108,104.8,105],[105,106.5,104.7,106.2]];
 const bars=base.map(([o,h,l,c],i)=>({o,h,l,c,t:1800000000000+i*300000,closed:true}));
 const f={account:"QT Demo",timeframe:5,payout:92,stairDirection:"BUY",start:0,peak:5,bars};
 const clone=changes=>({...f,...changes});
 const mirror=bars.map(b=>({...b,o:210-b.o,h:210-b.l,l:210-b.h,c:210-b.c}));
 const modify=(i,patch)=>bars.map((b,j)=>j===i?{...b,...patch}:b);
 const cases=[["buy",f,null,"BUY"],["sell mirror",clone({bars:mirror,stairDirection:"SELL"}),null,"SELL"],["real",clone({account:"QT Real"}),"DEMO_M5_92_REQUIRED",null],["payout",clone({payout:91}),"DEMO_M5_92_REQUIRED",null],["M1",clone({timeframe:1}),"DEMO_M5_92_REQUIRED",null],["open candle",clone({bars:modify(8,{closed:false})}),"CANDLES_UNCONFIRMED",null],["deep",clone({bars:modify(7,{l:103})}),"RETRACEMENT_OUTSIDE_ZONE",null],["no rebound",clone({bars:modify(8,{o:105,c:104.9})}),"RESUMPTION_UNCONFIRMED",null],["gap",clone({bars:modify(8,{t:bars[8].t+300000})}),"CANDLES_UNCONFIRMED",null],["broken top",clone({bars:modify(8,{h:111})}),"IMPULSE_ALREADY_BROKEN",null]];
 return cases.map(([name,input,reason,candidate])=>{const r=observeFibPullback(input);return {name,pass:r.reason===reason&&r.candidate===candidate};});
}
