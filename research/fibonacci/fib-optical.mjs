// Optical research only. Relative screen coordinates; no verified market prices, order or timing authority.
// Automatic anchors: latest confirmed pivot extreme, and lowest/highest opposite pivot 3–12 bars before it.
// The choice of anchors and 38.2–61.8% zone are unvalidated research assumptions.
export function observeFibOptical(bars,stairs){
 const fail=reason=>({mode:"FIB_OPTICAL_OBSERVATION_ONLY",quoteVerified:false,reason,match:false});
 if(!stairs||!["STRUCTURE","RESUMPTION"].includes(stairs.status)||stairs.steps!==2||!["BUY","SELL"].includes(stairs.direction))return fail("STAIRCASE_REQUIRED");
 if(!Array.isArray(bars)||bars.length<13||bars.length>100)return fail("INSUFFICIENT_BARS");
 if(bars.some((b,i)=>!b||![b.x,b.open,b.high,b.low,b.close].every(Number.isFinite)||b.high<=b.low||b.high<Math.max(b.open,b.close)||b.low>Math.min(b.open,b.close)||(i>0&&b.x<=bars[i-1].x)))return fail("INVALID_PIXELS");
 const dx=bars.slice(1).map((b,i)=>b.x-bars[i].x),spacing=dx.slice().sort((x,y)=>x-y)[Math.floor(dx.length/2)];
 if(dx.some(d=>Math.abs(d-spacing)>Math.max(2,spacing*.18)))return fail("NONCONTIGUOUS_PIXELS");
 // The rightmost forming bar is deliberately excluded. No timestamps or quotes inferred.
 const sign=stairs.direction==="BUY"?1:-1;
 const a=bars.slice(-25,-1).map(b=>({x:b.x,o:sign*b.open,c:sign*b.close,h:sign===1?b.high:-b.low,l:sign===1?b.low:-b.high}));
 const n=a.length-1,typ=a.map(b=>b.h-b.l).sort((x,y)=>x-y)[Math.floor(a.length/2)];
 let peak=-1;
 for(let i=n-2;i>=Math.max(4,n-8);i--)if(a[i].h>a[i-1].h&&a[i].h>=a[i+1].h){peak=i;break;}
 if(peak<0)return fail("PEAK_REQUIRED");
 let start=-1;
 for(let i=Math.max(1,peak-12);i<=peak-3;i++)if(a[i].l<a[i-1].l&&a[i].l<=a[i+1].l&&(start<0||a[i].l<a[start].l))start=i;
 if(start<0)return fail("START_REQUIRED");
 const low=a[start].l,high=a[peak].h,span=high-low;
 if(span<2*typ)return fail("IMPULSE_TOO_SMALL");
 const impulse=a.slice(start,peak+1),pull=a.slice(peak+1),prev=a[n-1],last=a[n];
 if(impulse.some(b=>b.l<low||b.h>high)||impulse.filter(b=>b.c>b.o).length<2)return fail("ANCHORS_NOT_EXTREMA");
 if(pull.some(b=>b.h>high))return fail("IMPULSE_ALREADY_BROKEN");
 const depth=(high-Math.min(...pull.map(b=>b.l)))/span;
 const details={mode:"FIB_OPTICAL_OBSERVATION_ONLY",quoteVerified:false,trend:stairs.direction,depth,anchorStartX:a[start].x,anchorEndX:a[peak].x};
 if(depth<.382-1e-9||depth>.618+1e-9)return {...details,reason:"RETRACEMENT_OUTSIDE_ZONE",match:false};
 if(!(prev.c<prev.o&&last.c>last.o&&last.c>prev.c&&last.c-last.o>=span*.04))return {...details,reason:"RESUMPTION_UNCONFIRMED",match:false};
 return {...details,reason:null,match:true};
}
export function testFibOptical(){
 const base=[[103,104,102,103],[102,103,101,102],[101,102,100.8,101.2],[100.3,102.2,100,101.8],[101.8,104.1,101.4,103.7],[103.7,104.2,102.3,102.8],[102.8,106.5,102.5,106],[106,106.5,104.7,105.1],[105.1,110,104.9,109.5],[109.5,109.8,107,107.4],[107.4,108,104.8,105],[105,106.5,104.7,106.2],[106.2,107,105.8,106.5]];
 const bars=base.map(([open,high,low,close],i)=>({x:i*12,open,high,low,close}));
 const s={status:"STRUCTURE",steps:2,direction:"BUY"},mirror=bars.map(b=>({...b,open:210-b.open,high:210-b.low,low:210-b.high,close:210-b.close}));
 const mod=(i,p)=>bars.map((b,j)=>j===i?{...b,...p}:b);
 const buy=observeFibOptical(bars,s),sell=observeFibOptical(mirror,{...s,direction:"SELL"});
 return [["BUY",buy.match&&buy.trend==="BUY"],["SELL",sell.match&&sell.trend==="SELL"],["depth symmetry",Math.abs(buy.depth-sell.depth)<1e-10],["forming candle ignored",JSON.stringify(buy)===JSON.stringify(observeFibOptical(mod(12,{high:180,close:175}),s))],["deep rejected",observeFibOptical(mod(10,{low:103}),s).reason==="RETRACEMENT_OUTSIDE_ZONE"],["gap rejected",observeFibOptical(bars.map((b,i)=>i>=6?{...b,x:b.x+12}:b),s).reason==="NONCONTIGUOUS_PIXELS"],["no rebound",observeFibOptical(mod(11,{close:104.9}),s).reason==="RESUMPTION_UNCONFIRMED"],["no staircase",observeFibOptical(bars,null).reason==="STAIRCASE_REQUIRED"],["broken top",observeFibOptical(mod(11,{high:111}),s).reason==="IMPULSE_ALREADY_BROKEN"]];
}
