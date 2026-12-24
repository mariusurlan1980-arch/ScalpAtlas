import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {runInNewContext} from 'node:vm';
import {execFileSync} from 'node:child_process';
const path='.github/native-overlay/ScalpOverlayService.kt';
const s=readFileSync(path,'utf8');
const detectorPath='.github/scripts/integrate_scarita_observer600.mjs';
const detector=readFileSync(detectorPath,'utf8');
const base='da614d5e25cd4454486f3dccebdb22e3ab9794ad';
const old=execFileSync('git',['show',base+':'+path],{encoding:'utf8'});
const segment=(v,a,b)=>v.split(a)[1].split(b)[0];
assert.equal(detector,execFileSync('git',['show',base+':'+detectorPath],{encoding:'utf8'}));
for(const [a,b] of [['    val sample701 =','    val revEvidence595 ='],['        val readyForDemo =','      val shockObserved ='],['    fun seekChart()','  private fun '],['  private fun opticalLine624(','  private val channelWatch555']])
  assert.equal(segment(s,a,b),segment(old,a,b));
assert.deepEqual(readFileSync('.github/native-overlay/TouchTestService.kt'),execFileSync('git',['show',base+':.github/native-overlay/TouchTestService.kt']));
const draw=segment(s,'breakoutZones601?.let { zones ->','// 579: bright neutral white guide');
assert(draw.includes('strokeWidth=1.5f*density'));
assert(!draw.includes('strokeWidth=5f*density'));
assert(draw.includes('if (!stale702 && !contextOnly706)'));
assert(draw.includes('if(box708!=null)'));
assert(draw.includes('canvas.drawRect(zoneLeft,top+box708[1]*h,zoneRight,top+box708[3]*h,paint)'));
assert(draw.includes('val lineY=top+((z[1]+z[3])/2f)*h'));
assert(draw.includes('val zoneColor708=if(trend702=="UP") Color.rgb(190,255,192) else Color.rgb(255,190,190)'));
const geometry=segment(s,'private fun pullbackBox708(','// Match a unique eight-candle historical sequence');
assert(geometry.includes('singleOrNull()?:return null'));
assert(geometry.includes('if(pullback.size !in 2..6)return null'));
assert(geometry.includes('val y1=if(trend=="UP") reference else pullback.minOf{it[3]}'));
assert(geometry.includes('val y2=if(trend=="UP") pullback.maxOf{it[4]} else reference'));
assert(s.includes('markerLine624=if(approachOrCross704) visual else null'));
assert(s.includes('displayZone708=pullbackBox708(zone,history,trend,rect)'));
const ctx={};runInNewContext(detector.slice(detector.indexOf('// SA702:'),detector.indexOf('function observeOnly600(')),ctx);
const detect=ctx.breakoutLocalEvidence;
const closes=[-88,-86,-84,-82,-80,-83,-85,-82,-79,-76,-74,-72,-75,-77,-74,-71,-68,-66,-69,-71,-69,-67];
const frame=(live)=>[...closes.map((c,i)=>{const a=i?closes[i-1]:c-2;return {open:a,close:c,high:Math.max(c,a)+.7,low:Math.min(c,a)-.7,x:5+i*7}}),{open:-67,close:live,high:Math.max(-67,live)+.2,low:Math.min(-67,live)-.2,x:5+closes.length*7}];
const mirror=bars=>bars.map(c=>({...c,open:-100-c.open,close:-100-c.close,high:-100-c.low,low:-100-c.high}));
// Model the display-only geometry against the actual unchanged detector output.
function box(e,w,h){
  const z=['left','top','right','bottom'].map(k=>e.level[k]), ref=(z[1]+z[3])/2;
  const matches=e.history702.map((r,i)=>[r,i]).filter(([r])=>Math.abs(r[0]-z[0])<=1.5/w && Math.abs(r[e.trend==='UP'?3:4]-ref)<=1.5/h);
  if(matches.length!==1)return null;
  const p=matches[0][1],after=e.history702.slice(p+1);
  if(after.length<2||after.length>6)return null;
  const half=(after[0][0]-e.history702[p][0])/2;
  if(half<=0)return null;
  return [Math.max(0,after[0][0]-half),e.trend==='UP'?ref:Math.min(...after.map(r=>r[3])),Math.min(1,z[2]+half),e.trend==='UP'?Math.max(...after.map(r=>r[4])):ref];
}
for(const [f,trend,side] of [[a=>a,'UP','BUY'],[mirror,'DOWN','SELL']]){
  const approach=detect(f(frame(-66)),200,100),cross=detect(f(frame(-64.7)),200,100);
  assert.equal(approach.trend,trend);assert.equal(approach.side,'NONE');assert.equal(cross.side,side);
  const a=box(approach,200,100),b=box(cross,200,100);
  assert(a&&b);assert.deepEqual(a,b);assert(a[2]>a[0]&&a[3]>a[1]);
  assert.equal(a[trend==='UP'?1:3],(approach.level.top+approach.level.bottom)/2);
  assert.equal(box({...approach,history702:[]},200,100),null);
}
console.log('PASS SA708: symmetric recent-pullback display before crossing, exact reference edge, thin solid safe-colour marker; analyzer, crossing, execution, rotation and touch code unchanged. Geometry fixture + source checks, not an instrumented Android test.');
