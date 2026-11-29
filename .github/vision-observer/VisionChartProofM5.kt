package com.scalpatlas.app

/** Conservative chart evidence parser. No execution, even on a valid observation. */
internal object VisionChartProofM5 {
  data class Label(val text:String,val x:Int,val y:Int)
  data class Proof(val pair:String,val brokerSecond:Long,val countdown:Int,
    val ticks:Long,val decimals:Int,val scaleKey:String)
  fun read(labels:List<Label>,w:Int,h:Int,c:VisionCalibrationM5.Candidate,dayStart:Long):Proof? {
    fun one(re:Regex,region:(Label)->Boolean)=labels.filter(region).mapNotNull{l->
      re.matchEntire(l.text.trim())?.let{l to it}}.singleOrNull()
    // A monetary badge in the plot is an open/closing order, not a candle.
    if(labels.any{it.y in (h*.20).toInt()..(h*.70).toInt() &&
      Regex("""(?:[$]\s*\d|\d\s*USD)""",RegexOption.IGNORE_CASE).containsMatchIn(it.text)})return null
    val pair=one(Regex("([A-Z]{3}/[A-Z]{3})(?: OTC)?"),{it.y in (h*.12).toInt()..(h*.20).toInt()})?.first?.text?.trim() ?: return null
    val clock=one(Regex("(\\d{2}):(\\d{2}):(\\d{2}) UTC[+-]\\d{1,2}"),{it.x<w*.45 && it.y in (h*.16).toInt()..(h*.23).toInt()})?.second ?: return null
    val hh=clock.groupValues[1].toInt();val mm=clock.groupValues[2].toInt();val ss=clock.groupValues[3].toInt()
    if(hh>23 || mm>59 || ss>59)return null
    val seconds=hh*3600+mm*60+ss
    val marker=labels.filter{it.text.trim()=="M5" && it.x>c.currentX && it.x-c.currentX<w*.20 && kotlin.math.abs(it.y-c.current.close)<h*.045}.singleOrNull() ?: return null
    val timer=one(Regex("(\\d{2}):(\\d{2})"),{kotlin.math.abs(it.x-marker.x)<w*.09 && it.y>marker.y && it.y-marker.y<h*.055})?.second ?: return null
    val tm=timer.groupValues[1].toInt();val ts=timer.groupValues[2].toInt()
    if(tm>5 || ts>59)return null
    val remain=tm*60+ts
    if(remain !in 3..300 || kotlin.math.abs(remain-(300-seconds%300))>1)return null
    val quote=one(Regex("(\\d+)\\.(\\d{3,8})"),{it.x>w*.86 && kotlin.math.abs(it.y-c.current.close)<h*.011}) ?: return null
    val decimals=quote.second.groupValues[2].length
    val ticks=(quote.second.groupValues[1]+quote.second.groupValues[2]).toLongOrNull() ?: return null
    if(ticks<=0)return null
    // Require stable axis labels, exclude the current quote and use exact screen geometry.
    val axis=labels.filter{it.x>w*.86 && it.y in (h*.20).toInt()..(h*.69).toInt() &&
      kotlin.math.abs(it.y-quote.first.y)>h*.016 && Regex("\\d+\\.\\d{3,8}").matches(it.text.trim())}
      .sortedBy{it.y}
    if(axis.size<2 || axis.map{it.y}.distinct().size!=axis.size)return null
    val key=axis.joinToString("|"){it.text.trim()+"@"+it.y}+"|"+w+"x"+h
    return Proof(pair,dayStart+seconds,remain,ticks,decimals,key)
  }
}
