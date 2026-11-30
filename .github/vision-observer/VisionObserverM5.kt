package com.scalpatlas.app

/** Offline pixel reader. No Android actions, order handling or stake editing.
 * Chart bounds and the two adjacent candle centers must be calibrated first.
 * Screen-relative measurements are valid only while the chart scale is fixed.
 */
internal object VisionObserverM5 {
  enum class Color { GREEN, RED }
  data class Candle(val color:Color,val top:Int,val bottom:Int,val high:Int,val low:Int) {
    val body:Int get()=bottom-top+1
    val open:Int get()=if(color==Color.GREEN)bottom else top
    val close:Int get()=if(color==Color.GREEN)top else bottom
  }
  fun color(rgb:Int):Color? {
    val r=(rgb ushr 16) and 255; val g=(rgb ushr 8) and 255; val b=rgb and 255
    return when {
      g>=78 && g>r*1.38 && g>b*1.15 && g-r>34 -> Color.GREEN
      r>=95 && r>g*1.42 && r>b*1.25 && r-g>34 -> Color.RED
      else -> null
    }
  }
  fun read(width:Int,height:Int,x:Int,half:Int,y0:Int,y1:Int,pixel:(Int,Int)->Int):Candle? {
    if(half<2 || x-half<0 || x+half>=width || y0<0 || y1>=height || y1-y0<12)return null
    val span=2*half+1
    val rows=(y0..y1).map { y ->
      val colors=(x-half..x+half).map{xx->color(pixel(xx,y))}
      Color.values().singleOrNull{c->colors.count{it==c}*5>=span*4}
    }
    // The horizontal broker quote line can tint one or two rows inside
    // a candle. Recover only same-color enclosed gaps with a blue line
    // crossing the empty area to the right, not arbitrary disconnected blobs.
    val repaired=rows.toMutableList()
    var i=1
    while(i<rows.lastIndex){
      if(rows[i]!=null){i++;continue}
      val start=i
      while(i<rows.size && rows[i]==null)i++
      val end=i
      val before=rows[start-1]
      if(end<rows.size && end-start in 1..2 && before!=null && rows[end]==before){
        val rightStart=x+half+18
        val rightEnd=minOf(width-1,x+half+100)
        if(rightEnd-rightStart>=35 && (start until end).all{row->
          (rightStart..rightEnd).count{xx->
            val rgb=pixel(xx,row+y0);val rr=(rgb ushr 16) and 255;val gg=(rgb ushr 8) and 255;val bb=rgb and 255
            bb>=rr+12 && bb>=gg+12 && bb>=65
          }*4>=(rightEnd-rightStart+1)*3
        })for(j in start until end)repaired[j]=before
      }
    }
    val filled=repaired.mapIndexedNotNull{i,c->c?.let{(i+y0) to it}}
    if(filled.size<5)return null
    val dir=filled.first().second
    if(filled.any{it.second!=dir} || filled.last().first-filled.first().first+1!=filled.size)return null
    val top=filled.first().first;val bottom=filled.last().first
    if(filled.size>(y1-y0)*.35 || top==y0 || bottom==y1)return null
    fun center(y:Int)=(-1..1).any{color(pixel(x+it,y))==dir}
    var high=top;var low=bottom
    while(high>y0 && center(high-1))high--
    while(low<y1 && center(low+1))low++
    if(high==y0 || low==y1)return null
    return Candle(dir,top,bottom,high,low)
  }
  data class Frame(val pair:String,val candleId:String,val at:Long,val demo:Boolean,
    val m5:Boolean,val payout:Int,val scaleKey:String,val previous:Candle,val live:Candle,
    val previousClosed:Boolean,val liveForming:Boolean)
  data class Observation(val color:Color,val retracement:Double,val recovery:Double)
  /** Only for retrospective demo research. Same candle and fixed geometry required. */
  class Session(private val visibleWick:Boolean=false) {
    private var first:Frame?=null
    private var lastAt=0L
    private var extreme=0
    private var baselineWick=0
    private fun adverseWick(c:Candle,direction:Color)=
      if(direction==Color.GREEN)c.low-c.open else c.open-c.high
    private var candidateAt:Long?=null
    private var shockAt:Long?=null
    private var armed=false
    private val maxShockAge=10_000L
    private var emitted=false
    var detail="AȘTEPT DOUĂ LUMÂNĂRI";private set
    fun reset(){first=null;lastAt=0L;extreme=0;baselineWick=0;candidateAt=null;shockAt=null;armed=false;emitted=false;detail="AȘTEPT DOUĂ LUMÂNĂRI"}
    fun observe(f:Frame):Observation? {
      if(!f.demo || !f.m5 || !f.previousClosed || !f.liveForming || f.payout!=92 || f.pair.isBlank() || f.candleId.isBlank() ||
        f.scaleKey.isBlank() || f.previous.body<5){reset();return null}
      val a=first
      if(a==null || a.pair!=f.pair || a.candleId!=f.candleId ||
        a.scaleKey!=f.scaleKey || a.previous!=f.previous){
        reset();first=f;lastAt=f.at;armed=f.live.color==f.previous.color;baselineWick=adverseWick(f.live,f.previous.color).coerceAtLeast(0);return null
      }
      if(f.at<=lastAt || f.at-a.at>=300_000L || emitted)return null
      if(f.at-lastAt>5_000L){reset();first=f;lastAt=f.at;armed=f.live.color==f.previous.color;baselineWick=adverseWick(f.live,f.previous.color).coerceAtLeast(0);return null}
      lastAt=f.at
      val direction=a.previous.color
      val sign=if(direction==Color.GREEN)1 else -1
      val opening=a.live.open
      if(kotlin.math.abs(f.live.open-opening)>2){reset();return null}
      val depth=sign*(f.live.close-opening)
      // A historical wick is not proof of a live shock. Require a
      // same-direction baseline, then a newly observed adverse excursion.
      if(shockAt?.let{f.at-it>maxShockAge}==true){
        emitted=true;detail="ȘOC • EXPIRAT";return null
      }
      if(f.live.color!=direction && depth>0){
        if(armed){
          extreme=maxOf(extreme,depth)
          if(shockAt==null && extreme.toDouble()/a.previous.body>=.40)shockAt=f.at
        }
        candidateAt=null;detail="ȘOC • AȘTEPT REVENIRE";return null
      }
      if(f.live.color==direction && !armed){armed=true;detail="ȘOC • AȘTEPT ȘOC NOU";return null}
      val wick=if(direction==Color.GREEN) f.live.low-f.live.bottom else f.live.top-f.live.high
      // Accept only newly observed wick growth, never a pre-existing wick.
      if(visibleWick && armed && f.live.color==direction && shockAt==null &&
        (wick-baselineWick).toDouble()/a.previous.body>=.40){
        extreme=maxOf(extreme,wick);shockAt=f.at
      }
      val recorded=extreme
      val retrace=minOf(wick,recorded).toDouble()/a.previous.body
      val recovery=if(recorded>0)(recorded-depth).toDouble()/recorded else 0.0
      detail=when {
        f.live.color!=direction -> "ȘOC • AȘTEPT REVENIRE"
        retrace<.40 -> "ȘOC • FITIL "+(retrace*100).toInt()+"%"
        recovery<.30 -> "ȘOC • REVENIRE SUB 30%"
        else -> "ȘOC • CONFIRM 1/2"
      }
      if(shockAt==null || f.live.color!=direction || retrace<.40 || recovery<.30){
        candidateAt=null;return null
      }
      val c=candidateAt
      if(c==null){candidateAt=f.at;return null}
      if(f.at-c>5_000L){emitted=true;detail="ȘOC • CONFIRMARE EXPIRATĂ";return null}
      if(f.at-c<1_500L)return null
      emitted=true;detail="ȘOC • CONFIRM 2/2"
      return Observation(direction,retrace,recovery)
    }
  }
}

/** Observational counters only. They never grant permission to send orders. */
internal class EntryDiagnostics661 {
  var frames=0L; private set
  var eligible=0L; private set
  var candles=0L; private set
  var proof=0L; private set
  var signals=0L; private set
  var submitted=0L; private set
  var blocked=0L; private set
  var pending=0L; private set
  var stale=0L; private set
  var lastBlock="—"; private set
  var lastStage="AȘTEPT CADRE"; private set
  private val rejects=linkedMapOf<String,Long>()
  fun frame(){frames++}
  fun stale(){stale++;lastStage="CADRU ÎNTÂRZIAT"}
  fun eligible(){eligible++}
  fun candles(){candles++}
  fun proof(){proof++}
  fun pending(){pending++}
  fun stage(message:String){lastStage=message}
  fun signal(action:String?){
    signals++
    if(action?.startsWith("GEST QT DEMO ")==true && action.endsWith(" TRANSMIS"))submitted++
    else {blocked++;lastBlock=action ?: "FĂRĂ AUTORIZARE";rejects[lastBlock]=(rejects[lastBlock] ?: 0L)+1L}
  }
  fun summary():String {
    val top=rejects.maxByOrNull{it.value}
    return "Cadre: "+frames+" / vechi: "+stale+"\nGrafic eligibil: "+eligible+"\nLumânări: "+candles+" / dovadă: "+proof+
      "\nȘOC: "+signals+" / gest: "+submitted+"\nRespinse: "+blocked+" / ordin: "+pending+
      "\nEtapă: "+lastStage+"\nUltim blocaj: "+lastBlock+
      (top?.let{"\nFrecvent: "+it.key+" ("+it.value+")"} ?: "")
  }
}
