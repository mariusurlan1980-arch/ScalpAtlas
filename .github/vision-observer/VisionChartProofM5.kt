package com.scalpatlas.app

/** Conservative chart evidence parser. No execution, even on a valid observation. */
internal object VisionChartProofM5 {
  data class Label(val text:String,val x:Int,val y:Int)
  data class Proof(val pair:String,val brokerSecond:Long,val countdown:Int,
    val ticks:Long,val decimals:Int,val scaleKey:String)
  private fun normalize(s:String):String=s.trim().uppercase(java.util.Locale.ROOT)
    .replace('−','-').replace(Regex("\\s+")," ")
    .replace(Regex("\\s*([/:.+-])\\s*"),"$1")
    .replace(Regex("(?<=\\d)UTC")," UTC")
  // Prefer OCR lines; accept a distinct word only at its own visible location.
  fun merge(lines:List<Label>,elements:List<Label>,w:Int,h:Int):List<Label>{
    val merged=mutableListOf<Label>()
    for(raw in lines+elements){
      val l=raw.copy(text=normalize(raw.text))
      if(merged.none{it.text==l.text && kotlin.math.abs(it.x-l.x)<w*.025 && kotlin.math.abs(it.y-l.y)<h*.006})merged.add(l)
    }
    return merged
  }
  private fun clockEpoch(seconds:Int,offsetHours:Int,now:Long):Long?{
    val localNow=now+offsetHours*3600L
    val day=Math.floorDiv(localNow,86400L)*86400L
    val base=day+seconds-offsetHours*3600L
    val best=listOf(base-86400L,base,base+86400L).minByOrNull{kotlin.math.abs(it-now)} ?: return null
    return best.takeIf{kotlin.math.abs(it-now)<=120L}
  }
  fun read(rawLabels:List<Label>,w:Int,h:Int,c:VisionCalibrationM5.Candidate,dayStart:Long,
    wallNow:Long?=null,onFailure:(String)->Unit={}):Proof? {
    val labels=merge(rawLabels,emptyList(),w,h)
    fun fail(reason:String):Proof?{onFailure(reason);return null}
    fun one(re:Regex,region:(Label)->Boolean)=labels.filter(region).mapNotNull{l->
      re.matchEntire(l.text.trim())?.let{l to it}}.singleOrNull()
    // A monetary badge in the plot is an open/closing order, not a candle.
    if(labels.any{it.y in (h*.20).toInt()..(h*.70).toInt() &&
      Regex("""(?:[$]\s*\d|\d\s*USD)""",RegexOption.IGNORE_CASE).containsMatchIn(it.text)})return fail("MARCAJ ORDIN")
    val pairHits=labels.filter{it.y in (h*.12).toInt()..(h*.20).toInt() &&
      Regex("[A-Z]{3}/[A-Z]{3}(?: OTC)?").matches(it.text)}
    // The word AUD/CAD can be a fragment of the full AUD/CAD OTC line.
    val fullPairs=pairHits.filter{it.text.endsWith(" OTC")}
    val pair=(if(fullPairs.isNotEmpty())fullPairs else pairHits).singleOrNull()?.text ?: return fail("PERECHE NECITITĂ")
    if(pairHits.any{it.text.removeSuffix(" OTC")!=pair.removeSuffix(" OTC")})return fail("PERECHE AMBIGUĂ")
    val clock=one(Regex("(\\d{2}):(\\d{2}):(\\d{2}) UTC([+-]\\d{1,2})"),{it.x<w*.45 && it.y in (h*.16).toInt()..(h*.23).toInt()})?.second ?: return fail("CEAS NECITIT")
    val hh=clock.groupValues[1].toInt();val mm=clock.groupValues[2].toInt();val ss=clock.groupValues[3].toInt()
    val offset=clock.groupValues[4].toIntOrNull() ?: return fail("FUS ORAR NECITIT")
    if(hh>23 || mm>59 || ss>59 || offset !in -12..14)return fail("CEAS INVALID")
    val seconds=hh*3600+mm*60+ss
    val brokerSecond=if(wallNow==null)dayStart+seconds else clockEpoch(seconds,offset,wallNow) ?: return fail("CEAS DECALAT")
    val marker=labels.filter{it.text=="M5" && it.x>c.currentX && it.x-c.currentX<w*.20 && kotlin.math.abs(it.y-c.current.close)<h*.045}.singleOrNull() ?: return fail("M5 NECITIT")
    val timer=one(Regex("(\\d{2}):(\\d{2})"),{kotlin.math.abs(it.x-marker.x)<w*.09 && it.y>marker.y && it.y-marker.y<h*.055})?.second ?: return fail("CRONOMETRU NECITIT")
    val tm=timer.groupValues[1].toInt();val ts=timer.groupValues[2].toInt()
    if(tm>5 || ts>59)return fail("CRONOMETRU INVALID")
    val remain=tm*60+ts
    if(remain !in 3..300 || kotlin.math.abs(remain-(300-seconds%300))>1)return fail("CEAS / CRONOMETRU DIFERIT")
    val quote=one(Regex("(\\d+)\\.(\\d{3,8})"),{it.x>w*.86 && kotlin.math.abs(it.y-c.current.close)<h*.011}) ?: return fail("COTAȚIE NECITITĂ")
    val decimals=quote.second.groupValues[2].length
    val ticks=(quote.second.groupValues[1]+quote.second.groupValues[2]).toLongOrNull() ?: return fail("COTAȚIE INVALIDĂ")
    if(ticks<=0)return fail("COTAȚIE INVALIDĂ")
    val axis=labels.filter{it.x>w*.86 && it.y in (h*.20).toInt()..(h*.69).toInt() &&
      kotlin.math.abs(it.y-quote.first.y)>h*.016 && Regex("\\d+\\.\\d{3,8}").matches(it.text)}
      .sortedBy{it.y}
    if(axis.size<2 || axis.map{it.y}.distinct().size!=axis.size)return fail("SCARĂ PREȚ NECITITĂ")
    val key=axis.joinToString("|"){it.text+"@"+it.y}+"|"+w+"x"+h
    return Proof(pair,brokerSecond,remain,ticks,decimals,key)
  }
}
