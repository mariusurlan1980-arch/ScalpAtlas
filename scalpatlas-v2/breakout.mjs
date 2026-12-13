export function detect(candles) {
 if(candles.length<7)return null;
 const bars=candles.slice(-7), past=bars.slice(0,6), live=bars[6];
 if(!bars.every(c=>[c.open,c.close,c.high,c.low].every(Number.isFinite)&&c.high>=Math.max(c.open,c.close)&&c.low<=Math.min(c.open,c.close)))return null;
 const ranges=past.map(c=>c.high-c.low).sort((a,b)=>a-b), t=ranges[3]*.25;
 if(t<=0)return null;
 const early=past.slice(0,3),late=past.slice(3);
 const highs=late.map(c=>c.high).filter(v=>v>=live.open&&past.filter(c=>Math.abs(c.high-v)<=t).length>=2);
 const lows=late.map(c=>c.low).filter(v=>v<=live.open&&past.filter(c=>Math.abs(c.low-v)<=t).length>=2);
 const resistance=highs.length?Math.min(...highs):null,support=lows.length?Math.max(...lows):null;
 const up=Math.min(...late.map(c=>c.low))>Math.min(...early.map(c=>c.low));
 const down=Math.max(...late.map(c=>c.high))<Math.max(...early.map(c=>c.high));
 const buy=up&&resistance!==null&&live.close>resistance;
 const sell=down&&support!==null&&live.close<support;
 return {support,resistance,side:buy&&!sell?'BUY':sell&&!buy?'SELL':'NONE'};
}
