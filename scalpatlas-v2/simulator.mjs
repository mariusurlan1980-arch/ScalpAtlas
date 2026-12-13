import {detect} from './breakout.mjs';
export class Simulator {
 constructor(){this.active=null;this.seen=new Set();this.events=[];}
 evaluate(candles,id,now){
  if(typeof id!=='string'||!id||!Number.isFinite(now))return null;
  if(this.active||this.seen.has(id))return null;
  const signal=detect(candles);
  if(!signal||signal.side==='NONE')return null;
  this.seen.add(id);
  this.active={id,side:signal.side,openedAt:now};
  this.events.push({...this.active});
  return this.active;
 }
 close(now){if(!this.active||now-this.active.openedAt<300000)return false;this.active=null;return true;}
}
