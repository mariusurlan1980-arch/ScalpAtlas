package com.scalpatlas.app
internal fun testVisionBridge(){
  val green=0xff20cc70.toInt();val red=0xffe64040.toInt();val bg=0xff212435.toInt()
  val bridge=VisionLiveBridgeM5()
  fun frame(s:Long,ms:Long)=VisionLiveBridgeM5.Chart("CAD/CHF OTC",s,ms,true,false,true,92,
    true,"fixed",20,34,3,5,110,true,100000L,5)
  fun px(kind:Int):(Int,Int)->Int = {x,y->
    when {
      x in 17..23 && y in 40..59 -> green
      x==20 && y in 35..65 -> green
      kind==0 && x in 31..37 && y in 55..60 -> green
      kind==0 && x==34 && y in 52..62 -> green
      kind==1 && x in 31..37 && y in 60..70 -> red
      kind==1 && x==34 && y in 59..73 -> red
      kind==2 && x in 31..37 && y in 51..60 -> green
      kind==2 && x==34 && y in 49..73 -> green
      else -> bg
    }
  }
  check(bridge.onFrame(frame(301,1000),100,120,px(0)).pending==null)
  check(bridge.onFrame(frame(303,3000),100,120,px(1)).pending==null)
  check(bridge.onFrame(frame(304,4000),100,120,px(2)).pending==null)
  val entry=bridge.onFrame(frame(306,6000),100,120,px(2))
  check(entry.message=="SEMNAL VIRTUAL BUY" && entry.pending?.expiry==606000L)
  val confirmed=checkNotNull(entry.confirmed)
  check(confirmed.pair=="CAD/CHF OTC" && confirmed.captured==6000L && confirmed.side==VisionDemoExecutionM5.Side.BUY)
  val gate=VisionDemoExecutionM5()
  val proof=VisionDemoExecutionM5.Preflight("broker",confirmed.pair,6000,true,false,true,92,109,300,true,true)
  var sends=0
  val fake:(VisionDemoExecutionM5.Side,String)->String={side,_->sends++;"GEST QT DEMO "+side.name+" TRANSMIS"}
  check(gate.execute(confirmed,6000,proof,fake).startsWith("BLOCAT") && sends==0)
  check(gate.arm(true,true))
  check(gate.execute(confirmed,6000,proof,fake).startsWith("GEST QT DEMO BUY") && sends==1)
  check(gate.execute(confirmed,6001,proof,fake).startsWith("BLOCAT") && sends==1)
  check(bridge.onFrame(frame(307,7000),100,120,px(2)).confirmed==null)
  // Replays with a missing period cannot pretend to verify an expiry quote.
  check(bridge.onFrame(frame(606,306000).copy(realVisible=true),100,120,px(2)).stats.wins==0)
  val done=bridge.onFrame(frame(606,306100).copy(quoteTicks=100010L),100,120,px(2))
  check(done.stats.wins==1 && done.stats.pending==0)
  val colors=VisionLiveBridgeM5(sameColorOnly=true)
  // Both candles green, no fresh shock, no recovery, no percentage condition.
  check(colors.onFrame(frame(301,1000),100,120,px(0),false).confirmed==null)
  check(colors.onFrame(frame(302,2000),100,120,px(0),false).confirmed==null)
  check(colors.onFrame(frame(303,3000),100,120,px(0),false).confirmed?.side==VisionDemoExecutionM5.Side.BUY)
  check(colors.onFrame(frame(305,5000),100,120,px(0),false).confirmed==null)
  val sellColors=VisionLiveBridgeM5(sameColorOnly=true)
  fun redPx(x:Int,y:Int):Int=if(px(0)(x,y)==green)red else px(0)(x,y)
  check(sellColors.onFrame(frame(301,1000),100,120,::redPx,false).confirmed==null)
  check(sellColors.onFrame(frame(303,3000),100,120,::redPx,false).confirmed?.side==VisionDemoExecutionM5.Side.SELL)
  val mixed=VisionLiveBridgeM5(sameColorOnly=true)
  check(mixed.onFrame(frame(301,1000),100,120,px(1),false).confirmed==null)
  check(mixed.onFrame(frame(303,3000),100,120,px(1),false).confirmed==null)
  check(mixed.onFrame(frame(305,5000),100,120,px(0),false).confirmed==null)
  check(mixed.onFrame(frame(307,7000).copy(realVisible=true),100,120,px(0),false).confirmed==null)
  check(mixed.onFrame(frame(309,9000),100,120,px(0),false).confirmed==null)
  println("PASS two-color mode: BUY, SELL, mixed colors, duplicate suppression and Real rejection")
  val blocked=VisionLiveBridgeM5()
  check(blocked.onFrame(frame(301,1000).copy(liveAnchorVerified=false),100,120,px(0)).message=="GRAFIC DEMO M5 NECONFIRMAT")
  check(blocked.onFrame(frame(301,1000),100,120,px(0)).message=="CADRU DUPLICAT / VECHI")
}
