import {detect} from './breakout.mjs';
import {Simulator} from './simulator.mjs';
import {ChartLevels} from './chart-levels.mjs';
export class Atlas {
 constructor(){this.enabled=false;this.simulator=new Simulator();this.levels=new ChartLevels();this.lastScan=null;}
 setEnabled(value){this.enabled=value===true;}
 scan(chart,candles,candleId,now){
  if(!this.enabled||!Number.isFinite(now))return null;
  if(this.lastScan!==null&&now-this.lastScan<10000)return null;
  this.lastScan=now;
  this.simulator.close(now);
  const signal=detect(candles);
  const levels=this.levels.update(chart,signal);
  const order=this.simulator.evaluate(candles,JSON.stringify([chart,candleId]),now);
  return {levels,signal,order,active:this.simulator.active};
 }
}
