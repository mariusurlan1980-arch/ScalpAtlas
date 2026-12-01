package scalpatlas.clean

/** Read-only, calibrated candle-body detector. Reject uncertain charts. */
object CandleReader {
    data class Reading(val previous:Colour,val current:Colour,val previousX:Int,val currentX:Int)
    private data class Body(val start:Int,val end:Int,val colour:Colour){val x get()=(start+end)/2.0}
    fun read(width:Int,height:Int,pixel:(Int,Int)->Int):Reading? {
        if(width<300||height<600||height.toDouble()/width !in 1.8..2.6)return null
        val left=(width*.03).toInt();val right=(width*.73).toInt()
        val top=(height*.21).toInt();val bottom=(height*.68).toInt()
        val green=IntArray(width);val red=IntArray(width)
        fun colour(c:Int):Int {
            val r=c shr 16 and 255;val g=c shr 8 and 255;val b=c and 255
            return when {g>=100&&g-r>=40&&g-b>=40->1;r>=150&&r-g>=65&&r-b>=60->2;else->0}
        }
        for(x in left..right)for(y in top..bottom){when(colour(pixel(x,y))){1->green[x]++;2->red[x]++}}
        val minPixels=maxOf(4,(height*.0026).toInt());val minWidth=maxOf(2,(width*.003).toInt())
        val bodies=mutableListOf<Body>()
        var x=left
        while(x<=right){
            if(green[x]+red[x]<minPixels){x++;continue}
            val start=x;var g=0;var r=0
            while(x<=right&&green[x]+red[x]>=minPixels){g+=green[x];r+=red[x];x++}
            val w=x-start
            if(w<minWidth||w>width*.045)continue
            val c=when {g>=4*r&&g>=minPixels*w->Colour.GREEN;r>=4*g&&r>=minPixels*w->Colour.RED;else->Colour.UNKNOWN}
            bodies.add(Body(start,x-1,c))
        }
        if(bodies.size<5)return null
        val last=bodies.takeLast(5)
        if(last.any{it.colour==Colour.UNKNOWN})return null
        val spacing=last.zipWithNext{a,b->b.x-a.x}.sorted()
        val typical=(spacing[1]+spacing[2])/2
        if(typical<width*.008||typical>width*.06||spacing.any{it !in typical*.65..typical*1.35})return null
        // G24 reference chart anchor. A missing/doji body must not promote an older candle.
        if(kotlin.math.abs(last.last().x-width*.65)>typical*.45)return null
        val a=last[3];val b=last[4]
        return Reading(a.colour,b.colour,a.x.toInt(),b.x.toInt())
    }
}
