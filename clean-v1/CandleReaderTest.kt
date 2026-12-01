package scalpatlas.clean
fun testCandleReader(){
    val w=686;val h=1536
    val green=0xff49a929.toInt();val red=0xffff3f25.toInt();val bg=0xff202535.toInt()
    fun chart(previous:Int,current:Int,missing:Boolean=false):IntArray{
        val pixels=IntArray(w*h){bg}
        for(i in 0..4){
            if(i==4&&missing)continue
            val cx=405+i*10
            val c=when(i){3->previous;4->current;else->green}
            for(y in 400+i*12..440+i*12)for(x in cx-3..cx+3)pixels[y*w+x]=c
        }
        // Trade buttons outside chart region must never affect the result.
        for(y in 1200..1270)for(x in 40..630)pixels[y*w+x]=red
        return pixels
    }
    fun read(a:IntArray)=CandleReader.read(w,h){x,y->a[y*w+x]}
    check(read(chart(green,green))?.let{it.previous==Colour.GREEN&&it.current==Colour.GREEN}==true)
    check(read(chart(red,red))?.let{it.previous==Colour.RED&&it.current==Colour.RED}==true)
    check(read(chart(red,green))?.let{it.previous==Colour.RED&&it.current==Colour.GREEN}==true)
    check(read(chart(green,red))?.let{it.previous==Colour.GREEN&&it.current==Colour.RED}==true)
    check(read(chart(red,red,true))==null)
    check(read(IntArray(w*h){bg})==null)
    check(CandleReader.read(100,100){_,_->red}==null)
    println("PASS visual candle colours, missing candle rejection, chart boundary")
}
