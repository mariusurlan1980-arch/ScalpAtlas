import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {runInNewContext} from 'node:vm';
const s=readFileSync('.github/scripts/integrate_scarita_observer600.mjs','utf8');
const ctx={};runInNewContext(s.slice(s.indexOf('// SA702:'),s.indexOf('function observeOnly600(')),ctx);
const detect=ctx.localTrendPreview706;
const make=closes=>closes.map((c,i)=>{const open=i?closes[i-1]:c-8;return {x:30+i*10,width:7,open,close:c,high:Math.max(c,open)+2,low:Math.min(c,open)-2}});
const mirror=a=>a.map(b=>({...b,open:-200-b.open,close:-200-b.close,high:-200-b.low,low:-200-b.high}));
const data=make([-150,-138,-126,-114,-111]);
const chk=(p,trend)=>{assert(p);assert.equal(p.mode,'LOCAL_TREND_OBSERVATION_706');assert.equal(p.observationOnly,true);assert.equal(p.trend,trend);assert.equal(p.completedCount,4);assert(!('side'in p));assert(!('level'in p));assert(!('approach701'in p));assert(p.zone.every(x=>x>=0&&x<=1));};
chk(detect(data,300,200),'UP');chk(detect(mirror(data),300,200),'DOWN');
const gapped=data.map((b,i)=>({...b,x:b.x+(i>=2?10:0)}));assert.equal(detect(gapped,300,200),null);
const merged=data.map((b,i)=>({...b,width:i===2?18:b.width}));assert.equal(detect(merged,300,200),null);
const invalid=data.map((b,i)=>({...b,close:i===1?NaN:b.close}));assert.equal(detect(invalid,300,200),null);
assert.equal(detect(data.slice(-4),300,200),null);
assert.equal(detect(make([-150,-145,-151,-146,-153,-147,-152]),300,200),null);
assert.equal(detect(make([-150,-138,-126,-114,-168]),300,200),null);
// A solitary live impulse is insufficient, even when it is very large.
assert.equal(detect(make([-150,-151,-149,-150,-70]),300,200),null);
const o=readFileSync('.github/native-overlay/ScalpOverlayService.kt','utf8');
const marker=o.split('private fun updateChannelMarker555(')[1].split('private fun pinTrendSignal702(')[0];
assert(marker.includes('contextZone706(result.optJSONObject("channelObservation")?.optJSONObject("preview706"))'));
const fallback=marker.split('} else if(local!=null) {')[1].split('mainHandler.removeCallbacks')[0];
assert(fallback.includes('trendMarker702=null'));
assert(fallback.includes('markerFrame624=-1L;markerLine624=null'));
assert(fallback.includes('markerPreviewLine705=null'));
assert(fallback.includes('markerContextFrame706=frame'));
assert(fallback.includes('showContext706(rect,local.zone,local.trend)'));
assert(o.includes('!previewAligned705 && !contextAligned706 && signalMarkerUntil702==0L'));
assert(o.includes('if (!stale702 && !contextOnly706)'));
assert(o.includes('OBS. FĂRĂ INTRARE'));
assert(o.includes('val displayed624 = markerLine624'));
assert(o.includes('val watchNear704 = scanValid558 && nearReference704(breakout601)'));
assert(o.includes('val stairScanKey595 = if (watchZone707)'));
assert(o.includes('confirmedChannel557 = newCrossing701 && rawSignal==breakoutDirection701'));
assert(o.includes('LUMÂNĂRI $count/21'));
if(process.env.SA702_LOCAL_SOURCE_ONLY!=='1'){
 const {execFileSync}=await import('node:child_process');
 const parent='075b266a57dfcd7a65a4e419d67a0e93fb40692d';
 const old=execFileSync('git',['show',parent+':.github/native-overlay/ScalpOverlayService.kt'],{encoding:'utf8'});
 const unchanged=(a,b)=>a.split(b[0])[1].split(b[1])[0];
 for(const range of [['    val sample701 =','    val revEvidence595 ='],['        val readyForDemo =','      val shockObserved =']])assert.equal(unchanged(o,range),unchanged(old,range));
 // SA707 modifies rotation; original SA706 rotation equivalence remains verified below.
 const base706=execFileSync('git',['show','bf743ae87320233ebb03a03c18d2987c67900c77:.github/native-overlay/ScalpOverlayService.kt'],{encoding:'utf8'});
 assert.equal(unchanged(base706,['    fun seekChart()','  private fun ']),unchanged(old,['    fun seekChart()','  private fun ']));
 const oldJS=execFileSync('git',['show',parent+':.github/scripts/integrate_scarita_observer600.mjs'],{encoding:'utf8'});
 assert.equal(s.split('// SA702:')[1].split('// SA706:')[0],oldJS.split('// SA702:')[1].split('function observeOnly600(')[0]);
}
console.log('PASS SA706: four/six completed contiguous candle context, both directions, gap/merge/lateral/reversal rejection, separate preview, no entry reference or dwell changes.');
