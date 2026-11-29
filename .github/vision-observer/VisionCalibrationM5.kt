package com.scalpatlas.app

/** Diagnostic geometry only; not proof of the current candle or a trade. */
internal object VisionCalibrationM5 {
  data class Candidate(val previousX:Int,val currentX:Int,val halfWidth:Int,
    val previous:VisionObserverM5.Candle,val current:VisionObserverM5.Candle)
  fun scan(w:Int,h:Int,pixel:(Int,Int)->Int):Candidate? {
    if(w<200 || h<400)return null
    val y0=(h*.20).toInt();val y1=(h*.70).toInt()
    val left=(w*.08).toInt();val right=(w*.83).toInt()
    data class Band(val start:Int,val end:Int,val color:VisionObserverM5.Color)
    val groups=mutableListOf<Band>()
    var start=-1;var color:VisionObserverM5.Color?=null
    for(x in left..right){
      val counts=IntArray(2)
      for(y in y0..y1)VisionObserverM5.color(pixel(x,y))?.let{counts[it.ordinal]++}
      val c=when{
        counts[0]>=5 && counts[0]>counts[1]*2 -> VisionObserverM5.Color.GREEN
        counts[1]>=5 && counts[1]>counts[0]*2 -> VisionObserverM5.Color.RED
        else -> null
      }
      if(c!=color){
        if(color!=null)groups.add(Band(start,x-1,color))
        start=x;color=c
      }
    }
    if(color!=null)groups.add(Band(start,right,color))
    val g=groups.filter{it.end-it.start+1 in 5..(w*.045).toInt()}.takeLast(2)
    if(g.size!=2)return null
    val a=g[0];val b=g[1]
    val aw=a.end-a.start+1;val bw=b.end-b.start+1
    if(aw !in 5..(w*.045).toInt() || bw !in 5..(w*.045).toInt() ||
      kotlin.math.abs(aw-bw)>2)return null
    val ax=(a.start+a.end)/2;val bx=(b.start+b.end)/2;val half=(minOf(aw,bw)-1)/2
    if(bx-ax<=2*half || bx-ax>6*half)return null
    val previous=VisionObserverM5.read(w,h,ax,half,y0,y1,pixel) ?: return null
    val current=VisionObserverM5.read(w,h,bx,half,y0,y1,pixel) ?: return null
    return Candidate(ax,bx,half,previous,current)
  }
}
