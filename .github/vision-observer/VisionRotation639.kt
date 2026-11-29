package com.scalpatlas.app

/** Thirty seconds on a confirmed chart, never on a selector or pending trade. */
internal class VisionRotation639 {
  private var current:String?=null
  private var since=0L
  private var reads=0
  private val visited=linkedSetOf<String>()
  private var requested:String?=null
  private var selectionAt=0L
  private var lastAction=-3000L
  fun invalidate(){current=null;reads=0;since=0}
  fun confirmed(pair:String,now:Long):Long? {
    if(requested!=null && requested!=pair){
      if(now-selectionAt>8000L){requested=null;invalidate()}
      return null
    }
    if(current!=pair){current=pair;reads=1;since=0;return null}
    if(reads<2){reads=2;since=now;visited.add(pair);requested=null}
    return (30000L-(now-since)).coerceAtLeast(0)
  }
  fun choose(rows:List<String>):String? {
    val choices=rows.distinct()
    return choices.firstOrNull{it!=current && it !in visited}
      ?: if(visited.size>=10){visited.clear();current?.let{visited.add(it)};choices.firstOrNull{it!=current}}else null
  }
  fun selected(pair:String,now:Long){requested=pair;selectionAt=now;invalidate()}
  fun canAct(now:Long)=now-lastAction>=2500L
  fun action(now:Long){lastAction=now}
  fun count()=visited.size
}
