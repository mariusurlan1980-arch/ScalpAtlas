import {detectChannel, settleSimulation} from './channel.mjs';

function replayChannel(frames, limit=100){
  const step=300000;
  if(!Array.isArray(frames)||!Number.isInteger(limit)||limit<1||limit>10000) throw Error("Invalid input");
  let previous=-Infinity, candidate=null, active=null, invalid=0, ignoredBusy=0;
  const records=[], seen=new Set(), totals={A:0,B:0};
  const validMeta=f=>f&&f.account==="QT Demo"&&f.timeframe==="M5"&&typeof f.pair==="string"&&f.pair.trim().length>0;
  const validCandles=f=>{
    if(!Array.isArray(f.candles)||f.candles.length<16||f.candles.length>24||!f.live||!Number.isSafeInteger(f.live.start))return false;
    if(f.live.start%step!==0||f.time<f.live.start||f.time>=f.live.start+step)return false;
    return f.candles.every((c,i)=>c&&c.start===f.live.start-(f.candles.length-i)*step);
  };
  const finish=(status,result=null)=>{
    records.push({...active,outcome:status,pnl:result?.pnl??null});
    if(result)totals[active.variant]++;
    active=null;
  };
  for(const f of frames){
    if(!f||!Number.isSafeInteger(f.time)||f.time<=previous)throw Error("Frames must be strictly chronological");
    previous=f.time;
    // The outcome can only use a same-pair DEMO quote at the exact expiry.
    if(active&&f.time>active.expiry)finish("MISSING");
    if(!validMeta(f)){
      invalid++;candidate=null;
      if(active&&f.time===active.expiry)finish("MISSING");
      continue;
    }
    if(active){
      if(f.time===active.expiry){
        if(f.pair===active.pair&&Number.isFinite(f.price)&&f.price>0){
          const result=settleSimulation(active,active.entryTime,{time:f.time,price:f.price},1);
          finish(result?.outcome??"MISSING",result);
        }else finish("MISSING");
      }else if(f.pair!==active.pair) {
        // Record continuity failure: do not infer price from another chart.
        finish("INTERRUPTED");
      }
      candidate=null;
      ignoredBusy++;
      continue;
    }
    if(f.payout!==92||!validCandles(f)||!Number.isFinite(f.price)||f.price<=0||f.price!==f.live.close){
      candidate=null;invalid++;continue;
    }
    const signal=detectChannel(f.candles,f.live);
    if(!signal||totals[signal.variant]>=limit){candidate=null;continue;}
    const candleKey=JSON.stringify([f.pair,f.live.start]);
    if(seen.has(candleKey)){candidate=null;continue;}
    const key=JSON.stringify([candleKey,signal.variant,signal.direction]);
    if(candidate?.key!==key||f.time-candidate.first>10000){
      candidate={key,first:f.time};continue;
    }
    if(f.time-candidate.first<1500)continue;
    active={...signal,pair:f.pair,entryTime:f.time,expiry:f.time+step,candleStart:f.live.start};
    seen.add(candleKey);candidate=null;
  }
  if(active)finish("PENDING");
  const summarize=variant=>{
    const rows=records.filter(r=>r.variant===variant);
    const count=x=>rows.filter(r=>r.outcome===x).length;
    const wins=count("WIN"),losses=count("LOSS"),draws=count("DRAW"),resolved=wins+losses+draws;
    return {variant,signals:rows.length,wins,losses,draws,resolved,
      missing:count("MISSING"),interrupted:count("INTERRUPTED"),pending:count("PENDING"),
      winRate:wins+losses? wins/(wins+losses):null,
      pnl:Math.round((wins*.92-losses)*100)/100,target:limit,complete:resolved>=limit};
  };
  return {mode:"OFFLINE_SIMULATION",payout:92,stake:1,expiryMs:step,invalid,ignoredBusy,stats:[summarize("A"),summarize("B")],records};
}

export {replayChannel};
