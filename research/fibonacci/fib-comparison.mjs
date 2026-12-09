// Research only: matched chronological M5 replay of baseline candidates and Fibonacci subset.
// Input: one baseline candidate per non-overlapping interval, with explicit anchors known
// at signal close, closed OHLC bars from the same instrument, and the next completed bar.
// The caller must independently verify provenance, baseline signals and anchor availability.
// Entry at next bar open, exit at its close, 92% payout, one unit stake, ties assumed refunded.
// These are simulated outcomes, not broker receipts or the original intrabar execution.
// Do not compare this replay with actual execution without accounting for timing and fills.
// The filtered group skips rejected signals; it does not search for replacement trades.
import { observeFibPullback } from "./fib-pullback-observer.mjs";
export function compareFibReplay(records, observer=observeFibPullback){
 if(!Array.isArray(records)||records.length>100000)throw Error("INVALID_RECORDS");
 const stats=()=>({trades:0,wins:0,losses:0,ties:0,netUnits:0,consecutiveLosses:0,maxConsecutiveLosses:0});
 const baseline=stats(),filtered=stats(),excluded=stats(),rejections={};
 const decisions=[];let lastExpiry=-Infinity;
 const add=(s,result)=>{
  s.trades++;
  if(result==="WIN"){s.wins++;s.netUnits+=.92;s.consecutiveLosses=0;}
  else if(result==="LOSS"){s.losses++;s.netUnits-=1;s.consecutiveLosses++;s.maxConsecutiveLosses=Math.max(s.maxConsecutiveLosses,s.consecutiveLosses);}
  else {s.ties++;s.consecutiveLosses=0;}
 };
 for(const x of records){
  if(!x||typeof x.pair!=="string"||!x.pair.trim()||!x.frame||!["BUY","SELL"].includes(x.direction)||x.frame.stairDirection!==x.direction||
      x.frame.account!=="QT Demo"||x.frame.timeframe!==5||x.frame.payout!==92||
      !Number.isSafeInteger(x.entryAt)||x.entryAt%300000!==0||x.entryAt<lastExpiry||
      !Array.isArray(x.frame.bars)||x.frame.bars.length<1)throw Error("INVALID_OR_OVERLAPPING_RECORD");
  const b=x.frame.bars.at(-1),n=x.nextBar;
  if(!b||b.t+300000!==x.entryAt||!n||n.t!==x.entryAt||n.closed!==true||
     ![n.o,n.h,n.l,n.c].every(Number.isFinite)||n.h<=n.l||
     n.h<Math.max(n.o,n.c)||n.l>Math.min(n.o,n.c))throw Error("INVALID_EXPIRY_BAR");
  const obs=observer(x.frame);
  if(["CANDLES_UNCONFIRMED","DEMO_M5_92_REQUIRED","STRUCTURE_REQUIRED"].includes(obs.reason))throw Error("UNUSABLE_HISTORY");
  const delta=(x.direction==="BUY"?1:-1)*(n.c-n.o);
  const outcome=delta>0?"WIN":delta<0?"LOSS":"TIE";
  const accepted=obs.candidate===x.direction;
  add(baseline,outcome);add(accepted?filtered:excluded,outcome);
  if(!accepted)rejections[obs.reason??"NO_MATCH"]=(rejections[obs.reason??"NO_MATCH"]??0)+1;
  decisions.push({pair:x.pair,entryAt:x.entryAt,direction:x.direction,accepted,reason:obs.reason,outcome});
  lastExpiry=x.entryAt+300000;
 }
 const finish=s=>({trades:s.trades,wins:s.wins,losses:s.losses,ties:s.ties,netUnits:Math.round(s.netUnits*100)/100,winRate:s.wins+s.losses?s.wins/(s.wins+s.losses):null,maxConsecutiveLosses:s.maxConsecutiveLosses});
 return {mode:"HISTORICAL_REPLAY_ONLY",baseline:finish(baseline),filtered:finish(filtered),excluded:finish(excluded),coverage:baseline.trades?filtered.trades/baseline.trades:null,rejections,decisions};
}

export function selfTestComparison(compare=compareFibReplay){
 const base=[[100.3,102.2,100,101.8],[101.8,104.1,101.4,103.7],[103.7,104.2,102.3,102.8],[102.8,106.5,102.5,106],[106,106.5,104.7,105.1],[105.1,110,104.9,109.5],[109.5,109.8,107,107.4],[107.4,108,104.8,105],[105,106.5,104.7,106.2]];
 function fixture(i,direction,deep,win){
  const t=1800000000000+i*3600000,entryAt=t+9*300000;
  const raw=base.map((v,j)=>j===7&&deep?[v[0],v[1],103,v[3]]:v);
  const bars=raw.map(([o,h,l,c],j)=>({... (direction==="BUY"?{o,h,l,c}:{o:210-o,h:210-l,l:210-h,c:210-c}),t:t+j*300000,closed:true}));
  const o=bars.at(-1).c,c=o+(direction==="BUY"?1:-1)*(win?1:-1);
  return {pair:"TEST OTC",direction,entryAt,frame:{account:"QT Demo",timeframe:5,payout:92,stairDirection:direction,start:0,peak:5,bars},nextBar:{t:entryAt,o,c,h:Math.max(o,c)+.1,l:Math.min(o,c)-.1,closed:true}};
 }
 const a=fixture(0,"BUY",false,true),b=fixture(1,"SELL",false,false),c=fixture(2,"BUY",true,false),d=fixture(3,"SELL",true,true);
 const r=compare([a,b,c,d]);
 const throws=f=>{try{f();return false;}catch{return true;}};
 return [
 ["baseline",r.baseline.trades===4&&r.baseline.wins===2&&r.baseline.losses===2&&r.baseline.netUnits===-.16],
 ["subset",r.filtered.trades===2&&r.filtered.wins===1&&r.filtered.losses===1&&r.filtered.netUnits===-.08],
 ["excluded",r.excluded.trades===2&&r.excluded.wins===1&&r.excluded.losses===1],
 ["loss streak",r.baseline.maxConsecutiveLosses===2&&r.filtered.maxConsecutiveLosses===1],
 ["coverage",r.coverage===.5],
 ["both directions",r.decisions[0].accepted&&r.decisions[1].accepted],
 ["deep rejection",r.rejections.RETRACEMENT_OUTSIDE_ZONE===2],
 ["overlap rejected",throws(()=>compare([a,a]))],
 ["unclosed expiry rejected",throws(()=>compare([{...a,nextBar:{...a.nextBar,closed:false}}]))],
 ["real rejected",throws(()=>compare([{...a,frame:{...a.frame,account:"QT Real"}}]))],
 ["empty",compare([]).coverage===null],
 ["future outcome cannot alter candidate",compare([{...a,nextBar:{...a.nextBar,c:a.nextBar.o-.05}}]).decisions[0].accepted===true]
 ].map(([name,pass])=>({name,pass}));
}
