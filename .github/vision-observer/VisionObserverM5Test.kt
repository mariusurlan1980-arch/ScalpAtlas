package com.scalpatlas.app
private fun testQuoteLineGap643(){
  val red=0xffef4030.toInt();val blue=0xff50688a.toInt();val dark=0xff202030.toInt()
  fun px(x:Int,y:Int):Int=when{
    y in 50..51 && x in 60..150 -> blue
    y in 50..51 && x in 36..44 -> blue
    y in 35..68 && x in 36..44 -> red
    else -> dark
  }
  check(VisionObserverM5.read(200,120,40,4,10,110,::px)?.body==34)
  check(VisionObserverM5.read(200,120,40,4,10,110){x,y->if(x>=60 && y in 50..51)dark else px(x,y)}==null)
}
fun main(){
  testQuoteLineGap643()
  val v=VisionObserverM5
  val green=0xff20cc70.toInt();val red=0xffe64040.toInt();val bg=0xff212435.toInt()
  fun image(x:Int,y:Int):Int=when{
    x in 17..23 && y in 40..59 -> green
    x==20 && y in 35..75 -> green
    x in 37..43 && y in 30..49 -> red
    x==40 && y in 25..55 -> red
    else -> bg
  }
  val p=checkNotNull(v.read(100,120,20,3,5,110,::image))
  check(p.color==VisionObserverM5.Color.GREEN && p.body==20 && p.high==35 && p.low==75)
  val r=checkNotNull(v.read(100,120,40,3,5,110,::image))
  check(r.color==VisionObserverM5.Color.RED && r.body==20 && r.high==25 && r.low==55)
  check(v.read(100,120,60,3,5,110,::image)==null)
  check(v.read(100,120,20,3,5,110){x,y->if(x==20 && y in 25..65)green else bg}==null)
  val prev=VisionObserverM5.Candle(VisionObserverM5.Color.GREEN,40,59,35,65)
  val initial=VisionObserverM5.Candle(VisionObserverM5.Color.GREEN,55,60,52,62)
  val adverse=VisionObserverM5.Candle(VisionObserverM5.Color.RED,60,70,59,73)
  val returned=VisionObserverM5.Candle(VisionObserverM5.Color.GREEN,51,60,49,73)
  fun frame(at:Long,c:VisionObserverM5.Candle)=VisionObserverM5.Frame("CAD/CHF OTC","c1",at,true,true,92,"fixed",prev,c,true,true)
  val s=VisionObserverM5.Session()
  check(s.observe(frame(1000,initial))==null)
  check(s.observe(frame(2500,adverse))==null)
  check(s.observe(frame(4000,returned))==null)
  check(s.observe(frame(5000,returned))==null)
  check(s.observe(frame(5500,returned))?.color==VisionObserverM5.Color.GREEN)
  check(s.observe(frame(7000,returned))==null)
  s.reset()
  check(s.observe(frame(1000,returned))==null)
  check(s.observe(frame(2500,returned))==null)
  check(s.observe(frame(4000,returned))==null)
  s.reset();s.observe(frame(1000,initial));s.observe(frame(2500,adverse))
  check(s.observe(frame(4000,returned).copy(demo=false))==null)
  check(s.observe(frame(5500,returned))==null)
  check(s.observe(frame(7000,returned))==null)
  s.reset();s.observe(frame(1000,initial));s.observe(frame(2500,adverse))
  check(s.observe(frame(4000,returned).copy(scaleKey="changed"))==null)
  check(s.observe(frame(5500,returned).copy(scaleKey="changed"))==null)
  // Explicit closed/forming flags and mirrored red direction.
  s.reset();check(s.observe(frame(1000,initial).copy(previousClosed=false))==null)
  check(s.observe(frame(2500,adverse))==null)
  check(s.observe(frame(4000,returned))==null)
  check(s.observe(frame(5500,returned))==null)
  fun mirror(c:VisionObserverM5.Candle)=VisionObserverM5.Candle(
    if(c.color==VisionObserverM5.Color.GREEN)VisionObserverM5.Color.RED else VisionObserverM5.Color.GREEN,
    100-c.bottom,100-c.top,100-c.low,100-c.high)
  fun sellFrame(at:Long,c:VisionObserverM5.Candle)=frame(at,c).copy(
    candleId="sell",previous=mirror(prev),live=mirror(c))
  s.reset();s.observe(sellFrame(1000,initial));s.observe(sellFrame(2500,adverse))
  s.observe(sellFrame(4000,returned))
  val sell=checkNotNull(s.observe(sellFrame(5500,returned)))
  check(sell.color==VisionObserverM5.Color.RED)
  s.reset();s.observe(frame(1000,initial));s.observe(frame(2500,adverse));s.observe(frame(4000,returned))
  val buy=checkNotNull(s.observe(frame(5500,returned)))
  // Rotation may arrive after the adverse excursion. Still require a
  // verified same-color live wick and two fresh observations.
  val scan=VisionObserverM5.Session(visibleWick=true)
  check(scan.observe(frame(1000,returned))==null)
  check(scan.observe(frame(2500,returned))==null)
  check(scan.observe(frame(3900,returned))==null)
  check(scan.observe(frame(4000,returned))?.color==VisionObserverM5.Color.GREEN)
  scan.reset()
  val weak=returned.copy(low=65)
  check(scan.observe(frame(1000,weak))==null)
  check(scan.observe(frame(2500,weak))==null)
  check(scan.observe(frame(4000,weak))==null)
  scan.reset()
  check(scan.observe(sellFrame(1000,returned))==null)
  check(scan.observe(sellFrame(2500,returned))==null)
  check(scan.observe(sellFrame(4000,returned))?.color==VisionObserverM5.Color.RED)
  scan.reset()
  scan.observe(frame(1000,returned));scan.observe(frame(2500,returned))
  check(scan.observe(frame(4000,returned).copy(demo=false))==null)
  println("PASS wick recorded before rotation, BUY/SELL, 40 percent and two confirmations")
  val ledger=VisionEvaluationM5()
  fun quote(at:Long,ticks:Long)=VisionEvaluationM5.Quote("CAD/CHF OTC",at,ticks,5,true,true)
  check(ledger.enter(frame(5500,returned),buy,quote(5500,100000)))
  check(!ledger.enter(sellFrame(5500,returned),sell,quote(5500,100000)))
  check(ledger.settle(quote(305499,100100))==null)
  check(ledger.settle(quote(305500,100100).copy(pair="EUR/USD OTC"))==null)
  check(ledger.settle(quote(305500,100100))?.outcome==VisionEvaluationM5.Outcome.WIN)
  check(!ledger.enter(frame(5500,returned),buy,quote(5500,100000)))
  check(ledger.enter(sellFrame(310000,returned),sell,quote(310000,100000)))
  check(ledger.settle(quote(610000,100100))?.outcome==VisionEvaluationM5.Outcome.LOSS)
  check(ledger.enter(frame(620000,returned).copy(candleId="draw"),buy,quote(620000,100000)))
  check(ledger.settle(quote(920000,100000))?.outcome==VisionEvaluationM5.Outcome.DRAW)
  check(ledger.enter(frame(930000,returned).copy(candleId="unknown"),buy,quote(930000,100000)))
  check(ledger.expire(1232001)?.outcome==VisionEvaluationM5.Outcome.UNKNOWN)
  check(ledger.stats()==VisionEvaluationM5.Stats(4,1,1,1,1,0))
  testVisionBridge()
  testChartProof()
  testRotation639()
  testCycle640()
  check(VisionHeader644.account(false,false,true))
  check(!VisionHeader644.account(true,true,true))
  check(!VisionHeader644.account(false,false,false))
  check(VisionHeader644.payout(null,92)==92)
  check(VisionHeader644.payout(79,92)==null)
  check(VisionHeader644.pair("A", "B")==null)
  check(VisionHeader644.pair(null,"AUD/CAD OTC")=="AUD/CAD OTC")
  println("PASS native header fallback and conflict guards")
  println("PASS pixel recognition, wick geometry, observed excursion, two confirmations, demo and scale guards")
}
