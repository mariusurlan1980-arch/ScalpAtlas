package com.scalpatlas.app
internal object RotationEvidence645 {
  data class VisualLabel(val text:String,val left:Float,val top:Float,val right:Float,val bottom:Float)
  data class PositionHint(val tabSeen:Boolean,val positive:Int?)
  fun isTradesFooter(text:String):Boolean {
    val folded=java.text.Normalizer.normalize(text.trim().lowercase(java.util.Locale.ROOT),
      java.text.Normalizer.Form.NFD).replace(Regex("""\p{M}"""),"")
    return Regex("""^(?:tranzactii|transactions|trades)(?:\s*[:·]?\s*[0-9]{1,3})?$""").matches(folded)
  }
  fun readPositionHint(labels:List<VisualLabel>):PositionHint {
    val tabs=labels.filter {
      it.left in .01f.. .27f && it.top in .84f.. .96f && it.right<=.36f &&
      isTradesFooter(it.text)
    }
    val tab=tabs.firstOrNull() ?: return PositionHint(false,null)
    if(tabs.any{kotlin.math.abs(it.top-tab.top)>.025f || kotlin.math.abs(it.left-tab.left)>.05f})
      return PositionHint(false,null)
    val digits=labels.filter {
      it.left>=tab.left-.015f && it.right<=tab.right+.14f &&
      it.top>=tab.top-.065f && it.bottom<=tab.top+.012f &&
      it.right-it.left<=.06f && it.bottom-it.top<=.045f
    }.mapNotNull { it.text.trim().takeIf { s->s.matches(Regex("""[1-9]""")) }?.toIntOrNull() }.distinct()
    val attached=tabs.mapNotNull{Regex("""[1-9][0-9]{0,2}$""").find(it.text.trim())?.value?.toIntOrNull()}
    val positive=(digits+attached).distinct()
    return PositionHint(true,if(positive.isEmpty())null else positive.maxOrNull())
  }
  fun bluePositionBadge(width:Int,height:Int,pixel:(Int,Int)->Int):Boolean {
    if(width<300 || height<600)return false
    val step=(width/350).coerceAtLeast(1)
    val radius=(width*.013f).toInt().coerceAtLeast(4)
    fun blue(x:Int,y:Int):Boolean {
      val c=pixel(x,y)
      val r=(c shr 16) and 255;val g=(c shr 8) and 255;val b=c and 255
      return r<=55 && g in 65..160 && b in 125..230 && b-g>=28 && g-r>=35
    }
    // Exact bottom-left broker badge zone, calibrated against G24 captures.
    for(y in (height*.87f).toInt()..(height*.91f).toInt() step step){
      for(x in (width*.19f).toInt()..(width*.245f).toInt() step step){
        if(!blue(x-radius,y) || !blue(x+radius,y) ||
           !blue(x,y-radius) || !blue(x,y+radius))continue
        // Require a compact blue disk, not a horizontal price line or a large panel.
        if(blue(x-2*radius,y) || blue(x+2*radius,y) ||
           blue(x,y-2*radius) || blue(x,y+2*radius))continue
        var count=0
        for(dx in listOf(-radius/2,0,radius/2))for(dy in listOf(-radius/2,0,radius/2))
          if(blue(x+dx,y+dy))count++
        // Require light digit pixels inside the compact disk as well.
        var light=0
        for(dx in -radius/2..radius/2)for(dy in -radius..radius){
          val c=pixel(x+dx,y+dy)
          val r=(c shr 16) and 255;val g=(c shr 8) and 255;val b=c and 255
          if(minOf(r,g,b)>=130 && maxOf(r,g,b)-minOf(r,g,b)<65)light++
        }
        if(count>=5 && light>=maxOf(2, radius*radius/40))return true
      }
    }
    return false
  }
  fun quiet(footer:Boolean,positive:Boolean,marker:Boolean,balance:Long?,stake:Long?,count:Int?):Boolean=
    footer && !positive && !marker && balance!=null && stake!=null && (count==null || count==0)
  fun canNavigate(locked:Boolean,count:Int?,positive:Boolean,quietAt:Long,now:Long,menu:Boolean):Boolean=
    !locked && !positive && (count==null || count==0) && quietAt>0 &&
      now-quietAt in 0L..(if(menu)8000L else 3000L)
}
