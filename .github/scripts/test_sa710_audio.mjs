import assert from 'node:assert/strict';
import {readFileSync, readdirSync} from 'node:fs';
import {createHash} from 'node:crypto';
const source=readFileSync('.github/native-overlay/ScalpOverlayService.kt','utf8');
const clipPath='.github/native-overlay/alina';
const expected={
  alina_trend_buy:'Marius, atenție! Trend ascendent.',
  alina_trend_sell:'Marius, atenție! Trend descendent.',
  alina_executed_buy:'Tranzacție de cumpărare executată.',
  alina_executed_sell:'Tranzacție de vânzare executată.',
  alina_win:'Felicitări, Marius! Tranzacție câștigătoare.',
  alina_loss:'Tranzacție pierdută.'
};
assert.deepEqual(readdirSync(clipPath).filter(x=>x.endsWith('.mp3')).sort(),Object.keys(expected).map(x=>x+'.mp3').sort());
const hashes=new Set();
for (const name of Object.keys(expected)) {
  const b=readFileSync(clipPath+'/'+name+'.mp3');
  assert(b.length>8000 && b.length<200000);
  assert(b.subarray(0,3).toString()==='ID3' || (b[0]===255 && (b[1]&224)===224));
  hashes.add(createHash('sha256').update(b).digest('hex'));
  assert(source.includes('R.raw.'+name));
}
assert.equal(hashes.size,6,'Six distinct MP3s required');
const section=(a,b)=>{const start=source.indexOf(a);assert(start>=0,a);const end=source.indexOf(b,start+1);assert(end>start,b);return source.slice(start,end)};
const set=section('private fun selectAudioMode710','private fun stopAudio710');
assert(set.includes('stopAudio710()'));
assert(set.includes('.putString(audioModeKey710, mode.name).putBoolean(bellPrefsKey, bellEnabled)'));
const stop=section('private fun stopAudio710','private fun enqueueAudio710');
assert(stop.includes('audioEpoch710++')&&stop.includes('audioQueue710.clear()')&&stop.includes('player?.release()')&&stop.includes('Vibrator).cancel()'));
const queue=section('private fun enqueueAudio710','private fun nextAudio710');
assert(queue.includes('audioMode710 != requiredMode')&&queue.includes('epoch != audioEpoch710')&&queue.includes('!bellEnabled'));
assert(source.includes('AudioMode710.SILENT else AudioMode710.BIP'));
assert(source.includes('listOf(AudioMode710.BIP,AudioMode710.SILENT).forEach'));
assert(source.includes('options.visibility = if (options.visibility == View.VISIBLE) View.GONE else View.VISIBLE'));
assert(source.includes('audioMenu710.visibility = View.GONE'));
assert(source.includes('confirmedAudioAttemptWall711 = attemptedWall\n          if(prefs.getBoolean("liveDemo724",false))\n            playConfirmedEntry741('));
const live=section('private fun sendLiveDemo724(', '@Volatile private var cfM5At713');
assert(live.includes('feedback=="ANDROID_COMPLETED" || feedback=="ACCESSIBILITY_CLICK_ACCEPTED"'));
const complete=live.slice(live.indexOf('if(delivered770) {'),live.indexOf('verifyNewVisualDemoBadge512(pair,attemptedWall,badge728)'));
assert(complete.includes('playLiveGestureAudio741(entry.side,attemptedWall)'));
assert.equal(live.split('playLiveGestureAudio741(').length,2);
const ga=section('private fun playLiveGestureAudio741','private fun playConfirmedEntry741');
assert(ga.includes('AudioMode710.BIP -> playBip(direction)'));
assert(ga.includes('AudioMode710.ALINA -> playTrend710(direction)'));
assert(ga.includes('AudioMode710.SILENT, AudioMode710.CLAUDIA -> Unit'));
assert(ga.includes('attemptWall==lastGestureAudioWall741'));
const conf=section('private fun playConfirmedEntry741','private fun playExecuted710');
assert(conf.includes('attemptWall==lastConfirmedEntryAudioWall741'));
assert(conf.includes('playLiveGestureAudio741(direction,attemptWall)'));
assert(!source.includes('savedAudio710=="ALINA"'));
assert(source.includes('LIVE_DEMO_BROKER_OPEN_ID_VERIFIED_2_OF_2'));
console.log('PASS SA741 completed-gesture sound, selected mode persistence, confirmation audio deduplication');
assert(source.includes('if (!alreadySettled) playResultForAttempt711(closed.netProfitCents, audioAttemptWall711)'));
assert(source.includes('if (!alreadySettled444 && closedProof437 != null) playResult710('));
const res=section('private fun playResult710','/**\n   * 500:');
assert(res.includes('netProfitCents > 0L')&&res.includes('netProfitCents < 0L')&&res.includes('else -> return'));
const classic=section('private fun playBip','private fun playTrend710');
assert(classic.includes('AudioMode710.BIP'));
assert(!classic.includes('R.raw.alina'));
console.log('PASS SA710 audio: six distinct offline recordings, mute cancels playback and queue, persistent modes, result/gesture separation. Static source verification; Android device playback is not exercised.');
